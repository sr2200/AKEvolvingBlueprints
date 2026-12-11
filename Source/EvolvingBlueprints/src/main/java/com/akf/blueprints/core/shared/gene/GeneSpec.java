package com.akf.blueprints.core.shared.gene;

import java.util.List;
import java.util.random.RandomGenerator;

/**
 * 遺伝子1つの決まり：名前・まとまり・範囲・既定の値・出やすさ・使う条件。
 *
 * @param name         遺伝子の名前（例 {@code width}）
 * @param group        まとまりの ID（例 {@code shape}）。止める・掛け合わせるのはまとまりごと
 * @param min          範囲の下（含む）
 * @param max          範囲の上（含む）
 * @param defaultValue 既定の値（古いデータに無い時に使う）
 * @param swap         「入れ替え」の遺伝子か（屋根の形のように、数の近さに意味が無いもの）
 * @param weights      値ごとの出やすさ（{@code min} から順。短ければ残りは最後の数。空ならどれも 1。0 は選ばない）。
 *                     範囲の中から自由に選ぶ時（{@link #pick}・{@link #pickOther}）だけ使う
 * @param activeIf     使う条件（null ならいつも使う）。条件に合わない時は、突然変異で選ばない・似すぎの判定で数えない・説明に出さない
 *                     （{@link KindSpec#active}。段階11、design.md 2.16・7.1）
 * @param impact       効き目（{@link #IMPACT_SMALL}〜{@link #IMPACT_LARGE}）。変えた時に見た目がどれだけ変わるか。突然変異で変える遺伝子を選ぶ重みに使う
 *                     （R77、design.md 2.20）
 */
public record GeneSpec(String name, String group, int min, int max, int defaultValue, boolean swap, List<Integer> weights, ActiveIf activeIf, int impact) {
	/** 効き目：小（ほぼ見えない）。 */
	public static final int IMPACT_SMALL = 1;
	/** 効き目：中（書かない時）。 */
	public static final int IMPACT_NORMAL = 2;
	/** 効き目：大（形が変わる）。 */
	public static final int IMPACT_LARGE = 3;

	/**
	 * 使う条件：遺伝子 {@code gene} の値が {@code min} 以上の時だけ使う。
	 *
	 * @param gene 見る遺伝子の名前（同じ種類の一覧にあること）
	 * @param min  この値以上なら使う
	 */
	public record ActiveIf(String gene, int min) {
		public ActiveIf {
			if (gene == null || gene.isBlank()) throw new IllegalArgumentException("active_if gene is blank");
		}
	}

	public GeneSpec {
		if (name == null || name.isBlank()) throw new IllegalArgumentException("gene name is blank");
		if (group == null || group.isBlank()) throw new IllegalArgumentException("gene group is blank: " + name);
		if (min > max) throw new IllegalArgumentException("min > max: " + name);
		if (defaultValue < min || defaultValue > max) throw new IllegalArgumentException("default out of range: " + name);
		weights = weights == null ? List.of() : List.copyOf(weights);
		int sum = 0;
		for (int w : weights) {
			if (w < 0) throw new IllegalArgumentException("negative weight: " + name);
			sum += w;
		}
		if (!weights.isEmpty() && sum == 0) throw new IllegalArgumentException("all weights are 0: " + name);
		if (impact < IMPACT_SMALL || impact > IMPACT_LARGE) throw new IllegalArgumentException("impact out of range: " + name);
	}

	public GeneSpec(String name, String group, int min, int max, int defaultValue, boolean swap, List<Integer> weights, ActiveIf activeIf) {
		this(name, group, min, max, defaultValue, swap, weights, activeIf, IMPACT_NORMAL);
	}

	public GeneSpec(String name, String group, int min, int max, int defaultValue, boolean swap, List<Integer> weights) {
		this(name, group, min, max, defaultValue, swap, weights, null);
	}

	public GeneSpec(String name, String group, int min, int max, int defaultValue, boolean swap) {
		this(name, group, min, max, defaultValue, swap, List.of(), null);
	}

	/** 同じ決まりで、出やすさだけ変えたもの。 */
	public GeneSpec withWeights(List<Integer> newWeights) {
		return new GeneSpec(name, group, min, max, defaultValue, swap, newWeights, activeIf, impact);
	}

	/** 同じ決まりで、使う条件だけ変えたもの。 */
	public GeneSpec withActiveIf(ActiveIf condition) {
		return new GeneSpec(name, group, min, max, defaultValue, swap, weights, condition, impact);
	}

	/** 同じ決まりで、効き目だけ変えたもの（R77）。 */
	public GeneSpec withImpact(int newImpact) {
		return new GeneSpec(name, group, min, max, defaultValue, swap, weights, activeIf, newImpact);
	}

	public static GeneSpec of(String name, String group, int min, int max, int defaultValue) {
		return new GeneSpec(name, group, min, max, defaultValue, false);
	}

	/** 同じ決まりで、範囲と既定の値だけ変えたもの（出やすさは {@code min} からの番号のまま）。 */
	public GeneSpec withRange(int newMin, int newMax, int newDefault) {
		return new GeneSpec(name, group, newMin, newMax, newDefault, swap, newMin == min ? weights : List.of(), activeIf, impact);
	}

	/** 値を範囲に収める。 */
	public int clamp(int value) {
		return Math.max(min, Math.min(max, value));
	}

	/** 値が範囲の中か。 */
	public boolean contains(int value) {
		return value >= min && value <= max;
	}

	/** 値の出やすさ（範囲の外は 0）。 */
	public int weight(int value) {
		if (!contains(value)) return 0;
		if (weights.isEmpty()) return 1;
		return weights.get(Math.min(value - min, weights.size() - 1));
	}

	/** 範囲の中から、出やすさに合わせて選ぶ。範囲の中がみな 0 なら、どれも同じに選ぶ。 */
	public int pick(RandomGenerator random) {
		return pickExcept(Integer.MIN_VALUE, random);
	}

	/**
	 * 範囲の中の、{@code cur} でない値を、出やすさに合わせて選ぶ（{@code cur} が範囲の外なら、範囲の中のどれか）。
	 * 範囲に値が1つしか無ければ、その値。
	 */
	public int pickOther(int cur, RandomGenerator random) {
		if (!contains(cur)) return pick(random);
		if (min == max) return min;
		return pickExcept(cur, random);
	}

	/**
	 * {@link #pickOther(int, RandomGenerator)} に、値ごとの重み {@code extra}（好みの記録など。0 なら選ばない）を掛けて選ぶ。
	 * {@code extra} が null か、掛けた重みがみな 0 なら、{@link #pickOther(int, RandomGenerator)} と同じ。
	 */
	public int pickOther(int cur, RandomGenerator random, java.util.function.IntToDoubleFunction extra) {
		if (extra == null || !contains(cur) || min == max) return pickOther(cur, random);
		double total = 0;
		for (int v = min; v <= max; v++) if (v != cur) total += weight(v) * Math.max(0, extra.applyAsDouble(v));
		if (!(total > 0)) return pickOther(cur, random);
		double t = random.nextDouble() * total;
		int last = cur;
		for (int v = min; v <= max; v++) {
			if (v == cur) continue;
			double w = weight(v) * Math.max(0, extra.applyAsDouble(v));
			if (w <= 0) continue;
			last = v;
			t -= w;
			if (t < 0) return v;
		}
		return last;
	}

	private int pickExcept(int skip, RandomGenerator random) {
		if (weights.isEmpty()) {
			// 出やすさが無い時は、前と同じ乱数の使い方（同じ種から同じ案）
			if (skip == Integer.MIN_VALUE) return random.nextInt(min, max + 1);
			int v = random.nextInt(min, max); // 範囲の数 - 1 通り
			return v >= skip ? v + 1 : v;
		}
		long total = 0;
		for (int v = min; v <= max; v++) if (v != skip) total += weight(v);
		if (total == 0) {
			// 範囲を狭めて、出やすさが 0 の値だけ残った時
			int v = random.nextInt(min, skip == Integer.MIN_VALUE ? max + 1 : max);
			return skip != Integer.MIN_VALUE && v >= skip ? v + 1 : v;
		}
		long t = random.nextLong(total);
		for (int v = min; v <= max; v++) {
			if (v == skip) continue;
			t -= weight(v);
			if (t < 0) return v;
		}
		throw new IllegalStateException();
	}
}
