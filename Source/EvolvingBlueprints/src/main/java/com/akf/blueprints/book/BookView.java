package com.akf.blueprints.book;

import com.akf.blueprints.item.BlueprintComponent;
import com.akf.blueprints.world.BlueprintBookData;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * 設計図帳の画面に出すもの（design.md 4.3・4.4 {@code BookS2C}）。
 *
 * @param owner         だれの設計図帳か（名前）
 * @param editable      お気に入りを変えられるか（自分の設計図帳の時だけ）
 * @param book          記録
 * @param favoriteLimit お気に入りの数の上
 * @param nearDesk      机のそばにいるか（お気に入りから設計図にできる）
 * @param notice        知らせの翻訳キー（無ければ空）
 */
public record BookView(String owner, boolean editable, BlueprintBookData.Book book, int favoriteLimit, boolean nearDesk, String notice) {
	public static final Codec<BookView> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.STRING.fieldOf("owner").forGetter(BookView::owner),
			Codec.BOOL.fieldOf("editable").forGetter(BookView::editable),
			BlueprintBookData.Book.CODEC.fieldOf("book").forGetter(BookView::book),
			Codec.INT.fieldOf("favorite_limit").forGetter(BookView::favoriteLimit),
			Codec.BOOL.fieldOf("near_desk").forGetter(BookView::nearDesk),
			Codec.STRING.fieldOf("notice").forGetter(BookView::notice)
	).apply(i, BookView::new));
	public static final StreamCodec<ByteBuf, BookView> STREAM_CODEC = ByteBufCodecs.fromCodecTrusted(CODEC);

	public List<BlueprintComponent> favorites() {
		return book.favorites();
	}
}
