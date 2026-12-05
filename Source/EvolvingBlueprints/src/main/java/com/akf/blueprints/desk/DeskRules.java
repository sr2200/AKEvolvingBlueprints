package com.akf.blueprints.desk;

import com.akf.blueprints.config.ModConfig;
import com.akf.blueprints.core.evolve.NextGeneration;
import com.akf.blueprints.core.layout.Site;
import com.akf.blueprints.data.KindDef;

/**
 * 机の数（design.md 2.6・5章）。設定で変えられる数は、使うたびに設定（{@link ModConfig#get()}）から読む。
 */
public final class DeskRules {
	/** 1つの世代の案の数（Q2。設定では変えない）。 */
	public static final int COUNT = NextGeneration.Settings.DEFAULT.count();
	/** 枠に入れた設計図を選ぶ時の番号（案の後ろ）。 */
	public static final int INPUT_SLOT = COUNT;
	/** 設計図の名前の長さの上。 */
	public static final int NAME_LIMIT = 50;
	/** 親の記録の数（2代前まで）。 */
	public static final int LINEAGE_LIMIT = 2;
	/** 画面を開いていられる距離（ブロック）。 */
	public static final double REACH = 8.0;

	private DeskRules() {
	}

	/** 次の4案の作り方（{@code wild_candidate_chance}・{@code min_difference}）。 */
	public static NextGeneration.Settings settings() {
		ModConfig c = ModConfig.get();
		NextGeneration.Settings d = NextGeneration.Settings.DEFAULT;
		return new NextGeneration.Settings(d.count(), c.wildCandidateChance, c.minDifference, d.maxRetries());
	}

	/** 机が覚える世代の数（{@code history_limit}）。 */
	public static int historyLimit() {
		return ModConfig.get().historyLimit;
	}

	/** 設計図にする時の紙の数（{@code paper_cost}）。 */
	public static int paperCost() {
		return ModConfig.get().paperCost;
	}

	/** 机で選べる敷地の上限の最大：種類の {@code max_site} と、設定の {@code max_*} の小さい方。 */
	public static Site maxSite(KindDef kind) {
		ModConfig c = ModConfig.get();
		Site k = kind.maxSite();
		return new Site(Math.max(Site.MIN_SIDE, Math.min(k.width(), c.maxWidth)), Math.max(Site.MIN_SIDE, Math.min(k.depth(), c.maxDepth)),
				Math.max(Site.MIN_HEIGHT, Math.min(k.height(), c.maxHeight)));
	}

	/** 敷地を、最小と {@link #maxSite} の間に収める。 */
	public static Site clampSite(KindDef kind, int width, int depth, int height) {
		Site max = maxSite(kind);
		return new Site(Math.max(Site.MIN_SIDE, Math.min(max.width(), width)), Math.max(Site.MIN_SIDE, Math.min(max.depth(), depth)),
				Math.max(Site.MIN_HEIGHT, Math.min(max.height(), height)));
	}
}
