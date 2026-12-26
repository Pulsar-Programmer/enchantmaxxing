package net.nosam08.enchantmaxxing.aom.graph;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.nosam08.enchantmaxxing.aom.ds.OrderString;
import net.nosam08.enchantmaxxing.aom.rules.AnvilRulesConfig;
import net.nosam08.enchantmaxxing.emm.EnchantmaxBuilder;

/**
 * Ties an {@link AnvilPlan} to the game: each leaf's enchantment value (the book multiplier times
 * the level, as {@code SimEnchantment.from_enchantment} prices it), and the item each node stands
 * for, so a step's inputs show the exact book or item, with everything combined into it so far.
 */
public final class PlanItems {

    private record Ench(Holder<Enchantment> holder, int level) {}

    private final OrderString order;
    public final AnvilPlan plan;
    private final Map<AnvilPlan.Node, ItemStack> stacks = new HashMap<>();

    private PlanItems(OrderString order) {
        this.order = order;
        this.plan = plan(order);
    }

    /** Works out the plan for an order. Call on the client thread (it reads the enchantment registry). */
    public static PlanItems of(OrderString order) {
        return new PlanItems(order);
    }

    /** The plan's real level total. */
    public static int total(OrderString order) {
        return plan(order).total();
    }

    /** Whether the anvil would refuse one of the order's steps. */
    public static boolean too_expensive(OrderString order) {
        return !plan(order).too_expensive_steps().isEmpty();
    }

    private static AnvilPlan plan(OrderString order) {
        return AnvilPlan.parse(order.ordering, start_pwp(order.object), PlanItems::value, AnvilRulesConfig.rules());
    }

    private static int start_pwp(ItemStack object) {
        Integer pwp = object != null ? object.get(DataComponents.REPAIR_COST) : null;
        return pwp != null ? pwp : 0;
    }

    /** The enchantment in an {@code id;level} token, if it is one the game knows. */
    private static Optional<Ench> enchantment(String token) {
        String[] parts = token.split(";");
        if (parts.length != 2) return Optional.empty();
        Identifier id = Identifier.tryParse(parts[0]);
        if (id == null) return Optional.empty();
        int level;
        try {
            level = Integer.parseInt(parts[1]);
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
        return EnchantmaxBuilder.all_enchantments().get(id).map(holder -> new Ench(holder, level));
    }

    /** What the anvil charges for a leaf when it's the sacrifice: the book multiplier times the level. */
    private static int value(String token) {
        return enchantment(token)
            .map(e -> Math.max(1, e.holder().value().getAnvilCost() / 2) * e.level())
            .orElse(0);
    }

    /** Every enchantment carried by a node's books, top to bottom. */
    private static void enchantments(AnvilPlan.Node node, List<Ench> out) {
        if (node.is_leaf()) {
            if (!node.holds_object) enchantment(node.token).ifPresent(out::add);
            return;
        }
        enchantments(node.target, out);
        enchantments(node.sacrifice, out);
    }

    /** The item a node stands for: an ingredient, or the book or item a step makes. */
    public ItemStack stack(AnvilPlan.Node node) {
        return this.stacks.computeIfAbsent(node, this::build_stack);
    }

    private ItemStack build_stack(AnvilPlan.Node node) {
        if (node.is_leaf()) {
            if (node.holds_object) return this.order.object;
            Identifier id = Identifier.tryParse(node.token);
            var item = id != null ? BuiltInRegistries.ITEM.getValue(id) : Items.AIR;
            if (item != Items.AIR) return new ItemStack(item, 1);
        }
        var added = new ArrayList<Ench>();
        enchantments(node, added);
        ItemStack stack = node.holds_object ? this.order.object.copy() : new ItemStack(Items.ENCHANTED_BOOK);
        for (Ench e : added) stack.enchant(e.holder(), e.level());
        return stack;
    }

    /** A short name for a node: the item's name, or the book's enchantments. */
    public Component name(AnvilPlan.Node node) {
        if (node.holds_object || node.is_leaf() && enchantment(node.token).isEmpty()) {
            return this.stack(node).getHoverName();
        }
        var added = new ArrayList<Ench>();
        enchantments(node, added);
        var text = Component.empty();
        for (int i = 0; i < added.size(); i++) {
            if (i > 0) text.append(Component.literal(" + "));
            text.append(Enchantment.getFullname(added.get(i).holder(), added.get(i).level()));
        }
        return GraphStyle.tr("book", text);
    }
}
