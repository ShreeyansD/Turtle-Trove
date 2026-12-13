import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * ReefLayout class
 * Decides where each coral is drawn. It takes only the ink size of every coral
 * (the width/height of the actually-drawn pixels) and produces a deterministic
 * list of placements, so the reef can be tested without any graphics.
 *
 * Rules implemented here:
 *  - corals in a row follow a shuffled rotation of the artwork, so the row is
 *    a mix of shapes and colours and neighbours rarely match;
 *  - neighbours overlap by a controlled fraction of width, which makes the row
 *    read as one continuous reef instead of a picket fence, while the fixed
 *    spacing keeps it tidy rather than noisy;
 *  - bottom corals rest their ink on the bottom edge of the window; top corals
 *    hang with their ink flush against the top edge and are mirrored
 *    vertically.
 *
 * No Swing/AWT imports: the layout is pure arithmetic and fully unit-testable.
 *
 * @author Shreeyans Dodda
 * @version December 6, 2025
 */
public class ReefLayout {

    /** One coral instance in the reef. */
    public static class Placement {
        private final int coralIndex;
        private final int x;
        private final int y;
        private final int drawnWidth;
        private final int drawnHeight;
        private final boolean flipVertical;

        Placement(int coralIndex, int x, int y, int drawnWidth, int drawnHeight,
                  boolean flipVertical) {
            this.coralIndex = coralIndex;
            this.x = x;
            this.y = y;
            this.drawnWidth = drawnWidth;
            this.drawnHeight = drawnHeight;
            this.flipVertical = flipVertical;
        }

        /** Index of the coral artwork (0 is coral_1.png). */
        public int getCoralIndex() {
            return coralIndex;
        }

        /** World x of the top-left corner of the drawn artwork. */
        public int getX() {
            return x;
        }

        /** World y of the top-left corner of the drawn artwork. */
        public int getY() {
            return y;
        }

        public int getDrawnWidth() {
            return drawnWidth;
        }

        public int getDrawnHeight() {
            return drawnHeight;
        }

        /** True when the coral is mirrored top-to-bottom (the ceiling row). */
        public boolean isFlipVertical() {
            return flipVertical;
        }

        @Override
        public String toString() {
            return "coral_" + (coralIndex + 1) + " at (" + x + "," + y + ") "
                    + drawnWidth + "x" + drawnHeight + (flipVertical ? " flipped" : "");
        }
    }

    // Fraction of a coral's width that the next coral overlaps, before jitter
    private static final double OVERLAP_FRACTION = 0.5;
    // Extra randomness on the overlap, as a fraction of width
    private static final double OVERLAP_JITTER = 0.10;
    // Fraction of one draw block the row may start off-screen, so the first
    // coral is not cropped in a way that looks like a mistake
    private static final double EDGE_BLEED_FRACTION = 0.6;

    private final int[] inkWidths;
    private final int[] inkHeights;
    private final int scale;
    private final long seed;

    /**
     * @param inkWidths  ink width of each coral artwork, in source pixels
     * @param inkHeights ink height of each coral artwork, in source pixels
     * @param scale      integer draw scale (5 for this reef)
     * @param seed       generator seed, so a layout is reproducible
     */
    public ReefLayout(int[] inkWidths, int[] inkHeights, int scale, long seed) {
        if (inkWidths.length != inkHeights.length) {
            throw new IllegalArgumentException("need one height per width");
        }
        if (inkWidths.length == 0) {
            throw new IllegalArgumentException("no coral artwork supplied");
        }
        if (scale < 1) {
            throw new IllegalArgumentException("scale must be at least 1");
        }
        this.inkWidths = inkWidths.clone();
        this.inkHeights = inkHeights.clone();
        this.scale = scale;
        this.seed = seed;
    }

    /**
     * Builds one row of corals spanning the full width of the window.
     *
     * @param worldWidth  width of the play area
     * @param worldHeight height of the play area
     * @param hanging     false for the seafloor row (ink rests on the bottom
     *                    edge), true for the ceiling row (ink flush with the
     *                    top edge, mirrored vertically)
     * @return the placements for that row, left to right
     */
    public List<Placement> buildRow(int worldWidth, int worldHeight, boolean hanging) {
        List<Placement> placements = new ArrayList<>();
        Random random = new Random(seed + (hanging ? 104729L : 7919L));

        int[] order = shuffledOrder(random);

        // Start slightly off-screen so the reef runs past both edges
        int x = -random.nextInt(Math.max(1, (int) Math.round(scale * EDGE_BLEED_FRACTION)) + 1);

        int slot = 0;
        int guard = 0;
        int maxPlacements = worldWidth + 1; // cannot need more corals than pixels
        while (x < worldWidth && guard++ < maxPlacements) {
            int index = order[slot % order.length];
            slot++;

            int drawnWidth = inkWidths[index] * scale;
            int drawnHeight = inkHeights[index] * scale;

            // Anchor the ink to the relevant screen edge: the bottom row sits
            // on the floor, the hanging row is flush with the ceiling.
            int y = hanging ? 0 : worldHeight - drawnHeight;

            placements.add(new Placement(index, x, y, drawnWidth, drawnHeight, hanging));

            int overlap = (int) Math.round(
                    drawnWidth * (OVERLAP_FRACTION + random.nextDouble() * OVERLAP_JITTER));
            x += Math.max(scale, drawnWidth - overlap);
        }
        return placements;
    }

    /** Convenience: the seafloor row. */
    public List<Placement> buildFloorRow(int worldWidth, int worldHeight) {
        return buildRow(worldWidth, worldHeight, false);
    }

    /** Convenience: the ceiling row of upside-down corals. */
    public List<Placement> buildCeilingRow(int worldWidth, int worldHeight) {
        return buildRow(worldWidth, worldHeight, true);
    }

    // Fisher-Yates shuffle of the artwork indices
    private int[] shuffledOrder(Random random) {
        int count = inkWidths.length;
        int[] indices = new int[count];
        for (int i = 0; i < count; i++) {
            indices[i] = i;
        }
        for (int i = count - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            int temp = indices[i];
            indices[i] = indices[j];
            indices[j] = temp;
        }
        return indices;
    }

    public int getScale() {
        return scale;
    }

    public long getSeed() {
        return seed;
    }
}
