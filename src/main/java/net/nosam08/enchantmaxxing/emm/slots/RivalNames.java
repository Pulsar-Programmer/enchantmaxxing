package net.nosam08.enchantmaxxing.emm.slots;

import java.util.Comparator;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/** Names what an enchantment can't go with, in a line that stays short however many there are. */
public final class RivalNames {

    /** Enough for every vanilla enchantment. */
    static final int ALL = 5;
    /** How many to name of a longer list. */
    static final int FIRST = 3;

    private RivalNames() {}

    /** Picks that would be lost come first, then rivals from other slots, which can't be seen from where the mouse is. */
    public static <T> String of(List<T> rivals, Predicate<T> picked, Predicate<T> sameSlot, Function<T, String> name) {
        int shown = rivals.size() > ALL ? FIRST : rivals.size();
        String names = rivals.stream()
            .sorted(Comparator.comparingInt(rival -> picked.test(rival) ? 0 : sameSlot.test(rival) ? 2 : 1))
            .limit(shown).map(name).collect(Collectors.joining(", "));
        return rivals.size() > shown ? names + " +" + (rivals.size() - shown) : names;
    }
}
