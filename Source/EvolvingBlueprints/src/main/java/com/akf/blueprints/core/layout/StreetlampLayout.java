package com.akf.blueprints.core.layout;

import static com.akf.blueprints.core.layout.BuildingRole.*;

import com.akf.blueprints.core.shared.gene.GeneSpec;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.gene.KindSpec;
import com.akf.blueprints.core.shared.grid.Cell;
import com.akf.blueprints.core.shared.grid.Dir;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

/**
 * 街灯の組み立て（R49、design.md 2.16）。敷地の真ん中に柱を1本立て、上か腕の先に明かりを付ける。部屋は無い。
 */
public final class StreetlampLayout implements LayoutBuilder, Attachable {
	public static final String ID = "streetlamp";
	public static final Site MIN_SITE = new Site(1, 1, 3);

	private static final KindSpec SPEC = new KindSpec(ID, MaterialGenes.withColors(SmallKit.concat(List.of(
			new GeneSpec("post", "shape", 0, 1, 0, true),
			GeneSpec.of("post_height", "shape", 2, 6, 3),
			GeneSpec.of("base", "shape", 0, 2, 1)),
			SmallKit.materials("frame", "base_mat", "trim_mat"),
			List.of(new GeneSpec("arms", "decoration", 0, 2, 0, true),
					GeneSpec.of("cap", "decoration", 0, 1, 1)))));

	@Override
	public String id() {
		return ID;
	}

	@Override
	public KindSpec defaultSpec() {
		return SPEC;
	}

	/** 小屋に付ける時の読み方（R51、design.md 2.16「付ける物ごとの読み方」）。 */
	private static final List<Reading> READINGS = Arrays.asList(new Reading("arms", 0, 1, 2), new Reading("post_height", 3, 4, 5), new Reading("post", 0, 1, 0), new Reading("cap", 0, 1, 1));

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

	/** 街灯を数で表したもの。 */
	public static final class Plan extends BuildingPlan {
		/** 柱（0 細い・1 太い）。 */
		public int post;
		public int height;
		/** 根元（0 なし・1 台・2 台と階段）。 */
		public int base;
		/** 腕（0 なし・1 片側・2 両側）。 */
		public int arms;
		public boolean cap;

		Plan(Genome g, Site site, MaterialLookup lookup) {
			super(g, site, lookup);
			post = gene(g, "post", 0, 0, 1);
			height = gene(g, "post_height", 3, 1, Site.MAX_HEIGHT);
			base = gene(g, "base", 1, 0, 2);
			arms = gene(g, "arms", 0, 0, 2);
			cap = g.get("cap", 1) > 0;
		}

		int baseY() {
			return base > 0 ? 1 : 0;
		}

		/** 柱のいちばん上の段。 */
		int postTop() {
			return baseY() + height - 1;
		}

		int topY() {
			int top = arms > 0 ? postTop() : postTop() + 1;
			return top + (cap ? 1 : 0);
		}

		List<String> fit() {
			List<String> fixes = new ArrayList<>();
			int w = site.width(), d = site.depth();
			boolean siteChanged = false;
			if (base == 2 && (w < 3 || d < 3)) {
				base = 1;
				siteChanged = true;
			}
			int maxArms = w >= 3 ? 2 : w >= 2 ? 1 : 0;
			if (arms > maxArms) {
				arms = maxArms;
				siteChanged = true;
			}
			if (siteChanged) fixes.add("fit_site");
			boolean changed = false;
			for (int guard = 0; guard < Site.MAX_HEIGHT * 2 && (topY() > site.height() - 1 || arms > 0 && height < 3); guard++) {
				changed = true;
				if (arms > 0 && height < 3) arms = 0;
				else if (cap) cap = false;
				else if (height > (arms > 0 ? 3 : 1)) height--;
				else if (arms > 0) arms = 0;
				else if (base > 0) base = 0;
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
		RoleGrid g = new RoleGrid(site.width(), site.height(), site.depth(), KEEP);
		int cx = (site.width() - 1) / 2, cz = (site.depth() - 1) / 2;
		int yb = p.baseY(), top = p.postTop();

		if (p.base > 0) g.set(cx, 0, cz, FOUNDATION);
		if (p.base == 2) {
			for (Dir d : Dir.values()) g.set(cx + d.dx(), 0, cz + d.dz(), Cell.of(DECOR_POST_BASE, d.opposite()));
		}
		for (int y = yb; y <= top; y++) g.set(cx, y, cz, p.post == 1 && y < top ? FRAME : FENCE);

		if (p.arms > 0) {
			int[] xs = p.arms == 2 ? new int[] {cx + 1, cx - 1} : new int[] {cx + 1};
			for (int x : xs) {
				g.set(x, top, cz, FENCE);
				int lampY = top - 1;
				if (top - 2 >= yb + 1) {
					g.set(x, top - 1, cz, CHAIN);
					lampY = top - 2;
				}
				g.set(x, lampY, cz, DECOR_LAMP_HANGING);
			}
			if (p.cap) g.set(cx, top + 1, cz, ROOF_TRIM_EDGE);
		} else {
			g.set(cx, top + 1, cz, DECOR_LAMP);
			if (p.cap) g.set(cx, top + 2, cz, ROOF_TRIM_EDGE);
		}

		Weathering.apply(g, p.weathering, p.materials);
		return new Layout(g, SmallKit.frontStart(site), List.of(), List.of(), p.materials, fixes);
	}
}
