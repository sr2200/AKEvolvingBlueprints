package com.akf.blueprints.core.shared.fix;

import java.util.List;

/** 確かめ1つ。決まりに合わない所を返す（合っていれば空）。 */
public interface CheckRule<T> {
	String id();

	List<Problem> check(T target);
}
