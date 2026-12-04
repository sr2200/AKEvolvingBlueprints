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
}
