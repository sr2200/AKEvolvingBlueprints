package com.akf.blueprints.core.layout;

import com.akf.blueprints.core.shared.grid.Cell;
import com.akf.blueprints.core.shared.grid.Role;
import com.akf.blueprints.core.shared.grid.RoleGrid;

/**
 * 斜面に合わせる（R118、design.md 2.32）：敷地の下が低い所（坂・崖・水の上）へ、土台を地面まで伸ばす。
 * 建築の印を置く時に、その場の地形で1回だけ深さを決め（{@link #depths}）、格子を下へ広げる（{@link #extend}）。
 */
public final class GroundFill {
	private GroundFill() {
	}

	/** 世界のマスが空いているか（空気・水・草など、置きかえられる物）。{@code depth} は地面の段から下へ 1, 2, …。 */
	@FunctionalInterface
	public interface Open {
		boolean open(int x, int depth, int z);
	}

	/**
	 * 列ごとの伸ばす深さ（添え字は {@code z * width + x}）。地面の段（いちばん下）にブロックのある列の下が空いている間、{@code maxDepth} まで。
	 * {@code stilts} なら、外まわりの角と3マスおきの列だけ（高床の柱）。
	 */
	public static int[] depths(RoleGrid g, Open open, int maxDepth, boolean stilts) {
		int w = g.width(), d = g.depth();
		int[] out = new int[w * d];
		if (maxDepth <= 0) return out;
		for (int x = 0; x < w; x++) {
			for (int z = 0; z < d; z++) {
				if (!solid(g, x, z)) continue;
				if (stilts && !post(g, x, z)) continue;
				int n = 0;
				while (n < maxDepth && open.open(x, n + 1, z)) n++;
				out[z * w + x] = n;
			}
		}
		return out;
	}

	/** いちばん深い所。 */
	public static int max(int[] depths) {
		int m = 0;
		for (int v : depths) m = Math.max(m, v);
		return m;
	}

	/** 地面の段にブロックがあるか。 */
	static boolean solid(RoleGrid g, int x, int z) {
		Role r = g.role(x, 0, z);
		return r != null && r.solid() && !(r instanceof BuildingRole b && b.open());
	}

	/** 高床の柱の列：外まわり（横に地面の段のブロックが無い所）の角と、(x＋z) が 3 で割り切れる所。 */
	static boolean post(RoleGrid g, int x, int z) {
		boolean w = !solid(g, x - 1, z), e = !solid(g, x + 1, z), n = !solid(g, x, z - 1), s = !solid(g, x, z + 1);
		if (!(w || e || n || s)) return false;
		return (w || e) && (n || s) || (x + z) % 3 == 0;
	}

	/**
	 * 格子を下へ {@link #max} 段広げる（上の段は元のまま）。伸ばす所は、地面の段が柱・幹・フェンスならその役割、ほかは
	 * {@code stilts} なら柱（{@link BuildingRole#FRAME}）、そうでなければ土台。ほかは触らない（{@link BuildingRole#KEEP}）。
	 */
	public static RoleGrid extend(RoleGrid g, int[] depths, boolean stilts) {
		int extra = max(depths);
		if (extra == 0) return g;
		int w = g.width(), d = g.depth();
		RoleGrid out = new RoleGrid(w, g.height() + extra, d, BuildingRole.KEEP);
		g.forEach((x, y, z, c) -> out.set(x, y + extra, z, c));
		for (int x = 0; x < w; x++) {
			for (int z = 0; z < d; z++) {
				int n = depths[z * w + x];
				if (n == 0) continue;
				Role bottom = g.role(x, 0, z);
				BuildingRole role = bottom == BuildingRole.FRAME || bottom == BuildingRole.TRUNK || bottom == BuildingRole.FENCE ? (BuildingRole) bottom
						: stilts ? BuildingRole.FRAME : BuildingRole.FOUNDATION;
				for (int k = 1; k <= n; k++) out.set(x, extra - k, z, Cell.of(role));
			}
		}
		return out;
	}
}
