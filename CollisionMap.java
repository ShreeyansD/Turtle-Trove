/**
 * CollisionMap class
 * A pixel-accurate SolidWorld backed by a boolean grid the size of the play
 * area. Static artwork (the coral reef) is rasterized into it once per layout,
 * so the turtle bumps into the coral exactly where it is drawn instead of
 * against each sprite's empty bounding box.
 *
 * Uses only plain Java, so it can be unit tested without Swing.
 *
 * @author Shreeyans Dodda
 * @version December 6, 2025
 */
public class CollisionMap implements SolidWorld {

    // One row-major slot per world pixel: true = solid artwork
    private final boolean[] blocked;
    private final int width;
    private final int height;

    /**
     * @param width  play-area width in pixels
     * @param height play-area height in pixels
     */
    public CollisionMap(int width, int height) {
        this.width = Math.max(1, width);
        this.height = Math.max(1, height);
        this.blocked = new boolean[this.width * this.height];
    }

    /** Marks every pixel as free. */
    public void clear() {
        java.util.Arrays.fill(blocked, false);
    }

    /**
     * Paints a sprite's opaque pixels into the map.
     *
     * @param mask         the artwork's opacity data
     * @param destX        world x of the artwork's top-left corner
     * @param destY        world y of the artwork's top-left corner
     * @param scale        integer draw scale (each source pixel becomes a
     *                     scale-by-scale block on screen)
     * @param flipVertical true when the artwork is mirrored top-to-bottom, as
     *                     the corals hanging from the ceiling are
     */
    public void addMask(AlphaMask mask, int destX, int destY, int scale, boolean flipVertical) {
        for (int sy = 0; sy < mask.getHeight(); sy++) {
            int row = flipVertical ? (mask.getHeight() - 1 - sy) : sy;
            int baseY = destY + row * scale;
            for (int sx = 0; sx < mask.getWidth(); sx++) {
                if (mask.isOpaque(sx, sy)) {
                    fillBlock(destX + sx * scale, baseY, scale);
                }
            }
        }
    }

    /** Convenience overload for artwork drawn right-side up. */
    public void addMask(AlphaMask mask, int destX, int destY, int scale) {
        addMask(mask, destX, destY, scale, false);
    }

    /** Fills a solid rectangle, clipping to the map bounds. */
    public void addRect(int x, int y, int rectWidth, int rectHeight) {
        for (int py = y; py < y + rectHeight; py++) {
            if (py < 0 || py >= height) {
                continue;
            }
            int rowStart = py * width;
            for (int px = x; px < x + rectWidth; px++) {
                if (px >= 0 && px < width) {
                    blocked[rowStart + px] = true;
                }
            }
        }
    }

    /**
     * Clears a rectangle back to free space, clipping to the map bounds. Used to
     * remove a solid that was added with {@link #addRect}, e.g. the end-of-level
     * barrier once the player has collected the golden key.
     */
    public void clearRect(int x, int y, int rectWidth, int rectHeight) {
        for (int py = y; py < y + rectHeight; py++) {
            if (py < 0 || py >= height) {
                continue;
            }
            int rowStart = py * width;
            for (int px = x; px < x + rectWidth; px++) {
                if (px >= 0 && px < width) {
                    blocked[rowStart + px] = false;
                }
            }
        }
    }

    // Fills a scale-by-scale block at the given source pixel, clipped to bounds
    private void fillBlock(int x, int y, int scale) {
        for (int dy = 0; dy < scale; dy++) {
            if (y + dy >= 0 && y + dy < height) {
                addRect(x, y + dy, scale, 1);
            }
        }
    }

    @Override
    public boolean isSolid(int x, int y) {
        if (x < 0 || y < 0 || x >= width || y >= height) {
            return false; // outside the map: the window clamp handles the edges
        }
        return blocked[y * width + x];
    }

    /** Number of blocked pixels, useful for checking that a layout is sane. */
    public int solidPixelCount() {
        int count = 0;
        for (boolean b : blocked) {
            if (b) {
                count++;
            }
        }
        return count;
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }
}
