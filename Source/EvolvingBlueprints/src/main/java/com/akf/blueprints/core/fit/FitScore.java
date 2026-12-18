package com.akf.blueprints.core.fit;

/**
 * 取り込んだ建物と組み立てた建物の似ている度（design.md 2.29「比べ方」）。
 *
 * <p>数えるのは、外から見える面（外の空気に面した「空」でないマス）と、そのすぐ内側の1マスだけ（中の家具・部屋は見ない）。
 * そのうち、どちらかが「空」でないマスについて、両方とも「空」でなければ 1（外の形）、形の種類まで同じなら さらに 0.5 を足し、
 * 全部が合った時を 1 とする割合にする。どちらも「空でないマスの箱」の下の段をそろえ、横は角か真ん中でそろえる（{@link #score(Prepared, Prepared)}）。
 */
public final class FitScore {
	/** 外の形（空かどうか）の重み。 */
	public static final double OCCUPANCY = 1.0;
	/** 形の種類の重み。 */
	public static final double CLASS = 0.5;

	private FitScore() {
	}

	/**
	 * 比べる用意をした格子：空でないマスの箱だけにし、数えるマス（外から見える面とすぐ内側）に印を付けたもの。
	 *
	 * @param grid    空でないマスの箱だけにした格子
	 * @param counted 数えるマス（並びの番号は {@code grid} と同じ）
	 */
	public record Prepared(ShapeGrid grid, boolean[] counted) {
		boolean counts(int x, int y, int z) {
			return grid.inBounds(x, y, z) && counted[grid.index(x, y, z)];
		}
	}

	private static final int[][] SIDES = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};

	/** 比べる用意をする。 */
	public static Prepared prepare(ShapeGrid grid) {
		ShapeGrid g = grid.trimmed();
		int w = g.width(), h = g.height(), d = g.depth();
		boolean[] counted = new boolean[w * h * d];
		if (w == 0) return new Prepared(g, counted);
		// 外の空気：まわりに 1マス足した箱の角から、空のマスを伝って届く所
		int pw = w + 2, ph = h + 2, pd = d + 2;
		boolean[] outside = new boolean[pw * ph * pd];
		int[] queue = new int[pw * ph * pd];
		int head = 0, tail = 0;
		outside[0] = true;
		queue[tail++] = 0;
		while (head < tail) {
			int i = queue[head++];
			int x = i % pw, z = (i / pw) % pd, y = i / (pw * pd);
			for (int[] s : SIDES) {
				int nx = x + s[0], ny = y + s[1], nz = z + s[2];
				if (nx < 0 || ny < 0 || nz < 0 || nx >= pw || ny >= ph || nz >= pd) continue;
				int ni = (ny * pd + nz) * pw + nx;
				if (outside[ni]) continue;
				if (g.code(nx - 1, ny - 1, nz - 1) != 0) continue;
				outside[ni] = true;
				queue[tail++] = ni;
			}
		}
		// 外から見える面と、そのすぐ内側の1マス
		for (int y = 0; y < h; y++) {
			for (int z = 0; z < d; z++) {
				for (int x = 0; x < w; x++) {
					if (g.code(x, y, z) == 0) continue;
					boolean surface = false;
					for (int[] s : SIDES) {
						if (outside[((y + 1 + s[1]) * pd + (z + 1 + s[2])) * pw + (x + 1 + s[0])]) {
							surface = true;
							break;
						}
					}
					if (!surface) continue;
					counted[g.index(x, y, z)] = true;
					for (int[] s : SIDES) {
						int nx = x + s[0], ny = y + s[1], nz = z + s[2];
						if (!g.inBounds(nx, ny, nz) || outside[((ny + 1) * pd + (nz + 1)) * pw + (nx + 1)]) continue;
						counted[g.index(nx, ny, nz)] = true;
					}
				}
			}
		}
		return new Prepared(g, counted);
	}

	/**
	 * 似ている度（0〜1）。下の段はそろえ、横は {@code b} を北西・真ん中・南東の角にそろえた 9通りの重ね方のうち、いちばん高い物
	 * （張り出しや軒の分だけ箱がずれても、全体がずれて点が大きく下がらないように）。
	 */
	public static double score(Prepared a, Prepared b) {
		int[] o = bestOffset(a, b);
		return o[2] / (double) SCALE;
	}

	private static final int SCALE = 1_000_000;

	/**
	 * いちばん高い重ね方 {@code {ox, oz, 似ている度 × 1000000}}。{@code b} のマス {@code (x, y, z)} は {@code a} の {@code (x + ox, y, z + oz)}
	 * に重なる（どちらも空でないマスの箱の中の位置）。
	 */
	public static int[] bestOffset(Prepared a, Prepared b) {
		int dw = a.grid().width() - b.grid().width(), dd = a.grid().depth() - b.grid().depth();
		int[] xs = dw == 0 ? new int[] {0} : new int[] {0, dw / 2, dw};
		int[] zs = dd == 0 ? new int[] {0} : new int[] {0, dd / 2, dd};
		int[] best = {0, 0, -1};
		for (int ox : xs) {
			for (int oz : zs) {
				int v = (int) Math.round(score(a, b, ox, oz) * SCALE);
				if (v > best[2]) best = new int[] {ox, oz, v};
			}
		}
		return best;
	}

	/** {@code b} を {@code (ox, oz)} だけずらして重ねた時の似ている度。 */
	static double score(Prepared a, Prepared b, int ox, int oz) {
		ShapeGrid ga = a.grid(), gb = b.grid();
		int x0 = Math.min(0, ox), z0 = Math.min(0, oz);
		int x1 = Math.max(ga.width(), ox + gb.width()), z1 = Math.max(ga.depth(), oz + gb.depth());
		int h = Math.max(ga.height(), gb.height());
		double total = 0, got = 0;
		for (int y = 0; y < h; y++) {
			for (int z = z0; z < z1; z++) {
				for (int x = x0; x < x1; x++) {
					int bx = x - ox, bz = z - oz;
					if (!a.counts(x, y, z) && !b.counts(bx, y, bz)) continue;
					int ca = ga.code(x, y, z), cb = gb.code(bx, y, bz);
					if (ca == 0 && cb == 0) continue;
					total += OCCUPANCY + CLASS;
					if (ca != 0 && cb != 0) {
						got += OCCUPANCY;
						if (ca == cb) got += CLASS;
					}
				}
			}
		}
		return total == 0 ? 0 : got / total;
	}

	/** 似ている度（0〜1）。 */
	public static double score(ShapeGrid a, ShapeGrid b) {
		return score(prepare(a), prepare(b));
	}
}
