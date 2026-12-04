package com.akf.blueprints.core.evolve;

import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.gene.KindSpec;
import java.util.Objects;

/** 1つの案：種類と遺伝子。 */
public record Candidate(KindSpec kind, Genome genome) {
	public Candidate {
		Objects.requireNonNull(kind, "kind");
		Objects.requireNonNull(genome, "genome");
	}
}
