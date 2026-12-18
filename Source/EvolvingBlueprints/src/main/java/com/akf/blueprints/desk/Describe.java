package com.akf.blueprints.desk;

import com.akf.blueprints.core.evolve.GenomeDiff;
import com.akf.blueprints.core.evolve.GenomeDiff.Change;
import com.akf.blueprints.core.evolve.Origin;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.gene.KindSpec;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Predicate;
import net.minecraft.network.chat.Component;

/**
 * 案の説明の文（R35、design.md 2.12）。クライアントが表示のために作る（サーバーは文を作らない）。
 * 翻訳キーがあるかは外から渡す（{@code hasKey}）。文の決め方は {@link #changeKey} を見る。
 */
public final class Describe {
	public static final String PREFIX = "describe.ak_blueprints.";

	private Describe() {
	}

	/**
	 * 案1つの説明の行（いちばん目立つものが先。最初の世代・分からない時は空）。
	 *
	 * @param kindPath     種類の ID の名前の所（値の名前のキーに使う。例 {@code cottage}）
	 * @param spec         種類の遺伝子の一覧
	 * @param origin       枠の生まれ
	 * @param parent       この世代の親（無ければ null）
	 * @param candidate    案
	 * @param visible      見た目が変わる違いか（直す決まりで同じ形になる違いを出さない）
	 * @param hasKey       翻訳キーがあるか
	 * @param materialName 材料の遺伝子と番号 → 材料のブロックの名前
	 */
	public static List<Component> lines(String kindPath, KindSpec spec, Origin origin, Genome parent, Genome candidate, Predicate<Change> visible,
			Predicate<String> hasKey, BiFunction<String, Integer, Component> materialName) {
		List<Component> out = new ArrayList<>();
		if (origin == Origin.IMPORTED) { // 取り込んだ案（R108）は親が無い
			out.add(Component.translatable(PREFIX + "imported"));
			return out;
		}
		if (parent == null) return out; // 最初の世代（とそこからの「どれもいや」）は出さない
		switch (origin) {
			case UNKNOWN -> {
				return out;
			}
			case KEPT -> {
				out.add(Component.translatable(PREFIX + "kept"));
				return out;
			}
			case WILD -> {
				out.add(Component.translatable(PREFIX + "wild"));
				return out;
			}
			case CROSSED -> out.add(Component.translatable(PREFIX + "crossed"));
			case MUTATED, MUTATED_SECOND -> {
			}
		}
		List<Change> changes = GenomeDiff.top(GenomeDiff.diff(spec, parent, candidate), visible, GenomeDiff.LIMIT);
		for (Change c : changes) out.add(change(kindPath, c, hasKey, materialName));
		if (changes.isEmpty() && (origin == Origin.MUTATED || origin == Origin.MUTATED_SECOND)) out.add(Component.translatable(PREFIX + "no_change"));
		return out;
	}

	/** 違い1つの文。 */
	public static Component change(String kindPath, Change c, Predicate<String> hasKey, BiFunction<String, Integer, Component> materialName) {
		String key = changeKey(kindPath, c, hasKey);
		if (key.endsWith(".added")) return Component.translatable(key, Component.translatable(valueKey(kindPath, c.gene(), c.after())));
		if (key.endsWith(".removed")) return Component.translatable(key, Component.translatable(valueKey(kindPath, c.gene(), c.before())));
		if (key.endsWith(".changed")) {
			if (c.group().equals("materials")) return Component.translatable(key, materialName.apply(c.gene(), c.before()), materialName.apply(c.gene(), c.after()));
			return Component.translatable(key, Component.translatable(valueKey(kindPath, c.gene(), c.before())),
					Component.translatable(valueKey(kindPath, c.gene(), c.after())));
		}
		if (key.equals(PREFIX + "group")) return Component.translatable(key, Component.translatable("group.ak_blueprints." + c.group()));
		return Component.translatable(key);
	}

	/**
	 * 違い1つの文の翻訳キー。次の順で、キーのある最初のもの：
	 * <ol>
	 * <li>材料：{@code describe.ak_blueprints.<遺伝子>.changed}（前と後の材料の名前）</li>
	 * <li>「なし」（0）から付いた・「なし」になった（付ける物。段階11）：{@code .added}（後の値の名前）・{@code .removed}（前の値の名前）。
	 * キーと値の名前がある時だけ</li>
	 * <li>値に名前がある（{@code gene.ak_blueprints.<種類>.<遺伝子>.<値>} が前と後の両方にある）：{@code .changed}（前と後の値の名前）</li>
	 * <li>範囲が2つ（あり／なし）：{@code .on}・{@code .off}</li>
	 * <li>数：{@code .up}・{@code .down}</li>
	 * <li>どれも無い（データパックで足した遺伝子）：{@code describe.ak_blueprints.group}（「〜が変わった」）</li>
	 * </ol>
	 */
	public static String changeKey(String kindPath, Change c, Predicate<String> hasKey) {
		String base = PREFIX + c.gene();
		if (c.group().equals("materials")) {
			if (hasKey.test(base + ".changed")) return base + ".changed";
		} else if (c.before() == 0 && hasKey.test(base + ".added") && hasKey.test(valueKey(kindPath, c.gene(), c.after()))) {
			return base + ".added";
		} else if (c.after() == 0 && hasKey.test(base + ".removed") && hasKey.test(valueKey(kindPath, c.gene(), c.before()))) {
			return base + ".removed";
		} else if (hasKey.test(base + ".changed") && hasKey.test(valueKey(kindPath, c.gene(), c.before())) && hasKey.test(valueKey(kindPath, c.gene(), c.after()))) {
			return base + ".changed";
		} else if (c.range() == 2 && hasKey.test(base + ".on")) {
			return base + (c.up() ? ".on" : ".off");
		} else if (hasKey.test(base + ".up")) {
			return base + (c.up() ? ".up" : ".down");
		}
		return PREFIX + "group";
	}

	/** テーマの枠の文（R76）：「屋根を変えた」。 */
	public static Component theme(String group) {
		return Component.translatable(PREFIX + "theme", Component.translatable("group.ak_blueprints." + group));
	}

	public static String valueKey(String kindPath, String gene, int value) {
		return "gene.ak_blueprints." + kindPath + "." + gene + "." + value;
	}
}
