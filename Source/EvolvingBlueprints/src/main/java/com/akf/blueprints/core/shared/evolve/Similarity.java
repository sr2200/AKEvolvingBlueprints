package com.akf.blueprints.core.shared.evolve;

import com.akf.blueprints.core.shared.gene.GeneSpec;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.gene.KindSpec;
import java.util.Collection;
import java.util.Set;

/**
 * 2つの案の「違い」＝ 値が違う遺伝子の数。
 * {@code looseGroups} のまとまりは、値の差が {@code looseGap} 以上の時だけ違うと数える（番号の近いものが似ている材料など）。
 * どちらかの案で使わない遺伝子（使う条件 {@link GeneSpec#activeIf()} に合わない）は数えない。
 */
public record Similarity(Set<String> looseGroups, int looseGap) {
	/** どの遺伝子も、値が1でも違えば違うと数える。 */
	public static final Similarity STRICT = new Similarity(Set.of(), 1);

	public Similarity {
		looseGroups = Set.copyOf(looseGroups);
		if (looseGap < 1) throw new IllegalArgumentException("looseGap < 1");
	}

	public int difference(KindSpec kind, Genome a, Genome b) {
		int d = 0;
		for (GeneSpec g : kind.genes()) {
			if (!kind.active(g, a) || !kind.active(g, b)) continue;
			int gap = Math.abs(a.get(g.name(), g.defaultValue()) - b.get(g.name(), g.defaultValue()));
			if (gap >= (looseGroups.contains(g.group()) ? looseGap : 1)) d++;
		}
		return d;
	}

	/** {@code others} のどれとの違いでも一番小さいもの。{@code others} が空なら {@link Integer#MAX_VALUE}。 */
	public int minDifference(KindSpec kind, Genome genome, Collection<Genome> others) {
		int min = Integer.MAX_VALUE;
		for (Genome o : others) min = Math.min(min, difference(kind, genome, o));
		return min;
	}
}
