package com.craisinlord.fightclub.mixin;

import com.craisinlord.fightclub.client.CombatClientPoses;
import com.craisinlord.fightclub.combat.CombatEnchantments;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiGraphicsExtractor.class)
public abstract class GuiRiposteCooldownMixin {
    @Inject(method = "itemCooldown", at = @At("TAIL"))
    private void fightClub$riposteCooldown(ItemStack stack, int x, int y, CallbackInfo ci) {
        float left = CombatClientPoses.riposteCooldown(Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true));
        if (left <= 0.0F) return;
        if (stack.isEmpty() || CombatEnchantments.level(stack, CombatEnchantments.RIPOSTE) <= 0) return;
        int top = y + Mth.floor(16.0F * (1.0F - left));
        ((GuiGraphicsExtractor) (Object) this).fill(x, top, x + 16, top + Mth.ceil(16.0F * left), Integer.MAX_VALUE);
    }
}

