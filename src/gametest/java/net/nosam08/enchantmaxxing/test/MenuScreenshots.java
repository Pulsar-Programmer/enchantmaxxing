package net.nosam08.enchantmaxxing.test;

import com.mojang.blaze3d.platform.InputConstants;
import main.walksy.lib.core.WalksyLib;
import main.walksy.lib.core.gui.WalksyLibPanelScreen;
import main.walksy.lib.core.gui.style.UiStyle;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.nosam08.enchantmaxxing.EnchantifyClient;
import net.nosam08.enchantmaxxing.emm.EnchantmaxBuilder;
import net.nosam08.enchantmaxxing.emm.EnchantmaxMenu;
import net.nosam08.enchantmaxxing.emm.walksy.WalksyEnchantMenu;
import net.nosam08.enchantmaxxing.tooltips.Enchantips;
import net.nosam08.enchantmaxxing.tooltips.ds.ItemStackKey;

/** Screenshots the current Enchantmax menu next to the WalksyLib prototype. */
public class MenuScreenshots implements FabricClientGameTest {

    @Override
    public void runTest(ClientGameTestContext context) {
        context.getInput().resizeWindow(1920, 1080);
        try (var world = context.worldBuilder().create()) {
            context.waitTicks(20);
            ItemStack sword = new ItemStack(Items.GOLDEN_SWORD);

            context.setScreen(() -> EnchantmaxMenu.direct(sword, EnchantmaxBuilder.build_direct(sword)));
            context.waitTicks(20);
            context.takeScreenshot("current");

            // Modern style, opened directly.
            context.runOnClient(client -> style(UiStyle.MODERN));
            context.setScreen(() -> new WalksyEnchantMenu(sword, EnchantmaxBuilder.build_direct(sword)));
            context.waitTicks(12);
            click(context, 254, 226); // Default profile
            context.waitTicks(20);
            context.takeScreenshot("walksy-modern");

            // Minecraft style, opened the way a player does: X with the sword in hand.
            context.runOnClient(client -> {
                style(UiStyle.MINECRAFT);
                client.gui.setScreen(null);
                EnchantifyClient.CONFIG.defaultX = false;
                EnchantifyClient.CONFIG.do_fancy_menu = true;
                client.player.getInventory().setItem(client.player.getInventory().getSelectedSlot(), sword.copy());
            });
            context.waitTicks(3);
            context.getInput().pressKey(EnchantifyClient.MAXXING);
            context.waitForScreen(WalksyEnchantMenu.class);
            context.waitTicks(12);
            click(context, 254, 226);
            context.waitTicks(20);
            context.takeScreenshot("walksy-minecraft");

            // Smite can't join the default profile's Sharpness, so picking it has to replace it.
            click(context, 1655, 343); // third row: Bane, Sharpness, Smite
            context.waitTicks(20);
            context.takeScreenshot("walksy-minecraft-smite");
            click(context, 1714, 108); // Apply
            context.waitTicks(20);
            String applied = context.computeOnClient(client -> Enchantips.ACTIVE_TASKS.get(new ItemStackKey(sword)).profile
                .stream().map(e -> e.enchantment().getRegisteredName() + " " + e.level()).sorted().toList().toString());
            System.out.println("APPLIED " + applied);
            if (!applied.contains("minecraft:smite 5") || applied.contains("sharpness")) {
                throw new AssertionError("Unexpected task: " + applied);
            }
            if (context.computeOnClient(client -> client.gui.screen() != null)) {
                throw new AssertionError("Apply should close the menu");
            }

            context.setScreen(() -> new WalksyLibPanelScreen(null, "FTT").preselect(EnchantifyClient.MOD_ID));
            context.waitTicks(15);
            context.takeScreenshot("config");
            context.setScreen(() -> null);
        }
    }

    /** Clicks a point given in 1920x1080 screenshot pixels. */
    private static void click(ClientGameTestContext context, int x, int y) {
        double[] size = context.computeOnClient((Minecraft client) -> new double[] {
            client.getWindow().getScreenWidth(), client.getWindow().getScreenHeight() });
        context.getInput().setCursorPos(size[0] * x / 1920, size[1] * y / 1080);
        context.waitTicks(3);
        context.getInput().holdMouseFor(InputConstants.MOUSE_BUTTON_LEFT, 2);
    }

    @SuppressWarnings("unchecked")
    private static void style(UiStyle style) {
        var appearance = WalksyLib.getInstance().getAppearancePage();
        appearance.setLightMode(false);
        appearance.config().options().filter(option -> option.getName().equals("Style"))
            .forEach(option -> option.setValue(style));
    }
}
