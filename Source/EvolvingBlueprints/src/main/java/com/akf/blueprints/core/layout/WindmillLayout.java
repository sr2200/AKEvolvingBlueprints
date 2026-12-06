package com.akf.blueprints.core.layout;

import static com.akf.blueprints.core.layout.BuildingRole.*;

import com.akf.blueprints.core.shared.gene.GeneSpec;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.gene.KindSpec;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import java.util.ArrayList;
import java.util.List;

/**
 * 風車の組み立て（R50、design.md 2.16）。塔（{@link TowerPlan}・{@link TowerLayout}）を胴にし、正面（扉の面。いつも南）の外に軸と羽を付ける。
 * 軸はいちばん上の階の床の高さ。羽の面は胴の正面から2マス前（まわりの余りを2にする）。羽は動かない。
 */
public final class WindmillLayout implements LayoutBuilder {
	public static final String ID = "windmill";
	public static final Site MIN_SITE = new Site(9, 7, 14);
	/** 羽の長さの下（これより短くしないと入らなければ、羽を取る）。 */
	static final int MIN_SAIL = 3;

	private static final KindSpec SPEC = new KindSpec(ID, MaterialGenes.withColors(SmallKit.concat(List.of(
			new GeneSpec("plan", "shape", 0, 2, 0, true),
			GeneSpec.of("girth", "shape", 5, 13, 7),
			GeneSpec.of("height", "shape", 8, 30, 16),
			GeneSpec.of("taper", "shape", 0, 2, 1),
			GeneSpec.of("foundation", "shape", 0, 2, 0),
			new GeneSpec("roof_shape", "roof", 0, 2, 0, true),
			GeneSpec.of("roof_pitch", "roof", 1, 3, 1),
			GeneSpec.of("roof_trim", "roof", 0, 1, 0),
			GeneSpec.of("slit_gap", "openings", 2, 5, 3)),
			SmallKit.materials(BuildingPlan.BUILDING_MATERIAL_GENES.toArray(String[]::new)),
			List.of(new GeneSpec("sail_count", "decoration", 0, 1, 0, true),
					new GeneSpec("sail_angle", "decoration", 0, 1, 0, true),
					GeneSpec.of("sail_length", "decoration", 3, 12, 5),
					new GeneSpec("sail_style", "decoration", 0, 1, 1, true),
					GeneSpec.of("balcony", "decoration", 0, 1, 0),
					GeneSpec.of("lights", "decoration", 0, 1, 0),
					GeneSpec.of("wall_mix", "decoration", 0, 3, 0),
					GeneSpec.of("weathering", "decoration", 0, 2, 0)))));

	@Override
	public String id() {
		return ID;
	}

	@Override
	public KindSpec defaultSpec() {
		return SPEC;
	}

	@Override
	public Site minSite() {
		return MIN_SITE;
	}

	/** 羽を数で表したもの。{@code length} が 0 なら羽なし。 */
	record Sails(boolean eight, boolean slanted, int length, boolean cloth) {
		List<Spokes.Mark> marks() {
			return length <= 0 ? List.of() : Spokes.rays(eight, slanted, length, cloth);
		}
	}

	/** 胴の形（直した後）。 */
	public TowerPlan plan(Genome genome, Site site, MaterialLookup materials, List<String> fixes) {
		// 屋根：0 とんがり・1 ドーム・2 小さな切妻（塔の 0・3・2）。扉はいつも正面。見張り台は回廊（いちばん上の階の床）に付ける
		int roof = switch (Math.floorMod(genome.get("roof_shape", 0), 3)) {
			case 1 -> 3;
			case 2 -> 2;
			default -> 0;
		};
		TowerPlan p = TowerPlan.fromGenome(genome.with("roof_shape", roof).with("door_pos", 0).with("balcony", 0).with("planters", 0).with("banner", 0),
				site, materials);
		p.minFloors = 2;
		p.extraMargin = 2;
		p.gallery = genome.get("balcony", 0) > 0;
		fixes.addAll(TowerLayout.RULES.apply(p));
		return p;
	}

	@Override
	public Layout build(Genome genome, Site site, MaterialLookup materials) {
		List<String> fixes = new ArrayList<>();
		TowerPlan p = plan(genome, site, materials, fixes);
		int side = p.boxSide(), n = p.floorCount();
		int ox = (site.width() - side) / 2, oz = (site.depth() - side) / 2;
		int cx = ox + p.margin() + p.girth / 2, front = oz + p.margin() + p.girth - 1, hubZ = front + 2;
		int axleY = p.floorY(n - 1);

		// 羽が敷地に入るまで縮める（羽の下のはしは土台より上）。縮めても入らなければ取る
		Sails sails = new Sails(Math.floorMod(genome.get("sail_count", 0), 2) == 1, Math.floorMod(genome.get("sail_angle", 0), 2) == 1,
				Math.max(MIN_SAIL, Math.min(Site.MAX_SIDE, genome.get("sail_length", 5))), Math.floorMod(genome.get("sail_style", 1), 2) == 1);
		int bottom = Math.max(1, p.foundation + 1);
		boolean shrunk = false;
		while (sails.length() > 0) {
			int e = Spokes.extent(sails.marks());
			if (axleY - e >= bottom && axleY + e < site.height() && cx - e >= 0 && cx + e < site.width() && hubZ < site.depth()) break;
			sails = new Sails(sails.eight(), sails.slanted(), sails.length() > MIN_SAIL ? sails.length() - 1 : 0, sails.cloth());
			shrunk = true;
		}
		if (shrunk) fixes.add("fit_site");

		Layout body = TowerLayout.assemble(p, fixes);
		if (sails.length() == 0) return body;
		RoleGrid g = body.grid();
		// 軸：胴の壁（か回廊）の前から、羽の面まで
		int wall = hubZ - 1;
		while (wall > 0 && !g.role(cx, axleY, wall).solid()) wall--;
		for (int z = wall + 1; z <= hubZ; z++) g.set(cx, axleY, z, FRAME);
		// 羽：骨はフェンス、布は羊毛など
		for (Spokes.Mark m : sails.marks()) {
			int x = cx + m.u(), y = axleY + m.v();
			if (m.sail() && g.role(x, y, hubZ) == FENCE) continue; // 骨の方を残す
			g.set(x, y, hubZ, m.sail() ? SAIL : FENCE);
		}
		return new Layout(g, body.start(), body.rooms(), body.inside(), body.materials(), body.fixes());
	}
}
