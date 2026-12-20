package com.akf.blueprints.world;

import com.akf.blueprints.core.build.MaterialCount;
import com.akf.blueprints.core.layout.Layout;
import com.akf.blueprints.core.layout.SealedLights;
import com.akf.blueprints.core.layout.Site;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.gene.KindSpec;
import com.akf.blueprints.core.shared.grid.Rotation;
import com.akf.blueprints.data.Definitions;
import com.akf.blueprints.data.KindDef;
import com.akf.blueprints.data.PaletteDef;
import com.akf.blueprints.item.BlueprintComponent;
import com.akf.blueprints.core.layout.VillageLayout;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 設計図を組み立てた結果：種類・材料の組・直した遺伝子・組み立ての結果（向きを変える前）・ブロックへの置き換え。
 *
 * @param kind     種類
 * @param palette  材料の組（設計図の組が無ければ平原の組）
 * @param genome   種類と材料の組に合わせた遺伝子（design.md 6.1）
 * @param site     収めた敷地
 * @param layout   組み立ての結果（正面が南）
 * @param resolver ブロックへの置き換え（直した後の材料の遺伝子で作る）
 */
public record BuiltBlueprint(KindDef kind, PaletteDef palette, Genome genome, Site site, Layout layout, PaletteResolver resolver) {
	/** 覚えておく数（古いものから捨てる）。 */
	private static final int CACHE_LIMIT = 32;

	private record CacheKey(BlueprintComponent blueprint, Definitions definitions) {
	}

	private static final Map<CacheKey, Optional<BuiltBlueprint>> CACHE = new LinkedHashMap<>(64, 0.75F, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<CacheKey, Optional<BuiltBlueprint>> eldest) {
			return size() > CACHE_LIMIT;
		}
	};

	/**
	 * 組み立てた結果を、設計図と定義ごとに覚えておいて使う（印が何度も数える時、design.md 2.5）。定義を読み直すと別のものになる。
	 * サーバーとクライアントの両方から呼ばれるので、まとめて鍵をかける。
	 */
	public static Optional<BuiltBlueprint> cached(BlueprintComponent bp, Definitions defs) {
		synchronized (CACHE) {
			return CACHE.computeIfAbsent(new CacheKey(bp, defs), k -> build(k.blueprint(), k.definitions()));
		}
	}

	/** 組み立てる。種類か材料の組が1つも無ければ空。 */
	public static Optional<BuiltBlueprint> build(BlueprintComponent bp, Definitions defs) {
		Optional<KindDef> kind = defs.kind(bp.kind());
		Optional<PaletteDef> palette = defs.paletteOrFallback(bp.palette(), bp.materialPicks()); // 選んだ材料（R84）
		if (kind.isEmpty() || palette.isEmpty()) return Optional.empty();
		return Optional.of(build(kind.get(), palette.get(), bp.genes(), bp.site().width(), bp.site().depth(), bp.site().height(), bp.sample(), bp.members(), defs));
	}

	/**
	 * 組み立てる（区画図なら、中の建物の設計図 {@code members} も組み立てて並べる。R55、design.md 2.17）。
	 * 中の設計図のうち、組み立てられない物（知らない種類・区画図）は、空の枠として扱う。
	 */
	public static BuiltBlueprint build(KindDef kind, PaletteDef palette, Genome genes, int width, int depth, int height, boolean sample,
			List<BlueprintComponent> members, Definitions defs) {
		if (!(kind.builder() instanceof VillageLayout village)) return build(kind, palette, genes, width, depth, height, sample);
		KindSpec spec = palette.specFor(kind.spec());
		Genome genome = spec.normalize(genes, sample ? g -> true : com.akf.blueprints.core.layout.MaterialGenes.RARE);
		Site site = kind.clampSite(width, depth, height);
		List<Layout> layouts = new ArrayList<>();
		List<PaletteResolver> resolvers = new ArrayList<>();
		for (BlueprintComponent m : members) {
			boolean nested = defs.kind(m.kind()).map(k -> k.builder() instanceof VillageLayout).orElse(true);
			Optional<BuiltBlueprint> b = nested ? Optional.empty() : build(m, defs); // cached の中から呼ばれるので、覚えた物は使わない
			layouts.add(b.map(BuiltBlueprint::layout).orElse(null));
			resolvers.add(b.map(BuiltBlueprint::resolver).orElse(null));
		}
		Layout layout = SealedLights.apply(village.build(genome, site, palette.lookup(), layouts));
		return new BuiltBlueprint(kind, palette, genome, site, layout, new VillageResolver(palette, layout.materials(), genome, resolvers));
	}

	/** 組み立てる。遺伝子は種類と材料の組に合わせ（範囲の外の形などの値は残す。見本なら材料も残す）、敷地は種類の範囲に収める。 */
	public static BuiltBlueprint build(KindDef kind, PaletteDef palette, Genome genes, int width, int depth, int height, boolean sample) {
		KindSpec spec = palette.specFor(kind.spec());
		Genome genome = spec.normalize(genes, sample ? g -> true : com.akf.blueprints.core.layout.MaterialGenes.RARE);
		Site site = kind.clampSite(width, depth, height);
		// 閉じた空間（屋根裏など）に、敵が湧かないように明かりを足す（SealedLights）
		Layout layout = SealedLights.apply(kind.builder().build(genome, site, palette.lookup()));
		return new BuiltBlueprint(kind, palette, genome, site, layout, new PaletteResolver(palette, layout.materials(), genome));
	}

	/** 置く向きに回した組み立ての結果。 */
	public Layout rotated(Rotation rotation) {
		return layout.rotate(rotation);
	}

	/** 要る材料（多い順）。 */
	public Map<String, Integer> requiredMaterials() {
		return MaterialCount.required(layout.grid(), resolver::itemId);
	}
}
