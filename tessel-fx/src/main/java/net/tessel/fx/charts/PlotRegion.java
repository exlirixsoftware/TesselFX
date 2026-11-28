package net.tessel.fx.charts;

import java.util.List;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.value.ChangeListener;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.layout.Region;
import javafx.util.Duration;
import net.tessel.fx.Palette;
import net.tessel.fx.Tessel;

/**
 * The drawing surface of a chart: a canvas that fills the region, is redrawn when something changes or the theme
 * changes, plays a grow-in animation the first time it is shown, and hosts the tooltip.
 */
abstract class PlotRegion extends Region {

    private final Canvas canvas = new Canvas();
    private final ChartTooltip tooltip = new ChartTooltip();
    private final DoubleProperty progress = new SimpleDoubleProperty(1);
    private final BooleanProperty animate = new SimpleBooleanProperty(true);
    private final ChangeListener<Palette> paletteListener = (o, a, b) -> redraw();
    private Timeline entry;
    private boolean entered;
    private boolean pending;
    private boolean dirty;

    PlotRegion() {
        getStyleClass().add("tsl-chart-plot");
        getChildren().addAll(canvas, tooltip);
        canvas.setMouseTransparent(true);
        progress.addListener((o, a, b) -> paint());
        sceneProperty().addListener((o, was, scene) -> {
            if (scene == null) {
                Tessel.paletteProperty().removeListener(paletteListener);
                if (entry != null) {
                    entry.stop();
                }
            } else {
                Tessel.paletteProperty().addListener(paletteListener);
                if (!entered) {
                    entered = true;
                    playEntry();
                }
                redraw();
            }
        });
        setMinSize(40, 24);
    }

    /** Draws the chart. {@code progress} goes from 0 to 1 while the grow-in animation runs. */
    abstract void draw(GraphicsContext gc, double w, double h, Palette palette, double progress);

    /** Plays the grow-in animation again. */
    public final void replay() {
        playEntry();
    }

    private void playEntry() {
        if (entry != null) {
            entry.stop();
        }
        if (!animate.get() || getScene() == null) {
            progress.set(1);
            return;
        }
        progress.set(0);
        entry = new Timeline(new KeyFrame(Duration.millis(750), new KeyValue(progress, 1, Interpolator.EASE_OUT)));
        entry.play();
    }

    /** Asks for a redraw; several requests before the next pulse give one redraw. */
    final void redraw() {
        dirty = true;
        if (pending) {
            return;
        }
        pending = true;
        Platform.runLater(() -> {
            pending = false;
            paint();
        });
    }

    /** Draws now if a redraw was asked for but has not happened yet, so hit testing sees the current data. */
    final void flush() {
        if (dirty) {
            paint();
        }
    }

    final void paint() {
        dirty = false;
        double w = getWidth();
        double h = getHeight();
        if (w < 2 || h < 2) {
            return;
        }
        if (canvas.getWidth() != w || canvas.getHeight() != h) {
            canvas.setWidth(w);
            canvas.setHeight(h);
        }
        GraphicsContext gc = canvas.getGraphicsContext2D();
        gc.clearRect(0, 0, w, h);
        gc.save();
        try {
            draw(gc, w, h, Tessel.palette(), progress.get());
        } finally {
            gc.restore();
        }
    }

    final void showTooltip(String title, List<ChartTooltip.Row> rows, double x, double y) {
        tooltip.setContent(title, rows);
        tooltip.showNear(x, y, getWidth(), getHeight());
    }

    final void hideTooltip() {
        tooltip.hideTooltip();
    }

    @Override
    protected void layoutChildren() {
        paint();
    }

    @Override
    protected double computePrefWidth(double height) {
        return 360;
    }

    @Override
    protected double computePrefHeight(double width) {
        return 220;
    }

    /** True (the default) to grow the chart in the first time it is shown. */
    public final boolean isAnimate() {
        return animate.get();
    }

    public final void setAnimate(boolean animate) {
        this.animate.set(animate);
    }

    public final BooleanProperty animateProperty() {
        return animate;
    }
}
