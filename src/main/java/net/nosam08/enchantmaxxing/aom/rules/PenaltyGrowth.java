package net.nosam08.enchantmaxxing.aom.rules;

/** How a work penalty grows with each anvil use. The config screen labels each choice from its name. */
public enum PenaltyGrowth {
    /** Vanilla: {@code 2 * penalty + 1}, so 0, 1, 3, 7, 15 and so on. */
    DOUBLES,
    ADDS_ONE,
    NEVER;

    /** Far above any real penalty, and small enough that adding a few together can't overflow. */
    public static final int MAX = Integer.MAX_VALUE / 4;

    /** The penalty after one more anvil use, stopping at {@link #MAX}. */
    public int next(int penalty) {
        long next = switch (this) {
            case DOUBLES -> 2L * penalty + 1;
            case ADDS_ONE -> penalty + 1L;
            case NEVER -> penalty;
        };
        return (int) Math.min(next, MAX);
    }
}
