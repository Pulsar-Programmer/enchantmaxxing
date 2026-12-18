package net.nosam08.enchantmaxxing.tooltips;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.nosam08.enchantmaxxing.testutil.Mc;
import net.nosam08.enchantmaxxing.tooltips.ds.EnchantmaxProfile;
import net.nosam08.enchantmaxxing.tooltips.ds.ItemStackKey;

/** Task tracking on items: keys, stripping, what an anvil step added, and task shifting. */
class EnchantipsTest {
    static Holder.Reference<Enchantment> sharpness, unbreaking, mending;

    @BeforeAll
    static void setUp() {
        Mc.boot();
        var reg = new Mc.Enchants();
        sharpness = reg.add("sharpness", 2, 5);
        unbreaking = reg.add("unbreaking", 2, 3);
        mending = reg.add("mending", 4, 1);
        reg.withEmptyTags();
    }

    @AfterEach
    void clearTasks() {
        Enchantips.ACTIVE_TASKS.clear();
    }

    private static ItemEnchantments enchants(Holder<Enchantment> h, int level) {
        var m = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        m.set(h, level);
        return m.toImmutable();
    }

    private static ItemStack sword(int sharpnessLevel) {
        var s = new ItemStack(Items.DIAMOND_SWORD);
        if (sharpnessLevel > 0) s.set(DataComponents.ENCHANTMENTS, enchants(sharpness, sharpnessLevel));
        return s;
    }

    private static ItemStack book(Holder<Enchantment> h, int level) {
        var s = new ItemStack(Items.ENCHANTED_BOOK);
        s.set(DataComponents.STORED_ENCHANTMENTS, enchants(h, level));
        return s;
    }

    private static EnchantmaxProfile profile(EnchantmentInstance... entries) {
        var p = new EnchantmaxProfile();
        p.profile.addAll(List.of(entries));
        return p;
    }

    @Test
    void effectiveEnchantmentsReadsStoredEnchantmentsOnBooks() {
        assertEquals(1, Enchantips.effective_enchantments(book(mending, 1)).getLevel(mending));
        assertEquals(4, Enchantips.effective_enchantments(sword(4)).getLevel(sharpness));
        assertTrue(Enchantips.effective_enchantments(new ItemStack(Items.STICK)).isEmpty());
    }

    @Test
    void addedEnchantmentsListsNewAndRaisedLevelsOnly() {
        var before = sword(3);
        var after = sword(5);
        var mut = new ItemEnchantments.Mutable(after.get(DataComponents.ENCHANTMENTS));
        mut.set(unbreaking, 3);
        after.set(DataComponents.ENCHANTMENTS, mut.toImmutable());

        var added = Enchantips.added_enchantments(before, after);
        assertEquals(2, added.size());
        assertTrue(added.contains(new EnchantmentInstance(sharpness, 5)));
        assertTrue(added.contains(new EnchantmentInstance(unbreaking, 3)));

        assertTrue(Enchantips.added_enchantments(after, before).isEmpty());
        assertTrue(Enchantips.added_enchantments(after, after).isEmpty());
    }

    @Test
    void stripKeepsEnchantmentsPenaltyAndNameButDropsTheRest() {
        var s = sword(4);
        s.set(DataComponents.REPAIR_COST, 3);
        s.set(DataComponents.CUSTOM_NAME, Component.literal("Excalibur"));
        s.set(DataComponents.DAMAGE, 50);

        var stripped = Enchantips.strip_extras(s);
        assertEquals(4, stripped.getEnchantments().getLevel(sharpness));
        assertEquals(3, stripped.get(DataComponents.REPAIR_COST));
        assertEquals("Excalibur", stripped.get(DataComponents.CUSTOM_NAME).getString());
        assertEquals(0, stripped.getDamageValue());
        assertNotSame(s, stripped);
        assertEquals(50, s.getDamageValue(), "original untouched");
    }

    @Test
    void stripEnchantmentsKeepsOnlyItemCountAndPenalty() {
        var s = sword(4);
        s.set(DataComponents.REPAIR_COST, 7);
        var stripped = Enchantips.stripEnchantments(s);
        assertTrue(stripped.getEnchantments().isEmpty());
        assertEquals(7, stripped.get(DataComponents.REPAIR_COST));
        assertSame(Items.DIAMOND_SWORD, stripped.getItem());
    }

    @Test
    void itemStackKeyEqualityIgnoresDamageButNotEnchantments() {
        var a = sword(4);
        var b = sword(4);
        b.set(DataComponents.DAMAGE, 12);
        assertEquals(new ItemStackKey(a), new ItemStackKey(b));
        assertEquals(new ItemStackKey(a).hashCode(), new ItemStackKey(b).hashCode());

        assertNotEquals(new ItemStackKey(sword(4)), new ItemStackKey(sword(5)));
        assertNotEquals(new ItemStackKey(sword(4)), new ItemStackKey(new ItemStack(Items.IRON_SWORD)));
        assertNotEquals(new ItemStackKey(sword(4)), "not a key");
    }

    @Test
    void booksWithDifferentStoredEnchantmentsGetDifferentKeys() {
        assertNotEquals(new ItemStackKey(book(mending, 1)), new ItemStackKey(book(unbreaking, 3)));
        assertEquals(new ItemStackKey(book(mending, 1)), new ItemStackKey(book(mending, 1)));
    }

    @Test
    void enchantmentLineIndexIsAfterTheNameAndEnchantments() {
        assertEquals(1, Enchantips.enchantment_line_idx(new ItemStack(Items.DIAMOND_SWORD)));
        assertEquals(2, Enchantips.enchantment_line_idx(sword(4)));
        assertEquals(2, Enchantips.enchantment_line_idx(book(mending, 1)));
    }

    @Test
    void startTooltipsRegistersATask() {
        var p = profile(new EnchantmentInstance(sharpness, 5));
        Enchantips.start_tooltips(sword(0), p);
        assertSame(p, Enchantips.ACTIVE_TASKS.get(new ItemStackKey(sword(0))));
    }

    @Test
    void shiftActiveTaskRemovesWhatWasAppliedAndRekeys() {
        var before = sword(0);
        var after = sword(5);
        Enchantips.ACTIVE_TASKS.put(new ItemStackKey(before),
            profile(new EnchantmentInstance(sharpness, 5), new EnchantmentInstance(unbreaking, 3)));

        Enchantips.shift_active_task(before, new ArrayList<>(List.of(new EnchantmentInstance(sharpness, 5))), after);

        assertNull(Enchantips.ACTIVE_TASKS.get(new ItemStackKey(before)));
        var task = Enchantips.ACTIVE_TASKS.get(new ItemStackKey(after));
        assertNotNull(task);
        assertEquals(List.of(new EnchantmentInstance(unbreaking, 3)), task.profile);
    }

    @Test
    void shiftActiveTaskKeepsGoalsThatWereOnlyPartlyMet() {
        var before = sword(0);
        var after = sword(4);
        Enchantips.ACTIVE_TASKS.put(new ItemStackKey(before), profile(new EnchantmentInstance(sharpness, 5)));
        Enchantips.shift_active_task(before, new ArrayList<>(List.of(new EnchantmentInstance(sharpness, 4))), after);
        assertEquals(List.of(new EnchantmentInstance(sharpness, 5)),
            Enchantips.ACTIVE_TASKS.get(new ItemStackKey(after)).profile);
    }

    @Test
    void shiftActiveTaskDropsAFinishedTask() {
        var before = sword(0);
        var after = sword(5);
        Enchantips.ACTIVE_TASKS.put(new ItemStackKey(before), profile(new EnchantmentInstance(sharpness, 5)));
        Enchantips.shift_active_task(before, new ArrayList<>(List.of(new EnchantmentInstance(sharpness, 5))), after);
        assertTrue(Enchantips.ACTIVE_TASKS.isEmpty());
    }

    @Test
    void shiftActiveTaskWithoutATaskDoesNothing() {
        Enchantips.shift_active_task(sword(0), new ArrayList<>(), sword(5));
        assertTrue(Enchantips.ACTIVE_TASKS.isEmpty());
    }

    @Test
    void grindstoneDropsTheTask() {
        Enchantips.ACTIVE_TASKS.put(new ItemStackKey(sword(4)), profile(new EnchantmentInstance(mending, 1)));
        Enchantips.grindstone_task(sword(4));
        assertTrue(Enchantips.ACTIVE_TASKS.isEmpty());
        Enchantips.grindstone_task(sword(4)); // no task: no error
    }

    @Test
    void generateTooltipsInsertsOneLinePerGoalAfterTheEnchantments() {
        var lines = new ArrayList<Component>(List.of(Component.literal("Diamond Sword"), Component.literal("Sharpness IV")));
        Enchantips.generate_tooltips(lines,
            profile(new EnchantmentInstance(sharpness, 5), new EnchantmentInstance(mending, 1)), sword(4));
        // The sword has one enchantment, so goal lines go in at index 2 (after the name and that
        // line). Each goal is inserted at the same index, so later goals end up above earlier ones.
        assertEquals(4, lines.size());
        assertEquals("Diamond Sword", lines.get(0).getString());
        assertEquals("Sharpness IV", lines.get(1).getString());
        assertEquals("mending", lines.get(2).getString());
        assertEquals("sharpness V", lines.get(3).getString());
    }
}
