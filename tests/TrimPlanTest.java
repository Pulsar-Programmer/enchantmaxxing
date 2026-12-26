import static org.junit.jupiter.api.Assertions.*;

import java.util.List;

import com.google.gson.JsonParser;

import org.junit.jupiter.api.Test;

import net.minecraft.world.entity.EquipmentSlot;
import net.nosam08.enchantmaxxing.trims.TrimPlan;
import net.nosam08.enchantmaxxing.trims.TrimPlan.Pick;

class TrimPlanTest {

    private static final String SENTRY = "minecraft:sentry", VEX = "minecraft:vex";
    private static final String GOLD = "minecraft:gold", LAPIS = "minecraft:lapis";
    private static final List<EquipmentSlot> HEAD = List.of(EquipmentSlot.HEAD);

    @Test
    void aPatternGoesOnTheWholeSetAndBackOff() {
        var plan = new TrimPlan();
        plan.togglePattern(TrimPlan.PIECES, SENTRY, GOLD);
        for (var piece : TrimPlan.PIECES) assertEquals(new Pick(SENTRY, GOLD), plan.pick(piece));
        plan.togglePattern(TrimPlan.PIECES, SENTRY, GOLD);
        for (var piece : TrimPlan.PIECES) assertNull(plan.pick(piece));
    }

    @Test
    void aPatternOnSomePiecesSpreadsToTheRest() {
        var plan = new TrimPlan();
        plan.togglePattern(HEAD, SENTRY, LAPIS);
        plan.togglePattern(TrimPlan.PIECES, SENTRY, GOLD);
        assertEquals(new Pick(SENTRY, LAPIS), plan.pick(EquipmentSlot.HEAD), "keeps its material");
        assertEquals(new Pick(SENTRY, GOLD), plan.pick(EquipmentSlot.FEET));
    }

    @Test
    void aMaterialOnlyRecolorsPiecesWithAPattern() {
        var plan = new TrimPlan();
        plan.togglePattern(HEAD, VEX, GOLD);
        plan.setMaterial(TrimPlan.PIECES, LAPIS);
        assertEquals(new Pick(VEX, LAPIS), plan.pick(EquipmentSlot.HEAD));
        assertNull(plan.pick(EquipmentSlot.CHEST));
    }

    @Test
    void templatesAreNewsOnce() {
        var plan = new TrimPlan();
        assertTrue(plan.find(VEX));
        assertFalse(plan.find(VEX));
        plan.toggleFound(VEX);
        assertFalse(plan.isFound(VEX));
    }

    @Test
    void savesAndLoads() {
        var plan = new TrimPlan();
        plan.togglePattern(HEAD, SENTRY, LAPIS);
        plan.find(VEX);
        var loaded = new TrimPlan();
        loaded.find(SENTRY);
        loaded.fromJson(plan.toJson());
        assertEquals(plan.toJson(), loaded.toJson());
    }

    @Test
    void skipsWhatItCannotRead() {
        var plan = new TrimPlan();
        plan.fromJson(JsonParser.parseString("""
            {"pieces": {"head": {"pattern": "minecraft:sentry"}, "chest": 3, "tail": {},
                        "feet": {"pattern": "minecraft:vex", "material": "minecraft:gold"}},
             "found": [1, null, "minecraft:vex"]}""").getAsJsonObject());
        assertNull(plan.pick(EquipmentSlot.HEAD));
        assertEquals(new Pick(VEX, GOLD), plan.pick(EquipmentSlot.FEET));
        assertTrue(plan.isFound(VEX));
        plan.fromJson(JsonParser.parseString("{\"pieces\": [], \"found\": {}}").getAsJsonObject());
        assertFalse(plan.isFound(VEX));
    }
}
