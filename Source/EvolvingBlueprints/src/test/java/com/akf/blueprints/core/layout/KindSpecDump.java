package com.akf.blueprints.core.layout;

import com.akf.blueprints.core.shared.gene.GeneSpec;
import org.junit.jupiter.api.Test;

/** 手順の遺伝子の一覧を build/specs.txt に書く（tools/kindgen が種類のデータを書き出すのに使う。段階12g）。 */
class KindSpecDump {
	@Test
	void dump() throws Exception {
		StringBuilder sb = new StringBuilder();
		for (LayoutBuilder b : Layouts.all()) {
			for (GeneSpec g : b.defaultSpec().genes()) {
				sb.append(b.id()).append('|').append(g.name()).append('|').append(g.group()).append('|').append(g.min()).append('|').append(g.max()).append('|')
						.append(g.defaultValue()).append('|').append(g.swap()).append('|').append(g.weights()).append('|')
						.append(g.activeIf() == null ? "" : g.activeIf().gene() + ":" + g.activeIf().min()).append('\n');
				PresetLayout p = b instanceof PresetLayout pl ? pl : b instanceof TreehouseLayout t ? t.hut() : b instanceof HarborLayout h ? h.warehouse() : null;
				if (p != null && g.swap() && p.defaultSpec().gene(g.name()).isPresent()) {
					int[] v = p.values(g.name());
					sb.append("#map|").append(b.id()).append('|').append(g.name()).append('|').append(p.base().id()).append('|')
							.append(v == null ? "same" : java.util.Arrays.toString(v)).append('\n');
				}
			}
		}
		java.nio.file.Files.writeString(java.nio.file.Path.of("build/specs.txt"), sb.toString());
	}
}
