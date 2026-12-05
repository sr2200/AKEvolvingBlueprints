package com.akf.blueprints.core.shared.fix.check;

import com.akf.blueprints.core.shared.fix.CheckRule;
import com.akf.blueprints.core.shared.fix.Problem;
import com.akf.blueprints.core.shared.grid.Pos;
import com.akf.blueprints.core.shared.grid.Role;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import java.util.List;
import java.util.function.Predicate;

/**
 * 流れるもの（水・溶岩）が流れ出さない：流れるもののマスの横の4つと下が、固いマス（{@link Role#solid()}）か流れるもののマス。
 * 格子の横のふちの外は「流れ出す」とする。格子の下は地面として通す（design.md 2.16）。
 * 流れるものの役割は外から渡す（使う Mod がそれぞれ決める）。
 */
public final class Contained implements CheckRule<RoleGrid> {
	public static final String ID = "contained";

	private static final int[][] SIDES = {{1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}, {0, -1, 0}};

	private final Predicate<Role> fluid;

	public Contained(Predicate<Role> fluid) {
		this.fluid = fluid;
	}

	@Override
	public String id() {
		return ID;
	}

	@Override
	public List<Problem> check(RoleGrid g) {
		int[] leaks = {0};
		Pos[] first = {null};
		g.forEach((x, y, z, cell) -> {
			if (!fluid.test(cell.role())) return;
			for (int[] s : SIDES) {
				int nx = x + s[0], ny = y + s[1], nz = z + s[2];
				boolean ok;
				if (ny < 0) ok = true; // 格子の下は地面
				else if (!g.inBounds(nx, ny, nz)) ok = false; // 横のふちの外へ流れ出す
				else {
					Role r = g.role(nx, ny, nz);
					ok = r.solid() || fluid.test(r);
				}
				if (!ok) {
					if (leaks[0]++ == 0) first[0] = new Pos(x, y, z);
					return;
				}
			}
		});
		return leaks[0] == 0 ? List.of() : List.of(new Problem(ID, leaks[0] + " leaking fluid cells", first[0]));
	}
}
