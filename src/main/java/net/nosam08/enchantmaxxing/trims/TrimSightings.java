package net.nosam08.enchantmaxxing.trims;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.nosam08.enchantmaxxing.trims.TrimPlan.Step;

/** Spots gear, templates and materials in your inventory and in the containers you open. */
final class TrimSightings {

    private TrimSightings() {}

    /** How many of each thing a task can need you have on you. */
    static Map<Step, Map<String, Integer>> carried(TrimPlan plan) {
        return count(plan, inventory());
    }

    /** Remembers what is in the open container and which tasks you finished. */
    static void look(Minecraft client, TrimPlan plan) {
        // The creative tabs list every template there is.
        if (client.gui.screen() instanceof CreativeModeInventoryScreen) return;
        boolean news = false;
        for (var task : plan.tasks()) {
            if (!task.isDone() && inventory().anyMatch(stack -> TrimCatalog.isTrimmed(stack, task))) news |= plan.finish(task);
        }
        var menu = client.player.containerMenu;
        for (var stack : menu.getItems()) {
            var pattern = TrimCatalog.templatePattern(stack);
            if (pattern != null) news |= plan.markSeen(pattern);
        }
        if (menu != client.player.inventoryMenu) {
            var stored = count(plan, menu.slots.stream().filter(TrimSightings::stores).map(Slot::getItem));
            for (var step : stored.entrySet()) {
                for (var found : step.getValue().entrySet()) news |= plan.saw(step.getKey(), found.getKey(), found.getValue());
            }
        }
        if (news) TrimStore.save();
    }

    /** Your own slots are read live, and a result isn't there until you take it. */
    private static boolean stores(Slot slot) {
        return !(slot.container instanceof Inventory) && !(slot.container instanceof ResultContainer);
    }

    /** Your inventory, armor included, and what is on the cursor. */
    private static Stream<ItemStack> inventory() {
        var player = Minecraft.getInstance().player;
        var inventory = player.getInventory();
        return Stream.concat(IntStream.range(0, inventory.getContainerSize()).mapToObj(inventory::getItem),
            Stream.of(player.containerMenu.getCarried()));
    }

    private static Map<Step, Map<String, Integer>> count(TrimPlan plan, Stream<ItemStack> stacks) {
        var counts = new EnumMap<Step, Map<String, Integer>>(Step.class);
        stacks.filter(stack -> !stack.isEmpty() && !finished(plan, stack)).forEach(stack -> {
            for (var step : Step.values()) {
                var id = id(stack, step);
                if (id != null) counts.computeIfAbsent(step, s -> new HashMap<>()).merge(id, stack.getCount(), Integer::sum);
            }
        });
        return counts;
    }

    /** A finished piece isn't gear for the next task. */
    private static boolean finished(TrimPlan plan, ItemStack stack) {
        return stack.has(DataComponents.TRIM)
            && plan.tasks().stream().anyMatch(task -> task.isDone() && TrimCatalog.isTrimmed(stack, task));
    }

    @Nullable
    private static String id(ItemStack stack, Step step) {
        return switch (step) {
            case GEAR -> TrimCatalog.gearId(stack);
            case TEMPLATE -> TrimCatalog.templatePattern(stack);
            case MATERIAL -> {
                var material = stack.get(DataComponents.PROVIDES_TRIM_MATERIAL);
                yield material == null ? null : material.getRegisteredName();
            }
        };
    }
}
