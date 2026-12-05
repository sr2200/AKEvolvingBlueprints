package com.akf.blueprints.core.evolve;

import com.akf.blueprints.core.shared.gene.Genome;

/**
 * 2つの案の見た目の違い（design.md 2.14、R39）。組み立てた後の形と材料で比べる。
 * 似すぎの判定（{@link NextGeneration}）が、遺伝子の違いと一緒に使う。
 */
@FunctionalInterface
public interface Appearance {
	/** 比べない（いつも「すっかり違う」）。 */
	Appearance NONE = (a, b) -> 100;

	/** 違うマスの百分率（0〜100）。同じ見た目なら 0、大きさが違えば 100。 */
	int difference(Genome a, Genome b);
}
