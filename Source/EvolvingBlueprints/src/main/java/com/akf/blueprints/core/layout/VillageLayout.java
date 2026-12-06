package com.akf.blueprints.core.layout;

import static com.akf.blueprints.core.layout.BuildingRole.*;

import com.akf.blueprints.core.shared.gene.GeneSpec;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.gene.KindSpec;
import com.akf.blueprints.core.shared.grid.Cell;
import com.akf.blueprints.core.shared.grid.Dir;
import com.akf.blueprints.core.shared.grid.Pos;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import com.akf.blueprints.core.shared.grid.Rotation;
import java.util.ArrayList;
import java.util.List;

/**
 * 村の区画図（R55、I17、design.md 2.17）。机に入れた設計図（4つまで）の建物を、道に面して並べる。
 * 遺伝子は並べ方・数・間・道の幅・広場の真ん中と、建物ごとの「どの枠の設計図か」だけ。建物は設計図のまま（ここでは育てない）。
 * 建物のマスは {@link MemberRole} で包み、道（{@link BuildingRole#PATH}）と広場の物は区画図の材料の組で置く。
 */
public final class VillageLayout implements LayoutBuilder {
	public static final String ID = "village";
	/** 机の建物の枠の数（Q43）。 */
	public static final int MEMBER_SLOTS = 4;
	/** 置く建物の数の上。 */
	public static final int MAX_COUNT = 8;
	public static final Site MIN_SITE = new Site(15, 15, 8);
	/** 広場（道で囲む真ん中）の片側の小さい方。 */
	static final int PLAZA_HALF = 3;

	/** 広場の片側：敷地の短い辺の 1/6（3〜7）。 */
	static int plazaHalf(Site site) {
		return Math.max(PLAZA_HALF, Math.min(7, Math.min(site.width(), site.depth()) / 6));
	}

	private static final KindSpec SPEC = new KindSpec(ID, MaterialGenes.withColors(SmallKit.concat(genes(),
			SmallKit.materials(BuildingPlan.MATERIAL_GENES.toArray(String[]::new)))));

	private static List<GeneSpec> genes() {
		List<GeneSpec> out = new ArrayList<>();
		out.add(new GeneSpec("arrangement", "shape", 0, 2, 0, true));
		out.add(GeneSpec.of("house_count", "shape", 2, MAX_COUNT, 4));
		out.add(GeneSpec.of("spacing", "shape", 1, 3, 1));
		out.add(GeneSpec.of("road_width", "shape", 1, 3, 2));
		for (int i = 1; i <= MAX_COUNT; i++) {
			GeneSpec g = new GeneSpec(member(i), "shape", 0, MEMBER_SLOTS - 1, (i - 1) % MEMBER_SLOTS, true);
			out.add(i <= 2 ? g : g.withActiveIf(new GeneSpec.ActiveIf("house_count", i)));
		}
		out.add(new GeneSpec("plaza", "decoration", 0, 2, 0, true));
		return out;
	}

	/** 建物 {@code i}（1 から）の枠の遺伝子。 */
	public static String member(int i) {
		return "member_" + i;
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

	/** 建物の無い区画図（道と広場だけ）。机に設計図が無い時の形。 */
	@Override
	public Layout build(Genome genome, Site site, MaterialLookup materials) {
		return build(genome, site, materials, List.of());
	}

	/** 数で表したもの。 */
	static final class Plan extends BuildingPlan {
		final int arrangement, count, roadWidth, plaza;
		int spacing;

		Plan(Genome g, Site site, MaterialLookup lookup) {
			super(g, site, lookup);
			arrangement = Math.floorMod(g.get("arrangement", 0), 3);
			count = gene(g, "house_count", 4, 2, MAX_COUNT);
			spacing = gene(g, "spacing", 1, 1, 3);
			roadWidth = gene(g, "road_width", 2, 1, 3);
			plaza = Math.floorMod(g.get("plaza", 0), 3);
		}
	}

	/** 建物の並ぶ列：道の片側。{@code facing} は建物の正面の向き（道の方）。 */
	private record Row(Dir facing, int along0, int along1, int front) {
		/** 列が x に沿うか（北・南を向く列）。 */
		boolean alongX() {
			return facing == Dir.NORTH || facing == Dir.SOUTH;
		}
	}

	/**
	 * 区画図を組み立てる。
	 *
	 * @param members 枠ごとの建物（組み立てた形。正面は出発点のある端。空の枠は null）
	 */
	public Layout build(Genome genome, Site site, MaterialLookup materials, List<Layout> members) {
		return plan(genome, site, materials, members).layout();
	}

	/** 組み立てた区画図と、置けた建物の数。 */
	public record Result(Layout layout, int placed) {
	}

	/** 区画図を組み立てる（置けた建物の数も返す）。 */
	public Result plan(Genome genome, Site site, MaterialLookup materials, List<Layout> members) {
		Plan p = new Plan(genome, site, materials);
		List<String> fixes = new ArrayList<>();
		Placed placed = place(p, site, members, genome, materials);
		boolean any = members.stream().anyMatch(m -> m != null);
		if (any && placed.count < p.count && p.spacing > 1) {
			p.spacing = 1;
			placed = place(p, site, members, genome, materials);
		}
		if (any && placed.count < p.count) fixes.add("fit_site");
		return new Result(new Layout(placed.grid, placed.start, placed.rooms, List.of(), p.materials, fixes), placed.count);
	}

	private record Placed(RoleGrid grid, Pos start, List<List<Pos>> rooms, int count) {
	}

	private Placed place(Plan p, Site site, List<Layout> members, Genome genome, MaterialLookup lookup) {
		int w = site.width(), d = site.depth();
		int height = MIN_SITE.height();
		for (Layout m : members) if (m != null) height = Math.max(height, m.grid().height());
		height = Math.min(Site.MAX_HEIGHT, height);
		RoleGrid g = new RoleGrid(w, height, d, KEEP);
		boolean[][] road = new boolean[w][d];
		boolean[][] used = new boolean[w][d];
		int cx = (w - 1) / 2, cz = (d - 1) / 2, rw = p.roadWidth;
		int r0 = cz - (rw - 1) / 2, r1 = r0 + rw - 1; // 東西の道の z
		int c0 = cx - (rw - 1) / 2, c1 = c0 + rw - 1; // 南北の道の x
		List<Row> rows = new ArrayList<>();
		Pos start;
		switch (p.arrangement) {
			case 1 -> { // 広場を囲む：真ん中の広場と、まわりの輪の道
				int half = plazaHalf(site);
				int x0 = cx - half - rw, x1 = cx + half + rw, z0 = cz - half - rw, z1 = cz + half + rw;
				for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) mark(road, x, z);
				// 建物は輪の道に面する所だけ（扉から道へまっすぐ行けるように）
				rows.add(new Row(Dir.SOUTH, x0, x1, z0 - 1));
				rows.add(new Row(Dir.NORTH, x0, x1, z1 + 1));
				rows.add(new Row(Dir.EAST, z0, z1, x0 - 1));
				rows.add(new Row(Dir.WEST, z0, z1, x1 + 1));
				start = new Pos(Math.max(0, x0), 1, cz); // 輪の道の西

			}
			case 2 -> { // ばらばら（十字の道）：四つの区画が、東西の道を向く
				for (int x = 0; x < w; x++) for (int z = r0; z <= r1; z++) mark(road, x, z);
				for (int z = 0; z < d; z++) for (int x = c0; x <= c1; x++) mark(road, x, z);
				rows.add(new Row(Dir.SOUTH, 0, c0 - 1, r0 - 1));
				rows.add(new Row(Dir.NORTH, c1 + 1, w - 1, r1 + 1));
				rows.add(new Row(Dir.SOUTH, c1 + 1, w - 1, r0 - 1));
				rows.add(new Row(Dir.NORTH, 0, c0 - 1, r1 + 1));
				start = new Pos(cx, 1, d - 1);
			}
			default -> { // 道に沿う：東西の1本の道の両側
				for (int x = 0; x < w; x++) for (int z = r0; z <= r1; z++) mark(road, x, z);
				rows.add(new Row(Dir.SOUTH, 0, w - 1, r0 - 1));
				rows.add(new Row(Dir.NORTH, 0, w - 1, r1 + 1));
				start = new Pos(0, 1, r0);
			}
		}
		for (int x = 0; x < w; x++) for (int z = 0; z < d; z++) if (road[x][z]) used[x][z] = true;

		// 建物を、列へ順に配る（列ごとに真ん中へ寄せる）
		List<Integer> slots = new ArrayList<>();
		for (int i = 0; i < members.size(); i++) if (members.get(i) != null) slots.add(i);
		List<List<int[]>> perRow = new ArrayList<>();
		for (int r = 0; r < rows.size(); r++) perRow.add(new ArrayList<>());
		List<List<Pos>> rooms = new ArrayList<>();
		int count = 0;
		if (!slots.isEmpty()) {
			for (int k = 0; k < p.count; k++) {
				int want = Math.floorMod(genome.get(member(k + 1), k % MEMBER_SLOTS), MEMBER_SLOTS);
				int slot = slots.contains(want) ? want : slots.get(k % slots.size());
				perRow.get(k % rows.size()).add(new int[] {slot});
			}
			for (int r = 0; r < rows.size(); r++) count += placeRow(g, used, rows.get(r), perRow.get(r), members, p.spacing, rooms, road);
		}
		// 道（地面の段を道の材料に）
		for (int x = 0; x < w; x++) for (int z = 0; z < d; z++) if (road[x][z] && g.role(x, 0, z) == KEEP) g.set(x, 0, z, PATH);
		// 広場の真ん中の物（広場を囲む時だけ）
		if (p.arrangement == 1 && p.plaza > 0) plaza(g, p.plaza, cx, cz, genome, lookup);
		return new Placed(g, start, rooms, count);
	}

	private static void mark(boolean[][] road, int x, int z) {
		if (x >= 0 && z >= 0 && x < road.length && z < road[0].length) road[x][z] = true;
	}

	/** 入口の扉：出発点にいちばん近い扉（中の部屋の間の扉ではなく、外へ出る扉）。{位置, 向き}。無ければ null。 */
	private static Object[] entrance(Layout l) {
		Pos s = l.start();
		Object[][] best = {null};
		int[] dist = {Integer.MAX_VALUE};
		l.grid().forEach((x, y, z, c) -> {
			if (c.role() != DOOR_LOWER) return;
			int dd = Math.abs(x - s.x()) + Math.abs(y - s.y()) + Math.abs(z - s.z());
			if (dd < dist[0]) {
				dist[0] = dd;
				best[0] = new Object[] {new Pos(x, y, z), c.facing()};
			}
		});
		return best[0];
	}

	/** 入口の扉の外のマス（無ければ null）。 */
	static Pos doorOutside(Layout l) {
		Object[] e = entrance(l);
		if (e == null) return null;
		Dir f = (Dir) e[1];
		return ((Pos) e[0]).offset(f.dx(), 0, f.dz());
	}

	/** 建物の正面：入口の扉の向き。扉が無ければ、出発点がブロックのある所の箱のどちら側にあるか（箱の中なら南）。 */
	static Dir frontOf(Layout l) {
		Object[] e = entrance(l);
		if (e != null) return (Dir) e[1];
		Pos s = l.start();
		int[] b = box(l.grid());
		if (s.z() > b[3]) return Dir.SOUTH;
		if (s.z() < b[1]) return Dir.NORTH;
		if (s.x() < b[0]) return Dir.WEST;
		if (s.x() > b[2]) return Dir.EAST;
		return Dir.SOUTH;
	}

	/** 向き {@code from} を {@code to} にする回し方。 */
	static Rotation turn(Dir from, Dir to) {
		for (Rotation r : Rotation.values()) if (r.apply(from) == to) return r;
		return Rotation.NONE;
	}

	/** 1つの列に建物を置く。置けた数を返す。入らない建物は置かない（後ろから減らす）。 */
	private static int placeRow(RoleGrid g, boolean[][] used, Row row, List<int[]> list, List<Layout> members, int spacing, List<List<Pos>> rooms,
			boolean[][] road) {
		List<Layout> turned = new ArrayList<>();
		List<int[]> boxes = new ArrayList<>();
		for (int[] e : list) {
			Layout m0 = members.get(e[0]);
			Layout l = m0.rotate(turn(frontOf(m0), row.facing()));
			turned.add(l);
			boxes.add(box(l.grid()));
		}
		// 入る数まで減らす
		int n = turned.size();
		while (n > 0 && span(boxes, n, row, spacing) > row.along1() - row.along0() + 1) n--;
		if (n == 0) return 0;
		int total = span(boxes, n, row, spacing);
		int cursor = row.along0() + (row.along1() - row.along0() + 1 - total) / 2;
		int placedCount = 0;
		for (int i = 0; i < n; i++) {
			Layout l = turned.get(i);
			int[] b = boxes.get(i);
			RoleGrid m = l.grid();
			int len = row.alongX() ? b[2] - b[0] + 1 : b[3] - b[1] + 1;
			// 敷地の格子の中の、建物の格子の置き場所（ox, oz）。扉の外（無ければ出発点）か、箱の正面の端を、道のとなりに合わせる
			Pos door = doorOutside(l);
			Pos st = door != null ? door : l.start();
			int ox, oz;
			switch (row.facing()) {
				case SOUTH -> {
					ox = cursor - b[0];
					oz = row.front() - Math.max(st.z(), b[3]);
				}
				case NORTH -> {
					ox = cursor - b[0];
					oz = row.front() - Math.min(st.z(), b[1]);
				}
				case EAST -> {
					oz = cursor - b[1];
					ox = row.front() - Math.max(st.x(), b[2]);
				}
				default -> {
					oz = cursor - b[1];
					ox = row.front() - Math.min(st.x(), b[0]);
				}
			}
			cursor += len + spacing;
			// 建物の箱と、その前から道までの所（扉から道へ歩く所）を取る
			int[] area = {b[0] + ox, b[1] + oz, b[2] + ox, b[3] + oz};
			switch (row.facing()) {
				case SOUTH -> area[3] = Math.max(area[3], row.front());
				case NORTH -> area[1] = Math.min(area[1], row.front());
				case EAST -> area[2] = Math.max(area[2], row.front());
				default -> area[0] = Math.min(area[0], row.front());
			}
			if (!fits(used, area)) continue;
			for (int x = area[0]; x <= area[2]; x++) for (int z = area[1]; z <= area[3]; z++) used[x][z] = true;
			int member = list.get(i)[0];
			m.forEach((x, y, z, c) -> {
				if (c.role() == KEEP || !g.inBounds(x + ox, y, z + oz)) return;
				BuildingRole r = (BuildingRole) c.role();
				g.set(x + ox, y, z + oz, r == AIR ? c : new Cell(new MemberRole(member, r), c.facing(), c.corner()));
			});
			// 扉の外から道まで、地面を道にする。建物の部屋は、道から行けるかを確かめる
			Pos s = st.offset(ox, 0, oz);
			if (g.inBounds(s.x(), 0, s.z())) {
				Dir f = row.facing();
				int x = s.x(), z = s.z();
				for (int k = 0; k < 16 && g.inBounds(x, 0, z) && !road[x][z]; k++) {
					if (g.role(x, 0, z) == KEEP) g.set(x, 0, z, PATH);
					x += f.dx();
					z += f.dz();
				}
			}
			for (List<Pos> room : l.rooms()) rooms.add(room.stream().map(q -> q.offset(ox, 0, oz)).toList());
			placedCount++;
		}
		return placedCount;
	}

	/** 先頭から {@code n} 個の建物を並べた長さ。 */
	private static int span(List<int[]> boxes, int n, Row row, int spacing) {
		int total = 0;
		for (int i = 0; i < n; i++) {
			int[] b = boxes.get(i);
			total += row.alongX() ? b[2] - b[0] + 1 : b[3] - b[1] + 1;
		}
		return total + spacing * (n - 1);
	}

	/** 箱 {x0, z0, x1, z1} が敷地の中で、まだ取られていないか。 */
	private static boolean fits(boolean[][] used, int[] a) {
		for (int x = a[0]; x <= a[2]; x++) {
			for (int z = a[1]; z <= a[3]; z++) {
				if (x < 0 || z < 0 || x >= used.length || z >= used[0].length || used[x][z]) return false;
			}
		}
		return true;
	}

	/** ブロックのある所の箱：{x0, z0, x1, z1}（無ければ全体）。 */
	static int[] box(RoleGrid g) {
		int[] b = {Integer.MAX_VALUE, Integer.MAX_VALUE, -1, -1};
		g.forEach((x, y, z, c) -> {
			if (c.role() == KEEP) return;
			b[0] = Math.min(b[0], x);
			b[1] = Math.min(b[1], z);
			b[2] = Math.max(b[2], x);
			b[3] = Math.max(b[3], z);
		});
		if (b[2] < 0) return new int[] {0, 0, g.width() - 1, g.depth() - 1};
		return b;
	}

	/** 広場の真ん中に井戸（1）か噴水（2）を置く（区画図の材料の遺伝子で組み立てる）。 */
	private static void plaza(RoleGrid g, int kind, int cx, int cz, Genome genome, MaterialLookup lookup) {
		LayoutBuilder b = kind == 1 ? Layouts.WELL : Layouts.FOUNTAIN;
		int size = 2 * PLAZA_HALF + 1;
		Layout l = b.build(((Attachable) b).attachGenome(genome, new int[] {1, 1, 1, 1}), new Site(size, size, Math.min(g.height(), 8)), lookup);
		int ox = cx - PLAZA_HALF, oz = cz - PLAZA_HALF;
		l.grid().forEach((x, y, z, c) -> {
			if (c.role() != KEEP && g.inBounds(x + ox, y, z + oz)) g.set(x + ox, y, z + oz, c);
		});
	}
}
