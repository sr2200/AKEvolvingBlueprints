package com.akf.blueprints.core.layout;

import static org.junit.jupiter.api.Assertions.*;

import com.akf.blueprints.core.shared.fix.Problem;
import com.akf.blueprints.core.shared.gene.GeneSpec;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.gene.KindSpec;
import java.util.List;
import java.util.SplittableRandom;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

/** T4：乱数の遺伝子をたくさん組み立てて、確かめ（敷地・浮き・歩ける・屋根）がすべて通る（R11）。 */
class LayoutChecksTest {
	static final int COUNT = 10_000;

	/** 範囲の中から選ぶ。8回に1回は、範囲の外（見本の設計図のような珍しい値）も混ぜる。 */
	static Genome randomGenome(KindSpec spec, SplittableRandom r) {
		TreeMap<String, Integer> m = new TreeMap<>();
		boolean wild = r.nextInt(8) == 0;
		for (GeneSpec g : spec.genes()) {
			int lo = wild ? g.min() - 2 : g.min(), hi = wild ? g.max() + 3 : g.max();
			m.put(g.name(), r.nextInt(lo, hi + 1));
		}
		return Genome.of(m);
	}

	static Site randomSite(SplittableRandom r) {
		// 8回に1回は、同梱の種類の max_site（31×31×64）までの大きい敷地（T39）
		if (r.nextInt(8) == 0) return new Site(r.nextInt(Site.DEFAULT_MIN.width(), 32), r.nextInt(Site.DEFAULT_MIN.depth(), 32), r.nextInt(Site.DEFAULT_MIN.height(), 65));
		return new Site(r.nextInt(Site.DEFAULT_MIN.width(), 16), r.nextInt(Site.DEFAULT_MIN.depth(), 16), r.nextInt(Site.DEFAULT_MIN.height(), 31));
	}

	/** {@link #randomSite} を、種類の最小の敷地（min_site）より小さくしない（ゲームの中でも、机とコマンドが min_site に収める）。 */
	static Site randomSite(LayoutBuilder b, SplittableRandom r) {
		Site s = randomSite(r), min = b.minSite();
		return new Site(Math.max(min.width(), s.width()), Math.max(min.depth(), s.depth()), Math.max(min.height(), s.height()));
	}

	static void checkMany(LayoutBuilder builder, long seed) {
		SplittableRandom r = new SplittableRandom(seed);
		for (int i = 0; i < COUNT; i++) {
			Genome genome = randomGenome(builder.defaultSpec(), r);
			Site site = randomSite(r);
			Layout layout = builder.build(genome, site);
			List<Problem> problems = BuildingChecks.of(layout).check(layout.grid());
			if (!problems.isEmpty()) fail("#" + i + " " + site + " " + genome + " fixes=" + layout.fixes() + "\n" + problems + "\n" + GridDump.dump(layout.grid()));
		}
	}

	@Test
	void everyCottagePassesTheChecks() {
		checkMany(Layouts.COTTAGE, 15);
	}

	/** T40：直した後の小屋で、同じ壁の窓の列が、どの2つの階でもそろう（R43）。 */
	@Test
	void everyCottageKeepsWindowColumns() {
		SplittableRandom r = new SplittableRandom(43);
		for (int i = 0; i < COUNT; i++) {
			Genome genome = randomGenome(Layouts.COTTAGE.defaultSpec(), r);
			Site site = randomSite(r);
			HousePlan p = Layouts.COTTAGE.plan(genome, site, MaterialLookup.NONE, new java.util.ArrayList<>());
			List<Problem> problems = BuildingChecks.house().check(p);
			if (!problems.isEmpty()) fail("#" + i + " " + site + " " + genome + "\n" + problems);
		}
	}

	@Test
	void everyTowerPassesTheChecks() {
		checkMany(Layouts.TOWER, 19);
	}

	@Test
	void defaultsBuildWithoutFixes() {
		for (LayoutBuilder b : Layouts.all()) {
			Layout l = b.build(b.defaultSpec().defaults(), new Site(15, 15, 30));
			assertTrue(BuildingChecks.of(l).passes(l.grid()), b.id());
		}
	}
}
