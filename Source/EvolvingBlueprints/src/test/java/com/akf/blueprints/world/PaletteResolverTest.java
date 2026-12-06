package com.akf.blueprints.world;

import static org.junit.jupiter.api.Assertions.*;

import com.akf.blueprints.core.layout.BuildingPlan;
import com.akf.blueprints.core.layout.BuildingRole;
import com.akf.blueprints.core.shared.grid.Cell;
import com.akf.blueprints.core.shared.grid.Corner;
import com.akf.blueprints.core.shared.grid.Dir;
import com.akf.blueprints.data.DecorationDef.Slot;
import com.akf.blueprints.data.Definitions;
import com.akf.blueprints.data.PaletteDef;
import com.akf.blueprints.data.TestDefinitions;
import com.google.gson.JsonElement;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.StairsShape;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** T22：役割 → ブロックの状態（design.md 2.5 の表）。 */
class PaletteResolverTest {
	private static PaletteDef plains;

	@BeforeAll
	static void load() {
		plains = TestDefinitions.bundled().definitions().palette(Definitions.FALLBACK_PALETTE).orElseThrow();
	}

	private static Map<String, Integer> zeros() {
		Map<String, Integer> m = new HashMap<>();
		for (String g : BuildingPlan.MATERIAL_GENES) m.put(g, 0);
		return m;
	}

	private static PaletteResolver resolver() {
		return new PaletteResolver(plains, zeros());
	}

	@Test
	void roofStairsKeepFacingAndCorner() {
		PaletteResolver r = resolver();
		for (Dir dir : Dir.values()) {
			for (Corner corner : Corner.values()) {
				BlockState s = r.state(new Cell(BuildingRole.ROOF, dir, corner));
				assertEquals(plains.material("roof_mat", 0).getOrBlock(com.akf.blueprints.data.MaterialDef.Shape.STAIRS), s.getBlock());
				assertEquals(PaletteResolver.direction(dir), s.getValue(BlockStateProperties.HORIZONTAL_FACING));
				assertEquals(PaletteResolver.shape(corner), s.getValue(BlockStateProperties.STAIRS_SHAPE));
				assertEquals(Half.BOTTOM, s.getValue(BlockStateProperties.HALF));
			}
		}
		assertEquals(StairsShape.OUTER_LEFT, PaletteResolver.shape(Corner.OUTER_LEFT));
		assertEquals(Direction.WEST, PaletteResolver.direction(Dir.WEST));
	}

	@Test
	void directionalBlocks() {
		PaletteResolver r = resolver();
		BlockState lower = r.state(Cell.of(BuildingRole.DOOR_LOWER, Dir.SOUTH));
		BlockState upper = r.state(Cell.of(BuildingRole.DOOR_UPPER, Dir.SOUTH));
		assertEquals(lower.getBlock(), upper.getBlock());
		assertEquals(Direction.NORTH, lower.getValue(BlockStateProperties.HORIZONTAL_FACING), "the door faces in, as if placed from outside");
		assertEquals(DoubleBlockHalf.LOWER, lower.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF));
		assertEquals(DoubleBlockHalf.UPPER, upper.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF));
		assertEquals(DoorHingeSide.LEFT, upper.getValue(BlockStateProperties.DOOR_HINGE));

		BlockState ladder = r.state(Cell.of(BuildingRole.LADDER, Dir.EAST));
		assertEquals(Blocks.LADDER, ladder.getBlock());
		assertEquals(Direction.EAST, ladder.getValue(BlockStateProperties.HORIZONTAL_FACING));

		BlockState shutter = r.state(Cell.of(BuildingRole.DECOR_SHUTTER, Dir.SOUTH));
		assertTrue(shutter.getValue(BlockStateProperties.OPEN));
		assertEquals(Direction.SOUTH, shutter.getValue(BlockStateProperties.HORIZONTAL_FACING));

		BlockState stair = r.state(Cell.of(BuildingRole.STAIR, Dir.WEST));
		assertEquals(Direction.WEST, stair.getValue(BlockStateProperties.HORIZONTAL_FACING));
		assertEquals(StairsShape.STRAIGHT, stair.getValue(BlockStateProperties.STAIRS_SHAPE));

		BlockState light = r.state(Cell.of(BuildingRole.DECOR_LIGHT, Dir.SOUTH));
		assertEquals(Direction.SOUTH, light.getValue(BlockStateProperties.HORIZONTAL_FACING));
	}

	@Test
	void openRolesAndItems() {
		PaletteResolver r = resolver();
		assertNull(r.state(Cell.of(BuildingRole.KEEP)));
		assertTrue(r.state(Cell.of(BuildingRole.AIR)).isAir());
		assertNull(r.itemId(Cell.of(BuildingRole.AIR)));
		assertNull(r.itemId(Cell.of(BuildingRole.DOOR_UPPER, Dir.SOUTH)), "the upper half of a door needs no item");
		assertEquals("minecraft:torch", r.itemId(Cell.of(BuildingRole.DECOR_LIGHT, Dir.SOUTH)));
		assertEquals("minecraft:birch_planks", r.blockId(Cell.of(BuildingRole.WALL)));
		assertTrue(r.state(Cell.of(BuildingRole.DECOR_PLANTER)).getValue(BlockStateProperties.PERSISTENT), "leaves must not decay");
		assertTrue(r.state(Cell.of(BuildingRole.FRAME)).getBlock() == Blocks.OAK_LOG);
		assertEquals(Blocks.GLASS_PANE, r.state(Cell.of(BuildingRole.WINDOW, Dir.SOUTH)).getBlock());
	}

	@Test
	void indexOutsideTheListUsesTheNearest() {
		Map<String, Integer> genes = zeros();
		genes.put("wall", 99);
		genes.put("roof_mat", -3);
		PaletteResolver r = new PaletteResolver(plains, genes);
		assertEquals(plains.material("wall", plains.count("wall") - 1).getOrBlock(com.akf.blueprints.data.MaterialDef.Shape.BLOCK),
				r.state(Cell.of(BuildingRole.WALL)).getBlock());
		assertEquals(plains.material("roof_mat", 0).getOrBlock(com.akf.blueprints.data.MaterialDef.Shape.BLOCK), r.state(Cell.of(BuildingRole.ROOF_TOP)).getBlock());
	}

	@Test
	void decorationIsPickedByTheSumOfMaterialGenes() {
		Map<String, Integer> genes = zeros();
		genes.put("floor", 1);
		genes.put("accent", 1);
		PaletteResolver r = new PaletteResolver(plains, genes);
		assertEquals(plains.decoration().pick(Slot.PLANTER, 2), r.state(Cell.of(BuildingRole.DECOR_PLANTER)).getBlock());
		assertEquals(plains.decoration().pick(Slot.BANNER, 2), r.state(Cell.of(BuildingRole.DECOR_BANNER, Dir.SOUTH)).getBlock());
	}

	/** 階段・ハーフブロック・柱・ガラス板・扉が無い材料の代わり。 */
	@Test
	void missingShapesFallBack() {
		Map<Identifier, JsonElement> materials = new LinkedHashMap<>();
		materials.putAll(TestDefinitions.one("terracotta", "{\"block\": \"minecraft:terracotta\"}"));
		materials.putAll(TestDefinitions.one("spruce", "{\"block\": \"minecraft:spruce_planks\", \"door\": \"minecraft:spruce_door\"}"));
		String roles = "{\"roles\": {\"wall\": [\"test:spruce\"], \"frame\": [\"test:terracotta\"], \"roof_mat\": [\"test:terracotta\"],"
				+ " \"floor\": [\"test:terracotta\"], \"glass\": [\"test:terracotta\"], \"accent\": [\"test:terracotta\"]}}";
		Definitions defs = TestDefinitions.build(Map.of(), TestDefinitions.one("p", roles), materials, Map.of()).definitions();
		PaletteDef p = defs.palettes().iterator().next();
		PaletteResolver r = new PaletteResolver(p, zeros());
		assertEquals(Blocks.TERRACOTTA, r.state(new Cell(BuildingRole.ROOF, Dir.NORTH, Corner.INNER_LEFT)).getBlock());
		assertEquals(Blocks.TERRACOTTA, r.state(Cell.of(BuildingRole.ROOF_EDGE)).getBlock());
		assertEquals(Blocks.TERRACOTTA, r.state(Cell.of(BuildingRole.FRAME)).getBlock());
		assertEquals(Blocks.TERRACOTTA, r.state(Cell.of(BuildingRole.WINDOW, Dir.NORTH)).getBlock());
		assertEquals(Blocks.SPRUCE_DOOR, r.state(Cell.of(BuildingRole.DOOR_LOWER, Dir.SOUTH)).getBlock(), "door: frame → wall");
		assertEquals(Blocks.OAK_TRAPDOOR, r.state(Cell.of(BuildingRole.DECOR_SHUTTER, Dir.SOUTH)).getBlock(), "trapdoor: frame → wall → oak");
		assertEquals(Slot.CHIMNEY.fallback(), r.state(Cell.of(BuildingRole.DECOR_CHIMNEY)).getBlock(), "no decoration → fixed blocks");
	}

	/** T38：土台・屋根の縁取りと腕木・壁に混ぜる所は、それぞれの材料の遺伝子を使う（design.md 2.5・2.14）。 */
	@Test
	void newMaterialGenesAreUsed() {
		Map<String, Integer> genes = zeros();
		genes.put("base_mat", plains.count("base_mat") - 1);
		genes.put("trim_mat", plains.count("trim_mat") - 1);
		genes.put("wall_mix_mat", plains.count("wall_mix_mat") - 1);
		PaletteResolver r = new PaletteResolver(plains, genes);
		assertEquals(plains.material("base_mat", genes.get("base_mat")).getOrBlock(com.akf.blueprints.data.MaterialDef.Shape.BLOCK),
				r.state(Cell.of(BuildingRole.FOUNDATION)).getBlock());
		assertEquals(plains.material("wall_mix_mat", genes.get("wall_mix_mat")).getOrBlock(com.akf.blueprints.data.MaterialDef.Shape.BLOCK),
				r.state(Cell.of(BuildingRole.WALL_MIX)).getBlock());
		assertEquals(plains.material("trim_mat", genes.get("trim_mat")).getOrBlock(com.akf.blueprints.data.MaterialDef.Shape.SLAB),
				r.state(Cell.of(BuildingRole.ROOF_TRIM_EDGE)).getBlock());
		assertEquals(plains.material("trim_mat", genes.get("trim_mat")).getOrBlock(com.akf.blueprints.data.MaterialDef.Shape.STAIRS),
				r.state(new Cell(BuildingRole.BRACKET, Dir.NORTH, Corner.STRAIGHT)).getBlock());
		assertEquals(plains.material("accent", 0).getOrBlock(com.akf.blueprints.data.MaterialDef.Shape.BLOCK),
				r.state(Cell.of(BuildingRole.ACCENT)).getBlock(), "差し色は accent のまま");
	}

	/** T36：古びたマスは、材料の一式の weathered から選ぶ。weathered の無い材料は変わらない（R37）。 */
	@Test
	void agedCellsUseWeatheredMaterials() {
		Definitions defs = TestDefinitions.bundled().definitions();
		boolean found = false;
		for (PaletteDef p : defs.palettes()) {
			var walls = p.roles().get("wall");
			for (int i = 0; i < walls.size(); i++) {
				var m = walls.get(i);
				Map<String, Integer> genes = zeros();
				genes.put("wall", i);
				PaletteResolver r = new PaletteResolver(p, genes);
				for (Dir d : Dir.values()) {
					var block = r.state(Cell.of(BuildingRole.WALL_AGED, d)).getBlock();
					if (m.weathered().isEmpty()) assertEquals(m.getOrBlock(com.akf.blueprints.data.MaterialDef.Shape.BLOCK), block, m.id().toString());
					else {
						found = true;
						assertEquals(m.weathered().get(d.ordinal() % m.weathered().size()).getOrBlock(com.akf.blueprints.data.MaterialDef.Shape.BLOCK), block);
					}
				}
			}
		}
		assertTrue(found, "同梱の材料の組に、古びる壁の材料がある");
		var stone = defs.materials().get(Identifier.fromNamespaceAndPath("ak_blueprints", "stone_bricks"));
		assertEquals(java.util.List.of("ak_blueprints:mossy_stone_bricks", "ak_blueprints:cracked_stone_bricks"),
				stone.weathered().stream().map(m -> m.id().toString()).toList(), "同梱の weathered の ID がそろっている");
		assertEquals(Blocks.CRACKED_STONE_BRICKS, stone.aged(1).getOrBlock(com.akf.blueprints.data.MaterialDef.Shape.BLOCK));
		assertTrue(stone.aged(1).get(com.akf.blueprints.data.MaterialDef.Shape.STAIRS).isEmpty(), "ひび割れた石レンガには階段が無い（古びるのは全部のブロックのマスだけ）");
	}

	/** T49：段階11 で足した役割 → ブロック（design.md 2.16）。 */
	@Test
	void stage11Roles() {
		PaletteResolver r = resolver();
		// 平原の frame の 0 番は木（オークの原木）なのでフェンス
		BlockState fence = r.state(Cell.of(BuildingRole.FENCE));
		assertTrue(fence.getBlock() instanceof net.minecraft.world.level.block.FenceBlock || fence.getBlock() instanceof net.minecraft.world.level.block.WallBlock,
				fence.toString());
		BlockState gate = r.state(Cell.of(BuildingRole.FENCE_GATE, Dir.EAST));
		assertTrue(gate.getBlock() instanceof net.minecraft.world.level.block.FenceGateBlock, gate.toString());
		assertEquals(Direction.EAST, gate.getValue(BlockStateProperties.HORIZONTAL_FACING), "通る向き");
		BlockState water = r.state(Cell.of(BuildingRole.WATER));
		assertEquals(Blocks.WATER, water.getBlock());
		assertTrue(water.getFluidState().isSource(), "水源");
		assertEquals("minecraft:water_bucket", r.itemId(Cell.of(BuildingRole.WATER)));
		assertEquals(plains.material("trim_mat", 0).getOrBlock(com.akf.blueprints.data.MaterialDef.Shape.BLOCK), r.state(Cell.of(BuildingRole.WHEEL)).getBlock());
		assertEquals(Blocks.IRON_CHAIN, r.state(Cell.of(BuildingRole.CHAIN)).getBlock());
		assertFalse(r.state(Cell.of(BuildingRole.DECOR_LAMP)).getValue(BlockStateProperties.HANGING));
		assertTrue(r.state(Cell.of(BuildingRole.DECOR_LAMP_HANGING)).getValue(BlockStateProperties.HANGING));
		assertEquals(Blocks.HAY_BLOCK, r.state(Cell.of(BuildingRole.HAY)).getBlock());
		assertNotNull(r.state(Cell.of(BuildingRole.DECOR_BEACON)));
		assertNotNull(r.state(Cell.of(BuildingRole.SAIL)));
		// しま：向きの番号で2色を交互に
		assertNotEquals(r.state(Cell.of(BuildingRole.AWNING, Dir.NORTH)).getBlock(), r.state(Cell.of(BuildingRole.AWNING, Dir.EAST)).getBlock());
		assertEquals(r.state(Cell.of(BuildingRole.AWNING, Dir.NORTH)).getBlock(), r.state(Cell.of(BuildingRole.AWNING, Dir.SOUTH)).getBlock());
		assertNotEquals(r.state(Cell.of(BuildingRole.DECOR_GOODS, Dir.NORTH)).getBlock(), r.state(Cell.of(BuildingRole.DECOR_GOODS, Dir.EAST)).getBlock());
		// 材料の遺伝子（見た目の比べ方）
		assertEquals("frame", BuildingRole.FENCE.materialGene());
		assertEquals("frame", BuildingRole.FENCE_GATE.materialGene());
		assertEquals("trim_mat", BuildingRole.WHEEL.materialGene());
		assertNull(BuildingRole.WATER.materialGene());
	}

	/** T59：段階12 で足した役割 → ブロック（design.md 2.17）。 */
	@Test
	void stage12Roles() {
		PaletteResolver r = resolver();
		assertTrue(r.state(Cell.of(BuildingRole.TRUNK)).getBlock().defaultBlockState().hasProperty(BlockStateProperties.AXIS), "幹は原木");
		BlockState leaves = r.state(Cell.of(BuildingRole.LEAVES));
		assertTrue(leaves.getValue(BlockStateProperties.PERSISTENT), "消えない葉");
		BlockState sign = r.state(Cell.of(BuildingRole.DECOR_SIGN, Dir.EAST));
		assertTrue(sign.getBlock() instanceof net.minecraft.world.level.block.WallSignBlock, sign.toString());
		assertEquals(Direction.EAST, sign.getValue(BlockStateProperties.HORIZONTAL_FACING));
		BlockState bell = r.state(Cell.of(BuildingRole.DECOR_BELL, Dir.SOUTH));
		assertEquals(Blocks.BELL, bell.getBlock());
		assertEquals(net.minecraft.world.level.block.state.properties.BellAttachType.CEILING, bell.getValue(BlockStateProperties.BELL_ATTACHMENT));
		assertNotNull(r.state(Cell.of(BuildingRole.DECOR_CLOCK)));
		assertEquals(Blocks.FARMLAND, r.state(Cell.of(BuildingRole.FARMLAND)).getBlock());
		assertEquals("minecraft:dirt", r.itemId(Cell.of(BuildingRole.FARMLAND)), "土を置いて耕す");
		BlockState crop = r.state(Cell.of(BuildingRole.CROP));
		assertTrue(crop.getBlock() instanceof net.minecraft.world.level.block.CropBlock c && c.isMaxAge(crop), "育ちきった作物 " + crop);
		assertNotEquals(r.state(Cell.of(BuildingRole.CROP, Dir.NORTH)).getBlock(), r.state(Cell.of(BuildingRole.CROP, Dir.EAST)).getBlock(), "作物は向きの番号で選ぶ");
		BlockState furnace = r.state(Cell.of(BuildingRole.FURNACE, Dir.WEST));
		assertEquals(Direction.WEST, furnace.getValue(BlockStateProperties.HORIZONTAL_FACING));
		assertEquals(plains.material("road_mat", 0).getOrBlock(com.akf.blueprints.data.MaterialDef.Shape.BLOCK), r.state(Cell.of(BuildingRole.PATH)).getBlock());
		BlockState stair = r.state(Cell.of(BuildingRole.BASE_STAIR, Dir.NORTH));
		assertTrue(stair.getBlock() instanceof net.minecraft.world.level.block.StairBlock || stair.getBlock() == plains.material("base_mat", 0).getOrBlock(com.akf.blueprints.data.MaterialDef.Shape.BLOCK), stair.toString());
		assertEquals("road_mat", BuildingRole.PATH.materialGene());
		assertEquals("frame", BuildingRole.TRUNK.materialGene());
		assertEquals("base_mat", BuildingRole.BASE_STAIR.materialGene());
	}

	/** T49：石の柱と梁は塀。フェンスの無い材料は、壁の材料 → オークのフェンス。 */
	@Test
	void fenceFallsBack() {
		Definitions defs = TestDefinitions.bundled().definitions();
		boolean sawWall = false;
		for (PaletteDef p : defs.palettes()) {
			for (int i = 0; i < p.count("frame"); i++) {
				Map<String, Integer> genes = zeros();
				genes.put("frame", i);
				BlockState s = new PaletteResolver(p, genes).state(Cell.of(BuildingRole.FENCE));
				assertTrue(s.getBlock() instanceof net.minecraft.world.level.block.FenceBlock || s.getBlock() instanceof net.minecraft.world.level.block.WallBlock,
						p.id() + " frame " + i + ": " + s);
				sawWall |= s.getBlock() instanceof net.minecraft.world.level.block.WallBlock;
			}
		}
		assertTrue(sawWall, "石の柱と梁は塀になる");
	}
}
