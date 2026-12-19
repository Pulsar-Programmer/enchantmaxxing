package net.nosam08.enchantmaxxing.sources;

/**
 * One way to get an enchantment, as shown in the "how to obtain" guide.
 *
 * @param kind  the kind of source, which decides the chip's color and glyph
 * @param where a short place a player can act on, such as "Bastion Remnant chests" or
 *              "Librarian villagers"
 * @param note  an optional tip such as "Only from Ominous Vaults"; never null, "" when there is none
 */
public record SourceHint(SourceKind kind, String where, String note) {
    public SourceHint {
        if (kind == null) kind = SourceKind.UNKNOWN;
        if (where == null) where = "";
        if (note == null) note = "";
    }

    /** True when there is a tip worth drawing under the place. */
    public boolean hasNote() {
        return !note.isBlank();
    }
}
