package com.akf.blueprints.core.evolve;

import com.akf.blueprints.core.shared.evolve.Mutation;
import java.util.Locale;
import java.util.Optional;

/** 変化の大きさ（R5）。保存・パケットには {@link #id()} を使う。 */
public enum Change {
	SMALL(Mutation.SMALL),
	NORMAL(Mutation.NORMAL),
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
