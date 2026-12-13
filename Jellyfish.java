/**
 * Jellyfish class
 * A level-1 enemy that drifts slowly and steadily up and down between a top and
 * a bottom limit, reversing at each end, while staying at one fixed horizontal
 * spot in the world. Because its x never changes, it scrolls past with the
 * camera exactly like the reef artwork.
 *
 * This is a thin {@link AnimatedEnemy} subclass: the sprite-sheet loading,
 * pixel-accurate hitbox, walk/attack animation clock and drawing all live in
 * the base. Here we only add the vertical bobbing position. The motion is
 * driven from the system clock (handled by the base), so a jellyfish travels a
 * constant number of pixels per second regardless of frame rate and needs no
 * per-tick update hook from the game loop.
 *
 * @author Shreeyans Dodda
 * @version December 6, 2025
 */
class Jellyfish extends AnimatedEnemy {

    // Fixed world x of the sprite's left edge; it never moves horizontally
    private final int x;
    // The ink is clamped so its top edge stays within [topY, bottomY]
    private final double topY;
    private final double bottomY;
    // Constant vertical drift speed, in pixels per second
    private final double speedPxPerSec;
    // Stagger each jellyfish so they do not all bob in lock-step
    private final long phaseOffsetMs;

    /**
     * @param filename         path to the jellyfish walk sprite sheet PNG
     * @param attackFilename   path to the jellyfish attack sprite sheet PNG
     * @param x                fixed world x of the ink's left edge
     * @param topY             highest (smallest) screen y the ink's top edge may reach
     * @param bottomY          lowest (largest) screen y the ink's top edge may reach
     * @param speedPxPerSec    constant up/down drift speed, in pixels per second
     * @param phaseOffsetMs    offset (ms) into the bob cycle, to desynchronise copies
     */
    public Jellyfish(String filename, String attackFilename, int x, double topY,
                     double bottomY, double speedPxPerSec, long phaseOffsetMs) {
        super(filename, attackFilename);
        this.x = x;
        this.topY = topY;
        this.bottomY = bottomY;
        this.speedPxPerSec = Math.max(0, speedPxPerSec);
        this.phaseOffsetMs = phaseOffsetMs;
    }

    /**
     * The current vertical position, a triangle wave between the two limits:
     * it eases down at a steady speed, bounces at the bottom, comes back up,
     * and repeats. A zero-height range pins it at the top.
     *
     * @return the world y of the ink's top edge, in pixels
     */
    @Override
    public double getY() {
        double range = bottomY - topY;
        if (range <= 0) {
            return topY;
        }
        double cycle = 2 * range; // one full down-and-up trip, in pixels
        double elapsedMs = animationElapsedMs() + phaseOffsetMs;
        double travelled = (elapsedMs / 1000.0) * speedPxPerSec; // total px travelled
        double pos = travelled % cycle;                          // px into current trip
        // Triangle wave: 0..range going down, range..0 coming back up
        return (pos <= range) ? (topY + pos) : (topY + (cycle - pos));
    }

    /** The jellyfish never moves horizontally, so its world x is fixed. */
    @Override
    public double getX() {
        return x;
    }
}
