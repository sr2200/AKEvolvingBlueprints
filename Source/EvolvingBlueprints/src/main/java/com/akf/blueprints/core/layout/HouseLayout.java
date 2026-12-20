package com.akf.blueprints.core.layout;

import static com.akf.blueprints.core.layout.BuildingRole.*;

import com.akf.blueprints.core.evolve.Candidate;
import com.akf.blueprints.core.evolve.Graft;
import com.akf.blueprints.core.layout.HousePlan.Wall;
import com.akf.blueprints.core.layout.HousePlan.Window;
import com.akf.blueprints.core.layout.HousePlan.Wing;
import com.akf.blueprints.core.layout.fix.AttachClear;
import com.akf.blueprints.core.layout.fix.AttachWings;
import com.akf.blueprints.core.layout.fix.ChimneyClear;
import com.akf.blueprints.core.layout.fix.DistinctMaterials;
import com.akf.blueprints.core.layout.fix.DoorFront;
import com.akf.blueprints.core.layout.fix.FitHeight;
import com.akf.blueprints.core.layout.fix.FitSite;
import com.akf.blueprints.core.layout.fix.FloorAccess;
import com.akf.blueprints.core.layout.fix.PlanFit;
import com.akf.blueprints.core.layout.fix.WallDepthFit;
import com.akf.blueprints.core.layout.fix.WindowSpacing;
import com.akf.blueprints.core.layout.fix.WindowsAvoid;
import com.akf.blueprints.core.layout.fix.WingForm;
import com.akf.blueprints.core.layout.fix.WingRoofBelowBody;
import com.akf.blueprints.core.shared.fix.Fixer;
import com.akf.blueprints.core.shared.gene.GeneSpec;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.gene.KindSpec;
import com.akf.blueprints.core.shared.grid.Cell;
import com.akf.blueprints.core.shared.grid.Corner;
import com.akf.blueprints.core.shared.grid.Dir;
import com.akf.blueprints.core.shared.grid.Pos;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 小屋の組み立て（design.md 2.3）。遺伝子 → {@link HousePlan} → 直す決まり → 役割の格子。
 * 土台 → 床と壁（2階の張り出しを含む）→ 張り出し → 階段 → 窓と扉 → 飾り → 腕木 → ポーチ → 屋根 → 屋根の窓 → 屋根の縁取り → 煙突
 * → くっつけた塔 → 出した柱と梁 → 腰壁 → 細かい形 → 庭に置く物 の順に置く。窓を下げる・出窓（R57）は、窓と扉の後、正面の飾りの前。
 *
 * <p>付ける物（R51、design.md 2.16）：遺伝子 {@code attach_kind} の 1, 2, … 番が {@link #attachments()} の物。
 * 付けられる種類と掛け合わせられる（{@link Graft}）。
 */
public final class HouseLayout implements LayoutBuilder, Graft {
	public static final String ID = "cottage";
	/** 付ける物のまとまり。 */
	public static final String ATTACHMENT = "attachment";
	/** 内装のまとまり（段階27、R115）。 */
	public static final String INTERIOR = "interior";

	/** 形が決まるまでの直す決まり。 */
	public static final Fixer<HousePlan> SHAPE_RULES = new Fixer<>(List.of(
			new PlanFit(), new WingForm(), new FitSite(), new PlanFit(), new FitHeight(), new AttachWings(), new FitHeight(), new WingRoofBelowBody()));
	/** 窓・扉・飾りを並べた後の直す決まり。 */
	public static final Fixer<HousePlan> DETAIL_RULES = new Fixer<>(List.of(
			new DoorFront(), new FloorAccess(), new ChimneyClear(), new AttachClear(), new WindowsAvoid(), new WindowSpacing(), new WallDepthFit(),
			new DistinctMaterials()));
	private static final GeneSpec.ActiveIf ATTACHED = new GeneSpec.ActiveIf("attach_kind", 1);

	private static final KindSpec SPEC = new KindSpec(ID, MaterialGenes.withColors(List.of(
			new GeneSpec("width", "shape", 5, 29, 7, false, List.of(1, 1, 2, 3)),
			new GeneSpec("depth", "shape", 5, 29, 7, false, List.of(1, 1, 2, 3)),
			GeneSpec.of("floors", "shape", 1, 4, 1),
			GeneSpec.of("floor_height", "shape", 3, 5, 3),
			// 棟を出やすく（R100、2026-12-18）。正面（3。R101）は後ろに足した
			new GeneSpec("wing_count", "shape", 0, 2, 0, false, List.of(3, 3, 2)),
			new GeneSpec("wing1_side", "shape", 0, 3, 0, false).withActiveIf(new GeneSpec.ActiveIf("wing_count", 1)),
			new GeneSpec("wing2_side", "shape", 0, 3, 1, false).withActiveIf(new GeneSpec.ActiveIf("wing_count", 2)),
			GeneSpec.of("wing1_size", "shape", 0, 2, 1).withActiveIf(new GeneSpec.ActiveIf("wing_count", 1)),
			GeneSpec.of("wing2_size", "shape", 0, 2, 1).withActiveIf(new GeneSpec.ActiveIf("wing_count", 2)),
			new GeneSpec("foundation", "shape", 0, 2, 0, false, List.of(1, 2, 2)),
			GeneSpec.of("jetty", "shape", 0, 1, 0),
			// 2 1階低い・3 1階高い（R102）は後ろに足した
			new GeneSpec("wing1_height", "shape", 0, 3, 0, false, List.of(1, 2, 1, 1)).withActiveIf(new GeneSpec.ActiveIf("wing_count", 1)),
			new GeneSpec("wing2_height", "shape", 0, 3, 0, false, List.of(1, 2, 1, 1)).withActiveIf(new GeneSpec.ActiveIf("wing_count", 2)),
			// 張り出しの場所・出（R98・R99、段階24、design.md 2.28）。前の版の設計図はこれらが無く 0（真ん中・今の出）
			new GeneSpec("wing1_pos", "shape", 0, 2, 0, true).withActiveIf(new GeneSpec.ActiveIf("wing_count", 1)),
			new GeneSpec("wing2_pos", "shape", 0, 2, 0, true).withActiveIf(new GeneSpec.ActiveIf("wing_count", 2)),
			GeneSpec.of("wing1_reach", "shape", 0, 2, 0).withActiveIf(new GeneSpec.ActiveIf("wing_count", 1)),
			GeneSpec.of("wing2_reach", "shape", 0, 2, 0).withActiveIf(new GeneSpec.ActiveIf("wing_count", 2)),
			new GeneSpec("plan", "shape", 0, 1, 0, true, List.of(6, 1)),
			GeneSpec.of("engawa", "shape", 0, 1, 0),
			// らしさ（R75）：小屋はとがった屋根（切妻・寄棟）が出やすい
			// 11 かまぼこ屋根・12 ドーム（R104・R105、2026-12-18）は後ろに足した（前の版の設計図は変わらない）
			new GeneSpec("roof_shape", "roof", 0, 12, 0, true, List.of(6, 4, 1, 1, 2, 2, 2, 1, 1, 2, 1, 1, 1)),
			// 0 は急な屋根（R93、2026-12-18）
			GeneSpec.of("roof_pitch", "roof", 0, 3, 1),
			new GeneSpec("eaves", "roof", 0, 2, 1, false, List.of(1, 3, 3)),
			new GeneSpec("ridge_dir", "roof", 0, 1, 0, true),
			GeneSpec.of("dormers", "roof", 0, 2, 0),
			// 屋根の窓の形（R82、2026-12-11）：0 は前の版の形（古い設計図はこの遺伝子が無く 0 になる）、1 は出っ張るドーマー
			new GeneSpec("dormer_style", "roof", 0, 1, 0, false, List.of(1, 4)).withActiveIf(new GeneSpec.ActiveIf("dormers", 1)),
			GeneSpec.of("roof_trim", "roof", 0, 1, 0),
			// 屋根の形に幅を出す（R94〜R97、段階23、design.md 2.27）。前の版の設計図はこれらが無く 0（今の形）
			new GeneSpec("roof_cap", "roof", 0, 2, 0, false, List.of(6, 1, 1)),
			new GeneSpec("gable_eaves", "roof", 0, 2, 0, true, List.of(4, 1, 1)),
			new GeneSpec("ridge_offset", "roof", 0, 2, 0, true, List.of(2, 1, 1)),
			new GeneSpec("knee_wall", "roof", 0, 2, 0, false, List.of(3, 1, 1)),
			GeneSpec.of("door_pos", "openings", 0, 2, 0),
			GeneSpec.of("window_gap", "openings", 2, 4, 3),
			GeneSpec.of("window_size", "openings", 0, 2, 0),
			GeneSpec.of("window_sill", "openings", 1, 2, 1),
			new GeneSpec("wall_depth", "openings", 0, 3, 0, true, List.of(3, 2, 2, 2)),
			new GeneSpec("bay_window", "openings", 0, 1, 0, false, List.of(3, 1)),
			new GeneSpec("window_shape", "openings", 0, 1, 0, true, List.of(3, 1)),
			GeneSpec.of("wall", "materials", 0, 7, 0),
			GeneSpec.of("frame", "materials", 0, 7, 0),
			GeneSpec.of("roof_mat", "materials", 0, 7, 0),
			GeneSpec.of("floor", "materials", 0, 7, 0),
			GeneSpec.of("glass", "materials", 0, 7, 0),
			GeneSpec.of("accent", "materials", 0, 7, 0),
			GeneSpec.of("base_mat", "materials", 0, 7, 0),
			GeneSpec.of("trim_mat", "materials", 0, 7, 0),
			GeneSpec.of("wall_mix_mat", "materials", 0, 7, 0),
			GeneSpec.of("porch", "decoration", 0, 2, 0),
			new GeneSpec("chimney", "decoration", 0, 3, 0, false, List.of(2, 3, 2, 1)),
			GeneSpec.of("planters", "decoration", 0, 1, 0),
			GeneSpec.of("window_boxes", "decoration", 0, 1, 0),
			GeneSpec.of("shutters", "decoration", 0, 1, 0),
			GeneSpec.of("lights", "decoration", 0, 1, 0),
			GeneSpec.of("banner", "decoration", 0, 1, 0),
			GeneSpec.of("lower_wall", "decoration", 0, 2, 0),
			GeneSpec.of("wall_mix", "decoration", 0, 3, 0),
			GeneSpec.of("weathering", "decoration", 0, 2, 0),
			GeneSpec.of("detail", "decoration", 0, 2, 0),
			new GeneSpec("attach_kind", ATTACHMENT, 0, 11, 0, true, List.of(10, 2, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1)),
			new GeneSpec("attach_place", ATTACHMENT, 0, 3, 0, true).withActiveIf(ATTACHED),
			GeneSpec.of("attach_size", ATTACHMENT, 0, 2, 0).withActiveIf(ATTACHED),
			GeneSpec.of("attach_height", ATTACHMENT, 0, 2, 0).withActiveIf(ATTACHED),
			new GeneSpec("attach_style", ATTACHMENT, 0, 2, 0, true).withActiveIf(ATTACHED),
			new GeneSpec("attach_roof", ATTACHMENT, 0, 2, 0, true).withActiveIf(ATTACHED),
			// 段階27（R114〜R118、design.md 2.32）。前の版の設計図はこれらが無く既定（今と同じ形）
			new GeneSpec("floor_pattern", "decoration", 0, 3, 0, false, List.of(3, 1, 1, 1)),
			new GeneSpec("inner_light", "decoration", 0, 3, 0, false, List.of(1, 2, 2, 2)),
			new GeneSpec("interior_level", INTERIOR, 0, 3, 0, false, List.of(2, 1, 2, 2)),
			GeneSpec.of("room_theme", INTERIOR, 0, 3, 0).withActiveIf(new GeneSpec.ActiveIf("interior_level", 3)),
			new GeneSpec("rooms", INTERIOR, 1, 4, 1, false, List.of(3, 2, 2, 1)),
			new GeneSpec("partition_dir", INTERIOR, 0, 1, 0, true).withActiveIf(new GeneSpec.ActiveIf("rooms", 2)),
			new GeneSpec("stair_shape", INTERIOR, 0, 1, 0, false, List.of(2, 1)).withActiveIf(new GeneSpec.ActiveIf("floors", 2)),
			new GeneSpec("ground_fill", "shape", 0, 1, 0, false, List.of(3, 1)))));

	private final List<Attachment> attachments;

	/** 付ける物の無い手順。 */
	public HouseLayout() {
		this(List.of());
	}

	/** @param attachments 付ける物（{@code attach_kind} の 1, 2, … 番。付けられない物は null） */
	public HouseLayout(List<Attachment> attachments) {
		this.attachments = Collections.unmodifiableList(new ArrayList<>(attachments));
	}

	@Override
	public String id() {
		return ID;
	}

	@Override
	public KindSpec defaultSpec() {
		return SPEC;
	}

	/** 付ける物の一覧（{@code attach_kind} の 1, 2, … 番。付けられない物は null）。 */
	public List<Attachment> attachments() {
		return attachments;
	}

	/** 付ける物の一覧を変えた手順（種類のデータの {@code attachments}。7.1）。 */
	public HouseLayout withAttachments(List<Attachment> list) {
		return new HouseLayout(list);
	}

	/** 種類 {@code kindId} を付ける時の {@code attach_kind} の値（付けられなければ 0）。 */
	public int attachIndex(String kindId) {
		for (int i = 0; i < attachments.size(); i++) {
			Attachment a = attachments.get(i);
			if (a != null && a.kind().equals(kindId)) return i + 1;
		}
		return 0;
	}

	/** {@code host} が付ける物の遺伝子を持ち（小屋の種類）、{@code part} が付けられる種類か。 */
	@Override
	public boolean canGraft(KindSpec host, KindSpec part) {
		return host.gene("attach_kind").isPresent() && attachIndex(part.id()) > 0;
	}

	/** 付ける物の場所は、子ごとに4つの角を順に使う。大きさ・高さ・形の型・屋根の型は、親の遺伝子からいちばん近い値。 */
	@Override
	public Genome graft(Genome host, Candidate part, int child) {
		int k = attachIndex(part.kind().id());
		if (k == 0) return host;
		int[] v = attachments.get(k - 1).attachable().attachValues(part.genome());
		return host.with("attach_kind", k).with("attach_place", Math.floorMod(child, 4)).with("attach_size", v[0]).with("attach_height", v[1])
				.with("attach_style", v[2]).with("attach_roof", v[3]);
	}

	@Override
	public String graftGroup() {
		return ATTACHMENT;
	}

	/** 遺伝子から、直した後の {@link HousePlan} を作る。{@code fixes} に、何か変えた決まりの名前を足す。 */
	public HousePlan plan(Genome genome, Site site, MaterialLookup materials, List<String> fixes) {
		HousePlan p = HousePlan.fromGenome(genome, site, materials, attachments);
		fixes.addAll(SHAPE_RULES.apply(p));
		p.placeOpenings();
		fixes.addAll(DETAIL_RULES.apply(p));
		return p;
	}

	@Override
	public Layout build(Genome genome, Site site, MaterialLookup materials) {
		List<String> fixes = new ArrayList<>();
		HousePlan p = plan(genome, site, materials, fixes);
		return assemble(p, fixes);
	}

	/** {@link HousePlan} を役割の格子にする。 */
	public static Layout assemble(HousePlan p, List<String> fixes) {
		Site site = p.site;
		RoleGrid g = new RoleGrid(site.width(), site.height(), site.depth(), KEEP);
		int x0 = p.x0(), z0 = p.z0(), x1 = p.x1(), z1 = p.z1(), zt = p.zTop();
		int f = p.foundation, h = p.floorHeight, c = p.ceilingY();
		boolean flat = p.flatRoof();

		// 土台・床・壁。2階から上は、正面の壁が zt（張り出しがあれば1マス前）。ロの字は中庭をよけ、中庭の側にも壁（R53）
		int[] court = p.courtBox();
		for (int x = x0; x <= x1; x++) {
			for (int z = z0; z <= zt; z++) {
				if (court != null && x >= court[0] && x <= court[2] && z >= court[1] && z <= court[3]) continue;
				boolean jettyRow = z > z1;
				boolean innerX = court != null && (x == court[0] - 1 || x == court[2] + 1) && z >= court[1] - 1 && z <= court[3] + 1;
				boolean innerZ = court != null && (z == court[1] - 1 || z == court[3] + 1) && x >= court[0] - 1 && x <= court[2] + 1;
				if (!jettyRow) for (int y = 0; y < f; y++) g.set(x, y, z, FOUNDATION);
				for (int k = jettyRow ? 1 : 0; k <= p.floors; k++) {
					boolean edgeX = x == x0 || x == x1 || innerX, edgeZ = z == z0 || z == (k == 0 ? z1 : zt) || innerZ, edge = edgeX || edgeZ;
					g.set(x, p.floorY(k), z, edge ? FRAME : (k == p.floors && flat ? ROOF_TOP : FLOOR));
					if (k == p.floors) break;
					for (int y = p.floorY(k) + 1; y <= p.floorY(k) + h; y++) g.set(x, y, z, edge ? (edgeX && edgeZ ? FRAME : WALL) : AIR);
				}
			}
		}
		if (court != null) court(g, p, court);
		for (Wing w : p.wings) wing(g, p, w);

		// 階段・はしご。上り口（東の壁の内側の1マス）を空けて、その西から上がる。
		// いちばん上の段は2階の床と同じ高さ（床の代わり）にし、上りも下りもジャンプしないで済むようにする
		if (p.switchback) {
			switchbackStairs(g, p);
		} else if (p.stairs) {
			int y1 = p.floorY(1);
			for (int i = 0; i <= h; i++) {
				int sx = x1 - 2 - i;
				g.set(sx, f + 1 + i, z0 + 1, Cell.of(STAIR, Dir.WEST));
				int stand = f + 2 + i;
				if (i < h && y1 >= stand && y1 <= stand + 2) g.set(sx, y1, z0 + 1, AIR);
			}
		}
		for (int t = 0; t < p.floors - 1; t++) {
			if (!p.ladderOn(t)) continue;
			for (int y = p.floorY(t) + 1; y <= p.floorY(t + 1); y++) g.set(x0 + 1, y, z0 + 1, Cell.of(LADDER, Dir.EAST));
		}

		// 窓と扉
		for (Window w : p.windows) {
			int bottom = windowBottom(p, w);
			for (int a = w.along; a <= w.end(); a++) {
				for (int y = bottom; y < bottom + w.height; y++) {
					switch (w.wall) {
						case FRONT -> g.set(x0 + a, y, frontZ(p, w), Cell.of(WINDOW, Dir.SOUTH));
						case BACK -> g.set(x0 + a, y, z0, Cell.of(WINDOW, Dir.NORTH));
						case LEFT -> g.set(x0, y, z0 + a, Cell.of(WINDOW, Dir.WEST));
						case RIGHT -> g.set(x1, y, z0 + a, Cell.of(WINDOW, Dir.EAST));
					}
				}
			}
		}
		// 扉（正面の棟の正面のこともある。R101・Q69）
		int dx = x0 + p.doorAlong, dz = p.doorZ();
		g.set(dx, f + 1, dz, Cell.of(DOOR_LOWER, Dir.SOUTH));
		g.set(dx, f + 2, dz, Cell.of(DOOR_UPPER, Dir.SOUTH));

		// アーチの窓（R62）：窓のいちばん上の段の両はしを、窓の方を向いた逆さの階段（壁の材料）にする
		if (p.archWindows()) for (Window w : p.windows) arch(g, p, w);

		// 壁の奥行き（R57）：出窓（窓を下げる＝額縁は、飾りの後）
		Window bay = p.bay();
		if (bay != null) bayWindow(g, p, bay);

		// 正面の飾り
		for (int a : p.planters) g.set(x0 + a, 1, z1 + 1, Cell.of(DECOR_PLANTER));
		if (p.lights) {
			g.set(dx - 1, f + 2, dz + 1, Cell.of(DECOR_LIGHT, Dir.SOUTH));
			g.set(dx + 1, f + 2, dz + 1, Cell.of(DECOR_LIGHT, Dir.SOUTH));
		}
		// 旗は扉の上端から1マス空ける（壁の旗は下へ垂れるので、すぐ上だと扉にかかる）
		// 2階の張り出しの床にかかる時は付けない
		if (p.banner) setIfOpen(g, dx, f + 4, dz + 1, Cell.of(DECOR_BANNER, Dir.SOUTH));
		for (Window w : p.windows) {
			if (w.wall != Wall.FRONT) continue;
			int bottom = windowBottom(p, w), oz = frontZ(p, w) + 1;
			if (w == bay) continue;
			for (int y = bottom; y < bottom + w.height && p.shutters; y++) {
				setIfOpen(g, x0 + w.along - 1, y, oz, Cell.of(DECOR_SHUTTER, Dir.SOUTH));
				setIfOpen(g, x0 + w.end() + 1, y, oz, Cell.of(DECOR_SHUTTER, Dir.SOUTH));
			}
			for (int a = w.along; a <= w.end() && p.windowBoxes; a++) setIfOpen(g, x0 + a, bottom - 1, oz, Cell.of(DECOR_WINDOW_BOX, Dir.SOUTH));
		}

		// 2階の張り出しの下の腕木（両はしの角。逆さの階段で、壁の方を向く）
		if (zt > z1) {
			int by = p.floorY(1) - 1;
			setIfOpen(g, x0, by, z1 + 1, Cell.of(BRACKET, Dir.NORTH));
			setIfOpen(g, x1, by, z1 + 1, Cell.of(BRACKET, Dir.NORTH));
		}

		// ポーチ（縁側は、本体の幅いっぱいで奥行き 1 のポーチ。R53）と踏み段
		int stepZ;
		boolean engawa = p.hasEngawa();
		if (p.porch > 0 || engawa) {
			int depth = engawa ? 1 : p.porch;
			int px0 = engawa ? x0 : x0 + p.porchStart(), px1 = engawa ? x1 : px0 + p.porchWidth() - 1;
			for (int z = z1 + 1; z <= z1 + depth; z++) {
				for (int x = px0; x <= px1; x++) {
					for (int y = 0; y < f; y++) g.set(x, y, z, FOUNDATION);
					g.set(x, f, z, FLOOR);
					if (z > zt) g.set(x, f + h + 1, z, ROOF_EDGE); // 2階の張り出しの下は、張り出しの床が屋根になる
				}
			}
			for (int y = f + 1; y <= f + h; y++) {
				g.set(px0, y, z1 + depth, FRAME);
				g.set(px1, y, z1 + depth, FRAME);
			}
			stepZ = z1 + depth + 1;
		} else {
			if (f > 0) for (int y = 0; y <= f; y++) g.set(dx, y, dz + 1, FOUNDATION);
			stepZ = dz + 2;
		}
		// いちばん上の段は床と同じ高さ（上を歩く高さが床とそろう）、いちばん下は地面の1つ上。どの段も半マスずつ上がれる
		for (int i = 0; i < f; i++, stepZ++) {
			for (int y = 0; y < f - i; y++) g.set(dx, y, stepZ, FOUNDATION);
			g.set(dx, f - i, stepZ, Cell.of(STAIR, Dir.NORTH));
		}

		// 屋根（本体と、棟の張り出し・ロの字の棟を重ねた屋根。R53）。屋根の下は、平面のふちを壁にする
		int[] fp = footprintBox(p);
		if (flat) {
			for (int x = fp[0]; x <= fp[2]; x++) {
				for (int z = fp[1]; z <= fp[3]; z++) if (p.footprintEdge(x, z)) g.set(x, p.ceilingAt(x, z) + 1, z, WALL);
			}
			// 正面の看板壁（R62）：正面の壁を屋根より高く。てっぺんは縁取り
			for (int x = x0; x <= x1 && p.falseFrontHeight() > 0; x++) {
				int topY = c + 1 + p.falseFrontHeight();
				for (int y = c + 2; y < topY; y++) g.set(x, y, zt, WALL);
				g.set(x, topY, zt, Cell.of(ROOF_TRIM_EDGE));
			}
		} else {
			int[][] lv = p.mergedRoof();
			int[] o = p.roofOrigin();
			int base = p.roofBase();
			for (int x = fp[0]; x <= fp[2]; x++) {
				for (int z = fp[1]; z <= fp[3]; z++) {
					if (!p.inFootprint(x, z)) continue;
					boolean edge = p.footprintEdge(x, z);
					int level = lv[x - o[0]][z - o[1]];
					if (level == Roof.NONE) continue;
					// 屋根の下：ふちは壁（付け根を上げた段（R97）の本体の四隅は柱）、中は屋根裏
					boolean corner = (x == x0 || x == x1) && (z == z0 || z == zt);
					// 1階低い・高い棟（R102）の所は、その棟の天井から
					for (int y = p.ceilingAt(x, z) + 1; y < base + level; y++) g.set(x, y, z, edge ? (corner && y < base ? FRAME : WALL) : AIR);
				}
			}
			Roof.place(g, o[0], o[1], lv, base, p.roof);
			if (p.roof == RoofShape.STEP_GABLE) stepGables(g, p, lv, o);
			// 丸い屋根（R104・R105）にはドーマーを付けない（斜面がまっすぐでない）
			if (p.roundRoof()) {
				// 付けない
			} else if (p.dormerStyle == 1) dormersOut(g, p, lv, o, base);
			else dormers(g, p, p.roofLevels());
			if (p.roofTrim) {
				Roof.trim(g, o[0], o[1], lv, base);
				capTrim(g, p, lv, o, base);
			}
		}

		// 煙突
		if (p.chimney != null) {
			int cx = switch (p.chimney) {
				case LEFT -> x0 - 1;
				case RIGHT -> x1 + 1;
				case BACK, FRONT -> x0 + p.chimneyAlong;
			};
			int cz = p.chimney == HousePlan.Side.BACK ? z0 - 1 : z0 + p.chimneyAlong;
			for (int y = 0; y <= p.chimneyTopY(); y++) g.set(cx, y, cz, DECOR_CHIMNEY);
		}

		// くっつけた塔（R51）。本体の軒・屋根とぶつかる所は塔を先にする
		List<Pos> towerRoom = p.tower() ? tower(g, p) : List.of();

		// 柱と梁を壁の面の外へ出す（R57）。軒がかかる時だけ
		if (p.postsOut() && p.eavesOut() >= 1) posts(g, p);

		// 腰壁：1階の壁（窓・柱を除く）の下の段、または全部を差し色にする
		if (p.lowerWall > 0) {
			int top = p.lowerWall == 1 ? f + 1 : f + h;
			for (int x = 0; x < site.width(); x++) {
				for (int z = 0; z < site.depth(); z++) {
					for (int y = f + 1; y <= top; y++) if (g.role(x, y, z) == WALL) g.set(x, y, z, ACCENT);
				}
			}
		}

		// 細かい形（R47）：窓台・軒の下の飾り・柱の根元。空いているマスにだけ置く（ぶつかる時は飾りの方を取る）
		if (p.detail >= 1) sills(g, p);
		if (p.detail >= 2) {
			eaveBrackets(g, p);
			postBases(g, p);
		}

		// 窓を下げる（R57。2026-12-08 に、ガラスを部屋の側へ動かす形から、外に額縁を付ける形にした）
		if (p.recessWindows()) for (Window w : p.windows) if (w != bay) frameWindow(g, p, w);

		// 仕切り・床の模様・家具・中の明かり（段階27、R114〜R117）。遺伝子が既定なら何もしない
		fixes = new ArrayList<>(fixes);
		Interior.apply(g, p, fixes);

		// はり付ける壁の無い明かり・旗を取る（窓の前の松明など）
		DecorSupport.prune(g);

		// 扉の前1マスは空ける
		g.set(dx, f + 1, dz + 1, AIR);
		g.set(dx, f + 2, dz + 1, AIR);

		List<List<Pos>> rooms = new ArrayList<>();
		for (int k = 0; k < p.floors; k++) {
			List<Pos> room = new ArrayList<>();
			int front = k == 0 ? z1 : zt;
			for (int x = x0 + 1; x < x1; x++) {
				for (int z = z0 + 1; z < front; z++) {
					if (court == null || x < court[0] - 1 || x > court[2] + 1 || z < court[1] - 1 || z > court[3] + 1) room.add(new Pos(x, p.floorY(k) + 1, z));
				}
			}
			rooms.add(room);
		}
		for (Wing w : p.wings) {
			int[] b = wingBox(p, w);
			for (int k = 0; k < (w.full ? p.wingFloors(w) : 1); k++) {
				List<Pos> room = new ArrayList<>();
				for (int x = b[0] + 1; x < b[2]; x++) {
					for (int z = b[1] + 1; z < b[3]; z++) if (!inBody(p, x, z)) room.add(new Pos(x, p.floorY(k) + 1, z));
				}
				rooms.add(room);
			}
		}
		if (!towerRoom.isEmpty()) rooms.add(towerRoom);
		List<Pos> inside = rooms.stream().flatMap(List::stream).toList();
		// 部屋の一覧に入らない中の床も、明かりのある家なら暗い所に明かりを足す（R119）
		Interior.fillDarkInside(g, p, inside);
		if (court != null) {
			// 中庭は行ける所に入れるが、屋根で覆う所（Covered）には入れない
			List<Pos> yard = new ArrayList<>();
			for (int x = court[0]; x <= court[2]; x++) for (int z = court[1]; z <= court[3]; z++) yard.add(new Pos(x, f + 1, z));
			rooms.add(yard);
		}
		WallMix.apply(g, p.wallMix, p.materials, f + 1);
		Weathering.apply(g, p.weathering, p.materials);
		if (p.yard()) yard(g, p);
		Roof.matchVanilla(g);
		return new Layout(g, new Pos(dx, f + 1, dz + 1), rooms, inside, p.materials, fixes);
	}

	/**
	 * 折り返し階段（R117、design.md 2.32）：上り口（東の壁の内側の奥の隅）から奥の壁に沿って西へ {@code m} 段、踊り場（奥から2列）、
	 * 1つ前の列を東へ上がり、いちばん上の段は2階の床の高さ。頭がぶつかる所の2階の床は空ける。
	 */
	private static void switchbackStairs(RoleGrid g, HousePlan p) {
		int f = p.foundation, h = p.floorHeight, y1 = p.floorY(1), x1 = p.x1(), z0 = p.z0();
		int m = p.switchbackRun();
		List<int[]> steps = new ArrayList<>();
		for (int i = 0; i < m; i++) {
			g.set(x1 - 2 - i, f + 1 + i, z0 + 1, Cell.of(STAIR, Dir.WEST));
			steps.add(new int[] {x1 - 2 - i, f + 1 + i, z0 + 1});
		}
		int xl = x1 - 2 - m, yl = f + 1 + m;
		for (int z = z0 + 1; z <= z0 + 2; z++) {
			g.set(xl, yl, z, FLOOR);
			steps.add(new int[] {xl, yl, z});
		}
		for (int j = 0; yl + 1 + j <= y1; j++) {
			g.set(xl + 1 + j, yl + 1 + j, z0 + 2, Cell.of(STAIR, Dir.EAST));
			steps.add(new int[] {xl + 1 + j, yl + 1 + j, z0 + 2});
		}
		// 頭の上：立つ所から3マス（跳ぶ分も）に2階の床があれば空ける（いちばん上の段は床の代わりなので除く）
		for (int[] s : steps) {
			int stand = s[1] + 1;
			if (s[1] < y1 && y1 >= stand && y1 <= stand + 2 && g.role(s[0], y1, s[2]) != STAIR) g.set(s[0], y1, s[2], AIR);
		}
	}

	/**
	 * くっつけた塔：本体の左右の壁の外に、前か後ろの角に寄せて置く。本体の壁を共にし、1階に出入口。
	 * 1階から上の部屋まで、はしごの通る縦の穴。上の部屋は高さ 3、外の3面に細い窓。共にする壁は、本体の天井までは本体のまま。
	 *
	 * @return 上の部屋の床の上の位置
	 */
	private static List<Pos> tower(RoleGrid g, HousePlan p) {
		int s = p.towerGirth(), c = SmallKit.cut(p.towerPlan(), s);
		int[] b = p.towerBox();
		int f = p.foundation, ry = p.towerRoomY(), top = p.towerTopY(), ceiling = p.ceilingY();
		boolean left = p.attachLeft();
		int shared = left ? b[2] : b[0];
		for (int i = 0; i < s; i++) {
			for (int j = 0; j < s; j++) {
				if (!SmallKit.inside(s, c, i, j)) continue;
				int x = b[0] + i, z = b[1] + j;
				boolean e = SmallKit.edge(s, c, i, j), corner = c == 0 && (i == 0 || i == s - 1) && (j == 0 || j == s - 1);
				BuildingRole wall = corner ? FRAME : WALL;
				for (int y = 0; y <= top; y++) {
					if (x == shared && y <= ceiling) continue;
					BuildingRole r;
					if (y < f) r = FOUNDATION;
					else if (y == f || y == ry || y == top) r = e ? FRAME : FLOOR;
					else r = e ? wall : AIR;
					g.set(x, y, z, r);
				}
			}
		}
		int zc = (b[1] + b[3]) / 2, xm = (b[0] + b[2]) / 2;
		// 出入口とはしご（外の壁にはり付ける）
		g.set(shared, f + 1, zc, AIR);
		g.set(shared, f + 2, zc, AIR);
		int lx = left ? b[0] + 1 : b[2] - 1;
		for (int y = f + 1; y <= ry; y++) g.set(lx, y, zc, Cell.of(LADDER, left ? Dir.EAST : Dir.WEST));
		// 上の部屋の細い窓
		int wy = ry + 2;
		g.set(left ? b[0] : b[2], wy, zc, Cell.of(WINDOW, left ? Dir.WEST : Dir.EAST));
		g.set(xm, wy, b[1], Cell.of(WINDOW, Dir.NORTH));
		g.set(xm, wy, b[3], Cell.of(WINDOW, Dir.SOUTH));
		// 屋根
		RoofShape shape = p.towerRoof();
		if (shape == RoofShape.FLAT) {
			for (int i = 0; i < s; i++) {
				for (int j = 0; j < s; j++) if (SmallKit.edge(s, c, i, j) && ((i + j) & 1) == 0) g.set(b[0] + i, top + 1, b[1] + j, ACCENT);
			}
		} else {
			int[][] lv = p.towerRoofLevels();
			for (int i = 0; i < s; i++) {
				for (int j = 0; j < s; j++) {
					if (!SmallKit.inside(s, c, i, j)) continue;
					for (int y = top + 1; y <= top + lv[i][j]; y++) g.set(b[0] + i, y, b[1] + j, SmallKit.edge(s, c, i, j) ? WALL : AIR);
				}
			}
			Roof.place(g, b[0], b[1], lv, top + 1, shape);
			if (p.roofTrim) Roof.trim(g, b[0], b[1], lv, top + 1);
		}
		List<Pos> room = new ArrayList<>();
		for (int i = 0; i < s; i++) {
			for (int j = 0; j < s; j++) if (SmallKit.inside(s, c, i, j) && !SmallKit.edge(s, c, i, j)) room.add(new Pos(b[0] + i, ry + 1, b[1] + j));
		}
		return room;
	}

	/** 庭に置く物：付ける物だけの敷地で組み立てたものを、敷地の角に写す（{@code KEEP} のマスは写さない）。 */
	private static void yard(RoleGrid g, HousePlan p) {
		Layout l = p.yardLayout();
		int[] b = p.yardBox(), o = p.yardOrigin();
		l.grid().forEach((x, y, z, cell) -> {
			if (cell.role() == KEEP || x < b[0] || x > b[2] || z < b[1] || z > b[3]) return;
			g.set(o[0] + x - b[0], y, o[1] + z - b[1], cell);
		});
	}

	/** 窓台：窓の下の外のマスに、壁の方を向いた逆さの階段。植木箱のある窓・ポーチの上には付けない。 */
	private static void sills(RoleGrid g, HousePlan p) {
		int x0 = p.x0(), z0 = p.z0(), x1 = p.x1();
		int px0 = x0 + p.porchStart(), px1 = px0 + p.porchWidth() - 1;
		for (Window w : p.windows) {
			if (w.wall == Wall.FRONT && p.windowBoxes) continue;
			int y = windowBottom(p, w) - 1;
			for (int a = w.along; a <= w.end(); a++) {
				switch (w.wall) {
					case FRONT -> {
						int x = x0 + a;
						if (w.floor == 0 && p.porch > 0 && x >= px0 && x <= px1) continue;
						setIfOpen(g, x, y, frontZ(p, w) + 1, Cell.of(DECOR_SILL, Dir.NORTH));
					}
					case BACK -> setIfOpen(g, x0 + a, y, z0 - 1, Cell.of(DECOR_SILL, Dir.SOUTH));
					case LEFT -> setIfOpen(g, x0 - 1, y, z0 + a, Cell.of(DECOR_SILL, Dir.EAST));
					case RIGHT -> setIfOpen(g, x1 + 1, y, z0 + a, Cell.of(DECOR_SILL, Dir.WEST));
				}
			}
		}
	}

	/** 軒の下の飾り：軒の出が 1 以上の時、本体の四隅の外の天井の段（すぐ上が屋根）に、壁の方を向いた逆さの階段。 */
	private static void eaveBrackets(RoleGrid g, HousePlan p) {
		if (p.eavesOut() < 1) return;
		int y = p.roofBase() - 1, x0 = p.x0(), x1 = p.x1(), z0 = p.z0(), zt = p.zTop();
		int[][] spots = {
				{x0 - 1, z0, 1, 0}, {x0, z0 - 1, 0, 1}, {x1 + 1, z0, -1, 0}, {x1, z0 - 1, 0, 1},
				{x0 - 1, zt, 1, 0}, {x0, zt + 1, 0, -1}, {x1 + 1, zt, -1, 0}, {x1, zt + 1, 0, -1}};
		for (int[] s : spots) {
			if (!g.inBounds(s[0], y + 1, s[1]) || !isRoof(g.role(s[0], y + 1, s[1]))) continue;
			setIfOpen(g, s[0], y, s[1], Cell.of(BRACKET, dirOf(s[2], s[3])));
		}
	}

	private static Dir dirOf(int dx, int dz) {
		for (Dir d : Dir.values()) if (d.dx() == dx && d.dz() == dz) return d;
		throw new IllegalArgumentException(dx + "," + dz);
	}

	private static boolean isRoof(Object role) {
		return role == ROOF || role == ROOF_EDGE || role == ROOF_TOP || role == ROOF_TRIM || role == ROOF_TRIM_EDGE || role == ROOF_TRIM_TOP;
	}

	/** 柱の根元：本体の四隅の柱の外の2面、地面の1つ上の段に、柱の方が高い階段。 */
	private static void postBases(RoleGrid g, HousePlan p) {
		int x0 = p.x0(), x1 = p.x1(), z0 = p.z0(), z1 = p.z1();
		int[][] spots = {
				{x0 - 1, z0, 1, 0}, {x0, z0 - 1, 0, 1}, {x1 + 1, z0, -1, 0}, {x1, z0 - 1, 0, 1},
				{x0 - 1, z1, 1, 0}, {x0, z1 + 1, 0, -1}, {x1 + 1, z1, -1, 0}, {x1, z1 + 1, 0, -1}};
		for (int[] s : spots) setIfOpen(g, s[0], 1, s[1], Cell.of(DECOR_POST_BASE, dirOf(s[2], s[3])));
	}

	/**
	 * 出窓：窓を、まわりの壁（幅＝窓の幅＋2）ごと1マス前に出す。もとの窓のマスは空ける。
	 * 上にハーフブロック（2階の張り出しの床にかかる時は、その床が屋根）、下に逆さの階段。
	 */
	private static void bayWindow(RoleGrid g, HousePlan p, Window w) {
		int bottom = windowBottom(p, w), z = p.z1(), oz = z + 1, top = bottom + w.height;
		for (int a = w.along - 1; a <= w.end() + 1; a++) {
			int x = p.x0() + a;
			boolean glass = a >= w.along && a <= w.end();
			for (int y = bottom; y < top; y++) {
				g.set(x, y, oz, glass ? Cell.of(WINDOW, Dir.SOUTH) : Cell.of(WALL));
				if (glass) g.set(x, y, z, AIR);
			}
			g.set(x, bottom - 1, oz, Cell.of(DECOR_SILL, Dir.NORTH));
			setIfOpen(g, x, top, oz, Cell.of(ROOF_EDGE));
		}
	}

	/**
	 * 窓を下げる（R57）：ガラスは壁の面のまま、窓のまわり（左右・上・下）の壁の1マス外に額縁を付け、外から窓が奥に見えるようにする。
	 * 空いているマスにだけ置く（窓台・植木箱・よろい戸・明かり・柱などがあれば、それを残す）。扉の前の頭の高さまでには置かない。
	 * 正面の1階の窓がポーチ・縁側にかかる時は、歩く所をふさがないよう上だけにする。
	 */
	private static void frameWindow(RoleGrid g, HousePlan p, Window w) {
		int bottom = windowBottom(p, w), top = bottom + w.height;
		int[] in = inward(w.wall);
		int ox = -in[0], oz = -in[1];
		int f = p.foundation, doorX = p.x0() + p.doorAlong, doorZ = p.z1() + 1;
		boolean onPorch = false;
		if (w.wall == Wall.FRONT && w.floor == 0 && (p.porch > 0 || p.hasEngawa())) {
			int px0 = p.hasEngawa() ? 0 : p.porchStart(), px1 = p.hasEngawa() ? p.width - 1 : px0 + p.porchWidth() - 1;
			onPorch = w.end() + 1 >= px0 && w.along - 1 <= px1;
		}
		for (int a = w.along - 1; a <= w.end() + 1; a++) {
			int[] c = wallCell(p, w, a);
			int x = c[0] + ox, z = c[1] + oz;
			boolean side = a < w.along || a > w.end();
			for (int y = bottom - 1; y <= top; y++) {
				boolean ring = side || y == bottom - 1 || y == top;
				if (!ring || onPorch && y < top) continue;
				if (x == doorX && z == doorZ && y <= f + 2) continue;
				if (g.inBounds(x, y, z)) setIfOpen(g, x, y, z, Cell.of(WINDOW_FRAME));
			}
		}
	}

	/** アーチ：窓のいちばん上の段の両はしのマスを、窓の真ん中の方を向いた逆さの階段にする。 */
	private static void arch(RoleGrid g, HousePlan p, Window w) {
		int y = windowBottom(p, w) + w.height - 1;
		int[] a = wallCell(p, w, w.along), b = wallCell(p, w, w.end());
		Dir toEnd = dirOf(Integer.signum(b[0] - a[0]), Integer.signum(b[1] - a[1]));
		g.set(a[0], y, a[1], Cell.of(ARCH, toEnd.opposite()));
		g.set(b[0], y, b[1], Cell.of(ARCH, toEnd));
	}

	/** 壁の窓のマス {x, z}。 */
	public static int[] wallCell(HousePlan p, Window w, int a) {
		return switch (w.wall) {
			case FRONT -> new int[] {p.x0() + a, frontZ(p, w)};
			case BACK -> new int[] {p.x0() + a, p.z0()};
			case LEFT -> new int[] {p.x0(), p.z0() + a};
			case RIGHT -> new int[] {p.x1(), p.z0() + a};
		};
	}

	/** 壁から部屋の側への向き {dx, dz}。 */
	private static int[] inward(Wall wall) {
		return switch (wall) {
			case FRONT -> new int[] {0, -1};
			case BACK -> new int[] {0, 1};
			case LEFT -> new int[] {1, 0};
			case RIGHT -> new int[] {-1, 0};
		};
	}

	/**
	 * 出した柱と梁：本体の四隅の柱を、壁の面の外の3マス（2面と斜め）にも地面から天井の段まで置く。
	 * 角の3マスのどこかに物がある（張り出し・ポーチ・塔・煙突・植え込みなど）角は出さない。2階の張り出しがある時は、正面の角は出さない。
	 * 2階から上の床の段と天井の段には、壁の面の1マス外をぐるりと梁で回す（空いているマスだけ）。
	 */
	private static void posts(RoleGrid g, HousePlan p) {
		int x0 = p.x0(), x1 = p.x1(), z0 = p.z0(), zt = p.zTop(), c = p.ceilingY();
		int[][] corners = {{x0, z0, -1, -1}, {x1, z0, 1, -1}, {x0, zt, -1, 1}, {x1, zt, 1, 1}};
		for (int[] k : corners) {
			if (k[3] > 0 && p.jettyOut() > 0) continue;
			int[][] cells = {{k[0] + k[2], k[1]}, {k[0], k[1] + k[3]}, {k[0] + k[2], k[1] + k[3]}};
			boolean free = true;
			for (int[] q : cells) for (int y = 0; y <= c && free; y++) free = g.inBounds(q[0], y, q[1]) && g.role(q[0], y, q[1]) == KEEP;
			if (!free) continue;
			for (int[] q : cells) for (int y = 0; y <= c; y++) g.set(q[0], y, q[1], FRAME);
		}
		for (int k = 1; k <= p.floors; k++) {
			if (k == p.floors && p.ridgeShift() != 0) continue; // 棟をずらした屋根（R96）は、軒が天井の段より下りることがある
			int y = p.floorY(k);
			for (int x = x0 - 1; x <= x1 + 1; x++) {
				beam(g, x, y, z0 - 1);
				beam(g, x, y, zt + 1);
			}
			for (int z = z0; z <= zt; z++) {
				beam(g, x0 - 1, y, z);
				beam(g, x1 + 1, y, z);
			}
		}
	}

	private static void beam(RoleGrid g, int x, int y, int z) {
		if (g.inBounds(x, y, z) && g.role(x, y, z) == KEEP) g.set(x, y, z, FRAME);
	}

	/** 窓の下の段（階の高さに収める）。 */
	public static int windowBottom(HousePlan p, Window w) {
		int floorY = p.floorY(w.floor);
		return Math.min(floorY + 1 + p.windowSill, floorY + p.floorHeight - w.height + 1);
	}

	/** 正面の窓がある壁の z（2階から上は、張り出しがあれば1マス前）。 */
	static int frontZ(HousePlan p, Window w) {
		return w.floor == 0 ? p.z1() : p.zTop();
	}

	private static boolean inBody(HousePlan p, int x, int z) {
		return x >= p.x0() && x <= p.x1() && z >= p.z0() && z <= p.z1();
	}

	private static void setIfOpen(RoleGrid g, int x, int y, int z, Cell cell) {
		if (Roof.open(g, x, y, z)) g.set(x, y, z, cell);
	}

	/** 張り出しの箱（共にする壁を含む）：{x0, z0, x1, z1}。 */
	static int[] wingBox(HousePlan p, Wing w) {
		return switch (w.side) {
			case LEFT -> new int[]{p.x0() - w.ext, p.z0() + w.offset, p.x0(), p.z0() + w.offset + w.len - 1};
			case RIGHT -> new int[]{p.x1(), p.z0() + w.offset, p.x1() + w.ext, p.z0() + w.offset + w.len - 1};
			case BACK -> new int[]{p.x0() + w.offset, p.z0() - w.ext, p.x0() + w.offset + w.len - 1, p.z0()};
			case FRONT -> new int[]{p.x0() + w.offset, p.z1(), p.x0() + w.offset + w.len - 1, p.z1() + w.ext};
		};
	}

	/**
	 * 張り出し：1階分の部屋と、本体へ向かって上がる片流れの屋根。
	 * 本体と同じ高さの棟（R53）は、本体と同じ階の数で、階ごとに出入口と窓。屋根は本体の屋根と重ねて作る（{@link HousePlan#mergedRoof()}）。
	 */
	private static void wing(RoleGrid g, HousePlan p, Wing w) {
		int f = p.foundation, h = p.floorHeight, cw = p.floorY(1), top = w.full ? p.wingFloors(w) : 1;
		boolean flatTop = w.full && p.flatRoof();
		int[] b = wingBox(p, w);
		for (int x = b[0]; x <= b[2]; x++) {
			for (int z = b[1]; z <= b[3]; z++) {
				// 本体と共にする壁は本体が作る。1階高い棟（R102）は、本体より上の階だけ作る
				boolean body = inBody(p, x, z);
				if (body && top <= p.floors) continue;
				boolean edgeX = x == b[0] || x == b[2], edgeZ = z == b[1] || z == b[3], edge = edgeX || edgeZ;
				if (!body) for (int y = 0; y < f; y++) g.set(x, y, z, FOUNDATION);
				for (int k = body ? p.floors : 0; k <= top; k++) {
					if (!body || k > p.floors) g.set(x, p.floorY(k), z, edge ? FRAME : (k == top && flatTop ? ROOF_TOP : FLOOR));
					if (k == top) break;
					for (int y = p.floorY(k) + 1; y <= p.floorY(k) + h; y++) g.set(x, y, z, edge ? (edgeX && edgeZ ? FRAME : WALL) : AIR);
				}
			}
		}
		// 出入口（本体と同じ高さの階だけ）と、外の壁の真ん中の窓（階ごと）
		int ox = switch (w.side) {
			case LEFT -> p.x0();
			case RIGHT -> p.x1();
			default -> p.x0() + w.opening;
		};
		int oz = switch (w.side) {
			case BACK -> p.z0();
			case FRONT -> p.z1();
			default -> p.z0() + w.opening;
		};
		boolean doorHere = w.side == HousePlan.Side.FRONT && p.doorOnWing;
		for (int k = 0; k < top; k++) {
			int fy = p.floorY(k);
			if (k < p.floors) {
				g.set(ox, fy + 1, oz, AIR);
				g.set(ox, fy + 2, oz, AIR);
			}
			if (k == 0 && doorHere) continue; // 1階の正面は扉（Q69）
			Window probe = new Window(Wall.FRONT, k, 0, 1, p.windowHeight);
			int bottom = windowBottom(p, probe);
			for (int y = bottom; y < bottom + p.windowHeight; y++) {
				switch (w.side) {
					case LEFT -> g.set(b[0], y, (b[1] + b[3]) / 2, Cell.of(WINDOW, Dir.WEST));
					case RIGHT -> g.set(b[2], y, (b[1] + b[3]) / 2, Cell.of(WINDOW, Dir.EAST));
					case BACK -> g.set((b[0] + b[2]) / 2, y, b[1], Cell.of(WINDOW, Dir.NORTH));
					case FRONT -> g.set((b[0] + b[2]) / 2, y, b[3], Cell.of(WINDOW, Dir.SOUTH));
				}
			}
			// 出が 7 以上の棟（R99）：横の壁にも、本体と同じ間で窓を並べる
			if (w.ext >= 7) longWingWindows(g, p, w, b, bottom);
		}
		// 1階高い棟（R102）：いちばん上の階へは、棟の外のはしの隅のはしご
		if (top > p.floors) {
			int t = p.floors - 1;
			int lx, lz;
			Dir face;
			switch (w.side) {
				case LEFT -> { lx = b[0] + 1; lz = b[1] + 1; face = Dir.EAST; }
				case RIGHT -> { lx = b[2] - 1; lz = b[1] + 1; face = Dir.WEST; }
				case BACK -> { lx = b[0] + 1; lz = b[1] + 1; face = Dir.SOUTH; }
				default -> { lx = b[0] + 1; lz = b[3] - 1; face = Dir.NORTH; }
			}
			for (int y = p.floorY(t) + 1; y <= p.floorY(t + 1); y++) g.set(lx, y, lz, Cell.of(LADDER, face));
		}
		if (w.full) return;
		// 屋根（本体の外の所だけ）
		int rx0, rz0, rw, rd;
		Dir high;
		switch (w.side) {
			case LEFT -> {
				rx0 = b[0]; rz0 = b[1]; rw = w.ext; rd = w.len; high = Dir.EAST;
			}
			case RIGHT -> {
				rx0 = p.x1() + 1; rz0 = b[1]; rw = w.ext; rd = w.len; high = Dir.WEST;
			}
			default -> {
				rx0 = b[0]; rz0 = b[1]; rw = w.len; rd = w.ext; high = Dir.SOUTH;
			}
		}
		int[][] lv = Roof.leanTo(rw, rd, high, p.pitch, p.wingRoofCap);
		for (int i = 0; i < rw; i++) {
			for (int j = 0; j < rd; j++) {
				int x = rx0 + i, z = rz0 + j;
				boolean edge = x == b[0] || x == b[2] || z == b[1] || z == b[3];
				for (int y = cw + 1; y <= cw + lv[i][j]; y++) g.set(x, y, z, edge ? WALL : AIR);
			}
		}
		Roof.place(g, rx0, rz0, lv, cw + 1);
		if (p.roofTrim) Roof.trim(g, rx0, rz0, lv, cw + 1);
	}

	/** 出の長い棟（R99）の横の壁の窓：本体の窓と同じ間（{@code window_gap}）で、共にする壁と外の角から離して並べる。 */
	private static void longWingWindows(RoleGrid g, HousePlan p, Wing w, int[] b, int bottom) {
		boolean alongX = w.side == HousePlan.Side.LEFT || w.side == HousePlan.Side.RIGHT;
		// 窓を置ける所：共にする壁と外の壁から 2 マス離す
		int lo = (alongX ? b[0] : b[1]) + 2, hi = (alongX ? b[2] : b[3]) - 2;
		for (int a = lo; a + p.windowWidth - 1 <= hi; a += p.windowWidth + p.windowGap) {
			for (int i = 0; i < p.windowWidth; i++) {
				for (int y = bottom; y < bottom + p.windowHeight; y++) {
					if (alongX) {
						if (!inBody(p, a + i, b[1])) g.set(a + i, y, b[1], Cell.of(WINDOW, Dir.NORTH));
						if (!inBody(p, a + i, b[3])) g.set(a + i, y, b[3], Cell.of(WINDOW, Dir.SOUTH));
					} else {
						if (!inBody(p, b[0], a + i)) g.set(b[0], y, a + i, Cell.of(WINDOW, Dir.WEST));
						if (!inBody(p, b[2], a + i)) g.set(b[2], y, a + i, Cell.of(WINDOW, Dir.EAST));
					}
				}
			}
		}
	}

	/**
	 * 段の破風（R62）：棟のはしの壁を、屋根の面より1段高くする（屋根の階段を壁にして、その上に縁取りのハーフブロック）。
	 * 屋根の段が階段のように上がるので、破風が段の形に見える。
	 */
	private static void stepGables(RoleGrid g, HousePlan p, int[][] lv, int[] o) {
		int base = p.roofBase();
		int[][] ends = p.ridgeAlongX ? new int[][] {{p.x0(), -1}, {p.x1(), -1}} : new int[][] {{-1, p.z0()}, {-1, p.zTop()}};
		for (int[] end : ends) {
			int n = p.ridgeAlongX ? p.zTop() - p.z0() + 1 : p.width;
			for (int t = 0; t < n; t++) {
				int x = end[0] >= 0 ? end[0] : p.x0() + t, z = end[1] >= 0 ? end[1] : p.z0() + t;
				int level = lv[x - o[0]][z - o[1]];
				if (level == Roof.NONE) continue;
				g.set(x, base + level, z, WALL);
				if (g.inBounds(x, base + level + 1, z)) g.set(x, base + level + 1, z, Cell.of(ROOF_TRIM_EDGE));
			}
		}
	}

	/**
	 * 屋根の高さの上限（R94）で平らにした所のふち（すぐ横が低いマス）を、縁取りの全部のブロックにする（屋根の縁取りがある時）。
	 */
	private static void capTrim(RoleGrid g, HousePlan p, int[][] lv, int[] o, int base) {
		if (p.roofCap <= 0 || !p.capsRoof()) return;
		int max = Roof.max(lv), rw = lv.length, rd = lv[0].length;
		if (max <= 0) return;
		for (int i = 0; i < rw; i++) {
			for (int j = 0; j < rd; j++) {
				if (lv[i][j] != max) continue;
				boolean rim = false;
				for (Dir d : Dir.values()) {
					int ni = i + d.dx(), nj = j + d.dz();
					if (ni >= 0 && nj >= 0 && ni < rw && nj < rd && lv[ni][nj] != Roof.NONE && lv[ni][nj] < max) rim = true;
				}
				int x = o[0] + i, y = base + max, z = o[1] + j;
				if (rim && g.inBounds(x, y, z) && g.role(x, y, z) == ROOF_TOP) g.set(x, y, z, ROOF_TRIM_TOP);
			}
		}
	}

	/** 平面（本体と棟の張り出し）の箱：{x0, z0, x1, z1}。 */
	private static int[] footprintBox(HousePlan p) {
		int[] b = {p.x0(), p.z0(), p.x1(), p.zTop()};
		for (Wing w : p.wings) {
			if (!w.full) continue;
			int[] wb = wingBox(p, w);
			b[0] = Math.min(b[0], wb[0]);
			b[1] = Math.min(b[1], wb[1]);
			b[2] = Math.max(b[2], wb[2]);
			b[3] = Math.max(b[3], wb[3]);
		}
		return b;
	}

	/**
	 * ロの字の中庭（R53）：床の高さに石の床、その上は空ける。正面の棟から中庭へ出る扉と、中庭の側の壁の窓（外と同じ並べ方。階ごとに同じ列）。
	 */
	private static void court(RoleGrid g, HousePlan p, int[] c) {
		int f = p.foundation, top = p.ceilingY();
		for (int x = c[0]; x <= c[2]; x++) {
			for (int z = c[1]; z <= c[3]; z++) {
				for (int y = 0; y < f; y++) g.set(x, y, z, FOUNDATION);
				g.set(x, f, z, FLOOR);
				for (int y = f + 1; y <= top; y++) g.set(x, y, z, AIR);
			}
		}
		int dx = p.courtDoorX(), dz = c[3] + 1;
		g.set(dx, f + 1, dz, Cell.of(DOOR_LOWER, Dir.NORTH));
		g.set(dx, f + 2, dz, Cell.of(DOOR_UPPER, Dir.NORTH));
		int cw = c[2] - c[0] + 1, cd = c[3] - c[1] + 1;
		for (int k = 0; k < p.floors; k++) {
			Window probe = new Window(Wall.FRONT, k, 0, p.windowWidth, p.windowHeight);
			int bottom = windowBottom(p, probe);
			for (int a : courtWindows(p, cw)) {
				for (int i = a; i < a + p.windowWidth; i++) {
					int x = c[0] + i;
					boolean door = k == 0 && x >= dx - 1 && x <= dx + 1;
					for (int y = bottom; y < bottom + p.windowHeight; y++) {
						g.set(x, y, c[1] - 1, Cell.of(WINDOW, Dir.SOUTH));
						if (!door) g.set(x, y, dz, Cell.of(WINDOW, Dir.NORTH));
					}
				}
			}
			for (int a : courtWindows(p, cd)) {
				for (int i = a; i < a + p.windowWidth; i++) {
					for (int y = bottom; y < bottom + p.windowHeight; y++) {
						g.set(c[0] - 1, y, c[1] + i, Cell.of(WINDOW, Dir.EAST));
						g.set(c[2] + 1, y, c[1] + i, Cell.of(WINDOW, Dir.WEST));
					}
				}
			}
		}
	}

	/** 中庭の側の壁（角を除いた長さ {@code room}）の窓の始まり（{@link HousePlan#placeOpenings()} と同じ並べ方）。 */
	private static List<Integer> courtWindows(HousePlan p, int room) {
		List<Integer> out = new ArrayList<>();
		int n = (room + p.windowGap) / (p.windowWidth + p.windowGap);
		if (n <= 0) return out;
		int used = n * p.windowWidth + (n - 1) * p.windowGap;
		int a = (room - used) / 2;
		for (int i = 0; i < n; i++) out.add(a + i * (p.windowWidth + p.windowGap));
		return out;
	}

	/**
	 * 出っ張るドーマー（R82、design.md 2.22）：正面の斜面から前に出る、幅 3 の小さな壁と窓と切妻屋根。
	 * 付けられない所（斜面がまっすぐでない・棟が低い・壁や屋根でない物にかかる）のドーマーは付けない。
	 */
	private static void dormersOut(RoleGrid g, HousePlan p, int[][] lv, int[] o, int base) {
		int right = Integer.MIN_VALUE;
		for (int i = 1; i <= p.dormers; i++) {
			int x = p.x0() + i * p.width / (p.dormers + 1);
			if (x - 1 <= right + 1) continue; // 隣のドーマーとくっつく
			List<Object[]> cells = null;
			for (int jf : dormerRows(p, lv, o, x)) {
				for (int h = Math.min(2, p.windowHeight); h >= 1 && cells == null; h--) cells = dormerCells(g, p, lv, o, base, x, jf, h);
				if (cells != null) break;
			}
			if (cells == null) continue;
			for (Object[] q : cells) {
				int[] at = (int[]) q[0];
				Cell c = (Cell) q[1];
				if (q[2] != Boolean.TRUE) g.set(at[0], at[1], at[2], c);
				else if (g.inBounds(at[0], at[1], at[2])) setIfOpen(g, at[0], at[1], at[2], c);
			}
			right = x + 1;
		}
	}

	/** 屋根の、ドーマーに置きかえてよい役割。 */
	private static boolean dormerReplaceable(BuildingRole r) {
		return r == AIR || r == KEEP || r == ROOF || r == ROOF_EDGE || r == ROOF_TOP;
	}

	/**
	 * 窓の列の候補（表の添え字）：平面の中で、すぐ前の列が低い列を前から2つまで。屋根の上に乗るように、正面の壁の上の列（平面のふち）は後に回す。
	 */
	private static List<Integer> dormerRows(HousePlan p, int[][] lv, int[] o, int x) {
		int ix = x - o[0], rd = lv[0].length;
		List<Integer> inner = new ArrayList<>(), edge = new ArrayList<>();
		if (ix - 1 < 0 || ix + 1 >= lv.length) return inner;
		for (int j = rd - 1; j >= 0 && inner.size() + edge.size() < 2; j--) {
			int level = lv[ix][j];
			if (level < 1 || !p.inFootprint(x, o[1] + j)) continue;
			if ((j + 1 < rd ? lv[ix][j + 1] : -1) >= level) continue;
			(p.footprintEdge(x, o[1] + j) ? edge : inner).add(j);
		}
		inner.addAll(edge);
		return inner;
	}

	/** 真ん中が {@code x}、窓の列が {@code jf}、窓の高さ {@code h} のドーマーのマス（{位置, マス, 空いている時だけ置くか}）。付けられなければ null。 */
	private static List<Object[]> dormerCells(RoleGrid g, HousePlan p, int[][] lv, int[] o, int base, int x, int jf, int h) {
		int ix = x - o[0];
		int zf = o[1] + jf, yw = base + lv[ix][jf], yr = yw + h;
		if (!p.inFootprint(x - 1, zf) || !p.inFootprint(x + 1, zf) || !p.inFootprint(x, zf - 1) || p.footprintEdge(x, zf - 1)) return null;
		List<Object[]> out = new ArrayList<>();
		boolean closed = false;
		for (int j = jf; j >= 0 && !closed; j--) {
			int level = lv[ix][j], z = o[1] + j, r = base + level;
			if (lv[ix - 1][j] != level || lv[ix + 1][j] != level) return null;
			if (r > yr + 1) return null;
			if (r == yr + 1) {
				// 本体の屋根の下：横の屋根の階段のすき間をふさぐ
				out.add(new Object[] {new int[] {x - 1, yr, z}, Cell.of(WALL), true});
				out.add(new Object[] {new int[] {x + 1, yr, z}, Cell.of(WALL), true});
				closed = true;
			} else if (r == yr) {
				out.add(new Object[] {new int[] {x, yr + 1, z}, Cell.of(ROOF_EDGE), false});
				closed = true;
			} else {
				if (j != jf && (p.footprintEdge(x - 1, z) || p.footprintEdge(x + 1, z) || !p.inFootprint(x - 1, z) || !p.inFootprint(x + 1, z))) return null;
				for (int y = Math.max(yw, r); y < yr; y++) {
					out.add(new Object[] {new int[] {x - 1, y, z}, Cell.of(WALL), false});
					out.add(new Object[] {new int[] {x + 1, y, z}, Cell.of(WALL), false});
					out.add(new Object[] {new int[] {x, y, z}, j == jf ? Cell.of(WINDOW, Dir.SOUTH) : Cell.of(AIR), false});
				}
				out.add(new Object[] {new int[] {x - 1, yr, z}, Cell.of(ROOF, Dir.EAST), false});
				out.add(new Object[] {new int[] {x + 1, yr, z}, Cell.of(ROOF, Dir.WEST), false});
				out.add(new Object[] {new int[] {x, yr, z}, j == jf ? Cell.of(WALL) : Cell.of(AIR), false});
				out.add(new Object[] {new int[] {x, yr + 1, z}, Cell.of(ROOF_EDGE), false});
			}
		}
		if (!closed) return null;
		for (Object[] q : out) {
			int[] at = (int[]) q[0];
			if (!g.inBounds(at[0], at[1], at[2]) || !dormerReplaceable((BuildingRole) g.role(at[0], at[1], at[2]))) return null;
		}
		// 窓の前が空いていること
		for (int y = yw; y < yr; y++) if (!g.inBounds(x, y, zf + 1) || !Roof.open(g, x, y, zf + 1)) return null;
		// 軒：1マス前へ出す（空いている所だけ）
		out.add(new Object[] {new int[] {x - 1, yr, zf + 1}, Cell.of(ROOF, Dir.EAST), true});
		out.add(new Object[] {new int[] {x + 1, yr, zf + 1}, Cell.of(ROOF, Dir.WEST), true});
		out.add(new Object[] {new int[] {x, yr + 1, zf + 1}, Cell.of(ROOF_EDGE), true});
		return out;
	}

	/** 屋根の窓：正面側の斜面の、いちばん外の1段目に窓を入れ、上にハーフブロックをかぶせる。 */
	private static void dormers(RoleGrid g, HousePlan p, int[][] lv) {
		boolean frontSlope = p.roof == RoofShape.HIP || p.roof == RoofShape.HIP_GABLE || p.roof == RoofShape.MANSARD || p.ridgeAlongX;
		if (p.dormers <= 0 || !frontSlope || Roof.max(lv) < 2) return;
		int[] o = p.bodyRoofOrigin();
		int base = p.roofBase(), rd = lv[0].length;
		for (int i = 1; i <= p.dormers; i++) {
			int x = p.x0() + i * p.width / (p.dormers + 1);
			int ix = x - o[0];
			for (int j = rd - 1; j >= 0; j--) {
				int level = lv[ix][j];
				if (level < 1) continue;
				int z = o[1] + j;
				Cell c = g.get(x, base + level, z);
				if (c != null && c.role() == ROOF && c.facing() == Dir.NORTH && c.corner() == Corner.STRAIGHT) {
					g.set(x, base + level, z, Cell.of(WINDOW, Dir.SOUTH));
					setIfOpen(g, x, base + level + 1, z, Cell.of(ROOF_EDGE));
				}
				break;
			}
		}
	}
}
