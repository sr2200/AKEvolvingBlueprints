package com.akf.blueprints.core.layout.fix;

import com.akf.blueprints.core.layout.BuildingPlan;
import com.akf.blueprints.core.shared.fix.FixRule;

/**
 * 小屋・塔：壁と屋根が同じ材料にならない。同じなら、屋根の材料を、番号の近い別の材料にする（+1, -1, +2, -2 …）。
 * 材料の組が分からない時（{@code MaterialLookup.NONE}）は何もしない。
 */
public final class DistinctMaterials implements FixRule<BuildingPlan> {
	private static final int SEARCH = 16;

	@Override
	public String id() {
		return "distinct_materials";
	}

	@Override
	public boolean apply(BuildingPlan p) {
		String wall = p.lookup.material("wall", p.materials.get("wall"));
		int roofIndex = p.materials.get("roof_mat");
		String roof = p.lookup.material("roof_mat", roofIndex);
		if (wall == null || !wall.equals(roof)) return false;
		for (int d = 1; d <= SEARCH; d++) {
			for (int i : new int[]{roofIndex + d, roofIndex - d}) {
				if (i < 0) continue;
				String m = p.lookup.material("roof_mat", i);
				if (m != null && !m.equals(wall)) {
					p.materials.put("roof_mat", i);
					return true;
				}
			}
		}
		return false;
	}
}
