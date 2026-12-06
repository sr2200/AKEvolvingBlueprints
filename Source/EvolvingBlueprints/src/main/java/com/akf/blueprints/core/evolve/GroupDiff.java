package com.akf.blueprints.core.evolve;

import com.akf.blueprints.core.evolve.GenomeDiff.Change;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.gene.KindSpec;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

/**
 * 案の比較（R56、design.md 2.17）：{@link GenomeDiff} の違いを、まとまり（形・屋根など）ごとに束ねたもの。
 * 見えない違い（直す決まりで同じ形になる違い）は数えない（R35 と同じ）。
 *
 * @param group   まとまりの名前
 * @param changed 見える違いが1つでもあるか
 * @param changes 見える違い（目立つ順に {@code limit} 個まで）
 */
public record GroupDiff(String group, boolean changed, List<Change> changes) {
	public GroupDiff {
		changes = List.copyOf(changes);
	}

	/**
	 * 種類の全部のまとまりを、{@link GenomeDiff#GROUP_ORDER} の順（知らないまとまりは後ろ、その中は種類に書いた順）で並べる。
	 *
	 * @param visible 見える違いか
	 * @param limit   まとまりごとに残す違いの数
	 */
	public static List<GroupDiff> of(KindSpec kind, Genome before, Genome after, Predicate<Change> visible, int limit) {
		List<Change> all = GenomeDiff.diff(kind, before, after);
		List<String> groups = new ArrayList<>(kind.groups());
		groups.sort(Comparator.comparingInt(GenomeDiff::groupRank)); // 同じ順位は元の順のまま（安定）
		List<GroupDiff> out = new ArrayList<>();
		for (String group : groups) {
			List<Change> seen = new ArrayList<>();
			for (Change c : all) if (c.group().equals(group) && visible.test(c)) seen.add(c);
			out.add(new GroupDiff(group, !seen.isEmpty(), seen.subList(0, Math.min(limit, seen.size()))));
		}
		return out;
	}
}
