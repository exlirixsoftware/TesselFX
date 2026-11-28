package net.tessel.fx.charts;

import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import net.tessel.fx.icons.Icon;
import net.tessel.fx.icons.Symbol;

/**
 * A card for one key figure: a title, the value, how it changed, and a {@link Sparkline} of its history.
 *
 * <pre>{@code
 * StatTile revenue = new StatTile("Revenue", "$48,210");
 * revenue.setDelta(4.2);                        // +4.2 %, green because up is good
 * revenue.setDeltaCaption("vs last month");
 * revenue.setTrend(31, 33, 32, 38, 41, 40, 48);
 * }</pre>
 */
public class StatTile extends HBox {

    private final StringProperty title = new SimpleStringProperty("");
    private final StringProperty value = new SimpleStringProperty("");
    private final DoubleProperty delta = new SimpleDoubleProperty(Double.NaN);
    private final StringProperty deltaCaption = new SimpleStringProperty("");
    private final BooleanProperty positiveIsGood = new SimpleBooleanProperty(true);

    private final Sparkline sparkline = new Sparkline();
    private final HBox deltaRow = new HBox(4);
    private final StackPane arrow = new StackPane();
    private final Label deltaLabel = new Label();
    private final Label captionLabel = new Label();

    public StatTile(String title, String value) {
        getStyleClass().addAll("tsl-card", "tsl-stat-tile");
        setAlignment(Pos.CENTER_LEFT);
        setSpacing(16);

        Label titleLabel = new Label();
        titleLabel.getStyleClass().add("tsl-stat-title");
        titleLabel.textProperty().bind(this.title);
        Label valueLabel = new Label();
        valueLabel.getStyleClass().addAll("tsl-stat-value", "tsl-semibold");
        valueLabel.textProperty().bind(this.value);
        deltaLabel.getStyleClass().addAll("tsl-stat-delta", "tsl-semibold");
        captionLabel.getStyleClass().add("tsl-stat-caption");
        deltaRow.getChildren().addAll(arrow, deltaLabel);
        deltaRow.setAlignment(Pos.CENTER_LEFT);
        deltaRow.getStyleClass().add("tsl-stat-delta-row");
        deltaRow.managedProperty().bind(deltaRow.visibleProperty());
        deltaRow.setVisible(false);

        captionLabel.managedProperty().bind(captionLabel.visibleProperty());
        captionLabel.setVisible(false);
        VBox text = new VBox(2, titleLabel, valueLabel, deltaRow, captionLabel);
        text.setAlignment(Pos.CENTER_LEFT);
        text.setMinWidth(Region.USE_PREF_SIZE);
        HBox.setHgrow(text, Priority.ALWAYS);

        sparkline.setPrefSize(96, 44);
        sparkline.setMinWidth(56);
        sparkline.managedProperty().bind(sparkline.visibleProperty());
        sparkline.setVisible(false);
        Region spacer = new Region();
        getChildren().addAll(text, spacer, sparkline);
        HBox.setHgrow(spacer, Priority.SOMETIMES);
        spacer.setMinWidth(0);

        this.delta.addListener(o -> updateDelta());
        this.deltaCaption.addListener(o -> updateDelta());
        this.positiveIsGood.addListener(o -> updateDelta());
        setTitle(title);
        setValue(value);
    }

    private void updateDelta() {
        double d = delta.get();
        deltaRow.getStyleClass().removeAll("tsl-delta-good", "tsl-delta-bad", "tsl-delta-neutral");
        arrow.getChildren().clear();
        deltaRow.setVisible(!Double.isNaN(d));
        if (Double.isNaN(d)) {
            captionLabel.setVisible(false);
            return;
        }
        String sign = d > 0 ? "+" : d < 0 ? "-" : "";
        deltaLabel.setText(sign + ChartMath.number(Math.abs(d), 1) + "%");
        captionLabel.setText(deltaCaption.get());
        captionLabel.setVisible(!deltaCaption.get().isEmpty());
        if (d != 0) {
            arrow.getChildren().add(new Icon(d > 0 ? Symbol.UP : Symbol.DOWN, 14));
        }
        boolean good = (d > 0) == positiveIsGood.get();
        deltaRow.getStyleClass().add(d == 0 ? "tsl-delta-neutral" : good ? "tsl-delta-good" : "tsl-delta-bad");
    }

    /** Sets the history shown as a sparkline; no values hides it. */
    public final void setTrend(double... values) {
        sparkline.setValues(values);
        sparkline.setVisible(values.length > 0);
    }

    /** The sparkline, to change its kind or color. */
    public final Sparkline getSparkline() {
        return sparkline;
    }

    public final String getTitle() {
        return title.get();
    }

    public final void setTitle(String title) {
        this.title.set(title == null ? "" : title);
    }

    public final StringProperty titleProperty() {
        return title;
    }

    /** The figure, already formatted ("$48,210", "1.2M"). */
    public final String getValue() {
        return value.get();
    }

    public final void setValue(String value) {
        this.value.set(value == null ? "" : value);
    }

    public final StringProperty valueProperty() {
        return value;
    }

    /** The change in percent (positive up, negative down), or NaN (the default) for none. */
    public final double getDelta() {
        return delta.get();
    }

    public final void setDelta(double percent) {
        delta.set(percent);
    }

    public final DoubleProperty deltaProperty() {
        return delta;
    }

    /** The text after the change ("vs last month"). */
    public final String getDeltaCaption() {
        return deltaCaption.get();
    }

    public final void setDeltaCaption(String caption) {
        deltaCaption.set(caption == null ? "" : caption);
    }

    public final StringProperty deltaCaptionProperty() {
        return deltaCaption;
    }

    /** True (the default) when an increase is good news (green); false for costs, errors and the like. */
    public final boolean isPositiveIsGood() {
        return positiveIsGood.get();
    }

    public final void setPositiveIsGood(boolean positiveIsGood) {
        this.positiveIsGood.set(positiveIsGood);
    }

    public final BooleanProperty positiveIsGoodProperty() {
        return positiveIsGood;
    }
}
