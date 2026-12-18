package com.akf.blueprints.desk;

import com.akf.blueprints.core.shared.gene.GeneSpec;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.gene.KindSpec;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 机の「見た目」の小窓の「形」のタブの列（R103・R106・R107、design.md 2.28）。列ごとに選んだ番号を、遺伝子の範囲（{@link KindSpec#withRanges}）にする。
 * サーバー（{@link DeskState}）と画面の両方で使う。
 */
public final class ShapeColumns {
	private ShapeColumns() {
	}

	public static final String PLAN_SHAPE = "plan_shape";
	public static final String FLOORS = "floors";
	public static final String SIZE = "size";
	public static final String WING_COUNT = "wing_count";
	public static final String CHIMNEY = "chimney";
	public static final String PORCH = "porch";
	/** 列（左から）。 */
	public static final List<String> COLUMNS = List.of(PLAN_SHAPE, FLOORS, SIZE, WING_COUNT, CHIMNEY, PORCH);

	/** 平面の形の番号（R103）。 */
	public static final int BOX = 0, L = 1, T = 2, U = 3, CROSS = 4, COURT = 5, FRONT_L = 6;
	public static final int PLAN_SHAPES = 7;

	/** 列があるか。 */
	public static boolean isColumn(String column) {
		return COLUMNS.contains(column);
	}

	/**
	 * 列で選べる番号（おまかせは入れない）。種類にその遺伝子が無い・範囲に値が1つしか無い時は空（「この種類では選べない」）。
	 * 階の数と張り出しの数は、値そのもの（種類の範囲の中だけ）。大きさは 0 小さい・1 ふつう・2 大きい、煙突とポーチは 0 なし・1 あり。
	 */
	public static List<Integer> values(KindSpec spec, String column) {
		List<Integer> out = new ArrayList<>();
		switch (column) {
			case PLAN_SHAPE -> {
				Optional<GeneSpec> count = spec.gene("wing_count"), side = spec.gene("wing1_side");
				if (count.isEmpty() || side.isEmpty() || count.get().max() < 1) return out;
				out.add(BOX);
				out.add(L);
				if (side.get().max() >= 2) out.add(T);
				if (count.get().max() >= 2 && side.get().max() >= 2 && spec.gene("wing2_side").isPresent()) {
					out.add(U);
					out.add(CROSS);
				}
				if (spec.gene("plan").filter(g -> g.max() >= 1).isPresent()) out.add(COURT);
				if (side.get().max() >= 3 && spec.gene("wing1_height").filter(g -> g.max() >= 1).isPresent()) out.add(FRONT_L);
			}
			case FLOORS, WING_COUNT -> spec.gene(column).filter(g -> g.min() < g.max()).ifPresent(g -> {
				for (int v = g.min(); v <= g.max(); v++) out.add(v);
			});
			case SIZE -> {
				boolean w = spec.gene("width").filter(g -> g.min() < g.max()).isPresent(), d = spec.gene("depth").filter(g -> g.min() < g.max()).isPresent();
				if (w || d) out.addAll(List.of(0, 1, 2));
			}
			case CHIMNEY, PORCH -> spec.gene(column).filter(g -> g.min() == 0 && g.max() >= 1).ifPresent(g -> out.addAll(List.of(0, 1)));
			default -> {
			}
		}
		return out;
	}

	/** {@code chosen}（列 → 番号）を、敷地に合わせた範囲の一覧 {@code fitted} の中の遺伝子の範囲（名前 → {下, 上}）にする。 */
	public static Map<String, int[]> ranges(KindSpec fitted, Map<String, Integer> chosen) {
		Map<String, int[]> out = new HashMap<>();
		chosen.forEach((column, v) -> {
			switch (column) {
				case FLOORS, WING_COUNT -> out.put(column, new int[] {v, v});
				case SIZE -> {
					third(fitted, "width", v, out);
					third(fitted, "depth", v, out);
				}
				case CHIMNEY, PORCH -> fitted.gene(column).ifPresent(g -> out.put(column, v == 0 ? new int[] {0, 0} : new int[] {1, Math.max(1, g.max())}));
				case PLAN_SHAPE -> plan(v, out);
				default -> {
				}
			}
		});
		// 平面の形を選んでいる時は、張り出しの数は平面の形が決める
		if (chosen.containsKey(PLAN_SHAPE)) plan(chosen.get(PLAN_SHAPE), out);
		return out;
	}

	/** 範囲（下〜上）を3つに分けた {@code part} 番目（0 下・1 真ん中・2 上）。3より狭い時は重なってよい。 */
	private static void third(KindSpec fitted, String gene, int part, Map<String, int[]> out) {
		fitted.gene(gene).ifPresent(g -> {
			int n = g.max() - g.min() + 1, t = Math.max(1, (n + 2) / 3);
			int lo = switch (part) {
				case 0 -> g.min();
				case 2 -> g.max() - t + 1;
				default -> g.min() + (n - t) / 2;
			};
			out.put(gene, new int[] {lo, lo + t - 1});
		});
	}

	/** 平面の形（design.md 2.28 の表）の遺伝子の範囲。 */
	private static void plan(int shape, Map<String, int[]> out) {
		int[] tall = {1, 3};
		switch (shape) {
			case BOX -> {
				out.put("plan", new int[] {0, 0});
				out.put("wing_count", new int[] {0, 0});
			}
			case L -> wings(out, 1, new int[] {0, 1}, new int[] {1, 2}, tall);
			case T -> wings(out, 1, new int[] {2, 2}, new int[] {0, 0}, tall);
			case U -> {
				wings(out, 2, new int[] {2, 2}, new int[] {1, 1}, tall);
				out.put("wing2_side", new int[] {2, 2});
				out.put("wing2_pos", new int[] {2, 2});
				out.put("wing2_height", tall);
			}
			case CROSS -> {
				wings(out, 2, new int[] {0, 0}, new int[] {0, 0}, tall);
				out.put("wing2_side", new int[] {1, 1});
				out.put("wing2_pos", new int[] {0, 0});
				out.put("wing2_height", tall);
			}
			case COURT -> out.put("plan", new int[] {1, 1});
			case FRONT_L -> wings(out, 1, new int[] {3, 3}, new int[] {1, 2}, tall);
			default -> {
			}
		}
	}

	private static void wings(Map<String, int[]> out, int count, int[] side, int[] pos, int[] height) {
		out.put("plan", new int[] {0, 0});
		out.put("wing_count", new int[] {count, count});
		out.put("wing1_side", side);
		out.put("wing1_pos", pos);
		out.put("wing1_height", height);
	}

	/**
	 * 遺伝子を、選んだ形の範囲（{@code shaped} は {@link KindSpec#withRanges} で狭めた一覧）に収める。外の値は近い端へ。
	 * ただし L字の向きが後ろなら左、場所が真ん中なら後ろの角にする。コの字・十字の2つ目の棟の高さは1つ目と同じにする（design.md 2.28）。
	 */
	public static Genome apply(KindSpec shaped, Genome genome, Map<String, Integer> chosen) {
		if (chosen.isEmpty()) return genome;
		Genome out = genome;
		Integer shape = chosen.get(PLAN_SHAPE);
		if (shape != null && shape == L) {
			if (out.get("wing1_side", 0) == 2) out = out.with("wing1_side", 0);
			if (out.get("wing1_pos", 0) == 0) out = out.with("wing1_pos", 2);
		}
		for (String name : ranges(shaped, chosen).keySet()) {
			Optional<GeneSpec> g = shaped.gene(name);
			if (g.isPresent()) out = out.with(name, g.get().clamp(out.get(name, g.get().defaultValue())));
		}
		if (shape != null && (shape == U || shape == CROSS) && shaped.gene("wing2_height").isPresent()) {
			out = out.with("wing2_height", shaped.gene("wing2_height").get().clamp(out.get("wing1_height", 1)));
		}
		return out;
	}
}
