import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;

/**
 * GoldenKey class
 * The collectible placed between two rocks near the end of the level. It is a
 * single static artwork (golden_key.png, a 48x48 sprite) drawn at a fixed world
 * position and a modest integer scale. When the turtle's hitbox overlaps the
 * key's drawn box, {@link GamePanel} removes both the key and the end-of-level
 * {@link Barrier}, letting the player through.
 *
 * @author Shreeyans Dodda
 * @version December 6, 2025
 */
class GoldenKey implements Sprite {

    /** Alpha above this counts as part of the visible key (for the hitbox). */
    private static final int ALPHA_THRESHOLD = 128;
    /** Source pixels trimmed from the ink box so the box hugs the key. */
    private static final int HITBOX_PADDING = 1;
    /** Playback is static (single frame); scale chosen by the caller. */
    private final BufferedImage image;
    private final double scale;
    // World position of the top-left corner of the drawn frame.
    private final int x;
    private final int y;
    // Frame-local ink bounds (source px) of the visible key, used to build a
    // tight pickup box rather than the whole transparent frame.
    private final int inkMinX;
    private final int inkMinY;
    private final int inkMaxX;
    private final int inkMaxY;

    /**
     * @param filename path to the golden key PNG
     * @param x        world x of the drawn frame's left edge
     * @param y        world y of the drawn frame's top edge
     * @param scale    draw scale as a double (48 * scale screen pixels). Values
     *                 below 1 shrink the sprite; it is clamped to a small
     *                 positive minimum so it never disappears.
     */
    public GoldenKey(String filename, int x, int y, double scale) {
        BufferedImage loaded;
        try {
            loaded = ImageIO.read(new File(filename));
            if (loaded == null) {
                throw new IOException("unreadable image: " + filename);
            }
        } catch (IOException e) {
            System.err.println("Could not load golden key from " + filename);
            loaded = new BufferedImage(48, 48, BufferedImage.TYPE_INT_ARGB);
        }
        this.image = loaded;
        // Allow fractional scales (including < 1) so the key can be shrunk, but
        // keep it positive so it never becomes zero/negative sized.
        this.scale = Math.max(0.05, scale);
        this.x = x;
        this.y = y;
        int[] ink = inkBounds(loaded);
        this.inkMinX = ink[0];
        this.inkMinY = ink[1];
        this.inkMaxX = ink[2];
        this.inkMaxY = ink[3];
    }

    // Frame ink bounds of the whole single image (it is not a multi-frame sheet).
    private static int[] inkBounds(BufferedImage img) {
        AlphaMask mask = new AlphaMask(img.getWidth(), img.getHeight(),
                img.getRGB(0, 0, img.getWidth(), img.getHeight(), null, 0,
                        img.getWidth()),
                ALPHA_THRESHOLD);
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE;
        int maxX = -1, maxY = -1;
        for (int my = 0; my < mask.getHeight(); my++) {
            for (int mx = 0; mx < mask.getWidth(); mx++) {
                if (mask.isOpaque(mx, my)) {
                    minX = Math.min(minX, mx);
                    maxX = Math.max(maxX, mx);
                    minY = Math.min(minY, my);
                    maxY = Math.max(maxY, my);
                }
            }
        }
        if (maxX < 0) {
            return new int[]{0, 0, img.getWidth() - 1, img.getHeight() - 1};
        }
        return new int[]{minX + HITBOX_PADDING, minY + HITBOX_PADDING,
                maxX - HITBOX_PADDING, maxY - HITBOX_PADDING};
    }

    /**
     * Tight pickup box in world pixels, as {x, y, width, height}, positioned from
     * this key's current {@link #getX()} / {@link #getY()}.
     */
    public double[] getHitbox() {
        double left = x + (double) Math.max(0, inkMinX) * scale;
        double top = y + (double) Math.max(0, inkMinY) * scale;
        double w = Math.max(1, (double) (inkMaxX - Math.max(0, inkMinX) + 1) * scale);
        double h = Math.max(1, (double) (inkMaxY - Math.max(0, inkMinY) + 1) * scale);
        return new double[]{left, top, w, h};
    }

    @Override
    public void draw(Graphics2D g, double xx, double yy, int frameW, int frameH) {
        // Draw as a (width, height) rectangle (NOT corner-to-corner) so the
        // sprite is scaled about its own size, and use bilinear interpolation so
        // a fractional/sub-1 scale renders smoothly instead of blocky.
        int destW = Math.max(1, (int) Math.round(image.getWidth() * scale));
        int destH = Math.max(1, (int) Math.round(image.getHeight() * scale));
        Object previousHint = g.getRenderingHint(RenderingHints.KEY_INTERPOLATION);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(image, x, y, destW, destH, null);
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

    /** Drawn width of the frame, in screen pixels (used for viewport culling). */
    public int getDrawnWidth() {
        return (int) Math.ceil(image.getWidth() * scale);
    }
}
