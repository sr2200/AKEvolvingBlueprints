package com.akf.blueprints.core.layout;

import com.akf.blueprints.core.shared.grid.Cell;
import com.akf.blueprints.core.shared.grid.Corner;
import com.akf.blueprints.core.shared.grid.Dir;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import java.util.ArrayList;
import java.util.List;

/**
 * 屋根を作る。屋根の広さ（長方形）のマスごとに「何段目か」を決め（高さの表）、それを階段・ハーフブロック・全部のブロックにする。
 * 長方形の添え字は {@code [i][j]}（i が x、j が z）。
 */
public final class Roof {
	private Roof() {
	}

	/**
	 * 屋根の形の高さの表。
	 *
	 * @param pitch       傾き（1段上がるのに何マス進むか。とんがりと腰折れの下は、もっと急）
	 * @param ridgeAlongX 棟が x の向き（切妻・腰折れ・片流れ）。片流れは false なら西が高い、true なら北が高い
	 */
	public static int[][] levels(RoofShape shape, int rw, int rd, int pitch, boolean ridgeAlongX) {
		int p = Math.max(1, pitch);
		int[][] lv = new int[rw][rd];
		for (int i = 0; i < rw; i++) {
			for (int j = 0; j < rd; j++) {
				int dx = Math.min(i, rw - 1 - i), dz = Math.min(j, rd - 1 - j);
				int across = ridgeAlongX ? dz : dx;
				lv[i][j] = switch (shape) {
					case GABLE -> across / p;
					case HIP -> Math.min(dx, dz) / p;
					case SHED -> (ridgeAlongX ? rd - 1 - j : rw - 1 - i) / p;
					case FLAT -> 0;
					case GAMBREL -> gambrel(across, ((ridgeAlongX ? rd : rw) + 1) / 2, p);
					case SPIRE -> 2 * Math.min(dx, dz) / p;
				};
			}
		}
		return lv;
	}

	private static int gambrel(int d, int half, int p) {
		int m = (half + 1) / 2;
		return d < m ? 2 * d : 2 * m - 1 + (d - m) / p;
	}

	/** 片側だけ高い屋根（張り出しの屋根）。{@code high} の側が高い。段は {@code cap} まで。 */
	public static int[][] leanTo(int rw, int rd, Dir high, int pitch, int cap) {
		int p = Math.max(1, pitch);
		int[][] lv = new int[rw][rd];
		for (int i = 0; i < rw; i++) {
			for (int j = 0; j < rd; j++) {
				int d = switch (high) {
					case EAST -> i;
					case WEST -> rw - 1 - i;
					case SOUTH -> j;
					case NORTH -> rd - 1 - j;
				};
				lv[i][j] = Math.max(0, Math.min(d / p, cap));
			}
		}
		return lv;
	}

	public static int max(int[][] lv) {
		int m = 0;
		for (int[] col : lv) for (int v : col) m = Math.max(m, v);
		return m;
	}

	/**
	 * 高さの表を格子に置く。マス (i, j) の屋根は (rx0 + i, baseY + 段, rz0 + j)。
	 * 隣より2段以上高いマスは、下の隙間を全部のブロックで埋める（空気・残す所だけ）。
	 */
	public static void place(RoleGrid g, int rx0, int rz0, int[][] lv, int baseY) {
		int rw = lv.length, rd = lv[0].length, max = max(lv);
		for (int i = 0; i < rw; i++) {
			for (int j = 0; j < rd; j++) {
				int level = lv[i][j];
				int x = rx0 + i, z = rz0 + j;
				g.set(x, baseY + level, z, cell(lv, i, j, max));
				int low = level;
				for (Dir d : Dir.values()) {
					int ni = i + d.dx(), nj = j + d.dz();
					if (ni >= 0 && nj >= 0 && ni < rw && nj < rd) low = Math.min(low, lv[ni][nj]);
				}
				for (int y = baseY + low + 1; y < baseY + level; y++) {
					if (open(g, x, y, z)) g.set(x, y, z, BuildingRole.ROOF_TOP);
				}
			}
		}
	}

	/**
	 * 屋根のふち（高さの表の長方形のいちばん外のマス）を縁取りにする。{@link #place} の後に呼ぶ。
	 * 屋根の役割のマスだけを、同じ形（向き・角）の縁取りの役割に変える。変えた数を返す。
	 */
	public static int trim(RoleGrid g, int rx0, int rz0, int[][] lv, int baseY) {
		int rw = lv.length, rd = lv[0].length, n = 0;
		for (int i = 0; i < rw; i++) {
			for (int j = 0; j < rd; j++) {
				if (i != 0 && j != 0 && i != rw - 1 && j != rd - 1) continue;
				int x = rx0 + i, y = baseY + lv[i][j], z = rz0 + j;
				if (!g.inBounds(x, y, z)) continue;
				Cell c = g.get(x, y, z);
				if (c == null || !(c.role() instanceof BuildingRole r)) continue;
				BuildingRole to = switch (r) {
					case ROOF -> BuildingRole.ROOF_TRIM;
					case ROOF_EDGE -> BuildingRole.ROOF_TRIM_EDGE;
					case ROOF_TOP -> BuildingRole.ROOF_TRIM_TOP;
					default -> null;
				};
				if (to == null) continue;
				g.set(x, y, z, new Cell(to, c.facing(), c.corner()));
				n++;
			}
		}
		return n;
	}

	static boolean open(RoleGrid g, int x, int y, int z) {
		var r = g.role(x, y, z);
		return r == BuildingRole.KEEP || r == BuildingRole.AIR;
	}

	/** マスの屋根の形：高い隣が1つなら階段、2つ（直角）なら内角、斜めだけ高いなら外角。 */
	static Cell cell(int[][] lv, int i, int j, int max) {
		int rw = lv.length, rd = lv[0].length, level = lv[i][j];
		List<Dir> higher = new ArrayList<>(4);
		for (Dir d : Dir.values()) {
			int ni = i + d.dx(), nj = j + d.dz();
			if (ni >= 0 && nj >= 0 && ni < rw && nj < rd && lv[ni][nj] > level) higher.add(d);
		}
		if (higher.size() == 1) return Cell.of(BuildingRole.ROOF, higher.getFirst());
		if (higher.size() == 2 && higher.get(0) != higher.get(1).opposite()) {
			Dir a = higher.get(0), b = higher.get(1);
			return new Cell(BuildingRole.ROOF, a, Corner.inner(a, b));
		}
		if (higher.size() >= 2) return Cell.of(BuildingRole.ROOF_TOP);
		int diagonals = 0, ddx = 0, ddz = 0;
		for (int sx = -1; sx <= 1; sx += 2) {
			for (int sz = -1; sz <= 1; sz += 2) {
				int ni = i + sx, nj = j + sz;
				if (ni >= 0 && nj >= 0 && ni < rw && nj < rd && lv[ni][nj] > level) {
					diagonals++;
					ddx = sx;
					ddz = sz;
				}
			}
		}
		if (diagonals == 1) {
			Dir facing = ddz < 0 ? Dir.NORTH : Dir.SOUTH;
			Dir side = ddx < 0 ? Dir.WEST : Dir.EAST;
			return new Cell(BuildingRole.ROOF, facing, Corner.outer(facing, side));
		}
		if (diagonals > 1) return Cell.of(BuildingRole.ROOF_TOP);
		return Cell.of(level == max && max > 0 ? BuildingRole.ROOF_TOP : BuildingRole.ROOF_EDGE);
	}
}
