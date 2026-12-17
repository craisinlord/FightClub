package com.craisinlord.fightclub.mixin;

import com.craisinlord.fightclub.combat.CombatEnchantments;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import com.llamalad7.mixinextras.sugar.Local;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ThrownTrident.class)
public abstract class ThrownTridentCombatMixin extends AbstractArrow {
    @Shadow private boolean dealtDamage;
    @Unique private final IntOpenHashSet fightClub$pierced = new IntOpenHashSet();

    protected ThrownTridentCombatMixin(EntityType<? extends AbstractArrow> type, Level level) {
        super(type, level);
    }

    @Inject(method = "onHitEntity", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/projectile/arrow/ThrownTrident;deflect(Lnet/minecraft/world/entity/projectile/ProjectileDeflection;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/EntityReference;ZLnet/minecraft/world/phys/Vec3;)Z"),
            cancellable = true)
    private void fightClub$pierce(EntityHitResult hit, CallbackInfo ci) {
        if (!(hit.getEntity() instanceof LivingEntity) || fightClub$pierced.size() >= CombatEnchantments.pierces(getWeaponItem())) return;
        fightClub$pierced.add(hit.getEntity().getId());
        dealtDamage = false;
        playSound(SoundEvents.TRIDENT_HIT, 1.0F, 1.0F);
        ci.cancel();
        EntityHitResult next = findHitEntity(hit.getLocation(), position().add(getDeltaMovement()));
        if (next != null) onHitEntity(next);
    }

    @ModifyArg(method = "onHitEntity", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;hurtOrSimulate(Lnet/minecraft/world/damagesource/DamageSource;F)Z"), index = 1)
    private float fightClub$tide(float damage, @Local(argsOnly = true) EntityHitResult hit) {
        return getOwner() instanceof net.minecraft.world.entity.player.Player ? damage + CombatEnchantments.tideBonus(getWeaponItem(), hit.getEntity()) : damage;
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        return super.canHitEntity(entity) && !fightClub$pierced.contains(entity.getId());
    }
}

