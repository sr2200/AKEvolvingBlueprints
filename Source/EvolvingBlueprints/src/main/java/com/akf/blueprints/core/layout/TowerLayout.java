package com.akf.blueprints.core.layout;

import static com.akf.blueprints.core.layout.BuildingRole.*;

import com.akf.blueprints.core.layout.fix.DistinctMaterials;
import com.akf.blueprints.core.layout.fix.Taper;
import com.akf.blueprints.core.layout.fix.TowerFitHeight;
import com.akf.blueprints.core.layout.fix.TowerFitSite;
import com.akf.blueprints.core.shared.fix.Fixer;
import com.akf.blueprints.core.shared.gene.GeneSpec;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.gene.KindSpec;
import com.akf.blueprints.core.shared.grid.Cell;
import com.akf.blueprints.core.shared.grid.Dir;
import com.akf.blueprints.core.shared.grid.Pos;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import com.akf.blueprints.core.shared.grid.Rotation;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

/**
 * 塔の組み立て（design.md 2.3）。四角い箱の中で、扉を南にして組み立て、扉の面の遺伝子だけ回して敷地の真ん中に置く。
 * 階は4段ごと。はしごは、いちばん細い段の奥の壁に沿って全部の階をつらぬく（太い段では柱にはり付ける）。
 */
public final class TowerLayout implements LayoutBuilder, Attachable {
	public static final String ID = "tower";

	public static final Fixer<TowerPlan> RULES = new Fixer<>(List.of(
			new TowerFitSite(), new TowerFitHeight(), new Taper(), new DistinctMaterials()));

	private static final KindSpec SPEC = new KindSpec(ID, MaterialGenes.withColors(List.of(
			new GeneSpec("plan", "shape", 0, 2, 0, true),
			GeneSpec.of("girth", "shape", 3, 25, 5),
			GeneSpec.of("height", "shape", 8, 60, 14),
			GeneSpec.of("taper", "shape", 0, 2, 0),
			GeneSpec.of("balcony", "shape", 0, 2, 0),
			GeneSpec.of("foundation", "shape", 0, 2, 0),
			new GeneSpec("roof_shape", "roof", 0, 4, 0, true),
			GeneSpec.of("roof_pitch", "roof", 0, 3, 1),
			GeneSpec.of("roof_trim", "roof", 0, 1, 0),
			new GeneSpec("door_pos", "openings", 0, 3, 0, true),
			GeneSpec.of("slit_gap", "openings", 2, 5, 3),
			GeneSpec.of("wall", "materials", 0, 7, 0),
			GeneSpec.of("frame", "materials", 0, 7, 0),
			GeneSpec.of("roof_mat", "materials", 0, 7, 0),
			GeneSpec.of("floor", "materials", 0, 7, 0),
			GeneSpec.of("glass", "materials", 0, 7, 0),
			GeneSpec.of("accent", "materials", 0, 7, 0),
			GeneSpec.of("base_mat", "materials", 0, 7, 0),
			GeneSpec.of("trim_mat", "materials", 0, 7, 0),
			GeneSpec.of("wall_mix_mat", "materials", 0, 7, 0),
			GeneSpec.of("planters", "decoration", 0, 1, 0),
			GeneSpec.of("lights", "decoration", 0, 1, 0),
			GeneSpec.of("banner", "decoration", 0, 1, 0),
			GeneSpec.of("wall_mix", "decoration", 0, 3, 0),
			GeneSpec.of("weathering", "decoration", 0, 2, 0))));

	@Override
	public String id() {
		return ID;
	}

	@Override
	public KindSpec defaultSpec() {
		return SPEC;
	}

	/** 小屋に付ける時の読み方（R51、design.md 2.16「付ける物ごとの読み方」）。 */
	private static final List<Reading> READINGS = Arrays.asList(new Reading("girth", 3, 5, 7), null, new Reading("plan", 0, 1, 2), new Reading("roof_shape", 0, 3, 1));

	@Override
	public Set<Attachment.Mode> attachModes() {
		return Set.of(Attachment.Mode.JOIN);
	}

	@Override
	public List<Reading> attachReadings() {
		return READINGS;
	}

	public TowerPlan plan(Genome genome, Site site, MaterialLookup materials, List<String> fixes) {
		TowerPlan p = TowerPlan.fromGenome(genome, site, materials);
		fixes.addAll(RULES.apply(p));
		return p;
	}

	@Override
	public Layout build(Genome genome, Site site, MaterialLookup materials) {
		List<String> fixes = new ArrayList<>();
		TowerPlan p = plan(genome, site, materials, fixes);
		return assemble(p, fixes);
	}

	/** 箱の中の段 {@code s} の形。 */
	private record Shape(TowerPlan p, int s) {
		int g() {
			return p.girth - 2 * s;
		}

		int origin() {
			return p.margin() + s;
		}

		int cut() {
			int g = g();
			if (p.plan == 0 || g < 5) return 0;
			return p.plan == 1 ? 1 : Math.max(1, g / 3);
		}

		boolean inside(int x, int z) {
			int i = x - origin(), j = z - origin(), g = g(), c = cut();
			if (i < 0 || j < 0 || i >= g || j >= g) return false;
			return i + j >= c && (g - 1 - i) + j >= c && i + (g - 1 - j) >= c && (g - 1 - i) + (g - 1 - j) >= c;
		}

		boolean edge(int x, int z) {
			if (!inside(x, z)) return false;
			for (Dir d : Dir.values()) if (!inside(x + d.dx(), z + d.dz())) return true;
			return false;
		}
	}

	public static Layout assemble(TowerPlan p, List<String> fixes) {
		int side = p.boxSide(), f = p.foundation, n = p.floorCount(), top = p.topY(), t = p.effectiveTaper();
		RoleGrid g = new RoleGrid(side, p.site.height(), side, KEEP);
		Shape base = new Shape(p, 0), last = new Shape(p, p.segment(n - 1));
		int cx = p.margin() + p.girth / 2, front = p.margin() + p.girth - 1;

		for (int x = 0; x < side; x++) {
			for (int z = 0; z < side; z++) {
				if (base.inside(x, z)) for (int y = 0; y < f; y++) g.set(x, y, z, FOUNDATION);
				for (int k = 0; k < n; k++) {
					Shape seg = new Shape(p, p.segment(k));
					Shape layer = k == 0 ? seg : new Shape(p, p.segment(k - 1));
					if (layer.inside(x, z)) g.set(x, p.floorY(k), z, layer.edge(x, z) ? FRAME : FLOOR);
					int wallTop = k + 1 < n ? p.floorY(k + 1) - 1 : top - 1;
					if (seg.inside(x, z)) {
						for (int y = p.floorY(k) + 1; y <= wallTop; y++) g.set(x, y, z, seg.edge(x, z) ? WALL : AIR);
					}
				}
				if (last.inside(x, z)) g.set(x, top, z, last.edge(x, z) ? FRAME : FLOOR);
			}
		}

		// 細い窓（背の面には付けない。はしごがはり付くため）
		for (int y = f + 2; y < top; y += p.slitGap) {
			int k = Math.min(n - 1, (y - f) / TowerPlan.STORY);
			if (y == p.floorY(k)) continue;
			Shape seg = new Shape(p, p.segment(k));
			int lo = seg.origin(), hi = seg.origin() + seg.g() - 1, mid = p.margin() + p.girth / 2;
			if (y > f + 2) slit(g, mid, y, hi, Dir.SOUTH);
			slit(g, lo, y, mid, Dir.WEST);
			slit(g, hi, y, mid, Dir.EAST);
		}

		// 灯室（灯台）：いちばん上の階の上の段を窓にする（はしごの後ろの壁は残す）。しま：壁を差し色にする
		int lz = p.margin() + t + 1;
		boolean lamp = p.lampRoom > 0 && n >= 2;
		if (lamp) {
			for (int y = Math.max(p.floorY(n - 1) + 1, top - p.lampRoom); y < top; y++) {
				for (int x = 0; x < side; x++) {
					for (int z = 0; z < side; z++) {
						if (!last.edge(x, z) || x == cx && z == lz - 1) continue;
						for (Dir d : Dir.values()) {
							if (last.inside(x + d.dx(), z + d.dz())) continue;
							g.set(x, y, z, Cell.of(WINDOW, d));
							break;
						}
					}
				}
			}
		}
		if (p.stripes > 0) {
			for (int y = f + 1; y < top; y++) {
				int r = Math.floorMod(y - f, p.stripes == 1 ? 2 : 4);
				if (p.stripes == 1 ? r != 0 : r < 2) continue;
				for (int x = 0; x < side; x++) for (int z = 0; z < side; z++) if (g.role(x, y, z) == WALL) g.set(x, y, z, ACCENT);
			}
		}
		if (lamp && last.g() >= 5) g.set(cx, p.floorY(n - 1) + 1, p.margin() + p.girth / 2, DECOR_BEACON);

		// はしご
		int ladderTop = p.roof == RoofShape.FLAT ? top : p.floorY(n - 1);
		for (int y = f + 1; y <= ladderTop; y++) {
			g.set(cx, y, lz, Cell.of(LADDER, Dir.SOUTH));
			if (g.role(cx, y, lz - 1) == AIR) g.set(cx, y, lz - 1, FRAME);
		}

		// 扉・踏み段・飾り
		g.set(cx, f + 1, front, Cell.of(DOOR_LOWER, Dir.SOUTH));
		g.set(cx, f + 2, front, Cell.of(DOOR_UPPER, Dir.SOUTH));
		if (f > 0) {
			for (int y = 0; y <= f; y++) g.set(cx, y, front + 1, FOUNDATION);
			// いちばん上の段は床と同じ高さ、いちばん下は地面の1つ上（小屋と同じ）
			for (int i = 1; i <= f; i++) {
				for (int y = 0; y <= f - i; y++) g.set(cx, y, front + 1 + i, FOUNDATION);
				g.set(cx, f + 1 - i, front + 1 + i, Cell.of(STAIR, Dir.NORTH));
			}
		}
		if (p.planters) {
			for (int x = p.margin(); x < p.margin() + p.girth; x++) {
				if (x != cx && base.inside(x, front)) g.set(x, 1, front + 1, DECOR_PLANTER);
			}
		}
		if (p.lights) {
			for (int x : new int[]{cx - 1, cx + 1}) {
				if (base.edge(x, front)) g.set(x, f + 2, front + 1, Cell.of(DECOR_LIGHT, Dir.SOUTH));
			}
		}
		// 旗は扉の上端から1マス空ける（壁の旗は下へ垂れるので、すぐ上だと扉にかかる）
		if (p.banner) g.set(cx, f + 4, front + 1, Cell.of(DECOR_BANNER, Dir.SOUTH));

		// 見張り台・回廊（回廊はいちばん上の階の床のまわり）
		if (p.balcony == 1 && n >= 2) ring(g, new Shape(p, p.segment(n / 2 - 1)), side, p.floorY(n / 2));
		if (p.balcony == 2) ring(g, last, side, top);
		if (p.gallery && n >= 2) ring(g, new Shape(p, p.segment(n - 2)), side, p.floorY(n - 1));

		// 屋根
		if (p.roof == RoofShape.FLAT) {
			for (int x = 0; x < side; x++) {
				for (int z = 0; z < side; z++) if (last.edge(x, z) && ((x + z) & 1) == 0) g.set(x, top + 1, z, ACCENT);
			}
		} else {
			int e = p.eave(), r0 = last.origin() - e;
			int[][] lv = p.roofLevels();
			for (int x = last.origin(); x < last.origin() + last.g(); x++) {
				for (int z = last.origin(); z < last.origin() + last.g(); z++) {
					if (!last.inside(x, z)) continue;
					for (int y = top + 1; y <= top + lv[x - r0][z - r0]; y++) g.set(x, y, z, last.edge(x, z) ? WALL : AIR);
				}
			}
			Roof.place(g, r0, r0, lv, top + 1, p.roof);
			if (p.roofTrim) Roof.trim(g, r0, r0, lv, top + 1);
		}

		// はり付ける壁の無い明かり・旗を取る（細い窓の前の旗など）
		DecorSupport.prune(g);

		// 扉の前1マスは空ける
		g.set(cx, f + 1, front + 1, AIR);
		g.set(cx, f + 2, front + 1, AIR);

		List<List<Pos>> rooms = new ArrayList<>();
		for (int k = 0; k < n; k++) {
			Shape seg = new Shape(p, p.segment(k));
			rooms.add(interior(seg, side, p.floorY(k) + 1));
		}
		List<Pos> inside = rooms.stream().flatMap(List::stream).toList();
		if (p.roof == RoofShape.FLAT) rooms.add(interior(last, side, top + 1));

		// 扉の面へ回して、敷地の真ん中に置く
		Rotation rot = switch (p.doorFace) {
			case 1 -> Rotation.CLOCKWISE_90;
			case 2 -> Rotation.CLOCKWISE_180;
			case 3 -> Rotation.COUNTERCLOCKWISE_90;
			default -> Rotation.NONE;
		};
		WallMix.apply(g, p.wallMix, p.materials, f + 1);
		Weathering.apply(g, p.weathering, p.materials);
		Layout local = new Layout(g, new Pos(cx, f + 1, front + 1), rooms, inside, p.materials, fixes).rotate(rot);
		RoleGrid out = new RoleGrid(p.site.width(), p.site.height(), p.site.depth(), KEEP);
		int ox = (p.site.width() - side) / 2, oz = (p.site.depth() - side) / 2;
		local.grid().forEach((x, y, z, cell) -> {
			if (cell.role() != KEEP) out.set(x + ox, y, z + oz, cell);
		});
		List<List<Pos>> placed = local.rooms().stream().map(r -> r.stream().map(q -> q.offset(ox, 0, oz)).toList()).toList();
		List<Pos> in = local.inside().stream().map(q -> q.offset(ox, 0, oz)).toList();
		return new Layout(out, local.start().offset(ox, 0, oz), placed, in, p.materials, fixes);
	}

	/** 形 {@code ring} のまわり1マスに、床（段 y）と手すり（段 y＋1）。 */
	private static void ring(RoleGrid g, Shape ring, int side, int y) {
		for (int x = 0; x < side; x++) {
			for (int z = 0; z < side; z++) {
				if (ring.inside(x, z)) continue;
				boolean touches = false;
				for (Dir d : Dir.values()) touches |= ring.inside(x + d.dx(), z + d.dz());
				if (!touches) continue;
				g.set(x, y, z, FLOOR);
				g.set(x, y + 1, z, ACCENT);
			}
		}
	}

	private static void slit(RoleGrid g, int x, int y, int z, Dir facing) {
		if (g.role(x, y, z) == WALL) g.set(x, y, z, Cell.of(WINDOW, facing));
	}

	private static List<Pos> interior(Shape s, int side, int y) {
		List<Pos> room = new ArrayList<>();
		for (int x = 0; x < side; x++) {
			for (int z = 0; z < side; z++) if (s.inside(x, z) && !s.edge(x, z)) room.add(new Pos(x, y, z));
		}
		return room;
	}
}
