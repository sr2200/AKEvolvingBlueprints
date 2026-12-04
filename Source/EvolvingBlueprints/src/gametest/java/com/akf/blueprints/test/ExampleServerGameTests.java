package com.akf.blueprints.test;

import com.akf.blueprints.config.ModConfig;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;

/**
 * サーバーのゲーム内自動テストの見本（{@code gradlew runGameTest}、{@code build.bat gametest}）。
 * 1つのメソッドが1つのテスト。空の小さな場所（構造物 {@code fabric-gametest-api-v1:empty}）の中で動く。
 * 設計書のテスト番号（T1〜）をメソッドの説明に書いておく。
 */
public class ExampleServerGameTests {
	/** 設定が読まれていて、範囲に収まっている。 */
	@GameTest
	public void configIsLoaded(GameTestHelper helper) {
		ModConfig config = ModConfig.get();
		helper.assertTrue(config != null, "config is not loaded");
		helper.assertTrue(config.exampleValue >= ModConfig.MIN_EXAMPLE_VALUE && config.exampleValue <= ModConfig.MAX_EXAMPLE_VALUE,
				"example_value out of range: " + config.exampleValue);
		helper.succeed();
	}

	/** 見本：ブロックを置いて確かめる（座標はテストの場所の中の相対座標）。 */
	@GameTest
	public void placesABlock(GameTestHelper helper) {
		BlockPos pos = new BlockPos(1, 1, 1);
		helper.setBlock(pos, Blocks.STONE);
		helper.assertBlockPresent(Blocks.STONE, pos);
		helper.succeed();
	}
}
