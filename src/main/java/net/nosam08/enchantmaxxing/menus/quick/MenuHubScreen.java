package net.nosam08.enchantmaxxing.menus.quick;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.nosam08.enchantmaxxing.menus.api.MenuActionContext;
import net.nosam08.enchantmaxxing.menus.api.MenuSlot;
import net.nosam08.enchantmaxxing.menus.skin.MenuSkins;
import net.nosam08.enchantmaxxing.ui.BaseUIScreen;
import net.nosam08.enchantmaxxing.ui.Color;
import net.nosam08.enchantmaxxing.ui.FlowLayout;
import net.nosam08.enchantmaxxing.ui.HorizontalAlignment;
import net.nosam08.enchantmaxxing.ui.Insets;
import net.nosam08.enchantmaxxing.ui.LabelComponent;
import net.nosam08.enchantmaxxing.ui.Sizing;
import net.nosam08.enchantmaxxing.ui.Surface;
import net.nosam08.enchantmaxxing.ui.UIComponents;
import net.nosam08.enchantmaxxing.ui.UIContainers;
import net.nosam08.enchantmaxxing.ui.VerticalAlignment;

/**
 * The menu hub (U by default): every quick menu in one place, buttons mods put in the hub, and
 * the skin picker, which restyles all of FTT's menus as you click through it.
 */
public class MenuHubScreen extends BaseUIScreen<FlowLayout> {

    private final ItemStack item;

    public MenuHubScreen(ItemStack item) {
        super(Component.translatable("ftt.menus.hub"));
        this.item = item == null ? ItemStack.EMPTY : item;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected FlowLayout createRoot() {
        return UIContainers.verticalFlow(Sizing.fill(), Sizing.fill());
    }

    @Override
    protected void build(FlowLayout root) {
        QuickMenus.writeStarterIfMissing();
        QuickMenus.reload();
        MenuSkins.refresh();

        MenuActionContext context = new MenuActionContext(this.minecraft, this.item, this);

        List<MenuButtonComponent> entries = new ArrayList<>();
        for (QuickMenuDef menu : QuickMenus.all()) {
            MenuButtonComponent button = new MenuButtonComponent(QuickMenuScreen.text(menu.title()),
                ctx -> ctx.open(new QuickMenuScreen(menu, ctx.item(), this)), context)
                .iconId(menu.icon());
            button.describe(Component.literal(menu.id()).withStyle(ChatFormatting.DARK_GRAY), null);
            entries.add(button);
        }
        entries.addAll(MenuSlots.buttons(MenuSlot.HUB, context));

        FlowLayout panel = UIContainers.verticalFlow(Sizing.content(), Sizing.content());
        panel.child(UIComponents.label(this.title).shadow(true).margins(Insets.bottom(6)));
        panel.child(MenuGrid.of(entries, 2));

        int problems = QuickMenus.problems().size() + MenuSkins.problems().size();
        if (problems > 0) {
            List<Component> lines = new ArrayList<>();
            QuickMenus.problems().forEach(p -> lines.add(Component.literal(p)));
            MenuSkins.problems().forEach(p -> lines.add(Component.literal(p)));
            panel.child(UIComponents.label(Component.translatable("ftt.menus.problems", problems))
                .color(Color.ofRgb(0xFF6060))
                .tooltip(lines)
                .margins(Insets.top(4)));
        }

        panel.child(this.skinPicker(context).margins(Insets.top(8)));

        LabelComponent where = UIComponents.label(Component.translatable("ftt.menus.make_your_own", QuickMenus.DIR.toString()))
            .color(Color.ofRgb(0xA0A0A0));
        where.tooltip(Component.translatable("ftt.menus.make_your_own.tooltip"));
        panel.child(where.margins(Insets.top(6)));

        List<MenuButtonComponent> footer = List.of(
            new MenuButtonComponent(Component.translatable("ftt.menus.reload"),
                ctx -> ctx.open(new MenuHubScreen(ctx.item())), context),
            new MenuButtonComponent(Component.translatable("ftt.menus.close"), MenuActionContext::close, context));
        panel.child(MenuGrid.row(footer).margins(Insets.top(6)));

        panel.padding(Insets.of(8));
        panel.surface(Surface.DARK_PANEL);
        panel.horizontalAlignment(HorizontalAlignment.CENTER);

        root.child(panel);
        root.surface(Surface.VANILLA_TRANSLUCENT);
        root.horizontalAlignment(HorizontalAlignment.CENTER);
        root.verticalAlignment(VerticalAlignment.CENTER);
    }

    /** ◄ Skin: Name ► — clicking the arrows restyles the hub right away, as a live preview. */
    private FlowLayout skinPicker(MenuActionContext context) {
        LabelComponent name = UIComponents.label(skinLabel());
        MenuButtonComponent previous = new MenuButtonComponent(Component.literal("◄"), ctx -> {
            MenuSkins.cycle(-1);
            name.text(skinLabel());
        }, context);
        MenuButtonComponent next = new MenuButtonComponent(Component.literal("►"), ctx -> {
            MenuSkins.cycle(1);
            name.text(skinLabel());
        }, context);
        previous.horizontalSizing(Sizing.fixed(20));
        next.horizontalSizing(Sizing.fixed(20));
        name.margins(Insets.horizontal(6));

        FlowLayout row = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
        row.child(previous);
        row.child(name);
        row.child(next);
        row.verticalAlignment(VerticalAlignment.CENTER);
        return row;
    }

    private static Component skinLabel() {
        return Component.translatable("ftt.menus.skin", MenuSkins.current().name());
    }
}
