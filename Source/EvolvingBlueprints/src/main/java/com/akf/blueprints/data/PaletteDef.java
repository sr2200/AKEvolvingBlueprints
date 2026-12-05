package com.akf.blueprints.data;

import com.akf.blueprints.core.layout.BuildingPlan;
import com.akf.blueprints.core.layout.MaterialGenes;
import com.akf.blueprints.core.layout.MaterialLookup;
import com.akf.blueprints.core.shared.gene.KindSpec;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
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
 */
public record PaletteDef(Identifier id, List<String> biomes, int priority, DecorationDef decoration, Map<String, List<MaterialDef>> roles) {
	public PaletteDef {
		biomes = List.copyOf(biomes);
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

	/** 材料の遺伝子の範囲を、この組の候補の数にした種類の遺伝子の一覧。 */
	public KindSpec specFor(KindSpec kind) {
		return MaterialGenes.specFor(kind, this::count);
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
