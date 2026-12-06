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
 * あずまやの組み立て（R49、design.md 2.16）。床と柱と屋根だけの、壁の無い小屋。まわりに手すり、正面は入り口。
 * 部屋は床の上の段の全部（壁が無いので「中」は無い）。
 */
public final class GazeboLayout implements LayoutBuilder, Attachable {
	public static final String ID = "gazebo";
	public static final Site MIN_SITE = new Site(5, 5, 5);
	static final int MAX_PITCH = 6;
	/** 屋根の形の番号：棚（屋根の代わりに格子）。 */
	static final int PERGOLA = 3;

	private static final KindSpec SPEC = new KindSpec(ID, MaterialGenes.withColors(SmallKit.concat(List.of(
			new GeneSpec("plan", "shape", 0, 2, 0, true),
			GeneSpec.of("size", "shape", 5, 13, 7),
			GeneSpec.of("post_height", "shape", 2, 4, 3),
			GeneSpec.of("floor_raise", "shape", 0, 1, 0),
			new GeneSpec("roof_shape", "roof", 0, 3, 0, true),
			GeneSpec.of("roof_pitch", "roof", 1, 3, 1),
			GeneSpec.of("roof_trim", "roof", 0, 1, 0),
			GeneSpec.of("eaves", "roof", 0, 1, 1)),
			SmallKit.materials("frame", "roof_mat", "floor", "base_mat", "trim_mat"),
			List.of(GeneSpec.of("railing", "decoration", 0, 1, 1),
					GeneSpec.of("benches", "decoration", 0, 1, 0),
					GeneSpec.of("lights", "decoration", 0, 1, 0),
					GeneSpec.of("planters", "decoration", 0, 1, 0),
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
	private static final List<Reading> READINGS = Arrays.asList(new Reading("size", 5, 7, 9), new Reading("post_height", 2, 3, 4), new Reading("plan", 0, 1, 2), new Reading("roof_shape", 0, 1, 3));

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

	/** あずまやを数で表したもの。 */
	public static final class Plan extends BuildingPlan {
		public int plan;
		public int size;
		public int postHeight;
		/** 床を1段上げるか（0・1）。 */
		public int raise;
		public boolean railing;
		/** 屋根の形の番号（0 寄棟・1 とんがり・2 ドーム・3 棚）。 */
		public int roofShape;
		public int pitch;
		public boolean roofTrim;
		public int eaves;
		public boolean benches;
		public boolean lights;
		public boolean planters;

		Plan(Genome g, Site site, MaterialLookup lookup) {
			super(g, site, lookup);
			plan = gene(g, "plan", 0, 0, 2);
			size = gene(g, "size", 7, 3, Site.MAX_SIDE);
			postHeight = gene(g, "post_height", 3, 2, 8);
			raise = gene(g, "floor_raise", 0, 0, 1);
			railing = g.get("railing", 1) > 0;
			roofShape = gene(g, "roof_shape", 0, 0, PERGOLA);
			pitch = gene(g, "roof_pitch", 1, 1, MAX_PITCH);
			roofTrim = g.get("roof_trim", 0) > 0;
			eaves = gene(g, "eaves", 1, 0, 1);
			benches = g.get("benches", 0) > 0;
			lights = g.get("lights", 0) > 0;
			planters = g.get("planters", 0) > 0;
		}

		RoofShape shape() {
			return switch (roofShape) {
				case 1 -> RoofShape.SPIRE;
				case 2 -> RoofShape.DOME;
				default -> RoofShape.HIP;
			};
		}

		boolean pergola() {
			return roofShape == PERGOLA;
		}

		int cut() {
			return SmallKit.cut(plan, size);
		}

		int[][] levels() {
			int rw = size + 2 * eaves;
			return Roof.levels(shape(), rw, rw, pitch, true);
		}

		/** 梁の段。 */
		int beamY() {
			return raise + postHeight + 1;
		}

		int topY() {
			return pergola() ? beamY() : beamY() + 1 + Roof.max(levels());
		}

		List<String> fit() {
			List<String> fixes = new ArrayList<>();
			int side = Math.min(site.width(), site.depth());
			int margin = Math.max(eaves, 1);
			int s = Math.max(3, Math.min(size, side - 2 * margin));
			if (s != size) {
				size = s;
				fixes.add("fit_site");
			}
			boolean changed = false;
			for (int guard = 0; guard < 50 && topY() > site.height() - 1; guard++) {
				changed = true;
				if (!pergola() && SmallKit.usesPitch(shape()) && pitch < MAX_PITCH && Roof.max(levels()) > 0) pitch++;
				else if (postHeight > 2) postHeight--;
				else if (raise > 0) raise = 0;
				else if (!pergola()) roofShape = PERGOLA;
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
		int s = p.size, c = p.cut(), fy = p.raise, by = p.beamY(), e = p.eaves;
		RoleGrid g = new RoleGrid(site.width(), site.height(), site.depth(), KEEP);
		int x0 = (site.width() - s) / 2, z0 = (site.depth() - s) / 2;
		int mid = s / 2, cx = x0 + mid, cz = z0 + mid;
		int[][] lv = p.pergola() ? null : p.levels();

		// 床と、床の上（屋根の下まで）の空気
		for (int i = 0; i < s; i++) {
			for (int j = 0; j < s; j++) {
				if (!SmallKit.inside(s, c, i, j)) continue;
				int x = x0 + i, z = z0 + j;
				if (fy == 1) g.set(x, 0, z, FOUNDATION);
				g.set(x, fy, z, FLOOR);
				int air = lv == null ? by : by + lv[i + e][j + e];
				for (int y = fy + 1; y <= air; y++) g.set(x, y, z, AIR);
			}
		}
		if (fy == 1) g.set(cx, 1, z0 + s - 1, Cell.of(STAIR, Dir.NORTH));

		// 柱（角と、大きければ横と奥の真ん中）。入り口に当たる正面の柱は立てない
		int door = s >= 7 ? 1 : 0;
		List<int[]> posts = new ArrayList<>();
		for (int[] v : SmallKit.vertices(s, c)) if (v[1] != s - 1 || Math.abs(v[0] - mid) > door) posts.add(v);
		if (s > 7) {
			posts.add(new int[] {0, mid});
			posts.add(new int[] {s - 1, mid});
			posts.add(new int[] {mid, 0});
		}
		for (int[] v : posts) for (int y = fy + 1; y < by; y++) g.set(x0 + v[0], y, z0 + v[1], FRAME);
		// 梁（ふちを1周）
		for (int i = 0; i < s; i++) for (int j = 0; j < s; j++) if (SmallKit.edge(s, c, i, j)) g.set(x0 + i, by, z0 + j, FRAME);

		// 手すり（柱と入り口を除くふち）
		if (p.railing) {
			for (int i = 0; i < s; i++) {
				for (int j = 0; j < s; j++) {
					if (!SmallKit.edge(s, c, i, j) || g.role(x0 + i, fy + 1, z0 + j) != AIR) continue;
					if (j == s - 1 && Math.abs(i - mid) <= door) continue;
					g.set(x0 + i, fy + 1, z0 + j, FENCE);
				}
			}
		}
		// 腰かけ（手すりの内側。正面の側には置かない。置くと入れないマスができる所には置かない）
		if (p.benches && p.railing && s >= 5) {
			for (int i = 0; i < s; i++) {
				for (int j = 0; j < s; j++) {
					if (!SmallKit.inside(s, c, i, j) || SmallKit.edge(s, c, i, j) || j == s - 2) continue;
					for (Dir d : new Dir[] {Dir.WEST, Dir.EAST, Dir.NORTH}) {
						if (g.role(x0 + i + d.dx(), fy + 1, z0 + j + d.dz()) == FENCE) {
							g.set(x0 + i, fy + 1, z0 + j, Cell.of(STAIR, d));
							if (!allOpen(g, x0, z0, s, c, fy + 1)) g.set(x0 + i, fy + 1, z0 + j, AIR);
							break;
						}
					}
				}
			}
		}

		if (lv != null) {
			Roof.place(g, x0 - e, z0 - e, lv, by + 1, p.shape());
			if (p.roofTrim) Roof.trim(g, x0 - e, z0 - e, lv, by + 1);
			if (p.lights) {
				int top = by + lv[mid + e][mid + e];
				for (int y = by + 1; y <= top; y++) g.set(cx, y, cz, CHAIN);
				g.set(cx, by, cz, DECOR_LAMP_HANGING);
			}
		} else {
			// 棚：奥から1つおきの列に、ふちからふちへ格子
			for (int j = 2; j < s - 1; j += 2) {
				for (int i = 0; i < s; i++) if (SmallKit.inside(s, c, i, j) && !SmallKit.edge(s, c, i, j)) g.set(x0 + i, by, z0 + j, FENCE);
			}
			if (p.lights && s >= 5) {
				int lz = (mid % 2 == 0) ? cz : cz - 1;
				g.set(cx, by - 1, lz, DECOR_LAMP_HANGING);
			}
		}

		// 鉢植え（正面でない柱の外側）
		if (p.planters) {
			for (int[] v : posts) {
				if (v[1] == s - 1) continue;
				for (Dir d : new Dir[] {Dir.WEST, Dir.EAST, Dir.NORTH}) {
					int i = v[0] + d.dx(), j = v[1] + d.dz();
					if (SmallKit.inside(s, c, i, j)) continue;
					int x = x0 + i, z = z0 + j;
					if (g.inBounds(x, 1, z) && g.role(x, 1, z) == KEEP) g.set(x, 1, z, DECOR_PLANTER);
				}
			}
		}

		List<Pos> room = new ArrayList<>();
		for (int i = 0; i < s; i++) for (int j = 0; j < s; j++) if (SmallKit.inside(s, c, i, j)) room.add(new Pos(x0 + i, fy + 1, z0 + j));
		Weathering.apply(g, p.weathering, p.materials);
		return new Layout(g, new Pos(cx, 1, z0 + s), List.of(room), List.of(), p.materials, fixes);
	}

	/** 床の上の段の、空気のマスがみな、正面の真ん中からつながっているか。 */
	static boolean allOpen(RoleGrid g, int x0, int z0, int s, int c, int y) {
		int total = 0;
		for (int i = 0; i < s; i++) for (int j = 0; j < s; j++) if (SmallKit.inside(s, c, i, j) && g.role(x0 + i, y, z0 + j) == AIR) total++;
		boolean[][] seen = new boolean[s][s];
		java.util.ArrayDeque<int[]> queue = new java.util.ArrayDeque<>();
		int mid = s / 2;
		if (g.role(x0 + mid, y, z0 + s - 1) != AIR) return false;
		seen[mid][s - 1] = true;
		queue.add(new int[] {mid, s - 1});
		int reached = 0;
		while (!queue.isEmpty()) {
			int[] q = queue.poll();
			reached++;
			for (Dir d : Dir.values()) {
				int i = q[0] + d.dx(), j = q[1] + d.dz();
				if (!SmallKit.inside(s, c, i, j) || seen[i][j] || g.role(x0 + i, y, z0 + j) != AIR) continue;
				seen[i][j] = true;
				queue.add(new int[] {i, j});
			}
		}
		return reached == total;
	}
}
