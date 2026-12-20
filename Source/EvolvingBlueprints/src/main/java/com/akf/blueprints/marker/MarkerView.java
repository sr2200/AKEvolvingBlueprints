package com.akf.blueprints.marker;

import com.akf.blueprints.item.BlueprintComponent;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

/**
 * 建築の印の画面に出すもの（design.md 4.3・4.4 {@code MarkerStateS2C}）。サーバーが数えて送り、クライアントは表示だけに使う。
 *
 * @param blueprint  設計図（名前を出すため）
 * @param matched    合っているマスの数
 * @param total      数えるマスの数（0 なら、種類が見つからないか、まだ数えていない）
 * @param materials  要る材料（多い順）
 * @param instant    「一度に建てる」を使えるか（クリエイティブ）
 * @param free       材料を使わずに建てるか（クリエイティブ）
 * @param notice     断った訳の翻訳キー（無ければ空）
 * @param auto       自動で建てるの状態（R85、design.md 2.24）
 * @param previous   改築の時の前の設計図（R120。改築でなければ空）
 */
public record MarkerView(BlueprintComponent blueprint, int matched, int total, List<Material> materials, boolean instant, boolean free, String notice, Auto auto,
		Optional<BlueprintComponent> previous) {
	/** 自動で建てるの状態。 */
	public enum AutoState {
		/** 止まっている。 */
		OFF,
		/** 建てている。 */
		RUNNING,
		/** 材料が箱に無くて待っている。 */
		WAITING,
		/** 材料の箱が無い。 */
		NO_CHEST
	}

	/**
	 * 自動で建てる（R85）。
	 *
	 * @param available        使えるか（クリエイティブでなく、速さが 0 でない）
	 * @param state            状態
	 * @param speed            1秒に置くブロックの数
	 * @param remainingSeconds 残りの時間（秒。合っていないマスの数 ÷ 速さ）
	 * @param waitingItem      待っている材料のアイテムの ID（無ければ空）
	 */
	public record Auto(boolean available, AutoState state, double speed, int remainingSeconds, String waitingItem) {
		public static final Auto NONE = new Auto(false, AutoState.OFF, 0, 0, "");

		/** 動いているか（待っている・箱が無い時も含む）。 */
		public boolean running() {
			return state != AutoState.OFF;
		}
	}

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
		buf.writeBoolean(v.auto.available());
		buf.writeEnum(v.auto.state());
		buf.writeDouble(v.auto.speed());
		buf.writeVarInt(v.auto.remainingSeconds());
		buf.writeUtf(v.auto.waitingItem(), 256);
		buf.writeBoolean(v.previous.isPresent());
		v.previous.ifPresent(p -> BlueprintComponent.STREAM_CODEC.encode(buf, p));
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
		Auto auto = new Auto(buf.readBoolean(), buf.readEnum(AutoState.class), buf.readDouble(), buf.readVarInt(), buf.readUtf(256));
		Optional<BlueprintComponent> previous = buf.readBoolean() ? Optional.of(BlueprintComponent.STREAM_CODEC.decode(buf)) : Optional.empty();
		return new MarkerView(bp, matched, total, materials, instant, free, notice, auto, previous);
	}
}
