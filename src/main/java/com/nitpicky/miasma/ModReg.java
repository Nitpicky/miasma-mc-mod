package com.nitpicky.miasma;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.nitpicky.miasma.block.LanternBlock;
import com.nitpicky.miasma.block.LanternBlockEntity;
import com.nitpicky.miasma.block.ShrineBlock;
import com.nitpicky.miasma.world.FluidPoolFeature;
import com.nitpicky.miasma.world.RingBiomeSource;
import com.nitpicky.miasma.world.RingDensity;
import com.nitpicky.miasma.world.ShrineFeature;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class ModReg {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MiasmaMod.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MiasmaMod.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MiasmaMod.MODID);
    public static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, MiasmaMod.MODID);
    public static final DeferredRegister<MapCodec<? extends DensityFunction>> DENSITY = DeferredRegister.create(Registries.DENSITY_FUNCTION_TYPE, MiasmaMod.MODID);
    public static final DeferredRegister<MapCodec<? extends BiomeSource>> BIOME_SOURCES = DeferredRegister.create(Registries.BIOME_SOURCE, MiasmaMod.MODID);
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, MiasmaMod.MODID);

    // Tier rock: each ring's stone needs the next pickaxe (stone, iron, diamond).
    public static final DeferredBlock<Block> HARDSTONE = BLOCKS.register("hardstone", () -> new Block(BlockBehaviour.Properties.of()
            .mapColor(MapColor.TERRACOTTA_BROWN).strength(2.5f, 9f).requiresCorrectToolForDrops().sound(SoundType.TUFF)));
    public static final DeferredBlock<Block> DEEPROCK = BLOCKS.register("deeprock", () -> new Block(BlockBehaviour.Properties.of()
            .mapColor(MapColor.DEEPSLATE).strength(4f, 12f).requiresCorrectToolForDrops().sound(SoundType.DEEPSLATE)));
    public static final DeferredBlock<Block> ABYSSAL_ROCK = BLOCKS.register("abyssal_rock", () -> new Block(BlockBehaviour.Properties.of()
            .mapColor(MapColor.COLOR_BLACK).strength(6f, 1200f).requiresCorrectToolForDrops().sound(SoundType.GILDED_BLACKSTONE)));
    public static final DeferredBlock<LanternBlock> LANTERN = BLOCKS.register("lantern", () -> new LanternBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.METAL).strength(1.5f).sound(SoundType.LANTERN).noOcclusion()
            .lightLevel(s -> s.getValue(LanternBlock.LIT) ? 15 : 3)));
    public static final DeferredBlock<ShrineBlock> SHRINE = BLOCKS.register("shrine", () -> new ShrineBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.COLOR_PURPLE).strength(-1f, 3600000f).sound(SoundType.LODESTONE)
            .lightLevel(s -> s.getValue(ShrineBlock.LIT) ? 15 : 4)));

    public static final DeferredItem<BlockItem> HARDSTONE_ITEM = ITEMS.registerSimpleBlockItem(HARDSTONE);
    public static final DeferredItem<BlockItem> DEEPROCK_ITEM = ITEMS.registerSimpleBlockItem(DEEPROCK);
    public static final DeferredItem<BlockItem> ABYSSAL_ROCK_ITEM = ITEMS.registerSimpleBlockItem(ABYSSAL_ROCK);
    public static final DeferredItem<BlockItem> LANTERN_ITEM = ITEMS.registerSimpleBlockItem(LANTERN);
    public static final DeferredItem<BlockItem> SHRINE_ITEM = ITEMS.registerSimpleBlockItem(SHRINE);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LanternBlockEntity>> LANTERN_BE = BLOCK_ENTITIES.register("lantern",
            () -> BlockEntityType.Builder.of(LanternBlockEntity::new, LANTERN.get()).build(null));

    public static final DeferredHolder<Feature<?>, FluidPoolFeature> FLUID_POOL = FEATURES.register("fluid_pool", () -> new FluidPoolFeature());
    public static final DeferredHolder<Feature<?>, ShrineFeature> SHRINES = FEATURES.register("shrines", () -> new ShrineFeature());

    public static final DeferredHolder<MapCodec<? extends DensityFunction>, MapCodec<RingDensity>> RING_DENSITY = DENSITY.register("rings", () -> RingDensity.MAP_CODEC);
    public static final DeferredHolder<MapCodec<? extends BiomeSource>, MapCodec<RingBiomeSource>> RING_BIOMES = BIOME_SOURCES.register("rings", () -> RingBiomeSource.CODEC);

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Boolean>> CARRYING = ATTACHMENTS.register("carrying",
            () -> AttachmentType.builder(() -> Boolean.FALSE).serialize(Codec.BOOL).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Float>> FUEL = ATTACHMENTS.register("fuel",
            () -> AttachmentType.builder(() -> 0f).serialize(Codec.FLOAT).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Float>> EMBER = ATTACHMENTS.register("ember",
            () -> AttachmentType.builder(() -> 0f).serialize(Codec.FLOAT).build());

    public static final ResourceKey<DamageType> MIASMA_DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath(MiasmaMod.MODID, "miasma"));

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        BLOCK_ENTITIES.register(bus);
        FEATURES.register(bus);
        DENSITY.register(bus);
        BIOME_SOURCES.register(bus);
        ATTACHMENTS.register(bus);
    }

    private ModReg() {}
}
