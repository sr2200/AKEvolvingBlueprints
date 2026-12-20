package com.akf.blueprints.core.layout;

import static com.akf.blueprints.core.layout.BuildingRole.*;

import com.akf.blueprints.core.layout.FurnitureSet.Entry;
import com.akf.blueprints.core.layout.FurnitureSet.Item;
import com.akf.blueprints.core.layout.FurnitureSet.Place;
import com.akf.blueprints.core.layout.HousePlan.Wing;
import com.akf.blueprints.core.shared.grid.Cell;
import com.akf.blueprints.core.shared.grid.Dir;
import com.akf.blueprints.core.shared.grid.Pos;
import com.akf.blueprints.core.shared.grid.Role;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 小屋の中（段階27、R114〜R117、design.md 2.32）：仕切り → 床の模様 → 家具 → 中の明かり の順に、組み立てた格子へ足す。
 * 遺伝子がどれも既定（部屋 1・模様なし・内装なし・明かりなし）なら何もしない（前の版と同じ形。T111）。
 */
public final class Interior {
	/** 部屋の中の広さの下（Q82）。 */
	public static final int MIN_ROOM = 3;
	/** 明かりを2つにする部屋の長さ（これより長い時）。 */
	static final int LIGHT_SPAN = 9;
	/** 部屋の役割の並び（Q81）。1階と、2階から上。 */
	static final List<String> GROUND_ROLES = List.of("kitchen", "study", "storage", "bedroom");
	static final List<String> UPPER_ROLES = List.of("bedroom", "study", "storage", "kitchen");
	/** 直す決まりの名前（部屋の数を減らした）。 */
	public static final String FIX_ROOMS = "rooms";

	/**
	 * 仕切り1本。{@code alongZ} なら前後に走る（x が {@code pos}）、そうでなければ左右に走る（z が {@code pos}）。
	 * {@code lo}〜{@code hi} は走る向きの中の範囲（1階。前後に走って正面の壁まで届く物は、2階の張り出しの分も伸びる）。
	 */
	record Line(boolean alongZ, int pos, int lo, int hi) {
	}

	/** 部屋：同じ階の、中の床のマス。 */
	static final class Room {
		final int floor;
		final int fy;
		final List<int[]> cells = new ArrayList<>();
		final List<String> roles = new ArrayList<>();
		int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;

		Room(int floor, int fy) {
			this.floor = floor;
			this.fy = fy;
		}

		void add(int x, int z) {
			cells.add(new int[] {x, z});
			minX = Math.min(minX, x);
			maxX = Math.max(maxX, x);
			minZ = Math.min(minZ, z);
			maxZ = Math.max(maxZ, z);
		}

		double cx() {
			return (minX + maxX) / 2.0;
		}

		double cz() {
			return (minZ + maxZ) / 2.0;
		}
	}

	private Interior() {
	}

	/** 内装・部屋割り・床の模様・中の明かりを足す。部屋の数を減らした時は {@code fixes} に {@link #FIX_ROOMS} を足す。 */
	public static void apply(RoleGrid g, HousePlan p, List<String> fixes) {
		if (p.rooms < 2 && p.floorPattern == 0 && p.interiorLevel == 0 && p.innerLight == 0) return;
		List<Line> lines = p.rooms >= 2 && !p.court() ? partitions(g, p, fixes) : List.of();
		List<Room> rooms = rooms(g, p, lines);
		if (p.floorPattern > 0) for (Room r : rooms) floorPattern(g, r, p.floorPattern);
		Map<Integer, FloorState> floors = new HashMap<>();
		for (Room r : rooms) floors.computeIfAbsent(r.fy, fy -> new FloorState(g, fy, rooms)).rooms.add(r);
		if (p.interiorLevel > 0) furnish(g, p, rooms, floors);
		if (p.innerLight > 0) {
			for (Room r : rooms) lights(g, p, r, floors.get(r.fy));
			fillDark(g, p, rooms, floors);
		}
	}

	// ---- 仕切り（R117） ----

	/** 仕切りを決めて置く。入らなければ部屋の数を減らす（4 → 3 → 2 → 1）。 */
	static List<Line> partitions(RoleGrid g, HousePlan p, List<String> fixes) {
		int want = p.rooms;
		for (int r = want; r >= 2; r--) {
			for (boolean windows : new boolean[] {false, true}) {
				List<Line> ls = find(g, p, r, windows);
				if (ls == null) continue;
				build(g, p, ls);
				if (r != want) fixes.add(FIX_ROOMS);
				p.rooms = r;
				return ls;
			}
		}
		p.rooms = 1;
		fixes.add(FIX_ROOMS);
		return List.of();
	}

	private static List<Integer> candidates(int lo, int hi) {
		List<Integer> out = new ArrayList<>();
		for (int v = lo + MIN_ROOM; v <= hi - MIN_ROOM; v++) out.add(v);
		int mid2 = lo + hi;
		out.sort(Comparator.comparingInt(v -> Math.abs(2 * v - mid2)));
		return out;
	}

	private static List<Line> find(RoleGrid g, HousePlan p, int count, boolean windows) {
		boolean aZ = p.partitionDir == 0;
		int xl = p.x0() + 1, xh = p.x1() - 1, zl = p.z0() + 1, zh = p.z1() - 1;
		for (int a : aZ ? candidates(xl - 1, xh + 1) : candidates(zl - 1, zh + 1)) {
			Line la = aZ ? new Line(true, a, zl, zh) : new Line(false, a, xl, xh);
			if (!valid(g, p, la, List.of(), windows)) continue;
			if (count == 2) {
				if (keepsFloorsWhole(g, p, List.of(la))) return List.of(la);
				continue;
			}
			if (count == 3) {
				// 2本目は広い方の側（同じなら右・前）
				boolean high = aZ ? xh - a >= a - xl : zh - a >= a - zl;
				for (int b : aZ ? candidates(zl - 1, zh + 1) : candidates(xl - 1, xh + 1)) {
					Line lb = aZ ? new Line(false, b, high ? a + 1 : xl, high ? xh : a - 1) : new Line(true, b, high ? a + 1 : zl, high ? zh : a - 1);
					if (valid(g, p, lb, List.of(la), windows) && keepsFloorsWhole(g, p, List.of(la, lb))) return List.of(la, lb);
				}
			} else {
				for (int b : aZ ? candidates(zl - 1, zh + 1) : candidates(xl - 1, xh + 1)) {
					Line lb = aZ ? new Line(false, b, xl, xh) : new Line(true, b, zl, zh);
					if (valid(g, p, lb, List.of(la), windows) && keepsFloorsWhole(g, p, List.of(la, lb))) return List.of(la, lb);
				}
			}
		}
		return null;
	}

	/**
	 * 仕切りを置いても、どの階の立てる床も、前と同じ数のつながりのままか（階段の穴で狭くなった所を仕切りでふさがない）。
	 * 写しの格子に置いて確かめる。
	 */
	private static boolean keepsFloorsWhole(RoleGrid g, HousePlan p, List<Line> lines) {
		RoleGrid trial = g.copy();
		build(trial, p, lines);
		for (int k = 0; k < p.floors; k++) if (floorParts(trial, p, lines, k) != floorParts(g, p, List.of(), k)) return false;
		return true;
	}

	/** 階 {@code k} の本体の中の、立てる床のつながりの数（仕切りの上は数えない）。 */
	private static int floorParts(RoleGrid g, HousePlan p, List<Line> lines, int k) {
		int fy = p.floorY(k), zf = front(p, k), w = g.width();
		int[] court = p.courtBox();
		boolean[] seen = new boolean[w * g.depth()];
		int n = 0;
		ArrayDeque<int[]> q = new ArrayDeque<>();
		for (int x = p.x0() + 1; x < p.x1(); x++) {
			for (int z = p.z0() + 1; z < zf; z++) {
				if (seen[z * w + x] || !inBody(p, court, lines, k, x, z) || !standable(g, x, fy, z)) continue;
				n++;
				seen[z * w + x] = true;
				q.add(new int[] {x, z});
				while (!q.isEmpty()) {
					int[] c = q.poll();
					for (Dir d : Dir.values()) {
						int nx = c[0] + d.dx(), nz = c[1] + d.dz();
						if (nx <= p.x0() || nx >= p.x1() || nz <= p.z0() || nz >= zf || seen[nz * w + nx]) continue;
						if (!standable(g, nx, fy, nz) || onLine(lines, p, k, nx, nz) && g.role(nx, fy + 1, nz) != AIR) continue;
						seen[nz * w + nx] = true;
						q.add(new int[] {nx, nz});
					}
				}
			}
		}
		return n;
	}

	/** 階 {@code k} での、仕切りの範囲の上。 */
	private static int hiAt(HousePlan p, Line l, int k) {
		return l.alongZ && l.hi == p.z1() - 1 ? front(p, k) - 1 : l.hi;
	}

	/** 階 {@code k} の正面の壁の z。 */
	private static int front(HousePlan p, int k) {
		return k == 0 ? p.z1() : p.zTop();
	}

	private static int[] at(Line l, int t) {
		return l.alongZ ? new int[] {l.pos, t} : new int[] {t, l.pos};
	}

	private static boolean onLine(List<Line> lines, HousePlan p, int k, int x, int z) {
		for (Line l : lines) {
			if (l.alongZ ? x == l.pos && z >= l.lo && z <= hiAt(p, l, k) : z == l.pos && x >= l.lo && x <= hiAt(p, l, k)) return true;
		}
		return false;
	}

	/** 壁になれる（ブロックがあり、通れず、窓でない）。 */
	static boolean wallish(Role r) {
		return r instanceof BuildingRole b && b.solid() && !b.passable() && b != WINDOW && b != STAIR && !b.furniture();
	}

	private static boolean valid(RoleGrid g, HousePlan p, Line l, List<Line> others, boolean windows) {
		int h = p.floorHeight;
		for (int k = 0; k < p.floors; k++) {
			int fy = p.floorY(k), hi = hiAt(p, l, k);
			for (int t = l.lo; t <= hi; t++) {
				int[] c = at(l, t);
				if (onLine(others, p, k, c[0], c[1])) continue;
				if (g.role(c[0], fy, c[1]) != FLOOR) return false;
				for (int y = fy + 1; y <= fy + h; y++) if (g.role(c[0], y, c[1]) != AIR) return false;
			}
			for (int t : new int[] {l.lo - 1, hi + 1}) {
				int[] c = at(l, t);
				if (onLine(others, p, k, c[0], c[1])) continue;
				for (int y = fy + 1; y <= fy + h; y++) {
					Role r = g.role(c[0], y, c[1]);
					if (!wallish(r) && !(windows && r == WINDOW)) return false;
				}
			}
		}
		return true;
	}

	private static void build(RoleGrid g, HousePlan p, List<Line> lines) {
		int h = p.floorHeight;
		for (int k = 0; k < p.floors; k++) {
			int fy = p.floorY(k);
			for (Line l : lines) {
				int hi = hiAt(p, l, k);
				for (int t = l.lo - 1; t <= hi + 1; t++) {
					int[] c = at(l, t);
					boolean end = t < l.lo || t > hi;
					for (int y = fy + 1; y <= fy + h; y++) {
						if (!end) g.set(c[0], y, c[1], WALL);
						else if (g.role(c[0], y, c[1]) == WINDOW) g.set(c[0], y, c[1], WALL); // ずらしきれない時の窓（Q83）
					}
				}
			}
			// 出入口：区切りごとに1つ
			for (Line l : lines) {
				int hi = hiAt(p, l, k);
				List<Integer> cuts = new ArrayList<>();
				for (Line o : lines) {
					if (o == l || o.alongZ == l.alongZ) continue;
					if (o.pos >= l.lo && o.pos <= hi && l.pos >= o.lo - 1 && l.pos <= hiAt(p, o, k) + 1) cuts.add(o.pos);
				}
				int s = l.lo;
				cuts.sort(null);
				cuts.add(hi + 1);
				for (int cut : cuts) {
					if (cut - 1 >= s) opening(g, l, s, cut - 1, fy);
					s = cut + 1;
				}
			}
		}
	}

	/** 区切り {@code s0}〜{@code s1} に出入口（高さ 2）をあける。両側が立てる床の所の、真ん中に近い所。 */
	private static void opening(RoleGrid g, Line l, int s0, int s1, int fy) {
		List<Integer> ts = new ArrayList<>();
		for (int t = s0; t <= s1; t++) ts.add(t);
		ts.sort(Comparator.comparingInt(t -> Math.abs(2 * t - s0 - s1)));
		int pick = ts.getFirst();
		for (int t : ts) {
			int[] c = at(l, t);
			int ax = l.alongZ ? 1 : 0, az = l.alongZ ? 0 : 1;
			if (standable(g, c[0] - ax, fy, c[1] - az) && standable(g, c[0] + ax, fy, c[1] + az)) {
				pick = t;
				break;
			}
		}
		int[] c = at(l, pick);
		g.set(c[0], fy + 1, c[1], AIR);
		g.set(c[0], fy + 2, c[1], AIR);
	}

	/** 階の床 {@code fy} の上に立てて、頭の上も空いている。 */
	static boolean standable(RoleGrid g, int x, int fy, int z) {
		Role below = g.role(x, fy, z), feet = g.role(x, fy + 1, z), head = g.role(x, fy + 2, z);
		return below != null && below.walkable() && (feet == AIR || feet == CARPET) && head != null && head.passable();
	}

	// ---- 部屋 ----

	/** 部屋の一覧（1階は扉のある部屋から近い順、2階から上は並びの順。張り出しの部屋はその階の後ろ）と、役割の割り振り（Q81）。 */
	static List<Room> rooms(RoleGrid g, HousePlan p, List<Line> lines) {
		List<Room> out = new ArrayList<>();
		int[] court = p.courtBox();
		int dx = p.x0() + p.doorAlong, dz = p.doorZ() - 1;
		for (int k = 0; k < p.floors; k++) {
			int fy = p.floorY(k), zf = front(p, k);
			boolean[] seen = new boolean[g.width() * g.depth()];
			List<Room> floor = new ArrayList<>();
			for (int x = p.x0() + 1; x < p.x1(); x++) {
				for (int z = p.z0() + 1; z < zf; z++) {
					if (seen[z * g.width() + x] || !inBody(p, court, lines, k, x, z)) continue;
					Room r = new Room(k, fy);
					ArrayDeque<int[]> q = new ArrayDeque<>();
					q.add(new int[] {x, z});
					seen[z * g.width() + x] = true;
					while (!q.isEmpty()) {
						int[] c = q.poll();
						r.add(c[0], c[1]);
						for (Dir d : Dir.values()) {
							int nx = c[0] + d.dx(), nz = c[1] + d.dz();
							if (nx <= p.x0() || nx >= p.x1() || nz <= p.z0() || nz >= zf) continue;
							if (seen[nz * g.width() + nx] || !inBody(p, court, lines, k, nx, nz)) continue;
							seen[nz * g.width() + nx] = true;
							q.add(new int[] {nx, nz});
						}
					}
					floor.add(r);
				}
			}
			if (k == 0) floor.sort(Comparator.comparingDouble(r -> contains(r, dx, dz) ? -1 : Math.abs(r.cx() - dx) + Math.abs(r.cz() - dz)));
			for (Wing w : p.wings) {
				if (k >= (w.full ? p.wingFloors(w) : 1)) continue;
				int[] b = HouseLayout.wingBox(p, w);
				Room r = new Room(k, fy);
				for (int x = b[0] + 1; x < b[2]; x++) {
					for (int z = b[1] + 1; z < b[3]; z++) if (!(x >= p.x0() && x <= p.x1() && z >= p.z0() && z <= p.zTop())) r.add(x, z);
				}
				if (!r.cells.isEmpty()) floor.add(r);
			}
			List<String> seq = k == 0 ? GROUND_ROLES : UPPER_ROLES;
			for (int i = 0; i < floor.size(); i++) {
				Room r = floor.get(i);
				r.roles.add(seq.get((i + p.roomTheme) % seq.size()));
				if (floor.size() == 1) r.roles.add(seq.get((1 + p.roomTheme) % seq.size()));
			}
			out.addAll(floor);
		}
		return out;
	}

	private static boolean contains(Room r, int x, int z) {
		for (int[] c : r.cells) if (c[0] == x && c[1] == z) return true;
		return false;
	}

	private static boolean inBody(HousePlan p, int[] court, List<Line> lines, int k, int x, int z) {
		if (court != null && x >= court[0] - 1 && x <= court[2] + 1 && z >= court[1] - 1 && z <= court[3] + 1) return false;
		return !onLine(lines, p, k, x, z);
	}

	// ---- 床の模様（R114） ----

	static void floorPattern(RoleGrid g, Room r, int pattern) {
		Set<Long> in = new java.util.HashSet<>();
		for (int[] c : r.cells) in.add(key(c[0], c[1]));
		for (int[] c : r.cells) {
			int x = c[0], z = c[1];
			if (pattern == 3) {
				boolean inner = x > r.minX && x < r.maxX && z > r.minZ && z < r.maxZ;
				if (inner && g.role(x, r.fy + 1, z) == AIR && g.role(x, r.fy, z) instanceof BuildingRole b && b.walkable()) g.set(x, r.fy + 1, z, CARPET);
				continue;
			}
			if (g.role(x, r.fy, z) != FLOOR) continue;
			boolean accent = pattern == 1 ? ((x + z) & 1) == 1
					: !in.contains(key(x + 1, z)) || !in.contains(key(x - 1, z)) || !in.contains(key(x, z + 1)) || !in.contains(key(x, z - 1));
			if (accent) g.set(x, r.fy, z, FLOOR_ACCENT);
		}
	}

	private static long key(int x, int z) {
		return ((long) x << 32) ^ (z & 0xffffffffL);
	}

	// ---- 家具（R115・R116） ----

	/** 階ごとの、立てる床と、ふさいではいけない所。家具を1つ置くたびに、つながりが変わらないかを見る。 */
	static final class FloorState {
		final RoleGrid g;
		final int fy;
		final int w;
		final boolean[] free;
		final boolean[] reserved;
		final boolean[] member;
		final List<Room> rooms = new ArrayList<>();
		final int parts;

		FloorState(RoleGrid g, int fy, List<Room> all) {
			this.g = g;
			this.fy = fy;
			this.w = g.width();
			free = new boolean[w * g.depth()];
			reserved = new boolean[w * g.depth()];
			member = new boolean[w * g.depth()];
			for (Room r : all) {
				if (r.fy != fy) continue;
				for (int[] c : r.cells) {
					member[c[1] * w + c[0]] = true;
					if (standable(g, c[0], fy, c[1])) free[c[1] * w + c[0]] = true;
				}
			}
			for (Room r : all) {
				if (r.fy != fy) continue;
				for (int[] c : r.cells) if (free[c[1] * w + c[0]] && mustStayOpen(c[0], c[1])) reserved[c[1] * w + c[0]] = true;
			}
			parts = parts();
		}

		/** 扉・出入口・階段・はしごのマスか、その前（家具を置かない）。 */
		private boolean mustStayOpen(int x, int z) {
			if (g.role(x, fy, z) == STAIR) return true; // 階段のいちばん上
			for (Dir d : Dir.values()) {
				int nx = x + d.dx(), nz = z + d.dz();
				Role feet = g.role(nx, fy + 1, nz), floor = g.role(nx, fy, nz);
				if (feet == null) continue;
				if (feet == DOOR_LOWER || feet == LADDER || feet == STAIR || floor == LADDER || floor == STAIR) return true;
				boolean outside = nx < 0 || nz < 0 || nx >= w || nz >= g.depth() || !member[nz * w + nx];
				if (outside && feet.passable() && g.role(nx, fy + 2, nz) != null && g.role(nx, fy + 2, nz).passable()) return true;
			}
			return false;
		}

		boolean open(int x, int z) {
			return x >= 0 && z >= 0 && x < w && z < g.depth() && free[z * w + x] && !reserved[z * w + x];
		}

		/** 立てる床のつながりの数。 */
		private int parts() {
			boolean[] seen = new boolean[free.length];
			int n = 0;
			ArrayDeque<Integer> q = new ArrayDeque<>();
			for (int i = 0; i < free.length; i++) {
				if (!free[i] || seen[i]) continue;
				n++;
				seen[i] = true;
				q.add(i);
				while (!q.isEmpty()) {
					int c = q.poll(), x = c % w, z = c / w;
					for (Dir d : Dir.values()) {
						int nx = x + d.dx(), nz = z + d.dz();
						if (nx < 0 || nz < 0 || nx >= w || nz >= g.depth()) continue;
						int j = nz * w + nx;
						if (free[j] && !seen[j]) {
							seen[j] = true;
							q.add(j);
						}
					}
				}
			}
			return n;
		}

		/** マスをふさぐ。つながりが変わるなら戻して false。 */
		boolean occupy(List<int[]> cells) {
			for (int[] c : cells) if (!open(c[0], c[1])) return false;
			for (int[] c : cells) free[c[1] * w + c[0]] = false;
			if (parts() == parts) return true;
			for (int[] c : cells) free[c[1] * w + c[0]] = true;
			return false;
		}
	}

	private static void furnish(RoleGrid g, HousePlan p, List<Room> rooms, Map<Integer, FloorState> floors) {
		FurnitureSet set = p.lookup.furniture();
		Map<Room, List<int[]>> placed = new HashMap<>();
		Set<Item> done = EnumSet.noneOf(Item.class);
		if (p.interiorLevel >= 3) {
			for (Room r : rooms) for (String role : r.roles) for (Entry e : set.room(role)) if (place(g, r, floors.get(r.fy), e, placed)) done.add(e.item());
		}
		if (p.interiorLevel >= 2) {
			for (Entry e : set.minimal()) {
				if (done.contains(e.item())) continue;
				List<Room> order = new ArrayList<>(rooms);
				if (e.item() == Item.BED && p.floors >= 2) order.sort(Comparator.comparingInt(r -> r.floor == 0 ? 1 : 0));
				for (Room r : order) {
					if (place(g, r, floors.get(r.fy), e, placed)) {
						done.add(e.item());
						break;
					}
				}
			}
		}
		for (Room r : rooms) for (Entry e : set.small()) place(g, r, floors.get(r.fy), e, placed);
	}

	/** 置く物1つ（{@code count} の数まで）を部屋に置く。1つでも置けたら true。 */
	static boolean place(RoleGrid g, Room r, FloorState fs, Entry e, Map<Room, List<int[]>> placed) {
		boolean any = false;
		List<int[]> mine = placed.computeIfAbsent(r, k -> new ArrayList<>());
		for (int n = 0; n < e.count(); n++) {
			boolean ok = switch (e.item()) {
				case BED -> bed(g, r, fs, mine);
				case TABLE -> table(g, r, fs, mine);
				case CARPET -> carpet(g, r, fs, mine);
				default -> single(g, r, fs, e, mine);
			};
			if (!ok) break;
			any = true;
		}
		return any;
	}

	/** 壁ぎわの、はり付く壁の向き（窓の前・窓の下は使わない）。 */
	private static List<Dir> walls(RoleGrid g, int x, int fy, int z) {
		List<Dir> out = new ArrayList<>();
		for (Dir d : Dir.values()) {
			int nx = x + d.dx(), nz = z + d.dz();
			if (!wallish(g.role(nx, fy + 1, nz))) continue;
			if (g.role(nx, fy + 2, nz) == WINDOW) continue;
			out.add(d);
		}
		return out;
	}

	/** 置き場所の候補（並びは、すでに置いた家具とふさげない所から遠い順）。値は {x, z, 外の向きの番号}。 */
	private static List<int[]> spots(RoleGrid g, Room r, FloorState fs, Place place, List<int[]> mine) {
		List<int[]> out = new ArrayList<>();
		for (int[] c : r.cells) {
			int x = c[0], z = c[1];
			if (!fs.open(x, z)) continue;
			List<Dir> ws = walls(g, x, r.fy, z);
			switch (place) {
				case WALL -> {
					if (!ws.isEmpty()) out.add(new int[] {x, z, ws.getFirst().ordinal()});
				}
				case CORNER -> {
					for (Dir a : ws) {
						if (ws.contains(a.clockwise())) {
							out.add(new int[] {x, z, a.ordinal()});
							break;
						}
					}
				}
				case CENTER -> {
					boolean ok = true;
					for (Dir d : Dir.values()) if (!fs.free[(z + d.dz()) * fs.w + x + d.dx()]) ok = false;
					if (ok && ws.isEmpty()) out.add(new int[] {x, z, Dir.NORTH.ordinal()});
				}
			}
		}
		List<int[]> marks = new ArrayList<>(mine);
		for (int[] c : r.cells) if (fs.reserved[c[1] * fs.w + c[0]]) marks.add(c);
		out.sort(Comparator.comparingInt((int[] s) -> -distance(s, marks)));
		return out;
	}

	private static int distance(int[] s, List<int[]> marks) {
		int best = 64;
		for (int[] m : marks) best = Math.min(best, Math.abs(m[0] - s[0]) + Math.abs(m[1] - s[1]));
		return best;
	}

	private static boolean single(RoleGrid g, Room r, FloorState fs, Entry e, List<int[]> mine) {
		for (int[] s : spots(g, r, fs, e.place(), mine)) {
			if (!fs.occupy(List.of(s))) continue;
			Dir wall = Dir.values()[s[2]];
			g.set(s[0], r.fy + 1, s[1], Cell.of(e.item().role, e.place() == Place.CENTER ? Dir.SOUTH : wall.opposite()));
			mine.add(s);
			return true;
		}
		return false;
	}

	/** ベッド：頭を壁につけ、足を部屋の方へ。 */
	private static boolean bed(RoleGrid g, Room r, FloorState fs, List<int[]> mine) {
		for (int[] s : spots(g, r, fs, Place.WALL, mine)) {
			for (Dir d : walls(g, s[0], r.fy, s[1])) {
				int fx = s[0] - d.dx(), fz = s[1] - d.dz();
				if (!contains(r, fx, fz) || !fs.occupy(List.of(s, new int[] {fx, fz}))) continue;
				g.set(s[0], r.fy + 1, s[1], Cell.of(FURN_BED_HEAD, d));
				g.set(fx, r.fy + 1, fz, Cell.of(FURN_BED_FOOT, d));
				mine.add(s);
				mine.add(new int[] {fx, fz});
				return true;
			}
		}
		return false;
	}

	/** テーブル：壁から離れた所に置き、空いている横に椅子を2つまで（テーブルを向く）。 */
	private static boolean table(RoleGrid g, Room r, FloorState fs, List<int[]> mine) {
		for (int[] s : spots(g, r, fs, Place.CENTER, mine)) {
			if (!fs.occupy(List.of(s))) continue;
			g.set(s[0], r.fy + 1, s[1], Cell.of(FURN_TABLE));
			mine.add(s);
			int chairs = 0;
			for (Dir d : Dir.values()) {
				if (chairs >= 2) break;
				int cx = s[0] + d.dx(), cz = s[1] + d.dz();
				if (!contains(r, cx, cz) || !fs.occupy(List.of(new int[] {cx, cz}))) continue;
				g.set(cx, r.fy + 1, cz, Cell.of(FURN_CHAIR, d));
				mine.add(new int[] {cx, cz});
				chairs++;
			}
			return true;
		}
		return false;
	}

	/** じゅうたん：壁から離れた所（通れるので、ふさがない）。 */
	private static boolean carpet(RoleGrid g, Room r, FloorState fs, List<int[]> mine) {
		for (int[] s : spots(g, r, fs, Place.CENTER, mine)) {
			if (g.role(s[0], r.fy + 1, s[1]) != AIR) continue;
			g.set(s[0], r.fy + 1, s[1], CARPET);
			return true;
		}
		return false;
	}

	// ---- 中の明かり（R114） ----

	static void lights(RoleGrid g, HousePlan p, Room r, FloorState fs) {
		boolean longX = r.maxX - r.minX + 1 > LIGHT_SPAN, longZ = r.maxZ - r.minZ + 1 > LIGHT_SPAN;
		List<List<int[]>> areas = new ArrayList<>();
		if (longX || longZ) {
			List<int[]> a = new ArrayList<>(), b = new ArrayList<>();
			for (int[] c : r.cells) ((longX ? c[0] <= r.cx() : c[1] <= r.cz()) ? a : b).add(c);
			areas.add(a);
			areas.add(b);
		} else {
			areas.add(r.cells);
		}
		for (List<int[]> area : areas) {
			if (area.isEmpty()) continue;
			double cx = 0, cz = 0;
			for (int[] c : area) {
				cx += c[0];
				cz += c[1];
			}
			double mx = cx / area.size(), mz = cz / area.size();
			List<int[]> sorted = new ArrayList<>(area);
			sorted.sort(Comparator.comparingDouble(c -> (c[0] - mx) * (c[0] - mx) + (c[1] - mz) * (c[1] - mz)));
			place(g, p, r, fs, sorted, p.innerLight);
		}
	}

	/** 明かりの置き方 {@code kind}（1 吊る・2 壁の松明・3 床に置く）で、{@code sorted} の前の方から置ける所に1つ置く。置けたか。 */
	private static boolean place(RoleGrid g, HousePlan p, Room r, FloorState fs, List<int[]> sorted, int kind) {
		return switch (kind) {
			case 1 -> hanging(g, p, r, sorted);
			case 2 -> wallLight(g, r, sorted);
			default -> floorLamp(g, r, fs, sorted);
		};
	}

	// ---- 敵がわかないかの確かめ（R119、I37） ----

	/** 足す明かりの数の上（1つの家で）。 */
	static final int MAX_EXTRA_LIGHTS = 24;

	/**
	 * 部屋の中で明るさ 0 の床（敵が湧ける所）が無くなるまで、その床にいちばん近い所へ明かりを足す。置き方は家の遺伝子と同じものを先に試し、
	 * 置けなければ床に置く・吊る・壁の順に試す。どれも置けない床はあきらめる（SealedLights と同じく、明かりは固くないマスだけを通ると数える）。
	 */
	static void fillDark(RoleGrid g, HousePlan p, List<Room> rooms, Map<Integer, FloorState> floors) {
		Set<Long> skipped = new java.util.HashSet<>();
		for (int added = 0; added < MAX_EXTRA_LIGHTS;) {
			int[] light = SealedLights.lightMap(g);
			Room in = null;
			int[] dark = null;
			search:
			for (Room r : rooms) {
				for (int[] c : r.cells) {
					int y = r.fy + 1;
					if (skipped.contains(key(c[0], y, c[1])) || !SealedLights.darkFloor(g, c[0], y, c[1])) continue;
					if (light[SealedLights.index(g, c[0], y, c[1])] > 0) continue;
					in = r;
					dark = c;
					break search;
				}
			}
			if (dark == null) return;
			int dx = dark[0], dz = dark[1];
			List<int[]> sorted = new ArrayList<>(in.cells);
			sorted.sort(Comparator.comparingInt(c -> Math.abs(c[0] - dx) + Math.abs(c[1] - dz)));
			boolean placed = false;
			for (int kind : new int[] {p.innerLight, 3, 1, 2}) {
				if (place(g, p, in, floors.get(in.fy), sorted, kind)) {
					placed = true;
					break;
				}
			}
			if (!placed) {
				skipped.add(key(dx, in.fy + 1, dz));
				continue;
			}
			added++;
			// 置いても届かなければ、その床はあきらめる（同じ所に何度も足さない）
			if (SealedLights.lightMap(g)[SealedLights.index(g, dx, in.fy + 1, dz)] == 0) skipped.add(key(dx, in.fy + 1, dz));
		}
	}

	/**
	 * 部屋の一覧に入らない中の床（翼の上の階・塔の部屋など）も、明るさ 0 なら明かりを足す（R119）。家具を避けるため、
	 * 置くのは壁の松明か吊る明かりだけにする（どちらも通れて、歩く所をふさがない）。中の明かりが「なし」の家では何もしない。
	 */
	static void fillDarkInside(RoleGrid g, HousePlan p, List<Pos> inside) {
		if (p.innerLight == 0) return;
		Set<Long> skipped = new java.util.HashSet<>();
		for (int added = 0; added < MAX_EXTRA_LIGHTS;) {
			int[] light = SealedLights.lightMap(g);
			Pos dark = null;
			for (Pos c : inside) {
				if (!g.inBounds(c.x(), c.y(), c.z()) || skipped.contains(key(c.x(), c.y(), c.z()))) continue;
				if (!SealedLights.darkFloor(g, c.x(), c.y(), c.z()) || light[SealedLights.index(g, c.x(), c.y(), c.z())] > 0) continue;
				dark = c;
				break;
			}
			if (dark == null) return;
			Pos d0 = dark;
			List<Pos> sorted = new ArrayList<>();
			for (Pos c : inside) if (c.y() == d0.y() && Math.abs(c.x() - d0.x()) + Math.abs(c.z() - d0.z()) <= SealedLights.LAMP_LEVEL - 2) sorted.add(c);
			sorted.sort(Comparator.comparingInt(c -> Math.abs(c.x() - d0.x()) + Math.abs(c.z() - d0.z())));
			boolean placed = false;
			for (Pos c : sorted) {
				if (torchAt(g, c) || hangAbove(g, c)) {
					placed = true;
					break;
				}
			}
			long k = key(d0.x(), d0.y(), d0.z());
			if (!placed) {
				skipped.add(k);
				continue;
			}
			added++;
			if (SealedLights.lightMap(g)[SealedLights.index(g, d0.x(), d0.y(), d0.z())] == 0) skipped.add(k);
		}
	}

	/** 足の高さ {@code c} の1つ上に、となりの壁にはり付けて松明を置く。置けたか。 */
	private static boolean torchAt(RoleGrid g, Pos c) {
		int x = c.x(), y = c.y() + 1, z = c.z();
		if (!g.inBounds(x, y, z) || g.role(x, y, z) != AIR) return false;
		Role feet = g.role(x, c.y(), z);
		if (!(feet == AIR || feet == CARPET || feet instanceof BuildingRole b && b.furniture())) return false;
		for (Dir d : Dir.values()) {
			if (!g.inBounds(x + d.dx(), y, z + d.dz()) || !(g.role(x + d.dx(), y, z + d.dz()) instanceof BuildingRole b) || !DecorSupport.SUPPORT.contains(b)) continue;
			g.set(x, y, z, Cell.of(DECOR_LIGHT, d.opposite()));
			return true;
		}
		return false;
	}

	/** 足の高さ {@code c} の真上の天井から明かりを吊る（頭に当たらない高さ：足から2つ上より上）。置けたか。 */
	private static boolean hangAbove(RoleGrid g, Pos c) {
		int x = c.x(), z = c.z(), y = c.y();
		if (g.role(x, y, z) != AIR) return false;
		while (y + 1 < g.height() && g.role(x, y + 1, z) == AIR) y++;
		if (y + 1 >= g.height() || y < c.y() + 2) return false;
		if (!(g.role(x, y + 1, z) instanceof BuildingRole above) || !DecorSupport.SUPPORT.contains(above)) return false;
		g.set(x, y, z, DECOR_LAMP_HANGING);
		return true;
	}

	private static long key(int x, int y, int z) {
		return ((long) x << 40) | ((long) (y & 0xFFFFF) << 20) | (z & 0xFFFFF);
	}

	private static boolean hanging(RoleGrid g, HousePlan p, Room r, List<int[]> sorted) {
		int top = r.fy + p.floorHeight;
		for (int[] c : sorted) {
			int x = c[0], z = c[1];
			if (!(g.role(x, r.fy, z) instanceof BuildingRole b) || !b.walkable()) continue;
			if (g.role(x, top, z) != AIR || g.role(x, top + 1, z) == null || !g.role(x, top + 1, z).solid()) continue;
			boolean clear = true;
			for (int y = r.fy + 1; y < top && clear; y++) {
				Role role = g.role(x, y, z);
				if (role == STAIR || role == LADDER || y >= r.fy + 2 && role != AIR) clear = false;
			}
			if (!clear) continue;
			g.set(x, top, z, DECOR_LAMP_HANGING);
			return true;
		}
		return false;
	}

	private static boolean wallLight(RoleGrid g, Room r, List<int[]> sorted) {
		int y = r.fy + 2;
		for (int[] c : sorted) {
			int x = c[0], z = c[1];
			Role feet = g.role(x, r.fy + 1, z);
			if (g.role(x, y, z) != AIR || !(feet == AIR || feet == CARPET || feet instanceof BuildingRole b && b.furniture())) continue;
			for (Dir d : Dir.values()) {
				if (!(g.role(x + d.dx(), y, z + d.dz()) instanceof BuildingRole b) || !DecorSupport.SUPPORT.contains(b)) continue;
				g.set(x, y, z, Cell.of(DECOR_LIGHT, d.opposite()));
				return true;
			}
		}
		return false;
	}

	private static boolean floorLamp(RoleGrid g, Room r, FloorState fs, List<int[]> sorted) {
		for (Place place : new Place[] {Place.CORNER, Place.WALL}) {
			for (int[] c : sorted) {
				int x = c[0], z = c[1];
				if (!fs.open(x, z)) continue;
				List<Dir> ws = walls(g, x, r.fy, z);
				boolean ok = place == Place.WALL ? !ws.isEmpty() : ws.stream().anyMatch(a -> ws.contains(a.clockwise()));
				if (!ok || !fs.occupy(List.of(c))) continue;
				g.set(x, r.fy + 1, z, DECOR_LAMP);
				return true;
			}
		}
		return false;
	}
}
