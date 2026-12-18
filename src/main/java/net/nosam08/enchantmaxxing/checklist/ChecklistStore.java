package net.nosam08.enchantmaxxing.checklist;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;

import net.nosam08.enchantmaxxing.EnchantifyClient;
import net.nosam08.enchantmaxxing.profiles.ProfileStore;

/**
 * Per-world persistence for {@link Checklist}: hand marks, remembered sightings and the
 * "hide done" toggle, kept in {@code checklist.json} beside {@code profiles.json} in the folder
 * {@link ProfileStore} picks for the current world. Writes go through ProfileStore's IO thread.
 */
public final class ChecklistStore {

    private ChecklistStore() {}

    private static final String FILE = "checklist.json";

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    /** Serializes the checklist on the caller thread and queues the disk write. No-op when not in a world. */
    public static void save() {
        if (ProfileStore.world_dir() == null) return;
        byte[] bytes = GSON.toJson(Checklist.to_json()).getBytes(StandardCharsets.UTF_8);
        ProfileStore.write_async(FILE, bytes);
    }

    /** Replaces the checklist with what is saved for this world. A missing or unreadable file starts it empty. */
    public static void load() {
        Checklist.clear();
        Path dir = ProfileStore.world_dir();
        if (dir == null) return;

        Path file = dir.resolve(FILE);
        if (!Files.exists(file)) return;

        try {
            JsonElement root = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8));
            if (root != null && root.isJsonObject()) {
                Checklist.from_json(root.getAsJsonObject());
            } else {
                EnchantifyClient.LOGGER.warn("Ignoring malformed {}: not a JSON object", file);
            }
        } catch (Exception e) {
            EnchantifyClient.LOGGER.error("Failed to load enchantment checklist from {}", file, e);
            Checklist.clear();
        }
    }
}
