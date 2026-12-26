package net.nosam08.enchantmaxxing;

import java.util.stream.Stream;
import java.util.stream.StreamSupport;

import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.KeyMapping;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.resources.Identifier;
import net.nosam08.enchantmaxxing.aom.AnvilMenu;
import net.nosam08.enchantmaxxing.config.EnchantifyConfig;
import net.nosam08.enchantmaxxing.emm.EnchantmaxBuilder;
import net.nosam08.enchantmaxxing.emm.EnchantmaxMenu;
import net.nosam08.enchantmaxxing.emm.ds.ArchetypesInsert;
import net.nosam08.enchantmaxxing.info.EnchantmentCatalogMenu;
import net.nosam08.enchantmaxxing.info.EnchantmentInfoMenu;
import net.nosam08.enchantmaxxing.info.EnchantmentPickerMenu;
import net.nosam08.enchantmaxxing.info.ViewerTarget;
import net.nosam08.enchantmaxxing.info.viewers.RecipeViewers;
import net.nosam08.enchantmaxxing.mixins.HandledScreenAccessor;
import net.nosam08.enchantmaxxing.profiles.ProfileStore;
import net.nosam08.enchantmaxxing.tooltips.Enchantips;
import net.nosam08.enchantmaxxing.tooltips.ds.ItemStackKey;

public class EnchantifyClient implements ClientModInitializer {

    public static final String MOD_ID = "enchantify";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    /**
     * Whether either shift key is currently held. Screen.hasShiftDown() was removed in 1.21.9;
     * as of 26.3 (windowing moved to SDL) vanilla exposes it on Minecraft instead.
     */
    public static boolean hasShiftDown() {
        return Minecraft.getInstance().hasShiftDown();
    }

    /**
     * In-memory config holder. WalksyLib owns persistence: it reads {@code config/enchantify.json}
     * at startup (Minecraft constructor tail) and applies the saved values into this instance via the
     * setters wired up in {@link net.nosam08.enchantmaxxing.config.EnchantifyConfigDefinition}.
     */
    public static EnchantifyConfig CONFIG = new EnchantifyConfig();

    /**
     * Controls-screen category for this mod's keybinds. As of 1.21.9 KeyMapping takes a
     * KeyMapping.Category (identified by an Identifier) instead of a translation-key String.
     * Its label resolves to "key.category.enchantify.main" — see the lang file.
     */
    public static final KeyMapping.Category KEY_CATEGORY =
        new KeyMapping.Category(Identifier.fromNamespaceAndPath(MOD_ID, "main"));

    // Registered in onInitializeClient rather than in static initializers, so that reading
    // EnchantifyClient.CONFIG (as the unit tests do) doesn't need a running Minecraft client.
    public static KeyMapping MAXXING;
    public static KeyMapping ORDERING;
    public static KeyMapping GRAPH;
    public static KeyMapping VIEWER;

    private static void registerKeyMappings() {
        MAXXING = KeyMappingHelper.registerKeyMapping(new KeyMapping(
            "key.enchantify.opengui",
            InputConstants.Type.KEYBOARD,
            InputConstants.KEY_X,
            KEY_CATEGORY
        )); //does OWO Lib have something to make this better?

        ORDERING = KeyMappingHelper.registerKeyMapping(new KeyMapping(
            "key.enchantify.ordering",
            InputConstants.Type.KEYBOARD,
            InputConstants.KEY_Y,
            KEY_CATEGORY
        ));

        GRAPH = KeyMappingHelper.registerKeyMapping(new KeyMapping(
            "key.enchantify.graph",
            InputConstants.Type.KEYBOARD,
            InputConstants.UNKNOWN.getValue(), // unbound by default — assign it in Controls
            KEY_CATEGORY
        ));

        // Opens the Enchantment Viewer, or the page of the enchantment under the mouse (inventory slots
        // and EMI, JEI or REI panels alike). I, for "info": vanilla leaves it free, and so do the recipe
        // viewers (R, U and A) and FTT's other keys.
        VIEWER = KeyMappingHelper.registerKeyMapping(new KeyMapping(
            "key.enchantify.viewer",
            InputConstants.Type.KEYBOARD,
            InputConstants.KEY_I,
            KEY_CATEGORY
        ));
    }


    public static ArchetypesInsert GLOBAL_ARCHETYPES;

    @Override
    public void onInitializeClient() {
        registerKeyMappings();
        Tests.testing();

        ScreenEvents.BEFORE_INIT.register((client, _screen, scaledWidth, scaledHeight) -> {
			ScreenKeyboardEvents.afterKeyPress(_screen).register((screen, keyInput) -> {
                if (screen instanceof net.minecraft.client.gui.screens.ChatScreen || screen instanceof net.minecraft.client.gui.screens.DeathScreen) {
                    return;
                }
                if (MAXXING.matches(keyInput)) {
                    on_emenu_open(client);
                }
                if (GRAPH.matches(keyInput)) {
                    on_graph_open(client);
                }
                // In container screens the viewer key is handled by ContainerScreenKeyMixin, which only
                // fires when nothing else (a search box, the anvil's name field) used the key. Elsewhere it
                // only reacts over a recipe viewer's stack, e.g. on a JEI or EMI recipe page, so typing an
                // "i" on a sign or in a book never opens the viewer.
                if (VIEWER.matches(keyInput) && !(screen instanceof AbstractContainerScreen<?>)) {
                    var hovered = RecipeViewers.hoveredStack(screen);
                    if (!hovered.isEmpty()) {
                        open_viewer_for(client, hovered, screen);
                    }
                }
            });
        });

        // LOGGER.debug("Starting request: %s".formatted(request));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (MAXXING.consumeClick()) {
                on_emenu_open(client);
            }
            while (ORDERING.consumeClick()){
                on_amenu_open(client);
            }
            while (GRAPH.consumeClick()){
                on_graph_open(client);
            }
            while (VIEWER.consumeClick()){
                on_viewer_open(client);
            }
        });

        ItemTooltipCallback.EVENT.register((stack, _context, _type, lines) -> {
            // Runs for every tooltip every frame; skip copying the stack into a key when there are no tasks.
            if(Enchantips.ACTIVE_TASKS.isEmpty()) return;
            var profile = Enchantips.ACTIVE_TASKS.get(new ItemStackKey(stack));
            if(profile != null){
                Enchantips.generate_tooltips(lines, profile, stack);
            }
        });

        ClientPlayConnectionEvents.INIT.register((handler, _client) -> {
            var enchantments = handler.registryAccess()
            .lookupOrThrow(Registries.ENCHANTMENT);
            Stream<Enchantment> stream = StreamSupport.stream(enchantments.spliterator(), false);
            var entries = stream.map((Enchantment x) ->enchantments.wrapAsHolder(x));
            GLOBAL_ARCHETYPES = EnchantmaxBuilder.global_archetypes(entries);
        });

        // Load this world's saved profiles once joined; flush them on disconnect.
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> ProfileStore.on_join(client));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ProfileStore.on_disconnect());
    }

    /** This is called when the Anvil Menu Key is pressed. */
    public static void on_amenu_open(Minecraft client){
        client.gui.setScreen(AnvilMenu.start());
    }

    /** Opens the order graph for the hovered item, if it has an active task. */
    public static void on_graph_open(Minecraft client){
        var item = detect_hovered_item(client);
        if(item.isEmpty()){
            return;
        }
        var key = new ItemStackKey(item);
        var profile = Enchantips.ACTIVE_TASKS.get(key);
        if(profile == null){
            return;
        }
        var order = net.nosam08.enchantmaxxing.aom.actors.AnvilOrdering.request(key, profile);
        if(order == null){
            // Still computing on the background thread — tell the player and bail; the result is
            // cached, so pressing the key again in a moment will open the graph instantly.
            client.gui.hud.setOverlayMessage(net.minecraft.network.chat.Component.translatable("message.enchantify.calculating_order"), false);
            return;
        }
        client.gui.setScreen(new net.nosam08.enchantmaxxing.aom.graph.TaskGraphMenu(order.object, order));
    }

    /**
     * Opens the Enchantment Viewer for the item under the mouse (see {@link #viewer_target}): its
     * enchantment's page if it carries one, a pick list if it carries several, else the whole grid.
     */
    public static void on_viewer_open(Minecraft client){
        if(client.getConnection() == null){
            return; // No world, no enchantment registry.
        }
        var current = client.gui.screen();
        // Container screens (chests, the inventory) can't be re-shown once replaced, so closing the
        // viewer from one returns to the game, the same as closing the Enchantmax menu does.
        var parent = current instanceof AbstractContainerScreen<?> ? null : current;
        open_viewer_for(client, viewer_target(client), parent);
    }

    /** Opens the page, pick list or grid for {@code item}; closing it returns to {@code parent}. */
    public static void open_viewer_for(Minecraft client, ItemStack item, @Nullable Screen parent){
        if(client.getConnection() == null){
            return;
        }
        var current = client.gui.screen();
        if(current instanceof EnchantmentCatalogMenu || current instanceof EnchantmentInfoMenu
            || current instanceof EnchantmentPickerMenu){
            return; // Already viewing; Escape goes back.
        }
        ItemEnchantments enchants = null;
        if(!item.isEmpty()){
            enchants = EnchantmaxBuilder.is_book(item)
                ? item.get(DataComponents.STORED_ENCHANTMENTS)
                : item.getEnchantments();
        }
        switch (ViewerTarget.forCount(enchants == null ? 0 : enchants.keySet().size())) {
            case PAGE -> client.gui.setScreen(new EnchantmentInfoMenu(enchants.keySet().iterator().next(), parent));
            case PICKER -> client.gui.setScreen(new EnchantmentPickerMenu(item, enchants, parent));
            case CATALOG -> client.gui.setScreen(new EnchantmentCatalogMenu(parent));
        }
    }

    /**
     * The item the viewer key means: the one on the cursor, else the one in the hovered slot, else the
     * one under the mouse in an EMI, JEI or REI panel, else the one in the main hand.
     */
    public static ItemStack viewer_target(Minecraft client){
        var screen = client.gui.screen();
        if(screen instanceof AbstractContainerScreen<?> handledScreen){
            var cursor = handledScreen.getMenu().getCarried();
            if(!cursor.isEmpty()){
                return cursor;
            }
            var slotWidget = ((HandledScreenAccessor)handledScreen).enchantify$getHoveredSlot();
            var slot = slotWidget == null ? null : slotWidget.slot();
            if(slot != null){
                var stack = slot.getItem();
                return stack == null ? ItemStack.EMPTY : stack;
            }
        }
        if(screen != null){
            var hovered = RecipeViewers.hoveredStack(screen);
            if(!hovered.isEmpty()){
                return hovered;
            }
        }
        return client.player == null ? ItemStack.EMPTY : client.player.getMainHandItem();
    }

    /** This is called when the Enchantmaxxing Menu Key is pressed. */
    public static void on_emenu_open(Minecraft client){
        var item = detect_hovered_item(client);

        if(CONFIG.defaultX){
            var default_profile = net.nosam08.enchantmaxxing.profiles.DefaultProfiles.profile_for(item);
            if(default_profile != null){
                if(client.player != null){
                    client.player.playSound(CONFIG.anvil_apply_sound ? SoundEvents.ANVIL_USE : SoundEvents.ENCHANTMENT_TABLE_USE, 1.0F, 1.0F);
                }
                Enchantips.start_tooltips(item, default_profile);
                return;
            }
        }

        if(!CONFIG.do_afterfuse){
            var instructions = EnchantmaxBuilder.build_direct(item);
            if(instructions.isEmpty()){
                return;
            }

            // for (var bucketGroup : instructions) {
            //     Enchantify.LOGGER.info(bucketGroup.display());
            // }

            client.gui.setScreen(EnchantmaxMenu.direct(item, instructions));
        } else {
            var instructions = EnchantmaxBuilder.build_afterfuse(item);
            if(instructions.rows.isEmpty()){
                return;
            }
            
            //build screen based on config option for autofuse
        }

        
    }

    /** Detects the item that is hovered. */
    public static ItemStack detect_hovered_item(Minecraft client){
        if(client.gui.screen() instanceof AbstractContainerScreen<?> handledScreen){
            var cursor = handledScreen.getMenu().getCarried();
            
            if(!cursor.isEmpty()){
                return cursor;
            }

            var mixin = ((HandledScreenAccessor)handledScreen);
            var slotWidget = mixin.enchantify$getHoveredSlot();
            var item = slotWidget == null ? null : slotWidget.slot();
            
            if(item != null){
                var stack = item.getItem();
                if(stack != null){
                    return stack;
                }
            }
        }

        if(client.player == null){
            return ItemStack.EMPTY;
        }

        return client.player.getMainHandItem();
    }





    
    
}
