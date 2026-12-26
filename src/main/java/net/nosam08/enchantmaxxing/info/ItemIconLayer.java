package net.nosam08.enchantmaxxing.info;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** A vanilla item model placed on Set 3's 16 by 16 canvas. Layers draw back to front. */
public record ItemIconLayer(ItemStack stack, int x, int y, int size, @Nullable Identifier effect) {
    private ItemIconLayer(Item item, int x, int y, int size) {
        this(new ItemStack(item), x, y, size, null);
    }

    void draw(GuiGraphicsExtractor context) {
        context.pose().pushMatrix();
        context.pose().translate(x, y);
        context.pose().scale(size / 16f, size / 16f);
        context.item(stack, 0, 0);
        context.pose().popMatrix();
        if (effect != null) context.blitSprite(GuiPipeline.TEXTURED, effect, 0, 0, 16, 16);
    }

    static List<ItemIconLayer> single(Item item) {
        return List.of(new ItemIconLayer(item, 0, 0, 16));
    }

    public static List<ItemIconLayer> forEnchantment(String id) {
        if (id.equals("minecraft:multishot")) {
            return List.of(
                new ItemIconLayer(Items.ARROW, 0, 3, 10),
                new ItemIconLayer(Items.ARROW, 3, 3, 10),
                new ItemIconLayer(Items.ARROW, 6, 3, 10));
        }
        Item item = switch (id) {
            case "minecraft:aqua_affinity" -> Items.DIAMOND_PICKAXE;
            case "minecraft:bane_of_arthropods" -> Items.SPIDER_EYE;
            case "minecraft:binding_curse" -> Items.LEATHER_CHESTPLATE;
            case "minecraft:blast_protection" -> Items.TNT;
            case "minecraft:breach" -> Items.MACE;
            case "minecraft:channeling" -> Items.TRIDENT;
            case "minecraft:density" -> Items.MACE;
            case "minecraft:depth_strider" -> Items.DIAMOND_BOOTS;
            case "minecraft:efficiency" -> Items.GOLDEN_PICKAXE;
            case "minecraft:feather_falling" -> Items.FEATHER;
            case "minecraft:fire_aspect" -> Items.IRON_SWORD;
            case "minecraft:fire_protection" -> Items.IRON_CHESTPLATE;
            case "minecraft:flame" -> Items.ARROW;
            case "minecraft:fortune" -> Items.DIAMOND_PICKAXE;
            case "minecraft:frost_walker" -> Items.IRON_BOOTS;
            case "minecraft:impaling" -> Items.TRIDENT;
            case "minecraft:infinity" -> Items.BOW;
            case "minecraft:knockback" -> Items.IRON_SWORD;
            case "minecraft:looting" -> Items.DIAMOND_SWORD;
            case "minecraft:loyalty" -> Items.TRIDENT;
            case "minecraft:luck_of_the_sea" -> Items.FISHING_ROD;
            case "minecraft:lunge" -> Items.DIAMOND_SPEAR;
            case "minecraft:lure" -> Items.FISHING_ROD;
            case "minecraft:mending" -> Items.EXPERIENCE_BOTTLE;
            case "minecraft:piercing" -> Items.SPECTRAL_ARROW;
            case "minecraft:power" -> Items.BOW;
            case "minecraft:projectile_protection" -> Items.IRON_CHESTPLATE;
            case "minecraft:protection" -> Items.DIAMOND_CHESTPLATE;
            case "minecraft:punch" -> Items.BOW;
            case "minecraft:quick_charge" -> Items.CROSSBOW;
            case "minecraft:respiration" -> Items.TURTLE_HELMET;
            case "minecraft:riptide" -> Items.TRIDENT;
            case "minecraft:sharpness" -> Items.DIAMOND_SWORD;
            case "minecraft:silk_touch" -> Items.GRASS_BLOCK;
            case "minecraft:smite" -> Items.IRON_SWORD;
            case "minecraft:soul_speed" -> Items.NETHERITE_BOOTS;
            case "minecraft:sweeping_edge" -> Items.IRON_SWORD;
            case "minecraft:swift_sneak" -> Items.DIAMOND_LEGGINGS;
            case "minecraft:thorns" -> Items.IRON_CHESTPLATE;
            case "minecraft:unbreaking" -> Items.ANVIL;
            case "minecraft:vanishing_curse" -> Items.PHANTOM_MEMBRANE;
            case "minecraft:wind_burst" -> Items.WIND_CHARGE;
            default -> null;
        };
        if (item == null) return List.of();
        var effect = Identifier.fromNamespaceAndPath("enchantify", "item_effect/" + Identifier.parse(id).getPath());
        return List.of(new ItemIconLayer(new ItemStack(item), 0, 0, 16, effect));
    }
}
