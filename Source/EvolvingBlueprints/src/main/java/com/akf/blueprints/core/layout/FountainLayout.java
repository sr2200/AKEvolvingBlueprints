package com.akf.blueprints.core.layout;

import static com.akf.blueprints.core.layout.BuildingRole.*;

import com.akf.blueprints.core.shared.gene.GeneSpec;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.gene.KindSpec;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

/**
 * 噴水の組み立て（R49、design.md 2.16）。水盤の真ん中に柱を立て、皿を1〜2段のせる。いちばん上の皿に水を張る。
 * 部屋は無い。
 */
public final class FountainLayout implements LayoutBuilder, Attachable {
	public static final String ID = "fountain";
	public static final Site MIN_SITE = new Site(3, 3, 3);

	private static final KindSpec SPEC = new KindSpec(ID, MaterialGenes.withColors(SmallKit.concat(List.of(
			new GeneSpec("plan", "shape", 0, 2, 0, true),
			GeneSpec.of("size", "shape", 3, 13, 7),
			GeneSpec.of("rim_height", "shape", 1, 2, 1),
			GeneSpec.of("tiers", "shape", 0, 2, 1),
			GeneSpec.of("column", "shape", 1, 4, 2),
			GeneSpec.of("foundation", "shape", 0, 1, 0)),
			SmallKit.materials("wall", "accent", "base_mat", "trim_mat", "wall_mix_mat"),
			List.of(GeneSpec.of("spout", "decoration", 0, 1, 1),
					GeneSpec.of("lights", "decoration", 0, 1, 0),
					GeneSpec.of("planters", "decoration", 0, 1, 0),
					GeneSpec.of("wall_mix", "decoration", 0, 3, 0),
					GeneSpec.of("weathering", "decoration", 0, 2, 0)))));

	@Override
	public String id() {
		return ID;
	}

	@Override
	public KindSpec defaultSpec() {
		return SPEC;
	}

	/** 小屋に付ける時の読み方（R51、design.md 2.16「付ける物ごとの読み方」）。 */
	private static final List<Reading> READINGS = Arrays.asList(new Reading("size", 3, 5, 7), new Reading("tiers", 0, 1, 2), new Reading("plan", 0, 1, 2), new Reading("spout", 0, 1, 1));

	@Override
	public Set<Attachment.Mode> attachModes() {
		return Set.of(Attachment.Mode.YARD);
	}

	@Override
	public List<Reading> attachReadings() {
		return READINGS;
	}

	@Override
	public Site minSite() {
		return MIN_SITE;
	}

	/** 噴水を数で表したもの。 */
	public static final class Plan extends BuildingPlan {
		/** 平面（0 四角・1 角を落とした四角・2 八角）。 */
		public int plan;
		public int size;
		public int rim;
		public int tiers;
		public int column;
		public boolean ring;
		public boolean spout;
		public boolean lights;
		public boolean planters;

		Plan(Genome g, Site site, MaterialLookup lookup) {
			super(g, site, lookup);
			plan = gene(g, "plan", 0, 0, 2);
			size = gene(g, "size", 7, 1, Site.MAX_SIDE);
			rim = gene(g, "rim_height", 1, 1, 2);
			tiers = gene(g, "tiers", 1, 0, 2);
			column = gene(g, "column", 2, 1, 8);
			ring = g.get("foundation", 0) > 0;
			spout = g.get("spout", 1) > 0;
			lights = g.get("lights", 0) > 0;
			planters = g.get("planters", 0) > 0;
		}

		int cut() {
			return SmallKit.cut(plan, size);
		}

		/** 大きさで置ける皿の段の数（5 から 1段、9 から 2段）。 */
		int tierCount() {
			return Math.min(tiers, size >= 9 ? 2 : size >= 5 ? 1 : 0);
		}

		/** 皿の段（下から）。 */
		int plateY(int tier) {
			return rim + (tier + 1) * (column + 1);
		}

		int topY() {
			int t = tierCount();
			int top = rim + (lights ? 1 : 0);
			if (t > 0) top = Math.max(top, plateY(t - 1) + (spout ? 1 : 0));
			return top;
		}

		List<String> fit() {
			List<String> fixes = new ArrayList<>();
			int side = Math.min(site.width(), site.depth());
			int s = Math.max(3, Math.min(size, side));
			if (s != size || (ring || planters) && s + 2 > side) {
				size = s;
				if (s + 2 > side) ring = planters = false;
				fixes.add("fit_site");
			}
			boolean changed = false;
			for (int guard = 0; guard < 50 && topY() > site.height() - 1; guard++) {
				changed = true;
				if (spout && tierCount() > 0) spout = false;
				else if (column > 1 && tierCount() > 0) column--;
				else if (tierCount() > 0) tiers = tierCount() - 1;
				else if (rim > 1) rim--;
				else if (lights) lights = false;
				else break;
			}
			if (changed) fixes.add("fit_height");
			return fixes;
		}
	}

	public Plan plan(Genome genome, Site site, MaterialLookup materials, List<String> fixes) {
		Plan p = new Plan(genome, site, materials);
		fixes.addAll(p.fit());
		return p;
	}

	@Override
	public Layout build(Genome genome, Site site, MaterialLookup materials) {
		List<String> fixes = new ArrayList<>();
		Plan p = plan(genome, site, materials, fixes);
		int s = p.size, c = p.cut(), r = p.rim, t = p.tierCount();
		RoleGrid g = new RoleGrid(site.width(), site.height(), site.depth(), KEEP);
		int x0 = (site.width() - s) / 2, z0 = (site.depth() - s) / 2;
		int cx = x0 + s / 2, cz = z0 + s / 2;

		SmallKit.basin(g, x0, z0, s, c, r, r >= 2 ? ROOF_TRIM_EDGE : null);
		if (p.ring) SmallKit.ring(g, x0, z0, s, c, 0, FOUNDATION);
		if (p.planters) {
			SmallKit.ring(g, x0, z0, s, c, 1, DECOR_PLANTER);
			g.set(cx, 1, z0 + s, AIR);
		}

		int below = 0;
		for (int k = 0; k < t; k++) {
			int py = p.plateY(k);
			// 柱：水盤の底（または下の皿）から皿の下まで
			for (int y = below + 1; y < py; y++) g.set(cx, y, cz, ACCENT);
			int half = k == 0 && t == 2 ? 2 : 1;
			SmallKit.fill(g, cx - half, py, cz - half, cx + half, py, cz + half, WALL);
			below = py;
		}
		if (t > 0 && p.spout) {
			int sy = below + 1;
			SmallKit.fill(g, cx - 1, sy, cz - 1, cx + 1, sy, cz + 1, WALL);
			g.set(cx, sy, cz, WATER);
		}
		if (p.lights) {
			for (int[] v : SmallKit.vertices(s, c)) g.set(x0 + v[0], r + 1, z0 + v[1], DECOR_LAMP);
		}

		WallMix.apply(g, p.wallMix, p.materials, 1);
		Weathering.apply(g, p.weathering, p.materials);
		return new Layout(g, SmallKit.frontStart(site), List.of(), List.of(), p.materials, fixes);
	}
}
