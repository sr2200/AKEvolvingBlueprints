package com.akf.blueprints.core.shared.fix;

import java.util.ArrayList;
import java.util.List;

/** 確かめを順に全部当てる。 */
public final class Checker<T> {
	private final List<CheckRule<? super T>> rules;

	public Checker(List<? extends CheckRule<? super T>> rules) {
		this.rules = List.copyOf(rules);
	}

	public List<CheckRule<? super T>> rules() {
		return rules;
	}

	/** 全部の確かめで見つかった所。 */
	public List<Problem> check(T target) {
		List<Problem> out = new ArrayList<>();
		for (CheckRule<? super T> rule : rules) out.addAll(rule.check(target));
		return out;
	}

	public boolean passes(T target) {
		for (CheckRule<? super T> rule : rules) {
			if (!rule.check(target).isEmpty()) return false;
		}
		return true;
	}
}
