package net.nosam08.enchantmaxxing.config;

import java.util.function.Consumer;
import java.util.function.Supplier;

import main.walksy.lib.api.WalksyLibConfig;
import main.walksy.lib.api.config.Config;
import main.walksy.lib.api.config.PathUtils;
import main.walksy.lib.api.config.option.Category;
import main.walksy.lib.api.config.option.Option;
import main.walksy.lib.api.config.option.OptionGroup;
import main.walksy.lib.api.config.option.Options;
import main.walksy.lib.api.config.value.WLColor;
import net.nosam08.enchantmaxxing.EnchantifyClient;

/**
 * Builds the WalksyLib config for FTT. Every option's getter/setter points straight at the live
 * {@link EnchantifyClient#CONFIG} instance, so the menu reads and writes the same fields the rest of
 * the mod already uses. WalksyLib serializes these values to {@code config/enchantify.json} and reloads
 * them on startup — there is no separate persistence layer anymore.
 *
 * <p>Replaces the old Cloth Config / ModMenu screen. The actual screen is rendered by WalksyLib's own
 * ModMenu integration, which discovers this config through the {@code walksylib} entrypoint
 * ({@link EnchantifyWalksyApi}).
 */
public class EnchantifyConfigDefinition implements WalksyLibConfig {

    @Override
    public Config define() {
        // Defaults to compare against / reset to — a fresh instance so its values are never mutated.
        final EnchantifyConfig def = new EnchantifyConfig();
        final EnchantifyConfig cfg = EnchantifyClient.CONFIG;

        final OptionGroup general = OptionGroup.builder("General")
            .option(bool("Max Out Items by Default",
                () -> cfg.defaultX, def.defaultX, v -> cfg.defaultX = v,
                "Skips the `X` button press required to start maxing out an item."))
            .option(color("Enchantment Tooltip Hover Color",
                () -> cfg.hoverColor, def.hoverColor, v -> cfg.hoverColor = v,
                "The color of needed enchantments that appear under the item."))
            .option(bool("Static Enchantmax Notes",
                () -> cfg.is_static, def.is_static, v -> cfg.is_static = v,
                "Determines whether to enchantmax enchantments that are already applied."))
            .build();

        final OptionGroup menu = OptionGroup.builder("Menu")
            .option(bool("Do Afterfuse in Menu",
                () -> cfg.do_afterfuse, def.do_afterfuse, v -> cfg.do_afterfuse = v,
                "Determines whether to perform the Afterfuse Enchantment Modification Menu enhancement."))
            .option(bool("Anvil Apply Sound",
                () -> cfg.anvil_apply_sound, def.anvil_apply_sound, v -> cfg.anvil_apply_sound = v,
                "Determines whether to use the Anvil sound when clicking apply to your item."))
            .option(Options.ofEnum("Menu Style",
                () -> cfg.menu_style, def.menu_style, v -> cfg.menu_style = v, MenuStyle.class)
                .description("Which menu opens to choose enchantments: the classic list of buttons or the star chart.")
                .build())
            .option(bool("Fancy Menu",
                () -> cfg.do_fancy_menu, def.do_fancy_menu, v -> cfg.do_fancy_menu = v,
                "Determines whether to implement the fancy menu or the regular one."))
            .option(bool("Toggle Max Level",
                () -> cfg.toggle_max_level, def.toggle_max_level, v -> cfg.toggle_max_level = v,
                "Clicking an enchantment picks its highest level, and clicking again deselects it. Turn off to choose levels with buttons. Only affects the classic menu."))
            .option(bool("Force Combinable Enchantments",
                () -> cfg.force_combinable, def.force_combinable, v -> cfg.force_combinable = v,
                "Ignores enchantment exclusivity so any enchantments can be combined (e.g. all protections)."))
            .option(Options.ofEnum("Curse Order",
                () -> cfg.curse_order, def.curse_order, v -> cfg.curse_order = v, CurseOrderOptions.class)
                .description("Determines the order of the curses in the menu.")
                .build())
            .build();

        final OptionGroup tooltips = OptionGroup.builder("Enchantment Tooltips")
            .option(bool("Enchantment Tooltips",
                () -> cfg.enchant_tooltips, def.enchant_tooltips, v -> cfg.enchant_tooltips = v,
                "Shows a tooltip when hovering an enchantment button in the menu. Turn off to hide them."))
            .option(bool("Show Name",
                () -> cfg.tooltip_name, def.tooltip_name, v -> cfg.tooltip_name = v,
                "Shows the enchantment's name in the tooltip. Always shown when Icon Buttons is on."))
            .option(bool("Show Description",
                () -> cfg.tooltip_description, def.tooltip_description, v -> cfg.tooltip_description = v,
                "Shows a short description of what the enchantment does. Resource packs can change the text."))
            .option(bool("Show Max Level",
                () -> cfg.tooltip_max_level, def.tooltip_max_level, v -> cfg.tooltip_max_level = v,
                "Shows the enchantment's max level in the tooltip."))
            .option(bool("Show Icon",
                () -> cfg.tooltip_icon, def.tooltip_icon, v -> cfg.tooltip_icon = v,
                "Shows the enchantment's sprite in the tooltip. Turn the others off to show just the icon."))
            .build();

        return Config.builder()
            .path(PathUtils.ofConfigDir("enchantify"))
            .category(Category.builder("General").group(general).build())
            .category(Category.builder("Menu").group(menu).build())
            .category(Category.builder("Tooltips").group(tooltips).build())
            .category(FttControls.category())
            .category(net.nosam08.enchantmaxxing.labs.LabsConfig.category())
            .build();
    }

    /** Builds a boolean toggle wired to a config field. */
    private static Option<Boolean> bool(String name, Supplier<Boolean> getter, boolean defaultValue,
                                        Consumer<Boolean> setter, String description) {
        return Options.ofBoolean(name, getter, defaultValue, setter)
            .description(description)
            .build();
    }

    /** Builds a color picker wired to a config field. */
    private static Option<WLColor> color(String name, Supplier<WLColor> getter,
                                                WLColor defaultValue, Consumer<WLColor> setter,
                                                String description) {
        return Options.ofColor(name, getter, defaultValue, setter)
            .description(description)
            .build();
    }
}
