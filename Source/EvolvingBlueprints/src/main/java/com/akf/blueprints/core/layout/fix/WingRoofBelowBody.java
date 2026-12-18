package com.akf.blueprints.core.layout.fix;

import com.akf.blueprints.core.layout.HousePlan;
import com.akf.blueprints.core.layout.HousePlan.Wing;
import com.akf.blueprints.core.layout.Roof;
import com.akf.blueprints.core.shared.fix.FixRule;

/**
 * 小屋：張り出しの屋根は、本体の屋根より高くならない。張り出しの屋根の段を、本体の屋根の下までにする
 * （本体が1階なら、張り出しの屋根は平ら）。
 */
public final class WingRoofBelowBody implements FixRule<HousePlan> {
	@Override
	public String id() {
		return "wing_roof";
	}

	@Override
	public boolean apply(HousePlan p) {
		int cap = Math.max(0, p.ceilingY() - p.floorY(1) - 1);
		p.wingRoofCap = cap;
		boolean changed = false;
		for (Wing w : p.wings) {
			if (!w.full && Roof.steps(w.ext - 1, p.pitch) > cap) changed = true;
		}
		return changed;
	}
}
