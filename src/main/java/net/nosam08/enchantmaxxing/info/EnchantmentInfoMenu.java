package net.nosam08.enchantmaxxing.info;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.Holder;
import net.minecraft.world.item.enchantment.Enchantment;
import net.nosam08.enchantmaxxing.labs.LabsConfig;
import net.nosam08.enchantmaxxing.ui.FlowLayout;

/** One enchantment's page: a {@link FullPage}, or a {@link CondensedPage} with Labs "Condensed". */
public class EnchantmentInfoMenu extends ViewerScreen {

    private final Holder<Enchantment> enchantment;

    public EnchantmentInfoMenu(Holder<Enchantment> enchantment, @Nullable Screen parent) {
        super(enchantment.value().description(), parent);
        this.enchantment = enchantment;
    }

    @Override
    protected void fill(FlowLayout panel, int room) {
        var page = LabsConfig.condensed
            ? new CondensedPage(this.enchantment, this::open)
            : new FullPage(this.enchantment, this::open);
        page.fill(panel, room);
    }
}
