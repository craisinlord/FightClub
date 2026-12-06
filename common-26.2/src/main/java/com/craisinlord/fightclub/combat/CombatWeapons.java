package com.craisinlord.fightclub.combat;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class CombatWeapons {
    private CombatWeapons() {}

    public static boolean isCombatWeapon(Item item) {
        return weapon(item) != null;
    }

    public static String weapon(Item item) {
        if (item instanceof CombatWeaponItem weapon) return weapon.combatWeapon();
        ExternalWeapons.Entry external = ExternalWeapons.get(item);
        return external == null || external.weapon().equals("shield") ? null : external.weapon();
    }

    public static String material(Item item) {
        if (item instanceof CombatWeaponItem weapon) return weapon.combatMaterial();
        ExternalWeapons.Entry external = ExternalWeapons.get(item);
        return external == null ? null : external.material();
    }

    public static ExternalWeapons.Entry external(Item item) {
        if (item instanceof CombatWeaponItem) return null;
        ExternalWeapons.Entry external = ExternalWeapons.get(item);
        return external == null || external.weapon().equals("shield") ? null : external;
    }

    public static boolean usesSpecStats(Item item) {
        if (item instanceof CombatWeaponItem) return true;
        ExternalWeapons.Entry external = ExternalWeapons.get(item);
        return external != null && external.specStats();
    }

    private static final net.minecraft.tags.TagKey<Item> SHIELD_TAG = net.minecraft.tags.TagKey.create(
            net.minecraft.core.registries.Registries.ITEM, net.minecraft.resources.Identifier.fromNamespaceAndPath("c", "tools/shield"));

    public static boolean isShield(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (stack.is(Items.SHIELD)) return true;
        ExternalWeapons.Entry external = ExternalWeapons.get(stack.getItem());
        if (external != null) return external.weapon().equals("shield");
        return stack.getItem() instanceof net.minecraft.world.item.ShieldItem || stack.is(SHIELD_TAG);
    }

    public static WeaponSpec shieldSpec(ItemStack stack) {
        ExternalWeapons.Entry external = stack.isEmpty() ? null : ExternalWeapons.get(stack.getItem());
        if (external != null && external.weapon().equals("shield")) {
            WeaponSpec spec = WeaponSpecs.getOrLoadBuiltin(external.material(), "shield");
            if (spec != null) return spec;
        }
        return WeaponSpecs.getOrLoadBuiltin("base", "shield");
    }

    private static Boolean knifeNames;

    public static boolean knifeNames() {
        if (knifeNames == null) knifeNames = CombatPlatform.isModLoaded("farmersdelight");
        return knifeNames;
    }

    public static boolean is(Item item, String weapon) {
        return weapon.equals(weapon(item));
    }

    public static WeaponSpec spec(Item item) {
        String weapon = weapon(item);
        return weapon == null ? null : WeaponSpecs.getOrLoadBuiltin(material(item), weapon);
    }

    public static boolean isTrident(Item item) {
        return item instanceof net.minecraft.world.item.TridentItem;
    }

    public static boolean isMace(Item item) {
        return item instanceof net.minecraft.world.item.MaceItem;
    }

    public static boolean ownStats(Item item) {
        return item == Items.TRIDENT || item == Items.MACE || usesSpecStats(item);
    }

    public static float stackAttackDamage(ItemStack stack) {
        double[] damage = {1.0};
        stack.forEachModifier(net.minecraft.world.entity.EquipmentSlot.MAINHAND, (attribute, modifier) -> {
            if (attribute.is(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE)
                    && modifier.operation() == net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE) {
                damage[0] += modifier.amount();
            }
        });
        return (float) damage[0];
    }

    public static float hitDamage(ItemStack stack, WeaponSpec spec) {
        return stack.isEmpty() || ownStats(stack.getItem()) ? spec.attackDamage() : stackAttackDamage(stack);
    }

    public static float damageScale(ItemStack stack, WeaponSpec spec) {
        if (stack.isEmpty() || spec == null || spec.attackDamage() <= 0.0f || ownStats(stack.getItem())) return 1.0f;
        return net.minecraft.util.Mth.clamp(stackAttackDamage(stack) / spec.attackDamage(), 0.25f, 4.0f);
    }

    public static float chargeDamage(ItemStack stack, WeaponSpec spec) {
        return spec.chargeDamage() * damageScale(stack, spec);
    }

    public static float throwDamage(ItemStack stack, WeaponSpec spec) {
        return spec.throwDamage() * damageScale(stack, spec);
    }
}
