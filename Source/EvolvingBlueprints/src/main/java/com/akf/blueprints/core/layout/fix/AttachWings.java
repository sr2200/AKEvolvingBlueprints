package com.akf.blueprints.core.layout.fix;

import com.akf.blueprints.core.layout.HousePlan;
import com.akf.blueprints.core.layout.HousePlan.Wing;
import com.akf.blueprints.core.shared.fix.FixRule;
import java.util.ArrayList;
import java.util.List;

/**
 * 小屋：張り出しは本体とつながる。本体の壁からはみ出す張り出しは、長さを縮めて本体に寄せる（角に寄せた張り出しは角にそろえ直す。R98）。
 * 同じ側の2つ目の張り出しが1つ目と重なる（となり合うのも入れる）時は、角に寄せたものなら反対の角へ動かし、それでも重なるか真ん中なら取る。
 * 階が減った後の張り出しの高さを直し（R102）、扉が正面の棟の正面になって敷地からはみ出す時は、その棟を縮める・取る。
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
		List<Wing> kept = new ArrayList<>();
		for (Wing w : List.copyOf(p.wings)) {
			changed |= clamp(p, w);
			Wing clash = clash(kept, w);
			if (clash != null && w.pos != 0) {
				w.pos = 3 - w.pos;
				p.placeWing(w);
				changed = true;
				clash = clash(kept, w);
			}
			if (clash != null) {
				p.wings.remove(w);
				changed = true;
				continue;
			}
			kept.add(w);
			changed |= WingForm.fixHeight(p, w);
		}
		// 扉が正面の棟の正面になり、踏み段が敷地からはみ出す時（Q69）
		for (int guard = 0; guard < 20; guard++) {
			Wing fw = p.frontWing();
			if (fw == null) break;
			p.updateDoor();
			if (p.totalDepth() <= p.site.depth()) break;
			changed = true;
			if (fw.ext > HousePlan.MIN_WING_EXT) fw.ext--;
			else p.wings.remove(fw);
		}
		return changed;
	}

	/** 張り出しを本体の壁に収める（角に寄せたものは角にそろえ直す）。変えたら true。 */
	static boolean clamp(HousePlan p, Wing w) {
		int side = p.sideLength(w.side);
		int len = Math.max(MIN_LEN, Math.min(side, w.len));
		int offset = Math.max(0, Math.min(side - len, w.offset));
		if (len == w.len && offset == w.offset) return false;
		w.len = len;
		w.offset = offset;
		if (w.pos != 0) p.placeWing(w);
		return true;
	}

	/** {@code kept} の中の、{@code w} と同じ側で重なるか、となり合う張り出し（無ければ null）。 */
	private static Wing clash(List<Wing> kept, Wing w) {
		for (Wing o : kept) {
			if (o.side == w.side && w.offset <= o.offset + o.len && o.offset <= w.offset + w.len) return o;
		}
		return null;
	}
}
