package com.nitpicky.miasma.miasma;

/**
 * The miasma's calendar (no sun underground): days of 12 segments x 30 s, a year of
 * 10 calm + 5 hard days, each day breathing out (day), holding (twilight) and breathing in (night).
 * Schedule = Nitpipi's pick from the cycle tuner, [twilight, night] segments per day.
 */
public final class MiasmaCalendar {
    public static final int SEG_TICKS = 600, DAY_SEGS = 12, DAY_TICKS = SEG_TICKS * DAY_SEGS;
    public static final int CALM_DAYS = 10, HARD_DAYS = 5, YEAR_DAYS = CALM_DAYS + HARD_DAYS;
    public static final int[][] SCHEDULE = {
            {2, 5}, {2, 4}, {2, 3}, {1, 3}, {1, 2}, {1, 2}, {1, 3}, {2, 3}, {2, 4}, {2, 5}, // calm
            {3, 5}, {3, 6}, {4, 7}, {3, 6}, {3, 5}}; // hard
    public static final double SEASON_BLEND_DAYS = 2;

    public enum Phase { DAY("Breathing out"), TWILIGHT("Holding"), NIGHT("Breathing in");
        public final String label;
        Phase(String l) { label = l; }
    }

    private static final double[] TIDE = new double[YEAR_DAYS];

    static {
        double mn = 1, mx = 0;
        double[] out = new double[YEAR_DAYS];
        for (int d = 0; d < YEAR_DAYS; d++) {
            out[d] = daySegs(d) / (double) DAY_SEGS;
            mn = Math.min(mn, out[d]);
            mx = Math.max(mx, out[d]);
        }
        for (int d = 0; d < YEAR_DAYS; d++) TIDE[d] = mx > mn ? (out[d] - mn) / (mx - mn) : 0.5;
    }

    private MiasmaCalendar() {}

    public static int daySegs(int day) {
        return DAY_SEGS - SCHEDULE[day][0] - SCHEDULE[day][1];
    }

    /** Day of the year, 0..14. */
    public static int day(long ticks) {
        return (int) Math.floorMod(Math.floorDiv(ticks, DAY_TICKS), YEAR_DAYS);
    }

    public static int segment(long ticks) {
        return (int) (Math.floorMod(ticks, DAY_TICKS) / SEG_TICKS);
    }

    public static boolean hard(long ticks) {
        return day(ticks) >= CALM_DAYS;
    }

    public static Phase phase(long ticks) {
        int d = day(ticks), s = segment(ticks), ds = daySegs(d);
        if (s < ds) return Phase.DAY;
        if (s < ds + SCHEDULE[d][0]) return Phase.TWILIGHT;
        return Phase.NIGHT;
    }

    /** Ticks until the current phase ends. */
    public static long ticksToPhaseEnd(long ticks) {
        int d = day(ticks), s = segment(ticks), ds = daySegs(d), tw = SCHEDULE[d][0];
        int endSeg = s < ds ? ds : s < ds + tw ? ds + tw : DAY_SEGS;
        return (long) endSeg * SEG_TICKS - Math.floorMod(ticks, DAY_TICKS);
    }

    /** Year position in days, 0..15. */
    public static double yearDays(long ticks) {
        return Math.floorMod(ticks, (long) DAY_TICKS * YEAR_DAYS) / (double) DAY_TICKS;
    }

    /** Seasonal tide 0..1: the day's share of breathing out, interpolated between day centres (1 = most retracted). */
    public static double tide(long ticks) {
        double t = yearDays(ticks) - 0.5;
        int a = (int) Math.floor(t);
        double f = t - a;
        return TIDE[Math.floorMod(a, YEAR_DAYS)] * (1 - f) + TIDE[Math.floorMod(a + 1, YEAR_DAYS)] * f;
    }

    /** 0..1, the hard season's strength, fading over 2 days on each side of every season edge. */
    public static double hardBlend(long ticks) {
        double t = yearDays(ticks);
        double s; // signed distance into the hard season, in days
        if (t >= CALM_DAYS) s = Math.min(t - CALM_DAYS, YEAR_DAYS - t);
        else s = -Math.min(CALM_DAYS - t, t);
        if (SEASON_BLEND_DAYS <= 0) return s >= 0 ? 1 : 0;
        return Math.max(0, Math.min(1, 0.5 + s / (2 * SEASON_BLEND_DAYS)));
    }
}
