package net.nosam08.enchantmaxxing.menus.skin;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/**
 * Turns skin files into {@link MenuSkin}s. A file only has to list what it changes: everything
 * else comes from the skin it {@code "extends"} (or from {@link MenuSkin#CLASSIC} when it names
 * none), so a pack that only wants purple buttons can be four lines long.
 *
 * <p>Plain Java on purpose, so it is tested without the game (see {@code tests/MenuSkinParserTest}).
 */
public final class MenuSkinParser {
    private MenuSkinParser() {}

    /**
     * Reads one skin file on top of {@code base}. Throws {@link IllegalArgumentException} naming the
     * field when something in the file can't be read, so the log says exactly what to fix.
     */
    public static MenuSkin parse(String id, JsonObject json, MenuSkin base) {
        String name = json.has("name") ? json.get("name").getAsString() : MenuSkin.shortName(id);

        int backdropTop = base.backdropTop();
        int backdropBottom = base.backdropBottom();
        JsonObject backdrop = object(json, "backdrop");
        if (backdrop != null) {
            if (backdrop.has("color")) {
                backdropTop = backdropBottom = color(backdrop, "color", 0, "backdrop");
            }
            backdropTop = color(backdrop, "top", backdropTop, "backdrop");
            backdropBottom = color(backdrop, "bottom", backdropBottom, "backdrop");
        }

        MenuSkin.Panel panel = panel(object(json, "panel"), base.panel(), "panel");
        MenuSkin.Panel lightPanel = panel(object(json, "light_panel"), base.lightPanel(), "light_panel");

        MenuSkin.Inset inset = base.inset();
        JsonObject insetJson = object(json, "inset");
        if (insetJson != null) {
            inset = new MenuSkin.Inset(
                color(insetJson, "fill", inset.fill(), "inset"),
                color(insetJson, "shadow", inset.shadow(), "inset"),
                color(insetJson, "light", inset.light(), "inset"));
        }

        int text = color(json, "text", base.text(), "");

        MenuSkin.ButtonStyle button = button(object(json, "button"), base.button());
        MenuSkin.ScrollbarStyle scrollbar = scrollbar(object(json, "scrollbar"), base.scrollbar());

        Map<Integer, SkinColors.Parsed> recolor = new HashMap<>(base.recolor());
        JsonObject recolorJson = object(json, "recolor");
        if (recolorJson != null) {
            for (var entry : recolorJson.entrySet()) {
                int from;
                try {
                    from = SkinColors.parse(entry.getKey()).argb() & 0xFFFFFF;
                } catch (IllegalArgumentException e) {
                    throw new IllegalArgumentException("recolor: " + e.getMessage());
                }
                try {
                    recolor.put(from, SkinColors.parse(entry.getValue()));
                } catch (IllegalArgumentException e) {
                    throw new IllegalArgumentException("recolor." + entry.getKey() + ": " + e.getMessage());
                }
            }
        }

        return new MenuSkin(id, name, backdropTop, backdropBottom, panel, lightPanel, inset, text, button, scrollbar,
            Map.copyOf(recolor));
    }

    /**
     * Parses a whole set of skin files, following {@code "extends"} so each file builds on its parent,
     * whatever order the files were found in. A file that can't be read, extends a skin that doesn't
     * exist, or is part of an extends loop is skipped and reported to {@code onError}; the rest still load.
     *
     * @param files skin id to file contents
     * @param known skins that already exist (the built-in classic, skins from mods) that files may extend
     */
    public static Map<String, MenuSkin> parseAll(Map<String, JsonObject> files, Map<String, MenuSkin> known,
                                                 BiConsumer<String, String> onError) {
        Map<String, MenuSkin> done = new LinkedHashMap<>();
        Set<String> failed = new LinkedHashSet<>();
        for (String id : files.keySet()) {
            resolve(id, files, known, done, failed, new LinkedHashSet<>(), onError);
        }
        return done;
    }

    private static MenuSkin resolve(String id, Map<String, JsonObject> files, Map<String, MenuSkin> known,
                                    Map<String, MenuSkin> done, Set<String> failed, Set<String> visiting,
                                    BiConsumer<String, String> onError) {
        if (done.containsKey(id)) return done.get(id);
        if (failed.contains(id)) return null;
        JsonObject json = files.get(id);
        if (json == null) return known.get(id);

        if (!visiting.add(id)) {
            failed.add(id);
            onError.accept(id, "extends loop: " + String.join(" -> ", List.copyOf(visiting)) + " -> " + id);
            return null;
        }

        MenuSkin base = MenuSkin.CLASSIC;
        if (json.has("extends")) {
            String parentId = normalizeId(json.get("extends").getAsString());
            MenuSkin parent = resolve(parentId, files, known, done, failed, visiting, onError);
            if (parent == null) {
                // A loop already reported itself on the skin that closed it; don't report each link again.
                boolean inLoop = visiting.contains(parentId) || failed.contains(id);
                failed.add(id);
                if (!inLoop) {
                    onError.accept(id, files.containsKey(parentId)
                        ? "extends \"" + parentId + "\", which failed to load"
                        : "extends \"" + parentId + "\", which isn't a skin");
                }
                visiting.remove(id);
                return null;
            }
            base = parent;
        }

        try {
            MenuSkin skin = parse(id, json, base);
            done.put(id, skin);
            return skin;
        } catch (RuntimeException e) {
            failed.add(id);
            onError.accept(id, e.getMessage());
            return null;
        } finally {
            visiting.remove(id);
        }
    }

    /** Skin ids without a namespace mean FTT's own: {@code "nether"} is {@code "enchantmaxxing:nether"}. */
    public static String normalizeId(String id) {
        String trimmed = id.trim();
        return trimmed.contains(":") ? trimmed : "enchantmaxxing:" + trimmed;
    }

    private static MenuSkin.Panel panel(JsonObject json, MenuSkin.Panel base, String field) {
        if (json == null) return base;
        return new MenuSkin.Panel(
            color(json, "fill", base.fill(), field),
            color(json, "light", base.light(), field),
            color(json, "shade", base.shade(), field),
            color(json, "rim", base.rim(), field));
    }

    private static MenuSkin.ButtonStyle button(JsonObject json, MenuSkin.ButtonStyle base) {
        if (json == null) return base;
        boolean flat = base.flat();
        if (json.has("style")) {
            String style = json.get("style").getAsString();
            flat = switch (style) {
                case "flat" -> true;
                case "sprites" -> false;
                default -> throw new IllegalArgumentException("button.style must be \"sprites\" or \"flat\", not \"" + style + "\"");
            };
        }
        String sprite = base.sprite(), hovered = base.hoveredSprite(), disabled = base.disabledSprite();
        JsonObject sprites = object(json, "sprites");
        if (sprites != null) {
            sprite = string(sprites, "normal", sprite);
            hovered = string(sprites, "hovered", hovered);
            disabled = string(sprites, "disabled", disabled);
        }
        return new MenuSkin.ButtonStyle(
            flat, sprite, hovered, disabled,
            color(json, "fill", base.fill(), "button"),
            color(json, "hovered_fill", base.hoveredFill(), "button"),
            color(json, "disabled_fill", base.disabledFill(), "button"),
            color(json, "border", base.border(), "button"),
            color(json, "hovered_border", base.hoveredBorder(), "button"),
            color(json, "text", base.textColor(), "button"),
            color(json, "hovered_text", base.hoveredText(), "button"),
            color(json, "disabled_text", base.disabledText(), "button"),
            json.has("text_shadow") ? json.get("text_shadow").getAsBoolean() : base.textShadow());
    }

    private static MenuSkin.ScrollbarStyle scrollbar(JsonObject json, MenuSkin.ScrollbarStyle base) {
        if (json == null) return base;
        boolean flat = base.flat();
        if (json.has("style")) {
            String style = json.get("style").getAsString();
            flat = switch (style) {
                case "flat" -> true;
                case "sprites" -> false;
                default -> throw new IllegalArgumentException("scrollbar.style must be \"sprites\" or \"flat\", not \"" + style + "\"");
            };
        }
        String trackSprite = base.trackSprite(), handleSprite = base.handleSprite();
        JsonObject sprites = object(json, "sprites");
        if (sprites != null) {
            trackSprite = string(sprites, "track", trackSprite);
            handleSprite = string(sprites, "handle", handleSprite);
        }
        return new MenuSkin.ScrollbarStyle(flat, trackSprite, handleSprite,
            color(json, "track", base.track(), "scrollbar"),
            color(json, "handle", base.handle(), "scrollbar"));
    }

    private static JsonObject object(JsonObject json, String key) {
        JsonElement element = json.get(key);
        if (element == null || element.isJsonNull()) return null;
        if (!element.isJsonObject()) throw new IllegalArgumentException("\"" + key + "\" must be an object { ... }");
        return element.getAsJsonObject();
    }

    private static String string(JsonObject json, String key, String fallback) {
        return json.has(key) ? json.get(key).getAsString() : fallback;
    }

    private static int color(JsonObject json, String key, int fallback, String where) {
        if (!json.has(key)) return fallback;
        try {
            return SkinColors.argb(json.get(key));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException((where.isEmpty() ? "" : where + ".") + key + ": " + e.getMessage());
        }
    }
}
