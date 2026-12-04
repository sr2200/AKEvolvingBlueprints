package com.akf.blueprints.core.shared.fix;

import com.akf.blueprints.core.shared.grid.Pos;

/**
 * 確かめで見つかった、決まりに合わない所。
 *
 * @param rule   見つけた確かめの名前
 * @param detail 中身（ログ・テスト用。表示用の文ではない）
 * @param pos    場所（無ければ null）
 */
public record Problem(String rule, String detail, Pos pos) {
	@Override
	public String toString() {
		return rule + ": " + detail + (pos == null ? "" : " at " + pos.x() + "," + pos.y() + "," + pos.z());
	}
}
