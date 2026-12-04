package com.akf.blueprints.core.layout.fix;

import com.akf.blueprints.core.layout.HousePlan;
import com.akf.blueprints.core.layout.HousePlan.Side;
import com.akf.blueprints.core.layout.HousePlan.Wing;
import com.akf.blueprints.core.shared.fix.FixRule;
import java.util.EnumSet;
import java.util.Iterator;

/**
 * 小屋：張り出しは本体とつながる。本体の壁からはみ出す張り出しは、長さを縮めて本体に寄せる。
 * 同じ側の2つ目の張り出しは取る。
 */
public final class AttachWings implements FixRule<HousePlan> {
	/** 張り出しの壁に沿った長さの最小（中に2マス。出入口を角とはしごから離せる）。 */
	public static final int MIN_LEN = 4;

	@Override
	public String id() {
		return "attach_wings";
	}

	@Override
	public boolean apply(HousePlan p) {
		boolean changed = false;
		EnumSet<Side> used = EnumSet.noneOf(Side.class);
		for (Iterator<Wing> it = p.wings.iterator(); it.hasNext(); ) {
			Wing w = it.next();
			if (!used.add(w.side)) {
				it.remove();
				changed = true;
				continue;
			}
			int side = p.sideLength(w.side);
			int len = Math.max(MIN_LEN, Math.min(side, w.len));
			int offset = Math.max(0, Math.min(side - len, w.offset));
			if (len != w.len || offset != w.offset) {
				w.len = len;
				w.offset = offset;
				changed = true;
			}
		}
		return changed;
	}
}
