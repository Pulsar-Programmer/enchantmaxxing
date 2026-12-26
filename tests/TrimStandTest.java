package net.nosam08.enchantmaxxing.trims;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;

import org.junit.jupiter.api.Test;

import net.nosam08.enchantmaxxing.trims.TrimPlan.Task;

class TrimStandTest {

    private final TrimPlan plan = new TrimPlan();

    private Task task(String gear) {
        var task = new Task("minecraft:" + gear, "minecraft:silence", "minecraft:gold");
        TrimStand.add(this.plan, task);
        this.plan.add(task);
        return task;
    }

    private List<String> worn() {
        return this.plan.tasks().stream().filter(Task::onStand).map(task -> task.gear().substring(10)).toList();
    }

    @Test
    void newPiecesGoOnWhereThereIsRoom() {
        for (var gear : List.of("iron_helmet", "diamond_helmet", "iron_boots", "iron_sword", "bow", "iron_axe")) this.task(gear);
        assertEquals(List.of("iron_helmet", "iron_boots", "iron_sword", "bow"), this.worn());
    }

    @Test
    void puttingAPieceOnReplacesTheOneInItsPlace() {
        this.task("iron_helmet");
        this.task("iron_boots");
        var diamond = this.task("diamond_helmet");
        TrimStand.toggle(this.plan, diamond);
        assertEquals(List.of("iron_boots", "diamond_helmet"), this.worn());
        TrimStand.toggle(this.plan, diamond);
        assertEquals(List.of("iron_boots"), this.worn());
    }

    @Test
    void aThirdToolReplacesTheSecond() {
        this.task("iron_sword");
        this.task("bow");
        TrimStand.toggle(this.plan, this.task("iron_axe"));
        assertEquals(List.of("iron_sword", "iron_axe"), this.worn());
    }
}
