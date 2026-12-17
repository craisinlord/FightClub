package com.craisinlord.fightclub.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

public interface FirstPersonHands {
    boolean fightClub$drawHand(AbstractClientPlayer player, float partialTick, float xRot, InteractionHand hand, float swingProgress,
                               ItemStack stack, float equippedProgress, PoseStack poseStack, SubmitNodeCollector collector, int light,
                               boolean force);
}
