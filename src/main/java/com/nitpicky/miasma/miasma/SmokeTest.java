package com.nitpicky.miasma.miasma;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;
import com.nitpicky.miasma.world.RingLayout;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/** CI only (-Dmiasma.smoke=true): generate a chunk in every biome, report what came out, then stop the server. */
final class SmokeTest {
    private static final Logger LOG = LogUtils.getLogger();

    static void run(MinecraftServer server, ServerLevel level) {
        RingLayout L = RingLayout.INSTANCE;
        boolean[] done = new boolean[RingLayout.BIOME_COUNT];
        int failures = 0;
        for (double r = 0; r < RingLayout.R && failures == 0; r += 60)
            for (int a = 0; a < 24; a++) {
                double x = Math.cos(a * Math.PI / 12) * r, z = Math.sin(a * Math.PI / 12) * r;
                RingLayout.Sample s = L.sample(x, z);
                if (done[s.biome()] || s.crust()) continue;
                done[s.biome()] = true;
                try {
                    level.getChunk((int) Math.floor(x) >> 4, (int) Math.floor(z) >> 4, ChunkStatus.FULL, true);
                    int air = 0, fluid = 0, solid = 0;
                    java.util.Map<String, Integer> blocks = new java.util.TreeMap<>();
                    for (int dx = 0; dx < 16; dx += 3)
                        for (int dz = 0; dz < 16; dz += 3)
                            for (int y = 0; y < 256; y++) {
                                BlockState st = level.getBlockState(new BlockPos((int) x + dx, y, (int) z + dz));
                                if (st.isAir()) air++;
                                else if (!st.getFluidState().isEmpty()) fluid++;
                                else solid++;
                                blocks.merge(st.getBlock().getDescriptionId().replace("block.", ""), 1, Integer::sum);
                            }
                    LOG.info("[miasma smoke] {} at {},{}: air {} fluid {} solid {} biome {} | {}", RingLayout.BIOME_NAMES[s.biome()], (int) x, (int) z,
                            air, fluid, solid, level.getBiome(new BlockPos((int) x, 64, (int) z)).getRegisteredName(), blocks);
                } catch (Throwable t) {
                    failures++;
                    LOG.error("[miasma smoke] FAILED generating " + RingLayout.BIOME_NAMES[s.biome()], t);
                }
            }
        MiasmaWorldData d = MiasmaServer.data();
        for (int i = 0; i < 40; i++) d.field.step(0.5, d.clock + i * 600L, new it.unimi.dsi.fastutil.longs.LongOpenHashSet(new long[]{MiasmaField.key(5, 5), MiasmaField.key(-8, 3)}));
        LOG.info("[miasma smoke] field at ring 2: {} ; at hub: {} ; shrines lit {} ; spawn {}", d.field.density(5 * 64 + 10, 5 * 64 + 10, d.clock),
                d.field.density(0, 0, d.clock), d.lit.size(), level.getSharedSpawnPos());
        String[] names = {"hall", "chasm", "relief", "cheese", "spag"};
        java.util.List<double[]> samples = new java.util.ArrayList<>(com.nitpicky.miasma.world.RingDensity.SAMPLES);
        for (int k = 0; k < names.length; k++) {
            final int kk = k;
            double[] v = samples.stream().mapToDouble(a -> a[kk]).sorted().toArray();
            if (v.length == 0) continue;
            StringBuilder sb = new StringBuilder();
            for (int q : new int[]{1, 5, 10, 25, 50, 75, 90, 95, 99}) sb.append(String.format(" p%d=%.3f", q, v[Math.min(v.length - 1, v.length * q / 100)]));
            LOG.info("[miasma smoke] noise {} n={}{}", names[k], v.length, sb);
        }
        LOG.info("[miasma smoke] RESULT {}", failures == 0 ? "OK" : "FAILED");
        server.halt(false);
    }

    private SmokeTest() {}
}
