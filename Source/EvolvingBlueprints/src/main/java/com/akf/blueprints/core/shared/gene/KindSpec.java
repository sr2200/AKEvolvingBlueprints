package com.akf.blueprints.core.shared.gene;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.random.RandomGenerator;

/** 種類ごとの遺伝子の一覧（使う遺伝子・まとまり・範囲）。 */
public final class KindSpec {
	private final String id;
	private final List<GeneSpec> genes;
	private final Map<String, GeneSpec> byName = new LinkedHashMap<>();
	private final List<String> groups;

	public KindSpec(String id, List<GeneSpec> genes) {
		if (id == null || id.isBlank()) throw new IllegalArgumentException("kind id is blank");
		this.id = id;
		this.genes = List.copyOf(genes);
		List<String> gs = new ArrayList<>();
		for (GeneSpec g : this.genes) {
			if (byName.put(g.name(), g) != null) throw new IllegalArgumentException("duplicate gene: " + g.name());
			if (!gs.contains(g.group())) gs.add(g.group());
		}
		this.groups = Collections.unmodifiableList(gs);
		for (GeneSpec g : this.genes) {
			if (g.activeIf() != null && !byName.containsKey(g.activeIf().gene())) {
				throw new IllegalArgumentException("gene " + g.name() + ": active_if refers to unknown gene " + g.activeIf().gene());
			}
		}
	}

	/** 遺伝子 {@code g} を、この遺伝子の値で使うか（使う条件 {@link GeneSpec#activeIf()} に合うか）。条件の無い遺伝子はいつも使う。 */
	public boolean active(GeneSpec g, Genome genome) {
		GeneSpec.ActiveIf c = g.activeIf();
		if (c == null) return true;
		GeneSpec ref = byName.get(c.gene());
		int v = genome.get(c.gene(), ref == null ? 0 : ref.defaultValue());
		return v >= c.min();
	}

	public String id() {
		return id;
	}

	public List<GeneSpec> genes() {
		return genes;
	}

	public Optional<GeneSpec> gene(String name) {
		return Optional.ofNullable(byName.get(name));
	}

	/** まとまりの ID（遺伝子の一覧に出た順）。 */
	public List<String> groups() {
		return groups;
	}

	public List<GeneSpec> genesIn(String group) {
		return genes.stream().filter(g -> g.group().equals(group)).toList();
	}

	/** 全部の遺伝子が既定の値の遺伝子。 */
	public Genome defaults() {
		Map<String, Integer> m = new TreeMap<>();
		for (GeneSpec g : genes) m.put(g.name(), g.defaultValue());
		return Genome.of(m);
	}

	/**
	 * いくつかの遺伝子の範囲の上を狭めた一覧（同じ ID）。上は範囲の下より小さくせず、元の上より大きくしない。
	 * 既定の値は新しい範囲に収める。{@code maxes} に無い遺伝子はそのまま。
	 */
	public KindSpec withMax(Map<String, Integer> maxes) {
		if (maxes.isEmpty()) return this;
		List<GeneSpec> out = new ArrayList<>();
		for (GeneSpec g : genes) {
			Integer m = maxes.get(g.name());
			if (m == null) {
				out.add(g);
				continue;
			}
			int max = Math.max(g.min(), Math.min(g.max(), m));
			out.add(g.withRange(g.min(), max, Math.min(max, g.defaultValue())));
		}
		return new KindSpec(id, out);
	}

	/**
	 * いくつかの遺伝子の範囲を {@code ranges}（名前 → {下, 上}）に狭めた一覧（同じ ID。R106・R107）。今の範囲と重ならない時は、
	 * 近い端の値1つにする。出やすさは値ごとに残す。既定の値は新しい範囲に収める。{@code ranges} に無い遺伝子・一覧に無い遺伝子はそのまま。
	 */
	public KindSpec withRanges(Map<String, int[]> ranges) {
		if (ranges.isEmpty()) return this;
		List<GeneSpec> out = new ArrayList<>();
		for (GeneSpec g : genes) {
			int[] r = ranges.get(g.name());
			if (r == null) {
				out.add(g);
				continue;
			}
			int lo = Math.max(g.min(), Math.min(g.max(), r[0])), hi = Math.max(g.min(), Math.min(g.max(), r[1]));
			if (r[0] > g.max()) lo = hi = g.max();
			if (r[1] < g.min()) lo = hi = g.min();
			if (hi < lo) hi = lo;
			List<Integer> w = new ArrayList<>();
			if (!g.weights().isEmpty()) for (int v = lo; v <= hi; v++) w.add(g.weight(v));
			if (!w.isEmpty() && w.stream().allMatch(x -> x == 0)) w = List.of();
			out.add(new GeneSpec(g.name(), g.group(), lo, hi, Math.max(lo, Math.min(hi, g.defaultValue())), g.swap(), w, g.activeIf(), g.impact()));
		}
		return new KindSpec(id, out);
	}

	/**
	 * いくつかの遺伝子の出やすさを代えた一覧（同じ ID）。{@code weights} に無い遺伝子・一覧に無い遺伝子はそのまま。
	 * 様式（材料の組）の出やすさに使う（R62）。
	 */
	public KindSpec withWeights(Map<String, List<Integer>> weights) {
		if (weights.isEmpty()) return this;
		List<GeneSpec> out = new ArrayList<>();
		for (GeneSpec g : genes) {
			List<Integer> w = weights.get(g.name());
			out.add(w == null ? g : g.withWeights(w));
		}
		return new KindSpec(id, out);
	}

	/** 全部の遺伝子を範囲の中から新しく選んだ遺伝子（野生の案）。出やすさ（{@link GeneSpec#weights()}）を使う。 */
	public Genome random(RandomGenerator random) {
		Map<String, Integer> m = new TreeMap<>();
		for (GeneSpec g : genes) m.put(g.name(), g.pick(random));
		return Genome.of(m);
	}

	/**
	 * 読み込んだ遺伝子を、この種類に合わせる：知らない遺伝子は捨て、足りない遺伝子は既定の値にする。
	 * {@code keepOutOfRange} が false なら、範囲の外の値を範囲に収める（見本の設計図は true で、珍しい値を残す）。
	 */
	public Genome normalize(Genome genome, boolean keepOutOfRange) {
		return normalize(genome, g -> keepOutOfRange);
	}

	/** {@link #normalize(Genome, boolean)} と同じ。範囲の外の値は、{@code keep} が true の遺伝子だけ残す（ほかは範囲に収める）。 */
	public Genome normalize(Genome genome, java.util.function.Predicate<GeneSpec> keep) {
		Map<String, Integer> m = new TreeMap<>();
		for (GeneSpec g : genes) {
			int v = genome.get(g.name(), g.defaultValue());
			m.put(g.name(), keep.test(g) ? v : g.clamp(v));
		}
		return Genome.of(m);
	}
}
