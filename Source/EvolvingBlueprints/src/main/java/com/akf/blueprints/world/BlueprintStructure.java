package com.akf.blueprints.world;

import com.akf.blueprints.core.layout.Layout;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import com.akf.blueprints.core.shared.grid.Rotation;
import net.minecraft.SharedConstants;
import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 設計図を、バニラの構造物（{@code StructureTemplate} と、その NBT）にする（design.md 8章、R92）。AK Trade Expansion の村の建物を
 * 設計図の見た目で建てる時に使う。向きは北向き（正面＝扉の側が {@code z = 0}）にする：組み立ては正面が南なので、180 度回す。
 * {@code KEEP} の所（何でもよい所）は書かない（構造物を置いても、そこは変わらない）。{@code AIR} の所は空気を書く。
 * 旗の模様（R54）はブロックエンティティの NBT にする。ガラス板・フェンスのつながりは、置いた時にまわりを見て決まる。
 */
public final class BlueprintStructure {
	private BlueprintStructure() {
	}

	/** 構造物の NBT（構造物ファイルと同じ形）。 */
	public static CompoundTag toNbt(BuiltBlueprint built) {
		Layout layout = built.rotated(Rotation.CLOCKWISE_180);
		RoleGrid grid = layout.grid();
		PaletteResolver resolver = built.resolver();
		List<BlockState> palette = new ArrayList<>();
		Map<BlockState, Integer> ids = new HashMap<>();
		ListTag blocks = new ListTag();
		grid.forEach((x, y, z, cell) -> {
			BlockState state = resolver.state(cell);
			if (state == null) return; // KEEP
			Integer id = ids.get(state);
			if (id == null) {
				id = palette.size();
				palette.add(state);
				ids.put(state, id);
			}
			CompoundTag block = new CompoundTag();
			block.put("pos", xyz(x, y, z));
			block.putInt("state", id);
			PaletteResolver.BannerLayer banner = resolver.banner(cell);
			if (banner != null) block.put("nbt", banner(banner));
			blocks.add(block);
		});
		ListTag paletteTag = new ListTag();
		for (BlockState state : palette) paletteTag.add(NbtUtils.writeBlockState(state));
		CompoundTag root = new CompoundTag();
		root.put("size", xyz(grid.width(), grid.height(), grid.depth()));
		root.put("palette", paletteTag);
		root.put("blocks", blocks);
		root.put("entities", new ListTag());
		root.putInt("DataVersion", SharedConstants.getCurrentVersion().dataVersion().version());
		return root;
	}

	/** 構造物（北向き）。 */
	public static StructureTemplate template(HolderGetter<Block> blocks, BuiltBlueprint built) {
		return StructureTemplate.load(blocks, toNbt(built));
	}

	/** 旗のブロックエンティティの NBT（模様1つ）。 */
	static CompoundTag banner(PaletteResolver.BannerLayer layer) {
		CompoundTag tag = new CompoundTag();
		tag.putString("id", "minecraft:banner");
		ListTag patterns = new ListTag();
		CompoundTag p = new CompoundTag();
		p.putString("pattern", layer.pattern());
		p.putString("color", layer.color().getSerializedName());
		patterns.add(p);
		tag.put("patterns", patterns);
		return tag;
	}

	private static ListTag xyz(int x, int y, int z) {
		ListTag list = new ListTag();
		list.add(IntTag.valueOf(x));
		list.add(IntTag.valueOf(y));
		list.add(IntTag.valueOf(z));
		return list;
	}
}
