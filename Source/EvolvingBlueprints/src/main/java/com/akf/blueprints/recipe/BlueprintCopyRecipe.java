package com.akf.blueprints.recipe;

import com.akf.blueprints.item.BlueprintItem;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/**
 * 設計図の写し（design.md 2.7・3.3、R17）：作業台に、形のある設計図 1 と紙 1 を置くと、同じ設計図ができる。
 * 元の設計図は作業台に残る（本の写しと同じ）ので、合わせて2枚になる。
 */
public class BlueprintCopyRecipe extends CustomRecipe {
	public static final BlueprintCopyRecipe INSTANCE = new BlueprintCopyRecipe();
	public static final MapCodec<BlueprintCopyRecipe> MAP_CODEC = MapCodec.unit(INSTANCE);
	public static final StreamCodec<RegistryFriendlyByteBuf, BlueprintCopyRecipe> STREAM_CODEC = StreamCodec.unit(INSTANCE);
	public static final RecipeSerializer<BlueprintCopyRecipe> SERIALIZER = new RecipeSerializer<>(MAP_CODEC, STREAM_CODEC);

	@Override
	public boolean matches(CraftingInput input, Level level) {
		return original(input) >= 0;
	}

	@Override
	public ItemStack assemble(CraftingInput input) {
		int i = original(input);
		return i < 0 ? ItemStack.EMPTY : input.getItem(i).copyWithCount(1);
	}

	/** 元の設計図を作業台に残す。 */
	@Override
	public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
		NonNullList<ItemStack> out = NonNullList.withSize(input.size(), ItemStack.EMPTY);
		int i = original(input);
		if (i >= 0) out.set(i, input.getItem(i).copyWithCount(1));
		return out;
	}

	/** 形のある設計図がちょうど1つ、紙がちょうど1つで、ほかに何も無い時、設計図の場所。そうでなければ -1。 */
	private static int original(CraftingInput input) {
		int blueprint = -1;
		int paper = 0;
		for (int i = 0; i < input.size(); i++) {
			ItemStack s = input.getItem(i);
			if (s.isEmpty()) continue;
			if (s.is(Items.PAPER)) {
				paper++;
			} else if (BlueprintItem.blueprint(s) != null && blueprint < 0) {
				blueprint = i;
			} else {
				return -1;
			}
		}
		return paper == 1 ? blueprint : -1;
	}

	@Override
	public RecipeSerializer<BlueprintCopyRecipe> getSerializer() {
		return SERIALIZER;
	}
}
