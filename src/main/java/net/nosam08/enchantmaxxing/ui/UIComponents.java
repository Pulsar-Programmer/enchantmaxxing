package net.nosam08.enchantmaxxing.ui;

import java.util.function.Consumer;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Factory methods for leaf components, named like owo-ui's so screen code reads the same. */
public final class UIComponents {
    private UIComponents() {}

    public static LabelComponent label(Component text) {
        return new LabelComponent(text);
    }

    public static ButtonComponent button(Component message, Consumer<ButtonComponent> onPress) {
        return new ButtonComponent(message, onPress);
    }

    public static ItemComponent item(ItemStack stack) {
        return new ItemComponent(stack);
    }

    public static TextBoxComponent textBox(Sizing horizontalSizing) {
        return new TextBoxComponent(horizontalSizing);
    }

    public static BoxComponent box(Sizing horizontalSizing, Sizing verticalSizing) {
        return new BoxComponent(horizontalSizing, verticalSizing);
    }
}
