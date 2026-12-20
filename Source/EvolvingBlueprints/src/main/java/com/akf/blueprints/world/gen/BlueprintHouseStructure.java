package com.akf.blueprints.world.gen;

import com.akf.blueprints.config.ModConfig;
import com.akf.blueprints.data.Definitions;
import com.akf.blueprints.item.BlueprintComponent;
import com.akf.blueprints.world.BuiltBlueprint;
import com.akf.blueprints.world.WorldHouses;
import com.mojang.serialization.MapCodec;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/**
 * 世界に生える家（R121、design.md 2.33）：村の外に、まれに1軒、設計図の家が建つ。どの家にするかは {@link WorldHouses} が選ぶ。
 * 地面の高さ合わせは構造物の地ならし（データの {@code terrain_adaptation}）に任せる。水の上と、でこぼこの大きい所には建てない。
 */
public class BlueprintHouseStructure extends Structure {
	public static final MapCodec<BlueprintHouseStructure> CODEC = simpleCodec(BlueprintHouseStructure::new);
	/** 敷地の四隅と真ん中の高さの差がこれより大きければ建てない。 */
	static final int MAX_SLOPE = 6;

	public BlueprintHouseStructure(StructureSettings settings) {
		super(settings);
	}

	@Override
	protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
		if (!ModConfig.get().worldHouses) return Optional.empty();
		Definitions defs = Definitions.current();
		Optional<BlueprintComponent> pick = WorldHouses.pick(context.random(), defs);
		if (pick.isEmpty()) return Optional.empty();
		Optional<BuiltBlueprint> built = BuiltBlueprint.cached(pick.get(), defs);
		if (built.isEmpty()) return Optional.empty();
		Direction front = Direction.Plane.HORIZONTAL.getRandomDirection(context.random());
		var grid = built.get().rotated(com.akf.blueprints.world.BlueprintPlacer.rotationFor(front)).grid();
		int w = grid.width(), d = grid.depth();
		int x0 = context.chunkPos().getMiddleBlockX() - w / 2, z0 = context.chunkPos().getMiddleBlockZ() - d / 2;
		int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
		int[][] points = {{0, 0}, {w - 1, 0}, {0, d - 1}, {w - 1, d - 1}, {w / 2, d / 2}};
		for (int[] p : points) {
			int x = x0 + p[0], z = z0 + p[1];
			int top = context.chunkGenerator().getFirstOccupiedHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, context.heightAccessor(), context.randomState());
			int floor = context.chunkGenerator().getFirstOccupiedHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, context.heightAccessor(), context.randomState());
			if (top != floor) return Optional.empty(); // 水の上
			lo = Math.min(lo, top);
			hi = Math.max(hi, top);
		}
		if (hi - lo > MAX_SLOPE) return Optional.empty();
		int y = context.chunkGenerator().getFirstOccupiedHeight(x0 + w / 2, z0 + d / 2, Heightmap.Types.WORLD_SURFACE_WG, context.heightAccessor(),
				context.randomState());
		BlockPos origin = new BlockPos(x0, y, z0);
		BlueprintComponent bp = pick.get();
		return Optional.of(new GenerationStub(origin, builder -> builder.addPiece(new BlueprintHousePiece(bp, origin, front, w, grid.height(), d))));
	}

	@Override
	public StructureType<?> type() {
		return ModStructures.BLUEPRINT_HOUSE;
	}
}
