package com.craisinlord.fightclub.mixin;

import com.craisinlord.fightclub.CombatConfig;
import com.craisinlord.fightclub.client.PunchyHands;
import com.craisinlord.fightclub.combat.WeaponKind;
import com.craisinlord.fightclub.compat.BetterCombatCompat;
import com.craisinlord.fightclub.compat.PunchyCompat;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.player.FirstPersonHandsAndItems;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FirstPersonHandsAndItems.class)
public abstract class FirstPersonHandsSwapMixin {
    @WrapMethod(method = "extractRenderState")
    private void fightClub$drawingHands(LocalPlayer player, float partialTicks, FirstPersonHandsAndItemsRenderState state, Operation<Void> original) {
        PunchyHands.setDrawing(true);
        try {
            original.call(player, partialTicks, state);
        } finally {
            PunchyHands.setDrawing(false);
        }
    }

    @ModifyExpressionValue(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/player/LocalPlayer;getItemSwapScale(F)F"))
    private float fightClub$steadyThrust(float scale, LocalPlayer player) {
        if (BetterCombatCompat.isLoaded() || PunchyCompat.isLoaded() || !CombatConfig.enabled(CombatConfig.ANIMATIONS)) return scale;
        return WeaponKind.of(player.getMainHandItem()).thrusts() ? 1.0F : scale;
    }
}

