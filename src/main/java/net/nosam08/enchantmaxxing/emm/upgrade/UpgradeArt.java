package net.nosam08.enchantmaxxing.emm.upgrade;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.enchantment.Enchantment;

/**
 * Colors, sprites and small drawing helpers of the diamond upgrade screen. The sprites are plain
 * white shapes tinted here, so a resource pack can replace the shapes and keep the colors. They live
 * in {@code assets/enchantmaxxing/textures/gui/sprites/upgrade/}.
 */
final class UpgradeArt {
    private UpgradeArt() {}

    static final int ORANGE = 0xFFE8912D;
    static final int ORANGE_DEEP = 0xFFB4661A;
    static final int GOLD = 0xFFFFD84A;
    static final int WHITE = 0xFFFFFFFF;
    static final int INK = 0xFF17120B;
    static final int CURSE = 0xFFD0473C;
    static final int CURSE_BRIGHT = 0xFFFF7A6B;
    static final int OWNED = 0xFFB9B2A3;
    static final int LOCKED = 0xFF1C1710;
    static final int LINK = 0xFF0F0C07;
    static final int TEXT = 0xFFEDE6D6;
    static final int TEXT_DIM = 0xFF9C937F;

    static final int PANEL = 0xE62B2417;
    static final int PANEL_DARK = 0xE61D180F;
    static final int STRIPE = 0x14FFFFFF;

    private static Identifier sprite(String name) {
        return Identifier.fromNamespaceAndPath("enchantmaxxing", "upgrade/" + name);
    }

    private static final Identifier FILL = sprite("diamond");
    private static final Identifier SHADE = sprite("diamond_shade");
    private static final Identifier LINE = sprite("diamond_line");
    private static final Identifier RING = sprite("diamond_ring");
    private static final Identifier PIP = sprite("pip");
    private static final Identifier PIP_LINE = sprite("pip_line");

    /** How far the ring sprite reaches past the diamond on each side. */
    private static final int RING_OUT = 3;

    private static final int GLYPH = 16;

    /** Glyph sprites by enchantment id; empty when there is no texture for that enchantment. */
    private static final Map<String, Optional<Identifier>> GLYPHS = new HashMap<>();

    /** Forgets which glyphs exist, so a resource pack change shows the next time the screen opens. */
    static void clear_cache() {
        GLYPHS.clear();
    }

    // ---------------------------------------------------------------- diamonds

    /** A filled diamond with a light top edge and a dark bottom edge. */
    static void diamond(GuiGraphicsExtractor context, int x, int y, int color) {
        blit(context, FILL, x, y, BoardLayout.DIAMOND_W, BoardLayout.DIAMOND_H, color);
        blit(context, SHADE, x, y, BoardLayout.DIAMOND_W, BoardLayout.DIAMOND_H, WHITE);
    }

    /** A dark diamond with a colored edge, for choices that are ruled out. */
    static void hollow(GuiGraphicsExtractor context, int x, int y, int edge) {
        blit(context, FILL, x, y, BoardLayout.DIAMOND_W, BoardLayout.DIAMOND_H, LOCKED);
        blit(context, LINE, x, y, BoardLayout.DIAMOND_W, BoardLayout.DIAMOND_H, edge);
    }

    /** The outline around a diamond, pushed {@code spread} pixels further out. */
    static void ring(GuiGraphicsExtractor context, int x, int y, int spread, int color) {
        int out = RING_OUT + spread;
        blit(context, RING, x - out, y - out, BoardLayout.DIAMOND_W + out * 2, BoardLayout.DIAMOND_H + out * 2, color);
    }

    /** A diamond outline of any size around a point, in the same shape as the sprites but always two pixels thick. */
    static void outline(GuiGraphicsExtractor context, int cx, int cy, int half, int color) {
        if (half < 4) return;
        int reach = half * BoardLayout.DIAMOND_W / BoardLayout.DIAMOND_H;
        int flat = reach - half;
        context.fill(cx - flat, cy - half, cx + flat, cy - half + 2, color);
        context.fill(cx - flat, cy + half - 2, cx + flat, cy + half, color);
        for (int row = 2; row < half; row += 2) {
            int dx = flat + row;
            context.fill(cx - dx, cy - half + row, cx - dx + 3, cy - half + row + 2, color);
            context.fill(cx + dx - 3, cy - half + row, cx + dx, cy - half + row + 2, color);
            context.fill(cx - dx, cy + half - row - 2, cx - dx + 3, cy + half - row, color);
            context.fill(cx + dx - 3, cy + half - row - 2, cx + dx, cy + half - row, color);
        }
    }

    static void pip(GuiGraphicsExtractor context, int x, int y, boolean lit, int color) {
        blit(context, lit ? PIP : PIP_LINE, x, y, BoardLayout.PIP, BoardLayout.PIP, color);
    }

    static void blit(GuiGraphicsExtractor context, Identifier sprite, int x, int y, int w, int h, int color) {
        context.blitSprite(GuiPipeline.TEXTURED, sprite, x, y, w, h, color);
    }

    // ---------------------------------------------------------------- what goes inside them

    /** The enchantment's glyph centred on a diamond, or its initials when it has none (modded ones). */
    static void glyph(GuiGraphicsExtractor context, Holder<Enchantment> enchantment, int x, int y, int color) {
        Optional<Identifier> glyph = GLYPHS.computeIfAbsent(enchantment.getRegisteredName(), UpgradeArt::find_glyph);
        if (glyph.isPresent()) {
            blit(context, glyph.get(), x + (BoardLayout.DIAMOND_W - GLYPH) / 2, y + (BoardLayout.DIAMOND_H - GLYPH) / 2, GLYPH, GLYPH, color);
        } else {
            centered(context, Component.literal(initials(enchantment.value().description().getString())), x, y, color);
        }
    }

    private static Optional<Identifier> find_glyph(String id) {
        int colon = id.indexOf(':');
        String namespace = colon < 0 ? "minecraft" : id.substring(0, colon);
        Identifier sprite = sprite("glyph/" + namespace + "/" + id.substring(colon + 1));
        var texture = Identifier.fromNamespaceAndPath(sprite.getNamespace(), "textures/gui/sprites/" + sprite.getPath() + ".png");
        return Minecraft.getInstance().getResourceManager().getResource(texture).map(found -> sprite);
    }

    /** "Vein Miner" is "VM", "Telekinesis" is "Te". */
    static String initials(String name) {
        String[] words = name.trim().split("\\s+");
        if (words.length > 1 && !words[1].isEmpty()) {
            return (first(words[0]) + first(words[1])).toUpperCase(java.util.Locale.ROOT);
        }
        int end = Math.min(words[0].length(), words[0].isEmpty() ? 0 : words[0].offsetByCodePoints(0, Math.min(2, words[0].codePointCount(0, words[0].length()))));
        return words[0].substring(0, end);
    }

    private static String first(String word) {
        return word.isEmpty() ? "" : new String(Character.toChars(word.codePointAt(0)));
    }

    /** A level as a roman numeral, through the game's own translation keys. */
    static Component numeral(int level) {
        // Vanilla only names levels up to 10; past that the raw key would show.
        return level > 10 ? Component.literal(Integer.toString(level)) : Component.translatable("enchantment.level." + level);
    }

    /** Text in the middle of a diamond. */
    static void centered(GuiGraphicsExtractor context, Component text, int x, int y, int color) {
        Font font = Minecraft.getInstance().font;
        context.text(font, text, x + (BoardLayout.DIAMOND_W - font.width(text) + 1) / 2, y + (BoardLayout.DIAMOND_H - 7) / 2, color, false);
    }

    /** Cuts text that is too long for its spot, ending it in "…". */
    static Component fit(Component text, int width) {
        Font font = Minecraft.getInstance().font;
        if (font.width(text) <= width) return text;
        String cut = font.plainSubstrByWidth(text.getString(), Math.max(0, width - font.width("…")));
        return Component.literal(cut.stripTrailing() + "…");
    }

    /** Breaks a long sentence into lines, to fit a width. */
    static List<String> wrap(String text, int width) {
        Font font = Minecraft.getInstance().font;
        var lines = new ArrayList<String>();
        var line = new StringBuilder();
        for (String word : text.split(" ")) {
            if (!line.isEmpty() && font.width(line + " " + word) > width) {
                lines.add(line.toString());
                line.setLength(0);
            }
            if (!line.isEmpty()) line.append(' ');
            line.append(word);
        }
        lines.add(line.toString());
        return lines;
    }

    // ---------------------------------------------------------------- panels and colors

    /** A flat dark panel with an orange bar along its top. */
    static void panel(GuiGraphicsExtractor context, int x, int y, int w, int h) {
        context.fill(x, y, x + w, y + h, PANEL);
        context.fill(x, y, x + w, y + 2, ORANGE);
        context.fill(x, y + 2, x + w, y + 3, 0x60000000);
        context.fill(x, y + h - 1, x + w, y + h, 0x60000000);
    }

    static int alpha(int color, float alpha) {
        int a = Math.round(Math.max(0f, Math.min(1f, alpha)) * 255f);
        return (a << 24) | (color & 0xFFFFFF);
    }

    /** {@code t} of the way from one opaque color to another. */
    static int mix(int from, int to, float t) {
        int r = channel(from >> 16, to >> 16, t), g = channel(from >> 8, to >> 8, t), b = channel(from, to, t);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private static int channel(int from, int to, float t) {
        return Math.round((from & 0xFF) + ((to & 0xFF) - (from & 0xFF)) * t);
    }
}
