package com.akf.blueprints.core.layout.fix;

import com.akf.blueprints.core.layout.TowerPlan;
import com.akf.blueprints.core.shared.fix.FixRule;

/** 塔：上ほど太くならない・細くなりすぎない。細くなる段の数を、太さ（てっぺんが 3 以上）と階の数に収める。 */
public final class Taper implements FixRule<TowerPlan> {
	@Override
	public String id() {
		return "taper";
	}

	@Override
	public boolean apply(TowerPlan p) {
		int t = p.effectiveTaper();
		if (t == p.taper) return false;
		p.taper = t;
		return true;
	}
}
