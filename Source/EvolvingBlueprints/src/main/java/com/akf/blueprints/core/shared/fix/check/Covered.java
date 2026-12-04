package com.akf.blueprints.core.shared.fix.check;

import com.akf.blueprints.core.shared.fix.CheckRule;
import com.akf.blueprints.core.shared.fix.Problem;
import com.akf.blueprints.core.shared.grid.Pos;
import com.akf.blueprints.core.shared.grid.Role;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import java.util.ArrayDeque;
import java.util.List;
import java.util.function.Predicate;

/**
 * 屋根：中の空気が外とつながっていない（屋根・床・壁に穴が無い）。
 * {@code seeds}（部屋の中の位置）から、ブロックの無いマスをたどって、格子のふちか {@code outside} の役割のマスに着いたら穴とする。
 * ブロックのあるマス（扉・窓・はしごも）は通らない。
 */
public final class Covered implements CheckRule<RoleGrid> {
	public static final String ID = "covered";

	private final List<Pos> seeds;
	private final Predicate<Role> outside;

	public Covered(List<Pos> seeds, Predicate<Role> outside) {
		this.seeds = List.copyOf(seeds);
		this.outside = outside;
	}

	@Override
	public String id() {
		return ID;
	}

	@Override
	public List<Problem> check(RoleGrid g) {
		int w = g.width(), h = g.height(), d = g.depth();
		boolean[] seen = new boolean[w * h * d];
		ArrayDeque<Pos> queue = new ArrayDeque<>();
		for (Pos s : seeds) {
			if (!g.inBounds(s) || g.role(s).solid()) continue;
			int i = (s.y() * d + s.z()) * w + s.x();
			if (!seen[i]) {
				seen[i] = true;
				queue.add(s);
			}
		}
		int[][] dirs = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
		while (!queue.isEmpty()) {
			Pos p = queue.poll();
			boolean edge = p.x() == 0 || p.z() == 0 || p.y() == 0 || p.x() == w - 1 || p.z() == d - 1 || p.y() == h - 1;
			if (edge || outside.test(g.role(p))) return List.of(new Problem(ID, "inside air reaches the outside", p));
			for (int[] dir : dirs) {
				int x = p.x() + dir[0], y = p.y() + dir[1], z = p.z() + dir[2];
				if (!g.inBounds(x, y, z) || g.role(x, y, z).solid()) continue;
				int i = (y * d + z) * w + x;
				if (!seen[i]) {
					seen[i] = true;
					queue.add(new Pos(x, y, z));
				}
			}
		}
		return List.of();
	}
}
