package net.nosam08.enchantmaxxing.menus.skin;

import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import net.minecraft.client.Minecraft;
import net.nosam08.enchantmaxxing.EnchantifyClient;

/**
 * Keeps every known {@link MenuSkin} and which one the player picked. Every FTT surface, button,
 * label and scrollbar asks {@link #current()} as it draws, so switching skins changes open menus on
 * the very next frame.
 *
 * <p>Skins come from three places, later ones replacing earlier ones with the same id:
 * <ol>
 *   <li>{@link MenuSkin#CLASSIC}, built in code so there is always a skin;</li>
 *   <li>other mods, through {@code FttMenus.registerSkin};</li>
 *   <li>{@code assets/<namespace>/ftt_skins/*.json} in the mod and in resource packs.</li>
 * </ol>
 * The choice is saved in {@code config/ftt/skin.json}. Everything here runs on the render thread.
 */
public final class MenuSkins {
    private MenuSkins() {}

    private static final Path CHOICE_FILE = Path.of("config/ftt/skin.json");
    /** Resource folder scanned for skin files, in every namespace. */
    public static final String RESOURCE_FOLDER = "ftt_skins";
    /** How long a scan of the resource packs stays fresh before a newly opened menu scans again. */
    private static final long STALE_AFTER_NANOS = 5_000_000_000L;

    private static final Map<String, MenuSkin> FROM_MODS = new LinkedHashMap<>();
    private static Map<String, MenuSkin> skins = Map.of(MenuSkin.CLASSIC.id(), MenuSkin.CLASSIC);
    private static final List<String> PROBLEMS = new ArrayList<>();

    @Nullable private static String chosen;
    @Nullable private static MenuSkin override;
    private static long lastScan = 0;

    /** The skin menus should draw with right now. */
    public static MenuSkin current() {
        if (override != null) return override;
        if (chosen == null) chosen = readChoice();
        MenuSkin skin = skins.get(chosen);
        return skin != null ? skin : MenuSkin.CLASSIC;
    }

    /** Every skin, the classic look first, then FTT's own, then the rest by name. */
    public static List<MenuSkin> all() {
        List<MenuSkin> list = new ArrayList<>(skins.values());
        list.sort(Comparator
            .comparing((MenuSkin s) -> !s.id().equals(MenuSkin.CLASSIC.id()))
            .thenComparing(s -> !s.id().startsWith("enchantmaxxing:"))
            .thenComparing(MenuSkin::name, String.CASE_INSENSITIVE_ORDER));
        return list;
    }

    @Nullable
    public static MenuSkin get(String id) {
        return skins.get(MenuSkinParser.normalizeId(id));
    }

    /** Skin files that failed to load on the last scan, as "id: what's wrong". */
    public static List<String> problems() {
        return List.copyOf(PROBLEMS);
    }

    /** Picks the player's skin and remembers it. Unknown ids are ignored. */
    public static void choose(String id) {
        String normalized = MenuSkinParser.normalizeId(id);
        if (!skins.containsKey(normalized)) return;
        chosen = normalized;
        saveChoice(normalized);
    }

    /** Moves to the next ({@code +1}) or previous ({@code -1}) skin in {@link #all()}'s order. */
    public static MenuSkin cycle(int direction) {
        List<MenuSkin> list = all();
        String now = current().id();
        if (override != null) now = chosen == null ? MenuSkin.CLASSIC.id() : chosen;
        int index = 0;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).id().equals(now)) index = i;
        }
        MenuSkin next = list.get(Math.floorMod(index + direction, list.size()));
        choose(next.id());
        return next;
    }

    /**
     * Draws menus in {@code skin} until called again with {@code null}. A quick menu with its own
     * {@code "skin"} uses this while it's open, without changing the player's choice.
     */
    public static void override(@Nullable MenuSkin skin) {
        override = skin;
    }

    /** Adds a skin from another mod. Files with the same id still win, so packs can restyle it. */
    public static void register(MenuSkin skin) {
        FROM_MODS.put(skin.id(), skin);
        Map<String, MenuSkin> copy = new LinkedHashMap<>(skins);
        copy.putIfAbsent(skin.id(), skin);
        skins = copy;
    }

    /** Scans again if the last scan is more than a few seconds old, so pack changes show up on the next menu. */
    public static void refreshIfStale() {
        if (System.nanoTime() - lastScan > STALE_AFTER_NANOS) refresh();
    }

    /** Reads every skin file in the enabled resource packs again. */
    public static void refresh() {
        lastScan = System.nanoTime();
        Map<String, MenuSkin> known = new LinkedHashMap<>();
        known.put(MenuSkin.CLASSIC.id(), MenuSkin.CLASSIC);
        known.putAll(FROM_MODS);

        Map<String, JsonObject> files = new LinkedHashMap<>();
        PROBLEMS.clear();
        try {
            var resources = Minecraft.getInstance().getResourceManager()
                .listResources(RESOURCE_FOLDER, location -> location.getPath().endsWith(".json"));
            for (var entry : resources.entrySet()) {
                String path = entry.getKey().getPath();
                String name = path.substring(RESOURCE_FOLDER.length() + 1, path.length() - ".json".length());
                String id = entry.getKey().getNamespace() + ":" + name;
                try (Reader reader = entry.getValue().openAsReader()) {
                    JsonElement json = JsonParser.parseReader(reader);
                    if (!json.isJsonObject()) throw new IllegalArgumentException("a skin file must be an object { ... }");
                    files.put(id, json.getAsJsonObject());
                } catch (Exception e) {
                    PROBLEMS.add(id + ": " + e.getMessage());
                }
            }
        } catch (Exception e) {
            EnchantifyClient.LOGGER.error("Couldn't list FTT menu skins", e);
        }

        Map<String, MenuSkin> parsed = MenuSkinParser.parseAll(files, known, (id, problem) -> PROBLEMS.add(id + ": " + problem));
        for (String problem : PROBLEMS) {
            EnchantifyClient.LOGGER.warn("FTT menu skin {}", problem);
        }

        Map<String, MenuSkin> next = new LinkedHashMap<>(known);
        next.putAll(parsed);
        skins = next;
    }

    @Nullable
    private static String readChoice() {
        try {
            if (Files.exists(CHOICE_FILE)) {
                JsonObject json = JsonParser.parseString(Files.readString(CHOICE_FILE)).getAsJsonObject();
                if (json.has("skin")) return MenuSkinParser.normalizeId(json.get("skin").getAsString());
            }
        } catch (Exception e) {
            EnchantifyClient.LOGGER.warn("Couldn't read {}, using the classic skin", CHOICE_FILE, e);
        }
        return MenuSkin.CLASSIC.id();
    }

    private static void saveChoice(String id) {
        JsonObject json = new JsonObject();
        json.addProperty("skin", id);
        try {
            Files.createDirectories(CHOICE_FILE.getParent());
            Files.writeString(CHOICE_FILE, json.toString(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            EnchantifyClient.LOGGER.error("Couldn't save the menu skin choice", e);
        }
    }
}
