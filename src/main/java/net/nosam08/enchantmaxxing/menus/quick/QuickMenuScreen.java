package net.nosam08.enchantmaxxing.menus.quick;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.nosam08.enchantmaxxing.menus.api.MenuActionContext;
import net.nosam08.enchantmaxxing.menus.skin.MenuSkin;
import net.nosam08.enchantmaxxing.menus.skin.MenuSkins;
import net.nosam08.enchantmaxxing.ui.BaseUIScreen;
import net.nosam08.enchantmaxxing.ui.FlowLayout;
import net.nosam08.enchantmaxxing.ui.HorizontalAlignment;
import net.nosam08.enchantmaxxing.ui.Insets;
import net.nosam08.enchantmaxxing.ui.Sizing;
import net.nosam08.enchantmaxxing.ui.Surface;
import net.nosam08.enchantmaxxing.ui.UIComponents;
import net.nosam08.enchantmaxxing.ui.UIContainers;
import net.nosam08.enchantmaxxing.ui.VerticalAlignment;

/** Shows one quick menu: its title, its grid of buttons, and Back/Close. Drawn in the menu's own skin if it names one. */
public class QuickMenuScreen extends BaseUIScreen<FlowLayout> {

    private final QuickMenuDef menu;
    private final ItemStack item;
    @Nullable private final Screen back;

    /**
     * @param menu the menu to show
     * @param item the item its buttons act on (hovered or held when it opened), or empty
     * @param back the screen Back returns to, or null for just Close
     */
    public QuickMenuScreen(QuickMenuDef menu, ItemStack item, @Nullable Screen back) {
        super(text(menu.title()));
        this.menu = menu;
        this.item = item == null ? ItemStack.EMPTY : item;
        this.back = back;
    }

    /** Turns menu-file text into a game component. */
    public static Component text(QuickMenuDef.Text text) {
        return text.translate() ? Component.translatable(text.value()) : Component.literal(text.value());
    }

    @Override
    protected void init() {
        // Set before the first frame so the menu never flashes in the player's skin first.
        MenuSkin own = this.menu.skin() == null ? null : MenuSkins.get(this.menu.skin());
        MenuSkins.override(own);
        super.init();
    }

    @Override
    public void removed() {
        MenuSkins.override(null);
        super.removed();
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
        MenuActionContext context = new MenuActionContext(this.minecraft, this.item, this);

        List<MenuButtonComponent> buttons = new ArrayList<>();
        for (QuickMenuDef.ButtonDef def : this.menu.buttons()) {
            QuickActions.Resolved resolved = QuickActions.resolve(def, this.menu.source());
            MenuButtonComponent button = new MenuButtonComponent(text(def.label()),
                resolved.action() != null ? resolved.action() : ctx -> {}, context)
                .iconId(def.icon())
                .iconOnly(def.iconOnly())
                .textColor(def.color());
            button.describe(def.tooltip() == null ? null : text(def.tooltip()), resolved.problem());
            buttons.add(button);
        }

        FlowLayout panel = UIContainers.verticalFlow(Sizing.content(), Sizing.content());
        panel.child(UIComponents.label(this.title).shadow(true).margins(Insets.bottom(6)));
        panel.child(MenuGrid.of(buttons, this.menu.columns()));

        List<MenuButtonComponent> footer = new ArrayList<>();
        if (this.back != null) {
            footer.add(new MenuButtonComponent(Component.translatable("ftt.menus.back"), ctx -> ctx.open(this.back), context));
        }
        footer.add(new MenuButtonComponent(Component.translatable("ftt.menus.close"), MenuActionContext::close, context));
        panel.child(MenuGrid.row(footer).margins(Insets.top(6)));

        panel.padding(Insets.of(8));
        panel.surface(Surface.DARK_PANEL);
        panel.horizontalAlignment(HorizontalAlignment.CENTER);

        root.child(panel);
        root.surface(Surface.VANILLA_TRANSLUCENT);
        root.horizontalAlignment(HorizontalAlignment.CENTER);
        root.verticalAlignment(VerticalAlignment.CENTER);
    }
}
