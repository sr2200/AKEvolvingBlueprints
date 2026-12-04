package com.akf.blueprints.core;

/**
 * 値を範囲に収める（見本の純粋な計算）。{@code core/} には Minecraft のクラスを使わないコードだけを置き、単体テストを書く。
 */
public final class Ranges {
	private Ranges() {
	}

	/** {@code value} を {@code min}〜{@code max} に収める。 */
	public static int clamp(int value, int min, int max) {
		if (min > max) throw new IllegalArgumentException("min > max: " + min + " > " + max);
		return Math.max(min, Math.min(max, value));
	}

	/** {@code value} を {@code min}〜{@code max} に収める。数でない値（NaN）は {@code fallback} にする。 */
	public static double clamp(double value, double min, double max, double fallback) {
		if (min > max) throw new IllegalArgumentException("min > max: " + min + " > " + max);
		if (Double.isNaN(value)) return fallback;
		return Math.max(min, Math.min(max, value));
	}
}
