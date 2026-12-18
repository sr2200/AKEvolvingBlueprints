package com.akf.blueprints.core.layout.fix;

import com.akf.blueprints.core.layout.HousePlan;
import com.akf.blueprints.core.layout.HousePlan.Side;
import com.akf.blueprints.core.layout.HousePlan.Wing;
import com.akf.blueprints.core.shared.fix.FixRule;

/**
 * 小屋：張り出しの形（R98・R101・R102、design.md 2.28）。
 * 正面の張り出しは棟にする（1階だけはポーチと重なる）。正面の棟があれば、2階の張り出し・縁側をやめる。
 * 1階低い棟は本体が2階以上の時だけ（1階建てなら 1階だけ）。1階高い棟は4階まで、くっつけた塔のある家ではしない（Q72）。
 * 角に寄せた張り出しが、くっつけた塔の角にあれば真ん中に戻す。
 */
public final class WingForm implements FixRule<HousePlan> {
	@Override
	public String id() {
		return "wing_form";
	}

	@Override
	public boolean apply(HousePlan p) {
		boolean changed = false;
		for (Wing w : p.wings) changed |= fixHeight(p, w);
		for (Wing w : p.wings) {
			if (w.pos != 0 && p.tower() && towerCorner(p, w)) {
				w.pos = 0;
				p.placeWing(w);
				changed = true;
			}
		}
		if (p.frontWing() != null) {
			if (p.jetty != 0) {
				p.jetty = 0;
				changed = true;
			}
			if (p.engawa) {
				p.engawa = false;
				changed = true;
			}
		}
		return changed;
	}

	/** 張り出しの高さを、本体の階の数と塔に合わせる。変えたら true。 */
	static boolean fixHeight(HousePlan p, Wing w) {
		int h = w.height;
		if (h == 2 && p.floors < 2) h = 0;
		if (h == 3 && (p.floors >= 4 || p.tower())) h = 1;
		if (w.side == Side.FRONT && h == 0) h = 1;
		if (h == w.height) return false;
		w.setHeight(h);
		return true;
	}

	/** 角に寄せた張り出しが、くっつけた塔のある角か。 */
	private static boolean towerCorner(HousePlan p, Wing w) {
		boolean left = p.attachLeft(), front = p.attachFront();
		return switch (w.side) {
			case LEFT -> left && (w.pos == 1) == front;
			case RIGHT -> !left && (w.pos == 1) == front;
			case BACK -> !front && (w.pos == 1) == left;
			case FRONT -> front && (w.pos == 1) == left;
		};
	}
}
