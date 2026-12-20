package com.akf.blueprints.village;

import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.village.RoadNetwork;
import com.akf.blueprints.item.BlueprintComponent;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * 村づくりの画面に出すもの（R122、design.md 2.34 {@code VillageS2C}）。並べ方はクライアントでも同じ計算（{@code VillagePlanner}）で描く。
 *
 * @param marker     画面を開いた道の印
 * @param nodes      道の印
 * @param edges      つないだ印の番号（2つずつ）
 * @param width      道の幅
 * @param material   道の材料の番号（{@link VillageService#ROAD_MATERIALS}）
 * @param slots      設計図の枠
 * @param candidates 並べ方の案
 * @param picked     選んだ案の番号
 * @param generation 世代
 * @param canBack    前の世代に戻れるか
 * @param notice     知らせの翻訳キー（無ければ空）
 * @param noticeArgs 知らせに入れる数
 */
public record VillageView(BlockPos marker, List<BlockPos> nodes, List<Integer> edges, int width, int material, List<VillagePlans.Slot> slots,
		List<Genome> candidates, List<Integer> picked, int generation, boolean canBack, String notice, List<Integer> noticeArgs) {
	public static final Codec<VillageView> CODEC = RecordCodecBuilder.create(i -> i.group(
			BlockPos.CODEC.fieldOf("marker").forGetter(VillageView::marker),
			BlockPos.CODEC.listOf().fieldOf("nodes").forGetter(VillageView::nodes),
			Codec.INT.listOf().fieldOf("edges").forGetter(VillageView::edges),
			Codec.INT.fieldOf("width").forGetter(VillageView::width),
			Codec.INT.fieldOf("material").forGetter(VillageView::material),
			VillagePlans.Slot.CODEC.listOf().fieldOf("slots").forGetter(VillageView::slots),
			BlueprintComponent.GENOME_CODEC.listOf().fieldOf("candidates").forGetter(VillageView::candidates),
			Codec.INT.listOf().fieldOf("picked").forGetter(VillageView::picked),
			Codec.INT.fieldOf("generation").forGetter(VillageView::generation),
			Codec.BOOL.fieldOf("can_back").forGetter(VillageView::canBack),
			Codec.STRING.fieldOf("notice").forGetter(VillageView::notice),
			Codec.INT.listOf().fieldOf("notice_args").forGetter(VillageView::noticeArgs)
	).apply(i, VillageView::new));
	public static final StreamCodec<ByteBuf, VillageView> STREAM_CODEC = ByteBufCodecs.fromCodecTrusted(CODEC);

	/** 枠 {@code i} の設計図（無ければ null）。 */
	public BlueprintComponent slot(int i) {
		for (VillagePlans.Slot s : slots) if (s.index() == i) return s.blueprint();
		return null;
	}

	/** 道（印の下の地面の高さで）。 */
	public RoadNetwork network() {
		List<RoadNetwork.Node> ns = new ArrayList<>();
		for (BlockPos p : nodes) ns.add(new RoadNetwork.Node(p.getX(), p.getY() - 1, p.getZ()));
		List<RoadNetwork.Edge> es = new ArrayList<>();
		for (int k = 0; k + 1 < edges.size(); k += 2) es.add(new RoadNetwork.Edge(edges.get(k), edges.get(k + 1)));
		return new RoadNetwork(ns, es);
	}
}
