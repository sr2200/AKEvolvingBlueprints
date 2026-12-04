package com.akf.blueprints.core.layout;

import com.akf.blueprints.core.shared.grid.Pos;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import com.akf.blueprints.core.shared.grid.Rotation;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * 組み立ての結果。
 *
 * @param grid      役割の格子（大きさは敷地と同じ）
 * @param start     扉の前（歩けるかの確かめの出発点）
 * @param rooms     部屋ごとの、床の上の位置（歩けるかの確かめの行き先。屋上も入る）
 * @param inside    中の空気の位置（屋根の確かめに使う。屋上は入れない）
 * @param materials 直した後の材料の遺伝子（材料の名前 → 番号）
 * @param fixes     当てて何かを変えた直す決まりの名前
 */
public record Layout(RoleGrid grid, Pos start, List<List<Pos>> rooms, List<Pos> inside, Map<String, Integer> materials, List<String> fixes) {
	public Layout {
		rooms = rooms.stream().map(List::copyOf).toList();
		inside = List.copyOf(inside);
		materials = Collections.unmodifiableSortedMap(new TreeMap<>(materials));
		fixes = List.copyOf(fixes);
	}

	/** 上から見て回した結果（設計図を置く向き）。 */
	public Layout rotate(Rotation rotation) {
		int w = grid.width(), d = grid.depth();
		List<List<Pos>> rs = rooms.stream().map(r -> r.stream().map(p -> rotation.apply(p, w, d)).toList()).toList();
		List<Pos> in = inside.stream().map(p -> rotation.apply(p, w, d)).toList();
		return new Layout(grid.rotated(rotation), rotation.apply(start, w, d), rs, in, materials, fixes);
	}
}
