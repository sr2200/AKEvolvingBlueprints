package com.akf.blueprints.export;

import com.akf.blueprints.core.export.PackedIndexArray;
import com.akf.blueprints.core.fit.BoxTrim;
import com.akf.blueprints.core.fit.ShapeGrid;
import com.akf.blueprints.core.layout.Site;
import com.akf.blueprints.fit.BlockShapes;
import java.io.IOException;
import java.nio.file.Path;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * Litematica の設計図ファイル（{@code .litematic}）を読む（design.md 2.29「読み方」、R108）。{@link LitematicWriter} の逆。
 * 領域が2つ以上ならまとめ、空気だけの外まわりと地面の段を外す。ブロックエンティティ・エンティティ・予約した更新は読まない。
 */
public final class LitematicReader {
	/** 読める {@code Version} の下と上。 */
	public static final int MIN_VERSION = 4;
	public static final int MAX_VERSION = 7;
	/** 読む前に断る、まとめた箱のマスの数の上（大きすぎるファイルで止まらないように）。 */
	static final long VOLUME_LIMIT = 8_000_000L;

	/** 断る訳（翻訳キー {@code screen.ak_blueprints.desk.import.error.<訳>}）。 */
	public static final class ImportException extends Exception {
		private final String reason;

		public ImportException(String reason) {
			super(reason);
			this.reason = reason;
		}

		public String reason() {
			return reason;
		}
	}

	/**
	 * 読んだ建物（空気だけの外まわりと地面の段を外した箱）。並ぶ順は x → z → y。
	 *
	 * @param states        ブロック（null は知らないブロック。ほかの Mod の物）
	 * @param groundRemoved いちばん下の段を地面として外した
	 */
	public record Imported(String name, int width, int height, int depth, @Nullable BlockState[] states, boolean groundRemoved) {
		public int index(int x, int y, int z) {
			return (y * depth + z) * width + x;
		}

		public @Nullable BlockState get(int x, int y, int z) {
			return states[index(x, y, z)];
		}

		/** 形の種類の格子。 */
		public ShapeGrid shape() {
			ShapeGrid g = new ShapeGrid(width, height, depth);
			for (int y = 0; y < height; y++) {
				for (int z = 0; z < depth; z++) {
					for (int x = 0; x < width; x++) g.set(x, y, z, BlockShapes.of(get(x, y, z)));
				}
			}
			return g;
		}

		/** 机の敷地にした時の大きさ（建物の箱 ＋ まわり 1マス。高さは 1段足す）。 */
		public Site site() {
			return new Site(width + 2, depth + 2, height + 1);
		}
	}

	private LitematicReader() {
	}

	/** ファイルを読む。 */
	public static Imported read(Path file) throws ImportException {
		CompoundTag root;
		try {
			root = NbtIo.readCompressed(file, NbtAccounter.create(64L * 1024 * 1024));
		} catch (IOException | RuntimeException e) {
			throw new ImportException("unreadable");
		}
		String name = file.getFileName().toString();
		if (name.endsWith(LitematicWriter.EXTENSION)) name = name.substring(0, name.length() - LitematicWriter.EXTENSION.length());
		return read(root, name);
	}

	/** NBT を読む。 */
	public static Imported read(CompoundTag root, String name) throws ImportException {
		int version = root.getIntOr("Version", -1);
		if (version < MIN_VERSION || version > MAX_VERSION) throw new ImportException("format");
		CompoundTag regions = root.getCompoundOrEmpty("Regions");
		// 領域の箱をまとめる（Size は負のことがある：Position と合わせて小さい方の角を出す）
		int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
		boolean any = false;
		for (String key : regions.keySet()) {
			int[] box = regionBox(regions.getCompoundOrEmpty(key));
			if (box == null) continue;
			any = true;
			minX = Math.min(minX, box[0]);
			minY = Math.min(minY, box[1]);
			minZ = Math.min(minZ, box[2]);
			maxX = Math.max(maxX, box[0] + box[3] - 1);
			maxY = Math.max(maxY, box[1] + box[4] - 1);
			maxZ = Math.max(maxZ, box[2] + box[5] - 1);
		}
		if (!any) throw new ImportException("empty");
		int w = maxX - minX + 1, h = maxY - minY + 1, d = maxZ - minZ + 1;
		if ((long) w * h * d > VOLUME_LIMIT) throw new ImportException("too_big");
		BlockState[] all = new BlockState[w * h * d];
		boolean[] filled = new boolean[all.length];
		for (String key : regions.keySet()) {
			CompoundTag region = regions.getCompoundOrEmpty(key);
			int[] box = regionBox(region);
			if (box == null) continue;
			readRegion(region, box, minX, minY, minZ, w, d, all, filled);
		}
		BoxTrim.Box box = BoxTrim.box(w, h, d, new BoxTrim.Cells() {
			@Override
			public boolean filled(int i) {
				return filled[i];
			}

			@Override
			public boolean ground(int i) {
				return filled[i] && BlockShapes.ground(all[i]);
			}
		});
		if (box == null) throw new ImportException("empty");
		BlockState[] out = new BlockState[box.width() * box.height() * box.depth()];
		for (int y = 0; y < box.height(); y++) {
			for (int z = 0; z < box.depth(); z++) {
				for (int x = 0; x < box.width(); x++) {
					int from = ((y + box.y0()) * d + (z + box.z0())) * w + (x + box.x0());
					out[(y * box.depth() + z) * box.width() + x] = filled[from] ? all[from] : Blocks.AIR.defaultBlockState();
				}
			}
		}
		return new Imported(name, box.width(), box.height(), box.depth(), out, box.groundRemoved());
	}

	/**
	 * 机の敷地に入るか。入らなければ断る訳（{@code too_big}・{@code too_small}）。建物は回して当てるので、幅と奥行きは入れかえてよい。
	 * 敷地はまわり 1マスを足すが、上限に収める（少し小さくなる）ので、建物の箱が上限に入れば断らない。
	 *
	 * @param min 種類の敷地の最小
	 * @param max 机の敷地の上限（{@code DeskRules.maxSite}）
	 */
	public static @Nullable String checkSize(Imported imported, Site min, Site max) {
		int big = Math.max(imported.width(), imported.depth()), small = Math.min(imported.width(), imported.depth());
		if (big > Math.max(max.width(), max.depth()) || small > Math.min(max.width(), max.depth()) || imported.height() > max.height()) return "too_big";
		if (small + 2 < Math.min(min.width(), min.depth())) return "too_small";
		return null;
	}

	/**
	 * 一覧の1つを、今の Minecraft の書き方（{@code id}・{@code properties}）にする。前の版の Minecraft で作ったファイルは
	 * {@code Name}・{@code Properties} で書いてある。
	 */
	static CompoundTag paletteEntry(CompoundTag entry) {
		if (entry.contains("id") || !entry.contains("Name")) return entry;
		CompoundTag out = new CompoundTag();
		out.putString("id", entry.getStringOr("Name", ""));
		entry.getCompound("Properties").ifPresent(p -> out.put("properties", p.copy()));
		return out;
	}

	/** 領域の箱 {@code {x, y, z, 幅, 高さ, 奥行き}}（小さい方の角と大きさ）。大きさが 0 なら null。 */
	static int @Nullable [] regionBox(CompoundTag region) {
		CompoundTag pos = region.getCompoundOrEmpty("Position"), size = region.getCompoundOrEmpty("Size");
		int sx = size.getIntOr("x", 0), sy = size.getIntOr("y", 0), sz = size.getIntOr("z", 0);
		if (sx == 0 || sy == 0 || sz == 0) return null;
		int px = pos.getIntOr("x", 0), py = pos.getIntOr("y", 0), pz = pos.getIntOr("z", 0);
		return new int[] {sx < 0 ? px + sx + 1 : px, sy < 0 ? py + sy + 1 : py, sz < 0 ? pz + sz + 1 : pz, Math.abs(sx), Math.abs(sy), Math.abs(sz)};
	}

	private static void readRegion(CompoundTag region, int[] box, int minX, int minY, int minZ, int w, int d, BlockState[] all, boolean[] filled)
			throws ImportException {
		ListTag paletteTag = region.getListOrEmpty("BlockStatePalette");
		if (paletteTag.isEmpty()) throw new ImportException("format");
		BlockState[] palette = new BlockState[paletteTag.size()];
		boolean[] air = new boolean[palette.length];
		for (int i = 0; i < palette.length; i++) {
			CompoundTag entry = paletteEntry(paletteTag.getCompoundOrEmpty(i));
			Identifier id = Identifier.tryParse(entry.getStringOr("id", ""));
			if (id == null || BuiltInRegistries.BLOCK.getOptional(id).isEmpty()) {
				palette[i] = null; // 知らないブロック：全部のブロックとして扱う
				continue;
			}
			palette[i] = NbtUtils.readBlockState(BuiltInRegistries.BLOCK, entry);
			air[i] = palette[i].isAir();
		}
		long[] packed = region.getLongArray("BlockStates").orElse(new long[0]);
		int bits = PackedIndexArray.bitsFor(palette.length);
		long volume = (long) box[3] * box[4] * box[5];
		if (packed.length < PackedIndexArray.longCount((int) volume, bits)) throw new ImportException("format");
		int i = 0;
		for (int y = 0; y < box[4]; y++) {
			for (int z = 0; z < box[5]; z++) {
				for (int x = 0; x < box[3]; x++, i++) {
					int p = PackedIndexArray.get(packed, bits, i);
					if (p >= palette.length) throw new ImportException("format");
					if (air[p]) continue;
					int at = ((box[1] - minY + y) * d + (box[2] - minZ + z)) * w + (box[0] - minX + x);
					all[at] = palette[p];
					filled[at] = true;
				}
			}
		}
	}
}
