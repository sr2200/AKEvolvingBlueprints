package com.akf.blueprints.core.layout;

import com.akf.blueprints.core.shared.grid.Pos;
import com.akf.blueprints.core.shared.grid.Role;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.List;

/**
 * 閉じた空間の明かり（2026-12-12）：外からも扉からも歩いて入れない空気（屋根裏・閉じた層など）で、敵が湧ける所に、
 * 置く明かり（{@link BuildingRole#DECOR_LAMP}）を足す。遊ぶ人は中に入れないので、松明を置けないため。
 *
 * <p>湧ける所：空気のマスで、下が立てる役割、上も固くない。明かりは固くないマスだけを通り、1マス進むごとに 1 暗くなると数える。
 * 敵は明るさ 0 の所だけに湧く（オーバーワールド）ので、湧ける所がどれも 1 以上になるまで、いちばん多く照らせる床の上に明かりを置く。
 * 明かりのブロックは材料の組で変わる（ランタン 15・魂のランタン 10）ので、暗い方の {@link #LAMP_LEVEL} で数える。
 */
public final class SealedLights {
	/** 置く明かりの明るさ（魂のランタン）。 */
	static final int LAMP_LEVEL = 10;
	/** 壁の松明の明るさ。 */
	static final int TORCH_LEVEL = 14;
	private static final int[][] STEPS = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};

	private SealedLights() {
	}

	/** 閉じた空間に明かりを足した組み立ての結果（足す所が無ければ、そのまま返す）。 */
	public static Layout apply(Layout layout) {
		RoleGrid g = layout.grid().copy();
		if (add(g, layout.start()) == 0) return layout;
		return new Layout(g, layout.start(), layout.rooms(), layout.inside(), layout.materials(), layout.fixes());
	}

	/** 格子 {@code g} の閉じた空間に明かりを足す。足した数を返す。 */
	public static int add(RoleGrid g, Pos start) {
		int w = g.width(), h = g.height(), d = g.depth();
		boolean[] reached = reach(g, start);
		int[] light = new int[w * h * d];
		for (int x = 0; x < w; x++) {
			for (int y = 0; y < h; y++) {
				for (int z = 0; z < d; z++) {
					int level = emission(g.role(x, y, z));
					if (level > 0) spread(g, light, x, y, z, level);
				}
			}
		}
		int added = 0;
		boolean[] skipped = new boolean[w * h * d];
		while (true) {
			int u = firstDark(g, reached, light, skipped);
			if (u < 0) return added;
			int[] best = bestLamp(g, reached, light, u);
			if (best == null) {
				skipped[u] = true;
				continue;
			}
			g.set(best[0], best[1], best[2], BuildingRole.DECOR_LAMP);
			spread(g, light, best[0], best[1], best[2], LAMP_LEVEL);
			added++;
		}
	}

	/** 格子の中の明かりから広げた明るさ（日の光は数えない）。並びは {@link #index}。 */
	static int[] lightMap(RoleGrid g) {
		int[] light = new int[g.width() * g.height() * g.depth()];
		for (int x = 0; x < g.width(); x++) {
			for (int y = 0; y < g.height(); y++) {
				for (int z = 0; z < g.depth(); z++) {
					int level = emission(g.role(x, y, z));
					if (level > 0) spread(g, light, x, y, z, level);
				}
			}
		}
		return light;
	}

	/**
	 * 中（{@link Layout#inside()}）で、敵が湧けて明かりが届かない所の数（R119、I37。机の案の説明に出す）。
	 * 湧ける所：空気のマスで、下が立てる役割、上も固くない。日の光は数えない（夜にわくかを見るため）。
	 */
	public static int darkInside(Layout layout) {
		RoleGrid g = layout.grid();
		int[] light = lightMap(g);
		int dark = 0;
		for (Pos p : layout.inside()) {
			if (!g.inBounds(p.x(), p.y(), p.z())) continue;
			if (light[index(g, p.x(), p.y(), p.z())] == 0 && darkFloor(g, p.x(), p.y(), p.z())) dark++;
		}
		return dark;
	}

	/** 敵が湧ける所の形か（明るさは見ない）：空気で、下が立てる役割、上が固くない。 */
	static boolean darkFloor(RoleGrid g, int x, int y, int z) {
		if (y == 0 || g.role(x, y, z) != BuildingRole.AIR || !g.role(x, y - 1, z).walkable()) return false;
		return y + 1 >= g.height() || !g.role(x, y + 1, z).solid();
	}

	/** 閉じた空間で、敵が湧けて明かりが届かない所の数（テスト用）。 */
	static int darkSpots(RoleGrid g, Pos start) {
		boolean[] reached = reach(g, start);
		int[] light = new int[g.width() * g.height() * g.depth()];
		for (int x = 0; x < g.width(); x++) {
			for (int y = 0; y < g.height(); y++) {
				for (int z = 0; z < g.depth(); z++) {
					int level = emission(g.role(x, y, z));
					if (level > 0) spread(g, light, x, y, z, level);
				}
			}
		}
		int dark = 0;
		for (int x = 0; x < g.width(); x++) {
			for (int y = 0; y < g.height(); y++) {
				for (int z = 0; z < g.depth(); z++) if (light[index(g, x, y, z)] == 0 && spawnable(g, reached, x, y, z)) dark++;
			}
		}
		return dark;
	}

	/** 外（格子のふち）と扉の前から、歩いて行ける所（固くないか、通れる役割）。 */
	static boolean[] reach(RoleGrid g, Pos start) {
		int w = g.width(), h = g.height(), d = g.depth();
		boolean[] seen = new boolean[w * h * d];
		ArrayDeque<int[]> queue = new ArrayDeque<>();
		for (int x = 0; x < w; x++) {
			for (int y = 0; y < h; y++) {
				for (int z = 0; z < d; z++) {
					boolean border = x == 0 || z == 0 || x == w - 1 || z == d - 1 || y == h - 1;
					if (border) visit(g, seen, queue, x, y, z);
				}
			}
		}
		if (start != null) visit(g, seen, queue, start.x(), start.y(), start.z());
		while (!queue.isEmpty()) {
			int[] c = queue.poll();
			for (int[] s : STEPS) visit(g, seen, queue, c[0] + s[0], c[1] + s[1], c[2] + s[2]);
		}
		return seen;
	}

	private static void visit(RoleGrid g, boolean[] seen, ArrayDeque<int[]> queue, int x, int y, int z) {
		if (!g.inBounds(x, y, z)) return;
		int i = index(g, x, y, z);
		if (seen[i]) return;
		Role r = g.role(x, y, z);
		if (r.solid() && !r.passable()) return;
		seen[i] = true;
		queue.add(new int[] {x, y, z});
	}

	/** 閉じた空間で敵が湧ける所か。 */
	static boolean spawnable(RoleGrid g, boolean[] reached, int x, int y, int z) {
		if (y == 0 || reached[index(g, x, y, z)] || g.role(x, y, z) != BuildingRole.AIR) return false;
		if (!g.role(x, y - 1, z).walkable()) return false;
		return y + 1 >= g.height() || !g.role(x, y + 1, z).solid();
	}

	private static int firstDark(RoleGrid g, boolean[] reached, int[] light, boolean[] skipped) {
		for (int x = 0; x < g.width(); x++) {
			for (int y = 0; y < g.height(); y++) {
				for (int z = 0; z < g.depth(); z++) {
					int i = index(g, x, y, z);
					if (light[i] == 0 && !skipped[i] && spawnable(g, reached, x, y, z)) return i;
				}
			}
		}
		return -1;
	}

	/** 暗い所 {@code u} に明かりが届く床の上のうち、暗い湧ける所をいちばん多く照らせる所（無ければ null）。 */
	private static int[] bestLamp(RoleGrid g, boolean[] reached, int[] light, int u) {
		int[] best = null;
		int bestCount = 0;
		for (int[] c : within(g, pos(g, u), LAMP_LEVEL - 1)) {
			if (!lampFits(g, reached, c[0], c[1], c[2])) continue;
			int count = 0;
			for (int[] o : within(g, c, LAMP_LEVEL - 1)) {
				int i = index(g, o[0], o[1], o[2]);
				if (light[i] == 0 && spawnable(g, reached, o[0], o[1], o[2])) count++;
			}
			if (count > bestCount) {
				bestCount = count;
				best = c;
			}
		}
		return best;
	}

	/** 置く明かりを置ける所：閉じた空間の空気で、下が全部のブロック。 */
	private static boolean lampFits(RoleGrid g, boolean[] reached, int x, int y, int z) {
		if (y == 0 || reached[index(g, x, y, z)] || g.role(x, y, z) != BuildingRole.AIR) return false;
		return g.role(x, y - 1, z) instanceof BuildingRole below && DecorSupport.SUPPORT.contains(below);
	}

	/** {@code from} から、固くないマスを通って {@code range} 歩以内の所（{@code from} を含む）。 */
	private static List<int[]> within(RoleGrid g, int[] from, int range) {
		int[] dist = new int[g.width() * g.height() * g.depth()];
		Arrays.fill(dist, -1);
		java.util.ArrayList<int[]> out = new java.util.ArrayList<>();
		ArrayDeque<int[]> queue = new ArrayDeque<>();
		dist[index(g, from[0], from[1], from[2])] = 0;
		queue.add(from);
		while (!queue.isEmpty()) {
			int[] c = queue.poll();
			out.add(c);
			int dc = dist[index(g, c[0], c[1], c[2])];
			if (dc == range) continue;
			for (int[] s : STEPS) {
				int x = c[0] + s[0], y = c[1] + s[1], z = c[2] + s[2];
				if (!g.inBounds(x, y, z) || g.role(x, y, z).solid()) continue;
				int i = index(g, x, y, z);
				if (dist[i] >= 0) continue;
				dist[i] = dc + 1;
				queue.add(new int[] {x, y, z});
			}
		}
		return out;
	}

	/** 明るさ {@code level} の明かりを {@code (x, y, z)} から広げる（固くないマスだけを通る）。 */
	private static void spread(RoleGrid g, int[] light, int x, int y, int z, int level) {
		int i0 = index(g, x, y, z);
		if (light[i0] >= level) return;
		light[i0] = level;
		ArrayDeque<int[]> queue = new ArrayDeque<>();
		queue.add(new int[] {x, y, z});
		while (!queue.isEmpty()) {
			int[] c = queue.poll();
			int next = light[index(g, c[0], c[1], c[2])] - 1;
			if (next <= 0) continue;
			for (int[] s : STEPS) {
				int nx = c[0] + s[0], ny = c[1] + s[1], nz = c[2] + s[2];
				if (!g.inBounds(nx, ny, nz) || g.role(nx, ny, nz).solid()) continue;
				int i = index(g, nx, ny, nz);
				if (light[i] >= next) continue;
				light[i] = next;
				queue.add(new int[] {nx, ny, nz});
			}
		}
	}

	/** 役割の明るさ（光らなければ 0）。 */
	static int emission(Role r) {
		if (!(r instanceof BuildingRole b)) return 0;
		return switch (b) {
			case DECOR_LIGHT -> TORCH_LEVEL;
			case DECOR_LAMP, DECOR_LAMP_HANGING, DECOR_BEACON -> LAMP_LEVEL;
			default -> 0;
		};
	}

	static int index(RoleGrid g, int x, int y, int z) {
		return (x * g.height() + y) * g.depth() + z;
	}

	private static int[] pos(RoleGrid g, int i) {
		int z = i % g.depth(), rest = i / g.depth();
		return new int[] {rest / g.height(), rest % g.height(), z};
	}
}
