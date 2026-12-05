package com.akf.blueprints.core.layout;

import com.akf.blueprints.core.layout.HousePlan.Window;
import com.akf.blueprints.core.shared.fix.CheckRule;
import com.akf.blueprints.core.shared.fix.Problem;
import java.util.ArrayList;
import java.util.List;

/**
 * 小屋の確かめ：窓の列がそろう（R43、design.md 2.15）。同じ壁でちがう階の2つの窓は、
 * 横の場所が重なるなら同じ {@code along}（列からずれた窓が無い）。片方の階に窓が無いのはよい。
 */
public final class WindowColumns implements CheckRule<HousePlan> {
	@Override
	public String id() {
		return "window_columns";
	}

	@Override
	public List<Problem> check(HousePlan p) {
		List<Problem> out = new ArrayList<>();
		List<Window> ws = p.windows;
		for (int i = 0; i < ws.size(); i++) {
			for (int j = i + 1; j < ws.size(); j++) {
				Window a = ws.get(i), b = ws.get(j);
				if (a.wall != b.wall || a.floor == b.floor || a.along == b.along) continue;
				if (a.along <= b.end() && b.along <= a.end()) {
					out.add(new Problem(id(), a.wall + " floor " + a.floor + " along " + a.along + " / floor " + b.floor + " along " + b.along, null));
				}
			}
		}
		return out;
	}
}
