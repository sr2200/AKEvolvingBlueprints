package com.akf.blueprints.test.probe;

import com.akf.blueprints.client.render.BlockMesh;
import java.util.Arrays;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 段階1（表示の確かめ、Q11・Q12）用の、決まった形の建物。組み立て（core/layout）がまだ無いので、手で決めた形を使う。
 * 床・壁・柱・窓（ガラス板と色付きガラス）・切妻の屋根（階段）・まわりの葉（色が付く）を持ち、本番に近い面の数にする。
 * 高さが壁より十分あれば、5段ごとに床を入れた塔にする。
 */
public final class ProbeStructures {
	private ProbeStructures() {
	}

	private record Palette(Block planks, Block log, Block stairs, Block floor, Block leaves) {
	}

	private static final Palette[] PALETTES = {
			new Palette(Blocks.OAK_PLANKS, Blocks.OAK_LOG, Blocks.OAK_STAIRS, Blocks.COBBLESTONE, Blocks.OAK_LEAVES),
			new Palette(Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_LOG, Blocks.SPRUCE_STAIRS, Blocks.STONE_BRICKS, Blocks.SPRUCE_LEAVES),
			new Palette(Blocks.BIRCH_PLANKS, Blocks.BIRCH_LOG, Blocks.BIRCH_STAIRS, Blocks.SMOOTH_STONE, Blocks.BIRCH_LEAVES),
			new Palette(Blocks.DARK_OAK_PLANKS, Blocks.DARK_OAK_LOG, Blocks.DARK_OAK_STAIRS, Blocks.DEEPSLATE_BRICKS, Blocks.DARK_OAK_LEAVES),
	};

	/** 幅 sx・高さ sy・奥行き sz の建物を組み立てる。variant で材料を変える。 */
	public static BlockMesh build(int sx, int sy, int sz, int variant) {
		BlockState[] grid = make(sx, sy, sz, PALETTES[Math.floorMod(variant, PALETTES.length)]);
		return BlockMesh.build(sx, sy, sz, (x, y, z) -> grid[(y * sz + z) * sx + x]);
	}

	private static BlockState[] make(int sx, int sy, int sz, Palette p) {
		BlockState air = Blocks.AIR.defaultBlockState();
		BlockState[] g = new BlockState[sx * sy * sz];
		Arrays.fill(g, air);
		// 外側1マスは葉の植え込み用に空ける。
		int x0 = 1, x1 = sx - 2, z0 = 1, z1 = sz - 2;
		int roof = (z1 - z0) / 2 + 1;
		int wallTop = Math.max(3, sy - roof - 1);
		for (int x = x0; x <= x1; x++) {
			for (int z = z0; z <= z1; z++) {
				set(g, sx, sz, x, 0, z, p.floor().defaultBlockState());
				for (int y = 1; y <= wallTop; y++) {
					boolean edgeX = x == x0 || x == x1;
					boolean edgeZ = z == z0 || z == z1;
					if (y % 5 == 0 && y < wallTop) {
						set(g, sx, sz, x, y, z, p.planks().defaultBlockState()); // 階の床
					} else if (edgeX && edgeZ) {
						set(g, sx, sz, x, y, z, p.log().defaultBlockState());
					} else if (edgeX || edgeZ) {
						int along = edgeX ? z : x;
						int floorY = y % 5;
						boolean window = along % 3 == 0 && (floorY == 2 || floorY == 3);
						boolean door = z == z0 && x == (x0 + x1) / 2 && y <= 2;
						BlockState wall;
						if (door) wall = air;
						else if (window) wall = (x == x1 ? Blocks.STAINED_GLASS.pick(DyeColor.LIGHT_BLUE) : Blocks.GLASS_PANE).defaultBlockState();
						else wall = p.planks().defaultBlockState();
						set(g, sx, sz, x, y, z, wall);
					}
				}
			}
		}
		// 切妻の屋根（棟は X 方向）。
		for (int i = 0; i < roof; i++) {
			int y = wallTop + 1 + i;
			if (y >= sy) break;
			int zn = z0 + i, zs = z1 - i;
			for (int x = x0 - 1; x <= x1 + 1; x++) {
				if (x < 0 || x >= sx) continue;
				if (zn < zs) {
					set(g, sx, sz, x, y, zn, stairs(p, Direction.SOUTH));
					set(g, sx, sz, x, y, zs, stairs(p, Direction.NORTH));
					if (x == x0 || x == x1) {
						for (int z = zn + 1; z < zs; z++) set(g, sx, sz, x, y, z, p.planks().defaultBlockState());
					}
				} else {
					set(g, sx, sz, x, y, zn, p.planks().defaultBlockState()); // 棟
				}
			}
		}
		// まわりの植え込み（色の付く葉）。
		for (int x = 0; x < sx; x += 2) {
			set(g, sx, sz, x, 0, 0, p.leaves().defaultBlockState());
			set(g, sx, sz, x, 0, sz - 1, p.leaves().defaultBlockState());
		}
		return g;
	}

	private static BlockState stairs(Palette p, Direction facing) {
		return p.stairs().defaultBlockState().setValue(StairBlock.FACING, facing);
	}

	private static void set(BlockState[] g, int sx, int sz, int x, int y, int z, BlockState state) {
		int sy = g.length / (sx * sz);
		if (x < 0 || y < 0 || z < 0 || x >= sx || y >= sy || z >= sz) return;
		g[(y * sz + z) * sx + x] = state;
	}
}
