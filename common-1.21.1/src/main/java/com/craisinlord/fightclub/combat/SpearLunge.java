package com.craisinlord.fightclub.combat;

import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class SpearLunge {
    public static final double PUSH_PER_LEVEL = 0.458D;
    public static final float EXHAUSTION_PER_LEVEL = 4.0F;
    public static final int MIN_FOOD = 7;
    private static final Map<UUID, Long> LAST_JAB = new ConcurrentHashMap<>();

    private SpearLunge() {}

    public static int level(ItemStack stack) {
        if (!CombatWeapons.is(stack.getItem(), "spear")) return 0;
        return Math.max(CombatEnchantments.level(stack, CombatEnchantments.LUNGE), CombatEnchantments.level(stack, CombatEnchantments.VANILLA_LUNGE));
    }

    public static boolean jab(Player player) {
        if (player.level().isClientSide) return false;
        ItemStack stack = player.getMainHandItem();
        int level = level(stack);
        if (level <= 0 || player.isPassenger() || player.isFallFlying() || player.isSpectator()) return false;
        boolean creative = player.getAbilities().instabuild;
        if (!creative && player.getFoodData().getFoodLevel() < MIN_FOOD) return false;
        long now = player.level().getGameTime();
        Long last = LAST_JAB.get(player.getUUID());
        long gap = Math.max(1L, Math.round(player.getCurrentItemAttackStrengthDelay() * 0.8F));
        if (last != null && now >= last && now - last < gap) return false;
        LAST_JAB.put(player.getUUID(), now);
        Vec3 look = player.getLookAngle();
        double push = PUSH_PER_LEVEL * level;
        player.push(look.x * push, 0.0D, look.z * push);
        player.hurtMarked = true;
        if (!creative) player.causeFoodExhaustion(EXHAUSTION_PER_LEVEL * level);
        stack.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), CombatSounds.SPEAR_LUNGE, SoundSource.PLAYERS,
                1.0F, 0.95F + player.getRandom().nextFloat() * 0.1F);
        return true;
    }

    public static void clear(Player player) {
        LAST_JAB.remove(player.getUUID());
    }
}
