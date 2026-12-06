package com.akf.blueprints.core.layout;

import com.akf.blueprints.core.evolve.Appearance;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.grid.Cell;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * 組み立てて比べる見た目の違い（R39、design.md 2.14）。マスごとに「役割・向き・角の形・使う材料の番号」を比べ、
 * 違うマスの数 ÷ ブロックのあるマスの数（多い方）を百分率にする。大きさが違えば 100。
 * 組み立てた結果は、この入れ物の中で覚える（1回の「次の世代へ」の間だけ使う）。
 */
public final class LayoutAppearance implements Appearance {
	/** 覚える組み立ての数の上（それをこえたら忘れる）。 */
	private static final int CACHE_LIMIT = 256;

	private final LayoutBuilder builder;
	private final Site site;
	private final MaterialLookup lookup;
	private final Map<Genome, Layout> cache = new HashMap<>();

	public LayoutAppearance(LayoutBuilder builder, Site site, MaterialLookup lookup) {
		this.builder = Objects.requireNonNull(builder);
		this.site = Objects.requireNonNull(site);
		this.lookup = Objects.requireNonNull(lookup);
	}

	@Override
	public int difference(Genome a, Genome b) {
		if (a.equals(b)) return 0;
		// 材料は ID で比べる（色でしぼると、同じ番号でも材料が違う。R63）
		MaterialLookup la = lookup.forGenome(a), lb = lookup.forGenome(b);
		return difference(layout(a), layout(b), (gene, i) -> key(la, gene, i), (gene, i) -> key(lb, gene, i));
	}

	private static String key(MaterialLookup lookup, String gene, int index) {
		String id = lookup.material(gene, index);
		return id == null ? String.valueOf(index) : id;
	}

	private Layout layout(Genome g) {
		Layout l = cache.get(g);
		if (l == null) {
			if (cache.size() >= CACHE_LIMIT) cache.clear();
			l = builder.build(g, site, lookup);
			cache.put(g, l);
		}
		return l;
	}

	/** 2つの組み立ての見た目の違い（0〜100）。 */
	public static int difference(Layout a, Layout b) {
		return difference(a, b, (gene, i) -> String.valueOf(i), (gene, i) -> String.valueOf(i));
	}

	/** 材料を {@code ma}・{@code mb}（遺伝子の名前と番号 → 比べる鍵）で比べる見た目の違い。 */
	static int difference(Layout a, Layout b, MaterialLookup ma, MaterialLookup mb) {
		RoleGrid ga = a.grid(), gb = b.grid();
		if (ga.width() != gb.width() || ga.height() != gb.height() || ga.depth() != gb.depth()) return 100;
		int diff = 0, solidA = 0, solidB = 0;
		for (int x = 0; x < ga.width(); x++) {
			for (int y = 0; y < ga.height(); y++) {
				for (int z = 0; z < ga.depth(); z++) {
					Cell ca = fresh(ga.get(x, y, z)), cb = fresh(gb.get(x, y, z));
					if (ca.role().solid()) solidA++;
					if (cb.role().solid()) solidB++;
					if (!ca.role().solid() && !cb.role().solid()) continue;
					if (!ca.equals(cb) || !java.util.Objects.equals(material(a, ca, ma), material(b, cb, mb))) diff++;
				}
			}
		}
		int solid = Math.max(1, Math.max(solidA, solidB));
		return (int) Math.min(100, (diff * 100L + solid - 1) / solid);
	}

	/**
	 * 古びたマスを元の役割にしたマス（R37）。古び具合は見た目の違いに数えない：古びない材料（木など）では見た目が変わらず、
	 * 古び具合だけ違う案が「違う案」として並ぶのを防ぐため（design.md 2.13）。
	 */
	private static Cell fresh(Cell c) {
		if (!(c.role() instanceof BuildingRole r) || r.fresh() == r) return c;
		return Cell.of(r.fresh());
	}

	/** マスの材料の鍵（材料を使わない役割は null）。 */
	private static String material(Layout l, Cell c, MaterialLookup keys) {
		if (!(c.role() instanceof BuildingRole r)) return null;
		String gene = r.materialGene();
		return gene == null ? null : keys.material(gene, l.materials().getOrDefault(gene, 0));
	}
}
