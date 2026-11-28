package net.tessel.fx.charts;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javafx.scene.text.Font;
import javafx.scene.text.Text;

/** Numbers behind the charts: axis scales, number formatting, curve smoothing and text measuring. */
final class ChartMath {

    private static final Text MEASURE = new Text();

    private ChartMath() {
    }

    /** An axis range with its tick positions. */
    static final class Scale {
        final double min;
        final double max;
        final double step;
        final List<Double> ticks;

        Scale(double min, double max, double step, List<Double> ticks) {
            this.min = min;
            this.max = max;
            this.step = step;
            this.ticks = ticks;
        }
    }

    /**
     * A "nice" axis for the data range: the step is 1, 2, 2.5 or 5 times a power of ten, and the range is widened to
     * whole steps. A fixed bound ({@code fixedMin} / {@code fixedMax} not NaN) is kept as it is.
     */
    static Scale niceScale(double min, double max, int maxTicks, double fixedMin, double fixedMax) {
        double lo = Double.isNaN(fixedMin) ? min : fixedMin;
        double hi = Double.isNaN(fixedMax) ? max : fixedMax;
        if (!(hi > lo)) {
            // a single value (or an empty range): show a little room around it
            double pad = lo == 0 ? 1 : Math.abs(lo) * 0.1;
            if (Double.isNaN(fixedMin)) {
                lo -= pad;
            }
            if (Double.isNaN(fixedMax)) {
                hi += pad;
            }
            if (!(hi > lo)) {
                hi = lo + 1;
            }
        }
        int count = Math.max(2, maxTicks);
        double step = niceStep((hi - lo) / (count - 1));
        double niceLo = Double.isNaN(fixedMin) ? Math.floor(lo / step + 1e-9) * step : lo;
        double niceHi = Double.isNaN(fixedMax) ? Math.ceil(hi / step - 1e-9) * step : hi;
        List<Double> ticks = new ArrayList<>();
        long first = (long) Math.ceil(niceLo / step - 1e-9);
        for (long i = first; i * step <= niceHi + step * 1e-9; i++) {
            ticks.add(clean(i * step, step));
        }
        return new Scale(clean(niceLo, step), clean(niceHi, step), step, ticks);
    }

    /** The nearest "nice" step (1, 2, 2.5, 5 or 10 times a power of ten) that is not smaller than the raw step. */
    static double niceStep(double raw) {
        if (!(raw > 0) || Double.isInfinite(raw)) {
            return 1;
        }
        double exponent = Math.floor(Math.log10(raw));
        double base = Math.pow(10, exponent);
        double fraction = raw / base;
        double nice;
        if (fraction <= 1 + 1e-9) {
            nice = 1;
        } else if (fraction <= 2 + 1e-9) {
            nice = 2;
        } else if (fraction <= 2.5 + 1e-9) {
            nice = 2.5;
        } else if (fraction <= 5 + 1e-9) {
            nice = 5;
        } else {
            nice = 10;
        }
        return nice * base;
    }

    /** Removes binary noise such as 0.30000000000000004 by rounding to the precision the step needs. */
    private static double clean(double v, double step) {
        int digits = Math.max(0, Math.min(10, decimals(step) + 1));
        return BigDecimal.valueOf(v).setScale(digits, java.math.RoundingMode.HALF_UP).doubleValue();
    }

    /** The number of digits after the decimal point that a step needs to be written exactly (0.25 needs 2). */
    static int decimals(double step) {
        if (step >= 1) {
            return 0;
        }
        return Math.max(0, Math.min(8, BigDecimal.valueOf(step).stripTrailingZeros().scale()));
    }

    /** 1,234.5 with up to {@code maxDecimals} digits after the point (locale aware, trailing zeros dropped). */
    static String number(double v, int maxDecimals) {
        if (Double.isNaN(v) || Double.isInfinite(v)) {
            return "";
        }
        DecimalFormat f = new DecimalFormat("#,##0", DecimalFormatSymbols.getInstance(Locale.getDefault()));
        f.setMaximumFractionDigits(Math.max(0, maxDecimals));
        f.setMinimumFractionDigits(0);
        return f.format(v == 0 ? 0 : v); // no "-0"
    }

    /** 1.2K, 3.4M, 5B: a short form for axis labels. Values below 1000 keep their digits. */
    static String compact(double v) {
        double a = Math.abs(v);
        if (a >= 1e9) {
            return trim(v / 1e9) + "B";
        }
        if (a >= 1e6) {
            return trim(v / 1e6) + "M";
        }
        if (a >= 1e3) {
            return trim(v / 1e3) + "K";
        }
        return number(v, a < 1 ? 3 : 2);
    }

    private static String trim(double v) {
        return number(v, Math.abs(v) < 10 ? 1 : 0);
    }

    /** A tick label: compact for big axes, otherwise exactly the digits the step needs. */
    static String tick(double v, double step, double axisMax) {
        if (Math.max(Math.abs(axisMax), Math.abs(v)) >= 10000 && step >= 1) {
            return compact(v);
        }
        return number(v, decimals(step));
    }

    /**
     * Slopes for a curve through the points that never overshoots (the monotone cubic method of Fritsch and Carlson).
     * {@code x} must be strictly increasing or strictly decreasing.
     */
    static double[] monotoneSlopes(double[] x, double[] y) {
        int n = x.length;
        double[] m = new double[n];
        if (n < 2) {
            return m;
        }
        double[] d = new double[n - 1];
        for (int i = 0; i < n - 1; i++) {
            double dx = x[i + 1] - x[i];
            d[i] = dx == 0 ? 0 : (y[i + 1] - y[i]) / dx;
        }
        m[0] = d[0];
        m[n - 1] = d[n - 2];
        for (int i = 1; i < n - 1; i++) {
            m[i] = d[i - 1] * d[i] > 0 ? (d[i - 1] + d[i]) / 2 : 0;
        }
        for (int i = 0; i < n - 1; i++) {
            if (d[i] == 0) {
                m[i] = 0;
                m[i + 1] = 0;
                continue;
            }
            double a = m[i] / d[i];
            double b = m[i + 1] / d[i];
            double s = a * a + b * b;
            if (s > 9) {
                double t = 3 / Math.sqrt(s);
                m[i] = t * a * d[i];
                m[i + 1] = t * b * d[i];
            }
        }
        return m;
    }

    /** The width of a text in a font. */
    static double textWidth(String text, Font font) {
        MEASURE.setText(text);
        MEASURE.setFont(font);
        return MEASURE.getLayoutBounds().getWidth();
    }

    // ------------------------------------------------------------------ time axis

    /** The ticks of a time axis (epoch milliseconds) and how to write them. */
    static final class TimeScale {
        final List<Double> ticks;
        final ChronoUnit unit;
        final int count;
        /** The pattern of the tick labels, and of the longer text in a tooltip. */
        final String pattern;
        final String detailPattern;

        TimeScale(List<Double> ticks, ChronoUnit unit, int count, String pattern, String detailPattern) {
            this.ticks = ticks;
            this.unit = unit;
            this.count = count;
            this.pattern = pattern;
            this.detailPattern = detailPattern;
        }
    }

    private static final class Step {
        final ChronoUnit unit;
        final int count;
        final String pattern;
        final String detail;

        Step(ChronoUnit unit, int count, String pattern, String detail) {
            this.unit = unit;
            this.count = count;
            this.pattern = pattern;
            this.detail = detail;
        }
    }

    private static final Step[] STEPS = {
            new Step(ChronoUnit.SECONDS, 1, "HH:mm:ss", "MMM d, HH:mm:ss"),
            new Step(ChronoUnit.SECONDS, 5, "HH:mm:ss", "MMM d, HH:mm:ss"),
            new Step(ChronoUnit.SECONDS, 15, "HH:mm:ss", "MMM d, HH:mm:ss"),
            new Step(ChronoUnit.SECONDS, 30, "HH:mm:ss", "MMM d, HH:mm:ss"),
            new Step(ChronoUnit.MINUTES, 1, "HH:mm", "MMM d, HH:mm"),
            new Step(ChronoUnit.MINUTES, 5, "HH:mm", "MMM d, HH:mm"),
            new Step(ChronoUnit.MINUTES, 15, "HH:mm", "MMM d, HH:mm"),
            new Step(ChronoUnit.MINUTES, 30, "HH:mm", "MMM d, HH:mm"),
            new Step(ChronoUnit.HOURS, 1, "HH:mm", "MMM d, HH:mm"),
            new Step(ChronoUnit.HOURS, 3, "HH:mm", "MMM d, HH:mm"),
            new Step(ChronoUnit.HOURS, 6, "HH:mm", "MMM d, HH:mm"),
            new Step(ChronoUnit.HOURS, 12, "HH:mm", "MMM d, HH:mm"),
            new Step(ChronoUnit.DAYS, 1, "MMM d", "MMM d, yyyy"),
            new Step(ChronoUnit.WEEKS, 1, "MMM d", "MMM d, yyyy"),
            new Step(ChronoUnit.MONTHS, 1, "MMM", "MMM d, yyyy"),
            new Step(ChronoUnit.MONTHS, 3, "MMM yyyy", "MMM d, yyyy"),
            new Step(ChronoUnit.MONTHS, 6, "MMM yyyy", "MMM d, yyyy"),
            new Step(ChronoUnit.YEARS, 1, "yyyy", "MMM d, yyyy"),
            new Step(ChronoUnit.YEARS, 2, "yyyy", "MMM d, yyyy"),
            new Step(ChronoUnit.YEARS, 5, "yyyy", "MMM d, yyyy"),
            new Step(ChronoUnit.YEARS, 10, "yyyy", "MMM d, yyyy"),
            new Step(ChronoUnit.YEARS, 20, "yyyy", "MMM d, yyyy"),
            new Step(ChronoUnit.YEARS, 50, "yyyy", "MMM d, yyyy"),
            new Step(ChronoUnit.YEARS, 100, "yyyy", "MMM d, yyyy")
    };

    /**
     * Ticks for a time axis between two epoch millisecond values: the smallest step (seconds, minutes, hours, days, weeks, months
     * or years) that gives at most {@code maxTicks} ticks, with the ticks on wall clock boundaries of the zone (a 6 hour step
     * ticks at 00:00, 06:00, 12:00, 18:00; a week step on Mondays; a month step on the 1st).
     */
    static TimeScale timeScale(double minMs, double maxMs, int maxTicks, ZoneId zone) {
        if (!(maxMs > minMs)) {
            maxMs = minMs + 1000;
        }
        LocalDateTime lo = local(minMs, zone);
        LocalDateTime hi = local(maxMs, zone);
        Step chosen = STEPS[STEPS.length - 1];
        List<Double> best = new ArrayList<>();
        for (Step st : STEPS) {
            List<Double> t = tickList(lo, hi, st, zone, maxTicks + 1);
            if (t.size() <= maxTicks) {
                chosen = st;
                best = t;
                break;
            }
        }
        String pattern = chosen.pattern;
        if (chosen.unit == ChronoUnit.MONTHS && chosen.count == 1 && maxMs - minMs > 400.0 * 86400000) {
            pattern = "MMM yyyy";
        }
        if (best.isEmpty()) {
            best = List.of(minMs, maxMs);
        }
        return new TimeScale(best, chosen.unit, chosen.count, pattern, chosen.detail);
    }

    private static List<Double> tickList(LocalDateTime lo, LocalDateTime hi, Step st, ZoneId zone, int limit) {
        List<Double> out = new ArrayList<>();
        LocalDateTime t = floor(lo, st);
        if (t.isBefore(lo)) {
            t = t.plus(st.count, st.unit);
        }
        while (!t.isAfter(hi) && out.size() < limit) {
            out.add((double) t.atZone(zone).toInstant().toEpochMilli());
            t = t.plus(st.count, st.unit);
        }
        return out;
    }

    /** The latest wall clock boundary of the step at or before the time. */
    private static LocalDateTime floor(LocalDateTime t, Step st) {
        int c = st.count;
        switch (st.unit) {
            case SECONDS:
                t = t.truncatedTo(ChronoUnit.SECONDS);
                return t.withSecond(t.getSecond() / c * c);
            case MINUTES:
                t = t.truncatedTo(ChronoUnit.MINUTES);
                return t.withMinute(t.getMinute() / c * c);
            case HOURS:
                t = t.truncatedTo(ChronoUnit.HOURS);
                return t.withHour(t.getHour() / c * c);
            case DAYS:
                return t.truncatedTo(ChronoUnit.DAYS);
            case WEEKS:
                return t.toLocalDate().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).atStartOfDay();
            case MONTHS:
                return t.truncatedTo(ChronoUnit.DAYS).withDayOfMonth(1).withMonth((t.getMonthValue() - 1) / c * c + 1);
            default:
                return t.truncatedTo(ChronoUnit.DAYS).withDayOfYear(1).withYear(Math.floorDiv(t.getYear(), c) * c);
        }
    }

    private static LocalDateTime local(double ms, ZoneId zone) {
        return LocalDateTime.ofInstant(Instant.ofEpochMilli((long) ms), zone);
    }

    /** A tick label; midnight in a scale of hours is written as the date, so the day changes are visible. */
    static String timeTick(double ms, TimeScale scale, ZoneId zone) {
        LocalDateTime t = local(ms, zone);
        if (scale.pattern.equals("HH:mm") && t.getHour() == 0 && t.getMinute() == 0) {
            return format(t, "MMM d");
        }
        return format(t, scale.pattern);
    }

    /** The longer text for a tooltip; a point inside a day (on a scale of days or more) gets its time too. */
    static String timeDetail(double ms, TimeScale scale, ZoneId zone) {
        LocalDateTime t = local(ms, zone);
        boolean coarse = scale.detailPattern.endsWith("yyyy");
        if (coarse && !t.toLocalTime().equals(java.time.LocalTime.MIDNIGHT)) {
            return format(t, scale.detailPattern + ", HH:mm");
        }
        return format(t, scale.detailPattern);
    }

    private static String format(LocalDateTime t, String pattern) {
        return DateTimeFormatter.ofPattern(pattern, Locale.getDefault()).format(t);
    }

    static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
