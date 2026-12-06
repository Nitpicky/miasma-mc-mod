package com.nitpicky.miasma.world;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;

/**
 * Final density for the underground world (positive = rock, negative = open).
 * Combines several cave shapes, weighted per biome:
 * - halls: wide open caverns with a floor and a domed ceiling (2D noise mask)
 * - chasms: long, deep vertical rifts (ridges of a 2D noise)
 * - cheese: blobby 3D caves
 * - spaghetti: winding tunnels
 * then forces the ring structure on top: crust walls, mantle, bedrock shell,
 * pre-cut passages through the walls, and the spawn chamber at the hub.
 */
public record RingDensity(DensityFunction cheese, DensityFunction spag1, DensityFunction spag2,
                          DensityFunction hall, DensityFunction relief, DensityFunction chasm) implements DensityFunction {
    public static final MapCodec<RingDensity> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("cheese").forGetter(RingDensity::cheese),
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("spaghetti_1").forGetter(RingDensity::spag1),
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("spaghetti_2").forGetter(RingDensity::spag2),
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("hall").forGetter(RingDensity::hall),
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("relief").forGetter(RingDensity::relief),
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("chasm").forGetter(RingDensity::chasm)
    ).apply(i, RingDensity::new));
    public static final KeyDispatchDataCodec<RingDensity> CODEC = KeyDispatchDataCodec.of(MAP_CODEC);

    public static final int HEIGHT = 256;
    public static final int SPAWN_FLOOR = 56;

    /** Per-biome cave shape. hall: share of open halls (0..1); chasm: rift width (0 = none). */
    record Profile(double hall, double floor, double ceil, double chasm, double chasmBottom, double cheese, double spag) {
        Profile lerp(Profile o, double t) {
            return new Profile(hall + (o.hall - hall) * t, floor + (o.floor - floor) * t, ceil + (o.ceil - ceil) * t,
                    chasm + (o.chasm - chasm) * t, chasmBottom + (o.chasmBottom - chasmBottom) * t,
                    cheese + (o.cheese - cheese) * t, spag + (o.spag - spag) * t);
        }
    }

    static final Profile[] PROFILES = {
            new Profile(0.75, 50, 112, 0.00, 20, -0.25, 0.07), // lush caverns: wide, gentle halls
            new Profile(0.35, 40, 150, 0.035, 20, -0.30, 0.06), // dripstone hollows: tall, some rifts
            new Profile(0.55, 60, 120, 0.00, 20, -0.20, 0.08), // glowshroom grotto
            new Profile(0.70, 30, 82, 0.00, 20, -0.30, 0.06), // flooded galleries: low wide halls (water fills them)
            new Profile(0.30, 50, 110, 0.00, 20, -0.20, 0.10), // amethyst geodes: pockets and tunnels
            new Profile(0.15, 60, 100, 0.00, 20, -0.35, 0.14), // rootwood tangle: a maze of tunnels
            new Profile(0.60, 55, 86, 0.02, 30, -0.35, 0.09), // sunken ruins: flat, low halls
            new Profile(0.75, 26, 70, 0.00, 20, -0.30, 0.06), // fungal rot bog: wide, low, wet
            new Profile(0.35, 40, 140, 0.07, 8, -0.30, 0.07), // magma rift: huge rifts down to the lava
            new Profile(0.45, 30, 170, 0.08, 6, -0.30, 0.07), // sculk abyss: the deepest chasms
            new Profile(0.85, 36, 150, 0.02, 20, -0.30, 0.06), // frozen underlake: one enormous hall
            new Profile(0.00, 60, 60, 0.00, 20, -2.00, 0.00), // mantle
    };

    /** CI smoke test only: raw noise samples (hall, chasm, relief, cheese, spaghetti). */
    public static final boolean STATS = Boolean.getBoolean("miasma.smoke");
    public static final java.util.List<double[]> SAMPLES = java.util.Collections.synchronizedList(new java.util.ArrayList<>());

    private static final ThreadLocal<Object[]> COLUMN = ThreadLocal.withInitial(() -> new Object[]{null, new double[14]});

    @Override
    public double compute(FunctionContext ctx) {
        int x = ctx.blockX(), y = ctx.blockY(), z = ctx.blockZ();
        double[] c = column(x, z);
        // c: 2 crust(0/1), 3 mantle(0/1), 4 hall, 5 floor, 6 ceil, 7 chasm, 8 chasmBottom, 9 cheese, 10 spag, 11 hallN, 12 chasmN, 13 relief
        if (c[3] > 0) return 2.0;

        // spawn chamber at the hub
        double hd = Math.hypot(x, z);
        if (hd < 22) {
            double top = SPAWN_FLOOR + 3 + 11 * Math.sqrt(1 - (hd / 22) * (hd / 22));
            if (y <= SPAWN_FLOOR && y > SPAWN_FLOOR - 8) return 1.0;
            if (y > SPAWN_FLOOR && y < top) return -1.0;
        }

        double dens;
        if (c[2] > 0) dens = 2.0;
        else {
            double hallN = c[11], relief = c[13];
            // halls
            double th = 0.45 - 0.6 * c[4];
            double k = Math.max(0, Math.min(1, (hallN - th) / 0.25));
            double yF = c[5] + relief * 12, yC = c[6] + relief * 20;
            double yCe = yF + (yC - yF) * Math.sqrt(k);
            double dHall = Math.max(yF - y, y - yCe) / 4.0 + 0.5 * (1 - k);
            // chasms
            double dChasm = 9;
            if (c[7] > 0.001) {
                double kc = Math.max(0, 1 - Math.abs(c[12]) / c[7]);
                dChasm = (0.3 - kc) * 10 + Math.max(0, c[8] - y) / 3.0 + Math.max(0, y - 205) / 3.0;
            }
            // cheese and spaghetti
            SinglePointContext p = new SinglePointContext(x, y, z);
            double dCheese = (cheese.compute(p) - c[9] - 0.08) * 8;
            double dSpag = c[10] <= 0 ? 9 : (Math.max(Math.abs(spag1.compute(p)), Math.abs(spag2.compute(p))) - c[10] * 1.4) * 16;
            if (STATS && SAMPLES.size() < 20000 && ((x * 31 + y * 17 + z) & 63) == 0)
                SAMPLES.add(new double[]{c[11], c[12], c[13], cheese.compute(p), Math.max(Math.abs(spag1.compute(p)), Math.abs(spag2.compute(p)))});
            dens = Math.min(Math.min(dHall, dChasm), Math.min(dCheese, dSpag));
        }

        // passages through the crust (and everything else)
        double pd = RingLayout.INSTANCE.passageDistance(x, y, z);
        if (pd < RingLayout.PASS_W / 2 + 4) dens = Math.min(dens, (pd - RingLayout.PASS_W / 2) / 2.0);

        // bedrock floor and roof
        if (y < 8) dens = Math.max(dens, (8 - y) / 2.0);
        if (y > HEIGHT - 10) dens = Math.max(dens, (y - (HEIGHT - 10)) / 2.0);
        return Math.max(-3, Math.min(3, dens));
    }

    private double[] column(int x, int z) {
        Object[] slot = COLUMN.get();
        double[] c = (double[]) slot[1];
        if (slot[0] == this && c[0] == x && c[1] == z) return c;
        slot[0] = this;
        c[0] = x;
        c[1] = z;
        RingLayout L = RingLayout.INSTANCE;
        RingLayout.Sample s = L.sample(x, z);
        c[2] = s.crust() ? 1 : 0;
        c[3] = s.biome() == RingLayout.MANTLE_BIOME ? 1 : 0;
        // blend cave profiles over neighbouring biomes so borders aren't vertical walls
        Profile p = PROFILES[s.biome()];
        int[][] off = {{16, 0}, {-16, 0}, {0, 16}, {0, -16}};
        for (int[] o : off) p = p.lerp(PROFILES[RingBiomeSource.biomeIndex(x + o[0], z + o[1])], 0.2);
        c[4] = p.hall;
        c[5] = p.floor;
        c[6] = p.ceil;
        c[7] = p.chasm;
        c[8] = p.chasmBottom;
        c[9] = p.cheese;
        c[10] = p.spag;
        SinglePointContext flat = new SinglePointContext(x, 0, z);
        c[11] = hall.compute(flat);
        c[12] = chasm.compute(flat);
        c[13] = relief.compute(flat);
        return c;
    }

    @Override
    public void fillArray(double[] array, ContextProvider provider) {
        provider.fillAllDirectly(array, this);
    }

    @Override
    public DensityFunction mapAll(Visitor visitor) {
        return visitor.apply(new RingDensity(cheese.mapAll(visitor), spag1.mapAll(visitor), spag2.mapAll(visitor),
                hall.mapAll(visitor), relief.mapAll(visitor), chasm.mapAll(visitor)));
    }

    @Override
    public double minValue() {
        return -3;
    }

    @Override
    public double maxValue() {
        return 3;
    }

    @Override
    public KeyDispatchDataCodec<? extends DensityFunction> codec() {
        return CODEC;
    }
}
