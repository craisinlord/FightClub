package com.craisinlord.fightclub.mixin;

import com.craisinlord.fightclub.combat.CombatEnchantments;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(Player.class)
public abstract class PlayerAttackDamageMixin {
    @ModifyArg(method = "attack", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;hurtOrSimulate(Lnet/minecraft/world/damagesource/DamageSource;F)Z"), index = 1)
    private float fightClub$bonusDamage(float damage, @Local(argsOnly = true) Entity target) {
        return CombatEnchantments.meleeDamage((Player) (Object) this, target, damage);
    }
}

