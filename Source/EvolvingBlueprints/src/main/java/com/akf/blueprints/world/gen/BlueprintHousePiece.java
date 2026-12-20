package com.akf.blueprints.world.gen;

import com.akf.blueprints.data.Definitions;
import com.akf.blueprints.item.BlueprintComponent;
import com.akf.blueprints.world.BlueprintPlacer;
import com.akf.blueprints.world.BuiltBlueprint;
import com.akf.blueprints.world.PaletteResolver;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/**
 * 世界に生える家の部品（R121）：設計図を組み立てて、チャンクごとにその中のマスだけを置く。設計図そのものを保存するので、
 * あとで定義が変わっても同じ設計図で組み立てる（種類が消えていれば何も置かない）。
 * <p>部品の範囲は、地面の段（いちばん下）の1つ上から上にする。地ならしは範囲の下まで地面を埋めるので、地面の段は地面のまま、そこに土台が入る。
 */
public class BlueprintHousePiece extends StructurePiece {
	private final BlueprintComponent blueprint;
	private final BlockPos origin;
	private final Direction front;

	public BlueprintHousePiece(BlueprintComponent blueprint, BlockPos origin, Direction front, int width, int height, int depth) {
		super(ModStructures.BLUEPRINT_HOUSE_PIECE, 0, box(origin, width, height, depth));
		this.blueprint = blueprint;
		this.origin = origin;
		this.front = front;
	}

	public BlueprintHousePiece(CompoundTag tag) {
		super(ModStructures.BLUEPRINT_HOUSE_PIECE, tag);
		this.blueprint = tag.read("blueprint", BlueprintComponent.CODEC).orElseThrow();
		this.origin = tag.read("origin", BlockPos.CODEC).orElse(BlockPos.ZERO);
		Direction d = Direction.byName(tag.getStringOr("front", "south"));
		this.front = d == null || d.getAxis().isVertical() ? Direction.SOUTH : d;
	}

	private static BoundingBox box(BlockPos origin, int width, int height, int depth) {
		return new BoundingBox(origin.getX(), origin.getY() + 1, origin.getZ(), origin.getX() + width - 1, origin.getY() + Math.max(1, height - 1),
				origin.getZ() + depth - 1);
	}

	@Override
	protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
		tag.store("blueprint", BlueprintComponent.CODEC, blueprint);
		tag.store("origin", BlockPos.CODEC, origin);
		tag.putString("front", front.getSerializedName());
	}

	public BlueprintComponent blueprint() {
		return blueprint;
	}

	public BlockPos origin() {
		return origin;
	}

	public Direction front() {
		return front;
	}

	@Override
	public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox chunkBox, ChunkPos chunkPos,
			BlockPos pivot) {
		place(level, chunkBox);
	}

	/** {@code area} の中のマスを置く。置いた数を返す。 */
	public int place(WorldGenLevel level, BoundingBox area) {
		Optional<BuiltBlueprint> built = BuiltBlueprint.cached(blueprint, Definitions.current());
		if (built.isEmpty()) return 0;
		RoleGrid grid = built.get().rotated(BlueprintPlacer.rotationFor(front)).grid();
		PaletteResolver resolver = built.get().resolver();
		List<BlockPos> connecting = new ArrayList<>();
		int[] count = {0};
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		grid.forEach((x, y, z, cell) -> {
			pos.setWithOffset(origin, x, y, z);
			if (!area.isInside(pos)) return;
			BlockState state = resolver.state(cell);
			if (state == null) return;
			level.setBlock(pos, state, Block.UPDATE_CLIENTS);
			PaletteResolver.BannerLayer banner = resolver.banner(cell);
			if (banner != null) BlueprintPlacer.applyBanner(level, pos.immutable(), banner);
			if (!state.isAir()) count[0]++;
			if (state.getBlock() instanceof CrossCollisionBlock || state.getBlock() instanceof WallBlock) connecting.add(pos.immutable());
		});
		for (BlockPos p : connecting) {
			BlockState state = level.getBlockState(p);
			BlockState updated = Block.updateFromNeighbourShapes(state, level, p);
			if (updated != state) level.setBlock(p, updated, Block.UPDATE_CLIENTS);
		}
		return count[0];
	}
}
