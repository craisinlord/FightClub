package com.craisinlord.fightclub.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

public interface FirstPersonHands {
    boolean fightClub$drawHand(PlayerRenderState playerState, FirstPersonHandsAndItemsRenderState state, float partialTick, float xRot,
                               InteractionHand hand, float swingProgress, ItemStack stack, float equippedProgress, PoseStack poseStack,
                               SubmitNodeCollector collector, int light, boolean force);
}
