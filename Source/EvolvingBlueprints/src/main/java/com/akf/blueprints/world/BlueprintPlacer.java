package com.akf.blueprints.world;

import com.akf.blueprints.core.build.BlockLookup;
import com.akf.blueprints.core.build.Progress;
import com.akf.blueprints.core.layout.Layout;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import com.akf.blueprints.core.shared.grid.Rotation;
import com.akf.blueprints.core.shared.grid.Cell;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.entity.BannerBlockEntity;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 設計図を世界に置く・合っているかを数える（design.md 2.5・2.8・3.4）。
 * 位置 {@code origin} は、敷地の北西の角（x・z がいちばん小さい所）の、いちばん下の段（地面の高さ）。
 */
public final class BlueprintPlacer {
	/** まわりに知らせずに置く（扉の半分だけが消えたり、はしご・松明が落ちたりしないように）。 */
	public static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

	private BlueprintPlacer() {
	}

	/** 正面（扉）の向く方角 → 回し方（組み立ては正面が南）。 */
	public static Rotation rotationFor(Direction front) {
		return switch (front) {
			case WEST -> Rotation.CLOCKWISE_90;
			case NORTH -> Rotation.CLOCKWISE_180;
			case EAST -> Rotation.COUNTERCLOCKWISE_90;
			default -> Rotation.NONE;
		};
	}

	/** 置いた結果：置いた数と、回した後の大きさ。 */
	public record Placed(int blocks, int width, int height, int depth) {
	}

	/** 一度に建てる。{@code AIR} の所は空気にし、{@code KEEP} の所は触らない。 */
	public static Placed place(Level level, BlockPos origin, BuiltBlueprint built, Rotation rotation) {
		Layout layout = built.rotated(rotation);
		RoleGrid grid = layout.grid();
		PaletteResolver resolver = built.resolver();
		List<BlockPos> connecting = new ArrayList<>();
		int[] count = {0};
		grid.forEach((x, y, z, cell) -> {
			BlockState state = resolver.state(cell);
			if (state == null) return;
			BlockPos pos = origin.offset(x, y, z);
			level.setBlock(pos, state, FLAGS);
			PaletteResolver.BannerLayer banner = resolver.banner(cell);
			if (banner != null) applyBanner(level, pos, banner);
			if (!state.isAir()) count[0]++;
			if (state.getBlock() instanceof CrossCollisionBlock || state.getBlock() instanceof WallBlock) connecting.add(pos);
		});
		// ガラス板・フェンス・塀のつながりは、全部置いた後にまわりを見て決める
		for (BlockPos pos : connecting) {
			BlockState state = level.getBlockState(pos);
			BlockState updated = Block.updateFromNeighbourShapes(state, level, pos);
			if (updated != state) level.setBlock(pos, updated, FLAGS);
		}
		return new Placed(count[0], grid.width(), grid.height(), grid.depth());
	}

	/**
	 * 1つのマスを置く（自動で建てる、R85）。まわりに知らせずに置き、旗の模様も書く。置くブロックが無いマスは何もしない。
	 *
	 * @return 置いたか
	 */
	public static boolean placeOne(Level level, BlockPos pos, PaletteResolver resolver, Cell cell) {
		BlockState state = resolver.state(cell);
		if (state == null) return false;
		level.setBlock(pos, state, FLAGS);
		PaletteResolver.BannerLayer banner = resolver.banner(cell);
		if (banner != null) applyBanner(level, pos, banner);
		return true;
	}

	/** 置いたマスと、その横のマスのガラス板・フェンス・塀のつながりを、まわりを見て直す（自動で建てる、R85）。 */
	public static void reconnect(Level level, Collection<BlockPos> placed) {
		Set<BlockPos> around = new HashSet<>();
		for (BlockPos pos : placed) {
			around.add(pos);
			for (Direction d : Direction.Plane.HORIZONTAL) around.add(pos.relative(d));
		}
		for (BlockPos pos : around) {
			BlockState state = level.getBlockState(pos);
			if (!(state.getBlock() instanceof CrossCollisionBlock) && !(state.getBlock() instanceof WallBlock)) continue;
			BlockState updated = Block.updateFromNeighbourShapes(state, level, pos);
			if (updated != state) level.setBlock(pos, updated, FLAGS);
		}
	}

	/**
	 * 旗のブロックエンティティに模様を書く（R54）。模様が登録に無ければ何もしない（模様の無い旗のまま）。
	 */
	public static void applyBanner(Level level, BlockPos pos, PaletteResolver.BannerLayer layer) {
		if (!(level.getBlockEntity(pos) instanceof BannerBlockEntity be)) return;
		Identifier id = Identifier.tryParse(layer.pattern());
		if (id == null) return;
		level.registryAccess().lookupOrThrow(Registries.BANNER_PATTERN).get(ResourceKey.create(Registries.BANNER_PATTERN, id)).ifPresent(pattern -> {
			BannerPatternLayers layers = new BannerPatternLayers.Builder().add(pattern, layer.color()).build();
			be.applyComponents(DataComponentMap.builder().set(DataComponents.BANNER_PATTERNS, layers).build(), DataComponentPatch.EMPTY);
			be.setChanged();
			level.sendBlockUpdated(pos, be.getBlockState(), be.getBlockState(), Block.UPDATE_CLIENTS);
		});
	}

	/** 世界のブロックが設計図と合っているかを数える（design.md 2.8 の数え方）。 */
	public static Progress.Result progress(Level level, BlockPos origin, BuiltBlueprint built, Rotation rotation) {
		RoleGrid grid = built.rotated(rotation).grid();
		return Progress.count(grid, built.resolver()::blockId, lookup(level, origin));
	}

	/** 流れている水の ID（ブロックの ID は水源と同じ {@code minecraft:water} なので、数える時だけ分ける。design.md 2.16）。 */
	public static final String FLOWING_WATER = "minecraft:flowing_water";

	/** 世界のブロックの ID を、敷地の中の位置で引く（{@code origin} は敷地の北西の角）。流れている水は {@link #FLOWING_WATER}。 */
	public static BlockLookup lookup(BlockGetter level, BlockPos origin) {
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		return (x, y, z) -> {
			BlockState state = level.getBlockState(pos.setWithOffset(origin, x, y, z));
			if (state.getBlock() == Blocks.WATER && !state.getFluidState().isSource()) return FLOWING_WATER;
			return BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
		};
	}
}
