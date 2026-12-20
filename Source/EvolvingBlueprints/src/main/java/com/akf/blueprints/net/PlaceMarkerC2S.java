package com.akf.blueprints.net;

import com.akf.blueprints.AkBlueprints;
import com.akf.blueprints.block.BuildMarkerBlockEntity;
import com.akf.blueprints.config.ModConfig;
import com.akf.blueprints.data.Definitions;
import com.akf.blueprints.item.BlueprintComponent;
import com.akf.blueprints.item.BlueprintItem;
import com.akf.blueprints.registry.ModBlocks;
import com.akf.blueprints.world.BlueprintPlacement;
import com.akf.blueprints.world.BlueprintPlacer;
import com.akf.blueprints.world.BuiltBlueprint;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

/**
 * 建築の印を置く（design.md 2.8・4.4、R19）。向きはクライアントで決めるので、パケットで送る。
 * サーバーは、設計図を持っているか・届く所か・印のマスが空いているかを確かめる。設計図は減らない。
 *
 * @param anchor 基準の点（{@link BlueprintPlacement}）
 * @param front  正面の向く方角（横の4方向）
 */
public record PlaceMarkerC2S(BlockPos anchor, Direction front) implements CustomPacketPayload {
	public static final Type<PlaceMarkerC2S> TYPE = new Type<>(AkBlueprints.id("place_marker"));
	public static final StreamCodec<RegistryFriendlyByteBuf, PlaceMarkerC2S> CODEC = StreamCodec.composite(
			BlockPos.STREAM_CODEC, PlaceMarkerC2S::anchor,
			Direction.STREAM_CODEC, PlaceMarkerC2S::front,
			PlaceMarkerC2S::new);

	/** 基準の点が、ふつうの届く距離からどれだけ遠くてよいか（ブロック）。 */
	private static final double REACH_BUFFER = 1.0;

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}

	public void handle(ServerPlayer player) {
		BlueprintComponent bp = held(player);
		if (bp == null || front.getAxis().isVertical() || !player.isWithinBlockInteractionRange(anchor, REACH_BUFFER)) return;
		ServerLevel level = player.level();
		Optional<BuiltBlueprint> built = BuiltBlueprint.cached(bp, Definitions.current());
		if (built.isEmpty()) {
			player.sendOverlayMessage(Component.translatable("message.ak_blueprints.marker.unknown_kind"));
			return;
		}
		BlueprintPlacement placement = BlueprintPlacement.at(anchor, front, built.get());
		BlockPos pos = placement.markerPos(ModConfig.get().markerPosition);
		if (!level.isLoaded(pos) || !level.isInWorldBounds(pos) || !level.getBlockState(pos).canBeReplaced()) {
			player.sendOverlayMessage(Component.translatable("message.ak_blueprints.marker.blocked"));
			return;
		}
		level.setBlock(pos, ModBlocks.BUILD_MARKER.defaultBlockState(), Block.UPDATE_ALL);
		if (level.getBlockEntity(pos) instanceof BuildMarkerBlockEntity marker) {
			// 斜面に合わせる（R118）：今の地形で、敷地の下の低い所へ土台を伸ばす深さを決める
			int[] fill = BlueprintPlacer.groundFill(level, placement.origin(), built.get().rotated(placement.rotation()).grid(),
					BlueprintPlacer.stilts(built.get()), ModConfig.get().groundFillDepth);
			marker.setup(bp, placement, player.getUUID(), fill);
			marker.countAndCheck();
		}
		SoundEvents.WOOD.placeSound().ifPresent(sound -> level.playSound(null, pos, sound.value(), SoundSource.BLOCKS, 1.0F, 1.0F));
		player.sendOverlayMessage(Component.translatable("message.ak_blueprints.marker.placed", BlueprintItem.displayName(bp)));
	}

	/** 利き手か、もう片方の手に持った設計図。 */
	private static BlueprintComponent held(ServerPlayer player) {
		for (InteractionHand hand : InteractionHand.values()) {
			ItemStack stack = player.getItemInHand(hand);
			BlueprintComponent bp = BlueprintItem.blueprint(stack);
			if (bp != null) return bp;
		}
		return null;
	}
}
