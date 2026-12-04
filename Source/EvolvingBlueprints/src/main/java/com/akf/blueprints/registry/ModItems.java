package com.akf.blueprints.registry;

import com.akf.blueprints.AkBlueprints;
import com.akf.blueprints.item.BlueprintItem;
import java.util.function.Function;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;

/** アイテム（design.md 3.1）。 */
public final class ModItems {
	/** 設計図。付加情報 {@link ModDataComponents#BLUEPRINT} を持つ。 */
	public static final BlueprintItem BLUEPRINT = register("blueprint", BlueprintItem::new, 1);

	private ModItems() {
	}

	private static <T extends Item> T register(String name, Function<Item.Properties, T> factory, int maxStack) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, AkBlueprints.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(new Item.Properties().setId(key).stacksTo(maxStack)));
	}

	public static void init() {
	}
}
