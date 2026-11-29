package com.stagecraft.core.registry;

import com.stagecraft.core.StageCraft;
import com.stagecraft.equipment.ConsoleItem;
import com.stagecraft.equipment.FixtureType;
import com.stagecraft.equipment.StageEditorItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, StageCraft.MODID);

    public static final Map<FixtureType, RegistryObject<Item>> FIXTURES = new EnumMap<>(FixtureType.class);
    /** Todos os itens do mod, na ordem da aba criativa. */
    public static final List<RegistryObject<Item>> ALL = new ArrayList<>();

    static {
        for (FixtureType t : FixtureType.values()) {
            FIXTURES.put(t, blockItem(t.id(), ModBlocks.FIXTURES.get(t)));
        }
    }

    public static final RegistryObject<Item> LIGHTING_CONSOLE = blockItem("lighting_console", ModBlocks.LIGHTING_CONSOLE);
    public static final RegistryObject<Item> LIGHTING_REMOTE =
            register("lighting_remote", () -> new ConsoleItem(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> STAGE_EDITOR =
            register("stage_editor", () -> new StageEditorItem(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> TRUSS_SQUARE = blockItem("truss_square", ModBlocks.TRUSS_SQUARE);
    public static final RegistryObject<Item> TRUSS_TRIANGULAR = blockItem("truss_triangular", ModBlocks.TRUSS_TRIANGULAR);
    public static final RegistryObject<Item> TRUSS_CIRCULAR = blockItem("truss_circular", ModBlocks.TRUSS_CIRCULAR);
    public static final RegistryObject<Item> TRUSS_BASE = blockItem("truss_base", ModBlocks.TRUSS_BASE);
    public static final RegistryObject<Item> TRUSS_CORNER = blockItem("truss_corner", ModBlocks.TRUSS_CORNER);
    public static final RegistryObject<Item> LIGHT_TOWER = blockItem("light_tower", ModBlocks.LIGHT_TOWER);
    public static final RegistryObject<Item> STAGE_PLATFORM = blockItem("stage_platform", ModBlocks.STAGE_PLATFORM);
    public static final RegistryObject<Item> ROAD_CASE = blockItem("road_case", ModBlocks.ROAD_CASE);
    public static final RegistryObject<Item> SMOKE_MACHINE = blockItem("smoke_machine", ModBlocks.SMOKE_MACHINE);
    public static final RegistryObject<Item> HAZE_MACHINE = blockItem("haze_machine", ModBlocks.HAZE_MACHINE);

    private static RegistryObject<Item> register(String id, Supplier<Item> supplier) {
        RegistryObject<Item> o = ITEMS.register(id, supplier);
        ALL.add(o);
        return o;
    }

    private static RegistryObject<Item> blockItem(String id, RegistryObject<Block> block) {
        RegistryObject<Item> o = ITEMS.register(id, () -> new BlockItem(block.get(), new Item.Properties()));
        ALL.add(o);
        return o;
    }

    private ModItems() {}
}
