package net.nosam08.enchantmaxxing.info;

import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.EnchantmentTags;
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

    /** The first of {@link #candidates} that has a texture. */
    public static Identifier sprite(Holder<Enchantment> enchantment) {
        var resources = Minecraft.getInstance().getResourceManager();
        var candidates = candidates(enchantment.getRegisteredName(), enchantment.is(EnchantmentTags.CURSE), LabsConfig.icon_set);
        for (var sprite : candidates) {
            var texture = sprite.withPath(path -> "textures/gui/sprites/" + path + ".png");
            if (resources.getResource(texture).isPresent()) return sprite;
        }
        return candidates.getLast();
    }

    /** The sprites to try, best first: the enchantment's own icon, then the curse or unknown fallback. */
    public static List<Identifier> candidates(String enchantmentId, boolean curse, IconSet set) {
        String own = enchantmentId.replace(':', '/');
        String fallback = curse ? "curse" : "unknown";
        return List.of(
            id(OVERRIDES, own), id(set.folder, own),
            id(OVERRIDES, fallback), id(set.folder, fallback)
        );
    }

    private static Identifier id(String folder, String name) {
        return Identifier.fromNamespaceAndPath(NAMESPACE, folder + "/" + name);
    }
}
