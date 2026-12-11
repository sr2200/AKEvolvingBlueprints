package com.akf.blueprints.core.shared.evolve;

import com.akf.blueprints.core.shared.gene.GeneSpec;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.gene.KindSpec;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * 好みの記録（R79、design.md 2.20）：案ごとの評価（−2〜+2）から、どのまとまりを・どの向きに変えた案が好まれたかを覚える。
 * 変えない値（作り直すたびに新しい記録を返す）。まとまり・遺伝子の名前だけを使い、建物の決まりを入れない。
 *
 * @param groups     まとまりの重み（評価の大きさの合計。＋でも−でも増える。評価 0 のテーマの枠は減る）
 * @param directions 数の遺伝子の向き（＋なら上げた案が好まれた）
 * @param values     入れ替えの遺伝子の、値ごとの重み
 * @param bans       しばらく出さない値（遺伝子 → 値 → 残りの世代の数）
 * @param dry        ＋の付かない世代が続いた数（野生の案を増やす。Q54）
 */
public record Preference(Map<String, Double> groups, Map<String, Double> directions, Map<String, Map<Integer, Double>> values,
		Map<String, Map<Integer, Integer>> bans, int dry) implements Mutation.Bias {
	/** 何も覚えていない記録。 */
	public static final Preference EMPTY = new Preference(Map.of(), Map.of(), Map.of(), Map.of(), 0);
	/** 1世代ごとに掛ける数（Q58）。 */
	public static final double DECAY = 0.7;
	/** 評価が 1点上がるごとに、親になりやすさを何倍にするか（Q57）。 */
	public static final double RATING_BASE = 2.0;
	/** 評価 0 のテーマの枠で、まとまりの重みから引く数。 */
	static final double ZERO_PENALTY = 0.5;
	/** −2 を付けた値を出さない世代の数。 */
	static final int BAN_GENERATIONS = 3;
	/** 覚える数の上と下（大きくなりすぎないように）。 */
	static final double LIMIT = 6;
	/** これより小さくなった数は捨てる。 */
	static final double EPSILON = 0.01;

	public Preference {
		groups = sorted(groups);
		directions = sorted(directions);
		TreeMap<String, Map<Integer, Double>> v = new TreeMap<>();
		if (values != null) values.forEach((k, m) -> v.put(k, Map.copyOf(new TreeMap<>(m))));
		values = java.util.Collections.unmodifiableMap(v);
		TreeMap<String, Map<Integer, Integer>> b = new TreeMap<>();
		if (bans != null) bans.forEach((k, m) -> b.put(k, Map.copyOf(new TreeMap<>(m))));
		bans = java.util.Collections.unmodifiableMap(b);
		dry = Math.max(0, dry);
	}

	private static Map<String, Double> sorted(Map<String, Double> m) {
		return m == null ? Map.of() : java.util.Collections.unmodifiableMap(new TreeMap<>(m));
	}

	/**
	 * 評価を付けた案1つ。
	 *
	 * @param parent 比べる親（無ければ null。掛け合わせた案・野生の案は null にして、遺伝子の向きを覚えない）
	 * @param genome 案の遺伝子
	 * @param rating 評価（−2〜+2）
	 * @param theme  テーマの枠なら、変えたまとまり（そうでなければ null か空）
	 */
	public record Rated(Genome parent, Genome genome, int rating, String theme) {
	}

	public boolean isEmpty() {
		return groups.isEmpty() && directions.isEmpty() && values.isEmpty() && bans.isEmpty() && dry == 0;
	}

	/**
	 * 1世代分の評価を覚えた記録。先に今までの記録を薄め（{@link #DECAY}）、しばらく出さない値の残りを1つ減らす。
	 *
	 * @param kind  種類の遺伝子の一覧
	 * @param rated 評価を付けた案（0 も入れてよい）
	 */
	public Preference learn(KindSpec kind, List<Rated> rated) {
		TreeMap<String, Double> g = new TreeMap<>();
		groups.forEach((k, v) -> put(g, k, v * DECAY));
		TreeMap<String, Double> d = new TreeMap<>();
		directions.forEach((k, v) -> put(d, k, v * DECAY));
		TreeMap<String, TreeMap<Integer, Double>> val = new TreeMap<>();
		values.forEach((k, m) -> m.forEach((x, v) -> putValue(val, k, x, v * DECAY)));
		TreeMap<String, TreeMap<Integer, Integer>> ban = new TreeMap<>();
		bans.forEach((k, m) -> m.forEach((x, n) -> {
			if (n > 1) ban.computeIfAbsent(k, z -> new TreeMap<>()).put(x, n - 1);
		}));
		boolean anyPlus = false;
		for (Rated r : rated) {
			int rating = Math.max(-2, Math.min(2, r.rating()));
			if (rating > 0) anyPlus = true;
			if (r.theme() != null && !r.theme().isEmpty()) {
				put(g, r.theme(), g.getOrDefault(r.theme(), 0.0) + (rating == 0 ? -ZERO_PENALTY : Math.abs(rating)));
			}
			if (rating == 0 || r.parent() == null) continue;
			for (GeneSpec s : kind.genes()) {
				if (!kind.active(s, r.genome())) continue;
				int before = r.parent().get(s.name(), s.defaultValue());
				int after = r.genome().get(s.name(), s.defaultValue());
				if (before == after) continue;
				if (s.swap()) {
					TreeMap<Integer, Double> m = val.get(s.name());
					double cur = m == null ? 0 : m.getOrDefault(after, 0.0);
					putValue(val, s.name(), after, cur + rating);
					if (rating <= -2) ban.computeIfAbsent(s.name(), z -> new TreeMap<>()).put(after, BAN_GENERATIONS);
				} else {
					put(d, s.name(), d.getOrDefault(s.name(), 0.0) + Integer.signum(after - before) * rating);
				}
			}
		}
		return new Preference(g, d, new TreeMap<>(val), new TreeMap<>(ban), anyPlus ? 0 : dry + 1);
	}

	/** 半分に薄めた記録（野生の案が親になった時。Q54）。しばらく出さない値と、＋の付かない世代の数はそのまま。 */
	public Preference halved() {
		TreeMap<String, Double> g = new TreeMap<>();
		groups.forEach((k, v) -> put(g, k, v / 2));
		TreeMap<String, Double> d = new TreeMap<>();
		directions.forEach((k, v) -> put(d, k, v / 2));
		TreeMap<String, TreeMap<Integer, Double>> val = new TreeMap<>();
		values.forEach((k, m) -> m.forEach((x, v) -> putValue(val, k, x, v / 2)));
		return new Preference(g, d, new TreeMap<>(val), bans, dry);
	}

	/** テーマの枠でまとまりを選ぶ重み（2 の「重み」乗。−2〜+3 に収める）。 */
	public double groupWeight(String group) {
		return Math.pow(2, clamp(groups.getOrDefault(group, 0.0), -2, 3));
	}

	/** 数の遺伝子を上げる確率（0.5 から 1点ごとに 0.1。0.2〜0.8）。 */
	@Override
	public double upChance(String gene) {
		return clamp(0.5 + 0.1 * directions.getOrDefault(gene, 0.0), 0.2, 0.8);
	}

	/** 入れ替えの遺伝子の値の重み（しばらく出さない値は 0。ほかは 2 の「重み」乗、−2〜+3）。 */
	@Override
	public double valueWeight(String gene, int value) {
		Map<Integer, Integer> b = bans.get(gene);
		if (b != null && b.containsKey(value)) return 0;
		Map<Integer, Double> m = values.get(gene);
		return Math.pow(2, clamp(m == null ? 0 : m.getOrDefault(value, 0.0), -2, 3));
	}

	/** 評価 {@code rating}（1 以上）の案が親になる重み（+1 が 1、1点ごとに {@link #RATING_BASE} 倍）。 */
	public static double parentWeight(int rating) {
		return Math.pow(RATING_BASE, Math.max(0, rating - 1));
	}

	private static void put(Map<String, Double> m, String k, double v) {
		double c = clamp(v, -LIMIT, LIMIT);
		if (Math.abs(c) < EPSILON) m.remove(k);
		else m.put(k, c);
	}

	private static void putValue(TreeMap<String, TreeMap<Integer, Double>> m, String gene, int value, double v) {
		double c = clamp(v, -LIMIT, LIMIT);
		TreeMap<Integer, Double> inner = m.computeIfAbsent(gene, z -> new TreeMap<>());
		if (Math.abs(c) < EPSILON) inner.remove(value);
		else inner.put(value, c);
		if (inner.isEmpty()) m.remove(gene);
	}

	private static double clamp(double v, double lo, double hi) {
		return Math.max(lo, Math.min(hi, v));
	}
}
