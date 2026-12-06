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
		return apply(kind, genome, lookup, locked, Set.of());
	}

	/**
	 * {@code fixed} は机で選んだ色の遺伝子（{@code fixed_colors}）。メインの色と差し色が同じ（おまかせどうしは除く）なら、選んでいない方を
	 * 隣の番号へ動かす（差し色を先に動かす。R63）。材料を止めていても、選んだ色が同じにならないよう色だけは直す。
	 */
	public static Genome apply(KindSpec kind, Genome genome, MaterialLookup lookup, Set<String> locked, Set<String> fixed) {
		genome = distinctColors(kind, genome, fixed);
		if (locked.contains(MaterialGenes.GROUP)) return genome;
		Optional<GeneSpec> wallGene = kind.gene("wall");
		if (wallGene.isEmpty()) return genome;
		lookup = lookup.forGenome(genome);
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

	/** メインの色と差し色が同じ色にならないよう、選んでいない方（両方選んでいなければ差し色）を隣の色へ動かす。 */
	static Genome distinctColors(KindSpec kind, Genome genome, Set<String> fixed) {
		Optional<GeneSpec> main = kind.gene(MaterialGenes.MAIN_COLOR), accent = kind.gene(MaterialGenes.ACCENT_COLOR);
		if (main.isEmpty() || accent.isEmpty()) return genome;
		int m = genome.get(main.get().name(), 0), a = genome.get(accent.get().name(), 0);
		if (m == 0 || m != a) return genome;
		GeneSpec move = !fixed.contains(accent.get().name()) ? accent.get() : !fixed.contains(main.get().name()) ? main.get() : null;
		if (move == null) return genome;
		int v = genome.get(move.name(), 0);
		for (int i : new int[]{v + 1, v - 1, v + 2, v - 2}) {
			if (i >= Math.max(1, move.min()) && i <= move.max()) return genome.with(move.name(), i);
		}
		return genome;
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
