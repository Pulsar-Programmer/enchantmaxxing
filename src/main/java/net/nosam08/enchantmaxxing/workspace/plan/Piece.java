package net.nosam08.enchantmaxxing.workspace.plan;

/**
 * One thing that goes into an anvil plan as a sacrifice: a book (or a piece of gear) you already
 * own, or a fresh book you still have to get. No Minecraft types here, so the planner can be
 * tested on its own.
 *
 * @param id          a stable label for the piece, such as the enchantment id or a workspace slot
 * @param pwp         its prior work penalty (vanilla's repair cost: 0, 1, 3, 7, 15, ...)
 * @param enchantCost the levels its enchantments add when it is the sacrifice in an anvil
 */
public record Piece(String id, int pwp, int enchantCost) {

    public Piece {
        if (pwp < 0) throw new IllegalArgumentException("pwp must be >= 0");
        if (enchantCost < 0) throw new IllegalArgumentException("enchantCost must be >= 0");
    }

    /** A fresh book straight from a source, which carries no work penalty. */
    public static Piece fresh(String id, int enchantCost) {
        return new Piece(id, 0, enchantCost);
    }
}
