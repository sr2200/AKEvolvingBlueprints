package com.akf.blueprints.core.layout;

/** 屋根の形。 */
public enum RoofShape {
	/** 切妻。 */
	GABLE,
	/** 寄棟。 */
	HIP,
	/** 片流れ。 */
	SHED,
	/** 平ら（小屋は低い塀つき、塔はぎざぎざの塀）。 */
	FLAT,
	/** 腰折れ（下が急で上がゆるい）。 */
	GAMBREL,
	/** とんがり（塔）。 */
	SPIRE,
	/** 入母屋（下は寄棟、上は切妻。切妻の三角は壁。R36）。 */
	HIP_GABLE,
	/** マンサード（腰折れを4方向に。R36）。 */
	MANSARD,
	/** のこぎり屋根（片流れのくり返し。段の落ちる面は窓。R36）。 */
	SAWTOOTH,
	/** 反り屋根（切妻の軒先を平らにして反らせる。R36）。 */
	CURVED,
	/** ドーム（塔。R36）。 */
	DOME
}
