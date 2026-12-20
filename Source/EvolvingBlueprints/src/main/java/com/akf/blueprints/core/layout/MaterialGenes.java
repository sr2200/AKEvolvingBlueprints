package com.akf.blueprints.core.layout;

import com.akf.blueprints.core.shared.gene.GeneSpec;
import com.akf.blueprints.core.shared.gene.KindSpec;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.ToIntFunction;

/**
 * 材料の遺伝子の範囲を、材料の組に合わせる（design.md 2.5）。
 * 材料の遺伝子（まとまり {@value #GROUP}）の範囲は 0〜（候補の数−1）。種類のデータには範囲を書かない。
 */
public final class MaterialGenes {
	/** 材料の遺伝子のまとまり。 */
	public static final String GROUP = "materials";
	/**
	 * 範囲の外の値を残す遺伝子（材料・色のまとまり以外）。見本の設計図の珍しい値（形など）を、机の案・作った設計図・建てる時にも残す（段階7、2026-12-20）。
	 * 材料・色は今の材料の組の範囲に収める（組を変えた時に合わせ直すため）。
	 */
	public static final java.util.function.Predicate<com.akf.blueprints.core.shared.gene.GeneSpec> RARE = g -> !GROUP.equals(g.group());
	/** メインの色（R63）：0 はおまかせ、1〜{@link #COLOR_COUNT} は色の番号。壁の候補をしぼる。 */
	public static final String MAIN_COLOR = "main_color";
	/** 差し色（R63・R54）：差し色・旗・屋台の日よけの色。 */
	public static final String ACCENT_COLOR = "accent_color";
	/** 色の遺伝子。まとまりは材料だが、範囲は材料の組で変えない（0〜色の数）。 */
	public static final List<String> COLOR_GENES = List.of(MAIN_COLOR, ACCENT_COLOR);
	/** 同梱の色の数（遺伝子の範囲の上）。 */
	public static final int COLOR_COUNT = 13;
	/** 旗の模様（R54）：0 はなし、1〜{@link #PATTERN_COUNT}。まとまりは飾り。 */
	public static final String BANNER_PATTERN = "banner_pattern";
	public static final int PATTERN_COUNT = 8;
	/** 自由に選ぶ時の「おまかせ」の重み（色1つの重みは 1）。2/3 はおまかせになる。 */
	public static final int AUTO_WEIGHT = 2 * COLOR_COUNT;

	private MaterialGenes() {
	}

	/**
	 * 種類の遺伝子の一覧のうち、材料の遺伝子だけを、材料の組の候補の数に合わせた一覧。ほかの遺伝子と順は変えない。
	 *
	 * @param candidates 材料の遺伝子の名前 → 候補の数（1 より小さければ 1 とみなす）
	 */
	public static KindSpec specFor(KindSpec kind, ToIntFunction<String> candidates) {
		List<GeneSpec> genes = new ArrayList<>(kind.genes().size());
		for (GeneSpec g : kind.genes()) {
			if (!g.group().equals(GROUP) || COLOR_GENES.contains(g.name())) {
				genes.add(g);
				continue;
			}
			int max = Math.max(1, candidates.applyAsInt(g.name())) - 1;
			int def = Math.max(0, Math.min(max, g.defaultValue()));
			genes.add(g.withRange(0, max, def));
		}
		return new KindSpec(kind.id(), genes);
	}

	/** 色の遺伝子（R63）。自由に選ぶ時の重みは、おまかせが {@link #AUTO_WEIGHT}、色がそれぞれ 1。 */
	public static GeneSpec colorGene(String name) {
		List<Integer> w = new ArrayList<>(Collections.nCopies(COLOR_COUNT + 1, 1));
		w.set(0, AUTO_WEIGHT);
		return new GeneSpec(name, GROUP, 0, COLOR_COUNT, 0, false, w);
	}

	/** 旗の模様（R54）。旗がある時だけ使う（{@code banner} が 1 以上）。 */
	public static GeneSpec bannerPatternGene() {
		return new GeneSpec(BANNER_PATTERN, "decoration", 0, PATTERN_COUNT, 0, true, List.of(), new GeneSpec.ActiveIf("banner", 1));
	}

	/**
	 * 遺伝子の一覧の後ろに、色と旗の模様の遺伝子を足す（段階12d、design.md 2.17）。壁があればメインの色、差し色か旗があれば差し色、
	 * 旗があれば旗の模様。
	 */
	public static List<GeneSpec> withColors(List<GeneSpec> genes) {
		boolean wall = false, accent = false, banner = false;
		for (GeneSpec g : genes) {
			wall |= g.name().equals("wall");
			accent |= g.name().equals("accent");
			banner |= g.name().equals("banner");
		}
		List<GeneSpec> out = new ArrayList<>(genes);
		if (wall) out.add(colorGene(MAIN_COLOR));
		if (accent || banner) out.add(colorGene(ACCENT_COLOR));
		if (banner) out.add(bannerPatternGene());
		return out;
	}
}
