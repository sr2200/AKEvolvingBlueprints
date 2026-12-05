package com.akf.blueprints.data;

import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.gene.KindSpec;
import com.akf.blueprints.item.BlueprintComponent;
import com.google.gson.JsonElement;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import net.minecraft.resources.Identifier;

/**
 * 見本の設計図（{@code ak_blueprints/sample/<id>.json}、design.md 2.9・7.4、R23）。遺伝子は範囲の外の値も書ける（組み立ての手順が
 * 受け付ける範囲まで。机の範囲より広い）。書かない遺伝子は種類の既定の値になる。
 *
 * @param id      ID
 * @param kind    種類の ID
 * @param palette 材料の組の ID
 * @param name    名前の翻訳キー（設計図の名前に、そのまま入れる。見本の設計図は名前を翻訳キーとして出す）
 * @param genes   遺伝子（名前 → 値）
 * @param site    敷地の大きさ
 * @param weight  宝箱で選ばれる重み（1 以上）
 */
public record SampleDef(Identifier id, Identifier kind, Identifier palette, String name, Map<String, Integer> genes, BlueprintComponent.SiteSize site,
		int weight) {
	private record Json(Identifier kind, Identifier palette, String name, Map<String, Integer> genes, BlueprintComponent.SiteSize site, int weight) {
		static final Codec<Json> CODEC = RecordCodecBuilder.create(i -> i.group(
				Identifier.CODEC.fieldOf("kind").forGetter(Json::kind),
				Identifier.CODEC.fieldOf("palette").forGetter(Json::palette),
				Codec.STRING.fieldOf("name").forGetter(Json::name),
				Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("genes", Map.of()).forGetter(Json::genes),
				BlueprintComponent.SiteSize.CODEC.fieldOf("site").forGetter(Json::site),
				Codec.INT.optionalFieldOf("weight", 1).forGetter(Json::weight)
		).apply(i, Json::new));
	}

	public SampleDef {
		genes = Map.copyOf(new TreeMap<>(genes));
		weight = Math.max(1, weight);
	}

	/** JSON から読む。読めなければ、訳を入れた例外。 */
	public static SampleDef parse(Identifier id, JsonElement json) {
		Json j = Json.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow(IllegalArgumentException::new);
		return new SampleDef(id, j.kind(), j.palette(), j.name(), j.genes(), j.site(), j.weight());
	}

	/**
	 * 設計図にする。種類が無ければ空。材料の組が無ければ平原の組。遺伝子は種類の既定の値に、書いた値を重ねる（種類に無い遺伝子は捨てる。
	 * 範囲は収めない）。
	 */
	public Optional<BlueprintComponent> toBlueprint(Definitions defs) {
		Optional<KindDef> k = defs.kind(kind);
		Optional<PaletteDef> p = defs.paletteOrFallback(palette);
		if (k.isEmpty() || p.isEmpty()) return Optional.empty();
		KindSpec spec = p.get().specFor(k.get().spec());
		Map<String, Integer> values = new TreeMap<>(spec.defaults().values());
		genes.forEach((name, value) -> {
			if (spec.gene(name).isPresent()) values.put(name, value);
		});
		return Optional.of(new BlueprintComponent(BlueprintComponent.DATA_VERSION, k.get().id(), p.get().id(), Genome.of(values), site, name,
				Optional.empty(), 0, List.of(), true));
	}
}
