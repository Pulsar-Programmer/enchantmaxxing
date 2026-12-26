package net.nosam08.enchantmaxxing.aom.graph;

/**
 * Which step is highlighted in the graph menu. The graph and the steps table each set their own
 * field while the mouse is over one of their steps, and both draw whichever step is lit, so pointing
 * at a step in either place lights it up in both.
 */
final class StepFocus {
    /** Step under the mouse in the graph, or 0. */
    int graph_step;
    /** Step row under the mouse in the table, or 0. */
    int table_step;

    /** The step to highlight, or 0 for none. */
    int step() {
        return this.table_step != 0 ? this.table_step : this.graph_step;
    }
}
