package com.craisinlord.fightclub.combat;

import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;

public enum CopperTier implements Tier {
    INSTANCE;

    @Override public int getUses() { return 190; }
    @Override public float getSpeed() { return 5.0f; }
    @Override public float getAttackDamageBonus() { return 1.0f; }
    @Override public TagKey<Block> getIncorrectBlocksForDrops() { return BlockTags.INCORRECT_FOR_STONE_TOOL; }
    @Override public int getEnchantmentValue() { return 13; }
    @Override public Ingredient getRepairIngredient() { return Ingredient.of(Items.COPPER_INGOT); }
}
