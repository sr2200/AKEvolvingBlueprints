package com.akf.blueprints.export;

import com.akf.blueprints.core.export.PackedIndexArray;
import com.akf.blueprints.world.BlueprintStates;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 設計図を Litematica の設計図ファイル（{@code .litematic}）にする（design.md 2.10、R33）。バニラの NBT の読み書きだけを使い、
 * Litematica には依存しない。形は Litematica 0.29（Minecraft 26.3）の {@code Version} 7・{@code SubVersion} 1 に合わせる（Q18）。
 * 領域は1つで、大きさは敷地の大きさ。{@code KEEP} の所と {@code AIR} の所は、どちらも空気で書く（Q19）。
 */
public final class LitematicWriter {
	public static final int VERSION = 7;
	public static final int SUB_VERSION = 1;
	public static final String EXTENSION = ".litematic";
	/** ファイル名にする名前の長さの上。 */
	private static final int NAME_LIMIT = 64;

	/**
	 * 書き出す中身。
	 *
	 * @param name        設計図の名前（領域の名前にもする）
	 * @param author      作った人の名前（無ければ空）
	 * @param description 説明
	 * @param time        作った時（1970 年からのミリ秒）
	 */
	public record Schematic(String name, String author, String description, BlueprintStates states, long time) {
	}

	private LitematicWriter() {
	}

	/** NBT にする。 */
	public static CompoundTag toNbt(Schematic s) {
		BlueprintStates st = s.states();
		int volume = st.width() * st.height() * st.depth();

		// 一覧（0 番は空気）と、マスごとの番号
		List<BlockState> palette = new ArrayList<>();
		Map<BlockState, Integer> ids = new HashMap<>();
		BlockState air = Blocks.AIR.defaultBlockState();
		palette.add(air);
		ids.put(air, 0);
		int[] indices = new int[volume];
		int blocks = 0;
		for (int i = 0; i < volume; i++) {
			BlockState state = st.states()[i];
			if (state.isAir()) state = air; // 洞窟の空気なども空気にそろえる
			else blocks++;
			Integer id = ids.get(state);
			if (id == null) {
				id = palette.size();
				palette.add(state);
				ids.put(state, id);
			}
			indices[i] = id;
		}
		int bits = PackedIndexArray.bitsFor(palette.size());
		ListTag paletteTag = new ListTag();
		for (BlockState state : palette) paletteTag.add(NbtUtils.writeBlockState(state));

		String regionName = s.name().isBlank() ? "blueprint" : s.name();
		CompoundTag region = new CompoundTag();
		region.put("Position", xyz(0, 0, 0));
		region.put("Size", xyz(st.width(), st.height(), st.depth()));
		region.put("BlockStatePalette", paletteTag);
		region.put("BlockStates", new LongArrayTag(PackedIndexArray.pack(indices, bits)));
		region.put("TileEntities", tileEntities(st));
		region.put("Entities", new ListTag());
		region.put("PendingBlockTicks", new ListTag());
		region.put("PendingFluidTicks", new ListTag());
		CompoundTag regions = new CompoundTag();
		regions.put(regionName, region);

		CompoundTag meta = new CompoundTag();
		meta.putString("Name", s.name());
		meta.putString("Author", s.author());
		meta.putString("Description", s.description());
		meta.putInt("RegionCount", 1);
		meta.putInt("TotalVolume", volume);
		meta.putInt("TotalBlocks", blocks);
		meta.putLong("TimeCreated", s.time());
		meta.putLong("TimeModified", s.time());
		meta.put("EnclosingSize", xyz(st.width(), st.height(), st.depth()));

		CompoundTag root = new CompoundTag();
		root.putInt("MinecraftDataVersion", SharedConstants.getCurrentVersion().dataVersion().version());
		root.putInt("Version", VERSION);
		root.putInt("SubVersion", SUB_VERSION);
		root.put("Metadata", meta);
		root.put("Regions", regions);
		return root;
	}

	/** 旗の模様（R54）：旗のブロックエンティティ（{@code minecraft:banner}）に模様を書く。並びの中の位置で置く。 */
	static ListTag tileEntities(BlueprintStates st) {
		ListTag list = new ListTag();
		st.banners().forEach((i, layer) -> {
			int x = i % st.width(), z = (i / st.width()) % st.depth(), y = i / (st.width() * st.depth());
			CompoundTag tag = new CompoundTag();
			tag.putString("id", "minecraft:banner");
			tag.putInt("x", x);
			tag.putInt("y", y);
			tag.putInt("z", z);
			ListTag patterns = new ListTag();
			CompoundTag p = new CompoundTag();
			p.putString("pattern", layer.pattern());
			p.putString("color", layer.color().getSerializedName());
			patterns.add(p);
			tag.put("patterns", patterns);
			list.add(tag);
		});
		return list;
	}

	private static CompoundTag xyz(int x, int y, int z) {
		CompoundTag tag = new CompoundTag();
		tag.putInt("x", x);
		tag.putInt("y", y);
		tag.putInt("z", z);
		return tag;
	}

	/** ファイル名に使える形にする（使えない文字は {@code _}。空なら {@code blueprint}）。拡張子は付けない。 */
	public static String fileName(String name) {
		String cleaned = name.strip().replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", "_").replaceAll("^\\.+", "_");
		if (cleaned.length() > NAME_LIMIT) cleaned = cleaned.substring(0, NAME_LIMIT);
		cleaned = cleaned.strip();
		if (cleaned.isEmpty()) return "blueprint";
		// Windows で使えない名前
		if (cleaned.toUpperCase().matches("(CON|PRN|AUX|NUL|COM[0-9]|LPT[0-9])(\\..*)?")) cleaned = "_" + cleaned;
		return cleaned;
	}

	/** {@code dir} の中で、まだ無いファイルの場所（同じ名前があれば {@code _2}・{@code _3}… を付ける。上書きしない）。 */
	public static Path freePath(Path dir, String name) {
		String base = fileName(name);
		Path path = dir.resolve(base + EXTENSION);
		for (int n = 2; Files.exists(path); n++) path = dir.resolve(base + "_" + n + EXTENSION);
		return path;
	}

	/** {@code dir} に書く（フォルダが無ければ作る）。書いたファイルの場所を返す。 */
	public static Path write(Path dir, Schematic s) throws IOException {
		Files.createDirectories(dir);
		Path path = freePath(dir, s.name());
		NbtIo.writeCompressed(toNbt(s), path);
		return path;
	}
}
