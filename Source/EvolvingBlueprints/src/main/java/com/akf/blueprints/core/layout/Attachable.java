package com.akf.blueprints.core.layout;

import com.akf.blueprints.core.shared.gene.GeneSpec;
import com.akf.blueprints.core.shared.gene.Genome;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * 小屋に付けられる種類（R51、design.md 2.16「付ける物ごとの読み方」）。
 * 小屋の付ける物の遺伝子（大きさ・高さ・形の型・屋根の型。どれも 0〜2）を、この種類の遺伝子に読みかえる。
 */
public interface Attachable {
	/** 付ける物の遺伝子の数（大きさ・高さ・形の型・屋根の型）。 */
	int SLOTS = 4;
	/** 付ける物の遺伝子の値の数（0〜2）。 */
	int VALUES = 3;

	/**
	 * 付ける物の遺伝子 1つの読み方：値 0・1・2 を、この種類の遺伝子 {@code gene} の {@code values} にする。
	 *
	 * @param gene   この種類の遺伝子の名前
	 * @param values 付ける物の遺伝子の値 0・1・2 に当てる値
	 */
	record Reading(String gene, int... values) {
		public Reading {
			if (values.length != VALUES) throw new IllegalArgumentException("reading needs " + VALUES + " values: " + gene);
			values = values.clone();
		}

		/** {@code value} にいちばん近い値の番号（同じ近さなら小さい番号）。 */
		public int nearest(int value) {
			int best = 0;
			for (int i = 1; i < VALUES; i++) if (Math.abs(values[i] - value) < Math.abs(values[best] - value)) best = i;
			return best;
		}
	}

	/** この種類ができる付け方。 */
	Set<Attachment.Mode> attachModes();

	/** 大きさ・高さ・形の型・屋根の型の読み方（この順に {@link #SLOTS} 個。読みかえない所は null）。 */
	List<Reading> attachReadings();

	/**
	 * 小屋の遺伝子から、付ける物の遺伝子を作る（庭に置く物）。表に無い遺伝子はこの種類の既定の値、
	 * 材料の遺伝子・壁の混ぜ方・古び具合は小屋のもの。
	 *
	 * @param house  小屋の遺伝子
	 * @param values 付ける物の遺伝子の値（大きさ・高さ・形の型・屋根の型。0〜2）
	 */
	default Genome attachGenome(Genome house, int[] values) {
		Map<String, Integer> m = new TreeMap<>();
		for (GeneSpec g : ((LayoutBuilder) this).defaultSpec().genes()) m.put(g.name(), g.defaultValue());
		for (String name : BuildingPlan.MATERIAL_GENES) m.put(name, house.get(name, 0));
		m.put(WallMix.GENE, house.get(WallMix.GENE, WallMix.NONE));
		m.put(Weathering.GENE, house.get(Weathering.GENE, 0));
		List<Reading> rs = attachReadings();
		for (int i = 0; i < SLOTS; i++) {
			Reading r = rs.get(i);
			if (r != null) m.put(r.gene(), r.values()[Math.max(0, Math.min(VALUES - 1, values[i]))]);
		}
		return Genome.of(m);
	}

	/**
	 * この種類の案の遺伝子から、付ける物の遺伝子の値（いちばん近い値）を選ぶ（小屋と掛け合わせる時。design.md 2.16）。
	 * 読みかえない所は 1（ふつう）。
	 */
	default int[] attachValues(Genome part) {
		int[] out = new int[SLOTS];
		List<Reading> rs = attachReadings();
		List<GeneSpec> spec = ((LayoutBuilder) this).defaultSpec().genes();
		for (int i = 0; i < SLOTS; i++) {
			Reading r = rs.get(i);
			if (r == null) {
				out[i] = 1;
				continue;
			}
			int def = spec.stream().filter(g -> g.name().equals(r.gene())).mapToInt(GeneSpec::defaultValue).findFirst().orElse(r.values()[1]);
			out[i] = r.nearest(part.get(r.gene(), def));
		}
		return out;
	}
}
