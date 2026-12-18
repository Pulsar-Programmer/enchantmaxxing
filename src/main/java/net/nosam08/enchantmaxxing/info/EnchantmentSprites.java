package net.nosam08.enchantmaxxing.info;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.item.enchantment.Enchantment;

/**
 * Finds the 16x16 sprite that stands for an enchantment (the enchantment itself, not the book).
 *
 * <p>Sprites live in the vanilla GUI sprite atlas, so any resource pack can replace or add them:
 * <pre>
 *   assets/enchantify/textures/gui/sprites/enchantment/&lt;namespace&gt;/&lt;path&gt;.png
 * </pre>
 * where {@code <namespace>:<path>} is the enchantment's id. For example {@code minecraft:sharpness}
 * reads {@code assets/enchantify/textures/gui/sprites/enchantment/minecraft/sharpness.png} and draws as
 * the sprite {@code enchantify:enchantment/minecraft/sharpness}. A {@code .png.mcmeta} next to it works
 * like any other GUI sprite (animation, nine-slice and so on).
 *
 * <p>Enchantments without a sprite (most modded or data-pack ones) fall back to
 * {@code enchantment/curse} for curses and {@code enchantment/unknown} for everything else; both can
 * be overridden the same way.
 */
public final class EnchantmentSprites {
    private EnchantmentSprites() {}

    public static final String NAMESPACE = "enchantify";
    public static final Identifier UNKNOWN = Identifier.fromNamespaceAndPath(NAMESPACE, "enchantment/unknown");
    public static final Identifier CURSE = Identifier.fromNamespaceAndPath(NAMESPACE, "enchantment/curse");

    /** Whether each sprite id has a texture in the loaded resource packs. Cleared by {@link #clearCache()}. */
    private static final Map<Identifier, Boolean> PRESENT = new HashMap<>();

    /** Forgets which sprites exist, so a resource pack change is picked up. Screens call this when they open. */
    public static void clearCache() {
        PRESENT.clear();
    }

    /** The sprite this enchantment would use if a texture for it exists, e.g. {@code enchantify:enchantment/minecraft/sharpness}. */
    public static Identifier spriteId(String enchantmentId) {
        int colon = enchantmentId.indexOf(':');
        String namespace = colon < 0 ? "minecraft" : enchantmentId.substring(0, colon);
        String path = colon < 0 ? enchantmentId : enchantmentId.substring(colon + 1);
        return Identifier.fromNamespaceAndPath(NAMESPACE, "enchantment/" + namespace + "/" + path);
    }

    /** The texture file that backs a GUI sprite id, e.g. {@code enchantify:textures/gui/sprites/enchantment/minecraft/sharpness.png}. */
    public static Identifier textureOf(Identifier sprite) {
        return Identifier.fromNamespaceAndPath(sprite.getNamespace(), "textures/gui/sprites/" + sprite.getPath() + ".png");
    }

    /** True if a texture for this sprite is present in the current resources. */
    public static boolean exists(Identifier sprite) {
        return PRESENT.computeIfAbsent(sprite, id -> {
            try {
                return Minecraft.getInstance().getResourceManager().getResource(textureOf(id)).isPresent();
            } catch (RuntimeException e) {
                return false;
            }
        });
    }

    /** The sprite to draw for this enchantment: its own if one exists, otherwise the curse or unknown fallback. */
    public static Identifier sprite(Holder<Enchantment> enchantment) {
        Identifier own = spriteId(enchantment.getRegisteredName());
        if (exists(own)) {
            return own;
        }
        return enchantment.is(EnchantmentTags.CURSE) ? CURSE : UNKNOWN;
    }

    /** True if this enchantment has a sprite of its own rather than a fallback. */
    public static boolean hasOwnSprite(Holder<Enchantment> enchantment) {
        return exists(spriteId(enchantment.getRegisteredName()));
    }
}
