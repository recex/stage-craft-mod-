package com.stagecraft.core.registry;

import com.stagecraft.core.StageCraft;
import com.stagecraft.equipment.ConsoleBlock;
import com.stagecraft.equipment.FixtureBlock;
import com.stagecraft.equipment.FixtureType;
import com.stagecraft.equipment.SmokeMachineBlock;
import com.stagecraft.equipment.StageStructureBlock;
import com.stagecraft.equipment.TrussBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.EnumMap;
import java.util.Map;

public final class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, StageCraft.MODID);

    /** Um bloco por FixtureType. */
    public static final Map<FixtureType, RegistryObject<Block>> FIXTURES = new EnumMap<>(FixtureType.class);

    static {
        for (FixtureType t : FixtureType.values()) {
            FIXTURES.put(t, BLOCKS.register(t.id(), () -> new FixtureBlock(metal(2.0F), t)));
        }
    }

    public static final RegistryObject<Block> TRUSS_SQUARE =
            BLOCKS.register("truss_square", () -> new TrussBlock(metal(3.0F)));
    public static final RegistryObject<Block> TRUSS_TRIANGULAR =
            BLOCKS.register("truss_triangular", () -> new TrussBlock(metal(3.0F)));
    public static final RegistryObject<Block> TRUSS_CIRCULAR =
            BLOCKS.register("truss_circular", () -> new TrussBlock(metal(3.0F)));
    public static final RegistryObject<Block> SMOKE_MACHINE =
            BLOCKS.register("smoke_machine", () -> new SmokeMachineBlock(metal(2.0F), false));
    public static final RegistryObject<Block> HAZE_MACHINE =
            BLOCKS.register("haze_machine", () -> new SmokeMachineBlock(metal(2.0F), true));

    public static final RegistryObject<Block> LIGHTING_CONSOLE =
            BLOCKS.register("lighting_console", () -> new ConsoleBlock(metal(3.0F)));

    // Estruturas de palco
    public static final RegistryObject<Block> STAGE_PLATFORM = BLOCKS.register("stage_platform",
            () -> new StageStructureBlock(metal(3.0F), Block.box(0, 0, 0, 16, 8, 16)));
    public static final RegistryObject<Block> ROAD_CASE = BLOCKS.register("road_case",
            () -> new StageStructureBlock(metal(2.0F), Block.box(0, 0, 0, 16, 14, 16)));
    public static final RegistryObject<Block> LIGHT_TOWER = BLOCKS.register("light_tower",
            () -> new StageStructureBlock(metal(3.0F), Block.box(0, 0, 0, 16, 16, 16), true));
    public static final RegistryObject<Block> TRUSS_BASE = BLOCKS.register("truss_base",
            () -> new StageStructureBlock(metal(3.0F), Shapes.or(Block.box(1, 0, 1, 15, 2, 15), Block.box(6, 2, 6, 10, 16, 10)), true));
    public static final RegistryObject<Block> TRUSS_CORNER = BLOCKS.register("truss_corner",
            () -> new StageStructureBlock(metal(3.0F), Block.box(0, 0, 0, 16, 16, 16), true));

    private static BlockBehaviour.Properties metal(float strength) {
        return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK)
                .strength(strength).sound(SoundType.METAL).noOcclusion();
    }

    private ModBlocks() {}
}
