package com.akf.blueprints.core.layout;

import static org.junit.jupiter.api.Assertions.*;

import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.grid.Cell;
import com.akf.blueprints.core.shared.grid.Dir;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

/** T31：明かり・旗は、はり付ける壁がある所にだけ置き、旗は扉にかからない（design.md 2.3「壁に付ける飾り」）。 */
class DecorSupportTest {
	@Test
	void removesLightInFrontOfWindow() {
		RoleGrid g = new RoleGrid(3, 3, 3, BuildingRole.AIR);
		g.set(0, 1, 1, BuildingRole.WALL);
		g.set(1, 1, 1, Cell.of(BuildingRole.WINDOW, Dir.SOUTH));
		g.set(0, 1, 2, Cell.of(BuildingRole.DECOR_LIGHT, Dir.SOUTH));
		g.set(1, 1, 2, Cell.of(BuildingRole.DECOR_LIGHT, Dir.SOUTH));
		g.set(2, 1, 2, Cell.of(BuildingRole.DECOR_BANNER, Dir.SOUTH));

		assertEquals(2, DecorSupport.prune(g));
		assertEquals(BuildingRole.DECOR_LIGHT, g.role(0, 1, 2), "壁の前の明かりは残る");
		assertEquals(BuildingRole.AIR, g.role(1, 1, 2), "窓の前の明かりは取る");
		assertEquals(BuildingRole.AIR, g.role(2, 1, 2), "空気の前の旗は取る");
	}

	/** はしごの後ろの窓は壁にする（窓はガラス板で、はしごを支えられない）。見本「平原の納屋」の東のはしごで見つけた。 */
	@Test
	void windowBehindALadderBecomesWall() {
		RoleGrid g = new RoleGrid(3, 3, 3, BuildingRole.AIR);
		g.set(1, 1, 0, Cell.of(BuildingRole.WINDOW, Dir.NORTH));
		g.set(1, 1, 1, Cell.of(BuildingRole.LADDER, Dir.SOUTH));
		assertEquals(0, DecorSupport.prune(g));
		assertEquals(BuildingRole.WALL, g.role(1, 1, 0));
		assertEquals(BuildingRole.LADDER, g.role(1, 1, 1), "はしごは残す");

		Layout barn = Layouts.BARN.build(SmallKindsTest.with(Layouts.BARN, "width", 11, "depth", 13, "wall_height", 5, "loft", 2, "lean_to", 1,
				"roof_shape", 1, "big_door", 1, "loft_door", 1, "stalls", 2, "hay", 2, "lower_wall", 1, "lights", 1), new Site(15, 15, 16));
		assertEquals("", unsupportedLadders(barn.grid()), "平原の納屋");
	}

	/** どの種類でも、はしごの後ろは窓にならない（乱数の遺伝子）。 */
	@Test
	void noKindPutsAWindowBehindALadder() {
		SplittableRandom r = new SplittableRandom(88);
		for (LayoutBuilder b : Layouts.all()) {
			for (int i = 0; i < 300; i++) {
				Genome genome = LayoutChecksTest.randomGenome(b.defaultSpec(), r);
				Layout l = b.build(genome, LayoutChecksTest.randomSite(b, r));
				assertEquals("", unsupportedLadders(l.grid()), b.id() + " " + genome);
			}
		}
	}

	private static String unsupportedLadders(RoleGrid g) {
		StringBuilder sb = new StringBuilder();
		for (int x = 0; x < g.width(); x++) {
			for (int y = 0; y < g.height(); y++) {
				for (int z = 0; z < g.depth(); z++) {
					Cell c = g.get(x, y, z);
					if (c == null || c.role() != BuildingRole.LADDER) continue;
					Dir back = c.facing().opposite();
					int bx = x + back.dx(), bz = z + back.dz();
					if (!g.inBounds(bx, y, bz)) continue;
					var behind = g.role(bx, y, bz);
					if (behind == BuildingRole.WINDOW || behind == BuildingRole.WINDOW_FRAME) sb.append(x).append(',').append(y).append(',').append(z).append(' ');
				}
			}
		}
		return sb.toString();
	}

	/** T59：作物は耕した土の上だけ、鐘は上がはり付ける役割の所だけ。看板も壁にはり付く（段階12f）。 */
	@Test
	void cropsNeedFarmlandAndBellsNeedACeiling() {
		RoleGrid g = new RoleGrid(3, 3, 3, BuildingRole.AIR);
		g.set(0, 0, 0, BuildingRole.FARMLAND);
		g.set(0, 1, 0, BuildingRole.CROP);
		g.set(1, 0, 0, BuildingRole.FLOOR);
		g.set(1, 1, 0, BuildingRole.CROP);
		g.set(0, 2, 2, BuildingRole.FRAME);
		g.set(0, 1, 2, BuildingRole.DECOR_BELL);
		g.set(2, 1, 2, BuildingRole.DECOR_BELL);
		g.set(2, 1, 1, Cell.of(BuildingRole.DECOR_SIGN, Dir.SOUTH));
		assertEquals(3, DecorSupport.prune(g));
		assertEquals(BuildingRole.CROP, g.role(0, 1, 0), "耕した土の上の作物は残る");
		assertEquals(BuildingRole.AIR, g.role(1, 1, 0), "床の上の作物は取る");
		assertEquals(BuildingRole.DECOR_BELL, g.role(0, 1, 2), "柱から吊る鐘は残る");
		assertEquals(BuildingRole.AIR, g.role(2, 1, 2), "上に何も無い鐘は取る");
		assertEquals(BuildingRole.AIR, g.role(2, 1, 1), "後ろに壁の無い看板は取る");
	}

	@Test
	void everyCottageHangsDecorOnWalls() {
		checkMany(Layouts.COTTAGE, 31);
	}

	@Test
	void everyTowerHangsDecorOnWalls() {
		checkMany(Layouts.TOWER, 131);
	}

	private static void checkMany(LayoutBuilder builder, long seed) {
		SplittableRandom r = new SplittableRandom(seed);
		for (int i = 0; i < 5_000; i++) {
			Genome genome = LayoutChecksTest.randomGenome(builder.defaultSpec(), r);
			Site site = LayoutChecksTest.randomSite(r);
			RoleGrid g = builder.build(genome, site).grid();
			for (int x = 0; x < g.width(); x++) {
				for (int y = 0; y < g.height(); y++) {
					for (int z = 0; z < g.depth(); z++) {
						Cell c = g.get(x, y, z);
						if (!DecorSupport.HANGING.contains(c.role())) continue;
						String where = "#" + i + " " + site + " " + genome + " (" + x + "," + y + "," + z + ")\n" + GridDump.dump(g);
						assertTrue(DecorSupport.supported(g, x, y, z, c.facing()), "後ろに壁が無い " + c.role() + " " + where);
						if (c.role() == BuildingRole.DECOR_BANNER) {
							Dir back = c.facing().opposite();
							assertNotEquals(BuildingRole.DOOR_UPPER, g.role(x + back.dx(), y - 1, z + back.dz()), "旗が扉にかかる " + where);
						}
					}
				}
			}
		}
	}
}
