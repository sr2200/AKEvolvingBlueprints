package com.akf.blueprints.core.layout;

import com.akf.blueprints.core.shared.grid.Role;

/**
 * 区画図（R55、design.md 2.17）の中の建物のマス：どの枠の設計図の、どの役割か。ブロックへの置き換えは、その設計図の材料の組で行う。
 * 空気と {@link BuildingRole#KEEP} は包まない（区画図の空気・触らない所と同じ）。
 *
 * @param member 机の建物の枠の番号（0〜3）
 * @param role   その設計図での役割
 */
public record MemberRole(int member, BuildingRole role) implements Role {
	@Override
	public String name() {
		return role.name();
	}

	@Override
	public boolean solid() {
		return role.solid();
	}

	@Override
	public boolean passable() {
		return role.passable();
	}

	@Override
	public boolean walkable() {
		return role.walkable();
	}

	@Override
	public boolean climbable() {
		return role.climbable();
	}

	/** 建物の役割（区画図の中の建物なら、包んだ役割）。 */
	public static BuildingRole base(Role r) {
		return r instanceof MemberRole m ? m.role() : (BuildingRole) r;
	}
}
