package net.nosam08.enchantmaxxing.testutil;

import java.util.List;

import com.mojang.serialization.Lifecycle;

import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderSet;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;

/** Shared helpers for tests that touch Minecraft classes. */
public final class Mc {
    private static boolean booted = false;

    private Mc() {}

    /** Runs vanilla's bootstrap once (item/component registries etc.). Safe to call repeatedly. */
    public static synchronized void boot() {
        if (booted) return;
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        booted = true;
    }

    /**
     * A bare enchantment that only carries a name. Good enough for the menu-building algorithms,
     * which treat enchantments as opaque keys (equality comes from the record's components).
     */
    public static Enchantment bare(String name) {
        boot();
        return new Enchantment(Component.literal(name), null, null, null);
    }

    /** A fresh, empty enchantment registry with real ids, so holders have registered names. */
    public static final class Enchants {
        public final MappedRegistry<Enchantment> registry =
            new MappedRegistry<>(Registries.ENCHANTMENT, Lifecycle.stable());
        private final HolderGetter<Enchantment> lookup;

        public Enchants() {
            boot();
            lookup = registry.createRegistrationLookup();
        }

        public static ResourceKey<Enchantment> key(String path) {
            return ResourceKey.create(Registries.ENCHANTMENT, Identifier.fromNamespaceAndPath("minecraft", path));
        }

        /** A (possibly not yet registered) holder for an id, for building exclusive sets. */
        public Holder<Enchantment> ref(String path) {
            return lookup.getOrThrow(key(path));
        }

        /**
         * Registers {@code minecraft:<path>} with the given anvil cost and max level, exclusive with
         * the listed ids (which may be registered later).
         */
        public Holder.Reference<Enchantment> add(String path, int anvilCost, int maxLevel, String... exclusiveWith) {
            HolderSet<Enchantment> exclusive = HolderSet.direct(
                List.of(exclusiveWith).stream().map(this::ref).toList());
            Enchantment enchantment = new Enchantment(
                Component.literal(path),
                Enchantment.definition(
                    HolderSet.direct(Items.DIAMOND_SWORD.builtInRegistryHolder()),
                    10, maxLevel,
                    Enchantment.constantCost(1), Enchantment.constantCost(50),
                    anvilCost, EquipmentSlotGroup.MAINHAND),
                exclusive,
                DataComponentMap.EMPTY);
            return Registry.registerForHolder(registry, key(path), enchantment);
        }

        /**
         * Gives every registered enchantment an empty tag set, so tag checks such as "is this a
         * curse" answer false instead of failing. Call after the last {@link #add}.
         */
        public Enchants withEmptyTags() {
            try {
                registry.getClass().getMethod("bindAllTagsToEmpty").invoke(registry);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("MappedRegistry#bindAllTagsToEmpty is not available", e);
            }
            return this;
        }
    }
}
