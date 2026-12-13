import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * RockLayout class
 * Decides where the level-1 rocks go, with no Swing/AWT imports so it can be
 * unit tested directly (the same idea as {@link ReefLayout}).
 *
 * Rules implemented here:
 *  - there are two rock artworks (a pointed spike and a blocky pillar); the
 *    two are mixed and alternate along the level;
 *  - some rocks rise from the bottom reef (drawn normally, ink resting on the
 *    floor) and some hang from the top reef (the same artwork mirrored
 *    vertically, ink flush with the ceiling); both rock types appear on both
 *    sides, so the turtle must weave above, below and between them;
 *  - each rock gets its own integer scale around a base of about 6x, so some
 *    rocks are taller than others;
 *  - a guaranteed vertical gap: because rocks alternate sides and are spaced
 *    apart horizontally, any single column is blocked from at most one side by
 *    a rock. The free corridor there is therefore the world height minus that
 *    rock's height minus the coral row intruding from the opposite edge. The
 *    scale is clamped so that corridor is always at least the turtle's height
 *    plus a few extra pixels, letting the turtle swim through the whole level.
 *
 * @author Shreeyans Dodda
 * @version December 6, 2025
 */
public class RockLayout {

    /** One placed rock in the level. */
    public static class RockPlacement {
        private final int rockIndex;
        private final int x;
        private final int y;
        private final int scale;
        private final int drawnWidth;
        private final int drawnHeight;
        private final boolean flipVertical;

        RockPlacement(int rockIndex, int x, int y, int scale, int drawnWidth,
                      int drawnHeight, boolean flipVertical) {
            this.rockIndex = rockIndex;
            this.x = x;
            this.y = y;
            this.scale = scale;
            this.drawnWidth = drawnWidth;
            this.drawnHeight = drawnHeight;
            this.flipVertical = flipVertical;
        }

        /** Index of the rock artwork (0 is rock_1.png). */
        public int getRockIndex() {
            return rockIndex;
        }

        /** World x of the top-left corner of the drawn ink. */
        public int getX() {
            return x;
        }

        /** World y of the top-left corner of the drawn ink. */
        public int getY() {
            return y;
        }

        /** Integer draw scale of this individual rock. */
        public int getScale() {
            return scale;
        }

        public int getDrawnWidth() {
            return drawnWidth;
        }

        public int getDrawnHeight() {
            return drawnHeight;
        }

        /** True when the rock hangs from the ceiling (mirrored vertically). */
        public boolean isFlipVertical() {
            return flipVertical;
        }

        @Override
        public String toString() {
            return "rock_" + (rockIndex + 1) + " at (" + x + "," + y + ") scale " + scale
                    + " " + drawnWidth + "x" + drawnHeight + (flipVertical ? " hanging" : " rising");
        }
    }

    /** Nominal draw scale for rocks (about 6x). */
    static final int BASE_SCALE = 6;
    /** Rocks vary between these scales so some are taller than others. */
    static final int MIN_SCALE = 18;
    static final int MAX_SCALE = 27;
    /** Extra clearance, beyond the turtle's height, required in every corridor. */
    static final int GAP_EXCESS_PX = 40;
    /** Horizontal gap range between neighbouring rocks, in screen pixels. */
    static final int MIN_H_GAP = 150;
    static final int MAX_H_GAP = 330;
    /** Leave the start of the level clear so the turtle never spawns on a rock. */
    static final int START_CLEAR_PX = 450;
    /** Cap on how many rocks in a row may share a type or hang from one side. */
    static final int MAX_CONSECUTIVE = 2;

    private final int[] inkWidths;
    private final int[] inkHeights;
    private final long seed;

    /**
     * @param inkWidths  ink width of each rock artwork, in source pixels
     * @param inkHeights ink height of each rock artwork, in source pixels
     * @param seed       generator seed, so the rock field is reproducible
     */
    public RockLayout(int[] inkWidths, int[] inkHeights, long seed) {
        if (inkWidths.length != inkHeights.length) {
            throw new IllegalArgumentException("need one height per width");
        }
        if (inkWidths.length < 2) {
            throw new IllegalArgumentException("level 1 needs at least two rock types");
        }
        this.inkWidths = inkWidths.clone();
        this.inkHeights = inkHeights.clone();
        this.seed = seed;
    }

    /**
     * Builds the row of rocks spread across the whole level.
     *
     * @param worldWidth  level width in pixels
     * @param worldHeight window height in pixels
     * @param turtleHeight vertical room the turtle needs, in pixels
     * @param edgeHeight  how far the coral rows intrude from each edge, in
     *                    pixels; reserved so a rock and an opposite reef row
     *                    together still leave a swim-through gap
     * @return the rock placements, left to right
     */
    public List<RockPlacement> buildRocks(int worldWidth, int worldHeight,
                                          int turtleHeight, int edgeHeight) {
        List<RockPlacement> placements = new ArrayList<>();
        Random random = new Random(seed + 6151L);

        int clearance = Math.max(1, turtleHeight + GAP_EXCESS_PX);
        // The tallest rock allowed so a column's free band still fits the
        // turtle plus the margin, once the opposite reef edge is subtracted.
        int maxRockHeight = worldHeight - clearance - edgeHeight;
        if (maxRockHeight < BASE_SCALE) {
            return placements; // not enough vertical room for any rock
        }

        int x = START_CLEAR_PX;
        int guard = 0;
        int maxRocks = worldWidth + 1;

        // Remember the last picks so we can break up runs: each rock's type and
        // side are chosen at random from the seeded generator, but never repeat
        // the same type or the same side more than MAX_CONSECUTIVE times in a
        // row, so the layout varies without obvious repetition.
        int lastType = -1;
        int typeRun = 0;
        boolean lastHanging = false;
        int hangRun = 0;

        while (x < worldWidth && guard++ < maxRocks) {
            int rockType = random.nextInt(inkWidths.length);
            // Force a different artwork if one has already run too long.
            if (rockType == lastType && typeRun >= MAX_CONSECUTIVE) {
                rockType = (rockType + 1 + random.nextInt(inkWidths.length - 1))
                        % inkWidths.length;
            }
            boolean hanging = random.nextBoolean();
            // Flip sides when one side has already run too long, so the turtle
            // keeps getting open channels above, below and between the rocks.
            if (hanging == lastHanging && hangRun >= MAX_CONSECUTIVE) {
                hanging = !hanging;
            }

            typeRun = (rockType == lastType) ? typeRun + 1 : 1;
            lastType = rockType;
            hangRun = (hanging == lastHanging) ? hangRun + 1 : 1;
            lastHanging = hanging;

            int inkW = inkWidths[rockType];
            int inkH = inkHeights[rockType];

            int scale = MIN_SCALE + random.nextInt(MAX_SCALE - MIN_SCALE + 1);
            // Clamp the per-rock scale so this rock keeps the guaranteed gap.
            int tallestSafeScale = maxRockHeight / Math.max(1, inkH);
            scale = Math.min(scale, tallestSafeScale);
            scale = Math.max(1, scale);

            int drawnWidth = inkW * scale;
            int drawnHeight = inkH * scale;
            int y = hanging ? 0 : worldHeight - drawnHeight;

            placements.add(new RockPlacement(rockType, x, y, scale, drawnWidth,
                    drawnHeight, hanging));

            int gap = MIN_H_GAP + random.nextInt(MAX_H_GAP - MIN_H_GAP + 1);
            x += drawnWidth + gap;
        }
        return placements;
    }

    public long getSeed() {
        return seed;
    }
}
