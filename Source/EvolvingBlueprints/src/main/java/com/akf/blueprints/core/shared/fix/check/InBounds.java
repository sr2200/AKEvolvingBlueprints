package com.akf.blueprints.core.shared.fix.check;

import com.akf.blueprints.core.shared.fix.CheckRule;
import com.akf.blueprints.core.shared.fix.Problem;
import com.akf.blueprints.core.shared.grid.Pos;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import java.util.ArrayList;
import java.util.List;

/**
 * 敷地：組み立てが格子の外に書こうとしていない。{@code width} などを渡すと、ブロックのあるマスがその箱の中かも見る。
 */
public final class InBounds implements CheckRule<RoleGrid> {
	public static final String ID = "in_bounds";

	private final int width;
	private final int height;
	private final int depth;

	/** 格子の大きさだけを見る。 */
	public InBounds() {
		this(Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE);
	}

	/** ブロックのあるマスが、原点から {@code width}×{@code height}×{@code depth} の箱の中か。 */
	public InBounds(int width, int height, int depth) {
		this.width = width;
		this.height = height;
		this.depth = depth;
	}

	@Override
	public String id() {
		return ID;
	}

	@Override
	public List<Problem> check(RoleGrid grid) {
		List<Problem> out = new ArrayList<>();
		if (grid.dropped() > 0) out.add(new Problem(ID, grid.dropped() + " cells written outside the grid", null));
		int[] outside = {0};
		Pos[] first = {null};
		grid.forEach((x, y, z, cell) -> {
			if (cell.role().solid() && (x >= width || y >= height || z >= depth)) {
				if (outside[0]++ == 0) first[0] = new Pos(x, y, z);
			}
		});
		if (outside[0] > 0) out.add(new Problem(ID, outside[0] + " blocks outside the site", first[0]));
		return out;
	}
}
