package com.stagecraft.equipment;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Estrutura de palco estática com forma própria. "passesBeam": estruturas abertas não bloqueiam feixes. */
public class StageStructureBlock extends Block {
    private final VoxelShape shape;
    private final boolean passesBeam;

    public StageStructureBlock(Properties props, VoxelShape shape) {
        this(props, shape, false);
    }

    public StageStructureBlock(Properties props, VoxelShape shape, boolean passesBeam) {
        super(props);
        this.shape = shape;
        this.passesBeam = passesBeam;
    }

    public boolean passesBeam() {
        return passesBeam;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return shape;
    }
}
