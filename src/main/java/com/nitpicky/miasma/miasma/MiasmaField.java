package com.nitpicky.miasma.miasma;

import com.nitpicky.miasma.MiasmaConfig;
import com.nitpicky.miasma.world.RingLayout;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;

/**
 * The miasma body: a persistent density per 2x2-block column cell. Density only changes at the edges:
 * it grows at night toward its densest neighbour, recedes edge by edge by day, and is burned away by light.
 * Each cell has a "depth" (how deep into miasma country it is, from the ring layout) that the tide lines
 * are compared to, standing in for the preview's distance from the cave entrance.
 */
public class MiasmaField {
    public static final int CELL = 2, RS = 32, REGION_BLOCKS = CELL * RS;
    private static final float EDGE = 0.3f;

    public static final class Region {
        final float[] d = new float[RS * RS], supp = new float[RS * RS], depth = new float[RS * RS], cap = new float[RS * RS];
        final byte[] burn = new byte[RS * RS];
    }

    private final Long2ObjectOpenHashMap<Region> regions = new Long2ObjectOpenHashMap<>();
    private final Long2ObjectOpenHashMap<CompoundTag> pending = new Long2ObjectOpenHashMap<>();

    public static long key(int rx, int rz) {
        return ((long) rx << 32) ^ (rz & 0xffffffffL);
    }

    public static double dayLine(long ticks) {
        return 4 + MiasmaCalendar.tide(ticks) * MiasmaConfig.TIDE_RANGE.get();
    }

    public static double hardMul(long ticks) {
        return 1 + (MiasmaConfig.HARD_SPREAD.get() - 1) * MiasmaCalendar.hardBlend(ticks);
    }

    public static double nightLine(long ticks) {
        return dayLine(ticks) - MiasmaConfig.NIGHT_PUSH.get() * hardMul(ticks);
    }

    public Region region(int rx, int rz, long ticks) {
        long k = key(rx, rz);
        Region r = regions.get(k);
        if (r != null) return r;
        r = new Region();
        RingLayout L = RingLayout.INSTANCE;
        double line = dayLine(ticks);
        for (int cz = 0; cz < RS; cz++)
            for (int cx = 0; cx < RS; cx++) {
                int i = cz * RS + cx;
                double x = (rx * RS + cx) * CELL + 1, z = (rz * RS + cz) * CELL + 1;
                double f = L.miasmaField(x, z);
                r.depth[i] = f < 0 ? -1000 : (float) ((f - 0.15) * 100);
                r.cap[i] = f < 0 ? 0 : (float) Math.min(1, f * 1.4);
                r.d[i] = r.depth[i] > line ? r.cap[i] : 0;
            }
        CompoundTag saved = pending.remove(k);
        if (saved != null) {
            byte[] d = saved.getByteArray("d"), s = saved.getByteArray("s"), b = saved.getByteArray("b");
            if (d.length == RS * RS && s.length == RS * RS && b.length == RS * RS)
                for (int i = 0; i < RS * RS; i++) {
                    r.d[i] = Math.min(r.cap[i], (d[i] & 0xff) / 255f);
                    r.supp[i] = (s[i] & 0xff) / 255f;
                    r.burn[i] = b[i];
                }
        }
        regions.put(k, r);
        return r;
    }

    private float get(int gx, int gz, long ticks) {
        Region r = region(Math.floorDiv(gx, RS), Math.floorDiv(gz, RS), ticks);
        return r.d[Math.floorMod(gz, RS) * RS + Math.floorMod(gx, RS)];
    }

    /** Density at a block column, 0..1. */
    public float density(double x, double z, long ticks) {
        return get(Math.floorDiv((int) Math.floor(x), CELL), Math.floorDiv((int) Math.floor(z), CELL), ticks);
    }

    public float depth(double x, double z, long ticks) {
        int gx = Math.floorDiv((int) Math.floor(x), CELL), gz = Math.floorDiv((int) Math.floor(z), CELL);
        Region r = region(Math.floorDiv(gx, RS), Math.floorDiv(gz, RS), ticks);
        return r.depth[Math.floorMod(gz, RS) * RS + Math.floorMod(gx, RS)];
    }

    /** Advance the body by dt seconds in the given regions. */
    public void step(double dt, long ticks, LongSet active) {
        MiasmaCalendar.Phase phase = MiasmaCalendar.phase(ticks);
        double dayLine = dayLine(ticks), nightLine = nightLine(ticks);
        double nightRate = MiasmaConfig.SPREAD.get() * 0.45 * hardMul(ticks) / CELL;
        double recede = MiasmaConfig.DAY_RETREAT.get() / 60.0 / CELL;
        double creep = MiasmaConfig.CREEP.get(), dayCreep = MiasmaConfig.DAY_CREEP.get();
        for (long k : active) {
            int rx = (int) (k >> 32), rz = (int) k;
            Region r = region(rx, rz, ticks);
            for (int cz = 0; cz < RS; cz++)
                for (int cx = 0; cx < RS; cx++) {
                    int i = cz * RS + cx;
                    float cap = r.cap[i];
                    if (cap <= 0) { r.d[i] = 0; continue; }
                    int gx = rx * RS + cx, gz = rz * RS + cz;
                    float n1 = cx > 0 ? r.d[i - 1] : get(gx - 1, gz, ticks), n2 = cx < RS - 1 ? r.d[i + 1] : get(gx + 1, gz, ticks);
                    float n3 = cz > 0 ? r.d[i - RS] : get(gx, gz - 1, ticks), n4 = cz < RS - 1 ? r.d[i + RS] : get(gx, gz + 1, ticks);
                    float maxN = Math.max(Math.max(n1, n2), Math.max(n3, n4)), minN = Math.min(Math.min(n1, n2), Math.min(n3, n4));
                    boolean burnt = r.burn[i] != 0;
                    float d = r.d[i];
                    double rate = switch (phase) {
                        case NIGHT -> nightRate;
                        case TWILIGHT -> nightRate * 0.35;
                        case DAY -> burnt ? nightRate * dayCreep : 0;
                    };
                    if (rate > 0 && maxN > EDGE && d < cap && (burnt || r.depth[i] > nightLine))
                        d = (float) Math.min(cap, d + rate * dt * (1 - r.supp[i]));
                    if (phase == MiasmaCalendar.Phase.DAY && !burnt && minN < EDGE && r.depth[i] < dayLine && d > 0)
                        d = (float) Math.max(0, d - recede * dt);
                    r.d[i] = d;
                    if (r.supp[i] > 0) r.supp[i] = (float) Math.max(0, r.supp[i] - dt / creep);
                    if (burnt && d >= cap * 0.95f) r.burn[i] = 0;
                }
        }
    }

    /** Burn miasma away around a light. Returns density removed, in 1-block-cell units (for the push cost). */
    public double burn(double x, double z, double radius, double weight, double dt, long ticks) {
        double speed = MiasmaConfig.CLEAR_SPEED.get(), removed = 0;
        int g0x = Math.floorDiv((int) Math.floor(x - radius), CELL), g1x = Math.floorDiv((int) Math.floor(x + radius), CELL);
        int g0z = Math.floorDiv((int) Math.floor(z - radius), CELL), g1z = Math.floorDiv((int) Math.floor(z + radius), CELL);
        for (int gz = g0z; gz <= g1z; gz++)
            for (int gx = g0x; gx <= g1x; gx++) {
                double cxw = gx * CELL + CELL / 2.0, czw = gz * CELL + CELL / 2.0, dist = Math.hypot(cxw - x, czw - z);
                if (dist > radius) continue;
                Region r = region(Math.floorDiv(gx, RS), Math.floorDiv(gz, RS), ticks);
                int i = Math.floorMod(gz, RS) * RS + Math.floorMod(gx, RS);
                if (r.cap[i] <= 0) continue;
                double take = Math.min(r.d[i], speed * weight * (1 - 0.5 * dist / radius) * dt);
                r.d[i] -= (float) take;
                removed += take;
                r.burn[i] = 1;
                r.supp[i] = 1;
            }
        return removed * CELL * CELL;
    }

    /** Densities around a block column as bytes, (2*rad+1)^2 cells, for the client. */
    public byte[] snapshot(int gx0, int gz0, int size, long ticks) {
        byte[] out = new byte[size * size];
        for (int z = 0; z < size; z++)
            for (int x = 0; x < size; x++) out[z * size + x] = (byte) Math.round(get(gx0 + x, gz0 + z, ticks) * 255);
        return out;
    }

    public void forgetFarRegions(LongSet keep) {
        regions.long2ObjectEntrySet().removeIf(e -> {
            if (keep.contains(e.getLongKey())) return false;
            pending.put(e.getLongKey(), save(e.getValue()));
            return true;
        });
    }

    private static CompoundTag save(Region r) {
        CompoundTag t = new CompoundTag();
        byte[] d = new byte[RS * RS], s = new byte[RS * RS];
        for (int i = 0; i < RS * RS; i++) {
            d[i] = (byte) Math.round(r.d[i] * 255);
            s[i] = (byte) Math.round(r.supp[i] * 255);
        }
        t.putByteArray("d", d);
        t.putByteArray("s", s);
        t.putByteArray("b", r.burn.clone());
        return t;
    }

    public ListTag save() {
        ListTag list = new ListTag();
        for (Long2ObjectMap.Entry<Region> e : regions.long2ObjectEntrySet()) {
            CompoundTag t = save(e.getValue());
            t.putLong("k", e.getLongKey());
            list.add(t);
        }
        for (Long2ObjectMap.Entry<CompoundTag> e : pending.long2ObjectEntrySet()) {
            CompoundTag t = e.getValue().copy();
            t.putLong("k", e.getLongKey());
            list.add(t);
        }
        return list;
    }

    public void load(ListTag list) {
        for (int i = 0; i < list.size(); i++) {
            CompoundTag t = list.getCompound(i);
            pending.put(t.getLong("k"), t);
        }
    }

}
