package com.akf.blueprints.core.evolve;

import java.util.List;
import java.util.Optional;

/**
 * 1つの世代。
 *
 * @param candidates 案（ふつうは4つ）
 * @param parent     この世代の親（「どれもいや」で変える元）。最初の世代と、そこからの「どれもいや」では無い（null）
 * @param wildSlot   野生の案に置きかえた枠の番号。無ければ -1
 */
public record Generation(List<Candidate> candidates, Candidate parent, int wildSlot) {
	public Generation {
		candidates = List.copyOf(candidates);
		if (candidates.isEmpty()) throw new IllegalArgumentException("no candidates");
		if (wildSlot < -1 || wildSlot >= candidates.size()) throw new IllegalArgumentException("bad wildSlot: " + wildSlot);
	}

	public Optional<Candidate> parentIfAny() {
		return Optional.ofNullable(parent);
	}

	public Candidate get(int slot) {
		return candidates.get(slot);
	}

	public int size() {
		return candidates.size();
	}

}
