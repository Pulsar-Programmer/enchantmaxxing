package net.nosam08.enchantmaxxing.menus.quick;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import net.nosam08.enchantmaxxing.menus.skin.SkinColors;

/**
 * Reads quick-menu files. It is forgiving where it can be: a button with a mistake still shows up,
 * greyed out, with the mistake in its tooltip, so whoever wrote the file sees what to fix right
 * there in the game instead of digging through the log. Only a file that isn't a menu at all (no
 * buttons, not an object) is rejected outright.
 *
 * <p>Plain Java on purpose, so it is tested without the game (see {@code tests/QuickMenuParserTest}).
 */
public final class QuickMenuParser {
    private QuickMenuParser() {}

    /** Most buttons one menu may have, so a typo'd generator can't build a menu that hangs the screen. */
    public static final int MAX_BUTTONS = 64;
    /** Columns are clamped to this; wider grids don't fit a 1080p GUI-scale-3 screen. */
    public static final int MAX_COLUMNS = 6;

    /** Menus that FTT knows how to pin a button into. */
    public static final Set<String> PIN_SLOTS = Set.of("ftt:maxing_bar", "ftt:anvil_order", "ftt:hub");

    /** What parsing produced: the menu, plus notes about anything that was skipped or adjusted. */
    public record Result(QuickMenuDef menu, List<String> warnings) {}

    public static Result parse(String id, JsonObject json, QuickMenuDef.Source source) {
        List<String> warnings = new ArrayList<>();

        QuickMenuDef.Text title = json.has("title")
            ? text(json.get("title"), "title")
            : QuickMenuDef.Text.literal(prettyName(id));

        String icon = json.has("icon") ? json.get("icon").getAsString() : null;
        String skin = json.has("skin") ? json.get("skin").getAsString() : null;

        int columns = 1;
        if (json.has("columns")) {
            columns = json.get("columns").getAsInt();
            if (columns < 1 || columns > MAX_COLUMNS) {
                warnings.add("columns must be 1 to " + MAX_COLUMNS + ", using " + clamp(columns, 1, MAX_COLUMNS));
                columns = clamp(columns, 1, MAX_COLUMNS);
            }
        }

        List<String> pinTo = new ArrayList<>();
        JsonElement pins = json.get("pin_to");
        if (pins != null) {
            for (JsonElement pin : pins.isJsonArray() ? pins.getAsJsonArray() : single(pins)) {
                String slot = pin.getAsString();
                if (PIN_SLOTS.contains(slot)) pinTo.add(slot);
                else warnings.add("pin_to: \"" + slot + "\" isn't one of " + String.join(", ", PIN_SLOTS.stream().sorted().toList()));
            }
        }

        JsonElement buttonsJson = json.get("buttons");
        if (buttonsJson == null || !buttonsJson.isJsonArray() || buttonsJson.getAsJsonArray().isEmpty()) {
            throw new IllegalArgumentException("a menu needs a \"buttons\": [ ... ] list with at least one button");
        }

        List<QuickMenuDef.ButtonDef> buttons = new ArrayList<>();
        int index = 0;
        for (JsonElement element : buttonsJson.getAsJsonArray()) {
            index++;
            if (buttons.size() >= MAX_BUTTONS) {
                warnings.add("only the first " + MAX_BUTTONS + " buttons are shown");
                break;
            }
            buttons.add(button(element, index));
        }

        return new Result(new QuickMenuDef(id, title, icon, skin, columns, List.copyOf(pinTo), List.copyOf(buttons), source),
            List.copyOf(warnings));
    }

    /** Reads one button. Mistakes become the button's {@code problem} rather than an exception. */
    static QuickMenuDef.ButtonDef button(JsonElement element, int index) {
        QuickMenuDef.Text fallbackLabel = QuickMenuDef.Text.literal("Button " + index);
        if (!element.isJsonObject()) {
            return new QuickMenuDef.ButtonDef(fallbackLabel, null, false, null, null, "ftt:none", new JsonObject(),
                "button " + index + " must be an object { \"label\": ..., \"action\": ... }");
        }
        JsonObject json = element.getAsJsonObject();

        String problem = null;
        QuickMenuDef.Text label = fallbackLabel;
        try {
            if (json.has("label")) label = text(json.get("label"), "label");
            else if (!json.has("icon")) problem = "needs a \"label\" (or an \"icon\")";
        } catch (IllegalArgumentException e) {
            problem = e.getMessage();
        }

        String icon = json.has("icon") ? json.get("icon").getAsString() : null;
        boolean iconOnly = json.has("icon_only") && json.get("icon_only").getAsBoolean();
        if (iconOnly && icon == null) {
            iconOnly = false;
            if (problem == null) problem = "icon_only needs an \"icon\"";
        }

        QuickMenuDef.Text tooltip = null;
        Integer color = null;
        try {
            if (json.has("tooltip")) tooltip = text(json.get("tooltip"), "tooltip");
            if (json.has("color")) color = SkinColors.argb(json.get("color"));
        } catch (IllegalArgumentException e) {
            if (problem == null) problem = e.getMessage();
        }

        String action = "ftt:none";
        JsonObject params = new JsonObject();
        JsonElement actionJson = json.get("action");
        if (actionJson == null) {
            if (problem == null) problem = "needs an \"action\"";
        } else if (actionJson.isJsonPrimitive()) {
            // Shorthand: "action": "ftt:anvil_order".
            action = normalizeAction(actionJson.getAsString());
        } else if (actionJson.isJsonObject()) {
            params = actionJson.getAsJsonObject().deepCopy();
            if (params.has("type")) {
                action = normalizeAction(params.remove("type").getAsString());
            } else if (problem == null) {
                problem = "the action needs a \"type\"";
            }
        } else if (problem == null) {
            problem = "\"action\" must be a type like \"ftt:maxing\" or an object { \"type\": ... }";
        }

        return new QuickMenuDef.ButtonDef(label, icon, iconOnly, tooltip, color, action, params, problem);
    }

    /** {@code "command"} and {@code "ftt:command"} are the same; bare built-in names get FTT's namespace. */
    public static String normalizeAction(String action) {
        String trimmed = action.trim();
        if (trimmed.contains(":")) return trimmed;
        return "ftt:" + trimmed;
    }

    /** A plain string is shown as written; {@code {"translate": "key"}} is looked up; {@code {"text": ...}} is plain too. */
    static QuickMenuDef.Text text(JsonElement element, String field) {
        if (element.isJsonPrimitive()) return QuickMenuDef.Text.literal(element.getAsString());
        if (element.isJsonObject()) {
            JsonObject json = element.getAsJsonObject();
            if (json.has("translate")) return QuickMenuDef.Text.key(json.get("translate").getAsString());
            if (json.has("text")) return QuickMenuDef.Text.literal(json.get("text").getAsString());
        }
        throw new IllegalArgumentException(field + " must be text, or { \"translate\": \"some.key\" }");
    }

    /** {@code player:my_kit} becomes {@code My Kit}, for menus without a title. */
    public static String prettyName(String id) {
        String name = id.contains(":") ? id.substring(id.indexOf(':') + 1) : id;
        name = name.substring(name.lastIndexOf('/') + 1).replace('_', ' ').replace('-', ' ').trim();
        StringBuilder out = new StringBuilder();
        for (String word : name.split(" +")) {
            if (word.isEmpty()) continue;
            if (!out.isEmpty()) out.append(' ');
            out.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return out.isEmpty() ? id : out.toString();
    }

    private static JsonArray single(JsonElement element) {
        JsonArray array = new JsonArray();
        array.add(element);
        return array;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
