package com.craisinlord.fightclub.mixin;

import com.craisinlord.fightclub.client.FirstPersonHands;
import com.craisinlord.fightclub.client.PunchyHands;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ItemInHandRenderer.class, priority = 100)
public abstract class ItemInHandRendererTakeoverMixin {
    @Shadow private ItemStack mainHandItem;
    @Shadow private ItemStack offHandItem;
    @Shadow private float mainHandHeight;
    @Shadow private float oMainHandHeight;
    @Shadow private float offHandHeight;
    @Shadow private float oOffHandHeight;

    @WrapMethod(method = "renderHandsWithItems")
    private void fightClub$drawingHands(float partialTick, PoseStack poseStack, MultiBufferSource.BufferSource buffer,
                                        LocalPlayer player, int light, Operation<Void> original) {
        PunchyHands.setDrawing(true);
        try {
            original.call(partialTick, poseStack, buffer, player, light);
        } finally {
            PunchyHands.setDrawing(false);
        }
    }

    @Inject(method = "renderHandsWithItems", at = @At("HEAD"), cancellable = true)
    private void fightClub$takeover(float partialTick, PoseStack poseStack, MultiBufferSource.BufferSource buffer,
                                    LocalPlayer player, int light, CallbackInfo ci) {
        if (!PunchyHands.takesOver(player, partialTick)) return;
        float attack = player.getAttackAnim(partialTick);
        InteractionHand swinging = player.swingingArm == null ? InteractionHand.MAIN_HAND : player.swingingArm;
        float pitch = Mth.lerp(partialTick, player.xRotO, player.getXRot());
        float xBob = Mth.lerp(partialTick, player.xBobO, player.xBob);
        float yBob = Mth.lerp(partialTick, player.yBobO, player.yBob);
        poseStack.mulPose(Axis.XP.rotationDegrees((player.getViewXRot(partialTick) - xBob) * 0.1F));
        poseStack.mulPose(Axis.YP.rotationDegrees((player.getViewYRot(partialTick) - yBob) * 0.1F));
        FirstPersonHands hands = (FirstPersonHands) (Object) this;
        hands.fightClub$drawHand(player, partialTick, pitch, InteractionHand.MAIN_HAND,
                swinging == InteractionHand.MAIN_HAND ? attack : 0.0F, mainHandItem,
                1.0F - Mth.lerp(partialTick, oMainHandHeight, mainHandHeight), poseStack, buffer, light, true);
        hands.fightClub$drawHand(player, partialTick, pitch, InteractionHand.OFF_HAND,
                swinging == InteractionHand.OFF_HAND ? attack : 0.0F, offHandItem,
                1.0F - Mth.lerp(partialTick, oOffHandHeight, offHandHeight), poseStack, buffer, light, true);
        buffer.endBatch();
        ci.cancel();
    }
}
