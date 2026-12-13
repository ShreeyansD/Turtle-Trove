/**
 * AlphaMask class
 * Stores which pixels of a piece of artwork are actually drawn (opaque) and
 * which are transparent, plus the bounding box of the visible ink. Built from
 * a plain int array of ARGB values, so it has no AWT dependency and can be
 * used by the collision code in tests.
 *
 * @author Shreeyans Dodda
 * @version December 6, 2025
 */
public class AlphaMask {

    private final int width;
    private final int height;
    private final boolean[] opaque;

    // Bounding box of the visible ink in source pixels
    private final int inkMinX;
    private final int inkMinY;
    private final int inkMaxX;
    private final int inkMaxY;

    /**
     * @param width         image width in pixels
     * @param height        image height in pixels
     * @param argb          row-major ARGB pixels, length width * height
     * @param alphaThreshold pixels with alpha above this count as drawn
     */
    public AlphaMask(int width, int height, int[] argb, int alphaThreshold) {
        this.width = Math.max(1, width);
        this.height = Math.max(1, height);
        this.opaque = new boolean[this.width * this.height];

        int minX = Integer.MAX_VALUE;
        int minY = Integer.MAX_VALUE;
        int maxX = -1;
        int maxY = -1;

        for (int y = 0; y < this.height; y++) {
            for (int x = 0; x < this.width; x++) {
                int index = y * this.width + x;
                int alpha = index < argb.length ? (argb[index] >>> 24) & 0xFF : 0;
                if (alpha > alphaThreshold) {
                    opaque[index] = true;
                    if (x < minX) minX = x;
                    if (x > maxX) maxX = x;
                    if (y < minY) minY = y;
                    if (y > maxY) maxY = y;
                }
            }
        }

        if (maxX < 0) { // fully transparent artwork
            minX = 0;
            minY = 0;
            maxX = this.width - 1;
            maxY = this.height - 1;
        }
        inkMinX = minX;
        inkMinY = minY;
        inkMaxX = maxX;
        inkMaxY = maxY;
    }

    /** True if the source pixel is drawn rather than transparent. */
    public boolean isOpaque(int x, int y) {
        if (x < 0 || y < 0 || x >= width || y >= height) {
            return false;
        }
        return opaque[y * width + x];
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    /** Width of the visible artwork in source pixels (ignores transparent padding). */
    public int getInkWidth() {
        return inkMaxX - inkMinX + 1;
    }

    /** Height of the visible artwork in source pixels. */
    public int getInkHeight() {
        return inkMaxY - inkMinY + 1;
    }

    public int getInkMinX() {
        return inkMinX;
    }

    public int getInkMinY() {
        return inkMinY;
    }

    public int getInkMaxX() {
        return inkMaxX;
    }

    public int getInkMaxY() {
        return inkMaxY;
    }
}
