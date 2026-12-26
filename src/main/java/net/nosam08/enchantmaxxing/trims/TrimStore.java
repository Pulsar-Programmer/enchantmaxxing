package net.nosam08.enchantmaxxing.trims;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParser;

import net.nosam08.enchantmaxxing.EnchantifyClient;
import net.nosam08.enchantmaxxing.profiles.ProfileStore;

/** Keeps the current world's {@link TrimPlan} in {@code trims.json}, in the folder {@link ProfileStore} picks. */
final class TrimStore {

    private static final String FILE = "trims.json";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    static final TrimPlan PLAN = new TrimPlan();

    private TrimStore() {}

    /** Call after every change. */
    static void save() {
        ProfileStore.write_async(FILE, GSON.toJson(PLAN.toJson()).getBytes(StandardCharsets.UTF_8));
    }

    static void load() {
        PLAN.clear();
        var dir = ProfileStore.world_dir();
        if (dir == null || !Files.exists(dir.resolve(FILE))) return;
        try {
            PLAN.fromJson(JsonParser.parseString(Files.readString(dir.resolve(FILE))).getAsJsonObject());
        } catch (Exception e) {
            EnchantifyClient.LOGGER.error("Failed to load the trim plan", e);
        }
    }
}
