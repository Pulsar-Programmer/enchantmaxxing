package net.nosam08.enchantmaxxing.emm.slots;

import java.util.Comparator;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/** Names what an enchantment can't go with, in a line that stays short however many there are. */
public final class RivalNames {

    /** Enough for every vanilla enchantment. */
    static final int SHOWN = 5;

    private RivalNames() {}

    /** Picks that would be lost come first, then rivals from other slots, which can't be seen from where the mouse is. */
    public static <T> String of(List<T> rivals, Predicate<T> picked, Predicate<T> sameSlot, Function<T, String> name) {
        String names = rivals.stream()
            .sorted(Comparator.comparingInt(rival -> picked.test(rival) ? 0 : sameSlot.test(rival) ? 2 : 1))
            .limit(SHOWN).map(name).collect(Collectors.joining(", "));
        return rivals.size() > SHOWN ? names + " +" + (rivals.size() - SHOWN) : names;
    }
}
