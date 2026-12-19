package net.nosam08.enchantmaxxing.workspace;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.nosam08.enchantmaxxing.emm.EnchantmaxBuilder;
import net.nosam08.enchantmaxxing.sources.SourceKind;
import net.nosam08.enchantmaxxing.tooltips.Enchantips;
import net.nosam08.enchantmaxxing.tooltips.ds.EnchantmaxProfile;
import net.nosam08.enchantmaxxing.tooltips.ds.ItemStackKey;
import net.nosam08.enchantmaxxing.workspace.plan.Coverage;
import net.nosam08.enchantmaxxing.workspace.plan.PlanNode;

/**
 * Turns a task and the workspace's items into the planner's plain numbers and back: which
 * enchantments are still needed, what each owned piece holds and weighs, and which item stands
 * for each piece of the plan. All of it runs on the client thread and is quick, since a build has
 * at most a dozen or so pieces.
 */
public final class WorkspacePlanner {

    private WorkspacePlanner() {}

    /**
     * Everything the workspace screen shows for one starting item.
     *
     * @param task        the task being planned
     * @param base        the item the plan builds on: the task's item or a workspace item
     * @param baseSlot    the workspace slot of {@code base}, or -1 for the task's own item
     * @param result      the chosen pieces, what's missing and the plan
     * @param pieceStacks for each planned piece, the item to draw
     * @param pieceSlots  for each planned piece, its workspace slot, or -1 for a book still to get
     * @param missing     the enchantments still to get, in the same order as {@code result.missing()}
     * @param notes       short warnings, such as a workspace item that clashes with the build
     */
    public record Analysis(ItemStackKey task, ItemStack base, int baseSlot, Coverage.Result result,
                           List<ItemStack> pieceStacks, List<Integer> pieceSlots,
                           List<EnchantmentInstance> missing, List<String> notes) {

        /** The item a plan node stands for: a starting piece, the base, or what an anvil step makes. */
        public ItemStack stackFor(PlanNode node) {
            return WorkspacePlanner.stackFor(node, this);
        }

        /** The workspace slot behind a leaf, or -1. */
        public int slotFor(PlanNode leaf) {
            if (!leaf.isLeaf()) return -1;
            if (leaf.piece == PlanNode.OBJECT) return this.baseSlot;
            return this.pieceSlots.get(leaf.piece);
        }
    }

    /** One way to start the build, for the "Starts" comparison. */
    public record Start(int baseSlot, ItemStack stack, SourceKind origin, Analysis analysis) {}

    /** The task's profile, from the active tasks, or null if the task is gone. */
    @Nullable
    public static EnchantmaxProfile profile(ItemStackKey task) {
        return task == null ? null : Enchantips.ACTIVE_TASKS.get(task);
    }

    /** The task the workspace should show: its focus if that still exists, else the first active task. */
    @Nullable
    public static ItemStackKey current_task() {
        if (Workspace.focus != null && Enchantips.ACTIVE_TASKS.containsKey(Workspace.focus)) return Workspace.focus;
        var it = Enchantips.ACTIVE_TASKS.keySet().iterator();
        return it.hasNext() ? it.next() : null;
    }

    /** Analysis for the workspace's chosen starting item. */
    @Nullable
    public static Analysis analyze(ItemStackKey task) {
        EnchantmaxProfile profile = profile(task);
        if (profile == null) return null;
        int slot = Workspace.baseSlot;
        if (slot >= 0 && !can_be_base(task, Workspace.at(slot))) slot = -1;
        return analyze(task, profile, slot);
    }

    /** Whether a workspace entry is the same kind of item as the task, so the build can start on it. */
    public static boolean can_be_base(ItemStackKey task, @Nullable Workspace.Entry entry) {
        return entry != null && task != null && entry.stack.getItem() == task.inner().getItem();
    }

    /** Every way to start: on the task's own item, or on any workspace item of the same kind. */
    public static List<Start> starts(ItemStackKey task) {
        List<Start> out = new ArrayList<>();
        EnchantmaxProfile profile = profile(task);
        if (profile == null) return out;
        out.add(new Start(-1, task.inner(), SourceKind.UNKNOWN, analyze(task, profile, -1)));
        for (int slot : Workspace.filled()) {
            Workspace.Entry e = Workspace.at(slot);
            if (!can_be_base(task, e)) continue;
            out.add(new Start(slot, e.stack, e.origin, analyze(task, profile, slot)));
        }
        return out;
    }

    /** Plans the task starting from {@code baseSlot} (or the task's own item when -1). */
    public static Analysis analyze(ItemStackKey task, EnchantmaxProfile profile, int baseSlot) {
        ItemStack base = baseSlot >= 0 ? Workspace.at(baseSlot).stack : task.inner();
        ItemEnchantments onBase = Enchantips.effective_enchantments(base);
        List<String> notes = new ArrayList<>();

        // What the build still needs once the base's own enchantments are counted.
        List<Coverage.Need> needs = new ArrayList<>();
        List<EnchantmentInstance> needInstances = new ArrayList<>();
        for (EnchantmentInstance want : profile.profile) {
            if (onBase.getLevel(want.enchantment()) >= want.level()) continue;
            needs.add(new Coverage.Need(want.enchantment().getRegisteredName(), want.level(),
                book_cost(want.enchantment(), want.level())));
            needInstances.add(want);
        }
        for (var held : onBase.keySet()) {
            for (EnchantmentInstance want : profile.profile) {
                if (!same(held, want.enchantment()) && EnchantmaxBuilder.actually_exclusive(held, want.enchantment())) {
                    notes.add(name(base) + " already has " + held.value().description().getString()
                        + ", which clashes with " + want.enchantment().value().description().getString() + ".");
                }
            }
        }

        // Every other workspace item is a candidate piece.
        List<Coverage.Owned> owned = new ArrayList<>();
        List<Integer> ownedSlots = new ArrayList<>();
        for (int slot : Workspace.filled()) {
            if (slot == baseSlot) continue;
            Workspace.Entry e = Workspace.at(slot);
            owned.add(owned_piece(slot, e.stack, base, profile));
            ownedSlots.add(slot);
        }

        Coverage.Result result = Coverage.choose(Workspace.pwp(base), needs, owned);

        List<ItemStack> pieceStacks = new ArrayList<>();
        List<Integer> pieceSlots = new ArrayList<>();
        for (Coverage.Source source : result.sources()) {
            if (source.owned()) {
                int slot = ownedSlots.get(source.index());
                pieceStacks.add(Workspace.at(slot).stack);
                pieceSlots.add(slot);
            } else {
                EnchantmentInstance want = needInstances.get(source.index());
                pieceStacks.add(book(Map.of(want.enchantment(), want.level()), 0));
                pieceSlots.add(-1);
            }
        }

        List<EnchantmentInstance> missing = new ArrayList<>();
        for (Coverage.Need need : result.missing()) {
            for (EnchantmentInstance want : needInstances) {
                if (want.enchantment().getRegisteredName().equals(need.id())) {
                    missing.add(want);
                    break;
                }
            }
        }
        if (result.plan() == null) {
            notes.add("Too many pieces to plan at once. Remove a few workspace items.");
        } else if (result.plan().tooExpensive()) {
            notes.add("Every order has a step of 40 levels or more, which survival calls Too Expensive.");
        }
        for (Coverage.Partial p : result.partials()) {
            int slot = ownedSlots.get(p.owned());
            notes.add(name(Workspace.at(slot).stack) + " has level " + p.has() + " of " + short_id(p.id())
                + ", and the build needs " + p.needs() + ".");
        }

        return new Analysis(task, base, baseSlot, result, List.copyOf(pieceStacks), List.copyOf(pieceSlots),
            List.copyOf(missing), List.copyOf(notes));
    }

    /** Reads a workspace item as a planner piece, and whether it can go onto the base at all. */
    private static Coverage.Owned owned_piece(int slot, ItemStack stack, ItemStack base, EnchantmaxProfile profile) {
        ItemEnchantments enchants = Enchantips.effective_enchantments(stack);
        boolean is_book = stack.getItem() == Items.ENCHANTED_BOOK;
        // Gear can only be the sacrifice onto the same kind of gear. Plain books and empty items add nothing.
        boolean usable = !enchants.isEmpty() && (is_book || stack.getItem() == base.getItem());

        Map<String, Integer> levels = new LinkedHashMap<>();
        int cost = 0;
        for (var held : enchants.keySet()) {
            int level = enchants.getLevel(held);
            levels.put(held.getRegisteredName(), level);
            cost += is_book ? book_cost(held, level) : item_cost(held, level);
            if (!held.value().isSupportedItem(base)) usable = false;
            for (EnchantmentInstance want : profile.profile) {
                if (!same(held, want.enchantment()) && EnchantmaxBuilder.actually_exclusive(held, want.enchantment())) {
                    usable = false;
                }
            }
        }
        return new Coverage.Owned("slot" + slot, levels, Workspace.pwp(stack), cost, usable);
    }

    /** Levels an enchantment adds when it comes from a book: half its anvil cost per level, at least 1. */
    public static int book_cost(Holder<Enchantment> enchantment, int level) {
        return Math.max(1, enchantment.value().getAnvilCost() / 2) * level;
    }

    /** Levels an enchantment adds when it comes from another piece of gear: its full anvil cost per level. */
    public static int item_cost(Holder<Enchantment> enchantment, int level) {
        return enchantment.value().getAnvilCost() * level;
    }

    private static boolean same(Holder<Enchantment> a, Holder<Enchantment> b) {
        return a.getRegisteredName().equals(b.getRegisteredName());
    }

    /** An enchanted book holding these enchantments, with this work penalty. */
    public static ItemStack book(Map<Holder<Enchantment>, Integer> enchants, int pwp) {
        ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
        ItemEnchantments.Mutable stored = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        enchants.forEach(stored::set);
        book.set(DataComponents.STORED_ENCHANTMENTS, stored.toImmutable());
        if (pwp > 0) book.set(DataComponents.REPAIR_COST, pwp);
        return book;
    }

    /** What a plan node stands for. A merge result gets the union of both sides' enchantments. */
    static ItemStack stackFor(PlanNode node, Analysis a) {
        if (node.isLeaf()) {
            return node.piece == PlanNode.OBJECT ? a.base() : a.pieceStacks().get(node.piece);
        }
        ItemStack left = stackFor(node.target, a);
        ItemStack right = stackFor(node.sacrifice, a);
        ItemEnchantments.Mutable all = new ItemEnchantments.Mutable(Enchantips.effective_enchantments(left));
        ItemEnchantments add = Enchantips.effective_enchantments(right);
        for (var e : add.keySet()) all.set(e, Math.max(all.getLevel(e), add.getLevel(e)));

        if (left.getItem() == Items.ENCHANTED_BOOK) {
            Map<Holder<Enchantment>, Integer> map = new LinkedHashMap<>();
            ItemEnchantments done = all.toImmutable();
            for (var e : done.keySet()) map.put(e, done.getLevel(e));
            return book(map, node.pwp);
        }
        ItemStack out = Enchantips.stripEnchantments(left);
        out.set(DataComponents.ENCHANTMENTS, all.toImmutable());
        out.set(DataComponents.REPAIR_COST, node.pwp);
        return out;
    }

    private static String name(ItemStack stack) {
        return stack.getHoverName().getString();
    }

    private static String short_id(String id) {
        int colon = id.indexOf(':');
        return colon >= 0 ? id.substring(colon + 1).replace('_', ' ') : id;
    }
}
