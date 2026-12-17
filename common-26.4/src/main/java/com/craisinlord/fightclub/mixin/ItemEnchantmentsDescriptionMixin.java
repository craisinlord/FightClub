package com.craisinlord.fightclub.mixin;

import com.craisinlord.fightclub.combat.CombatTooltips;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.function.Consumer;

@Mixin(ItemEnchantments.class)
public abstract class ItemEnchantmentsDescriptionMixin {
    @WrapOperation(method = "addToTooltip", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/enchantment/Enchantment;getFullname(Lnet/minecraft/core/Holder;I)Lnet/minecraft/network/chat/Component;"))
    private Component fightClub$rememberEnchantment(Holder<Enchantment> enchantment, int level, Operation<Component> original) {
        CombatTooltips.pendingDescription(enchantment);
        return original.call(enchantment, level);
    }

    @WrapOperation(method = "addToTooltip", at = @At(value = "INVOKE", target = "Ljava/util/function/Consumer;accept(Ljava/lang/Object;)V"))
    private void fightClub$describeEnchantment(Consumer<Component> consumer, Object line, Operation<Void> original) {
        original.call(consumer, line);
        CombatTooltips.flushDescription(consumer);
    }
}

