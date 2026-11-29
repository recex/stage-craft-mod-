package com.stagecraft.core.registry;

import com.stagecraft.core.StageCraft;
import com.stagecraft.equipment.FixtureBlockEntity;
import com.stagecraft.equipment.SmokeMachineBlockEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, StageCraft.MODID);

    /** Um único tipo de BE serve a todos os fixtures (o tipo vem do bloco). */
    public static final RegistryObject<BlockEntityType<FixtureBlockEntity>> FIXTURE =
            BLOCK_ENTITIES.register("fixture", () -> BlockEntityType.Builder
                    .of(FixtureBlockEntity::new,
                            ModBlocks.FIXTURES.values().stream().map(RegistryObject::get).toArray(Block[]::new))
                    .build(null));

    public static final RegistryObject<BlockEntityType<SmokeMachineBlockEntity>> SMOKE_MACHINE =
            BLOCK_ENTITIES.register("smoke_machine", () -> BlockEntityType.Builder
                    .of(SmokeMachineBlockEntity::new, ModBlocks.SMOKE_MACHINE.get(), ModBlocks.HAZE_MACHINE.get())
                    .build(null));

    private ModBlockEntities() {}
}
