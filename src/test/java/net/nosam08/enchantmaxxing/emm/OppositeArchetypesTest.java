package net.nosam08.enchantmaxxing.emm;

import static net.nosam08.enchantmaxxing.testutil.Buckets.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

import net.minecraft.world.item.enchantment.Enchantment;
import net.nosam08.enchantmaxxing.Tuple;
import net.nosam08.enchantmaxxing.emm.ds.ArchetypesInsert;
import net.nosam08.enchantmaxxing.emm.ds.BucketGroup;
import net.nosam08.enchantmaxxing.emm.ds.ComparePool;

/**
 * The menu-building pipeline: ArchetypesInsert -> stc (group enchantments that interact) ->
 * opposite_archetypes (buckets of enchantments that can go together) -> afterfuse (menu rows).
 *
 * Enchantments are letters; "exclusive" pairs are what vanilla calls exclusive sets.
 */
class OppositeArchetypesTest {

    // ---- helpers ---------------------------------------------------------------------------

    /** A symmetric exclusivity graph over letters A, B, C... */
    private record Graph(int n, Map<String, Set<String>> adj) {
        static Graph of(int n, String... pairs) {
            Map<String, Set<String>> adj = new HashMap<>();
            for (int i = 0; i < n; i++) adj.put(letter(i), new HashSet<>());
            for (var p : pairs) {
                var a = p.substring(0, 1);
                var b = p.substring(1, 2);
                adj.get(a).add(b);
                adj.get(b).add(a);
            }
            return new Graph(n, adj);
        }

        static Graph random(int n, double p, Random rng) {
            var pairs = new ArrayList<String>();
            for (int i = 0; i < n; i++)
                for (int j = i + 1; j < n; j++)
                    if (rng.nextDouble() < p) pairs.add(letter(i) + letter(j));
            return of(n, pairs.toArray(String[]::new));
        }

        static Graph clique(int n) {
            var pairs = new ArrayList<String>();
            for (int i = 0; i < n; i++)
                for (int j = i + 1; j < n; j++) pairs.add(letter(i) + letter(j));
            return of(n, pairs.toArray(String[]::new));
        }

        ArchetypesInsert insert() {
            var ai = new ArchetypesInsert();
            for (var entry : adj.entrySet()) {
                ai.prepare(e(entry.getKey()));
            }
            for (var entry : adj.entrySet()) {
                for (var other : entry.getValue()) ai.oa_insert(e(entry.getKey()), e(other));
            }
            return ai;
        }

        boolean exclusive(String a, String b) {
            return adj.get(a).contains(b);
        }

        /** Connected components, each as a sorted letter string. */
        Set<String> components() {
            var seen = new HashSet<String>();
            var out = new HashSet<String>();
            for (var start : adj.keySet()) {
                if (seen.contains(start)) continue;
                var comp = new TreeSet<String>();
                var todo = new ArrayList<String>(List.of(start));
                while (!todo.isEmpty()) {
                    var x = todo.removeLast();
                    if (!seen.add(x)) continue;
                    comp.add(x);
                    todo.addAll(adj.get(x));
                }
                out.add(String.join("", comp));
            }
            return out;
        }
    }

    private static String letter(int i) {
        return Character.toString((char) ('A' + i));
    }

    /** Each non-empty stc section flattened to its letters. */
    private static List<String> sections(ArrayList<ArrayList<ArrayList<Enchantment>>> stc) {
        var out = new ArrayList<String>();
        for (var section : stc) {
            if (section.isEmpty()) continue;
            var all = new ArrayList<Enchantment>();
            section.forEach(all::addAll);
            out.add(letters(new HashSet<>(all)));
        }
        return out;
    }

    /** Problems with a built menu, empty when it is valid. */
    private static List<String> problems(Graph g, ArrayList<BucketGroup> built) {
        var problems = new ArrayList<String>();
        var everything = new HashSet<String>();
        for (var group : built) {
            var groupLetters = new HashSet<String>();
            for (var bucket : group.inner) {
                var names = bucket.inner.stream().map(x -> name(x)).toList();
                groupLetters.addAll(names);
                for (var a : names)
                    for (var b : names)
                        if (g.exclusive(a, b)) problems.add("bucket " + names + " holds exclusive " + a + b);
            }
            everything.addAll(groupLetters);
            for (var bucket : group.inner) {
                var names = new HashSet<>(bucket.inner.stream().map(x -> name(x)).toList());
                for (var z : groupLetters) {
                    if (names.contains(z)) continue;
                    if (names.stream().noneMatch(y -> g.exclusive(y, z)))
                        problems.add("bucket " + names + " could also hold " + z);
                }
                for (var other : group.inner) {
                    if (other != bucket && other.is_superset_of(bucket)) problems.add("bucket " + names + " is a subset");
                }
            }
        }
        if (everything.size() != g.n()) problems.add("menu shows " + everything.size() + " of " + g.n());
        return problems;
    }

    // ---- stc -------------------------------------------------------------------------------

    @Test
    void stcKeepsUnrelatedEnchantmentsApart() {
        var stc = OppositeArchetypes.stc(Graph.of(3).insert());
        assertEquals(Set.of("A", "B", "C"), new HashSet<>(sections(stc)));
    }

    @Test
    void stcGroupsExclusivePairs() {
        var stc = OppositeArchetypes.stc(Graph.of(4, "AB", "CD").insert());
        assertEquals(Set.of("AB", "CD"), new HashSet<>(sections(stc)));
    }

    @Test
    void stcGroupsSmallGraphsByConnectedComponent() {
        var rng = new Random(107);
        for (int round = 0; round < 400; round++) {
            var g = Graph.random(1 + rng.nextInt(4), 0.4, rng);
            var secs = sections(OppositeArchetypes.stc(g.insert()));
            assertEquals(g.components(), new HashSet<>(secs), "graph " + g.adj());
            assertEquals(secs.size(), new HashSet<>(secs).size(), "no section repeated: " + secs);
        }
    }

    @Test
    void stcGroupsCliques() {
        for (int n = 1; n <= 7; n++) {
            var secs = sections(OppositeArchetypes.stc(Graph.clique(n).insert()));
            assertEquals(Graph.clique(n).components(), new HashSet<>(secs), "clique of " + n);
            assertEquals(1, secs.size());
        }
    }

    // ---- opposite_archetypes ---------------------------------------------------------------

    @Test
    void singleEnchantmentIsItsOwnBucket() {
        var built = OppositeArchetypes.opposite_archetypes(OppositeArchetypes.stc(Graph.of(1).insert()));
        assertEquals(1, built.size());
        assertEquals(set("A"), shape(built.get(0)));
    }

    @Test
    void exclusivePairBecomesTwoBuckets() {
        var built = OppositeArchetypes.opposite_archetypes(OppositeArchetypes.stc(Graph.of(2, "AB").insert()));
        assertEquals(1, built.size());
        assertEquals(set("A", "B"), shape(built.get(0)));
    }

    @Test
    void chainSharesTheCompatibleEnds() {
        // A-B and B-C are exclusive; A and C can go together.
        var built = OppositeArchetypes.opposite_archetypes(OppositeArchetypes.stc(Graph.of(3, "AB", "BC").insert()));
        assertEquals(1, built.size());
        assertEquals(set("AC", "B"), shape(built.get(0)));
    }

    @Test
    void protectionStyleCliqueGivesOneBucketEach() {
        var built = OppositeArchetypes.opposite_archetypes(OppositeArchetypes.stc(Graph.clique(4).insert()));
        assertEquals(1, built.size());
        assertEquals(set("A", "B", "C", "D"), shape(built.get(0)));
    }

    @Test
    void builtMenusAreValidForSmallGraphs() {
        var rng = new Random(26);
        for (int round = 0; round < 400; round++) {
            var g = Graph.random(1 + rng.nextInt(4), 0.45, rng);
            var built = OppositeArchetypes.opposite_archetypes(OppositeArchetypes.stc(g.insert()));
            assertEquals(List.of(), problems(g, built), "graph " + g.adj());
            assertEquals(g.components().size(), built.size(), "one group per component: " + g.adj());
        }
        for (int n = 1; n <= 7; n++) {
            var g = Graph.clique(n);
            assertEquals(List.of(), problems(g, OppositeArchetypes.opposite_archetypes(OppositeArchetypes.stc(g.insert()))));
        }
    }

    /**
     * Known bug, found while writing these tests (issue #107). stc() resolves its merge orders with
     * fixed section indices, so when section 3 was already moved into 2, a later "merge 3 into 1"
     * moves nothing. With five or more enchantments linked in a chain (not a clique, as in
     * vanilla), a component can be split across two sections or appear twice, and the menu can then
     * put two exclusive enchantments in one bucket. Vanilla's exclusive sets are cliques, so this
     * mostly matters for modded enchantments. Enable once stc uses a union-find style merge.
     */
    @Test
    @Disabled("Known bug: stc() can split or duplicate a group when exclusivity forms long chains")
    void builtMenusAreValidForLargerGraphs() {
        var rng = new Random(9);
        for (int round = 0; round < 2000; round++) {
            var g = Graph.random(5 + rng.nextInt(5), 0.3, rng);
            var secs = sections(OppositeArchetypes.stc(g.insert()));
            assertEquals(g.components(), new HashSet<>(secs), "graph " + g.adj());
            assertEquals(List.of(), problems(g, OppositeArchetypes.opposite_archetypes(OppositeArchetypes.stc(g.insert()))));
        }
    }

    // ---- fuse ------------------------------------------------------------------------------

    @Test
    void fuseRefusesAnUnrelatedPair() {
        var g = group("A|B");
        assertFalse(OppositeArchetypes.fuse(g, e("X"), list("Y")));
        assertEquals(set("A", "B"), shape(g));
    }

    @Test
    void fuseWithKnownPivotAddsItsExclusives() {
        var g = BucketGroup.from_insert(e("A"), list("B"));   // A excludes B
        assertTrue(OppositeArchetypes.fuse(g, e("B"), list("C"))); // B also excludes C
        assertEquals(set("AC", "B"), shape(g));
    }

    @Test
    void fuseRepivotsOnAKnownExclusive() {
        // Pivot C is new, but its exclusive B is already in the group.
        var g = BucketGroup.from_insert(e("A"), list("B"));
        assertTrue(OppositeArchetypes.fuse(g, e("C"), list("B")));
        assertEquals(set("AC", "B"), shape(g));
    }

    // ---- afterfuse -------------------------------------------------------------------------

    @Test
    void ensureLengthHelpers() {
        assertEquals(List.of(0, 0, 0), OppositeArchetypes.ensure_length(3, 0));
        assertEquals(List.of(), OppositeArchetypes.ensure_length(0, 0));
        ArrayList<ArrayList<String>> lists = OppositeArchetypes.ensure_length_new(2);
        assertEquals(2, lists.size());
        assertNotSame(lists.get(0), lists.get(1));
        assertTrue(lists.get(0).isEmpty());
    }

    @Test
    void afterfuseHasOneRowPerGroupAndOneColumnPerBucket() {
        var groups = new ArrayList<BucketGroup>(List.of(group("A|B"), group("C")));
        var mi = OppositeArchetypes.afterfuse(groups);
        assertEquals(2, mi.rows.size());
        assertEquals(2, mi.rows.get(0).size());
        assertEquals(1, mi.rows.get(1).size());
    }

    @Test
    void afterfuseListsEveryEnchantmentOfASingleBucket() {
        var g = group("ABC");
        var expectedOrder = g.to_vec().get(0);
        var mi = OppositeArchetypes.afterfuse(new ArrayList<>(List.of(g)));
        var column = mi.rows.get(0).get(0);
        assertEquals(3, column.size());
        for (int i = 0; i < 3; i++) {
            assertEquals(expectedOrder.get(i), column.get(i).getA());
            assertEquals(1, column.get(i).getB(), "spans one bucket");
        }
    }

    @Test
    void afterfuseRegisterJoinsAdjacentBuckets() {
        ArrayList<ArrayList<Tuple<Enchantment, Integer>>> registry = OppositeArchetypes.ensure_length_new(3);
        OppositeArchetypes.afterfuse_register(new ArrayList<>(List.of(0, 1)), e("A"), registry);
        assertEquals(1, registry.get(0).size());
        assertEquals(e("A"), registry.get(0).get(0).getA());
        assertEquals(2, registry.get(0).get(0).getB());
        assertTrue(registry.get(1).isEmpty());
        assertTrue(registry.get(2).isEmpty());
    }

    @Test
    void afterfuseFusesTheSameEnchantmentInNeighbouringBuckets() {
        var a = e("A");
        var b = e("B");
        var low = ComparePool.id(a) <= ComparePool.id(b) ? "A" : "B";
        var mi = OppositeArchetypes.afterfuse(new ArrayList<>(List.of(group(low + "|" + low))));
        var row = mi.rows.get(0);
        assertEquals(1, row.get(0).size());
        assertEquals(2, row.get(0).get(0).getB());
        assertTrue(row.get(1).isEmpty());
    }

    /**
     * Known bug, found while writing these tests (issue #107). When the same enchantment sits in
     * two buckets that are not next to each other (indices 0 and 2), afterfuse_register writes
     * (letter, 1) and then (letter, 0) into bucket 0 and nothing into bucket 2: the run that starts
     * at the gap is never begun. Afterfuse is off by default (do_afterfuse = false).
     */
    @Test
    @Disabled("Known bug: afterfuse_register drops the bucket after a gap")
    void afterfuseRegisterStartsANewRunAfterAGap() {
        ArrayList<ArrayList<Tuple<Enchantment, Integer>>> registry = OppositeArchetypes.ensure_length_new(3);
        OppositeArchetypes.afterfuse_register(new ArrayList<>(List.of(0, 2)), e("A"), registry);
        assertEquals(1, registry.get(0).size());
        assertEquals(1, registry.get(0).get(0).getB());
        assertEquals(1, registry.get(2).size());
        assertEquals(1, registry.get(2).get(0).getB());
    }
}
