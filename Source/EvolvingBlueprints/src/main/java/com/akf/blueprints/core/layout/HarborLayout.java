package com.akf.blueprints.core.layout;

import static com.akf.blueprints.core.layout.BuildingRole.*;

import com.akf.blueprints.core.shared.gene.GeneSpec;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.gene.KindSpec;
import com.akf.blueprints.core.shared.grid.Cell;
import com.akf.blueprints.core.shared.grid.Pos;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import java.util.ArrayList;
import java.util.List;

/**
 * 港の倉庫の組み立て（段階12g、R61、design.md 2.17）。倉庫（高い土台の納屋）を奥に置き、正面の出入口から敷地の端まで、
 * 床の高さの桟橋（幅3）を出す。桟橋の両はしの下に柱、手すりを付けられる。
 */
public final class HarborLayout implements LayoutBuilder {
	public static final String ID = "harbor";
	/** 桟橋の幅。 */
	static final int PIER_WIDTH = 3;

	private final PresetLayout warehouse;
	private final KindSpec spec;

	HarborLayout(PresetLayout warehouse) {
		this.warehouse = warehouse;
		List<GeneSpec> genes = new ArrayList<>(warehouse.defaultSpec().genes());
		genes.add(GeneSpec.of("pier_length", "shape", 0, 8, 3));
		genes.add(GeneSpec.of("pier_rail", "decoration", 0, 1, 1));
		spec = new KindSpec(ID, genes);
	}

	/** 倉庫。 */
	PresetLayout warehouse() {
		return warehouse;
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
		return warehouse.minSite();
	}

	@Override
	public Layout build(Genome genome, Site site, MaterialLookup materials) {
		List<String> fixes = new ArrayList<>();
		int length = Math.max(0, Math.min(8, genome.get("pier_length", 3)));
		boolean rail = genome.get("pier_rail", 1) > 0;
		int min = warehouse.minSite().depth();
		if (site.depth() - length < min) {
			length = Math.max(0, site.depth() - min);
			fixes.add("fit_site");
		}
		Site ws = new Site(site.width(), site.depth() - length, site.height());
		Layout l = Embed.shift(warehouse.build(genome, ws, materials), site, 0, 0, 0, fixes);
		if (length == 0) return l;
		RoleGrid g = l.grid();
		// 倉庫の正面（いちばん手前の柱の列）と、床の高さ
		int[] bb = {Integer.MAX_VALUE, -1, -1};
		g.forEach((x, y, z, c) -> {
			if (y >= 1 && c.role() == FRAME) {
				bb[0] = Math.min(bb[0], x);
				bb[1] = Math.max(bb[1], x);
				bb[2] = Math.max(bb[2], z);
			}
		});
		if (bb[1] < 0) return l;
		int cx = (bb[0] + bb[1]) / 2, front = bb[2];
		int floorY = 0;
		for (int y = 0; y < g.height(); y++) {
			if (g.role(cx, y, front - 1) == FLOOR) {
				floorY = y;
				break;
			}
		}
		int x0 = cx - PIER_WIDTH / 2, x1 = x0 + PIER_WIDTH - 1, z0 = front + 1, z1 = g.depth() - 1;
		for (int x = x0; x <= x1; x++) {
			for (int z = z0; z <= z1; z++) {
				if (!g.inBounds(x, floorY, z)) continue;
				g.set(x, floorY, z, FLOOR);
				for (int y = floorY + 1; y <= floorY + 2 && y < g.height(); y++) {
					if (!((BuildingRole) g.role(x, y, z)).passable()) g.set(x, y, z, AIR);
				}
				boolean edge = x == x0 || x == x1;
				// 柱：両はしの 2マスおき（いちばん奥も）
				if (edge && ((z1 - z) % 2 == 0)) for (int y = 0; y < floorY; y++) g.set(x, y, z, FRAME);
				if (edge && rail && floorY + 1 < g.height()) g.set(x, floorY + 1, z, Cell.of(FENCE));
			}
		}
		DecorSupport.prune(g);
		return new Layout(g, new Pos(cx, Math.min(floorY + 1, g.height() - 1), z1), l.rooms(), l.inside(), l.materials(), l.fixes());
	}
}
