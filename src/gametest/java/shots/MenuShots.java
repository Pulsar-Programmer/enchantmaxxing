package shots;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.nosam08.enchantmaxxing.EnchantifyClient;
import net.nosam08.enchantmaxxing.emm.EnchantmaxBuilder;
import net.nosam08.enchantmaxxing.emm.stars.*;
import net.nosam08.enchantmaxxing.tooltips.Enchantips;

public class MenuShots implements FabricClientGameTest {
    static void check(boolean ok, String what) { if (!ok) throw new AssertionError(what); System.out.println("SHOTS ok: " + what); }

    static double[] bar(StarChartMenu m, int child) {
        try {
            var f = StarChartMenu.class.getDeclaredField("profiles"); f.setAccessible(true); var p = f.get(m);
            var g = p.getClass().getDeclaredField("bar"); g.setAccessible(true);
            var u = ((net.nosam08.enchantmaxxing.ui.FlowLayout) g.get(p)).children().get(child);
            return new double[] { u.x() + 2, u.y() + 4 };
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }
    static double applyX(StarChartMenu m) {
        try { var f = StarChartMenu.class.getDeclaredField("apply"); f.setAccessible(true); return ((net.nosam08.enchantmaxxing.ui.UIComponent) f.get(m)).x() + 5.0; }
        catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }
    StarChartMenu open(ClientGameTestContext c, ItemStack stack) {
        c.runOnClient(mc -> mc.gui.setScreen(new StarChartMenu(stack, EnchantmaxBuilder.build_direct(stack))));
        c.waitTicks(30);
        return c.computeOnClient(mc -> (StarChartMenu) mc.gui.screen());
    }
    double[] at(ClientGameTestContext c, StarChartMenu m, String id, int level) {
        return c.computeOnClient(mc -> {
            var l = m.sky().chartLayout();
            for (var r : l.rays) if (r.star.id.equals("minecraft:" + id)) {
                double s = mc.getWindow().getGuiScale();
                if (level < 0) return new double[] { (r.label.x() + 8) * s, (r.label.y() + 4) * s };
                double rad = l.radius(r.star, level);
                return new double[] { l.x(r, rad) * s, l.y(r, rad) * s };
            }
            throw new AssertionError("no star " + id);
        });
    }
    void move(ClientGameTestContext c, double[] p) { c.getInput().setCursorPos(p[0], p[1]); c.waitTicks(2); }
    void click(ClientGameTestContext c, double[] p) { move(c, p); c.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT); c.waitTicks(2); }
    void away(ClientGameTestContext c) { c.getInput().setCursorPos(3, 300); c.waitTicks(25); }
    int goal(StarChartMenu m, String id) { return m.chart().star("minecraft:" + id).goal(); }

    @Override
    public void runTest(ClientGameTestContext c) {
        try (var sp = c.worldBuilder().create()) {
            c.waitTicks(60);
            c.getInput().resizeWindow(1920, 1080);
            c.waitTicks(5);
            var sword = new ItemStack(Items.NETHERITE_SWORD);

            // The real way in: hold a sword, press X.
            c.runOnClient(mc -> { EnchantifyClient.CONFIG.defaultX = false; mc.player.getInventory().setItem(mc.player.getInventory().getSelectedSlot(), sword.copy()); });
            c.waitTicks(2);
            c.getInput().pressKey(EnchantifyClient.MAXXING);
            c.waitTicks(10);
            check(c.computeOnClient(mc -> mc.gui.screen() instanceof net.nosam08.enchantmaxxing.emm.EnchantmaxMenu), "X opens the classic menu by default");
            c.takeScreenshot("00-classic");
            c.runOnClient(mc -> { mc.gui.setScreen(null); EnchantifyClient.CONFIG.menu_style = net.nosam08.enchantmaxxing.config.MenuStyle.STAR_CHART; });
            c.waitTicks(2);
            c.getInput().pressKey(EnchantifyClient.MAXXING);
            c.waitTicks(30);
            check(c.computeOnClient(mc -> mc.gui.screen() instanceof StarChartMenu), "X opens the star chart");
            c.takeScreenshot("01-empty");
            var m = c.computeOnClient(mc -> (StarChartMenu) mc.gui.screen());
            click(c, at(c, m, "sharpness", 5)); check(goal(m, "sharpness") == 5, "click picks a level");
            click(c, at(c, m, "looting", 2)); check(goal(m, "looting") == 2, "click picks a middle level");
            click(c, at(c, m, "unbreaking", -1)); check(goal(m, "unbreaking") == 3, "a name picks the highest level");
            click(c, at(c, m, "fire_aspect", 1));
            c.takeScreenshot("02-runes");
            click(c, at(c, m, "mending", 1)); away(c);
            c.takeScreenshot("03-partial");
            move(c, at(c, m, "smite", 4)); c.waitTicks(10);
            c.takeScreenshot("04-hover-rival");
            click(c, at(c, m, "smite", 4)); check(goal(m, "smite") == 4 && goal(m, "sharpness") == 0, "a rival takes over");
            click(c, at(c, m, "sharpness", 5));
            move(c, at(c, m, "looting", 2)); c.getInput().scroll(1); c.waitTicks(2); check(goal(m, "looting") == 3, "wheel raises a level");
            for (var id : new String[] { "fire_aspect", "knockback", "sweeping_edge" }) click(c, at(c, m, id, m.chart().star("minecraft:" + id).max));
            check(m.chart().complete(), "every star lit is complete");
            away(c); c.takeScreenshot("05-complete");
            c.runOnClient(mc -> { mc.gui.setScreen(null); });

            m = open(c, new ItemStack(Items.NETHERITE_BOOTS)); away(c); c.takeScreenshot("06-boots");
            click(c, at(c, m, "protection", 4)); click(c, at(c, m, "feather_falling", 4)); click(c, at(c, m, "depth_strider", 3)); click(c, at(c, m, "thorns", 2)); away(c);
            c.takeScreenshot("07-boots-picked");
            m = open(c, new ItemStack(Items.TRIDENT)); click(c, at(c, m, "loyalty", 3)); click(c, at(c, m, "channeling", 1)); away(c); c.takeScreenshot("08-trident");
            m = open(c, new ItemStack(Items.BOOK)); away(c); c.takeScreenshot("09-book");
            var bm = m; c.runOnClient(mc -> bm.sky().turnPage(1)); away(c); c.takeScreenshot("10-book-2");

            c.getInput().resizeWindow(854, 480); c.waitTicks(5);
            m = open(c, sword.copy()); click(c, at(c, m, "sharpness", 5)); click(c, at(c, m, "unbreaking", 3)); away(c); c.takeScreenshot("11-small");
            // The bottom bar: open the profile list, pick Default, then Apply.
            var s = c.computeOnClient(mc -> new double[] { mc.getWindow().getGuiScale(), mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight() });
            click(c, new double[] { (s[1] - 18) * s[0], (s[2] - 13) * s[0] }); c.waitTicks(5); c.takeScreenshot("12-profiles");
            m = open(c, new ItemStack(Items.BOOK)); away(c); c.takeScreenshot("13-small-book");
            var sm = open(c, sword.copy()); click(c, at(c, sm, "sharpness", 4));
            double ax = c.computeOnClient(mc -> applyX(sm));
            click(c, new double[] { ax * s[0], (s[2] - 13) * s[0] });
            check(c.computeOnClient(mc -> mc.gui.screen() == null && Enchantips.ACTIVE_TASKS.size() == 1), "Apply saves the build and closes");
            m = open(c, sword.copy()); check(goal(m, "sharpness") == 4, "reopening shows the build");
            // Save a profile whose name contains the menu's own hotkey.
            var pm = m;
            double[] plus = c.computeOnClient(mc -> bar(pm, 0)); click(c, new double[] { plus[0] * s[0], plus[1] * s[0] });
            var box = new double[] { plus[0] * s[0], (plus[1] - 26) * s[0] }; click(c, box);
            check(c.computeOnClient(mc -> pm.typing()), "the name box takes the keyboard");
            c.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_X); c.getInput().typeChars("xmax"); c.waitTicks(3);
            check(c.computeOnClient(mc -> mc.gui.screen() == pm), "typing x keeps the menu open");
            c.takeScreenshot("14-naming");
            click(c, new double[] { (s[1] - 18) * s[0], box[1] }); c.waitTicks(3);
            System.out.println("SHOTS profiles: " + net.nosam08.enchantmaxxing.profiles.Profiles.list());
            check(net.nosam08.enchantmaxxing.profiles.Profiles.load("xmax").size() == 1, "the profile is saved");
            c.takeScreenshot("15-saved");
            // The config screen's own Menu Style row.
            c.runOnClient(mc -> mc.gui.setScreen(com.terraformersmc.modmenu.ModMenu.getConfigScreen("enchantify", null)));
            c.waitTicks(40); c.takeScreenshot("16-config");
        }
    }
}
