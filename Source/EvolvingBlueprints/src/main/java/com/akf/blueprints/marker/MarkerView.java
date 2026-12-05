package com.akf.blueprints.marker;

import com.akf.blueprints.item.BlueprintComponent;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

/**
 * 建築の印の画面に出すもの（design.md 4.3・4.4 {@code MarkerStateS2C}）。サーバーが数えて送り、クライアントは表示だけに使う。
 *
 * @param blueprint  設計図（名前を出すため）
 * @param matched    合っているマスの数
 * @param total      数えるマスの数（0 なら、種類が見つからないか、まだ数えていない）
 * @param materials  要る材料（多い順）
 * @param instant    「一度に建てる」を使えるか（クリエイティブか、設定 {@code allow_instant_build}）
 * @param free       材料を使わずに建てるか（クリエイティブ）
 * @param notice     断った訳の翻訳キー（無ければ空）
 */
public record MarkerView(BlueprintComponent blueprint, int matched, int total, List<Material> materials, boolean instant, boolean free, String notice) {
	/** 画面に出す材料の数の上（多い順）。 */
	public static final int MATERIAL_LIMIT = 64;

	public static final StreamCodec<RegistryFriendlyByteBuf, MarkerView> STREAM_CODEC = StreamCodec.of(MarkerView::write, MarkerView::read);

	public MarkerView {
		materials = List.copyOf(materials);
	}

	/**
	 * 1つの材料。
	 *
	 * @param item      アイテムの ID
	 * @param required  全部で要る数
	 * @param remaining まだ置いていない数
	 */
	public record Material(String item, int required, int remaining) {
	}

	/** 合っている割合（0〜1）。 */
	public double ratio() {
		return total == 0 ? 0 : (double) matched / total;
	}

	private static void write(RegistryFriendlyByteBuf buf, MarkerView v) {
		BlueprintComponent.STREAM_CODEC.encode(buf, v.blueprint);
		buf.writeVarInt(v.matched);
		buf.writeVarInt(v.total);
		buf.writeVarInt(v.materials.size());
		for (Material m : v.materials) {
			buf.writeUtf(m.item(), 256);
			buf.writeVarInt(m.required());
			buf.writeVarInt(m.remaining());
		}
		buf.writeBoolean(v.instant);
		buf.writeBoolean(v.free);
		buf.writeUtf(v.notice, 128);
	}

	private static MarkerView read(RegistryFriendlyByteBuf buf) {
		BlueprintComponent bp = BlueprintComponent.STREAM_CODEC.decode(buf);
		int matched = buf.readVarInt();
		int total = buf.readVarInt();
		int n = Math.min(buf.readVarInt(), MATERIAL_LIMIT);
		List<Material> materials = new ArrayList<>(n);
		for (int i = 0; i < n; i++) materials.add(new Material(buf.readUtf(256), buf.readVarInt(), buf.readVarInt()));
		boolean instant = buf.readBoolean();
		boolean free = buf.readBoolean();
		String notice = buf.readUtf(128);
		return new MarkerView(bp, matched, total, materials, instant, free, notice);
	}
}
