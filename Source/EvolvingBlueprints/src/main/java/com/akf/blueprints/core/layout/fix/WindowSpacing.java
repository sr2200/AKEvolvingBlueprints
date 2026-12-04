package com.akf.blueprints.core.layout.fix;

import com.akf.blueprints.core.layout.HousePlan;
import com.akf.blueprints.core.layout.HousePlan.Window;
import com.akf.blueprints.core.shared.fix.FixRule;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** 小屋：窓どうしの間は1マス以上。近すぎる窓は、壁のはしから見て後の方を取る。 */
public final class WindowSpacing implements FixRule<HousePlan> {
	@Override
	public String id() {
		return "window_spacing";
	}

	@Override
	public boolean apply(HousePlan p) {
		List<Window> sorted = new ArrayList<>(p.windows);
		sorted.sort(Comparator.<Window, Integer>comparing(w -> w.wall.ordinal()).thenComparingInt(w -> w.floor).thenComparingInt(w -> w.along));
		List<Window> keep = new ArrayList<>();
		Window prev = null;
		for (Window w : sorted) {
			if (prev != null && prev.wall == w.wall && prev.floor == w.floor && w.along <= prev.end() + 1) continue;
			keep.add(w);
			prev = w;
		}
		if (keep.size() == p.windows.size()) return false;
		p.windows.retainAll(keep);
		return true;
	}
}
