package net.nosam08.enchantmaxxing.trims;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.nosam08.enchantmaxxing.config.FttControls;
import net.nosam08.enchantmaxxing.labs.LabsConfig;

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
            while (FttControls.trims().consumeClick()) {
                if (LabsConfig.trims && client.player != null) client.gui.setScreen(new TrimMenu());
            }
            if (LabsConfig.trims && client.player != null && ++ticks % INTERVAL == 0) look(client);
        });
    }

    /** The open menu includes your inventory, and with nothing open it is your inventory. */
    private static void look(Minecraft client) {
        // The creative tabs list every template there is.
        if (client.gui.screen() instanceof CreativeModeInventoryScreen) return;
        boolean news = false;
        for (var stack : client.player.containerMenu.getItems()) {
            var pattern = Trims.patternOf(stack.getItem());
            if (pattern != null) news |= TrimStore.PLAN.find(pattern);
        }
        if (news) TrimStore.save();
    }
}
