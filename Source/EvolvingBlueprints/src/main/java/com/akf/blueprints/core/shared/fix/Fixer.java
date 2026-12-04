package com.akf.blueprints.core.shared.fix;

import java.util.ArrayList;
import java.util.List;

/** 直す決まりを、上から順に1回ずつ当てる。 */
public final class Fixer<T> {
	private final List<FixRule<? super T>> rules;

	public Fixer(List<? extends FixRule<? super T>> rules) {
		this.rules = List.copyOf(rules);
	}

	public List<FixRule<? super T>> rules() {
		return rules;
	}

	/** 決まりを当て、何か変えた決まりの名前を返す（当てた順）。 */
	public List<String> apply(T target) {
		List<String> changed = new ArrayList<>();
		for (FixRule<? super T> rule : rules) {
			if (rule.apply(target)) changed.add(rule.id());
		}
		return changed;
	}
}
