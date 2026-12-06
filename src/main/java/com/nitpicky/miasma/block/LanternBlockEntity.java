package com.nitpicky.miasma.block;

import com.nitpicky.miasma.ModReg;
import com.nitpicky.miasma.miasma.MiasmaServer;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class LanternBlockEntity extends BlockEntity {
    /** Fuel in %, 0..100. */
    public float fuel;
    /** Seconds of ember left after the fuel ran out. */
    public float ember;

    public LanternBlockEntity(BlockPos pos, BlockState state) {
        super(ModReg.LANTERN_BE.get(), pos, state);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide) MiasmaServer.trackLantern(this, true);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level != null && !level.isClientSide) MiasmaServer.trackLantern(this, false);
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        if (level != null && !level.isClientSide) MiasmaServer.trackLantern(this, false);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putFloat("fuel", fuel);
        tag.putFloat("ember", ember);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        fuel = tag.getFloat("fuel");
        ember = tag.getFloat("ember");
    }
}
