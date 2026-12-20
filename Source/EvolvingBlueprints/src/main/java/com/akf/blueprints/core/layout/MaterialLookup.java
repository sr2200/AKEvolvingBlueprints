package com.akf.blueprints.core.layout;

/**
 * 材料の遺伝子の番号から、材料の一式の ID を引く（材料の組で決まる。無ければ null）。
 * 直す決まり「壁と屋根が同じ材料にならない」が使う。
 */
@FunctionalInterface
public interface MaterialLookup {
	MaterialLookup NONE = (gene, index) -> null;

	String material(String gene, int index);

	/**
	 * 遺伝子の色（{@code main_color}・{@code accent_color}。R63）で候補をしぼった引き方。色を使わない引き方は自分のまま。
	 * 組み立て（{@link BuildingPlan}）・直す決まりは、これで引く。
	 */
	default MaterialLookup forGenome(com.akf.blueprints.core.shared.gene.Genome genome) {
		return this;
	}

	/** 家具の組（R116。材料の組の飾りの {@code furniture}。無ければ同梱の既定）。 */
	default FurnitureSet furniture() {
		return FurnitureSet.DEFAULT;
	}
}
