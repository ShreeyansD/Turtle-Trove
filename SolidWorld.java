/**
 * SolidWorld interface
 * Anything the player can bump into, described in whole-world pixel
 * coordinates. Deliberately free of Swing/AWT so movement and collision can be
 * unit tested without a window.
 *
 * @author Shreeyans Dodda
 * @version December 6, 2025
 */
public interface SolidWorld {

    /** True if the single pixel at (x, y) is blocked. */
    boolean isSolid(int x, int y);

    /**
     * True if any part of the given rectangle overlaps blocked pixels.
     * The default implementation samples every pixel of the area, which is
     * correct for any implementation; faster classes may override it.
     */
    default boolean isAreaSolid(double x, double y, double width, double height) {
        int left = (int) Math.floor(x);
        int top = (int) Math.floor(y);
        int right = (int) Math.ceil(x + width) - 1;
        int bottom = (int) Math.ceil(y + height) - 1;
        for (int py = top; py <= bottom; py++) {
            for (int px = left; px <= right; px++) {
                if (isSolid(px, py)) {
                    return true;
                }
            }
        }
        return false;
    }
}
