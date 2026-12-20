package com.akf.blueprints.core.village;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 村づくりの道（R122、design.md 2.34）：道の印（点）と、それをつなぐ線。座標は世界のブロックの位置（{@code y} は印の下の地面）。
 *
 * @param nodes 道の印
 * @param edges つないだ2つの印（{@link #nodes} の番号）
 */
public record RoadNetwork(List<Node> nodes, List<Edge> edges) {
	/** 道の幅の上下。 */
	public static final int MIN_WIDTH = 1;
	public static final int MAX_WIDTH = 5;

	public record Node(int x, int y, int z) {
	}

	public record Edge(int a, int b) {
	}

	public RoadNetwork {
		nodes = List.copyOf(nodes);
		edges = List.copyOf(edges);
	}

	/** 道の上の1マス（{@code y} は地面）。 */
	public record Point(int x, int y, int z) {
	}

	/** 2つの印の間の、道の真ん中の線のマス（はしを含む）。斜めの所は、角だけで触れないように1マス足す。高さは2つの印の間をならす。 */
	public static List<Point> line(Node a, Node b) {
		List<Point> out = new ArrayList<>();
		int dx = Math.abs(b.x() - a.x()), dz = Math.abs(b.z() - a.z());
		int sx = Integer.signum(b.x() - a.x()), sz = Integer.signum(b.z() - a.z());
		int steps = Math.max(dx, dz);
		int x = a.x(), z = a.z(), err = dx - dz;
		int i = 0;
		while (true) {
			out.add(new Point(x, y(a, b, i, steps), z));
			if (x == b.x() && z == b.z()) break;
			int e2 = 2 * err;
			boolean mx = e2 > -dz, mz = e2 < dx;
			if (mx && mz) {
				// 斜めに進む所は、先に x だけ進めたマスも入れる（幅 1 の道がつながるように）
				out.add(new Point(x + sx, y(a, b, i, steps), z));
			}
			if (mx) {
				err -= dz;
				x += sx;
			}
			if (mz) {
				err += dx;
				z += sz;
			}
			i++;
		}
		return out;
	}

	private static int y(Node a, Node b, int i, int steps) {
		return steps == 0 ? a.y() : a.y() + Math.round((float) (b.y() - a.y()) * i / steps);
	}

	/** 線が x に沿うか（x の差が z の差より小さくない）。 */
	public static boolean alongX(Node a, Node b) {
		return Math.abs(b.x() - a.x()) >= Math.abs(b.z() - a.z());
	}

	/** 幅 {@code width} の道の真ん中の線から、横へ広げる差（負の側 −(w−1)/2 〜 正の側 w/2）。 */
	public static int low(int width) {
		return -(width - 1) / 2;
	}

	public static int high(int width) {
		return width / 2;
	}

	/** 道のマス（x・z → 地面の y）。線ごとに横へ広げ、印の所は幅の四角にする。 */
	public Map<Long, Integer> cells(int width) {
		Map<Long, Integer> out = new LinkedHashMap<>();
		for (Edge e : edges) {
			Node a = nodes.get(e.a()), b = nodes.get(e.b());
			boolean ax = alongX(a, b);
			for (Point p : line(a, b)) {
				for (int o = low(width); o <= high(width); o++) {
					out.putIfAbsent(key(ax ? p.x() : p.x() + o, ax ? p.z() + o : p.z()), p.y());
				}
			}
		}
		for (int i = 0; i < nodes.size(); i++) {
			if (!linked(i)) continue;
			Node n = nodes.get(i);
			for (int ox = low(width); ox <= high(width); ox++) {
				for (int oz = low(width); oz <= high(width); oz++) out.putIfAbsent(key(n.x() + ox, n.z() + oz), n.y());
			}
		}
		return out;
	}

	/** 印 {@code i} が線につながっているか。 */
	public boolean linked(int i) {
		for (Edge e : edges) if (e.a() == i || e.b() == i) return true;
		return false;
	}

	public static long key(int x, int z) {
		return ((long) x << 32) | (z & 0xFFFFFFFFL);
	}

	public static int keyX(long key) {
		return (int) (key >> 32);
	}

	public static int keyZ(long key) {
		return (int) key;
	}
}
