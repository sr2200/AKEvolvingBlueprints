package com.akf.blueprints.core.layout.fix;

import com.akf.blueprints.core.layout.HousePlan;
import com.akf.blueprints.core.layout.HousePlan.Side;
import com.akf.blueprints.core.layout.HousePlan.Wing;
import com.akf.blueprints.core.layout.RoofShape;
import com.akf.blueprints.core.shared.fix.FixRule;

/**
 * 小屋：敷地からはみ出さない（横）。はみ出す向きで、軒 → ポーチ → 正面の飾り → 張り出し → 煙突 → 土台（踏み段）→ 本体 の順に縮める。
 */
public final class FitSite implements FixRule<HousePlan> {
	@Override
	public String id() {
		return "fit_site";
	}

	@Override
	public boolean apply(HousePlan p) {
		boolean changed = false;
		for (int guard = 0; guard < 500; guard++) {
			boolean wide = p.totalWidth() > p.site.width();
			boolean deep = p.totalDepth() > p.site.depth();
			if (!wide && !deep) break;
			changed = true;
			if (p.eaves > 0 && p.roof != RoofShape.FLAT) p.eaves--;
			else if (deep && p.porch > 0) p.porch--;
			else if (deep && p.frontDecor()) clearFrontDecor(p);
			else if (shrinkWing(p, wide, deep)) continue;
			else if (wide && (p.chimney == Side.LEFT || p.chimney == Side.RIGHT) || deep && p.chimney == Side.BACK) p.chimney = null;
			else if (deep && p.foundation > 0 && p.stepsDepth() > 0) p.foundation--;
			else if (wide && p.width > HousePlan.MIN_BODY) p.width--;
			else if (deep && p.depth > HousePlan.MIN_BODY) p.depth--;
			else break;
		}
		return changed;
	}

	private static void clearFrontDecor(HousePlan p) {
		p.wantPlanters = false;
		p.lights = false;
		p.banner = false;
		p.windowBoxes = false;
		p.shutters = false;
	}

	/** はみ出す向きの、いちばん大きい張り出しを縮める。もう縮められなければ取る。 */
	private static boolean shrinkWing(HousePlan p, boolean wide, boolean deep) {
		Wing pick = null;
		for (Wing w : p.wings) {
			boolean onAxis = w.side == Side.BACK ? deep : wide;
			if (onAxis && (pick == null || w.ext > pick.ext)) pick = w;
		}
		if (pick == null) return false;
		if (pick.ext > HousePlan.MIN_WING_EXT) pick.ext--;
		else p.wings.remove(pick);
		return true;
	}
}
