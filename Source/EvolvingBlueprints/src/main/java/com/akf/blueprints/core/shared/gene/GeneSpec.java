package com.akf.blueprints.core.shared.gene;

/**
 * 遺伝子1つの決まり：名前・まとまり・範囲・既定の値。
 *
 * @param name         遺伝子の名前（例 {@code width}）
 * @param group        まとまりの ID（例 {@code shape}）。止める・掛け合わせるのはまとまりごと
 * @param min          範囲の下（含む）
 * @param max          範囲の上（含む）
 * @param defaultValue 既定の値（古いデータに無い時に使う）
 * @param swap         「入れ替え」の遺伝子か（屋根の形のように、数の近さに意味が無いもの）
 */
public record GeneSpec(String name, String group, int min, int max, int defaultValue, boolean swap) {
	public GeneSpec {
		if (name == null || name.isBlank()) throw new IllegalArgumentException("gene name is blank");
		if (group == null || group.isBlank()) throw new IllegalArgumentException("gene group is blank: " + name);
		if (min > max) throw new IllegalArgumentException("min > max: " + name);
		if (defaultValue < min || defaultValue > max) throw new IllegalArgumentException("default out of range: " + name);
	}

	public static GeneSpec of(String name, String group, int min, int max, int defaultValue) {
		return new GeneSpec(name, group, min, max, defaultValue, false);
	}

	/** 値を範囲に収める。 */
	public int clamp(int value) {
		return Math.max(min, Math.min(max, value));
	}

	/** 値が範囲の中か。 */
	public boolean contains(int value) {
		return value >= min && value <= max;
	}
}
