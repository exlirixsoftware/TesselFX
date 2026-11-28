package net.tessel.fx.charts;

import java.util.function.Function;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.beans.Observable;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.geometry.VPos;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.text.TextAlignment;
import javafx.util.Duration;
import net.tessel.fx.Fonts;
import net.tessel.fx.Palette;
import net.tessel.fx.Severity;

/**
 * A value on a scale shown as an arc, with the number in the middle. Zones turn the arc green, orange or red as the value
 * enters them; the arc animates when the value changes.
 *
 * <pre>{@code
 * RadialGauge cpu = new RadialGauge();
 * cpu.setLabel("CPU");
 * cpu.setValueFormatter(v -> Math.round(v) + "%");
 * cpu.addZone(60, Severity.SUCCESS);      // up to 60: green
 * cpu.addZone(85, Severity.WARNING);      // up to 85: orange
 * cpu.addZone(100, Severity.ERROR);       // above: red
 * cpu.setValue(72);
 * }</pre>
 */
public class RadialGauge extends PlotRegion {

    private static final double START = 210;
    private static final double SWEEP = 240;

    /** A part of the scale: values up to {@code upTo} use the color of the severity. */
    public record Zone(double upTo, Severity severity) {
    }

    private final DoubleProperty value = new SimpleDoubleProperty(0);
    private final DoubleProperty min = new SimpleDoubleProperty(0);
    private final DoubleProperty max = new SimpleDoubleProperty(100);
    private final DoubleProperty thickness = new SimpleDoubleProperty(14);
    private final DoubleProperty shown = new SimpleDoubleProperty(0);
    private final StringProperty label = new SimpleStringProperty("");
    private final ObjectProperty<Color> color = new SimpleObjectProperty<>();
    private final ObjectProperty<Function<Double, String>> valueFormatter = new SimpleObjectProperty<>();
    private final ObservableList<Zone> zones = FXCollections.observableArrayList();
    private Timeline move;

    public RadialGauge() {
        getStyleClass().add("tsl-radial-gauge");
        setPrefSize(180, 150);
        shown.addListener(o -> paint());
        value.addListener((o, a, b) -> {
            if (move != null) {
                move.stop();
            }
            if (getScene() == null || !isAnimate()) {
                shown.set(b.doubleValue());
                return;
            }
            move = new Timeline(new KeyFrame(Duration.millis(500), new KeyValue(shown, b.doubleValue(), Interpolator.EASE_BOTH)));
            move.play();
        });
        for (Observable o : new Observable[] {min, max, thickness, label, color, valueFormatter}) {
            o.addListener(x -> redraw());
        }
        zones.addListener((ListChangeListener<Zone>) c -> redraw());
    }

    /** Adds a zone; add them from the lowest to the highest. */
    public final void addZone(double upTo, Severity severity) {
        zones.add(new Zone(upTo, severity));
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

    /** The value at the start of the arc (default 0). */
    public final double getMin() {
        return min.get();
    }

    public final void setMin(double min) {
        this.min.set(min);
    }

    public final DoubleProperty minProperty() {
        return min;
    }

    /** The value at the end of the arc (default 100). */
    public final double getMax() {
        return max.get();
    }

    public final void setMax(double max) {
        this.max.set(max);
    }

    public final DoubleProperty maxProperty() {
        return max;
    }

    /** The width of the arc in pixels (default 14). */
    public final double getThickness() {
        return thickness.get();
    }

    public final void setThickness(double thickness) {
        this.thickness.set(thickness);
    }

    public final DoubleProperty thicknessProperty() {
        return thickness;
    }

    /** The small text under the number. */
    public final String getLabel() {
        return label.get();
    }

    public final void setLabel(String label) {
        this.label.set(label == null ? "" : label);
    }

    public final StringProperty labelProperty() {
        return label;
    }

    /** A fixed color for the arc, or null (the default) for the accent color or the color of the zone. */
    public final Color getColor() {
        return color.get();
    }

    public final void setColor(Color color) {
        this.color.set(color);
    }

    public final ObjectProperty<Color> colorProperty() {
        return color;
    }

    /** Writes the number in the middle; null for the default (the value with up to one digit after the point). */
    public final Function<Double, String> getValueFormatter() {
        return valueFormatter.get();
    }

    public final void setValueFormatter(Function<Double, String> formatter) {
        valueFormatter.set(formatter);
    }

    public final ObjectProperty<Function<Double, String>> valueFormatterProperty() {
        return valueFormatter;
    }

    public final ObservableList<Zone> getZones() {
        return zones;
    }

    private Color arcColor(Palette p, double v) {
        if (color.get() != null) {
            return color.get();
        }
        Zone chosen = null;
        for (Zone z : zones) {
            if (v <= z.upTo()) {
                chosen = z;
                break;
            }
        }
        if (chosen == null && !zones.isEmpty()) {
            chosen = zones.get(zones.size() - 1);
        }
        return chosen != null ? chosen.severity().color(p) : p.series[0];
    }

    @Override
    void draw(GraphicsContext gc, double w, double h, Palette p, double prog) {
        double t = ChartMath.clamp(thickness.get(), 2, 40);
        double labels = 16; // the min / max labels under the ends of the arc
        double radius = Math.min((w - t - 8) / 2, (h - t - 8 - labels) / 1.5);
        if (radius < 18) {
            return;
        }
        double top = (h - (1.5 * radius + t + labels)) / 2;
        double cx = w / 2;
        double cy = top + t / 2 + radius;

        gc.setLineCap(StrokeLineCap.ROUND);
        gc.setLineWidth(t);
        gc.setStroke(p.border);
        gc.strokeArc(cx - radius, cy - radius, 2 * radius, 2 * radius, START, -SWEEP, ArcType.OPEN);

        double lo = min.get();
        double hi = max.get();
        double v = shown.get();
        double frac = hi > lo ? ChartMath.clamp((v - lo) / (hi - lo), 0, 1) * prog : 0;
        if (frac > 0.002) {
            gc.setStroke(arcColor(p, value.get()));
            gc.strokeArc(cx - radius, cy - radius, 2 * radius, 2 * radius, START, -SWEEP * frac, ArcType.OPEN);
        }

        // the number and its label
        Function<Double, String> f = valueFormatter.get();
        String text = f != null ? f.apply(v) : ChartMath.number(v, 1);
        double size = ChartMath.clamp(radius * 0.52, 16, 40);
        gc.setTextAlign(TextAlignment.CENTER);
        gc.setTextBaseline(VPos.CENTER);
        gc.setFill(p.text);
        gc.setFont(Fonts.semibold(size));
        boolean hasLabel = !label.get().isEmpty();
        gc.fillText(text, cx, cy - (hasLabel ? size * 0.12 : 0), radius * 1.5);
        if (hasLabel) {
            gc.setFill(p.textSecondary);
            gc.setFont(Fonts.regular(ChartMath.clamp(size * 0.42, 11, 14)));
            gc.fillText(label.get(), cx, cy + size * 0.62, radius * 1.5);
        }

        // the ends of the scale
        gc.setFont(Fonts.regular(11));
        gc.setFill(p.textTertiary);
        double endY = cy + radius * 0.5 + t / 2 + 8;
        gc.setTextBaseline(VPos.TOP);
        gc.fillText(ChartMath.compact(lo), cx - radius * 0.866, endY);
        gc.fillText(ChartMath.compact(hi), cx + radius * 0.866, endY);
    }

    @Override
    protected double computePrefWidth(double height) {
        return 180;
    }

    @Override
    protected double computePrefHeight(double width) {
        return 150;
    }
}
