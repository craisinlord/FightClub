package com.craisinlord.fightclub.mixin;

import com.craisinlord.fightclub.client.CombatInputClient;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public abstract class MinecraftInputMixin {
    @Inject(method = "handleKeybinds", at = @At("HEAD"))
    private void fightClub$claimThrustClick(CallbackInfo ci) {
        CombatInputClient.beforeKeybinds((Minecraft) (Object) this);
    }

    @Inject(method = "startAttack", at = @At("HEAD"))
    private void fightClub$swingThroughGrass(CallbackInfoReturnable<Boolean> cir) {
        com.craisinlord.fightclub.client.GrassSwing.beforeAttack((Minecraft) (Object) this);
    }

    @Inject(method = "startUseItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/player/LocalPlayer;swing(Lnet/minecraft/world/InteractionHand;)V"))
    private void fightClub$useSwing(CallbackInfo ci) {
        com.craisinlord.fightclub.client.CombatClientPoses.markUseSwing();
    }

    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void fightClub$noAttackWhileCharging(CallbackInfoReturnable<Boolean> cir) {
        com.craisinlord.fightclub.client.LongswordSpinClient.onStartAttack();
        if (CombatInputClient.blocksAttack()
                || com.craisinlord.fightclub.client.LongswordSpinClient.attackNotReady((Minecraft) (Object) this)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "startAttack", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;attack(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/entity/Entity;)V"))
    private void fightClub$attackedEntity(CallbackInfoReturnable<Boolean> cir) {
        com.craisinlord.fightclub.client.LongswordSpinClient.onAttackEntity();
    }

    @Inject(method = "startAttack", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/player/LocalPlayer;swing(Lnet/minecraft/world/InteractionHand;)V"))
    private void fightClub$attackWentThrough(CallbackInfoReturnable<Boolean> cir) {
        CombatInputClient.markAttackWentThrough();
        com.craisinlord.fightclub.client.LongswordSpinClient.onBlockSwing((Minecraft) (Object) this);
        net.minecraft.client.player.LocalPlayer player = ((Minecraft) (Object) this).player;
        if (player != null) CombatInputClient.onSwing(player);
    }

    @org.spongepowered.asm.mixin.injection.ModifyArg(method = "startAttack", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/player/LocalPlayer;swing(Lnet/minecraft/world/InteractionHand;)V"))
    private net.minecraft.world.InteractionHand fightClub$dualSwing(net.minecraft.world.InteractionHand hand) {
        return com.craisinlord.fightclub.client.DualWieldClient.attackHand((Minecraft) (Object) this, hand);
    }

    @Inject(method = "startAttack", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/player/LocalPlayer;resetAttackStrengthTicker()V"))
    private void fightClub$missSwing(CallbackInfoReturnable<Boolean> cir) {
        net.minecraft.client.player.LocalPlayer player = ((Minecraft) (Object) this).player;
        if (player != null) CombatInputClient.onMissSwing(player);
    }

    @com.llamalad7.mixinextras.injector.v2.WrapWithCondition(method = "handleKeybinds", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/Minecraft;continueAttack(Z)V"))
    private boolean fightClub$noMiningWhileCharging(Minecraft self, boolean leftClick) {
        if (com.craisinlord.fightclub.client.LongswordSpinClient.blocksMining(self, leftClick)) return false;
        return !(leftClick && CombatInputClient.blocksAttack());
    }

    @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
    private void fightClub$noUseWhileCharging(CallbackInfo ci) {
        if (CombatInputClient.blocksUse()) ci.cancel();
    }

    @Inject(method = "startUseItem", cancellable = true, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;useItem(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/InteractionResult;"))
    private void fightClub$offhandBeforeWeapon(CallbackInfo ci, @com.llamalad7.mixinextras.sugar.Local net.minecraft.world.InteractionHand hand) {
        if (hand == net.minecraft.world.InteractionHand.MAIN_HAND
                && com.craisinlord.fightclub.client.OffhandPlacing.tryPlace((Minecraft) (Object) this)) ci.cancel();
    }
}
