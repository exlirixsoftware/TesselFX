package net.tessel.fx.charts;

/** How a {@link ChartSeries} is drawn. Series of different types can share one {@link CartesianChart}. */
public enum SeriesType {
    /** Points joined by a line. */
    LINE,
    /** A line with the area below it filled; areas can be stacked. */
    AREA,
    /** Bars from zero; bars are grouped side by side or stacked. */
    BAR,
    /** Separate dots. */
    SCATTER
}
