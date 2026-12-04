package com.akf.blueprints.core.layout.fix;

import com.akf.blueprints.core.layout.HousePlan;
import com.akf.blueprints.core.layout.Roof;
import com.akf.blueprints.core.layout.RoofShape;
import com.akf.blueprints.core.shared.fix.FixRule;

/**
 * 小屋：敷地からはみ出さない（高さ）。屋根の傾きをゆるく → 階の高さを低く → 階を減らす → 土台を低く の順に縮める。
 * それでも入らなければ、煙突を取り、屋根を平らにする。
 */
public final class FitHeight implements FixRule<HousePlan> {
	@Override
	public String id() {
		return "fit_height";
	}

	@Override
	public boolean apply(HousePlan p) {
		boolean changed = false;
		for (int guard = 0; guard < 100; guard++) {
			if (p.totalHeight() <= p.site.height()) break;
			changed = true;
			if (p.roof != RoofShape.FLAT && p.pitch < HousePlan.MAX_PITCH && Roof.max(p.roofLevels()) > 0) p.pitch++;
			else if (p.floorHeight > HousePlan.MIN_FLOOR_HEIGHT) p.floorHeight--;
			else if (p.floors > 1) p.floors--;
			else if (p.foundation > 0) p.foundation--;
			else if (p.chimney != null) p.chimney = null;
			else if (p.roof != RoofShape.FLAT) p.roof = RoofShape.FLAT;
			else break;
		}
		return changed;
	}
}
