package net.tessel.fx.charts;

/**
 * One data point of a {@link ChartSeries}. In a chart with {@link CartesianChart#getCategories() categories} {@code x} is the
 * index of the category (0, 1, 2, ...); otherwise it is a position on the numeric X axis.
 *
 * @param x the horizontal position
 * @param y the value
 */
public record ChartPoint(double x, double y) {
}
