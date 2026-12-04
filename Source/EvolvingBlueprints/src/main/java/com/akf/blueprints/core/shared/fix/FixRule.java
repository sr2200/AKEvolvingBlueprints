package com.akf.blueprints.core.shared.fix;

/** 直す決まり1つ。{@link Fixer} が決まった順に当てる。 */
public interface FixRule<T> {
	/** 決まりの名前（ログ・テスト用）。 */
	String id();

	/** 決まりに合わない所を直す。何か変えたら true。 */
	boolean apply(T target);
}
