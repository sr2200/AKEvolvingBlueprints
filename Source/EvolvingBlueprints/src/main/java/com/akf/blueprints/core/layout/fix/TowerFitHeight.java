package com.akf.blueprints.core.layout.fix;

import com.akf.blueprints.core.layout.Roof;
import com.akf.blueprints.core.layout.RoofShape;
import com.akf.blueprints.core.layout.TowerPlan;
import com.akf.blueprints.core.shared.fix.FixRule;

/** 塔：敷地からはみ出さない（高さ）。屋根の傾きをゆるく → 高さを低く → 土台を低く の順。それでも入らなければ屋根を平らにする。 */
public final class TowerFitHeight implements FixRule<TowerPlan> {
	@Override
	public String id() {
		return "tower_fit_height";
	}

	@Override
	public boolean apply(TowerPlan p) {
		boolean changed = false;
		if (p.height < p.minHeight()) {
			p.height = p.minHeight();
			changed = true;
		}
		for (int guard = 0; guard < 200 && p.totalHeight() > p.site.height(); guard++) {
			changed = true;
			if (p.roof != RoofShape.FLAT && p.pitch < TowerPlan.MAX_PITCH && Roof.max(p.roofLevels()) > 0) p.pitch++;
			else if (p.height > p.minHeight()) p.height--;
			else if (p.foundation > 0) {
				p.foundation--;
				p.height = Math.max(p.minHeight(), p.height - 1);
			} else if (p.roof != RoofShape.FLAT) p.roof = RoofShape.FLAT;
			else break;
		}
		return changed;
	}
}
