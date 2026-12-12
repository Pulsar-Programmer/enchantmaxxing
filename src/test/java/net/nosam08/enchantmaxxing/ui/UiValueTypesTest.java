package net.nosam08.enchantmaxxing.ui;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class UiValueTypesTest {

    @Test
    void insetsFactoriesUseTopBottomLeftRightOrder() {
        assertEquals(new Insets(1, 2, 3, 4), Insets.of(1, 2, 3, 4));
        assertEquals(new Insets(5, 5, 5, 5), Insets.of(5));
        assertEquals(new Insets(7, 7, 3, 3), Insets.both(3, 7));
        assertEquals(new Insets(0, 0, 4, 4), Insets.horizontal(4));
        assertEquals(new Insets(4, 4, 0, 0), Insets.vertical(4));
        assertEquals(new Insets(2, 0, 0, 0), Insets.top(2));
        assertEquals(new Insets(0, 2, 0, 0), Insets.bottom(2));
        assertEquals(new Insets(0, 0, 2, 0), Insets.left(2));
        assertEquals(new Insets(0, 0, 0, 2), Insets.right(2));
        assertEquals(new Insets(0, 0, 0, 0), Insets.none());
        assertSame(Insets.none(), Insets.none());
    }

    @Test
    void insetsSums() {
        var i = Insets.of(1, 2, 3, 4);
        assertEquals(7, i.horizontal());
        assertEquals(3, i.vertical());
    }

    @Test
    void size() {
        assertEquals(new Size(3, 4), Size.of(3, 4));
        assertEquals(new Size(0, 0), Size.zero());
    }

    @Test
    void colorOfRgbIsOpaqueAndMasksInput() {
        assertEquals(0xFF123456, Color.ofRgb(0x123456).argb());
        assertEquals(0xFF123456, Color.ofRgb(0xAB123456).argb());
        assertEquals(0x80123456, Color.ofArgb(0x80123456).argb());
        assertEquals(0xFFFFFFFF, Color.WHITE.argb());
        assertEquals(0xFF000000, Color.BLACK.argb());
    }

    @Test
    void sizingInflate() {
        assertEquals(12, Sizing.fixed(12).inflate(500, () -> 99));
        assertEquals(30, Sizing.content().inflate(500, () -> 30));
        assertEquals(40, Sizing.content(5).inflate(500, () -> 30));
        assertEquals(200, Sizing.fill().inflate(200, () -> 0));
        assertEquals(50, Sizing.fill(25).inflate(200, () -> 0));
        assertEquals(100, Sizing.expand(50).inflate(200, () -> 0));
        assertEquals(200, Sizing.expand().inflate(200, () -> 0));
        // Rounds to the nearest pixel.
        assertEquals(33, Sizing.fill(33).inflate(101, () -> 0));
    }

    @Test
    void sizingKindChecks() {
        assertTrue(Sizing.content().isContent());
        assertFalse(Sizing.fixed(1).isContent());
        assertTrue(Sizing.expand().isExpand());
        assertFalse(Sizing.fill().isExpand());
    }

    @Test
    void positioning() {
        assertTrue(Positioning.layout().isLayout());
        assertSame(Positioning.layout(), Positioning.layout());
        var abs = Positioning.absolute(3, 4);
        assertEquals(Positioning.Type.ABSOLUTE, abs.type());
        assertEquals(3, abs.x());
        assertEquals(4, abs.y());
        assertFalse(abs.isLayout());
        var rel = Positioning.relative(50, 100);
        assertEquals(Positioning.Type.RELATIVE, rel.type());
        assertFalse(rel.isLayout());
    }
}
