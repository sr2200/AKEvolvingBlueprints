package com.akf.blueprints.core.layout;

/**
 * 材料の遺伝子の番号から、材料の一式の ID を引く（材料の組で決まる。無ければ null）。
 * 直す決まり「壁と屋根が同じ材料にならない」が使う。
 */
@FunctionalInterface
public interface MaterialLookup {
	MaterialLookup NONE = (gene, index) -> null;

	String material(String gene, int index);
}
