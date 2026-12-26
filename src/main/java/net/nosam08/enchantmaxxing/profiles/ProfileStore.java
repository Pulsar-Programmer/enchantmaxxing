package net.nosam08.enchantmaxxing.profiles;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.nosam08.enchantmaxxing.EnchantifyClient;
import net.nosam08.enchantmaxxing.tooltips.Enchantips;
import net.nosam08.enchantmaxxing.tooltips.ds.EnchantmaxProfile;
import net.nosam08.enchantmaxxing.tooltips.ds.ItemStackKey;

/**
 * Per-world persistence for the enchant profiles held in {@link Enchantips#ACTIVE_TASKS}.
 *
 * Mirrors JourneyMap's layout: singleplayer worlds save under {@code config/ftt/sp/<world>},
 * multiplayer servers under {@code config/ftt/mp/<server>}. The active profiles are reloaded
 * when joining a world and rewritten on every change so they survive across saves and crashes.
 */
public class ProfileStore {
    private static final Path BASE = Path.of("config/ftt");

    /** Reused across saves — building a Gson per write is needless allocation. */
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    /** Single background thread for disk writes so the client thread never blocks on I/O. */
    private static final ExecutorService IO = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "ftt-profile-io");
        t.setDaemon(true);
        return t;
    });

    static {
        // Daemon writer would be killed mid-write on game close; drain it on shutdown.
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            IO.shutdown();
            try { IO.awaitTermination(5, TimeUnit.SECONDS); } catch (InterruptedException ignored) {}
        }, "ftt-profile-flush"));
    }

    /** Directory for the world we are currently connected to (null when disconnected). */
    private static Path current_dir = null;
    /** Registry lookup from the active connection, needed to (de)serialize items and enchantments. */
    private static HolderLookup.Provider lookup = null;

    /** Resolves the per-world directory the way JourneyMap does. */
    private static Path world_dir(Minecraft client) {
        if (client.hasSingleplayerServer() && client.getSingleplayerServer() != null) {
            String name = client.getSingleplayerServer().getWorldData().getLevelName();
            return BASE.resolve("sp").resolve(sanitize(name));
        }
        ServerData server = client.getCurrentServer();
        String name = server != null ? server.ip : "unknown";
        return BASE.resolve("mp").resolve(sanitize(name));
    }

    /** Strips characters that are illegal or awkward in folder names. */
    private static String sanitize(String raw) {
        String cleaned = raw == null ? "" : raw.replaceAll("[^a-zA-Z0-9._-]", "_");
        return cleaned.isEmpty() ? "unknown" : cleaned;
    }

    /** Called once a world is fully joined: caches the world context and loads its profiles. */
    public static void on_join(Minecraft client) {
        if (client.getConnection() == null) return;
        current_dir = world_dir(client);
        lookup = client.getConnection().registryAccess();
        load();
    }

    /** Called on disconnect: flushes profiles and forgets the world context. */
    public static void on_disconnect() {
        save();
        current_dir = null;
        lookup = null;
        Enchantips.ACTIVE_TASKS.clear();
    }

    /** Folder of the world we are connected to, or null when not in a world. Shared with
     * {@link net.nosam08.enchantmaxxing.notes.ItemNotes}, which keeps its notes beside the profiles. */
    public static Path world_directory() {
        return current_dir;
    }

    /** Registry lookup of the active connection, or null when not in a world. */
    public static HolderLookup.Provider registry_lookup() {
        return lookup;
    }

    /** Queues a write of {@code bytes} to {@code name} inside {@code dir} on the profile I/O thread,
     * so every per-world file is written off the client thread and in order. */
    public static void write_async(Path dir, String name, byte[] bytes) {
        IO.execute(() -> {
            try {
                Files.createDirectories(dir);
                Files.write(dir.resolve(name), bytes);
            } catch (IOException e) {
                EnchantifyClient.LOGGER.error("Failed to save {}", name, e);
            }
        });
    }

    private static Path file() {
        return current_dir.resolve("profiles.json");
    }

    /** Serializes the current active tasks (cheap, on the caller thread) and queues the disk
     * write on the background thread. No-op when not in a world. */
    public static void save() {
        if (current_dir == null || lookup == null) return;

        RegistryOps<JsonElement> ops = RegistryOps.create(JsonOps.INSTANCE, lookup);
        JsonArray tasks = new JsonArray();

        for (Map.Entry<ItemStackKey, EnchantmaxProfile> entry : Enchantips.ACTIVE_TASKS.entrySet()) {
            ItemStack stack = entry.getKey().inner();
            if (stack == null || stack.isEmpty()) continue;

            JsonObject task = new JsonObject();
            task.add("item", ItemStack.CODEC.encodeStart(ops, stack).getOrThrow());

            JsonArray profile = new JsonArray();
            for (EnchantmentInstance ple : entry.getValue().profile) {
                JsonObject p = new JsonObject();
                p.addProperty("id", ple.enchantment().getRegisteredName());
                p.addProperty("level", ple.level());
                profile.add(p);
            }
            task.add("profile", profile);

            // Persist the solved combine order so it isn't recomputed (an expensive DP) next launch.
            var solved = net.nosam08.enchantmaxxing.aom.actors.AnvilOrdering.peek(entry.getKey(), entry.getValue());
            if (solved != null) {
                task.addProperty("order", solved.getA());
                task.addProperty("cost", solved.getB());
            }

            tasks.add(task);
        }

        JsonObject root = new JsonObject();
        root.add("tasks", tasks);

        // Snapshot path + bytes now, then hand the blocking write off-thread.
        final Path dir = current_dir;
        final byte[] bytes = GSON.toJson(root).getBytes(StandardCharsets.UTF_8);
        IO.execute(() -> write(dir, bytes));
    }

    private static void write(Path dir, byte[] bytes) {
        try {
            Files.createDirectories(dir);
            Files.write(dir.resolve("profiles.json"), bytes);
        } catch (IOException e) {
            EnchantifyClient.LOGGER.error("Failed to save enchant profiles", e);
        }
    }

    /** Replaces the in-memory active tasks with whatever is saved for this world. */
    public static void load() {
        Enchantips.ACTIVE_TASKS.clear();
        if (current_dir == null || lookup == null) return;

        Path file = file();
        if (!Files.exists(file)) return;

        RegistryOps<JsonElement> ops = RegistryOps.create(JsonOps.INSTANCE, lookup);
        HolderLookup.RegistryLookup<Enchantment> enchantments = lookup.lookupOrThrow(Registries.ENCHANTMENT);

        try {
            String content = Files.readString(file);
            JsonObject root = JsonParser.parseString(content).getAsJsonObject();
            JsonArray tasks = root.getAsJsonArray("tasks");
            if (tasks == null) return;

            for (JsonElement element : tasks) {
                JsonObject task = element.getAsJsonObject();

                ItemStack stack = ItemStack.CODEC.parse(ops, task.get("item")).getOrThrow();
                EnchantmaxProfile profile = new EnchantmaxProfile();

                for (JsonElement pe : task.getAsJsonArray("profile")) {
                    JsonObject p = pe.getAsJsonObject();
                    Identifier id = Identifier.tryParse(p.get("id").getAsString());
                    if (id == null) continue;
                    int level = p.get("level").getAsInt();

                    Optional<Holder.Reference<Enchantment>> ref =
                        enchantments.get(ResourceKey.create(Registries.ENCHANTMENT, id));
                    ref.ifPresent(reference -> profile.profile.add(new EnchantmentInstance(reference, level)));
                }

                if (!profile.profile.isEmpty()) {
                    ItemStackKey key = new ItemStackKey(stack);
                    Enchantips.ACTIVE_TASKS.put(key, profile);

                    // Restore the previously-solved order so the menu doesn't recompute it.
                    if (task.has("order") && task.has("cost")) {
                        net.nosam08.enchantmaxxing.aom.actors.AnvilOrdering.seed(
                            key, profile, task.get("order").getAsString(), task.get("cost").getAsInt());
                    }
                }
            }
        } catch (Exception e) {
            EnchantifyClient.LOGGER.error("Failed to load enchant profiles", e);
        }
    }
}
