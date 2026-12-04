package com.akf.blueprints.desk;

import com.akf.blueprints.core.evolve.NextGeneration;

/**
 * 机の数（design.md 2.6・5章）。設定ファイルにつなぐまで（tasks.md 段階0の残り）は、ここの既定の値を使う。
 */
public final class DeskRules {
	/** 次の4案の作り方（{@code wild_candidate_chance}・{@code min_difference}）。 */
	public static final NextGeneration.Settings SETTINGS = NextGeneration.Settings.DEFAULT;
	/** 1つの世代の案の数（Q2）。 */
	public static final int COUNT = SETTINGS.count();
	/** 枠に入れた設計図を選ぶ時の番号（案の後ろ）。 */
	public static final int INPUT_SLOT = COUNT;
	/** 机が覚える世代の数（{@code history_limit}）。 */
	public static final int HISTORY_LIMIT = 50;
	/** 設計図にする時の紙の数（{@code paper_cost}）。 */
	public static final int PAPER_COST = 1;
	/** 設計図の名前の長さの上。 */
	public static final int NAME_LIMIT = 50;
	/** 親の記録の数（2代前まで）。 */
	public static final int LINEAGE_LIMIT = 2;
	/** 画面を開いていられる距離（ブロック）。 */
	public static final double REACH = 8.0;

	private DeskRules() {
	}
}
