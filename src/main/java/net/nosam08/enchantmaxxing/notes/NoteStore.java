package net.nosam08.enchantmaxxing.notes;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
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
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.item.ItemStack;

/**
 * Saves item notes per world and per server, in {@code config/ftt/itemnotes/sp/<world>.json} for
 * singleplayer and {@code config/ftt/itemnotes/mp/<server>.json} for multiplayer. Notes load when you
 * join and are written on a background thread after every change.
 */
public final class NoteStore {

    private static final Path BASE = Path.of("config/ftt/itemnotes");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static final ExecutorService IO = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "ftt-itemnotes-io");
        t.setDaemon(true);
        return t;
    });

    static {
        // The writer is a daemon thread, so let a pending write finish when the game closes.
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            IO.shutdown();
            try { IO.awaitTermination(5, TimeUnit.SECONDS); } catch (InterruptedException ignored) {}
        }, "ftt-itemnotes-flush"));
    }

    /** This world's notes file, or null when not in a world. */
    private static Path file = null;
    /** Registry lookup of the active connection, needed to read and write items. */
    private static HolderLookup.Provider lookup = null;

    private NoteStore() {
    }

    /** Called once a world is joined: remembers where its notes live and loads them. */
    static void on_join(Minecraft client) {
        if (client.getConnection() == null) return;
        file = file_for(client);
        lookup = client.getConnection().registryAccess();
        load();
    }

    /** Called on leaving a world. Every change is already saved, so this only forgets the world. */
    static void on_disconnect() {
        file = null;
        lookup = null;
        ItemNotes.NOTES.clear();
    }

    private static Path file_for(Minecraft client) {
        if (client.hasSingleplayerServer() && client.getSingleplayerServer() != null) {
            String name = client.getSingleplayerServer().getWorldData().getLevelName();
            return BASE.resolve("sp").resolve(sanitize(name) + ".json");
        }
        ServerData server = client.getCurrentServer();
        return BASE.resolve("mp").resolve(sanitize(server != null ? server.ip : "unknown") + ".json");
    }

    /** Makes a world or server name safe to use as a file name. */
    static String sanitize(String raw) {
        String cleaned = raw == null ? "" : raw.replaceAll("[^a-zA-Z0-9._-]", "_");
        return cleaned.isEmpty() ? "unknown" : cleaned;
    }

    /** Writes this world's notes off the client thread. Does nothing when not in a world. */
    static void save() {
        if (file == null || lookup == null) return;

        RegistryOps<JsonElement> ops = RegistryOps.create(JsonOps.INSTANCE, lookup);
        JsonArray notes = new JsonArray();
        for (Map.Entry<NoteKey, String> entry : ItemNotes.NOTES.entrySet()) {
            JsonObject note = new JsonObject();
            note.add("item", ItemStack.CODEC.encodeStart(ops, entry.getKey().stack()).getOrThrow());
            note.addProperty("note", entry.getValue());
            notes.add(note);
        }
        JsonObject root = new JsonObject();
        root.add("notes", notes);

        final Path target = file;
        final byte[] bytes = GSON.toJson(root).getBytes(StandardCharsets.UTF_8);
        IO.execute(() -> {
            try {
                Files.createDirectories(target.getParent());
                Files.write(target, bytes);
            } catch (IOException e) {
                ItemNotesClient.LOGGER.error("Failed to save item notes", e);
            }
        });
    }

    /** Replaces the notes in memory with this world's saved notes. */
    static void load() {
        ItemNotes.NOTES.clear();
        if (file == null || lookup == null || !Files.exists(file)) return;

        RegistryOps<JsonElement> ops = RegistryOps.create(JsonOps.INSTANCE, lookup);
        try {
            JsonObject root = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
            JsonArray notes = root.getAsJsonArray("notes");
            if (notes == null) return;
            for (JsonElement element : notes) {
                try {
                    JsonObject note = element.getAsJsonObject();
                    ItemStack stack = ItemStack.CODEC.parse(ops, note.get("item")).getOrThrow();
                    String text = note.get("note").getAsString();
                    if (!text.isBlank()) ItemNotes.NOTES.put(new NoteKey(stack), text);
                } catch (Exception e) {
                    // One unreadable entry (e.g. an item from a removed mod) shouldn't lose the rest.
                    ItemNotesClient.LOGGER.warn("Skipping an item note that could not be read", e);
                }
            }
        } catch (Exception e) {
            ItemNotesClient.LOGGER.error("Failed to load item notes", e);
        }
    }
}
