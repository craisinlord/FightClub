package com.craisinlord.fightclub.compat;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.level.block.Block;

import java.util.List;
import java.util.function.Predicate;

public enum CompatMaterial {
    TIN("bronze", "tin", List.of("bronze"), 151, 6.0f, 1.0f, 1, 13, false),
    BRONZE("mekanism", "bronze", List.of("bronze"), 500, 6.0f, 2.0f, 2, 14, false),
    LEAD("theleadage", "lead", List.of("theleadage"), 28, 2.0f, 4.0f, 0, 5, false),
    SILVER("generic", "silver", List.of("thesilverage"), 208, 7.0f, 2.5f, 2, 16, false),
    ROSE("progression_reborn", "rose", List.of("progression_reborn"), 281, 10.0f, 2.0f, 2, 22, true),
    ROSE_GOLD("additionaladditions", "rose_gold", List.of("additionaladditions"), 900, 8.0f, 3.0f, 2, 17, false),
    VIBRANIUM("adabranium", "vibranium", List.of("adabranium"), 2701, 11.0f, 6.0f, 4, 12, true),
    ADAMANTIUM("adabranium", "adamantium", List.of("adabranium"), 3346, 14.0f, 8.0f, 4, 10, true);

    public static final List<String> WEAPONS = List.of("longsword", "dagger");

    public final String folder;
    public final String material;
    public final List<String> mods;
    private final ToolMaterial tier;
    private final boolean fireResistant;

    CompatMaterial(String folder, String material, List<String> mods, int uses, float speed, float attackDamageBonus,
                   int miningLevel, int enchantability, boolean fireResistant) {
        this.folder = folder;
        this.material = material;
        this.mods = mods;
        this.fireResistant = fireResistant;
        this.tier = new ToolMaterial(incorrectBlocks(miningLevel), uses, speed, attackDamageBonus, enchantability,
                TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("fight_club", "repairs/" + material)));
    }

    public boolean isActive(Predicate<String> modLoaded) {
        return mods.stream().anyMatch(modLoaded);
    }

    public String itemPath(String weapon) {
        return folder + "/" + material + "/" + weapon;
    }

    public ToolMaterial tier() {
        return tier;
    }

    public Item.Properties properties() {
        Item.Properties properties = new Item.Properties();
        return fireResistant ? properties.fireResistant() : properties;
    }

    private static TagKey<Block> incorrectBlocks(int miningLevel) {
        return switch (miningLevel) {
            case 4 -> BlockTags.INCORRECT_FOR_NETHERITE_TOOL;
            case 3 -> BlockTags.INCORRECT_FOR_DIAMOND_TOOL;
            case 2 -> BlockTags.INCORRECT_FOR_IRON_TOOL;
            case 1 -> BlockTags.INCORRECT_FOR_COPPER_TOOL;
            default -> BlockTags.INCORRECT_FOR_STONE_TOOL;
        };
    }
}
