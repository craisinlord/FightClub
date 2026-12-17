package com.craisinlord.fightclub.mixin;

import com.craisinlord.fightclub.combat.CombatEnchantments;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public abstract class RiptideSkewerMixin {
    @Shadow protected int autoSpinAttackTicks;
    @Shadow protected float autoSpinAttackDmg;
    @Shadow protected ItemStack autoSpinAttackItemStack;
    @Shadow protected abstract void setLivingEntityFlag(int flag, boolean value);
    @Shadow protected abstract void doAutoAttackOnTouch(LivingEntity entity);
    @Unique private IntOpenHashSet fightClub$spinPierced;
    @Unique private int fightClub$spinTicker = -1;

    @Inject(method = "checkAutoSpinAttack", at = @At("HEAD"), cancellable = true)
    private void fightClub$pierceSpin(AABB old, AABB current, CallbackInfo ci) {
        int pierces = CombatEnchantments.pierces(autoSpinAttackItemStack);
        if (pierces <= 0) {
            fightClub$endSpin();
            return;
        }
        ci.cancel();
        LivingEntity self = (LivingEntity) (Object) this;
        AttackTickerAccessor ticker = (AttackTickerAccessor) self;
        if (fightClub$spinPierced == null) fightClub$spinPierced = new IntOpenHashSet(4);
        if (fightClub$spinTicker < 0) fightClub$spinTicker = ticker.fightClub$getAttackStrengthTicker();
        boolean touched = false;
        for (Entity entity : self.level().getEntities(self, old.minmax(current))) {
            if (!(entity instanceof LivingEntity living) || fightClub$spinPierced.contains(living.getId())) continue;
            touched = true;
            ticker.fightClub$setAttackStrengthTicker(fightClub$spinTicker);
            doAutoAttackOnTouch(living);
            if (fightClub$spinPierced.size() >= pierces) {
                autoSpinAttackTicks = 0;
                self.setDeltaMovement(self.getDeltaMovement().scale(-0.2D));
                break;
            }
            fightClub$spinPierced.add(living.getId());
        }
        if (!touched && self.horizontalCollision) autoSpinAttackTicks = 0;
        if (autoSpinAttackTicks > 0) return;
        fightClub$endSpin();
        if (self.level().isClientSide()) return;
        setLivingEntityFlag(4, false);
        autoSpinAttackDmg = 0.0F;
        autoSpinAttackItemStack = null;
    }

    @Unique
    private void fightClub$endSpin() {
        fightClub$spinPierced = null;
        fightClub$spinTicker = -1;
    }
}

