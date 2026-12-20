package com.akf.blueprints.registry;

import com.akf.blueprints.AkBlueprints;
import com.akf.blueprints.block.BuildMarkerBlockEntity;
import com.akf.blueprints.block.DraftingDeskBlockEntity;
import com.akf.blueprints.block.RoadMarkerBlockEntity;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntityType;

/** ブロックエンティティ（design.md 6.2）。 */
public final class ModBlockEntities {
	public static final BlockEntityType<DraftingDeskBlockEntity> DRAFTING_DESK = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
			AkBlueprints.id("drafting_desk"), FabricBlockEntityTypeBuilder.create(DraftingDeskBlockEntity::new, ModBlocks.DRAFTING_DESK).build());

	public static final BlockEntityType<BuildMarkerBlockEntity> BUILD_MARKER = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
			AkBlueprints.id("build_marker"), FabricBlockEntityTypeBuilder.create(BuildMarkerBlockEntity::new, ModBlocks.BUILD_MARKER).build());

	public static final BlockEntityType<RoadMarkerBlockEntity> ROAD_MARKER = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
			AkBlueprints.id("road_marker"), FabricBlockEntityTypeBuilder.create(RoadMarkerBlockEntity::new, ModBlocks.ROAD_MARKER).build());

	private ModBlockEntities() {
	}

	public static void init() {
	}
}
