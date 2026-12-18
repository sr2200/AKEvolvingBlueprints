package com.akf.blueprints.core.shared;

import static org.junit.jupiter.api.Assertions.*;

import com.akf.blueprints.core.shared.gene.GeneSpec;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.gene.KindSpec;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

/** 遺伝子・種類ごとの遺伝子の一覧。 */
class GeneTest {
	static final KindSpec SPEC = new KindSpec("test", List.of(
			GeneSpec.of("width", "shape", 5, 13, 7),
			GeneSpec.of("floors", "shape", 1, 3, 1),
			new GeneSpec("roof_shape", "roof", 0, 4, 0, true)));

	@Test
	void genomeIsAnImmutableNameToValueMap() {
		Genome a = Genome.of(Map.of("width", 9));
		Genome b = a.with("floors", 2);
		assertEquals(9, b.get("width", 0));
		assertEquals(2, b.get("floors", 0));
		assertFalse(a.has("floors"));
		assertEquals(-1, a.get("floors", -1));
		assertEquals(a, b.without("floors"));
		assertThrows(UnsupportedOperationException.class, () -> b.values().put("x", 1));
	}

	/** T42：出やすさ（R45）。自由に選ぶ時は重みどおりの割合、0 は選ばれない。 */
	@Test
	void weightsShapeFreePicks() {
		GeneSpec g = new GeneSpec("eaves", "roof", 0, 3, 1, false, List.of(0, 1, 3));
		SplittableRandom r = new SplittableRandom(45);
		int[] n = new int[4];
		for (int i = 0; i < 70_000; i++) n[g.pick(r)]++;
		assertEquals(0, n[0], "0 は選ばれない");
		assertEquals(10_000, n[1], 600);
		assertEquals(30_000, n[2], 900);
		assertEquals(30_000, n[3], 900, "短い並びは最後の数");
		int[] o = new int[4];
		for (int i = 0; i < 40_000; i++) o[g.pickOther(2, r)]++;
		assertEquals(0, o[0]);
		assertEquals(0, o[2], "今の値は選ばない");
		assertEquals(10_000, o[1], 600);
		assertEquals(30_000, o[3], 900);
		assertTrue(g.weight(g.pickOther(9, r)) > 0, "範囲の外なら範囲の中から");
		assertThrows(IllegalArgumentException.class, () -> new GeneSpec("x", "g", 0, 2, 0, false, List.of(0, 0)));
		assertThrows(IllegalArgumentException.class, () -> new GeneSpec("x", "g", 0, 2, 0, false, List.of(1, -1)));
		// 範囲を狭めて重み 0 の値だけ残っても選べる
		GeneSpec narrow = g.withRange(0, 0, 0);
		assertEquals(0, narrow.pick(r));
		assertEquals(List.of(0, 1, 3), g.withRange(0, 2, 1).weights(), "上だけ狭めれば重みはそのまま");
		assertEquals(g.weights(), new KindSpec("t", List.of(g)).withMax(Map.of("eaves", 2)).gene("eaves").orElseThrow().weights());
	}

	@Test
	void groupsKeepTheirFirstOrder() {
		assertEquals(List.of("shape", "roof"), SPEC.groups());
		assertEquals(2, SPEC.genesIn("shape").size());
		assertTrue(SPEC.gene("roof_shape").orElseThrow().swap());
	}

	@Test
	void specRejectsBadGenes() {
		assertThrows(IllegalArgumentException.class, () -> GeneSpec.of("a", "g", 3, 1, 2));
		assertThrows(IllegalArgumentException.class, () -> GeneSpec.of("a", "g", 0, 3, 5));
		assertThrows(IllegalArgumentException.class, () -> new KindSpec("k", List.of(GeneSpec.of("a", "g", 0, 1, 0), GeneSpec.of("a", "h", 0, 1, 0))));
	}

	@Test
	void normalizeDropsUnknownFillsMissingAndClamps() {
		Genome old = Genome.of(Map.of("width", 40, "removed_gene", 3));
		Genome n = SPEC.normalize(old, false);
		assertEquals(Map.of("width", 13, "floors", 1, "roof_shape", 0), n.values());
		assertEquals(40, SPEC.normalize(old, true).get("width", 0), "見本の設計図は範囲の外の値を残す");
	}

	@Test
	void randomStaysInRangeAndDependsOnlyOnTheSeed() {
		SplittableRandom r = new SplittableRandom(1);
		for (int i = 0; i < 1000; i++) {
			Genome g = SPEC.random(r);
			for (GeneSpec s : SPEC.genes()) assertTrue(s.contains(g.get(s.name(), -99)));
		}
		assertEquals(SPEC.random(new SplittableRandom(7)), SPEC.random(new SplittableRandom(7)));
	}

	@Test
	void withMaxNarrowsOnlyTheNamedGenes() {
		// T39：範囲の上を狭める。下より小さくせず、元の上より大きくしない。既定の値も収める
		KindSpec s = SPEC.withMax(Map.of("width", 9, "floors", 99, "roof_shape", -5));
		assertEquals(SPEC.id(), s.id());
		GeneSpec w = s.gene("width").orElseThrow();
		assertEquals(SPEC.gene("width").orElseThrow().min(), w.min());
		assertEquals(9, w.max());
		assertEquals(SPEC.gene("floors").orElseThrow(), s.gene("floors").orElseThrow());
		GeneSpec roof = s.gene("roof_shape").orElseThrow();
		assertEquals(roof.min(), roof.max());
		assertTrue(roof.swap());
		assertSame(SPEC, SPEC.withMax(Map.of()));
	}

	/** T104：範囲を狭める（R107）。出やすさは値ごとに残し、重ならない範囲は近い端の値1つにする。 */
	@Test
	void withRangesNarrowsAndKeepsWeights() {
		KindSpec spec = new KindSpec("k", List.of(new GeneSpec("floors", "shape", 1, 4, 1, false, List.of(5, 3, 2, 1)), GeneSpec.of("width", "shape", 5, 15, 7)));
		KindSpec two = spec.withRanges(Map.of("floors", new int[] {2, 3}));
		GeneSpec f = two.gene("floors").orElseThrow();
		assertEquals(2, f.min());
		assertEquals(3, f.max());
		assertEquals(3, f.weight(2), "出やすさは値ごとに残す");
		assertEquals(2, f.weight(3));
		assertEquals(2, f.defaultValue(), "既定は範囲に収める");
		assertEquals(4, spec.withRanges(Map.of("floors", new int[] {6, 7})).gene("floors").orElseThrow().min(), "上より上なら上の値1つ");
		assertEquals(4, spec.withRanges(Map.of("floors", new int[] {6, 7})).gene("floors").orElseThrow().max());
		assertEquals(1, spec.withRanges(Map.of("floors", new int[] {-3, 0})).gene("floors").orElseThrow().max(), "下より下なら下の値1つ");
		assertSame(spec.gene("width").orElseThrow(), spec.withRanges(Map.of("floors", new int[] {2, 2})).gene("width").orElseThrow(), "無い遺伝子はそのまま");
		assertSame(spec, spec.withRanges(Map.of()));
		SplittableRandom r = new SplittableRandom(1);
		for (int i = 0; i < 100; i++) assertTrue(f.pick(r) >= 2 && f.pick(r) <= 3);
	}
}
