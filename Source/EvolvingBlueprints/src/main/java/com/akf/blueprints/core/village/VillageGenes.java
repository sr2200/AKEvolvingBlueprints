package com.akf.blueprints.core.village;

import com.akf.blueprints.core.shared.gene.GeneSpec;
import com.akf.blueprints.core.shared.gene.KindSpec;
import java.util.ArrayList;
import java.util.List;

/**
 * 村づくりの並べ方の遺伝子（R122、design.md 2.34）。道は遊ぶ人が引くので、遺伝子は道ぞいの並べ方だけ。
 * 建物そのものは設計図のまま（ここでは育てない）。
 */
public final class VillageGenes {
	/** 設計図の枠の数。 */
	public static final int SLOTS = 4;
	/** 建物の数の上。 */
	public static final int MAX_HOUSES = 12;
	public static final String ID = "village_plan";

	public static final KindSpec SPEC = new KindSpec(ID, genes());

	private VillageGenes() {
	}

	private static List<GeneSpec> genes() {
		List<GeneSpec> out = new ArrayList<>();
		out.add(GeneSpec.of("house_count", "shape", 1, MAX_HOUSES, 4));
		out.add(GeneSpec.of("spacing", "shape", 1, 5, 2));
		out.add(GeneSpec.of("setback", "shape", 1, 4, 1));
		out.add(new GeneSpec("sides", "shape", 0, 2, 0, true));
		out.add(GeneSpec.of("start", "shape", 0, 8, 1));
		out.add(new GeneSpec("lamps", "decoration", 0, 2, 0, true));
		for (int i = 1; i <= MAX_HOUSES; i++) {
			GeneSpec g = new GeneSpec(plot(i), "shape", 0, SLOTS - 1, (i - 1) % SLOTS, true);
			out.add(i == 1 ? g : g.withActiveIf(new GeneSpec.ActiveIf("house_count", i)));
		}
		return out;
	}

	/** 建物 {@code i}（1 から）の枠の遺伝子。 */
	public static String plot(int i) {
		return "plot_" + i;
	}
}
