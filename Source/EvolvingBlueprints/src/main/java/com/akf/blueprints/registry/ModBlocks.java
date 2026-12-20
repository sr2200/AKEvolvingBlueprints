package com.akf.blueprints.registry;

import com.akf.blueprints.AkBlueprints;
import com.akf.blueprints.block.BuildMarkerBlock;
import com.akf.blueprints.block.DraftingDeskBlock;
import com.akf.blueprints.block.RoadMarkerBlock;
import java.util.function.Function;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/** ブロック（design.md 3.2）。 */
public final class ModBlocks {
	/** 設計図の机。 */
	public static final DraftingDeskBlock DRAFTING_DESK = register("drafting_desk", DraftingDeskBlock::new,
			BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).instrument(NoteBlockInstrument.BASS).strength(2.5F).sound(BlockSoundSets.WOOD).ignitedByLava());

	/** 建築の印。アイテムにはならず、壊しても何も落とさない。 */
	public static final BuildMarkerBlock BUILD_MARKER = register("build_marker", BuildMarkerBlock::new,
			BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE).strength(0.3F).sound(BlockSoundSets.WOOD).noOcclusion().noCollision()
					.noLootTable().pushReaction(PushReaction.POPPED));

	/** 道の印（R122）。壊すと自分を落とす。 */
	public static final RoadMarkerBlock ROAD_MARKER = register("road_marker", RoadMarkerBlock::new,
			BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_YELLOW).strength(0.3F).sound(BlockSoundSets.WOOD).noOcclusion().noCollision()
					.pushReaction(PushReaction.POPPED));

	private ModBlocks() {
	}

	private static <T extends Block> T register(String name, Function<BlockBehaviour.Properties, T> factory, BlockBehaviour.Properties properties) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, AkBlueprints.id(name));
		return Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(properties.setId(key)));
	}

	public static void init() {
	}
}
