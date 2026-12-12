package com.akf.blueprints.core.layout.fix;

import com.akf.blueprints.core.layout.HousePlan;
import com.akf.blueprints.core.layout.HousePlan.Wall;
import com.akf.blueprints.core.layout.HousePlan.Window;
import com.akf.blueprints.core.layout.HousePlan.Wing;
import com.akf.blueprints.core.shared.fix.FixRule;
import java.util.ArrayList;
import java.util.List;

/**
 * 小屋：窓は角・扉・張り出し・煙突・はしご・くっつけた塔の壁に重ならない（R43、design.md 2.15。塔は R51、2.16）。
 * 扉はすぐ横（左右1マス）にも窓を置かない（2026-12-12）。
 * 窓は列（同じ壁・同じ {@code along}）ごとに見る。列の中の1つでもふさがれたら、列の全部を同じだけ 1〜2 マスずらす。
 * ずらせなければ、ふさがれた階の窓だけ取る（その壁のその階の窓が無くなる時は、先に 3 マスまでずらしてみる）。
 */
public final class WindowsAvoid implements FixRule<HousePlan> {
	private static final int[] SHIFTS = {1, -1, 2, -2};
	private static final int[] FAR_SHIFTS = {3, -3};

	@Override
	public String id() {
		return "windows_avoid";
	}

	@Override
	public boolean apply(HousePlan p) {
		boolean changed = false;
		for (List<Window> column : columns(p.windows)) {
			List<Window> blockedOnes = new ArrayList<>();
			for (Window w : column) if (blocked(p, w, w.along)) blockedOnes.add(w);
			if (blockedOnes.isEmpty()) continue;
			changed = true;
			if (shift(p, column, SHIFTS)) continue;
			boolean emptiesAWall = blockedOnes.stream().anyMatch(w -> onlyWindowOn(p, w));
			if (emptiesAWall && shift(p, column, FAR_SHIFTS)) continue;
			p.windows.removeAll(blockedOnes);
		}
		return changed;
	}

	/** 窓を列（同じ壁・同じ {@code along}）に分ける。並びは最初に出た順。 */
	public static List<List<Window>> columns(List<Window> windows) {
		List<List<Window>> out = new ArrayList<>();
		for (Window w : windows) {
			List<Window> col = null;
			for (List<Window> c : out) {
				Window first = c.get(0);
				if (first.wall == w.wall && first.along == w.along) {
					col = c;
					break;
				}
			}
			if (col == null) out.add(col = new ArrayList<>());
			col.add(w);
		}
		return out;
	}

	/** 列の全部を、どの階でもふさがれず、ほかの窓と間が空く所へずらす。できたら true。 */
	private static boolean shift(HousePlan p, List<Window> column, int[] shifts) {
		int along = column.get(0).along;
		for (int s : shifts) {
			int a = along + s;
			boolean ok = true;
			for (Window w : column) {
				if (blocked(p, w, a) || !spaced(p, w, a, column)) {
					ok = false;
					break;
				}
			}
			if (ok) {
				for (Window w : column) w.along = a;
				return true;
			}
		}
		return false;
	}

	/** その壁のその階に、窓が {@code w} しか無いか。 */
	private static boolean onlyWindowOn(HousePlan p, Window w) {
		for (Window o : p.windows) if (o != w && o.wall == w.wall && o.floor == w.floor) return false;
		return true;
	}

	/** {@code along} に置いた窓 {@code w} が、角・扉（とそのすぐ横）・張り出し・煙突・はしごに重なるか。 */
	static boolean blocked(HousePlan p, Window w, int along) {
		int end = along + w.width - 1;
		if (along < 1 || end > p.wallLength(w.wall) - 2) return true;
		// the door and the cell on each side of it (a pane right beside a door looks broken)
		if (w.wall == Wall.FRONT && w.floor == 0 && p.doorAlong >= along - 1 && p.doorAlong <= end + 1) return true;
		for (Wing wing : p.wings) {
			if (HousePlan.wallOf(wing.side) == w.wall && end >= wing.offset && along <= wing.offset + wing.len - 1) return true;
		}
		if (p.chimney != null && HousePlan.wallOf(p.chimney) == w.wall && p.chimneyAlong >= along && p.chimneyAlong <= end) return true;
		if (p.tower() && w.wall == (p.attachLeft() ? Wall.LEFT : Wall.RIGHT)) {
			int[] b = p.towerBox();
			if (end >= b[1] - p.z0() && along <= b[3] - p.z0()) return true;
		}
		return w.wall == Wall.LEFT && p.ladderOn(w.floor) && along <= 1;
	}

	/** {@code along} に置いた窓 {@code w} と、同じ壁・同じ階のほかの窓（{@code skip} の中は見ない）との間が1マス以上あるか。 */
	static boolean spaced(HousePlan p, Window w, int along, List<Window> skip) {
		int end = along + w.width - 1;
		for (Window o : p.windows) {
			if (skip.contains(o) || o.wall != w.wall || o.floor != w.floor) continue;
			if (o.along <= end + 1 && o.end() >= along - 1) return false;
		}
		return true;
	}
}
