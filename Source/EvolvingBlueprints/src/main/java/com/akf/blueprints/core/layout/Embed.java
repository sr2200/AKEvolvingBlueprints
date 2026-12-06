package com.akf.blueprints.core.layout;

import com.akf.blueprints.core.shared.grid.Pos;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import java.util.ArrayList;
import java.util.List;

/** 組み立てた形を、大きな敷地の格子へずらして写す（段階12g。ツリーハウス・港の倉庫・納屋の囲い）。 */
final class Embed {
	private Embed() {
	}

	/**
	 * {@code inner} を、{@code site} の格子の {@code (ox, oy, oz)} から写す。ほかのマスは {@link BuildingRole#KEEP}。
	 * 出発点・部屋・中の空気も同じだけずらす。直した印は {@code inner} のものに {@code fixes} を足す。
	 */
	static Layout shift(Layout inner, Site site, int ox, int oy, int oz, List<String> fixes) {
		RoleGrid g = new RoleGrid(site.width(), site.height(), site.depth(), BuildingRole.KEEP);
		inner.grid().forEach((x, y, z, c) -> {
			if (g.inBounds(x + ox, y + oy, z + oz)) g.set(x + ox, y + oy, z + oz, c);
		});
		List<List<Pos>> rooms = new ArrayList<>();
		for (List<Pos> room : inner.rooms()) rooms.add(room.stream().map(p -> p.offset(ox, oy, oz)).toList());
		List<Pos> inside = inner.inside().stream().map(p -> p.offset(ox, oy, oz)).toList();
		List<String> all = new ArrayList<>(inner.fixes());
		for (String f : fixes) if (!all.contains(f)) all.add(f);
		return new Layout(g, inner.start().offset(ox, oy, oz), rooms, inside, inner.materials(), all);
	}
}
