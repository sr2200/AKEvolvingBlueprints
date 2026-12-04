package com.akf.blueprints.core.shared.grid;

/**
 * マスの役割（壁・床・罠など）。決まった一覧にせず、使う Mod がそれぞれ作る（多くは enum で実装する）。
 * 性質は確かめ（{@code fix/check}）が使う。
 */
public interface Role {
	/** 役割の名前（保存・ログ用）。 */
	String name();

	/** ブロックがあり、ほかのブロックの支えになる（扉・はしごも true）。 */
	boolean solid();

	/** 人が通れる（空気・扉・はしご）。 */
	boolean passable();

	/** 上に立てる。 */
	boolean walkable();

	/** 中で上り下りできる（はしご）。 */
	boolean climbable();
}
