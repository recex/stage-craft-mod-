package com.stagecraft.core;

import com.stagecraft.configuration.StageCraftConfig;
import com.stagecraft.core.registry.ModBlockEntities;
import com.stagecraft.core.registry.ModBlocks;
import com.stagecraft.core.registry.ModCreativeTabs;
import com.stagecraft.core.registry.ModItems;
import com.stagecraft.networking.StageNetwork;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

/** Ponto de entrada do STAGECRAFT 3D. Só registra os sistemas; a lógica fica nos módulos. */
@Mod(StageCraft.MODID)
public class StageCraft {
    public static final String MODID = "stagecraft";

    public StageCraft() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ModBlocks.BLOCKS.register(bus);
        ModItems.ITEMS.register(bus);
        ModBlockEntities.BLOCK_ENTITIES.register(bus);
        ModCreativeTabs.TABS.register(bus);
        StageNetwork.register();
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, StageCraftConfig.CLIENT_SPEC);
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, StageCraftConfig.SERVER_SPEC);
    }
}
