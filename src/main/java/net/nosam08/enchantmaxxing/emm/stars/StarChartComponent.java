package net.nosam08.enchantmaxxing.emm.stars;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import org.jetbrains.annotations.Nullable;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.nosam08.enchantmaxxing.EnchantifyClient;
import net.nosam08.enchantmaxxing.emm.EnchantmaxMenu;
import net.nosam08.enchantmaxxing.emm.component_data.EnchantmentTooltips;
import net.nosam08.enchantmaxxing.emm.slots.RivalNames;
import net.nosam08.enchantmaxxing.emm.slots.ShortNames;
import net.nosam08.enchantmaxxing.emm.stars.ChartLayout.Box;
import net.nosam08.enchantmaxxing.emm.stars.ChartLayout.Hit;
import net.nosam08.enchantmaxxing.emm.stars.ChartLayout.Ray;
import net.nosam08.enchantmaxxing.emm.stars.StarChart.Star;
import net.nosam08.enchantmaxxing.info.EnchantmentIcon;
import net.nosam08.enchantmaxxing.labs.LabsConfig;
import net.nosam08.enchantmaxxing.ui.Sizing;
import net.nosam08.enchantmaxxing.ui.UIComponent;

/**
 * The sky itself: the item in the middle, one ray per enchantment around it, and a constellation
 * joining the stars the player has lit. Handles choosing with clicks, drags and the mouse wheel.
 */
public class StarChartComponent extends UIComponent {

    static final int GOLD = 0xFFFFD75E;
    private static final int ON_ITEM = 0xFF7FE9FF;
    static final int IDLE = 0xFFB9ACE0;
    static final int DIM = 0xFF6D6688;
    /** Names among icons are the only thing to go by, so ruled out ones stay easier to read. */
    private static final int DIM_NAME = 0xFF857DA6;
    private static final int CURSE = 0xFFFA655D;
    static final int RIVAL = 0xFFFF6B6B;

    /** The enchanting table's own letters. */
    private static final Style RUNES = Style.EMPTY.withFont(new FontDescription.Resource(Identifier.withDefaultNamespace("alt")));
    private static final int RUNES_PER_STAR = 9;
    /** The most that fits beside the circle. */
    private static final int NOTE_WIDTH = 116;

    /** A letter on its way from a newly lit star to the item. */
    private static final class Rune {
        final Component letter;
        final double fromX, fromY, bend, delay;
        double age = 0;

        Rune(Component letter, double fromX, double fromY, double bend, double delay) {
            this.letter = letter;
            this.fromX = fromX;
            this.fromY = fromY;
            this.bend = bend;
            this.delay = delay;
        }
    }

    private final ItemStack item;
    private final StarChart chart;
    private final Map<String, Holder<Enchantment>> holders;
    private final Runnable onChange;
    private final List<Box> keepClear = new ArrayList<>();
    private final Font font = Minecraft.getInstance().font;
    private final Random random = new Random();

    private int page = 0;
    @Nullable private ChartLayout layout;
    private int layoutWidth = -1, layoutHeight = -1, layoutPage = -1;
    private List<Box> layoutKeepClear = List.of();

    private final ChartDrag drag;
    private final boolean icons = LabsConfig.icon_buttons;
    private final Map<Star, EnchantmentIcon> iconOf = new IdentityHashMap<>();
    /** Whether this page has names among its icons. */
    private boolean mixed;
    /** Shorter names for the stars whose own doesn't fit this page. */
    private final Map<Star, String> shortNames = new IdentityHashMap<>();
    /** Where each star is drawn along its ray, in levels; glides to the chosen level. */
    private final Map<Star, Double> shown = new IdentityHashMap<>();
    private final List<Rune> runes = new ArrayList<>();
    /** What the mouse was on in the last frame. */
    @Nullable private Ray pointed;
    private double seconds = 0;
    /** 0 when the menu opens or the page turns, 1 once the rays have grown out. */
    private double open = 0;
    /** 0 to 1 as the finished constellation lights up. */
    private double finished = 0;
    private boolean wasComplete;

    public StarChartComponent(ItemStack item, StarChart chart, Map<String, Holder<Enchantment>> holders, Runnable onChange) {
        super(Sizing.fill(), Sizing.fill());
        this.item = item;
        this.chart = chart;
        this.holders = holders;
        this.onChange = onChange;
        this.drag = new ChartDrag(this::choose);
        this.wasComplete = chart.complete();
    }

    // ---------------------------------------------------------------- pages and layout

    public int page() {
        return this.page;
    }

    public void turnPage(int by) {
        int pages = this.chart.pages().size();
        if (pages < 2) return;
        this.page = Math.floorMod(this.page + by, pages);
        this.open = 0;
        this.drag.stop();
        this.onChange.run();
    }

    /** Corner controls the names must not run into. */
    public void keepClear(List<Box> boxes) {
        this.keepClear.clear();
        this.keepClear.addAll(boxes);
    }

    /** The current page's layout. Public so a test can find where to click. */
    public ChartLayout chartLayout() {
        if (this.layout == null || this.layoutWidth != this.width || this.layoutHeight != this.height
                || this.layoutPage != this.page || !this.layoutKeepClear.equals(this.keepClear)) {
            this.layoutWidth = this.width;
            this.layoutHeight = this.height;
            this.layoutPage = this.page;
            this.layoutKeepClear = List.copyOf(this.keepClear);
            var stars = this.chart.pages().get(this.page);
            this.shortNames.clear();
            this.mixed = this.icons && EnchantifyClient.CONFIG.do_afterfuse && !stars.stars().stream().allMatch(this::hasIcon);
            if (!this.icons) this.layout = ChartLayout.of(stars, this.width, this.height, this::widestName, this.layoutKeepClear);
            else if (!this.mixed) this.layout = ChartLayout.ofIcons(stars, this.width, this.height, this.layoutKeepClear);
            else this.layout = this.mixedLayout(stars);
        }
        return this.layout;
    }

    /** Icons where there are any, and names for the rest, since they would all be the same book. */
    private ChartLayout mixedLayout(StarChart.Page stars) {
        ChartLayout at = MixedRing.of(stars, this.width, this.height, this::hasIcon, this::widestName, this.layoutKeepClear);
        var trimmed = ShortNames.trimmed(stars.stars().stream().map(star -> this.name(star, 0).getString()).toList());
        for (Ray ray : at.rays) {
            if (this.hasIcon(ray.star) || ray.label.width() >= this.widestName(ray.star)) continue;
            this.shortNames.put(ray.star, trimmed.get(this.name(ray.star, 0).getString()));
        }
        return at;
    }

    private EnchantmentIcon icon(Star star) {
        return this.iconOf.computeIfAbsent(star, s -> new EnchantmentIcon(this.holders.get(s.id)));
    }

    private boolean hasIcon(Star star) {
        return this.icon(star).found();
    }

    /** Room for a name at any level (III is wider than V), so choosing one never moves anything. */
    private int widestName(Star star) {
        int widest = this.font.width(this.name(star, star.max));
        if (star.maxOnly) return Math.max(widest, this.font.width(this.name(star, star.base)));
        for (int level = 1; level < Math.min(star.max, 10); level++) {
            widest = Math.max(widest, this.font.width(this.name(star, level)));
        }
        return widest;
    }

    private Component name(Star star, int level) {
        // The same wording as everywhere else in the mod, without its colors.
        return Component.literal(EnchantmaxMenu.enchantment_text(this.holders.get(star.id), level).getString());
    }

    /** The star under the mouse, or null. */
    @Nullable
    Star pointed() {
        return this.pointed == null ? null : this.pointed.star;
    }

    /** The enchantment under the mouse, or null. */
    @Nullable
    Holder<Enchantment> hovered_enchantment() {
        return this.pointed == null ? null : this.holders.get(this.pointed.star.id);
    }

    // ---------------------------------------------------------------- choosing

    private void choose(Ray ray, int level) {
        if (this.chart.choose(ray.star, level)) this.changed(ray);
    }

    private void changed(Ray ray) {
        var player = Minecraft.getInstance().player;
        boolean complete = this.chart.complete();
        if (ray.star.chosen()) {
            float pitch = 0.8f + 0.5f * ray.star.goal() / ray.star.max;
            if (player != null) player.playSound(SoundEvents.ENCHANTMENT_TABLE_USE, 0.8f, pitch);
            this.sendRunes(ray);
        }
        if (complete && !this.wasComplete && player != null) {
            player.playSound(SoundEvents.PLAYER_LEVELUP, 0.6f, 1.2f);
        }
        this.wasComplete = complete;
        this.onChange.run();
    }

    /** Called after something else, like a profile, changed the build. */
    public void refresh() {
        this.wasComplete = this.chart.complete();
        this.onChange.run();
    }

    private void sendRunes(Ray ray) {
        var at = this.chartLayout();
        double radius = at.radius(ray.star, ray.star.level());
        for (int i = 0; i < RUNES_PER_STAR; i++) {
            var letter = Component.literal(String.valueOf((char) ('a' + this.random.nextInt(26)))).withStyle(RUNES);
            this.runes.add(new Rune(letter, at.x(ray, radius), at.y(ray, radius), (this.random.nextDouble() - 0.5) * 34, i * 0.045));
        }
    }

    @Override
    public boolean onMouseDown(MouseButtonEvent click, boolean doubled) {
        if (super.onMouseDown(click, doubled)) return true;
        if (!this.isTop(click.x(), click.y())) return false;
        if (click.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            this.drag.press(this.chartLayout(), click.x(), click.y());
            return true;
        }
        Hit hit = this.chartLayout().hit(click.x(), click.y());
        if (hit == null || click.button() != InputConstants.MOUSE_BUTTON_RIGHT) return false;
        this.choose(hit.ray(), 0);
        return true;
    }

    @Override
    public boolean onMouseDrag(MouseButtonEvent click, double deltaX, double deltaY) {
        return this.drag.move(this.chartLayout(), click.x(), click.y());
    }

    @Override
    public boolean onMouseUp(MouseButtonEvent click) {
        return click.button() == InputConstants.MOUSE_BUTTON_LEFT && this.drag.release();
    }

    /** Over a star the wheel changes its level; over empty sky it turns the page. */
    @Override
    public boolean onMouseScroll(double mouseX, double mouseY, double amount) {
        if (amount == 0 || !this.isTop(mouseX, mouseY)) return false;
        Hit hit = this.chartLayout().hit(mouseX, mouseY);
        if (hit == null) this.turnPage(amount > 0 ? -1 : 1);
        else {
            Star star = hit.ray().star;
            int step = star.maxOnly ? star.max : 1;
            this.choose(hit.ray(), star.level() + (amount > 0 ? step : -step));
        }
        return true;
    }

    // ---------------------------------------------------------------- drawing

    private static double ease(double from, double to, double share) {
        double next = from + (to - from) * Math.min(1, share);
        return Math.abs(to - next) < 0.005 ? to : next;
    }

    @Override
    public void draw(GuiGraphicsExtractor context, int mouseX, int mouseY, float partialTicks, float delta) {
        double step = delta / 20.0;
        this.seconds += step;
        this.open = Math.min(1, this.open + step * 2.6);
        boolean complete = this.chart.complete();
        this.finished = ease(this.finished, complete ? 1 : 0, step * 5);

        ChartLayout at = this.chartLayout();
        double grow = 1 - Math.pow(1 - this.open, 3);
        Hit hit = null;
        if (this.drag.dragging()) {
            Ray held = this.drag.held();
            if (held != null) hit = new Hit(held, held.star.level());
        } else if (this.hovered && this.isTop(mouseX, mouseY)) hit = at.hit(mouseX, mouseY);
        this.pointed = hit == null ? null : hit.ray();

        SkyPainter.sky(context, this.width, this.height, at.cx, at.cy, this.seconds);
        this.drawRim(context, at, grow);
        for (Ray ray : at.rays) this.drawRay(context, at, ray, hit, grow, step);
        this.drawConstellation(context, at, grow);
        for (Ray ray : at.rays) this.drawStar(context, at, ray, hit, grow);
        this.drawItem(context, at);
        this.drawRunes(context, at, step);
        Note note = hit != null && this.mixed ? this.note(hit) : null;
        for (Ray ray : at.rays) {
            if (note != null && ray != hit.ray() && note.box.overlaps(ray.label)) continue;
            if (this.icons && (!this.mixed || this.hasIcon(ray.star))) this.drawIcon(context, ray, hit, grow);
            else this.drawName(context, at, ray, hit, grow);
        }
        if (note != null) this.drawNote(context, note);
        else this.drawCaption(context, at, hit, complete);
    }

    /** False while something else, such as the open profile list, is over the sky at the mouse. */
    private boolean isTop(double mouseX, double mouseY) {
        return this.parent == null || this.parent.childAt(mouseX, mouseY) == this;
    }

    private void drawRim(GuiGraphicsExtractor context, ChartLayout at, double grow) {
        double radius = at.rim * grow;
        int plain = SkyPainter.fade(0xFF8F7FD0, 0.28), lit = SkyPainter.fade(GOLD, 0.75);
        SkyPainter.arc(context, at.cx, at.cy, radius, 0, 2 * Math.PI, plain);
        if (this.finished > 0) {
            // The finished rim is drawn round from the top.
            SkyPainter.arc(context, at.cx, at.cy, radius, -Math.PI / 2, -Math.PI / 2 + 2 * Math.PI * this.finished, lit);
        }
        // An outer bracket ties each family of rivals together.
        List<Ray> rays = at.rays;
        for (int i = 0; i < rays.size(); i++) {
            int last = i;
            while (last + 1 < rays.size() && StarChart.sameFamily(rays.get(i).star, rays.get(last + 1).star)) last++;
            if (last > i) {
                SkyPainter.arc(context, at.cx, at.cy, radius + 6, rays.get(i).angle, rays.get(last).angle, SkyPainter.fade(IDLE, 0.7 * grow));
                for (int end : new int[] { i, last }) {
                    Ray ray = rays.get(end);
                    SkyPainter.line(context, at.x(ray, radius + 4), at.y(ray, radius + 4), at.x(ray, radius + 7), at.y(ray, radius + 7),
                        1, SkyPainter.fade(IDLE, 0.7 * grow));
                }
            }
            i = last;
        }
    }

    private static boolean isRival(@Nullable Hit hit, Star star) {
        return hit != null && hit.ray().star.rivals().contains(star);
    }

    private void drawRay(GuiGraphicsExtractor context, ChartLayout at, Ray ray, @Nullable Hit hit, double grow, double step) {
        Star star = ray.star;
        double level = ease(this.shown.getOrDefault(star, (double) star.base), star.level(), step * 14);
        this.shown.put(star, level);

        boolean hovered = hit != null && hit.ray() == ray;
        int line = hovered ? SkyPainter.fade(0xFFFFFFFF, 0.5) : SkyPainter.fade(IDLE, star.eclipsed() ? 0.08 : 0.2);
        double inner = ChartLayout.INNER * grow, outer = at.rim * grow;
        SkyPainter.line(context, at.x(ray, inner), at.y(ray, inner), at.x(ray, outer), at.y(ray, outer), 1, line);
        if (level > 0) {
            double end = at.radius(star, level) * grow;
            SkyPainter.line(context, at.x(ray, inner), at.y(ray, inner), at.x(ray, end), at.y(ray, end), 1,
                SkyPainter.fade(star.chosen() ? GOLD : ON_ITEM, 0.7));
        }

        // One mark per level, thinned out when a modded enchantment has very many.
        int every = star.maxOnly ? star.max : (int) Math.max(1, Math.ceil(3.0 * star.max / (at.rim - ChartLayout.INNER)));
        for (int i = star.max; i >= 1; i -= every) {
            double radius = at.radius(star, i) * grow;
            int color;
            if (i <= star.base) color = ON_ITEM;
            else if (i <= star.goal()) color = GOLD;
            else if (hovered && (hit.onName() || i <= hit.level())) color = 0xFFFFFFFF;
            else color = star.eclipsed() ? SkyPainter.fade(DIM, 0.55) : SkyPainter.fade(IDLE, 0.8);
            SkyPainter.dot(context, at.x(ray, radius), at.y(ray, radius), color);
        }
    }

    private void drawConstellation(GuiGraphicsExtractor context, ChartLayout at, double grow) {
        List<Ray> lit = new ArrayList<>();
        for (Ray ray : at.rays) if (ray.star.level() > 0) lit.add(ray);
        int links = lit.size() < 2 ? 0 : lit.size() == 2 ? 1 : lit.size();
        for (int i = 0; i < links; i++) {
            Ray a = lit.get(i), b = lit.get((i + 1) % lit.size());
            double ra = at.radius(a.star, this.shown.get(a.star)) * grow, rb = at.radius(b.star, this.shown.get(b.star)) * grow;
            double shimmer = 0.55 + 0.12 * Math.sin(this.seconds * 2 + i);
            SkyPainter.line(context, at.x(a, ra), at.y(a, ra), at.x(b, rb), at.y(b, rb), 1,
                SkyPainter.fade(0xFFFFE9A8, (shimmer + 0.35 * this.finished) * grow));
        }
    }

    private void drawStar(GuiGraphicsExtractor context, ChartLayout at, Ray ray, @Nullable Hit hit, double grow) {
        Star star = ray.star;
        double pulse = 0.8 + 0.2 * Math.sin(this.seconds * 2.4 + ray.angle * 3);
        if (star.level() > 0) {
            double radius = at.radius(star, this.shown.get(star)) * grow;
            boolean threatened = star.chosen() && isRival(hit, star);
            int color = threatened ? RIVAL : star.chosen() ? GOLD : ON_ITEM;
            SkyPainter.star(context, at.x(ray, radius), at.y(ray, radius), star.level() == star.max ? 6 : 5, color, pulse + 0.4 * this.finished);
        }
        if (hit != null && hit.ray() == ray) {
            int level = hit.onName() ? star.max : hit.level();
            if (level > star.base && level != star.goal()) {
                double radius = at.radius(star, level) * grow;
                SkyPainter.star(context, at.x(ray, radius), at.y(ray, radius), 4, SkyPainter.fade(0xFFFFFFFF, 0.75), 0.5);
            }
        }
    }

    private void drawItem(GuiGraphicsExtractor context, ChartLayout at) {
        double light = Math.min(1, this.chart.chosenCount() / 6.0) + this.finished * (0.4 + 0.15 * Math.sin(this.seconds * 3));
        SkyPainter.disc(context, at.cx, at.cy, 23, SkyPainter.fade(0xFF8A6CFF, 0.10 + 0.07 * light));
        SkyPainter.disc(context, at.cx, at.cy, 17, SkyPainter.fade(GOLD, 0.05 + 0.13 * light));
        var pose = context.pose();
        pose.pushMatrix();
        pose.translate(at.cx - 16, at.cy - 16 + (float) Math.sin(this.seconds * 1.4));
        pose.scale(2, 2);
        context.item(this.item, 0, 0);
        pose.popMatrix();
    }

    private void drawRunes(GuiGraphicsExtractor context, ChartLayout at, double step) {
        this.runes.removeIf(rune -> rune.age > rune.delay + 0.7);
        for (Rune rune : this.runes) {
            rune.age += step;
            double t = (rune.age - rune.delay) / 0.7;
            if (t <= 0 || t >= 1) continue;
            double along = t * t;
            double dx = at.cx - rune.fromX, dy = at.cy - rune.fromY, length = Math.max(1, Math.hypot(dx, dy));
            double bend = Math.sin(t * Math.PI) * rune.bend;
            int x = (int) Math.round(rune.fromX + dx * along - dy / length * bend) - 3;
            int y = (int) Math.round(rune.fromY + dy * along + dx / length * bend) - 4;
            context.text(this.font, rune.letter, x, y, SkyPainter.fade(0xFFE4D6FF, Math.sin(t * Math.PI)), false);
        }
    }

    private static int labelColor(Star star, @Nullable Hit hit, boolean hovered) {
        if (hovered) return 0xFFFFFFFF;
        if (isRival(hit, star)) return RIVAL;
        if (star.chosen()) return GOLD;
        if (star.level() > 0) return ON_ITEM;
        if (star.eclipsed()) return DIM;
        return star.curse ? CURSE : IDLE;
    }

    /** The enchantment's icon in place of its name, on a glow of the color the name would have. */
    private void drawIcon(GuiGraphicsExtractor context, Ray ray, @Nullable Hit hit, double grow) {
        Star star = ray.star;
        Box box = ray.label;
        int size = (int) Math.round(box.width() * grow);
        if (size <= 0) return;
        int x = box.x() + (box.width() - size) / 2, y = box.y() + (box.height() - size) / 2;
        int color = labelColor(star, hit, hit != null && hit.ray() == ray);
        if (color != IDLE && color != DIM) {
            SkyPainter.disc(context, box.x() + box.width() / 2, box.y() + box.height() / 2, size / 2 + 3, SkyPainter.fade(color, 0.3));
        }
        this.icon(star).draw(context, x, y, size);
        // An item model can't be drawn see-through, so night is drawn over the ruled out ones.
        if (color == DIM) context.fill(x, y, x + size, y + size, 0xA0140D29);
    }

    private void drawName(GuiGraphicsExtractor context, ChartLayout at, Ray ray, @Nullable Hit hit, double grow) {
        Star star = ray.star;
        boolean hovered = hit != null && hit.ray() == ray;
        int level = hovered ? (hit.onName() ? (star.chosen() ? star.goal() : star.max) : Math.max(hit.level(), star.base)) : star.level();

        int color = labelColor(star, hit, hovered);
        if (color == DIM && this.icons) color = DIM_NAME;
        Box box = ray.label;
        Component name = this.name(star, level);
        String shorter = this.shortNames.get(star);
        if (shorter != null) name = Component.literal(shorter + name.getString().substring(this.name(star, 0).getString().length()));
        if (this.font.width(name) > box.width()) name = this.cut(name, box.width());
        int x = ray.rightSide() ? box.x() : box.x() + box.width() - this.font.width(name);
        context.text(this.font, name, x, box.y() + 1, SkyPainter.fade(color, 0.05 + 0.95 * grow), true);
    }

    private Component cut(Component name, int width) {
        return Component.literal(this.font.plainSubstrByWidth(name.getString(), Math.max(0, width - this.font.width("…"))) + "…");
    }

    /** Top left: what is under the mouse, or the item. */
    private void drawCaption(GuiGraphicsExtractor context, ChartLayout at, @Nullable Hit hit, boolean complete) {
        List<Component> lines = new ArrayList<>();
        int title = 0xFFFFFFFF;
        if (hit != null) lines.addAll(this.about(hit));
        else {
            lines.add(this.item.getHoverName());
            if (complete) title = GOLD;
        }
        // Wrap it narrower until it is clear of the names around the circle.
        int room = Math.max(90, this.width / 2 - 70);
        List<FormattedCharSequence> rows = this.wrap(lines, room);
        while (room > 70 && at.coversName(new Box(6, 6, room, rows.size() * 10))) {
            room -= 4;
            rows = this.wrap(lines, room);
        }
        int titleRows = this.font.split(lines.getFirst(), room).size();
        for (int i = 0; i < rows.size(); i++) {
            context.text(this.font, rows.get(i), 6, 6 + i * 10, i < titleRows ? title : 0xFFA79FC4, true);
        }
    }

    /** What to say about the star under the mouse, its name first. */
    private List<Component> about(Hit hit) {
        List<Component> lines = new ArrayList<>();
        Star star = hit.ray().star;
        int level = hit.onName() ? star.max : Math.max(hit.level(), star.base);
        lines.add(this.name(star, level));
        Component description = EnchantmentTooltips.description(EnchantifyClient.CONFIG, this.holders.get(star.id));
        if (description != null) lines.add(description);
        Component maxLevel = EnchantmentTooltips.maxLevel(EnchantifyClient.CONFIG, this.holders.get(star.id));
        if (maxLevel != null) lines.add(maxLevel);
        if (star.base > 0) lines.add(Component.translatable("gui.enchantify.stars.on_item", star.base > 10 ? Component.literal(Integer.toString(star.base)) : Component.translatable("enchantment.level." + star.base)));
        if (!star.rivals().isEmpty()) {
            lines.add(Component.translatable("gui.enchantify.stars.rivals", RivalNames.of(star.rivals(), Star::chosen,
                rival -> StarChart.sameFamily(star, rival), rival -> this.name(rival, 0).getString())));
        }
        return lines;
    }

    private record Note(Box box, List<FormattedCharSequence> rows, int titleRows) {}

    /**
     * Names leave no free corner, so what is said about one goes on a panel, away from the star it
     * is about. The names under it are left out while it is there.
     */
    private Note note(Hit hit) {
        List<Component> lines = this.about(hit);
        List<FormattedCharSequence> rows = this.wrap(lines, NOTE_WIDTH);
        int width = 0;
        for (FormattedCharSequence row : rows) width = Math.max(width, this.font.width(row));
        Box box = new Box(3, 3, width + 6, rows.size() * 10 + 4);
        if (box.overlaps(hit.ray().label)) {
            int bottom = this.height - 3;
            for (Box control : this.layoutKeepClear) {
                if (control.x() < box.width() && control.y() > this.height / 2) bottom = Math.min(bottom, control.y() - 3);
            }
            box = new Box(3, bottom - box.height(), box.width(), box.height());
        }
        return new Note(box, rows, this.font.split(lines.getFirst(), NOTE_WIDTH).size());
    }

    private void drawNote(GuiGraphicsExtractor context, Note note) {
        Box box = note.box;
        context.fill(box.x(), box.y(), box.x() + box.width(), box.y() + box.height(), 0xF0120C24);
        for (int i = 0; i < note.rows.size(); i++) {
            context.text(this.font, note.rows.get(i), box.x() + 3, box.y() + 3 + i * 10, i < note.titleRows ? 0xFFFFFFFF : 0xFFA79FC4, true);
        }
    }

    private List<FormattedCharSequence> wrap(List<Component> lines, int room) {
        List<FormattedCharSequence> rows = new ArrayList<>();
        for (Component line : lines) rows.addAll(this.font.split(line, room));
        return rows;
    }
}
