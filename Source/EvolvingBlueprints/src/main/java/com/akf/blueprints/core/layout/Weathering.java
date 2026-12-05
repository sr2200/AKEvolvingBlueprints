package com.akf.blueprints.core.layout;

import com.akf.blueprints.core.shared.grid.Cell;
import com.akf.blueprints.core.shared.grid.Corner;
import com.akf.blueprints.core.shared.grid.Dir;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import java.util.Map;

/**
 * 古び具合（R37、design.md 2.13）。組み立ての最後（壁に混ぜた後）に、壁・壁に混ぜた材料・土台・差し色の一部を古びた役割
 * （{@link BuildingRole#aged()}）にする。乱数は使わない：マスの位置と材料の遺伝子から作った数で決める（同じ遺伝子なら同じマス、R12）。
 * 下の段ほど多く（いちばん下は2倍、いちばん上は半分）、柱の隣も少し多くする。
 */
public final class Weathering {
	/** 遺伝子の名前（0 新しい・1 少し古い・2 古い）。 */
	public static final String GENE = "weathering";

	private Weathering() {
	}

	/** 古び具合の、全体のめやすの割合（百分率）。 */
	static int rate(int level) {
		return switch (level) {
			case 1 -> 15;
			case 2 -> 35;
			default -> level > 2 ? 35 : 0;
		};
	}

	public static void apply(RoleGrid g, int level, Map<String, Integer> materials) {
		if (rate(level) == 0) return;
		int seed = 0x5EED + materials.getOrDefault("wall", 0) * 31 + materials.getOrDefault("base_mat", 0) * 17 + materials.getOrDefault("accent", 0) * 7;
		for (int x = 0; x < g.width(); x++) {
			for (int y = 0; y < g.height(); y++) {
				for (int z = 0; z < g.depth(); z++) {
					if (!(g.role(x, y, z) instanceof BuildingRole r) || r.aged() == null) continue;
					int h = WallMix.hash(x, y, z, seed);
					if (!isAged(h, y, g.height(), level, nearFrame(g, x, y, z))) continue;
					g.set(x, y, z, new Cell(r.aged(), Dir.values()[(h >>> 4) & 3], Corner.STRAIGHT));
				}
			}
		}
	}

	/** そのマスが古びるか。{@code hash} はマスの位置から作った数。 */
	static boolean isAged(int hash, int y, int height, int level, boolean nearFrame) {
		int base = rate(level);
		if (base == 0) return false;
		int top = Math.max(1, height - 1);
		int pct = base * (4 * top - 3 * Math.min(y, top)) / (2 * top); // y = 0 で2倍、いちばん上で半分
		if (nearFrame) pct += base / 3;
		return WallMix.percent(hash) < pct;
	}

	private static boolean nearFrame(RoleGrid g, int x, int y, int z) {
		for (Dir d : Dir.values()) {
			int nx = x + d.dx(), nz = z + d.dz();
			if (g.inBounds(nx, y, nz) && g.role(nx, y, nz) == BuildingRole.FRAME) return true;
		}
		return false;
	}
}
