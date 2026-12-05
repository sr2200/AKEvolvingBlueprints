package com.akf.blueprints.core.build;

/** 世界（または試しの並び）の、敷地の中の位置にあるブロックの ID（例 {@code minecraft:oak_planks}）。 */
@FunctionalInterface
public interface BlockLookup {
	String blockAt(int x, int y, int z);
}
