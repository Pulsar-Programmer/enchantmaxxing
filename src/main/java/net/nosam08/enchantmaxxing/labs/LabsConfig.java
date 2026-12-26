package net.nosam08.enchantmaxxing.labs;

import main.walksy.lib.api.config.option.Category;
import main.walksy.lib.api.config.option.OptionGroup;
import main.walksy.lib.api.config.option.Options;
import net.nosam08.enchantmaxxing.notes.ItemNotesConfig;

/** Flags for experimental features, all off by default. They show as the "Labs" config category. */
public final class LabsConfig {

    /** Shows the checklist (#106) as boxes on the books in the Anvil Ordering Menu, in place of its own screen. */
    public static boolean inline = false;

    /** Shows costs, work penalties and the steps table on the order graph, not just the order. */
    public static boolean technical_graph = false;

    /** Marks a book's box partial by itself once the book is found (inventory, containers, villagers). */
    public static boolean autocheck = false;

    /** Bright colors for the merge groups in the Anvil Ordering Menu, in place of the muted ones. */
    public static boolean vivid = false;

    /** Replaces the glint on selected enchantments with animated blue flames. */
    public static boolean blue_fire = false;

    /** Enables the item note commands and tooltip display. */
    public static boolean item_notes = false;

    private LabsConfig() {}

    /** The "Labs" config category. */
    public static Category category() {
        OptionGroup group = OptionGroup.builder("Labs")
            .option(Options.ofBoolean("Technical AOM Graph", () -> technical_graph, false, v -> technical_graph = v)
                .description("Costs and work penalties in the order graph.")
                .build())
            .option(Options.ofBoolean("Inline", () -> inline, false, v -> inline = v)
                .description("Checkboxes on the books in the Anvil Ordering Menu.")
                .build())
            .option(Options.ofBoolean("Autocheck", () -> autocheck, false, v -> autocheck = v)
                .description("Marks books you already have.")
                .build())
            .option(Options.ofBoolean("Vivid", () -> vivid, false, v -> vivid = v)
                .description("Bright merge groups in the Anvil Ordering Menu.")
                .build())
            .option(Options.ofBoolean("Blue Fire", () -> blue_fire, false, v -> blue_fire = v)
                .description("Blue flames on selected enchantments.")
                .build())
            .build();
        return Category.builder("Labs").group(group).group(ItemNotesConfig.group()).build();
    }
}
