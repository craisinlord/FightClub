package com.craisinlord.fightclub.combat;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class CombatEnchantments {
    public static final ResourceKey<Enchantment> SKEWER = key("skewer");
    public static final ResourceKey<Enchantment> REACH = key("reach");
    public static final ResourceKey<Enchantment> RIPOSTE = key("riposte");
    public static final ResourceKey<Enchantment> CYCLONE = key("cyclone");
    public static final ResourceKey<Enchantment> RELENTLESS = key("relentless");
    public static final ResourceKey<Enchantment> CONCUSSIVE = key("concussive");
    public static final TagKey<Item> THROWING = itemTag("enchantable/throwing");
    public static final TagKey<Item> THRUST = itemTag("enchantable/thrust");
    public static final TagKey<Item> PARRY = itemTag("enchantable/parry");
    public static final TagKey<Item> LONGSWORD = itemTag("enchantable/longsword");
    public static final float TIDE_BONUS = 3.0F;
    public static final int SHIELD_ENCHANTABILITY = 10;
    public static final double REACH_PER_LEVEL = 0.5D;
    public static final float CYCLONE_EXTRA_DAMAGE = 0.6F;
    private static final int RIPOSTE_TICKS = 30;
    private static final float RIPOSTE_PER_LEVEL = 0.2F;
    private static final int CONCUSSIVE_TICKS = 20;
    private static final double CONCUSSIVE_KNOCKBACK = 0.5D;

    private record Riposte(long expireTick, int level, Item item) {}
    private static final Map<UUID, Riposte> RIPOSTES = new ConcurrentHashMap<>();

    private CombatEnchantments() {}

    private static ResourceKey<Enchantment> key(String path) {
        return ResourceKey.create(Registries.ENCHANTMENT, ResourceLocation.fromNamespaceAndPath(com.craisinlord.fightclub.FightClub.MOD_ID, path));
    }

    private static TagKey<Item> itemTag(String path) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(com.craisinlord.fightclub.FightClub.MOD_ID, path));
    }

    public static int level(ItemStack stack, ResourceKey<Enchantment> key) {
        if (stack == null || stack.isEmpty()) return 0;
        for (Object2IntMap.Entry<Holder<Enchantment>> entry : stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY).entrySet()) {
            if (entry.getKey().is(key)) return entry.getIntValue();
        }
        return 0;
    }

    public static int pierces(ItemStack stack) {
        return level(stack, SKEWER);
    }

    public static Boolean supportsByKind(Enchantment enchantment, ItemStack stack) {
        TagKey<Item> tag = enchantment.definition().supportedItems().unwrapKey().orElse(null);
        if (tag == null) return null;
        String weapon = CombatWeapons.weapon(stack.getItem());
        if (weapon == null) return null;
        if (tag.equals(THROWING)) return weapon.equals("spear") && CombatWeaponItem.canThrow(CombatWeapons.material(stack.getItem()), weapon);
        if (tag.equals(THRUST)) return weapon.equals("spear");
        if (tag.equals(PARRY)) return weapon.equals("sword");
        if (tag.equals(LONGSWORD)) return weapon.equals("longsword");
        return null;
    }

    public static double reachBonus(ItemStack stack) {
        return REACH_PER_LEVEL * level(stack, REACH);
    }

    public static float tideBonus(ItemStack weapon, Entity target) {
        if (weapon == null || !CombatWeapons.isTrident(weapon.getItem()) || !(target instanceof LivingEntity)) return 0.0F;
        return target.getType().builtInRegistryHolder().is(EntityTypeTags.SENSITIVE_TO_IMPALING) || target.isInWaterOrRain() ? TIDE_BONUS : 0.0F;
    }

    public static float meleeDamage(LivingEntity attacker, Entity target, float damage) {
        float total = damage + tideBonus(attacker.getMainHandItem(), target);
        if (!(attacker instanceof Player player) || !(player.level() instanceof ServerLevel)) return total;
        Riposte riposte = RIPOSTES.remove(player.getUUID());
        if (riposte == null || !riposteValid(player, riposte)) return total;
        float bonus = 1.0F + RIPOSTE_PER_LEVEL * riposte.level();
        if (CombatAttacks.capturedStrength(player) > 0.9F && !naturalCrit(player, target)) {
            bonus *= 1.5F;
            player.crit(target);
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_ATTACK_CRIT, player.getSoundSource(), 1.0F, 1.0F);
        }
        return total * bonus;
    }

    private static boolean naturalCrit(Player player, Entity target) {
        return !CombatVanillaRules.suppressesCrits(player) && target instanceof LivingEntity
                && player.fallDistance > 0.0F && !player.onGround() && !player.onClimbable() && !player.isInWater()
                && !player.hasEffect(MobEffects.BLINDNESS) && !player.isPassenger() && !player.isSprinting();
    }

    public static void openRiposte(Player defender) {
        if (!(defender.level() instanceof ServerLevel level)) return;
        ItemStack sword = defender.getUseItem().isEmpty() ? defender.getMainHandItem() : defender.getUseItem();
        int riposte = level(sword, RIPOSTE);
        if (riposte <= 0) return;
        RIPOSTES.put(defender.getUUID(), new Riposte(level.getGameTime() + RIPOSTE_TICKS, riposte, sword.getItem()));
        level.playSound(null, defender.getX(), defender.getY(), defender.getZ(), SoundEvents.TRIDENT_RETURN, SoundSource.PLAYERS, 0.5F, 1.8F);
        level.sendParticles(ParticleTypes.ENCHANTED_HIT, defender.getX(), defender.getY(0.6D), defender.getZ(), 8, 0.3D, 0.3D, 0.3D, 0.1D);
    }

    public static boolean riposteReady(Player player) {
        if (!(player.level() instanceof ServerLevel)) return false;
        Riposte riposte = RIPOSTES.get(player.getUUID());
        if (riposte == null) return false;
        if (riposteValid(player, riposte)) return true;
        RIPOSTES.remove(player.getUUID());
        return false;
    }

    private static boolean riposteValid(Player player, Riposte riposte) {
        return player.level().getGameTime() <= riposte.expireTick() && player.getMainHandItem().getItem() == riposte.item();
    }

    public static void clear(Player player) {
        RIPOSTES.remove(player.getUUID());
    }

    public static int extraSpins(ItemStack stack) {
        return level(stack, CYCLONE);
    }

    public static int streakStacks(Player player) {
        return level(player.getMainHandItem(), RELENTLESS);
    }

    public static double streakWindow(Player player) {
        return 1.0D + 0.5D * level(player.getMainHandItem(), RELENTLESS);
    }

    public static double concussive(Player player, LivingEntity target, ItemStack shield) {
        int level = level(shield, CONCUSSIVE);
        if (level <= 0) return 1.0D;
        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, CONCUSSIVE_TICKS * level, 1), player);
        if (target instanceof Player struck) {
            struck.resetAttackStrengthTicker();
            CombatPlatform.sendToPlayer(struck, new CombatPosePayload(struck.getId(), CombatPosePayload.STAGGER));
        }
        return 1.0D + CONCUSSIVE_KNOCKBACK * level;
    }
}
