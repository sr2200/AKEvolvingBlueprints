package com.akf.blueprints.core.layout;

import static org.junit.jupiter.api.Assertions.*;

import com.akf.blueprints.core.shared.fix.Problem;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import com.akf.blueprints.core.shared.grid.Rotation;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

/** T47：小さい種類（段階11b。R49、design.md 2.16）。乱数の遺伝子と、最小から最大までの敷地で、確かめがすべて通る。 */
class SmallKindsTest {
	/** 種類ごとの敷地の最大（同梱のデータの max_site と同じ）。 */
	static final Map<LayoutBuilder, Site> MAX = Map.of(
			Layouts.WELL, new Site(9, 9, 12),
			Layouts.FOUNTAIN, new Site(15, 15, 12),
			Layouts.STREETLAMP, new Site(5, 5, 10),
			Layouts.GAZEBO, new Site(15, 15, 16),
			Layouts.STALL, new Site(11, 7, 8),
			Layouts.WATCHTOWER, new Site(15, 15, 24));

	static Site randomSite(LayoutBuilder b, SplittableRandom r) {
		Site min = b.minSite(), max = MAX.get(b);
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
	void everyWellPassesTheChecks() {
		checkMany(Layouts.WELL, 101);
	}

	@Test
	void everyFountainPassesTheChecks() {
		checkMany(Layouts.FOUNTAIN, 103);
	}

	@Test
	void everyStreetlampPassesTheChecks() {
		checkMany(Layouts.STREETLAMP, 107);
	}

	@Test
	void everyGazeboPassesTheChecks() {
		checkMany(Layouts.GAZEBO, 109);
	}

	@Test
	void everyStallPassesTheChecks() {
		checkMany(Layouts.STALL, 113);
	}

	@Test
	void everyWatchtowerPassesTheChecks() {
		checkMany(Layouts.WATCHTOWER, 127);
	}

	/** 最小の敷地でも、最大の敷地でも、同じ遺伝子から同じ格子。4回まわすと元に戻り、まわしても確かめが通る。 */
	@Test
	void smallSitesAreDeterministicAndTurn() {
		SplittableRandom r = new SplittableRandom(131);
		for (LayoutBuilder b : MAX.keySet()) {
			for (Site site : List.of(b.minSite(), MAX.get(b))) {
				for (int i = 0; i < 50; i++) {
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

	/** 既定の遺伝子を、既定の敷地（同梱のデータの default_site）で組み立てると、直しが要らない。 */
	@Test
	void defaultsFitTheDefaultSite() {
		Map<LayoutBuilder, Site> defaults = Map.of(
				Layouts.WELL, new Site(5, 5, 8),
				Layouts.FOUNTAIN, new Site(9, 9, 7),
				Layouts.STREETLAMP, new Site(3, 3, 6),
				Layouts.GAZEBO, new Site(9, 9, 10),
				Layouts.STALL, new Site(7, 5, 7),
				Layouts.WATCHTOWER, new Site(9, 9, 16));
		defaults.forEach((b, site) -> {
			Layout l = b.build(b.defaultSpec().defaults(), site);
			assertEquals(List.of(), l.fixes(), b.id());
			assertTrue(BuildingChecks.of(l).passes(l.grid()), b.id());
		});
	}

	static int count(RoleGrid g, BuildingRole role) {
		int[] n = {0};
		g.forEach((x, y, z, c) -> {
			if (c.role() == role) n[0]++;
		});
		return n[0];
	}

	static Genome with(LayoutBuilder b, Object... pairs) {
		TreeMap<String, Integer> m = new TreeMap<>(b.defaultSpec().defaults().values());
		for (int i = 0; i < pairs.length; i += 2) m.put((String) pairs[i], (Integer) pairs[i + 1]);
		return Genome.of(m);
	}

	@Test
	void wellHoldsWaterAndHasARoofOverIt() {
		Layout l = Layouts.WELL.build(with(Layouts.WELL, "size", 5), new Site(5, 5, 8));
		assertEquals(9, count(l.grid(), BuildingRole.WATER), "中の 3×3 に水");
		assertTrue(count(l.grid(), BuildingRole.CHAIN) > 0, "巻き上げの鎖");
		assertTrue(count(l.grid(), BuildingRole.ROOF) > 0, "切妻の屋根");
		// 低い敷地では屋根をやめる
		Layout low = Layouts.WELL.build(with(Layouts.WELL, "size", 5), new Site(5, 5, 4));
		assertEquals(0, count(low.grid(), BuildingRole.CHAIN));
		assertTrue(low.fixes().contains("fit_height"));
	}

	@Test
	void fountainTiersFollowTheSize() {
		Layout big = Layouts.FOUNTAIN.build(with(Layouts.FOUNTAIN, "size", 9, "tiers", 2), new Site(9, 9, 12));
		Layout mid = Layouts.FOUNTAIN.build(with(Layouts.FOUNTAIN, "size", 7, "tiers", 2), new Site(9, 9, 12));
		assertTrue(count(big.grid(), BuildingRole.WALL) > count(mid.grid(), BuildingRole.WALL), "9 なら皿が2段");
		// 3 は柱も皿も無い、ただの水盤
		Layout tiny = Layouts.FOUNTAIN.build(with(Layouts.FOUNTAIN, "size", 3), new Site(3, 3, 3));
		assertEquals(0, count(tiny.grid(), BuildingRole.ACCENT));
		assertEquals(1, count(tiny.grid(), BuildingRole.WATER));
	}

	@Test
	void streetlampFitsTheSmallestSite() {
		Layout l = Layouts.STREETLAMP.build(with(Layouts.STREETLAMP, "arms", 2, "base", 2), new Site(1, 1, 3));
		assertTrue(l.fixes().contains("fit_site"));
		assertEquals(1, count(l.grid(), BuildingRole.DECOR_LAMP), "腕をやめて柱の上に明かり");
		Layout arms = Layouts.STREETLAMP.build(with(Layouts.STREETLAMP, "arms", 2, "post_height", 4), new Site(3, 3, 6));
		assertEquals(2, count(arms.grid(), BuildingRole.DECOR_LAMP_HANGING));
	}

	@Test
	void gazeboAndWatchtowerHaveRooms() {
		Layout gz = Layouts.GAZEBO.build(Layouts.GAZEBO.defaultSpec().defaults(), new Site(9, 9, 10));
		assertEquals(1, gz.rooms().size());
		assertTrue(count(gz.grid(), BuildingRole.FENCE) > 0, "手すり");
		Layout wt = Layouts.WATCHTOWER.build(Layouts.WATCHTOWER.defaultSpec().defaults(), new Site(9, 9, 16));
		assertEquals(5, count(wt.grid(), BuildingRole.LADDER), "台の高さ（5）まではしご");
		Layout st = Layouts.STALL.build(Layouts.STALL.defaultSpec().defaults(), new Site(7, 5, 7));
		assertTrue(count(st.grid(), BuildingRole.AWNING) > 0, "日よけ");
		assertTrue(count(st.grid(), BuildingRole.DECOR_GOODS) > 0, "品物");
	}
}
