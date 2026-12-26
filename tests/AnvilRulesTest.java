import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.*;

import com.google.gson.JsonObject;

import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.nosam08.enchantmaxxing.aom.actors.AnvilOrdering;
import net.nosam08.enchantmaxxing.aom.graph.AnvilPlan;
import net.nosam08.enchantmaxxing.aom.repair.RepairGuide;
import net.nosam08.enchantmaxxing.aom.rules.AnvilRules;
import net.nosam08.enchantmaxxing.aom.rules.AnvilRulesConfig;
import net.nosam08.enchantmaxxing.aom.rules.PenaltyGrowth;
import net.nosam08.enchantmaxxing.labs.LabsConfig;
import net.nosam08.enchantmaxxing.tooltips.ds.EnchantmaxProfile;
import net.nosam08.enchantmaxxing.tooltips.ds.ItemStackKey;

/** The Labs "Anvil Rules" settings: that they stay out of the way while off, and reach every screen while on. */
class AnvilRulesTest {

    private static ItemStackKey sword;
    private static EnchantmaxProfile profile;

    @BeforeAll
    static void setUp() {
        Mc.boot();
        sword = new ItemStackKey(new ItemStack(Items.DIAMOND_SWORD));
        profile = new EnchantmaxProfile();
        profile.profile.add(new EnchantmentInstance(new Mc.Enchants().add("anvil_rules", 2, 5), 5));
    }

    @BeforeEach
    @AfterEach
    void defaults() {
        LabsConfig.anvil_rules = false;
        AnvilRulesConfig.limit = 40;
        AnvilRulesConfig.growth = PenaltyGrowth.DOUBLES;
        AnvilRulesConfig.detect_mods = true;
    }

    private static void turn_on(int limit, PenaltyGrowth growth) {
        LabsConfig.anvil_rules = true;
        AnvilRulesConfig.limit = limit;
        AnvilRulesConfig.growth = growth;
    }

    @Test
    void changesNothingWhileOff() {
        String signature = AnvilOrdering.signature(sword, profile);
        AnvilRulesConfig.limit = 0;
        AnvilRulesConfig.growth = PenaltyGrowth.NEVER;
        assertEquals(AnvilRules.VANILLA, AnvilRulesConfig.rules(id -> true));
        assertEquals(signature, AnvilOrdering.signature(sword, profile));

        var task = new JsonObject();
        AnvilRulesConfig.stamp(task);
        assertEquals(0, task.size());
        assertTrue(AnvilRulesConfig.matches(task), "tasks saved before this existed keep their order");
    }

    @Test
    void installedModsWinOverTheSettings() {
        turn_on(40, PenaltyGrowth.DOUBLES);
        assertEquals(AnvilRules.VANILLA, AnvilRulesConfig.rules(id -> false));
        assertEquals(new AnvilRules(0, PenaltyGrowth.DOUBLES), AnvilRulesConfig.rules("too-cheap"::equals));
        assertEquals(new AnvilRules(40, PenaltyGrowth.NEVER), AnvilRulesConfig.rules("noaddrepcost"::equals));
        AnvilRulesConfig.detect_mods = false;
        assertEquals(AnvilRules.VANILLA, AnvilRulesConfig.rules(id -> true));
    }

    @Test
    void ordersAreNotReusedUnderOtherRules() {
        AnvilOrdering.seed(sword, profile, "(OBJ,off)", 1);
        turn_on(40, PenaltyGrowth.DOUBLES);
        assertNull(AnvilOrdering.peek(sword, profile), "even vanilla rules plan under the limit once on");
        var task = new JsonObject();
        AnvilRulesConfig.stamp(task);
        assertTrue(AnvilRulesConfig.matches(task));

        AnvilRulesConfig.limit = 0;
        assertFalse(AnvilRulesConfig.matches(task));
        LabsConfig.anvil_rules = false;
        assertFalse(AnvilRulesConfig.matches(task));
        assertEquals("(OBJ,off)", AnvilOrdering.peek(sword, profile).getA());
    }

    @Test
    void theMenuSolvesUnderTheRules() throws InterruptedException {
        var three = new EnchantmaxProfile();
        var enchants = new Mc.Enchants();
        for (String name : new String[]{"x", "y", "z"}) three.profile.add(new EnchantmentInstance(enchants.add(name, 2, 5), 5));
        turn_on(0, PenaltyGrowth.NEVER);
        long deadline = System.currentTimeMillis() + 30_000;
        while (AnvilOrdering.request(sword, three) == null && System.currentTimeMillis() < deadline) Thread.sleep(10);
        assertEquals(15, AnvilOrdering.request(sword, three).cost, "three level 5 books and no penalties");
    }

    @Test
    void doublingIsWhatMinecraftDoes() {
        for (int penalty = 0; penalty < 100; penalty++) {
            assertEquals(AnvilMenu.calculateIncreasedRepairCost(penalty), PenaltyGrowth.DOUBLES.next(penalty));
        }
    }

    @Test
    void theGraphIsPricedUnderTheRules() {
        String order = "((OBJ,(a,b)),c)";
        var plan = AnvilPlan.parse(order, 3, token -> 4, new AnvilRules(10, PenaltyGrowth.ADDS_ONE));
        // 4, then 3 + 1 + 8 leaving 4, then 4 + 0 + 4 leaving 5.
        assertEquals(4 + 12 + 8, plan.total());
        assertEquals(5, plan.final_pwp());
        assertEquals(1, plan.too_expensive_steps().size());
    }

    @Test
    void repairsFollowTheRules() {
        var locked = RepairGuide.of(63, 1561, false, 0);
        assertEquals(RepairGuide.Verdict.LOCKED, locked.verdict());
        assertFalse(locked.endless());

        var unlimited = RepairGuide.of(63, 1561, false, 0, AnvilRules.VANILLA.without_limit());
        assertEquals(RepairGuide.Verdict.ANVIL, unlimited.verdict());
        assertTrue(unlimited.endless());

        var never = RepairGuide.of(3, 1561, false, 0, new AnvilRules(40, PenaltyGrowth.NEVER));
        assertEquals(3, never.repairs.get(never.repairs.size() - 1).pwp_after());
        assertTrue(never.endless());
    }
}
