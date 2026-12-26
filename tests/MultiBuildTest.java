import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;

import com.google.gson.JsonObject;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import net.minecraft.core.Holder;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.nosam08.enchantmaxxing.builds.BuildBook;
import net.nosam08.enchantmaxxing.builds.BuildInfo;
import net.nosam08.enchantmaxxing.builds.BuildTooltips;
import net.nosam08.enchantmaxxing.checklist.ChecklistPlan.Mark;
import net.nosam08.enchantmaxxing.labs.LabsConfig;
import net.nosam08.enchantmaxxing.tooltips.Enchantips;
import net.nosam08.enchantmaxxing.tasks.ActiveTask;
import net.nosam08.enchantmaxxing.tooltips.ds.ItemStackKey;

/** Several builds on identical items (issue 88): which build moves, the tie and swap rule,
 * grinding one of two, removing one build, saving, and the "1/2" lines. */
class MultiBuildTest {
    static Holder.Reference<Enchantment> sharpness, unbreaking, mending, smite;
    static MappedRegistry<Enchantment> registry;

    @BeforeAll
    static void setUp() {
        Mc.boot();
        var reg = new Mc.Enchants();
        sharpness = reg.add("sharpness", 2, 5);
        unbreaking = reg.add("unbreaking", 2, 3);
        mending = reg.add("mending", 4, 1);
        smite = reg.add("smite", 2, 5, "sharpness");
        reg.withEmptyTags();
        registry = reg.registry;
    }

    @BeforeEach
    void turnOn() {
        LabsConfig.separate_builds = true;
    }

    @AfterEach
    void clearTasks() {
        Enchantips.ACTIVE_TASKS.clear();
        LabsConfig.separate_builds = false;
    }

    private static ActiveTask task(EnchantmentInstance... entries) {
        var p = new ActiveTask();
        p.enchantments.addAll(List.of(entries));
        return p;
    }

    private static ActiveTask grouped(String group, EnchantmentInstance... entries) {
        var p = task(entries);
        p.build.target = new ArrayList<>(p.enchantments);
        p.build.group = group;
        return p;
    }

    private static ItemStack sword(int sharpnessLevel) {
        return sharpnessLevel > 0 ? withEnchants(new EnchantmentInstance(sharpness, sharpnessLevel))
            : new ItemStack(Items.DIAMOND_SWORD);
    }

    @Test
    void startTooltipsReplacesTheBuildWhenOnlyOneItemIsInReach() {
        // No player in tests, so only one identical item counts as "in reach".
        var first = task(new EnchantmentInstance(sharpness, 5));
        var second = task(new EnchantmentInstance(smite, 5));
        Enchantips.start_tooltips(sword(0), first);
        Enchantips.start_tooltips(sword(0), second);
        assertEquals(List.of(second), BuildBook.builds(sword(0)));
    }

    @Test
    void eachIdenticalItemInReachGetsABuildAndThenTheNewestIsReplaced() {
        var a = task(new EnchantmentInstance(sharpness, 5), new EnchantmentInstance(mending, 1));
        a.marks.put("minecraft:mending", Mark.HAVE);
        var b = task(new EnchantmentInstance(smite, 5), new EnchantmentInstance(mending, 1));
        var c = task(new EnchantmentInstance(unbreaking, 3));
        BuildBook.start(sword(0), a, 2);
        BuildBook.start(sword(0), b, 2);
        assertEquals(List.of(a, b), BuildBook.builds(sword(0)));
        assertTrue(b.marks.isEmpty(), "ticks belong to the other sword's build");
        assertNotNull(a.build.group);
        assertEquals(a.build.group, b.build.group);

        BuildBook.start(sword(0), c, 2);
        assertEquals(List.of(a, c), BuildBook.builds(sword(0)));
        assertEquals(a.build.group, c.build.group);
    }

    @Test
    void startTooltipsDoesNotAddTheSameBuildTwice() {
        Enchantips.start_tooltips(sword(0), task(new EnchantmentInstance(sharpness, 5)));
        Enchantips.start_tooltips(sword(0), task(new EnchantmentInstance(sharpness, 5)));
        assertEquals(1, BuildBook.builds(sword(0)).size());
    }

    @Test
    void identicalItemsKeepOneBuildEach() {
        var a = grouped("g", new EnchantmentInstance(unbreaking, 3));
        var b = grouped("g", new EnchantmentInstance(sharpness, 5), new EnchantmentInstance(mending, 1));
        BuildBook.add_build(new ItemStackKey(sword(0)), a);
        BuildBook.add_build(new ItemStackKey(sword(0)), b);
        assertEquals(List.of(a, b), BuildBook.builds(sword(0)));
    }

    @Test
    void theBuildThatWantsTheEnchantmentMovesWithTheItem() {
        var a = grouped("g", new EnchantmentInstance(unbreaking, 3));
        var b = grouped("g", new EnchantmentInstance(sharpness, 5), new EnchantmentInstance(mending, 1));
        BuildBook.add_build(new ItemStackKey(sword(0)), a);
        BuildBook.add_build(new ItemStackKey(sword(0)), b);

        Enchantips.shift_active_task(sword(0), new ArrayList<>(List.of(new EnchantmentInstance(sharpness, 5))), sword(5));

        assertEquals(List.of(a), BuildBook.builds(sword(0)), "the untouched sword keeps the other build");
        assertEquals(List.of(b), BuildBook.builds(sword(5)));
        assertEquals(List.of(new EnchantmentInstance(mending, 1)), b.enchantments);
    }

    @Test
    void onATieTheOldestBuildMoves() {
        var a = grouped("g", new EnchantmentInstance(unbreaking, 3), new EnchantmentInstance(sharpness, 5));
        var b = grouped("g", new EnchantmentInstance(unbreaking, 3), new EnchantmentInstance(smite, 5));
        BuildBook.add_build(new ItemStackKey(sword(0)), a);
        BuildBook.add_build(new ItemStackKey(sword(0)), b);

        var unb = withEnchants(new EnchantmentInstance(unbreaking, 3));
        Enchantips.shift_active_task(sword(0), new ArrayList<>(List.of(new EnchantmentInstance(unbreaking, 3))), unb);

        assertEquals(List.of(a), BuildBook.builds(unb));
        assertEquals(List.of(b), BuildBook.builds(sword(0)));
    }

    @Test
    void aClashLaterMakesTheTwoBuildsTradeItems() {
        var a = grouped("g", new EnchantmentInstance(unbreaking, 3), new EnchantmentInstance(sharpness, 5));
        var b = grouped("g", new EnchantmentInstance(unbreaking, 3), new EnchantmentInstance(smite, 5));
        BuildBook.add_build(new ItemStackKey(sword(0)), a);
        BuildBook.add_build(new ItemStackKey(sword(0)), b);

        // Unbreaking first: both want it, so the oldest (the Sharpness build) goes with that sword.
        var unb = withEnchants(new EnchantmentInstance(unbreaking, 3));
        Enchantips.shift_active_task(sword(0), new ArrayList<>(List.of(new EnchantmentInstance(unbreaking, 3))), unb);

        // Then Smite goes on that same sword: it clashes with the Sharpness build, so the builds
        // trade. The Smite build is now complete on it, and the blank sword gets the Sharpness one.
        var unb_smite = withEnchants(new EnchantmentInstance(unbreaking, 3), new EnchantmentInstance(smite, 5));
        Enchantips.shift_active_task(unb, new ArrayList<>(List.of(new EnchantmentInstance(smite, 5))), unb_smite);

        assertTrue(BuildBook.builds(unb_smite).isEmpty(), "the Smite build is done on that sword");
        assertTrue(BuildBook.builds(unb).isEmpty());
        assertEquals(List.of(a), BuildBook.builds(sword(0)));
        assertEquals(List.of(new EnchantmentInstance(unbreaking, 3), new EnchantmentInstance(sharpness, 5)), a.enchantments);
    }

    @Test
    void grindingOneOfTwoIdenticalItemsDropsOneBuild() {
        var a = grouped("g", new EnchantmentInstance(mending, 1));
        var b = grouped("g", new EnchantmentInstance(unbreaking, 3));
        BuildBook.add_build(new ItemStackKey(sword(4)), a);
        BuildBook.add_build(new ItemStackKey(sword(4)), b);
        Enchantips.grindstone_task(sword(4));
        assertEquals(List.of(b), BuildBook.builds(sword(4)));
    }

    @Test
    void removeBuildRemovesOnlyThatBuild() {
        var a = grouped("g", new EnchantmentInstance(mending, 1));
        var b = grouped("g", new EnchantmentInstance(unbreaking, 3));
        var key = new ItemStackKey(sword(0));
        BuildBook.add_build(key, a);
        BuildBook.add_build(key, b);
        assertTrue(BuildBook.remove_build(key, a));
        assertEquals(List.of(b), BuildBook.builds(key));
        assertTrue(BuildBook.remove_build(key, b));
        assertTrue(Enchantips.ACTIVE_TASKS.isEmpty());
    }

    @Test
    void generateAllTooltipsLabelsEachBuild() {
        var lines = new ArrayList<Component>(List.of(Component.literal("Diamond Sword")));
        BuildTooltips.generate(lines, List.of(
            task(new EnchantmentInstance(mending, 1)),
            task(new EnchantmentInstance(unbreaking, 3))), sword(0));
        assertEquals(5, lines.size());
        assertEquals("Diamond Sword", lines.get(0).getString());
        assertEquals("1/2", lines.get(1).getString());
        assertEquals("mending", lines.get(2).getString());
        assertEquals("2/2", lines.get(3).getString());
        assertEquals("unbreaking III", lines.get(4).getString());
    }

    @Test
    void withTheFlagOffANewBuildReplacesTheOldOneAndKeepsItsTicks() {
        LabsConfig.separate_builds = false;
        var a = task(new EnchantmentInstance(sharpness, 5), new EnchantmentInstance(mending, 1));
        a.marks.put("minecraft:mending", Mark.HAVE);
        var b = task(new EnchantmentInstance(smite, 5), new EnchantmentInstance(mending, 1));
        Enchantips.start_tooltips(sword(0), a);
        Enchantips.start_tooltips(sword(0), b);
        assertEquals(List.of(b), BuildBook.builds(sword(0)));
        assertEquals(java.util.Map.of("minecraft:mending", Mark.HAVE), b.marks);

        // An item that turns into the same thing as another planned one takes its place too.
        var c = task(new EnchantmentInstance(sharpness, 5), new EnchantmentInstance(unbreaking, 3));
        BuildBook.add_build(new ItemStackKey(sword(5)), a);
        Enchantips.ACTIVE_TASKS.remove(new ItemStackKey(sword(0)));
        BuildBook.add_build(new ItemStackKey(sword(0)), c);
        Enchantips.shift_active_task(sword(0), new ArrayList<>(List.of(new EnchantmentInstance(sharpness, 5))), sword(5));
        assertEquals(List.of(c), BuildBook.builds(sword(5)));
    }

    @Test
    void theFullBuildAndGroupSurviveSaving() {
        var before = grouped("g", new EnchantmentInstance(sharpness, 5), new EnchantmentInstance(mending, 1));
        before.enchantments.remove(0); // Sharpness is already on

        var json = new JsonObject();
        BuildInfo.write(json, before);
        var after = task(new EnchantmentInstance(mending, 1));
        BuildInfo.read(json, after, registry);
        assertEquals(before.build.target, after.build.target);
        assertEquals("g", after.build.group);

        // Saves from before this feature have neither: what is left is the whole build.
        var old = task(new EnchantmentInstance(mending, 1));
        BuildInfo.read(new JsonObject(), old, registry);
        assertEquals(old.enchantments, old.build.target);
        assertNull(old.build.group);
    }

    private static ItemStack withEnchants(EnchantmentInstance... entries) {
        var m = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        for (var e : entries) m.set(e.enchantment(), e.level());
        var s = new ItemStack(Items.DIAMOND_SWORD);
        s.set(DataComponents.ENCHANTMENTS, m.toImmutable());
        return s;
    }
}
