package com.akf.blueprints.core.layout;

import static org.junit.jupiter.api.Assertions.*;

import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import java.util.Map;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

/** T60：洋風の種類（段階12g。R60、design.md 2.17）。乱数の遺伝子と、最小から最大までの敷地で、確かめがすべて通る。 */
class WesternKindsTest {
	static final Map<LayoutBuilder, Site> MAX = Map.of(
			Presets.TAVERN, new Site(19, 17, 24),
			Presets.SMITHY, new Site(17, 15, 16),
			Presets.BAKERY, new Site(17, 15, 18),
			Presets.CHURCH, new Site(23, 29, 40),
			Presets.CLOCK_TOWER, new Site(15, 15, 64),
			Presets.MARKET_HALL, new Site(23, 19, 20),
			Presets.CASTLE, new Site(31, 31, 40),
			Presets.GARDEN_GAZEBO, new Site(15, 15, 17));

	@Test
	void everyWesternKindPassesTheChecks() {
		long seed = 1500;
		for (LayoutBuilder b : Presets.WESTERN) {
			JapaneseKindsTest.MAX_EXTRA.put(b, MAX.get(b));
			JapaneseKindsTest.checkMany(b, seed++);
		}
	}

	@Test
	void sameGenomeSameGrid() {
		SplittableRandom r = new SplittableRandom(1510);
		for (LayoutBuilder b : Presets.WESTERN) {
			Genome g = LayoutChecksTest.randomGenome(b.defaultSpec(), r);
			assertEquals(b.build(g, MAX.get(b)).grid(), b.build(g, MAX.get(b)).grid(), b.id());
		}
	}

	@Test
	void clockTowerHasFourFaces() {
		RoleGrid g = Presets.CLOCK_TOWER.build(Presets.CLOCK_TOWER.defaultSpec().defaults(), new Site(11, 11, 32)).grid();
		assertEquals(4, JapaneseKindsTest.count(g, BuildingRole.DECOR_CLOCK));
	}

	@Test
	void smithyHasAFurnaceAndASign() {
		int furnaces = 0, signs = 0;
		SplittableRandom r = new SplittableRandom(1520);
		for (int i = 0; i < 50; i++) {
			RoleGrid g = Presets.SMITHY.build(LayoutChecksTest.randomGenome(Presets.SMITHY.defaultSpec(), r), new Site(13, 13, 12)).grid();
			furnaces += Math.min(1, JapaneseKindsTest.count(g, BuildingRole.FURNACE));
			signs += Math.min(1, JapaneseKindsTest.count(g, BuildingRole.DECOR_SIGN));
		}
		assertTrue(furnaces >= 40, "かまど " + furnaces);
		assertTrue(signs >= 40, "看板 " + signs);
	}

	@Test
	void marketHallGroundFloorIsOpen() {
		Layout l = Presets.MARKET_HALL.build(Presets.MARKET_HALL.defaultSpec().defaults(), new Site(17, 15, 16));
		assertEquals(0, JapaneseKindsTest.count(l.grid(), BuildingRole.DOOR_LOWER), "1階は扉も取る");
		assertTrue(BuildingChecks.of(l).check(l.grid()).isEmpty());
	}

	@Test
	void churchAndCastleHaveATower() {
		Genome church = Presets.CHURCH.defaultSpec().defaults();
		assertEquals(1, Presets.CHURCH.toBase(church).get("attach_kind", 0));
		assertEquals(1, Presets.CASTLE.toBase(Presets.CASTLE.defaultSpec().defaults()).get("plan", 0), "ロの字");
	}

	/** T77：ガゼボ（R83）。梁の下の飾り（吊るしたフェンス）と、てっぺんの飾りがある。 */
	@Test
	void gardenGazeboHasFringeAndFinial() {
		RoleGrid g = Presets.GARDEN_GAZEBO.build(Presets.GARDEN_GAZEBO.defaultSpec().defaults(), new Site(11, 11, 13)).grid();
		int hanging = 0, top = -1, topRole = 0;
		for (int x = 0; x < g.width(); x++) {
			for (int y = 1; y < g.height(); y++) {
				for (int z = 0; z < g.depth(); z++) {
					if (g.role(x, y, z) == BuildingRole.FENCE && g.role(x, y + 1 < g.height() ? y + 1 : y, z) == BuildingRole.FRAME
							&& g.role(x, y - 1, z) == BuildingRole.AIR) hanging++;
					if (g.role(x, y, z) != BuildingRole.AIR && g.role(x, y, z) != BuildingRole.KEEP && y > top) top = y;
				}
			}
		}
		assertTrue(hanging >= 8, "梁の下の飾り " + hanging);
		for (int x = 0; x < g.width(); x++) for (int z = 0; z < g.depth(); z++) if (g.role(x, top, z) == BuildingRole.FENCE) topRole++;
		assertEquals(1, topRole, "てっぺんの飾り");
		assertEquals(1, Presets.GARDEN_GAZEBO.toBase(Presets.GARDEN_GAZEBO.defaultSpec().defaults()).get("floor_raise", 0), "高い床");
	}
}
