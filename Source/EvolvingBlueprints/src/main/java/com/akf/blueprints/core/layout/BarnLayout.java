package com.akf.blueprints.core.layout;

import static com.akf.blueprints.core.layout.BuildingRole.*;

import com.akf.blueprints.core.layout.HousePlan.Wall;
import com.akf.blueprints.core.layout.HousePlan.Wing;
import com.akf.blueprints.core.shared.gene.GeneSpec;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.gene.KindSpec;
import com.akf.blueprints.core.shared.grid.Cell;
import com.akf.blueprints.core.shared.grid.Dir;
import com.akf.blueprints.core.shared.grid.Pos;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;

/**
 * 納屋の組み立て（R50、design.md 2.16）。小屋（{@link HousePlan}・{@link HouseLayout}）を1階建て・妻が正面（棟が奥へ）にして組み立て、
 * 大きな出入口・干し草置き（天井を床にする）・はしご・仕切り・干し草を足す。下屋は小屋の張り出し（左・右）。
 */
public final class BarnLayout implements LayoutBuilder {
	public static final String ID = "barn";
	public static final Site MIN_SITE = new Site(9, 11, 8);

	private static final KindSpec SPEC = new KindSpec(ID, MaterialGenes.withColors(SmallKit.concat(List.of(
			GeneSpec.of("width", "shape", 7, 21, 11),
			GeneSpec.of("depth", "shape", 9, 29, 13),
			GeneSpec.of("wall_height", "shape", 4, 7, 4),
			GeneSpec.of("loft", "shape", 0, 2, 1),
			new GeneSpec("lean_to", "shape", 0, 3, 0, true),
			GeneSpec.of("foundation", "shape", 0, 1, 0),
			// 3 かまぼこ屋根（R104、2026-12-18）は後ろに足した
			new GeneSpec("roof_shape", "roof", 0, 3, 1, true, List.of(1, 1, 1, 3)),
			GeneSpec.of("roof_pitch", "roof", 0, 2, 1),
			new GeneSpec("eaves", "roof", 0, 2, 1, false, List.of(1, 3, 3)),
			GeneSpec.of("roof_trim", "roof", 0, 1, 0),
			new GeneSpec("big_door", "openings", 0, 2, 0, true),
			GeneSpec.of("loft_door", "openings", 0, 1, 1).withActiveIf(new GeneSpec.ActiveIf("loft", 1)),
			GeneSpec.of("window_gap", "openings", 3, 6, 4)),
			SmallKit.materials(BuildingPlan.BUILDING_MATERIAL_GENES.toArray(String[]::new)),
			List.of(GeneSpec.of("stalls", "decoration", 0, 2, 1),
					GeneSpec.of("hay", "decoration", 0, 2, 1),
					GeneSpec.of("pens", "decoration", 0, 2, 0),
					GeneSpec.of("lower_wall", "decoration", 0, 2, 0),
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

	@Override
	public Site minSite() {
		return MIN_SITE;
	}

	/** 納屋だけの所（小屋の形の外）。 */
	static final class Extra {
		int loft;
		boolean loftDoor;
		int bigDoor;
		int stalls;
		int hay;
		/** 出入口の西・東のはし（x）。 */
		int doorX0, doorX1;
		/** 真ん中の通路の西・東のはし（x）。 */
		int aisleX0, aisleX1;
		/** 干し草置きへのはしごの x（奥の壁に沿う）。 */
		final List<Integer> ladders = new ArrayList<>();
		/** 干し草置きが「全部」の時の、通路の西・東の床を残すか（はしごが置けた側だけ）。 */
		boolean loftWest, loftEast;

		/** 天井の床を残すか（干し草置きの床）。 */
		boolean keeps(int x, int z, int zMid) {
			return switch (loft) {
				case 1 -> z <= zMid;
				case 2 -> x < aisleX0 && loftWest || x > aisleX1 && loftEast;
				default -> false;
			};
		}
	}

	/** 小屋の遺伝子にする（使わないものは 0。棟は奥へ。下屋は張り出し）。 */
	static Genome houseGenome(Genome g) {
		TreeMap<String, Integer> m = new TreeMap<>(g.values());
		m.put("floors", 1);
		m.put("ridge_dir", 1);
		m.put("door_pos", 0);
		m.put("window_size", 0);
		m.put("window_sill", 1);
		for (String off : List.of("dormers", "porch", "chimney", "jetty", "planters", "window_boxes", "shutters", "banner", "detail")) m.put(off, 0);
		m.put("roof_shape", switch (Math.floorMod(g.get("roof_shape", 1), 4)) {
			case 1 -> 4;
			case 2 -> 5;
			case 3 -> 11;
			default -> 0;
		});
		int lean = Math.floorMod(g.get("lean_to", 0), 4);
		m.put("wing_count", lean == 0 ? 0 : lean == 3 ? 2 : 1);
		m.put("wing1_side", lean == 2 ? 1 : 0);
		m.put("wing2_side", 1);
		return Genome.of(m);
	}

	/** 外の囲い（R61）の幅：外のフェンスから納屋の壁まで（中は3マス）。 */
	static final int PEN = 4;

	@Override
	public Layout build(Genome genome, Site site, MaterialLookup materials) {
		int pens = Math.max(0, Math.min(2, genome.get("pens", 0)));
		if (pens > 0) return withPens(genome, site, materials, pens);
		List<String> fixes = new ArrayList<>();
		HousePlan p = HousePlan.fromGenome(houseGenome(genome), site, materials);
		p.floorHeight = Math.max(HousePlan.MIN_FLOOR_HEIGHT, Math.min(7, genome.get("wall_height", 4)));
		// 下屋：外へ3マス、本体の壁の両はしを1マスずつ残した長さ
		for (Wing w : p.wings) {
			w.ext = HousePlan.MIN_WING_EXT;
			w.len = Math.max(4, p.depth - 2);
			w.offset = (p.depth - w.len) / 2;
		}
		fixes.addAll(HouseLayout.SHAPE_RULES.apply(p));
		p.placeOpenings();
		p.windows.removeIf(w -> w.wall == Wall.FRONT); // 妻の正面は大きな出入口
		fixes.addAll(HouseLayout.DETAIL_RULES.apply(p));

		Extra e = extra(genome, p);
		Layout house = HouseLayout.assemble(p, fixes);
		RoleGrid g = house.grid();
		int x0 = p.x0(), x1 = p.x1(), z0 = p.z0(), z1 = p.z1(), f = p.foundation, h = p.floorHeight, c = p.ceilingY();
		placeLoft(e, g, p);
		List<String> allFixes = new ArrayList<>(house.fixes());
		if (e.loft < Math.max(0, Math.min(2, genome.get("loft", 1))) || e.loftDoor != (e.loft > 0 && genome.get("loft_door", 1) > 0)) allFixes.add("loft");

		// 大きな出入口（妻の真ん中）
		int open = Math.min(3, h);
		for (int x = e.doorX0; x <= e.doorX1; x++) {
			for (int y = f + 1; y <= f + h; y++) {
				Cell cell = switch (e.bigDoor) {
					case 0 -> y == f + 1 ? Cell.of(DOOR_LOWER, Dir.SOUTH) : y == f + 2 ? Cell.of(DOOR_UPPER, Dir.SOUTH) : null;
					case 1 -> y == f + 1 ? Cell.of(FENCE_GATE, Dir.SOUTH) : y <= f + open ? Cell.of(AIR) : null;
					default -> y <= f + open ? Cell.of(AIR) : null;
				};
				if (cell != null) g.set(x, y, z1, cell);
			}
			g.set(x, f + 1, z1 + 1, AIR);
			g.set(x, f + 2, z1 + 1, AIR);
		}
		if (e.bigDoor > 0 && open < h) for (int x = Math.max(x0, e.doorX0 - 1); x <= Math.min(x1, e.doorX1 + 1); x++) g.set(x, f + open + 1, z1, FRAME);

		// 干し草置き：天井の床を残す所・あける所と、奥の壁のはしご
		List<Pos> loft = new ArrayList<>();
		if (p.roof != RoofShape.FLAT) {
			int zMid = (z0 + z1) / 2;
			for (int x = x0 + 1; x < x1; x++) {
				for (int z = z0 + 1; z < z1; z++) {
					if (e.keeps(x, z, zMid)) loft.add(new Pos(x, c + 1, z));
					else g.set(x, c, z, AIR);
				}
			}
			for (int lx : e.ladders) for (int y = f + 1; y <= c; y++) g.set(lx, y, z0 + 1, Cell.of(LADDER, Dir.SOUTH));
			if (e.loftDoor) g.set(x0 + p.doorAlong, c + 1, z1, Cell.of(FENCE_GATE, Dir.SOUTH));
		}

		// 仕切り（馬小屋）：通路の両わきに、奥行き3マスごとの囲い。通路の側にフェンスゲート
		int zs = z0 + 2, ze = z1 - 2;
		for (int s = 0; s < 2; s++) {
			boolean left = s == 0;
			if (e.stalls == 0 || e.stalls == 1 && !left) continue;
			int line = left ? e.aisleX0 - 1 : e.aisleX1 + 1, inner = left ? x0 + 1 : x1 - 1;
			if (left ? line - 1 < inner : line + 1 > inner) continue;
			int wallX = left ? x0 : x1;
			for (int d = zs; d + 3 <= ze; d += 3) {
				for (int x = Math.min(line, inner); x <= Math.max(line, inner); x++) {
					for (int dz : new int[] {d, d + 3}) if (x != inner || !doorway(g, wallX, f + 1, dz)) setIfAir(g, x, f + 1, dz, FENCE);
				}
				setIfAir(g, line, f + 1, d + 1, Cell.of(FENCE_GATE, left ? Dir.WEST : Dir.EAST));
				setIfAir(g, line, f + 1, d + 2, FENCE);
				if (e.hay > 0 && !doorway(g, wallX, f + 1, d + 1)) setIfAir(g, inner, f + 1, d + 1, HAY);
			}
		}
		// 干し草：仕切りが無ければ奥の隅。干し草置きのわき（多い時は全部）
		if (e.hay > 0 && e.stalls == 0) {
			setIfAir(g, x0 + 1, f + 1, z0 + 1, HAY);
			setIfAir(g, x1 - 1, f + 1, z0 + 1, HAY);
		}
		if (e.hay > 0) {
			// 床が2列より広い所の、いちばん外の列だけ（はしごの上はあける）
			int zMid = (z0 + z1) / 2;
			for (Pos q : loft) {
				int inward = q.x() == x0 + 1 ? 1 : q.x() == x1 - 1 ? -1 : 0;
				if (inward == 0 || !e.keeps(q.x() + inward, q.z(), zMid) || q.z() == z0 + 1 && e.ladders.contains(q.x())) continue;
				if (e.hay == 1 && (q.z() - z0) % 2 == 0) continue;
				setIfAir(g, q.x(), q.y(), q.z(), HAY);
			}
		}
		DecorSupport.prune(g);

		List<List<Pos>> rooms = new ArrayList<>(house.rooms());
		if (e.loft > 0 && !loft.isEmpty()) rooms.add(loft);
		// 扉でふさがない出入口（フェンスゲートの上・開いた口）は外とつながるので、屋根の確かめをしない
		List<Pos> inside = e.bigDoor == 0 ? house.inside() : List.of();
		return new Layout(g, house.start(), rooms, inside, house.materials(), allFixes);
	}

	/**
	 * 外の囲い（家畜小屋。R61、design.md 2.17）：納屋を囲いの分だけ細い敷地で組み立て、横（1 なら左、2 なら両側）に柵の囲いを置く。
	 * 囲いは納屋の奥の角から正面の角まで、正面にフェンスゲート、奥の壁ぎわに干し草（えさ）。敷地が狭ければ囲いを付けない。
	 */
	private Layout withPens(Genome genome, Site site, MaterialLookup materials, int pens) {
		Genome none = genome.with("pens", 0);
		Site inner = new Site(site.width() - PEN * pens, site.depth(), site.height());
		if (inner.width() < MIN_SITE.width()) {
			Layout l = build(none, site, materials);
			List<String> fixes = new ArrayList<>(l.fixes());
			if (!fixes.contains("fit_site")) fixes.add("fit_site");
			return new Layout(l.grid(), l.start(), l.rooms(), l.inside(), l.materials(), fixes);
		}
		Layout l = Embed.shift(build(none, inner, materials), site, PEN, 0, 0, List.of());
		RoleGrid g = l.grid();
		int[] bb = {Integer.MAX_VALUE, -1, Integer.MAX_VALUE, -1};
		g.forEach((x, y, z, c) -> {
			if (y >= 1 && c.role() == FRAME) {
				bb[0] = Math.min(bb[0], x);
				bb[1] = Math.max(bb[1], x);
				bb[2] = Math.min(bb[2], z);
				bb[3] = Math.max(bb[3], z);
			}
		});
		if (bb[1] < 0) return l;
		int y = 1, z0 = bb[2], z1 = bb[3];
		for (int s = 0; s < pens; s++) {
			int step = s == 0 ? -1 : 1, wallX = s == 0 ? bb[0] : bb[1], outX = wallX + PEN * step;
			setIfOpen(g, wallX + 2 * step, y, z1, Cell.of(FENCE_GATE, Dir.SOUTH));
			for (int k = 1; k <= PEN; k++) {
				setIfOpen(g, wallX + k * step, y, z0, Cell.of(FENCE));
				setIfOpen(g, wallX + k * step, y, z1, Cell.of(FENCE));
			}
			for (int z = z0; z <= z1; z++) setIfOpen(g, outX, y, z, Cell.of(FENCE));
			setIfOpen(g, wallX + step, y, z0 + 1, Cell.of(HAY));
		}
		return l;
	}

	/** 空いた所（{@link BuildingRole#KEEP}・空気）だけに置く。 */
	private static void setIfOpen(RoleGrid g, int x, int y, int z, Cell cell) {
		if (g.inBounds(x, y, z) && (g.role(x, y, z) == KEEP || g.role(x, y, z) == AIR)) g.set(x, y, z, cell);
	}

	/** 納屋だけの所を、直した後の小屋の形に合わせて決める。 */
	static Extra extra(Genome genome, HousePlan p) {
		Extra e = new Extra();
		e.bigDoor = Math.floorMod(genome.get("big_door", 0), 3);
		e.stalls = Math.max(0, Math.min(2, genome.get("stalls", 1)));
		e.hay = Math.max(0, Math.min(2, genome.get("hay", 1)));
		int cx = p.x0() + p.doorAlong;
		int w = Math.min(e.bigDoor + 2, p.width - 2);
		e.doorX0 = Math.max(p.x0() + 1, cx - (w - 1) / 2);
		e.doorX1 = Math.min(p.x1() - 1, e.doorX0 + w - 1);
		e.aisleX0 = Math.max(p.x0() + 1, Math.min(e.doorX0, cx - 1));
		e.aisleX1 = Math.min(p.x1() - 1, Math.max(e.doorX1, cx + 1));
		e.loft = Math.max(0, Math.min(2, genome.get("loft", 1)));
		if (p.roof == RoofShape.FLAT) e.loft = 0;
		e.loftDoor = e.loft > 0 && genome.get("loft_door", 1) > 0;
		return e;
	}

	/**
	 * はしごと干し草の出入口を、組み立てた格子で決める（屋根の段の差を埋めたマスがあるので、高さの表だけでは決めない）。
	 * はしごは奥の壁。全部の時は通路の両わき（通路の上はあくため。西と東の床は、それぞれのはしごで上る）。
	 * はしごの上に立てる高さ（屋根の下に2マス）が無い側は、床を残さない。
	 */
	static void placeLoft(Extra e, RoleGrid g, HousePlan p) {
		int c = p.ceilingY(), zb = p.z0() + 1, cx = p.x0() + p.doorAlong;
		if (e.loft == 1) {
			if (headroom(g, cx, c + 1, zb)) e.ladders.add(cx);
			else e.loft = 0;
		} else if (e.loft == 2) {
			int w0 = e.aisleX0 - 1, e1 = e.aisleX1 + 1;
			e.loftWest = w0 >= p.x0() + 1 && headroom(g, w0, c + 1, zb);
			e.loftEast = e1 <= p.x1() - 1 && headroom(g, e1, c + 1, zb);
			if (e.loftWest) e.ladders.add(w0);
			if (e.loftEast) e.ladders.add(e1);
			if (e.ladders.isEmpty()) e.loft = 0;
		}
		// 妻の出入口：壁の中に、上も壁か屋根のある所
		e.loftDoor = e.loftDoor && e.loft > 0 && isWall(g, cx, c + 1, p.z1()) && g.role(cx, c + 2, p.z1()).solid();
	}

	/** 壁のマスか（混ぜた材料・古びた壁も）。 */
	private static boolean isWall(RoleGrid g, int x, int y, int z) {
		return g.role(x, y, z) instanceof BuildingRole r && (r.fresh() == WALL || r.fresh() == WALL_MIX);
	}

	/** 立って入れる高さ（2マス空気）か。 */
	private static boolean headroom(RoleGrid g, int x, int y, int z) {
		return g.inBounds(x, y + 1, z) && g.role(x, y, z) == AIR && g.role(x, y + 1, z) == AIR;
	}

	/** 本体の横の壁のマスが、下屋への出入口（空気）か。 */
	private static boolean doorway(RoleGrid g, int wallX, int y, int z) {
		return g.role(wallX, y, z) == AIR;
	}

	private static void setIfAir(RoleGrid g, int x, int y, int z, BuildingRole role) {
		setIfAir(g, x, y, z, Cell.of(role));
	}

	private static void setIfAir(RoleGrid g, int x, int y, int z, Cell cell) {
		if (g.inBounds(x, y, z) && g.role(x, y, z) == AIR) g.set(x, y, z, cell);
	}
}
