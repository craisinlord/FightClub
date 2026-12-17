package com.craisinlord.fightclub.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

public interface FirstPersonHands {
    boolean fightClub$drawHand(AbstractClientPlayer player, float partialTick, float pitch, InteractionHand hand, float swingProgress,
                               ItemStack stack, float equippedProgress, PoseStack poseStack, MultiBufferSource buffer, int light, boolean force);
}
