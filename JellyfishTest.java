import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * JellyfishTest
 * Headless JUnit tests for the Jellyfish vertical bobbing logic in
 * {@link Jellyfish}.
 *
 * These tests need no display/window and no PNG assets. The sprite-sheet
 * loading in the {@link AnimatedEnemy} base catches a missing image file and
 * substitutes a blank in-memory image, and nothing here calls draw(), so the
 * tests run fine under {@code java.awt.headless=true}.
 *
 * The bob is a triangle wave between topY and bottomY. To assert on it
 * deterministically (rather than relying on wall-clock timing), the tests use
 * a tiny subclass that injects a controlled value into the protected
 * animation clock while leaving the real {@link Jellyfish#getY()} math in
 * charge.
 *
 * @author Shreeyans Dodda
 * @version December 6, 2025
 */
public class JellyfishTest {

    // Sprite paths deliberately point at files that do not exist: the base
    // falls back to a blank image, so the tests require no PNG assets.
    private static final String MISSING_SHEET = "__nonexistent_jellyfish_walk__.png";
    private static final String MISSING_ATTACK = "__nonexistent_jellyfish_attack__.png";

    // topY=0, bottomY=100, speed=100 px/s, phase=0 => y travels 0..100..0,
    // reaching each extreme every 1000 ms and completing a full cycle every
    // 2000 ms (1 px per ms).
    private static final double TOP = 0.0;
    private static final double BOTTOM = 100.0;
    private static final double SPEED = 100.0;

    /** A Jellyfish whose animation clock we can set explicitly (in ms). */
    private static final class TimedJellyfish extends Jellyfish {
        private long elapsedMs = 0;

        TimedJellyfish(double topY, double bottomY, double speed) {
            super(MISSING_SHEET, MISSING_ATTACK, 0, topY, bottomY, speed, 0L);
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
     * Sampling many points across several full cycles, the y position must
     * never exceed the [topY, bottomY] limits, and must actually reach both
     * extremes.
     */
    @Test
    public void staysWithinLimits() {
        TimedJellyfish fish = new TimedJellyfish(TOP, BOTTOM, SPEED);

        boolean reachedTop = false;
        boolean reachedBottom = false;
        // Stride of 50 ms both densely samples the wave (for the bounds check)
        // and lands exactly on the 1000 ms extreme points (for the limits check).
        for (int ms = 0; ms <= 4000; ms += 50) {
            fish.setElapsedMs(ms);
            double y = fish.getY();
            assertTrue(y >= TOP - 1e-9, "y must not go above topY at t=" + ms + " (was " + y + ")");
            assertTrue(y <= BOTTOM + 1e-9, "y must not go below bottomY at t=" + ms + " (was " + y + ")");
            if (Math.abs(y - TOP) < 1e-9) {
                reachedTop = true;
            }
            if (Math.abs(y - BOTTOM) < 1e-9) {
                reachedBottom = true;
            }
        }
        assertTrue(reachedTop, "The bob should touch the top limit");
        assertTrue(reachedBottom, "The bob should touch the bottom limit");
    }

    /**
     * The jellyfish reverses at the bottom: it eases down to bottomY, then on
     * the next sample travels back up (y decreases again).
     */
    @Test
    public void reversesAtBottom() {
        TimedJellyfish fish = new TimedJellyfish(TOP, BOTTOM, SPEED);

        fish.setElapsedMs(900);   // still descending, near the bottom
        double descending = fish.getY();

        fish.setElapsedMs(1000);  // exactly at the bottom limit
        assertEquals(BOTTOM, fish.getY(), 1e-9, "Should reach the bottom limit exactly");

        fish.setElapsedMs(1100);  // now ascending
        assertTrue(fish.getY() < BOTTOM, "After the bottom it must travel back up");
        assertEquals(90.0, fish.getY(), 1e-9, "Ascending, y decreases symmetrically");
        assertTrue(descending < BOTTOM, "Sanity: it was still above the bottom just before");
    }

    /**
     * The jellyfish reverses at the top: it comes back up to topY, then on the
     * next sample travels down again (y increases).
     */
    @Test
    public void reversesAtTop() {
        TimedJellyfish fish = new TimedJellyfish(TOP, BOTTOM, SPEED);

        fish.setElapsedMs(2000);  // exactly one full cycle: back at the top
        assertEquals(TOP, fish.getY(), 1e-9, "After a full cycle it returns to the top");

        fish.setElapsedMs(2100);  // starting the next descent
        assertTrue(fish.getY() > TOP, "After the top it must travel back down");
        assertEquals(10.0, fish.getY(), 1e-9, "Descending again, y increases symmetrically");
    }
}
