package net.tessel.fx.charts;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.scene.paint.Color;

/**
 * A named set of points drawn as a line, area, bars or dots. Change it while it is in a chart and the chart redraws.
 *
 * <pre>{@code
 * ChartSeries sales = new ChartSeries("Sales", SeriesType.BAR, 12, 19, 8, 24);   // x = 0, 1, 2, 3
 * ChartSeries trend = new ChartSeries("Trend", SeriesType.LINE);
 * trend.add(0, 10); trend.add(1.5, 14); trend.add(3, 20);
 * }</pre>
 */
public class ChartSeries {

    private final StringProperty name = new SimpleStringProperty("");
    private final ObjectProperty<SeriesType> type = new SimpleObjectProperty<>(SeriesType.LINE);
    private final ObjectProperty<Color> color = new SimpleObjectProperty<>();
    private final BooleanProperty visible = new SimpleBooleanProperty(true);
    private final ObjectProperty<YAxis> axis = new SimpleObjectProperty<>(YAxis.PRIMARY);
    private final ObservableList<ChartPoint> points = FXCollections.observableArrayList();
    private final IntegerProperty revision = new SimpleIntegerProperty();

    public ChartSeries() {
        this("");
    }

    public ChartSeries(String name) {
        this(name, SeriesType.LINE);
    }

    public ChartSeries(String name, SeriesType type, double... values) {
        setName(name);
        setType(type);
        setValues(values);
        // one counter that changes whenever anything about the series changes, so a chart listens to a single value
        this.name.addListener(o -> bump());
        this.type.addListener(o -> bump());
        color.addListener(o -> bump());
        visible.addListener(o -> bump());
        axis.addListener(o -> bump());
        points.addListener((javafx.collections.ListChangeListener<ChartPoint>) c -> bump());
    }

    private void bump() {
        revision.set(revision.get() + 1);
    }

    /** Replaces the points by the values at x = 0, 1, 2, ... */
    public final ChartSeries setValues(double... values) {
        ChartPoint[] list = new ChartPoint[values.length];
        for (int i = 0; i < values.length; i++) {
            list[i] = new ChartPoint(i, values[i]);
        }
        points.setAll(list);
        return this;
    }

    /** Adds a point. */
    public final ChartSeries add(double x, double y) {
        points.add(new ChartPoint(x, y));
        return this;
    }

    /** Adds a value at the next x position (one after the last point, or 0). */
    public final ChartSeries add(double y) {
        double x = points.isEmpty() ? 0 : points.get(points.size() - 1).x() + 1;
        points.add(new ChartPoint(x, y));
        return this;
    }

    /**
     * Adds a point on a time axis ({@link CartesianChart#setTimeAxis(boolean)}): the X value is the epoch millisecond of
     * the instant.
     */
    public final ChartSeries add(Instant time, double y) {
        return add(time.toEpochMilli(), y);
    }

    /** Adds a point on a time axis; the date and time are read in the system time zone. */
    public final ChartSeries add(LocalDateTime time, double y) {
        return add(time.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), y);
    }

    /** Adds a point on a time axis at the start of the day, in the system time zone. */
    public final ChartSeries add(LocalDate date, double y) {
        return add(date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli(), y);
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

    public final SeriesType getType() {
        return type.get();
    }

    public final void setType(SeriesType type) {
        this.type.set(type == null ? SeriesType.LINE : type);
    }

    public final ObjectProperty<SeriesType> typeProperty() {
        return type;
    }

    /** A fixed color, or null (the default) to take the next color of the theme's series palette. */
    public final Color getColor() {
        return color.get();
    }

    public final void setColor(Color color) {
        this.color.set(color);
    }

    public final ObjectProperty<Color> colorProperty() {
        return color;
    }

    /** The value axis the series is plotted against (default {@link YAxis#PRIMARY}). */
    public final YAxis getAxis() {
        return axis.get();
    }

    public final void setAxis(YAxis axis) {
        this.axis.set(axis == null ? YAxis.PRIMARY : axis);
    }

    public final ObjectProperty<YAxis> axisProperty() {
        return axis;
    }

    /** False hides the series (the legend entry stays so it can be switched on again). */
    public final boolean isVisible() {
        return visible.get();
    }

    public final void setVisible(boolean visible) {
        this.visible.set(visible);
    }

    public final BooleanProperty visibleProperty() {
        return visible;
    }

    /** The points, in the order they are drawn (by X). */
    public final ObservableList<ChartPoint> getPoints() {
        return points;
    }

    /** Increases whenever the series changed in any way. */
    final IntegerProperty revisionProperty() {
        return revision;
    }
}
