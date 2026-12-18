package com.akf.blueprints.core.layout.fix;

import com.akf.blueprints.core.layout.HousePlan;
import com.akf.blueprints.core.layout.HousePlan.Side;
import com.akf.blueprints.core.layout.HousePlan.Wing;
import com.akf.blueprints.core.layout.RoofShape;
import com.akf.blueprints.core.shared.fix.FixRule;

/**
 * 小屋：敷地からはみ出さない（横）。はみ出す向きで、くっつけた塔 → 出した柱（R57）→ 妻側の出（R95）→ 軒 → ポーチ → 縁側 → 正面の飾り → 張り出し → 煙突 → 土台（踏み段）→ 本体 の順に縮める。
 * 塔は小さく → 取る。庭に置く物は、本体が入った後に、本体を反対の側へ寄せる → 小さく → 取る（R51、design.md 2.16）。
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
			if (p.frontWing() != null) {
				// 扉が正面の棟の正面か（Q69）で、正面の余りが変わる。棟は縮んだ本体に収めてから見る
				AttachWings.clamp(p, p.frontWing());
				p.updateDoor();
			}
			boolean wide = p.totalWidth() > p.site.width();
			boolean deep = p.totalDepth() > p.site.depth();
			if (!wide && !deep) break;
			changed = true;
			if (wide && p.tower()) {
				if (p.attachSize > 0) p.attachSize--;
				else p.removeAttachment();
			} else if (p.postsOut() && p.eaves > 0 && !p.flatRoof()) p.wallDepth--; // 軒を縮めると柱は出せない（R57）
			else if (p.gableOut() > p.eavesOut()) p.gableEaves = 0; // 妻側の出を軒と同じに（R95）
			else if (lowerReach(p, wide, deep)) continue; // 張り出しの出を 1 つ下げる（R99・Q70）
			else if (p.eaves > 0 && !p.flatRoof()) p.eaves--;
			else if (deep && p.porch > 0) p.porch--;
			else if (deep && p.hasEngawa()) p.engawa = false;
			else if (deep && p.frontDecor()) clearFrontDecor(p);
			else if (shrinkWing(p, wide, deep)) continue;
			else if (wide && (p.chimney == Side.LEFT || p.chimney == Side.RIGHT) || deep && p.chimney == Side.BACK) p.chimney = null;
			else if (deep && p.foundation > 0 && p.stepsDepth() > 0) p.foundation--;
			else if (wide && p.width > HousePlan.MIN_BODY) p.width--;
			else if (deep && p.depth > HousePlan.MIN_BODY) p.depth--;
			else break;
		}
		if (p.yard()) changed |= fitYard(p);
		return changed;
	}

	/** 庭に置く物を敷地の角に入れる：本体と1マス空ける。入らなければ、本体を寄せる → 小さく → 取る。何か変えたら true。 */
	static boolean fitYard(HousePlan p) {
		boolean changed = false;
		for (int guard = 0; guard < 10; guard++) {
			int[] b = p.yardBox();
			if (b != null && place(p, b[2] - b[0] + 1, b[3] - b[1] + 1)) return changed || moved(p);
			changed = true;
			if (p.attachSize > 0) p.attachSize--;
			else {
				p.removeAttachment();
				break;
			}
		}
		return changed;
	}

	/** 本体が真ん中から動いたか。 */
	private static boolean moved(HousePlan p) {
		return p.extentMinX != Integer.MIN_VALUE && p.x0() - p.leftExtent() != (p.site.width() - p.totalWidth()) / 2
				|| p.extentMinZ != Integer.MIN_VALUE && p.z0() - p.backExtent() != (p.site.depth() - p.totalDepth()) / 2;
	}

	/**
	 * 大きさ {@code fw}×{@code fd} の物を角に置き、本体のまわり（{@link HousePlan#totalWidth()} の箱）との間を1マス空けられるか。
	 * 置けるなら、本体の寄せる範囲を決める（動く数の少ない向きで分ける）。
	 */
	private static boolean place(HousePlan p, int fw, int fd) {
		int w = p.site.width(), d = p.site.depth(), tw = p.totalWidth(), td = p.totalDepth();
		if (fw > w || fd > d) return false;
		int cx = (w - tw) / 2, cz = (d - td) / 2;
		// 横で分ける：本体のまわりを [lo, hi] に収める
		int xLo = p.attachLeft() ? fw + 1 : 0, xHi = p.attachLeft() ? w - 1 : w - fw - 2;
		int zLo = p.attachFront() ? 0 : fd + 1, zHi = p.attachFront() ? d - fd - 2 : d - 1;
		boolean byX = xHi - xLo + 1 >= tw, byZ = zHi - zLo + 1 >= td;
		if (!byX && !byZ) return false;
		int moveX = byX ? Math.max(0, xLo - cx) + Math.max(0, cx + tw - 1 - xHi) : Integer.MAX_VALUE;
		int moveZ = byZ ? Math.max(0, zLo - cz) + Math.max(0, cz + td - 1 - zHi) : Integer.MAX_VALUE;
		if (moveX <= moveZ) {
			p.extentMinX = xLo;
			p.extentMaxX = xHi;
		} else {
			p.extentMinZ = zLo;
			p.extentMaxZ = zHi;
		}
		return true;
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
			if (onAxis(w, wide, deep) && (pick == null || w.ext > pick.ext)) pick = w;
		}
		if (pick == null) return false;
		if (pick.ext > HousePlan.MIN_WING_EXT) pick.ext--;
		else p.wings.remove(pick);
		return true;
	}

	/** はみ出す向きの張り出しのうち、出の遺伝子（R99）が 1 以上で出のいちばん大きいものの出を、1 つ下の値にする。 */
	private static boolean lowerReach(HousePlan p, boolean wide, boolean deep) {
		Wing pick = null;
		for (Wing w : p.wings) {
			if (w.reach > 0 && onAxis(w, wide, deep) && (pick == null || w.ext > pick.ext)) pick = w;
		}
		if (pick == null) return false;
		pick.reach--;
		pick.ext = Math.min(pick.ext, p.reachExt(pick));
		return true;
	}

	private static boolean onAxis(Wing w, boolean wide, boolean deep) {
		return w.side == Side.BACK || w.side == Side.FRONT ? deep : wide;
	}
}
