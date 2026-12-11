package com.akf.blueprints.core.shared;

import static org.junit.jupiter.api.Assertions.*;

import com.akf.blueprints.core.shared.evolve.Mutation;
import com.akf.blueprints.core.shared.evolve.Preference;
import com.akf.blueprints.core.shared.gene.GeneSpec;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.gene.KindSpec;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

/** T71：効き目（R77）。T73：好みの記録（R79、design.md 2.20）。 */
class PreferenceTest {
	static final KindSpec SPEC = new KindSpec("test", List.of(
			GeneSpec.of("width", "shape", 5, 13, 7).withImpact(GeneSpec.IMPACT_LARGE),
			GeneSpec.of("sill", "shape", 1, 3, 1).withImpact(GeneSpec.IMPACT_SMALL),
			new GeneSpec("roof_shape", "roof", 0, 4, 0, true),
			GeneSpec.of("pitch", "roof", 1, 3, 1),
			GeneSpec.of("wing_count", "wing", 0, 2, 0),
			GeneSpec.of("wing_side", "wing", 0, 2, 0).withActiveIf(new GeneSpec.ActiveIf("wing_count", 1))));

	static Genome genome(int width, int sill, int roof, int pitch) {
		return Genome.of(Map.of("width", width, "sill", sill, "roof_shape", roof, "pitch", pitch, "wing_count", 0, "wing_side", 0));
	}

	static final Genome PARENT = genome(7, 1, 0, 1);

	@Test
	void groupWeightGrowsWithAnyRatingAndShrinksWithZero() {
		Preference p = Preference.EMPTY.learn(SPEC, List.of(
				new Preference.Rated(PARENT, genome(9, 1, 0, 1), 2, "shape"),
				new Preference.Rated(PARENT, genome(7, 1, 2, 1), -2, "roof"),
				new Preference.Rated(PARENT, genome(7, 1, 0, 1), 0, "wing")));
		// ＋でも−でも、評価を付けたまとまりは重くなる（「ここは気にしている」。2026-12-07 に直した）
		assertTrue(p.groupWeight("shape") > 1);
		assertTrue(p.groupWeight("roof") > 1);
		assertTrue(p.groupWeight("wing") < 1);
		assertEquals(1, p.groupWeight("none"));
	}

	@Test
	void directionFollowsSignOfRating() {
		Preference p = Preference.EMPTY.learn(SPEC, List.of(
				new Preference.Rated(PARENT, genome(9, 1, 0, 1), 2, "shape"),
				new Preference.Rated(PARENT, genome(7, 1, 0, 3), -1, "roof")));
		assertTrue(p.upChance("width") > 0.5, "wider was liked");
		assertTrue(p.upChance("pitch") < 0.5, "steeper was disliked");
		assertEquals(0.5, p.upChance("sill"));
		// 上と下に収める
		Preference many = p;
		for (int i = 0; i < 20; i++) many = many.learn(SPEC, List.of(new Preference.Rated(PARENT, genome(13, 1, 0, 1), 2, "shape")));
		assertEquals(0.8, many.upChance("width"), 1e-9);
	}

	@Test
	void swapValuesAreWeightedAndMinusTwoBans() {
		Preference p = Preference.EMPTY.learn(SPEC, List.of(
				new Preference.Rated(PARENT, genome(7, 1, 3, 1), 2, "roof"),
				new Preference.Rated(PARENT, genome(7, 1, 2, 1), -2, "roof")));
		assertTrue(p.valueWeight("roof_shape", 3) > 1);
		assertEquals(0, p.valueWeight("roof_shape", 2), "banned");
		assertEquals(1, p.valueWeight("roof_shape", 1));
		// 3世代たつと出せる
		Preference later = p;
		for (int i = 0; i < 3; i++) later = later.learn(SPEC, List.of());
		assertTrue(later.valueWeight("roof_shape", 2) > 0);
		// 変えた時も、しばらく出さない値は選ばない
		GeneSpec roof = SPEC.gene("roof_shape").orElseThrow();
		SplittableRandom r = new SplittableRandom(3);
		for (int i = 0; i < 500; i++) assertNotEquals(2, roof.pickOther(0, r, v -> p.valueWeight("roof_shape", v)));
	}

	@Test
	void decaysHalvesAndCountsDryGenerations() {
		Preference p = Preference.EMPTY.learn(SPEC, List.of(new Preference.Rated(PARENT, genome(9, 1, 0, 1), 2, "shape")));
		assertEquals(0, p.dry());
		Preference decayed = p.learn(SPEC, List.of(new Preference.Rated(PARENT, genome(5, 1, 0, 1), -1, null)));
		assertEquals(p.groups().get("shape") * Preference.DECAY, decayed.groups().get("shape"), 1e-9);
		assertEquals(1, decayed.dry(), "no plus this generation");
		assertEquals(2, decayed.learn(SPEC, List.of()).dry());
		assertEquals(p.groups().get("shape") / 2, p.halved().groups().get("shape"), 1e-9);
		// 親が無い案（掛け合わせ・野生）は、遺伝子を覚えない
		Preference none = Preference.EMPTY.learn(SPEC, List.of(new Preference.Rated(null, genome(9, 1, 0, 1), 2, null)));
		assertTrue(none.directions().isEmpty());
		// 使っていない遺伝子は覚えない
		Genome side = Genome.of(Map.of("width", 7, "sill", 1, "roof_shape", 0, "pitch", 1, "wing_count", 0, "wing_side", 2));
		assertTrue(Preference.EMPTY.learn(SPEC, List.of(new Preference.Rated(PARENT, side, 2, null))).directions().isEmpty());
	}

	@Test
	void parentWeightDoublesPerPoint() {
		assertEquals(1, Preference.parentWeight(1));
		assertEquals(2, Preference.parentWeight(2));
	}

	@Test
	void mutationInGroupChangesOnlyThatGroupAndFollowsBias() {
		Mutation m = new Mutation();
		SplittableRandom r = new SplittableRandom(8);
		Preference up = Preference.EMPTY;
		for (int i = 0; i < 5; i++) up = up.learn(SPEC, List.of(new Preference.Rated(PARENT, genome(9, 1, 0, 1), 2, "shape")));
		int wider = 0;
		int changed = 0;
		for (int i = 0; i < 500; i++) {
			Genome g = m.mutate(SPEC, PARENT, "shape", new Mutation.Strength(1, 1, 0, 1, 1, false, 1), Set.of(), up, r);
			assertEquals(PARENT.get("roof_shape", 0), g.get("roof_shape", 0));
			assertEquals(PARENT.get("pitch", 0), g.get("pitch", 0));
			assertEquals(PARENT.get("wing_side", 0), g.get("wing_side", 0));
			if (g.get("width", 0) != PARENT.get("width", 0)) {
				changed++;
				if (g.get("width", 0) > PARENT.get("width", 0)) wider++;
			}
		}
		// 効き目：大（3）の幅は、小（1）の窓台の約 3倍選ばれる
		assertTrue(changed > 300, "width chosen " + changed);
		assertTrue(wider > changed * 0.65, "wider " + wider + " of " + changed);
	}

	@Test
	void inactiveGenesAreNotMutated() {
		Mutation m = new Mutation();
		SplittableRandom r = new SplittableRandom(9);
		for (int i = 0; i < 300; i++) {
			Genome g = m.mutate(SPEC, PARENT, "wing", new Mutation.Strength(1, 1, 0, 1, 1, false, 1), Set.of(), Mutation.Bias.NONE, r);
			assertEquals(0, g.get("wing_side", 0), "wing_side is not used without wings");
		}
	}
}
