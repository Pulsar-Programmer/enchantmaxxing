package net.nosam08.enchantmaxxing.emm.component_data;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import org.jetbrains.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.enchantment.Enchantment;
import net.nosam08.enchantmaxxing.EnchantifyClient;
import net.nosam08.enchantmaxxing.ui.ButtonComponent;

/**
 * An enchantment button in the Afterfuse menu. While picking it would replace other picks it is dimmed,
 * in both name and icon mode, and its tooltip lists those picks in red.
 */
public class AfterfuseButton extends EnchantmentButton {

    protected static final int DIM = 0xA0202020;

    private List<Component> replaces = List.of();

    public AfterfuseButton(Component message, Holder<Enchantment> enchantment, int level, Consumer<ButtonComponent> onPress, int b_index, int bg_index) {
        super(message, enchantment, level, onPress, b_index, bg_index);
    }

    /** The picks this button would replace; empty when it is free to pick. */
    public void replaces(List<Component> replaces) {
        this.replaces = replaces;
    }

    /** Whether picking this would replace another pick. */
    protected boolean dimmed() {
        return !this.replaces.isEmpty();
    }

    /** Matches another button for the same enchantment, so all of its copies look the same. */
    public void copyState(EnchantmentButton other) {
        this.level = other.level;
        this.setMessage(other.getMessage());
        if (other.enchanted) this.select();
        else this.enchanted = false;
    }

    @Override
    @Nullable
    public List<Component> tooltip() {
        List<Component> lines = super.tooltip();
        if (this.replaces.isEmpty() || !EnchantifyClient.CONFIG.enchant_tooltips) return lines;
        List<Component> out = lines == null ? new ArrayList<>() : new ArrayList<>(lines);
        for (Component pick : this.replaces) {
            out.add(Component.literal("✕ ").append(pick.getString()).withStyle(ChatFormatting.RED));
        }
        return out;
    }

    @Override
    public void draw(GuiGraphicsExtractor context, int mouseX, int mouseY, float partialTicks, float delta) {
        super.draw(context, mouseX, mouseY, partialTicks, delta);
        if (dimmed() && this.width > 0) {
            context.fill(this.x, this.y, this.x + this.width, this.y + this.height, DIM);
        }
    }
}
