package net.nosam08.enchantmaxxing.labs;

import main.walksy.lib.api.config.option.Category;
import main.walksy.lib.api.config.option.OptionGroup;
import main.walksy.lib.api.config.option.Options;

/** Flags for experimental features, all off by default. They show as the "Labs" config category. */
public final class LabsConfig {

    /** Shows the checklist (#106) as boxes above the books in the Anvil Ordering Menu, in place of its own screen. */
    public static boolean inline = false;

    private LabsConfig() {}

    /** The "Labs" config category. */
    public static Category category() {
        OptionGroup group = OptionGroup.builder("Labs")
            .option(Options.ofBoolean("Inline", () -> inline, false, v -> inline = v)
                .description("Checkboxes above the books in the Anvil Ordering Menu.")
                .build())
            .build();
        return Category.builder("Labs").group(group).build();
    }
}
