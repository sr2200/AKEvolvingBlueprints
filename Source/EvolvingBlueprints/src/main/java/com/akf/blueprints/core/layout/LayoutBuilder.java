package com.akf.blueprints.core.layout;

import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.gene.KindSpec;

/** 遺伝子から役割の格子を組み立てる手順（種類の {@code layout}）。乱数を使わない（同じ遺伝子なら同じ建物、R12）。 */
public interface LayoutBuilder {
	/** 手順の名前（種類のデータの {@code layout}）。 */
	String id();

	/** 同梱するデータと同じ遺伝子の一覧（テストと、データに無い遺伝子の既定の値に使う）。 */
	KindSpec defaultSpec();

	/** 組み立てられる敷地の最小（種類のデータの {@code min_site} の既定。段階11）。 */
	default Site minSite() {
		return Site.DEFAULT_MIN;
	}

	/** 組み立てる。範囲の外の値（見本の設計図）でも組み立てる。 */
	Layout build(Genome genome, Site site, MaterialLookup materials);

	default Layout build(Genome genome, Site site) {
		return build(genome, site, MaterialLookup.NONE);
	}
}
