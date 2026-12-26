package net.nosam08.enchantmaxxing.aom;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Stack;

import net.nosam08.enchantmaxxing.ui.BaseUIScreen;
import net.nosam08.enchantmaxxing.ui.UIComponents;
import net.nosam08.enchantmaxxing.ui.LabelComponent;
import net.nosam08.enchantmaxxing.ui.UIContainers;
import net.nosam08.enchantmaxxing.ui.FlowLayout;
import net.nosam08.enchantmaxxing.ui.ScrollContainer;
import net.nosam08.enchantmaxxing.ui.Color;
import net.nosam08.enchantmaxxing.ui.UIComponent;
import net.nosam08.enchantmaxxing.ui.CursorStyle;
import net.nosam08.enchantmaxxing.ui.HorizontalAlignment;
import net.nosam08.enchantmaxxing.ui.Insets;
import net.nosam08.enchantmaxxing.ui.Sizing;
import net.nosam08.enchantmaxxing.ui.Surface;
import net.nosam08.enchantmaxxing.ui.VerticalAlignment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.MouseButtonEvent;
import net.nosam08.enchantmaxxing.EnchantifyClient;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.nosam08.enchantmaxxing.aom.actors.AnvilOrdering;
import net.nosam08.enchantmaxxing.aom.ds.OrderString;
import net.nosam08.enchantmaxxing.builds.BuildBook;
import net.nosam08.enchantmaxxing.checklist.ChecklistMenu;
import net.nosam08.enchantmaxxing.emm.component_data.BucketGroupScroller;
import net.nosam08.enchantmaxxing.labs.InlineChecklist;
import net.nosam08.enchantmaxxing.labs.LabsConfig;
import net.nosam08.enchantmaxxing.tooltips.ds.EnchantmaxProfile;
import net.nosam08.enchantmaxxing.tooltips.ds.ItemStackKey;

public class AnvilMenu extends BaseUIScreen<FlowLayout>  {

    ArrayList<BucketGroupScroller<UIComponent>> horizontal_scrollers = new ArrayList<>();

    /** Number of task rows still showing "Calculating…" — used to refresh once a background solve lands. */
    private int loading_count = 0;

    @Override
    protected FlowLayout createRoot() {
        return UIContainers.verticalFlow(Sizing.fill(), Sizing.fill());
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (EnchantifyClient.hasShiftDown()) {
            horizontal_scrollers.forEach(x -> {
                x.onMouseScroll(mouseX, mouseY, horizontalAmount);
            });
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    /** Handles updates for the Screen. */
    @Override
    public void tick() {
        super.tick();
        horizontal_scrollers.forEach(x->x.tick(width));

        // If a background solve finished, fewer tasks are still loading — rebuild so the freshly
        // computed order replaces its "Calculating…" row.
        if (loading_count > 0 && still_loading() < loading_count && minecraft != null) {
            minecraft.gui.setScreen(AnvilMenu.start());
        }
    }

    /** Count of active tasks whose order isn't cached yet (still being computed in the background). */
    private int still_loading() {
        int n = 0;
        for (var entry : BuildBook.all()) {
            if (AnvilOrdering.cached(entry.getKey(), entry.getValue()) == null) n++;
        }
        return n;
    }

    /** Starts the creation of the menu. */
    public static AnvilMenu start(){
        return new AnvilMenu();
    }

    @Override
    protected void build(FlowLayout rootComponent) {
        rootComponent
            .surface(Surface.VANILLA_TRANSLUCENT)
            .horizontalAlignment(HorizontalAlignment.CENTER)
            .verticalAlignment(VerticalAlignment.TOP);

        var active_tasks = tasks();

        var flow = UIContainers.verticalFlow(Sizing.content(), Sizing.content())
            .children(active_tasks)
            .verticalAlignment(VerticalAlignment.CENTER)
            .horizontalAlignment(HorizontalAlignment.CENTER)
            .margins(Insets.horizontal(3)
        );

        var scroller = UIContainers.verticalScroll(Sizing.content(), Sizing.fill(), 
            flow
        )
        .scrollbarThiccness(4)
        .scrollbar(ScrollContainer.Scrollbar.vanilla())
        .verticalAlignment(VerticalAlignment.CENTER)
        .horizontalAlignment(HorizontalAlignment.CENTER);
        
        var padder = UIContainers.verticalFlow(Sizing.fill(85), Sizing.fill(85))
            .child(scroller)
            .padding(Insets.of(5))
            .surface(Surface.DARK_PANEL)
            .verticalAlignment(VerticalAlignment.CENTER)
            .horizontalAlignment(HorizontalAlignment.CENTER) //OR LEFT
            .margins(Insets.vertical(5));

        rootComponent.child(
            padder
        );
    }

    /** Creates the tasks for the main display of the menu. Orders are computed off-thread; tasks
     * whose order isn't ready yet show a "Calculating…" row until the next tick refreshes them. */
    public ArrayList<UIComponent> tasks(){
        ArrayList<UIComponent> active_tasks = new ArrayList<>();
        loading_count = 0;
        BuildBook.all().forEach(entry -> {
            var k = entry.getKey();
            var v = entry.getValue();
            var ordering = AnvilOrdering.request(k, v);
            if (ordering != null) {
                active_tasks.add(task(k, v, ordering));
            } else {
                loading_count++;
                active_tasks.add(loading_task(k, v));
            }
        });
        return active_tasks;
    }

    /** A placeholder row shown while a task's order is still being computed in the background. */
    public UIComponent loading_task(ItemStackKey k, EnchantmaxProfile profile){
        var label = UIComponents.label(Component.translatable("gui.enchantify.calculating"))
            .color(Color.ofArgb(0xFFFFFF55)) // soft yellow
            .shadow(true);
        label.margins(Insets.horizontal(4));

        return UIContainers.horizontalFlow(Sizing.content(), Sizing.content())
            .child(item_stack(k.inner()))
            .child(label)
            .child(x_button(k, profile, minecraft))
            .verticalAlignment(VerticalAlignment.CENTER)
            .horizontalAlignment(HorizontalAlignment.CENTER)
            .margins(Insets.vertical(2));
    }

    public UIComponent task(ItemStackKey k, EnchantmaxProfile profile, OrderString order){

        var x_button = x_button(k, profile, minecraft);

        var graph_button = graph_button(order, profile, minecraft);

        // The real level total of this order under vanilla's rules, the same figure the graph shows.
        var cost = cost_label(net.nosam08.enchantmaxxing.aom.graph.PlanItems.total(order)).margins(Insets.horizontal(2));

        // The checklist (#106): its own screen, or boxes on the books with Labs "Inline".
        var order_row = AnvilMenu.order(order);
        var buttons = LabsConfig.inline
            ? Arrays.asList(graph_button, new InlineChecklist(order_row, order, profile), cost, x_button)
            : Arrays.asList(graph_button, ChecklistMenu.button(k.inner(), profile, order.ordering), order_row, cost, x_button);
        if (LabsConfig.anvil_rules && net.nosam08.enchantmaxxing.aom.graph.PlanItems.too_expensive(order)) {
            buttons = new ArrayList<>(buttons);
            buttons.add(buttons.size() - 1, UIComponents.label(Component.translatable("container.repair.expensive"))
                .color(Color.ofArgb(0xFFFF6060)).shadow(true).margins(Insets.horizontal(2)));
        }

        var task = UIContainers.horizontalFlow(Sizing.content(), Sizing.content())
        .children(buttons)
        // .padding(Insets.both(0, 2))
        .verticalAlignment(VerticalAlignment.CENTER)
        .horizontalAlignment(HorizontalAlignment.CENTER)
        .margins(Insets.vertical(2));

        var h_scroll = BucketGroupScroller.bucket_group_scroller(task);

        horizontal_scrollers.add(h_scroll); //threatens static

        return h_scroll
        .scrollbarThiccness(0)
        .verticalAlignment(VerticalAlignment.CENTER)
        .horizontalAlignment(HorizontalAlignment.CENTER);
    }

    ///Creates the button that can delete the task.
    public static UIComponent x_button(ItemStackKey k, EnchantmaxProfile profile, Minecraft minecraft){
        LabelComponent label = UIComponents.label(Component.literal("✕"));
        label.color(Color.ofArgb(0xFFFFFFFF)); // White
        label.shadow(true);
        label.cursorStyle(CursorStyle.HAND);
        label.tooltip(Component.translatable("gui.enchantify.task.cancel"));

        label.mouseEnter().subscribe(() -> {
            label.color(Color.ofArgb(0xFFFF0000)); // Red
        });
        
        label.mouseLeave().subscribe(() -> {
            label.color(Color.ofArgb(0xFFFFFFFF)); // White
        });
        
        label.mouseDown().subscribe((MouseButtonEvent click, boolean dbl) -> {
            var key = k;
            if (click.button() == InputConstants.MOUSE_BUTTON_LEFT) { // Left click
                BuildBook.remove_build(key, profile);
                AnvilOrdering.cancel(key, profile);
                net.nosam08.enchantmaxxing.profiles.ProfileStore.save();
                minecraft.gui.setScreen(null);
                minecraft.player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 1.0F, 1.0F);
                // TODO maybe also add a pop up to prevent quick task losses
                return true;
            }
            return false;
        });
        
        return label;
    }

    ///Creates the button that opens the task's combine-order graph.
    public static UIComponent graph_button(OrderString order, EnchantmaxProfile profile, Minecraft minecraft){
        LabelComponent label = UIComponents.label(Component.literal("●"));
        label.color(Color.ofArgb(0xFFFFFFFF)); // White
        label.shadow(true);
        label.cursorStyle(CursorStyle.HAND);
        label.margins(Insets.horizontal(2));
        label.tooltip(Component.translatable("gui.enchantify.task.view_graph"));

        label.mouseEnter().subscribe(() -> {
            label.color(Color.ofArgb(0xFF40FF40)); // Green
        });

        label.mouseLeave().subscribe(() -> {
            label.color(Color.ofArgb(0xFFFFFFFF)); // White
        });

        label.mouseDown().subscribe((MouseButtonEvent click, boolean dbl) -> {
            if (click.button() == InputConstants.MOUSE_BUTTON_LEFT) { // Left click
                minecraft.gui.setScreen(new net.nosam08.enchantmaxxing.aom.graph.TaskGraphMenu(order, profile));
                minecraft.player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 1.0F, 1.0F);
                return true;
            }
            return false;
        });

        return label;
    }

    ///Creates the label of the cost.
    public static UIComponent cost_label(Integer cost){
        var player = Minecraft.getInstance().player;
        int playerLevel = player != null ? player.experienceLevel : 0;

        // Determine color based on whether player can afford it.
        // Note the leading 0xFF alpha byte — without it the color is fully transparent
        // and the cost number renders invisibly.
        int color = (playerLevel >= cost ? 0xFF80FF20 : 0xFFFF6060);

        LabelComponent label = UIComponents.label(Component.literal(cost.toString()));
        label.color(Color.ofArgb(color)); // green if affordable, red if not
        label.shadow(true);
        label.tooltip(Component.translatable("gui.enchantify.task.total_cost"));

        return label;
    }
    
    /** Builds the components based on the given order. */
    public static UIComponent order(OrderString order_string){
        var order = order_string.ordering;
        var obj = order_string.object;

        // int pending_pairs = 0;
        Stack<UIComponent> last_left = new Stack<UIComponent>();
        StringBuilder reading_buffer = new StringBuilder();

        for (int i = 0; i < order.length(); i++) {
            char c = order.charAt(i);
            // order = order.substring(1); //idea here was to skip the reading buffer but it is chill
            
            if (c == '(') {
                // pending_pairs+=1;
            } else if (c == ')') {
                // pending_pairs-=1;
                var left = last_left.pop();
                UIComponent right;
                if(!reading_buffer.isEmpty()){
                    right = item_if(reading_buffer.toString(), obj);
                    reading_buffer = new StringBuilder();
                } else {
                    right = left;
                    left = last_left.pop();
                }
                var pair = item_pair(left, right);
                last_left.add(pair);
            } else if (c == ',') {
                if(!reading_buffer.isEmpty()){
                    last_left.add(item_if(reading_buffer.toString(), obj));
                    reading_buffer = new StringBuilder();
                }
            } else {
                reading_buffer.append(c);
            }
        }

        if(last_left.isEmpty()){
            return item_if(reading_buffer.toString(), obj);
        }
        return last_left.pop();
    }


    


    /** Creates a pair of items. */
    public static UIComponent item_pair(UIComponent left, UIComponent right){
        return new MergePair(left, right);
    }

    /** Exactly item but handles if OBJ is given. To be used with the order component creator. */
    public static UIComponent item_if(String name, ItemStack obj){
        return name.equals("OBJ") ? item_stack(obj) : item(name);
    }

    /** Creates an item component from the name of the item. */
    public static UIComponent item(String name){
        Identifier item_id = Identifier.tryParse(name);
        ItemStack item_stack = item_id != null ?
            new ItemStack(BuiltInRegistries.ITEM.getValue(item_id), 1) :
            AnvilOrdering.deserialize_enchantment(name);

        var item = UIComponents.item(item_stack).showOverlay(true).setTooltipFromStack(true)
        .margins(Insets.both(1, 0));
        return item;
    }

    /** Creates an item component from the ItemStack. */
    public static UIComponent item_stack(ItemStack obj){
        var item = UIComponents.item(obj).showOverlay(true).setTooltipFromStack(true)
        .margins(Insets.both(1, 0));
        return item;
    }










    
}
