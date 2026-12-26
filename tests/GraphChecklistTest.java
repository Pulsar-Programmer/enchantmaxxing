import static org.junit.jupiter.api.Assertions.*;

import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import net.nosam08.enchantmaxxing.aom.graph.AnvilPlan;
import net.nosam08.enchantmaxxing.labs.GraphChecklist;

/** Which parts of the order graph gray out as whole groups with Labs "Inline". */
class GraphChecklistTest {

    private static final AnvilPlan PLAN = AnvilPlan.parse("((OBJ,a;1),(b;1,c;1))", 0, token -> 1);

    /** Finished nodes, each named by its ingredients, once these books are ticked. */
    private static Set<String> finished(String... ticked) {
        var books = PLAN.leaves.stream().filter(leaf -> !leaf.holds_object).collect(Collectors.toSet());
        var done = books.stream().filter(leaf -> Set.of(ticked).contains(leaf.token.split(";")[0])).collect(Collectors.toSet());
        return GraphChecklist.finished(PLAN.root, books, done).stream()
            .map(node -> node.leaves().stream().map(leaf -> leaf.token.split(";")[0]).collect(Collectors.joining("+")))
            .collect(Collectors.toSet());
    }

    @Test
    void a_group_is_finished_once_all_its_books_are() {
        assertEquals(Set.of(), finished());
        assertEquals(Set.of(), finished("b"));
        assertEquals(Set.of("b+c", "b", "c"), finished("b", "c"));
    }

    @Test
    void one_book_is_not_a_group() {
        assertEquals(Set.of(), finished("a"));
    }

    @Test
    void everything_is_finished_with_every_book() {
        assertEquals(Set.of("OBJ+a+b+c", "OBJ+a", "OBJ", "a", "b+c", "b", "c"), finished("a", "b", "c"));
    }
}
