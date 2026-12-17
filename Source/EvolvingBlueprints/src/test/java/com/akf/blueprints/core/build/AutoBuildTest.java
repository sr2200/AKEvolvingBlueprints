package com.akf.blueprints.core.build;

import static org.junit.jupiter.api.Assertions.*;

import com.akf.blueprints.core.layout.BuildingRole;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** T81：自動で建てる時のマスの順と置き方（R85）。 */
class AutoBuildTest {
	@Test
	void skipsMatchedAndKeepAndGoesBottomUp() {
		// 1×6×1：壁・階段・扉（下・上）・空気・残す所（ProgressTest と同じ）
		RoleGrid g = ProgressTest.grid();
		Map<Integer, String> world = new HashMap<>(Map.of(
				0, "minecraft:oak_planks", 1, "minecraft:air", 2, "minecraft:air", 3, "minecraft:air",
				4, "minecraft:cobblestone", 5, "minecraft:dirt"));
		List<AutoBuild.Step> steps = AutoBuild.steps(g, ProgressTest.ITEM, ProgressTest.BLOCK, (x, y, z) -> world.get(y));

		assertEquals(List.of(1, 2, 3, 4), steps.stream().map(AutoBuild.Step::y).toList(), "合っている壁と残す所は入れない。下から並ぶ");
		AutoBuild.Step stairs = steps.get(0);
		assertEquals(AutoBuild.Kind.PLACE, stairs.kind());
		assertEquals("minecraft:oak_stairs", stairs.item());
		assertFalse(stairs.clearFirst(), "空気の所は壊さない");

		AutoBuild.Step upper = steps.get(2);
		assertNull(upper.item(), "扉の上の半分はアイテムが要らない");
		assertTrue(upper.needsBelow(), "扉の上の半分は、下が合っている時だけ置く");
		assertFalse(steps.get(1).needsBelow());

		AutoBuild.Step air = steps.get(3);
		assertEquals(AutoBuild.Kind.CLEAR, air.kind(), "空気の所に何かあれば壊す");
		assertTrue(air.clearFirst());
		assertNull(air.item());
	}

	@Test
	void replacesWrongBlocks() {
		RoleGrid g = new RoleGrid(2, 2, 1, BuildingRole.WALL);
		// 下の段：左は合っている、右は違う材料。上の段：どちらも空気
		Map<String, String> world = Map.of("0,0", "minecraft:oak_planks", "1,0", "minecraft:cobblestone");
		List<AutoBuild.Step> steps = AutoBuild.steps(g, ProgressTest.ITEM, ProgressTest.BLOCK,
				(x, y, z) -> world.getOrDefault(x + "," + y, "minecraft:air"));
		assertEquals(3, steps.size());
		assertEquals(1, steps.get(0).x());
		assertEquals(0, steps.get(0).y());
		assertTrue(steps.get(0).clearFirst(), "違うブロックは壊してから置く");
		assertEquals(1, steps.get(1).y(), "下の段が先");
		assertEquals(0, steps.get(1).x(), "段の中は西から");
	}

	@Test
	void finishedSiteHasNoSteps() {
		RoleGrid g = new RoleGrid(2, 1, 2, BuildingRole.WALL);
		assertTrue(AutoBuild.steps(g, ProgressTest.ITEM, ProgressTest.BLOCK, (x, y, z) -> "minecraft:oak_planks").isEmpty());
	}

	@Test
	void gateStopsAboveSkippedLayer() {
		RoleGrid g = new RoleGrid(2, 3, 1, BuildingRole.WALL);
		List<AutoBuild.Step> steps = AutoBuild.steps(g, ProgressTest.ITEM, ProgressTest.BLOCK, (x, y, z) -> "minecraft:air");
		AutoBuild.LayerGate gate = new AutoBuild.LayerGate();
		assertTrue(gate.allows(steps.get(0)), "飛ばす前はどの段も扱う");
		assertTrue(gate.allows(steps.get(4)));
		gate.skipped(steps.get(2)); // 2段目（y=1）の西のマスを飛ばした
		assertTrue(gate.allows(steps.get(3)), "同じ段の残りは続ける");
		assertTrue(gate.allows(steps.get(0)));
		assertFalse(gate.allows(steps.get(4)), "飛ばしたマスのある段より上は扱わない");
		gate.skipped(steps.get(0));
		assertFalse(gate.allows(steps.get(2)), "もっと下で飛ばせば、そこより上は扱わない");
	}
}
