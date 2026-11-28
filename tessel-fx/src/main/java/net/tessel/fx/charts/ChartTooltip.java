package net.tessel.fx.charts;

import java.util.List;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import net.tessel.fx.Palette;

/** The card that follows the pointer over a chart: a title and one row per series or slice. Styled by the style sheet. */
final class ChartTooltip extends VBox {

    /** One line of the tooltip. {@code color} may be null for a line without a dot. */
    static final class Row {
        final Color color;
        final String name;
        final String value;

        Row(Color color, String name, String value) {
            this.color = color;
            this.name = name;
            this.value = value;
        }
    }

    ChartTooltip() {
        super(4);
        getStyleClass().add("tsl-chart-tooltip");
        setManaged(false);
        setMouseTransparent(true);
        setVisible(false);
    }

    void setContent(String title, List<Row> rows) {
        getChildren().clear();
        if (title != null && !title.isEmpty()) {
            Label t = new Label(title);
            t.getStyleClass().addAll("tsl-chart-tooltip-title", "tsl-semibold");
            getChildren().add(t);
        }
        for (Row r : rows) {
            HBox line = new HBox(8);
            line.setAlignment(Pos.CENTER_LEFT);
            if (r.color != null) {
                Region dot = new Region();
                dot.getStyleClass().add("tsl-chart-tooltip-dot");
                dot.setStyle("-fx-background-color: " + Palette.css(r.color) + ";");
                line.getChildren().add(dot);
            }
            Label name = new Label(r.name);
            name.getStyleClass().add("tsl-chart-tooltip-name");
            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);
            Label value = new Label(r.value);
            value.getStyleClass().addAll("tsl-chart-tooltip-value", "tsl-semibold");
            line.getChildren().addAll(name, spacer, value);
            getChildren().add(line);
        }
    }

    /** Shows the tooltip near a point of its parent, flipping to the other side where it would leave the parent. */
    void showNear(double x, double y, double parentWidth, double parentHeight) {
        setVisible(true);
        applyCss();
        autosize();
        double w = getWidth();
        double h = getHeight();
        double px = x + 16;
        if (px + w > parentWidth - 4) {
            px = x - w - 16;
        }
        double py = y - h / 2;
        px = ChartMath.clamp(px, 4, Math.max(4, parentWidth - w - 4));
        py = ChartMath.clamp(py, 4, Math.max(4, parentHeight - h - 4));
        relocate(px, py);
    }

    void hideTooltip() {
        setVisible(false);
    }
}
