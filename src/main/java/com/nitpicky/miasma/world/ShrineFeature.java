package com.nitpicky.miasma.world;

import com.nitpicky.miasma.ModReg;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Builds the shrines of the fixed layout: a small pad on the nearest cave floor, or a chamber if there is none. */
public class ShrineFeature extends Feature<NoneFeatureConfiguration> {
    public ShrineFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        ChunkPos cp = new ChunkPos(ctx.origin());
        boolean any = false;
        for (RingLayout.Shrine s : RingLayout.INSTANCE.shrinesInChunk(cp.x, cp.z)) {
            if (s.index() == 0) continue; // the hub shrine is built with the spawn
            build(level, (int) Math.floor(s.x()), (int) Math.floor(s.z()), s.preferredY());
            any = true;
        }
        return any;
    }

    public static BlockPos build(WorldGenLevel level, int x, int z, int pref) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int best = Integer.MIN_VALUE;
        for (int y = 12; y < 236; y++) {
            if (!solid(level, p.set(x, y, z))) continue;
            boolean air = true;
            for (int k = 1; k <= 3 && air; k++) air = level.getBlockState(p.set(x, y + k, z)).isAir();
            if (air && Math.abs(y - pref) < Math.abs(best - pref)) best = y;
        }
        if (best == Integer.MIN_VALUE || Math.abs(best - pref) > 40) {
            best = pref;
            for (int dx = -3; dx <= 3; dx++)
                for (int dz = -3; dz <= 3; dz++)
                    for (int dy = 1; dy <= 4; dy++) level.setBlock(p.set(x + dx, best + dy, z + dz), Blocks.CAVE_AIR.defaultBlockState(), 2);
        }
        BlockState pad = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++) {
                level.setBlock(p.set(x + dx, best, z + dz), pad, 2);
                for (int dy = 1; dy <= 2; dy++)
                    if (dx != 0 || dz != 0 || dy > 1) level.setBlock(p.set(x + dx, best + dy, z + dz), Blocks.CAVE_AIR.defaultBlockState(), 2);
            }
        BlockPos shrine = new BlockPos(x, best + 1, z);
        level.setBlock(shrine, ModReg.SHRINE.get().defaultBlockState(), 2);
        return shrine;
    }

    private static boolean solid(WorldGenLevel level, BlockPos p) {
        BlockState s = level.getBlockState(p);
        return !s.isAir() && s.getFluidState().isEmpty() && !s.is(Blocks.BEDROCK);
    }
}
