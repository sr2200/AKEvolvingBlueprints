package com.akf.blueprints.world;

import com.akf.blueprints.AkBlueprints;
import com.akf.blueprints.item.BlueprintComponent;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * 完成した家の記録（R120、design.md 2.33）。完成して印が消えた家を覚えておき、あとで新しい設計図を家のブロックに使うと、
 * その家の改築にする（印を前の場所に置き直す）。ワールド全体で1つ（サーバーの保存データ {@code ak_blueprints:houses}）。
 * 古い物から捨てる（{@link #LIMIT}）。
 */
public final class HouseRecords extends SavedData {
	/** 覚える家の数（古い物から捨てる）。 */
	public static final int LIMIT = 1024;

	/**
	 * 1軒の家。
	 *
	 * @param dimension 次元
	 * @param marker    印のあった場所
	 * @param blueprint 建てた設計図
	 * @param origin    敷地の北西の下の角（土台を伸ばす前）
	 * @param front     正面の向き
	 * @param fill      土台を伸ばした深さ（R118。空なら伸ばしていない）
	 * @param width     回した後の幅
	 * @param depth     回した後の奥行き
	 * @param height    高さ
	 */
	public record House(ResourceKey<Level> dimension, BlockPos marker, BlueprintComponent blueprint, BlockPos origin, Direction front, List<Integer> fill,
			int width, int depth, int height) {
		public static final Codec<House> CODEC = RecordCodecBuilder.create(i -> i.group(
				ResourceKey.codec(Registries.DIMENSION).fieldOf("dimension").forGetter(House::dimension),
				BlockPos.CODEC.fieldOf("marker").forGetter(House::marker),
				BlueprintComponent.CODEC.fieldOf("blueprint").forGetter(House::blueprint),
				BlockPos.CODEC.fieldOf("origin").forGetter(House::origin),
				Direction.CODEC.fieldOf("front").forGetter(House::front),
				Codec.INT.listOf().optionalFieldOf("ground_fill", List.of()).forGetter(House::fill),
				Codec.INT.fieldOf("width").forGetter(House::width),
				Codec.INT.fieldOf("depth").forGetter(House::depth),
				Codec.INT.fieldOf("height").forGetter(House::height)
		).apply(i, House::new));

		public House {
			fill = List.copyOf(fill);
		}

		/** 家の敷地の中か（土台を伸ばした所も入れる）。 */
		public boolean contains(ResourceKey<Level> dim, BlockPos pos) {
			if (!dimension.equals(dim)) return false;
			int depthBelow = fill.stream().mapToInt(Integer::intValue).max().orElse(0);
			int x = pos.getX() - origin.getX(), y = pos.getY() - origin.getY(), z = pos.getZ() - origin.getZ();
			return x >= 0 && z >= 0 && x < width && z < depth && y >= -depthBelow && y < height;
		}

		public int[] fillArray() {
			return fill.stream().mapToInt(Integer::intValue).toArray();
		}
	}

	private static final Codec<HouseRecords> CODEC = RecordCodecBuilder.create(i -> i.group(
			House.CODEC.listOf().optionalFieldOf("houses", List.of()).forGetter(d -> d.houses)
	).apply(i, HouseRecords::new));

	public static final SavedDataType<HouseRecords> TYPE = new SavedDataType<>(AkBlueprints.id("houses"), HouseRecords::new, CODEC, null);

	private final List<House> houses;

	public HouseRecords() {
		this(List.of());
	}

	private HouseRecords(List<House> houses) {
		this.houses = new ArrayList<>(houses);
	}

	public static HouseRecords get(MinecraftServer server) {
		return server.getDataStorage().computeIfAbsent(TYPE);
	}

	/** 家を覚える。同じ印の場所の家があれば置きかえる。 */
	public void add(House house) {
		houses.removeIf(h -> h.dimension().equals(house.dimension()) && h.marker().equals(house.marker()));
		houses.add(house);
		while (houses.size() > LIMIT) houses.removeFirst();
		setDirty();
	}

	/** {@code pos} を敷地に含む家（新しい物から探す）。 */
	public Optional<House> at(ResourceKey<Level> dim, BlockPos pos) {
		for (int i = houses.size() - 1; i >= 0; i--) {
			if (houses.get(i).contains(dim, pos)) return Optional.of(houses.get(i));
		}
		return Optional.empty();
	}

	public void remove(House house) {
		if (houses.remove(house)) setDirty();
	}

	/** テスト用。 */
	public int size() {
		return houses.size();
	}
}
