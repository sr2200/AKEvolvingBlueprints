package com.akf.blueprints.core.build;

import com.akf.blueprints.core.layout.BuildingRole;
import com.akf.blueprints.core.shared.grid.Cell;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * 要る材料の数え方（R20）。マスごとに要るアイテムの ID を {@code itemOf} で決める（ブロックへの置き換えで決まる）。
 * {@code itemOf} が null を返すマス（扉の上の半分など）は数えない。空気・残す所は数えない。
 */
public final class MaterialCount {
	private MaterialCount() {
	}

	/** 要る材料（多い順。同じ数なら ID の順）。 */
	public static Map<String, Integer> required(RoleGrid grid, Function<Cell, String> itemOf) {
		Map<String, Integer> count = new HashMap<>();
		grid.forEach((x, y, z, cell) -> {
			String item = item(cell, itemOf);
			if (item != null) count.merge(item, 1, Integer::sum);
		});
		return sorted(count);
	}

	/**
	 * まだ置いていない材料（多い順）。合っていないマスの分だけ数える（{@link Progress#matches} と同じ合い方）。
	 *
	 * @param blockOf マスに置くブロックの ID
	 */
	public static Map<String, Integer> remaining(RoleGrid grid, Function<Cell, String> itemOf, Function<Cell, String> blockOf, BlockLookup world) {
		Map<String, Integer> count = new HashMap<>();
		grid.forEach((x, y, z, cell) -> {
			String item = item(cell, itemOf);
			if (item != null && !Progress.matches(cell, blockOf, world.blockAt(x, y, z))) count.merge(item, 1, Integer::sum);
		});
		return sorted(count);
	}

	/** マスに要るアイテム（空気・残す所は null）。 */
	static String item(Cell cell, Function<Cell, String> itemOf) {
		BuildingRole r = com.akf.blueprints.core.layout.MemberRole.base(cell.role());
		return r.open() ? null : itemOf.apply(cell);
	}

	private static Map<String, Integer> sorted(Map<String, Integer> count) {
		List<Map.Entry<String, Integer>> list = new ArrayList<>(count.entrySet());
		list.sort(Map.Entry.<String, Integer>comparingByValue(Comparator.reverseOrder()).thenComparing(Map.Entry.comparingByKey()));
		Map<String, Integer> out = new LinkedHashMap<>();
		for (Map.Entry<String, Integer> e : list) out.put(e.getKey(), e.getValue());
		return out;
	}
}
