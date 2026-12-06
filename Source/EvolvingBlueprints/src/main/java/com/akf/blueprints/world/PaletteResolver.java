package com.akf.blueprints.world;

import com.akf.blueprints.core.layout.BuildingPlan;
import com.akf.blueprints.core.layout.BuildingRole;
import com.akf.blueprints.core.shared.grid.Cell;
import com.akf.blueprints.core.shared.grid.Corner;
import com.akf.blueprints.core.shared.grid.Dir;
import com.akf.blueprints.data.DecorationDef;
import com.akf.blueprints.data.DecorationDef.Slot;
import com.akf.blueprints.data.MaterialDef;
import com.akf.blueprints.data.MaterialDef.Shape;
import com.akf.blueprints.data.PaletteDef;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.StairsShape;

/**
 * 役割のマスを、ブロックの状態に置き換える（design.md 2.5 の「役割 → ブロック」）。
 * 向きはマスの向きをそのまま使い、まわりは見ない（同じマスならいつも同じ状態、R12）。
 */
public final class PaletteResolver {
	/** 水のマスに要るアイテム。 */
	public static final String WATER_BUCKET = "minecraft:water_bucket";
	private final Map<String, MaterialDef> materials = new HashMap<>();
	private final MaterialDef wall;
	private final Map<Slot, Block> decorations = new EnumMap<>(Slot.class);
	private final DecorationDef decoration;
	/** 飾りの選び方の和（しま・品物は、これにマスの番号を足して選ぶ）。 */
	private final int decorationPick;

	/**
	 * @param palette 材料の組
	 * @param genes   直した後の材料の遺伝子（{@code Layout.materials()}。名前 → 番号）
	 */
	public PaletteResolver(PaletteDef palette, Map<String, Integer> genes) {
		int sum = 0;
		for (String role : BuildingPlan.MATERIAL_GENES) {
			int index = genes.getOrDefault(role, 0);
			materials.put(role, palette.material(role, index));
			// 飾りの選び方は、2026-12-05 より前の6つの材料だけで決める（土台などを変えても飾りは変わらない）
			if (!BuildingPlan.MATERIAL_FALLBACK.containsKey(role)) sum += index;
		}
		this.wall = materials.get("wall");
		this.decoration = palette.decoration();
		this.decorationPick = sum;
		for (Slot slot : Slot.values()) decorations.put(slot, decoration.pick(slot, sum));
	}

	/** マスのブロックの状態。もとのブロックを残す所（{@code KEEP}）は null。 */
	public BlockState state(Cell cell) {
		BuildingRole role = (BuildingRole) cell.role();
		Direction facing = direction(cell.facing());
		return switch (role) {
			case AIR -> Blocks.AIR.defaultBlockState();
			case KEEP -> null;
			case FOUNDATION -> block("base_mat", Shape.BLOCK);
			case ACCENT -> block("accent", Shape.BLOCK);
			case FLOOR -> block("floor", Shape.BLOCK);
			case WALL -> block("wall", Shape.BLOCK);
			case WALL_MIX -> block("wall_mix_mat", Shape.BLOCK);
			case FRAME -> block("frame", Shape.PILLAR); // 原木の向きは既定の縦
			case ROOF -> stairs("roof_mat", facing, cell.corner());
			case ROOF_EDGE -> block("roof_mat", Shape.SLAB);
			case ROOF_TOP -> block("roof_mat", Shape.BLOCK);
			case ROOF_TRIM -> stairs("trim_mat", facing, cell.corner());
			case ROOF_TRIM_EDGE -> block("trim_mat", Shape.SLAB);
			case ROOF_TRIM_TOP -> block("trim_mat", Shape.BLOCK);
			case BRACKET, DECOR_SILL -> stairs("trim_mat", facing, Corner.STRAIGHT).trySetValue(BlockStateProperties.HALF, Half.TOP);
			case DECOR_POST_BASE -> stairs("base_mat", facing, Corner.STRAIGHT);
			case ARCH -> stairs("wall", facing, Corner.STRAIGHT).trySetValue(BlockStateProperties.HALF, Half.TOP);
			case WINDOW -> block("glass", Shape.PANE);
			case DOOR_LOWER -> door(facing, DoubleBlockHalf.LOWER);
			case DOOR_UPPER -> door(facing, DoubleBlockHalf.UPPER);
			case STAIR -> stairs("floor", facing, Corner.STRAIGHT);
			case LADDER -> facing(decorations.get(Slot.LADDER), facing);
			case DECOR_SHUTTER -> facing(withFallback(Shape.TRAPDOOR, Blocks.OAK_TRAPDOOR), facing).trySetValue(BlockStateProperties.OPEN, true);
			case DECOR_PLANTER -> decoration(Slot.PLANTER, facing);
			case DECOR_WINDOW_BOX -> decoration(Slot.WINDOW_BOX, facing);
			case DECOR_LIGHT -> decoration(Slot.LIGHT, facing);
			case DECOR_BANNER -> decoration(Slot.BANNER, facing);
			case DECOR_CHIMNEY -> decoration(Slot.CHIMNEY, facing);
			// 古びたマス（R37）：向きの番号で、材料の一式の weathered から選ぶ。無ければ元の材料
			case WALL_AGED -> aged("wall", cell.facing());
			case WALL_MIX_AGED -> aged("wall_mix_mat", cell.facing());
			case FOUNDATION_AGED -> aged("base_mat", cell.facing());
			case ACCENT_AGED -> aged("accent", cell.facing());
			// 段階11（design.md 2.16）
			case FENCE -> fenceLike(Shape.FENCE, Blocks.OAK_FENCE).defaultBlockState();
			case FENCE_GATE -> facing(fenceLike(Shape.FENCE_GATE, Blocks.OAK_FENCE_GATE), facing);
			case WATER -> Blocks.WATER.defaultBlockState();
			case WHEEL -> block("trim_mat", Shape.BLOCK);
			case CHAIN -> decorations.get(Slot.CHAIN).defaultBlockState();
			case DECOR_LAMP -> decorations.get(Slot.LAMP).defaultBlockState().trySetValue(BlockStateProperties.HANGING, false);
			case DECOR_LAMP_HANGING -> decorations.get(Slot.LAMP).defaultBlockState().trySetValue(BlockStateProperties.HANGING, true);
			case DECOR_BEACON -> decorations.get(Slot.BEACON).defaultBlockState();
			case HAY -> decorations.get(Slot.HAY).defaultBlockState();
			case SAIL -> decorations.get(Slot.SAIL).defaultBlockState();
			// しま・品物：マスの向きの番号で候補を選ぶ
			case AWNING -> decoration.pick(Slot.AWNING, decorationPick + cell.facing().ordinal()).defaultBlockState();
			case DECOR_GOODS -> facing(decoration.pick(Slot.GOODS, decorationPick + cell.facing().ordinal()), Direction.SOUTH)
					.trySetValue(BlockStateProperties.FACING, Direction.UP);
		};
	}

	/** マスに置くブロックの ID（完成の判定用）。残す所は null。 */
	public String blockId(Cell cell) {
		BlockState s = state(cell);
		return s == null ? null : BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString();
	}

	/** マスに要るアイテムの ID（要る材料の数え方用）。扉の上の半分・空気・残す所は null。水は水バケツ（design.md 2.16）。 */
	public String itemId(Cell cell) {
		if (cell.role() == BuildingRole.DOOR_UPPER) return null;
		if (cell.role() == BuildingRole.WATER) return WATER_BUCKET;
		BlockState s = state(cell);
		if (s == null || s.isAir()) return null;
		Item item = s.getBlock().asItem();
		return item == Items.AIR ? null : BuiltInRegistries.ITEM.getKey(item).toString();
	}

	public static Direction direction(Dir dir) {
		return switch (dir) {
			case NORTH -> Direction.NORTH;
			case EAST -> Direction.EAST;
			case SOUTH -> Direction.SOUTH;
			case WEST -> Direction.WEST;
		};
	}

	/** 角の形 → 階段の形。左右の意味はバニラと同じ（その向きから見た左右、design.md 2.5）。 */
	public static StairsShape shape(Corner corner) {
		return switch (corner) {
			case STRAIGHT -> StairsShape.STRAIGHT;
			case INNER_LEFT -> StairsShape.INNER_LEFT;
			case INNER_RIGHT -> StairsShape.INNER_RIGHT;
			case OUTER_LEFT -> StairsShape.OUTER_LEFT;
			case OUTER_RIGHT -> StairsShape.OUTER_RIGHT;
		};
	}

	private BlockState aged(String role, Dir variant) {
		return materials.get(role).aged(variant.ordinal()).getOrBlock(Shape.BLOCK).defaultBlockState();
	}

	private BlockState block(String role, Shape shape) {
		return materials.get(role).getOrBlock(shape).defaultBlockState();
	}

	private BlockState stairs(String role, Direction facing, Corner corner) {
		MaterialDef m = materials.get(role);
		if (m.get(Shape.STAIRS).isEmpty()) return m.getOrBlock(Shape.BLOCK).defaultBlockState();
		return m.getOrBlock(Shape.STAIRS).defaultBlockState()
				.trySetValue(BlockStateProperties.HORIZONTAL_FACING, facing)
				.trySetValue(BlockStateProperties.STAIRS_SHAPE, shape(corner));
	}

	/** 扉は外から置いた時と同じく、中を向く。蝶番は左。 */
	private BlockState door(Direction outside, DoubleBlockHalf half) {
		return withFallback(Shape.DOOR, Blocks.OAK_DOOR).defaultBlockState()
				.trySetValue(BlockStateProperties.HORIZONTAL_FACING, outside.getOpposite())
				.trySetValue(BlockStateProperties.DOUBLE_BLOCK_HALF, half)
				.trySetValue(BlockStateProperties.DOOR_HINGE, DoorHingeSide.LEFT);
	}

	/** 扉・トラップドア：柱と梁の材料 → 壁の材料 → 決まったブロック。 */
	private Block withFallback(Shape shape, Block fallback) {
		return materials.get("frame").get(shape).or(() -> wall.get(shape)).orElse(fallback);
	}

	/** フェンス・塀・フェンスゲート：柱と梁の材料 → 壁の材料 → 決まったブロック。 */
	private Block fenceLike(Shape shape, Block fallback) {
		return materials.get("frame").get(shape).or(() -> wall.get(shape)).orElse(fallback);
	}

	private BlockState decoration(Slot slot, Direction facing) {
		return facing(decorations.get(slot), facing).trySetValue(BlockStateProperties.PERSISTENT, true);
	}

	private static BlockState facing(Block block, Direction facing) {
		return block.defaultBlockState().trySetValue(BlockStateProperties.HORIZONTAL_FACING, facing);
	}
}
