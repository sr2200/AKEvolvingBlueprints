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
