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
 * 浮き：ブロックのあるマス（{@link Role#solid()}）が全部、地面からブロックどうしのつながりでたどれる。
 * つながりは、面か辺を共にするマス（18方向。屋根の階段は斜めに並ぶため）。
 * 地面は、{@code groundY} 以下の段と、その段にある {@code ground} の役割のマス（例：もとの地面を残す所）の真上。
 */
public final class Supported implements CheckRule<RoleGrid> {
	public static final String ID = "supported";

	private final int groundY;
	private final Predicate<Role> ground;

	public Supported(int groundY, Predicate<Role> ground) {
		this.groundY = groundY;
		this.ground = ground;
	}

	@Override
	public String id() {
		return ID;
	}

	@Override
	public List<Problem> check(RoleGrid g) {
		int w = g.width(), h = g.height(), d = g.depth();
		boolean[] seen = new boolean[w * h * d];
		ArrayDeque<int[]> queue = new ArrayDeque<>();
		g.forEach((x, y, z, cell) -> {
			if (!cell.role().solid()) return;
			boolean grounded = y <= groundY;
			if (!grounded && y - 1 <= groundY && y - 1 >= 0) grounded = ground.test(g.role(x, y - 1, z));
			if (grounded) {
				seen[(y * d + z) * w + x] = true;
				queue.add(new int[]{x, y, z});
			}
		});
		while (!queue.isEmpty()) {
			int[] p = queue.poll();
			for (int dy = -1; dy <= 1; dy++) {
				for (int dz = -1; dz <= 1; dz++) {
					for (int dx = -1; dx <= 1; dx++) {
						int n = Math.abs(dx) + Math.abs(dy) + Math.abs(dz);
						if (n == 0 || n == 3) continue;
						int x = p[0] + dx, y = p[1] + dy, z = p[2] + dz;
						if (!g.inBounds(x, y, z)) continue;
						int i = (y * d + z) * w + x;
						if (seen[i] || !g.role(x, y, z).solid()) continue;
						seen[i] = true;
						queue.add(new int[]{x, y, z});
					}
				}
			}
		}
		int[] floating = {0};
		Pos[] first = {null};
		g.forEach((x, y, z, cell) -> {
			if (cell.role().solid() && !seen[(y * d + z) * w + x]) {
				if (floating[0]++ == 0) first[0] = new Pos(x, y, z);
			}
		});
		return floating[0] == 0 ? List.of() : List.of(new Problem(ID, floating[0] + " floating blocks", first[0]));
	}
}
