package com.akf.blueprints.net;

import com.akf.blueprints.AkBlueprints;
import com.akf.blueprints.block.DraftingDeskBlockEntity;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.desk.DeskRules;
import com.akf.blueprints.menu.DeskMenu;
import io.netty.handler.codec.DecoderException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

/**
 * 取り込んだ建物の近い案を机に入れる（R108〜R110、design.md 2.29「机に入れる」）。探すのはクライアント（ファイルは遊ぶ人の PC にある）。
 * サーバーは遺伝子を種類の範囲に、敷地を上限に収めるので、どんな値が来ても机で作れる案と変わらない。似ている度は表示だけに使う。
 *
 * @param containerId  開いている机のメニューの番号
 * @param kind         種類
 * @param palette      材料の組
 * @param width        敷地の幅
 * @param genomes      近い順の遺伝子（{@link #MAX_CANDIDATES} 個まで）
 * @param similarities 似ている度（百分率。遺伝子と同じ順）
 * @param file         ファイルの名前（拡張子なし。{@link DeskRules#NAME_LIMIT} 文字まで）
 */
public record DeskImportC2S(int containerId, Identifier kind, Identifier palette, int width, int depth, int height, List<Genome> genomes,
		List<Integer> similarities, String file) implements CustomPacketPayload {
	public static final Type<DeskImportC2S> TYPE = new Type<>(AkBlueprints.id("desk_import"));
	public static final int MAX_CANDIDATES = 4;
	/** 1つの遺伝子の数の上（壊れた・悪意のある送り物で重くならないように）。 */
	static final int MAX_GENES = 256;
	public static final StreamCodec<RegistryFriendlyByteBuf, DeskImportC2S> CODEC = StreamCodec.of(DeskImportC2S::write, DeskImportC2S::read);

	public DeskImportC2S {
		genomes = List.copyOf(genomes);
		similarities = List.copyOf(similarities);
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}

	public void handle(ServerPlayer player) {
		DraftingDeskBlockEntity desk = DeskMenu.openDesk(player, containerId);
		if (desk != null) desk.importCandidates(player, this);
	}

	private static void write(RegistryFriendlyByteBuf buf, DeskImportC2S p) {
		buf.writeVarInt(p.containerId);
		buf.writeIdentifier(p.kind);
		buf.writeIdentifier(p.palette);
		buf.writeVarInt(p.width);
		buf.writeVarInt(p.depth);
		buf.writeVarInt(p.height);
		buf.writeVarInt(p.genomes.size());
		for (Genome g : p.genomes) {
			Map<String, Integer> values = g.values();
			buf.writeVarInt(values.size());
			values.forEach((name, value) -> {
				buf.writeUtf(name, 64);
				buf.writeVarInt(value);
			});
		}
		buf.writeVarInt(p.similarities.size());
		for (int s : p.similarities) buf.writeVarInt(s);
		buf.writeUtf(p.file, DeskRules.NAME_LIMIT * 4);
	}

	private static DeskImportC2S read(RegistryFriendlyByteBuf buf) {
		int containerId = buf.readVarInt();
		Identifier kind = buf.readIdentifier();
		Identifier palette = buf.readIdentifier();
		int width = buf.readVarInt(), depth = buf.readVarInt(), height = buf.readVarInt();
		int n = buf.readVarInt();
		if (n < 0 || n > MAX_CANDIDATES) throw new DecoderException("too many candidates: " + n);
		List<Genome> genomes = new ArrayList<>(n);
		for (int i = 0; i < n; i++) {
			int genes = buf.readVarInt();
			if (genes < 0 || genes > MAX_GENES) throw new DecoderException("too many genes: " + genes);
			Map<String, Integer> values = new TreeMap<>();
			for (int j = 0; j < genes; j++) values.put(buf.readUtf(64), buf.readVarInt());
			try {
				genomes.add(Genome.of(values));
			} catch (IllegalArgumentException e) {
				throw new DecoderException(e.getMessage());
			}
		}
		int m = buf.readVarInt();
		if (m < 0 || m > MAX_CANDIDATES) throw new DecoderException("too many similarities: " + m);
		List<Integer> similarities = new ArrayList<>(m);
		for (int i = 0; i < m; i++) similarities.add(buf.readVarInt());
		String file = buf.readUtf(DeskRules.NAME_LIMIT * 4);
		return new DeskImportC2S(containerId, kind, palette, width, depth, height, genomes, similarities, file);
	}
}
