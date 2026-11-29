package com.stagecraft.equipment;

import com.stagecraft.controller.ConsoleAccess;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Abre o editor de palco 3D (câmera livre, seleção, mover/girar/duplicar, projetos). */
public class StageEditorItem extends Item {
    public StageEditorItem(Properties props) {
        super(props);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) ConsoleAccess.openEditor(player);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
