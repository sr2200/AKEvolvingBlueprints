package com.akf.blueprints.data;

import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.Identifier;

/**
 * 机で選んだ、壁・屋根・柱・床に使う材料（R84、design.md 2.23）。机と設計図に {@code material_picks} として持つ。
 * ID のまま持つ（データパックから消えた材料は、その材料だけ飛ばす）。
 *
 * @param picks 所（{@link #PARTS}）→ 材料の一式の ID（選んだ順）。選んでいない所は入れない
 */
public record MaterialPicks(Map<String, List<Identifier>> picks) {
	/** 選べる所（机のタブの順）。 */
	public static final List<String> PARTS = List.of("wall", "roof", "frame", "floor");
	/** 1つの所に選べる数の上。 */
	public static final int LIMIT = 16;
	public static final MaterialPicks EMPTY = new MaterialPicks(Map.of());
	public static final Codec<MaterialPicks> CODEC = Codec.unboundedMap(Codec.STRING, Identifier.CODEC.listOf()).xmap(MaterialPicks::new, MaterialPicks::picks);

	/** 所の選びでしぼる材料の遺伝子。縁取り {@code trim_mat} は屋根と柱の選びを合わせた並び。 */
	private static final Map<String, List<String>> GENE_PARTS = Map.of(
			"wall", List.of("wall"),
			"wall_mix_mat", List.of("wall"),
			"roof_mat", List.of("roof"),
			"frame", List.of("frame"),
			"floor", List.of("floor"),
			"trim_mat", List.of("roof", "frame"));

	public MaterialPicks {
		Map<String, List<Identifier>> out = new LinkedHashMap<>();
		if (picks != null) {
			for (String part : PARTS) {
				List<Identifier> list = picks.get(part);
				if (list == null) continue;
				List<Identifier> unique = new ArrayList<>(new LinkedHashSet<>(list));
				unique.removeIf(java.util.Objects::isNull);
				if (unique.size() > LIMIT) unique = unique.subList(0, LIMIT);
				if (!unique.isEmpty()) out.put(part, List.copyOf(unique));
			}
		}
		picks = Collections.unmodifiableMap(out);
	}

	public boolean isEmpty() {
		return picks.isEmpty();
	}

	/** 1つの所の選び（無ければ空）。 */
	public List<Identifier> get(String part) {
		return picks.getOrDefault(part, List.of());
	}

	/** 1つの所に材料を1つ足す・外す。{@link #LIMIT} を超えて足す時は何も変えない。 */
	public MaterialPicks with(String part, Identifier material, boolean add) {
		if (!PARTS.contains(part)) return this;
		List<Identifier> list = new ArrayList<>(get(part));
		if (add) {
			if (list.contains(material) || list.size() >= LIMIT) return this;
			list.add(material);
		} else if (!list.remove(material)) {
			return this;
		}
		Map<String, List<Identifier>> m = new LinkedHashMap<>(picks);
		m.put(part, list);
		return new MaterialPicks(m);
	}

	/** 1つの所の選びを全部外す（おまかせ）。 */
	public MaterialPicks cleared(String part) {
		if (!picks.containsKey(part)) return this;
		Map<String, List<Identifier>> m = new LinkedHashMap<>(picks);
		m.remove(part);
		return new MaterialPicks(m);
	}

	/** 選べる材料か（板ガラスのある物＝ガラスは出さない）。 */
	public static boolean pickable(MaterialDef material) {
		return material.get(MaterialDef.Shape.PANE).isEmpty();
	}

	/** 材料の遺伝子 → 選んだ材料。知らない ID・選べない材料は飛ばし、何も残らない遺伝子は入れない。 */
	public Map<String, List<MaterialDef>> resolve(Map<Identifier, MaterialDef> materials) {
		if (picks.isEmpty()) return Map.of();
		Map<String, List<MaterialDef>> out = new LinkedHashMap<>();
		GENE_PARTS.forEach((gene, parts) -> {
			Set<MaterialDef> list = new LinkedHashSet<>();
			for (String part : parts) {
				for (Identifier id : get(part)) {
					MaterialDef m = materials.get(id);
					if (m != null && pickable(m)) list.add(m);
				}
			}
			if (!list.isEmpty()) out.put(gene, List.copyOf(list));
		});
		return out;
	}

	/** 選びを当てた材料の組（何も選んでいなければそのまま）。 */
	public PaletteDef applyTo(PaletteDef palette, Map<Identifier, MaterialDef> materials) {
		return isEmpty() ? palette : palette.picked(resolve(materials));
	}
}
