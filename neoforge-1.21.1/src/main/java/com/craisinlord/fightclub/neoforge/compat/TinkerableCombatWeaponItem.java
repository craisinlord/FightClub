package com.craisinlord.fightclub.neoforge.compat;

import com.blakebr0.mysticalagriculture.api.tinkering.Augment;
import com.blakebr0.mysticalagriculture.api.tinkering.AugmentType;
import com.blakebr0.mysticalagriculture.api.tinkering.ITinkerable;
import com.blakebr0.mysticalagriculture.api.util.AugmentUtils;
import com.blakebr0.mysticalagriculture.init.ModDataComponentTypes;
import com.blakebr0.mysticalagriculture.lib.ModTooltips;
import com.craisinlord.fightclub.combat.CombatWeaponItem;
import com.craisinlord.fightclub.compat.CompatAbilities;
import com.craisinlord.fightclub.compat.CompatMaterial;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

public final class TinkerableCombatWeaponItem extends CombatWeaponItem implements ITinkerable {
    private static final EnumSet<AugmentType> TYPES = EnumSet.of(AugmentType.WEAPON, AugmentType.SWORD);

    private final int tinkerableTier;
    private final int slots;

    private TinkerableCombatWeaponItem(CompatMaterial material, String weapon, int tinkerableTier, int slots) {
        super(material.material, weapon, material, CompatAbilities.properties(material)
                .component(ModDataComponentTypes.EQUIPPED_AUGMENTS, new ArrayList<>(slots)));
        this.tinkerableTier = tinkerableTier;
        this.slots = slots;
    }

    public static CombatWeaponItem create(CompatMaterial material, String weapon) {
        return switch (material) {
            case INFERIUM -> new TinkerableCombatWeaponItem(material, weapon, 1, 1);
            case PRUDENTIUM -> new TinkerableCombatWeaponItem(material, weapon, 2, 1);
            case TERTIUM -> new TinkerableCombatWeaponItem(material, weapon, 3, 1);
            case IMPERIUM -> new TinkerableCombatWeaponItem(material, weapon, 4, 1);
            case SUPREMIUM -> new TinkerableCombatWeaponItem(material, weapon, 5, 1);
            case AWAKENED_SUPREMIUM -> new TinkerableCombatWeaponItem(material, weapon, 5, 2);
            default -> throw new IllegalArgumentException(material.material);
        };
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        boolean result = super.hurtEnemy(stack, target, attacker);
        if (result && !attacker.level().isClientSide) {
            for (Augment augment : AugmentUtils.getAugments(stack)) augment.onHitEntity(stack, target, attacker);
        }
        return result;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(ModTooltips.getTooltipForTier(tinkerableTier));
        ModTooltips.addAugmentListToTooltip(tooltip, stack, slots);
        super.appendHoverText(stack, context, tooltip, flag);
    }

    @Override
    public int getAugmentSlots() {
        return slots;
    }

    @Override
    public EnumSet<AugmentType> getAugmentTypes() {
        return TYPES;
    }

    @Override
    public int getTinkerableTier() {
        return tinkerableTier;
    }
}
