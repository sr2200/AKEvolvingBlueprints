package com.akf.blueprints.fit;

import com.akf.blueprints.core.fit.ShapeClass;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.AbstractBannerBlock;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.ChainBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.SignBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.StainedGlassBlock;
import net.minecraft.world.level.block.TorchBlock;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;
import org.jspecify.annotations.Nullable;

/**
 * ブロック → 形の種類（design.md 2.29「比べ方」）。ブロックのクラス・タグ・当たり判定の形で決める。
 * 知らないブロック（ほかの Mod の物で、この世界に無い。null で渡す）は「全部」。
 */
public final class BlockShapes {
	private static final Set<Block> GROUND = Set.of(Blocks.GRASS_BLOCK, Blocks.DIRT, Blocks.COARSE_DIRT, Blocks.PODZOL, Blocks.ROOTED_DIRT, Blocks.MUD,
			Blocks.MYCELIUM, Blocks.SAND, Blocks.RED_SAND, Blocks.GRAVEL, Blocks.STONE, Blocks.DEEPSLATE, Blocks.GRANITE, Blocks.DIORITE, Blocks.ANDESITE,
			Blocks.TUFF, Blocks.DIRT_PATH, Blocks.FARMLAND, Blocks.CLAY, Blocks.SNOW_BLOCK, Blocks.BEDROCK);

	private BlockShapes() {
	}

	public static ShapeClass of(@Nullable BlockState state) {
		if (state == null) return ShapeClass.FULL;
		if (state.isAir() || state.liquid()) return ShapeClass.EMPTY;
		Block b = state.getBlock();
		if (b instanceof DoorBlock) return ShapeClass.DOOR;
		if (b instanceof StairBlock) return ShapeClass.STAIR;
		if (b instanceof SlabBlock) return state.getValueOrElse(BlockStateProperties.SLAB_TYPE, SlabType.BOTTOM) == SlabType.DOUBLE ? ShapeClass.FULL : ShapeClass.SLAB;
		if (state.is(BlockTags.IMPERMEABLE) || b instanceof TransparentBlock || b instanceof StainedGlassBlock || b instanceof IronBarsBlock) return ShapeClass.WINDOW;
		if (b instanceof FenceBlock || b instanceof FenceGateBlock || b instanceof WallBlock || b instanceof TorchBlock || b instanceof LanternBlock
				|| b instanceof AbstractBannerBlock || b instanceof TrapDoorBlock || b instanceof LadderBlock || b instanceof ChainBlock
				|| b instanceof SignBlock || b instanceof BellBlock || b instanceof ButtonBlock || b instanceof CandleBlock || b instanceof FlowerPotBlock) {
			return ShapeClass.DECOR;
		}
		// 草花・雪の層など、置きかえられる物は空
		if (state.canBeReplaced()) return ShapeClass.EMPTY;
		if (state.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO)) return ShapeClass.FULL;
		if (state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty()) return ShapeClass.EMPTY;
		return ShapeClass.DECOR;
	}

	/** 地面のブロック（土・草・砂・石・砂利など。Q79）。 */
	public static boolean ground(@Nullable BlockState state) {
		if (state == null) return false;
		// タグ（ワールドの中）と、よく使うブロック（タグを読む前でも分かるように）
		return GROUND.contains(state.getBlock()) || state.is(BlockTags.DIRT) || state.is(BlockTags.SAND) || state.is(BlockTags.BASE_STONE_OVERWORLD)
				|| state.is(Blocks.WATER);
	}
}
