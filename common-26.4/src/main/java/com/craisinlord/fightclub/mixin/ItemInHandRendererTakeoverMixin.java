package com.craisinlord.fightclub.mixin;

import com.craisinlord.fightclub.client.FirstPersonHands;
import com.craisinlord.fightclub.client.PunchyHands;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = FirstPersonHandsAndItemsRenderer.class, priority = 100)
public abstract class ItemInHandRendererTakeoverMixin {
    @WrapMethod(method = "submitHandsWithItems")
    private void fightClub$drawingHands(float partialTick, PoseStack poseStack, SubmitNodeCollector collector,
                                        PlayerRenderState playerState, FirstPersonHandsAndItemsRenderState state, Operation<Void> original) {
        PunchyHands.setDrawing(true);
        try {
            original.call(partialTick, poseStack, collector, playerState, state);
        } finally {
            PunchyHands.setDrawing(false);
        }
    }

    @Inject(method = "submitHandsWithItems", at = @At("HEAD"), cancellable = true)
    private void fightClub$takeover(float partialTick, PoseStack poseStack, SubmitNodeCollector collector,
                                    PlayerRenderState playerState, FirstPersonHandsAndItemsRenderState state, CallbackInfo ci) {
        AvatarRenderState avatar = playerState.avatarRenderState;
        if (avatar == null || state.handRenderSelection == null || Minecraft.getInstance().player == null
                || !PunchyHands.takesOver(Minecraft.getInstance().player, partialTick)) return;
        float swing = avatar.swingAnimation;
        InteractionHand attack = state.attackHand;
        float xRot = avatar.xRot;
        int light = avatar.lightCoords;
        poseStack.rotateDegrees(Axis.XP, (state.viewXRot - state.xBob) * 0.1F);
        poseStack.rotateDegrees(Axis.YP, (state.viewYRot - state.yBob) * 0.1F);
        if (state.handRenderSelection.renderMainHand) {
            float equip = state.mainHandSwapScale * (1.0F - Mth.lerp(partialTick, state.oldMainHandHeight, state.mainHandHeight));
            fightClub$hand(playerState, state, partialTick, xRot, InteractionHand.MAIN_HAND,
                    attack == InteractionHand.MAIN_HAND ? swing : 0.0F, state.mainHandItem, equip, poseStack, collector, light);
        }
        if (state.handRenderSelection.renderOffHand) {
            float equip = state.offHandSwapScale * (1.0F - Mth.lerp(partialTick, state.oldOffHandHeight, state.offHandHeight));
            fightClub$hand(playerState, state, partialTick, xRot, InteractionHand.OFF_HAND,
                    attack == InteractionHand.OFF_HAND ? swing : 0.0F, state.offHandItem, equip, poseStack, collector, light);
        }
        ci.cancel();
    }

    @Unique
    private void fightClub$hand(PlayerRenderState playerState, FirstPersonHandsAndItemsRenderState state, float partialTick, float xRot,
                                InteractionHand hand, float swing, ItemStack stack, float equip, PoseStack poseStack,
                                SubmitNodeCollector collector, int light) {
        ((FirstPersonHands) (Object) this).fightClub$drawHand(playerState, state, partialTick, xRot, hand, swing, stack, equip,
                poseStack, collector, light, true);
    }
}
