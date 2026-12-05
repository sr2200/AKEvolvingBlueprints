package com.akf.blueprints.core.layout;

import java.util.List;
import java.util.Optional;

/** 組み立ての手順の一覧。 */
public final class Layouts {
	public static final HouseLayout COTTAGE = new HouseLayout();
	public static final TowerLayout TOWER = new TowerLayout();
	public static final WellLayout WELL = new WellLayout();
	public static final FountainLayout FOUNTAIN = new FountainLayout();
	public static final StreetlampLayout STREETLAMP = new StreetlampLayout();
	public static final GazeboLayout GAZEBO = new GazeboLayout();
	public static final StallLayout STALL = new StallLayout();
	public static final WatchtowerLayout WATCHTOWER = new WatchtowerLayout();
	private static final List<LayoutBuilder> ALL = List.of(COTTAGE, TOWER, WELL, FOUNTAIN, STREETLAMP, GAZEBO, STALL, WATCHTOWER);

	private Layouts() {
	}

	public static List<LayoutBuilder> all() {
		return ALL;
	}

	/** 手順の名前から引く（知らない名前なら空。その種類は読み込まない）。 */
	public static Optional<LayoutBuilder> byId(String id) {
		return ALL.stream().filter(b -> b.id().equals(id)).findFirst();
	}
}
