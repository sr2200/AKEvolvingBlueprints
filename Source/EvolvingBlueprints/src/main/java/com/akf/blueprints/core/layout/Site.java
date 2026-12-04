package com.akf.blueprints.core.layout;

/** 敷地の上限（幅 x・奥行き z・高さ y）。いちばん下の段は地面の高さ。 */
public record Site(int width, int depth, int height) {
	/** 組み立てられる最小の敷地。 */
	public static final int MIN_SIDE = 5;
	public static final int MIN_HEIGHT = 8;

	public Site {
		if (width < MIN_SIDE || depth < MIN_SIDE || height < MIN_HEIGHT) {
			throw new IllegalArgumentException("site too small: " + width + "x" + depth + "x" + height);
		}
	}
}
