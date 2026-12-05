package com.akf.blueprints.world;

import com.akf.blueprints.AkBlueprints;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.server.level.ServerPlayer;

/**
 * 進捗（design.md 2.11、R25）。{@code minecraft:impossible} の条件 {@code done} を持つ進捗を、遊びの中で与える。
 * 机を手に入れる進捗（{@code root}）だけは、データの条件（持ち物）で決まる。
 */
public final class ModAdvancements {
	/** はじめての設計：机で設計図を作った。 */
	public static final String FIRST_BLUEPRINT = "first_blueprint";
	/** 代を重ねて：机で第 10 世代になった。 */
	public static final String TENTH_GENERATION = "tenth_generation";
	/** 棟上げ：建築の印の割合が半分を超えた。 */
	public static final String RAISING = "raising";
	/** 自分だけの家：印を置いた建物が完成した。 */
	public static final String MY_HOUSE = "my_house";
	/** 古い図面：宝箱から見本の設計図を見つけた。 */
	public static final String FOUND_SAMPLE = "found_sample";

	/** 第何世代で {@link #TENTH_GENERATION} にするか。 */
	public static final int GENERATION_GOAL = 10;
	/** 棟上げとする割合。 */
	public static final double RAISING_RATIO = 0.5;

	private ModAdvancements() {
	}

	/** 進捗を与える（もう持っていれば何もしない）。 */
	public static void award(ServerPlayer player, String name) {
		AdvancementHolder holder = player.level().getServer().getAdvancements().get(AkBlueprints.id(name));
		if (holder != null) player.getAdvancements().award(holder, "done");
	}
}
