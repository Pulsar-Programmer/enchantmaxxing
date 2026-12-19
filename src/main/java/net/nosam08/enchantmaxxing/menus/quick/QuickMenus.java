package net.nosam08.enchantmaxxing.menus.quick;

import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.jetbrains.annotations.Nullable;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;

import net.minecraft.client.Minecraft;
import net.nosam08.enchantmaxxing.EnchantifyClient;
import net.nosam08.enchantmaxxing.menus.api.FttMenus;

/**
 * Finds every quick menu: the player's own files, menus in resource packs and mods' assets, and
 * menus mods register in code. When two share an id, the player's file wins, then a pack's, then
 * the mod's, so anything can be reworked by whoever is closer to the player.
 */
public final class QuickMenus {
    private QuickMenus() {}

    /** Where the player's own menus live. */
    public static final Path DIR = Path.of("config/ftt/menus");
    /** Resource folder scanned for menu files, in every namespace. */
    public static final String RESOURCE_FOLDER = "ftt_menus";
    /** Namespace given to the player's own menus. */
    public static final String PLAYER_NAMESPACE = "player";

    private static final long STALE_AFTER_NANOS = 5_000_000_000L;

    private static Map<String, QuickMenuDef> menus = Map.of();
    private static List<String> problems = List.of();
    private static long lastScan = 0;

    /** Every menu, the player's own first, then by title. */
    public static List<QuickMenuDef> all() {
        if (lastScan == 0) reload();
        List<QuickMenuDef> list = new ArrayList<>(menus.values());
        list.sort(Comparator
            .comparing((QuickMenuDef m) -> m.source() != QuickMenuDef.Source.PLAYER)
            .thenComparing(m -> m.title().value(), String.CASE_INSENSITIVE_ORDER));
        return list;
    }

    /** Menus that asked to be pinned into the given FTT menu. */
    public static List<QuickMenuDef> pinnedTo(String slot) {
        return all().stream().filter(m -> m.pinTo().contains(slot)).toList();
    }

    /**
     * A menu by id. {@code "my_kit"} with no namespace finds the player's {@code player:my_kit} first,
     * then any other menu with that name.
     */
    @Nullable
    public static QuickMenuDef get(String id) {
        if (lastScan == 0) reload();
        String trimmed = id.trim();
        if (trimmed.contains(":")) return menus.get(trimmed);
        QuickMenuDef own = menus.get(PLAYER_NAMESPACE + ":" + trimmed);
        if (own != null) return own;
        for (QuickMenuDef menu : menus.values()) {
            if (menu.id().endsWith(":" + trimmed)) return menu;
        }
        return null;
    }

    /** Menu files that couldn't be read, or had parts skipped, as "file: what's wrong". */
    public static List<String> problems() {
        return problems;
    }

    public static void refreshIfStale() {
        if (System.nanoTime() - lastScan > STALE_AFTER_NANOS) reload();
    }

    /** Reads every menu again. Quick: a handful of small JSON files. */
    public static void reload() {
        lastScan = System.nanoTime();
        Map<String, QuickMenuDef> found = new LinkedHashMap<>(FttMenus.menus());
        List<String> issues = new ArrayList<>();

        try {
            var resources = Minecraft.getInstance().getResourceManager()
                .listResources(RESOURCE_FOLDER, location -> location.getPath().endsWith(".json"));
            for (var entry : resources.entrySet()) {
                String path = entry.getKey().getPath();
                String name = path.substring(RESOURCE_FOLDER.length() + 1, path.length() - ".json".length());
                String id = entry.getKey().getNamespace() + ":" + name;
                try (Reader reader = entry.getValue().openAsReader()) {
                    add(found, issues, id, JsonParser.parseReader(reader), QuickMenuDef.Source.RESOURCE_PACK);
                } catch (Exception e) {
                    issues.add(id + ": " + e.getMessage());
                }
            }
        } catch (Exception e) {
            EnchantifyClient.LOGGER.error("Couldn't list FTT menus in resource packs", e);
        }

        if (Files.isDirectory(DIR)) {
            try (Stream<Path> files = Files.list(DIR)) {
                for (Path file : files.filter(p -> p.getFileName().toString().endsWith(".json")).sorted().toList()) {
                    String fileName = file.getFileName().toString();
                    String id = PLAYER_NAMESPACE + ":" + fileName.substring(0, fileName.length() - ".json".length());
                    try {
                        add(found, issues, id, JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)),
                            QuickMenuDef.Source.PLAYER);
                    } catch (Exception e) {
                        issues.add(fileName + ": " + e.getMessage());
                    }
                }
            } catch (Exception e) {
                EnchantifyClient.LOGGER.error("Couldn't list {}", DIR, e);
            }
        }

        for (String issue : issues) {
            EnchantifyClient.LOGGER.warn("FTT menu {}", issue);
        }
        menus = found;
        problems = List.copyOf(issues);
    }

    private static void add(Map<String, QuickMenuDef> found, List<String> issues, String id, JsonElement json,
                            QuickMenuDef.Source source) {
        if (!json.isJsonObject()) {
            issues.add(id + ": a menu file must be an object { ... }");
            return;
        }
        try {
            QuickMenuParser.Result result = QuickMenuParser.parse(id, json.getAsJsonObject(), source);
            for (String warning : result.warnings()) issues.add(id + ": " + warning);
            found.put(id, result.menu());
        } catch (RuntimeException e) {
            issues.add(id + ": " + e.getMessage());
        }
    }

    /**
     * Writes a small example menu the first time the hub opens, so there's something to click and
     * a file to copy. Never overwrites: once the folder exists it's the player's.
     */
    public static void writeStarterIfMissing() {
        if (Files.exists(DIR)) return;
        String starter = """
            {
              "_help": "Your own FTT menu. Copy this file to make more. Guide: docs/custom-menus.md in the mod's GitHub repo.",
              "title": "My First Menu",
              "icon": "minecraft:enchanted_book",
              "columns": 2,
              "buttons": [
                { "label": "Max this item", "icon": "minecraft:enchanting_table", "action": "ftt:maxing" },
                { "label": "Anvil order", "icon": "minecraft:anvil", "action": "ftt:anvil_order" },
                {
                  "label": "Default build",
                  "icon": "minecraft:netherite_sword",
                  "tooltip": "Starts the Default profile on the item in your hand",
                  "action": { "type": "ftt:profile", "profile": "default" }
                },
                { "label": "Next skin", "icon": "minecraft:amethyst_shard", "action": { "type": "ftt:skin", "skin": "next" } }
              ]
            }
            """;
        try {
            Files.createDirectories(DIR);
            Files.writeString(DIR.resolve("my_first_menu.json"), starter, StandardCharsets.UTF_8);
        } catch (Exception e) {
            EnchantifyClient.LOGGER.error("Couldn't write the example menu to {}", DIR, e);
        }
    }
}
