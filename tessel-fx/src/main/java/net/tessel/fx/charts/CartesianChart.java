package net.tessel.fx.charts;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.function.Function;
import javafx.beans.Observable;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.geometry.Orientation;
import javafx.geometry.VPos;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;
import javafx.scene.text.Font;
import javafx.scene.text.TextAlignment;
import net.tessel.fx.Fonts;
import net.tessel.fx.Palette;
import net.tessel.fx.Tessel;

/**
 * Line, area, bar and scatter series on shared axes. Series of different types can be mixed, bars can be grouped or
 * stacked, areas can be stacked, lines can be smoothed. Hovering shows a guide line and a tooltip with the values at that
 * position; clicking a legend entry hides or shows its series. Colors come from the theme and follow it.
 *
 * <pre>{@code
 * CartesianChart chart = new CartesianChart();
 * chart.setTitle("Revenue");
 * chart.getCategories().addAll("Jan", "Feb", "Mar", "Apr");                 // a category axis; without categories X is numeric
 * chart.getSeries().add(new ChartSeries("2025", SeriesType.BAR, 12, 19, 8, 24));
 * chart.getSeries().add(new ChartSeries("Target", SeriesType.LINE, 15, 15, 18, 20));
 * chart.setYFormatter(v -> "$" + v.intValue() + "k");
 * }</pre>
 *
 * <p>The chart draws on a canvas, so it handles thousands of points; every property redraws it.
 */
public class CartesianChart extends ChartFrame {

    private static final double MARKER_LIMIT = 40;

    private final ObservableList<ChartSeries> series =
            FXCollections.observableArrayList(s -> new Observable[] {s.revisionProperty()});
    private final ObservableList<String> categories = FXCollections.observableArrayList();
    private final BooleanProperty stacked = new SimpleBooleanProperty(false);
    private final BooleanProperty smooth = new SimpleBooleanProperty(false);
    private final BooleanProperty showMarkers = new SimpleBooleanProperty(true);
    private final BooleanProperty showGrid = new SimpleBooleanProperty(true);
    private final BooleanProperty showVerticalGrid = new SimpleBooleanProperty(false);
    private final BooleanProperty showValueLabels = new SimpleBooleanProperty(false);
    private final BooleanProperty tooltipsEnabled = new SimpleBooleanProperty(true);
    private final DoubleProperty yMin = new SimpleDoubleProperty(Double.NaN);
    private final DoubleProperty yMax = new SimpleDoubleProperty(Double.NaN);
    private final DoubleProperty xMin = new SimpleDoubleProperty(Double.NaN);
    private final DoubleProperty xMax = new SimpleDoubleProperty(Double.NaN);
    private final StringProperty xTitle = new SimpleStringProperty("");
    private final StringProperty yTitle = new SimpleStringProperty("");
    private final ObjectProperty<Function<Double, String>> xFormatter = new SimpleObjectProperty<>();
    private final ObjectProperty<Function<Double, String>> yFormatter = new SimpleObjectProperty<>();
    private final ObjectProperty<Orientation> orientation = new SimpleObjectProperty<>(Orientation.VERTICAL);
    private final BooleanProperty timeAxis = new SimpleBooleanProperty(false);
    private final ObjectProperty<ZoneId> timeZone = new SimpleObjectProperty<>(ZoneId.systemDefault());
    private final StringProperty y2Title = new SimpleStringProperty("");
    private final DoubleProperty y2Min = new SimpleDoubleProperty(Double.NaN);
    private final DoubleProperty y2Max = new SimpleDoubleProperty(Double.NaN);
    private final ObjectProperty<Function<Double, String>> y2Formatter = new SimpleObjectProperty<>();

    private final Plot plot;

    public CartesianChart() {
        this(new Plot());
    }

    private CartesianChart(Plot plot) {
        super(plot, LegendPosition.BOTTOM);
        this.plot = plot;
        plot.chart = this;
        getStyleClass().add("tsl-cartesian-chart");
        series.addListener((ListChangeListener<ChartSeries>) c -> invalidate());
        categories.addListener((ListChangeListener<String>) c -> invalidate());
        for (Observable o : new Observable[] {stacked, smooth, showMarkers, showGrid, showVerticalGrid, showValueLabels,
                yMin, yMax, xMin, xMax, xTitle, yTitle, xFormatter, yFormatter, orientation, timeAxis, timeZone,
                y2Title, y2Min, y2Max, y2Formatter}) {
            o.addListener(x -> invalidate());
        }
        plot.setOnMouseMoved(e -> plot.hover(e.getX(), e.getY()));
        plot.setOnMouseDragged(e -> plot.hover(e.getX(), e.getY()));
        plot.setOnMouseExited(e -> plot.clearHover());
    }

    @Override
    List<LegendEntry> legendEntries() {
        List<LegendEntry> entries = new ArrayList<>();
        for (int i = 0; i < series.size(); i++) {
            ChartSeries s = series.get(i);
            final int index = i;
            entries.add(new LegendEntry(s.getName().isEmpty() ? "Series " + (i + 1) : s.getName(),
                    () -> colorOf(s, index, Tessel.palette()), s::isVisible, s::setVisible, null));
        }
        return entries;
    }

    private static Color colorOf(ChartSeries s, int index, Palette p) {
        return s.getColor() != null ? s.getColor() : p.series[index % p.series.length];
    }

    // ------------------------------------------------------------------ properties

    /** The series, drawn in this order (also the legend order, and the order of the theme colors). */
    public final ObservableList<ChartSeries> getSeries() {
        return series;
    }

    /**
     * The names of the X positions. With categories the X axis lists them and a point's {@code x} is its index; without them
     * the X axis is numeric.
     */
    public final ObservableList<String> getCategories() {
        return categories;
    }

    /** True to stack bar series on top of each other, and area series too, instead of side by side / overlapping. */
    public final boolean isStacked() {
        return stacked.get();
    }

    public final void setStacked(boolean stacked) {
        this.stacked.set(stacked);
    }

    public final BooleanProperty stackedProperty() {
        return stacked;
    }

    /** True to draw lines and areas as smooth curves (they never overshoot the data). */
    public final boolean isSmooth() {
        return smooth.get();
    }

    public final void setSmooth(boolean smooth) {
        this.smooth.set(smooth);
    }

    public final BooleanProperty smoothProperty() {
        return smooth;
    }

    /** True (the default) to mark the points of lines and areas, as long as there are not too many. */
    public final boolean isShowMarkers() {
        return showMarkers.get();
    }

    public final void setShowMarkers(boolean showMarkers) {
        this.showMarkers.set(showMarkers);
    }

    public final BooleanProperty showMarkersProperty() {
        return showMarkers;
    }

    /** Horizontal grid lines (default true). */
    public final boolean isShowGrid() {
        return showGrid.get();
    }

    public final void setShowGrid(boolean showGrid) {
        this.showGrid.set(showGrid);
    }

    public final BooleanProperty showGridProperty() {
        return showGrid;
    }

    /** Vertical grid lines (default false). */
    public final boolean isShowVerticalGrid() {
        return showVerticalGrid.get();
    }

    public final void setShowVerticalGrid(boolean show) {
        this.showVerticalGrid.set(show);
    }

    public final BooleanProperty showVerticalGridProperty() {
        return showVerticalGrid;
    }

    /** Writes the value above each bar (not for stacked bars). */
    public final boolean isShowValueLabels() {
        return showValueLabels.get();
    }

    public final void setShowValueLabels(boolean show) {
        this.showValueLabels.set(show);
    }

    public final BooleanProperty showValueLabelsProperty() {
        return showValueLabels;
    }

    /** True (the default) to show the guide line and tooltip while the pointer is over the chart. */
    public final boolean isTooltipsEnabled() {
        return tooltipsEnabled.get();
    }

    public final void setTooltipsEnabled(boolean enabled) {
        this.tooltipsEnabled.set(enabled);
    }

    public final BooleanProperty tooltipsEnabledProperty() {
        return tooltipsEnabled;
    }

    /** A fixed lower end of the value axis, or NaN (the default) to fit the data. */
    public final double getYMin() {
        return yMin.get();
    }

    public final void setYMin(double min) {
        yMin.set(min);
    }

    public final DoubleProperty yMinProperty() {
        return yMin;
    }

    /** A fixed upper end of the value axis, or NaN (the default) to fit the data. */
    public final double getYMax() {
        return yMax.get();
    }

    public final void setYMax(double max) {
        yMax.set(max);
    }

    public final DoubleProperty yMaxProperty() {
        return yMax;
    }

    /** A fixed lower end of a numeric X axis, or NaN. */
    public final double getXMin() {
        return xMin.get();
    }

    public final void setXMin(double min) {
        xMin.set(min);
    }

    public final DoubleProperty xMinProperty() {
        return xMin;
    }

    /** A fixed upper end of a numeric X axis, or NaN. */
    public final double getXMax() {
        return xMax.get();
    }

    public final void setXMax(double max) {
        xMax.set(max);
    }

    public final DoubleProperty xMaxProperty() {
        return xMax;
    }

    public final String getXTitle() {
        return xTitle.get();
    }

    public final void setXTitle(String title) {
        xTitle.set(title == null ? "" : title);
    }

    public final StringProperty xTitleProperty() {
        return xTitle;
    }

    public final String getYTitle() {
        return yTitle.get();
    }

    public final void setYTitle(String title) {
        yTitle.set(title == null ? "" : title);
    }

    public final StringProperty yTitleProperty() {
        return yTitle;
    }

    /** Writes the numbers of a numeric X axis and the title of the tooltip; null for the default. */
    public final Function<Double, String> getXFormatter() {
        return xFormatter.get();
    }

    public final void setXFormatter(Function<Double, String> formatter) {
        xFormatter.set(formatter);
    }

    public final ObjectProperty<Function<Double, String>> xFormatterProperty() {
        return xFormatter;
    }

    /** Writes the numbers of the value axis and the tooltip; null for the default (1,234 and 12K). */
    public final Function<Double, String> getYFormatter() {
        return yFormatter.get();
    }

    public final void setYFormatter(Function<Double, String> formatter) {
        yFormatter.set(formatter);
    }

    public final ObjectProperty<Function<Double, String>> yFormatterProperty() {
        return yFormatter;
    }

    /**
     * {@link Orientation#HORIZONTAL} draws the {@link SeriesType#BAR} bar series as horizontal bars, one row per category,
     * the first category at the top, and the values along the bottom. It needs {@link #getCategories() categories}; other
     * series types are not drawn, and only the primary value axis is used. {@link #getXTitle()} then names the categories and
     * {@link #getYTitle()} the values. The default is {@link Orientation#VERTICAL}.
     */
    public final Orientation getOrientation() {
        return orientation.get();
    }

    public final void setOrientation(Orientation orientation) {
        this.orientation.set(orientation == null ? Orientation.VERTICAL : orientation);
    }

    public final ObjectProperty<Orientation> orientationProperty() {
        return orientation;
    }

    /**
     * True to read the X values as epoch milliseconds ({@code Instant.toEpochMilli()}; {@link ChartSeries#add(java.time.Instant, double)}
     * does it for you) and draw a time axis: ticks on whole seconds, minutes, hours, days, weeks (Mondays), months or years,
     * whichever fits, in the {@link #getTimeZone() time zone}. Ignored when there are categories.
     */
    public final boolean isTimeAxis() {
        return timeAxis.get();
    }

    public final void setTimeAxis(boolean timeAxis) {
        this.timeAxis.set(timeAxis);
    }

    public final BooleanProperty timeAxisProperty() {
        return timeAxis;
    }

    /** The zone the time axis is written in (default: the system's). */
    public final ZoneId getTimeZone() {
        return timeZone.get();
    }

    public final void setTimeZone(ZoneId zone) {
        this.timeZone.set(zone == null ? ZoneId.systemDefault() : zone);
    }

    public final ObjectProperty<ZoneId> timeZoneProperty() {
        return timeZone;
    }

    /** The title of the secondary value axis on the right (see {@link ChartSeries#setAxis(YAxis)}). */
    public final String getY2Title() {
        return y2Title.get();
    }

    public final void setY2Title(String title) {
        y2Title.set(title == null ? "" : title);
    }

    public final StringProperty y2TitleProperty() {
        return y2Title;
    }

    /** A fixed lower end of the secondary value axis, or NaN to fit the data. */
    public final double getY2Min() {
        return y2Min.get();
    }

    public final void setY2Min(double min) {
        y2Min.set(min);
    }

    public final DoubleProperty y2MinProperty() {
        return y2Min;
    }

    /** A fixed upper end of the secondary value axis, or NaN to fit the data. */
    public final double getY2Max() {
        return y2Max.get();
    }

    public final void setY2Max(double max) {
        y2Max.set(max);
    }

    public final DoubleProperty y2MaxProperty() {
        return y2Max;
    }

    /** Writes the numbers of the secondary value axis and of its series in the tooltip; null for the default. */
    public final Function<Double, String> getY2Formatter() {
        return y2Formatter.get();
    }

    public final void setY2Formatter(Function<Double, String> formatter) {
        y2Formatter.set(formatter);
    }

    public final ObjectProperty<Function<Double, String>> y2FormatterProperty() {
        return y2Formatter;
    }

    // ------------------------------------------------------------------ drawing

    /** One visible series, prepared for drawing: sorted points and, for stacks, where each segment starts. */
    private static final class Item {
        final ChartSeries series;
        final SeriesType type;
        final Color color;
        final String name;
        /** 0 for the primary value axis, 1 for the secondary one. */
        final int axis;
        final double[] xs;
        final double[] tops;
        final double[] bases;

        Item(ChartSeries series, Color color, String name, int axis, double[] xs, double[] tops, double[] bases) {
            this.series = series;
            this.type = series.getType();
            this.color = color;
            this.name = name;
            this.axis = axis;
            this.xs = xs;
            this.tops = tops;
            this.bases = bases;
        }

        int indexOf(double x) {
            for (int i = 0; i < xs.length; i++) {
                if (xs[i] == x) {
                    return i;
                }
            }
            return -1;
        }
    }

    /** Where things were drawn, kept for hit testing. */
    private static final class Geometry {
        double left;
        double right;
        double top;
        double bottom;
        double x0;
        double x1;
        /** The value range of each value axis. */
        final double[] lo = new double[2];
        final double[] hi = new double[2];
        boolean horizontal;
        double bandPx;
        double step;
        double[] keys;
        List<Item> items;
        ChartMath.TimeScale timeScale;

        /** Horizontal position of an X value (vertical charts). */
        double sx(double x) {
            return left + (x - x0) / (x1 - x0) * (right - left);
        }

        /** Vertical position of a value on a value axis (vertical charts). */
        double sy(double y, int axis) {
            return bottom - (y - lo[axis]) / (hi[axis] - lo[axis]) * (bottom - top);
        }

        /** Vertical position of a category (horizontal charts): the first category is at the top. */
        double cat(double x) {
            return top + (x - x0) / (x1 - x0) * (bottom - top);
        }

        /** Horizontal position of a value (horizontal charts). */
        double val(double v) {
            return left + (v - lo[0]) / (hi[0] - lo[0]) * (right - left);
        }

        /** Where bars and areas start: zero, or the nearest end of the axis when zero is not shown. */
        double base(int axis) {
            return ChartMath.clamp(0, lo[axis], hi[axis]);
        }
    }

    private List<Item> buildItems(Palette p, boolean horizontal) {
        List<Item> items = new ArrayList<>();
        boolean anyPrimary = false;
        boolean anySecondary = false;
        for (ChartSeries s : series) {
            if (s.isVisible() && !s.getPoints().isEmpty()) {
                if (s.getAxis() == YAxis.SECONDARY) {
                    anySecondary = true;
                } else {
                    anyPrimary = true;
                }
            }
        }
        // a secondary axis only makes sense next to a primary one; horizontal charts have one value axis
        boolean useSecondary = !horizontal && anyPrimary && anySecondary;
        List<Map<Double, double[]>> barStacks = List.of(new HashMap<>(), new HashMap<>());
        List<Map<Double, double[]>> areaStacks = List.of(new HashMap<>(), new HashMap<>());
        for (int index = 0; index < series.size(); index++) {
            ChartSeries s = series.get(index);
            if (!s.isVisible() || s.getPoints().isEmpty()) {
                continue;
            }
            SeriesType type = s.getType();
            if (horizontal && type != SeriesType.BAR) {
                continue;
            }
            int axis = useSecondary && s.getAxis() == YAxis.SECONDARY ? 1 : 0;
            ChartPoint[] pts = s.getPoints().toArray(new ChartPoint[0]);
            Arrays.sort(pts, (a, b) -> Double.compare(a.x(), b.x()));
            int n = pts.length;
            double[] xs = new double[n];
            double[] tops = new double[n];
            double[] bases = new double[n];
            for (int i = 0; i < n; i++) {
                xs[i] = pts[i].x();
                double v = pts[i].y();
                if (Double.isNaN(v) || Double.isInfinite(v)) {
                    v = 0;
                }
                if (stacked.get() && type == SeriesType.BAR) {
                    double[] st = barStacks.get(axis).computeIfAbsent(xs[i], k -> new double[2]);
                    int k = v >= 0 ? 0 : 1;
                    bases[i] = st[k];
                    tops[i] = st[k] + v;
                    st[k] = tops[i];
                } else if (stacked.get() && type == SeriesType.AREA) {
                    double[] st = areaStacks.get(axis).computeIfAbsent(xs[i], k -> new double[2]);
                    bases[i] = st[0];
                    tops[i] = st[0] + v;
                    st[0] = tops[i];
                } else {
                    bases[i] = 0;
                    tops[i] = v;
                }
            }
            String name = s.getName().isEmpty() ? "Series " + (index + 1) : s.getName();
            items.add(new Item(s, colorOf(s, index, p), name, axis, xs, tops, bases));
        }
        return items;
    }

    private String formatY(double v, double step, double max, int axis) {
        Function<Double, String> f = axis == 1 ? y2Formatter.get() : yFormatter.get();
        return f != null ? f.apply(v) : ChartMath.tick(v, step, max);
    }

    private String formatYValue(double v, int axis) {
        Function<Double, String> f = axis == 1 ? y2Formatter.get() : yFormatter.get();
        return f != null ? f.apply(v) : ChartMath.number(v, 2);
    }

    private String formatX(double v, double step) {
        Function<Double, String> f = xFormatter.get();
        return f != null ? f.apply(v) : ChartMath.number(v, Math.max(ChartMath.decimals(step), step > 0 ? 0 : 2));
    }

    /** The chart's drawing surface. */
    private static final class Plot extends PlotRegion {
        CartesianChart chart;
        private Geometry geometry;
        private double hoverKey = Double.NaN;
        private double mouseX;
        private double mouseY;

        void hover(double x, double y) {
            flush();
            Geometry g = geometry;
            if (g == null || !chart.tooltipsEnabled.get() || x < g.left - 1 || x > g.right + 1 || y < g.top - 4 || y > g.bottom + 4) {
                clearHover();
                return;
            }
            double xv = g.horizontal
                    ? g.x0 + (y - g.top) / (g.bottom - g.top) * (g.x1 - g.x0)
                    : g.x0 + (x - g.left) / (g.right - g.left) * (g.x1 - g.x0);
            double best = Double.NaN;
            for (double k : g.keys) {
                if (Double.isNaN(best) || Math.abs(k - xv) < Math.abs(best - xv)) {
                    best = k;
                }
            }
            if (Double.isNaN(best)) {
                clearHover();
                return;
            }
            mouseX = x;
            mouseY = y;
            boolean changed = best != hoverKey;
            hoverKey = best;
            if (changed) {
                paint();
            }
            List<ChartTooltip.Row> rows = new ArrayList<>();
            double total = 0;
            int count = 0;
            boolean[] axisUsed = new boolean[2];
            for (Item it : g.items) {
                int i = it.indexOf(best);
                if (i >= 0) {
                    double v = it.tops[i] - it.bases[i];
                    rows.add(new ChartTooltip.Row(it.color, it.name, chart.formatYValue(v, it.axis)));
                    total += v;
                    count++;
                    axisUsed[it.axis] = true;
                }
            }
            if (rows.isEmpty()) {
                clearHover();
                return;
            }
            // a total only makes sense for values in the same unit, so not across two value axes
            if (chart.stacked.get() && count > 1 && !(axisUsed[0] && axisUsed[1])) {
                rows.add(new ChartTooltip.Row(null, "Total", chart.formatYValue(total, 0)));
            }
            String title;
            if (!chart.categories.isEmpty()) {
                int ci = (int) Math.round(best);
                title = ci >= 0 && ci < chart.categories.size() ? chart.categories.get(ci) : chart.formatX(best, 1);
            } else if (g.timeScale != null && chart.xFormatter.get() == null) {
                title = ChartMath.timeDetail(best, g.timeScale, chart.timeZone.get());
            } else {
                title = chart.formatX(best, g.step);
            }
            showTooltip(title, rows, mouseX, mouseY);
        }

        void clearHover() {
            if (!Double.isNaN(hoverKey)) {
                hoverKey = Double.NaN;
                paint();
            }
            hideTooltip();
        }

        @Override
        void draw(GraphicsContext gc, double w, double h, Palette p, double prog) {
            CartesianChart c = chart;
            if (c == null) {
                return;
            }
            boolean horizontal = c.orientation.get() == Orientation.HORIZONTAL && !c.categories.isEmpty();
            List<Item> items = c.buildItems(p, horizontal);
            if (items.isEmpty()) {
                geometry = null;
                gc.setFill(p.textTertiary);
                gc.setFont(Fonts.regular(13));
                gc.setTextAlign(TextAlignment.CENTER);
                gc.setTextBaseline(VPos.CENTER);
                gc.fillText(horizontal && !c.series.isEmpty() ? "Horizontal charts draw bar series" : "No data", w / 2, h / 2);
                return;
            }
            if (horizontal) {
                drawHorizontal(gc, w, h, p, prog, items);
                return;
            }
            boolean categorical = !c.categories.isEmpty();
            boolean time = !categorical && c.timeAxis.get();
            int cats = c.categories.size();
            Font font = Fonts.regular(12);

            // --- value ranges, one per value axis
            double[] dmin = {Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY};
            double[] dmax = {Double.NEGATIVE_INFINITY, Double.NEGATIVE_INFINITY};
            boolean hasBars = false;
            boolean hasSecondary = false;
            for (Item it : items) {
                hasBars |= it.type == SeriesType.BAR;
                hasSecondary |= it.axis == 1;
                for (int i = 0; i < it.xs.length; i++) {
                    dmin[it.axis] = Math.min(dmin[it.axis], Math.min(it.tops[i], it.bases[i]));
                    dmax[it.axis] = Math.max(dmax[it.axis], Math.max(it.tops[i], it.bases[i]));
                }
            }

            // --- margins that depend on the text, then the scales
            String xt = c.xTitle.get();
            String yt = c.yTitle.get();
            String y2t = c.y2Title.get();
            double top = 10 + (c.showValueLabels.get() && hasBars ? 14 : 0);
            double bottomMargin = 8 + 16 + (xt.isEmpty() ? 0 : 18);
            double plotBottom = h - bottomMargin;
            int maxTicks = (int) ChartMath.clamp((plotBottom - top) / 44 + 1, 3, 9);
            ChartMath.Scale ys = ChartMath.niceScale(dmin[0], dmax[0], maxTicks, c.yMin.get(), c.yMax.get());
            ChartMath.Scale ys2 = hasSecondary
                    ? ChartMath.niceScale(dmin[1], dmax[1], ys.ticks.size(), c.y2Min.get(), c.y2Max.get()) : null;
            double maxLabel = 0;
            List<String> yLabels = new ArrayList<>();
            for (double t : ys.ticks) {
                String s = c.formatY(t, ys.step, ys.max, 0);
                yLabels.add(s);
                maxLabel = Math.max(maxLabel, ChartMath.textWidth(s, font));
            }
            double maxLabel2 = 0;
            List<String> y2Labels = new ArrayList<>();
            if (ys2 != null) {
                for (double t : ys2.ticks) {
                    String s = c.formatY(t, ys2.step, ys2.max, 1);
                    y2Labels.add(s);
                    maxLabel2 = Math.max(maxLabel2, ChartMath.textWidth(s, font));
                }
            }
            double left = 8 + (yt.isEmpty() ? 0 : 18) + maxLabel + 10;
            double right = w - 16 - (ys2 != null ? maxLabel2 + 10 + (y2t.isEmpty() ? 0 : 18) : 0);
            if (right - left < 24 || plotBottom - top < 24) {
                geometry = null;
                return;
            }

            // --- horizontal range
            double x0;
            double x1;
            double bandPx;
            TreeSet<Double> distinct = new TreeSet<>();
            for (Item it : items) {
                for (double x : it.xs) {
                    distinct.add(x);
                }
            }
            double spacing = 1;
            if (distinct.size() > 1) {
                spacing = Double.POSITIVE_INFINITY;
                Double prev = null;
                for (double x : distinct) {
                    if (prev != null && x - prev > 1e-12) {
                        spacing = Math.min(spacing, x - prev);
                    }
                    prev = x;
                }
                if (Double.isInfinite(spacing)) {
                    spacing = 1;
                }
            }
            if (categorical) {
                x0 = -0.5;
                x1 = cats - 0.5;
                bandPx = (right - left) / Math.max(1, cats);
            } else {
                double minX = distinct.first();
                double maxX = distinct.last();
                if (!Double.isNaN(c.xMin.get())) {
                    minX = c.xMin.get();
                }
                if (!Double.isNaN(c.xMax.get())) {
                    maxX = c.xMax.get();
                }
                if (hasBars) {
                    x0 = minX - spacing / 2;
                    x1 = maxX + spacing / 2;
                } else if (maxX > minX) {
                    x0 = minX;
                    x1 = maxX;
                } else {
                    x0 = minX - 1;
                    x1 = maxX + 1;
                }
                bandPx = spacing / (x1 - x0) * (right - left);
            }
            double[] keys = new double[distinct.size()];
            int ki = 0;
            for (double x : distinct) {
                keys[ki++] = x;
            }

            Geometry g = new Geometry();
            g.left = left;
            g.right = right;
            g.top = top;
            g.bottom = plotBottom;
            g.x0 = x0;
            g.x1 = x1;
            g.lo[0] = ys.min;
            g.hi[0] = ys.max;
            if (ys2 != null) {
                g.lo[1] = ys2.min;
                g.hi[1] = ys2.max;
            }
            g.bandPx = bandPx;
            g.keys = keys;
            g.items = items;
            ChartMath.Scale xs = null;
            if (time) {
                g.timeScale = ChartMath.timeScale(x0, x1, (int) ChartMath.clamp((right - left) / 100, 2, 10), c.timeZone.get());
                g.step = 1;
            } else {
                xs = ChartMath.niceScale(x0, x1, (int) Math.max(2, (right - left) / 90), Double.NaN, Double.NaN);
                g.step = categorical ? 1 : xs.step;
            }
            geometry = g;

            drawAxes(gc, g, p, font, ys, yLabels, ys2, y2Labels, xs, categorical, cats, xt, yt, y2t, w, h);

            // hover band behind bars
            if (hasBars && !Double.isNaN(hoverKey)) {
                double cx = g.sx(hoverKey);
                gc.setFill(p.controlHover);
                gc.fillRoundRect(cx - bandPx / 2, top, bandPx, plotBottom - top, 6, 6);
            }

            // bars, areas, lines, scatter: in this order so lines stay on top
            int barCount = 0;
            boolean[] barAxis = new boolean[2];
            for (Item it : items) {
                if (it.type == SeriesType.BAR) {
                    barCount++;
                    barAxis[it.axis] = true;
                }
            }
            boolean stack = c.stacked.get();
            int slots = stack ? (barAxis[0] ? 1 : 0) + (barAxis[1] ? 1 : 0) : barCount;
            for (Item it : items) {
                if (it.type == SeriesType.AREA) {
                    drawArea(gc, g, it, p, prog);
                }
            }
            int slot = 0;
            for (Item it : items) {
                if (it.type == SeriesType.BAR) {
                    int mySlot = stack ? (it.axis == 1 && barAxis[0] ? 1 : 0) : slot;
                    drawBars(gc, g, it, p, prog, mySlot, slots, font);
                    slot++;
                }
            }
            for (Item it : items) {
                if (it.type == SeriesType.LINE || it.type == SeriesType.AREA) {
                    drawLine(gc, g, it, p, prog);
                }
            }
            for (Item it : items) {
                if (it.type == SeriesType.SCATTER) {
                    drawScatter(gc, g, it, p, prog);
                }
            }

            // hover guide and highlighted points
            if (!Double.isNaN(hoverKey)) {
                double cx = g.sx(hoverKey);
                if (!hasBars) {
                    gc.setStroke(p.borderStrong);
                    gc.setLineWidth(1);
                    gc.strokeLine(Math.round(cx) + 0.5, top, Math.round(cx) + 0.5, plotBottom);
                }
                for (Item it : items) {
                    int i = it.indexOf(hoverKey);
                    if (i >= 0 && it.type != SeriesType.BAR) {
                        double cy = g.sy(it.tops[i], it.axis);
                        gc.setFill(it.color);
                        gc.setStroke(p.surface);
                        gc.setLineWidth(2);
                        gc.fillOval(cx - 5, cy - 5, 10, 10);
                        gc.strokeOval(cx - 5, cy - 5, 10, 10);
                    }
                }
            }
        }

        private void drawAxes(GraphicsContext gc, Geometry g, Palette p, Font font, ChartMath.Scale ys, List<String> yLabels,
                ChartMath.Scale ys2, List<String> y2Labels, ChartMath.Scale xs, boolean categorical, int cats, String xt,
                String yt, String y2t, double w, double h) {
            CartesianChart c = chart;
            gc.setFont(font);
            gc.setLineWidth(1);
            gc.setTextBaseline(VPos.CENTER);
            gc.setTextAlign(TextAlignment.RIGHT);
            for (int i = 0; i < ys.ticks.size(); i++) {
                double y = Math.round(g.sy(ys.ticks.get(i), 0)) + 0.5;
                if (c.showGrid.get()) {
                    gc.setStroke(p.border);
                    gc.strokeLine(g.left, y, g.right, y);
                }
                gc.setFill(p.textSecondary);
                gc.fillText(yLabels.get(i), g.left - 8, y);
            }
            if (ys2 != null) {
                gc.setTextAlign(TextAlignment.LEFT);
                gc.setFill(p.textSecondary);
                for (int i = 0; i < ys2.ticks.size(); i++) {
                    gc.fillText(y2Labels.get(i), g.right + 8, Math.round(g.sy(ys2.ticks.get(i), 1)) + 0.5);
                }
            }
            if (ys.min < 0 && ys.max > 0) {
                double zy = Math.round(g.sy(0, 0)) + 0.5;
                gc.setStroke(p.borderStrong);
                gc.strokeLine(g.left, zy, g.right, zy);
            } else {
                double by = Math.round(g.bottom) + 0.5;
                gc.setStroke(p.border);
                gc.strokeLine(g.left, by, g.right, by);
            }

            gc.setTextAlign(TextAlignment.CENTER);
            gc.setTextBaseline(VPos.TOP);
            double labelY = g.bottom + 8;
            if (categorical) {
                double widest = 0;
                for (String s : c.categories) {
                    widest = Math.max(widest, ChartMath.textWidth(s, font));
                }
                double bandWidth = (g.right - g.left) / Math.max(1, cats);
                int every = (int) Math.max(1, Math.ceil((widest + 12) / bandWidth));
                for (int i = 0; i < cats; i += every) {
                    double x = g.sx(i);
                    if (c.showVerticalGrid.get()) {
                        gc.setStroke(p.border);
                        gc.strokeLine(Math.round(x) + 0.5, g.top, Math.round(x) + 0.5, g.bottom);
                    }
                    gc.setFill(p.textSecondary);
                    gc.fillText(c.categories.get(i), x, labelY);
                }
            } else if (g.timeScale != null) {
                Function<Double, String> custom = c.xFormatter.get();
                for (double t : g.timeScale.ticks) {
                    if (t < g.x0 - 1 || t > g.x1 + 1) {
                        continue;
                    }
                    double x = g.sx(t);
                    if (c.showVerticalGrid.get()) {
                        gc.setStroke(p.border);
                        gc.strokeLine(Math.round(x) + 0.5, g.top, Math.round(x) + 0.5, g.bottom);
                    }
                    gc.setFill(p.textSecondary);
                    gc.fillText(custom != null ? custom.apply(t) : ChartMath.timeTick(t, g.timeScale, c.timeZone.get()), x, labelY);
                }
            } else {
                for (double t : xs.ticks) {
                    if (t < g.x0 - 1e-9 || t > g.x1 + 1e-9) {
                        continue;
                    }
                    double x = g.sx(t);
                    if (c.showVerticalGrid.get()) {
                        gc.setStroke(p.border);
                        gc.strokeLine(Math.round(x) + 0.5, g.top, Math.round(x) + 0.5, g.bottom);
                    }
                    gc.setFill(p.textSecondary);
                    gc.fillText(c.formatX(t, xs.step), x, labelY);
                }
            }

            gc.setFill(p.textTertiary);
            if (!xt.isEmpty()) {
                gc.setTextAlign(TextAlignment.CENTER);
                gc.setTextBaseline(VPos.BOTTOM);
                gc.fillText(xt, (g.left + g.right) / 2, h - 4);
            }
            if (!yt.isEmpty()) {
                gc.save();
                gc.translate(12, (g.top + g.bottom) / 2);
                gc.rotate(-90);
                gc.setTextAlign(TextAlignment.CENTER);
                gc.setTextBaseline(VPos.CENTER);
                gc.fillText(yt, 0, 0);
                gc.restore();
            }
            if (!y2t.isEmpty() && ys2 != null) {
                gc.save();
                gc.translate(w - 12, (g.top + g.bottom) / 2);
                gc.rotate(90);
                gc.setTextAlign(TextAlignment.CENTER);
                gc.setTextBaseline(VPos.CENTER);
                gc.fillText(y2t, 0, 0);
                gc.restore();
            }
        }

        /** Screen coordinates of an item's tops (or bases), with the grow-in applied. */
        private double[][] screen(Geometry g, Item it, double prog, boolean bases) {
            int n = it.xs.length;
            double[] px = new double[n];
            double[] py = new double[n];
            double animBase = g.base(it.axis);
            for (int i = 0; i < n; i++) {
                double v = bases ? it.bases[i] : it.tops[i];
                px[i] = g.sx(it.xs[i]);
                py[i] = g.sy(animBase + (v - animBase) * prog, it.axis);
            }
            return new double[][] {px, py};
        }

        /** Adds the path through the points; {@code join} continues the current path instead of starting a new one. */
        private void trace(GraphicsContext gc, double[] px, double[] py, boolean smooth, boolean join) {
            int n = px.length;
            if (n == 0) {
                return;
            }
            if (join) {
                gc.lineTo(px[0], py[0]);
            } else {
                gc.moveTo(px[0], py[0]);
            }
            if (smooth && n > 2) {
                double[] m = ChartMath.monotoneSlopes(px, py);
                for (int i = 0; i < n - 1; i++) {
                    double dx = (px[i + 1] - px[i]) / 3;
                    gc.bezierCurveTo(px[i] + dx, py[i] + dx * m[i], px[i + 1] - dx, py[i + 1] - dx * m[i + 1], px[i + 1], py[i + 1]);
                }
            } else {
                for (int i = 1; i < n; i++) {
                    gc.lineTo(px[i], py[i]);
                }
            }
        }

        private void drawArea(GraphicsContext gc, Geometry g, Item it, Palette p, double prog) {
            double[][] top = screen(g, it, prog, false);
            double[][] base = screen(g, it, prog, true);
            int n = it.xs.length;
            gc.beginPath();
            trace(gc, top[0], top[1], chart.smooth.get(), false);
            double[] bx = new double[n];
            double[] by = new double[n];
            for (int i = 0; i < n; i++) {
                bx[i] = base[0][n - 1 - i];
                by[i] = base[1][n - 1 - i];
            }
            trace(gc, bx, by, chart.smooth.get() && chart.stacked.get(), true);
            gc.closePath();
            double high = Double.POSITIVE_INFINITY;
            double low = Double.NEGATIVE_INFINITY;
            for (int i = 0; i < n; i++) {
                high = Math.min(high, top[1][i]);
                low = Math.max(low, base[1][i]);
            }
            if (low - high < 2) {
                low = high + 2;
            }
            gc.setFill(new LinearGradient(0, high, 0, low, false, CycleMethod.NO_CYCLE,
                    new Stop(0, Palette.withAlpha(it.color, 0.34)), new Stop(1, Palette.withAlpha(it.color, 0.03))));
            gc.fill();
        }

        private void drawLine(GraphicsContext gc, Geometry g, Item it, Palette p, double prog) {
            double[][] top = screen(g, it, prog, false);
            gc.setStroke(it.color);
            gc.setLineWidth(2.25);
            gc.setLineCap(StrokeLineCap.ROUND);
            gc.setLineJoin(StrokeLineJoin.ROUND);
            gc.beginPath();
            trace(gc, top[0], top[1], chart.smooth.get(), false);
            gc.stroke();
            if (chart.showMarkers.get() && it.xs.length <= MARKER_LIMIT && prog > 0.98) {
                gc.setLineWidth(2);
                for (int i = 0; i < it.xs.length; i++) {
                    gc.setFill(p.surface);
                    gc.setStroke(it.color);
                    gc.fillOval(top[0][i] - 3.5, top[1][i] - 3.5, 7, 7);
                    gc.strokeOval(top[0][i] - 3.5, top[1][i] - 3.5, 7, 7);
                }
            }
        }

        private void drawScatter(GraphicsContext gc, Geometry g, Item it, Palette p, double prog) {
            double[][] pts = screen(g, it, prog, false);
            double r = 4.5 * (0.4 + 0.6 * prog);
            gc.setLineWidth(1.5);
            for (int i = 0; i < it.xs.length; i++) {
                gc.setFill(Palette.withAlpha(it.color, 0.9));
                gc.setStroke(p.surface);
                gc.fillOval(pts[0][i] - r, pts[1][i] - r, 2 * r, 2 * r);
                gc.strokeOval(pts[0][i] - r, pts[1][i] - r, 2 * r, 2 * r);
            }
        }

        private void drawBars(GraphicsContext gc, Geometry g, Item it, Palette p, double prog, int slot, int slots, Font font) {
            boolean stack = chart.stacked.get();
            double groupWidth = Math.max(2, g.bandPx * 0.72);
            double gap = slots > 1 ? 3 : 0;
            double barWidth = Math.max(1, (groupWidth - gap * (slots - 1)) / slots);
            double radius = stack ? 0 : Math.min(4, barWidth / 2);
            double animBase = g.base(it.axis);
            gc.setFont(Fonts.regular(11));
            for (int i = 0; i < it.xs.length; i++) {
                double cx = g.sx(it.xs[i]);
                double left = cx - groupWidth / 2 + slot * (barWidth + gap);
                double yTop = g.sy(animBase + (it.tops[i] - animBase) * prog, it.axis);
                double yBase = g.sy(animBase + (it.bases[i] - animBase) * prog, it.axis);
                boolean positive = it.tops[i] >= it.bases[i];
                Color fill = it.color;
                if (!Double.isNaN(hoverKey) && hoverKey == it.xs[i]) {
                    fill = Palette.mix(it.color, p.dark ? Color.WHITE : Color.BLACK, 0.12);
                }
                gc.setFill(fill);
                bar(gc, left, yTop, barWidth, yBase, radius, positive);
                gc.fill();
                if (stack) {
                    gc.setStroke(p.surface);
                    gc.setLineWidth(1);
                    gc.strokeRect(left + 0.5, Math.min(yTop, yBase) + 0.5, barWidth - 1, Math.abs(yBase - yTop) - 1);
                } else if (chart.showValueLabels.get() && prog > 0.98
                        && ChartMath.textWidth(chart.formatYValue(it.tops[i], it.axis), font) <= Math.max(barWidth, 36)) {
                    gc.setFill(p.textSecondary);
                    gc.setTextAlign(TextAlignment.CENTER);
                    gc.setTextBaseline(positive ? VPos.BOTTOM : VPos.TOP);
                    gc.fillText(chart.formatYValue(it.tops[i], it.axis), left + barWidth / 2, positive ? yTop - 3 : yTop + 3);
                }
            }
        }

        /** A bar from {@code yBase} to {@code yTop} whose far end is rounded. */
        private void bar(GraphicsContext gc, double left, double yTop, double width, double yBase, double r, boolean positive) {
            double right = left + width;
            gc.beginPath();
            if (r <= 0.5 || Math.abs(yBase - yTop) < r * 2) {
                gc.rect(left, Math.min(yTop, yBase), width, Math.max(0.5, Math.abs(yBase - yTop)));
                return;
            }
            if (positive) {
                gc.moveTo(left, yBase);
                gc.lineTo(left, yTop + r);
                gc.quadraticCurveTo(left, yTop, left + r, yTop);
                gc.lineTo(right - r, yTop);
                gc.quadraticCurveTo(right, yTop, right, yTop + r);
                gc.lineTo(right, yBase);
            } else {
                gc.moveTo(left, yBase);
                gc.lineTo(left, yTop - r);
                gc.quadraticCurveTo(left, yTop, left + r, yTop);
                gc.lineTo(right - r, yTop);
                gc.quadraticCurveTo(right, yTop, right, yTop - r);
                gc.lineTo(right, yBase);
            }
            gc.closePath();
        }

        // ---------------------------------------------------------------- horizontal bars

        /** Bars that grow to the right, one row per category, the first category at the top. */
        private void drawHorizontal(GraphicsContext gc, double w, double h, Palette p, double prog, List<Item> items) {
            CartesianChart c = chart;
            int cats = c.categories.size();
            Font font = Fonts.regular(12);

            double dmin = Double.POSITIVE_INFINITY;
            double dmax = Double.NEGATIVE_INFINITY;
            for (Item it : items) {
                for (int i = 0; i < it.xs.length; i++) {
                    dmin = Math.min(dmin, Math.min(it.tops[i], it.bases[i]));
                    dmax = Math.max(dmax, Math.max(it.tops[i], it.bases[i]));
                }
            }
            String categoryTitle = c.xTitle.get();
            String valueTitle = c.yTitle.get();
            boolean labels = c.showValueLabels.get() && !c.stacked.get();
            double top = 8;
            double plotBottom = h - (8 + 16 + (valueTitle.isEmpty() ? 0 : 18));
            double widest = 0;
            for (String s : c.categories) {
                widest = Math.max(widest, ChartMath.textWidth(s, font));
            }
            double labelWidth = Math.min(widest, Math.max(60, w * 0.35));
            double left = 8 + (categoryTitle.isEmpty() ? 0 : 18) + labelWidth + 10;
            double right = w - 16 - (labels ? 44 : 0);
            if (right - left < 24 || plotBottom - top < 24) {
                geometry = null;
                return;
            }
            int maxTicks = (int) ChartMath.clamp((right - left) / 70 + 1, 3, 9);
            ChartMath.Scale ys = ChartMath.niceScale(dmin, dmax, maxTicks, c.yMin.get(), c.yMax.get());

            TreeSet<Double> distinct = new TreeSet<>();
            for (Item it : items) {
                for (double x : it.xs) {
                    distinct.add(x);
                }
            }
            double[] keys = new double[distinct.size()];
            int ki = 0;
            for (double x : distinct) {
                keys[ki++] = x;
            }
            Geometry g = new Geometry();
            g.horizontal = true;
            g.left = left;
            g.right = right;
            g.top = top;
            g.bottom = plotBottom;
            g.x0 = -0.5;
            g.x1 = cats - 0.5;
            g.lo[0] = ys.min;
            g.hi[0] = ys.max;
            g.bandPx = (plotBottom - top) / Math.max(1, cats);
            g.step = 1;
            g.keys = keys;
            g.items = items;
            geometry = g;

            // the value axis along the bottom
            gc.setFont(font);
            gc.setLineWidth(1);
            gc.setTextAlign(TextAlignment.CENTER);
            gc.setTextBaseline(VPos.TOP);
            for (double t : ys.ticks) {
                double x = Math.round(g.val(t)) + 0.5;
                if (c.showGrid.get()) {
                    gc.setStroke(p.border);
                    gc.strokeLine(x, top, x, plotBottom);
                }
                gc.setFill(p.textSecondary);
                gc.fillText(c.formatY(t, ys.step, ys.max, 0), x, plotBottom + 8);
            }
            double axisX = Math.round(ys.min < 0 && ys.max > 0 ? g.val(0) : left) + 0.5;
            gc.setStroke(ys.min < 0 && ys.max > 0 ? p.borderStrong : p.border);
            gc.strokeLine(axisX, top, axisX, plotBottom);

            // the category labels down the left
            gc.setTextAlign(TextAlignment.RIGHT);
            gc.setTextBaseline(VPos.CENTER);
            gc.setFill(p.textSecondary);
            int every = (int) Math.max(1, Math.ceil(16 / g.bandPx));
            for (int i = 0; i < cats; i += every) {
                gc.fillText(c.categories.get(i), left - 10, g.cat(i), labelWidth);
            }
            gc.setFill(p.textTertiary);
            if (!valueTitle.isEmpty()) {
                gc.setTextAlign(TextAlignment.CENTER);
                gc.setTextBaseline(VPos.BOTTOM);
                gc.fillText(valueTitle, (left + right) / 2, h - 4);
            }
            if (!categoryTitle.isEmpty()) {
                gc.save();
                gc.translate(12, (top + plotBottom) / 2);
                gc.rotate(-90);
                gc.setTextAlign(TextAlignment.CENTER);
                gc.setTextBaseline(VPos.CENTER);
                gc.fillText(categoryTitle, 0, 0);
                gc.restore();
            }

            if (!Double.isNaN(hoverKey)) {
                gc.setFill(p.controlHover);
                gc.fillRoundRect(left, g.cat(hoverKey) - g.bandPx / 2, right - left, g.bandPx, 6, 6);
            }
            boolean stack = c.stacked.get();
            int slots = stack ? 1 : items.size();
            int slot = 0;
            for (Item it : items) {
                drawBarsHorizontal(gc, g, it, p, prog, stack ? 0 : slot, slots, labels, font);
                slot++;
            }
        }

        private void drawBarsHorizontal(GraphicsContext gc, Geometry g, Item it, Palette p, double prog, int slot, int slots,
                boolean labels, Font font) {
            boolean stack = chart.stacked.get();
            double groupHeight = Math.max(2, g.bandPx * 0.72);
            double gap = slots > 1 ? 3 : 0;
            double barHeight = Math.max(1, (groupHeight - gap * (slots - 1)) / slots);
            double radius = stack ? 0 : Math.min(4, barHeight / 2);
            double animBase = g.base(0);
            gc.setFont(Fonts.regular(11));
            for (int i = 0; i < it.xs.length; i++) {
                double cy = g.cat(it.xs[i]);
                double topEdge = cy - groupHeight / 2 + slot * (barHeight + gap);
                double xTip = g.val(animBase + (it.tops[i] - animBase) * prog);
                double xBase = g.val(animBase + (it.bases[i] - animBase) * prog);
                boolean positive = it.tops[i] >= it.bases[i];
                Color fill = it.color;
                if (!Double.isNaN(hoverKey) && hoverKey == it.xs[i]) {
                    fill = Palette.mix(it.color, p.dark ? Color.WHITE : Color.BLACK, 0.12);
                }
                gc.setFill(fill);
                barHorizontal(gc, topEdge, barHeight, xBase, xTip, radius, positive);
                gc.fill();
                if (stack) {
                    gc.setStroke(p.surface);
                    gc.setLineWidth(1);
                    gc.strokeRect(Math.min(xBase, xTip) + 0.5, topEdge + 0.5, Math.abs(xTip - xBase) - 1, barHeight - 1);
                } else if (labels && prog > 0.98) {
                    String text = chart.formatYValue(it.tops[i], 0);
                    gc.setFill(p.textSecondary);
                    gc.setTextBaseline(VPos.CENTER);
                    gc.setTextAlign(positive ? TextAlignment.LEFT : TextAlignment.RIGHT);
                    gc.fillText(text, positive ? xTip + 6 : xTip - 6, topEdge + barHeight / 2);
                }
            }
        }

        /** A bar from {@code xBase} to {@code xTip} whose far end is rounded. */
        private void barHorizontal(GraphicsContext gc, double top, double height, double xBase, double xTip, double r, boolean positive) {
            double bottom = top + height;
            gc.beginPath();
            if (r <= 0.5 || Math.abs(xTip - xBase) < r * 2) {
                gc.rect(Math.min(xBase, xTip), top, Math.max(0.5, Math.abs(xTip - xBase)), height);
                return;
            }
            double dir = positive ? 1 : -1;
            gc.moveTo(xBase, top);
            gc.lineTo(xTip - dir * r, top);
            gc.quadraticCurveTo(xTip, top, xTip, top + r);
            gc.lineTo(xTip, bottom - r);
            gc.quadraticCurveTo(xTip, bottom, xTip - dir * r, bottom);
            gc.lineTo(xBase, bottom);
            gc.closePath();
        }
    }
}
