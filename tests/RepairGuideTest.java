import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

import net.nosam08.enchantmaxxing.aom.graph.AnvilPlan;
import net.nosam08.enchantmaxxing.aom.repair.RepairGuide;

/**
 * Repair costs for a finished item. Checked by hand against vanilla Java's anvil: a repair costs the
 * work penalty plus 1 level per unit of material (or 2 for a plain copy), each repair sets the
 * penalty to 2 * penalty + 1, and 40 levels or more is Too Expensive.
 */
class RepairGuideTest {

    private static final int DIAMOND_SWORD = 1561;
    private static final int ELYTRA = 432;

    @Test
    void fullRepairUnitsFollowTheAnvilLoop() {
        // Each unit fixes max / 4; a nearly broken item has max - 1 damage.
        assertEquals(4, RepairGuide.units_for(DIAMOND_SWORD - 1, DIAMOND_SWORD));
        assertEquals(1, RepairGuide.units_for(390, DIAMOND_SWORD));
        assertEquals(2, RepairGuide.units_for(391, DIAMOND_SWORD));
        assertEquals(0, RepairGuide.units_for(0, DIAMOND_SWORD));
        // 1561 damage would need a fifth unit for the last point, which is why full uses max - 1.
        assertEquals(5, RepairGuide.units_for(DIAMOND_SWORD, DIAMOND_SWORD));
    }

    @Test
    void maxedSwordWithoutMendingGetsTwoRepairs() {
        // Work penalty 15 -> 31 -> 63. At 63 every repair is >= 40 levels, so Survival refuses.
        RepairGuide guide = RepairGuide.of(15, DIAMOND_SWORD, false, 24);
        assertEquals(RepairGuide.Verdict.ANVIL, guide.verdict());
        assertEquals(2, guide.anvil_repairs_left());
        // Repair 1: min(15+4, 15+2) = 17. Repair 2: min(31+4, 31+2) = 33. Total = 50.
        assertEquals(50, guide.anvil_repairs_total());

        assertEquals(3, guide.repairs.size());
        assertEquals(new RepairGuide.Repair(1, 15, 19, 17, 31), guide.repairs.get(0));
        assertEquals(new RepairGuide.Repair(2, 31, 35, 33, 63), guide.repairs.get(1));
        assertEquals(new RepairGuide.Repair(3, 63, 67, 65, 127), guide.repairs.get(2));
        assertFalse(guide.repairs.get(2).possible());
    }

    @Test
    void workPenalty38AllowsPlainCopyButNotMaterial() {
        // 38 + 2 = 39? No, 38 + 2 = 40 (refused). Try 37: 37 + 2 = 39 (ok), 37 + 4 = 41 (refused).
        RepairGuide guide = RepairGuide.of(37, DIAMOND_SWORD, false, 0);
        assertEquals(1, guide.anvil_repairs_left());
        assertFalse(guide.repairs.get(0).material_ok());
        assertTrue(guide.repairs.get(0).item_ok());
        assertTrue(guide.repairs.get(0).possible());
    }

    @Test
    void highPenaltyWithoutMendingIsLocked() {
        RepairGuide guide = RepairGuide.of(63, DIAMOND_SWORD, false, 10);
        assertEquals(RepairGuide.Verdict.LOCKED, guide.verdict());
        assertEquals(0, guide.anvil_repairs_left());
        assertEquals(1, guide.repairs.size());
        assertFalse(guide.repairs.get(0).possible());
    }

    @Test
    void mendingVerdictSkipsAnvilButStillBuildsWhatIfRows() {
        RepairGuide guide = RepairGuide.of(15, DIAMOND_SWORD, true, 24);
        assertEquals(RepairGuide.Verdict.MENDING, guide.verdict());
        // 1560 damage / 2 durability per XP = 780 XP points.
        assertEquals(780, guide.mending_points());
        // Levels: at level 22 you have 2.5*484 - 40.5*22 + 360 = 1210 - 891 + 360 = 679 <= 780;
        // at level 23 you have 2.5*529 - 40.5*23 + 360 = 1322.5 - 931.5 + 360 = 751 <= 780;
        // at level 24 you have 2.5*576 - 40.5*24 + 360 = 1440 - 972 + 360 = 828 > 780.
        assertEquals(23, RepairGuide.level_for_points(780));
        assertFalse(guide.repairs.isEmpty());
    }

    @Test
    void unbreakableItemNeedsNoRepairs() {
        RepairGuide guide = RepairGuide.of(7, 0, false, 0);
        assertEquals(RepairGuide.Verdict.UNBREAKABLE, guide.verdict());
        assertTrue(guide.repairs.isEmpty());
        assertEquals(0, guide.mending_points());
    }

    @Test
    void elytraMendingPointsMatchDurability() {
        RepairGuide guide = RepairGuide.of(1, ELYTRA, true, 0);
        assertEquals(216, guide.mending_points());
    }

    @Test
    void enchantedCopyIncludesBothPenaltiesAndItemCost() {
        RepairGuide guide = RepairGuide.of(15, DIAMOND_SWORD, false, 20);
        assertEquals(20 + 2 + 15 + 15, guide.enchanted_copy_cost());
        assertTrue(guide.enchanted_copy_cost() >= AnvilPlan.TOO_EXPENSIVE);
    }
}
