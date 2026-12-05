package com.akf.blueprints.core.build;

import com.akf.blueprints.core.layout.BuildingRole;
import com.akf.blueprints.core.shared.grid.Cell;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import java.util.Set;
import java.util.function.Function;

/**
 * 完成の判定（R21、design.md 2.8）。
 *
 * <ul>
 *   <li>ブロックの種類（ID）が同じなら合っている。向きなどの状態は数えない</li>
 *   <li>空気（{@code AIR}）の所は、空気なら合っている。何かあれば合っていない</li>
 *   <li>残す所（{@code KEEP}）は数えない</li>
 * </ul>
 */
public final class Progress {
	/** 空気とみなすブロック。 */
	public static final Set<String> AIR_BLOCKS = Set.of("minecraft:air", "minecraft:cave_air", "minecraft:void_air");

	private Progress() {
	}

	/** 数えた結果。 */
	public record Result(int matched, int total) {
		/** 合っている割合（数えるマスが無ければ 1）。 */
		public double ratio() {
			return total == 0 ? 1.0 : (double) matched / total;
		}

		/** 割合が {@code completionRatio} 以上なら完成。 */
		public boolean complete(double completionRatio) {
			return ratio() >= completionRatio;
		}
	}

	public static Result count(RoleGrid grid, Function<Cell, String> blockOf, BlockLookup world) {
		int[] n = {0, 0};
		grid.forEach((x, y, z, cell) -> {
			if (cell.role() == BuildingRole.KEEP) return;
			n[1]++;
			if (matches(cell, blockOf, world.blockAt(x, y, z))) n[0]++;
		});
		return new Result(n[0], n[1]);
	}

	/** マスが合っているか。{@code actual} は世界のブロックの ID。 */
	public static boolean matches(Cell cell, Function<Cell, String> blockOf, String actual) {
		if (cell.role() == BuildingRole.KEEP) return true;
		if (cell.role() == BuildingRole.AIR) return actual == null || AIR_BLOCKS.contains(actual);
		String expected = blockOf.apply(cell);
		return expected != null && expected.equals(actual);
	}
}
