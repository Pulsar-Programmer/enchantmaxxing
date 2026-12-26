import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

import net.nosam08.enchantmaxxing.emm.slots.RivalNames;
import net.nosam08.enchantmaxxing.emm.slots.Slots;

/** Splitting tangled conflicts into pick-one slots, and naming rivals. */
class SlotsTest {

    /** "abc,cd" makes a, b and c exclude each other, and c and d. Given one way round only. */
    static BiPredicate<String, String> cliques(String sets) {
        return (a, b) -> {
            for (String set : sets.split(",")) {
                int i = set.indexOf(a), j = set.indexOf(b);
                if (i >= 0 && j > i) return true;
            }
            return false;
        };
    }

    private static List<String> split(String items, String conflicts, boolean split) {
        return Slots.of(List.of(items.split("")), cliques(conflicts), split).stream()
            .map(group -> String.join("|", group.stream().map(slot -> String.join("", slot)).toList())).toList();
    }

    @Test
    void whatIsAlreadyOneChoiceStaysWhole() {
        assertEquals(List.of("abc", "d"), split("abcd", "abc", true));
        assertEquals(List.of("abcdefghijklmno"), split("abcdefghijklmno", "abcdefghijklmno", true));
    }

    @Test
    void ridingAlongLikeATridentIsNotSplit() {
        // Riptide refuses Loyalty and Channeling. One row already shows that.
        assertEquals(List.of("lrc"), split("lrc", "lr,rc", true));
    }

    @Test
    void tanglesBecomeSlots() {
        assertEquals(List.of("ab|cd"), split("abcd", "ab,bc,cd", true), "a chain is two choices, not one and two leftovers");
        assertEquals(List.of("abcde|fg|h"), split("abcdefgh", "abcde,fg,ef,ah", true));
        assertEquals(List.of(8), split("abcdefgh", "abcde,fg,ef,ah", false).stream().map(String::length).toList(), "one flat group when off");
    }

    @Test
    void everySlotIsOneChoiceAndLeftoversGoTogether() {
        for (int seed = 0; seed < 60; seed++) {
            var random = new Random(seed);
            int n = 4 + random.nextInt(60);
            double density = 0.02 + random.nextDouble() * 0.4;
            Set<List<Integer>> clashes = new HashSet<>();
            for (int i = 0; i < n; i++) for (int j = i + 1; j < n; j++) if (random.nextDouble() < density) clashes.add(List.of(i, j));
            BiPredicate<Integer, Integer> conflict = (a, b) -> clashes.contains(List.of(a, b));
            var items = IntStream.range(0, n).boxed().toList();

            var groups = Slots.of(items, conflict, true);
            assertEquals(groups, Slots.of(items, conflict, true), "the same every time");
            var all = new ArrayList<Integer>();
            for (var group : groups) {
                var alone = new ArrayList<Integer>();
                for (var slot : group) {
                    all.addAll(slot);
                    if (slot.size() == 1) alone.addAll(slot);
                    if (group.size() > 1) for (int a : slot) for (int b : slot) assertTrue(a >= b || conflict.test(a, b), "one choice");
                }
                for (int a : alone) for (int b : alone) assertFalse(conflict.test(a, b), "leftovers go together");
            }
            assertEquals(items, all.stream().sorted().toList(), "each item once");
        }
    }

    @Test
    void aHugeTangleIsSplitRightAway() {
        // 40 choices of 7 with a conflict from each to the next: far more combinations than atoms in the sun.
        var items = IntStream.range(0, 280).boxed().toList();
        BiPredicate<Integer, Integer> conflict = (a, b) -> a / 7 == b / 7 || a % 7 == 6 && b == a + 1;
        var groups = assertTimeoutPreemptively(java.time.Duration.ofSeconds(5), () -> Slots.of(items, conflict, true));
        assertEquals(1, groups.size());
        assertEquals(40, groups.getFirst().size());
    }

    @Test
    void rivalNamesPutLossesFirstAndStayShort() {
        var rivals = List.of("a", "b", "c", "d", "e", "f", "g");
        assertEquals("f, e, g, a, b +2", RivalNames.of(rivals, r -> r.equals("f"), r -> r.compareTo("e") < 0, r -> r));
        assertEquals("a, b", RivalNames.of(List.of("a", "b"), r -> false, r -> true, r -> r));
    }
}
