package net.nosam08.enchantmaxxing.emm.upgrade;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.nosam08.enchantmaxxing.EnchantifyClient;
import net.nosam08.enchantmaxxing.config.MenuStyle;
import net.nosam08.enchantmaxxing.emm.EnchantmaxBuilder;
import net.nosam08.enchantmaxxing.emm.EnchantmaxMenu;
import net.nosam08.enchantmaxxing.profiles.Profiles;
import net.nosam08.enchantmaxxing.tooltips.Enchantips;

public class DiamondShots implements FabricClientGameTest {
    static int failed = 0;
    static void check(boolean ok, String what) { System.out.println("SHOTS " + (ok ? "ok: " : "FAIL: ") + what); if (!ok) failed++; }

    @SuppressWarnings("unchecked")
    static <T> T get(Object o, String name) {
        try { var f = o.getClass().getDeclaredField(name); f.setAccessible(true); return (T) f.get(o); }
        catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }
    static UpgradeBoardComponent rows(UpgradeMenu m) { return get(m, "rows"); }
    static LevelPopup popup(UpgradeMenu m) { return get(m, "levels"); }
    static UpgradeBoard<Holder<Enchantment>> board(UpgradeMenu m) { return get(m, "board"); }
    static UpgradeBoard.Option<Holder<Enchantment>> option(UpgradeMenu m, String id) {
        return board(m).all().stream().filter(o -> o.key.getRegisteredName().equals("minecraft:" + id)).findFirst().orElseThrow(() -> new AssertionError("no " + id));
    }
    static int level(UpgradeMenu m, String id) { return option(m, id).level(); }

    ClientGameTestContext c;

    UpgradeMenu open(ItemStack stack) {
        c.runOnClient(mc -> mc.gui.setScreen(new UpgradeMenu(stack, EnchantmaxBuilder.build_direct(stack))));
        c.waitTicks(20);
        return c.computeOnClient(mc -> (UpgradeMenu) mc.gui.screen());
    }
    double[] px(double x, double y) { double s = c.computeOnClient(mc -> (double) mc.getWindow().getGuiScale()); return new double[] { x * s, y * s }; }
    double[] diamond(UpgradeMenu m, String id) {
        double[] p = c.computeOnClient(mc -> {
            var r = rows(m); BoardLayout l = get(r, "layout"); var want = option(m, id);
            for (var row : l.rows) for (var cell : row.cells())
                if (board(m).tiers().get(cell.tier()).options.get(cell.option()) == want)
                    return new double[] { r.x() + cell.x() + 17, r.y() + cell.y() + 11 };
            throw new AssertionError("no diamond " + id);
        });
        return px(p[0], p[1]);
    }
    double[] chip(UpgradeMenu m, int index) {
        double[] p = c.computeOnClient(mc -> new double[] { popup(m).x() + 6 + index * 23 + 10, popup(m).y() + 18 + 10 });
        return px(p[0], p[1]);
    }
    void move(double[] p) { c.getInput().setCursorPos(p[0], p[1]); c.waitTicks(3); }
    void click(double[] p) { move(p); c.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT); c.waitTicks(3); }
    void right(double[] p) { move(p); c.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT); c.waitTicks(3); }
    void away() { c.getInput().setCursorPos(3, 300); c.waitTicks(12); }
    /** Whether the open pop-up lies over a visible diamond of a later row. */
    boolean covers(UpgradeMenu m) {
        return c.computeOnClient(mc -> {
            var r = rows(m); var p = popup(m); BoardLayout l = get(r, "layout"); boolean later = false;
            for (var row : l.rows) {
                if (later) for (var cell : row.cells()) {
                    double x = r.x() + cell.x(), y = r.y() + cell.y();
                    if (x < p.x() + p.width() && x + 34 > p.x() && y < p.y() + p.height() && y + 22 > p.y() && y < m.height - 60) return true;
                }
                if (row.cells().stream().anyMatch(q -> board(m).tiers().get(q.tier()).options.get(q.option()) == p.option)) later = true;
            }
            return false;
        });
    }
    boolean popped(UpgradeMenu m) { return c.computeOnClient(mc -> popup(m) != null); }
    double[] slot(UpgradeMenu m, int i) {
        double[] p = c.computeOnClient(mc -> { LoadoutBar b = get(m, "loadouts"); int n = LoadoutBarSize(b); double left = b.x() + (b.width() - n * 20 + 3) / 2.0; return new double[] { left + i * 20 + 8, b.y() + 9 }; });
        return px(p[0], p[1]);
    }
    static int LoadoutBarSize(LoadoutBar b) { java.util.List<?> l = get(b, "slots"); return l.size(); }

    @Override
    public void runTest(ClientGameTestContext c) {
        this.c = c;
        try (var sp = c.worldBuilder().create()) {
            c.waitTicks(40);
            c.getInput().resizeWindow(1920, 1080);
            c.waitTicks(5);
            var sword = new ItemStack(Items.NETHERITE_SWORD);
            c.runOnClient(mc -> { EnchantifyClient.CONFIG.defaultX = false; mc.player.getInventory().setItem(mc.player.getInventory().getSelectedSlot(), sword.copy()); });
            c.waitTicks(2);
            c.getInput().pressKey(EnchantifyClient.MAXXING);
            c.waitTicks(10);
            check(c.computeOnClient(mc -> mc.gui.screen() instanceof EnchantmaxMenu), "X opens the classic menu by default");
            c.runOnClient(mc -> { mc.gui.setScreen(null); EnchantifyClient.CONFIG.menu_style = MenuStyle.DIAMOND; });
            c.waitTicks(3);
            c.getInput().pressKey(EnchantifyClient.MAXXING);
            c.waitTicks(20);
            check(c.computeOnClient(mc -> mc.gui.screen() instanceof UpgradeMenu), "X opens the diamond menu");
            away(); c.takeScreenshot("01-empty");
            var m = c.computeOnClient(mc -> (UpgradeMenu) mc.gui.screen());

            click(diamond(m, "sharpness"));
            check(level(m, "sharpness") == 5 && popped(m), "a click picks the highest level and pops up the levels");
            c.takeScreenshot("02-popup");
            move(chip(m, 2)); c.takeScreenshot("03-popup-hover");
            click(chip(m, 2));
            check(level(m, "sharpness") == 3 && !popped(m), "a level in the pop-up is picked and closes it");
            click(diamond(m, "smite"));
            check(level(m, "smite") == 5 && level(m, "sharpness") == 0, "a joined diamond swaps out its rival");
            click(diamond(m, "smite"));
            check(level(m, "smite") == 5 && !popped(m), "a second click on the same diamond only closes the pop-up");
            click(diamond(m, "smite")); click(chip(m, 5));
            check(level(m, "smite") == 0 && !popped(m), "the red chip takes it off");
            for (var id : new String[] { "sharpness", "bane_of_arthropods", "looting", "sweeping_edge", "unbreaking" }) {
                click(diamond(m, id)); check(popped(m) && !covers(m), id + " pops up clear of the diamonds below");
                right(diamond(m, id)); check(level(m, id) == 0 && !popped(m), id + " right-click removes and closes");
            }
            click(diamond(m, "sharpness")); click(diamond(m, "looting"));
            check(level(m, "sharpness") == 5 && level(m, "looting") == 3 && popped(m), "clicking another diamond moves the pop-up there");
            move(chip(m, 0)); c.getInput().scroll(-1); c.waitTicks(3);
            check(level(m, "looting") == 2 && popped(m), "the wheel steps the level in the pop-up");
            c.getInput().pressKey(InputConstants.KEY_ESCAPE); c.waitTicks(3);
            check(!popped(m) && c.computeOnClient(mc -> mc.gui.screen() == m), "Escape closes only the pop-up");
            right(diamond(m, "looting"));
            check(level(m, "looting") == 0, "a right click takes it off");
            c.runOnClient(mc -> EnchantifyClient.CONFIG.toggle_max_level = false);
            click(diamond(m, "looting"));
            check(level(m, "looting") == 0 && popped(m), "with Toggle Max Level off nothing is picked yet");
            away(); c.takeScreenshot("04-popup-toggle-off");
            click(chip(m, 1)); check(level(m, "looting") == 2, "then the pop-up picks");
            c.runOnClient(mc -> EnchantifyClient.CONFIG.toggle_max_level = true);
            move(diamond(m, "smite")); c.waitTicks(5); c.takeScreenshot("05-hover-rival");
            c.getInput().scroll(-20); c.waitTicks(20);
            click(diamond(m, "mending"));
            check(level(m, "mending") == 1 && !popped(m), "a single-level enchantment just switches on");
            c.takeScreenshot("06-scrolled");
            click(diamond(m, "mending")); check(level(m, "mending") == 0, "and off");
            click(diamond(m, "mending"));
            c.getInput().scroll(20); c.waitTicks(20); away(); c.takeScreenshot("07-build");
            double[] ap = c.computeOnClient(mc -> new double[] { m.width / 2.0 + 49, m.height - 15 });
            click(px(ap[0], ap[1])); c.waitTicks(5);
            check(c.computeOnClient(mc -> mc.gui.screen() == null && Enchantips.ACTIVE_TASKS.size() == 1), "Apply saves the build and closes");
            check(c.computeOnClient(mc -> Enchantips.ACTIVE_TASKS.values().iterator().next().profile.size()) == 3, "with all three enchantments");
            c.getInput().pressKey(EnchantifyClient.MAXXING); c.waitTicks(20);
            var m2 = c.computeOnClient(mc -> (UpgradeMenu) mc.gui.screen());
            check(level(m2, "sharpness") == 5 && level(m2, "looting") == 2 && level(m2, "mending") == 1, "reopening shows the build");

            click(slot(m2, 1)); check(level(m2, "sharpness") == 5 && level(m2, "unbreaking") == 3, "the star loads the default build");
            away(); c.takeScreenshot("08-default");
            click(slot(m2, 2)); c.waitTicks(3);
            check(c.computeOnClient(mc -> m2.isTyping()), "+ opens a name box that takes the keyboard");
            c.getInput().pressKey(InputConstants.KEY_X); c.getInput().typeChars("xmax"); c.waitTicks(3);
            check(c.computeOnClient(mc -> mc.gui.screen() == m2), "typing x keeps the menu open");
            c.takeScreenshot("09-naming");
            c.getInput().pressKey(InputConstants.KEY_RETURN); c.waitTicks(3);
            check(Profiles.load("xmax").size() > 3, "Enter saves the profile");
            away(); c.takeScreenshot("10-saved");

            var worn = sword.copy();
            c.runOnClient(mc -> { var reg = EnchantmaxBuilder.all_enchantments(); reg.listElements().forEach(h -> { if (h.getRegisteredName().equals("minecraft:unbreaking")) worn.enchant(h, 1); if (h.getRegisteredName().equals("minecraft:mending")) worn.enchant(h, 1); }); });
            var m3 = open(worn); click(diamond(m3, "unbreaking")); away(); c.takeScreenshot("11-upgrade");
            var m4 = open(new ItemStack(Items.TRIDENT)); click(diamond(m4, "loyalty")); click(diamond(m4, "channeling"));
            check(level(m4, "loyalty") == 3 && level(m4, "channeling") == 1, "loyalty and channeling stay together");
            away(); c.takeScreenshot("12-trident");
            open(new ItemStack(Items.NETHERITE_BOOTS)); away(); c.takeScreenshot("13-boots");
            var m5 = open(new ItemStack(Items.BOOK)); away(); c.takeScreenshot("14-book");
            c.getInput().resizeWindow(1280, 720); c.waitTicks(10); away(); c.takeScreenshot("15-book-1280");
            c.getInput().resizeWindow(854, 480); c.waitTicks(10);
            var m6 = open(sword.copy()); click(diamond(m6, "looting")); away(); c.takeScreenshot("16-small");
            c.runOnClient(mc -> mc.options.guiScale().set(2)); c.getInput().resizeWindow(1920, 1080); c.waitTicks(10);
            var m7 = open(sword.copy()); click(diamond(m7, "sharpness")); away(); c.takeScreenshot("17-scale2");
            c.runOnClient(mc -> mc.gui.setScreen(com.terraformersmc.modmenu.ModMenu.getConfigScreen("enchantify", null)));
            c.waitTicks(30); click(new double[] { 700, 218 }); c.waitTicks(30); c.takeScreenshot("18-config");
        }
        if (failed > 0) throw new AssertionError(failed + " checks failed");
    }
}
