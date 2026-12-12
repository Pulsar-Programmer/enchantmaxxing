package net.nosam08.enchantmaxxing.emm;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

import net.minecraft.core.Holder;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.nosam08.enchantmaxxing.EnchantifyClient;
import net.nosam08.enchantmaxxing.config.CurseOrderOptions;
import net.nosam08.enchantmaxxing.config.EnchantifyConfig;
import net.nosam08.enchantmaxxing.emm.ds.BucketGroup;
import net.nosam08.enchantmaxxing.testutil.Mc;

/** Exclusivity tables and the compatibility check, using a small registry of fake enchantments. */
class EnchantmaxBuilderTest {
    Mc.Enchants reg;
    Holder.Reference<Enchantment> sharpness, smite, unbreaking, mending, infinity;
    EnchantifyConfig savedConfig;

    @BeforeEach
    void setUp() {
        Mc.boot();
        savedConfig = EnchantifyClient.CONFIG;
        EnchantifyClient.CONFIG = new EnchantifyConfig();

        reg = new Mc.Enchants();
        // Symmetric pairs, like vanilla: sharpness/smite and mending/infinity.
        sharpness = reg.add("sharpness", 2, 5, "smite");
        smite = reg.add("smite", 2, 5, "sharpness");
        unbreaking = reg.add("unbreaking", 2, 3);
        mending = reg.add("mending", 4, 1, "infinity");
        infinity = reg.add("infinity", 8, 1, "mending");
    }

    @AfterEach
    void tearDown() {
        EnchantifyClient.CONFIG = savedConfig;
        EnchantifyClient.GLOBAL_ARCHETYPES = null;
    }

    private Stream<Holder<Enchantment>> all() {
        return Stream.of(sharpness, smite, unbreaking, mending, infinity);
    }

    private static ItemEnchantments enchants(Object... holderLevelPairs) {
        var m = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        for (int i = 0; i < holderLevelPairs.length; i += 2) {
            @SuppressWarnings("unchecked")
            var h = (Holder<Enchantment>) holderLevelPairs[i];
            m.set(h, (Integer) holderLevelPairs[i + 1]);
        }
        return m.toImmutable();
    }

    @Test
    void isBook() {
        assertTrue(EnchantmaxBuilder.is_book(new ItemStack(Items.BOOK)));
        assertTrue(EnchantmaxBuilder.is_book(new ItemStack(Items.ENCHANTED_BOOK)));
        assertFalse(EnchantmaxBuilder.is_book(new ItemStack(Items.DIAMOND_SWORD)));
    }

    @Test
    void actuallyExclusiveFollowsTheGameUnlessForced() {
        assertTrue(EnchantmaxBuilder.actually_exclusive(sharpness, smite));
        assertTrue(EnchantmaxBuilder.actually_exclusive(smite, sharpness));
        assertFalse(EnchantmaxBuilder.actually_exclusive(sharpness, unbreaking));

        EnchantifyClient.CONFIG.force_combinable = true;
        assertFalse(EnchantmaxBuilder.actually_exclusive(sharpness, smite));
    }

    @Test
    void globalArchetypesListsEveryEnchantmentAndItsExclusives() {
        var ga = EnchantmaxBuilder.global_archetypes(all());
        assertEquals(5, ga.inner.size());
        assertEquals(java.util.Set.of(smite.value()), ga.exclusive_set(sharpness.value()));
        assertEquals(java.util.Set.of(sharpness.value()), ga.exclusive_set(smite.value()));
        assertEquals(java.util.Set.of(infinity.value()), ga.exclusive_set(mending.value()));
        assertTrue(ga.exclusive_set(unbreaking.value()).isEmpty());
    }

    @Test
    void globalArchetypesWithForceCombinableHasNoExclusives() {
        EnchantifyClient.CONFIG.force_combinable = true;
        var ga = EnchantmaxBuilder.global_archetypes(all());
        assertEquals(5, ga.inner.size());
        ga.inner.values().forEach(set -> assertTrue(set.isEmpty()));
    }

    @Test
    void buildFromStartSkipsExclusivesOfLeveledEnchantments() {
        var book = new ItemStack(Items.BOOK);
        // Only sharpness is "leveled", but smite's own list still pairs them.
        var ai = EnchantmaxBuilder.build_from_start(all(), book, true, h -> h == sharpness);
        assertEquals(java.util.Set.of(sharpness.value()), ai.exclusive_set(smite.value()));

        // When both sides are leveled, the pair is not listed at all.
        var both = EnchantmaxBuilder.build_from_start(all(), book, true, h -> h == sharpness || h == smite);
        assertTrue(both.exclusive_set(smite.value()).isEmpty());
        assertTrue(both.exclusive_set(sharpness.value()).isEmpty());
        assertEquals(java.util.Set.of(infinity.value()), both.exclusive_set(mending.value()));
    }

    @Test
    void menuForTheRegistryHasOneGroupPerExclusiveFamily() {
        var ai = EnchantmaxBuilder.build_from_start(all(), new ItemStack(Items.BOOK), true, h -> false);
        var built = OppositeArchetypes.opposite_archetypes(OppositeArchetypes.stc(ai));
        // {sharpness | smite}, {unbreaking}, {mending | infinity}
        assertEquals(3, built.size());
        var sizes = built.stream().map(g -> g.inner.size()).sorted().toList();
        assertEquals(java.util.List.of(1, 2, 2), sizes);
    }

    @Test
    void isCompatibleChecksLevelsAndExclusives() {
        EnchantifyClient.GLOBAL_ARCHETYPES = EnchantmaxBuilder.global_archetypes(all());

        // Same enchantment: only while it can still be levelled up.
        assertTrue(EnchantmaxBuilder.is_compatible(enchants(sharpness, 3), sharpness));
        assertFalse(EnchantmaxBuilder.is_compatible(enchants(sharpness, 5), sharpness));

        // Blocked by an exclusive enchantment already on the item.
        assertFalse(EnchantmaxBuilder.is_compatible(enchants(sharpness, 3), smite));
        assertTrue(EnchantmaxBuilder.is_compatible(enchants(sharpness, 3), unbreaking));
        assertTrue(EnchantmaxBuilder.is_compatible(ItemEnchantments.EMPTY, smite));

        EnchantifyClient.CONFIG.force_combinable = true;
        assertTrue(EnchantmaxBuilder.is_compatible(enchants(sharpness, 3), smite));
    }

    @Test
    void toVecCursesWithoutOrderingKeepsTheList() {
        EnchantifyClient.CONFIG.curse_order = CurseOrderOptions.RANDOM;
        var groups = new ArrayList<BucketGroup>();
        groups.add(new BucketGroup());
        assertSame(groups, EnchantmaxBuilder.to_vec_curses(groups, reg.registry));
    }

    /**
     * Known bug, found while writing these tests (issue #107). global_archetypes and
     * build_from_start call prepare() for each enchantment as they reach it, and prepare() replaces
     * the set. So when A lists B as exclusive but B does not list A (possible with datapacks or
     * mods), the reverse entry B -> A written while handling A is wiped when B is handled, and the
     * menu offers A on an item that already has B. Vanilla's exclusive sets are symmetric.
     */
    @Test
    @Disabled("Known bug: prepare() wipes reverse exclusives for one-sided exclusive sets")
    void oneSidedExclusiveSetsAreMirrored() {
        var r = new Mc.Enchants();
        var a = r.add("riptide", 2, 3, "loyalty");
        var b = r.add("loyalty", 2, 3);
        var ga = EnchantmaxBuilder.global_archetypes(Stream.of(a, b));
        assertEquals(java.util.Set.of(a.value()), ga.exclusive_set(b.value()));
        assertEquals(java.util.Set.of(b.value()), ga.exclusive_set(a.value()));
    }
}
