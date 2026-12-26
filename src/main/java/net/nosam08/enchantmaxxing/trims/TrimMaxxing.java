package net.nosam08.enchantmaxxing.trims;

import org.jetbrains.annotations.Nullable;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.item.ItemStack;
import net.nosam08.enchantmaxxing.EnchantifyClient;
import net.nosam08.enchantmaxxing.config.FttControls;
import net.nosam08.enchantmaxxing.info.viewers.RecipeViewers;
import net.nosam08.enchantmaxxing.labs.LabsConfig;
import net.nosam08.enchantmaxxing.mixins.HandledScreenAccessor;

/** Trim Maxxing (issue #26): its key, and spotting templates in your inventory and the containers you open. */
public final class TrimMaxxing {

    /** Ticks between looks for templates. */
    private static final int INTERVAL = 10;
    private static int ticks = 0;

    private TrimMaxxing() {}

    /** Call once from client init, after ProfileStore's join hook, which picks the world's folder. */
    public static void register() {
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> TrimStore.load());
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (FttControls.trims().consumeClick()) open(client, null);
            if (LabsConfig.trims && client.player != null && ++ticks % INTERVAL == 0) look(client);
        });
        ScreenEvents.BEFORE_INIT.register((client, opened, width, height) -> {
            if (!(opened instanceof AbstractContainerScreen<?>)) return;
            ScreenKeyboardEvents.afterKeyPress(opened).register((screen, event) -> {
                if (FttControls.trims().matches(event) && !screen.isInputCaptured() && !RecipeViewers.typing()) open(client, screen);
            });
        });
    }

    /** Starts a task for the gear being pointed at, opens the page of a template, or else shows your tasks. */
    private static void open(Minecraft client, @Nullable Screen parent) {
        if (!LabsConfig.trims || client.player == null) return;
        TrimCatalog.clearCache();
        boolean pointing = parent instanceof AbstractContainerScreen<?> container
            && (!container.getMenu().getCarried().isEmpty() || ((HandledScreenAccessor) container).enchantify$getHoveredSlot() != null);
        client.gui.setScreen(pointing ? pointed(EnchantifyClient.detect_hovered_item(client), parent)
            : parent == null ? held(client.player.getMainHandItem()) : new TrimMenu(parent));
    }

    /** Armor in your hand starts a task. Tools don't: you hold those all the time. */
    private static Screen held(ItemStack item) {
        var gear = TrimCatalog.gearId(item);
        return gear != null && !TrimPiece.of(gear).tool() ? new TrimTaskMenu(item, null) : new TrimMenu(null);
    }

    private static Screen pointed(ItemStack item, Screen parent) {
        if (TrimCatalog.gearId(item) != null) return new TrimTaskMenu(item, parent);
        var pattern = TrimCatalog.templatePattern(item);
        return pattern != null ? new TrimPageMenu(pattern, parent) : new TrimMenu(parent);
    }

    /** The open menu includes your inventory, and with nothing open it is your inventory. */
    private static void look(Minecraft client) {
        // The creative tabs list every template there is.
        if (client.gui.screen() instanceof CreativeModeInventoryScreen) return;
        boolean news = false;
        for (var task : TrimStore.PLAN.tasks()) {
            if (task.isDone() || !TrimCatalog.carriesTrimmed(task) || !task.markDone()) continue;
            TrimStore.PLAN.markSeen(task.pattern());
            news = true;
        }
        for (var stack : client.player.containerMenu.getItems()) {
            var pattern = TrimCatalog.templatePattern(stack);
            if (pattern != null) news |= TrimStore.PLAN.markSeen(pattern);
        }
        if (news) TrimStore.save();
    }
}
