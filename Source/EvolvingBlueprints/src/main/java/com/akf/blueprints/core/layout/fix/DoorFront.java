package com.akf.blueprints.core.layout.fix;

import com.akf.blueprints.core.layout.HousePlan;
import com.akf.blueprints.core.shared.fix.FixRule;

/**
 * 小屋：扉は1階の正面、角にしない。扉の前1マスは空ける：扉の前とポーチの上の植え込みを取る。
 * （扉の前のマスは、組み立ての最後にも空気にする。）
 */
public final class DoorFront implements FixRule<HousePlan> {
	@Override
	public String id() {
		return "door_front";
	}

	@Override
	public boolean apply(HousePlan p) {
		int before = p.doorAlong;
		p.updateDoor();
		boolean changed = before != p.doorAlong;
		changed |= p.planters.remove(p.doorAlong);
		if (p.porch > 0) {
			int a0 = p.porchStart();
			changed |= p.planters.removeIf(a -> a >= a0 && a < a0 + p.porchWidth());
		}
		return changed;
	}
}
