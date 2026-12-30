package com.craisinlord.fightclub.combat;

import com.craisinlord.fightclub.CombatConfig;
import com.craisinlord.fightclub.compat.BetterCombatCompat;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class MaceHitStreak {
    private static final ResourceLocation MODIFIER = ResourceLocation.fromNamespaceAndPath("fight_club", "mace_hit_streak");
    private record Streak(int stacks, long hitTick, long expireTick) {}
    private static final Map<UUID, Streak> STREAKS = new ConcurrentHashMap<>();

    private MaceHitStreak() {}

    public static void onHit(Player player) {
        if (player.level().isClientSide || !CombatConfig.enabled(CombatConfig.MACE_HIT_STREAK)
                || !CombatWeapons.isMace(player.getMainHandItem().getItem())) return;
        WeaponSpec spec = CombatWeapons.maceSpec(player.getMainHandItem().getItem());
        if (spec == null || spec.hitStreakSpeedBonus() <= 0.0f || spec.hitStreakMaxStacks() <= 0) return;
        Streak previous = STREAKS.get(player.getUUID());
        long now = player.level().getGameTime();
        if (previous != null && previous.hitTick() == now && BetterCombatCompat.swinging(player)) return;
        int stacks = Math.min(spec.hitStreakMaxStacks() + CombatEnchantments.streakStacks(player), previous == null ? 1 : previous.stacks() + 1);
        AttributeInstance speed = player.getAttribute(Attributes.ATTACK_SPEED);
        if (speed == null) return;
        speed.removeModifier(MODIFIER);
        speed.addTransientModifier(new AttributeModifier(MODIFIER, spec.hitStreakSpeedBonus() * stacks,
                AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        long expire = now + (long) Math.ceil(player.getCurrentItemAttackStrengthDelay())
                + Math.round(spec.hitStreakWindowTicks() * CombatEnchantments.streakWindow(player));
        STREAKS.put(player.getUUID(), new Streak(stacks, now, expire));
    }

    public static void onMiss(Player player) {
        if (CombatWeapons.isMace(player.getMainHandItem().getItem())) reset(player);
    }

    public static void tick(Player player) {
        Streak streak = STREAKS.get(player.getUUID());
        if (streak == null) return;
        if (!CombatWeapons.isMace(player.getMainHandItem().getItem()) || player.level().getGameTime() > streak.expireTick()
                || !CombatConfig.enabled(CombatConfig.MACE_HIT_STREAK)) {
            reset(player);
        }
    }

    public static void reset(Player player) {
        STREAKS.remove(player.getUUID());
        AttributeInstance speed = player.getAttribute(Attributes.ATTACK_SPEED);
        if (speed != null) speed.removeModifier(MODIFIER);
    }
}
