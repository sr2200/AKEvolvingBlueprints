package com.akf.blueprints.core.evolve;

import com.akf.blueprints.core.shared.evolve.Mutation;
import java.util.Locale;
import java.util.Optional;

/** 変化の大きさ（R5）。保存・パケットには {@link #id()} を使う。 */
public enum Change {
	/** 少し：2〜3 個を ±1（2026-12-05 に 1〜2 個から増やした。R39）。 */
	SMALL(new Mutation.Strength(2, 3, 0, 1, 1, false, 1), new Mutation.Strength(1, 2, 0, 1, 1, false, 1)),
	/** ふつう：4〜6 個を ±1〜2（2026-12-05 に 3〜4 個から増やした。R39）。 */
	NORMAL(new Mutation.Strength(4, 6, 0, 1, 2, false, 1), new Mutation.Strength(2, 4, 0, 1, 2, false, 1)),
	/** 大きく：4割を範囲の中で自由に。テーマの枠では、まとまりの半分を自由に。 */
	LARGE(Mutation.LARGE, new Mutation.Strength(0, 0, 50, 0, 0, true, 3));

	private final Mutation.Strength strength;
	private final Mutation.Strength themeStrength;

	Change(Mutation.Strength strength, Mutation.Strength themeStrength) {
		this.strength = strength;
		this.themeStrength = themeStrength;
	}

	public Mutation.Strength strength() {
		return strength;
	}

	/** テーマの枠（1つのまとまりだけを変える。R76、design.md 2.20）で使う強さ：少し 1〜2 個を ±1、ふつう 2〜4 個を ±1〜2、大きく 半分を自由に。 */
	public Mutation.Strength themeStrength() {
		return themeStrength;
	}

	/** {@code small}・{@code normal}・{@code large}。 */
	public String id() {
		return name().toLowerCase(Locale.ROOT);
	}

	public static Optional<Change> byId(String id) {
		for (Change c : values()) if (c.id().equals(id)) return Optional.of(c);
		return Optional.empty();
	}
}
