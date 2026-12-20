package com.akf.blueprints.registry;

import com.akf.blueprints.AkBlueprints;
import com.akf.blueprints.item.BlueprintItem;
import java.util.function.Function;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;

/** アイテム（design.md 3.1）。 */
public final class ModItems {
	/** 設計図。付加情報 {@link ModDataComponents#BLUEPRINT} を持つ。 */
	public static final BlueprintItem BLUEPRINT = register("blueprint", BlueprintItem::new, 1);
	/** 設計図の机。 */
	public static final BlockItem DRAFTING_DESK = register("drafting_desk", p -> new BlockItem(ModBlocks.DRAFTING_DESK, p.useBlockDescriptionPrefix()), 64);

	/** 道の印（R122）。 */
	public static final BlockItem ROAD_MARKER = register("road_marker", p -> new BlockItem(ModBlocks.ROAD_MARKER, p.useBlockDescriptionPrefix()), 64);

	private ModItems() {
	}

	private static <T extends Item> T register(String name, Function<Item.Properties, T> factory, int maxStack) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, AkBlueprints.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(new Item.Properties().setId(key).stacksTo(maxStack)));
	}

	public static void init() {
		// 机は「機能的なブロック」のタブに並べる
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS).register(output -> {
			output.accept(DRAFTING_DESK);
			output.accept(ROAD_MARKER);
		});
	}
}
