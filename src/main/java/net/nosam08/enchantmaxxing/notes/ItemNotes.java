package net.nosam08.enchantmaxxing.notes;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.nosam08.enchantmaxxing.labs.LabsConfig;

/**
 * Personal notes on items, set with {@code /citemnote} and shown in the item's tooltip in the
 * {@link ItemNotesConfig#noteColor note color}.
 *
 * <p>Notes live only on this client. {@link NoteStore} keeps them per world or server, and they are never
 * sent to the server, so nothing about the item changes and other players never see them. A note is tied
 * to a {@link NoteKey}; when the item changes at an anvil, enchanting table or grindstone, the mixins in
 * {@code notes.mixins} move its note to the new item.
 */
public final class ItemNotes {

    /** Longest note {@code /citemnote set} accepts. */
    public static final int MAX_LENGTH = 256;

    /** Longest tooltip line, in characters, before a note wraps onto the next line. */
    public static final int WRAP_WIDTH = 40;

    /** Typed inside a note to start a new tooltip line. */
    public static final String LINE_BREAK = "\\n";

    static final Map<NoteKey, String> NOTES = new HashMap<>();

    private ItemNotes() {
    }

    /** The note on {@code stack}, or null when it has none. */
    public static String get(ItemStack stack) {
        if (stack == null || stack.isEmpty() || NOTES.isEmpty()) return null;
        return NOTES.get(new NoteKey(stack));
    }

    /** Sets the note on {@code stack} and saves. */
    public static void set(ItemStack stack, String note) {
        NOTES.put(new NoteKey(stack), note);
        NoteStore.save();
    }

    /** Removes the note on {@code stack}; true when there was one. */
    public static boolean clear(ItemStack stack) {
        if (NOTES.remove(new NoteKey(stack)) == null) return false;
        NoteStore.save();
        return true;
    }

    /** Moves the note from {@code before} to {@code after} when the item changed into a new one. Does
     * nothing when {@code before} has no note. A note already on {@code after} is kept, so combining two
     * noted items never overwrites the result's own note. */
    public static void move(ItemStack before, ItemStack after) {
        if (NOTES.isEmpty() || before == null || before.isEmpty() || after == null || after.isEmpty()) return;
        NoteKey from = new NoteKey(before);
        NoteKey to = new NoteKey(after);
        if (from.equals(to)) return;
        String note = NOTES.remove(from);
        if (note == null) return;
        NOTES.putIfAbsent(to, note);
        NoteStore.save();
    }

    /** The item as it was before the enchanting table enchanted it: same item, name and work penalty,
     * no enchantments. Books turn into enchanted books there, so a plain book's note can't be traced. */
    public static ItemStack before_enchanting(ItemStack enchanted) {
        ItemStack before = NoteKey.identity(enchanted);
        before.remove(DataComponents.ENCHANTMENTS);
        before.remove(DataComponents.STORED_ENCHANTMENTS);
        return before;
    }

    /** Adds the note to the tooltip, right under the item's name and enchantments. */
    static void add_tooltip(ItemStack stack, List<Component> lines) {
        if (!LabsConfig.item_notes) return;
        String note = get(stack);
        if (note == null) return;

        int color = ItemNotesConfig.noteColor.getRGB() & 0xFFFFFF;
        int index = Math.max(0, Math.min(1 + enchantment_count(stack), lines.size()));
        for (String line : wrap(note, WRAP_WIDTH)) {
            lines.add(index++, Component.literal(line).withColor(color));
        }
    }

    /** How many enchantment lines vanilla shows for the stack (books keep theirs as stored enchantments). */
    static int enchantment_count(ItemStack stack) {
        ItemEnchantments enchants = stack.get(DataComponents.ENCHANTMENTS);
        ItemEnchantments stored = stack.get(DataComponents.STORED_ENCHANTMENTS);
        return (enchants != null ? enchants.size() : 0) + (stored != null ? stored.size() : 0);
    }

    /** Splits a note into tooltip lines: at each typed {@code \n}, then by words so no line runs past
     * {@code width} characters. A single word longer than {@code width} is cut. */
    public static List<String> wrap(String note, int width) {
        List<String> out = new ArrayList<>();
        for (String paragraph : note.split(java.util.regex.Pattern.quote(LINE_BREAK), -1)) {
            StringBuilder line = new StringBuilder();
            for (String word : paragraph.trim().split("\\s+")) {
                if (word.isEmpty()) continue;
                while (word.length() > width) {
                    if (line.length() > 0) { out.add(line.toString()); line.setLength(0); }
                    out.add(word.substring(0, width));
                    word = word.substring(width);
                }
                if (line.length() > 0 && line.length() + 1 + word.length() > width) {
                    out.add(line.toString());
                    line.setLength(0);
                }
                if (line.length() > 0) line.append(' ');
                line.append(word);
            }
            out.add(line.toString());
        }
        // Drop blank lines at the ends (from a leading or trailing \n), keep ones in between.
        while (!out.isEmpty() && out.get(out.size() - 1).isEmpty()) out.remove(out.size() - 1);
        while (!out.isEmpty() && out.get(0).isEmpty()) out.remove(0);
        return out;
    }

}
