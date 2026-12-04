package com.akf.blueprints.core.layout.fix;

import com.akf.blueprints.core.layout.HousePlan;
import com.akf.blueprints.core.layout.HousePlan.Wing;
import com.akf.blueprints.core.shared.fix.FixRule;

/** 小屋：煙突は張り出しとぶつからない。ぶつかれば壁の反対のはしへ動かし、そこもだめなら取る。 */
public final class ChimneyClear implements FixRule<HousePlan> {
	@Override
	public String id() {
		return "chimney_clear";
	}

	@Override
	public boolean apply(HousePlan p) {
		if (p.chimney == null || free(p, p.chimneyAlong)) return false;
		int len = p.sideLength(p.chimney);
		for (int a : new int[]{1, len - 2}) {
			if (free(p, a)) {
				p.chimneyAlong = a;
				return true;
			}
		}
		p.chimney = null;
		return true;
	}

	private static boolean free(HousePlan p, int along) {
		for (Wing w : p.wings) {
			if (w.side == p.chimney && along >= w.offset && along < w.offset + w.len) return false;
		}
		return true;
	}
}
