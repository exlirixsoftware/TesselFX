package net.tessel.fx.charts;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.beans.value.ChangeListener;
import javafx.css.PseudoClass;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import net.tessel.fx.Palette;
import net.tessel.fx.Tessel;

/**
 * What the chart components that have a plot area share: an optional title and subtitle, the plot in the middle, and a
 * legend that can sit on any side. Clicking a legend entry hides or shows its series or slice.
 */
public abstract class ChartFrame extends BorderPane {

    /** Where the legend is drawn. */
    public enum LegendPosition { NONE, TOP, BOTTOM, LEFT, RIGHT }

    /** One entry of the legend. */
    static final class LegendEntry {
        final String name;
        final Supplier<Color> color;
        final Supplier<Boolean> visible;
        final Consumer<Boolean> setVisible;
        final String trailing;

        LegendEntry(String name, Supplier<Color> color, Supplier<Boolean> visible, Consumer<Boolean> setVisible, String trailing) {
            this.name = name;
            this.color = color;
            this.visible = visible;
            this.setVisible = setVisible;
            this.trailing = trailing;
        }
    }

    private static final PseudoClass OFF = PseudoClass.getPseudoClass("off");

    private final StringProperty title = new SimpleStringProperty("");
    private final StringProperty subtitle = new SimpleStringProperty("");
    private final ObjectProperty<LegendPosition> legendPosition = new SimpleObjectProperty<>(LegendPosition.BOTTOM);
    private final Label titleLabel = new Label();
    private final Label subtitleLabel = new Label();
    private final VBox header = new VBox(2, titleLabel, subtitleLabel);
    private final VBox top = new VBox(8, header);
    private final PlotRegion plot;
    private final ChangeListener<Palette> paletteListener = (o, a, b) -> rebuildLegend();
    private Node legend;
    private boolean legendPending;

    ChartFrame(PlotRegion plot, LegendPosition defaultLegend) {
        this.plot = plot;
        getStyleClass().add("tsl-chart");
        titleLabel.getStyleClass().addAll("tsl-chart-title", "tsl-semibold");
        subtitleLabel.getStyleClass().add("tsl-chart-subtitle");
        titleLabel.textProperty().bind(title);
        subtitleLabel.textProperty().bind(subtitle);
        titleLabel.managedProperty().bind(titleLabel.visibleProperty());
        titleLabel.visibleProperty().bind(title.isNotEmpty());
        subtitleLabel.managedProperty().bind(subtitleLabel.visibleProperty());
        subtitleLabel.visibleProperty().bind(subtitle.isNotEmpty());
        header.managedProperty().bind(header.visibleProperty());
        header.visibleProperty().bind(title.isNotEmpty().or(subtitle.isNotEmpty()));
        setTop(top);
        setCenter(plot);
        legendPosition.set(defaultLegend);
        legendPosition.addListener((o, a, b) -> rebuildLegend());
        sceneProperty().addListener((o, was, scene) -> {
            if (scene == null) {
                Tessel.paletteProperty().removeListener(paletteListener);
            } else {
                Tessel.paletteProperty().addListener(paletteListener);
                rebuildLegend();
            }
        });
    }

    /** The legend entries, in order. */
    abstract List<LegendEntry> legendEntries();

    /** Redraws the plot and the legend after the data changed. */
    final void invalidate() {
        plot.redraw();
        if (!legendPending) {
            legendPending = true;
            javafx.application.Platform.runLater(() -> {
                legendPending = false;
                rebuildLegend();
            });
        }
    }

    final PlotRegion plot() {
        return plot;
    }

    private void rebuildLegend() {
        top.getChildren().retainAll(header);
        setBottom(null);
        setLeft(null);
        setRight(null);
        legend = null;
        LegendPosition pos = getLegendPosition();
        List<LegendEntry> entries = legendEntries();
        if (pos == LegendPosition.NONE || entries.isEmpty()) {
            return;
        }
        boolean vertical = pos == LegendPosition.LEFT || pos == LegendPosition.RIGHT;
        Pane box;
        if (vertical) {
            VBox v = new VBox(4);
            v.setAlignment(Pos.CENTER_LEFT);
            box = v;
        } else {
            FlowPane f = new FlowPane(6, 4);
            f.setAlignment(Pos.CENTER_LEFT);
            box = f;
        }
        box.getStyleClass().addAll("tsl-legend", vertical ? "tsl-legend-vertical" : "tsl-legend-horizontal");
        for (LegendEntry e : entries) {
            box.getChildren().add(item(e, vertical));
        }
        legend = box;
        switch (pos) {
            case TOP:
                top.getChildren().add(box);
                break;
            case LEFT:
                setLeft(box);
                break;
            case RIGHT:
                setRight(box);
                break;
            default:
                setBottom(box);
                break;
        }
    }

    private Node item(LegendEntry e, boolean vertical) {
        Region dot = new Region();
        dot.getStyleClass().add("tsl-legend-dot");
        dot.setStyle("-fx-background-color: " + Palette.css(e.color.get()) + ";");
        Label name = new Label(e.name);
        name.getStyleClass().add("tsl-legend-label");
        HBox item = new HBox(8, dot, name);
        item.setAlignment(Pos.CENTER_LEFT);
        item.getStyleClass().add("tsl-legend-item");
        if (e.trailing != null && !e.trailing.isEmpty()) {
            Region grow = new Region();
            HBox.setHgrow(grow, Priority.ALWAYS);
            grow.setMinWidth(12);
            Label trailing = new Label(e.trailing);
            trailing.getStyleClass().add("tsl-legend-value");
            item.getChildren().addAll(grow, trailing);
        }
        item.pseudoClassStateChanged(OFF, !e.visible.get());
        if (e.setVisible != null) {
            item.setFocusTraversable(true);
            item.setOnMouseClicked(ev -> {
                if (ev.getButton() == MouseButton.PRIMARY) {
                    e.setVisible.accept(!e.visible.get());
                }
            });
            item.setOnKeyPressed(ev -> {
                if (ev.getCode() == KeyCode.SPACE || ev.getCode() == KeyCode.ENTER) {
                    e.setVisible.accept(!e.visible.get());
                    ev.consume();
                }
            });
            item.getStyleClass().add("tsl-legend-toggle");
        }
        return item;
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

    public final String getSubtitle() {
        return subtitle.get();
    }

    public final void setSubtitle(String subtitle) {
        this.subtitle.set(subtitle == null ? "" : subtitle);
    }

    public final StringProperty subtitleProperty() {
        return subtitle;
    }

    public final LegendPosition getLegendPosition() {
        return legendPosition.get();
    }

    public final void setLegendPosition(LegendPosition position) {
        legendPosition.set(position == null ? LegendPosition.NONE : position);
    }

    public final ObjectProperty<LegendPosition> legendPositionProperty() {
        return legendPosition;
    }

    /** True (the default) to grow the chart in the first time it is shown. */
    public final boolean isAnimate() {
        return plot.isAnimate();
    }

    public final void setAnimate(boolean animate) {
        plot.setAnimate(animate);
    }

    /** Plays the grow-in animation again, for example after new data was loaded. */
    public final void replay() {
        plot.replay();
    }
}
