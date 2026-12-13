import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * SwordfishTest
 * Headless JUnit tests for the Swordfish patrol logic in {@link Swordfish}.
 *
 * These tests need no display/window and no PNG assets. The sprite-sheet
 * loading in the {@link AnimatedEnemy} base catches a missing image file and
 * substitutes a blank in-memory image, and nothing here calls draw(), so the
 * tests run fine under {@code java.awt.headless=true}.
 *
 * To test the motion deterministically (rather than depending on wall-clock
 * timing), most cases use a tiny subclass that injects a controlled value into
 * the protected animation clock while leaving the real
 * {@link Swordfish#getX()} triangle-wave math in charge. The one exception is
 * the "does not move before start()" case, which uses a real Swordfish so the
 * actual {@link Swordfish#start()} gate is exercised.
 *
 * @author Shreeyans Dodda
 * @version December 6, 2025
 */
public class SwordfishTest {

    // Sprite paths deliberately point at files that do not exist: the base
    // falls back to a blank image, so the tests require no PNG assets.
    private static final String MISSING_SHEET = "__nonexistent_swordfish_walk__.png";
    private static final String MISSING_ATTACK = "__nonexistent_swordfish_attack__.png";

    /** A Swordfish whose animation clock we can set explicitly (in ms). */
    private static final class TimedSwordfish extends Swordfish {
        private long elapsedMs = 0;

        TimedSwordfish(double leftX, double rightX, double y, double speed) {
            super(MISSING_SHEET, MISSING_ATTACK, leftX, rightX, y, speed);
        }

        void setElapsedMs(long ms) {
            this.elapsedMs = ms;
        }

        @Override
        protected long animationElapsedMs() {
            return elapsedMs;
        }
    }

    /**
     * A real (non-overridden) Swordfish must stay parked at its right edge
     * until {@link Swordfish#start()} is called: its motion clock reads zero
     * while dormant, so getX() never changes, no matter how much real time
     * elapses.
     */
    @Test
    public void doesNotMoveBeforeStart() throws InterruptedException {
        // leftX=0, rightX=100; a dormant swordfish is pinned at rightX=100.
        Swordfish fish = new Swordfish(MISSING_SHEET, MISSING_ATTACK, 0, 100, 50, 200);

        double before = fish.getX();
        assertEquals(100.0, before, 1e-9, "Dormant swordfish should sit at the right edge");

        // Let real wall-clock time pass; still dormant, so it must not move.
        Thread.sleep(80);
        double after = fish.getX();
        assertEquals(before, after, 1e-9,
                "Swordfish must not move until start() is called");
    }

    /**
     * Once started, the swordfish travels left: getX() strictly decreases as
     * the elapsed clock advances through the first half of the round trip, and
     * it reports facing left.
     */
    @Test
    public void movesLeftAfterStart() {
        // range = rightX - leftX = 100, speed = 100 px/s => 1 px/ms.
        TimedSwordfish fish = new TimedSwordfish(0, 100, 50, 100);

        fish.setElapsedMs(0);
        double x0 = fish.getX();
        fish.setElapsedMs(250);
        double x250 = fish.getX();
        fish.setElapsedMs(500);
        double x500 = fish.getX();

        assertEquals(100.0, x0, 1e-9, "At t=0 it is at the right edge");
        assertTrue(x250 < x0, "After moving, x must decrease (travel left)");
        assertTrue(x500 < x250, "x keeps decreasing while travelling left");
        assertEquals(75.0, x250, 1e-9, "Leftward travel is linear in elapsed time");
    }

    /**
     * The swordfish reverses at the far left: getX() reaches the left limit at
     * the bottom of its travel and then increases again (turning around), with
     * its facing flipping from left to right across that turn.
     */
    @Test
    public void reversesAtFarLeft() {
        // leftX=0, rightX=100, speed=100 => reaches leftX exactly at 1000 ms.
        TimedSwordfish fish = new TimedSwordfish(0, 100, 50, 100);

        fish.setElapsedMs(1000);
        assertEquals(0.0, fish.getX(), 1e-9, "Should reach the far-left limit exactly");

        fish.setElapsedMs(1200);
        assertTrue(fish.getX() > 0.0, "After the left limit it must travel back right");
        assertEquals(20.0, fish.getX(), 1e-9, "Coming back right, x increases symmetrically");
    }

    /**
     * The facing flag flips at the turn-around: facing left on the outbound
     * leg, facing right on the return leg. (The test is in the same package as
     * Swordfish, so it can read the protected facingLeft() directly.)
     */
    @Test
    public void facingFollowsDirection() {
        TimedSwordfish fish = new TimedSwordfish(0, 100, 50, 100);

        fish.setElapsedMs(500);   // outbound, travelling left
        assertTrue(fish.facingLeft(), "Should face left while travelling left");

        fish.setElapsedMs(1500);  // return leg, travelling right
        assertTrue(!fish.facingLeft(), "Should face right while travelling right");
    }
}
