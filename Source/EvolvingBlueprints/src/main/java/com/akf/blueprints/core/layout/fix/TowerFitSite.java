package com.akf.blueprints.core.layout.fix;

import com.akf.blueprints.core.layout.TowerPlan;
import com.akf.blueprints.core.shared.fix.FixRule;

/** 塔：敷地からはみ出さない（横）。見張り台 → 回廊 → 軒 → 土台（踏み段）→ 太さ の順に縮める。 */
public final class TowerFitSite implements FixRule<TowerPlan> {
	@Override
	public String id() {
		return "tower_fit_site";
	}

	@Override
	public boolean apply(TowerPlan p) {
		int limit = Math.min(p.site.width(), p.site.depth());
		boolean changed = false;
		for (int guard = 0; guard < 100 && p.boxSide() > limit; guard++) {
			changed = true;
			if (p.balcony > 0) p.balcony = 0;
			else if (p.gallery) p.gallery = false;
			else if (p.eave() > 0) p.roofEave = 0;
			else if (p.foundation > 0) p.foundation--;
			else if (p.girth > TowerPlan.MIN_GIRTH) p.girth--;
			else break;
		}
		return changed;
	}
}
