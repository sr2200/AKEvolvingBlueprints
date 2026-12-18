package com.akf.blueprints.core.fit;

import com.akf.blueprints.core.layout.Site;
import com.akf.blueprints.core.shared.gene.GeneSpec;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.gene.KindSpec;
import com.akf.blueprints.core.shared.grid.Rotation;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 取り込んだ建物から、測れる遺伝子を先に決める（design.md 2.29「測る」）。測りまちがいは、探す（{@link GeneSearch}）で直す。
 * 格子は空でないマスの箱にし、扉のある面を南（正面）に回してから測る（{@link #frontRotation}）。
 *
 * @param site  敷地（建物の箱 ＋ まわり 1マス。高さは 1段足す）
 * @param genes 測れた遺伝子（{@code width}・{@code depth}・{@code foundation}・{@code floors}・{@code floor_height}・{@code roof_shape}・
 *              {@code roof_pitch}・{@code door_pos}。小屋の読み方。測れなかった物は入れない）
 */
public record Measure(Site site, Map<String, Integer> genes) {
	/** 床の段とみなす、内側のマスのうち「全部」の割合。 */
	static final double FLOOR_SHARE = 0.6;

	public Measure {
		genes = Map.copyOf(genes);
	}

	/**
	 * 扉のある面を南にする回し方。扉が無ければ回さない。いちばん下の段の扉を使い、扉から4つの向きへまっすぐ見て、
	 * 壁（全部・窓・扉）にいちばん当たらない向きを外（正面）とする。並べば南・西・北・東の順に選ぶ。
	 */
	public static Rotation frontRotation(ShapeGrid grid) {
		ShapeGrid g = grid.trimmed();
		int side = -1, fewest = Integer.MAX_VALUE;
		for (int y = 0; y < g.height() && side < 0; y++) {
			for (int z = 0; z < g.depth(); z++) {
				for (int x = 0; x < g.width(); x++) {
					if (g.get(x, y, z) != ShapeClass.DOOR) continue;
					// 南・西・北・東
					int[][] steps = {{0, 1}, {-1, 0}, {0, -1}, {1, 0}};
					for (int s = 0; s < 4; s++) {
						int hits = 0;
						for (int cx = x + steps[s][0], cz = z + steps[s][1]; g.inBounds(cx, y, cz); cx += steps[s][0], cz += steps[s][1]) {
							ShapeClass c = g.get(cx, y, cz);
							if (c == ShapeClass.FULL || c == ShapeClass.WINDOW || c == ShapeClass.DOOR) hits++;
						}
						if (hits < fewest) {
							fewest = hits;
							side = s;
						}
					}
				}
			}
		}
		// 時計回りに回すと北→東→南→西。南にするには：南 0・西 3・北 2・東 1
		return switch (side) {
			case 1 -> Rotation.COUNTERCLOCKWISE_90;
			case 2 -> Rotation.CLOCKWISE_180;
			case 3 -> Rotation.CLOCKWISE_90;
			default -> Rotation.NONE;
		};
	}

	/** 扉があるか。 */
	public static boolean hasDoor(ShapeGrid grid) {
		return grid.count(ShapeClass.DOOR) > 0;
	}

	/** 測る。{@code grid} は扉のある面を南に回した格子（空でないマスの箱でなくてもよい）。 */
	public static Measure of(ShapeGrid grid) {
		ShapeGrid g = grid.trimmed();
		Map<String, Integer> genes = new LinkedHashMap<>();
		Site site = new Site(Math.max(1, g.width() + 2), Math.max(1, g.depth() + 2), Math.max(3, g.height() + 1));
		if (g.width() == 0) return new Measure(site, genes);

		// 壁の段：「全部」のマスがいちばん多い段。その段の「全部」のマスの箱を、壁の外の大きさにする
		int wallY = 0, most = -1;
		for (int y = 0; y < g.height(); y++) {
			int n = 0;
			for (int z = 0; z < g.depth(); z++) for (int x = 0; x < g.width(); x++) if (g.get(x, y, z) == ShapeClass.FULL) n++;
			if (n > most) {
				most = n;
				wallY = y;
			}
		}
		int[] box = layerBox(g, wallY, ShapeClass.FULL);
		if (box == null) return new Measure(site, genes);
		int width = box[2] - box[0] + 1, depth = box[3] - box[1] + 1;
		genes.put("width", width);
		genes.put("depth", depth);

		// 扉：いちばん下の扉の、下の段が床（土台はその段の数）
		int doorX = -1, doorY = -1;
		for (int y = 0; y < g.height() && doorY < 0; y++) {
			for (int z = g.depth() - 1; z >= 0 && doorY < 0; z--) {
				for (int x = 0; x < g.width(); x++) {
					if (g.get(x, y, z) == ShapeClass.DOOR) {
						doorX = x;
						doorY = y;
						break;
					}
				}
			}
		}
		int ground = doorY >= 1 ? doorY - 1 : 0;
		if (doorY >= 1) genes.put("foundation", ground);
		if (doorX >= 0 && width > 2) {
			double f = (doorX - box[0]) / (double) (width - 1);
			genes.put("door_pos", f < 0.4 ? 1 : f > 0.6 ? 2 : 0);
		}

		// 床：壁の箱の内側の「全部」が多い段。下の床から、4段以上あけて次の床（床の高さ 3 以上）
		List<Integer> floors = new ArrayList<>();
		for (int y = ground; y < g.height(); y++) {
			if (!floorLayer(g, y, box)) continue;
			// 2つ目からの床は、下に壁がある段だけ（屋根の上の平らな所を床と数えない）
			if (!floors.isEmpty() && !wallsBelow(g, y, box)) continue;
			if (floors.isEmpty() || y - floors.getLast() >= 4) floors.add(y);
		}
		int ceiling = floors.isEmpty() ? wallY : floors.getLast();
		if (floors.size() >= 2) {
			genes.put("floors", floors.size() - 1);
			genes.put("floor_height", mostCommonGap(floors) - 1);
		}

		// 屋根：天井より上の階段・ハーフの箱が、どの向きに狭くなるか
		roof(g, ceiling, genes);
		return new Measure(site, genes);
	}

	/** 測った遺伝子を {@code base} に重ねる。種類の持たない遺伝子は入れず、範囲に収める。{@code houseRoof} でなければ屋根の形を入れない。 */
	public Genome apply(KindSpec spec, Genome base, boolean houseRoof) {
		Genome out = base;
		for (Map.Entry<String, Integer> e : genes.entrySet()) {
			if (!houseRoof && e.getKey().equals("roof_shape")) continue;
			Optional<GeneSpec> g = spec.gene(e.getKey());
			if (g.isPresent()) out = out.with(e.getKey(), g.get().clamp(e.getValue()));
		}
		return out;
	}

	/** {@code y} の段で {@code c} のマスの箱 {@code {x0, z0, x1, z1}}。無ければ null。 */
	static int[] layerBox(ShapeGrid g, int y, ShapeClass c) {
		int x0 = Integer.MAX_VALUE, z0 = Integer.MAX_VALUE, x1 = -1, z1 = -1;
		for (int z = 0; z < g.depth(); z++) {
			for (int x = 0; x < g.width(); x++) {
				if (g.get(x, y, z) != c) continue;
				x0 = Math.min(x0, x);
				z0 = Math.min(z0, z);
				x1 = Math.max(x1, x);
				z1 = Math.max(z1, z);
			}
		}
		return x1 < 0 ? null : new int[] {x0, z0, x1, z1};
	}

	/** {@code y} の段で、階段かハーフのマスの箱。無ければ null。 */
	private static int[] roofBox(ShapeGrid g, int y) {
		int x0 = Integer.MAX_VALUE, z0 = Integer.MAX_VALUE, x1 = -1, z1 = -1;
		for (int z = 0; z < g.depth(); z++) {
			for (int x = 0; x < g.width(); x++) {
				ShapeClass c = g.get(x, y, z);
				if (c != ShapeClass.STAIR && c != ShapeClass.SLAB) continue;
				x0 = Math.min(x0, x);
				z0 = Math.min(z0, z);
				x1 = Math.max(x1, x);
				z1 = Math.max(z1, z);
			}
		}
		return x1 < 0 ? null : new int[] {x0, z0, x1, z1};
	}

	private static boolean floorLayer(ShapeGrid g, int y, int[] box) {
		int n = 0, full = 0;
		for (int z = box[1] + 1; z < box[3]; z++) {
			for (int x = box[0] + 1; x < box[2]; x++) {
				n++;
				if (g.get(x, y, z) == ShapeClass.FULL) full++;
			}
		}
		return n > 0 && full >= n * FLOOR_SHARE;
	}

	/** {@code y} の1つ下の段の、壁の箱のふちの 6割以上が壁（全部・窓・扉）か。 */
	private static boolean wallsBelow(ShapeGrid g, int y, int[] box) {
		int n = 0, wall = 0;
		for (int z = box[1]; z <= box[3]; z++) {
			for (int x = box[0]; x <= box[2]; x++) {
				if (x != box[0] && x != box[2] && z != box[1] && z != box[3]) continue;
				n++;
				ShapeClass c = g.get(x, y - 1, z);
				if (c == ShapeClass.FULL || c == ShapeClass.WINDOW || c == ShapeClass.DOOR) wall++;
			}
		}
		return n > 0 && wall >= n * FLOOR_SHARE;
	}

	private static int mostCommonGap(List<Integer> floors) {
		Map<Integer, Integer> counts = new LinkedHashMap<>();
		for (int i = 1; i < floors.size(); i++) counts.merge(floors.get(i) - floors.get(i - 1), 1, Integer::sum);
		int best = 4, n = 0;
		for (Map.Entry<Integer, Integer> e : counts.entrySet()) {
			if (e.getValue() > n) {
				n = e.getValue();
				best = e.getKey();
			}
		}
		return best;
	}

	/** 屋根の形（小屋の読み方：切妻 0・寄棟 1・片流れ 2・陸屋根 3）と傾き。 */
	private static void roof(ShapeGrid g, int ceiling, Map<String, Integer> genes) {
		List<int[]> boxes = new ArrayList<>();
		for (int y = ceiling; y < g.height(); y++) {
			int[] b = roofBox(g, y);
			if (b != null) boxes.add(b);
		}
		if (boxes.size() <= 1) {
			genes.put("roof_shape", 3);
			return;
		}
		int[] first = boxes.getFirst(), last = boxes.getLast();
		int west = last[0] - first[0], north = last[1] - first[1], east = first[2] - last[2], south = first[3] - last[3];
		boolean xs = west > 0 && east > 0, zs = north > 0 && south > 0;
		int shape;
		int run;
		if (xs && zs) {
			shape = 1;
			run = Math.max(Math.min(west, east), Math.min(north, south));
		} else if (xs || zs) {
			shape = 0;
			run = xs ? Math.min(west, east) : Math.min(north, south);
		} else if (west + east + north + south > 0) {
			shape = 2;
			run = Math.max(Math.max(west, east), Math.max(north, south));
		} else {
			genes.put("roof_shape", 3);
			return;
		}
		genes.put("roof_shape", shape);
		int rise = boxes.size() - 1;
		// 傾き：0 は 1マスで2段、1 以上は その数のマスで1段
		genes.put("roof_pitch", rise > run * 1.5 ? 0 : Math.max(1, Math.round(run / (float) Math.max(1, rise))));
	}
}
