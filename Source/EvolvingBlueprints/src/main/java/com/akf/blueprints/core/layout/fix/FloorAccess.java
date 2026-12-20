package com.akf.blueprints.core.layout.fix;

import com.akf.blueprints.core.layout.HousePlan;
import com.akf.blueprints.core.layout.HousePlan.Side;
import com.akf.blueprints.core.layout.HousePlan.Wing;
import com.akf.blueprints.core.shared.fix.FixRule;

/**
 * 小屋：2階以上には上がる手段がある。1階から2階は、奥の壁に沿った階段（まっすぐか折り返し。R117）が入れば階段、入らなければはしご。
 * 2階より上は、はしご（西の壁の奥の隅、階をつらぬく）。
 * 張り出しの出入口は、階段の下とはしごのはり付く壁を避けて置く。避けられない時は階段をやめてはしごにする。
 */
public final class FloorAccess implements FixRule<HousePlan> {
	@Override
	public String id() {
		return "floor_access";
	}

	@Override
	public boolean apply(HousePlan p) {
		// 折り返し（R117）を選んだ時は 折り返し → まっすぐ → はしご。まっすぐを選んだ時（前の版の設計図も）は、今までどおり まっすぐ → はしご
		p.switchback = p.stairShape == 1 && p.switchbackFit();
		p.stairs = p.switchback || p.stairsFit();
		for (Wing w : p.wings) {
			if (w.side != Side.BACK || !p.stairs || hi(p, w) >= lo(p, w)) continue;
			if (p.switchback) {
				p.switchback = false;
				p.stairs = p.stairsFit();
			}
			if (p.stairs && hi(p, w) < lo(p, w)) p.stairs = false;
		}
		boolean changed = p.floors >= 2 && !p.stairs;
		for (Wing w : p.wings) {
			int opening = Math.max(lo(p, w), Math.min(hi(p, w), w.opening));
			if (opening != w.opening) {
				w.opening = opening;
				changed = true;
			}
		}
		return changed;
	}

	/** 出入口を置ける範囲の下。左の張り出しは、1階にはしごがあれば、はしごのはり付く壁（番号 1）を避ける。 */
	private static int lo(HousePlan p, Wing w) {
		int lo = Math.max(1, w.offset + 1);
		boolean ladder = p.ladderOn(0) || w.full && p.floors >= 3; // 棟は上の階にも出入口がある（R53）
		return w.side == Side.LEFT && ladder ? Math.max(lo, 2) : lo;
	}

	/** 出入口を置ける範囲の上。奥の張り出しは、階段の下と上り口を避ける。 */
	private static int hi(HousePlan p, Wing w) {
		int hi = Math.min(p.sideLength(w.side) - 2, w.offset + w.len - 2);
		return w.side == Side.BACK && p.stairs ? Math.min(hi, p.stairWestAlong() - 1) : hi;
	}
}
