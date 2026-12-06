package com.akf.blueprints.data;

import com.akf.blueprints.core.layout.LayoutBuilder;
import com.akf.blueprints.core.layout.Site;
import com.akf.blueprints.core.layout.SiteFit;
import com.akf.blueprints.core.shared.gene.KindSpec;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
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
 * @param minSite     敷地の最小（{@code min_site}。省くと {@link Site#DEFAULT_MIN}。段階11）
 * @param order       机の一覧・最初の種類・コマンドの候補の順（小さい順。省くと {@link #DEFAULT_ORDER}。段階11）
 * @param category    机の一覧の列（段階11、R52）
 * @param defaultPalette おすすめの様式（材料の組の ID。段階12、R62）
 * @param tab         机の一覧のタブ（{@code tab}。省くと {@link Tab#BASIC}。段階12、R58〜R61）
 * @param hidden      机の種類の一覧に出さない（{@code hidden}。省くと false）。作り終えたが、まだ遊ぶ人に出さない種類に使う
 *                    （2026-12-06：村の区画図）。データ・設計図・コマンドではふつうに使える
 */
public record KindDef(Identifier id, LayoutBuilder builder, KindSpec spec, Site defaultSite, Site maxSite, Map<String, SiteFit> siteFits,
		Site minSite, int order, Category category, Optional<Identifier> defaultPalette, Tab tab, boolean hidden) {
	/** {@code order} を省いた時の値。 */
	public static final int DEFAULT_ORDER = 1000;

	/** 机の一覧の列（{@code category}）。 */
	public enum Category {
		/** 建物（小屋・塔）。 */
		MAIN,
		/** 小さな建物（R49）。 */
		SMALL,
		/** 大きな建物（R50）。 */
		LARGE;

		public String key() {
			return name().toLowerCase(Locale.ROOT);
		}

		public static Optional<Category> byKey(String key) {
			for (Category c : values()) if (c.key().equals(key)) return Optional.of(c);
			return Optional.empty();
		}
	}

	/** 机の一覧のタブ（{@code tab}。段階12、Q41）。 */
	public enum Tab {
		/** 段階11 までの種類。 */
		BASIC,
		MODERN,
		JAPANESE,
		WESTERN,
		OTHER;

		public String key() {
			return name().toLowerCase(Locale.ROOT);
		}

		public static Optional<Tab> byKey(String key) {
			for (Tab t : values()) if (t.key().equals(key)) return Optional.of(t);
			return Optional.empty();
		}
	}

	public KindDef {
		siteFits = Map.copyOf(siteFits);
	}

	/** 一覧に出す種類。 */
	public KindDef(Identifier id, LayoutBuilder builder, KindSpec spec, Site defaultSite, Site maxSite, Map<String, SiteFit> siteFits,
			Site minSite, int order, Category category, Optional<Identifier> defaultPalette, Tab tab) {
		this(id, builder, spec, defaultSite, maxSite, siteFits, minSite, order, category, defaultPalette, tab, false);
	}

	/** タブの無い種類（段階12e までの形。タブは {@link Tab#BASIC}）。 */
	public KindDef(Identifier id, LayoutBuilder builder, KindSpec spec, Site defaultSite, Site maxSite, Map<String, SiteFit> siteFits,
			Site minSite, int order, Category category, Optional<Identifier> defaultPalette) {
		this(id, builder, spec, defaultSite, maxSite, siteFits, minSite, order, category, defaultPalette, Tab.BASIC);
	}

	/** 段階11 より前の項目だけの種類（最小は {@link Site#DEFAULT_MIN}・順は既定・分け方は建物）。 */
	public KindDef(Identifier id, LayoutBuilder builder, KindSpec spec, Site defaultSite, Site maxSite, Map<String, SiteFit> siteFits) {
		this(id, builder, spec, defaultSite, maxSite, siteFits, Site.DEFAULT_MIN, DEFAULT_ORDER, Category.MAIN);
	}

	/** 段階12 より前の項目だけの種類（おすすめの様式なし）。 */
	public KindDef(Identifier id, LayoutBuilder builder, KindSpec spec, Site defaultSite, Site maxSite, Map<String, SiteFit> siteFits,
			Site minSite, int order, Category category) {
		this(id, builder, spec, defaultSite, maxSite, siteFits, minSite, order, category, Optional.empty());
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

	/** 敷地を、種類の最小（{@code min_site}）と {@code maxSite} の間に収める（design.md 6.1）。 */
	public Site clampSite(int width, int depth, int height) {
		return Site.clamp(width, depth, height, minSite, maxSite);
	}

	/** 翻訳キー（{@code kind.<名前空間>.<名前>}）。 */
	public String translationKey() {
		return translationKey(id);
	}

	public static String translationKey(Identifier id) {
		return "kind." + id.getNamespace() + "." + id.getPath().replace('/', '.');
	}
}
