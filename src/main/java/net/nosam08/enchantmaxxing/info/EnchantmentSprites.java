package net.nosam08.enchantmaxxing.info;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.enchantment.Enchantment;
import net.nosam08.enchantmaxxing.labs.LabsConfig;

/**
 * Finds the 16x16 GUI sprite that stands for an enchantment. The mod's own icons live in the
 * {@link IconSet} folders. A resource pack or another mod adds or replaces one, whichever set is
 * picked, by shipping
 * {@code assets/enchantify/textures/gui/sprites/enchantment/<namespace>/<path>.png}.
 */
public final class EnchantmentSprites {
    private EnchantmentSprites() {}

    private static final String NAMESPACE = "enchantify";
    private static final String OVERRIDES = "enchantment";

    /** The enchantment's icon, or {@code null} if neither a resource pack nor the picked set has one. */
    @Nullable
    public static Identifier sprite(Holder<Enchantment> enchantment) {
        var resources = Minecraft.getInstance().getResourceManager();
        for (var sprite : candidates(enchantment.getRegisteredName(), LabsConfig.icon_set)) {
            var texture = sprite.withPath(path -> "textures/gui/sprites/" + path + ".png");
            if (resources.getResource(texture).isPresent()) return sprite;
        }
        return null;
    }

    /** The sprites to try, best first. */
    public static List<Identifier> candidates(String enchantmentId, IconSet set) {
        String name = enchantmentId.replace(':', '/');
        return List.of(
            Identifier.fromNamespaceAndPath(NAMESPACE, OVERRIDES + "/" + name),
            Identifier.fromNamespaceAndPath(NAMESPACE, set.folder + "/" + name)
        );
    }
}
