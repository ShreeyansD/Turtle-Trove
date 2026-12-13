import java.awt.*;
import java.awt.geom.AffineTransform;

/**
 * Rock class
 * One placed rock in level 1: a shared {@link RockArt} drawn at the rock's own
 * integer scale (about 6x, varied per rock so some are taller) with
 * nearest-neighbour interpolation so the pixel art stays sharp. Only the visible
 * ("ink") part is drawn, and the same opacity data fills the CollisionMap, so
 * the turtle bumps into the rock's actual shape. Hanging rocks are the same
 * artwork mirrored vertically.
 *
 * @author Shreeyans Dodda
 * @version December 6, 2025
 */
class Rock implements Sprite {

    private final RockArt art;
    // Draw scale for this individual rock (e.g. 5x, 6x, 7x, 8x)
    private final int scale;
    private final boolean flipVertical;
    // World position of the top-left corner of the drawn ink rectangle
    private final int x;
    private final int y;

    /**
     * @param art          the already-loaded rock artwork to draw
     * @param x            world x of the ink's left edge
     * @param y            world y of the ink's top edge
     * @param scale        this rock's integer draw scale
     * @param flipVertical true to mirror the art top-to-bottom (hanging rocks)
     */
    public Rock(RockArt art, int x, int y, int scale, boolean flipVertical) {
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

        AffineTransform previous = g.getTransform();
        if (flipVertical) {
            // Mirror inside the destination box so a hanging rock's base ends
            // up at the top of the box, touching the ceiling.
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
