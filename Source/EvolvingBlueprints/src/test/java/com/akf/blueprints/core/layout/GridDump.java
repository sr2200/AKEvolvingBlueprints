package com.akf.blueprints.core.layout;

import com.akf.blueprints.core.shared.grid.RoleGrid;

/** 調べる時に使う：役割の格子を段ごとに文字で書く。 */
final class GridDump {
	private GridDump() {
	}

	static char ch(BuildingRole r) {
		return switch (r) {
			case AIR -> '.';
			case KEEP -> ' ';
			case FOUNDATION -> 'F';
			case FLOOR -> '_';
			case WALL -> '#';
			case FRAME -> 'H';
			case ROOF -> '^';
			case ROOF_EDGE -> '-';
			case ROOF_TOP -> 'T';
			case ROOF_TRIM -> 'v';
			case ROOF_TRIM_EDGE -> '~';
			case ROOF_TRIM_TOP -> 't';
			case BRACKET -> 'b';
			case WINDOW -> 'o';
			case DOOR_LOWER, DOOR_UPPER -> 'D';
			case STAIR -> 's';
			case LADDER -> 'L';
			case ACCENT -> 'a';
			case DECOR_PLANTER -> 'p';
			case DECOR_CHIMNEY -> 'C';
			case FENCE -> '|';
			case FENCE_GATE -> 'g';
			case WATER -> 'w';
			case WHEEL -> 'O';
			case HAY -> 'Y';
			case SAIL -> 'S';
			case DECOR_BEACON -> 'B';
			default -> '*';
		};
	}

	static String dump(RoleGrid g) {
		StringBuilder sb = new StringBuilder();
		for (int y = 0; y < g.height(); y++) {
			sb.append("y=").append(y).append('\n');
			for (int z = 0; z < g.depth(); z++) {
				for (int x = 0; x < g.width(); x++) sb.append(ch((BuildingRole) g.role(x, y, z)));
				sb.append('\n');
			}
		}
		return sb.toString();
	}
}
