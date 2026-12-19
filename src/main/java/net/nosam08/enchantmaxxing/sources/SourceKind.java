package net.nosam08.enchantmaxxing.sources;

/**
 * Where an enchantment, or an item you own, comes from. Each kind has its own color so the
 * workspace, the guide and the workspace slots read the same at a glance. The first five colors
 * match the flags on the enchantment info page.
 */
public enum SourceKind {
    ENCHANTING_TABLE("table", "Enchanting Table", "✦", 0xFFB58CFF),
    VILLAGER("villager", "Villager Trade", "☺", 0xFF6BDB6B),
    CHEST_LOOT("loot", "Chest Loot", "▣", 0xFF5FC8E8),
    FISHING("fishing", "Fishing", "≈", 0xFF4F8FFF),
    TRIAL_VAULT("vault", "Trial Chamber Vault", "◆", 0xFFFF9A3C),
    BARTERING("bartering", "Piglin Bartering", "⚜", 0xFFFFC94A),
    MOB_GEAR("mob", "Mob Gear Drops", "☠", 0xFFB0B0B0),
    ANVIL("anvil", "Made at the Anvil", "⚒", 0xFF9FB4C8),
    UNKNOWN("unknown", "Unknown", "?", 0xFF808080);

    /** Name used in JSON files and saves. */
    public final String id;
    public final String label;
    /** One character drawn on chips and slot corners. */
    public final String glyph;
    /** ARGB color. */
    public final int color;

    SourceKind(String id, String label, String glyph, int color) {
        this.id = id;
        this.label = label;
        this.glyph = glyph;
        this.color = color;
    }

    /** The kind with this JSON id, or null. */
    public static SourceKind byId(String id) {
        for (SourceKind kind : values()) {
            if (kind.id.equalsIgnoreCase(id)) return kind;
        }
        return null;
    }

    /** The next kind when cycling an item's origin; {@link #UNKNOWN} wraps to the first. */
    public SourceKind next() {
        SourceKind[] all = values();
        return all[(this.ordinal() + 1) % all.length];
    }
}
