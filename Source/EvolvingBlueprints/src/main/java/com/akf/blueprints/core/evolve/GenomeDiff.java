package com.akf.blueprints.core.evolve;

import com.akf.blueprints.core.shared.gene.GeneSpec;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.gene.KindSpec;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

/**
 * 2つの遺伝子の違い（R35 の案の説明、design.md 2.12。I29 の比べる画面でも使う）。種類の一覧にある遺伝子だけを見る。
 * 材料は、似すぎの判定（{@link NextGeneration#SIMILARITY}）と違い、番号の差が 1 でも出す。
 * どちらかで使わない遺伝子（使う条件に合わない。段階11）は出さない。
 */
public final class GenomeDiff {
	/** 目立つ順のまとまり（ここに無いまとまりは後ろ）。 */
	public static final List<String> GROUP_ORDER = List.of("shape", "roof", "attachment", "materials", "openings", "interior", "decoration");
	/** 説明に出す数の上。 */
	public static final int LIMIT = 3;

	/**
	 * 値の違う遺伝子1つ。
	 *
	 * @param gene   遺伝子の名前
	 * @param group  まとまり
	 * @param before 前（親）の値
	 * @param after  後（案）の値
	 * @param swap   入れ替えの遺伝子か
	 * @param range  範囲の数（2 ならあり／なしの遺伝子）
	 */
	public record Change(String gene, String group, int before, int after, boolean swap, int range) {
		public boolean up() {
			return after > before;
		}
	}

	private GenomeDiff() {
	}

	/** 値の違う遺伝子を、目立つ順（まとまりの順 → 入れ替えが先 → 種類の一覧の順）に並べる。 */
	public static List<Change> diff(KindSpec kind, Genome before, Genome after) {
		List<Change> out = new ArrayList<>();
		for (GeneSpec g : kind.genes()) {
			if (!kind.active(g, before) || !kind.active(g, after)) continue;
			int b = before.get(g.name(), g.defaultValue()), a = after.get(g.name(), g.defaultValue());
			if (a != b) out.add(new Change(g.name(), g.group(), b, a, g.swap(), g.max() - g.min() + 1));
		}
		List<GeneSpec> genes = kind.genes();
		out.sort(Comparator.<Change>comparingInt(c -> groupRank(c.group()))
				.thenComparing(c -> !c.swap())
				.thenComparingInt(c -> indexOf(genes, c.gene())));
		return out;
	}

	/** 目立つ順の違いのうち、{@code visible} が通すものを {@code limit} まで。 */
	public static List<Change> top(List<Change> changes, Predicate<Change> visible, int limit) {
		List<Change> out = new ArrayList<>();
		for (Change c : changes) {
			if (out.size() >= limit) break;
			if (visible.test(c)) out.add(c);
		}
		return out;
	}

	static int groupRank(String group) {
		int i = GROUP_ORDER.indexOf(group);
		return i < 0 ? GROUP_ORDER.size() : i;
	}

	private static int indexOf(List<GeneSpec> genes, String name) {
		for (int i = 0; i < genes.size(); i++) if (genes.get(i).name().equals(name)) return i;
		return genes.size();
	}
}
