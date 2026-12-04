package com.akf.blueprints.core.layout.fix;

import com.akf.blueprints.core.layout.HousePlan;
import com.akf.blueprints.core.layout.HousePlan.Wall;
import com.akf.blueprints.core.layout.HousePlan.Window;
import com.akf.blueprints.core.layout.HousePlan.Wing;
import com.akf.blueprints.core.shared.fix.FixRule;
import java.util.Iterator;

/**
 * 小屋：窓は角・扉・張り出し・煙突・はしごの壁に重ならない。重なる窓は 1〜2 マスずらし、ずらせなければ取る。
 */
public final class WindowsAvoid implements FixRule<HousePlan> {
	private static final int[] SHIFTS = {1, -1, 2, -2};

	@Override
	public String id() {
		return "windows_avoid";
	}

	@Override
	public boolean apply(HousePlan p) {
		boolean changed = false;
		for (Iterator<Window> it = p.windows.iterator(); it.hasNext(); ) {
			Window w = it.next();
			if (!blocked(p, w, w.along)) continue;
			changed = true;
			int moved = -1;
			for (int s : SHIFTS) {
				int a = w.along + s;
				if (!blocked(p, w, a) && spaced(p, w, a)) {
					moved = a;
					break;
				}
			}
			if (moved >= 0) w.along = moved;
			else it.remove();
		}
		return changed;
	}

	/** {@code along} に置いた窓 {@code w} が、角・扉・張り出し・煙突・はしごに重なるか。 */
	static boolean blocked(HousePlan p, Window w, int along) {
		int end = along + w.width - 1;
		if (along < 1 || end > p.wallLength(w.wall) - 2) return true;
		if (w.wall == Wall.FRONT && w.floor == 0 && p.doorAlong >= along && p.doorAlong <= end) return true;
		for (Wing wing : p.wings) {
			if (HousePlan.wallOf(wing.side) == w.wall && end >= wing.offset && along <= wing.offset + wing.len - 1) return true;
		}
		if (p.chimney != null && HousePlan.wallOf(p.chimney) == w.wall && p.chimneyAlong >= along && p.chimneyAlong <= end) return true;
		return w.wall == Wall.LEFT && p.ladderOn(w.floor) && along <= 1;
	}

	/** {@code along} に置いた窓 {@code w} と、同じ壁・同じ階のほかの窓との間が1マス以上あるか。 */
	static boolean spaced(HousePlan p, Window w, int along) {
		int end = along + w.width - 1;
		for (Window o : p.windows) {
			if (o == w || o.wall != w.wall || o.floor != w.floor) continue;
			if (o.along <= end + 1 && o.end() >= along - 1) return false;
		}
		return true;
	}
}
