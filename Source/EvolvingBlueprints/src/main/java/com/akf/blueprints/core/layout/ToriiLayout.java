package com.akf.blueprints.core.layout;

import static com.akf.blueprints.core.layout.BuildingRole.*;

import com.akf.blueprints.core.shared.gene.GeneSpec;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.gene.KindSpec;
import com.akf.blueprints.core.shared.grid.Cell;
import com.akf.blueprints.core.shared.grid.Dir;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import java.util.ArrayList;
import java.util.List;

/**
 * 鳥居の組み立て（段階12g、design.md 2.17）。敷地の真ん中に、東西に並ぶ2本の柱と、上の横木（笠木と島木）、2本目の横木（貫）を置く。部屋は無い。
 * 柱と横木は差し色、笠木は屋根の材料。正面（南）から柱の間を通れる。
 */
public final class ToriiLayout implements LayoutBuilder, Attachable {
	public static final String ID = "torii";
	public static final Site MIN_SITE = new Site(7, 1, 6);

	private static final KindSpec SPEC = new KindSpec(ID, MaterialGenes.withColors(SmallKit.concat(List.of(
			GeneSpec.of("span", "shape", 1, 9, 3),
			GeneSpec.of("pillar_height", "shape", 3, 9, 5),
			GeneSpec.of("pillar_base", "shape", 0, 1, 1),
			new GeneSpec("kasagi", "roof", 0, 1, 1, true),
			GeneSpec.of("nuki", "decoration", 0, 1, 1)),
			SmallKit.materials("accent", "roof_mat", "base_mat"),
			List.of(GeneSpec.of("weathering", "decoration", 0, 2, 0)))));

	/** 小屋の庭に置く時の読み方（大きさ・高さ・形の型・屋根の型。段階12g）。 */
	private static final List<Reading> READINGS = java.util.Arrays.asList(new Reading("span", 1, 3, 5), new Reading("pillar_height", 4, 5, 7), new Reading("nuki", 0, 1, 1),
			new Reading("kasagi", 0, 1, 1));

	@Override
	public java.util.Set<Attachment.Mode> attachModes() {
		return java.util.Set.of(Attachment.Mode.YARD);
	}

	@Override
	public List<Reading> attachReadings() {
		return READINGS;
	}

	@Override
	public String id() {
		return ID;
	}

	@Override
	public KindSpec defaultSpec() {
		return SPEC;
	}

	@Override
	public Site minSite() {
		return MIN_SITE;
	}

	/** 鳥居を数で表したもの。 */
	public static final class Plan extends BuildingPlan {
		/** 柱の間（通れる幅。奇数）。 */
		public int span;
		/** 柱の高さ（地面の上から、島木の下まで）。 */
		public int height;
		public boolean pillarBase;
		/** 笠木（0 まっすぐ・1 はしが反る）。 */
		public int kasagi;
		public boolean nuki;

		Plan(Genome g, Site site, MaterialLookup lookup) {
			super(g, site, lookup);
			int s = gene(g, "span", 3, 1, Site.MAX_SIDE);
			span = s % 2 == 0 ? s - 1 : s;
			height = gene(g, "pillar_height", 5, 2, Site.MAX_HEIGHT);
			pillarBase = g.get("pillar_base", 1) > 0;
			kasagi = Math.floorMod(g.get("kasagi", 1), 2);
			nuki = g.get("nuki", 1) > 0;
		}

		/** 柱の、真ん中からの離れ。 */
		int half() {
			return span / 2 + 1;
		}

		/** 横の広さ（笠木のはしまで）。 */
		int width() {
			return 2 * half() + 5;
		}

		/** 笠木の段。 */
		int topY() {
			return height + 2;
		}

		List<String> fit() {
			List<String> fixes = new ArrayList<>();
			boolean wide = false;
			while (width() > site.width() && span > 1) {
				span -= 2;
				wide = true;
			}
			if (wide) fixes.add("fit_site");
			boolean tall = false;
			while (topY() > site.height() - 1 && height > 2) {
				height--;
				tall = true;
			}
			if (nuki && height < 3) {
				nuki = false;
				tall = true;
			}
			if (tall) fixes.add("fit_height");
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
		int cx = (site.width() - 1) / 2, cz = (site.depth() - 1) / 2, h = p.half();
		int beam = p.height + 1, top = p.topY();
		for (int x : new int[] {cx - h, cx + h}) {
			if (p.pillarBase) g.set(x, 0, cz, FOUNDATION);
			for (int y = 1; y <= p.height; y++) g.set(x, y, cz, ACCENT);
		}
		// 貫（2本目の横木）：柱の外へ1マス出す。真ん中に額束
		if (p.nuki) {
			int ny = p.height - 1;
			for (int x = cx - h - 1; x <= cx + h + 1; x++) g.set(x, ny, cz, ACCENT);
			for (int y = ny + 1; y <= p.height; y++) g.set(cx, y, cz, ACCENT);
		}
		// 島木と笠木
		for (int x = cx - h - 1; x <= cx + h + 1; x++) g.set(x, beam, cz, ACCENT);
		for (int x = cx - h - 1; x <= cx + h + 1; x++) g.set(x, top, cz, ROOF_TOP);
		if (p.kasagi == 1) {
			g.set(cx - h - 2, top, cz, Cell.of(ROOF, Dir.WEST));
			g.set(cx + h + 2, top, cz, Cell.of(ROOF, Dir.EAST));
		} else {
			g.set(cx - h - 2, top, cz, ROOF_EDGE);
			g.set(cx + h + 2, top, cz, ROOF_EDGE);
		}
		Weathering.apply(g, p.weathering, p.materials);
		return new Layout(g, SmallKit.frontStart(site), List.of(), List.of(), p.materials, fixes);
	}
}
