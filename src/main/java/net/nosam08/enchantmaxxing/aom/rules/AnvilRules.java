package net.nosam08.enchantmaxxing.aom.rules;

/**
 * The rules an anvil follows. No Minecraft classes here, so it can be tested on its own.
 *
 * @param limit a step costing this many levels or more is Too Expensive; 0 means there is no limit
 * @param growth how the work penalty grows with each anvil use
 */
public record AnvilRules(int limit, PenaltyGrowth growth) {

    public static final AnvilRules VANILLA = new AnvilRules(40, PenaltyGrowth.DOUBLES);

    /** Whether the anvil refuses a single step of this many levels. */
    public boolean too_expensive(long levels) {
        return limit > 0 && levels >= limit;
    }

    /** The work penalty of what comes out of combining two items with these penalties. */
    public int next(int left, int right) {
        return growth.next(Math.max(left, right));
    }

    public AnvilRules without_limit() {
        return new AnvilRules(0, growth);
    }

    /** Short, stable text for cache keys and saved tasks, such as {@code 40/DOUBLES}. */
    public String key() {
        return limit + "/" + growth.name();
    }
}
