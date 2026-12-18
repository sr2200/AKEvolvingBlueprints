package com.akf.blueprints.core.layout;

import com.akf.blueprints.core.shared.grid.Cell;
import com.akf.blueprints.core.shared.grid.Corner;
import com.akf.blueprints.core.shared.grid.Dir;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import java.util.ArrayList;
import java.util.List;

/**
 * 屋根を作る。屋根の広さ（長方形）のマスごとに「何段目か」を決め（高さの表）、それを階段・ハーフブロック・全部のブロックにする。
 * 長方形の添え字は {@code [i][j]}（i が x、j が z）。段が {@link #NONE} のマスは屋根が無い（いくつかの屋根を重ねた表。R53）。
 */
public final class Roof {
	private Roof() {
	}

	/** 高さの表の、屋根の無いマス（いくつかの屋根を重ねた表の外。R53）。棟をずらした屋根（R96）は負の段を使うので、-1 ではなくこの値。 */
	public static final int NONE = -1000;

	/** 棟をずらした屋根（R96）の、長い側の軒の段の下（壁の上より 2段まで下りる）。 */
	public static final int MIN_SHIFTED = -2;

	/**
	 * 屋根の形の高さの表。
	 *
	 * @param pitch       傾き（1段上がるのに何マス進むか。0 は急：1マスで2段。R93。とんがりと腰折れの下は、もっと急）
	 * @param ridgeAlongX 棟が x の向き（切妻・腰折れ・片流れ）。片流れは false なら西が高い、true なら北が高い
	 */
	public static int[][] levels(RoofShape shape, int rw, int rd, int pitch, boolean ridgeAlongX) {
		return levels(shape, rw, rd, pitch, ridgeAlongX, 0, false);
	}

	/**
	 * {@link #levels(RoofShape, int, int, int, boolean)} に、棟をずらす量と、ドームの高さを傾きで変えるかを足したもの。
	 *
	 * @param shift   棟を、棟と直角の向きの添え字の大きい方へずらすマスの数（負なら小さい方へ。R96）。切妻・段の破風・反り屋根だけ。
	 *                短い側は今の傾きのまま、長い側も同じ傾きで下ろし、{@link #MIN_SHIFTED} より下は止める
	 * @param arcDome ドームの高さを傾きで変える（R105。小屋の作りの建物）。塔などは false（今のまま）
	 */
	public static int[][] levels(RoofShape shape, int rw, int rd, int pitch, boolean ridgeAlongX, int shift, boolean arcDome) {
		int p = Math.max(0, pitch);
		int alongLen = ridgeAlongX ? rw : rd, acrossLen = ridgeAlongX ? rd : rw;
		// のこぎり屋根は、棟の向きが短ければ片流れ
		if (shape == RoofShape.SAWTOOTH && alongLen < 2 * SAW_TOOTH) shape = RoofShape.SHED;
		// 入母屋：棟のはしから k マス入った所で切妻になる
		int k = Math.max(1, ((acrossLen + 1) / 2 + 1) / 2);
		int r = Math.min(rw, rd) / 2;
		int arc = arcDivisor(pitch);
		int[][] lv = new int[rw][rd];
		for (int i = 0; i < rw; i++) {
			for (int j = 0; j < rd; j++) {
				int dx = Math.min(i, rw - 1 - i), dz = Math.min(j, rd - 1 - j);
				int across = ridgeAlongX ? dz : dx, along = ridgeAlongX ? dx : dz;
				int shifted = shifted(ridgeAlongX ? j : i, acrossLen, shift);
				lv[i][j] = switch (shape) {
					case GABLE, STEP_GABLE -> shift == 0 ? steps(across, p) : Math.max(MIN_SHIFTED, steps(shifted, p));
					case HIP -> steps(Math.min(dx, dz), p);
					case SHED -> steps(ridgeAlongX ? rd - 1 - j : rw - 1 - i, p);
					case FLAT, FALSE_FRONT -> 0;
					case GAMBREL -> gambrel(across, (acrossLen + 1) / 2, Math.max(1, p));
					case SPIRE -> p == 0 ? 3 * Math.min(dx, dz) : 2 * Math.min(dx, dz) / p;
					case HIP_GABLE -> steps(along >= k ? across : Math.min(across, along), p);
					case MANSARD -> gambrel(Math.min(dx, dz), (Math.min(rw, rd) + 1) / 2, Math.max(1, p));
					case SAWTOOTH -> steps((ridgeAlongX ? i : j) % SAW_TOOTH, p);
					case CURVED -> shift == 0 ? steps(Math.max(0, across - 1), p)
							: Math.max(MIN_SHIFTED, steps(shifted >= 1 ? shifted - 1 : shifted, p));
					case DOME -> arcDome ? ellipse(rw, rd, i, j, arc) : ellipse(rw, rd, i, j, 1);
					case VAULT -> vault(acrossLen, across, arc);
					case ONION -> {
						// ドームのてっぺんの近くを、とがらせて高くする
						int m = Math.min(dx, dz), d = dome(r, m);
						yield m >= r - 1 ? d + 2 * (m - (r - 2)) : d;
					}
				};
			}
		}
		return lv;
	}

	/**
	 * ふちからの距離 {@code d} のマスの段（R93）：傾き 0 は 1マスで2段（急）、1 以上は {@code pitch} マスで1段。
	 * 距離が負（棟をずらした屋根の長い側。R96）なら、負の段（切り捨て）。
	 */
	public static int steps(int d, int pitch) {
		return pitch <= 0 ? 2 * d : Math.floorDiv(d, pitch);
	}

	/** 丸い屋根（かまぼこ屋根・建物のドーム。R104・R105）の高さを割る数：傾き 0・1 は 1（半円）、2 は 2（半分の高さ）、3 は 3。 */
	static int arcDivisor(int pitch) {
		return Math.max(1, pitch);
	}

	/**
	 * 棟をずらした屋根の、ふちからの距離（R96）。{@code a} は棟と直角の向きの添え字。ずらした先の側は今の距離、反対の側は 2 × ずらす量だけ短くする
	 * （反対の側は同じ傾きのまま長くなり、軒が下りる）。
	 */
	private static int shifted(int a, int len, int shift) {
		if (shift > 0) return Math.min(len - 1 - a, a - 2 * shift);
		return Math.min(a, len - 1 - a + 2 * shift);
	}

	/** ドームの段：ふちから {@code m} マス入ったマス（半径 {@code r}）。 */
	private static int dome(int r, int m) {
		int c = Math.max(0, r - m);
		return (int) Math.sqrt((double) (r * r - c * c)); // 整数の平方根（r は小さいので double で足りる）
	}

	/**
	 * 楕円のドーム（R105）：x と z を別々の半径（幅 ÷ 2・奥行き ÷ 2）で割り、大きい方を楕円の距離にする。高さは小さい辺 ÷ 2 を {@code div} で割ったもの。
	 * 正方形なら {@link #dome(int, int)}（四角のふちからの距離）と同じ段になる（塔などの見た目は変わらない）。
	 */
	private static int ellipse(int rw, int rd, int i, int j, int div) {
		int rx = rw / 2, rz = rd / 2, h = Math.min(rx, rz);
		if (h <= 0) return 0;
		int cx = Math.max(0, rx - Math.min(i, rw - 1 - i)), cz = Math.max(0, rz - Math.min(j, rd - 1 - j));
		double t = Math.max(h * cx / (double) rx, h * cz / (double) rz);
		return (int) (Math.sqrt(Math.max(0, h * h - t * t)) / div);
	}

	/** かまぼこ屋根の段（R104）：切り口を円に。棟と直角の辺 {@code len}、ふちからの距離 {@code across}。高さは半径を {@code div} で割ったもの。 */
	private static int vault(int len, int across, int div) {
		int r = len / 2, c = Math.max(0, r - across);
		return (int) (Math.sqrt((double) (r * r - c * c)) / div);
	}

	/** のこぎり屋根の1つの歯の長さ。 */
	public static final int SAW_TOOTH = 4;

	/**
	 * 隣より2段以上高いマスの下を埋めるマス。{@code lower} は、いちばん低い隣の向き。
	 * 入母屋の切妻の三角は壁、のこぎり屋根の落ちる面は窓、ほかは全部のブロック（{@link BuildingRole#ROOF_TOP}）。
	 */
	public static Cell fill(RoofShape shape, Dir lower) {
		return switch (shape) {
			case HIP_GABLE -> Cell.of(BuildingRole.WALL);
			case SAWTOOTH -> Cell.of(BuildingRole.WINDOW, lower);
			default -> Cell.of(BuildingRole.ROOF_TOP);
		};
	}

	private static int gambrel(int d, int half, int p) {
		int m = (half + 1) / 2;
		return d < m ? 2 * d : 2 * m - 1 + (d - m) / p;
	}

	/** 片側だけ高い屋根（張り出しの屋根）。{@code high} の側が高い。段は {@code cap} まで。 */
	public static int[][] leanTo(int rw, int rd, Dir high, int pitch, int cap) {
		int[][] lv = new int[rw][rd];
		for (int i = 0; i < rw; i++) {
			for (int j = 0; j < rd; j++) {
				int d = switch (high) {
					case EAST -> i;
					case WEST -> rw - 1 - i;
					case SOUTH -> j;
					case NORTH -> rd - 1 - j;
				};
				lv[i][j] = Math.max(0, Math.min(steps(d, pitch), cap));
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
		place(g, rx0, rz0, lv, baseY, RoofShape.GABLE);
	}

	/** {@link #place} と同じ。段の差を埋めるマスを、屋根の形で変える（{@link #fill}）。 */
	public static void place(RoleGrid g, int rx0, int rz0, int[][] lv, int baseY, RoofShape shape) {
		int rw = lv.length, rd = lv[0].length, max = max(lv);
		for (int i = 0; i < rw; i++) {
			for (int j = 0; j < rd; j++) {
				int level = lv[i][j];
				if (level == NONE) continue; // 屋根の無いマス（重ねた屋根の外。R53）
				int x = rx0 + i, z = rz0 + j;
				g.set(x, baseY + level, z, cell(lv, i, j, max));
				int low = level;
				Dir lower = Dir.NORTH;
				for (Dir d : Dir.values()) {
					int ni = i + d.dx(), nj = j + d.dz();
					if (ni >= 0 && nj >= 0 && ni < rw && nj < rd && lv[ni][nj] != NONE && lv[ni][nj] < low) {
						low = lv[ni][nj];
						lower = d;
					}
				}
				Cell filler = fill(shape, lower);
				for (int y = baseY + low + 1; y < baseY + level; y++) {
					if (open(g, x, y, z)) g.set(x, y, z, filler);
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
				if (lv[i][j] == NONE || !rim(lv, i, j)) continue;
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

	/**
	 * 屋根の階段（{@link BuildingRole#ROOF}・{@link BuildingRole#ROOF_TRIM}）の角の形を、バニラがまわりの階段から決める形にそろえる。
	 * いくつかの屋根を重ねた所（谷。R53）では、段の表から決めた形がバニラと違うことがあるため、置き終わった後に当てる（Q13）。
	 * 決め方はバニラの階段と同じ：向きの先の階段が直角なら外角、向きの反対の階段が直角なら内角。
	 */
	public static void matchVanilla(RoleGrid g) {
		List<int[]> pos = new ArrayList<>();
		List<Cell> cells = new ArrayList<>();
		g.forEach((x, y, z, cell) -> {
			if (cell.role() != BuildingRole.ROOF && cell.role() != BuildingRole.ROOF_TRIM) return;
			Dir dir = cell.facing();
			if (dir == null) return;
			Corner shape = Corner.STRAIGHT;
			Cell front = stairAt(g, x + dir.dx(), y, z + dir.dz());
			if (front != null && axis(front.facing()) != axis(dir) && canTake(g, x, y, z, dir, front.facing().opposite())) {
				shape = front.facing() == dir.counterClockwise() ? Corner.OUTER_LEFT : Corner.OUTER_RIGHT;
			} else {
				Cell back = stairAt(g, x - dir.dx(), y, z - dir.dz());
				if (back != null && axis(back.facing()) != axis(dir) && canTake(g, x, y, z, dir, back.facing())) {
					shape = back.facing() == dir.counterClockwise() ? Corner.INNER_LEFT : Corner.INNER_RIGHT;
				}
			}
			if (shape != cell.corner()) {
				pos.add(new int[] {x, y, z});
				cells.add(new Cell(cell.role(), dir, shape));
			}
		});
		for (int i = 0; i < pos.size(); i++) g.set(pos.get(i)[0], pos.get(i)[1], pos.get(i)[2], cells.get(i));
	}

	/** 下の半分の階段のマス（屋根・縁取り・中の階段・柱の根元）。無ければ null。 */
	private static Cell stairAt(RoleGrid g, int x, int y, int z) {
		if (!g.inBounds(x, y, z)) return null;
		Cell c = g.get(x, y, z);
		if (c == null || c.facing() == null) return null;
		var r = c.role();
		return r == BuildingRole.ROOF || r == BuildingRole.ROOF_TRIM || r == BuildingRole.STAIR || r == BuildingRole.DECOR_POST_BASE ? c : null;
	}

	private static boolean canTake(RoleGrid g, int x, int y, int z, Dir facing, Dir side) {
		Cell n = stairAt(g, x + side.dx(), y, z + side.dz());
		return n == null || n.facing() != facing;
	}

	private static boolean axis(Dir d) {
		return d.dx() != 0;
	}

	/** 屋根のふちのマスか（表のいちばん外か、横の隣に屋根の無いマス（{@link #NONE}）がある）。 */
	private static boolean rim(int[][] lv, int i, int j) {
		int rw = lv.length, rd = lv[0].length;
		if (i == 0 || j == 0 || i == rw - 1 || j == rd - 1) return true;
		return lv[i - 1][j] == NONE || lv[i + 1][j] == NONE || lv[i][j - 1] == NONE || lv[i][j + 1] == NONE;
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
