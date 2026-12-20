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
 * 机で選んだ、壁・屋根・柱・床に使う材料（R84）と使わない材料（R89。design.md 2.23・2.26）。机と設計図に {@code material_picks} として持つ。
 * ID のまま持つ（データパックから消えた材料は、その材料だけ飛ばす）。保存の形は1つの表で、使わない材料は所の名前に
 * {@link #AVOID_PREFIX} を付けた名前に入れる（前の版は知らない名前を捨てるので、使う材料だけ残る）。
 *
 * @param picks 所（{@link #PARTS}）→ 使う材料の一式の ID（選んだ順）。選んでいない所は入れない
 * @param avoid 所 → 使わない材料の一式の ID（選んだ順）。同じ所の {@code picks} にある材料は入れない
 */
public record MaterialPicks(Map<String, List<Identifier>> picks, Map<String, List<Identifier>> avoid) {
	/** 選べる所（机のタブの順）。 */
	public static final List<String> PARTS = List.of("wall", "roof", "frame", "floor");
	/** 1つの所に選べる数の上。 */
	public static final int LIMIT = 16;
	/** 1つの所に「使わない」にできる数の上（R89）。 */
	public static final int AVOID_LIMIT = 256;
	/** 保存の形で、使わない材料の所の名前の頭（{@code avoid_wall} など。R89）。 */
	public static final String AVOID_PREFIX = "avoid_";
	public static final MaterialPicks EMPTY = new MaterialPicks(Map.of(), Map.of());
	public static final Codec<MaterialPicks> CODEC = Codec.unboundedMap(Codec.STRING, Identifier.CODEC.listOf()).xmap(MaterialPicks::fromSaved, MaterialPicks::toSaved);

	/** 所の選びでしぼる材料の遺伝子。縁取り {@code trim_mat} は屋根と柱の選びを合わせた並び。 */
	private static final Map<String, List<String>> GENE_PARTS = Map.of(
			"wall", List.of("wall"),
			"wall_mix_mat", List.of("wall"),
			"roof_mat", List.of("roof"),
			"frame", List.of("frame"),
			"floor", List.of("floor"),
			"trim_mat", List.of("roof", "frame"));

	public MaterialPicks {
		picks = clean(picks, LIMIT, Map.of());
		avoid = clean(avoid, AVOID_LIMIT, picks);
	}

	/** 使う材料だけ（R84 の形）。 */
	public MaterialPicks(Map<String, List<Identifier>> picks) {
		this(picks, Map.of());
	}

	/** 所ごとに、知らない所・null・重なりを捨て、{@code limit} までにする。{@code except} の同じ所にある材料も捨てる。 */
	private static Map<String, List<Identifier>> clean(Map<String, List<Identifier>> in, int limit, Map<String, List<Identifier>> except) {
		Map<String, List<Identifier>> out = new LinkedHashMap<>();
		if (in != null) {
			for (String part : PARTS) {
				List<Identifier> list = in.get(part);
				if (list == null) continue;
				List<Identifier> unique = new ArrayList<>(new LinkedHashSet<>(list));
				unique.removeIf(java.util.Objects::isNull);
				unique.removeAll(except.getOrDefault(part, List.of()));
				if (unique.size() > limit) unique = unique.subList(0, limit);
				if (!unique.isEmpty()) out.put(part, List.copyOf(unique));
			}
		}
		return Collections.unmodifiableMap(out);
	}

	private static MaterialPicks fromSaved(Map<String, List<Identifier>> saved) {
		Map<String, List<Identifier>> avoid = new LinkedHashMap<>();
		saved.forEach((key, list) -> {
			if (key.startsWith(AVOID_PREFIX)) avoid.put(key.substring(AVOID_PREFIX.length()), list);
		});
		return new MaterialPicks(saved, avoid);
	}

	private Map<String, List<Identifier>> toSaved() {
		if (avoid.isEmpty()) return picks;
		Map<String, List<Identifier>> out = new LinkedHashMap<>(picks);
		avoid.forEach((part, list) -> out.put(AVOID_PREFIX + part, list));
		return out;
	}

	public boolean isEmpty() {
		return picks.isEmpty() && avoid.isEmpty();
	}

	/** 1つの所の使わない材料（無ければ空。R89）。 */
	public List<Identifier> avoided(String part) {
		return avoid.getOrDefault(part, List.of());
	}

	/** 1つの所の選び（無ければ空）。 */
	public List<Identifier> get(String part) {
		return picks.getOrDefault(part, List.of());
	}

	/** 1つの所に使う材料を1つ足す・外す。{@link #LIMIT} を超えて足す時は何も変えない。足すと、使わない材料からは外れる。 */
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
		Map<String, List<Identifier>> a = new LinkedHashMap<>(avoid);
		if (add && a.containsKey(part)) {
			List<Identifier> rest = new ArrayList<>(a.get(part));
			rest.remove(material);
			a.put(part, rest);
		}
		return new MaterialPicks(m, a);
	}

	/** 1つの所に使わない材料を1つ足す・外す（R89）。{@link #AVOID_LIMIT} を超えて足す時は何も変えない。足すと、使う材料からは外れる。 */
	public MaterialPicks withAvoid(String part, Identifier material, boolean add) {
		if (!PARTS.contains(part)) return this;
		List<Identifier> list = new ArrayList<>(avoided(part));
		if (add) {
			if (list.contains(material) || list.size() >= AVOID_LIMIT) return this;
			list.add(material);
		} else if (!list.remove(material)) {
			return this;
		}
		Map<String, List<Identifier>> a = new LinkedHashMap<>(avoid);
		a.put(part, list);
		Map<String, List<Identifier>> m = new LinkedHashMap<>(picks);
		if (add && m.containsKey(part)) {
			List<Identifier> rest = new ArrayList<>(m.get(part));
			rest.remove(material);
			m.put(part, rest);
		}
		return new MaterialPicks(m, a);
	}

	/** 1つの所での材料の状態：選ばない・使う・使わない（R113）。 */
	public static final int NONE = 0, USE = 1, AVOID = 2;

	/** その所での材料の状態（{@link #NONE}・{@link #USE}・{@link #AVOID}）。 */
	public int stateOf(String part, Identifier material) {
		return get(part).contains(material) ? USE : avoided(part).contains(material) ? AVOID : NONE;
	}

	/**
	 * 1つの所の材料をまとめて同じ状態にする（範囲で選ぶ。R113）。並びの順に当て、使うが {@link #LIMIT}・
	 * 使わないが {@link #AVOID_LIMIT} になったら、残りはそのままにする。
	 */
	public MaterialPicks withState(String part, List<Identifier> materials, int state) {
		MaterialPicks p = this;
		for (Identifier id : materials) {
			p = switch (state) {
				case USE -> p.with(part, id, true);
				case AVOID -> p.withAvoid(part, id, true);
				default -> p.with(part, id, false).withAvoid(part, id, false);
			};
		}
		return p;
	}

	/** 1つの所の選び（使う・使わない）を全部外す（おまかせ）。 */
	public MaterialPicks cleared(String part) {
		if (!picks.containsKey(part) && !avoid.containsKey(part)) return this;
		Map<String, List<Identifier>> m = new LinkedHashMap<>(picks);
		m.remove(part);
		Map<String, List<Identifier>> a = new LinkedHashMap<>(avoid);
		a.remove(part);
		return new MaterialPicks(m, a);
	}

	/** 選べる材料か（板ガラスのある物＝ガラスは出さない）。 */
	public static boolean pickable(MaterialDef material) {
		return material.get(MaterialDef.Shape.PANE).isEmpty();
	}

	/** 材料の遺伝子 → 選んだ材料。知らない ID・選べない材料は飛ばし、何も残らない遺伝子は入れない。 */
	public Map<String, List<MaterialDef>> resolve(Map<Identifier, MaterialDef> materials) {
		return resolve(picks, materials);
	}

	/** 材料の遺伝子 → 使わない材料（R89）。縁取りは屋根と柱の使わない材料を合わせる。 */
	public Map<String, List<MaterialDef>> resolveAvoid(Map<Identifier, MaterialDef> materials) {
		return resolve(avoid, materials);
	}

	private static Map<String, List<MaterialDef>> resolve(Map<String, List<Identifier>> chosen, Map<Identifier, MaterialDef> materials) {
		if (chosen.isEmpty()) return Map.of();
		Map<String, List<MaterialDef>> out = new LinkedHashMap<>();
		GENE_PARTS.forEach((gene, parts) -> {
			Set<MaterialDef> list = new LinkedHashSet<>();
			for (String part : parts) {
				for (Identifier id : chosen.getOrDefault(part, List.of())) {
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
		return isEmpty() ? palette : palette.picked(resolve(materials), resolveAvoid(materials));
	}
}
