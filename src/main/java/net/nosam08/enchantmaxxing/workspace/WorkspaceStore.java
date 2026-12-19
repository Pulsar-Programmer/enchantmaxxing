package net.nosam08.enchantmaxxing.workspace;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.item.ItemStack;
import net.nosam08.enchantmaxxing.EnchantifyClient;
import net.nosam08.enchantmaxxing.sources.SourceKind;
import net.nosam08.enchantmaxxing.tooltips.ds.ItemStackKey;

/**
 * Saves the {@link Workspace} per world, as {@code workspace.json} next to {@code profiles.json}
 * ({@code config/ftt/sp/<world>} or {@code config/ftt/mp/<server>}). It works out that folder
 * the same way the profile store does, and writes on its own background thread.
 */
public final class WorkspaceStore {

    private static final Path BASE = Path.of("config/ftt");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final ExecutorService IO = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "ftt-workspace-io");
        t.setDaemon(true);
        return t;
    });

    private static Path dir = null;
    private static HolderLookup.Provider lookup = null;
    /** True while loading, so filling the grid doesn't write the file straight back. */
    private static boolean loading = false;

    private WorkspaceStore() {}

    private static Path world_dir(Minecraft client) {
        if (client.hasSingleplayerServer() && client.getSingleplayerServer() != null) {
            return BASE.resolve("sp").resolve(sanitize(client.getSingleplayerServer().getWorldData().getLevelName()));
        }
        ServerData server = client.getCurrentServer();
        return BASE.resolve("mp").resolve(sanitize(server != null ? server.ip : "unknown"));
    }

    private static String sanitize(String raw) {
        String cleaned = raw == null ? "" : raw.replaceAll("[^a-zA-Z0-9._-]", "_");
        return cleaned.isEmpty() ? "unknown" : cleaned;
    }

    /** Loads this world's workspace. Call after the profiles load, so the saved focus can find its task. */
    public static void on_join(Minecraft client) {
        if (client.getConnection() == null) return;
        dir = world_dir(client);
        lookup = client.getConnection().registryAccess();
        load();
    }

    /** Writes the workspace and forgets the world. */
    public static void on_disconnect() {
        save();
        dir = null;
        lookup = null;
        Workspace.reset();
    }

    /** Queues a write of the current workspace. No-op outside a world. */
    public static void save() {
        if (loading || dir == null || lookup == null) return;
        RegistryOps<JsonElement> ops = RegistryOps.create(JsonOps.INSTANCE, lookup);

        JsonArray slots = new JsonArray();
        for (int slot : Workspace.filled()) {
            Workspace.Entry e = Workspace.at(slot);
            JsonObject o = new JsonObject();
            o.addProperty("slot", slot);
            o.add("item", ItemStack.CODEC.encodeStart(ops, e.stack).getOrThrow());
            o.addProperty("origin", e.origin.id);
            slots.add(o);
        }
        JsonObject root = new JsonObject();
        root.add("slots", slots);
        root.addProperty("base", Workspace.baseSlot);
        if (Workspace.focus != null && !Workspace.focus.inner().isEmpty()) {
            root.add("focus", ItemStack.CODEC.encodeStart(ops, Workspace.focus.inner()).getOrThrow());
        }

        final Path target = dir;
        final byte[] bytes = GSON.toJson(root).getBytes(StandardCharsets.UTF_8);
        IO.execute(() -> {
            try {
                Files.createDirectories(target);
                Files.write(target.resolve("workspace.json"), bytes);
            } catch (IOException ex) {
                EnchantifyClient.LOGGER.error("Failed to save the anvil workspace", ex);
            }
        });
    }

    /** Replaces the workspace with what's saved for this world. Items that fail to load are skipped. */
    public static void load() {
        Workspace.reset();
        if (dir == null || lookup == null) return;
        Path file = dir.resolve("workspace.json");
        if (!Files.exists(file)) return;

        RegistryOps<JsonElement> ops = RegistryOps.create(JsonOps.INSTANCE, lookup);
        loading = true;
        try {
            JsonObject root = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
            JsonArray slots = root.getAsJsonArray("slots");
            if (slots != null) {
                for (JsonElement el : slots) {
                    try {
                        JsonObject o = el.getAsJsonObject();
                        ItemStack stack = ItemStack.CODEC.parse(ops, o.get("item")).getOrThrow();
                        SourceKind origin = o.has("origin") ? SourceKind.byId(o.get("origin").getAsString()) : null;
                        Workspace.put(o.get("slot").getAsInt(), new Workspace.Entry(stack, origin));
                    } catch (Exception skip) {
                        EnchantifyClient.LOGGER.warn("Skipped a workspace item that didn't load", skip);
                    }
                }
            }
            if (root.has("base")) {
                int base = root.get("base").getAsInt();
                Workspace.baseSlot = Workspace.at(base) != null ? base : -1;
            }
            if (root.has("focus")) {
                ItemStack focus = ItemStack.CODEC.parse(ops, root.get("focus")).getOrThrow();
                Workspace.focus = new ItemStackKey(focus);
            }
        } catch (Exception e) {
            EnchantifyClient.LOGGER.error("Failed to load the anvil workspace", e);
        } finally {
            loading = false;
        }
    }
}
