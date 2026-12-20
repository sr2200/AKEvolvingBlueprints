package com.akf.blueprints.core.village;

import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.grid.Dir;
import com.akf.blueprints.core.shared.grid.Pos;
import com.akf.blueprints.core.shared.grid.Rotation;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 村づくりの並べ方（R122、design.md 2.34）：遊ぶ人が引いた道に沿って、遺伝子のとおりに建物の区画を並べる。
 * 線ごとに、片側ずつ、はしから順に置いていき、道・ほかの区画と重なる所は1マスずつずらす。正面は道の方を向く。
 */
public final class VillagePlanner {
	/** 街灯の間（遺伝子 {@code lamps} が 1・2）。 */
	static final int[] LAMP_GAP = {0, 10, 6};

	private VillagePlanner() {
	}

	/**
	 * 1つの区画。大きさは回した後。{@code anchorX}・{@code anchorZ} は建物の正面のふちの真ん中（設計図を地面に使う時の基準の点と同じ）。
	 *
	 * @param slot 設計図の枠
	 * @param y    地面の高さ（道の真ん中の線の高さ）
	 */
	public record Plot(int slot, Dir front, int x0, int z0, int width, int depth, int anchorX, int anchorZ, int y) {
		public boolean contains(int x, int z) {
			return x >= x0 && z >= z0 && x < x0 + width && z < z0 + depth;
		}
	}

	/** 並べた結果：区画・街灯の場所（地面の1つ上）・道のマス（x・z → 地面の y）。 */
	public record Arrangement(List<Plot> plots, List<RoadNetwork.Point> lamps, Map<Long, Integer> road) {
	}

	/** 正面の向き → 回し方（組み立ては正面が南）。 */
	public static Rotation rotationFor(Dir front) {
		return switch (front) {
			case WEST -> Rotation.CLOCKWISE_90;
			case NORTH -> Rotation.CLOCKWISE_180;
			case EAST -> Rotation.COUNTERCLOCKWISE_90;
			default -> Rotation.NONE;
		};
	}

	/**
	 * 並べる。
	 *
	 * @param footprints 枠ごとの設計図の大きさ（回す前の幅・奥行き。空の枠は null）
	 */
	public static Arrangement arrange(RoadNetwork net, int roadWidth, Genome g, List<int[]> footprints) {
		Map<Long, Integer> road = net.cells(roadWidth);
		Set<Long> used = new HashSet<>(road.keySet());
		List<Plot> plots = new ArrayList<>();
		int count = clamp(g.get("house_count", 4), 1, VillageGenes.MAX_HOUSES);
		int spacing = clamp(g.get("spacing", 2), 1, 5), setback = clamp(g.get("setback", 1), 1, 4), start = clamp(g.get("start", 1), 0, 8);
		int sides = Math.floorMod(g.get("sides", 0), 3);
		boolean any = footprints.stream().anyMatch(f -> f != null);
		for (RoadNetwork.Edge e : net.edges()) {
			if (!any || plots.size() >= count) break;
			RoadNetwork.Node a = net.nodes().get(e.a()), b = net.nodes().get(e.b());
			boolean ax = RoadNetwork.alongX(a, b);
			List<RoadNetwork.Point> line = RoadNetwork.line(a, b);
			// 線の向きを、x（z）の増える向きにそろえる（区画の左のはしを線のマスに合わせるため）
			if (ax ? b.x() < a.x() : b.z() < a.z()) line = line.reversed();
			// 斜めに足したマスを除いた、1つの軸に1マスずつの線
			List<RoadNetwork.Point> axis = new ArrayList<>();
			for (RoadNetwork.Point p : line) {
				if (!axis.isEmpty() && (ax ? axis.getLast().x() == p.x() : axis.getLast().z() == p.z())) continue;
				axis.add(p);
			}
			Dir[] fronts = ax ? new Dir[] {Dir.SOUTH, Dir.NORTH} : new Dir[] {Dir.EAST, Dir.WEST};
			for (int s = 0; s < 2; s++) {
				if (sides == 1 && s == 1 || sides == 2 && s == 0) continue;
				Dir front = fronts[s];
				int t = start;
				while (t < axis.size() && plots.size() < count) {
					int slot = slot(g, plots.size() + 1, footprints);
					int[] f = footprints.get(slot);
					Rotation rot = rotationFor(front);
					int along = ax ? rot.width(f[0], f[1]) : rot.depth(f[0], f[1]);
					if (t + along > axis.size()) break;
					// 道からの距離は、区画の真ん中の所の線で決める（斜めの道でも正面が道に向くように）
					Plot plot = plot(axis.get(t), axis.get(Math.min(t + along / 2, axis.size() - 1)), front, slot, f, roadWidth, setback);
					if (!free(plot, used)) {
						t++;
						continue;
					}
					plots.add(plot);
					occupy(plot, used);
					t += along + spacing;
				}
			}
		}
		List<RoadNetwork.Point> lamps = lamps(net, roadWidth, Math.floorMod(g.get("lamps", 0), 3), used);
		return new Arrangement(plots, lamps, road);
	}

	/** 建物 {@code i} の枠（空の枠なら、次の空でない枠）。 */
	static int slot(Genome g, int i, List<int[]> footprints) {
		int want = Math.floorMod(g.get(VillageGenes.plot(i), (i - 1) % VillageGenes.SLOTS), VillageGenes.SLOTS);
		for (int k = 0; k < VillageGenes.SLOTS; k++) {
			int s = (want + k) % VillageGenes.SLOTS;
			if (s < footprints.size() && footprints.get(s) != null) return s;
		}
		return want;
	}

	/** 道の真ん中の線のマス {@code p} から始まる区画。道からの距離は、区画の真ん中の所の線のマス {@code c} から測る。 */
	static Plot plot(RoadNetwork.Point p, RoadNetwork.Point c, Dir front, int slot, int[] f, int roadWidth, int setback) {
		int fw = f[0], fd = f[1];
		Rotation rot = rotationFor(front);
		int w = rot.width(fw, fd), d = rot.depth(fw, fd);
		// 道の側から数えて、道でない最初のマスまでの差（負の側と正の側で違う）
		boolean negative = front == Dir.SOUTH || front == Dir.EAST;
		int firstFree = negative ? -RoadNetwork.low(roadWidth) + 1 : RoadNetwork.high(roadWidth) + 1;
		int dist = firstFree + setback;
		int x0, z0;
		switch (front) {
			case SOUTH -> {
				x0 = p.x();
				z0 = c.z() - dist - d + 1;
			}
			case NORTH -> {
				x0 = p.x();
				z0 = c.z() + dist;
			}
			case EAST -> {
				x0 = c.x() - dist - w + 1;
				z0 = p.z();
			}
			default -> {
				x0 = c.x() + dist;
				z0 = p.z();
			}
		}
		Pos a = rot.apply(new Pos(fw / 2, 0, fd - 1), fw, fd);
		return new Plot(slot, front, x0, z0, w, d, x0 + a.x(), z0 + a.z(), c.y());
	}

	/** 建築の印の場所（基準の点の1つ前）。 */
	public static int[] markerXZ(Plot p) {
		return new int[] {p.anchorX() + p.front().dx(), p.anchorZ() + p.front().dz()};
	}

	private static boolean free(Plot p, Set<Long> used) {
		for (int x = p.x0(); x < p.x0() + p.width(); x++) {
			for (int z = p.z0(); z < p.z0() + p.depth(); z++) if (used.contains(RoadNetwork.key(x, z))) return false;
		}
		int[] m = markerXZ(p);
		return !used.contains(RoadNetwork.key(m[0], m[1]));
	}

	private static void occupy(Plot p, Set<Long> used) {
		for (int x = p.x0(); x < p.x0() + p.width(); x++) {
			for (int z = p.z0(); z < p.z0() + p.depth(); z++) used.add(RoadNetwork.key(x, z));
		}
		int[] m = markerXZ(p);
		used.add(RoadNetwork.key(m[0], m[1]));
	}

	/** 街灯：線ごとに決まった間で、道のすぐ横（左右かわりばんこ）。 */
	static List<RoadNetwork.Point> lamps(RoadNetwork net, int roadWidth, int level, Set<Long> used) {
		List<RoadNetwork.Point> out = new ArrayList<>();
		int gap = LAMP_GAP[level];
		if (gap == 0) return out;
		for (RoadNetwork.Edge e : net.edges()) {
			RoadNetwork.Node a = net.nodes().get(e.a()), b = net.nodes().get(e.b());
			boolean ax = RoadNetwork.alongX(a, b);
			List<RoadNetwork.Point> line = RoadNetwork.line(a, b);
			int k = 0;
			for (int i = gap / 2; i < line.size(); i += gap, k++) {
				RoadNetwork.Point p = line.get(i);
				int o = k % 2 == 0 ? RoadNetwork.low(roadWidth) - 1 : RoadNetwork.high(roadWidth) + 1;
				int x = ax ? p.x() : p.x() + o, z = ax ? p.z() + o : p.z();
				long key = RoadNetwork.key(x, z);
				if (used.contains(key)) continue;
				used.add(key);
				out.add(new RoadNetwork.Point(x, p.y() + 1, z));
			}
		}
		return out;
	}

	private static int clamp(int v, int lo, int hi) {
		return Math.max(lo, Math.min(hi, v));
	}
}
