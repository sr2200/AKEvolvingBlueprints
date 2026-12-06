package com.akf.blueprints.core.layout;

import static com.akf.blueprints.core.layout.BuildingRole.*;

import com.akf.blueprints.core.shared.gene.GeneSpec;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.gene.KindSpec;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import java.util.ArrayList;
import java.util.List;

/**
 * 水車小屋の組み立て（R50、design.md 2.16）。小屋（{@link HousePlan}・{@link HouseLayout}）の左か右の壁の外に、軸と車を付ける。
 * 車は壁と平行な面に、ふち（{@link Spokes#rim}）と輻（{@link Spokes#rays}）。下に水路（縁で囲った水）を付けられる。張り出しは使わない。
 */
public final class WatermillLayout implements LayoutBuilder {
	public static final String ID = "watermill";
	public static final Site MIN_SITE = new Site(11, 7, 8);
	static final int MIN_RADIUS = 2;

	private static final KindSpec SPEC = new KindSpec(ID, MaterialGenes.withColors(SmallKit.concat(List.of(
			GeneSpec.of("width", "shape", 5, 13, 7),
			GeneSpec.of("depth", "shape", 5, 13, 7),
			GeneSpec.of("floors", "shape", 1, 2, 2),
			GeneSpec.of("floor_height", "shape", 3, 5, 3),
			new GeneSpec("foundation", "shape", 0, 2, 0, false, List.of(1, 2, 2)),
			new GeneSpec("roof_shape", "roof", 0, 8, 0, true),
			GeneSpec.of("roof_pitch", "roof", 1, 3, 1),
			new GeneSpec("eaves", "roof", 0, 2, 1, false, List.of(1, 3, 3)),
			new GeneSpec("ridge_dir", "roof", 0, 1, 0, true),
			GeneSpec.of("roof_trim", "roof", 0, 1, 0),
			GeneSpec.of("door_pos", "openings", 0, 2, 0),
			GeneSpec.of("window_gap", "openings", 2, 4, 3),
			GeneSpec.of("window_size", "openings", 0, 2, 0),
			GeneSpec.of("window_sill", "openings", 1, 2, 1)),
			SmallKit.materials(BuildingPlan.BUILDING_MATERIAL_GENES.toArray(String[]::new)),
			List.of(new GeneSpec("wheel_side", "decoration", 0, 1, 0, true),
					GeneSpec.of("wheel_size", "decoration", 2, 5, 3),
					GeneSpec.of("wheel_width", "decoration", 1, 2, 1),
					GeneSpec.of("channel", "decoration", 0, 1, 1),
					GeneSpec.of("chimney", "decoration", 0, 3, 0),
					GeneSpec.of("planters", "decoration", 0, 1, 0),
					GeneSpec.of("shutters", "decoration", 0, 1, 0),
					GeneSpec.of("lights", "decoration", 0, 1, 0),
					GeneSpec.of("lower_wall", "decoration", 0, 2, 0),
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

	/** 車を数で表したもの。{@code radius} が 0 なら車なし。 */
	static final class Wheel {
		boolean left;
		int radius;
		int thickness;
		boolean channel;

		/** 本体の横の壁の外に要るマスの数（軸・車・水路の縁）。 */
		int extent() {
			return radius == 0 ? 0 : 1 + thickness + (channel ? 1 : 0);
		}

		/** 車のいちばん下の段。 */
		int bottom() {
			return channel ? 2 : 1;
		}
	}

	@Override
	public Layout build(Genome genome, Site site, MaterialLookup materials) {
		List<String> fixes = new ArrayList<>();
		Genome house = genome;
		for (String off : List.of("wing_count", "dormers", "porch", "jetty", "window_boxes", "banner", "detail")) house = house.with(off, 0);
		HousePlan p = HousePlan.fromGenome(house, site, materials);
		Wheel w = new Wheel();
		w.left = Math.floorMod(genome.get("wheel_side", 0), 2) == 0;
		w.radius = Math.max(MIN_RADIUS, Math.min(Site.MAX_HEIGHT, genome.get("wheel_size", 3)));
		w.thickness = Math.max(1, Math.min(2, genome.get("wheel_width", 1)));
		w.channel = genome.get("channel", 1) > 0;

		// 横の敷地：いちばん小さい本体と車の側の余りが入るまで、車を薄く → 水路をやめる → 車を取る
		boolean siteChanged = false;
		while (w.radius > 0 && HousePlan.MIN_BODY + w.extent() > site.width()) {
			siteChanged = true;
			if (w.thickness > 1) w.thickness--;
			else if (w.channel) w.channel = false;
			else w.radius = 0;
		}
		setExtra(p, w);
		fixes.addAll(HouseLayout.SHAPE_RULES.apply(p));
		// 車は壁の高さ（天井の段まで）と敷地の奥行きに収める。入らなければ半径を小さく → 取る
		boolean heightChanged = false;
		while (w.radius > 0 && !fits(p, w)) {
			if (w.radius > MIN_RADIUS) w.radius--;
			else w.radius = 0;
			heightChanged = true;
		}
		if (siteChanged) fixes.add("fit_site");
		if (heightChanged) fixes.add("fit_height");
		p.placeOpenings();
		fixes.addAll(HouseLayout.DETAIL_RULES.apply(p));
		Layout body = HouseLayout.assemble(p, fixes);
		if (w.radius == 0) return body;

		RoleGrid g = body.grid();
		int dir = w.left ? -1 : 1, xa = w.left ? p.x0() - 1 : p.x1() + 1;
		int zc = zCenter(p), yc = w.bottom() + w.radius;
		// 水路：車の下に水を1段。まわりと下を縁と底で囲う（地面の段は掘らない）
		if (w.channel) {
			int xo = xa + dir * (w.thickness + 1);
			for (int x = Math.min(xa, xo); x <= Math.max(xa, xo); x++) {
				for (int z = zc - w.radius - 1; z <= zc + w.radius + 1; z++) {
					g.set(x, 0, z, FOUNDATION);
					boolean rim = x == xa || x == xo || z == zc - w.radius - 1 || z == zc + w.radius + 1;
					if (g.role(x, 1, z) != DECOR_CHIMNEY) g.set(x, 1, z, rim ? WALL : WATER);
				}
			}
		}
		// 軸と車（面ごとに、ふち・輻・こしき）
		g.set(xa, yc, zc, FRAME);
		List<Spokes.Mark> spokes = Spokes.rays(w.radius >= 4, false, w.radius - 1, false);
		for (int k = 1; k <= w.thickness; k++) {
			int x = xa + dir * k;
			g.set(x, yc, zc, FRAME);
			for (Spokes.Mark m : spokes) g.set(x, yc + m.v(), zc + m.u(), FRAME);
			for (Spokes.Mark m : Spokes.rim(w.radius)) g.set(x, yc + m.v(), zc + m.u(), WHEEL);
		}
		return new Layout(g, body.start(), body.rooms(), body.inside(), body.materials(), body.fixes());
	}

	private static void setExtra(HousePlan p, Wheel w) {
		p.extraLeft = w.left ? w.extent() : 0;
		p.extraRight = w.left ? 0 : w.extent();
	}

	/** 車の真ん中の z（本体の横の壁の真ん中）。 */
	static int zCenter(HousePlan p) {
		return p.z0() + p.depth / 2;
	}

	/** 車が壁の高さと敷地の奥行きに入るか（横は {@link HousePlan#extraLeft} などで本体を寄せてある）。 */
	static boolean fits(HousePlan p, Wheel w) {
		int zc = zCenter(p), reach = w.radius + (w.channel ? 1 : 0);
		int outer = w.left ? p.x0() - 1 - w.extent() + 1 : p.x1() + w.extent();
		return w.bottom() + 2 * w.radius <= p.ceilingY() && zc - reach >= 0 && zc + reach < p.site.depth() && outer >= 0 && outer < p.site.width();
	}
}
