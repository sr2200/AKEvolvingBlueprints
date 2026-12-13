package com.akf.blueprints.world;

import com.akf.blueprints.config.ModConfig;
import com.akf.blueprints.core.shared.grid.Pos;
import com.akf.blueprints.core.shared.grid.Rotation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.BlockHitResult;

/**
 * 設計図を置く場所の決め方（design.md 2.8）。クライアントの表示とサーバーの印で、同じ計算を使う。
 *
 * <ul>
 *   <li>基準の点 {@code anchor}：見ている地面のブロック。敷地の正面のふちの真ん中の、いちばん下の段（地面の高さ）になる</li>
 *   <li>{@code front}：正面（扉）の向く方角。既定は、見ている人の方</li>
 *   <li>敷地の北西の角（{@code origin}）と、印の場所を、ここから決める</li>
 *   <li>印は、既定では正面のふちの真ん中のすぐ外（基準の点の1つ前）に置く（R86）。設定 {@code marker_position} が {@code front_left} なら、
 *   正面から建物を見て左の角の、すぐ外（斜め）。高さはどちらも地面の1つ上。敷地の中のブロックとぶつからない</li>
 * </ul>
 *
 * @param origin 敷地の北西の角の、いちばん下の段（{@link BlueprintPlacer} の {@code origin}）
 * @param front  正面の向く方角
 * @param width  回した後の幅（x）
 * @param depth  回した後の奥行き（z）
 * @param height 高さ
 */
public record BlueprintPlacement(BlockPos origin, Direction front, int width, int depth, int height) {
	/** 基準の点と正面の向きから、置く場所を決める。{@code siteWidth}・{@code siteDepth} は回す前（正面が南）の大きさ。 */
	public static BlueprintPlacement at(BlockPos anchor, Direction front, int siteWidth, int siteDepth, int height) {
		Rotation rotation = BlueprintPlacer.rotationFor(front);
		Pos a = rotation.apply(new Pos(siteWidth / 2, 0, siteDepth - 1), siteWidth, siteDepth);
		BlockPos origin = anchor.offset(-a.x(), 0, -a.z());
		return new BlueprintPlacement(origin, front, rotation.width(siteWidth, siteDepth), rotation.depth(siteWidth, siteDepth), height);
	}

	/** 組み立てた設計図を、基準の点と正面の向きで置く場所。 */
	public static BlueprintPlacement at(BlockPos anchor, Direction front, BuiltBlueprint built) {
		var grid = built.layout().grid();
		return at(anchor, front, grid.width(), grid.depth(), grid.height());
	}

	/** 見ている所（ブロックに当たった結果）から基準の点を決める。上の面ならそのブロック、横の面なら当たった面の外の1つ下。 */
	public static BlockPos anchorOf(BlockHitResult hit) {
		return anchorOf(hit.getBlockPos(), hit.getDirection());
	}

	/** 当たったブロックと面から基準の点を決める。 */
	public static BlockPos anchorOf(BlockPos clicked, Direction face) {
		if (face == Direction.UP) return clicked;
		return clicked.relative(face).below();
	}

	public Rotation rotation() {
		return BlueprintPlacer.rotationFor(front);
	}

	/** 建築の印の場所。{@code position} は設定 {@code marker_position} の値（{@code front_left} でなければ正面の真ん中）。 */
	public BlockPos markerPos(String position) {
		Rotation rotation = rotation();
		int w = rotation.width(width, depth); // 回す前の幅（90度の時は入れかわる）
		int d = rotation.depth(width, depth);
		Pos local = ModConfig.MARKER_FRONT_LEFT.equals(position) ? new Pos(-1, 1, d) : new Pos(w / 2, 1, d);
		Pos p = rotation.apply(local, w, d);
		return origin.offset(p.x(), p.y(), p.z());
	}

	/** 敷地の中か（回した後の大きさで見る）。 */
	public boolean contains(BlockPos pos) {
		int x = pos.getX() - origin.getX(), y = pos.getY() - origin.getY(), z = pos.getZ() - origin.getZ();
		return x >= 0 && y >= 0 && z >= 0 && x < width && y < height && z < depth;
	}

	/** 敷地のいちばん遠い角。 */
	public BlockPos far() {
		return origin.offset(width - 1, height - 1, depth - 1);
	}
}
