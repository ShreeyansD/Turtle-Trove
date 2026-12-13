import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;

/**
 * Seashell class
 * A collectible seashell drawn from a sprite sheet. The sheet (seashellV0.png)
 * is 160x64 pixels containing 40 shells arranged in a grid of 10 columns and
 * 4 rows, so each individual shell frame is 16x16 source pixels.
 *
 * Each Seashell instance references one specific frame by column and row index
 * and is drawn at a fixed world position and integer scale. When the turtle's
 * hitbox overlaps the shell's drawn ink box, the shell is collected and the
 * player's score increases.
 *
 * @author Shreeyans Dodda
 * @version December 7, 2025
 */
class Seashell implements Sprite {

    /** Width of one shell frame in source pixels. */
    private static final int FRAME_WIDTH = 16;
    /** Height of one shell frame in source pixels. */
    private static final int FRAME_HEIGHT = 16;
    /** Number of columns in the sprite sheet (shells per row). */
    private static final int COLS = 10;
    /** Number of rows in the sprite sheet. */
    private static final int ROWS = 4;

    /** Alpha above this counts as part of the visible shell (for the hitbox). */
    private static final int ALPHA_THRESHOLD = 128;

    private final BufferedImage sheet;
    /** Column index (0..9) of this shell in the sprite sheet. */
    private final int col;
    /** Row index (0..3) of this shell in the sprite sheet. */
    private final int row;
    /** Draw scale: each source pixel becomes scale screen pixels. */
    private final int scale;
    /** World position of the top-left corner of the drawn frame. */
    private final int x;
    private final int y;

    /** Whether this shell has been collected (picked up by the player). */
    private boolean collected = false;

    // Frame-local ink bounds within the 16x16 sub-image, used for a tight hitbox
    private final int inkMinX;
    private final int inkMinY;
    private final int inkMaxX;
    private final int inkMaxY;

    /**
     * @param filename path to the shell sprite sheet PNG
     * @param col      column index in the sheet (0 to COLS-1)
     * @param row      row index in the sheet (0 to ROWS-1)
     * @param x        world x of the drawn frame's left edge
     * @param y        world y of the drawn frame's top edge
     * @param scale    integer draw scale (16 * scale screen pixels per dimension)
     */
    public Seashell(String filename, int col, int row, int x, int y, int scale) {
        this.col = Math.max(0, Math.min(COLS - 1, col));
        this.row = Math.max(0, Math.min(ROWS - 1, row));
        this.scale = Math.max(1, scale);
        this.x = x;
        this.y = y;

        BufferedImage loaded;
        try {
            loaded = ImageIO.read(new File(filename));
            if (loaded == null) {
                throw new IOException("unreadable image: " + filename);
            }
        } catch (IOException e) {
            System.err.println("Could not load seashell sheet from " + filename);
            loaded = new BufferedImage(FRAME_WIDTH, FRAME_HEIGHT,
                    BufferedImage.TYPE_INT_ARGB);
        }
        this.sheet = loaded;

        // Extract the 16x16 frame and compute its ink bounds
        int srcX = this.col * FRAME_WIDTH;
        int srcY = this.row * FRAME_HEIGHT;
        BufferedImage frame = loaded.getSubimage(srcX, srcY, FRAME_WIDTH, FRAME_HEIGHT);
        int[] ink = computeInkBounds(frame);
        this.inkMinX = ink[0];
        this.inkMinY = ink[1];
        this.inkMaxX = ink[2];
        this.inkMaxY = ink[3];
    }

    // Compute the bounding box of opaque pixels in the given frame image.
    private static int[] computeInkBounds(BufferedImage img) {
        int w = img.getWidth();
        int h = img.getHeight();
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE;
        int maxX = -1, maxY = -1;
        for (int py = 0; py < h; py++) {
            for (int px = 0; px < w; px++) {
                int alpha = (img.getRGB(px, py) >> 24) & 0xFF;
                if (alpha > ALPHA_THRESHOLD) {
                    minX = Math.min(minX, px);
                    maxX = Math.max(maxX, px);
                    minY = Math.min(minY, py);
                    maxY = Math.max(maxY, py);
                }
            }
        }
        if (maxX < 0) {
            // Fully transparent frame: fall back to the whole cell
            return new int[]{0, 0, w - 1, h - 1};
        }
        return new int[]{minX, minY, maxX, maxY};
    }

    /** True if this shell has already been picked up. */
    public boolean isCollected() {
        return collected;
    }

    /** Marks this shell as collected; it will no longer be drawn or checked. */
    public void collect() {
        collected = true;
    }

    /**
     * Tight pickup box in world pixels, as {x, y, width, height}.
     */
    public double[] getHitbox() {
        double left = x + (double) inkMinX * scale;
        double top = y + (double) inkMinY * scale;
        double w = Math.max(1, (double) (inkMaxX - inkMinX + 1) * scale);
        double h = Math.max(1, (double) (inkMaxY - inkMinY + 1) * scale);
        return new double[]{left, top, w, h};
    }

    @Override
    public void draw(Graphics2D g, double xx, double yy, int frameW, int frameH) {
        if (collected) {
            return;
        }
        int srcX = col * FRAME_WIDTH;
        int srcY = row * FRAME_HEIGHT;
        int destW = FRAME_WIDTH * scale;
        int destH = FRAME_HEIGHT * scale;
        int destX = (int) Math.round(this.x);
        int destY = (int) Math.round(this.y);

        Object previousHint = g.getRenderingHint(RenderingHints.KEY_INTERPOLATION);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.drawImage(sheet, destX, destY, destX + destW, destY + destH,
                srcX, srcY, srcX + FRAME_WIDTH, srcY + FRAME_HEIGHT, null);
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

    /** Drawn width of the full frame, in screen pixels (used for viewport culling). */
    public int getDrawnWidth() {
        return FRAME_WIDTH * scale;
    }
}
