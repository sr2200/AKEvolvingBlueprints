package com.akf.blueprints.core.layout;

import static org.junit.jupiter.api.Assertions.*;

import com.akf.blueprints.core.shared.fix.Problem;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

/** T60：和風の種類（段階12g。R59、design.md 2.17）。乱数の遺伝子と、最小から最大までの敷地で、確かめがすべて通る。 */
class JapaneseKindsTest {
	/** 種類ごとの敷地の最大（同梱のデータの max_site と同じ）。 */
	static final Map<LayoutBuilder, Site> MAX = Map.ofEntries(
			Map.entry(Presets.STOREHOUSE, new Site(15, 15, 20)),
			Map.entry(Presets.MACHIYA, new Site(13, 25, 20)),
			Map.entry(Presets.FARMHOUSE_THATCHED, new Site(21, 17, 20)),
			Map.entry(Presets.INN, new Site(25, 21, 24)),
			Map.entry(Presets.TEMPLE, new Site(31, 31, 24)),
			Map.entry(Presets.SHRINE, new Site(19, 19, 18)),
			Map.entry(Presets.PAGODA, new Site(21, 21, 64)),
			Map.entry(Presets.JAPANESE_CASTLE, new Site(31, 31, 64)),
			Map.entry(Presets.TEA_HOUSE, new Site(11, 11, 12)),
			Map.entry(Layouts.TORII, new Site(15, 5, 14)),
			Map.entry(Layouts.STONE_LANTERN, new Site(5, 5, 9)),
			Map.entry(Presets.BELL_TOWER_JP, new Site(13, 13, 12)));

	/** ほかのタブのテストが足す、種類ごとの敷地の最大。 */
	static final Map<LayoutBuilder, Site> MAX_EXTRA = new java.util.concurrent.ConcurrentHashMap<>();

	static void checkMany(LayoutBuilder b, long seed) {
		SplittableRandom r = new SplittableRandom(seed);
		Site min = b.minSite(), max = MAX.containsKey(b) ? MAX.get(b) : MAX_EXTRA.get(b);
		int count = b instanceof PresetLayout p && p.base() == Layouts.COTTAGE ? LayoutChecksTest.COUNT / 4 : LayoutChecksTest.COUNT;
		for (int i = 0; i < count; i++) {
			Genome genome = LayoutChecksTest.randomGenome(b.defaultSpec(), r);
			Site site = new Site(r.nextInt(min.width(), max.width() + 1), r.nextInt(min.depth(), max.depth() + 1), r.nextInt(min.height(), max.height() + 1));
			Layout layout = b.build(genome, site);
			List<Problem> problems = BuildingChecks.of(layout).check(layout.grid());
			if (!problems.isEmpty()) fail(b.id() + " #" + i + " " + site + " " + genome + " fixes=" + layout.fixes() + "\n" + problems + "\n" + GridDump.dump(layout.grid()));
		}
	}

	@Test
	void everyJapaneseKindPassesTheChecks() {
		long seed = 1300;
		for (LayoutBuilder b : Presets.JAPANESE) checkMany(b, seed++);
	}

	@Test
	void sameGenomeSameGrid() {
		SplittableRandom r = new SplittableRandom(1310);
		for (LayoutBuilder b : Presets.JAPANESE) {
			Genome g = LayoutChecksTest.randomGenome(b.defaultSpec(), r);
			Site site = MAX.get(b);
			assertEquals(b.build(g, site).grid(), b.build(g, site).grid(), b.id());
		}
	}

	static int count(RoleGrid g, BuildingRole role) {
		int[] n = {0};
		g.forEach((x, y, z, c) -> {
			if (c.role() == role) n[0]++;
		});
		return n[0];
	}

	@Test
	void thatchedRoofIsHay() {
		RoleGrid g = Presets.FARMHOUSE_THATCHED.build(Presets.FARMHOUSE_THATCHED.defaultSpec().defaults(), new Site(15, 13, 14)).grid();
		assertTrue(count(g, BuildingRole.HAY) > 20, "干し草の屋根");
		assertEquals(0, count(g, BuildingRole.ROOF) + count(g, BuildingRole.ROOF_EDGE) + count(g, BuildingRole.ROOF_TOP));
	}

	@Test
	void bellHangsInThePavilion() {
		RoleGrid g = Presets.BELL_TOWER_JP.build(Presets.BELL_TOWER_JP.defaultSpec().defaults(), new Site(9, 9, 9)).grid();
		assertEquals(1, count(g, BuildingRole.DECOR_BELL));
		assertEquals(0, count(g, BuildingRole.DECOR_LAMP_HANGING));
	}

	@Test
	void toriiCanBeWalkedThrough() {
		Site site = new Site(11, 3, 9);
		RoleGrid g = Layouts.TORII.build(Layouts.TORII.defaultSpec().defaults(), site).grid();
		int cx = 5, cz = 1;
		assertEquals(BuildingRole.ACCENT, g.role(cx - 2, 1, cz), "左の柱");
		assertEquals(BuildingRole.ACCENT, g.role(cx + 2, 1, cz), "右の柱");
		for (int y = 1; y <= 2; y++) assertTrue(((BuildingRole) g.role(cx, y, cz)).open(), "柱の間を通れる");
		assertTrue(count(g, BuildingRole.ROOF_TOP) > 0, "笠木");
	}

	@Test
	void pagodaHasThreeOrFiveTiers() {
		Genome five = Presets.PAGODA.defaultSpec().defaults().with("tier_count", 1);
		assertEquals(5, Presets.PAGODA.toBase(five).get("tier_count", 0));
		assertEquals(3, Presets.PAGODA.toBase(Presets.PAGODA.defaultSpec().defaults()).get("tier_count", 0));
	}
}
