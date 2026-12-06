package com.akf.blueprints.core.layout;

import com.akf.blueprints.core.shared.fix.Checker;
import com.akf.blueprints.core.shared.fix.check.Contained;
import com.akf.blueprints.core.shared.fix.check.Covered;
import com.akf.blueprints.core.shared.fix.check.InBounds;
import com.akf.blueprints.core.shared.fix.check.Reachable;
import com.akf.blueprints.core.shared.fix.check.Supported;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import java.util.List;

/** 建物の確かめ（design.md 2.4）：敷地・浮き・歩ける・屋根・水（段階11）を、建物向けの数で使う。 */
public final class BuildingChecks {
	/** 歩く時に要る高さ。 */
	public static final int CLEARANCE = 2;
	/** 一度に下りられる高さ。 */
	public static final int MAX_DROP = 3;

	private BuildingChecks() {
	}

	public static Checker<RoleGrid> of(Layout layout) {
		return new Checker<>(List.of(
				new InBounds(),
				new Supported(0, r -> r == BuildingRole.KEEP),
				new Reachable(layout.start(), layout.rooms(), CLEARANCE, MAX_DROP),
				new Covered(layout.inside(), r -> r == BuildingRole.KEEP),
				new Contained(r -> r == BuildingRole.WATER)));
	}

	/** 小屋の形（直した後の {@link HousePlan}）の確かめ：窓の列（R43）。 */
	public static Checker<HousePlan> house() {
		return new Checker<>(List.of(new WindowColumns()));
	}
}
