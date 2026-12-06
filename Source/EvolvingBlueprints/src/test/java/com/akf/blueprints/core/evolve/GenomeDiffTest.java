package com.akf.blueprints.core.evolve;

import static org.junit.jupiter.api.Assertions.*;

import com.akf.blueprints.core.evolve.GenomeDiff.Change;
import com.akf.blueprints.core.shared.gene.GeneSpec;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.gene.KindSpec;
import java.util.List;
import org.junit.jupiter.api.Test;

/** T34：案の説明の違いの計算（R35、design.md 2.12）。 */
class GenomeDiffTest {
	static final KindSpec KIND = new KindSpec("t", List.of(
			GeneSpec.of("width", "shape", 5, 13, 7),
			new GeneSpec("plan", "shape", 0, 2, 0, true),
			GeneSpec.of("roof_pitch", "roof", 1, 3, 1),
			new GeneSpec("roof_shape", "roof", 0, 4, 0, true),
			GeneSpec.of("lights", "decoration", 0, 1, 0),
			GeneSpec.of("wall", "materials", 0, 7, 0),
			GeneSpec.of("door_pos", "openings", 0, 2, 0)));

	@Test
	void sameGenomesHaveNoDifference() {
		assertTrue(GenomeDiff.diff(KIND, KIND.defaults(), KIND.defaults()).isEmpty());
	}

	@Test
	void changesAreSortedByGroupThenSwapFirst() {
		Genome a = KIND.defaults();
		Genome b = a.with("width", 9).with("plan", 2).with("roof_pitch", 2).with("roof_shape", 1).with("lights", 1).with("wall", 1).with("door_pos", 1)
				.with("unknown", 5);
		List<Change> d = GenomeDiff.diff(KIND, a, b);
		assertEquals(List.of("plan", "width", "roof_shape", "roof_pitch", "wall", "door_pos", "lights"), d.stream().map(Change::gene).toList(),
				"形 → 屋根 → 材料 → 窓と扉 → 飾り、同じまとまりでは入れ替えが先。知らない遺伝子は捨てる");
		Change width = d.get(1);
		assertEquals(7, width.before());
		assertEquals(9, width.after());
		assertTrue(width.up());
		assertEquals(1, d.get(4).after(), "材料は番号の差が 1 でも出す");
		assertEquals(2, d.get(6).range(), "あり／なしの遺伝子");
		assertEquals(3, GenomeDiff.top(d, c -> true, GenomeDiff.LIMIT).size(), "3つまで");
		assertEquals(List.of("width", "roof_pitch", "wall"), GenomeDiff.top(d, c -> !c.swap(), 3).stream().map(Change::gene).toList(), "見えない違いは飛ばす");
	}

	@Test
	void originsAreRemembered() {
		NextGeneration next = new NextGeneration(new NextGeneration.Settings(4, 0.0, 2, 20));
		java.util.SplittableRandom r = new java.util.SplittableRandom(35);
		Generation first = next.first(KIND, r);
		assertEquals(List.of(Origin.WILD, Origin.WILD, Origin.WILD, Origin.WILD), first.origins());
		Generation one = ((NextGeneration.Result.Made) next.select(List.of(first.get(1)), com.akf.blueprints.core.evolve.Change.NORMAL, java.util.Set.of(), r)).generation();
		assertEquals(List.of(Origin.KEPT, Origin.MUTATED, Origin.MUTATED, Origin.MUTATED), one.origins());
		Generation two = ((NextGeneration.Result.Made) next.select(List.of(first.get(1), first.get(2)), com.akf.blueprints.core.evolve.Change.NORMAL, java.util.Set.of(), r)).generation();
		assertEquals(List.of(Origin.CROSSED, Origin.CROSSED, Origin.MUTATED, Origin.MUTATED_SECOND), two.origins());
		Generation rejected = ((NextGeneration.Result.Made) next.reject(one, java.util.Set.of(), r)).generation();
		assertEquals(List.of(Origin.MUTATED, Origin.MUTATED, Origin.MUTATED, Origin.MUTATED), rejected.origins());
		assertEquals(List.of(Origin.UNKNOWN, Origin.UNKNOWN), new Generation(List.of(first.get(0), first.get(1)), null, -1).origins(), "分からない");
		assertEquals(Origin.UNKNOWN, Origin.byId("something"));
	}

	/** T50：使う条件に合わない遺伝子は、案の説明に出さない（段階11）。 */
	@Test
	void inactiveGenesAreNotDescribed() {
		KindSpec spec = new KindSpec("a", List.of(
				GeneSpec.of("attach_kind", "attachment", 0, 3, 0),
				GeneSpec.of("attach_size", "attachment", 0, 2, 0).withActiveIf(new GeneSpec.ActiveIf("attach_kind", 1))));
		Genome off = spec.defaults();
		assertTrue(GenomeDiff.diff(spec, off, off.with("attach_size", 2)).isEmpty());
		assertEquals(List.of("attach_kind"), GenomeDiff.diff(spec, off, off.with("attach_kind", 1).with("attach_size", 2)).stream().map(Change::gene).toList());
		Genome on = off.with("attach_kind", 1);
		assertEquals(List.of("attach_size"), GenomeDiff.diff(spec, on, on.with("attach_size", 2)).stream().map(Change::gene).toList());
	}
}
