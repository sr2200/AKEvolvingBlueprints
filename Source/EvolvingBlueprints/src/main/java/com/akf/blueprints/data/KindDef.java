package com.akf.blueprints.data;

import com.akf.blueprints.core.layout.LayoutBuilder;
import com.akf.blueprints.core.layout.Site;
import com.akf.blueprints.core.layout.SiteFit;
import com.akf.blueprints.core.shared.gene.KindSpec;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.resources.Identifier;

/**
 * 種類（{@code ak_blueprints/kind/<id>.json}、design.md 7.1）。
 *
 * @param id          種類の ID（{@link KindSpec#id()} はこの文字）
 * @param builder     組み立ての手順（{@code layout}）
 * @param spec        遺伝子の一覧。材料の遺伝子の範囲は仮（0〜0）で、材料の組と合わせて使う（{@link PaletteDef#specFor}）
 * @param defaultSite 敷地の上限の既定の値（{@code maxSite} に収めてある）
 * @param maxSite     敷地の上限の最大（Mod 全体の最大 {@link Site#MAX_SIDE}・{@link Site#MAX_HEIGHT} に収めてある）
 * @param siteFits    遺伝子の名前 → 範囲の上を敷地に合わせる決まり（{@code fit_site}）
 */
public record KindDef(Identifier id, LayoutBuilder builder, KindSpec spec, Site defaultSite, Site maxSite, Map<String, SiteFit> siteFits) {
	public KindDef {
		siteFits = Map.copyOf(siteFits);
	}

	/**
	 * 新しい案を作る時の遺伝子の一覧：{@code fit_site} のある遺伝子の範囲の上を、敷地に合わせて狭める（design.md 2.6）。
	 * 遺伝子そのもの（保存した値）は変えない。
	 */
	public KindSpec fitToSite(KindSpec spec, Site site) {
		if (siteFits.isEmpty()) return spec;
		Map<String, Integer> maxes = new HashMap<>();
		siteFits.forEach((name, fit) -> maxes.put(name, fit.max(site)));
		return spec.withMax(maxes);
	}

	/** 敷地を、最小と {@code maxSite} の間に収める（design.md 6.1）。 */
	public Site clampSite(int width, int depth, int height) {
		return new Site(
				Math.max(Site.MIN_SIDE, Math.min(maxSite.width(), width)),
				Math.max(Site.MIN_SIDE, Math.min(maxSite.depth(), depth)),
				Math.max(Site.MIN_HEIGHT, Math.min(maxSite.height(), height)));
	}

	/** 翻訳キー（{@code kind.<名前空間>.<名前>}）。 */
	public String translationKey() {
		return translationKey(id);
	}

	public static String translationKey(Identifier id) {
		return "kind." + id.getNamespace() + "." + id.getPath().replace('/', '.');
	}
}
