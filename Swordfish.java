/**
 * Swordfish class
 * A level-1 enemy that patrols the open middle band of water, sliding from the
 * far right of the level to the far left and back again in a continuous
 * triangle wave. It sits at a fixed vertical position (the centre channel
 * between the seafloor and ceiling corals/rocks) so it always swims in the clear
 * lane "in between the rocks and corals".
 *
 * The swordfish is dormant until the player first presses an arrow key: it
 * spawns on the right side and stays parked (and frozen on its first animation
 * frame) until {@link #start()} is called, at which point its motion clock
 * begins and it starts travelling left. From then on it shuttles right-and-left
 * forever, turning around at each end of the level.
 *
 * Like the jellyfish this is a thin {@link AnimatedEnemy} subclass; the sprite
 * loading, hitbox, animation clock and drawing live in the base. Here we add
 * the horizontal patrol, the first-key gate (by overriding the animation clock)
 * and direction-based mirroring so the swordfish always faces the way it swims.
 *
 * @author Shreeyans Dodda
 * @version December 6, 2025
 */
class Swordfish extends AnimatedEnemy {

    // Horizontal travel limits, in world px, of the sprite's left edge.
    private final double leftX;
    private final double rightX;
    // Fixed vertical position of the sprite's top edge (the centre channel)
    private final double y;
    // Constant horizontal drift speed, in pixels per second
    private final double speedPxPerSec;

    // The swordfish stays parked at the right until the first arrow key press
    // calls start(), which arms the motion/animation clock.
    private volatile boolean started = false;
    private volatile long startMs = 0;

    // Optional collision world (corals + rocks). When present, getY() nudges the
    // fish into the nearest clear vertical lane at its current column so it
    // never overlaps solid scenery; when null the fish keeps its fixed lane.
    private final SolidWorld world;
    private final int worldHeight;
    // The avoidance column-scan is cached and only redone when the sprite's left
    // edge moves by a whole pixel (getX changes continuously with the clock).
    private int cachedLeft = Integer.MIN_VALUE;
    private double cachedY;

    /**
     * Fixed-lane constructor: the swordfish swims a single horizontal line and
     * never avoids scenery. Kept for headless tests and simple placements.
     *
     * @param walkFilename     path to the swordfish walk sprite sheet PNG
     * @param attackFilename   path to the swordfish attack sprite sheet PNG
     * @param leftX            world x of the sprite's left edge at its farthest-left point
     * @param rightX           world x of the sprite's left edge at its farthest-right point
     * @param y                fixed world y of the sprite's top edge (the open centre channel)
     * @param speedPxPerSec    constant left/right drift speed, in pixels per second
     */
    public Swordfish(String walkFilename, String attackFilename, double leftX,
                     double rightX, double y, double speedPxPerSec) {
        this(walkFilename, attackFilename, leftX, rightX, y, speedPxPerSec, null, 0);
    }

    /**
     * Collision-aware constructor: the swordfish patrols between {@code leftX}
     * and {@code rightX} but, at each column it occupies, slides up or down into
     * the nearest vertically clear lane so it swims above, below, or between
     * rocks and corals instead of through them.
     *
     * @param walkFilename     path to the swordfish walk sprite sheet PNG
     * @param attackFilename   path to the swordfish attack sprite sheet PNG
     * @param leftX            world x of the sprite's left edge at its farthest-left point
     * @param rightX           world x of the sprite's left edge at its farthest-right point
     * @param y                preferred world y of the sprite's top edge (centre channel)
     * @param speedPxPerSec    constant left/right drift speed, in pixels per second
     * @param world            solid-pixel map of corals/rocks used to steer around
     * @param worldHeight      height in pixels of {@code world}'s play area
     */
    public Swordfish(String walkFilename, String attackFilename, double leftX,
                     double rightX, double y, double speedPxPerSec,
                     SolidWorld world, int worldHeight) {
        super(walkFilename, attackFilename);
        // Normalise so rightX is the larger bound and leftX the smaller one.
        this.leftX = Math.min(leftX, rightX);
        this.rightX = Math.max(leftX, rightX);
        this.y = y;
        this.speedPxPerSec = Math.max(0, speedPxPerSec);
        this.world = world;
        this.worldHeight = worldHeight;
        // The sprite mirrors when it turns around, so keep a symmetric box.
        setMirrorSafeHorizontal(true);
    }

    /**
     * Arm the swordfish: its motion and animation clock starts ticking now and
     * it begins travelling left from the right side. Safe to call repeatedly;
     * only the first call has any effect, so the game can invoke it on every
     * key press.
     */
    public void start() {
        if (!started) {
            started = true;
            startMs = System.currentTimeMillis();
        }
    }

    /**
     * Milliseconds of travel since the swordfish was armed; zero while dormant,
     * so a not-yet-started swordfish is pinned at the right and frozen on frame 0
     * (the base uses this clock for both motion and animation).
     */
    @Override
    protected long animationElapsedMs() {
        return started ? (System.currentTimeMillis() - startMs) : 0L;
    }

    /**
     * The current horizontal position, a triangle wave between the two limits:
     * it leaves the right, eases left at a steady speed, bounces at the far
     * left, comes back to the right, and repeats. Before {@link #start()} it
     * sits parked at the right edge. A zero-width range pins it at the right.
     *
     * @return the world x of the sprite's left edge, in pixels
     */
    @Override
    public double getX() {
        double range = rightX - leftX;
        if (range <= 0) {
            return rightX;
        }
        double cycle = 2 * range; // one full left-and-right trip, in pixels
        double travelled = (animationElapsedMs() / 1000.0) * speedPxPerSec;
        double pos = travelled % cycle; // px into current trip
        // Triangle wave starting on the right: 0..range going left, then back right
        return (pos <= range) ? (rightX - pos) : (leftX + (pos - range));
    }

    /**
     * The swordfish's world y. When a collision map was supplied it is steered
     * into the vertically clear lane nearest its preferred centre line at the
     * column the body currently occupies, so the fish swims above, below, or
     * between rocks and corals rather than through them. With no map (the fixed
     * lane constructor used by headless tests) this is just the fixed {@code y}.
     *
     * @return the world y of the sprite's top edge, in pixels
     */
    @Override
    public double getY() {
        if (world == null || worldHeight <= 0) {
            return y;
        }
        // Recompute only when the body has crossed into a new pixel column; the
        // clock-driven getX() otherwise changes every frame.
        int left = (int) Math.round(getX());
        if (left != cachedLeft) {
            cachedLeft = left;
            cachedY = avoidY(left);
        }
        return cachedY;
    }

    /**
     * Chooses the top-edge y for a sprite whose left edge is at column
     * {@code left}, scanning the body's horizontal span in the collision map for
     * vertically clear lanes and returning the placement of the lane that sits
     * closest to the preferred centre line {@link #y}. If no lane is tall enough
     * to hold the whole body, falls back to {@code y} (the fish overlaps but
     * stays on its patrol line, matching the pre-avoidance behaviour).
     *
     * @param left world x of the sprite's left edge
     * @return the world y of the sprite's top edge
     */
    private double avoidY(int left) {
        int drawn = drawnSize();
        int right = left + drawn - 1;
        int bestTop = -1;
        double bestDist = Double.MAX_VALUE;

        int runStart = -1; // first row of the current clear run, -1 when inside a solid
        for (int row = 0; row <= worldHeight; row++) {
            boolean clear = row < worldHeight && rowIsClear(left, right, row);
            if (clear && runStart < 0) {
                runStart = row;
            } else if (!clear && runStart >= 0) {
                // End of a clear run [runStart, row-1]; try to fit the body in it.
                int lo = runStart;
                int hi = (row - 1) - drawn + 1; // lowest valid top edge in this run
                if (hi >= lo) {
                    int top = clamp(y, lo, hi);
                    double dist = Math.abs(top - y);
                    if (dist < bestDist) {
                        bestDist = dist;
                        bestTop = top;
                    }
                }
                runStart = -1;
            }
        }
        return bestTop < 0 ? y : bestTop;
    }

    /** True when no pixel in row {@code row} across columns [left,right] is solid. */
    private boolean rowIsClear(int left, int right, int row) {
        for (int col = left; col <= right; col++) {
            if (world.isSolid(col, row)) {
                return false;
            }
        }
        return true;
    }

    private static int clamp(double v, int lo, int hi) {
        int iv = (int) Math.round(v);
        return Math.max(lo, Math.min(iv, hi));
    }

    /**
     * True while travelling left (first half of each round trip, and while
     * dormant, poised to begin its leftward run), so the base mirrors the
     * right-facing artwork to match the direction of motion.
     */
    @Override
    protected boolean facingLeft() {
        double range = rightX - leftX;
        if (range <= 0) {
            return true;
        }
        double pos = ((animationElapsedMs() / 1000.0) * speedPxPerSec) % (2 * range);
        return pos <= range;
    }
}
