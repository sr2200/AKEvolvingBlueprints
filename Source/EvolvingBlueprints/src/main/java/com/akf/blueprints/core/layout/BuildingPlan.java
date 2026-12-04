package com.akf.blueprints.core.layout;

import com.akf.blueprints.core.shared.gene.Genome;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** 組み立ての途中の、数で表した建物（小屋・塔の共通）。直す決まりはこれを変える。 */
public abstract class BuildingPlan {
	/** 材料の遺伝子の名前（材料の組の役割）。 */
	public static final List<String> MATERIAL_GENES = List.of("wall", "frame", "roof_mat", "floor", "glass", "accent");

	public final Site site;
	public final MaterialLookup lookup;
	/** 材料の遺伝子（名前 → 番号）。 */
	public final Map<String, Integer> materials = new TreeMap<>();
	/** 土台の高さ。 */
	public int foundation;

	protected BuildingPlan(Genome genome, Site site, MaterialLookup lookup) {
		this.site = site;
		this.lookup = lookup;
		for (String m : MATERIAL_GENES) materials.put(m, Math.max(0, genome.get(m, 0)));
	}

	protected static int gene(Genome g, String name, int fallback, int min, int max) {
		return Math.max(min, Math.min(max, g.get(name, fallback)));
	}
}
