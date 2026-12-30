package com.craisinlord.fightclub.compat;

import com.craisinlord.fightclub.FightClub;
import com.craisinlord.fightclub.combat.CombatPlatform;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.lang.reflect.Method;

public final class SilverAgeCompat {
    private static final String PACKAGE = "com.phantomwing.thesilverage.combat.";
    private static final TagKey<EntityType<?>> SENSITIVE = TagKey.create(Registries.ENTITY_TYPE,
            Identifier.fromNamespaceAndPath("thesilverage", "sensitive_to_silver"));
    private static boolean resolved;
    private static Method swingBonus;
    private static Method bonusFor;
    private static Method settings;
    private static Method smite;

    private SilverAgeCompat() {}

    public static float swingBonus(LivingEntity target, DamageSource source) {
        if (!available()) return 0.0f;
        try {
            return (Float) swingBonus.invoke(null, target, source);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError exception) {
            disable(exception);
            return 0.0f;
        }
    }

    public static float stackBonus(ItemStack stack, LivingEntity target) {
        if (!available() || !target.getType().builtInRegistryHolder().is(SENSITIVE)) return 0.0f;
        try {
            Object current = settings.invoke(null);
            return (Boolean) smite.invoke(current) ? (Float) bonusFor.invoke(null, stack, current) : 0.0f;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError exception) {
            disable(exception);
            return 0.0f;
        }
    }

    private static synchronized boolean available() {
        if (!resolved) {
            resolved = true;
            if (CombatPlatform.isModLoaded("thesilverage")) {
                try {
                    Class<?> handler = Class.forName(PACKAGE + "SilverSmiteHandler");
                    Class<?> config = Class.forName(PACKAGE + "SilverUndeadSettings");
                    settings = config.getMethod("fromConfig");
                    smite = config.getMethod("smite");
                    bonusFor = handler.getMethod("getBonusFor", ItemStack.class, config);
                    swingBonus = handler.getMethod("getSwingBonus", Entity.class, DamageSource.class);
                } catch (ReflectiveOperationException | RuntimeException | LinkageError exception) {
                    disable(exception);
                }
            }
        }
        return swingBonus != null;
    }

    private static void disable(Throwable exception) {
        swingBonus = null;
        FightClub.LOGGER.warn("Fight Club: The Silver Age's undead bonus is unavailable for spins, sweeps and throws ({})", exception.toString());
    }
}
