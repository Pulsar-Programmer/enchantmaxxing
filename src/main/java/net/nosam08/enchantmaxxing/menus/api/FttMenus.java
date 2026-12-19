package net.nosam08.enchantmaxxing.menus.api;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.nosam08.enchantmaxxing.EnchantifyClient;
import net.nosam08.enchantmaxxing.menus.quick.MenuHubScreen;
import net.nosam08.enchantmaxxing.menus.quick.QuickActions;
import net.nosam08.enchantmaxxing.menus.quick.QuickMenuDef;
import net.nosam08.enchantmaxxing.menus.quick.QuickMenuScreen;
import net.nosam08.enchantmaxxing.menus.quick.QuickMenus;
import net.nosam08.enchantmaxxing.menus.skin.MenuSkin;
import net.nosam08.enchantmaxxing.menus.skin.MenuSkins;

/**
 * The one class other mods need to extend FTT's menus. Everything here is client-side and should
 * be called on the render thread, normally from an {@link FttMenusEntrypoint}.
 *
 * <ul>
 *   <li>{@link #addButton} puts a button into one of FTT's own menus.</li>
 *   <li>{@link #registerAction} adds an action type that menu files can use.</li>
 *   <li>{@link #registerMenu} adds a whole menu, the same as a menu file.</li>
 *   <li>{@link #registerSkin} adds a skin to the player's skin picker.</li>
 *   <li>{@link #skin()} and {@code SkinPainter} let your own screens match the player's skin.</li>
 * </ul>
 *
 * Full guide with examples: {@code docs/custom-menus.md}.
 */
public final class FttMenus {
    private FttMenus() {}

    /** The {@code fabric.mod.json} entrypoint name other mods list their {@link FttMenusEntrypoint} under. */
    public static final String ENTRYPOINT = "ftt-menus";

    private static final Map<String, MenuActionType> ACTIONS = new LinkedHashMap<>();
    private static final Map<MenuSlot, List<MenuButton>> BUTTONS = new EnumMap<>(MenuSlot.class);
    private static final Map<String, QuickMenuDef> MENUS = new LinkedHashMap<>();
    private static boolean bootstrapped = false;

    /**
     * Adds an action type for menu files, like {@code "type": "mymod:warp"}. Use your own mod id as
     * the namespace; FTT's own types ({@code ftt:...}) can't be replaced.
     */
    public static void registerAction(String type, MenuActionType factory) {
        if (!type.contains(":")) {
            throw new IllegalArgumentException("Action types need a namespace, like \"mymod:" + type + "\"");
        }
        if (bootstrapped && type.startsWith("ftt:")) {
            throw new IllegalArgumentException("The \"ftt:\" namespace is FTT's own; register \"" + type + "\" under your mod's id");
        }
        ACTIONS.put(type, factory);
    }

    /** Adds a button to one of FTT's menus. Buttons show in the order they were added. */
    public static void addButton(MenuSlot slot, MenuButton button) {
        BUTTONS.computeIfAbsent(slot, s -> new ArrayList<>()).add(button);
    }

    /**
     * Adds a whole menu, laid out like a menu file. It's listed in the hub and can be pinned with its
     * {@code pinTo}. A menu file with the same id replaces it, so players and packs can rework it.
     */
    public static void registerMenu(QuickMenuDef menu) {
        QuickMenuDef asMod = new QuickMenuDef(menu.id(), menu.title(), menu.icon(), menu.skin(), menu.columns(),
            menu.pinTo(), menu.buttons(), QuickMenuDef.Source.MOD);
        MENUS.put(asMod.id(), asMod);
    }

    /** Adds a skin to the picker. A skin file with the same id replaces it, so packs can restyle it. */
    public static void registerSkin(MenuSkin skin) {
        MenuSkins.register(skin);
    }

    /** The skin the player has picked, for drawing your own screens to match. */
    public static MenuSkin skin() {
        return MenuSkins.current();
    }

    /** Opens a menu by id ({@code "player:my_kit"}, or just {@code "my_kit"} for the player's own). Returns false if there's none. */
    public static boolean openMenu(String id) {
        Minecraft client = Minecraft.getInstance();
        QuickMenus.refreshIfStale();
        QuickMenuDef menu = QuickMenus.get(id);
        if (menu == null) return false;
        client.gui.setScreen(new QuickMenuScreen(menu, EnchantifyClient.detect_hovered_item(client), null));
        return true;
    }

    /** Opens the menu hub, as the U key does. */
    public static void openHub() {
        Minecraft client = Minecraft.getInstance();
        client.gui.setScreen(new MenuHubScreen(EnchantifyClient.detect_hovered_item(client)));
    }

    // ---- Used by FTT itself ------------------------------------------------------------------

    @Nullable
    public static MenuActionType action(String type) {
        return ACTIONS.get(type);
    }

    public static List<MenuButton> buttons(MenuSlot slot) {
        return Collections.unmodifiableList(BUTTONS.getOrDefault(slot, List.of()));
    }

    public static Map<String, QuickMenuDef> menus() {
        return Collections.unmodifiableMap(MENUS);
    }

    /** Registers FTT's own actions, then lets every mod with an {@code ftt-menus} entrypoint add theirs. */
    public static void bootstrap() {
        if (bootstrapped) return;
        QuickActions.registerBuiltIns();
        bootstrapped = true;
        for (var container : FabricLoader.getInstance().getEntrypointContainers(ENTRYPOINT, FttMenusEntrypoint.class)) {
            String modId = container.getProvider().getMetadata().getId();
            try {
                container.getEntrypoint().registerMenus();
            } catch (Throwable e) {
                // One broken add-on shouldn't take FTT's menus down with it.
                EnchantifyClient.LOGGER.error("{} failed to add to FTT's menus", modId, e);
            }
        }
    }
}
