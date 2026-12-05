package com.akf.blueprints.core.evolve;

import java.util.List;
import java.util.Optional;

/**
 * 1つの世代。
 *
 * @param candidates 案（ふつうは4つ）
 * @param parent     この世代の親（「どれもいや」で変える元）。最初の世代と、そこからの「どれもいや」では無い（null）
 * @param wildSlot   野生の案に置きかえた枠の番号。無ければ -1
 * @param origins    枠ごとの生まれ（R35）。空なら全部「分からない」
 */
public record Generation(List<Candidate> candidates, Candidate parent, int wildSlot, List<Origin> origins) {
	public Generation {
		candidates = List.copyOf(candidates);
		if (candidates.isEmpty()) throw new IllegalArgumentException("no candidates");
		if (wildSlot < -1 || wildSlot >= candidates.size()) throw new IllegalArgumentException("bad wildSlot: " + wildSlot);
		origins = fit(origins, candidates.size());
	}

	public Generation(List<Candidate> candidates, Candidate parent, int wildSlot) {
		this(candidates, parent, wildSlot, List.of());
	}

	/** 生まれの並びを枠の数にそろえる（足りない所は「分からない」）。 */
	public static List<Origin> fit(List<Origin> origins, int size) {
		java.util.ArrayList<Origin> out = new java.util.ArrayList<>(size);
		for (int i = 0; i < size; i++) out.add(origins != null && i < origins.size() && origins.get(i) != null ? origins.get(i) : Origin.UNKNOWN);
		return List.copyOf(out);
	}

	public Origin origin(int slot) {
		return origins.get(slot);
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
