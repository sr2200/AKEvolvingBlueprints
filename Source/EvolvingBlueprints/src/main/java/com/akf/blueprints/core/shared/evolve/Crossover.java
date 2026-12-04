package com.akf.blueprints.core.shared.evolve;

import com.akf.blueprints.core.shared.gene.GeneSpec;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.gene.KindSpec;
import java.util.Set;
import java.util.random.RandomGenerator;

/**
 * 交叉：まとまりごとに、半々でどちらの親から受け継ぐかを決める。まとまりの中はばらばらにしない。
 * 止めたまとまりは1つ目の親のものを使う。
 */
public final class Crossover {
	private Crossover() {
	}

	/** 掛け合わせられるか（同じ種類どうしだけ）。 */
	public static boolean canCross(KindSpec a, KindSpec b) {
		return a.id().equals(b.id());
	}

	/** 2つの親（同じ種類）を掛け合わせた子。1つ目の親を元に、選んだまとまりだけ2つ目の親の値にする。 */
	public static Genome cross(KindSpec kind, Genome a, Genome b, Set<String> locked, RandomGenerator random) {
		Genome out = a;
		for (String group : kind.groups()) {
			if (locked.contains(group) || random.nextBoolean()) continue;
			for (GeneSpec g : kind.genesIn(group)) out = out.with(g.name(), b.get(g.name(), g.defaultValue()));
		}
		return out;
	}
}
