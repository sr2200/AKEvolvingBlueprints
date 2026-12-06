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
 * 石灯籠の組み立て（段階12g、design.md 2.17）。台・竿（柱）・火袋（明かり）・笠・宝珠を、敷地の真ん中に積む。部屋は無い。
 * 台と竿は土台の材料、笠は土台の材料か屋根の材料。
 */
public final class StoneLanternLayout implements LayoutBuilder, Attachable {
	public static final String ID = "stone_lantern";
	public static final Site MIN_SITE = new Site(3, 3, 5);

	private static final KindSpec SPEC = new KindSpec(ID, MaterialGenes.withColors(SmallKit.concat(List.of(
			GeneSpec.of("post_height", "shape", 1, 4, 2),
			GeneSpec.of("base", "shape", 0, 1, 1),
			new GeneSpec("cap_shape", "roof", 0, 1, 0, true),
			GeneSpec.of("finial", "decoration", 0, 1, 1)),
			SmallKit.materials("base_mat", "roof_mat"),
			List.of(GeneSpec.of("weathering", "decoration", 0, 2, 0)))));

	/** 小屋の庭に置く時の読み方（大きさ・高さ・形の型・屋根の型。段階12g）。 */
	private static final List<Reading> READINGS = java.util.Arrays.asList(new Reading("base", 0, 1, 1), new Reading("post_height", 1, 2, 3), null, new Reading("cap_shape", 0, 1, 1));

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

	/** 石灯籠を数で表したもの。 */
	public static final class Plan extends BuildingPlan {
		public int height;
		/** 台（3×3 の段）を置くか。 */
		public boolean base;
		/** 笠（0 石・1 屋根の材料）。 */
		public int cap;
		public boolean finial;

		Plan(Genome g, Site site, MaterialLookup lookup) {
			super(g, site, lookup);
			height = gene(g, "post_height", 2, 1, Site.MAX_HEIGHT);
			base = g.get("base", 1) > 0;
			cap = Math.floorMod(g.get("cap_shape", 0), 2);
			finial = g.get("finial", 1) > 0;
		}

		/** 明かりの段。 */
		int lampY() {
			return 1 + height;
		}

		int topY() {
			return lampY() + (cap == 1 ? 2 : 1) + (finial ? 1 : 0);
		}

		List<String> fit() {
			List<String> fixes = new ArrayList<>();
			if (base && (site.width() < 3 || site.depth() < 3)) {
				base = false;
				fixes.add("fit_site");
			}
			boolean tall = false;
			for (int guard = 0; guard < 20 && topY() > site.height() - 1; guard++) {
				tall = true;
				if (finial) finial = false;
				else if (cap == 1) cap = 0;
				else if (height > 1) height--;
				else break;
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
		int cx = (site.width() - 1) / 2, cz = (site.depth() - 1) / 2;
		// 台：地面の段に 3×3（低い台）
		if (p.base) for (int x = cx - 1; x <= cx + 1; x++) for (int z = cz - 1; z <= cz + 1; z++) g.set(x, 0, z, FOUNDATION);
		for (int y = 1; y < p.lampY(); y++) g.set(cx, y, cz, FOUNDATION);
		int ly = p.lampY();
		g.set(cx, ly, cz, DECOR_LAMP);
		// 笠：明かりの上に 3×3 の、まん中へ上る階段（0 石・1 屋根の材料）。まん中は全部のブロック
		int cy = ly + 1;
		boolean stone = p.cap == 0;
		if (site.width() >= 3 && site.depth() >= 3) {
			for (int x = cx - 1; x <= cx + 1; x++) {
				for (int z = cz - 1; z <= cz + 1; z++) {
					if (x == cx && z == cz) continue;
					Dir d = z < cz ? Dir.SOUTH : z > cz ? Dir.NORTH : x < cx ? Dir.EAST : Dir.WEST;
					g.set(x, cy, z, Cell.of(stone ? BASE_STAIR : ROOF, d));
				}
			}
		}
		g.set(cx, cy, cz, stone ? FOUNDATION : ROOF_TOP);
		int top = cy;
		if (!stone) g.set(cx, ++top, cz, ROOF_EDGE);
		if (p.finial) g.set(cx, top + 1, cz, FENCE);
		Roof.matchVanilla(g);
		Weathering.apply(g, p.weathering, p.materials);
		return new Layout(g, SmallKit.frontStart(site), List.of(), List.of(), p.materials, fixes);
	}
}
