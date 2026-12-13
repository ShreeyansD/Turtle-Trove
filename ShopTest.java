import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;


/**
 * ShopTest
 * Headless JUnit tests for the {@link Shop} upgrade/purchase logic.
 *
 * {@link Shop} is free of Swing/AWT and image I/O, so these tests run under
 * {@code java.awt.headless=true} with no windows, PNGs, or calls to draw().
 * Each test exercises real purchasing behavior (the buy() decision, the
 * balance math, and the max-out invariant) rather than reading constants or
 * merely observing getters.
 *
 * The level costs are documented in {@link Shop}: SWIM_SPEED = 3/5/8,
 * MAX_HEALTH = 4/6/9, INVINCIBILITY = 4/5/6 (grand total 50).
 *
 * @author Shreeyans Dodda
 * @version December 11, 2025
 */
public class ShopTest {

    /**
     * A single purchase of an upgrade the player can afford succeeds: it returns
     * true, raises that upgrade's level by exactly one, and debits the balance
     * by the price of the level just bought (the first level of SWIM_SPEED costs 3).
     */
    @Test
    public void affordablePurchaseSucceeds() {
        Shop shop = new Shop(10);

        boolean bought = shop.buy(Shop.Upgrade.SWIM_SPEED);

        assertTrue(bought, "An affordable next level must be purchased");
        assertEquals(1, shop.levelOf(Shop.Upgrade.SWIM_SPEED), "The upgrade's level rises by one");
        assertEquals(7, shop.getShells(), "The balance is debited by the level's price");
    }

    /**
     * Buying the next level of the same upgrade repeatedly steps through its
     * escalating prices (3, then 5, then 8 for SWIM_SPEED). Each purchase must
     * debit the correct next-level cost, and after the third the upgrade is
     * maxed and no further purchase succeeds.
     */
    @Test
    public void repeatedPurchasesEscalateThenMaxOut() {
        Shop shop = new Shop(50);

        assertTrue(shop.buy(Shop.Upgrade.SWIM_SPEED)); // level 1, pays 3  -> 47
        assertEquals(1, shop.levelOf(Shop.Upgrade.SWIM_SPEED));
        assertEquals(47, shop.getShells());

        assertTrue(shop.buy(Shop.Upgrade.SWIM_SPEED)); // level 2, pays 5  -> 42
        assertEquals(2, shop.levelOf(Shop.Upgrade.SWIM_SPEED));
        assertEquals(42, shop.getShells());

        assertTrue(shop.buy(Shop.Upgrade.SWIM_SPEED)); // level 3, pays 8  -> 34
        assertEquals(3, shop.levelOf(Shop.Upgrade.SWIM_SPEED));
        assertEquals(34, shop.getShells());

        // Maxed out: the shop must refuse, leave the level and balance untouched.
        assertFalse(shop.buy(Shop.Upgrade.SWIM_SPEED), "A maxed upgrade cannot be bought again");
        assertEquals(3, shop.levelOf(Shop.Upgrade.SWIM_SPEED), "Level is unchanged when maxed");
        assertEquals(34, shop.getShells(), "Balance is unchanged when maxed");
        assertTrue(shop.full(Shop.Upgrade.SWIM_SPEED), "The upgrade is reported full");
    }

    /**
     * A purchase the player cannot afford (balance below the next level's price)
     * must fail cleanly: it returns false and leaves the shop entirely
     * untouched, so the shells are not lost to a half-applied transaction.
     */
    @Test
    public void unaffordablePurchaseLeavesShopUnchanged() {
        Shop shop = new Shop(4); // 4 < 5, the price of SWIM_SPEED level 2

        shop.buy(Shop.Upgrade.SWIM_SPEED); // affordable: level 1, pays 3 -> 1 shell left

        boolean second = shop.buy(Shop.Upgrade.SWIM_SPEED); // 1 < 5, not affordable

        assertFalse(second, "The second purchase must be refused");
        assertEquals(1, shop.levelOf(Shop.Upgrade.SWIM_SPEED), "Level stays at 1 after the refusal");
        assertEquals(1, shop.getShells(), "The unspent shells are preserved");
        assertFalse(shop.full(Shop.Upgrade.SWIM_SPEED), "The upgrade is not full");
    }

    /**
     * Buying every level of every upgrade (9 purchases total) must succeed and
     * spend exactly the documented grand total of 50 shells, leaving an empty
     * balance with the shop fully maxed. This verifies the whole price table
     * end-to-end rather than a single entry.
     */
    @Test
    public void fullShopCostsExactlyFiftyShells() {
        Shop shop = new Shop(50);

        for (Shop.Upgrade up : Shop.Upgrade.values()) {
            for (int i = 0; i < Shop.MAX_LEVEL; i++) {
                assertTrue(shop.buy(up), "Every level of " + up + " must be purchasable");
            }
        }

        assertEquals(0, shop.getShells(), "All 50 shells are spent after a full buy-out");
        for (Shop.Upgrade up : Shop.Upgrade.values()) {
            assertTrue(shop.full(up), up + " must be maxed after a full buy-out");
            assertEquals(0, shop.nextCostOf(up), "A full upgrade has no next level");
        }
    }
}

