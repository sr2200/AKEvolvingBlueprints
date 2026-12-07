package com.akf.blueprints.core.layout;

/** 敷地の上限（幅 x・奥行き z・高さ y）。いちばん下の段は地面の高さ。 */
public record Site(int width, int depth, int height) {
	/**
	 * Mod 全体の最小の敷地（街灯の 1×1×3。段階11 で 5・8 から下げた）。種類ごとの最小は、種類の {@code min_site}
	 * （省くと {@link #DEFAULT_MIN}。design.md 2.16・7.1）。
	 */
	public static final int MIN_SIDE = 1;
	public static final int MIN_HEIGHT = 3;
	/**
	 * Mod 全体の敷地の最大（設定 {@code max_*} の上・種類の {@code max_site} の上・遺伝子を収める上）。
	 * もっと大きな建物にする時は、ここと種類の {@code max_site}・遺伝子の範囲を上げる（design.md 2.6）。
	 */
	public static final int MAX_SIDE = 96;
	public static final int MAX_HEIGHT = 192;

	/** {@code min_site} を省いた種類の最小（段階11 より前の、Mod 全体の最小）。 */
	public static final Site DEFAULT_MIN = new Site(5, 5, 8);

	public Site {
		if (width < MIN_SIDE || depth < MIN_SIDE || height < MIN_HEIGHT) {
			throw new IllegalArgumentException("site too small: " + width + "x" + depth + "x" + height);
		}
	}

	/** 各辺を {@code min} と {@code max} の間に収める（{@code min} が先）。 */
	public static Site clamp(int width, int depth, int height, Site min, Site max) {
		return new Site(Math.max(min.width(), Math.min(max.width(), width)), Math.max(min.depth(), Math.min(max.depth(), depth)),
				Math.max(min.height(), Math.min(max.height(), height)));
	}
}
