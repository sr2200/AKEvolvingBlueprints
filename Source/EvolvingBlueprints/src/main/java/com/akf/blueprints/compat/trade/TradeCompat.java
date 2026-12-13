package com.akf.blueprints.compat.trade;

import com.akf.blueprints.AkBlueprints;
import net.fabricmc.loader.api.FabricLoader;

/**
 * AK Trade Expansion が入っているかを見て、入っている時だけ {@link TradeIntegration} を呼ぶ入口（design.md 8章）。
 * このクラス自身は Trade Expansion のクラスを使わないので、いつ読み込んでもよい。
 */
public final class TradeCompat {
	public static final String MOD_ID = "ak_trade_expansion";
	public static final boolean LOADED = FabricLoader.getInstance().isModLoaded(MOD_ID);

	private TradeCompat() {
	}

	/**
	 * 初期化（メインの初期化から、サーバーとクライアントの両方で）：村の建物を設計図の見た目で建てる仕組み（R92）を登録する。
	 * 見た目の仕組み（FacilityLook）が無い古い Trade Expansion なら、ログに出して飛ばす（見本の設計図・設計士の事務所はデータなので動く）。
	 */
	public static void init() {
		if (!LOADED) return;
		try {
			TradeIntegration.registerLook();
		} catch (LinkageError e) {
			AkBlueprints.LOGGER.warn("AK Trade Expansion is too old to build village buildings from blueprints (needs FacilityLook): {}", e.toString());
		}
	}
}
