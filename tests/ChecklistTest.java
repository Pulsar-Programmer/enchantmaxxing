import static org.junit.jupiter.api.Assertions.*;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.nosam08.enchantmaxxing.builds.BuildBook;
import net.nosam08.enchantmaxxing.checklist.Checklist;
import net.nosam08.enchantmaxxing.checklist.ChecklistPlan.Mark;
import net.nosam08.enchantmaxxing.checklist.ChecklistPlan.Need;
import net.nosam08.enchantmaxxing.checklist.ChecklistPlan.Source;
import net.nosam08.enchantmaxxing.checklist.ChecklistPlan.Status;
import net.nosam08.enchantmaxxing.labs.LabsConfig;
import net.nosam08.enchantmaxxing.tooltips.Enchantips;
import net.nosam08.enchantmaxxing.tooltips.ds.EnchantmaxProfile;
import net.nosam08.enchantmaxxing.tooltips.ds.ItemStackKey;

/** Each item keeps its own checklist (issue #106). */
class ChecklistTest {
    static final Need MENDING = new Need("minecraft:mending", 1, false);
    static Holder.Reference<Enchantment> sharpness, mending;

    @BeforeAll
    static void setUp() {
        Mc.boot();
        var reg = new Mc.Enchants();
        sharpness = reg.add("sharpness", 2, 5);
        mending = reg.add("mending", 4, 1);
        reg.withEmptyTags();
    }

    @AfterEach
    void clear() {
        Enchantips.ACTIVE_TASKS.clear();
        Checklist.clear();
        LabsConfig.autocheck = false;
    }

    private static EnchantmaxProfile profile(EnchantmentInstance... entries) {
        var p = new EnchantmaxProfile();
        p.profile.addAll(List.of(entries));
        return p;
    }

    private static ItemStack enchanted(ItemStack stack, Holder<Enchantment> h, int level) {
        var m = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        m.set(h, level);
        stack.set(stack.getItem() == Items.ENCHANTED_BOOK
            ? DataComponents.STORED_ENCHANTMENTS : DataComponents.ENCHANTMENTS, m.toImmutable());
        return stack;
    }

    @Test
    void aTickBelongsToOneItem() {
        var need = new EnchantmentInstance(mending, 1);
        var sword = profile(need);
        var pickaxe = profile(need);

        Checklist.toggle(sword, MENDING, Status.READY);
        assertTrue(Checklist.covered(sword, need));
        assertFalse(Checklist.covered(pickaxe, need));

        Checklist.toggle(sword, MENDING, Status.READY);
        assertFalse(Checklist.covered(sword, need));
    }

    @Test
    void autocheckMarksASeenBookOnEveryItemAndClearsUnticks() {
        var need = new EnchantmentInstance(mending, 1);
        var sword = profile(need);
        sword.marks.put(MENDING.id(), Mark.NEED);
        BuildBook.add_build(new ItemStackKey(new ItemStack(Items.DIAMOND_SWORD)), sword);

        Checklist.saw(List.of(enchanted(new ItemStack(Items.ENCHANTED_BOOK), mending, 1)), Source.STORAGE);
        for (var item : List.of(sword, profile(need))) {
            assertEquals(Status.NEEDED, status(item));
            LabsConfig.autocheck = true;
            assertEquals(Status.PARTIAL, status(item));
            LabsConfig.autocheck = false;
        }
    }

    private static Status status(EnchantmaxProfile item) {
        return Checklist.entries(item, "(OBJ,minecraft:mending;1)").getFirst().row().status();
    }

    @Test
    void usingABookKeepsTheItemsOtherTicks() {
        var sword = profile(new EnchantmentInstance(sharpness, 5), new EnchantmentInstance(mending, 1));
        sword.marks.put("minecraft:sharpness", Mark.HAVE);
        sword.marks.put("minecraft:mending", Mark.HAVE);
        var plain = new ItemStack(Items.DIAMOND_SWORD);
        BuildBook.add_build(new ItemStackKey(plain), sword);

        var result = enchanted(new ItemStack(Items.DIAMOND_SWORD), sharpness, 5);
        var added = Enchantips.added_enchantments(plain, result);
        Enchantips.shift_active_task(plain, added, result);
        Checklist.consumed(added, result);

        var shifted = BuildBook.first_build(new ItemStackKey(result));
        assertEquals(java.util.Map.of("minecraft:mending", Mark.HAVE), shifted.marks);
    }

    @Test
    void replanningKeepsTicksForUnchangedLevels() {
        var old = profile(new EnchantmentInstance(sharpness, 4), new EnchantmentInstance(mending, 1));
        old.marks.put("minecraft:sharpness", Mark.HAVE);
        old.marks.put("minecraft:mending", Mark.PARTIAL);
        var next = profile(new EnchantmentInstance(sharpness, 5), new EnchantmentInstance(mending, 1));

        Checklist.carry_over(old, next);
        assertEquals(java.util.Map.of("minecraft:mending", Mark.PARTIAL), next.marks);
    }

    @Test
    void ticksSurviveSaving() {
        var before = profile();
        before.marks.put("minecraft:mending", Mark.PARTIAL);
        var after = profile();
        Checklist.marks_from_json(Checklist.marks_to_json(before), after);
        assertEquals(before.marks, after.marks);
        Checklist.marks_from_json(null, after);
        assertEquals(before.marks, after.marks);
    }
}
