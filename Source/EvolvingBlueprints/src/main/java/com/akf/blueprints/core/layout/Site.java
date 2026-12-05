package com.akf.blueprints.core.layout;

/** 敷地の上限（幅 x・奥行き z・高さ y）。いちばん下の段は地面の高さ。 */
public record Site(int width, int depth, int height) {
	/** 組み立てられる最小の敷地。 */
	public static final int MIN_SIDE = 5;
	public static final int MIN_HEIGHT = 8;
	/**
	 * Mod 全体の敷地の最大（設定 {@code max_*} の上・種類の {@code max_site} の上・遺伝子を収める上）。
	 * もっと大きな建物にする時は、ここと種類の {@code max_site}・遺伝子の範囲を上げる（design.md 2.6）。
	 */
	public static final int MAX_SIDE = 48;
	public static final int MAX_HEIGHT = 96;

	public Site {
		if (width < MIN_SIDE || depth < MIN_SIDE || height < MIN_HEIGHT) {
			throw new IllegalArgumentException("site too small: " + width + "x" + depth + "x" + height);
		}
	}
}
