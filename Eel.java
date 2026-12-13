/**
 * Eel class
 * A level-2/3 enemy that lurks near the reef (tucked just off the ceiling corals
 * or the floor rocks) and, once the turtle swims within its aggro radius, gives
 * chase and never gives up. It is deliberately slower than the turtle (so an
 * alert player can always outswim it), but because it homes in relentlessly it
 * is dangerous to linger near.
 *
 * Unlike the clock-driven jellyfish and swordfish, a chase needs feedback on the
 * player's live position, so the eel is stateful: {@link GamePanel} calls
 * {@link #update(double, double, double)} every tick with the player's centre and
 * the eel integrates its own motion from there. This class holds only motion/
 * collision logic and is free of Swing/AWT (like {@link Swordfish} and
 * {@link Jellyfish}); all sprite-sheet loading, the idle/walk/attack animation
 * selection and drawing live in the {@link AnimatedEnemy} base, which the eel
 * drives by overriding {@link #showIdle()} and {@link #facingLeft()}.
 *
 * Collision: the eel borrows the swordfish's obstacle-avoidance idea. It chases
 * the player horizontally, but only steps into a column when its body box there
 * is clear of the shared {@link SolidWorld} (the coral/rock/barrier pixel map).
 * When a rock sits directly in the way, instead of grinding into it the eel
 * scans that column for the nearest vertically clear lane (the same row-run
 * search {@link Swordfish} uses) and slides up/down into it, so it rounds the
 * rock above, below, or between obstacles rather than ramming its face. Vertical
 * pursuit fills the gaps when the eel is simply above or below the player. The
 * body box is also clamped to {@code eastLimit} - the column the end barrier
 * occupied - so a chasing eel can never follow the turtle past the barrier line,
 * even after the barrier itself has risen away.
 *
 * @author Shreeyans Dodda
 * @version December 11, 2025
 */
class Eel extends AnimatedEnemy {

    // Current world position of the sprite's top-left corner (px). Stateful,
    // advanced by update() rather than derived from the animation clock.
    private double x;
    private double y;

    // Chase speed in pixels per second. Set by GamePanel to something below the
    // turtle's PLAYER_SPEED so the eel is always outrunnable.
    private final double speedPxPerSec;
    // Multiplier (0..1) applied to vertical (up/down) motion so the eel climbs
    // and descends slower than it swims across. Set per level by GamePanel.
    private final double verticalSpeedFactor;

    // Solid-pixel map (corals + rocks) the eel rounds, plus the vertical play-area
    // height and the hard east bound (max left-edge x) so it cannot pass the
    // barrier line. eastLimit is captured when the level is built, so it stays in
    // force even once the barrier has been cleared from the collision map.
    private final SolidWorld world;
    private final int worldHeight;
    private final double eastLimit;

    // Centre-to-centre distance (px) at which the eel wakes and starts to chase.
    // Once awake it never reverts to idle (no leash): it follows the turtle for the
    // rest of the level, bounded on the east by {@link #eastLimit}.
    private final double aggroRadius;

    // Whether the eel is currently pursuing the turtle (drives idle vs walk,
    // surfaced to the base through showIdle()).
    private boolean chasing = false;
    // True while the body should be drawn mirrored (travelling left).
    private boolean facingLeft = false;

    /**
     * @param walkFilename     path to the eel walk sprite sheet (eel_walk.png)
     * @param attackFilename   path to the eel attack sprite sheet (eel_attack.png)
     * @param idleFilename     path to the eel idle sprite sheet (eel_idle.png)
     * @param startX           world x of the sprite's left edge at its reef post
     * @param startY           world y of the sprite's top edge at its reef post
     *                         (GamePanel passes a position nudged clear of the reef)
     * @param speedPxPerSec    chase speed, in pixels per second (below the turtle's)
     * @param verticalSpeedFactor multiplier (0..1) for vertical motion, so the eel
     *                         closes on the turtle slower up/down than across
     * @param world            solid-pixel map of corals/rocks to round
     * @param worldHeight      height in pixels of the play area
     * @param eastLimit        maximum world x of the sprite's left edge (the barrier
     *                         line minus one body width) so it cannot follow past it
     * @param aggroRadius      centre distance at which the eel begins to chase
     */
    public Eel(String walkFilename, String attackFilename, String idleFilename,
               double startX, double startY, double speedPxPerSec,
               double verticalSpeedFactor,
               SolidWorld world, int worldHeight, double eastLimit,
               double aggroRadius) {
        super(walkFilename, attackFilename, idleFilename);
        int drawn = drawnSize();
        this.world = world;
        this.worldHeight = worldHeight;
        this.eastLimit = Math.max(0, eastLimit);
        this.speedPxPerSec = Math.max(0, speedPxPerSec);
        this.verticalSpeedFactor = clamp(verticalSpeedFactor, 0.0, 1.0);
        this.aggroRadius = Math.max(1, aggroRadius);
        // Keep the spawn inside the bounded play area.
        this.x = clamp(startX, 0, this.eastLimit);
        this.y = clamp(startY, 0, Math.max(0, worldHeight - drawn));
        // The eel mirrors as it turns to chase, so keep a symmetric hitbox.
        setMirrorSafeHorizontal(true);
    }

    /**
     * Advances the eel one tick toward the turtle. If the turtle is within
     * {@code aggroRadius} the eel wakes and pursues it forever (no leash). It steps
     * horizontally toward the player only into clear water; when a rock blocks that
     * step it slides vertically into the nearest clear lane at that column (the
     * swordfish's avoidance trick) so it rounds the obstacle instead of ramming it.
     * The body is kept left of {@code eastLimit} (the barrier line) and inside the
     * play area.
     *
     * @param deltaSeconds  seconds elapsed since the previous tick
     * @param playerCenterX world x of the turtle's centre
     * @param playerCenterY world y of the turtle's centre
     */
    public void update(double deltaSeconds, double playerCenterX, double playerCenterY) {
        int drawn = drawnSize();
        double centerX = x + drawn / 2.0;
        double centerY = y + drawn / 2.0;
        double dist = Math.hypot(playerCenterX - centerX, playerCenterY - centerY);

        // Wake once close and stay awake: there is no give-up radius, so an eel
        // that has noticed the turtle chases it for the rest of the level.
        if (!chasing) {
            if (dist <= aggroRadius) {
                chasing = true;
            } else {
                return;
            }
        }

        double step = speedPxPerSec * deltaSeconds;
        if (step <= 0) {
            return;
        }
        // Up/down motion is throttled by the level's vertical factor so the eel
        // cannot match the turtle's vertical swimming speed.
        double vertStep = step * verticalSpeedFactor;
        double targetLeft = playerCenterX - drawn / 2.0;
        double targetTop = playerCenterY - drawn / 2.0;

        // The per-tick displacement the eel wants: up to the full chase budget
        // horizontally and up to the (throttled) vertical budget toward the
        // turtle's row. When it wants both at once, normalise the combined
        // vector to the chase-speed budget so a diagonal pursuit never exceeds
        // the eel's plain horizontal speed. Without this, an eel above or below
        // the turtle spends its vertical budget on top of a full-speed
        // horizontal one, converging fast enough to appear to keep pace.
        double dx = 0;
        double dy = 0;
        if (targetLeft != x) {
            dx = Math.copySign(Math.min(step, Math.abs(targetLeft - x)), targetLeft - x);
        }
        if (targetTop != y) {
            dy = Math.copySign(Math.min(vertStep, Math.abs(targetTop - y)), targetTop - y);
        }
        if (dx != 0 && dy != 0) {
            double len = Math.hypot(dx, dy);
            if (len > step) {
                dx *= step / len;
                dy *= step / len;
            }
        }

        double beforeX = x;
        boolean slidingAroundRock = false;

        // 1. Horizontal chase: move toward the player's column, but only into a
        //    spot the body can legally occupy.
        if (dx != 0) {
            double nx = x + dx;
            if (!bodyHitsSolid(nx, y)) {
                x = nx;
            } else {
                // Rock directly ahead. Find the nearest vertically clear lane in the
                // column we want to enter and slide toward it, so we climb/descend
                // around the rock rather than pressing into it. (Uses the full
                // vertical budget: rounding a rock is maneuvering, not pursuit, so
                // the eel is not slowed by the diagonal normalisation above.)
                double laneY = avoidY((int) Math.round(nx), y, drawn);
                if (Math.abs(laneY - y) > 0.5) {
                    y = moveToward(y, laneY, vertStep);
                    slidingAroundRock = true;
                }
            }
        }

        // 2. Vertical chase: when not busy rounding a rock, also drift toward the
        //    player's row if that keeps the body clear.
        if (!slidingAroundRock && dy != 0) {
            double ny = y + dy;
            if (Math.abs(ny - y) > 0.5 && !bodyHitsSolid(x, ny)) {
                y = ny;
            }
        }

        // Keep the eel inside the bounded play area: left of the barrier line and
        // within the reef's vertical extent.
        x = clamp(x, 0, eastLimit);
        y = clamp(y, 0, Math.max(0, worldHeight - drawn));

        // Face the direction of ACTUAL horizontal travel so an eel that is sliding
        // vertically around a rock keeps its last heading instead of freezing.
        double netX = x - beforeX;
        if (netX < -1e-3) {
            facingLeft = true;
        } else if (netX > 1e-3) {
            facingLeft = false;
        }
    }

    /**
     * Chooses the top-edge y for a body of {@code drawn} height whose left edge is
     * at column {@code left}, scanning that horizontal span in the collision map for
     * vertically clear lanes and returning the placement closest to {@code preferred}
     * (the eel's current row). If no lane is tall enough to hold the whole body,
     * {@code preferred} is returned unchanged (the caller then simply does not
     * advance into that column). This is the same row-run search {@link Swordfish}
     * uses to avoid scenery.
     *
     * @param left      world x of the sprite's left edge for the column to probe
     * @param preferred the current top-edge y the eel would like to keep
     * @param drawn     the eel's drawn size (its square body extent)
     * @return the world y of the top edge of the nearest clear lane
     */
    private double avoidY(int left, double preferred, int drawn) {
        if (world == null || worldHeight <= 0) {
            return preferred;
        }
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
                    int top = (int) clamp(Math.round(preferred), lo, hi);
                    double dist = Math.abs(top - preferred);
                    if (dist < bestDist) {
                        bestDist = dist;
                        bestTop = top;
                    }
                }
                runStart = -1;
            }
        }
        return bestTop < 0 ? preferred : bestTop;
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

    /** Moves {@code cur} toward {@code goal} by at most {@code maxStep}. */
    private static double moveToward(double cur, double goal, double maxStep) {
        double diff = goal - cur;
        if (Math.abs(diff) <= maxStep) {
            return goal;
        }
        return cur + Math.copySign(maxStep, diff);
    }

    /**
     * True while the eel is not chasing, so the {@link AnimatedEnemy} base plays
     * the idle sheet (eel_idle.png) instead of the walk cycle.
     */
    @Override
    protected boolean showIdle() {
        return !chasing;
    }

    /** True when the visible body box placed with its top-left at (testX,testY) overlaps solids. */
    private boolean bodyHitsSolid(double testX, double testY) {
        if (world == null) {
            return false;
        }
        double[] hb = hitboxAt((int) Math.round(testX), (int) Math.round(testY));
        return world.isAreaSolid(hb[0], hb[1], hb[2], hb[3]);
    }

    @Override
    public double getX() {
        return x;
    }

    @Override
    public double getY() {
        return y;
    }

    @Override
    protected boolean facingLeft() {
        return facingLeft;
    }

    // Damage-box proportions relative to the drawn frame. The eel's visible
    // body is a horizontal ribbon across the middle of the frame, so we make
    // the damage box wide (most of the frame) but only as tall as the ribbon
    // plus a margin. This is tall enough to reliably catch the turtle's centre
    // (the 3px collision hairline never did) without the full-frame box feeling
    // over-generous on side-on misses.
    private static final double DAMAGE_W_RATIO = 0.80;
    private static final double DAMAGE_H_RATIO = 0.45;

    /**
     * Damage hitbox used by {@link GamePanel} when deciding whether the turtle
     * takes a hit. The eel's <em>collision</em> hitbox ({@link #getHitbox()}) is
     * a thin hairline used only so the eel can round rocks; it is far too small
     * to reliably catch the turtle. For damage we use a band centred on the
     * eel's visible body (see the ratio constants above) instead of the full
     * frame, so the turtle is caught head-on but a near side-on miss is not.
     */
    @Override
    public double[] getDamageHitbox() {
        int drawn = drawnSize();
        double w = drawn * DAMAGE_W_RATIO;
        double h = drawn * DAMAGE_H_RATIO;
        double left = getX() + (drawn - w) / 2.0;
        double top = getY() + (drawn - h) / 2.0;
        return new double[] { left, top, w, h };
    }

    /**
     * Nudges the eel's position by ({@code dx},{@code dy}) while keeping the body
     * inside the bounded play area (left of the barrier line and within the reef's
     * vertical extent). Used by {@link GamePanel} to keep a pack of chasing eels
     * from fully merging into one body, which would otherwise leave gaps in their
     * thin hitboxes.
     */
    void nudge(double dx, double dy) {
        int drawn = drawnSize();
        x = clamp(x + dx, 0, eastLimit);
        y = clamp(y + dy, 0, Math.max(0, worldHeight - drawn));
    }

    private static double clamp(double v, double lo, double hi) {
        if (hi < lo) {
            return lo;
        }
        return Math.max(lo, Math.min(v, hi));
    }
}



