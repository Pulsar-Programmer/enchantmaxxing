package net.nosam08.enchantmaxxing.menus.skin;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

/**
 * Reads colors written in skin and menu files. Accepts {@code "#RRGGBB"} (fully opaque),
 * {@code "#AARRGGBB"}, the same with {@code 0x} in front, and plain JSON numbers (taken as ARGB, so
 * a number without an alpha byte is see-through; that is why the docs use the string forms).
 *
 * <p>Plain Java on purpose: no Minecraft classes, so it can be tested without the game.
 */
public final class SkinColors {
    private SkinColors() {}

    /** A parsed color, and whether the file gave its alpha or left it to the color it replaces. */
    public record Parsed(int argb, boolean hasAlpha) {}

    /** Parses one color, throwing {@link IllegalArgumentException} with a readable message if it is not one. */
    public static Parsed parse(JsonElement element) {
        if (element == null || element.isJsonNull()) {
            throw new IllegalArgumentException("missing color");
        }
        if (!element.isJsonPrimitive()) {
            throw new IllegalArgumentException("a color must be a string like \"#FF8800\", not " + element);
        }
        JsonPrimitive primitive = element.getAsJsonPrimitive();
        if (primitive.isNumber()) {
            return new Parsed((int) primitive.getAsLong(), true);
        }
        return parse(primitive.getAsString());
    }

    public static Parsed parse(String raw) {
        if (raw == null) throw new IllegalArgumentException("missing color");
        String text = raw.trim();
        if (text.startsWith("#")) text = text.substring(1);
        else if (text.startsWith("0x") || text.startsWith("0X")) text = text.substring(2);
        if (!text.matches("[0-9a-fA-F]+")) {
            throw new IllegalArgumentException("\"" + raw + "\" is not a hex color like \"#FF8800\"");
        }
        long value = Long.parseLong(text, 16);
        return switch (text.length()) {
            case 3 -> {
                // #RGB shorthand: each digit doubled, like CSS.
                int r = (int) (value >> 8 & 0xF), g = (int) (value >> 4 & 0xF), b = (int) (value & 0xF);
                yield new Parsed(0xFF000000 | (r * 17) << 16 | (g * 17) << 8 | (b * 17), false);
            }
            case 6 -> new Parsed(0xFF000000 | (int) value, false);
            case 8 -> new Parsed((int) value, true);
            default -> throw new IllegalArgumentException("\"" + raw + "\" should have 6 or 8 hex digits");
        };
    }

    /** Parses one color and returns it as ARGB, opaque unless the file gave an alpha. */
    public static int argb(JsonElement element) {
        return parse(element).argb();
    }

    /** Writes a color back out the way the docs show it. */
    public static String format(int argb) {
        if ((argb >>> 24) == 0xFF) return String.format("#%06X", argb & 0xFFFFFF);
        return String.format("#%08X", argb);
    }
}
