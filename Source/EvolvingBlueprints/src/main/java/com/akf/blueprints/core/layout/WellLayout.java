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
 * 井戸の組み立て（R49、design.md 2.16）。地面の段に底、縁の中に水1段。屋根があれば、縁の左右の真ん中に柱を立て、梁と屋根を載せる。
 * 部屋は無い（屋根の下は外として扱う）。
 */
public final class WellLayout implements LayoutBuilder, Attachable {
	public static final String ID = "well";
	public static final Site MIN_SITE = new Site(3, 3, 4);
	static final int MAX_PITCH = 6;

	private static final KindSpec SPEC = new KindSpec(ID, MaterialGenes.withColors(SmallKit.concat(List.of(
			new GeneSpec("plan", "shape", 0, 1, 0, true),
			GeneSpec.of("size", "shape", 3, 7, 5),
			GeneSpec.of("rim_height", "shape", 1, 3, 1),
			GeneSpec.of("foundation", "shape", 0, 1, 0),
			new GeneSpec("roof_shape", "roof", 0, 3, 1, true),
			GeneSpec.of("roof_pitch", "roof", 1, 3, 1),
			GeneSpec.of("roof_trim", "roof", 0, 1, 0)),
			SmallKit.materials("wall", "frame", "roof_mat", "base_mat", "trim_mat", "wall_mix_mat"),
			List.of(GeneSpec.of("windlass", "decoration", 0, 1, 1),
			GeneSpec.of("planters", "decoration", 0, 1, 0),
			GeneSpec.of("lights", "decoration", 0, 1, 0),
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
	private static final List<Reading> READINGS = Arrays.asList(new Reading("size", 3, 5, 7), new Reading("rim_height", 1, 2, 3), new Reading("plan", 0, 1, 1), new Reading("roof_shape", 0, 1, 2));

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

	/** 井戸を数で表したもの。 */
	public static final class Plan extends BuildingPlan {
		/** 平面（0 四角・1 丸）。 */
		public int plan;
		public int size;
		public int rim;
		public boolean ring;
		public boolean planters;
		/** 屋根（null ならなし）。 */
		public RoofShape roof;
		public int pitch;
		public boolean roofTrim;
		public boolean windlass;
		public boolean lights;

		Plan(Genome g, Site site, MaterialLookup lookup) {
			super(g, site, lookup);
			plan = gene(g, "plan", 0, 0, 1);
			size = gene(g, "size", 5, 1, Site.MAX_SIDE);
			rim = gene(g, "rim_height", 1, 1, 3);
			ring = g.get("foundation", 0) > 0;
			planters = g.get("planters", 0) > 0;
			roof = switch (Math.floorMod(g.get("roof_shape", 1), 4)) {
				case 1 -> RoofShape.GABLE;
				case 2 -> RoofShape.SPIRE;
				case 3 -> RoofShape.FLAT;
				default -> null;
			};
			pitch = gene(g, "roof_pitch", 1, 1, MAX_PITCH);
			roofTrim = g.get("roof_trim", 0) > 0;
			windlass = g.get("windlass", 1) > 0;
			lights = g.get("lights", 0) > 0;
		}

		int cut() {
			return SmallKit.cut(plan == 1 ? 2 : 0, size);
		}

		int[][] levels() {
			return Roof.levels(roof, size, size, pitch, true);
		}

		/** 梁の段。 */
		int beamY() {
			return rim + 3;
		}

		int topY() {
			if (roof == null) return rim + (lights ? 1 : 0);
			return beamY() + 1 + Roof.max(levels());
		}

		/** 敷地に収める。変えた決まりの名前を返す。 */
		List<String> fit() {
			List<String> fixes = new ArrayList<>();
			int side = Math.min(site.width(), site.depth());
			int s = Math.max(3, Math.min(size, side));
			boolean wantRing = ring || planters;
			if (s != size || wantRing && s + 2 > side) {
				size = s;
				if (s + 2 > side) ring = planters = false;
				fixes.add("fit_site");
			}
			boolean changed = false;
			for (int guard = 0; guard < 50 && topY() > site.height() - 1; guard++) {
				changed = true;
				if (roof != null && SmallKit.usesPitch(roof) && pitch < MAX_PITCH && Roof.max(levels()) > 0) pitch++;
				else if (rim > 1) rim--;
				else if (roof != null) roof = null;
				else if (lights) lights = false;
				else break;
			}
			if (changed) fixes.add("fit_height");
			if (roof == null) windlass = false;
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
		int s = p.size, c = p.cut(), r = p.rim;
		RoleGrid g = new RoleGrid(site.width(), site.height(), site.depth(), KEEP);
		int x0 = (site.width() - s) / 2, z0 = (site.depth() - s) / 2;
		int zm = z0 + s / 2;

		SmallKit.basin(g, x0, z0, s, c, r, null);
		if (p.ring) SmallKit.ring(g, x0, z0, s, c, 0, FOUNDATION);
		if (p.planters) {
			SmallKit.ring(g, x0, z0, s, c, 1, DECOR_PLANTER);
			// 正面の真ん中はあける
			g.set(x0 + s / 2, 1, z0 + s, AIR);
		}

		if (p.roof != null) {
			int by = p.beamY();
			int[][] lv = p.levels();
			// 水の上・屋根の下を空気にする
			for (int i = 0; i < s; i++) {
				for (int j = 0; j < s; j++) {
					if (!SmallKit.inside(s, c, i, j)) continue;
					for (int y = r + 1; y <= by + lv[i][j]; y++) g.set(x0 + i, y, z0 + j, AIR);
				}
			}
			for (int x : new int[] {x0, x0 + s - 1}) for (int y = r + 1; y < by; y++) g.set(x, y, zm, FENCE);
			for (int x = x0; x < x0 + s; x++) g.set(x, by, zm, FRAME);
			Roof.place(g, x0, z0, lv, by + 1, p.roof);
			// 切妻の三角（柱の上）を梁の材料で埋める
			if (p.roof == RoofShape.GABLE) {
				for (int x : new int[] {x0, x0 + s - 1}) for (int j = 0; j < s; j++) for (int y = by + 1; y <= by + lv[x - x0][j]; y++) g.set(x, y, z0 + j, FRAME);
			}
			if (p.roofTrim) Roof.trim(g, x0, z0, lv, by + 1);
			if (p.windlass) for (int y = r + 1; y < by; y++) g.set(x0 + s / 2, y, zm, CHAIN);
		}
		if (p.lights) {
			for (int i : new int[] {c, s - 1 - c}) g.set(x0 + i, r + 1, z0 + s - 1, DECOR_LAMP);
		}

		WallMix.apply(g, p.wallMix, p.materials, 1);
		Weathering.apply(g, p.weathering, p.materials);
		return new Layout(g, SmallKit.frontStart(site), List.of(), List.of(), p.materials, fixes);
	}
}
