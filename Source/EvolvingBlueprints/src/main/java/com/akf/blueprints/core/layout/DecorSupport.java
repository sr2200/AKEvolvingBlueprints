package com.akf.blueprints.core.layout;

import com.akf.blueprints.core.shared.grid.Cell;
import com.akf.blueprints.core.shared.grid.Dir;
import com.akf.blueprints.core.shared.grid.Role;
import com.akf.blueprints.core.shared.grid.RoleGrid;

import java.util.EnumSet;
import java.util.Set;

/**
 * 壁にはり付く飾り（明かり・旗・看板）・作物・鐘を、はり付ける壁が無い所から取る（design.md 2.3「壁に付ける飾り」）。
 * 明かり（壁の松明）と旗（壁の旗）は、後ろ（向きと反対）が全部のブロックでないと、バニラでは置けない・落ちる。
 * はしごも同じなので、はしごの後ろの窓（ガラス板）は壁にする（はしごは上り下りに要るので取らない）。
 */
public final class DecorSupport {
	/** はり付く飾り。 */
	static final Set<BuildingRole> HANGING = EnumSet.of(BuildingRole.DECOR_LIGHT, BuildingRole.DECOR_BANNER, BuildingRole.DECOR_SIGN);
	/** はり付ける後ろになれる役割（全部のブロックになるもの）。 */
	static final Set<BuildingRole> SUPPORT = EnumSet.of(BuildingRole.FOUNDATION, BuildingRole.FLOOR, BuildingRole.WALL, BuildingRole.WALL_MIX,
			BuildingRole.FRAME, BuildingRole.ROOF_TOP, BuildingRole.ROOF_TRIM_TOP, BuildingRole.ACCENT, BuildingRole.DECOR_CHIMNEY,
			BuildingRole.WALL_AGED, BuildingRole.WALL_MIX_AGED, BuildingRole.FOUNDATION_AGED, BuildingRole.ACCENT_AGED,
			BuildingRole.TRUNK, BuildingRole.DECOR_CLOCK, BuildingRole.FURNACE, BuildingRole.PATH, BuildingRole.HAY);

	private DecorSupport() {
	}

	/** はり付ける後ろが無い飾りを空気にする。取った数を返す。 */
	public static int prune(RoleGrid g) {
		int removed = 0;
		for (int x = 0; x < g.width(); x++) {
			for (int y = 0; y < g.height(); y++) {
				for (int z = 0; z < g.depth(); z++) {
					Cell cell = g.get(x, y, z);
					if (cell == null || !(cell.role() instanceof BuildingRole r)) continue;
					// 作物は耕した土の上だけ、鐘は上がはり付ける役割の所だけ（段階12）
					if (r == BuildingRole.CROP && !(y > 0 && g.role(x, y - 1, z) == BuildingRole.FARMLAND)
							|| r == BuildingRole.DECOR_BELL && !(y + 1 < g.height() && g.role(x, y + 1, z) instanceof BuildingRole above && SUPPORT.contains(above))) {
						g.set(x, y, z, BuildingRole.AIR);
						removed++;
						continue;
					}
					if (r == BuildingRole.LADDER) {
						backLadder(g, x, y, z, cell.facing());
						continue;
					}
					if (!HANGING.contains(r)) continue;
					if (supported(g, x, y, z, cell.facing())) continue;
					g.set(x, y, z, BuildingRole.AIR);
					removed++;
				}
			}
		}
		return removed;
	}

	/** はしごの後ろが窓なら壁にする（窓はガラス板で、はしごを支えられない）。 */
	private static void backLadder(RoleGrid g, int x, int y, int z, Dir facing) {
		if (facing == null) return;
		Dir back = facing.opposite();
		int bx = x + back.dx(), bz = z + back.dz();
		if (!g.inBounds(bx, y, bz)) return;
		Role behind = g.role(bx, y, bz);
		if (behind == BuildingRole.WINDOW || behind == BuildingRole.WINDOW_FRAME) g.set(bx, y, bz, BuildingRole.WALL);
	}

	/** 向き {@code facing}（外）の飾りの後ろが、はり付ける役割か。 */
	static boolean supported(RoleGrid g, int x, int y, int z, Dir facing) {
		if (facing == null) return false;
		Dir back = facing.opposite();
		int bx = x + back.dx(), bz = z + back.dz();
		if (!g.inBounds(bx, y, bz)) return false;
		Role behind = g.role(bx, y, bz);
		return behind instanceof BuildingRole b && SUPPORT.contains(b);
	}
}
