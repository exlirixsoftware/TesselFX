package net.tessel.fx.charts;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import javafx.beans.Observable;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.geometry.VPos;
import javafx.scene.Cursor;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.text.TextAlignment;
import net.tessel.fx.Fonts;
import net.tessel.fx.Palette;
import net.tessel.fx.Tessel;

/**
 * Shares of a whole as a ring (a donut) or, with an inner radius of 0, as a pie. The ring shows the total in its center, or
 * the slice under the pointer; hovering pops the slice out and shows a tooltip; clicking a legend entry hides the slice.
 *
 * <pre>{@code
 * DonutChart chart = new DonutChart();
 * chart.setTitle("Traffic by source");
 * chart.addSlice("Search", 4200);
 * chart.addSlice("Direct", 2100);
 * chart.addSlice("Social", 900);
 * chart.setCenterSubText("visits");
 * }</pre>
 */
public class DonutChart extends ChartFrame {

    /** One share of the whole. */
    public static class Slice {
        private final StringProperty name = new SimpleStringProperty("");
        private final DoubleProperty value = new SimpleDoubleProperty();
        private final ObjectProperty<Color> color = new SimpleObjectProperty<>();
        private final BooleanProperty visible = new SimpleBooleanProperty(true);
        private final IntegerProperty revision = new SimpleIntegerProperty();

        public Slice(String name, double value) {
            this.name.set(name == null ? "" : name);
            this.value.set(value);
            this.name.addListener(o -> bump());
            this.value.addListener(o -> bump());
            color.addListener(o -> bump());
            visible.addListener(o -> bump());
        }

        private void bump() {
            revision.set(revision.get() + 1);
        }

        public final String getName() {
            return name.get();
        }

        public final void setName(String name) {
            this.name.set(name == null ? "" : name);
        }

        public final StringProperty nameProperty() {
            return name;
        }

        public final double getValue() {
            return value.get();
        }

        public final void setValue(double value) {
            this.value.set(value);
        }

        public final DoubleProperty valueProperty() {
            return value;
        }

        /** A fixed color, or null (the default) for the next color of the theme's series palette. */
        public final Color getColor() {
            return color.get();
        }

        public final void setColor(Color color) {
            this.color.set(color);
        }

        public final ObjectProperty<Color> colorProperty() {
            return color;
        }

        /** False hides the slice; the others then share the whole. */
        public final boolean isVisible() {
            return visible.get();
        }

        public final void setVisible(boolean visible) {
            this.visible.set(visible);
        }

        public final BooleanProperty visibleProperty() {
            return visible;
        }
    }

    private final ObservableList<Slice> slices =
            FXCollections.observableArrayList(s -> new Observable[] {s.revision});
    private final DoubleProperty innerRadius = new SimpleDoubleProperty(0.62);
    private final DoubleProperty startAngle = new SimpleDoubleProperty(0);
    private final StringProperty centerText = new SimpleStringProperty("");
    private final StringProperty centerSubText = new SimpleStringProperty("Total");
    private final ObjectProperty<Function<Double, String>> valueFormatter = new SimpleObjectProperty<>();
    private final BooleanProperty legendShowsShare = new SimpleBooleanProperty(true);
    private final ObjectProperty<Consumer<Slice>> onSliceClick = new SimpleObjectProperty<>();

    private final Plot plot;

    public DonutChart() {
        this(new Plot());
    }

    private DonutChart(Plot plot) {
        super(plot, LegendPosition.RIGHT);
        this.plot = plot;
        plot.chart = this;
        getStyleClass().add("tsl-donut-chart");
        slices.addListener((ListChangeListener<Slice>) c -> invalidate());
        for (Observable o : new Observable[] {innerRadius, startAngle, centerText, centerSubText, valueFormatter, legendShowsShare}) {
            o.addListener(x -> invalidate());
        }
        plot.setOnMouseMoved(e -> plot.hover(e.getX(), e.getY()));
        plot.setOnMouseExited(e -> plot.clearHover());
        plot.setOnMouseClicked(e -> {
            Consumer<Slice> handler = onSliceClick.get();
            Slice hit = plot.sliceAt(e.getX(), e.getY());
            if (handler != null && hit != null) {
                handler.accept(hit);
            }
        });
    }

    /** Adds a slice and returns it, so its color can be set. */
    public Slice addSlice(String name, double value) {
        Slice s = new Slice(name, value);
        slices.add(s);
        return s;
    }

    @Override
    List<LegendEntry> legendEntries() {
        List<LegendEntry> entries = new ArrayList<>();
        double total = total();
        for (int i = 0; i < slices.size(); i++) {
            Slice s = slices.get(i);
            final int index = i;
            String share = "";
            if (legendShowsShare.get() && s.isVisible() && total > 0) {
                share = ChartMath.number(s.getValue() / total * 100, 1) + "%";
            }
            entries.add(new LegendEntry(s.getName().isEmpty() ? "Slice " + (i + 1) : s.getName(),
                    () -> colorOf(s, index, Tessel.palette()), s::isVisible, s::setVisible, share));
        }
        return entries;
    }

    private double total() {
        double t = 0;
        for (Slice s : slices) {
            if (s.isVisible() && s.getValue() > 0) {
                t += s.getValue();
            }
        }
        return t;
    }

    private static Color colorOf(Slice s, int index, Palette p) {
        return s.getColor() != null ? s.getColor() : p.series[index % p.series.length];
    }

    private String format(double v) {
        Function<Double, String> f = valueFormatter.get();
        return f != null ? f.apply(v) : ChartMath.number(v, 2);
    }

    // ------------------------------------------------------------------ properties

    /** The slices, in drawing order (clockwise from the start angle). */
    public final ObservableList<Slice> getSlices() {
        return slices;
    }

    /** The hole as a fraction of the radius: 0 draws a pie, 0.62 (the default) a donut. Up to 0.9. */
    public final double getInnerRadius() {
        return innerRadius.get();
    }

    public final void setInnerRadius(double ratio) {
        innerRadius.set(ChartMath.clamp(ratio, 0, 0.9));
    }

    public final DoubleProperty innerRadiusProperty() {
        return innerRadius;
    }

    /** Where the first slice starts, in degrees clockwise from the top (default 0). */
    public final double getStartAngle() {
        return startAngle.get();
    }

    public final void setStartAngle(double degrees) {
        startAngle.set(degrees);
    }

    public final DoubleProperty startAngleProperty() {
        return startAngle;
    }

    /** The big text in the hole; empty (the default) shows the total. */
    public final String getCenterText() {
        return centerText.get();
    }

    public final void setCenterText(String text) {
        centerText.set(text == null ? "" : text);
    }

    public final StringProperty centerTextProperty() {
        return centerText;
    }

    /** The small text under the big one in the hole (default "Total"). */
    public final String getCenterSubText() {
        return centerSubText.get();
    }

    public final void setCenterSubText(String text) {
        centerSubText.set(text == null ? "" : text);
    }

    public final StringProperty centerSubTextProperty() {
        return centerSubText;
    }

    /** Writes the values in the center, the tooltip and the legend; null for the default (1,234). */
    public final Function<Double, String> getValueFormatter() {
        return valueFormatter.get();
    }

    public final void setValueFormatter(Function<Double, String> formatter) {
        valueFormatter.set(formatter);
    }

    public final ObjectProperty<Function<Double, String>> valueFormatterProperty() {
        return valueFormatter;
    }

    /** True (the default) to write each slice's share of the whole in the legend. */
    public final boolean isLegendShowsShare() {
        return legendShowsShare.get();
    }

    public final void setLegendShowsShare(boolean show) {
        legendShowsShare.set(show);
    }

    public final BooleanProperty legendShowsShareProperty() {
        return legendShowsShare;
    }

    /** Called with the slice that was clicked. */
    public final void setOnSliceClick(Consumer<Slice> handler) {
        onSliceClick.set(handler);
        plot.setCursor(handler == null ? null : Cursor.DEFAULT);
    }

    // ------------------------------------------------------------------ drawing

    private static final class Plot extends PlotRegion {
        DonutChart chart;
        private int hover = -1;
        private double cx;
        private double cy;
        private double radius;

        /** Index (in the chart's slice list) of the slice at a point, or -1. */
        private int indexAt(double x, double y) {
            DonutChart c = chart;
            double total = c.total();
            if (total <= 0 || radius <= 0) {
                return -1;
            }
            double dx = x - cx;
            double dy = y - cy;
            double dist = Math.hypot(dx, dy);
            double inner = radius * c.innerRadius.get();
            if (dist > radius + 6 || dist < inner - 2) {
                return -1;
            }
            double a = Math.toDegrees(Math.atan2(dx, -dy)); // clockwise from the top
            double rel = ((a - c.startAngle.get()) % 360 + 360) % 360;
            double cumulative = 0;
            for (int i = 0; i < c.slices.size(); i++) {
                Slice s = c.slices.get(i);
                if (!s.isVisible() || s.getValue() <= 0) {
                    continue;
                }
                cumulative += s.getValue() / total * 360;
                if (rel <= cumulative) {
                    return i;
                }
            }
            return -1;
        }

        Slice sliceAt(double x, double y) {
            int i = indexAt(x, y);
            return i < 0 ? null : chart.slices.get(i);
        }

        void hover(double x, double y) {
            flush();
            int i = indexAt(x, y);
            if (i < 0) {
                clearHover();
                return;
            }
            DonutChart c = chart;
            Slice s = c.slices.get(i);
            double total = c.total();
            if (i != hover) {
                hover = i;
                paint();
            }
            List<ChartTooltip.Row> rows = new ArrayList<>();
            rows.add(new ChartTooltip.Row(colorOf(s, i, Tessel.palette()), s.getName().isEmpty() ? "Slice " + (i + 1) : s.getName(),
                    c.format(s.getValue())));
            rows.add(new ChartTooltip.Row(null, "Share", ChartMath.number(s.getValue() / total * 100, 1) + "%"));
            showTooltip(null, rows, x, y);
        }

        void clearHover() {
            if (hover != -1) {
                hover = -1;
                paint();
            }
            hideTooltip();
        }

        @Override
        void draw(GraphicsContext gc, double w, double h, Palette p, double prog) {
            DonutChart c = chart;
            if (c == null) {
                return;
            }
            cx = w / 2;
            cy = h / 2;
            radius = Math.min(w, h) / 2 - 8;
            if (radius < 16) {
                return;
            }
            double ratio = c.innerRadius.get();
            double inner = radius * ratio;
            double total = c.total();
            boolean donut = ratio > 0.04;
            if (total <= 0) {
                if (donut) {
                    gc.setStroke(p.border);
                    gc.setLineWidth(radius - inner);
                    double mid = (radius + inner) / 2;
                    gc.strokeOval(cx - mid, cy - mid, 2 * mid, 2 * mid);
                }
                gc.setFill(p.textTertiary);
                gc.setFont(Fonts.regular(13));
                gc.setTextAlign(TextAlignment.CENTER);
                gc.setTextBaseline(VPos.CENTER);
                gc.fillText("No data", cx, cy);
                return;
            }

            double sweepAllowed = 360 * prog;
            double consumed = 0;
            int visibleCount = 0;
            for (Slice s : c.slices) {
                if (s.isVisible() && s.getValue() > 0) {
                    visibleCount++;
                }
            }
            double gap = visibleCount > 1 ? (donut ? 1.6 : 0.8) : 0;
            double begin = 90 - c.startAngle.get(); // JavaFX measures counterclockwise from the right
            gc.setLineCap(StrokeLineCap.BUTT);
            for (int i = 0; i < c.slices.size(); i++) {
                Slice s = c.slices.get(i);
                if (!s.isVisible() || s.getValue() <= 0) {
                    continue;
                }
                double extent = s.getValue() / total * 360;
                double shown = ChartMath.clamp(sweepAllowed - consumed, 0, extent);
                double from = begin - consumed - gap / 2;
                consumed += extent;
                double drawn = shown - gap;
                if (drawn <= 0.05) {
                    continue;
                }
                boolean hot = i == hover;
                Color color = colorOf(s, i, p);
                gc.setStroke(hover >= 0 && !hot ? Palette.withAlpha(color, 0.5) : color);
                gc.setFill(hover >= 0 && !hot ? Palette.withAlpha(color, 0.5) : color);
                double outer = radius + (hot ? 5 : 0);
                if (donut) {
                    double thickness = outer - inner;
                    double mid = inner + thickness / 2;
                    gc.setLineWidth(thickness);
                    gc.strokeArc(cx - mid, cy - mid, 2 * mid, 2 * mid, from, -drawn, ArcType.OPEN);
                } else {
                    gc.fillArc(cx - outer, cy - outer, 2 * outer, 2 * outer, from, -drawn, ArcType.ROUND);
                }
            }

            if (donut && ratio >= 0.35) {
                drawCenter(gc, p, inner, total);
            }
        }

        private void drawCenter(GraphicsContext gc, Palette p, double inner, double total) {
            DonutChart c = chart;
            String big;
            String small;
            if (hover >= 0 && hover < c.slices.size()) {
                Slice s = c.slices.get(hover);
                big = c.format(s.getValue());
                small = s.getName();
            } else {
                big = c.centerText.get().isEmpty() ? c.format(total) : c.centerText.get();
                small = c.centerSubText.get();
            }
            double size = ChartMath.clamp(inner * 0.42, 14, 30);
            gc.setTextAlign(TextAlignment.CENTER);
            gc.setTextBaseline(VPos.CENTER);
            gc.setFill(p.text);
            gc.setFont(Fonts.semibold(size));
            double offset = small.isEmpty() ? 0 : size * 0.42;
            double maxWidth = inner * 1.7;
            gc.fillText(big, cx, cy - offset, maxWidth);
            if (!small.isEmpty()) {
                gc.setFill(p.textSecondary);
                gc.setFont(Fonts.regular(ChartMath.clamp(size * 0.5, 11, 13)));
                gc.fillText(small, cx, cy + size * 0.62, maxWidth);
            }
        }
    }
}
