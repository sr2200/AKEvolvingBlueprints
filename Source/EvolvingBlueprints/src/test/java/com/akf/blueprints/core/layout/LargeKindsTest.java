package com.akf.blueprints.core.layout;

import static com.akf.blueprints.core.layout.SmallKindsTest.count;
import static com.akf.blueprints.core.layout.SmallKindsTest.with;
import static org.junit.jupiter.api.Assertions.*;

import com.akf.blueprints.core.shared.fix.Problem;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import com.akf.blueprints.core.shared.grid.Rotation;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

/** T47：大きな種類（段階11c。R50、design.md 2.16）。乱数の遺伝子と、最小から最大までの敷地で、確かめがすべて通る。 */
class LargeKindsTest {
	/** 種類ごとの敷地の最大（同梱のデータの max_site と同じ）。 */
	static final Map<LayoutBuilder, Site> MAX = Map.of(
			Layouts.BARN, new Site(31, 31, 30),
			Layouts.LIGHTHOUSE, new Site(31, 31, 64),
			Layouts.WINDMILL, new Site(31, 31, 48),
			Layouts.WATERMILL, new Site(31, 31, 30),
			Layouts.BRIDGE, new Site(11, 48, 24),
			Layouts.GATE, new Site(31, 15, 40));

	/** 既定の敷地（同梱のデータの default_site と同じ）。 */
	static final Map<LayoutBuilder, Site> DEFAULT = Map.of(
			Layouts.BARN, new Site(13, 15, 16),
			Layouts.LIGHTHOUSE, new Site(11, 11, 30),
			Layouts.WINDMILL, new Site(15, 11, 24),
			Layouts.WATERMILL, new Site(15, 11, 14),
			Layouts.BRIDGE, new Site(5, 15, 10),
			Layouts.GATE, new Site(15, 7, 16));

	/** 半分は既定の敷地のまわり（よく使う大きさ）、半分は最小から最大まで。 */
	static Site randomSite(LayoutBuilder b, SplittableRandom r) {
		Site min = b.minSite(), max = r.nextBoolean() ? MAX.get(b) : DEFAULT.get(b);
		return new Site(r.nextInt(min.width(), max.width() + 1), r.nextInt(min.depth(), max.depth() + 1), r.nextInt(min.height(), max.height() + 1));
	}

	static void checkMany(LayoutBuilder b, long seed) {
		SplittableRandom r = new SplittableRandom(seed);
		for (int i = 0; i < LayoutChecksTest.COUNT; i++) {
			Genome genome = LayoutChecksTest.randomGenome(b.defaultSpec(), r);
			Site site = randomSite(b, r);
			Layout layout = b.build(genome, site);
			List<Problem> problems = BuildingChecks.of(layout).check(layout.grid());
			if (!problems.isEmpty()) fail(b.id() + " #" + i + " " + site + " " + genome + " fixes=" + layout.fixes() + "\n" + problems + "\n" + GridDump.dump(layout.grid()));
		}
	}

	@Test
	void everyLighthousePassesTheChecks() {
		checkMany(Layouts.LIGHTHOUSE, 201);
	}

	@Test
	void everyGatePassesTheChecks() {
		checkMany(Layouts.GATE, 203);
	}

	@Test
	void everyWindmillPassesTheChecks() {
		checkMany(Layouts.WINDMILL, 207);
	}

	@Test
	void everyBarnPassesTheChecks() {
		checkMany(Layouts.BARN, 209);
	}

	@Test
	void everyWatermillPassesTheChecks() {
		checkMany(Layouts.WATERMILL, 211);
	}

	@Test
	void everyBridgePassesTheChecks() {
		checkMany(Layouts.BRIDGE, 213);
	}

	/** 最小の敷地でも、既定の敷地でも、同じ遺伝子から同じ格子。4回まわすと元に戻り、まわしても確かめが通る。 */
	@Test
	void sitesAreDeterministicAndTurn() {
		SplittableRandom r = new SplittableRandom(217);
		for (LayoutBuilder b : MAX.keySet()) {
			for (Site site : List.of(b.minSite(), DEFAULT.get(b))) {
				for (int i = 0; i < 30; i++) {
					Genome g = LayoutChecksTest.randomGenome(b.defaultSpec(), r);
					Layout l = b.build(g, site);
					assertEquals(l.grid(), b.build(g, site).grid(), b.id());
					Layout turned = l;
					for (int t = 0; t < 4; t++) {
						turned = turned.rotate(Rotation.CLOCKWISE_90);
						assertTrue(BuildingChecks.of(turned).passes(turned.grid()), b.id() + " " + site + " " + g);
					}
					assertEquals(l.grid(), turned.grid());
				}
			}
		}
	}

	/** 既定の遺伝子を、既定の敷地で組み立てると、直しが要らない。 */
	@Test
	void defaultsFitTheDefaultSite() {
		DEFAULT.forEach((b, site) -> {
			Layout l = b.build(b.defaultSpec().defaults(), site);
			assertEquals(List.of(), l.fixes(), b.id());
			assertTrue(BuildingChecks.of(l).passes(l.grid()), b.id());
		});
	}

	@Test
	void lighthouseHasALampRoomAndStripes() {
		Layout l = Layouts.LIGHTHOUSE.build(Layouts.LIGHTHOUSE.defaultSpec().defaults(), DEFAULT.get(Layouts.LIGHTHOUSE));
		assertEquals(1, count(l.grid(), BuildingRole.DECOR_BEACON), "灯室の真ん中に灯");
		assertTrue(count(l.grid(), BuildingRole.WINDOW) > 20, "灯室のまわりは窓");
		assertTrue(count(l.grid(), BuildingRole.ACCENT) > 20, "しまと回廊の手すり");
		Layout plain = Layouts.LIGHTHOUSE.build(with(Layouts.LIGHTHOUSE, "stripes", 0, "gallery", 0), DEFAULT.get(Layouts.LIGHTHOUSE));
		assertEquals(0, count(plain.grid(), BuildingRole.ACCENT));
	}

	/** 塔の格子は、灯台の項目を足しても変わらない（既定のままなら、灯室・回廊・しまは出ない）。 */
	@Test
	void towerIgnoresTheLighthouseParts() {
		SplittableRandom r = new SplittableRandom(219);
		for (int i = 0; i < 500; i++) {
			Genome g = LayoutChecksTest.randomGenome(Layouts.TOWER.defaultSpec(), r);
			Layout l = Layouts.TOWER.build(g, LayoutChecksTest.randomSite(r));
			assertEquals(0, count(l.grid(), BuildingRole.DECOR_BEACON));
		}
	}

	@Test
	void windmillSailsShrinkToFitTheSite() {
		Genome g = with(Layouts.WINDMILL, "sail_length", 12, "height", 30);
		Layout wide = Layouts.WINDMILL.build(g, new Site(31, 11, 48));
		Layout narrow = Layouts.WINDMILL.build(g, new Site(15, 11, 48));
		assertTrue(count(wide.grid(), BuildingRole.FENCE) > count(narrow.grid(), BuildingRole.FENCE), "狭い敷地では羽を縮める");
		assertTrue(narrow.fixes().contains("fit_site"));
		assertTrue(count(narrow.grid(), BuildingRole.SAIL) > 0, "布の羽");
		// 羽の長さ 3 も入らない低い敷地では、羽を取る（胴だけ）
		Layout low = Layouts.WINDMILL.build(with(Layouts.WINDMILL, "height", 8), new Site(9, 7, 14));
		assertTrue(BuildingChecks.of(low).passes(low.grid()));
	}

	@Test
	void watermillWheelStaysUnderTheEaves() {
		Layout l = Layouts.WATERMILL.build(Layouts.WATERMILL.defaultSpec().defaults(), DEFAULT.get(Layouts.WATERMILL));
		RoleGrid g = l.grid();
		int[] wheelTop = {-1}, roofLow = {Integer.MAX_VALUE};
		g.forEach((x, y, z, c) -> {
			if (c.role() == BuildingRole.WHEEL) wheelTop[0] = Math.max(wheelTop[0], y);
			if (c.role() == BuildingRole.ROOF || c.role() == BuildingRole.ROOF_EDGE) roofLow[0] = Math.min(roofLow[0], y);
		});
		assertTrue(wheelTop[0] > 0, "車がある");
		assertTrue(wheelTop[0] < roofLow[0], "車は軒より下");
		assertTrue(count(g, BuildingRole.WATER) > 0, "水路");
		// 狭い敷地では車を取る
		Layout tight = Layouts.WATERMILL.build(with(Layouts.WATERMILL, "floors", 1), new Site(11, 7, 8));
		assertEquals(0, count(tight.grid(), BuildingRole.WHEEL));
	}

	@Test
	void barnHasALoftAndStalls() {
		Layout l = Layouts.BARN.build(Layouts.BARN.defaultSpec().defaults(), DEFAULT.get(Layouts.BARN));
		assertEquals(2, l.rooms().size(), "1階と干し草置き");
		assertTrue(count(l.grid(), BuildingRole.FENCE_GATE) > 0, "仕切りの戸");
		assertTrue(count(l.grid(), BuildingRole.HAY) > 0);
		Layout open = Layouts.BARN.build(with(Layouts.BARN, "loft", 0, "stalls", 0), DEFAULT.get(Layouts.BARN));
		assertEquals(1, open.rooms().size());
	}

	@Test
	void bridgeAndGateCanBeCrossed() {
		// 部屋は奥のはし：確かめ（歩ける）が通れば、正面から渡れる・通り抜けられる
		for (LayoutBuilder b : List.of(Layouts.BRIDGE, Layouts.GATE)) {
			Layout l = b.build(b.defaultSpec().defaults(), DEFAULT.get(b));
			assertEquals(0, l.rooms().getFirst().getFirst().z(), b.id());
			assertEquals(DEFAULT.get(b).depth() - 1, l.start().z(), b.id());
			assertTrue(BuildingChecks.of(l).passes(l.grid()), b.id());
		}
		Layout high = Layouts.BRIDGE.build(with(Layouts.BRIDGE, "ramps", 1, "deck_height", 4), new Site(5, 20, 12));
		assertEquals(5, high.start().y(), "床の高さのまま");
		Layout gate = Layouts.GATE.build(Layouts.GATE.defaultSpec().defaults(), DEFAULT.get(Layouts.GATE));
		assertTrue(gate.rooms().size() > 3, "塔の各階と上の通路");
	}
}
