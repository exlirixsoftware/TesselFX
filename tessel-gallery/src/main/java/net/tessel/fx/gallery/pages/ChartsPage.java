package net.tessel.fx.gallery.pages;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Random;
import javafx.geometry.Orientation;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.PieChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Button;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import net.tessel.fx.ButtonStyle;
import net.tessel.fx.Severity;
import net.tessel.fx.Tessel;
import net.tessel.fx.charts.CartesianChart;
import net.tessel.fx.charts.ChartFrame;
import net.tessel.fx.charts.ChartSeries;
import net.tessel.fx.charts.DonutChart;
import net.tessel.fx.charts.RadialGauge;
import net.tessel.fx.charts.SeriesType;
import net.tessel.fx.charts.Sparkline;
import net.tessel.fx.charts.StatTile;
import net.tessel.fx.charts.YAxis;
import net.tessel.fx.gallery.Page;
import net.tessel.fx.icons.Icon;
import net.tessel.fx.icons.Symbol;

public class ChartsPage extends Page {

    private static final String[] MONTHS = {"Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"};

    private final Random random = new Random(11);

    public ChartsPage() {
        super("Charts", "Line, area, bar and scatter charts, donuts, gauges and sparklines - drawn in the theme colors.");

        // --- key figures
        FlowPane tiles = new FlowPane(16, 16,
                tile("Revenue", "$48,210", 4.2, "vs last month", true, 31, 33, 32, 38, 36, 41, 40, 44, 48),
                tile("Active users", "12,840", 12.8, "vs last month", true, 8, 9, 9, 11, 10, 12, 12, 13, 13),
                tile("Churn rate", "2.4%", 0.6, "vs last month", false, 2.1, 2.0, 2.3, 2.2, 2.0, 2.2, 2.3, 2.5, 2.4),
                tile("Avg. latency", "184 ms", -8.5, "vs last week", false, 240, 230, 225, 210, 205, 200, 196, 190, 184));
        tiles.setPrefWrapLength(1000);
        add(tiles);

        // --- bars with a target line
        CartesianChart revenue = new CartesianChart();
        revenue.setTitle("Revenue by month");
        revenue.setSubtitle("Thousands of dollars, this year against the target");
        revenue.getCategories().addAll(MONTHS);
        revenue.getSeries().add(new ChartSeries("Revenue", SeriesType.BAR, 31, 33, 32, 38, 36, 41, 40, 44, 48, 46, 52, 57));
        revenue.getSeries().add(new ChartSeries("Target", SeriesType.LINE, 30, 32, 34, 36, 38, 40, 42, 44, 46, 48, 50, 52));
        revenue.setYFormatter(v -> "$" + Math.round(v) + "k");
        revenue.setShowMarkers(false);
        revenue.setPrefHeight(300);
        add(section("Bars and a line", revenue,
                caption("Series of different types share the axes. Hover for the values; click a legend entry to hide a series.")));

        // --- stacked smooth areas
        CartesianChart traffic = new CartesianChart();
        traffic.setTitle("Visits");
        traffic.getCategories().addAll("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun");
        traffic.getSeries().add(area("Search", 420, 480, 510, 470, 530, 380, 340));
        traffic.getSeries().add(area("Direct", 260, 300, 280, 320, 310, 250, 230));
        traffic.getSeries().add(area("Social", 120, 160, 210, 180, 240, 300, 280));
        traffic.setStacked(true);
        traffic.setSmooth(true);
        traffic.setShowMarkers(false);
        traffic.setYTitle("Visits");
        traffic.setPrefHeight(280);
        add(section("Stacked areas", traffic));

        // --- grouped and stacked bars
        CartesianChart grouped = quarters("Grouped", false);
        grouped.setShowValueLabels(true);
        CartesianChart stackedBars = quarters("Stacked", true);
        HBox bars = new HBox(16, grouped, stackedBars);
        HBox.setHgrow(grouped, Priority.ALWAYS);
        HBox.setHgrow(stackedBars, Priority.ALWAYS);
        add(section("Grouped and stacked bars", bars));

        // --- a second value axis
        CartesianChart combo = new CartesianChart();
        combo.setTitle("Revenue and margin");
        combo.setSubtitle("Two scales: amounts on the left, a percentage on the right");
        combo.getCategories().addAll(MONTHS);
        ChartSeries amount = new ChartSeries("Revenue", SeriesType.BAR, 31, 33, 32, 38, 36, 41, 40, 44, 48, 46, 52, 57);
        ChartSeries margin = new ChartSeries("Margin", SeriesType.LINE, 18.2, 19.1, 17.8, 21.4, 20.2, 23.0, 22.1, 24.6, 26.3, 25.1, 27.8, 29.4);
        margin.setAxis(YAxis.SECONDARY);
        combo.getSeries().addAll(amount, margin);
        combo.setYFormatter(v -> "$" + Math.round(v) + "k");
        combo.setY2Formatter(v -> Math.round(v) + "%");
        combo.setYTitle("Revenue");
        combo.setY2Title("Margin");
        combo.setSmooth(true);
        combo.setPrefHeight(300);
        add(section("Two value axes", combo,
                caption("ChartSeries.setAxis(YAxis.SECONDARY) plots a series against its own scale on the right; each axis has its own "
                        + "range, title and number format.")));

        // --- horizontal bars
        CartesianChart rank = new CartesianChart();
        rank.setTitle("Top products");
        rank.setOrientation(Orientation.HORIZONTAL);
        rank.getCategories().addAll("Aurora desk lamp", "Nimbus speaker", "Pulse watch", "Orbit mouse", "Vertex keyboard", "Lumen monitor");
        rank.getSeries().add(new ChartSeries("Units sold", SeriesType.BAR, 1280, 1120, 940, 760, 610, 430));
        rank.setShowValueLabels(true);
        rank.setLegendPosition(ChartFrame.LegendPosition.NONE);
        rank.setPrefHeight(290);
        CartesianChart regions = new CartesianChart();
        regions.setTitle("Sales by region");
        regions.setOrientation(Orientation.HORIZONTAL);
        regions.setStacked(true);
        regions.getCategories().addAll("North", "South", "East", "West", "Central");
        regions.getSeries().add(new ChartSeries("Hardware", SeriesType.BAR, 42, 31, 55, 38, 24));
        regions.getSeries().add(new ChartSeries("Software", SeriesType.BAR, 28, 22, 31, 36, 19));
        regions.getSeries().add(new ChartSeries("Services", SeriesType.BAR, 12, 9, 17, 14, 8));
        regions.setPrefHeight(290);
        HBox horizontal = new HBox(16, rank, regions);
        HBox.setHgrow(rank, Priority.ALWAYS);
        HBox.setHgrow(regions, Priority.ALWAYS);
        add(section("Horizontal bars", horizontal,
                caption("setOrientation(Orientation.HORIZONTAL): one row per category, the first at the top. Good for long names and rankings.")));

        // --- time axes
        CartesianChart day = new CartesianChart();
        day.setTitle("Server load");
        day.setSubtitle("The last 24 hours, one point every 15 minutes");
        day.setTimeAxis(true);
        day.setSmooth(true);
        day.setShowMarkers(false);
        ChartSeries cpuLoad = new ChartSeries("CPU", SeriesType.AREA);
        ChartSeries memoryLoad = new ChartSeries("Memory", SeriesType.LINE);
        Instant start = Instant.now().truncatedTo(ChronoUnit.HOURS).minus(24, ChronoUnit.HOURS);
        for (int i = 0; i <= 96; i++) {
            Instant t = start.plus(i * 15L, ChronoUnit.MINUTES);
            double hours = i / 4.0;
            cpuLoad.add(t, ChartsPage.clamp(38 + 24 * Math.sin((hours - 6) / 24 * 2 * Math.PI) + random.nextGaussian() * 5, 4, 98));
            memoryLoad.add(t, 52 + i * 0.12 + random.nextGaussian() * 1.5);
        }
        day.getSeries().addAll(cpuLoad, memoryLoad);
        day.setYFormatter(v -> Math.round(v) + "%");
        day.setYMin(0);
        day.setYMax(100);
        day.setPrefHeight(280);
        CartesianChart signups = new CartesianChart();
        signups.setTitle("Daily sign-ups");
        signups.setSubtitle("The last 90 days: the axis switches to weeks and months by itself");
        signups.setTimeAxis(true);
        signups.setShowMarkers(false);
        ChartSeries people = new ChartSeries("Sign-ups", SeriesType.BAR);
        LocalDate first = LocalDate.now().minusDays(89);
        for (int i = 0; i < 90; i++) {
            LocalDate d = first.plusDays(i);
            boolean weekend = d.getDayOfWeek().getValue() >= 6;
            people.add(d, Math.max(2, 40 + i * 0.35 - (weekend ? 18 : 0) + random.nextGaussian() * 6));
        }
        signups.getSeries().add(people);
        signups.setLegendPosition(ChartFrame.LegendPosition.NONE);
        signups.setPrefHeight(280);
        VBox timeCharts = new VBox(16, day, signups);
        add(section("Time axes", timeCharts,
                caption("setTimeAxis(true) reads X as epoch milliseconds (ChartSeries.add(Instant | LocalDateTime | LocalDate, y) does it for you) "
                        + "and puts ticks on whole hours, days, Mondays or months, in the chart's time zone.")));

        // --- numeric X, scatter with a trend line
        CartesianChart scatter = new CartesianChart();
        scatter.setTitle("Response time against load");
        ChartSeries a = new ChartSeries("Server A", SeriesType.SCATTER);
        ChartSeries b = new ChartSeries("Server B", SeriesType.SCATTER);
        ChartSeries trend = new ChartSeries("Trend (A)", SeriesType.LINE);
        for (int i = 0; i < 40; i++) {
            double x = 10 + random.nextDouble() * 90;
            a.add(x, 40 + x * 1.4 + random.nextGaussian() * 14);
            double x2 = 10 + random.nextDouble() * 90;
            b.add(x2, 20 + x2 * 0.9 + random.nextGaussian() * 10);
        }
        trend.add(10, 54).add(100, 180);
        scatter.getSeries().addAll(a, b, trend);
        scatter.setXTitle("Requests per second");
        scatter.setYTitle("Latency (ms)");
        scatter.setShowMarkers(false);
        scatter.setPrefHeight(300);
        add(section("Scatter with a numeric X axis", scatter));

        // --- donut and pie
        DonutChart donut = new DonutChart();
        donut.setTitle("Traffic by source");
        donut.addSlice("Search", 4200);
        donut.addSlice("Direct", 2100);
        donut.addSlice("Social", 1300);
        donut.addSlice("Email", 760);
        donut.addSlice("Other", 340);
        donut.setCenterSubText("visits");
        donut.setPrefHeight(260);
        DonutChart pie = new DonutChart();
        pie.setTitle("Browsers");
        pie.setInnerRadius(0);
        pie.addSlice("Chrome", 64);
        pie.addSlice("Safari", 19);
        pie.addSlice("Edge", 8);
        pie.addSlice("Firefox", 6);
        pie.addSlice("Other", 3);
        pie.setValueFormatter(v -> Math.round(v) + "%");
        pie.setLegendShowsShare(false);
        pie.setPrefHeight(260);
        HBox rings = new HBox(16, donut, pie);
        HBox.setHgrow(donut, Priority.ALWAYS);
        HBox.setHgrow(pie, Priority.ALWAYS);
        add(section("Donut and pie", rings, caption("Hover a slice; click a legend entry to leave a slice out.")));

        // --- gauges
        RadialGauge cpu = gauge("CPU", 72, true);
        RadialGauge memory = gauge("Memory", 41, true);
        RadialGauge disk = gauge("Disk", 93, true);
        RadialGauge score = new RadialGauge();
        score.setLabel("Score");
        score.setMax(10);
        score.setValue(7.8);
        FlowPane gauges = new FlowPane(24, 12, cpu, memory, disk, score);
        Button randomize = new Button("Randomize");
        randomize.setGraphic(new Icon(Symbol.REFRESH, 16));
        randomize.setOnAction(e -> {
            cpu.setValue(5 + random.nextInt(95));
            memory.setValue(5 + random.nextInt(95));
            disk.setValue(5 + random.nextInt(95));
            score.setValue(Math.round(random.nextDouble() * 100) / 10.0);
        });
        add(section("Gauges", gauges, new HBox(randomize),
                caption("The arc takes the color of the zone the value is in, and animates when the value changes.")));

        // --- sparklines
        Sparkline line = new Sparkline(3, 5, 4, 8, 7, 11, 9, 14, 12, 16);
        line.setKind(Sparkline.Kind.LINE);
        Sparkline area = new Sparkline(3, 5, 4, 8, 7, 11, 9, 14, 12, 16);
        Sparkline barSpark = new Sparkline(3, 5, 4, 8, 7, 11, 9, 14, 12, 16);
        barSpark.setKind(Sparkline.Kind.BAR);
        add(section("Sparklines", new FlowPane(24, 12, line, area, barSpark)));

        // --- live data
        CartesianChart live = new CartesianChart();
        live.setTitle("Live data");
        live.setTimeAxis(true);
        live.setSmooth(true);
        live.setShowMarkers(false);
        live.setAnimate(false);
        live.setPrefHeight(240);
        ChartSeries stream = new ChartSeries("Requests", SeriesType.AREA);
        ChartSeries errors = new ChartSeries("Errors", SeriesType.LINE);
        Instant begin = Instant.now().truncatedTo(ChronoUnit.MINUTES).minus(30, ChronoUnit.MINUTES);
        for (int i = 0; i < 30; i++) {
            Instant t = begin.plus(i, ChronoUnit.MINUTES);
            stream.add(t, 200 + random.nextInt(80));
            errors.add(t, 8 + random.nextInt(12));
        }
        live.getSeries().addAll(stream, errors);
        Button push = Tessel.style(new Button("Add a point"), ButtonStyle.ACCENT);
        int[] next = {30};
        push.setOnAction(e -> {
            Instant t = begin.plus(next[0]++, ChronoUnit.MINUTES);
            stream.add(t, 200 + random.nextInt(80));
            errors.add(t, 8 + random.nextInt(12));
            if (stream.getPoints().size() > 45) {
                stream.getPoints().remove(0);
                errors.getPoints().remove(0);
            }
        });
        Button reset = new Button("Replay animation");
        reset.setOnAction(e -> live.replay());
        add(section("Updating a chart", live, new HBox(8, push, reset),
                caption("Adding or changing points redraws the chart at once; with animate off it does not replay the grow-in.")));

        // --- JavaFX charts
        add(section("The charts that come with JavaFX", builtIn(),
                caption("LineChart, BarChart and PieChart are restyled by the same style sheet and use the same series colors.")));
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private StatTile tile(String title, String value, double delta, String caption, boolean positiveIsGood, double... trend) {
        StatTile t = new StatTile(title, value);
        t.setDelta(delta);
        t.setDeltaCaption(caption);
        t.setPositiveIsGood(positiveIsGood);
        t.setTrend(trend);
        t.setPrefWidth(240);
        return t;
    }

    private static ChartSeries area(String name, double... values) {
        return new ChartSeries(name, SeriesType.AREA, values);
    }

    private CartesianChart quarters(String title, boolean stacked) {
        CartesianChart c = new CartesianChart();
        c.setTitle(title);
        c.getCategories().addAll("Q1", "Q2", "Q3", "Q4");
        c.getSeries().add(new ChartSeries("Hardware", SeriesType.BAR, 42, 38, 51, 60));
        c.getSeries().add(new ChartSeries("Software", SeriesType.BAR, 28, 35, 40, 47));
        c.getSeries().add(new ChartSeries("Services", SeriesType.BAR, 15, 18, 22, 26));
        c.setStacked(stacked);
        c.setPrefHeight(280);
        return c;
    }

    private RadialGauge gauge(String label, double value, boolean zones) {
        RadialGauge g = new RadialGauge();
        g.setLabel(label);
        g.setValueFormatter(v -> Math.round(v) + "%");
        if (zones) {
            g.addZone(60, Severity.SUCCESS);
            g.addZone(85, Severity.WARNING);
            g.addZone(100, Severity.ERROR);
        }
        g.setValue(value);
        return g;
    }

    private HBox builtIn() {
        CategoryAxis x = new CategoryAxis();
        NumberAxis y = new NumberAxis();
        LineChart<String, Number> line = new LineChart<>(x, y);
        line.setTitle("LineChart");
        line.setCreateSymbols(true);
        line.setPrefHeight(260);
        XYChart.Series<String, Number> s1 = new XYChart.Series<>();
        s1.setName("2025");
        XYChart.Series<String, Number> s2 = new XYChart.Series<>();
        s2.setName("2026");
        for (int i = 0; i < 6; i++) {
            s1.getData().add(new XYChart.Data<>(MONTHS[i], 20 + random.nextInt(30)));
            s2.getData().add(new XYChart.Data<>(MONTHS[i], 30 + random.nextInt(30)));
        }
        line.getData().add(s1);
        line.getData().add(s2);

        BarChart<String, Number> bar = new BarChart<>(new CategoryAxis(), new NumberAxis());
        bar.setTitle("BarChart");
        bar.setPrefHeight(260);
        XYChart.Series<String, Number> b1 = new XYChart.Series<>();
        b1.setName("Units");
        for (int i = 0; i < 5; i++) {
            b1.getData().add(new XYChart.Data<>(MONTHS[i], 10 + random.nextInt(40)));
        }
        bar.getData().add(b1);

        PieChart pie = new PieChart();
        pie.setTitle("PieChart");
        pie.setPrefHeight(260);
        pie.getData().add(new PieChart.Data("A", 40));
        pie.getData().add(new PieChart.Data("B", 25));
        pie.getData().add(new PieChart.Data("C", 20));
        pie.getData().add(new PieChart.Data("D", 15));

        HBox row = new HBox(12, line, bar, pie);
        HBox.setHgrow(line, Priority.ALWAYS);
        HBox.setHgrow(bar, Priority.ALWAYS);
        HBox.setHgrow(pie, Priority.ALWAYS);
        return row;
    }
}
