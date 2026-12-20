package com.akf.blueprints.core.village;

import com.akf.blueprints.core.shared.evolve.Crossover;
import com.akf.blueprints.core.shared.evolve.Mutation;
import com.akf.blueprints.core.shared.evolve.Similarity;
import com.akf.blueprints.core.shared.gene.Genome;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.random.RandomGenerator;

/** 村づくりの並べ方の案を作る（R122）：最初の案はでたらめ、次の世代は選んだ案（1つか2つ）から。選んだ案のうち1つ目はそのまま残す。 */
public final class VillageEvolver {
	/** 1つの世代の案の数。 */
	public static final int COUNT = 9;
	/** 案どうしの違いの最小（値の違う遺伝子の数）。 */
	static final int MIN_DIFFERENCE = 2;
	private static final int TRIES = 40;

	private VillageEvolver() {
	}

	/** 最初の世代。 */
	public static List<Genome> first(RandomGenerator random) {
		List<Genome> out = new ArrayList<>();
		for (int i = 0; i < COUNT; i++) {
			Genome g = VillageGenes.SPEC.random(random);
			for (int t = 0; t < TRIES && !out.isEmpty() && Similarity.STRICT.minDifference(VillageGenes.SPEC, g, out) < MIN_DIFFERENCE; t++) {
				g = VillageGenes.SPEC.random(random);
			}
			out.add(g);
		}
		return out;
	}

	/** 次の世代（{@code parents} が空なら最初の世代と同じ）。 */
	public static List<Genome> next(List<Genome> parents, RandomGenerator random) {
		if (parents.isEmpty()) return first(random);
		Mutation mutation = new Mutation();
		List<Genome> out = new ArrayList<>();
		out.add(parents.getFirst());
		while (out.size() < COUNT) {
			Genome g = null;
			for (int t = 0; t < TRIES; t++) {
				Genome base = parents.size() >= 2 && random.nextBoolean()
						? Crossover.cross(VillageGenes.SPEC, parents.get(0), parents.get(1), Set.of(), random)
						: parents.get(random.nextInt(parents.size()));
				g = mutation.mutate(VillageGenes.SPEC, base, parents.size() >= 2 ? Mutation.SMALL : Mutation.NORMAL, Set.of(), random);
				if (Similarity.STRICT.minDifference(VillageGenes.SPEC, g, out) >= MIN_DIFFERENCE) break;
			}
			out.add(g);
		}
		return out;
	}
}
