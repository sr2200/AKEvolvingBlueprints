package com.akf.blueprints.core.layout.fix;

import com.akf.blueprints.core.layout.HousePlan;
import com.akf.blueprints.core.layout.HousePlan.Side;
import com.akf.blueprints.core.layout.HousePlan.Wing;
import com.akf.blueprints.core.shared.fix.FixRule;

/**
 * 小屋：くっつけた塔は、張り出し・煙突・はしご・階段とぶつからない（R51、design.md 2.16）。
 * 塔が本体の壁より長ければ小さくする。ぶつかれば、同じ側の反対の角へ → 反対の側の同じ角へ → 取る。
 * 張り出し・煙突は動かさない（前からある遺伝子の見た目を変えない）。煙突の場所が決まった後（{@link ChimneyClear} の後）に当てる。
 */
public final class AttachClear implements FixRule<HousePlan> {
	@Override
	public String id() {
		return "attach_clear";
	}

	@Override
	public boolean apply(HousePlan p) {
		if (!p.tower()) return false;
		boolean changed = false;
		while (p.towerGirth() > p.depth && p.attachSize > 0) {
			p.attachSize--;
			changed = true;
		}
		if (p.towerGirth() > p.depth) {
			p.removeAttachment();
			return true;
		}
		if (free(p)) return changed;
		int place = p.attachPlace;
		for (int t : new int[] {place ^ 2, place ^ 1}) {
			p.attachPlace = t;
			if (free(p) && p.totalWidth() <= p.site.width()) return true;
		}
		p.attachPlace = place;
		p.removeAttachment();
		return true;
	}

	/** 今の場所の塔が、ほかの物とぶつからないか。 */
	static boolean free(HousePlan p) {
		Side side = p.attachLeft() ? Side.LEFT : Side.RIGHT;
		int[] b = p.towerBox();
		int lo = b[1] - p.z0(), hi = b[3] - p.z0(), door = (lo + hi) / 2;
		for (Wing w : p.wings) {
			if (w.side == side && w.offset <= hi && w.offset + w.len - 1 >= lo) return false;
		}
		if (p.chimney == side && p.chimneyAlong >= lo && p.chimneyAlong <= hi) return false;
		// 出入口の内側：西の壁の奥のはしご・奥の壁に沿った階段の上り口
		if (door == 1 && side == Side.LEFT && p.ladderOn(0)) return false;
		return door != 1 || side != Side.RIGHT || !p.stairs;
	}
}
