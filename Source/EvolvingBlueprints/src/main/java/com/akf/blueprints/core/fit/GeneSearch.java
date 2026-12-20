package com.akf.blueprints.core.fit;

import com.akf.blueprints.core.shared.evolve.Mutation;
import com.akf.blueprints.core.shared.evolve.Similarity;
import com.akf.blueprints.core.shared.gene.GeneSpec;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.gene.KindSpec;
import com.akf.blueprints.core.shared.grid.Rotation;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.random.RandomGenerator;

/**
 * 取り込んだ建物にいちばん近い遺伝子を探す（design.md 2.29「探す」）。測った遺伝子から始め、机と同じ突然変異で子を作って、
 * 点の高い方を残す（山登り）。組み立ては外から渡す（{@link Builder}）。乱数も外から渡す（同じ乱数なら同じ結果）。
 */
public final class GeneSearch {
	/** 遺伝子を組み立てて、形の格子にする。組み立てられなければ null。 */
	@FunctionalInterface
	public interface Builder {
		ShapeGrid build(Genome genome);
	}

	/** 進み具合（組み立てた回数と、今いちばん高い似ている度）。 */
	@FunctionalInterface
	public interface Listener {
		Listener NONE = (builds, best) -> {
		};

		void progress(int builds, double best);
	}

	/**
	 * 探し方。
	 *
	 * @param budget        組み立てる回数の上（Q78）
	 * @param stop          この似ている度に届いたら終える
	 * @param wild          始めの案のうち、測った遺伝子を残して残りを野生にした案の数
	 * @param keep          結果の数
	 * @param minDifference 結果どうしの違いの最小（2.2 の {@code min_difference}）
	 * @param locked        変えないまとまり（形に効かない材料など）
	 */
	public record Settings(int budget, double stop, int wild, int keep, int minDifference, Set<String> locked) {
		public Settings {
			locked = Set.copyOf(locked);
		}

		public static final Settings DEFAULT = new Settings(3000, 0.98, 15, 4, 2, Set.of("materials", "interior")); // 内装（段階27）は探さない

		public Settings withBudget(int n) {
			return new Settings(n, stop, wild, keep, minDifference, locked);
		}

		public Settings withMinDifference(int n) {
			return new Settings(budget, stop, wild, keep, n, locked);
		}
	}

	/** 見つけた案（似ている度は 0〜1。向きは、取り込んだ建物をこれだけ回すと案に重なる）。 */
	public record Result(Genome genome, double score, Rotation rotation) {
	}

	/** 探した結果（近い順）と、組み立てた回数・やめたか。 */
	public record Outcome(List<Result> results, int builds, boolean cancelled) {
		public double best() {
			return results.isEmpty() ? 0 : results.getFirst().score();
		}
	}

	private record Scored(Genome genome, double score, Rotation rotation) {
	}

	private static final Mutation MUTATION = new Mutation();
	/** 2つの遺伝子を範囲の中で自由に変える（屋根の形と階の数のように、組で変えないと点が上がらない物のため）。 */
	static final Mutation.Strength TWO_FREE = new Mutation.Strength(2, 2, 0, 0, 0, true, 1);

	private final KindSpec spec;
	private final Builder builder;
	private final Settings settings;
	private final List<Rotation> rotations = new ArrayList<>();
	private final List<FitScore.Prepared> targets = new ArrayList<>();
	private final Map<Genome, Scored> seen = new HashMap<>();
	/** ほかの遺伝子の使う条件になっている遺伝子（張り出しの数・付ける物など）。 */
	private final List<GeneSpec> switches = new ArrayList<>();
	private int builds;
	private int nextSweep;
	/** 遺伝子を1つずつ試す間（組み立てた回数）。 */
	static final int SWEEP_EVERY = 400;
	/** 山を登る案の数。 */
	static final int CLIMBERS = 4;
	/** 形の大きさの遺伝子。ほかの遺伝子を使い始めた時に、合わせて試す。 */
	static final List<String> SIZE_GENES = List.of("width", "depth");
	/** 組み立てを変えた時に、大きさを動かす幅。 */
	static final int SIZE_STEP = 5;
	/** 焼きなましの始めの温度（似ている度の差がこのくらいなら、3回に1回くらい残す）。 */
	static final double START_TEMPERATURE = 0.02;

	/**
	 * @param target 取り込んだ建物の形
	 * @param front  先に試す向き（扉のある面を南にする向き。{@link Measure#frontRotation}）
	 */
	public GeneSearch(KindSpec spec, Builder builder, ShapeGrid target, Rotation front, Settings settings) {
		this(spec, builder, target, front, false, settings);
	}

	/**
	 * @param frontOnly 扉の向きだけで比べる（扉が見つかった時。組み立てた建物は扉がいつも南なので、横向きで重ねて似せるのを防ぐ）
	 */
	public GeneSearch(KindSpec spec, Builder builder, ShapeGrid target, Rotation front, boolean frontOnly, Settings settings) {
		this.spec = spec;
		this.builder = builder;
		this.settings = settings;
		for (int i = 0; i < (frontOnly ? 1 : 4); i++) {
			Rotation r = front.then(Rotation.ofQuarterTurns(i));
			rotations.add(r);
			targets.add(FitScore.prepare(target.rotated(r)));
		}
		for (GeneSpec g : Mutation.selectable(spec, settings.locked())) {
			boolean used = spec.genes().stream().anyMatch(d -> d.activeIf() != null && d.activeIf().gene().equals(g.name()));
			if (used) switches.add(g);
		}
	}

	/**
	 * 探す。
	 *
	 * @param start     測った遺伝子を重ねた案（残りは既定の値）
	 * @param measured  測った遺伝子の名前（野生の案でも残す）
	 * @param cancelled true になったら、そこまでの結果で終える
	 */
	public Outcome run(Genome start, Set<String> measured, RandomGenerator random, BooleanSupplier cancelled, Listener listener) {
		List<Scored> climbers = new ArrayList<>();
		climbers.add(evaluate(start));
		for (int i = 0; i < settings.wild(); i++) {
			Genome g = spec.random(random);
			for (String n : measured) if (start.has(n)) g = g.with(n, start.get(n, 0));
			// 変えないまとまり（材料のほか）は、始めの案の値のまま（内装の仕切りなどが形に入らないように。段階27）
			for (GeneSpec d : spec.genes()) {
				if (settings.locked().contains(d.group()) && !d.group().equals("materials")) g = g.with(d.name(), start.get(d.name(), d.defaultValue()));
			}
			climbers.add(evaluate(g));
		}
		// 山を登るのは、始めの案のうち点の高い物だけ（数が多いと、1つずつが浅くしか登れない）
		climbers.sort(Comparator.comparingDouble(Scored::score).reversed());
		climbers = new ArrayList<>(climbers.subList(0, Math.min(CLIMBERS, climbers.size())));
		listener.progress(builds, best());
		int tries = 0, maxTries = settings.budget() * 4;
		nextSweep = builds + SWEEP_EVERY;
		boolean stopped = false;
		for (int round = 0; builds < settings.budget() && best() < settings.stop() && tries < maxTries; round++) {
			if (cancelled.getAsBoolean()) {
				stopped = true;
				break;
			}
			int i = round % climbers.size();
			Scored cur = climbers.get(i);
			int pick = random.nextInt(16);
			tries++;
			Scored s;
			if (pick < 5 && !switches.isEmpty()) {
				s = restructure(cur.genome(), random, cancelled);
			} else {
				Mutation.Strength strength = pick == 5 ? Mutation.LARGE : pick < 8 ? TWO_FREE : pick < 10 ? Mutation.NORMAL : Mutation.SMALL;
				s = evaluate(MUTATION.mutate(spec, cur.genome(), strength, settings.locked(), random));
			}
			// 下がる子も、初めのうちは時々残す（焼きなまし。山登りが低い山で止まらないように）
			double temperature = START_TEMPERATURE * Math.max(0, 1 - builds / (double) settings.budget());
			if (s.score() >= cur.score() || temperature > 0 && random.nextDouble() < Math.exp((s.score() - cur.score()) / temperature)) climbers.set(i, s);
			// 時々、低い半分を高い物の写しにする（よい所を深く探す）
			if (i == climbers.size() - 1 && round / climbers.size() % 8 == 7) {
				climbers.sort(Comparator.comparingDouble(Scored::score).reversed());
				int half = climbers.size() / 2;
				for (int k = half; k < climbers.size(); k++) climbers.set(k, climbers.get(k - half));
			}
			if (tries % 25 == 0) listener.progress(builds, best());
			// 時々、いちばん高い案の遺伝子を1つずつ全部の値で試す（幅などを何段も動かす時、山登りでは途中で点が下がって止まるため）
			if (builds >= nextSweep) {
				nextSweep = builds + SWEEP_EVERY;
				Scored top = bestScored();
				Scored swept = sweep(top, cancelled);
				if (swept.score() > top.score()) climbers.set(climbers.indexOf(worst(climbers)), swept);
			}
		}
		listener.progress(builds, best());
		return new Outcome(top(), builds, stopped);
	}

	/** 遺伝子を1つずつ、範囲の全部の値で試し、上がれば変える。 */
	private Scored sweep(Scored from, BooleanSupplier cancelled) {
		Scored cur = from;
		for (GeneSpec g : Mutation.selectable(spec, settings.locked())) {
			if (!spec.active(g, cur.genome())) continue;
			int now = cur.genome().get(g.name(), g.defaultValue());
			for (int v = g.min(); v <= g.max(); v++) {
				if (v == now || builds >= settings.budget() || cancelled.getAsBoolean()) continue;
				Scored s = evaluate(cur.genome().with(g.name(), v));
				if (s.score() > cur.score()) cur = s;
			}
		}
		return cur;
	}

	/**
	 * 組み立てを変える手：ほかの遺伝子の使う条件になっている遺伝子（張り出しの数など）を変え、それで使う遺伝子を全部選び直し、
	 * 大きさ（幅・奥行き）を少しずつ動かして合わせる。張り出しのように、いくつもの遺伝子を一度に変えないと点が上がらない形のため。
	 */
	private Scored restructure(Genome from, RandomGenerator random, BooleanSupplier cancelled) {
		GeneSpec sw = switches.get(random.nextInt(switches.size()));
		Genome g = from.with(sw.name(), sw.pickOther(from.get(sw.name(), sw.defaultValue()), random));
		for (GeneSpec d : Mutation.selectable(spec, settings.locked())) {
			if (d.activeIf() != null && d.activeIf().gene().equals(sw.name())) g = g.with(d.name(), d.pick(random));
		}
		Scored s = evaluate(g);
		for (String size : SIZE_GENES) {
			GeneSpec d = spec.gene(size).orElse(null);
			if (d == null || settings.locked().contains(d.group())) continue;
			Scored base = s;
			int now = base.genome().get(d.name(), d.defaultValue());
			for (int step = -SIZE_STEP; step <= SIZE_STEP; step++) {
				int v = now + step;
				if (step == 0 || v < d.min() || v > d.max() || builds >= settings.budget() || cancelled.getAsBoolean()) continue;
				Scored t = evaluate(base.genome().with(d.name(), v));
				if (t.score() > s.score()) s = t;
			}
		}
		return s;
	}

	/** {@code from} の遺伝子 {@code g} を範囲の全部の値で試し、いちばん高い物。 */
	private Scored best(Scored from, GeneSpec g, BooleanSupplier cancelled) {
		Scored b = from;
		int now = from.genome().get(g.name(), g.defaultValue());
		for (int v = g.min(); v <= g.max(); v++) {
			if (v == now || builds >= settings.budget() || cancelled.getAsBoolean()) continue;
			Scored s = evaluate(from.genome().with(g.name(), v));
			if (s.score() > b.score()) b = s;
		}
		return b;
	}

	private Scored bestScored() {
		Scored b = null;
		for (Scored s : seen.values()) if (b == null || s.score() > b.score() || s.score() == b.score() && s.genome().toString().compareTo(b.genome().toString()) < 0) b = s;
		return b;
	}

	private static Scored worst(List<Scored> list) {
		Scored w = list.getFirst();
		for (Scored s : list) if (s.score() < w.score()) w = s;
		return w;
	}

	private double best() {
		double b = 0;
		for (Scored s : seen.values()) b = Math.max(b, s.score());
		return b;
	}

	private Scored evaluate(Genome genome) {
		Scored known = seen.get(genome);
		if (known != null) return known;
		builds++;
		ShapeGrid built = builder.build(genome);
		Scored s;
		if (built == null) {
			s = new Scored(genome, 0, Rotation.NONE);
		} else {
			FitScore.Prepared p = FitScore.prepare(built);
			double best = -1;
			Rotation rot = Rotation.NONE;
			for (int i = 0; i < targets.size(); i++) {
				double v = FitScore.score(targets.get(i), p);
				if (v > best + 1e-9) {
					best = v;
					rot = rotations.get(i);
				}
			}
			s = new Scored(genome, best, rot);
		}
		seen.put(genome, s);
		return s;
	}

	/** 点の高い順に {@code keep} 個。似すぎた物は飛ばし、足りなければ飛ばした物から入れる。 */
	private List<Result> top() {
		List<Scored> all = new ArrayList<>(seen.values());
		all.sort(Comparator.comparingDouble(Scored::score).reversed().thenComparing(s -> s.genome().toString()));
		List<Scored> picked = new ArrayList<>();
		List<Genome> genomes = new ArrayList<>();
		Similarity sim = Similarity.STRICT;
		for (Scored s : all) {
			if (picked.size() >= settings.keep()) break;
			if (sim.minDifference(spec, s.genome(), genomes) < settings.minDifference()) continue;
			picked.add(s);
			genomes.add(s.genome());
		}
		for (Scored s : all) {
			if (picked.size() >= settings.keep()) break;
			if (!picked.contains(s)) picked.add(s);
		}
		picked.sort(Comparator.comparingDouble(Scored::score).reversed());
		return picked.stream().map(s -> new Result(s.genome(), s.score(), s.rotation())).toList();
	}
}
