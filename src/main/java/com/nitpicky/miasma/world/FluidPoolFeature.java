package com.nitpicky.miasma.world;

import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;

/** Fills the open air of one biome below a level with a fluid (water lakes, lava floors), optionally capped (ice sheets). */
public class FluidPoolFeature extends Feature<FluidPoolFeature.Config> {
    public record Config(ResourceKey<Biome> biome, BlockState fluid, int level, Optional<BlockState> top) implements FeatureConfiguration {
        public static final Codec<Config> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceKey.codec(Registries.BIOME).fieldOf("biome").forGetter(Config::biome),
                BlockState.CODEC.fieldOf("fluid").forGetter(Config::fluid),
                Codec.INT.fieldOf("level").forGetter(Config::level),
                BlockState.CODEC.optionalFieldOf("top").forGetter(Config::top)
        ).apply(i, Config::new));
    }

    public FluidPoolFeature() {
        super(Config.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<Config> ctx) {
        WorldGenLevel level = ctx.level();
        Config cfg = ctx.config();
        ChunkPos cp = new ChunkPos(ctx.origin());
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        boolean any = false;
        for (int dx = 0; dx < 16; dx++)
            for (int dz = 0; dz < 16; dz++) {
                int x = cp.getMinBlockX() + dx, z = cp.getMinBlockZ() + dz;
                if (!level.getBiome(p.set(x, cfg.level(), z)).is(cfg.biome())) continue;
                for (int y = 8; y < cfg.level(); y++) {
                    p.set(x, y, z);
                    if (!level.getBlockState(p).isAir()) continue;
                    BlockState s = y == cfg.level() - 1 && cfg.top().isPresent() ? cfg.top().get() : cfg.fluid();
                    level.setBlock(p, s, 2);
                    any = true;
                }
            }
        return any;
    }
}
