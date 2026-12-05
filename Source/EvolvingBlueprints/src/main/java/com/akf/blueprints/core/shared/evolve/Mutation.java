package com.akf.blueprints.core.shared.evolve;

import com.akf.blueprints.core.shared.gene.GeneSpec;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.gene.KindSpec;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.random.RandomGenerator;

/**
 * 突然変異：遺伝子をいくつか選んで値を変える。止めたまとまりの遺伝子は選ばない。
 * 変えた結果が範囲の外になる時は、はね返して範囲に収める。
 */
public final class Mutation {
	/**
	 * 変化の大きさ。
	 *
	 * @param minCount   変える遺伝子の数の下（{@code percent} が 0 の時に使う）
	 * @param maxCount   変える遺伝子の数の上
	 * @param percent    0 より大きければ、変える遺伝子の数を「選べる遺伝子の何割か」で決める（百分率。最低 1つ）
	 * @param minStep    変える幅の下
	 * @param maxStep    変える幅の上
	 * @param free       幅を使わず、範囲の中で自由に選ぶ
	 * @param swapWeight 「入れ替え」の遺伝子の選ばれやすさ（ほかの遺伝子は 1）
	 */
	public record Strength(int minCount, int maxCount, int percent, int minStep, int maxStep, boolean free, int swapWeight) {
		public Strength {
			if (percent < 0 || percent > 100) throw new IllegalArgumentException("percent out of range: " + percent);
			if (percent == 0 && (minCount < 1 || minCount > maxCount)) throw new IllegalArgumentException("bad count: " + minCount + ".." + maxCount);
			if (!free && (minStep < 1 || minStep > maxStep)) throw new IllegalArgumentException("bad step: " + minStep + ".." + maxStep);
			if (swapWeight < 1) throw new IllegalArgumentException("swapWeight < 1");
		}
	}

	/** 少し：1〜2 個を ±1。 */
	public static final Strength SMALL = new Strength(1, 2, 0, 1, 1, false, 1);
	/** ふつう：3〜4 個を ±1〜2。 */
	public static final Strength NORMAL = new Strength(3, 4, 0, 1, 2, false, 1);
	/** 大きく：4割を範囲の中で自由に。入れ替えの遺伝子を選ぶ重みを 3にする（4割を選ぶので、実際は約 2倍選ばれる）。 */
	public static final Strength LARGE = new Strength(0, 0, 40, 0, 0, true, 3);

	private final Set<String> nearGroups;
	private final int nearMinStep;
	private final int nearMaxStep;

	/** どのまとまりも、変化の大きさの幅で変える。 */
	public Mutation() {
		this(Set.of(), 1, 1);
	}

	/**
	 * @param nearGroups  幅で変える時（自由でない時）に、決まった幅で動かすまとまり（例：番号の近いものが似ている材料）
	 * @param nearMinStep そのまとまりの幅の下
	 * @param nearMaxStep そのまとまりの幅の上
	 */
	public Mutation(Set<String> nearGroups, int nearMinStep, int nearMaxStep) {
		if (nearMinStep < 1 || nearMinStep > nearMaxStep) throw new IllegalArgumentException("bad near step");
		this.nearGroups = Set.copyOf(nearGroups);
		this.nearMinStep = nearMinStep;
		this.nearMaxStep = nearMaxStep;
	}

	/** 変えられる遺伝子（止めたまとまりでなく、範囲に 2つ以上の値がある）。使う条件は見ない。 */
	public static List<GeneSpec> selectable(KindSpec kind, Set<String> locked) {
		return kind.genes().stream().filter(g -> !locked.contains(g.group()) && g.max() > g.min()).toList();
	}

	/** 変えられる遺伝子のうち、{@code genome} で使うもの（使う条件 {@link GeneSpec#activeIf()} に合わない遺伝子は選ばない）。 */
	public static List<GeneSpec> selectable(KindSpec kind, Set<String> locked, Genome genome) {
		return selectable(kind, locked).stream().filter(g -> kind.active(g, genome)).toList();
	}

	/** 変える遺伝子の数。 */
	public static int count(Strength s, int selectable, RandomGenerator random) {
		if (selectable == 0) return 0;
		int n = s.percent() > 0
				? Math.max(1, (selectable * s.percent() + 50) / 100)
				: random.nextInt(s.minCount(), s.maxCount() + 1);
		return Math.min(n, selectable);
	}

	/** 変えた遺伝子。変えられる遺伝子が無ければ、元のまま返す。 */
	public Genome mutate(KindSpec kind, Genome genome, Strength strength, Set<String> locked, RandomGenerator random) {
		List<GeneSpec> pool = new ArrayList<>(selectable(kind, locked, genome));
		int n = count(strength, pool.size(), random);
		Genome out = genome;
		for (int i = 0; i < n; i++) {
			GeneSpec g = pickWeighted(pool, strength.swapWeight(), random);
			pool.remove(g);
			int cur = genome.get(g.name(), g.defaultValue());
			out = out.with(g.name(), change(g, cur, strength, random));
		}
		return out;
	}

	private static GeneSpec pickWeighted(List<GeneSpec> pool, int swapWeight, RandomGenerator random) {
		int total = 0;
		for (GeneSpec g : pool) total += g.swap() ? swapWeight : 1;
		int t = random.nextInt(total);
		for (GeneSpec g : pool) {
			t -= g.swap() ? swapWeight : 1;
			if (t < 0) return g;
		}
		throw new IllegalStateException();
	}

	private int change(GeneSpec g, int cur, Strength s, RandomGenerator random) {
		// 自由に選ぶ時と、入れ替えの遺伝子（数の近さに意味が無い）は、範囲の中のほかの値にする
		if (s.free() || g.swap()) return otherValue(g, cur, random);
		boolean near = nearGroups.contains(g.group());
		int step = near ? random.nextInt(nearMinStep, nearMaxStep + 1) : random.nextInt(s.minStep(), s.maxStep() + 1);
		int sign = random.nextBoolean() ? 1 : -1;
		// 範囲の外の値（見本の設計図・狭めた範囲）は、まず範囲に収めてから動かす
		int base = g.clamp(cur);
		int v = reflect(g, base + sign * step);
		if (v == cur) v = reflect(g, base - sign * step);
		if (v == cur) v = otherValue(g, cur, random);
		return v;
	}

	/** 範囲の中の、{@code cur} でない値（{@code cur} が範囲の外なら、範囲の中のどれか）。出やすさを使う（R45）。 */
	static int otherValue(GeneSpec g, int cur, RandomGenerator random) {
		return g.pickOther(cur, random);
	}

	/** 範囲の外へ出た分を、はね返す。それでも外なら範囲に収める。 */
	static int reflect(GeneSpec g, int v) {
		if (v > g.max()) v = g.max() - (v - g.max());
		else if (v < g.min()) v = g.min() + (g.min() - v);
		return g.clamp(v);
	}
}
