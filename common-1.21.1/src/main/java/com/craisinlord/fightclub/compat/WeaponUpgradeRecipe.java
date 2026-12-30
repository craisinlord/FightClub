package com.craisinlord.fightclub.compat;

import com.craisinlord.fightclub.FightClub;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapelessRecipe;

public final class WeaponUpgradeRecipe extends ShapelessRecipe {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(FightClub.MOD_ID, "weapon_upgrade");
    public static final RecipeSerializer<WeaponUpgradeRecipe> SERIALIZER = new Serializer();

    private WeaponUpgradeRecipe(ShapelessRecipe recipe) {
        super(recipe.getGroup(), recipe.category(), recipe.getResultItem(RegistryAccess.EMPTY), recipe.getIngredients());
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        ItemStack result = super.assemble(input, registries);
        for (ItemStack stack : input.items()) {
            if (!getIngredients().get(0).test(stack)) continue;
            ItemStack upgraded = stack.transmuteCopy(result.getItem(), result.getCount());
            upgraded.applyComponents(result.getComponentsPatch());
            return upgraded;
        }
        return result;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return SERIALIZER;
    }

    private static final class Serializer implements RecipeSerializer<WeaponUpgradeRecipe> {
        private static final MapCodec<WeaponUpgradeRecipe> CODEC =
                RecipeSerializer.SHAPELESS_RECIPE.codec().xmap(WeaponUpgradeRecipe::new, recipe -> recipe);
        private static final StreamCodec<RegistryFriendlyByteBuf, WeaponUpgradeRecipe> STREAM_CODEC =
                RecipeSerializer.SHAPELESS_RECIPE.streamCodec().map(WeaponUpgradeRecipe::new, recipe -> recipe);

        @Override
        public MapCodec<WeaponUpgradeRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, WeaponUpgradeRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
