package com.akf.blueprints.core.layout;

import static org.junit.jupiter.api.Assertions.*;

import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import java.util.Map;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

/** T60：現代の種類（段階12g。R58、design.md 2.17）。乱数の遺伝子と、最小から最大までの敷地で、確かめがすべて通る。 */
class ModernKindsTest {
	static final Map<LayoutBuilder, Site> MAX = Map.of(
			Presets.MODERN_HOUSE, new Site(19, 17, 18),
			Presets.APARTMENT, new Site(25, 17, 22),
			Presets.MANSION, new Site(25, 21, 64),
			Presets.OFFICE, new Site(23, 21, 64),
			Presets.SHOP, new Site(17, 15, 14),
			Presets.STATION, new Site(17, 17, 12),
			Presets.SCHOOL, new Site(31, 21, 24),
			Presets.GARAGE, new Site(15, 17, 12),
			Presets.GREENHOUSE, new Site(17, 19, 14));

	@Test
	void everyModernKindPassesTheChecks() {
		long seed = 1700;
		for (LayoutBuilder b : Presets.MODERN) {
			JapaneseKindsTest.MAX_EXTRA.put(b, MAX.get(b));
			JapaneseKindsTest.checkMany(b, seed++);
		}
	}

	/** マンション・ビルは 10階まで（Q45）。高い敷地なら 10階、既定の敷地（高さ 22）では入るだけに縮める。 */
	@Test
	void mansionAndOfficeReachTenFloors() {
		for (PresetLayout b : java.util.List.of(Presets.MANSION, Presets.OFFICE)) {
			Genome g = SmallKindsTest.with(b, "floors", 10);
			java.util.List<String> fixes = new java.util.ArrayList<>();
			HousePlan tall = Layouts.COTTAGE.plan(b.toBase(g), new Site(23, 21, 64), MaterialLookup.NONE, fixes);
			assertEquals(10, tall.floors, b.id() + " " + fixes);
			Layout l = b.build(g, new Site(23, 21, 64));
			assertTrue(BuildingChecks.of(l).passes(l.grid()), b.id());
			assertTrue(l.rooms().size() >= 10, b.id() + "：各階に部屋 " + l.rooms().size());
			HousePlan low = Layouts.COTTAGE.plan(b.toBase(g), new Site(19, 17, 22), MaterialLookup.NONE, new java.util.ArrayList<>());
			assertTrue(low.floors < 10 && low.houseHeight() <= 22, b.id() + " " + low.floors);
		}
	}

	@Test
	void sameGenomeSameGrid() {
		SplittableRandom r = new SplittableRandom(1710);
		for (LayoutBuilder b : Presets.MODERN) {
			Genome g = LayoutChecksTest.randomGenome(b.defaultSpec(), r);
			assertEquals(b.build(g, MAX.get(b)).grid(), b.build(g, MAX.get(b)).grid(), b.id());
		}
	}

	@Test
	void greenhouseHasCropsOnFarmlandAndGlassWalls() {
		int withCrops = 0;
		SplittableRandom r = new SplittableRandom(1720);
		for (int i = 0; i < 50; i++) {
			RoleGrid g = Presets.GREENHOUSE.build(LayoutChecksTest.randomGenome(Presets.GREENHOUSE.defaultSpec(), r), new Site(13, 15, 10)).grid();
			int crops = JapaneseKindsTest.count(g, BuildingRole.CROP);
			if (crops > 0) withCrops++;
			g.forEach((x, y, z, c) -> {
				if (c.role() == BuildingRole.CROP) assertEquals(BuildingRole.FARMLAND, g.role(x, y - 1, z), "作物の下は耕した土");
			});
		}
		assertTrue(withCrops >= 40, "畑 " + withCrops);
		RoleGrid g = Presets.GREENHOUSE.build(Presets.GREENHOUSE.defaultSpec().defaults(), new Site(13, 15, 10)).grid();
		assertTrue(JapaneseKindsTest.count(g, BuildingRole.WINDOW) > JapaneseKindsTest.count(g, BuildingRole.WALL), "壁よりガラスが多い");
	}

	@Test
	void officeUpperFloorsAreGlassAndSchoolHasAClock() {
		RoleGrid office = Presets.OFFICE.build(Presets.OFFICE.defaultSpec().defaults(), new Site(17, 17, 22)).grid();
		assertTrue(JapaneseKindsTest.count(office, BuildingRole.WINDOW) > JapaneseKindsTest.count(office, BuildingRole.WALL));
		RoleGrid school = Presets.SCHOOL.build(Presets.SCHOOL.defaultSpec().defaults(), new Site(25, 17, 18)).grid();
		assertEquals(1, JapaneseKindsTest.count(school, BuildingRole.DECOR_CLOCK));
	}

	@Test
	void mansionHasFourFloorsAndShopHasASign() {
		assertEquals(4, Presets.MANSION.toBase(Presets.MANSION.defaultSpec().defaults()).get("floors", 0));
		int signs = 0;
		SplittableRandom r = new SplittableRandom(1730);
		for (int i = 0; i < 50; i++) {
			RoleGrid g = Presets.SHOP.build(LayoutChecksTest.randomGenome(Presets.SHOP.defaultSpec(), r), new Site(13, 11, 10)).grid();
			signs += Math.min(1, JapaneseKindsTest.count(g, BuildingRole.DECOR_SIGN));
		}
		assertTrue(signs >= 30, "看板 " + signs);
	}
}
