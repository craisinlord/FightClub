package com.craisinlord.fightclub.mixin;

import com.craisinlord.fightclub.client.CombatClientPoses;
import com.craisinlord.fightclub.combat.CombatEnchantments;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiGraphics.class)
public abstract class GuiRiposteCooldownMixin {
    @Inject(method = "renderItemDecorations(Lnet/minecraft/client/gui/Font;Lnet/minecraft/world/item/ItemStack;IILjava/lang/String;)V", at = @At("TAIL"))
    private void fightClub$riposteCooldown(Font font, ItemStack stack, int x, int y, String text, CallbackInfo ci) {
        if (stack.isEmpty() || CombatEnchantments.level(stack, CombatEnchantments.RIPOSTE) <= 0) return;
        float left = CombatClientPoses.riposteCooldown(Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true));
        if (left <= 0.0F) return;
        GuiGraphics graphics = (GuiGraphics) (Object) this;
        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, 200.0F);
        int top = y + Mth.floor(16.0F * (1.0F - left));
        graphics.fill(RenderType.guiOverlay(), x, top, x + 16, top + Mth.ceil(16.0F * left), 0x7FFFFFFF);
        graphics.pose().popPose();
    }
}
