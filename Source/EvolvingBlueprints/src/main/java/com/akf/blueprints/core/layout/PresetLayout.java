package com.akf.blueprints.core.layout;

import com.akf.blueprints.core.evolve.Candidate;
import com.akf.blueprints.core.evolve.Graft;
import com.akf.blueprints.core.shared.gene.GeneSpec;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.gene.KindSpec;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 使い回しの種類（段階12g、design.md 2.17「新しい種類」）：今の手順（小屋・塔・層を重ねる作りなど）を、遺伝子をしぼって使い、最後に少し手を加える。
 * <ul>
 * <li>省いた遺伝子は、決めた値（{@link Builder#fix}）か、元の手順の既定の値</li>
 * <li>入れ替えの遺伝子は、元の値の一部だけを選べる（{@link Builder#choose}。この種類の 0, 1, … が元の値のどれか）</li>
 * <li>組み立てた後に、役割を置きかえる・飾りを足す（{@link Finish}）</li>
 * </ul>
 * 同じ遺伝子なら同じ建物（乱数を使わない）。
 * <p>小屋の庭に置ける（{@link Builder#yard}。鐘つき堂・茶室）。小屋の使い回しなら、その種類の付ける物を持てる（{@link Builder#attachments}。神社・寺）。
 */
public final class PresetLayout implements LayoutBuilder, Attachable, Graft {
	/** 組み立てた後に手を加える。{@code genome} はこの種類の遺伝子（元の値に直す前）。 */
	@FunctionalInterface
	public interface Finish {
		Layout apply(Layout layout, Genome genome, Site site);
	}

	private final String id;
	private final LayoutBuilder base;
	private final KindSpec spec;
	private final Map<String, Integer> fixed;
	private final Map<String, int[]> values;
	private final Site minSite;
	private final List<Finish> finishes;
	/** 庭に置く時の読み方（置けなければ null）。 */
	private final List<Reading> readings;

	private PresetLayout(String id, LayoutBuilder base, KindSpec spec, Map<String, Integer> fixed, Map<String, int[]> values, Site minSite,
			List<Finish> finishes, List<Reading> readings) {
		this.id = id;
		this.base = base;
		this.spec = spec;
		this.fixed = Map.copyOf(fixed);
		this.values = Map.copyOf(values);
		this.minSite = minSite;
		this.finishes = List.copyOf(finishes);
		this.readings = readings == null ? null : java.util.Collections.unmodifiableList(new ArrayList<>(readings));
	}

	/** 使い回す元の手順を取りかえた物（種類のデータの付ける物を入れた小屋にする時。7.1）。 */
	public PresetLayout withBase(LayoutBuilder next) {
		return new PresetLayout(id, next, spec, fixed, values, minSite, finishes, readings);
	}

	/** 付ける物を持てるか（小屋の使い回しで、{@code attach_kind} を省いていない）。 */
	public boolean hasAttachments() {
		return base instanceof HouseLayout && spec.gene("attach_kind").isPresent();
	}

	@Override
	public Set<Attachment.Mode> attachModes() {
		return readings == null ? Set.of() : Set.of(Attachment.Mode.YARD);
	}

	@Override
	public List<Reading> attachReadings() {
		return readings == null ? Arrays.asList(new Reading[SLOTS]) : readings;
	}

	@Override
	public boolean canGraft(KindSpec host, KindSpec part) {
		return hasAttachments() && ((HouseLayout) base).canGraft(host, part);
	}

	@Override
	public Genome graft(Genome host, Candidate part, int child) {
		return hasAttachments() ? ((HouseLayout) base).graft(host, part, child) : host;
	}

	@Override
	public String graftGroup() {
		return hasAttachments() ? ((HouseLayout) base).graftGroup() : "";
	}

	@Override
	public String id() {
		return id;
	}

	@Override
	public KindSpec defaultSpec() {
		return spec;
	}

	@Override
	public Site minSite() {
		return minSite;
	}

	/** 使い回す元の手順。 */
	public LayoutBuilder base() {
		return base;
	}

	/** 入れ替えの遺伝子の、この種類の値 → 元の値（入れ替えでない遺伝子は null）。 */
	public int[] values(String gene) {
		int[] v = values.get(gene);
		return v == null ? null : v.clone();
	}

	/** 元の手順に渡す遺伝子：選べる値を元の値に直し、決めた値を重ねる。 */
	public Genome toBase(Genome genome) {
		Genome g = genome;
		for (Map.Entry<String, int[]> e : values.entrySet()) {
			int[] v = e.getValue();
			int i = Math.floorMod(genome.get(e.getKey(), 0), v.length);
			g = g.with(e.getKey(), v[i]);
		}
		for (Map.Entry<String, Integer> e : fixed.entrySet()) g = g.with(e.getKey(), e.getValue());
		return g;
	}

	@Override
	public Layout build(Genome genome, Site site, MaterialLookup materials) {
		Layout l = base.build(toBase(genome), site, materials);
		for (Finish f : finishes) l = f.apply(l, genome, site);
		return l;
	}

	public static Builder of(String id, LayoutBuilder base) {
		return new Builder(id, base);
	}

	/** 使い回しの種類を作る。遺伝子は元の手順と同じ順に並ぶ（足した遺伝子は後ろ）。 */
	public static final class Builder {
		private final String id;
		private LayoutBuilder base;
		private final LinkedHashMap<String, GeneSpec> genes = new LinkedHashMap<>();
		private final Set<String> kept = new HashSet<>();
		private final Map<String, Integer> fixed = new LinkedHashMap<>();
		private final Map<String, int[]> values = new LinkedHashMap<>();
		private final List<Finish> finishes = new ArrayList<>();
		private Site minSite;
		private List<Reading> readings;

		private Builder(String id, LayoutBuilder base) {
			this.id = id;
			this.base = base;
			this.minSite = base.minSite();
			for (GeneSpec g : base.defaultSpec().genes()) genes.put(g.name(), g);
		}

		/** 遺伝子を省く（元の手順の既定の値になる）。 */
		public Builder drop(String... names) {
			for (String n : names) genes.remove(n);
			return this;
		}

		/** 遺伝子を省き、値を決める。 */
		public Builder fix(String name, int value) {
			genes.remove(name);
			fixed.put(name, value);
			return this;
		}

		/** 数の遺伝子の範囲と既定の値を変える（出やすさは書かなければ同じ）。 */
		public Builder range(String name, int min, int max, int def, Integer... weights) {
			GeneSpec g = need(name);
			genes.put(name, new GeneSpec(name, g.group(), min, max, def, g.swap(), List.of(weights), g.activeIf()));
			kept.add(name);
			return this;
		}

		/** 入れ替えの遺伝子で、元の値 {@code baseValues} だけを選べるようにする。この種類の既定は {@code def} 番目。 */
		public Builder choose(String name, int def, int... baseValues) {
			GeneSpec g = need(name);
			genes.put(name, new GeneSpec(name, g.group(), 0, baseValues.length - 1, def, true, List.of(), g.activeIf()));
			values.put(name, baseValues.clone());
			kept.add(name);
			return this;
		}

		/** 出やすさを変える。 */
		public Builder weights(String name, Integer... weights) {
			genes.put(name, need(name).withWeights(List.of(weights)));
			return this;
		}

		/** 元の手順の遺伝子を、使う条件なしで残す（条件の遺伝子を省いた時）。 */
		public Builder keep(String... names) {
			for (String n : names) kept.add(n);
			return this;
		}

		/**
		 * 小屋の庭に置けるようにする（R49）。読み方は大きさ・高さ・形の型・屋根の型の順（読みかえない所は null）。
		 * 遺伝子はこの種類の物（入れ替えの遺伝子は、この種類の番号）。
		 */
		public Builder yard(Reading size, Reading height, Reading style, Reading roof) {
			readings = Arrays.asList(size, height, style, roof);
			return this;
		}

		/**
		 * 付ける物を持たせる（小屋の使い回しだけ）。{@code attach_kind} を省いていたら戻し、範囲を並びの数にする。出やすさは「なし」が {@code none}、ほかは 1。
		 * 種類のデータの {@code attachments} と同じ並びにする（読み込んだデータの並びは {@link #withBase} で入れかえる）。
		 */
		public Builder attachments(int none, List<Attachment> list) {
			if (!(base instanceof HouseLayout house)) throw new IllegalArgumentException(id + ": only cottage presets can have attachments");
			base = house.withAttachments(list);
			fixed.remove("attach_kind");
			for (GeneSpec g : base.defaultSpec().genes()) {
				if (g.group().equals(HouseLayout.ATTACHMENT)) genes.put(g.name(), g);
			}
			Integer[] w = new Integer[list.size() + 1];
			Arrays.fill(w, 1);
			w[0] = none;
			GeneSpec k = genes.get("attach_kind");
			genes.put("attach_kind", new GeneSpec("attach_kind", k.group(), 0, list.size(), 0, k.swap(), List.of(w), k.activeIf()));
			return this;
		}

		public Builder minSite(Site site) {
			this.minSite = site;
			return this;
		}

		public Builder finish(Finish f) {
			finishes.add(f);
			return this;
		}

		private GeneSpec need(String name) {
			GeneSpec g = genes.get(name);
			if (g == null) throw new IllegalArgumentException(id + ": no gene " + name);
			return g;
		}

		public PresetLayout build() {
			// 使う条件の遺伝子を省いたら、その遺伝子も省く（残すと決めたものは、条件だけ外す）
			List<GeneSpec> out = new ArrayList<>();
			for (GeneSpec g : genes.values()) {
				if (g.activeIf() != null && !genes.containsKey(g.activeIf().gene())) {
					if (!kept.contains(g.name())) continue;
					g = g.withActiveIf(null);
				}
				out.add(g);
			}
			// 戻した遺伝子も、元の手順と同じ順に並べる
			List<String> order = base.defaultSpec().genes().stream().map(GeneSpec::name).toList();
			out.sort(java.util.Comparator.comparingInt(g -> order.indexOf(g.name()) < 0 ? Integer.MAX_VALUE : order.indexOf(g.name())));
			return new PresetLayout(id, base, new KindSpec(id, out), fixed, values, minSite, finishes, readings);
		}
	}
}
