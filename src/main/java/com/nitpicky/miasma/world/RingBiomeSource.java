package com.nitpicky.miasma.world;

import java.util.List;
import java.util.stream.Stream;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;

/**
 * Places biomes from the fixed {@link RingLayout}. The biome list is ordered like
 * {@link RingLayout#BIOME_NAMES}: hub, ring 1 (3), ring 2 (4), ring 3 (3), mantle.
 */
public class RingBiomeSource extends BiomeSource {
    public static final MapCodec<RingBiomeSource> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Biome.CODEC.listOf().fieldOf("biomes").forGetter(s -> s.biomes)
    ).apply(i, RingBiomeSource::new));

    private final List<Holder<Biome>> biomes;
    private static final ThreadLocal<Long2IntOpenHashMap> CACHE = ThreadLocal.withInitial(Long2IntOpenHashMap::new);

    public RingBiomeSource(List<Holder<Biome>> biomes) {
        if (biomes.size() != RingLayout.BIOME_COUNT)
            throw new IllegalArgumentException("miasma:rings needs exactly " + RingLayout.BIOME_COUNT + " biomes, got " + biomes.size());
        this.biomes = biomes;
    }

    @Override
    protected MapCodec<? extends BiomeSource> codec() {
        return CODEC;
    }

    @Override
    protected Stream<Holder<Biome>> collectPossibleBiomes() {
        return biomes.stream();
    }

    @Override
    public Holder<Biome> getNoiseBiome(int qx, int qy, int qz, Climate.Sampler sampler) {
        return biomes.get(biomeIndex(qx << 2, qz << 2));
    }

    /** Biome index at a block column, cached per thread. */
    public static int biomeIndex(int x, int z) {
        Long2IntOpenHashMap c = CACHE.get();
        long k = ((long) (x >> 2) << 32) ^ ((z >> 2) & 0xffffffffL);
        int v = c.getOrDefault(k, -1);
        if (v >= 0) return v;
        if (c.size() > 16384) c.clear();
        v = RingLayout.INSTANCE.sample(x, z).biome();
        c.put(k, v);
        return v;
    }
}
