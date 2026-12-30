package com.craisinlord.fightclub.combat;

import com.craisinlord.fightclub.CombatConfig;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public final class MaceCharge {
    public static final double SLAM_RADIUS = 2.5D;
    private static final double SLAM_FORWARD = 1.2D;
    private static final double AIR_REACH_BONUS = 1.5D;
    private static final double AIR_BELOW_RADIUS = 2.5D;
    private static final float SLAM_LIFT = 0.35F;
    private static boolean slamming;

    private MaceCharge() {}

    public static boolean enabled() {
        return CombatConfig.enabled(CombatConfig.MACE_CHARGE);
    }

    public static boolean slamming() {
        return slamming;
    }

    public static WeaponSpec spec(Player player) {
        return CombatWeapons.maceSpec(player.getMainHandItem().getItem());
    }

    public static boolean ready(Player player, int heldTicks) {
        WeaponSpec spec = spec(player);
        return spec != null && spec.chargeTicks() > 0 && heldTicks >= spec.chargeTicks();
    }

    public static void release(Player player) {
        if (!(player.level() instanceof ServerLevel level)) return;
        WeaponSpec spec = spec(player);
        if (spec == null) return;
        if (MaceItem.canSmashAttack(player)) {
            airSmash(player);
            return;
        }
        if (player.onGround()) groundSlam(player, level, spec);
    }

    private static void airSmash(Player player) {
        LivingEntity target = airTarget(player);
        player.swing(InteractionHand.MAIN_HAND, true);
        if (target == null) {
            MaceHitStreak.onMiss(player);
            return;
        }
        ((com.craisinlord.fightclub.mixin.LivingEntityAccessor) player).fightClub$setAttackStrengthTicker(1000);
        ItemStack stack = player.getMainHandItem();
        boolean mapped = !(stack.getItem() instanceof MaceItem);
        float bonus = mapped ? Items.MACE.getAttackDamageBonus(target, 0.0F, player.damageSources().playerAttack(player)) : 0.0F;
        float health = target.getHealth() + target.getAbsorptionAmount();
        CombatAttacks.attackWithBonus(player, target, bonus);
        if (mapped && target.getHealth() + target.getAbsorptionAmount() < health) {
            Items.MACE.hurtEnemy(stack, target, player);
            player.resetFallDistance();
        }
        player.resetAttackStrengthTicker();
    }

    public static void afterMappedHit(Player player, LivingEntity target) {
        if (slamming || player.getMainHandItem().getItem() instanceof MaceItem || MaceItem.canSmashAttack(player)) return;
        MaceHitStreak.onHit(player);
        WeaponSpec spec = spec(player);
        if (spec != null) CombatAttacks.sweep(player, target, spec);
    }

    private static LivingEntity airTarget(Player player) {
        double reach = player.entityInteractionRange() + AIR_REACH_BONUS;
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getViewVector(1.0F);
        LivingEntity best = null;
        double bestScore = Double.MAX_VALUE;
        for (LivingEntity entity : candidates(player, player.getBoundingBox().inflate(reach))) {
            Vec3 to = entity.getBoundingBox().getCenter().subtract(eye);
            double distance = to.length();
            if (distance > reach + entity.getBbWidth() * 0.5D) continue;
            double dx = entity.getX() - player.getX(), dz = entity.getZ() - player.getZ();
            boolean below = entity.getY() <= player.getY() && Math.sqrt(dx * dx + dz * dz) <= AIR_BELOW_RADIUS;
            double aim = distance < 1.0E-4D ? 1.0D : to.scale(1.0D / distance).dot(look);
            if (!below && aim < 0.6D) continue;
            if (!player.hasLineOfSight(entity)) continue;
            double score = (1.0D - aim) * 4.0D + distance;
            if (score < bestScore) {
                bestScore = score;
                best = entity;
            }
        }
        return best;
    }

    private static void groundSlam(Player player, ServerLevel level, WeaponSpec spec) {
        Vec3 flat = new Vec3(player.getLookAngle().x, 0.0D, player.getLookAngle().z);
        Vec3 center = player.position().add(flat.lengthSqr() < 1.0E-4D ? Vec3.ZERO : flat.normalize().scale(SLAM_FORWARD));
        player.swing(InteractionHand.MAIN_HAND, true);
        float bonus = Math.max(0.0F, CombatWeapons.chargeDamage(player.getMainHandItem(), spec)
                - (float) player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE));
        int hits = 0;
        slamming = true;
        try {
            for (LivingEntity target : candidates(player, new AABB(center, center).inflate(SLAM_RADIUS, 1.5D, SLAM_RADIUS))) {
                double dx = target.getX() - center.x, dz = target.getZ() - center.z;
                if (Math.sqrt(dx * dx + dz * dz) > SLAM_RADIUS + target.getBbWidth() * 0.5D) continue;
                ((com.craisinlord.fightclub.mixin.LivingEntityAccessor) player).fightClub$setAttackStrengthTicker(1000);
                CombatAttacks.attackWithBonus(player, target, bonus);
                hits++;
                if (spec.chargeKnockback() > 0.0F) {
                    CombatPlatform.knockback(target, spec.chargeKnockback() * 0.6F, center.x - target.getX(), center.z - target.getZ(), player);
                    target.setDeltaMovement(target.getDeltaMovement().add(0.0D, SLAM_LIFT, 0.0D));
                    target.hurtMarked = true;
                }
            }
        } finally {
            slamming = false;
        }
        player.resetAttackStrengthTicker();
        if (hits > 0) MaceHitStreak.onHit(player);
        else MaceHitStreak.onMiss(player);
        level.levelEvent(2013, net.minecraft.core.BlockPos.containing(center.x, player.getY() - 0.5D, center.z), 750);
        level.playSound(null, center.x, player.getY(), center.z, hits > 0 ? SoundEvents.MACE_SMASH_GROUND_HEAVY : SoundEvents.MACE_SMASH_GROUND,
                SoundSource.PLAYERS, 1.0F, 1.0F);
        CombatRecovery.start(player, spec.recoveryTicks());
    }

    private static List<LivingEntity> candidates(Player player, AABB box) {
        return player.level().getEntitiesOfClass(LivingEntity.class, box, entity -> entity != player && entity.isAlive()
                && !player.isAlliedTo(entity) && !(entity instanceof ArmorStand stand && stand.isMarker()) && !entity.isSpectator());
    }
}
