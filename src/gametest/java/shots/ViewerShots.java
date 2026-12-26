package shots;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.nosam08.enchantmaxxing.EnchantifyClient;
import net.nosam08.enchantmaxxing.emm.EnchantmaxBuilder;
import net.nosam08.enchantmaxxing.info.EnchantmentInfoMenu;
import net.nosam08.enchantmaxxing.info.EnchantmentSpriteComponent;
import net.nosam08.enchantmaxxing.info.viewers.RecipeViewers;
import net.nosam08.enchantmaxxing.ui.BaseUIScreen;
import net.nosam08.enchantmaxxing.ui.ParentUIComponent;
import net.nosam08.enchantmaxxing.ui.UIComponent;

public class ViewerShots implements FabricClientGameTest {
    static void check(boolean ok, String what) { if (!ok) throw new AssertionError(what); System.out.println("SHOTS ok: " + what); }
    static void note(String what) { System.out.println("SHOTS note: " + what); }

    static ItemStack book(Object... idLevel) {
        var reg = EnchantmaxBuilder.all_enchantments();
        var m = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        for (int i = 0; i < idLevel.length; i += 2) {
            var e = reg.getValue(Identifier.withDefaultNamespace((String) idLevel[i]));
            m.set(reg.wrapAsHolder(e), (Integer) idLevel[i + 1]);
        }
        var stack = new ItemStack(Items.ENCHANTED_BOOK);
        stack.set(DataComponents.STORED_ENCHANTMENTS, m.toImmutable());
        return stack;
    }

    static int intField(Object o, String name) {
        try {
            Class<?> c = o.getClass();
            while (c != null) {
                try { var f = c.getDeclaredField(name); f.setAccessible(true); return f.getInt(o); }
                catch (NoSuchFieldException e) { c = c.getSuperclass(); }
            }
        } catch (IllegalAccessException e) { throw new AssertionError(e); }
        throw new AssertionError("no field " + name);
    }

    /** Window pixels of the centre of menu slot {@code index} on the open container screen. */
    double[] slotPos(ClientGameTestContext c, int index) {
        return c.computeOnClient(mc -> {
            var screen = (AbstractContainerScreen<?>) mc.gui.screen();
            Slot slot = screen.getMenu().slots.get(index);
            double s = mc.getWindow().getGuiScale();
            int left = intField(screen, "leftPos"), top = intField(screen, "topPos");
            return new double[] { (left + slot.x + 8) * s, (top + slot.y + 8) * s };
        });
    }

    static void collect(UIComponent c, List<UIComponent> rows) {
        if (c instanceof ParentUIComponent p) {
            var kids = p.children();
            if (!kids.isEmpty() && kids.get(0) instanceof EnchantmentSpriteComponent && kids.size() == 2) rows.add(c);
            for (var k : kids) collect(k, rows);
        }
    }

    static List<UIComponent> pickerRows(Minecraft mc) {
        try {
            var f = BaseUIScreen.class.getDeclaredField("uiRoot"); f.setAccessible(true);
            var rows = new ArrayList<UIComponent>();
            collect((UIComponent) f.get(mc.gui.screen()), rows);
            return rows;
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }

    void openInventory(ClientGameTestContext c) {
        c.runOnClient(mc -> mc.gui.setScreen(new InventoryScreen(mc.player)));
        c.waitTicks(20);
    }

    void move(ClientGameTestContext c, double[] p) { c.getInput().setCursorPos(p[0], p[1]); c.waitTicks(3); }
    String screenName(ClientGameTestContext c) {
        return c.computeOnClient(mc -> mc.gui.screen() == null ? "none" : mc.gui.screen().getClass().getName());
    }

    @Override
    public void runTest(ClientGameTestContext c) {
        try (var sp = c.worldBuilder().create()) {
            c.waitTicks(60);
            c.getInput().resizeWindow(1920, 1080);
            c.waitTicks(5);

            c.runOnClient(mc -> {
                var inv = mc.player.getInventory();
                inv.setItem(9, book("sharpness", 5));
                inv.setItem(10, book("sharpness", 5, "unbreaking", 3, "mending", 1, "looting", 3, "fire_aspect", 2));
                inv.setItem(11, new ItemStack(Items.DIAMOND_SWORD));
            });
            c.waitTicks(5);

            // 1. One enchantment: hover the book in the inventory and press I.
            openInventory(c);
            move(c, slotPos(c, 9));
            c.takeScreenshot("01-hover-book");
            c.getInput().pressKey(EnchantifyClient.VIEWER);
            c.waitTicks(20);
            check(screenName(c).endsWith("EnchantmentInfoMenu"), "I over a one-enchantment book opens its page: " + screenName(c));
            c.getInput().setCursorPos(3, 3); c.waitTicks(10);
            c.takeScreenshot("02-info-page");
            c.runOnClient(mc -> mc.gui.screen().onClose()); c.waitTicks(5);
            check(screenName(c).equals("none"), "Escape from it goes back to the game");

            // 2. Several enchantments: the pick list.
            openInventory(c);
            move(c, slotPos(c, 10));
            c.getInput().pressKey(EnchantifyClient.VIEWER);
            c.waitTicks(20);
            check(screenName(c).endsWith("EnchantmentPickerMenu"), "I over a five-enchantment book opens the pick list: " + screenName(c));
            var rows = c.computeOnClient(ViewerShots::pickerRows);
            check(rows.size() == 5, "one row per enchantment: " + rows.size());
            var s = c.computeOnClient(mc -> mc.getWindow().getGuiScale());
            var row = rows.get(1);
            move(c, new double[] { (row.x() + row.width() / 2.0) * s, (row.y() + row.height() / 2.0) * s });
            c.waitTicks(10);
            c.takeScreenshot("03-pick-list");
            c.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT); c.waitTicks(15);
            check(screenName(c).endsWith("EnchantmentInfoMenu"), "clicking a row opens that page");
            var picked = c.computeOnClient(mc -> ((EnchantmentInfoMenu) mc.gui.screen()).enchantment().getRegisteredName());
            note("second row opened " + picked);
            c.getInput().setCursorPos(3, 3); c.waitTicks(10);
            c.takeScreenshot("04-page-from-list");
            c.runOnClient(mc -> mc.gui.screen().onClose()); c.waitTicks(5);
            check(screenName(c).endsWith("EnchantmentPickerMenu"), "Back from that page returns to the list");
            c.runOnClient(mc -> mc.gui.screen().onClose()); c.waitTicks(5);

            // 3. No enchantments: the grid.
            openInventory(c);
            move(c, slotPos(c, 11));
            c.getInput().pressKey(EnchantifyClient.VIEWER);
            c.waitTicks(20);
            check(screenName(c).endsWith("EnchantmentCatalogMenu"), "I over a plain sword opens the grid");
            c.takeScreenshot("05-grid");
            c.runOnClient(mc -> mc.gui.screen().onClose()); c.waitTicks(5);

            // 4. A recipe viewer's side panel, if one is installed.
            String viewer = FabricLoader.getInstance().isModLoaded("emi") ? "emi"
                : FabricLoader.getInstance().isModLoaded("jei") ? "jei"
                : FabricLoader.getInstance().isModLoaded("roughlyenoughitems") ? "rei" : null;
            note("recipe viewer installed: " + viewer);
            if (viewer != null) {
                openInventory(c);
                c.waitTicks(200); // let the viewer build its list
                if (viewer.equals("jei")) {
                    var filtered = c.computeOnClient(mc -> {
                        try {
                            var f = net.nosam08.enchantmaxxing.info.viewers.JeiBridge.class.getDeclaredField("runtime"); f.setAccessible(true);
                            Object rt = f.get(null);
                            if (rt == null) return "no runtime";
                            Object filter = net.nosam08.enchantmaxxing.info.viewers.Reflect.call(rt, "getIngredientFilter");
                            net.nosam08.enchantmaxxing.info.viewers.Reflect.call(filter, "setFilterText", "enchanted book");
                            return "filter set";
                        } catch (Throwable t) { return "filter failed: " + t; }
                    });
                    note("jei " + filtered);
                    c.waitTicks(40);
                }
                c.takeScreenshot("10-" + viewer + "-panel");
                var size = c.computeOnClient(mc -> new double[] { mc.getWindow().getGuiScale(), mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight() });
                double[] found = null;
                String foundName = null;
                outer:
                for (double gy = 12; gy < size[2] - 12; gy += 9) {
                    for (double gx = size[1] * 0.62; gx < size[1] - 4; gx += 9) {
                        move(c, new double[] { gx * size[0], gy * size[0] });
                        var hit = c.computeOnClient(mc -> {
                            var st = RecipeViewers.hoveredStack(mc.gui.screen());
                            var en = st.get(DataComponents.STORED_ENCHANTMENTS);
                            return en != null && !en.isEmpty() ? st.getHoverName().getString() + " " + en.keySet() : null;
                        });
                        if (hit != null) { found = new double[] { gx * size[0], gy * size[0] }; foundName = hit; break outer; }
                    }
                }
                note(viewer + " hovered book: " + foundName);
                if (found != null) {
                    c.waitTicks(5);
                    c.takeScreenshot("11-" + viewer + "-hover-book");
                    c.getInput().pressKey(EnchantifyClient.VIEWER);
                    c.waitTicks(20);
                    check(screenName(c).endsWith("EnchantmentInfoMenu") || screenName(c).endsWith("EnchantmentPickerMenu"),
                        "I over a book in the " + viewer + " panel opens it: " + screenName(c));
                    c.getInput().setCursorPos(3, 3); c.waitTicks(10);
                    c.takeScreenshot("12-" + viewer + "-page");
                }
            }
        }
    }
}
