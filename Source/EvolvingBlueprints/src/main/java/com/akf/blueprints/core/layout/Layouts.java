package com.akf.blueprints.core.layout;

import java.util.List;
import java.util.Optional;

/** 組み立ての手順の一覧。 */
public final class Layouts {
	public static final HouseLayout COTTAGE = new HouseLayout();
	public static final TowerLayout TOWER = new TowerLayout();
	private static final List<LayoutBuilder> ALL = List.of(COTTAGE, TOWER);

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
