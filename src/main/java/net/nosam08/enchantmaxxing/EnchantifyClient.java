package net.nosam08.enchantmaxxing;

import java.util.stream.Stream;
import java.util.stream.StreamSupport;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.KeyMapping;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.resources.Identifier;
import net.nosam08.enchantmaxxing.aom.AnvilMenu;
import net.nosam08.enchantmaxxing.commands.CfttCommand;
import net.nosam08.enchantmaxxing.config.EnchantifyConfig;
import net.nosam08.enchantmaxxing.emm.EnchantmaxBuilder;
import net.nosam08.enchantmaxxing.emm.EnchantmaxMenu;
import net.nosam08.enchantmaxxing.emm.ds.ArchetypesInsert;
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
    /** Over an item in a container: adds it to the Anvil Workspace. Anywhere else: opens the workspace. */
    public static KeyMapping WORKSPACE;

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

        WORKSPACE = KeyMappingHelper.registerKeyMapping(new KeyMapping(
            "key.enchantify.workspace",
            InputConstants.Type.KEYBOARD,
            InputConstants.KEY_J,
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
                // Not while typing, e.g. in the anvil's rename box.
                if (WORKSPACE.matches(keyInput) && !(screen.getFocused() instanceof net.minecraft.client.gui.components.EditBox)) {
                    on_workspace_key(client, screen);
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
            while (WORKSPACE.consumeClick()){
                client.gui.setScreen(new net.nosam08.enchantmaxxing.workspace.WorkspaceMenu());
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

        // /cftt <enchantment> [level]: creative-mode shortcut that enchants the held item.
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, _buildContext) -> CfttCommand.register(dispatcher));

        // Load this world's saved profiles once joined; flush them on disconnect.
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            ProfileStore.on_join(client);
            net.nosam08.enchantmaxxing.workspace.WorkspaceStore.on_join(client); // after profiles, so its task is there
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            ProfileStore.on_disconnect();
            net.nosam08.enchantmaxxing.workspace.WorkspaceStore.on_disconnect();
        });
    }

    /**
     * The workspace key inside a screen. Over an item in a container it adds a copy of that item to
     * the Anvil Workspace; in the workspace itself it closes it; anywhere else it opens it.
     */
    public static void on_workspace_key(Minecraft client, net.minecraft.client.gui.screens.Screen screen){
        if (screen instanceof net.nosam08.enchantmaxxing.workspace.WorkspaceMenu) {
            screen.onClose();
            return;
        }
        if (screen instanceof AbstractContainerScreen<?> handledScreen) {
            var slotWidget = ((HandledScreenAccessor)handledScreen).enchantify$getHoveredSlot();
            var slot = slotWidget == null ? null : slotWidget.slot();
            ItemStack stack = slot != null ? slot.getItem() : ItemStack.EMPTY;
            if (stack != null && !stack.isEmpty()) {
                int at = net.nosam08.enchantmaxxing.workspace.Workspace.add(stack);
                net.minecraft.network.chat.Component message = at < 0
                    ? net.minecraft.network.chat.Component.literal("The workspace is full. Press J outside a container to tidy it.")
                    : net.minecraft.network.chat.Component.literal("Added " + stack.getHoverName().getString()
                        + " to the workspace (" + net.nosam08.enchantmaxxing.workspace.Workspace.count() + "/"
                        + net.nosam08.enchantmaxxing.workspace.Workspace.SIZE + ")");
                client.gui.hud.setOverlayMessage(message, false);
                if (client.player != null && at >= 0) {
                    client.player.playSound(SoundEvents.BOOK_PAGE_TURN, 1.0F, 1.0F);
                }
                return;
            }
        }
        client.gui.setScreen(new net.nosam08.enchantmaxxing.workspace.WorkspaceMenu());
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
