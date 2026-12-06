package com.akf.blueprints.core.layout;

import com.akf.blueprints.core.shared.gene.GeneSpec;
import com.akf.blueprints.core.shared.grid.Dir;
import com.akf.blueprints.core.shared.grid.Pos;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import java.util.ArrayList;
import java.util.List;

/**
 * 段階11 で足した種類（design.md 2.16）が使い回す所：平面の形・材料の遺伝子・出発点。
 * 組み立ては、敷地と同じ大きさの格子に、正面を南（z の大きい方）にして直接置く。
 */
final class SmallKit {
	private SmallKit() {
	}

	/** 材料の遺伝子（範囲は材料の組で決まる。仮に 0〜7）。 */
	static List<GeneSpec> materials(String... names) {
		List<GeneSpec> out = new ArrayList<>();
		for (String n : names) out.add(GeneSpec.of(n, MaterialGenes.GROUP, 0, 7, 0));
		return out;
	}

	@SafeVarargs
	static List<GeneSpec> concat(List<GeneSpec>... lists) {
		List<GeneSpec> out = new ArrayList<>();
		for (List<GeneSpec> l : lists) out.addAll(l);
		return out;
	}

	/**
	 * 平面の形の、角を落とす数（塔の平面と同じ作り）。
	 *
	 * @param shape 0 四角・1 角を落とした四角・2 八角
	 * @param g     一辺の長さ（5 より小さければ四角）
	 */
	static int cut(int shape, int g) {
		if (shape <= 0 || g < 5) return 0;
		return shape == 1 ? 1 : Math.max(1, g / 3);
	}

	/** 一辺 {@code g}・角を {@code c} 落とした平面の中か（i・j は平面の左上からの位置）。 */
	static boolean inside(int g, int c, int i, int j) {
		if (i < 0 || j < 0 || i >= g || j >= g) return false;
		return i + j >= c && (g - 1 - i) + j >= c && i + (g - 1 - j) >= c && (g - 1 - i) + (g - 1 - j) >= c;
	}

	/** 平面のふち（中で、横の4つのどれかが外）。 */
	static boolean edge(int g, int c, int i, int j) {
		if (!inside(g, c, i, j)) return false;
		for (Dir d : Dir.values()) if (!inside(g, c, i + d.dx(), j + d.dz())) return true;
		return false;
	}

	/** 平面の角（柱を立てる所）。角を落とした時は、落とした所の両はし。 */
	static List<int[]> vertices(int g, int c) {
		List<int[]> out = new ArrayList<>();
		int[][] all = c == 0
				? new int[][] {{0, 0}, {g - 1, 0}, {0, g - 1}, {g - 1, g - 1}}
				: new int[][] {{c, 0}, {g - 1 - c, 0}, {0, c}, {g - 1, c}, {0, g - 1 - c}, {g - 1, g - 1 - c}, {c, g - 1}, {g - 1 - c, g - 1}};
		for (int[] v : all) {
			boolean dup = false;
			for (int[] o : out) dup |= o[0] == v[0] && o[1] == v[1];
			if (!dup) out.add(v);
		}
		return out;
	}

	/** 部屋の無い種類の出発点：正面のふちの真ん中の、地面の1つ上（design.md 2.16）。 */
	static Pos frontStart(Site site) {
		return new Pos(site.width() / 2, Math.min(1, site.height() - 1), site.depth() - 1);
	}

	/** 箱の中のマスを {@code role} にする（格子の外は何もしない）。 */
	static void fill(RoleGrid g, int x0, int y0, int z0, int x1, int y1, int z1, BuildingRole role) {
		for (int x = x0; x <= x1; x++) for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) if (g.inBounds(x, y, z)) g.set(x, y, z, role);
	}

	/**
	 * 水盤（井戸・噴水。design.md 2.16）：地面の段（y＝0）に底、ふちに縁（y＝1〜{@code rim}）、中に水（y＝1）、水の上は空気。
	 * いちばん上の縁を {@code rimTop} にする（null なら壁のまま）。
	 */
	static void basin(RoleGrid g, int x0, int z0, int s, int c, int rim, BuildingRole rimTop) {
		for (int i = 0; i < s; i++) {
			for (int j = 0; j < s; j++) {
				if (!inside(s, c, i, j)) continue;
				int x = x0 + i, z = z0 + j;
				g.set(x, 0, z, BuildingRole.FOUNDATION);
				boolean e = edge(s, c, i, j);
				for (int y = 1; y <= rim; y++) {
					BuildingRole r = e ? (y == rim && rimTop != null ? rimTop : BuildingRole.WALL) : y == 1 ? BuildingRole.WATER : BuildingRole.AIR;
					g.set(x, y, z, r);
				}
			}
		}
	}

	/** 平面のまわり1マス（{@code box} の中で、平面の外のマス）を {@code role} にする（段 y）。 */
	static void ring(RoleGrid g, int x0, int z0, int s, int c, int y, BuildingRole role) {
		for (int i = -1; i <= s; i++) {
			for (int j = -1; j <= s; j++) {
				if (inside(s, c, i, j)) continue;
				boolean near = false;
				for (int di = -1; di <= 1; di++) for (int dj = -1; dj <= 1; dj++) near |= inside(s, c, i + di, j + dj);
				if (near && g.inBounds(x0 + i, y, z0 + j)) g.set(x0 + i, y, z0 + j, role);
			}
		}
	}

	/** 屋根の形がその傾きを使うか（ゆるくすれば低くなるか）。 */
	static boolean usesPitch(RoofShape s) {
		return s != RoofShape.FLAT && s != RoofShape.DOME && s != RoofShape.ONION;
	}
}
