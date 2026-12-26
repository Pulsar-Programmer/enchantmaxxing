package net.nosam08.enchantmaxxing.notes;

import main.walksy.lib.api.config.option.Category;
import main.walksy.lib.api.config.option.OptionGroup;
import main.walksy.lib.api.config.option.Options;
import main.walksy.lib.api.config.value.WLColor;

/**
 * Settings for item notes. They show as their own "Item Notes" category in FTT's config screen and are
 * saved with the rest of FTT's config by WalksyLib.
 */
public final class ItemNotesConfig {

    /** Default color of item notes: light aqua, so notes stand apart from the orange enchant lines. */
    public static final int DEFAULT_NOTE_COLOR = 0x55FFFF;

    /** The color of notes added with {@code /citemnote}, shown in the item's tooltip. */
    public static WLColor noteColor = new WLColor(DEFAULT_NOTE_COLOR);

    private ItemNotesConfig() {
    }

    /** The "Item Notes" config category. */
    public static Category category() {
        OptionGroup group = OptionGroup.builder("Item Notes")
            .option(Options.ofColor("Item Note Color",
                    () -> noteColor, new WLColor(DEFAULT_NOTE_COLOR), v -> noteColor = v)
                .description("The color of notes added to items with /citemnote, shown in the item's tooltip.")
                .build())
            .build();
        return Category.builder("Item Notes").group(group).build();
    }
}
