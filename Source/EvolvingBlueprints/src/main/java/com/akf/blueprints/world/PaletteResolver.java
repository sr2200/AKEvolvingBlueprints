package com.akf.blueprints.world;

import com.akf.blueprints.core.layout.BuildingPlan;
import com.akf.blueprints.core.layout.BuildingRole;
import com.akf.blueprints.core.layout.MaterialGenes;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.data.ColorDef;
import java.util.List;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.AbstractBannerBlock;
import org.jspecify.annotations.Nullable;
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
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.level.block.state.properties.SlabType;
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
public class PaletteResolver {
	/** 水のマスに要るアイテム。 */
	public static final String WATER_BUCKET = "minecraft:water_bucket";
	/** 耕した土に要るアイテム（土を置いて耕す。段階12）。 */
	public static final String DIRT = "minecraft:dirt";
	/** 鉢植えに要るアイテム（段階27）。 */
	public static final String FLOWER_POT = "minecraft:flower_pot";
	private final Map<String, MaterialDef> materials = new HashMap<>();
	private final MaterialDef wall;
	private final Map<Slot, Block> decorations = new EnumMap<>(Slot.class);
	private final DecorationDef decoration;
	/** 飾りの選び方の和（しま・品物は、これにマスの番号を足して選ぶ）。 */
	private final int decorationPick;
	/** 差し色の染料（旗・日よけ。おまかせなら null。R54・R63）。 */
	private final @Nullable DyeColor accentDye;
	/** メインの色の染料（旗の模様の色に使う。おまかせなら null）。 */
	private final @Nullable DyeColor mainDye;
	/** 旗の模様（0 はなし。R54）。 */
	private final int bannerPattern;

	/** 旗の模様（R54、Q40）：遺伝子の 1〜8 の順。どれもバニラの模様。 */
	public static final List<String> BANNER_PATTERNS = List.of("minecraft:small_stripes", "minecraft:stripe_middle", "minecraft:straight_cross",
			"minecraft:cross", "minecraft:border", "minecraft:half_horizontal", "minecraft:circle", "minecraft:triangle_bottom");

	/** 旗に重ねる模様1枚（模様の ID と色）。 */
	public record BannerLayer(String pattern, DyeColor color) {
	}

	/**
	 * 色の遺伝子を使わない置き換え（前の形）。
	 *
	 * @param palette 材料の組
	 * @param genes   直した後の材料の遺伝子（{@code Layout.materials()}。名前 → 番号）
	 */
	public PaletteResolver(PaletteDef palette, Map<String, Integer> genes) {
		this(palette, genes, Genome.of(Map.of()));
	}

	/**
	 * @param palette 材料の組（色でしぼる前）
	 * @param genes   直した後の材料の遺伝子（{@code Layout.materials()}。名前 → 番号）
	 * @param genome  種類の遺伝子（メインの色・差し色・旗の模様を見る。R63・R54）
	 */
	public PaletteResolver(PaletteDef palette, Map<String, Integer> genes, Genome genome) {
		ColorDef main = palette.color(genome.get(MaterialGenes.MAIN_COLOR, 0));
		ColorDef accent = palette.color(genome.get(MaterialGenes.ACCENT_COLOR, 0));
		this.mainDye = main == null ? null : main.dye();
		this.accentDye = accent == null ? null : accent.dye();
		this.bannerPattern = Math.max(0, Math.min(BANNER_PATTERNS.size(), genome.get(MaterialGenes.BANNER_PATTERN, 0)));
		palette = palette.colored(genome);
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
		// 旗は差し色の染料の色（R54）。おまかせなら飾りの組のまま
		if (accentDye != null) decorations.put(Slot.BANNER, Blocks.WALL_BANNER.pick(accentDye));
	}

	/**
	 * 旗のマスに重ねる模様（R54）。旗でない・模様なしは null。模様の色はメインの色の染料（旗と同じ色・おまかせなら白、旗が白なら黒）。
	 */
	public @Nullable BannerLayer banner(Cell cell) {
		if (cell.role() != BuildingRole.DECOR_BANNER || bannerPattern == 0) return null;
		DyeColor base = decorations.get(Slot.BANNER) instanceof AbstractBannerBlock b ? b.getColor() : DyeColor.WHITE;
		DyeColor color = mainDye != null && mainDye != base ? mainDye : base == DyeColor.WHITE ? DyeColor.BLACK : DyeColor.WHITE;
		return new BannerLayer(BANNER_PATTERNS.get(bannerPattern - 1), color);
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
			case AWNING -> awning(decorationPick + cell.facing().ordinal()).defaultBlockState();
			case DECOR_GOODS -> facing(decoration.pick(Slot.GOODS, decorationPick + cell.facing().ordinal()), Direction.SOUTH)
					.trySetValue(BlockStateProperties.FACING, Direction.UP);
			// 段階12（design.md 2.17）
			case TRUNK -> block("frame", Shape.PILLAR);
			case LEAVES -> decorations.get(Slot.LEAVES).defaultBlockState().trySetValue(BlockStateProperties.PERSISTENT, true);
			case DECOR_SIGN -> decoration(Slot.SIGN, facing);
			case DECOR_BELL -> Blocks.BELL.defaultBlockState().trySetValue(BlockStateProperties.HORIZONTAL_FACING, facing)
					.trySetValue(BlockStateProperties.BELL_ATTACHMENT, BellAttachType.CEILING);
			case DECOR_CLOCK -> decorations.get(Slot.CLOCK).defaultBlockState();
			case FARMLAND -> Blocks.FARMLAND.defaultBlockState().trySetValue(BlockStateProperties.MOISTURE, 7);
			case CROP -> grown(decoration.pick(Slot.CROP, decorationPick + cell.facing().ordinal()));
			case FURNACE -> decoration(Slot.FURNACE, facing);
			case PATH -> block("road_mat", Shape.BLOCK);
			case BASE_STAIR -> stairs("base_mat", facing, Corner.STRAIGHT);
			case WINDOW_FRAME -> block("trim_mat", Shape.BLOCK);
			// 段階27（R114〜R116、design.md 2.32）
			case FLOOR_ACCENT -> block("accent", Shape.BLOCK);
			case CARPET -> (accentDye != null ? Blocks.CARPET.pick(accentDye) : decorations.get(Slot.CARPET)).defaultBlockState();
			case FURN_BED_FOOT -> bed(facing, BedPart.FOOT);
			case FURN_BED_HEAD -> bed(facing, BedPart.HEAD);
			case FURN_CRAFTING -> Blocks.CRAFTING_TABLE.defaultBlockState();
			case FURN_CHEST -> facing(Blocks.CHEST, facing);
			case FURN_BARREL -> Blocks.BARREL.defaultBlockState().trySetValue(BlockStateProperties.FACING, Direction.UP);
			case FURN_BOOKSHELF -> Blocks.BOOKSHELF.defaultBlockState();
			case FURN_LECTERN -> facing(Blocks.LECTERN, facing);
			case FURN_POT -> decorations.get(Slot.POT).defaultBlockState();
			case FURN_TABLE -> block("frame", Shape.SLAB).trySetValue(BlockStateProperties.SLAB_TYPE, SlabType.TOP);
			case FURN_CHAIR -> stairs("frame", facing, Corner.STRAIGHT);
			case FURN_CAULDRON -> Blocks.CAULDRON.defaultBlockState();
			case FURN_COMPOSTER -> Blocks.COMPOSTER.defaultBlockState();
			case FURN_SMOKER -> facing(Blocks.SMOKER, facing);
		};
	}

	/** マスに置くブロックの ID（完成の判定用）。残す所は null。 */
	public String blockId(Cell cell) {
		BlockState s = state(cell);
		return s == null ? null : BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString();
	}

	/** マスに要るアイテムの ID（要る材料の数え方用）。扉の上の半分・空気・残す所は null。水は水バケツ（design.md 2.16）。 */
	public String itemId(Cell cell) {
		if (cell.role() == BuildingRole.DOOR_UPPER || cell.role() == BuildingRole.FURN_BED_HEAD) return null; // ベッドは1つで2マス
		if (cell.role() == BuildingRole.WATER) return WATER_BUCKET;
		if (cell.role() == BuildingRole.FARMLAND) return DIRT; // 土を置いて耕す
		BlockState s = state(cell);
		if (s == null || s.isAir()) return null;
		if (s.getBlock() instanceof FlowerPotBlock) return FLOWER_POT; // 鉢植え（R115）は植木鉢（植える物は数えない）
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

	/** 日よけのしま。差し色があれば、1色目を差し色の羊毛にする（R54）。2色目が同じ色なら、もとの1色目にする。 */
	private Block awning(int pick) {
		Block b = decoration.pick(Slot.AWNING, pick);
		if (accentDye == null) return b;
		Block accentWool = Blocks.WOOL.pick(accentDye);
		if (Math.floorMod(pick, decoration.size(Slot.AWNING)) == 0) return accentWool;
		return b == accentWool ? decoration.pick(Slot.AWNING, 0) : b;
	}

	/** 作物は育ちきった形。 */
	private static BlockState grown(Block block) {
		return block instanceof CropBlock crop ? crop.getStateForAge(crop.getMaxAge()) : block.defaultBlockState();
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

	/** ベッド（R115）：{@code facing} は足から頭への向き。差し色があれば差し色の色。 */
	private BlockState bed(Direction facing, BedPart part) {
		Block b = accentDye != null ? Blocks.BED.pick(accentDye) : decorations.get(Slot.BED);
		return b.defaultBlockState().trySetValue(BlockStateProperties.HORIZONTAL_FACING, facing).trySetValue(BlockStateProperties.BED_PART, part);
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
