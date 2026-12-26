package net.nosam08.enchantmaxxing.trims;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import org.jetbrains.annotations.Nullable;

import net.minecraft.world.entity.EquipmentSlot;

/** A kind of gear that takes trims. Tools take them with the Tool Trims mod. */
enum TrimPiece {
    HELMET(EquipmentSlot.HEAD),
    CHESTPLATE(EquipmentSlot.CHEST),
    LEGGINGS(EquipmentSlot.LEGS),
    BOOTS(EquipmentSlot.FEET),
    SWORD, PICKAXE, AXE, SHOVEL, HOE, SPEAR, BOW, CROSSBOW, TRIDENT, MACE;

    final EquipmentSlot place;

    TrimPiece() {
        this(EquipmentSlot.MAINHAND);
    }

    TrimPiece(EquipmentSlot place) {
        this.place = place;
    }

    boolean tool() {
        return this.place == EquipmentSlot.MAINHAND;
    }

    static List<TrimPiece> armor() {
        return List.of(HELMET, CHESTPLATE, LEGGINGS, BOOTS);
    }

    /** The kind an item is by its id, such as {@code minecraft:iron_axe}, or null. */
    @Nullable
    static TrimPiece of(String item) {
        var path = item.substring(item.indexOf(':') + 1);
        return Arrays.stream(values()).filter(piece -> {
            var name = piece.name().toLowerCase(Locale.ROOT);
            return path.equals(name) || path.endsWith("_" + name);
        }).findFirst().orElse(null);
    }
}
