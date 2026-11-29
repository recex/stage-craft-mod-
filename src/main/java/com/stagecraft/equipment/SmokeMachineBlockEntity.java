package com.stagecraft.equipment;

import com.stagecraft.core.registry.ModBlockEntities;
import com.stagecraft.lighting.FogField;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Só existe para o cliente saber, mesmo de longe, quais máquinas estão ligadas (FogField). */
public class SmokeMachineBlockEntity extends BlockEntity {
    public SmokeMachineBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SMOKE_MACHINE.get(), pos, state);
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, SmokeMachineBlockEntity be) {
        if (level.getGameTime() % 10L != 0L) return;
        if (state.getValue(SmokeMachineBlock.ACTIVE)) {
            FogField.register(pos, ((SmokeMachineBlock) state.getBlock()).isHaze() ? 0.6F : 1F);
        } else {
            FogField.unregister(pos);
        }
    }
}
