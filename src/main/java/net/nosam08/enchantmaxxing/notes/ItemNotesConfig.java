package net.nosam08.enchantmaxxing.notes;

import main.walksy.lib.api.config.option.OptionGroup;
import main.walksy.lib.api.config.option.Options;
import main.walksy.lib.api.config.value.WLColor;
import net.nosam08.enchantmaxxing.labs.LabsConfig;

/** Settings for the Item Notes section in Labs. */
public final class ItemNotesConfig {

    /** Default color of item notes: light aqua, so notes stand apart from the orange enchant lines. */
    public static final int DEFAULT_NOTE_COLOR = 0x55FFFF;

    /** The color of notes added with {@code /citemnote}, shown in the item's tooltip. */
    public static WLColor noteColor = new WLColor(DEFAULT_NOTE_COLOR);

    private ItemNotesConfig() {
    }

    public static OptionGroup group() {
        return OptionGroup.builder("Item Notes")
            .option(Options.ofBoolean("Item Notes", () -> LabsConfig.item_notes, false, v -> LabsConfig.item_notes = v)
                .build())
            .option(Options.ofColor("Item Note Color",
                    () -> noteColor, new WLColor(DEFAULT_NOTE_COLOR), v -> noteColor = v)
                .build())
            .build();
    }
}
