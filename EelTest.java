import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.GraphicsEnvironment;
import java.awt.HeadlessException;

/**
 * EelTest
 * Headless JUnit tests for the stateful chase logic in {@link Eel}.
 *
 * Unlike the clock-driven jellyfish and swordfish, an eel integrates its own
 * motion from {@link Eel#update(double, double, double)} each tick, so these
 * tests drive it directly with a controlled player position and a fixed
 * time-step (no wall-clock dependence). The {@code SolidWorld} is passed as
 * {@code null}, which the eel explicitly supports: with no rocks/coral its
 * steering reduces to pure pursuit, and its spawn clamping still runs, so the
 * chase behavior under test is exactly what {@link Eel} does in open water.
 *
 * No display, PNG asset, or {@code draw()} call is needed: the {@link
 * AnimatedEnemy} base substitutes a blank in-memory image for the missing
 * sprite sheets, and the idle/walk state is asserted through the package-
 * private {@code showIdle()} rather than through any rendering. The tests live
 * in the default package (the same folder as Eel) so they can read those
 * package-private hooks, mirroring {@code SwordfishTest} and {@code
 * JellyfishTest}.
 *
 * The eel is drawn at {@code FRAME_SIZE * SCALE} = 48 * 3 = 144 px; its
 * centre is therefore 72 px from its top-left corner.
 *
 * @author Shreeyans Dodda
 * @version December 11, 2025
 */
public class EelTest {

    // Sprite paths deliberately point at files that do not exist: the base
    // falls back to a blank image, so the tests require no PNG assets.
    private static final String MISSING_WALK = "__nonexistent_eel_walk__.png";
    private static final String MISSING_ATTACK = "__nonexistent_eel_attack__.png";
    private static final String MISSING_IDLE = "__nonexistent_eel_idle__.png";

    private static final double DRAWN = 144.0; // FRAME_SIZE (48) * SCALE (3)
    private static final double HALF = DRAWN / 2.0; // centre offset = 72
    private static final double SPEED = 100.0; // px per second
    private static final double DT = 0.1; // 100 ms tick => a 10 px step per call
    private static final double WORLD_H = 2000.0;
    private static final double EAST = 10000.0; // a far bound the eel never reaches here
    private static final double AGGRO = 320.0;
    private static final double EPS = 1e-6;

    private static Eel newEel(double startX, double startY) {
        return new Eel(MISSING_WALK, MISSING_ATTACK, MISSING_IDLE,
                startX, startY, SPEED, 1.0, null, (int) WORLD_H, EAST, AGGRO);
    }

    /** True when the JVM is running headless (no display). */
    private static boolean isHeadless() {
        try {
            return GraphicsEnvironment.isHeadless();
        } catch (HeadlessException e) {
            return true;
        }
    }

    /**
     * A dormant eel (player beyond its aggro radius) must not wake or move:
     * its position stays exactly where it spawned and it keeps reporting its
     * idle (lurking) state, even across many ticks.
     */
    @Test
    public void staysDormantUntilPlayerNearby() {
        Eel eel = newEel(0, 0); // centre at (72, 72)
        double px = 1000; // player centre: hypot(928, 928) ~ 1312 > aggro 320
        double py = 1000;

        assertTrue(eel.showIdle(), "A fresh eel must be idle before it wakes");
        double x0 = eel.getX();
        double y0 = eel.getY();

        for (int i = 0; i < 50; i++) {
            eel.update(DT, px, py);
        }
        assertEquals(x0, eel.getX(), EPS, "A dormant eel must not move horizontally");
        assertEquals(y0, eel.getY(), EPS, "A dormant eel must not move vertically");
        assertTrue(eel.showIdle(), "The eel must stay idle while the player is far away");
    }

    /**
     * When the turtle enters the aggro radius the eel wakes and begins to
     * pursue: it leaves its post and its position moves toward the player on
     * every tick, and it stops reporting the idle (lurking) state.
     */
    @Test
    public void wakesAndChasesWhenPlayerNearby() {
        Eel eel = newEel(0, 0); // centre (72, 72); a player at (200,200) is ~181 px away
        double px = 200;
        double py = 200;

        // A freshly constructed eel is still dormant: the wake only happens
        // inside update() once dist <= aggroRadius. Assert that precondition first.
        assertTrue(eel.showIdle(), "A new eel is idle before it is ticked");

        double startX = eel.getX();
        double startY = eel.getY();
        for (int i = 0; i < 20; i++) {
            eel.update(DT, px, py);
        }

        // It moved off its post and in the player's direction (right and down).
        assertTrue(eel.getX() > startX + EPS, "The eel swims toward the player's column");
        assertTrue(eel.getY() > startY + EPS, "The eel swims toward the player's row");
        // Each step is ~10 px of pursuit, so 20 ticks travel well over 100 px.
        double totalTravel = (eel.getX() - startX) + (eel.getY() - startY);
        assertTrue(totalTravel > 100.0, "The eel covers real ground while chasing");
        assertFalse(eel.showIdle(), "A pursuing eel must not report idle");
    }

    /**
     * The eel homes in on the player: over a run of ticks while chasing, the
     * distance between the eel's centre and the (stationary) player's centre
     * must shrink dramatically - the eel converges on the turtle. (It steps in
     * discrete ~10px increments, so the gap can micro-oscillate once adjacent;
     * the meaningful contract is net convergence to the player, not strict
     * per-tick monotonicity.)
     */
    @Test
    public void closesDistanceToPlayerWhileChasing() {
        Eel eel = newEel(0, 0); // centre (72, 72)
        // Player must start INSIDE the 320px aggro radius or the eel is still
        // dormant on tick 0 and never closes distance. (200,200) => dist ~181.
        double px = 200;
        double py = 200;

        double startDist = Math.hypot(px - (eel.getX() + HALF), py - (eel.getY() + HALF));

        for (int i = 0; i < 40; i++) {
            eel.update(DT, px, py);
        }

        double endDist = Math.hypot(px - (eel.getX() + HALF), py - (eel.getY() + HALF));

        // It must have closed most of the initial gap (converged on the player)...
        assertTrue(endDist < startDist * 0.25,
                "The eel must converge on the player (start " + startDist + " -> end " + endDist + ")");
        // ...and end up adjacent to it, well inside the aggro radius.
        assertTrue(endDist < AGGRO, "The eel must close all the way to the player");
        // And it is still actively pursuing, not back to idle.
        assertFalse(eel.showIdle(), "The eel must still be chasing after converging");
    }

    /**
     * The eel mirrors to face its direction of travel: chasing a player to its
     * right it faces right (not mirrored), and chasing a player to its left it
     * faces left (mirrored). The facing is asserted through the package-private
     * facingLeft() hook, which the base uses to mirror the drawn sprite.
     */
    @Test
    public void facingFlipsWithTravelDirection() {
        // Chasing rightward: eel centre at (72, 72); a player at (300, 72) is
        // 228px away, inside the 320px aggro radius, same row -> travels right.
        Eel right = newEel(0, 0);
        for (int i = 0; i < 10; i++) {
            right.update(DT, 300.0, 72.0);
        }
        assertTrue(right.getX() > 0, "The eel must travel rightward to reach that player");
        assertFalse(right.facingLeft(), "Facing right while chasing a player to its right");

        // Chasing leftward: eel centre at (1072, 72); a player at (850, 72) is
        // 222px away, inside aggro, same row -> travels left.
        Eel left = newEel(1000, 0);
        for (int i = 0; i < 10; i++) {
            left.update(DT, 850.0, 72.0);
        }
        assertTrue(left.getX() < 1000, "The eel must travel leftward to reach that player");
        assertTrue(left.facingLeft(), "Facing left while chasing a player to its left");
    }

}

