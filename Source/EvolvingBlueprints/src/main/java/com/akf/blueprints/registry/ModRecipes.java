package com.akf.blueprints.registry;

import com.akf.blueprints.AkBlueprints;
import com.akf.blueprints.recipe.BlueprintCopyRecipe;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;

/** 特別なレシピの型（design.md 3.3）。 */
public final class ModRecipes {
	public static final net.minecraft.world.item.crafting.RecipeSerializer<BlueprintCopyRecipe> BLUEPRINT_COPY = Registry.register(
			BuiltInRegistries.RECIPE_SERIALIZER, AkBlueprints.id("blueprint_copy"), BlueprintCopyRecipe.SERIALIZER);

	private ModRecipes() {
	}

	public static void init() {
	}
}
