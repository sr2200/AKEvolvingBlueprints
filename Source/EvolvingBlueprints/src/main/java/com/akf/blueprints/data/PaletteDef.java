package com.akf.blueprints.data;

import com.akf.blueprints.core.layout.BuildingPlan;
import com.akf.blueprints.core.layout.MaterialGenes;
import com.akf.blueprints.core.layout.MaterialLookup;
import com.akf.blueprints.core.shared.gene.KindSpec;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;

/**
 * 材料の組（{@code ak_blueprints/palette/<id>.json}、design.md 7.2）。
 *
 * @param id         材料の組の ID
 * @param biomes     最初の材料の組に選ぶバイオーム（ID か、{@code #} を付けたタグ）
 * @param priority   合う組が2つ以上の時、大きい方を選ぶ
 * @param decoration 使う飾り（無ければ {@link DecorationDef#NONE}）
 * @param roles      材料の遺伝子の名前（{@link BuildingPlan#MATERIAL_GENES}）→ 材料の候補（見た目の近い順。空でない）。
 *                   {@link BuildingPlan#MATERIAL_FALLBACK} の役割は省ける（代わりの役割の候補を使う）
 * @param group      机の一覧の列（段階12、R62）
 * @param order      列の中の順（小さい順。省くと {@link #DEFAULT_ORDER}）
 * @param weights    様式の出やすさ：種類の ID → 遺伝子 → 重み（自由に選ぶ時、種類の重みに代わる。R62）
 * @param colors     自由に選ぶ時に出してよい色の ID（空なら全部。R63）
 */
public record PaletteDef(Identifier id, List<String> biomes, int priority, DecorationDef decoration, Map<String, List<MaterialDef>> roles,
		Group group, int order, Map<String, Map<String, List<Integer>>> weights, List<String> colors) {
	/** {@code order} を省いた時の値。 */
	public static final int DEFAULT_ORDER = 1000;

	/** 机の一覧の列（{@code group}。段階12、R62）。 */
	public enum Group {
		/** バイオームの組（最初の材料の組に選ばれる）。 */
		BIOME,
		/** アジアの様式。 */
		ASIA,
		/** ヨーロッパの様式。 */
		EUROPE,
		/** そのほかの様式。 */
		OTHER;

		public String key() {
			return name().toLowerCase(Locale.ROOT);
		}

		public static Optional<Group> byKey(String key) {
			for (Group g : values()) if (g.key().equals(key)) return Optional.of(g);
			return Optional.empty();
		}
	}

	/** 段階12 より前の項目だけの組（バイオームの列・順は既定・重みと色なし）。 */
	public PaletteDef(Identifier id, List<String> biomes, int priority, DecorationDef decoration, Map<String, List<MaterialDef>> roles) {
		this(id, biomes, priority, decoration, roles, Group.BIOME, DEFAULT_ORDER, Map.of(), List.of());
	}

	public PaletteDef {
		biomes = List.copyOf(biomes);
		colors = List.copyOf(colors);
		Map<String, Map<String, List<Integer>>> w = new LinkedHashMap<>();
		weights.forEach((kind, genes) -> {
			Map<String, List<Integer>> m = new LinkedHashMap<>();
			genes.forEach((gene, list) -> {
				int sum = 0;
				for (int v : list) {
					if (v < 0) throw new IllegalArgumentException("palette " + id + ": negative weight for " + kind + " " + gene);
					sum += v;
				}
				if (list.isEmpty() || sum == 0) throw new IllegalArgumentException("palette " + id + ": all weights are 0 for " + kind + " " + gene);
				m.put(gene, List.copyOf(list));
			});
			w.put(kind, Collections.unmodifiableMap(m));
		});
		weights = Collections.unmodifiableMap(w);
		Map<String, List<MaterialDef>> copy = new LinkedHashMap<>();
		for (String role : BuildingPlan.MATERIAL_GENES) {
			List<MaterialDef> list = roles.get(role);
			if ((list == null || list.isEmpty()) && BuildingPlan.MATERIAL_FALLBACK.containsKey(role)) list = copy.get(BuildingPlan.MATERIAL_FALLBACK.get(role));
			if (list == null || list.isEmpty()) throw new IllegalArgumentException("palette " + id + " has no " + role);
			copy.put(role, List.copyOf(list));
		}
		roles = Collections.unmodifiableMap(copy);
	}

	/** 材料の遺伝子の候補の数。 */
	public int count(String role) {
		List<MaterialDef> list = roles.get(role);
		return list == null ? 0 : list.size();
	}

	/** 材料。番号が候補の外なら、いちばん近い候補（design.md 2.5）。 */
	public MaterialDef material(String role, int index) {
		List<MaterialDef> list = roles.get(role);
		if (list == null) throw new IllegalArgumentException("unknown material gene: " + role);
		return list.get(Math.max(0, Math.min(list.size() - 1, index)));
	}

	/** 直す決まり（壁と屋根が同じ材料にならない）が使う、番号 → 材料の ID。候補の外は null。 */
	public MaterialLookup lookup() {
		return (gene, index) -> {
			List<MaterialDef> list = roles.get(gene);
			return list == null || index < 0 || index >= list.size() ? null : list.get(index).id().toString();
		};
	}

	/**
	 * 材料の遺伝子の範囲を、この組の候補の数にした種類の遺伝子の一覧。様式の出やすさ（{@code weights}）があれば、その遺伝子の重みを代える
	 * （重みは自由に選ぶ時だけ効く。R62、design.md 2.17）。
	 */
	public KindSpec specFor(KindSpec kind) {
		KindSpec spec = MaterialGenes.specFor(kind, this::count);
		Map<String, List<Integer>> w = weightsFor(kind.id());
		return w.isEmpty() ? spec : spec.withWeights(w);
	}

	/** 種類（ID。名前空間を省いた書き方も合う）の様式の出やすさ。 */
	public Map<String, List<Integer>> weightsFor(String kindId) {
		Map<String, List<Integer>> exact = weights.get(kindId);
		if (exact != null) return exact;
		for (Map.Entry<String, Map<String, List<Integer>>> e : weights.entrySet()) {
			String key = e.getKey();
			if ((!key.contains(":") || !kindId.contains(":")) && path(key).equals(path(kindId))) return e.getValue();
		}
		return Map.of();
	}

	private static String path(String id) {
		int i = id.indexOf(':');
		return i < 0 ? id : id.substring(i + 1);
	}

	/** バイオームが {@code biomes} のどれかに合うか。 */
	public boolean matches(Holder<Biome> biome) {
		for (String entry : biomes) {
			if (entry.startsWith("#")) {
				Identifier tag = Identifier.tryParse(entry.substring(1));
				if (tag != null && biome.is(TagKey.create(Registries.BIOME, tag))) return true;
			} else {
				Identifier biomeId = Identifier.tryParse(entry);
				if (biomeId != null && biome.is(biomeId)) return true;
			}
		}
		return false;
	}

	public Optional<Identifier> decorationId() {
		return decoration == DecorationDef.NONE ? Optional.empty() : Optional.of(decoration.id());
	}
}
