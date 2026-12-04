package com.akf.blueprints.core.layout;

import com.akf.blueprints.core.shared.gene.GeneSpec;
import com.akf.blueprints.core.shared.gene.KindSpec;
import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;

/**
 * 材料の遺伝子の範囲を、材料の組に合わせる（design.md 2.5）。
 * 材料の遺伝子（まとまり {@value #GROUP}）の範囲は 0〜（候補の数−1）。種類のデータには範囲を書かない。
 */
public final class MaterialGenes {
	/** 材料の遺伝子のまとまり。 */
	public static final String GROUP = "materials";

	private MaterialGenes() {
	}

	/**
	 * 種類の遺伝子の一覧のうち、材料の遺伝子だけを、材料の組の候補の数に合わせた一覧。ほかの遺伝子と順は変えない。
	 *
	 * @param candidates 材料の遺伝子の名前 → 候補の数（1 より小さければ 1 とみなす）
	 */
	public static KindSpec specFor(KindSpec kind, ToIntFunction<String> candidates) {
		List<GeneSpec> genes = new ArrayList<>(kind.genes().size());
		for (GeneSpec g : kind.genes()) {
			if (!g.group().equals(GROUP)) {
				genes.add(g);
				continue;
			}
			int max = Math.max(1, candidates.applyAsInt(g.name())) - 1;
			int def = Math.max(0, Math.min(max, g.defaultValue()));
			genes.add(new GeneSpec(g.name(), g.group(), 0, max, def, g.swap()));
		}
		return new KindSpec(kind.id(), genes);
	}
}
