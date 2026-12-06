package com.akf.blueprints.client;

import com.akf.blueprints.core.evolve.GenomeDiff;
import com.akf.blueprints.core.evolve.GenomeDiff.Change;
import com.akf.blueprints.core.evolve.GroupDiff;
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
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Predicate;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;

/**
 * 机の案の説明（R35、design.md 2.12）と案の比較（R56、design.md 2.17）をクライアントで作る。親との違いのうち、直す決まりで同じ形になる
 * 違いは出さない（その遺伝子だけ親から変えて組み立て、役割の格子と材料が親と同じなら見えない違いとする）。
 */
final class DeskDescriptions {
	private DeskDescriptions() {
	}

	/** 種類・材料の組・敷地を引いたもの（分からなければ null）。 */
	private record Context(KindSpec spec, LayoutBuilder builder, MaterialLookup lookup, Site site, PaletteDef palette, String kindPath) {
		static Context of(DeskView v) {
			Optional<KindDef> kind = ClientDefinitions.current().kind(v.kind());
			Optional<PaletteDef> palette = ClientDefinitions.current().paletteOrFallback(v.palette());
			if (kind.isEmpty() || palette.isEmpty()) return null;
			return new Context(palette.get().specFor(kind.get().spec()), kind.get().builder(), palette.get().lookup(), new Site(v.width(), v.depth(), v.height()),
					palette.get(), v.kind().getPath());
		}

		/** 親 {@code parent}（直した遺伝子）から見た、見える違いか。 */
		Predicate<Change> visible(Genome parent) {
			Map<Genome, Layout> built = new HashMap<>();
			Layout parentLayout = builder.build(parent, site, lookup);
			Set<String> used = new HashSet<>();
			parentLayout.grid().forEach((x, y, z, cell) -> {
				if (cell.role() instanceof com.akf.blueprints.core.layout.BuildingRole r && r.materialGene() != null) used.add(r.materialGene());
			});
			return c -> {
				// 色（R63）：形も材料の番号も同じなので、使う役割（壁・差し色・旗）がある時は見える違いとする
				if (MaterialGenes.COLOR_GENES.contains(c.gene())) return true;
				Genome one = parent.with(c.gene(), c.after());
				Layout l = built.computeIfAbsent(one, g -> builder.build(g, site, lookup));
				if (!l.grid().equals(parentLayout.grid())) return true;
				// 形が同じなら、使っている材料が変わった時だけ見える
				return used.contains(c.gene()) && !l.materials().equals(parentLayout.materials());
			};
		}

		BiFunction<String, Integer, Component> materialName() {
			return (gene, index) -> MaterialGenes.COLOR_GENES.contains(gene) ? colorName(index)
					: palette.material(gene, index).getOrBlock(MaterialDef.Shape.BLOCK).getName();
		}
	}

	/** 枠ごとの説明の行。種類・材料の組が分からなければ全部空。 */
	static List<List<Component>> of(DeskView v) {
		List<List<Component>> out = new ArrayList<>();
		Context ctx = Context.of(v);
		if (ctx == null) {
			for (int i = 0; i < v.candidates().size(); i++) out.add(List.of());
			return out;
		}
		Genome parent = v.parent() == null ? null : ctx.spec().normalize(v.parent(), false);
		Predicate<Change> visible = parent == null ? c -> true : ctx.visible(parent);
		Language language = Language.getInstance();
		for (int i = 0; i < v.candidates().size(); i++) {
			out.add(Describe.lines(ctx.kindPath(), ctx.spec(), v.origin(i), parent, v.candidates().get(i), visible, language::has, ctx.materialName()));
		}
		return out;
	}

	/** 比べる表示で、まとまりごとに出す文の数（多くて）。 */
	static final int COMPARE_SENTENCES = GenomeDiff.LIMIT;

	/** 比べる表示の、まとまり1つの行（R56）。{@code sentences} は変わったまとまりの R35 の文（3つまで）。 */
	record GroupLine(String group, boolean changed, List<Component> sentences) {
	}

	/** 親 {@code parent} と案 {@code candidate} を、まとまりごとに比べる（R56）。種類・材料の組が分からなければ空。 */
	static List<GroupLine> compare(DeskView v, Genome parent, Genome candidate) {
		Context ctx = Context.of(v);
		if (ctx == null) return List.of();
		Genome p = ctx.spec().normalize(parent, false);
		Genome c = ctx.spec().normalize(candidate, false);
		Language language = Language.getInstance();
		List<GroupLine> out = new ArrayList<>();
		for (GroupDiff d : GroupDiff.of(ctx.spec(), p, c, ctx.visible(p), COMPARE_SENTENCES)) {
			List<Component> sentences = d.changes().stream().map(ch -> Describe.change(ctx.kindPath(), ch, language::has, ctx.materialName())).toList();
			out.add(new GroupLine(d.group(), d.changed(), sentences));
		}
		return out;
	}

	/** 色の番号の名前（0 はおまかせ。R63）。 */
	static Component colorName(int index) {
		return ClientDefinitions.current().color(index).map(c -> (Component) Component.translatable(c.translationKey()))
				.orElse(Component.translatable("color.ak_blueprints.auto"));
	}
}
