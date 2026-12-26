package net.nosam08.enchantmaxxing.emm.stars;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

import org.jetbrains.annotations.Nullable;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.Minecraft;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.nosam08.enchantmaxxing.emm.EnchantmaxMenu;
import net.nosam08.enchantmaxxing.profiles.DefaultProfiles;
import net.nosam08.enchantmaxxing.profiles.Profiles;
import net.nosam08.enchantmaxxing.ui.Color;
import net.nosam08.enchantmaxxing.ui.CursorStyle;
import net.nosam08.enchantmaxxing.ui.FlowLayout;
import net.nosam08.enchantmaxxing.ui.HorizontalAlignment;
import net.nosam08.enchantmaxxing.ui.Insets;
import net.nosam08.enchantmaxxing.ui.LabelComponent;
import net.nosam08.enchantmaxxing.ui.Sizing;
import net.nosam08.enchantmaxxing.ui.TextBoxComponent;
import net.nosam08.enchantmaxxing.ui.UIComponent;
import net.nosam08.enchantmaxxing.ui.UIComponents;
import net.nosam08.enchantmaxxing.ui.UIContainers;
import net.nosam08.enchantmaxxing.ui.VerticalAlignment;

/**
 * The [ + ✔ | name ] profile control for the star chart. It follows the same rules as the list
 * menu's: white None and Default are read-only, green ones are the player's own.
 */
final class ProfileBar extends FlowLayout {

    private static final int WHITE = 0xFFFFFFFF;
    private static final int GREEN = 0xFF40FF40;

    private final ItemStack item;
    private final Supplier<List<Profiles.Entry>> current;
    private final Consumer<List<Profiles.Entry>> load;
    /** Puts the cursor in the name box. */
    private final Consumer<TextBoxComponent> focus;

    private final LabelComponent name;
    final FlowLayout bar;
    /** The profile list or the name box, whichever is open above the bar. */
    @Nullable private UIComponent popup;
    @Nullable private TextBoxComponent nameBox;

    /** The active green profile, or null for None and Default. */
    @Nullable private String active = null;
    private boolean defaultActive = false;

    ProfileBar(ItemStack item, Supplier<List<Profiles.Entry>> current, Consumer<List<Profiles.Entry>> load, Consumer<TextBoxComponent> focus) {
        super(Sizing.content(), Sizing.content(), Algorithm.VERTICAL);
        this.item = item;
        this.current = current;
        this.load = load;
        this.focus = focus;
        this.horizontalAlignment(HorizontalAlignment.RIGHT);

        this.name = UIComponents.label(Component.empty());
        this.name.shadow(true);
        this.name.margins(Insets.horizontal(6));
        this.name.tooltip(Component.translatable("gui.enchantify.profile.select"));
        this.name.cursorStyle(CursorStyle.HAND);

        this.bar = row();
        this.bar.child(icon("+", GREEN, "gui.enchantify.profile.add", this::startNaming));
        this.bar.child(icon("✔", 0xFF55AAFF, "gui.enchantify.profile.save", this::overwrite));
        this.bar.child(EnchantmaxMenu.button_box(12));
        this.bar.child(this.name);
        this.bar.padding(Insets.of(4));
        this.bar.surface(StarChartMenu.GLASS);
        onLeftClick(this.bar, this::toggleList);
        this.child(this.bar);
        this.showName();
    }

    // ---------------------------------------------------------------- pieces

    private static FlowLayout row() {
        FlowLayout row = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
        row.verticalAlignment(VerticalAlignment.CENTER);
        return row;
    }

    private static void onLeftClick(UIComponent component, Runnable action) {
        component.mouseDown().subscribe((MouseButtonEvent click, boolean doubled) -> {
            if (click.button() != InputConstants.MOUSE_BUTTON_LEFT) return false;
            action.run();
            return true;
        });
    }

    private static LabelComponent icon(String symbol, int color, String tooltip, Runnable action) {
        LabelComponent icon = UIComponents.label(Component.literal(symbol)).color(Color.ofArgb(color));
        icon.shadow(true);
        icon.cursorStyle(CursorStyle.HAND);
        icon.margins(Insets.horizontal(3));
        icon.tooltip(Component.translatable(tooltip));
        icon.mouseEnter().subscribe(() -> icon.color(Color.WHITE));
        icon.mouseLeave().subscribe(() -> icon.color(Color.ofArgb(color)));
        onLeftClick(icon, action);
        return icon;
    }

    private static void click() {
        var player = Minecraft.getInstance().player;
        if (player != null) player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 1.0F, 1.0F);
    }

    private void showName() {
        Component text = this.active != null ? Component.literal(this.active)
            : Component.translatable(this.defaultActive ? "gui.enchantify.profile.default" : "gui.enchantify.profile.none");
        this.name.text(text).color(Color.ofArgb(this.active != null ? GREEN : WHITE));
    }

    // ---------------------------------------------------------------- popups

    private void open(UIComponent popup) {
        this.close();
        this.popup = popup;
        this.name.tooltip((Component) null); // It would cover the popup.
        popup.margins(Insets.bottom(2));
        this.child(0, popup);
    }

    private void close() {
        if (this.popup != null) this.removeChild(this.popup);
        this.popup = null;
        this.nameBox = null;
        this.name.tooltip(Component.translatable("gui.enchantify.profile.select"));
    }

    private void toggleList() {
        boolean listOpen = this.popup != null && this.nameBox == null;
        this.close();
        if (!listOpen) this.open(this.list());
        click();
    }

    private UIComponent list() {
        FlowLayout list = UIContainers.verticalFlow(Sizing.content(), Sizing.content());
        list.padding(Insets.of(4));
        list.surface(StarChartMenu.GLASS);
        list.child(this.entry(Component.translatable("gui.enchantify.profile.none"), WHITE,
            !this.defaultActive && this.active == null, null, () -> this.use(null, false, null)));
        List<Profiles.Entry> builtIn = DefaultProfiles.for_item(this.item);
        if (builtIn != null) {
            list.child(this.entry(Component.translatable("gui.enchantify.profile.default"), WHITE,
                this.defaultActive, null, () -> this.use(null, true, builtIn)));
        }
        for (String profile : Profiles.list()) {
            list.child(this.entry(Component.literal(profile), GREEN, profile.equals(this.active),
                () -> this.delete(profile), () -> this.use(profile, false, Profiles.load(profile))));
        }
        return list;
    }

    private UIComponent entry(Component text, int color, boolean selected, @Nullable Runnable delete, Runnable use) {
        FlowLayout row = row();
        row.margins(Insets.vertical(1));
        if (delete != null) row.child(icon("✕", 0xFFFF5555, "gui.enchantify.profile.delete", delete));
        LabelComponent label = UIComponents.label(selected ? text.copy().append(" ◄") : text).color(Color.ofArgb(color));
        label.shadow(true);
        label.cursorStyle(CursorStyle.HAND);
        label.margins(Insets.horizontal(3));
        onLeftClick(label, use);
        row.child(label);
        return row;
    }

    private void startNaming() {
        if (this.nameBox != null) return;
        TextBoxComponent box = UIComponents.textBox(Sizing.fixed(90));
        box.setMaxLength(32);
        FlowLayout row = row();
        row.child(box);
        row.child(icon("✔", GREEN, "gui.enchantify.profile.create", () -> this.create(box.getValue())));
        row.padding(Insets.of(4));
        row.surface(StarChartMenu.GLASS);
        this.open(row);
        this.nameBox = box;
        this.focus.accept(box);
    }

    // ---------------------------------------------------------------- actions

    /** Switches profile. None ({@code entries == null}) keeps whatever is lit. */
    private void use(@Nullable String profile, boolean builtIn, @Nullable List<Profiles.Entry> entries) {
        this.close();
        this.active = profile;
        this.defaultActive = builtIn;
        if (entries != null) this.load.accept(entries);
        this.showName();
        click();
    }

    private void create(String typed) {
        String cleaned = Profiles.sanitize(typed);
        if (cleaned.isEmpty()) return;
        Profiles.save(cleaned, this.current.get());
        this.use(cleaned, false, null);
    }

    private void overwrite() {
        if (this.active == null) return; // None and Default are read-only.
        Profiles.save(this.active, this.current.get());
        click();
    }

    private void delete(String profile) {
        Profiles.delete(profile);
        if (profile.equals(this.active)) this.active = null;
        this.showName();
        this.open(this.list());
        click();
    }
}
