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
    public static final ResourceKey<Enchantment> BACKSTAB = key("backstab");
    public static final ResourceKey<Enchantment> LUNGE = key("lunge");
    public static final ResourceKey<Enchantment> VANILLA_LUNGE = ResourceKey.create(Registries.ENCHANTMENT, ResourceLocation.withDefaultNamespace("lunge"));
    public static final TagKey<Item> THROWING = itemTag("enchantable/throwing");
    public static final TagKey<Item> THRUST = itemTag("enchantable/thrust");
    public static final TagKey<Item> PARRY = itemTag("enchantable/parry");
    public static final TagKey<Item> LONGSWORD = itemTag("enchantable/longsword");
    public static final TagKey<Item> DAGGER = itemTag("enchantable/dagger");
    public static final TagKey<Item> LUNGE_ITEMS = itemTag("enchantable/lunge");
    public static final TagKey<Item> VANILLA_LUNGE_ITEMS = TagKey.create(Registries.ITEM, ResourceLocation.withDefaultNamespace("lunge_enchantable"));
    public static final float TIDE_BONUS = 3.0F;
    public static final int SHIELD_ENCHANTABILITY = 10;
    public static final double REACH_PER_LEVEL = 0.5D;
    public static final float CYCLONE_EXTRA_DAMAGE = 0.6F;
    private static final int RIPOSTE_TICKS = 30;
    private static final float RIPOSTE_PER_LEVEL = 0.5F;
    public static final float BACKSTAB_PER_LEVEL = 0.3F;
    public static final float BACKSTAB_ANGLE_DEGREES = 110.0F;
    private static final int CONCUSSIVE_TICKS = 20;

    private record Riposte(long expireTick, int level, Item item) {}
    private static final Map<UUID, Riposte> RIPOSTES = new ConcurrentHashMap<>();
    public static final int RIPOSTE_COOLDOWN_TICKS = 60;
    private static final Map<UUID, Long> RIPOSTE_COOLDOWNS = new ConcurrentHashMap<>();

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
        if (tag.equals(DAGGER)) return weapon.equals("dagger");
        if (tag.equals(LUNGE_ITEMS) || tag.equals(VANILLA_LUNGE_ITEMS)) return weapon.equals("spear");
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
        if (!(attacker instanceof Player player) || !(player.level() instanceof ServerLevel level)) return total;
        total *= backstab(player.getMainHandItem(), target, player.position());
        Riposte riposte = RIPOSTES.remove(player.getUUID());
        if (riposte == null || !riposteValid(player, riposte)) return total;
        float bonus = 1.0F + RIPOSTE_PER_LEVEL * riposte.level();
        level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 1.0F, 1.4F);
        level.sendParticles(ParticleTypes.ENCHANTED_HIT, target.getX(), target.getY(0.6D), target.getZ(), 14, 0.3D, 0.3D, 0.3D, 0.25D);
        if (CombatAttacks.capturedStrength(player) > 0.9F && !naturalCrit(player, target)) {
            bonus *= 1.5F;
            player.crit(target);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_ATTACK_CRIT, player.getSoundSource(), 1.0F, 1.0F);
        }
        return total * bonus;
    }

    public static float backstab(ItemStack weapon, Entity target, net.minecraft.world.phys.Vec3 from) {
        int level = level(weapon, BACKSTAB);
        if (level <= 0 || !(target instanceof LivingEntity living) || !behind(living, from)) return 1.0F;
        if (living.level() instanceof ServerLevel server) {
            server.playSound(null, living.getX(), living.getY(), living.getZ(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.0F, 0.6F);
            server.sendParticles(ParticleTypes.SMOKE, living.getX(), living.getY(0.6D), living.getZ(), 10, 0.25D, 0.3D, 0.25D, 0.02D);
        }
        return 1.0F + BACKSTAB_PER_LEVEL * level;
    }

    public static boolean behind(LivingEntity target, net.minecraft.world.phys.Vec3 from) {
        double dx = from.x - target.getX(), dz = from.z - target.getZ();
        double length = Math.sqrt(dx * dx + dz * dz);
        if (length < 1.0E-4D) return false;
        float yaw = target.yBodyRot * net.minecraft.util.Mth.DEG_TO_RAD;
        double facing = (-net.minecraft.util.Mth.sin(yaw) * dx + net.minecraft.util.Mth.cos(yaw) * dz) / length;
        return facing <= -Math.cos(Math.toRadians(BACKSTAB_ANGLE_DEGREES * 0.5D));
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
        long now = level.getGameTime();
        Long cooldown = RIPOSTE_COOLDOWNS.get(defender.getUUID());
        if (cooldown != null && now < cooldown && cooldown - now <= RIPOSTE_COOLDOWN_TICKS) return;
        RIPOSTE_COOLDOWNS.put(defender.getUUID(), now + RIPOSTE_COOLDOWN_TICKS);
        RIPOSTES.put(defender.getUUID(), new Riposte(now + RIPOSTE_TICKS, riposte, sword.getItem()));
        level.playSound(null, defender.getX(), defender.getY(), defender.getZ(), SoundEvents.TRIDENT_RETURN, SoundSource.PLAYERS, 1.0F, 1.8F);
        level.playSound(null, defender.getX(), defender.getY(), defender.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.5F, 1.2F);
        level.sendParticles(ParticleTypes.ENCHANTED_HIT, defender.getX(), defender.getY(0.6D), defender.getZ(), 16, 0.35D, 0.4D, 0.35D, 0.15D);
        CombatPlatform.sendToPlayer(defender, new CombatPosePayload(defender.getId(), CombatPosePayload.RIPOSTE));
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
        long left = riposte.expireTick() - player.level().getGameTime();
        return left >= 0 && left <= RIPOSTE_TICKS && player.getMainHandItem().getItem() == riposte.item();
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
        WeaponSpec spec = CombatWeapons.shieldSpec(shield);
        return 1.0D + (spec == null ? WeaponSpec.DEFAULT_CONCUSSIVE_KNOCKBACK : spec.concussiveKnockback()) * level;
    }
}
