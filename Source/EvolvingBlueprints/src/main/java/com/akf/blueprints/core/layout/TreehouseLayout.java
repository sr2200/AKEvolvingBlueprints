package com.akf.blueprints.core.layout;

import static com.akf.blueprints.core.layout.BuildingRole.*;

import com.akf.blueprints.core.shared.gene.GeneSpec;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.gene.KindSpec;
import com.akf.blueprints.core.shared.grid.Cell;
import com.akf.blueprints.core.shared.grid.Dir;
import com.akf.blueprints.core.shared.grid.Pos;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * ツリーハウスの組み立て（段階12g、R61、Q46、design.md 2.17）。小さな小屋を幹の上に持ち上げ、扉の前にはしごを付け、屋根のまわりに葉を茂らせる。
 * 小屋の遺伝子はそのまま使い、幹の高さ・太さ・葉の量を足す。
 */
public final class TreehouseLayout implements LayoutBuilder {
	public static final String ID = "treehouse";
	public static final Site MIN_SITE = new Site(9, 9, 12);
	/** 幹の高さ（小屋の床まで）。 */
	static final int MIN_LIFT = 2;

	private static final Set<BuildingRole> ROOF_ROLES = EnumSet.of(ROOF, ROOF_EDGE, ROOF_TOP, ROOF_TRIM, ROOF_TRIM_EDGE, ROOF_TRIM_TOP);

	private final PresetLayout hut;
	private final KindSpec spec;

	TreehouseLayout(PresetLayout hut) {
		this.hut = hut;
		List<GeneSpec> genes = new ArrayList<>(hut.defaultSpec().genes());
		genes.add(GeneSpec.of("tree_height", "shape", 3, 8, 4));
		genes.add(GeneSpec.of("trunk_size", "shape", 1, 2, 1));
		genes.add(GeneSpec.of("canopy", "decoration", 0, 2, 1));
		spec = new KindSpec(ID, genes);
	}

	/** 上に置く小屋。 */
	PresetLayout hut() {
		return hut;
	}

	@Override
	public String id() {
		return ID;
	}

	@Override
	public KindSpec defaultSpec() {
		return spec;
	}

	@Override
	public Site minSite() {
		return MIN_SITE;
	}

	@Override
	public Layout build(Genome genome, Site site, MaterialLookup materials) {
		List<String> fixes = new ArrayList<>();
		int lift = Math.max(3, Math.min(8, genome.get("tree_height", 4)));
		int trunk = Math.max(1, Math.min(2, genome.get("trunk_size", 1)));
		int canopy = Math.max(0, Math.min(2, genome.get("canopy", 1)));
		boolean tall = false;
		while (lift > MIN_LIFT && site.height() - lift < hut.minSite().height()) {
			lift--;
			tall = true;
		}
		if (tall) fixes.add("fit_height");
		// まわりに1マスあける（はしごと葉の場所）
		Site hs = new Site(site.width() - 2, site.depth() - 2, site.height() - lift);
		Layout l = Embed.shift(hut.build(genome, hs, materials), site, 1, lift, 1, fixes);
		RoleGrid g = l.grid();
		Object[] d = Presets.door(g);
		if (d == null) return l;
		int[] p = (int[]) d[0];
		Dir out = (Dir) d[1];
		int floorY = p[1] - 1;

		// 幹：床の真ん中の下。太さ 2 なら 2×2
		int[] bb = {Integer.MAX_VALUE, -1, Integer.MAX_VALUE, -1};
		for (int x = 0; x < g.width(); x++) {
			for (int z = 0; z < g.depth(); z++) {
				if (g.role(x, floorY, z) == FLOOR || g.role(x, floorY, z) == FRAME) {
					bb[0] = Math.min(bb[0], x);
					bb[1] = Math.max(bb[1], x);
					bb[2] = Math.min(bb[2], z);
					bb[3] = Math.max(bb[3], z);
				}
			}
		}
		int cx = (bb[0] + bb[1]) / 2, cz = (bb[2] + bb[3]) / 2;
		for (int x = cx; x < cx + trunk; x++) for (int z = cz; z < cz + trunk; z++) for (int y = 0; y < floorY; y++) g.set(x, y, z, TRUNK);

		// はしご：扉の前。後ろ（扉の下）に柱を立てて、はしごを付ける
		int lx = p[0] + out.dx(), lz = p[2] + out.dz();
		for (int y = 0; y < floorY; y++) g.set(p[0], y, p[2], FRAME);
		for (int y = 1; y <= floorY; y++) g.set(lx, y, lz, Cell.of(LADDER, out));
		for (int y = floorY + 1; y <= floorY + 2 && y < g.height(); y++) {
			if (!((BuildingRole) g.role(lx, y, lz)).passable()) g.set(lx, y, lz, AIR);
		}

		// 葉：屋根から 1マス（多い時は 2マス。外側はまばら）の空いた所。屋根の軒の高さより上だけ
		if (canopy > 0) {
			List<int[]> roof = new ArrayList<>();
			g.forEach((x, y, z, c) -> {
				if (c.role() instanceof BuildingRole r && ROOF_ROLES.contains(r)) roof.add(new int[] {x, y, z});
			});
			int low = roof.stream().mapToInt(q -> q[1]).min().orElse(g.height());
			List<int[]> leaves = new ArrayList<>();
			g.forEach((x, y, z, c) -> {
				if (c.role() != KEEP || y < low) return;
				int best = Integer.MAX_VALUE;
				for (int[] q : roof) best = Math.min(best, Math.max(Math.abs(q[0] - x), Math.max(Math.abs(q[1] - y), Math.abs(q[2] - z))));
				if (best <= 1 || best <= canopy && Math.floorMod(x * 7 + y * 13 + z * 5, 3) != 0) leaves.add(new int[] {x, y, z});
			});
			for (int[] q : leaves) g.set(q[0], q[1], q[2], LEAVES);
		}
		DecorSupport.prune(g);
		return new Layout(g, new Pos(lx, 1, lz), l.rooms(), l.inside(), l.materials(), l.fixes());
	}
}
