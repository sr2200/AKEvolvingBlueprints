package com.akf.blueprints.desk;

import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.item.BlueprintComponent;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * 机の画面に出すもの（design.md 4.4 {@code DeskStateS2C}）。サーバーが作って送り、クライアントは表示だけに使う。
 *
 * @param kind       種類の ID
 * @param palette    材料の組の ID
 * @param width      敷地の上限
 * @param maxWidth   敷地の上限の最大（種類の {@code max_site} と設定の {@code max_*} の小さい方。画面の「＋」はここまで）
 * @param generation 世代の数
 * @param candidates 案の遺伝子
 * @param wildSlot   野生の案の枠（無ければ -1）
 * @param selected   選んだ枠（選んだ順。{@link DeskRules#INPUT_SLOT} は枠の設計図）
 * @param locks      止めたまとまり
 * @param secondParent 掛け合わせた世代の2つ目の親（案の比較。R56）。無ければ null
 * @param change     変化の大きさ（{@code small}・{@code normal}・{@code large}）
 * @param canBack    戻れるか
 * @param input      枠の設計図（無ければ空）
 * @param paperCost  設計図にする時の紙の数（クリエイティブなら 0）
 * @param notice     断った訳の翻訳キー（無ければ空）
 * @param parent     この世代の親の遺伝子（案の説明の比べる相手、R35。無ければ null）
 * @param origins    枠ごとの生まれ（R35。{@link com.akf.blueprints.core.evolve.Origin#id()}。前の版の机は空）
 * @param members    区画図（R55）の建物の枠の設計図（入れた順。4つまで）
 * @param ratings    枠ごとの評価（−2〜+2。R78）
 * @param themes     枠ごとのテーマ（変えたまとまり。テーマの枠でなければ空の文字。R76）
 * @param materialPicks 机で選んだ材料（R84）
 * @param fixedShape 「形」のタブで選んだ物（列 → 番号。R103・R106。{@link ShapeColumns}）
 */
public record DeskView(Identifier kind, Identifier palette, int width, int depth, int height, int maxWidth, int maxDepth, int maxHeight, int generation, List<Genome> candidates, int wildSlot,
		List<Integer> selected, List<String> locks, String change, boolean canBack, ItemStack input, int paperCost, String notice, @Nullable Genome parent,
		List<String> origins, Map<String, Integer> fixedColors, @Nullable Genome secondParent, List<ItemStack> members, List<Integer> ratings, List<String> themes,
		com.akf.blueprints.data.MaterialPicks materialPicks, Map<String, Integer> fixedShape) {
	public static final StreamCodec<RegistryFriendlyByteBuf, DeskView> STREAM_CODEC = StreamCodec.of(DeskView::write, DeskView::read);

	public DeskView {
		candidates = List.copyOf(candidates);
		selected = List.copyOf(selected);
		locks = List.copyOf(locks);
		origins = origins == null ? List.of() : List.copyOf(origins);
		fixedColors = fixedColors == null ? Map.of() : Map.copyOf(fixedColors);
		members = members == null ? List.of() : List.copyOf(members);
		ratings = ratings == null ? List.of() : List.copyOf(ratings);
		themes = themes == null ? List.of() : List.copyOf(themes);
		materialPicks = materialPicks == null ? com.akf.blueprints.data.MaterialPicks.EMPTY : materialPicks;
		fixedShape = fixedShape == null ? Map.of() : Map.copyOf(fixedShape);
	}

	/** 「形」のタブで選んでいない形（段階23 まで）。 */
	public DeskView(Identifier kind, Identifier palette, int width, int depth, int height, int maxWidth, int maxDepth, int maxHeight, int generation,
			List<Genome> candidates, int wildSlot, List<Integer> selected, List<String> locks, String change, boolean canBack, ItemStack input, int paperCost,
			String notice, @Nullable Genome parent, List<String> origins, Map<String, Integer> fixedColors, @Nullable Genome secondParent, List<ItemStack> members,
			List<Integer> ratings, List<String> themes, com.akf.blueprints.data.MaterialPicks materialPicks) {
		this(kind, palette, width, depth, height, maxWidth, maxDepth, maxHeight, generation, candidates, wildSlot, selected, locks, change, canBack, input,
				paperCost, notice, parent, origins, fixedColors, secondParent, members, ratings, themes, materialPicks, Map.of());
	}

	/** 「形」のタブの列で選んだ番号（おまかせなら -1）。 */
	public int shape(String column) {
		return fixedShape.getOrDefault(column, -1);
	}

	/** 材料を選んでいない形（段階18 まで）。 */
	public DeskView(Identifier kind, Identifier palette, int width, int depth, int height, int maxWidth, int maxDepth, int maxHeight, int generation,
			List<Genome> candidates, int wildSlot, List<Integer> selected, List<String> locks, String change, boolean canBack, ItemStack input, int paperCost,
			String notice, @Nullable Genome parent, List<String> origins, Map<String, Integer> fixedColors, @Nullable Genome secondParent, List<ItemStack> members,
			List<Integer> ratings, List<String> themes) {
		this(kind, palette, width, depth, height, maxWidth, maxDepth, maxHeight, generation, candidates, wildSlot, selected, locks, change, canBack, input,
				paperCost, notice, parent, origins, fixedColors, secondParent, members, ratings, themes, com.akf.blueprints.data.MaterialPicks.EMPTY);
	}

	/** 評価とテーマが無い形（段階14 まで）。 */
	public DeskView(Identifier kind, Identifier palette, int width, int depth, int height, int maxWidth, int maxDepth, int maxHeight, int generation,
			List<Genome> candidates, int wildSlot, List<Integer> selected, List<String> locks, String change, boolean canBack, ItemStack input, int paperCost,
			String notice, @Nullable Genome parent, List<String> origins, Map<String, Integer> fixedColors, @Nullable Genome secondParent, List<ItemStack> members) {
		this(kind, palette, width, depth, height, maxWidth, maxDepth, maxHeight, generation, candidates, wildSlot, selected, locks, change, canBack, input,
				paperCost, notice, parent, origins, fixedColors, secondParent, members, List.of(), List.of());
	}

	/** 枠の評価（−2〜+2。無ければ、選んだ枠は +1）。 */
	public int rating(int slot) {
		if (slot >= 0 && slot < ratings.size()) return ratings.get(slot);
		return selected.contains(slot) ? 1 : 0;
	}

	/** 枠のテーマ（テーマの枠でなければ空の文字）。 */
	public String theme(int slot) {
		return slot >= 0 && slot < themes.size() ? themes.get(slot) : "";
	}

	/** 区画図の建物の枠が無い形（段階12g まで）。 */
	public DeskView(Identifier kind, Identifier palette, int width, int depth, int height, int maxWidth, int maxDepth, int maxHeight, int generation,
			List<Genome> candidates, int wildSlot, List<Integer> selected, List<String> locks, String change, boolean canBack, ItemStack input, int paperCost,
			String notice, @Nullable Genome parent, List<String> origins, Map<String, Integer> fixedColors, @Nullable Genome secondParent) {
		this(kind, palette, width, depth, height, maxWidth, maxDepth, maxHeight, generation, candidates, wildSlot, selected, locks, change, canBack, input,
				paperCost, notice, parent, origins, fixedColors, secondParent, List.of());
	}

	/** 建物の枠の設計図（読めない物は除く）。 */
	public List<BlueprintComponent> memberBlueprints() {
		List<BlueprintComponent> out = new ArrayList<>();
		for (ItemStack s : members) {
			BlueprintComponent b = com.akf.blueprints.item.BlueprintItem.blueprint(s);
			if (b != null) out.add(b);
		}
		return out;
	}

	/** 色を選んでいない形（段階12c まで）。 */
	public DeskView(Identifier kind, Identifier palette, int width, int depth, int height, int maxWidth, int maxDepth, int maxHeight, int generation,
			List<Genome> candidates, int wildSlot, List<Integer> selected, List<String> locks, String change, boolean canBack, ItemStack input, int paperCost,
			String notice, @Nullable Genome parent, List<String> origins) {
		this(kind, palette, width, depth, height, maxWidth, maxDepth, maxHeight, generation, candidates, wildSlot, selected, locks, change, canBack, input,
				paperCost, notice, parent, origins, Map.of(), null);
	}

	/** 机で選んだ色（無ければ 0 = おまかせ。R63）。 */
	public int fixedColor(String gene) {
		return fixedColors.getOrDefault(gene, 0);
	}

	/** 机で決めた遺伝子の値（色・屋根の形。R63・R72）。決めていなければ {@code otherwise}。 */
	public int fixed(String gene, int otherwise) {
		return fixedColors.getOrDefault(gene, otherwise);
	}

	/** 枠の生まれ（分からなければ {@code UNKNOWN}）。 */
	public com.akf.blueprints.core.evolve.Origin origin(int slot) {
		return slot >= 0 && slot < origins.size() ? com.akf.blueprints.core.evolve.Origin.byId(origins.get(slot))
				: com.akf.blueprints.core.evolve.Origin.UNKNOWN;
	}

	public boolean selected(int slot) {
		return selected.contains(slot);
	}

	public BlueprintComponent inputBlueprint() {
		return input.isEmpty() ? null : com.akf.blueprints.item.BlueprintItem.blueprint(input);
	}

	private static void write(RegistryFriendlyByteBuf buf, DeskView v) {
		buf.writeIdentifier(v.kind);
		buf.writeIdentifier(v.palette);
		buf.writeVarInt(v.width);
		buf.writeVarInt(v.depth);
		buf.writeVarInt(v.height);
		buf.writeVarInt(v.maxWidth);
		buf.writeVarInt(v.maxDepth);
		buf.writeVarInt(v.maxHeight);
		buf.writeVarInt(v.generation);
		buf.writeVarInt(v.candidates.size());
		for (Genome g : v.candidates) writeGenome(buf, g);
		buf.writeVarInt(v.wildSlot + 1);
		buf.writeVarInt(v.selected.size());
		v.selected.forEach(buf::writeVarInt);
		buf.writeVarInt(v.locks.size());
		v.locks.forEach(l -> buf.writeUtf(l, 64));
		buf.writeUtf(v.change, 16);
		buf.writeBoolean(v.canBack);
		ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, v.input);
		buf.writeVarInt(v.paperCost);
		buf.writeUtf(v.notice, 128);
		buf.writeBoolean(v.parent != null);
		if (v.parent != null) writeGenome(buf, v.parent);
		buf.writeVarInt(v.origins.size());
		v.origins.forEach(o -> buf.writeUtf(o, 16));
		buf.writeVarInt(v.fixedColors.size());
		v.fixedColors.forEach((gene, value) -> {
			buf.writeUtf(gene, 64);
			buf.writeVarInt(value);
		});
		buf.writeBoolean(v.secondParent != null);
		if (v.secondParent != null) writeGenome(buf, v.secondParent);
		buf.writeVarInt(v.members.size());
		for (ItemStack m : v.members) ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, m);
		buf.writeVarInt(v.ratings.size());
		v.ratings.forEach(x -> buf.writeVarInt(x + 2));
		buf.writeVarInt(v.themes.size());
		v.themes.forEach(t -> buf.writeUtf(t, 64));
		writePicks(buf, v.materialPicks.picks());
		writePicks(buf, v.materialPicks.avoid()); // 使わない材料（R89）
		buf.writeVarInt(v.fixedShape.size());
		v.fixedShape.forEach((column, value) -> {
			buf.writeUtf(column, 32);
			buf.writeVarInt(value);
		});
	}

	private static void writePicks(RegistryFriendlyByteBuf buf, Map<String, List<Identifier>> picks) {
		buf.writeVarInt(picks.size());
		picks.forEach((part, ids) -> {
			buf.writeUtf(part, 16);
			buf.writeVarInt(ids.size());
			ids.forEach(buf::writeIdentifier);
		});
	}

	private static Map<String, List<Identifier>> readPicks(RegistryFriendlyByteBuf buf, int limit) {
		int pc = Math.min(com.akf.blueprints.data.MaterialPicks.PARTS.size(), buf.readVarInt());
		Map<String, List<Identifier>> picks = new java.util.LinkedHashMap<>();
		for (int i = 0; i < pc; i++) {
			String part = buf.readUtf(16);
			int n = Math.min(limit, buf.readVarInt());
			List<Identifier> ids = new ArrayList<>(n);
			for (int j = 0; j < n; j++) ids.add(buf.readIdentifier());
			picks.put(part, ids);
		}
		return picks;
	}

	private static void writeGenome(RegistryFriendlyByteBuf buf, Genome g) {
		Map<String, Integer> values = g.values();
		buf.writeVarInt(values.size());
		values.forEach((name, value) -> {
			buf.writeUtf(name, 64);
			buf.writeVarInt(value);
		});
	}

	private static Genome readGenome(RegistryFriendlyByteBuf buf) {
		int n = buf.readVarInt();
		Map<String, Integer> values = new TreeMap<>();
		for (int j = 0; j < n; j++) values.put(buf.readUtf(64), buf.readVarInt());
		return Genome.of(values);
	}

	private static DeskView read(RegistryFriendlyByteBuf buf) {
		Identifier kind = buf.readIdentifier();
		Identifier palette = buf.readIdentifier();
		int width = buf.readVarInt();
		int depth = buf.readVarInt();
		int height = buf.readVarInt();
		int maxWidth = buf.readVarInt();
		int maxDepth = buf.readVarInt();
		int maxHeight = buf.readVarInt();
		int generation = buf.readVarInt();
		int count = buf.readVarInt();
		List<Genome> candidates = new ArrayList<>(count);
		for (int i = 0; i < count; i++) candidates.add(readGenome(buf));
		int wildSlot = buf.readVarInt() - 1;
		int s = buf.readVarInt();
		List<Integer> selected = new ArrayList<>(s);
		for (int i = 0; i < s; i++) selected.add(buf.readVarInt());
		int l = buf.readVarInt();
		List<String> locks = new ArrayList<>(l);
		for (int i = 0; i < l; i++) locks.add(buf.readUtf(64));
		String change = buf.readUtf(16);
		boolean canBack = buf.readBoolean();
		ItemStack input = ItemStack.OPTIONAL_STREAM_CODEC.decode(buf);
		int paperCost = buf.readVarInt();
		String notice = buf.readUtf(128);
		Genome parent = buf.readBoolean() ? readGenome(buf) : null;
		int o = buf.readVarInt();
		List<String> origins = new ArrayList<>(o);
		for (int i = 0; i < o; i++) origins.add(buf.readUtf(16));
		int f = buf.readVarInt();
		Map<String, Integer> fixed = new TreeMap<>();
		for (int i = 0; i < f; i++) fixed.put(buf.readUtf(64), buf.readVarInt());
		Genome second = buf.readBoolean() ? readGenome(buf) : null;
		int mc = Math.min(com.akf.blueprints.core.layout.VillageLayout.MEMBER_SLOTS, buf.readVarInt());
		List<ItemStack> members = new ArrayList<>(mc);
		for (int i = 0; i < mc; i++) members.add(ItemStack.OPTIONAL_STREAM_CODEC.decode(buf));
		int rc = Math.min(64, buf.readVarInt());
		List<Integer> ratings = new ArrayList<>(rc);
		for (int i = 0; i < rc; i++) ratings.add(buf.readVarInt() - 2);
		int tc = Math.min(64, buf.readVarInt());
		List<String> themes = new ArrayList<>(tc);
		for (int i = 0; i < tc; i++) themes.add(buf.readUtf(64));
		Map<String, List<Identifier>> picks = readPicks(buf, com.akf.blueprints.data.MaterialPicks.LIMIT);
		Map<String, List<Identifier>> avoid = readPicks(buf, com.akf.blueprints.data.MaterialPicks.AVOID_LIMIT);
		int sc = Math.min(ShapeColumns.COLUMNS.size(), buf.readVarInt());
		Map<String, Integer> shape = new TreeMap<>();
		for (int i = 0; i < sc; i++) shape.put(buf.readUtf(32), buf.readVarInt());
		return new DeskView(kind, palette, width, depth, height, maxWidth, maxDepth, maxHeight, generation, candidates, wildSlot, selected, locks, change, canBack, input, paperCost, notice,
				parent, origins, fixed, second, members, ratings, themes, new com.akf.blueprints.data.MaterialPicks(picks, avoid), shape);
	}
}
