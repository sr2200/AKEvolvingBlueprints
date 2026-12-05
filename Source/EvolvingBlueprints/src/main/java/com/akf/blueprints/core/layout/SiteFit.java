package com.akf.blueprints.core.layout;

/**
 * 遺伝子の範囲の上を、机の敷地に合わせる決まり（種類の遺伝子の {@code fit_site}、design.md 2.6・7.1）。
 * 新しい案を作る時だけ使う。範囲を広げても、小さい敷地で「入りきらずに縮めた案」ばかりにならないようにする。
 * <p>
 * 使う上 = {@code (敷地の axis − minus) ÷ per} を、{@code atLeast} より小さくしない（遺伝子の範囲の上は超えない）。
 *
 * @param axis    敷地のどこを見るか
 * @param minus   敷地から引く数（軒・張り出しの余り）
 * @param per     割る数（階の数のように、1つで何ブロック使うか）。1 以上
 * @param atLeast 使う上の下。前の範囲の上にしておくと、小さい敷地では前と同じ案が出る
 */
public record SiteFit(Axis axis, int minus, int per, int atLeast) {
	/** 敷地の向き。{@code SIDE} は幅と奥行きの小さい方。 */
	public enum Axis {
		WIDTH, DEPTH, HEIGHT, SIDE
	}

	public SiteFit {
		if (axis == null) throw new IllegalArgumentException("axis is null");
		if (per < 1) throw new IllegalArgumentException("per < 1");
	}

	/** この敷地で使う範囲の上。 */
	public int max(Site site) {
		int n = switch (axis) {
			case WIDTH -> site.width();
			case DEPTH -> site.depth();
			case HEIGHT -> site.height();
			case SIDE -> Math.min(site.width(), site.depth());
		};
		return Math.max(atLeast, Math.floorDiv(n - minus, per));
	}
}
