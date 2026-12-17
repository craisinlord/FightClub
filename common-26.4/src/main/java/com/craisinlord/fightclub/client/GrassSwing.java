package com.craisinlord.fightclub.client;

import com.craisinlord.fightclub.CombatConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.component.AttackRange;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class GrassSwing {
    private GrassSwing() {}

    public static void beforeAttack(Minecraft client) {
        if (!CombatConfig.enabled(CombatConfig.SWING_THROUGH_GRASS)) return;
        LocalPlayer player = client.player;
        Level level = client.level;
        if (player == null || level == null || !(client.hitResult instanceof BlockHitResult block)
                || block.getType() != HitResult.Type.BLOCK) return;
        BlockPos pos = block.getBlockPos();
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || !state.getCollisionShape(level, pos).isEmpty()) return;
        EntityHitResult entity = entityBehind(player, attackRange(player));
        if (entity == null) return;
        client.hitResult = entity;
        client.crosshairPickEntity = entity.getEntity();
    }

    private static double attackRange(Player player) {
        AttackRange range = player.getMainHandItem().get(DataComponents.ATTACK_RANGE);
        return range == null ? player.entityInteractionRange() : Math.max(player.entityInteractionRange(), range.effectiveMaxRange(player));
    }

    public static EntityHitResult entityBehind(Player player, double range) {
        Vec3 from = player.getEyePosition();
        Vec3 look = player.getViewVector(1.0F);
        double reach = range;
        BlockHitResult wall = player.level().clip(new ClipContext(from, from.add(look.scale(range)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (wall.getType() != HitResult.Type.MISS) reach = Math.min(reach, wall.getLocation().distanceTo(from));
        Vec3 to = from.add(look.scale(reach));
        AABB box = player.getBoundingBox().expandTowards(look.scale(reach)).inflate(1.0);
        return ProjectileUtil.getEntityHitResult(player, from, to, box,
                target -> !target.isSpectator() && target.isPickable(), reach * reach);
    }

    public static boolean aimingAtSolidBlock(Player player) {
        double range = player.blockInteractionRange();
        Vec3 from = player.getEyePosition();
        Vec3 look = player.getViewVector(1.0F);
        BlockHitResult wall = player.level().clip(new ClipContext(from, from.add(look.scale(range)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (wall.getType() != HitResult.Type.BLOCK) return false;
        return entityBehind(player, Math.max(range, player.entityInteractionRange())) == null;
    }
}

