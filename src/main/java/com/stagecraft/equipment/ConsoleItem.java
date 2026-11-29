package com.stagecraft.equipment;

import com.stagecraft.controller.ConsoleAccess;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Controle portátil: abre a controladora de qualquer lugar. */
public class ConsoleItem extends Item {
    public ConsoleItem(Properties props) {
        super(props);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) ConsoleAccess.open(player);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
