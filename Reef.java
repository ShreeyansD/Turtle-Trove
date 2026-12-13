import java.util.ArrayList;
import java.util.List;

/**
 * Reef class
 * Owns the coral artwork and turns a ReefLayout into drawable Corals plus the
 * pixel-accurate CollisionMap that the turtle bumps into.
 *
 * The PNGs are decoded once at construction. Rebuilding after a window resize
 * only re-runs the cheap layout maths and re-rasterizes the masks, so it costs
 * no disk access and no image decoding.
 *
 * @author Shreeyans Dodda
 * @version December 6, 2025
 */
class Reef {

    /** Draw scale for all coral artwork (5x, matching the pixel-art look). */
    static final int SCALE = 6;
    /** Number of coral files: coral_1.png ... coral_15.png. */
    static final int CORAL_COUNT = 15;

    private final List<CoralArt> arts;
    private final ReefLayout layout;

    // Level-1 rock artwork and its Swing-free placement rules
    private final List<RockArt> rockArts;
    private final RockLayout rockLayout;
    // How far the coral rows intrude from each edge, so rocks reserve a gap
    private int coralIntrusion;

    // Current placements, rebuilt whenever the window size changes
    private final List<Coral> corals = new ArrayList<>();
    private final List<Rock> rocks = new ArrayList<>();
    private CollisionMap collisionMap;

    /**
     * Loads every coral and rock file once.
     *
     * @param seed layout seed, so the reef and rocks are the same every run
     */
    public Reef(long seed) {
        arts = CoralArt.loadAll(CORAL_COUNT);
        layout = new ReefLayout(CoralArt.inkWidths(arts), CoralArt.inkHeights(arts),
                SCALE, seed);
        rockArts = RockArt.loadAll();
        rockLayout = new RockLayout(RockArt.inkWidths(rockArts),
                RockArt.inkHeights(rockArts), seed);
    }

    /**
     * Recomputes the reef and rocks for a new level size and re-rasterizes the
     * collision map. Safe to call on every resize.
     *
     * @param width        level width in pixels (the turtle swims across all of it)
     * @param height       play-area height in pixels
     * @param turtleClearance vertical room the turtle's collision box needs to
     *                     slip past a rock, in pixels (its real hitbox, not the
     *                     whole sprite frame)
     */
    public void rebuild(int width, int height, int turtleClearance) {
        if (collisionMap == null || collisionMap.getWidth() != width
                || collisionMap.getHeight() != height) {
            collisionMap = new CollisionMap(width, height);
        } else {
            collisionMap.clear();
        }

        corals.clear();
        rocks.clear();

        addRow(layout.buildFloorRow(width, height), false);
        addRow(layout.buildCeilingRow(width, height), true);

        // Coral intrusions reserve part of the vertical span so rocks leave a
        // guaranteed swim-through gap even at the tallest scale.
        coralIntrusion = Math.max(maxReefHeight(), 0);
        addRocks(rockLayout.buildRocks(width, height, turtleClearance, coralIntrusion));
    }

    /** Tallest coral ink height currently placed, in screen pixels. */
    private int maxReefHeight() {
        int tallest = 0;
        for (Coral c : corals) {
            tallest = Math.max(tallest, c.getDrawnHeight());
        }
        return tallest;
    }

    // Turns placements into sprites and stamps their opaque pixels into the map
    private void addRow(List<ReefLayout.Placement> row, boolean hanging) {
        for (ReefLayout.Placement p : row) {
            CoralArt art = arts.get(p.getCoralIndex());
            Coral coral = new Coral(art, p.getX(), p.getY(), SCALE, hanging);
            corals.add(coral);
            collisionMap.addMask(art.getInkMask(), p.getX(), p.getY(), SCALE, hanging);
        }
    }

    // Builds each rock at its own scale and stamps its ink into the same map
    private void addRocks(List<RockLayout.RockPlacement> row) {
        for (RockLayout.RockPlacement p : row) {
            RockArt art = rockArts.get(p.getRockIndex());
            Rock rock = new Rock(art, p.getX(), p.getY(), p.getScale(), p.isFlipVertical());
            rocks.add(rock);
            collisionMap.addMask(art.getInkMask(), p.getX(), p.getY(),
                    p.getScale(), p.isFlipVertical());
        }
    }

    /** The corals to draw, bottom row and ceiling row together. */
    public List<Coral> getCorals() {
        return corals;
    }

    /** The rocks to draw, rising from the floor and hanging from the ceiling. */
    public List<Rock> getRocks() {
        return rocks;
    }

    /** The blocked pixels produced by the current layout. */
    public CollisionMap getCollisionMap() {
        return collisionMap;
    }

    /**
     * How far the coral rows intrude from each horizontal edge, in screen
     * pixels. Useful for reserving the open middle band of the level (for
     * example, to place enemies that should sit in clear water).
     */
    public int getReefIntrusion() {
        return coralIntrusion;
    }
}
