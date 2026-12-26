package net.nosam08.enchantmaxxing;

import java.util.stream.Stream;
import java.util.stream.StreamSupport;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.KeyMapping;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvents;
import net.nosam08.enchantmaxxing.aom.AnvilMenu;
import net.nosam08.enchantmaxxing.builds.BuildBook;
import net.nosam08.enchantmaxxing.builds.BuildTooltips;
import net.nosam08.enchantmaxxing.checklist.ChecklistDetector;
import net.nosam08.enchantmaxxing.commands.CfttCommand;
import net.nosam08.enchantmaxxing.config.EnchantifyConfig;
import net.nosam08.enchantmaxxing.config.FttControls;
import net.nosam08.enchantmaxxing.emm.EnchantmaxBuilder;
import net.nosam08.enchantmaxxing.emm.EnchantmaxMenu;
import net.nosam08.enchantmaxxing.emm.EnchantmaxMenuAfterfuse;
import net.nosam08.enchantmaxxing.emm.diamond.DiamondMenu;
import net.nosam08.enchantmaxxing.emm.diamond.DiamondMenuAfterfuse;
import net.nosam08.enchantmaxxing.emm.ds.ArchetypesInsert;
import net.nosam08.enchantmaxxing.emm.slots.MenuEntries;
import net.nosam08.enchantmaxxing.emm.stars.StarChartMenu;
import net.nosam08.enchantmaxxing.emm.upgrade.UpgradeMenu;
import net.nosam08.enchantmaxxing.info.EnchantmentViewer;
import net.nosam08.enchantmaxxing.labs.LabsConfig;
import net.nosam08.enchantmaxxing.labs.MenuStyle;
import net.nosam08.enchantmaxxing.mixins.HandledScreenAccessor;
import net.nosam08.enchantmaxxing.profiles.ProfileStore;
import net.nosam08.enchantmaxxing.tooltips.Enchantips;
import net.nosam08.enchantmaxxing.tooltips.ds.ItemStackKey;
import net.nosam08.enchantmaxxing.trims.TrimMaxxing;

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

    // Registered in onInitializeClient rather than in static initializers, so that reading
    // EnchantifyClient.CONFIG (as the unit tests do) doesn't need a running Minecraft client.
    public static KeyMapping MAXXING;
    public static KeyMapping ORDERING;
    public static KeyMapping GRAPH;

    private static void registerKeyMappings() {
        MAXXING = FttControls.openMenu();
        ORDERING = FttControls.ordering();
        GRAPH = FttControls.graph();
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
                // Letters typed into a profile name aren't hotkeys.
                if (screen instanceof net.nosam08.enchantmaxxing.ui.BaseUIScreen<?> menu && menu.isTyping()) {
                    return;
                }
                if (MAXXING.matches(keyInput)) {
                    on_emenu_open(client);
                }
                if (GRAPH.matches(keyInput)) {
                    on_graph_open(client);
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
        });

        ItemTooltipCallback.EVENT.register((stack, _context, _type, lines) -> {
            // Runs for every tooltip every frame; skip copying the stack into a key when there are no tasks.
            if(Enchantips.ACTIVE_TASKS.isEmpty()) return;
            var builds = BuildBook.builds(stack);
            if(!builds.isEmpty()){
                BuildTooltips.generate(lines, builds, stack);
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

        // Ticks the item checklists off from chests and villager trades as they are opened.
        ChecklistDetector.register();

        EnchantmentViewer.register();

        // Load this world's saved profiles once joined; flush them on disconnect.
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> ProfileStore.on_join(client));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ProfileStore.on_disconnect());

        TrimMaxxing.register();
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
        var profile = BuildBook.first_build(key);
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
        client.gui.setScreen(new net.nosam08.enchantmaxxing.aom.graph.TaskGraphMenu(order, profile));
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

        if(LabsConfig.menu_style == MenuStyle.DRG || LabsConfig.menu_style == MenuStyle.STAR_CHART){
            var entries = MenuEntries.of(item);
            if(entries.isEmpty()){
                return;
            }

            client.gui.setScreen(LabsConfig.menu_style == MenuStyle.DRG ? new UpgradeMenu(item, entries) : new StarChartMenu(item, entries));
            return;
        }

        if(!CONFIG.do_afterfuse){
            var instructions = EnchantmaxBuilder.build_direct(item);
            if(instructions.isEmpty()){
                return;
            }

            // for (var bucketGroup : instructions) {
            //     Enchantify.LOGGER.info(bucketGroup.display());
            // }

            client.gui.setScreen(LabsConfig.menu_style == MenuStyle.DIAMOND
                ? new DiamondMenu(item, instructions)
                : EnchantmaxMenu.direct(item, instructions));
        } else {
            var plan = EnchantmaxBuilder.build_afterfuse_plan(item);
            if(plan.groups().isEmpty()){
                return;
            }

            client.gui.setScreen(LabsConfig.menu_style == MenuStyle.DIAMOND
                ? new DiamondMenuAfterfuse(item, plan)
                : new EnchantmaxMenuAfterfuse(item, plan));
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
