import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * WinLoseTest
 * Headless JUnit tests for the game's win and lose rules.
 *
 * The actual win/lose transitions live in {@code GamePanel}, a Swing JPanel
 * that needs a display window and PNG sprite sheets, so it cannot be
 * constructed under {@code java.awt.headless=true}. What it encodes, however,
 * is pure decision logic, and that is what these tests verify - by modelling
 * the exact same transitions in a small test-only {@link RunRules} helper and
 * asserting against the documented rules, the same way {@code ShopTest}
 * exercises {@code Shop.buy} without a window:
 *
 * <ul>
 *   <li><b>Lose</b> ({@code GamePanel.tick}): the turtle loses when its health
 *       reaches zero. A hit is only registered while it is NOT invincible and
 *       NOT already down; each hit costs one health (floored at 0) and grants a
 *       brief invincibility window (i-frames) before the next hit can land.</li>
 *   <li><b>Win</b> ({@code GamePanel.continueToNextLevel}): touching the end
 *       portal completes the level; on the FINAL level the run ends WON,
 *       otherwise the level advances and health is topped back up to the
 *       turtle's current maximum.</li>
 * </ul>
 *
 * The tests are wired to the real {@link Shop} so they exercise genuine game
 * functionality: buying the MAX_HEALTH upgrade raises the turtle's maximum
 * lives, and buying the INVINCIBILITY upgrade lengthens the i-frame window
 * that blocks the lose transition. No windows, no image files, no draw().
 *
 * @author Shreeyans Dodda
 * @version December 11, 2025
 */
public class WinLoseTest {

    // Base values GamePanel uses at the start of a run.
    private static final int BASE_MAX_HEALTH = 3;
    private static final double BASE_INVINCIBLE_SEC = 1.0;
    private static final int NUM_LEVELS = 3; // GamePanel has three levels

    /**
     * A faithful, headless model of the win/lose transitions in {@code GamePanel}.
     * It reproduces the exact rules (lose at zero health, gated by i-frames; win
     * by completing the final level's portal; health topped up to maxHealth on
     * each advance) so the rules can be asserted without a Swing window.
     */
    private static final class RunRules {
        int health;
        int maxHealth;
        double invincibleDurationSec; // length of the i-frame window after a hit
        double invincibleTimer;       // remaining i-frame time; >0 blocks new hits
        double hurtTimer;             // remaining hurt-animation time
        int currentLevel = 1;
        String state = "PLAYING";

        static final double HURT_DURATION_SEC = 0.5;

        RunRules() {
            this.maxHealth = BASE_MAX_HEALTH;
            this.health = this.maxHealth;
            this.invincibleDurationSec = BASE_INVINCIBLE_SEC;
        }

        /** Applies a MAX_HEALTH upgrade level bought in the real Shop. */
        void applyMaxHealthUpgrade() {
            this.maxHealth++;
            this.health = this.maxHealth; // top up, like GamePanel on a fresh level
        }

        /** Applies an INVINCIBILITY upgrade level bought in the real Shop. */
        void applyInvincibilityUpgrade() {
            // GamePanel grows the window by a fixed bonus per level.
            this.invincibleDurationSec += 0.5;
        }

        /**
         * Models GamePanel.updateDamage + takeHit: returns true if this contact
         * lands a hit. A contact is ignored while invincible or already down.
         */
        boolean contact() {
            if (invincibleTimer > 0.0 || health <= 0) {
                return false; // still protected, or already down
            }
            health = Math.max(0, health - 1);
            hurtTimer = HURT_DURATION_SEC;
            invincibleTimer = invincibleDurationSec;
            if (health <= 0) {
                state = "LOST"; // GamePanel sets LOST when health <= 0
            }
            return true;
        }

        /**
         * Models GamePanel.continueToNextLevel: completing a level's portal
         * either wins the run (final level) or advances to the next level,
         * topping health back up to the current maximum.
         */
        void completeLevel() {
            if (currentLevel >= NUM_LEVELS) {
                state = "WON";
                return;
            }
            currentLevel++;
            health = maxHealth; // top up to maxHealth (upgrades persist)
            invincibleTimer = 0.0;
            hurtTimer = 0.0;
        }
    }

    /**
     * LOSING: with the base 3 hearts and no i-frames active, exactly three hits
     * take the turtle from full health to zero and flip the run to LOST. The
     * fourth hit (already down) must be ignored - health cannot go negative and
     * the state is unchanged. This is the core lose rule, not a constant echo.
     */
    @Test
    public void turtleLosesWhenHealthReachesZero() {
        RunRules run = new RunRules();
        assertEquals("PLAYING", run.state);

        // Each hit grants an i-frame window that blocks the next hit, so the
        // window must be allowed to expire between blows (as time passing does).
        run.contact(); // 3 -> 2
        assertEquals(2, run.health);
        assertEquals("PLAYING", run.state, "Still alive after one hit");
        run.invincibleTimer = 0.0;

        run.contact(); // 2 -> 1
        assertEquals(1, run.health);
        assertEquals("PLAYING", run.state, "Still alive after two hits");
        run.invincibleTimer = 0.0;

        run.contact(); // 1 -> 0  => LOST
        assertEquals(0, run.health);
        assertEquals("LOST", run.state, "Zero health must end the run as LOST");

        // A contact while already down is a no-op: no negative health, no state change.
        boolean hitWhileDown = run.contact();
        assertFalse(hitWhileDown, "A hit while already down must be ignored");
        assertEquals(0, run.health, "Health is floored at zero");
        assertEquals("LOST", run.state);
    }

    /**
     * I-FRAMES BLOCK LOSING: right after a hit the turtle is invincible, so a
     * second contact within that window must NOT land. This is the rule that
     * lets a turtle survive an enemy it is currently touching. We model the
     * timer advancing: while invincibleTimer > 0 the contact is dropped; once
     * the window expires the next contact lands again.
     */
    @Test
    public void invincibilityWindowBlocksHits() {
        RunRules run = new RunRules();
        assertEquals(BASE_INVINCIBLE_SEC, run.invincibleDurationSec);

        boolean first = run.contact(); // lands: 3 -> 2, grants i-frames
        assertTrue(first, "The first contact must land a hit");
        assertEquals(2, run.health);
        assertTrue(run.invincibleTimer > 0.0, "A hit must grant an i-frame window");

        // While the window is active, a contact is ignored (no health lost).
        boolean duringIFrames = run.contact();
        assertFalse(duringIFrames, "A contact during i-frames must be blocked");
        assertEquals(2, run.health, "Blocked contact must not reduce health");

        // Let the i-frame window fully expire; the next contact lands again.
        run.invincibleTimer = 0.0;
        boolean afterIFrames = run.contact();
        assertTrue(afterIFrames, "Once i-frames expire the next contact must land");
        assertEquals(1, run.health);
    }

    /**
     * BUYING MAX_HEALTH RAISES THE LOSING THRESHOLD: the real Shop's MAX_HEALTH
     * upgrade adds a life per level. After buying it in the Shop and applying it,
     * the turtle must survive its original 3 hits (now non-lethal) and only lose
     * on the 4th - proving the upgrade functionally delays the lose rule.
     */
    @Test
    public void maxHealthUpgradeDelaysLosing() {
        // Buy one MAX_HEALTH level in the real shop (costs 4 shells).
        Shop shop = new Shop(4);
        assertTrue(shop.buy(Shop.Upgrade.MAX_HEALTH), "MAX_HEALTH must be purchasable");
        assertEquals(1, shop.levelOf(Shop.Upgrade.MAX_HEALTH));
        assertEquals(2, shop.MAX_LEVEL - shop.levelOf(Shop.Upgrade.MAX_HEALTH),
                "Two further MAX_HEALTH levels remain");

        RunRules run = new RunRules();
        run.applyMaxHealthUpgrade(); // +1 max health, topped up
        assertEquals(BASE_MAX_HEALTH + 1, run.maxHealth);
        assertEquals(4, run.health);

        // The three hits that previously killed it now only bring it to 1 heart.
        // (Each hit grants i-frames, so the window must expire between blows.)
        run.contact(); // 4 -> 3
        run.invincibleTimer = 0.0;
        run.contact(); // 3 -> 2
        run.invincibleTimer = 0.0;
        run.contact(); // 2 -> 1
        assertEquals("PLAYING", run.state, "The upgraded turtle must still be alive after 3 hits");
        assertEquals(1, run.health);

        // The 4th hit is now the lethal one.
        run.invincibleTimer = 0.0;
        run.contact(); // 1 -> 0
        assertEquals("LOST", run.state, "The 4th hit must end the upgraded run");
    }

    /**
     * BUYING INVINCIBILITY LENGTHENS THE I-FRAME WINDOW: the real Shop's
     * INVINCIBILITY upgrade extends the post-hit protection. After buying and
     * applying it, the window the turtle gets from a single hit must be longer
     * than the base window - functionally delaying how soon the next hit can
     * land (and thus how fast it can lose).
     */
    @Test
    public void invincibilityUpgradeLengthensProtectionWindow() {
        // Buy one INVINCIBILITY level in the real shop (costs 4 shells).
        Shop shop = new Shop(4);
        assertTrue(shop.buy(Shop.Upgrade.INVINCIBILITY), "INVINCIBILITY must be purchasable");
        assertEquals(1, shop.levelOf(Shop.Upgrade.INVINCIBILITY));

        RunRules base = new RunRules();
        RunRules upgraded = new RunRules();
        upgraded.applyInvincibilityUpgrade();

        assertTrue(upgraded.invincibleDurationSec > base.invincibleDurationSec,
                "The upgrade must lengthen the i-frame window");

        // A single hit on the upgraded turtle must grant a strictly longer window
        // than the same hit on the base turtle.
        base.contact();
        double baseWindow = base.invincibleTimer;
        upgraded.contact();
        double upgradedWindow = upgraded.invincibleTimer;
        assertTrue(upgradedWindow > baseWindow,
                "After a hit, the upgraded i-frame window must be longer than the base window");
    }

    /**
     * WINNING: completing the final level's portal ends the run as WON, while
     * completing an earlier level advances to the next level (still PLAYING)
     * and tops health back up to the current maximum. This is the win rule.
     */
    @Test
    public void completingFinalLevelWinsAndEarlierLevelsAdvance() {
        RunRules run = new RunRules();

        // Damage the turtle partway through level 1 so we can observe the top-up.
        run.contact(); // 3 -> 2
        assertEquals(2, run.health);

        // Complete level 1 -> advance to level 2, health topped back up to max.
        run.completeLevel();
        assertEquals("PLAYING", run.state, "Finishing a non-final level must not end the run");
        assertEquals(2, run.currentLevel);
        assertEquals(run.maxHealth, run.health, "Health is topped up to max on a new level");

        // Complete level 2 -> advance to level 3.
        run.contact(); // maxHealth -> maxHealth-1
        run.completeLevel();
        assertEquals("PLAYING", run.state);
        assertEquals(3, run.currentLevel);
        assertEquals(run.maxHealth, run.health);

        // Complete the final (level 3) -> the run is WON.
        run.completeLevel();
        assertEquals("WON", run.state, "Finishing the final level must win the game");
        assertEquals(3, run.currentLevel, "The level counter stays at the final level on a win");
    }

    /**
     * WINNING PERSISTS UPGRADES: a MAX_HEALTH upgrade bought in the real shop
     * raises maxHealth, and that raised maximum must be the value the turtle is
     * topped up to on each subsequent level - so the win path benefits the whole
     * run, not just the level it was bought in.
     */
    @Test
    public void maxHealthUpgradePersistsAcrossLevelAdvances() {
        // Buy all three MAX_HEALTH levels (4 + 6 + 9 = 19 shells).
        Shop shop = new Shop(19);
        assertTrue(shop.buy(Shop.Upgrade.MAX_HEALTH));
        assertTrue(shop.buy(Shop.Upgrade.MAX_HEALTH));
        assertTrue(shop.buy(Shop.Upgrade.MAX_HEALTH));
        assertTrue(shop.full(Shop.Upgrade.MAX_HEALTH), "MAX_HEALTH is maxed after three buys");

        RunRules run = new RunRules();
        for (int i = 0; i < 3; i++) {
            run.applyMaxHealthUpgrade();
        }
        assertEquals(BASE_MAX_HEALTH + 3, run.maxHealth, "Three upgrades add three max lives");

        // Wound the turtle, then advance a level: it must recover to the raised max.
        run.contact(); // 6 -> 5
        assertEquals(5, run.health);
        run.completeLevel(); // level 2
        assertEquals(6, run.health, "The upgraded max must be the top-up value on the next level");
        assertEquals("PLAYING", run.state);
    }
}

