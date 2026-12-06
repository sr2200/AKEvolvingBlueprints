package com.akf.blueprints.world;

import com.akf.blueprints.core.layout.MemberRole;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.grid.Cell;
import com.akf.blueprints.data.PaletteDef;
import java.util.List;
import java.util.Map;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * 区画図（R55、design.md 2.17）のブロックへの置き換え。建物のマス（{@link MemberRole}）は、その設計図の置き換えで、
 * 道と広場の物は区画図の材料の組で置く。
 */
public final class VillageResolver extends PaletteResolver {
	/** 枠ごとの建物の置き換え（空の枠は null）。 */
	private final List<PaletteResolver> members;

	public VillageResolver(PaletteDef palette, Map<String, Integer> genes, Genome genome, List<PaletteResolver> members) {
		super(palette, genes, genome);
		this.members = java.util.Collections.unmodifiableList(new java.util.ArrayList<>(members));
	}

	private @Nullable PaletteResolver member(Cell cell) {
		if (!(cell.role() instanceof MemberRole m) || m.member() < 0 || m.member() >= members.size()) return null;
		return members.get(m.member());
	}

	private static Cell unwrap(Cell cell) {
		return cell.role() instanceof MemberRole m ? new Cell(m.role(), cell.facing(), cell.corner()) : cell;
	}

	@Override
	public @Nullable BannerLayer banner(Cell cell) {
		PaletteResolver r = member(cell);
		return r != null ? r.banner(unwrap(cell)) : cell.role() instanceof MemberRole ? null : super.banner(cell);
	}

	@Override
	public BlockState state(Cell cell) {
		PaletteResolver r = member(cell);
		return r != null ? r.state(unwrap(cell)) : super.state(unwrap(cell));
	}

	@Override
	public String itemId(Cell cell) {
		PaletteResolver r = member(cell);
		return r != null ? r.itemId(unwrap(cell)) : super.itemId(unwrap(cell));
	}
}
