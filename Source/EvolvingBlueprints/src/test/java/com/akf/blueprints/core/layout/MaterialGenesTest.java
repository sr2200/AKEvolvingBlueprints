package com.akf.blueprints.core.layout;

import static org.junit.jupiter.api.Assertions.*;

import com.akf.blueprints.core.shared.gene.GeneSpec;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.gene.KindSpec;
import java.util.Map;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

/** T10：材料の遺伝子の範囲が、材料の組の候補の数になる（design.md 2.5）。 */
class MaterialGenesTest {
	private static final Map<String, Integer> COUNTS = Map.of("wall", 6, "frame", 4, "roof_mat", 1, "floor", 3, "glass", 5);

	@Test
	void onlyMaterialGenesChange() {
		KindSpec kind = Layouts.COTTAGE.defaultSpec();
		KindSpec spec = MaterialGenes.specFor(kind, name -> COUNTS.getOrDefault(name, 0));
		assertEquals(kind.id(), spec.id());
		assertEquals(kind.genes().stream().map(GeneSpec::name).toList(), spec.genes().stream().map(GeneSpec::name).toList());
		for (GeneSpec g : kind.genes()) {
			GeneSpec s = spec.gene(g.name()).orElseThrow();
			if (!g.group().equals(MaterialGenes.GROUP) || MaterialGenes.COLOR_GENES.contains(g.name())) { // 色の範囲は変えない（R63）
				assertEquals(g, s);
				continue;
			}
			int count = Math.max(1, COUNTS.getOrDefault(g.name(), 0));
			assertEquals(0, s.min(), g.name());
			assertEquals(count - 1, s.max(), g.name());
			assertTrue(s.contains(s.defaultValue()), g.name());
		}
		assertEquals(0, spec.gene("accent").orElseThrow().max(), "a missing role counts as one candidate");
	}

	@Test
	void wildCandidatesStayInsideThePalette() {
		KindSpec spec = MaterialGenes.specFor(Layouts.TOWER.defaultSpec(), name -> COUNTS.getOrDefault(name, 0));
		SplittableRandom random = new SplittableRandom(3);
		for (int i = 0; i < 500; i++) {
			Genome g = spec.random(random);
			for (Map.Entry<String, Integer> e : COUNTS.entrySet()) assertTrue(g.get(e.getKey(), 0) < e.getValue(), e.getKey());
		}
		// 読み直しで範囲に収める（見本は収めない）
		Genome outside = spec.defaults().with("wall", 9);
		assertEquals(5, spec.normalize(outside, false).get("wall", -1));
		assertEquals(9, spec.normalize(outside, true).get("wall", -1));
	}
}
