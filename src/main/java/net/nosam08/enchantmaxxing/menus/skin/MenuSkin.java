package net.nosam08.enchantmaxxing.menus.skin;

import java.util.Map;

import org.jetbrains.annotations.Nullable;

/**
 * Everything a skin decides about how FTT's menus look: the dimmed backdrop, the panels, the
 * buttons, the scrollbar, the default text color, and a list of colors to swap for others.
 *
 * <p>Skins come from JSON files ({@code assets/<namespace>/ftt_skins/<name>.json}, so any resource
 * pack can add or replace one), or from other mods through {@code FttMenus.registerSkin}. See
 * {@code docs/custom-menus.md} for the file format.
 *
 * <p>Plain Java: no Minecraft classes, so skins can be parsed and tested without the game. Sprite
 * ids are kept as strings ({@code "minecraft:widget/button"}) and turned into identifiers when drawn.
 *
 * @param id          {@code namespace:name}, from the file's location
 * @param name        what the skin picker shows
 * @param backdropTop the top of the dark wash behind a whole menu
 * @param backdropBottom the bottom of that wash
 * @param panel       the dark panels most menus sit on
 * @param lightPanel  the light, inventory-style panel
 * @param inset       recessed wells, like an inventory slot
 * @param text        the color plain white labels are drawn in
 * @param button      how buttons are drawn
 * @param scrollbar   how scrollbars are drawn
 * @param recolor     colors the menus use, swapped for the skin's own (keyed by 0xRRGGBB, alpha ignored)
 */
public record MenuSkin(
    String id,
    String name,
    int backdropTop,
    int backdropBottom,
    Panel panel,
    Panel lightPanel,
    Inset inset,
    int text,
    ButtonStyle button,
    ScrollbarStyle scrollbar,
    Map<Integer, SkinColors.Parsed> recolor
) {

    /** A beveled panel: a fill, a light top-left edge, a shaded bottom-right edge and a rim around it. */
    public record Panel(int fill, int light, int shade, int rim) {}

    /** A recessed well: a fill, a dark top-left edge and a light bottom-right edge. */
    public record Inset(int fill, int shadow, int light) {}

    /**
     * Buttons are either drawn from GUI sprites ({@code flat == false}, the vanilla look, and any
     * resource pack can supply its own sprites) or painted from plain colors ({@code flat == true}).
     */
    public record ButtonStyle(
        boolean flat,
        String sprite, String hoveredSprite, String disabledSprite,
        int fill, int hoveredFill, int disabledFill,
        int border, int hoveredBorder,
        int textColor, int hoveredText, int disabledText,
        boolean textShadow
    ) {}

    /** Scrollbars are either vanilla's sprites or a flat track and handle. */
    public record ScrollbarStyle(boolean flat, String trackSprite, String handleSprite, int track, int handle) {}

    /** The color to draw instead of {@code argb}: the skin's replacement if it lists one, else {@code argb} itself. */
    public int recolor(int argb) {
        int rgb = argb & 0xFFFFFF;
        SkinColors.Parsed swap = this.recolor.isEmpty() ? null : this.recolor.get(rgb);
        if (swap == null) {
            // Plain white text follows the skin's text color unless the skin recolors white itself.
            return rgb == 0xFFFFFF ? (argb & 0xFF000000) | (this.text & 0xFFFFFF) : argb;
        }
        // "#RRGGBB" replacements keep the original's see-through-ness; "#AARRGGBB" ones set their own.
        return swap.hasAlpha() ? swap.argb() : (argb & 0xFF000000) | (swap.argb() & 0xFFFFFF);
    }

    /** Same skin with a different id and name, used when a file extends another one. */
    public MenuSkin withIdentity(String id, String name) {
        return new MenuSkin(id, name, backdropTop, backdropBottom, panel, lightPanel, inset, text, button, scrollbar, recolor);
    }

    /**
     * FTT's original look, drawn in code so menus always have a skin even if no files load. Every
     * value matches what the menus drew before skins existed.
     */
    public static final MenuSkin CLASSIC = new MenuSkin(
        "enchantmaxxing:classic",
        "Classic",
        0xC0101010, 0xD0101010,
        new Panel(0xFF2E2E2E, 0xFF4A4A4A, 0xFF1A1A1A, 0xFF000000),
        new Panel(0xFFC6C6C6, 0xFFFFFFFF, 0xFF555555, 0xFF000000),
        new Inset(0xFF8B8B8B, 0xFF373737, 0xFFFFFFFF),
        0xFFFFFFFF,
        new ButtonStyle(
            false,
            "minecraft:widget/button", "minecraft:widget/button_highlighted", "minecraft:widget/button_disabled",
            0xFF6F6F6F, 0xFF8A8AB8, 0xFF3A3A3A,
            0xFF000000, 0xFFFFFFFF,
            0xFFFFFFFF, 0xFFFFFFFF, 0xFFA0A0A0,
            true
        ),
        new ScrollbarStyle(false, "minecraft:widget/scroller_background", "minecraft:widget/scroller", 0x40000000, 0xFFC0C0C0),
        Map.of()
    );

    /** Looks for a skin id's name part, for messages: {@code "enchantmaxxing:nether"} gives {@code "nether"}. */
    public static String shortName(@Nullable String id) {
        if (id == null) return "";
        int colon = id.indexOf(':');
        return colon < 0 ? id : id.substring(colon + 1);
    }
}
