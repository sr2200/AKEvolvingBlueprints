package com.akf.blueprints.core.layout.fix;

import com.akf.blueprints.core.layout.HousePlan;
import com.akf.blueprints.core.layout.Roof;
import com.akf.blueprints.core.layout.RoofShape;
import com.akf.blueprints.core.shared.fix.FixRule;

/**
 * 小屋：敷地からはみ出さない（高さ）。急な屋根を 1 に戻す・屋根の付け根を下げる（R93・R97）→ 屋根の傾きをゆるく → 階の高さを低く
 * → 階を減らす → 土台を低く → 屋根の高さに上限を付ける（R94）の順に縮める。上限は、前の版の設計図の形を変えないよう、階を減らした後にする。
 * それでも入らなければ、煙突を取り、屋根を平らにする。
 * 本体が入った後、くっつけた塔が入らなければ、塔を低く → 取る（R51、design.md 2.16）。
 */
public final class FitHeight implements FixRule<HousePlan> {
	@Override
	public String id() {
		return "fit_height";
	}

	@Override
	public boolean apply(HousePlan p) {
		boolean changed = false;
		for (int guard = 0; guard < 100; guard++) {
			if (p.houseHeight() <= p.site.height()) break;
			changed = true;
			if (tallWing(p)) continue; // 1階高い棟を本体と同じに（R102・Q72）
			if (!p.flatRoof() && p.pitch == 0) p.pitch = 1;
			else if (p.kneeOut() > 0) p.kneeWall--;
			else if (p.roof != RoofShape.FLAT && p.pitch < HousePlan.MAX_PITCH && Roof.max(p.roofLevels()) > 0) p.pitch++;
			else if (p.floorHeight > HousePlan.MIN_FLOOR_HEIGHT) p.floorHeight--;
			else if (p.floors > 1) p.floors--;
			else if (p.foundation > 0) p.foundation--;
			else if (p.capToFit && p.capsRoof() && p.roofCap < 2 && Roof.max(p.mergedRoof()) > 1) p.roofCap++;
			else if (p.chimney != null) p.chimney = null;
			else if (p.roof != RoofShape.FLAT) p.roof = RoofShape.FLAT;
			else break;
		}
		while (p.tower() && p.totalHeight() > p.site.height()) {
			changed = true;
			if (p.attachHeight > 0) p.attachHeight--;
			else p.removeAttachment();
		}
		return changed;
	}

	/** 1階高い棟があれば、本体と同じ高さにする。 */
	private static boolean tallWing(HousePlan p) {
		for (HousePlan.Wing w : p.wings) {
			if (w.height == 3) {
				w.setHeight(1);
				return true;
			}
		}
		return false;
	}
}
