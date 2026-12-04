package com.akf.blueprints.core.shared;

import static org.junit.jupiter.api.Assertions.*;

import com.akf.blueprints.core.shared.evolve.Crossover;
import com.akf.blueprints.core.shared.evolve.Similarity;
import com.akf.blueprints.core.shared.gene.GeneSpec;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.gene.KindSpec;
import java.util.List;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

/** T8：交叉（R4・R6）と、似すぎの判定の数え方（R10）。 */
class CrossoverTest {
	static final KindSpec SPEC = MutationTest.SPEC;

	/** 全部の遺伝子が、もう一方と違う値の2つの親。 */
	static Genome parent(boolean high) {
		TreeMap<String, Integer> m = new TreeMap<>();
		for (GeneSpec g : SPEC.genes()) m.put(g.name(), high ? g.max() : g.min());
		return Genome.of(m);
	}

	static final Genome A = parent(false);
	static final Genome B = parent(true);

	/** まとまりの中の遺伝子が、全部 A か全部 B か。A なら true。 */
	static boolean fromA(Genome child, String group) {
		boolean a = true, b = true;
		for (GeneSpec g : SPEC.genesIn(group)) {
			int v = child.get(g.name(), -99);
			if (g.min() == g.max()) continue;
			a &= v == A.get(g.name(), 0);
			b &= v == B.get(g.name(), 0);
		}
		assertTrue(a ^ b, group + " is mixed: " + child);
		return a;
	}

	@Test
	void groupsAreInheritedWhole() {
		SplittableRandom r = new SplittableRandom(1);
		int[] fromA = new int[SPEC.groups().size()];
		int runs = 4000;
		for (int i = 0; i < runs; i++) {
			Genome child = Crossover.cross(SPEC, A, B, Set.of(), r);
			for (int j = 0; j < fromA.length; j++) if (fromA(child, SPEC.groups().get(j))) fromA[j]++;
		}
		// どのまとまりも、ほぼ半々でどちらかの親から
		for (int n : fromA) assertTrue(n > runs * 0.4 && n < runs * 0.6, "fromA=" + n);
	}

	@Test
	void lockedGroupsComeFromTheFirstParent() {
		SplittableRandom r = new SplittableRandom(2);
		for (int i = 0; i < 1000; i++) {
			Genome child = Crossover.cross(SPEC, A, B, Set.of("shape", "mats"), r);
			assertTrue(fromA(child, "shape"));
			assertTrue(fromA(child, "mats"));
		}
	}

	@Test
	void differentKindsCannotCross() {
		KindSpec other = new KindSpec("other", SPEC.genes());
		assertFalse(Crossover.canCross(SPEC, other));
		assertTrue(Crossover.canCross(SPEC, new KindSpec("test", List.of(GeneSpec.of("x", "g", 0, 1, 0)))));
	}

	@Test
	void differenceCountsGenesAndLooseGroupsNeedABiggerGap() {
		Genome g = SPEC.defaults();
		Similarity s = new Similarity(Set.of("mats"), 2);
		assertEquals(0, s.difference(SPEC, g, g));
		assertEquals(1, s.difference(SPEC, g, g.with("width", 8)));
		assertEquals(0, s.difference(SPEC, g, g.with("wall", 1)), "材料は番号の差が 1 なら同じと数える");
		assertEquals(1, s.difference(SPEC, g, g.with("wall", 2)));
		assertEquals(1, Similarity.STRICT.difference(SPEC, g, g.with("wall", 1)));
		assertEquals(1, s.minDifference(SPEC, g, List.of(g.with("width", 8), g.with("width", 9).with("depth", 9))));
		assertEquals(Integer.MAX_VALUE, s.minDifference(SPEC, g, List.of()));
	}
}
