package com.craisinlord.fightclub.mixin;

import com.craisinlord.fightclub.combat.CombatEnchantments;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.AttackRange;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(AttackRange.class)
public abstract class AttackRangeReachMixin {
    @ModifyReturnValue(method = "effectiveMaxRange", at = @At("RETURN"))
    private float fightClub$reachEnchantment(float range, Entity entity) {
        if (!(entity instanceof LivingEntity living)) return range;
        ItemStack stack = living.getMainHandItem();
        if (stack.get(DataComponents.ATTACK_RANGE) != (Object) this) return range;
        return range + (float) CombatEnchantments.reachBonus(stack);
    }
}

