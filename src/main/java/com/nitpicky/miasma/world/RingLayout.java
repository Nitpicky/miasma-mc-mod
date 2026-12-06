package com.nitpicky.miasma.world;

import java.util.ArrayList;
import java.util.List;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;

/**
 * The fixed world map: a disc of rings of biomes around a hub, ported from the
 * "Underground world layout" preview (Rings layout, Nitpipi's exported settings).
 * The map is fixed by {@link #SEED}, not by the world seed, so every world has the
 * same layout; cave shapes inside it still follow the world seed.
 * Coordinates: preview x = block x, preview y = block z.
 */
public final class RingLayout {
    // ---- Nitpipi's exported settings (2026-12-06) ----
    public static final int SEED = 9898;
    public static final double R = 1280, MANTLE = 24, HUB = 0.16, R1 = 0.24, R2 = 0.28, WARP = 0.70, CRUST = 12;
    public static final int PASSAGES = 8, SHAFTS = 6;
    public static final double PASS_W = 10, SHRINE_SPACING = 220;
    public static final double[] MIASMA_BY_TIER = {0, 0.30, 0.60, 0.90};

    // biome indices
    public static final int LUSH = 0, DRIP = 1, GLOW = 2, FLOOD = 3, GEODE = 4, ROOT = 5, RUIN = 6, BOG = 7,
            MAGMA = 8, SCULK = 9, ICE = 10, MANTLE_BIOME = 11, BIOME_COUNT = 12;
    public static final String[] BIOME_NAMES = {"lush_caverns", "dripstone_hollows", "glowshroom_grotto", "flooded_galleries",
            "amethyst_geodes", "rootwood_tangle", "sunken_ruins", "fungal_rot_bog", "magma_rift", "sculk_abyss", "frozen_underlake", "mantle"};
    public static final int[] BIOME_TIER = {0, 1, 1, 1, 2, 2, 2, 2, 3, 3, 3, 4};
    private static final int[][] TIERS = {{LUSH}, {DRIP, GLOW, FLOOD}, {GEODE, ROOT, RUIN, BOG}, {MAGMA, SCULK, ICE}};

    public static final RingLayout INSTANCE = new RingLayout();

    public final double rm = R - MANTLE;
    public final double[] bounds = new double[3];
    private final double[] rot = new double[4];
    private final int sd = SEED * 7919;
    public final List<Passage> passages = new ArrayList<>();
    public final List<Shrine> shrines = new ArrayList<>();
    private final Long2ObjectOpenHashMap<IntArrayList> segGrid = new Long2ObjectOpenHashMap<>();
    private final Long2ObjectOpenHashMap<IntArrayList> shrineGrid = new Long2ObjectOpenHashMap<>();
    private final List<double[]> segs = new ArrayList<>(); // x1,y1,z1,x2,y2,z2,passageIndex
    private static final int GRID = 32;

    public record Passage(int kind, int toTier, List<double[]> points) {}

    public record Shrine(int index, double x, double z, int preferredY, boolean gate) {}

    public record Sample(int biome, int tier, boolean crust) {}

    private RingLayout() {
        bounds[0] = HUB;
        bounds[1] = HUB + R1;
        bounds[2] = Math.min(HUB + R1 + R2, 0.93);
        bounds[1] = Math.min(bounds[1], bounds[2] - 0.04);
        int[] state = {SEED * 31 + 5};
        rot[1] = rng(state);
        rot[2] = rng(state);
        rot[3] = rng(state);
        List<double[]> mouths = new ArrayList<>();
        for (int k = 0; k < 3; k++)
            for (int p = 0; p < PASSAGES; p++) {
                double ang = ((p + 0.5) / PASSAGES + (rng(state) - 0.5) * 0.6 / Math.max(1, PASSAGES) + k * 0.13) * Math.PI * 2;
                carve(ang, k, k + 1, 1, mouths);
            }
        for (int s = 0; s < SHAFTS; s++) carve(rng(state) * Math.PI * 2, 1, 3, 2, mouths);
        for (int i = 0; i < segs.size(); i++) {
            double[] s = segs.get(i);
            int r = (int) Math.ceil(PASS_W / 2 + 4);
            int x0 = (int) Math.floor((Math.min(s[0], s[3]) - r) / GRID), x1 = (int) Math.floor((Math.max(s[0], s[3]) + r) / GRID);
            int z0 = (int) Math.floor((Math.min(s[2], s[5]) - r) / GRID), z1 = (int) Math.floor((Math.max(s[2], s[5]) + r) / GRID);
            for (int gx = x0; gx <= x1; gx++)
                for (int gz = z0; gz <= z1; gz++) segGrid.computeIfAbsent(key(gx, gz), k -> new IntArrayList()).add(i);
        }
        // shrines: hub (spawn) first, gate shrines at passage exits, then Poisson-spaced waypoints
        shrines.add(new Shrine(0, 0, 0, 57, false));
        for (double[] m : mouths) shrines.add(new Shrine(shrines.size(), m[0], m[2], (int) m[1], true));
        List<double[]> cand = new ArrayList<>();
        for (double x = -rm; x <= rm; x += 10)
            for (double z = -rm; z <= rm; z += 10) {
                if (Math.hypot(x, z) > rm - 16) continue;
                Sample s = sample(x, z);
                if (s.crust() || s.biome() == MANTLE_BIOME || nearPassage(x, z, PASS_W)) continue;
                cand.add(new double[]{x, z});
            }
        for (int k = cand.size() - 1; k > 0; k--) {
            int j = (int) Math.floor(rng(state) * (k + 1));
            double[] t = cand.get(k);
            cand.set(k, cand.get(j));
            cand.set(j, t);
        }
        for (double[] c : cand) {
            boolean ok = true;
            for (Shrine s : shrines) if (Math.hypot(s.x() - c[0], s.z() - c[1]) < SHRINE_SPACING) { ok = false; break; }
            if (ok) shrines.add(new Shrine(shrines.size(), c[0], c[1], 64, false));
        }
        for (Shrine s : shrines)
            shrineGrid.computeIfAbsent(key(Math.floorDiv((int) Math.floor(s.x()), 16), Math.floorDiv((int) Math.floor(s.z()), 16)), k -> new IntArrayList()).add(s.index());
    }

    private static long key(int a, int b) {
        return ((long) a << 32) ^ (b & 0xffffffffL);
    }

    // ---- noise, ported from the preview so the map matches it ----
    static double hash(int x, int y, int s) {
        int h = x * 374761393 + y * 668265263 + s * 982451653;
        h = (h ^ (h >>> 13)) * 1274126177;
        return ((h ^ (h >>> 16)) & 0xffffffffL) / 4294967296.0;
    }

    static double vn(double x, double y, int s) {
        int xi = (int) Math.floor(x), yi = (int) Math.floor(y);
        double xf = x - xi, yf = y - yi, u = xf * xf * (3 - 2 * xf), v = yf * yf * (3 - 2 * yf);
        double a = hash(xi, yi, s), b = hash(xi + 1, yi, s), c = hash(xi, yi + 1, s), d = hash(xi + 1, yi + 1, s);
        return a + (b - a) * u + (c - a) * v + (a - b - c + d) * u * v;
    }

    public static double fbm(double x, double y, int s, int o) {
        double t = 0, a = 0.5, f = 1, n = 0;
        for (int i = 0; i < o; i++) {
            t += a * vn(x * f, y * f, s + i * 101);
            n += a;
            a *= 0.5;
            f *= 2;
        }
        return t / n;
    }

    private static double rng(int[] st) {
        int s = st[0];
        s = (s ^ (s >>> 15)) * (int) 2246822507L + 1013904223;
        st[0] = s;
        return (Integer.toUnsignedLong(s) % 1000000) / 1e6;
    }

    // ---- map lookups ----
    public Sample sample(double x, double z) {
        double d0 = Math.hypot(x, z);
        if (d0 > rm) return new Sample(MANTLE_BIOME, 4, false);
        double d = Math.max(d0, 1e-3), e = rm;
        double rn = d / e, th = Math.atan2(z, x) / (Math.PI * 2) + 0.5;
        rn += (fbm(x / 260, z / 260, sd + 11, 4) - 0.5) * WARP * 0.22;
        th += (fbm(x / 340, z / 340, sd + 23, 4) - 0.5) * WARP * 0.35;
        int t = rn < bounds[0] ? 0 : rn < bounds[1] ? 1 : rn < bounds[2] ? 2 : 3;
        int bi;
        if (t == 0) bi = LUSH;
        else {
            double f = ((th - rot[t]) % 1 + 1) % 1;
            int[] l = TIERS[t];
            bi = l[Math.min(l.length - 1, (int) Math.floor(f * l.length))];
        }
        boolean crust = t > 0 && (rn - bounds[t - 1]) * e < CRUST;
        return new Sample(bi, t, crust);
    }

    private void carve(double ang, int from, int to, int kind, List<double[]> mouths) {
        double e = rm;
        double d = from == 0 ? HUB * e * 0.4 : (bounds[from - 1] + (bounds[from] - bounds[from - 1]) * 0.5) * e;
        double seen = -1;
        List<double[]> pts = new ArrayList<>();
        for (int st = 0; st < 2000; st++) {
            double a = ang + (fbm(d / 140, kind * 9 + from, sd + 91 + to * 13, 4) - 0.5) * (kind == 2 ? 1.1 : 0.7);
            double x = Math.cos(a) * d, z = Math.sin(a) * d;
            if (Math.hypot(x, z) > rm - 8) break;
            double y = 64 + (fbm(d / 90, kind * 7 + from, sd + 5, 3) - 0.5) * 70;
            pts.add(new double[]{x, y, z});
            Sample s = sample(x, z);
            if (s.tier() >= to && !s.crust() && seen < 0) {
                seen = d;
                if (kind == 1) mouths.add(new double[]{x, y, z});
            }
            if (seen >= 0 && d - seen > 48) break;
            d += 3;
        }
        int idx = passages.size();
        passages.add(new Passage(kind, to, pts));
        for (int i = 1; i < pts.size(); i++) {
            double[] a = pts.get(i - 1), b = pts.get(i);
            segs.add(new double[]{a[0], a[1], a[2], b[0], b[1], b[2], idx});
        }
    }

    /** Distance from (x,y,z) to the nearest passage centreline, with y stretched so tunnels are wider than tall. */
    public double passageDistance(double x, double y, double z) {
        IntArrayList l = segGrid.get(key(Math.floorDiv((int) Math.floor(x), GRID), Math.floorDiv((int) Math.floor(z), GRID)));
        if (l == null) return Double.MAX_VALUE;
        double best = Double.MAX_VALUE;
        for (int i = 0; i < l.size(); i++) {
            double[] s = segs.get(l.getInt(i));
            double dx = s[3] - s[0], dy = s[4] - s[1], dz = s[5] - s[2];
            double len2 = dx * dx + dy * dy + dz * dz;
            double t = len2 == 0 ? 0 : ((x - s[0]) * dx + (y - s[1]) * dy + (z - s[2]) * dz) / len2;
            t = Math.max(0, Math.min(1, t));
            double px = s[0] + dx * t - x, py = (s[1] + dy * t - y) * 1.35, pz = s[2] + dz * t - z;
            best = Math.min(best, px * px + py * py + pz * pz);
        }
        return Math.sqrt(best);
    }

    /** Which passage (if any) runs within {@code w} blocks of (x,z), ignoring height. Returns -1 if none. */
    public int passageNear(double x, double z, double w) {
        IntArrayList l = segGrid.get(key(Math.floorDiv((int) Math.floor(x), GRID), Math.floorDiv((int) Math.floor(z), GRID)));
        if (l == null) return -1;
        double best = w * w;
        int found = -1;
        for (int i = 0; i < l.size(); i++) {
            double[] s = segs.get(l.getInt(i));
            double dx = s[3] - s[0], dz = s[5] - s[2];
            double len2 = dx * dx + dz * dz;
            double t = len2 == 0 ? 0 : ((x - s[0]) * dx + (z - s[2]) * dz) / len2;
            t = Math.max(0, Math.min(1, t));
            double px = s[0] + dx * t - x, pz = s[2] + dz * t - z, d2 = px * px + pz * pz;
            if (d2 < best) {
                best = d2;
                found = (int) s[6];
            }
        }
        return found;
    }

    private boolean nearPassage(double x, double z, double w) {
        return passageNear(x, z, w) >= 0;
    }

    public List<Shrine> shrinesInChunk(int cx, int cz) {
        IntArrayList l = shrineGrid.get(key(cx, cz));
        if (l == null) return List.of();
        List<Shrine> out = new ArrayList<>();
        for (int i = 0; i < l.size(); i++) out.add(shrines.get(l.getInt(i)));
        return out;
    }

    /** Nearest shrine within {@code max} blocks horizontally, or null. */
    public Shrine nearestShrine(double x, double z, double max) {
        Shrine best = null;
        double bd = max;
        for (Shrine s : shrines) {
            double d = Math.hypot(s.x() - x, s.z() - z);
            if (d <= bd) {
                bd = d;
                best = s;
            }
        }
        return best;
    }

    /**
     * Miasma base field at a column: ring base density with some variation, passages carrying the
     * outer ring's miasma inwards. Negative means "never" (hub sanctuary, mantle).
     */
    public double miasmaField(double x, double z) {
        Sample s = sample(x, z);
        if (s.tier() == 0 || s.tier() >= 4) {
            int p = passageNear(x, z, PASS_W / 2 + 3);
            if (p < 0 || s.tier() >= 4) return -1;
        }
        double base = s.tier() >= 1 && s.tier() <= 3 ? MIASMA_BY_TIER[s.tier()] * (0.65 + 0.7 * fbm(x / 180, z / 180, sd + 51, 3)) : 0;
        int p = passageNear(x, z, PASS_W / 2 + 3);
        if (p >= 0) {
            Passage pa = passages.get(p);
            base = Math.max(base, MIASMA_BY_TIER[pa.toTier()] * (pa.kind() == 2 ? 0.95 : 0.85));
        }
        return base;
    }
}
