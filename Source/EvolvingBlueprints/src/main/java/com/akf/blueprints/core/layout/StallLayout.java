package com.akf.blueprints.core.layout;

import static com.akf.blueprints.core.layout.BuildingRole.*;

import com.akf.blueprints.core.shared.gene.GeneSpec;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.gene.KindSpec;
import com.akf.blueprints.core.shared.grid.Cell;
import com.akf.blueprints.core.shared.grid.Dir;
import com.akf.blueprints.core.shared.grid.Pos;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

/**
 * 屋台の組み立て（R49、design.md 2.16）。4本の柱と屋根、正面（南）に売り台。売る人は裏（北）から入る。
 * 部屋は売り台の後ろの段。
 */
public final class StallLayout implements LayoutBuilder, Attachable {
	public static final String ID = "stall";
	public static final Site MIN_SITE = new Site(3, 3, 4);
	/** 屋根の形の番号：日よけ（布の段々）。 */
	static final int AWNING_ROOF = 0;

	private static final KindSpec SPEC = new KindSpec(ID, MaterialGenes.withColors(SmallKit.concat(List.of(
			GeneSpec.of("width", "shape", 3, 7, 5),
			GeneSpec.of("depth", "shape", 2, 4, 3),
			GeneSpec.of("post_height", "shape", 2, 3, 3),
			new GeneSpec("roof_shape", "roof", 0, 2, 0, true),
			GeneSpec.of("awning_front", "roof", 0, 1, 0),
			new GeneSpec("counter", "openings", 0, 1, 0, true)),
			SmallKit.materials("frame", "floor", "roof_mat", "accent", "trim_mat"),
			List.of(GeneSpec.of("goods", "decoration", 0, 2, 1),
					GeneSpec.of("lights", "decoration", 0, 1, 0),
					GeneSpec.of("banner", "decoration", 0, 1, 0)))));

	@Override
	public String id() {
		return ID;
	}

	@Override
	public KindSpec defaultSpec() {
		return SPEC;
	}

	/** 小屋に付ける時の読み方（R51、design.md 2.16「付ける物ごとの読み方」）。 */
	private static final List<Reading> READINGS = Arrays.asList(new Reading("width", 3, 4, 5), new Reading("post_height", 2, 2, 3), new Reading("counter", 0, 0, 1), new Reading("roof_shape", 0, 1, 2));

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

	/** 屋台を数で表したもの。 */
	public static final class Plan extends BuildingPlan {
		public int width;
		public int depth;
		public int postHeight;
		/** 売り台（0 板・1 たると板）。 */
		public int counter;
		/** 屋根の形の番号（0 日よけ・1 片流れ・2 切妻）。 */
		public int roofShape;
		public boolean awningFront;
		/** 品物（0 なし・1 少し・2 たくさん）。 */
		public int goods;
		public boolean lights;
		public boolean banner;
		/** 屋根の傾き（遺伝子ではない。高さに収める時にゆるくする）。 */
		public int pitch = 1;

		Plan(Genome g, Site site, MaterialLookup lookup) {
			super(g, site, lookup);
			width = gene(g, "width", 5, 3, Site.MAX_SIDE);
			depth = gene(g, "depth", 3, 2, Site.MAX_SIDE);
			postHeight = gene(g, "post_height", 3, 2, 3);
			counter = gene(g, "counter", 0, 0, 1);
			roofShape = gene(g, "roof_shape", 0, 0, 2);
			awningFront = g.get("awning_front", 0) > 0;
			goods = gene(g, "goods", 1, 0, 2);
			lights = g.get("lights", 0) > 0;
			banner = g.get("banner", 0) > 0;
		}

		/** 正面の前に1マスあけるか（日よけの前・旗）。 */
		boolean frontMargin() {
			return awningFront || banner;
		}

		/** 売り台の上の段。 */
		int counterTop() {
			return counter == 1 ? 3 : 2;
		}

		int[][] levels() {
			if (roofShape == AWNING_ROOF) {
				int[][] lv = new int[width][depth];
				for (int i = 0; i < width; i++) for (int j = 0; j < depth; j++) lv[i][j] = (depth - 1 - j) / pitch;
				return lv;
			}
			return Roof.levels(roofShape == 1 ? RoofShape.SHED : RoofShape.GABLE, width, depth, pitch, true);
		}

		int topY() {
			return postHeight + 1 + Roof.max(levels());
		}

		List<String> fit() {
			List<String> fixes = new ArrayList<>();
			int w = Math.max(3, Math.min(width, site.width()));
			int room = site.depth() - 1; // 裏の1マス
			if (frontMargin() && room - 1 < 2) {
				awningFront = banner = false;
				fixes.add("fit_site");
			}
			int d = Math.max(2, Math.min(depth, room - (frontMargin() ? 1 : 0)));
			if (w != width || d != depth) {
				width = w;
				depth = d;
				if (!fixes.contains("fit_site")) fixes.add("fit_site");
			}
			boolean changed = false;
			for (int guard = 0; guard < 50 && topY() > site.height() - 1; guard++) {
				changed = true;
				if (pitch < Site.MAX_SIDE && Roof.max(levels()) > 0) pitch++;
				else if (postHeight > 2) postHeight--;
				else break;
			}
			if (changed) fixes.add("fit_height");
			// 板の売り台に品物をのせると、低い屋根にぶつかる
			if (counter == 1 && postHeight < 3) counter = 0;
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
		int w = p.width, d = p.depth, ph = p.postHeight;
		RoleGrid g = new RoleGrid(site.width(), site.height(), site.depth(), KEEP);
		int total = 1 + d + (p.frontMargin() ? 1 : 0);
		int x0 = (site.width() - w) / 2, z0 = (site.depth() - total) / 2 + 1;
		int x1 = x0 + w - 1, front = z0 + d - 1, cx = x0 + w / 2;
		int[][] lv = p.levels();

		for (int x = x0; x <= x1; x++) {
			for (int z = z0; z <= front; z++) {
				g.set(x, 0, z, FLOOR);
				for (int y = 1; y <= ph + lv[x - x0][z - z0]; y++) g.set(x, y, z, AIR);
			}
		}
		for (int x : new int[] {x0, x1}) for (int z : new int[] {z0, front}) for (int y = 1; y <= ph; y++) g.set(x, y, z, FRAME);

		// 売り台と品物
		for (int x = x0 + 1; x <= x1 - 1; x++) {
			if (p.counter == 1) {
				g.set(x, 1, front, DECOR_GOODS);
				g.set(x, 2, front, ROOF_TRIM_EDGE);
			} else {
				g.set(x, 1, front, ACCENT);
			}
			if (x == cx) continue;
			boolean put = p.goods == 2 || p.goods == 1 && (x - x0) % 3 == 1;
			if (put) g.set(x, p.counterTop(), front, DECOR_GOODS);
		}

		// 屋根
		if (p.roofShape == AWNING_ROOF) {
			for (int i = 0; i < w; i++) {
				Dir stripe = i % 2 == 0 ? Dir.NORTH : Dir.EAST;
				for (int j = 0; j < d; j++) g.set(x0 + i, ph + 1 + lv[i][j], z0 + j, Cell.of(AWNING, stripe));
			}
		} else {
			RoofShape shape = p.roofShape == 1 ? RoofShape.SHED : RoofShape.GABLE;
			Roof.place(g, x0, z0, lv, ph + 1, shape);
		}
		if (p.awningFront) {
			for (int i = 0; i < w; i++) g.set(x0 + i, ph, front + 1, Cell.of(AWNING, i % 2 == 0 ? Dir.NORTH : Dir.EAST));
		}
		if (p.lights) g.set(cx, ph, front, DECOR_LAMP_HANGING);
		if (p.banner) g.set(x0, ph, front + 1, Cell.of(DECOR_BANNER, Dir.SOUTH));

		List<Pos> room = new ArrayList<>();
		for (int x = x0 + 1; x <= x1 - 1; x++) for (int z = z0; z < front; z++) room.add(new Pos(x, 1, z));
		Weathering.apply(g, p.weathering, p.materials);
		DecorSupport.prune(g);
		return new Layout(g, new Pos(cx, 1, z0 - 1), List.of(room), List.of(), p.materials, fixes);
	}
}
