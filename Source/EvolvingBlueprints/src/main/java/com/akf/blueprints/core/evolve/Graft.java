package com.akf.blueprints.core.evolve;

import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.gene.KindSpec;

/**
 * ちがう種類どうしの掛け合わせ（R51、design.md 2.16「小屋と付けられる種類の掛け合わせ」）。
 * この種類（小屋）の案に、ほかの種類の案を「付ける物」としてうつす。子はこの種類になる。
 */
public interface Graft {
	/** どの種類も付けられない。 */
	Graft NONE = new Graft() {
		@Override
		public boolean canGraft(KindSpec host, KindSpec part) {
			return false;
		}

		@Override
		public Genome graft(Genome host, Candidate part, int child) {
			return host;
		}

		@Override
		public String graftGroup() {
			return "";
		}
	};

	/** 種類 {@code host} の案に、種類 {@code part} の案を付けられるか（{@code host} がこの手順の種類で、{@code part} が付けられる種類か）。 */
	boolean canGraft(KindSpec host, KindSpec part);

	/**
	 * {@code host}（この種類の遺伝子）に、{@code part} から作った付ける物をうつした遺伝子。
	 *
	 * @param child 子の番号（付ける場所を順に使う）
	 */
	Genome graft(Genome host, Candidate part, int child);

	/** 付ける物のまとまり（止めていれば、うつさない）。 */
	String graftGroup();

	/** 手順が {@link Graft} を持てばそれ、無ければ {@link #NONE}。 */
	static Graft of(Object builder) {
		return builder instanceof Graft g ? g : NONE;
	}
}
