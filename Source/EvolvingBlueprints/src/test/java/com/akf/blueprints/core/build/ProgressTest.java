package com.akf.blueprints.core.build;

import static org.junit.jupiter.api.Assertions.*;

import com.akf.blueprints.core.layout.BuildingRole;
import com.akf.blueprints.core.shared.grid.Cell;
import com.akf.blueprints.core.shared.grid.Dir;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

/** T12：完成の判定と要る材料の数え方（R20・R21）。 */
class ProgressTest {
	static final Function<Cell, String> BLOCK = c -> switch ((BuildingRole) c.role()) {
		case WALL -> "minecraft:oak_planks";
		case ROOF -> "minecraft:oak_stairs";
		case DOOR_LOWER, DOOR_UPPER -> "minecraft:oak_door";
		default -> "minecraft:stone";
	};
	/** 扉は上下で1つのアイテム。 */
	static final Function<Cell, String> ITEM = c -> c.role() == BuildingRole.DOOR_UPPER ? null : BLOCK.apply(c);

	/** 1×1×6：壁・階段・扉（下・上）・空気・残す所。 */
	static RoleGrid grid() {
		RoleGrid g = new RoleGrid(1, 6, 1, BuildingRole.KEEP);
		g.set(0, 0, 0, BuildingRole.WALL);
		g.set(0, 1, 0, Cell.of(BuildingRole.ROOF, Dir.NORTH));
		g.set(0, 2, 0, BuildingRole.DOOR_LOWER);
		g.set(0, 3, 0, BuildingRole.DOOR_UPPER);
		g.set(0, 4, 0, BuildingRole.AIR);
		return g;
	}

	@Test
	void countsKindsNotStatesAndSkipsKeep() {
		Map<Integer, String> world = new HashMap<>(Map.of(
				0, "minecraft:oak_planks", 1, "minecraft:oak_stairs", 2, "minecraft:oak_door", 3, "minecraft:oak_door",
				4, "minecraft:air", 5, "minecraft:dirt"));
		BlockLookup at = (x, y, z) -> world.get(y);
		Progress.Result r = Progress.count(grid(), BLOCK, at);
		assertEquals(5, r.total(), "残す所は数えない");
		assertEquals(5, r.matched(), "向きは比べない（階段の向きは ID に入らない）");
		assertTrue(r.complete(1.0));

		world.put(4, "minecraft:cobblestone");
		world.put(1, "minecraft:spruce_stairs");
		r = Progress.count(grid(), BLOCK, at);
		assertEquals(3, r.matched(), "空気の所に何かある・違う材料の階段は合っていない");
		assertFalse(r.complete(1.0));
		assertTrue(r.complete(0.6));
	}

	@Test
	void requiredAndRemainingMaterials() {
		RoleGrid g = grid();
		g.set(0, 5, 0, BuildingRole.WALL);
		Map<String, Integer> need = MaterialCount.required(g, ITEM);
		assertEquals(List.of("minecraft:oak_planks", "minecraft:oak_door", "minecraft:oak_stairs"), List.copyOf(need.keySet()), "多い順、同じ数なら ID の順");
		assertEquals(2, need.get("minecraft:oak_planks"));
		assertEquals(1, need.get("minecraft:oak_door"), "扉は1つ");
		Map<String, Integer> left = MaterialCount.remaining(g, ITEM, BLOCK, (x, y, z) -> y == 0 ? "minecraft:oak_planks" : "minecraft:air");
		assertEquals(Map.of("minecraft:oak_planks", 1, "minecraft:oak_stairs", 1, "minecraft:oak_door", 1), left);
	}

	/** T49：水は水源だけ合っている。要る材料は水バケツ（段階11、design.md 2.16）。 */
	@Test
	void waterMatchesOnlyASource() {
		RoleGrid g = new RoleGrid(1, 1, 1, BuildingRole.KEEP);
		g.set(0, 0, 0, BuildingRole.WATER);
		Function<Cell, String> block = c -> "minecraft:water";
		Function<Cell, String> item = c -> "minecraft:water_bucket";
		assertEquals(1, Progress.count(g, block, (x, y, z) -> "minecraft:water").matched());
		assertEquals(0, Progress.count(g, block, (x, y, z) -> "minecraft:flowing_water").matched(), "流れている水は合わない");
		assertEquals(Map.of("minecraft:water_bucket", 1), MaterialCount.required(g, item));
		assertEquals(Map.of("minecraft:water_bucket", 1), MaterialCount.remaining(g, item, block, (x, y, z) -> "minecraft:flowing_water"));
	}
}
