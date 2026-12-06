package com.akf.blueprints.client;

import com.akf.blueprints.core.evolve.GenomeDiff.Change;
import com.akf.blueprints.core.layout.Layout;
import com.akf.blueprints.core.layout.LayoutBuilder;
import com.akf.blueprints.core.layout.MaterialGenes;
import com.akf.blueprints.core.layout.MaterialLookup;
import com.akf.blueprints.core.layout.Site;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.gene.KindSpec;
import com.akf.blueprints.data.KindDef;
import com.akf.blueprints.data.MaterialDef;
import com.akf.blueprints.data.PaletteDef;
import com.akf.blueprints.desk.Describe;
import com.akf.blueprints.desk.DeskView;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;

/**
 * 机の案の説明（R35、design.md 2.12）をクライアントで作る。親との違いのうち、直す決まりで同じ形になる違いは出さない
 * （その遺伝子だけ親から変えて組み立て、役割の格子と材料が親と同じなら見えない違いとする）。
 */
final class DeskDescriptions {
	private DeskDescriptions() {
	}

	/** 枠ごとの説明の行。種類・材料の組が分からなければ全部空。 */
	static List<List<Component>> of(DeskView v) {
		List<List<Component>> out = new ArrayList<>();
		Optional<KindDef> kind = ClientDefinitions.current().kind(v.kind());
		Optional<PaletteDef> palette = ClientDefinitions.current().paletteOrFallback(v.palette());
		if (kind.isEmpty() || palette.isEmpty()) {
			for (int i = 0; i < v.candidates().size(); i++) out.add(List.of());
			return out;
		}
		KindSpec spec = palette.get().specFor(kind.get().spec());
		LayoutBuilder builder = kind.get().builder();
		MaterialLookup lookup = palette.get().lookup();
		Site site = new Site(v.width(), v.depth(), v.height());
		Genome parent = v.parent() == null ? null : spec.normalize(v.parent(), false);
		Map<Genome, Layout> built = new HashMap<>();
		Layout parentLayout = parent == null ? null : builder.build(parent, site, lookup);
		java.util.Set<String> used = new java.util.HashSet<>();
		if (parentLayout != null) parentLayout.grid().forEach((x, y, z, cell) -> {
			if (cell.role() instanceof com.akf.blueprints.core.layout.BuildingRole r && r.materialGene() != null) used.add(r.materialGene());
		});
				Language language = Language.getInstance();
		String kindPath = v.kind().getPath();
		for (int i = 0; i < v.candidates().size(); i++) {
			out.add(Describe.lines(kindPath, spec, v.origin(i), parent, v.candidates().get(i), (Change c) -> {
				// 色（R63）：形も材料の番号も同じなので、使う役割（壁・差し色・旗）がある時は見える違いとする
				if (MaterialGenes.COLOR_GENES.contains(c.gene())) return true;
				Genome one = parent.with(c.gene(), c.after());
				Layout l = built.computeIfAbsent(one, g -> builder.build(g, site, lookup));
				if (!l.grid().equals(parentLayout.grid())) return true;
				// 形が同じなら、使っている材料が変わった時だけ見える
				return used.contains(c.gene()) && !l.materials().equals(parentLayout.materials());
			}, language::has, (gene, index) -> MaterialGenes.COLOR_GENES.contains(gene) ? colorName(index)
					: palette.get().material(gene, index).getOrBlock(MaterialDef.Shape.BLOCK).getName()));
		}
		return out;
	}

	/** 色の番号の名前（0 はおまかせ。R63）。 */
	static Component colorName(int index) {
		return ClientDefinitions.current().color(index).map(c -> (Component) Component.translatable(c.translationKey()))
				.orElse(Component.translatable("color.ak_blueprints.auto"));
	}
}
