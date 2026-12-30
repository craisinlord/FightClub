package com.craisinlord.fightclub.mixin;

import com.craisinlord.fightclub.client.FirstPersonHands;
import com.craisinlord.fightclub.client.PunchyHands;
import com.google.common.base.MoreObjects;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ItemInHandRenderer.class, priority = 100)
public abstract class ItemInHandRendererTakeoverMixin {
    @Shadow @Final private ItemModelResolver itemModelResolver;
    @Shadow private ItemStack mainHandItem;
    @Shadow private ItemStack offHandItem;
    @Shadow private float mainHandHeight;
    @Shadow private float oMainHandHeight;
    @Shadow private float offHandHeight;
    @Shadow private float oOffHandHeight;

    @WrapMethod(method = "renderHandsWithItems")
    private void fightClub$drawingHands(float partialTick, PoseStack poseStack, SubmitNodeCollector collector, LocalPlayer player,
                                        int light, Operation<Void> original) {
        PunchyHands.setDrawing(true);
        try {
            original.call(partialTick, poseStack, collector, player, light);
        } finally {
            PunchyHands.setDrawing(false);
        }
    }

    @Inject(method = "renderHandsWithItems", at = @At("HEAD"), cancellable = true)
    private void fightClub$takeover(float partialTick, PoseStack poseStack, SubmitNodeCollector collector, LocalPlayer player,
                                    int light, CallbackInfo ci) {
        if (!PunchyHands.takesOver(player, partialTick)) return;
        float swing = player.getAttackAnim(partialTick);
        InteractionHand attack = MoreObjects.firstNonNull(player.swingingArm, InteractionHand.MAIN_HAND);
        float xRot = player.getXRot(partialTick);
        float xBob = Mth.lerp(partialTick, player.xBobO, player.xBob);
        float yBob = Mth.lerp(partialTick, player.yBobO, player.yBob);
        poseStack.mulPose(Axis.XP.rotationDegrees((player.getViewXRot(partialTick) - xBob) * 0.1F));
        poseStack.mulPose(Axis.YP.rotationDegrees((player.getViewYRot(partialTick) - yBob) * 0.1F));
        FirstPersonHands hands = (FirstPersonHands) (Object) this;
        float mainEquip = itemModelResolver.swapAnimationScale(mainHandItem) * (1.0F - Mth.lerp(partialTick, oMainHandHeight, mainHandHeight));
        hands.fightClub$drawHand(player, partialTick, xRot, InteractionHand.MAIN_HAND, attack == InteractionHand.MAIN_HAND ? swing : 0.0F,
                mainHandItem, mainEquip, poseStack, collector, light, true);
        float offEquip = itemModelResolver.swapAnimationScale(offHandItem) * (1.0F - Mth.lerp(partialTick, oOffHandHeight, offHandHeight));
        hands.fightClub$drawHand(player, partialTick, xRot, InteractionHand.OFF_HAND, attack == InteractionHand.OFF_HAND ? swing : 0.0F,
                offHandItem, offEquip, poseStack, collector, light, true);
        Minecraft client = Minecraft.getInstance();
        client.gameRenderer.getFeatureRenderDispatcher().renderAllFeatures();
        client.renderBuffers().bufferSource().endBatch();
        ci.cancel();
    }
}
