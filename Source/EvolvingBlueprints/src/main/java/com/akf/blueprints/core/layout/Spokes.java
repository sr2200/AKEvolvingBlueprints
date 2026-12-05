package com.akf.blueprints.core.layout;

import java.util.ArrayList;
import java.util.List;

/**
 * 風車の羽と水車の線（R50、design.md 2.16）。軸を (0, 0) にした面の上のマスを、整数だけで出す。
 * {@code u} は面の横、{@code v} は上。置く時に、面を世界の向きに当てはめる。
 */
public final class Spokes {
	private Spokes() {
	}

	/**
	 * 面の上のマス1つ。
	 *
	 * @param sail 布（羽の骨の横のマス）か
	 */
	public record Mark(int u, int v, boolean sail) {
	}

	/** 斜めの線の長さ（まっすぐの線と、見た目の長さをそろえる。√2 で割るのを 7/10 にした）。 */
	static int diagonal(int length) {
		return Math.max(1, (length * 7 + 5) / 10);
	}

	/**
	 * 羽（風車）・輻（水車）の線。軸のマスは入れない。
	 *
	 * @param eight    8本（false なら 4本）
	 * @param slanted  4本の時、×の向き（8本の時は見ない）
	 * @param length   まっすぐの線の長さ（1 以上）
	 * @param cloth    骨の横に布を付ける（軸から2マス目から先）
	 */
	public static List<Mark> rays(boolean eight, boolean slanted, int length, boolean cloth) {
		List<Mark> out = new ArrayList<>();
		if (eight || !slanted) ray(out, 1, 0, 0, 1, length, cloth);
		if (eight || slanted) ray(out, 1, 1, -1, 0, diagonal(length), cloth);
		return out;
	}

	/** 1本の線を4回まわして足す（{@code (du, dv)} が線の向き、{@code (su, sv)} が布の向き）。 */
	private static void ray(List<Mark> out, int du, int dv, int su, int sv, int length, boolean cloth) {
		for (int k = 0; k < 4; k++) {
			for (int i = 1; i <= length; i++) {
				out.add(new Mark(du * i, dv * i, false));
				if (cloth && i >= 2) out.add(new Mark(du * i + su, dv * i + sv, true));
			}
			// 90度まわす：(u, v) → (-v, u)
			int t = du;
			du = -dv;
			dv = t;
			t = su;
			su = -sv;
			sv = t;
		}
	}

	/** 線（と布）の、軸から横・縦にいちばん離れたマスまでの数。 */
	public static int extent(List<Mark> marks) {
		int e = 0;
		for (Mark m : marks) e = Math.max(e, Math.max(Math.abs(m.u()), Math.abs(m.v())));
		return e;
	}

	/** 半径 {@code r} の円のふち（中心からの距離を四捨五入して r になるマス。斜めにつながる）。 */
	public static List<Mark> rim(int r) {
		List<Mark> out = new ArrayList<>();
		for (int u = -r; u <= r; u++) {
			for (int v = -r; v <= r; v++) {
				int d2 = u * u + v * v;
				if (d2 > r * r - r && d2 <= r * r + r) out.add(new Mark(u, v, false));
			}
		}
		return out;
	}
}
