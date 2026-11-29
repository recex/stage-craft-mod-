package com.stagecraft.core.registry;

import com.stagecraft.core.StageCraft;
import com.stagecraft.equipment.FixtureType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public final class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, StageCraft.MODID);

    public static final RegistryObject<CreativeModeTab> MAIN = TABS.register("main",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.stagecraft"))
                    .icon(() -> new ItemStack(ModItems.FIXTURES.get(FixtureType.MOVING_HEAD_BEAM).get()))
                    .displayItems((params, out) -> ModItems.ALL.forEach(i -> out.accept(i.get())))
                    .build());

    private ModCreativeTabs() {}
}
