/**
 * Shop class
 * A headless (no Swing/AWT) upgrade shop the player can spend seashells at. The
 * shell balance is owned here so it carries across levels automatically; the
 * game simply keeps its single {@code Shop} instance alive for the whole run.
 *
 * Three upgrades are offered, each available in 3 levels. Every level costs
 * more shells than the one before it, and buying all 9 levels across the shop
 * costs exactly 50 shells in total:
 * <ul>
 *   <li>{@link Upgrade#SWIM_SPEED}     - faster swim speed            (3 / 5 / 8 shells)</li>
 *   <li>{@link Upgrade#MAX_HEALTH}     - +1 max health per level      (4 / 6 / 9 shells)</li>
 *   <li>{@link Upgrade#INVINCIBILITY}  - longer invincibility after a hit (4 / 5 / 6 shells)</li>
 * </ul>
 *
 * {@link #buy(Upgrade)} buys the next available level of the upgrade: it
 * succeeds only when the upgrade is not yet maxed and the shell balance covers
 * the price of the next level; on success the cost is subtracted and the
 * upgrade's level is raised by one. Any other call - insufficient shells,
 * already maxed, or an unknown upgrade - leaves the shop unchanged.
 *
 * @author Shreeyans Dodda
 * @version December 11, 2025
 */
public class Shop {

    /** The upgrades the shop offers, each available in 3 levels. */
    public enum Upgrade {
        // Faster swim speed for the turtle.
        SWIM_SPEED,
        // +1 to the turtle's maximum health, per level.
        MAX_HEALTH,
        // Longer invincibility window after taking a hit, per level.
        INVINCIBILITY
    }

    /** How many levels each upgrade can be bought. */
    public static final int MAX_LEVEL = 3;

    // Shell cost of each level, indexed by [upgrade ordinal][level 0..MAX_LEVEL-1].
    // Each row increases, and the grand total of all 9 levels is exactly 50.
    private static final int[][] COSTS = {
            {3, 5, 8},   // SWIM_SPEED    -> 16
            {4, 6, 9},   // MAX_HEALTH    -> 19
            {4, 5, 6},   // INVINCIBILITY -> 15
    };

    // The player's shell balance. Persisted for the whole run, so shells earned
    // on any level remain spendable on later ones.
    private int shells;
    // The current level of each upgrade (0 = none bought, MAX_LEVEL = maxed out).
    private final int[] levels;

    /**
     * Creates an empty shop: no shells and no upgrades purchased.
     */
    public Shop() {
        this(0);
    }

    /**
     * Creates a shop starting with the given shell balance (e.g. restoring a
     * mid-run total) and no upgrades purchased.
     *
     * @param startingShells initial shell balance (clamped to zero if negative)
     */
    public Shop(int startingShells) {
        this.shells = Math.max(0, startingShells);
        this.levels = new int[Upgrade.values().length];
    }

    /**
     * Attempts to buy the next level of the given upgrade. Succeeds only if the
     * upgrade is not already maxed and the shell balance covers the price of the
     * next level. On success the cost is subtracted and the upgrade's level is
     * raised by one; the caller should then apply that level's effect. On failure
     * - not enough shells, already maxed, or an unknown upgrade - nothing changes.
     *
     * @param upgrade the upgrade to purchase the next level of
     * @return true if a level was purchased, false if nothing was bought
     */
    public boolean buy(Upgrade upgrade) {
        if (upgrade == null) {
            return false;
        }
        int index = upgrade.ordinal();
        int level = levels[index];
        if (level >= MAX_LEVEL) {
            return false; // maxed out
        }
        int cost = COSTS[index][level];
        if (shells < cost) {
            return false; // cannot afford the next level: leave the shop untouched
        }
        shells -= cost;
        levels[index] = level + 1;
        return true;
    }

    /**
     * Adds shells to the balance (e.g. after the player collects them).
     *
     * @param amount number of shells gained (ignored if not positive)
     */
    public void addShells(int amount) {
        if (amount > 0) {
            shells += amount;
        }
    }

    /** @return the player's current shell balance */
    public int getShells() {
        return shells;
    }

    /**
     * @param upgrade the upgrade
     * @return the current level bought (0 = none, MAX_LEVEL = maxed out)
     */
    public int levelOf(Upgrade upgrade) {
        return upgrade == null ? 0 : levels[upgrade.ordinal()];
    }

    /**
     * @param upgrade the upgrade
     * @return the shell cost of the next level to buy, or 0 if the upgrade is
     *         already maxed out
     */
    public int nextCostOf(Upgrade upgrade) {
        if (upgrade == null) {
            return 0;
        }
        int index = upgrade.ordinal();
        int level = levels[index];
        if (level >= MAX_LEVEL) {
            return 0;
        }
        return COSTS[index][level];
    }

    /**
     * @param upgrade the upgrade
     * @return true if the upgrade is already maxed out (no further levels to buy)
     */
    public boolean full(Upgrade upgrade) {
        return upgrade != null && levels[upgrade.ordinal()] >= MAX_LEVEL;
    }

    /**
     * @param upgrade the upgrade
     * @return true if at least one level of the upgrade has been purchased
     */
    public boolean isOwned(Upgrade upgrade) {
        return upgrade != null && levels[upgrade.ordinal()] > 0;
    }
}

