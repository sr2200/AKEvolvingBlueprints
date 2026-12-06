package com.akf.blueprints.core.layout.fix;

import com.akf.blueprints.core.layout.HousePlan;
import com.akf.blueprints.core.layout.HousePlan.Window;
import com.akf.blueprints.core.shared.fix.FixRule;

/**
 * 小屋：壁の奥行き（R57、design.md 2.17）。軒の出が 0 なら柱を出さない（屋根がかからないため。1 → 0、3 → 2）。
 * 出窓は、ポーチ・縁側・植え込み・植木箱・扉の前・扉の横の明かりとぶつかれば取る。窓が並んだ後（{@link WindowSpacing} の後）に当てる。
 */
public final class WallDepthFit implements FixRule<HousePlan> {
	@Override
	public String id() {
		return "wall_depth";
	}

	@Override
	public boolean apply(HousePlan p) {
		boolean changed = false;
		if (p.postsOut() && p.eavesOut() < 1) {
			p.wallDepth--;
			changed = true;
		}
		if (p.bayWindow && blocked(p)) {
			p.bayWindow = false;
			changed = true;
		}
		return changed;
	}

	/** 出窓（まわりの壁を入れて、窓の幅＋2）が、正面の物とぶつかるか。窓が無い時もぶつかるとみなす。 */
	static boolean blocked(HousePlan p) {
		Window w = p.bay();
		if (w == null) return true;
		int a0 = w.along - 1, a1 = w.end() + 1;
		if (p.windowBoxes || p.hasEngawa() || !p.planters.subSet(a0, true, a1, true).isEmpty()) return true;
		if (p.porch > 0 && overlaps(a0, a1, p.porchStart(), p.porchStart() + p.porchWidth() - 1)) return true;
		int d = p.doorAlong;
		return p.lights ? overlaps(a0, a1, d - 1, d + 1) : overlaps(a0, a1, d, d);
	}

	private static boolean overlaps(int a0, int a1, int b0, int b1) {
		return a0 <= b1 && b0 <= a1;
	}
}
