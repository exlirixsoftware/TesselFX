package net.tessel.fx.charts;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import javafx.beans.Observable;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;
import net.tessel.fx.Palette;

/**
 * A tiny chart without axes, for tables, cards and tiles: the trend of a few values as a line, an area or bars. The last
 * value is marked; hovering shows the value under the pointer.
 *
 * <pre>{@code
 * Sparkline trend = new Sparkline(3, 5, 4, 8, 7, 11, 9, 14);
 * trend.setKind(Sparkline.Kind.AREA);
 * trend.setPrefSize(140, 36);
 * }</pre>
 */
public class Sparkline extends PlotRegion {

    /** How the values are drawn. */
    public enum Kind { LINE, AREA, BAR }

    private final ObservableList<Double> values = FXCollections.observableArrayList();
    private final ObjectProperty<Kind> kind = new SimpleObjectProperty<>(Kind.AREA);
    private final ObjectProperty<Color> color = new SimpleObjectProperty<>();
    private final BooleanProperty smooth = new SimpleBooleanProperty(true);
    private final BooleanProperty showLastPoint = new SimpleBooleanProperty(true);
    private final ObjectProperty<Function<Double, String>> valueFormatter = new SimpleObjectProperty<>();
    private int hover = -1;

    public Sparkline(double... values) {
        getStyleClass().add("tsl-sparkline");
        setPrefSize(120, 32);
        for (double v : values) {
            this.values.add(v);
        }
        this.values.addListener((ListChangeListener<Double>) c -> redraw());
        for (Observable o : new Observable[] {kind, color, smooth, showLastPoint}) {
            o.addListener(x -> redraw());
        }
        setOnMouseMoved(e -> hover(e.getX(), e.getY()));
        setOnMouseExited(e -> {
            hover = -1;
            hideTooltip();
            paint();
        });
    }

    /** Replaces the values. */
    public final void setValues(double... newValues) {
        List<Double> list = new ArrayList<>(newValues.length);
        for (double v : newValues) {
            list.add(v);
        }
        values.setAll(list);
    }

    /** The values, oldest first. */
    public final ObservableList<Double> getValues() {
        return values;
    }

    public final Kind getKind() {
        return kind.get();
    }

    /** Line, area (the default) or bars. */
    public final void setKind(Kind kind) {
        this.kind.set(kind == null ? Kind.LINE : kind);
    }

    public final ObjectProperty<Kind> kindProperty() {
        return kind;
    }

    /** A fixed color, or null (the default) for the accent color. */
    public final Color getColor() {
        return color.get();
    }

    public final void setColor(Color color) {
        this.color.set(color);
    }

    public final ObjectProperty<Color> colorProperty() {
        return color;
    }

    /** True (the default) for a smooth curve instead of straight segments. */
    public final boolean isSmooth() {
        return smooth.get();
    }

    public final void setSmooth(boolean smooth) {
        this.smooth.set(smooth);
    }

    public final BooleanProperty smoothProperty() {
        return smooth;
    }

    /** True (the default) to mark the last value with a dot. */
    public final boolean isShowLastPoint() {
        return showLastPoint.get();
    }

    public final void setShowLastPoint(boolean show) {
        showLastPoint.set(show);
    }

    public final BooleanProperty showLastPointProperty() {
        return showLastPoint;
    }

    /** Writes the value in the tooltip; null for the default. */
    public final void setValueFormatter(Function<Double, String> formatter) {
        valueFormatter.set(formatter);
    }

    private double[] xs(double w) {
        int n = values.size();
        double[] x = new double[n];
        double left = 4;
        double right = w - 4;
        for (int i = 0; i < n; i++) {
            x[i] = n == 1 ? (left + right) / 2 : left + (right - left) * i / (n - 1);
        }
        return x;
    }

    private void hover(double x, double y) {
        int n = values.size();
        if (n == 0) {
            return;
        }
        double[] px = xs(getWidth());
        int best = 0;
        for (int i = 1; i < n; i++) {
            if (Math.abs(px[i] - x) < Math.abs(px[best] - x)) {
                best = i;
            }
        }
        if (best != hover) {
            hover = best;
            paint();
        }
        Function<Double, String> f = valueFormatter.get();
        double v = values.get(best);
        List<ChartTooltip.Row> rows = new ArrayList<>();
        rows.add(new ChartTooltip.Row(null, "#" + (best + 1), f != null ? f.apply(v) : ChartMath.number(v, 2)));
        showTooltip(null, rows, x, y);
    }

    @Override
    void draw(GraphicsContext gc, double w, double h, Palette p, double prog) {
        int n = values.size();
        if (n == 0) {
            return;
        }
        Color c = color.get() != null ? color.get() : p.series[0];
        Kind st = kind.get();
        double min = Double.POSITIVE_INFINITY;
        double max = Double.NEGATIVE_INFINITY;
        for (double v : values) {
            min = Math.min(min, v);
            max = Math.max(max, v);
        }
        if (st == Kind.BAR) {
            min = Math.min(min, 0);
        }
        if (max - min < 1e-12) {
            max = min + 1;
            min -= 1;
        }
        double pad = (max - min) * (st == Kind.BAR ? 0 : 0.08);
        min -= pad;
        max += pad;
        double top = 4;
        double bottom = h - 4;
        double[] px = xs(w);
        double[] py = new double[n];
        for (int i = 0; i < n; i++) {
            double y = bottom - (values.get(i) - min) / (max - min) * (bottom - top);
            py[i] = bottom + (y - bottom) * prog;
        }

        if (st == Kind.BAR) {
            double slot = (w - 8) / n;
            double bw = Math.max(1, slot * 0.68);
            double zero = bottom - (0 - min) / (max - min) * (bottom - top);
            for (int i = 0; i < n; i++) {
                double yTop = py[i];
                double x = 4 + slot * i + (slot - bw) / 2;
                boolean last = i == n - 1 || i == hover;
                gc.setFill(last ? c : Palette.withAlpha(c, 0.5));
                double y0 = Math.min(yTop, zero);
                gc.fillRoundRect(x, y0, bw, Math.max(1, Math.abs(zero - yTop)), Math.min(3, bw / 2), Math.min(3, bw / 2));
            }
            return;
        }

        gc.setLineCap(StrokeLineCap.ROUND);
        gc.setLineJoin(StrokeLineJoin.ROUND);
        if (st == Kind.AREA) {
            gc.beginPath();
            path(gc, px, py);
            gc.lineTo(px[n - 1], bottom);
            gc.lineTo(px[0], bottom);
            gc.closePath();
            gc.setFill(new LinearGradient(0, top, 0, bottom, false, CycleMethod.NO_CYCLE,
                    new Stop(0, Palette.withAlpha(c, 0.30)), new Stop(1, Palette.withAlpha(c, 0.02))));
            gc.fill();
        }
        gc.setStroke(c);
        gc.setLineWidth(1.75);
        gc.beginPath();
        path(gc, px, py);
        gc.stroke();
        int mark = hover >= 0 ? hover : (showLastPoint.get() ? n - 1 : -1);
        if (mark >= 0 && mark < n && prog > 0.95) {
            gc.setFill(c);
            gc.setStroke(p.surface);
            gc.setLineWidth(1.5);
            gc.fillOval(px[mark] - 3.5, py[mark] - 3.5, 7, 7);
            gc.strokeOval(px[mark] - 3.5, py[mark] - 3.5, 7, 7);
        }
    }

    private void path(GraphicsContext gc, double[] px, double[] py) {
        int n = px.length;
        gc.moveTo(px[0], py[0]);
        if (smooth.get() && n > 2) {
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

    @Override
    protected double computePrefWidth(double height) {
        return 120;
    }

    @Override
    protected double computePrefHeight(double width) {
        return 32;
    }
}
