package com.akf.blueprints.core.shared;

import static org.junit.jupiter.api.Assertions.*;

import com.akf.blueprints.core.shared.evolve.Mutation;
import com.akf.blueprints.core.shared.gene.GeneSpec;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.gene.KindSpec;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

/** T7：突然変異（R5・R6）。 */
class MutationTest {
	static final KindSpec SPEC = new KindSpec("test", List.of(
			GeneSpec.of("width", "shape", 5, 13, 7),
			GeneSpec.of("depth", "shape", 5, 13, 7),
			GeneSpec.of("floors", "shape", 1, 3, 1),
			GeneSpec.of("fixed", "shape", 2, 2, 2),
			new GeneSpec("roof_shape", "roof", 0, 4, 0, true),
			GeneSpec.of("roof_pitch", "roof", 1, 3, 1),
			GeneSpec.of("door_pos", "openings", 0, 2, 0),
			GeneSpec.of("window_gap", "openings", 2, 4, 3),
			GeneSpec.of("wall", "mats", 0, 7, 0),
			GeneSpec.of("roof_mat", "mats", 0, 7, 0)));
	static final Mutation MUTATION = new Mutation(Set.of("mats"), 1, 2);
	static final int RUNS = 5000;

	static int changed(Genome a, Genome b) {
		int n = 0;
		for (GeneSpec g : SPEC.genes()) if (a.get(g.name(), 0) != b.get(g.name(), 0)) n++;
		return n;
	}

	/** 幅で変えた遺伝子が、決まった幅の中で動いているか。 */
	static void assertSteps(Genome before, Genome after, int maxStep) {
		for (GeneSpec g : SPEC.genes()) {
			int d = Math.abs(before.get(g.name(), 0) - after.get(g.name(), 0));
			if (g.swap()) continue;
			int limit = g.group().equals("mats") ? 2 : maxStep;
			assertTrue(d <= limit, g.name() + " moved " + d);
		}
	}

	static void assertInRange(Genome g) {
		for (GeneSpec s : SPEC.genes()) assertTrue(s.contains(g.get(s.name(), -99)), s.name() + "=" + g.get(s.name(), -99));
	}

	@Test
	void smallChangesOneOrTwoGenesByOne() {
		SplittableRandom r = new SplittableRandom(3);
		for (int i = 0; i < RUNS; i++) {
			Genome g = SPEC.random(r);
			Genome m = MUTATION.mutate(SPEC, g, Mutation.SMALL, Set.of(), r);
			int n = changed(g, m);
			assertTrue(n >= 1 && n <= 2, "changed " + n);
			assertSteps(g, m, 1);
			assertInRange(m);
		}
	}

	@Test
	void normalChangesThreeOrFourGenesByUpToTwo() {
		SplittableRandom r = new SplittableRandom(4);
		for (int i = 0; i < RUNS; i++) {
			Genome g = SPEC.random(r);
			Genome m = MUTATION.mutate(SPEC, g, Mutation.NORMAL, Set.of(), r);
			int n = changed(g, m);
			assertTrue(n >= 3 && n <= 4, "changed " + n);
			assertSteps(g, m, 2);
			assertInRange(m);
		}
	}

	@Test
	void largeChangesFortyPercentOfTheSelectableGenes() {
		// 選べる遺伝子は fixed（値が1つだけ）を除いた 9つ → 4割で 4つ
		assertEquals(9, Mutation.selectable(SPEC, Set.of()).size());
		SplittableRandom r = new SplittableRandom(5);
		for (int i = 0; i < RUNS; i++) {
			Genome g = SPEC.random(r);
			Genome m = MUTATION.mutate(SPEC, g, Mutation.LARGE, Set.of(), r);
			assertEquals(4, changed(g, m));
			assertInRange(m);
		}
		// 止めると選べる遺伝子が減り、数もそれに合わせる（3つ → 1つ。最低 1つ）
		assertEquals(1, Mutation.count(Mutation.LARGE, 3, r));
		assertEquals(1, Mutation.count(Mutation.LARGE, 1, r));
		assertEquals(0, Mutation.count(Mutation.LARGE, 0, r));
	}

	@Test
	void largePicksSwapGenesMoreOften() {
		SplittableRandom r = new SplittableRandom(6);
		int swap = 0, plain = 0;
		Genome g = SPEC.defaults();
		for (int i = 0; i < RUNS; i++) {
			Genome m = MUTATION.mutate(SPEC, g, Mutation.LARGE, Set.of(), r);
			if (m.get("roof_shape", 0) != 0) swap++;
			if (m.get("door_pos", 0) != 0) plain++;
		}
		assertTrue(swap > plain * 3 / 2, "swap=" + swap + " plain=" + plain);
	}

	/** T42：出やすさは「大きく」（自由に選ぶ）で使い、「少し」「ふつう」の幅では使わない（R45）。 */
	@Test
	void weightsAreUsedOnlyForFreePicks() {
		KindSpec one = new KindSpec("w", List.of(new GeneSpec("eaves", "roof", 0, 4, 0, false, List.of(1, 0))));
		Genome g = Genome.of(Map.of("eaves", 2));
		SplittableRandom r = new SplittableRandom(45);
		for (int i = 0; i < 200; i++) {
			assertEquals(0, MUTATION.mutate(one, g, Mutation.LARGE, Set.of(), r).get("eaves", -1), "重み 0 の値は選ばない");
			int small = MUTATION.mutate(one, g, Mutation.SMALL, Set.of(), r).get("eaves", -1);
			assertTrue(small == 1 || small == 3, "幅で動かす時は重みを見ない: " + small);
		}
	}

	@Test
	void lockedGroupsNeverChange() {
		SplittableRandom r = new SplittableRandom(7);
		Set<String> locked = Set.of("shape", "mats");
		for (Mutation.Strength s : List.of(Mutation.SMALL, Mutation.NORMAL, Mutation.LARGE)) {
			for (int i = 0; i < RUNS; i++) {
				Genome g = SPEC.random(r);
				Genome m = MUTATION.mutate(SPEC, g, s, locked, r);
				for (GeneSpec spec : SPEC.genes()) {
					if (locked.contains(spec.group())) assertEquals(g.get(spec.name(), 0), m.get(spec.name(), 0), spec.name());
				}
				assertTrue(changed(g, m) >= 1);
			}
		}
		Set<String> all = Set.copyOf(SPEC.groups());
		assertTrue(Mutation.selectable(SPEC, all).isEmpty());
		Genome g = SPEC.random(r);
		assertEquals(g, MUTATION.mutate(SPEC, g, Mutation.NORMAL, all, r), "全部止めていれば変わらない");
	}

	@Test
	void outOfRangeResultsBounceBack() {
		// 範囲の端から外へ出ると、はね返る
		SplittableRandom r = new SplittableRandom(8);
		for (int i = 0; i < RUNS; i++) {
			Genome g = SPEC.defaults().with("width", 13).with("floors", 3).with("door_pos", 0);
			assertInRange(MUTATION.mutate(SPEC, g, Mutation.NORMAL, Set.of("mats", "roof"), r));
		}
		// 見本の設計図のような範囲の外の値は、変える時に範囲へ戻す
		for (int i = 0; i < RUNS; i++) {
			Genome g = SPEC.defaults().with("width", 40);
			Genome m = MUTATION.mutate(SPEC, g, Mutation.LARGE, Set.of(), r);
			int w = m.get("width", 0);
			assertTrue(w == 40 || SPEC.gene("width").orElseThrow().contains(w));
		}
	}

	@Test
	void sameSeedGivesTheSameResult() {
		Genome g = SPEC.defaults();
		assertEquals(MUTATION.mutate(SPEC, g, Mutation.NORMAL, Set.of(), new SplittableRandom(9)),
				MUTATION.mutate(SPEC, g, Mutation.NORMAL, Set.of(), new SplittableRandom(9)));
	}

	@Test
	void outOfRangeValuesMoveFromTheNearestEnd() {
		// T39：範囲の外の値（狭めた範囲・見本の設計図）を幅で変えると、近い方の端から動く（反対の端へ飛ばない）
		SplittableRandom r = new SplittableRandom(11);
		for (int i = 0; i < RUNS; i++) {
			Genome g = SPEC.defaults().with("width", 40);
			int w = MUTATION.mutate(SPEC, g, Mutation.NORMAL, Set.of("mats", "roof", "openings"), r).get("width", 0);
			assertTrue(w == 40 || w >= 11 && w <= 13, "width=" + w);
		}
	}

	/** T50：使う条件に合わない遺伝子は、突然変異で選ばない（段階11、design.md 2.16）。 */
	@Test
	void inactiveGenesAreNotPicked() {
		KindSpec spec = new KindSpec("a", List.of(
				GeneSpec.of("attach_kind", "attachment", 0, 3, 0),
				GeneSpec.of("attach_size", "attachment", 0, 2, 0).withActiveIf(new GeneSpec.ActiveIf("attach_kind", 1)),
				GeneSpec.of("width", "shape", 5, 13, 7)));
		SplittableRandom r = new SplittableRandom(50);
		Genome off = spec.defaults();
		assertEquals(List.of("attach_kind", "width"), Mutation.selectable(spec, Set.of(), off).stream().map(GeneSpec::name).toList());
		assertEquals(3, Mutation.selectable(spec, Set.of()).size(), "条件を見ない一覧（全部止めたかの判定）は全部");
		for (int i = 0; i < 500; i++) {
			Genome m = MUTATION.mutate(spec, off, Mutation.SMALL, Set.of(), r);
			assertEquals(0, m.get("attach_size", -1), "使わない遺伝子は変えない");
		}
		Genome on = off.with("attach_kind", 2);
		assertEquals(3, Mutation.selectable(spec, Set.of(), on).size());
		// 似すぎの判定：どちらかで使わない遺伝子は数えない
		com.akf.blueprints.core.shared.evolve.Similarity s = com.akf.blueprints.core.shared.evolve.Similarity.STRICT;
		assertEquals(0, s.difference(spec, off, off.with("attach_size", 2)));
		assertEquals(1, s.difference(spec, off, on.with("attach_size", 2)), "付ける物の種類だけ数える");
		assertEquals(1, s.difference(spec, on, on.with("attach_size", 2)));
	}
}
