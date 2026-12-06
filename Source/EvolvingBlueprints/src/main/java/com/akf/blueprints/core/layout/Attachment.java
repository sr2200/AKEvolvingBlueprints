package com.akf.blueprints.core.layout;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * 小屋の付ける物 1つ（R51、design.md 2.16）：付ける種類と付け方。種類のデータの {@code attachments} の1つ（7.1）。
 *
 * @param kind    付ける種類の ID（{@code ak_blueprints:tower} など。案の種類の {@code KindSpec#id()} と同じ文字）
 * @param mode    付け方
 * @param builder 付ける種類の手順（{@link Attachable} を持ち、{@code mode} の付け方ができること）
 */
public record Attachment(String kind, Mode mode, LayoutBuilder builder) {
	/** 付け方。 */
	public enum Mode {
		/** 小屋の左か右の壁の外にくっつける（塔）。 */
		JOIN,
		/** 小屋と離して、敷地の角に置く（小さな建物）。 */
		YARD;

		public String key() {
			return name().toLowerCase(Locale.ROOT);
		}

		public static Optional<Mode> byKey(String key) {
			for (Mode m : values()) if (m.key().equals(key)) return Optional.of(m);
			return Optional.empty();
		}
	}

	public Attachment {
		Objects.requireNonNull(kind, "kind");
		Objects.requireNonNull(mode, "mode");
		if (!(builder instanceof Attachable a) || !a.attachModes().contains(mode)) {
			throw new IllegalArgumentException("layout " + (builder == null ? null : builder.id()) + " cannot be attached as " + mode.key());
		}
	}

	public Attachable attachable() {
		return (Attachable) builder;
	}
}
