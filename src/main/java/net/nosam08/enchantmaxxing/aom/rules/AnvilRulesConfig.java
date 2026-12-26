package net.nosam08.enchantmaxxing.aom.rules;

import java.util.List;
import java.util.function.Predicate;

import com.google.gson.JsonObject;

import main.walksy.lib.api.config.option.OptionGroup;
import main.walksy.lib.api.config.option.Options;
import net.fabricmc.loader.api.FabricLoader;
import net.nosam08.enchantmaxxing.labs.LabsConfig;

/**
 * Settings for the Anvil Rules section in Labs, and the rules they add up to. While
 * {@link LabsConfig#anvil_rules} is off everything here reads as vanilla and nothing is saved.
 */
public final class AnvilRulesConfig {

    public static int limit = AnvilRules.VANILLA.limit();
    public static PenaltyGrowth growth = AnvilRules.VANILLA.growth();
    /** Follows known mods that change the rules, over the two settings above. Only sees mods on this side. */
    public static boolean detect_mods = true;

    /** Ids (from each mod's fabric.mod.json) of mods that remove the Too Expensive limit. */
    private static final List<String> NO_LIMIT_MODS =
        List.of("too-cheap", "notooexpensive", "enchantments-unbound", "anviltweak");
    /** Ids of mods that stop the work penalty from growing. */
    private static final List<String> NO_PENALTY_MODS = List.of("noaddrepcost");

    private AnvilRulesConfig() {
    }

    public static OptionGroup group() {
        return OptionGroup.builder("Anvil Rules")
            .option(Options.ofBoolean("Anvil Rules", () -> LabsConfig.anvil_rules, false, v -> LabsConfig.anvil_rules = v)
                .description("Plans orders for modded anvils.")
                .build())
            .option(Options.ofNumber("Too Expensive Limit", () -> limit, AnvilRules.VANILLA.limit(), v -> limit = v)
                .range(0, 1000, 1)
                .description("0 for no limit.")
                .build())
            .option(Options.ofEnum("Work Penalty", () -> growth, AnvilRules.VANILLA.growth(), v -> growth = v, PenaltyGrowth.class)
                .description("How it grows with each anvil use.")
                .build())
            .option(Options.ofBoolean("Detect Mods", () -> detect_mods, true, v -> detect_mods = v)
                .description("Follows installed anvil mods.")
                .build())
            .build();
    }

    /** The rules in use right now. */
    public static AnvilRules rules() {
        return rules(id -> FabricLoader.getInstance().isModLoaded(id));
    }

    public static AnvilRules rules(Predicate<String> mod_loaded) {
        if (!LabsConfig.anvil_rules) return AnvilRules.VANILLA;
        boolean no_limit = detect_mods && NO_LIMIT_MODS.stream().anyMatch(mod_loaded);
        boolean no_penalty = detect_mods && NO_PENALTY_MODS.stream().anyMatch(mod_loaded);
        return new AnvilRules(no_limit ? 0 : limit, no_penalty ? PenaltyGrowth.NEVER : growth);
    }

    /** What a solved order depends on besides its item and books: the rules, or nothing while this is off. */
    public static String key() {
        return LabsConfig.anvil_rules ? rules().key() : "";
    }

    /** Notes on a saved task which rules its order was solved under. */
    public static void stamp(JsonObject task) {
        if (!key().isEmpty()) task.addProperty("rules", key());
    }

    /** Whether a saved task's order was solved under the rules in use now. */
    public static boolean matches(JsonObject task) {
        return key().equals(task.has("rules") ? task.get("rules").getAsString() : "");
    }
}
