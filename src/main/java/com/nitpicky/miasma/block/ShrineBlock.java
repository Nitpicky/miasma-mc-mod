package com.nitpicky.miasma.block;

import com.nitpicky.miasma.miasma.MiasmaServer;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/** A shrine. Bring a lantern close to light it; lit shrines keep miasma away, refuel a lantern set inside, and link up as warp points. */
public class ShrineBlock extends Block {
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    public ShrineBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(LIT);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            if (!state.getValue(LIT)) sp.displayClientMessage(Component.literal("A cold shrine. Bring a lit lantern close to wake it."), true);
            else if (sp.isShiftKeyDown()) MiasmaServer.warpFrom(sp, pos);
            else sp.displayClientMessage(Component.literal("Lit shrine. Sneak and use it to travel to the next lit shrine."), true);
        }
        return InteractionResult.SUCCESS;
    }
}
