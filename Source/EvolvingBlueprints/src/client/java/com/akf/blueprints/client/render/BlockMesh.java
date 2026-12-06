package com.akf.blueprints.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Arrays;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.BlockQuadOutput;
import net.minecraft.client.renderer.block.BlockStateModelSet;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.CardinalLighting;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

/**
 * ブロックの並びを、描ける頂点の並びに一度だけ組み立てて持っておく（design.md 1.3 の「一度まとめて描いて使い回す」、Q11・Q12）。
 * <p>組み立てはバニラの地形と同じ {@link ModelBlockRenderer}（隠れる面を省く・角の影）。光は世界に関係なく一番明るくする。
 * 描く時は持っている頂点を {@link #emit} で渡すだけなので、毎フレームのモデルの組み立ては無い。
 * <p>クライアントのスレッドでだけ使う。
 */
public final class BlockMesh {
	/** 格子の中のブロック。範囲の外・何も無い所は空気を返す。 */
	@FunctionalInterface
	public interface BlockSource {
		BlockState get(int x, int y, int z);
	}

	/** 1頂点の数：x y z 色 u v 法線x 法線y 法線z。 */
	private static final int STRIDE = 9;

	private final int sizeX;
	private final int sizeY;
	private final int sizeZ;
	/** 不透明と切り抜き（ガラス以外）。 */
	private final int[] opaque;
	/** 半透明（色付きガラスなど）。 */
	private final int[] translucent;
	private final int blocks;

	private BlockMesh(int sizeX, int sizeY, int sizeZ, int[] opaque, int[] translucent, int blocks) {
		this.sizeX = sizeX;
		this.sizeY = sizeY;
		this.sizeZ = sizeZ;
		this.opaque = opaque;
		this.translucent = translucent;
		this.blocks = blocks;
	}

	public int sizeX() {
		return sizeX;
	}

	public int sizeY() {
		return sizeY;
	}

	public int sizeZ() {
		return sizeZ;
	}

	/** 空気でないブロックの数。 */
	public int blockCount() {
		return blocks;
	}

	/** 面（四角形）の数。 */
	public int quadCount() {
		return (opaque.length + translucent.length) / STRIDE / 4;
	}

	public boolean hasTranslucent() {
		return translucent.length > 0;
	}

	/** 水の代わりに描くブロック。 */
	private static final BlockState WATER_STAND_IN = Blocks.STAINED_GLASS.pick(net.minecraft.world.item.DyeColor.LIGHT_BLUE).defaultBlockState();

	/** 幅 sizeX・高さ sizeY・奥行き sizeZ の格子を組み立てる。クライアントのスレッドで呼ぶ。 */
	public static BlockMesh build(int sizeX, int sizeY, int sizeZ, BlockSource source) {
		return build(sizeX, sizeY, sizeZ, source, 0.0F);
	}

	/**
	 * 格子を組み立てる。{@code inflate} が 0 より大きければ、ブロックごとに面を真ん中から外へその分だけ広げる
	 * （世界にあるブロックと同じ所に描いても、面がちらつかないように。赤い表示に使う）。
	 */
	public static BlockMesh build(int sizeX, int sizeY, int sizeZ, BlockSource source, float inflate) {
		float scale = 1.0F + 2.0F * inflate;
		Minecraft minecraft = Minecraft.getInstance();
		BlockStateModelSet models = minecraft.getModelManager().getBlockStateModelSet();
		boolean ambientOcclusion = minecraft.options.ambientOcclusion().get();
		ModelBlockRenderer renderer = new ModelBlockRenderer(ambientOcclusion, true, minecraft.getBlockColors());
		Grid grid = new Grid(sizeX, sizeY, sizeZ, source, plainsBiome(minecraft));
		VertexList opaque = new VertexList();
		VertexList translucent = new VertexList();
		BlockQuadOutput output = (x, y, z, quad, instance) -> {
			VertexList list = quad.materialInfo().layer() == ChunkSectionLayer.TRANSLUCENT ? translucent : opaque;
			Vector3fc normal = quad.direction().getUnitVec3f();
			for (int v = 0; v < 4; v++) {
				Vector3fc p = quad.position(v);
				long uv = quad.packedUV(v);
				list.add((p.x() - 0.5F) * scale + 0.5F + x, (p.y() - 0.5F) * scale + 0.5F + y, (p.z() - 0.5F) * scale + 0.5F + z, instance.getColor(v),
						UVPair.unpackU(uv),
						UVPair.unpackV(uv),
						normal.x(), normal.y(), normal.z());
			}
		};
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		int blocks = 0;
		for (int y = 0; y < sizeY; y++) {
			for (int z = 0; z < sizeZ; z++) {
				for (int x = 0; x < sizeX; x++) {
					BlockState state = source.get(x, y, z);
					if (state.isAir()) continue;
					blocks++;
					// 水はブロックの形の描き方で描けないので、薄い青の色付きガラスで描く（design.md 2.16）
					if (!state.getFluidState().isEmpty() && state.getRenderShape() != RenderShape.MODEL) state = WATER_STAND_IN;
					if (state.getRenderShape() != RenderShape.MODEL) continue;
					pos.set(x, y, z);
					BlockStateModel model = models.get(state);
					renderer.tesselateBlock(output, x, y, z, grid, pos, state, model, state.getSeed(pos));
				}
			}
		}
		return new BlockMesh(sizeX, sizeY, sizeZ, opaque.toArray(), translucent.toArray(), blocks);
	}

	/**
	 * 頂点を渡す。{@code pose} で動かし、色に {@code tint}（ARGB。0xFFFFFFFF でそのまま）を掛ける。
	 *
	 * @param translucentPart true なら半透明の面、false なら不透明と切り抜きの面
	 */
	public void emit(PoseStack.Pose pose, VertexConsumer buffer, boolean translucentPart, int tint) {
		int[] data = translucentPart ? translucent : opaque;
		Matrix4f matrix = pose.pose();
		Vector3f p = new Vector3f();
		Vector3f n = new Vector3f();
		boolean plain = tint == 0xFFFFFFFF;
		for (int i = 0; i < data.length; i += STRIDE) {
			matrix.transformPosition(Float.intBitsToFloat(data[i]), Float.intBitsToFloat(data[i + 1]), Float.intBitsToFloat(data[i + 2]), p);
			pose.transformNormal(Float.intBitsToFloat(data[i + 6]), Float.intBitsToFloat(data[i + 7]), Float.intBitsToFloat(data[i + 8]), n);
			int color = plain ? data[i + 3] : multiply(data[i + 3], tint);
			buffer.addVertex(p.x, p.y, p.z, color, Float.intBitsToFloat(data[i + 4]), Float.intBitsToFloat(data[i + 5]),
					OverlayTexture.NO_OVERLAY, LightCoordsUtil.FULL_BRIGHT, n.x, n.y, n.z);
		}
	}

	private static int multiply(int a, int b) {
		int alpha = ((a >>> 24) * (b >>> 24)) / 255;
		int red = ((a >> 16 & 0xFF) * (b >> 16 & 0xFF)) / 255;
		int green = ((a >> 8 & 0xFF) * (b >> 8 & 0xFF)) / 255;
		int blue = ((a & 0xFF) * (b & 0xFF)) / 255;
		return alpha << 24 | red << 16 | green << 8 | blue;
	}

	private static @Nullable Holder<Biome> plainsBiome(Minecraft minecraft) {
		if (minecraft.level == null) return null;
		return minecraft.level.registryAccess().lookupOrThrow(Registries.BIOME).get(Biomes.PLAINS).orElse(null);
	}

	/** 組み立ての時に {@link ModelBlockRenderer} に見せる、格子だけの世界。 */
	private record Grid(int sizeX, int sizeY, int sizeZ, BlockSource source, @Nullable Holder<Biome> biome) implements BlockAndTintGetter {
		@Override
		public BlockState getBlockState(BlockPos pos) {
			int x = pos.getX();
			int y = pos.getY();
			int z = pos.getZ();
			if (x < 0 || y < 0 || z < 0 || x >= sizeX || y >= sizeY || z >= sizeZ) return Blocks.AIR.defaultBlockState();
			return source.get(x, y, z);
		}

		@Override
		public FluidState getFluidState(BlockPos pos) {
			return getBlockState(pos).getFluidState();
		}

		@Override
		public @Nullable BlockEntity getBlockEntity(BlockPos pos) {
			return null;
		}

		@Override
		public CardinalLighting cardinalLighting() {
			return CardinalLighting.DEFAULT;
		}

		@Override
		public LevelLightEngine getLightEngine() {
			return LevelLightEngine.EMPTY;
		}

		@Override
		public int getBlockTint(BlockPos pos, ColorResolver color) {
			return biome == null ? -1 : color.getColor(biome.value(), pos.getX(), pos.getZ());
		}

		@Override
		public int getHeight() {
			return sizeY;
		}

		@Override
		public int getMinY() {
			return 0;
		}
	}

	/** 頂点をためる。 */
	private static final class VertexList {
		private int[] data = new int[STRIDE * 4 * 256];
		private int size;

		void add(float x, float y, float z, int color, float u, float v, float nx, float ny, float nz) {
			if (size + STRIDE > data.length) data = Arrays.copyOf(data, data.length * 2);
			data[size++] = Float.floatToRawIntBits(x);
			data[size++] = Float.floatToRawIntBits(y);
			data[size++] = Float.floatToRawIntBits(z);
			data[size++] = color;
			data[size++] = Float.floatToRawIntBits(u);
			data[size++] = Float.floatToRawIntBits(v);
			data[size++] = Float.floatToRawIntBits(nx);
			data[size++] = Float.floatToRawIntBits(ny);
			data[size++] = Float.floatToRawIntBits(nz);
		}

		int[] toArray() {
			return Arrays.copyOf(data, size);
		}
	}
}
