package net.tessel.fx.charts;

/** Which value axis a {@link ChartSeries} is plotted against. */
public enum YAxis {
    /** The axis on the left (the default). */
    PRIMARY,
    /** A second axis on the right with its own scale, for a series in other units (a percentage next to amounts). */
    SECONDARY
}
