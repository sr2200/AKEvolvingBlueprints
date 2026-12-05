package com.akf.blueprints.core.layout;

import com.akf.blueprints.core.shared.gene.GeneSpec;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.gene.KindSpec;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * 材料の役割（R44、design.md 2.15）：壁と柱・梁、壁と縁取りが同じ材料（材料の一式の ID）にならないよう、新しい案の遺伝子を直す。
 * 同じなら、柱・梁（縁取り）の番号を近い候補へ動かす（+1, -1, +2, -2 … の順で、範囲の中で最初に違う材料になる所）。
 * 組み立て・ブロックにする所では当てない（前の設計図の見た目を変えないため）。
 */
public final class DistinctRoles {
	/** 壁と違う材料にする遺伝子。 */
	public static final List<String> AGAINST_WALL = List.of("frame", "trim_mat");

	private DistinctRoles() {
	}

	/**
	 * @param kind   材料の遺伝子の範囲を材料の組に合わせた一覧
	 * @param lookup 材料の番号 → 材料の ID（材料の組で決まる）
	 * @param locked 止めたまとまり。材料（{@value MaterialGenes#GROUP}）を止めていれば何もしない
	 */
	public static Genome apply(KindSpec kind, Genome genome, MaterialLookup lookup, Set<String> locked) {
		if (locked.contains(MaterialGenes.GROUP)) return genome;
		Optional<GeneSpec> wallGene = kind.gene("wall");
		if (wallGene.isEmpty()) return genome;
		String wall = lookup.material("wall", genome.get("wall", wallGene.get().defaultValue()));
		if (wall == null) return genome;
		Genome out = genome;
		for (String name : AGAINST_WALL) {
			Optional<GeneSpec> spec = kind.gene(name);
			if (spec.isEmpty()) continue;
			GeneSpec s = spec.get();
			int index = out.get(name, s.defaultValue());
			if (!wall.equals(lookup.material(name, index))) continue;
			int moved = nearestOther(s, index, wall, lookup);
			if (moved >= 0) out = out.with(name, moved);
		}
		return out;
	}

	/** {@code index} から近い順に、範囲の中で {@code wall} と違う材料になる番号。無ければ -1。 */
	private static int nearestOther(GeneSpec s, int index, String wall, MaterialLookup lookup) {
		for (int d = 1; d <= s.max() - s.min(); d++) {
			for (int i : new int[]{index + d, index - d}) {
				if (!s.contains(i)) continue;
				String m = lookup.material(s.name(), i);
				if (m != null && !m.equals(wall)) return i;
			}
		}
		return -1;
	}
}
