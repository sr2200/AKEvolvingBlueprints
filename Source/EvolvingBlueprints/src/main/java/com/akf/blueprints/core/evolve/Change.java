package com.akf.blueprints.core.evolve;

import com.akf.blueprints.core.shared.evolve.Mutation;
import java.util.Locale;
import java.util.Optional;

/** 変化の大きさ（R5）。保存・パケットには {@link #id()} を使う。 */
public enum Change {
	/** 少し：2〜3 個を ±1（2026-12-05 に 1〜2 個から増やした。R39）。 */
	SMALL(new Mutation.Strength(2, 3, 0, 1, 1, false, 1)),
	/** ふつう：4〜6 個を ±1〜2（2026-12-05 に 3〜4 個から増やした。R39）。 */
	NORMAL(new Mutation.Strength(4, 6, 0, 1, 2, false, 1)),
	/** 大きく：4割を範囲の中で自由に。 */
	LARGE(Mutation.LARGE);

	private final Mutation.Strength strength;

	Change(Mutation.Strength strength) {
		this.strength = strength;
	}

	public Mutation.Strength strength() {
		return strength;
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
