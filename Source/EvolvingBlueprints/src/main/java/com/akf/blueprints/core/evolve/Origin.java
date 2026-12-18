package com.akf.blueprints.core.evolve;

import java.util.Locale;
import java.util.Optional;

/** 案の生まれ（R35、design.md 2.12）。机の保存データには小文字の名前で書く。 */
public enum Origin {
	/** 選んだ案をそのまま残した。 */
	KEPT,
	/** 親を変えた（突然変異）。 */
	MUTATED,
	/** 2つ目の親を変えた（2つ選んだ時。R65）。説明と比較は2つ目の親と比べる。 */
	MUTATED_SECOND,
	/** 2つの親を掛け合わせた。 */
	CROSSED,
	/** 野生の案（全部を新しく選んだ）。 */
	WILD,
	/** Litematica の設計図から取り込んだ（R108、design.md 2.29）。親は無い。 */
	IMPORTED,
	/** 分からない（前の版の机）。説明を出さない。 */
	UNKNOWN;

	public String id() {
		return name().toLowerCase(Locale.ROOT);
	}

	public static Origin byId(String id) {
		for (Origin o : values()) if (o.id().equals(id)) return o;
		return UNKNOWN;
	}

	public static Optional<Origin> find(String id) {
		for (Origin o : values()) if (o.id().equals(id)) return Optional.of(o);
		return Optional.empty();
	}
}
