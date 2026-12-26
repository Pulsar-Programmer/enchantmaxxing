import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.nosam08.enchantmaxxing.commands.FttCommand;

/** What /ftt does to the held item: set, replace, lower, remove, and books. */
class FttCommandTest {
    static Holder.Reference<Enchantment> sharpness, mending;

    @BeforeAll
    static void setUp() {
        Mc.boot();
        var reg = new Mc.Enchants();
        sharpness = reg.add("sharpness", 2, 5);
        mending = reg.add("mending", 4, 1);
        reg.withEmptyTags();
    }

    private static ItemEnchantments on(ItemStack stack) {
        var e = stack.get(DataComponents.ENCHANTMENTS);
        return e == null ? ItemEnchantments.EMPTY : e;
    }

    private static ItemEnchantments stored(ItemStack stack) {
        var e = stack.get(DataComponents.STORED_ENCHANTMENTS);
        return e == null ? ItemEnchantments.EMPTY : e;
    }

    @Test
    void addsTheEnchantmentAtTheGivenLevel() {
        var result = FttCommand.apply(new ItemStack(Items.DIAMOND_SWORD), mending, 1);
        assertEquals(1, on(result).getLevel(mending));
    }

    @Test
    void doesNotChangeTheOriginalStack() {
        var sword = new ItemStack(Items.DIAMOND_SWORD);
        FttCommand.apply(sword, sharpness, 5);
        assertEquals(0, on(sword).getLevel(sharpness));
    }

    @Test
    void keepsOtherEnchantments() {
        var sword = FttCommand.apply(new ItemStack(Items.DIAMOND_SWORD), sharpness, 5);
        var result = FttCommand.apply(sword, mending, 1);
        assertEquals(5, on(result).getLevel(sharpness));
        assertEquals(1, on(result).getLevel(mending));
    }

    @Test
    void replacesAndCanLowerAnExistingLevel() {
        var sword = FttCommand.apply(new ItemStack(Items.DIAMOND_SWORD), sharpness, 5);
        assertEquals(2, on(FttCommand.apply(sword, sharpness, 2)).getLevel(sharpness));
    }

    @Test
    void allowsLevelsAboveTheNormalMaximum() {
        var result = FttCommand.apply(new ItemStack(Items.DIAMOND_SWORD), sharpness, 10);
        assertEquals(10, on(result).getLevel(sharpness));
    }

    @Test
    void levelZeroRemovesTheEnchantment() {
        var sword = FttCommand.apply(new ItemStack(Items.DIAMOND_SWORD), sharpness, 5);
        var result = FttCommand.apply(sword, sharpness, 0);
        assertEquals(0, on(result).getLevel(sharpness));
        assertTrue(on(result).isEmpty());
    }

    @Test
    void plainBookBecomesAnEnchantedBookWithStoredEnchantments() {
        var result = FttCommand.apply(new ItemStack(Items.BOOK), mending, 1);
        assertEquals(Items.ENCHANTED_BOOK, result.getItem());
        assertEquals(1, stored(result).getLevel(mending));
        assertTrue(on(result).isEmpty());
    }

    @Test
    void enchantedBookGainsStoredEnchantments() {
        var book = FttCommand.apply(new ItemStack(Items.BOOK), mending, 1);
        var result = FttCommand.apply(book, sharpness, 5);
        assertEquals(1, stored(result).getLevel(mending));
        assertEquals(5, stored(result).getLevel(sharpness));
    }

    @Test
    void levelZeroOnAPlainBookLeavesItAPlainBook() {
        var result = FttCommand.apply(new ItemStack(Items.BOOK), mending, 0);
        assertEquals(Items.BOOK, result.getItem());
    }
}
