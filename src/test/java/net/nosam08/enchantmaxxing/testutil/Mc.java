package net.nosam08.enchantmaxxing.testutil;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.lang.reflect.Modifier;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import com.mojang.serialization.Lifecycle;

import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderOwner;
import net.minecraft.core.HolderSet;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponentInitializers;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.Bootstrap;
import net.minecraft.tags.TagKey;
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
        bindDefaultComponents();
        booted = true;
    }

    /**
     * Since 26.1, an item's default components are not part of the Item: they are bound onto its
     * registry holder when a world's registries load (DataComponentInitializers). Without a world,
     * new ItemStack(...) throws "Components not bound yet", so bind them here against vanilla's
     * built-in registries. Reflection keeps a renamed field or method in a later Minecraft version
     * from failing every test at compile time; the error message says what moved instead.
     */
    private static void bindDefaultComponents() {
        if (Items.DIAMOND.builtInRegistryHolder().areComponentsBound()) return;
        try {
            DataComponentInitializers initializers = null;
            for (Field f : BuiltInRegistries.class.getDeclaredFields()) {
                if (Modifier.isStatic(f.getModifiers()) && f.getType() == DataComponentInitializers.class) {
                    f.setAccessible(true);
                    initializers = (DataComponentInitializers) f.get(null);
                }
            }
            if (initializers == null) {
                throw new IllegalStateException("no DataComponentInitializers field on BuiltInRegistries");
            }
            for (var pending : initializers.build(lenient(lookupProvider()))) {
                pending.apply();
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("could not bind default item components", e);
        }
        if (!Items.DIAMOND.builtInRegistryHolder().areComponentsBound()) {
            throw new IllegalStateException("default item components are still unbound after DataComponentInitializers.build");
        }
    }

    /**
     * Item defaults point at entries of registries that only a loaded world fills in (for example
     * minecraft:dispense_behavior). The tests never follow those references, so hand the
     * initializers a lookup that answers a missing entry with an unbound placeholder holder and a
     * missing tag with an empty one, instead of failing.
     */
    private static HolderLookup.Provider lenient(HolderLookup.Provider real) {
        return (HolderLookup.Provider) Proxy.newProxyInstance(
            Mc.class.getClassLoader(), new Class<?>[] { HolderLookup.Provider.class },
            (proxy, method, args) -> {
                if (method.getName().equals("lookup") && args != null && args.length == 1
                        && args[0] instanceof ResourceKey<?> registryKey) {
                    var found = (Optional<?>) method.invoke(real, args);
                    return Optional.of(lenientRegistry(registryKey, found.orElse(null)));
                }
                if (method.isDefault()) return InvocationHandler.invokeDefault(proxy, method, args);
                return invoke(real, method, args);
            });
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Object lenientRegistry(ResourceKey<?> registryKey, Object real) {
        var holder = new Object[1];
        holder[0] = Proxy.newProxyInstance(
            Mc.class.getClassLoader(), new Class<?>[] { HolderLookup.RegistryLookup.class },
            (proxy, method, args) -> {
                var name = method.getName();
                if (name.equals("get") && args != null && args.length == 1) {
                    Optional<?> found;
                    try {
                        found = real == null ? Optional.empty() : (Optional<?>) invoke(real, method, args);
                    } catch (IllegalStateException unboundTags) {
                        // Built-in registries get their tags with a world too ("Tags not bound").
                        found = Optional.empty();
                    }
                    if (found.isPresent()) return found;
                    if (args[0] instanceof ResourceKey key) {
                        return Optional.of(Holder.Reference.createStandAlone((HolderOwner) proxy, key));
                    }
                    if (args[0] instanceof TagKey tag) {
                        return Optional.of(HolderSet.emptyNamed((HolderOwner) proxy, tag));
                    }
                    return found;
                }
                if (method.isDefault()) return InvocationHandler.invokeDefault(proxy, method, args);
                if (real != null) return invoke(real, method, args);
                return switch (name) {
                    case "key" -> registryKey;
                    case "registryLifecycle" -> Lifecycle.stable();
                    case "listElements", "listTags", "listElementIds", "listTagIds" -> Stream.empty();
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "equals" -> proxy == args[0];
                    case "toString" -> "LenientLookup[" + registryKey + "]";
                    default -> throw new UnsupportedOperationException(name + " on missing registry " + registryKey);
                };
            });
        return holder[0];
    }

    private static Object invoke(Object target, Method method, Object[] args) throws Throwable {
        try {
            return method.invoke(target, args);
        } catch (InvocationTargetException e) {
            throw e.getCause();
        }
    }

    /** Vanilla's full registry set (built-in plus bootstrapped datapack registries), as data generation uses. */
    private static HolderLookup.Provider lookupProvider() throws ReflectiveOperationException {
        try {
            var vanilla = Class.forName("net.minecraft.data.registries.VanillaRegistries");
            return (HolderLookup.Provider) vanilla.getMethod("createLookup").invoke(null);
        } catch (ClassNotFoundException | NoSuchMethodException e) {
            return RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        }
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
                // Also give every holder an empty tag list, so checks like Enchantment.getFullname's
                // curse-tag lookup answer "no" instead of "Tags not bound".
                var bindTags = Holder.Reference.class.getDeclaredMethod("bindTags", java.util.Collection.class);
                bindTags.setAccessible(true);
                for (var holder : registry.listElements().toList()) {
                    bindTags.invoke(holder, List.of());
                }
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("MappedRegistry#bindAllTagsToEmpty is not available", e);
            }
            return this;
        }
    }
}
