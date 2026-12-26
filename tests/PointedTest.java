package net.nosam08.enchantmaxxing.trims;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class PointedTest {

    @Test
    void enteringTheNextChoiceBeforeLeavingTheLastKeepsTheNext() {
        var pointed = new Pointed();
        assertEquals("picked", pointed.or("picked"));
        pointed.enter("second");
        pointed.enter("first");
        pointed.leave("second");
        assertEquals("first", pointed.or("picked"));
        pointed.leave("first");
        assertEquals("picked", pointed.or("picked"));
    }
}
