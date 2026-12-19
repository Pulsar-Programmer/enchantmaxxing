package net.nosam08.enchantmaxxing.sources;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.List;
import java.util.stream.Stream;

import net.minecraft.core.Holder;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.item.enchantment.Enchantment;
import net.nosam08.enchantmaxxing.EnchantifyClient;

/**
 * Connects {@link SourceGuide} to the game: turns an enchantment's tags into source kinds and
 * loads the guide files.
 *
 * The bundled file covers vanilla. Every {@code *.json} in {@code config/ftt/sources/} is merged on
 * top in file-name order, so a modpack or a player can add entries for modded enchantments or
 * correct a vanilla one without touching the jar. Tags fill in the rest, which keeps modded
 * enchantments useful even when nobody wrote an entry for them.
 */
public final class EnchantmentSources {
    private static final String BUNDLED = "/assets/enchantmaxxing/ftt_sources/minecraft.json";
    private static final Path CONFIG_DIR = Path.of("config/ftt/sources");

    private static volatile SourceGuide cached;

    private EnchantmentSources() {}

    /** Every known way to get this enchantment, sorted by kind. Never null. */
    public static List<SourceHint> of(Holder<Enchantment> enchantment) {
        EnumSet<SourceKind> fromTags = EnumSet.noneOf(SourceKind.class);
        if (enchantment.is(EnchantmentTags.IN_ENCHANTING_TABLE)) fromTags.add(SourceKind.ENCHANTING_TABLE);
        if (enchantment.is(EnchantmentTags.TRADEABLE)) fromTags.add(SourceKind.VILLAGER);
        // Vanilla chest loot and fishing treasure books both roll from this tag.
        if (enchantment.is(EnchantmentTags.ON_RANDOM_LOOT)) {
            fromTags.add(SourceKind.CHEST_LOOT);
            fromTags.add(SourceKind.FISHING);
        }
        if (enchantment.is(EnchantmentTags.ON_MOB_SPAWN_EQUIPMENT)) fromTags.add(SourceKind.MOB_GEAR);
        return guide().hints(enchantment.getRegisteredName(), fromTags);
    }

    /**
     * True when the enchanting table can roll this enchantment. Goes through the guide rather than
     * the tag alone so a config file that marks an entry exclusive is respected.
     */
    public static boolean fromTable(Holder<Enchantment> enchantment) {
        for (SourceHint hint : of(enchantment)) {
            if (hint.kind() == SourceKind.ENCHANTING_TABLE) return true;
        }
        return false;
    }

    /** The merged guide, loaded on first use and then cached until {@link #reload()}. */
    public static SourceGuide guide() {
        SourceGuide guide = cached;
        if (guide == null) {
            synchronized (EnchantmentSources.class) {
                guide = cached;
                if (guide == null) {
                    guide = load();
                    cached = guide;
                }
            }
        }
        return guide;
    }

    /** Drops the cache so the next lookup rereads the bundled file and the config folder. */
    public static void reload() {
        cached = null;
    }

    private static SourceGuide load() {
        SourceGuide guide = SourceGuide.empty();

        try (InputStream in = EnchantmentSources.class.getResourceAsStream(BUNDLED)) {
            if (in == null) {
                EnchantifyClient.LOGGER.warn("Bundled source guide {} is missing", BUNDLED);
            } else {
                try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                    guide = guide.merge(SourceGuide.parse(reader));
                }
            }
        } catch (Exception e) {
            EnchantifyClient.LOGGER.error("Could not read bundled source guide {}", BUNDLED, e);
        }

        if (Files.isDirectory(CONFIG_DIR)) {
            List<Path> files;
            try (Stream<Path> listing = Files.list(CONFIG_DIR)) {
                files = listing
                        .filter(p -> p.getFileName().toString().toLowerCase().endsWith(".json"))
                        .filter(Files::isRegularFile)
                        .sorted()
                        .toList();
            } catch (Exception e) {
                EnchantifyClient.LOGGER.error("Could not list source guides in {}", CONFIG_DIR, e);
                files = List.of();
            }
            for (Path file : files) {
                try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                    guide = guide.merge(SourceGuide.parse(reader));
                } catch (Exception e) {
                    EnchantifyClient.LOGGER.error("Skipping source guide {}", file, e);
                }
            }
        }
        return guide;
    }
}
