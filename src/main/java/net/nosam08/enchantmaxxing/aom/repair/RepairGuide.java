package net.nosam08.enchantmaxxing.aom.repair;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import net.nosam08.enchantmaxxing.aom.rules.AnvilRules;

/**
 * What repairing a finished item costs, so the plan screen can carry on past the last combine.
 *
 * <p>Two ways to keep an enchanted item alive in Survival:
 * <ul>
 * <li><b>Mending</b>: XP picked up while the item is held or worn goes into durability first, two
 * durability per XP point. It never touches the anvil, so the work penalty stays where it is.</li>
 * <li><b>Anvil repairs</b>: vanilla Java charges the item's prior work penalty plus 1 level per unit of
 * repair material (each unit fixes a quarter of the item's max durability), or plus 2 levels for a plain
 * copy of the same item (which adds its durability plus 12% of max). Every repair then raises the
 * work penalty to {@code 2 * penalty + 1}, and any use that costs 40 levels or more is refused
 * ("Too Expensive!"), so an item only gets a handful of anvil repairs before it is locked.</li>
 * </ul>
 *
 * <p>This class has no Minecraft dependencies and can be tested on its own.
 */
public final class RepairGuide {

    /** Levels a plain copy of the same item adds on top of the work penalty. */
    public static final int PLAIN_ITEM_COST = 2;
    /** Durability one XP point repairs through Mending (vanilla's {@code repair_with_xp} multiplier). */
    public static final int DURABILITY_PER_XP = 2;
    /** Rows to show at most, so a huge modded durability can't make an endless table. */
    private static final int MAX_ROWS = 8;

    /** What the screen should lead with. */
    public enum Verdict {
        /** The item never loses durability. */
        UNBREAKABLE,
        /** Mending handles repairs; the anvil is only shown as "what if". */
        MENDING,
        /** No Mending, but the anvil can still repair it this many times. */
        ANVIL,
        /** No Mending, and the very first anvil repair would already be Too Expensive. */
        LOCKED
    }

    /** One anvil repair in a row of them, each starting from the penalty the last one left. */
    public record Repair(int number, int pwp, int material_cost, int item_cost, int pwp_after, AnvilRules rules) {
        public Repair(int number, int pwp, int material_cost, int item_cost, int pwp_after) {
            this(number, pwp, material_cost, item_cost, pwp_after, AnvilRules.VANILLA);
        }

        public boolean material_ok() {
            return !this.rules.too_expensive(this.material_cost);
        }

        public boolean item_ok() {
            return !this.rules.too_expensive(this.item_cost);
        }

        /** Whether either full repair is still allowed. */
        public boolean possible() {
            return this.material_ok() || this.item_ok();
        }

        /** The cheaper of the two full repairs. */
        public int cheapest() {
            return Math.min(this.material_cost, this.item_cost);
        }
    }

    /** The work penalty the item has when repairs start (the plan's final penalty). */
    public final int pwp;
    /** The item's max durability; 0 or less if it never breaks. */
    public final int max_durability;
    /** Whether the finished item has Mending (or another enchantment that repairs with XP). */
    public final boolean mending;
    /** Units of repair material a full repair from nearly broken takes. */
    public final int full_units;
    /**
     * What another copy carrying the same enchantments would charge for them as a sacrifice, at the
     * item (not book) multiplier. 0 if unknown.
     */
    public final int copy_enchant_cost;
    /** Anvil repairs in order, up to and including the first one Survival refuses. */
    public final List<Repair> repairs;
    /** The anvil rules the repairs are priced under. */
    public final AnvilRules rules;

    private RepairGuide(int pwp, int max_durability, boolean mending, int copy_enchant_cost, AnvilRules rules) {
        this.rules = rules;
        this.pwp = Math.max(0, pwp);
        this.max_durability = max_durability;
        this.mending = mending;
        this.copy_enchant_cost = Math.max(0, copy_enchant_cost);
        this.full_units = max_durability > 0 ? units_for(max_durability - 1, max_durability) : 0;
        this.repairs = Collections.unmodifiableList(this.build_repairs());
    }

    /**
     * @param pwp               the finished item's work penalty
     * @param max_durability    the item's max durability, or 0 if it doesn't break
     * @param mending           whether the finished item repairs itself with XP
     * @param copy_enchant_cost what a second enchanted copy's enchantments would cost as a sacrifice
     */
    public static RepairGuide of(int pwp, int max_durability, boolean mending, int copy_enchant_cost) {
        return of(pwp, max_durability, mending, copy_enchant_cost, AnvilRules.VANILLA);
    }

    /** The same guide priced under other anvil rules. */
    public static RepairGuide of(int pwp, int max_durability, boolean mending, int copy_enchant_cost, AnvilRules rules) {
        return new RepairGuide(pwp, max_durability, mending, copy_enchant_cost, rules);
    }

    private List<Repair> build_repairs() {
        var out = new ArrayList<Repair>();
        if (this.max_durability <= 0) return out;
        int pwp = this.pwp;
        for (int number = 1; number <= MAX_ROWS; number++) {
            int after = this.rules.next(pwp, 0);
            var repair = new Repair(number, pwp, pwp + this.full_units, pwp + PLAIN_ITEM_COST, after, this.rules);
            out.add(repair);
            if (!repair.possible()) break;
            pwp = after;
        }
        return out;
    }

    public Verdict verdict() {
        if (this.max_durability <= 0) return Verdict.UNBREAKABLE;
        if (this.mending) return Verdict.MENDING;
        return this.anvil_repairs_left() > 0 ? Verdict.ANVIL : Verdict.LOCKED;
    }

    /** Whether the anvil still allows repairs after the last row, so there is no count to give. */
    public boolean endless() {
        return !this.repairs.isEmpty() && this.repairs.get(this.repairs.size() - 1).possible();
    }

    /** Full anvil repairs (the cheaper of material or a plain copy) before Survival says Too Expensive. */
    public int anvil_repairs_left() {
        int count = 0;
        for (Repair repair : this.repairs) {
            if (!repair.possible()) break;
            count++;
        }
        return count;
    }

    /** Levels for every allowed full repair in a row, always taking the cheaper way. */
    public int anvil_repairs_total() {
        int total = 0;
        for (Repair repair : this.repairs) {
            if (!repair.possible()) break;
            total += repair.cheapest();
        }
        return total;
    }

    /** Sacrificing a second copy with the same enchantments, assuming it has the same work penalty. */
    public int enchanted_copy_cost() {
        return this.copy_enchant_cost + PLAIN_ITEM_COST + this.pwp + this.pwp;
    }

    /** XP points Mending needs to take the item from nearly broken back to full. */
    public int mending_points() {
        if (this.max_durability <= 1) return 0;
        return ceil_div(this.max_durability - 1, DURABILITY_PER_XP);
    }

    // ------------------------------------------------------------------ vanilla rules

    /**
     * Units of repair material vanilla takes to fix this much damage: each unit repairs
     * {@code min(damage left, max / 4)}, the same loop the anvil runs.
     */
    public static int units_for(int damage, int max_durability) {
        int quarter = max_durability / 4;
        if (quarter <= 0) return damage > 0 ? 1 : 0;
        int units = 0;
        while (damage > 0) {
            damage -= Math.min(damage, quarter);
            units++;
        }
        return units;
    }

    /** XP points it takes to go from level 0 to this level (the Minecraft Wiki's formula). */
    public static int points_to_reach(int level) {
        if (level <= 0) return 0;
        if (level <= 16) return level * level + 6 * level;
        if (level <= 31) return (int) Math.floor(2.5 * level * level - 40.5 * level + 360);
        return (int) Math.floor(4.5 * level * level - 162.5 * level + 2220);
    }

    /** The level you'd reach from 0 with this many XP points. */
    public static int level_for_points(int points) {
        int level = 0;
        while (points_to_reach(level + 1) <= points) level++;
        return level;
    }

    private static int ceil_div(int a, int b) {
        return (a + b - 1) / b;
    }
}
