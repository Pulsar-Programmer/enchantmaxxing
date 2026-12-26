import static org.junit.jupiter.api.Assertions.*;

import java.util.List;

import org.junit.jupiter.api.Test;
import net.nosam08.enchantmaxxing.notes.ItemNotes;
import net.nosam08.enchantmaxxing.notes.ItemNotesConfig;

/** Item notes: line wrapping in tooltips and the note color setting. */
class ItemNotesTest {

    private static void assertWraps(String note, int width, List<String> expected) {
        var lines = ItemNotes.wrap(note, width);
        assertEquals(expected, lines, note);
        for (var line : lines) assertTrue(line.length() <= width, "line fits: " + line);
    }

    @Test
    void shortNoteStaysOnOneLine() {
        assertWraps("short note", ItemNotes.WRAP_WIDTH, List.of("short note"));
    }

    @Test
    void wrapsBetweenWords() {
        assertWraps("one two three four", 9, List.of("one two", "three", "four"));
    }

    @Test
    void typedLineBreakStartsANewLine() {
        assertWraps("line one\\nline two", 40, List.of("line one", "line two"));
        assertWraps("a\\n\\nb", 40, List.of("a", "", "b"));
        assertWraps("\\nlead and trail\\n", 40, List.of("lead and trail"));
    }

    @Test
    void cutsAWordLongerThanTheWidth() {
        assertWraps("abcdefghijkl", 5, List.of("abcde", "fghij", "kl"));
        assertWraps("hi abcdefghijkl x", 5, List.of("hi", "abcde", "fghij", "kl x"));
    }

    @Test
    void collapsesExtraSpaces() {
        assertWraps("  spaced    out  ", 40, List.of("spaced out"));
    }

    @Test
    void noteColorDefaultsToLightAqua() {
        assertEquals(0x55FFFF, ItemNotesConfig.DEFAULT_NOTE_COLOR);
        assertEquals(0x55FFFF, ItemNotesConfig.noteColor.getRGB() & 0xFFFFFF);
    }
}
