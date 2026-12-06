package com.akf.blueprints.core.layout.fix;

import com.akf.blueprints.core.layout.HousePlan;
import com.akf.blueprints.core.shared.fix.FixRule;

/**
 * 小屋：平面の形（R53、design.md 2.17）。ロの字は、本体の幅・奥行きがどちらも {@link HousePlan#MIN_COURT_BODY} 以上の時だけ
 * （小さければ箱にする）。ロの字では、張り出し・屋根の窓・くっつける塔を取る。
 * 縁側は、植え込みを取る（同じ所に置くため）。敷地に合わせて本体が縮んだ後にも、もう一度当てる。
 */
public final class PlanFit implements FixRule<HousePlan> {
	@Override
	public String id() {
		return "plan_fit";
	}

	@Override
	public boolean apply(HousePlan p) {
		boolean changed = false;
		if (p.court() && (p.width < HousePlan.MIN_COURT_BODY || p.depth < HousePlan.MIN_COURT_BODY)) {
			p.plan = 0;
			changed = true;
		}
		if (p.court()) {
			if (!p.wings.isEmpty()) {
				p.wings.clear();
				changed = true;
			}
			if (p.dormers > 0) {
				p.dormers = 0;
				changed = true;
			}
			if (p.tower()) {
				p.removeAttachment();
				changed = true;
			}
		}
		if (p.hasEngawa() && p.wantPlanters) {
			p.wantPlanters = false;
			changed = true;
		}
		return changed;
	}
}
