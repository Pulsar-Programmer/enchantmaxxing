package net.nosam08.enchantmaxxing.labs;

import main.walksy.lib.api.config.option.Category;
import main.walksy.lib.api.config.option.OptionGroup;
import main.walksy.lib.api.config.option.Options;
import net.nosam08.enchantmaxxing.aom.rules.AnvilRulesConfig;
import net.nosam08.enchantmaxxing.info.IconSet;
import net.nosam08.enchantmaxxing.notes.ItemNotesConfig;

/** Flags for experimental features, all off by default. They show as the "Labs" config category. */
public final class LabsConfig {

    /** Shows the checklist (#106) as boxes on the books in the Anvil Ordering Menu, in place of its own screen. */
    public static boolean inline = false;

    /** Shows costs, work penalties and the steps table on the order graph, not just the order. */
    public static boolean technical_graph = false;

    /** Shows repair costs after maxing in the order graph. */
    public static boolean repair_guidance = false;

    /** Marks a box partial by itself once its book or trim item is found (inventory, containers, villagers). */
    public static boolean autocheck = false;

    /** Bright colors for the merge groups in the Anvil Ordering Menu, in place of the muted ones. */
    public static boolean vivid = false;

    /** Which menu X opens to choose enchantments. */
    public static MenuStyle menu_style = MenuStyle.CLASSIC;

    /** The look of selected enchantments: the usual glint, vanilla's item glint or animated blue flames. */
    public static GlintStyle glint = GlintStyle.DEFAULT;

    /** Draws each enchantment button in the Enchantmaxxing Menu as its sprite instead of its name. */
    public static boolean icon_buttons = false;

    /** Lets items that are exactly alike each have a build of their own (#88). */
    public static boolean separate_builds = false;

    /** Shows the Enchantment Viewer smaller, with pages in icons rather than words. */
    public static boolean condensed = false;

    /** Which built-in icons the Enchantment Viewer draws. */
    public static IconSet icon_set = IconSet.ICON_SET_3;

    /** Enables the item note commands and tooltip display. */
    public static boolean item_notes = false;

    /** Plans anvil orders under the limit and work penalty set in {@link AnvilRulesConfig}. */
    public static boolean anvil_rules = false;

    private LabsConfig() {}

    /** The "Labs" config category, a section per feature. */
    public static Category category() {
        return Category.builder("Labs")
            .group(OptionGroup.builder("Enchantmaxxing Menu")
                .option(Options.ofEnum("Menu Style", () -> menu_style, MenuStyle.CLASSIC, v -> menu_style = v, MenuStyle.class)
                    .description("The menu X opens.")
                    .build())
                .option(Options.ofBoolean("Icon Buttons", () -> icon_buttons, false, v -> icon_buttons = v)
                    .description("Shows each enchantment as its sprite instead of its name. Hover a button to see the name. The Diamond and DRG menus always show icons.")
                    .build())
                .option(Options.ofEnum("Glint", () -> glint, GlintStyle.DEFAULT, v -> glint = v, GlintStyle.class)
                    .description("The look of selected enchantments in the Classic, Diamond and DRG menus.")
                    .build())
                .option(Options.ofBoolean("Separate Builds", () -> separate_builds, false, v -> separate_builds = v)
                    .description("A build for each identical item.")
                    .build())
                .build())
            .group(OptionGroup.builder("Anvil Ordering")
                .option(Options.ofBoolean("Technical AOM Graph", () -> technical_graph, false, v -> technical_graph = v)
                    .description("Costs and work penalties in the order graph.")
                    .build())
                .option(Options.ofBoolean("Repair Guidance", () -> repair_guidance, false, v -> repair_guidance = v)
                    .description("Repair costs after maxing in the order graph.")
                    .build())
                .option(Options.ofBoolean("Vivid", () -> vivid, false, v -> vivid = v)
                    .description("Bright merge groups in the Anvil Ordering Menu.")
                    .build())
                .build())
            .group(AnvilRulesConfig.group())
            .group(OptionGroup.builder("Checklist")
                .option(Options.ofBoolean("Inline", () -> inline, false, v -> inline = v)
                    .description("Checkboxes on the tasks themselves.")
                    .build())
                .option(Options.ofBoolean("Autocheck", () -> autocheck, false, v -> autocheck = v)
                    .description("Marks what you already have.")
                    .build())
                .build())
            .group(OptionGroup.builder("Enchantment Viewer")
                .option(Options.ofBoolean("Condensed", () -> condensed, false, v -> condensed = v)
                    .description("A smaller viewer, in icons.")
                    .build())
                .option(Options.ofEnum("Enchantment Icons", () -> icon_set, IconSet.ICON_SET_3, v -> icon_set = v, IconSet.class)
                    .description("The icons in the Enchantment Viewer.")
                    .build())
                .build())
            .group(ItemNotesConfig.group())
            .build();
    }
}
