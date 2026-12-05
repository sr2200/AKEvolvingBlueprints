package com.akf.blueprints.core.evolve;

import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Deque;
import java.util.List;
import java.util.Optional;

/**
 * 「戻る」のための、最近の世代の覚え（R7）。古いものから捨てる。乱数は使わない。
 * 何を覚えるか（世代と、その時の選び方など）は使う側が決める。
 *
 * @param <T> 1つの世代で覚えるもの
 */
public final class History<T> {
	private final int limit;
	private final Deque<T> steps = new ArrayDeque<>();

	/** @param limit 覚える数（0 なら戻れない） */
	public History(int limit) {
		if (limit < 0) throw new IllegalArgumentException("limit < 0");
		this.limit = limit;
	}

	/** 保存したものから作り直す（古い順）。{@code limit} を超えた古いものは捨てる。 */
	public History(int limit, Collection<T> oldestFirst) {
		this(limit);
		oldestFirst.forEach(this::push);
	}

	/** 次の世代へ進む前に、今の世代を覚える。 */
	public void push(T step) {
		if (limit == 0) return;
		steps.addLast(step);
		while (steps.size() > limit) steps.removeFirst();
	}

	/** 1つ前に戻る。覚えが無ければ空。 */
	public Optional<T> back() {
		return Optional.ofNullable(steps.pollLast());
	}

	/** 覚えている中でいちばん前に戻る。それより後の覚えは消える。覚えが無ければ空。 */
	public Optional<T> first() {
		Optional<T> oldest = Optional.ofNullable(steps.peekFirst());
		steps.clear();
		return oldest;
	}

	public boolean canGoBack() {
		return !steps.isEmpty();
	}

	public int size() {
		return steps.size();
	}

	public int limit() {
		return limit;
	}

	/** 保存用（古い順）。 */
	public List<T> entries() {
		return List.copyOf(steps);
	}

	public void clear() {
		steps.clear();
	}
}
