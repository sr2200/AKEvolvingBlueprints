package com.akf.blueprints.core.build;

import com.akf.blueprints.core.layout.BuildingRole;
import com.akf.blueprints.core.layout.MemberRole;
import com.akf.blueprints.core.shared.grid.Cell;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * 材料の箱から自動で建てる時の、マスの順と置き方（R85、design.md 2.24）。
 * 合っていないマスを、下の段から（段の中は北から、西から）並べる。合っているマスと残す所（{@code KEEP}）は入れない。
 * 置けずに飛ばしたマスがある段より上には進まない（{@link LayerGate}）。
 */
public final class AutoBuild {
	private AutoBuild() {
	}

	/** マスですること。 */
	public enum Kind {
		/** 空気にするマス：今あるブロックを壊すだけ。 */
		CLEAR,
		/** ブロックを置くマス。今あるブロックが空気でなければ、先に壊す。 */
		PLACE
	}

	/**
	 * 1つのマスですること。
	 *
	 * @param cell       設計図のマス
	 * @param item       置くのに要るアイテムの ID（{@link MaterialCount} と同じ数え方）。要らないマス（扉の上の半分・空気にするマス）は null
	 * @param clearFirst 置く前に、今あるブロックを壊すか
	 * @param needsBelow すぐ下のマスが合っている時だけ置く（扉の上の半分）
	 */
	public record Step(int x, int y, int z, Cell cell, Kind kind, String item, boolean clearFirst, boolean needsBelow) {
	}

	/**
	 * 残りのすること（下の段から）。
	 *
	 * @param itemOf  マスに要るアイテムの ID
	 * @param blockOf マスに置くブロックの ID
	 * @param world   今の世界のブロック
	 */
	public static List<Step> steps(RoleGrid grid, Function<Cell, String> itemOf, Function<Cell, String> blockOf, BlockLookup world) {
		List<Step> out = new ArrayList<>();
		grid.forEach((x, y, z, cell) -> {
			if (cell.role() == BuildingRole.KEEP) return;
			String actual = world.blockAt(x, y, z);
			if (Progress.matches(cell, blockOf, actual)) return;
			boolean empty = actual == null || Progress.AIR_BLOCKS.contains(actual);
			if (MemberRole.base(cell.role()).open()) {
				out.add(new Step(x, y, z, cell, Kind.CLEAR, null, !empty, false));
				return;
			}
			String item = MaterialCount.item(cell, itemOf);
			out.add(new Step(x, y, z, cell, Kind.PLACE, item, !empty, item == null && (cell.role() == BuildingRole.DOOR_UPPER || cell.role() == BuildingRole.FURN_BED_HEAD)));
		});
		return out;
	}

	/**
	 * 下の段から順に建てるための関所。置けずに飛ばしたマス（材料が無い・下が合っていない）がある段より上の段のマスは、
	 * その段がそろうまで扱わない（同じ段の残りのマスは続ける）。{@link #steps} の順（下の段から）で使う。
	 */
	public static final class LayerGate {
		private int blockedY = Integer.MAX_VALUE;

		/** このマスを扱ってよいか（飛ばしたマスのある段より上なら false）。 */
		public boolean allows(Step step) {
			return step.y() <= blockedY;
		}

		/** このマスを置けずに飛ばした。 */
		public void skipped(Step step) {
			blockedY = Math.min(blockedY, step.y());
		}
	}
}
