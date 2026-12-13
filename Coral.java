import java.awt.*;
import java.awt.geom.AffineTransform;

/**
 * Coral class
 * One placed piece of reef artwork: a shared CoralArt drawn at a fixed integer
 * scale with nearest-neighbour interpolation, so the pixel art stays sharp
 * instead of blurring. Only the visible ("ink") part of the image is drawn, and
 * the same opacity data is used to fill the CollisionMap, so the turtle bumps
 * into the coral's actual shape rather than a rectangular box around it.
 *
 * @author Shreeyans Dodda
 * @version December 6, 2025
 */
class Coral implements Sprite {

    private final CoralArt art;
    // Draw scale (5 turns a 21x21 coral into 105x105 on screen)
    private final int scale;
    private final boolean flipVertical;
    // World position of the top-left corner of the drawn ink rectangle
    private final int x;
    private final int y;

    /**
     * @param art          the already-loaded coral artwork to draw
     * @param x            world x of the ink's left edge
     * @param y            world y of the ink's top edge
     * @param scale        integer draw scale
     * @param flipVertical true to mirror the art top-to-bottom (ceiling reef)
     */
    public Coral(CoralArt art, int x, int y, int scale, boolean flipVertical) {
        this.art = art;
        this.x = x;
        this.y = y;
        this.scale = Math.max(1, scale);
        this.flipVertical = flipVertical;
    }

    /** Opacity data of the drawn area, in source pixels. */
    public AlphaMask getMask() {
        return art.getInkMask();
    }

    public int getScale() {
        return scale;
    }

    public boolean isFlipVertical() {
        return flipVertical;
    }

    /** Drawn width of the visible artwork, in screen pixels. */
    public int getDrawnWidth() {
        return art.getInkWidth() * scale;
    }

    /** Drawn height of the visible artwork, in screen pixels. */
    public int getDrawnHeight() {
        return art.getInkHeight() * scale;
    }

    @Override
    public void draw(Graphics2D g, double xx, double yy, int frameW, int frameH) {
        int destW = getDrawnWidth();
        int destH = getDrawnHeight();
        int destX = (int) Math.round(xx);
        int destY = (int) Math.round(yy);

        Object previousHint = g.getRenderingHint(RenderingHints.KEY_INTERPOLATION);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);

        int inkWidth = art.getInkWidth();
        int inkHeight = art.getInkHeight();
        // art.getSourceX()/getSourceY() is where the visible artwork starts in
        // the PNG; the mask and the destination box are both relative to it.

        AffineTransform previous = g.getTransform();
        if (flipVertical) {
            // Flip inside the destination box so the coral's base ends up at
            // the top of the box, touching the ceiling
            g.translate(destX, destY + destH);
            g.scale(1, -1);
            g.drawImage(art.getImage(), 0, 0, destW, destH,
                    art.getSourceX(), art.getSourceY(),
                    art.getSourceX() + inkWidth, art.getSourceY() + inkHeight, null);
            g.setTransform(previous);
        } else {
            g.drawImage(art.getImage(), destX, destY, destX + destW, destY + destH,
                    art.getSourceX(), art.getSourceY(),
                    art.getSourceX() + inkWidth, art.getSourceY() + inkHeight, null);
        }

        if (previousHint != null) {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, previousHint);
        }
    }

    @Override
    public double getX() {
        return x;
    }

    @Override
    public double getY() {
        return y;
    }
}
