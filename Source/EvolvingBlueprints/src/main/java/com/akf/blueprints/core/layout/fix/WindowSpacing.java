package com.akf.blueprints.core.layout.fix;

import com.akf.blueprints.core.layout.HousePlan;
import com.akf.blueprints.core.layout.HousePlan.Window;
import com.akf.blueprints.core.shared.fix.FixRule;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * 小屋：窓どうしの間は1マス以上。窓は列（同じ壁・同じ {@code along}）ごとに見て、どれかの階で近すぎる時は、
 * 壁のはしから見て後の列を全部の階で取る（R43、design.md 2.15）。
 */
public final class WindowSpacing implements FixRule<HousePlan> {
	@Override
	public String id() {
		return "window_spacing";
	}

	@Override
	public boolean apply(HousePlan p) {
		List<List<Window>> columns = WindowsAvoid.columns(p.windows);
		columns.sort(Comparator.<List<Window>, Integer>comparing(c -> c.get(0).wall.ordinal()).thenComparingInt(c -> c.get(0).along));
		List<Window> keep = new ArrayList<>();
		for (List<Window> column : columns) {
			if (column.stream().allMatch(w -> clear(w, keep))) keep.addAll(column);
		}
		if (keep.size() == p.windows.size()) return false;
		p.windows.retainAll(keep);
		return true;
	}

	/** 窓 {@code w} と、同じ壁・同じ階の {@code others} の間が1マス以上あるか。 */
	private static boolean clear(Window w, List<Window> others) {
		for (Window o : others) {
			if (o.wall != w.wall || o.floor != w.floor) continue;
			if (o.along <= w.end() + 1 && o.end() >= w.along - 1) return false;
		}
		return true;
	}
}
