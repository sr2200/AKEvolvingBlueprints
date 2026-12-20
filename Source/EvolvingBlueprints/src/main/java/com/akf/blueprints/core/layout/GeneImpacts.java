package com.akf.blueprints.core.layout;

import com.akf.blueprints.core.shared.gene.GeneSpec;
import java.util.Set;

/**
 * 遺伝子の名前ごとの効き目の既定（R77、design.md 2.20・Q60）。種類のデータに {@code impact} を書かなかった遺伝子に使う。
 * ここに無い遺伝子は「中」。
 */
public final class GeneImpacts {
	private GeneImpacts() {
	}

	/** 大：形・大きさ・屋根の形・壁と屋根の材料・メインの色など、遠くから見ても変わるもの。 */
	static final Set<String> LARGE = Set.of(
			"width", "depth", "floors", "plan", "wing_count", "wing1_size", "wing2_size", "wing1_pos", "wing2_pos", "wing1_height", "wing2_height",
			"roof_shape", "roof_pitch", "ridge_dir", "eaves", "ridge_offset", "attach_kind", "main_color", "wall", "roof_mat",
			"height", "girth", "size", "tier_count", "tiers", "towers", "tower_height", "tower_girth", "span", "sail_count",
			"tree_height", "trunk_size", "wheel_size", "house_count", "cap_shape", "tier_roof", "post_height", "deck_height",
			"deck_width", "wall_height", "pier_length");

	/** 小：窓台・床・ガラス・小さな飾りなど、近くで見ないと分からないもの。 */
	static final Set<String> SMALL = Set.of(
			"window_sill", "roof_trim", "floor", "glass", "accent", "wall_mix_mat", "planters", "window_boxes", "shutters",
			"lights", "banner", "banner_pattern", "detail", "gable_eaves", "wing1_side", "wing2_side", "benches", "stripes",
			// 段階27（R114〜R118）
			"floor_pattern", "inner_light", "room_theme", "partition_dir", "stair_shape", "ground_fill");

	/** 名前 {@code gene} の効き目の既定。 */
	public static int of(String gene) {
		if (LARGE.contains(gene)) return GeneSpec.IMPACT_LARGE;
		if (SMALL.contains(gene)) return GeneSpec.IMPACT_SMALL;
		return GeneSpec.IMPACT_NORMAL;
	}
}
