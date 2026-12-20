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
import com.akf.blueprints.world.HouseRecords;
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
 * <p>使ったブロックが、完成して印の消えた家（{@link HouseRecords}）の中なら、印を置かずにその家の改築にする（R120）。
 *
 * @param anchor  基準の点（{@link BlueprintPlacement}）
 * @param front   正面の向く方角（横の4方向）
 * @param clicked 使ったブロック
 */
public record PlaceMarkerC2S(BlockPos anchor, Direction front, BlockPos clicked) implements CustomPacketPayload {
	public static final Type<PlaceMarkerC2S> TYPE = new Type<>(AkBlueprints.id("place_marker"));
	public static final StreamCodec<RegistryFriendlyByteBuf, PlaceMarkerC2S> CODEC = StreamCodec.composite(
			BlockPos.STREAM_CODEC, PlaceMarkerC2S::anchor,
			Direction.STREAM_CODEC, PlaceMarkerC2S::front,
			BlockPos.STREAM_CODEC, PlaceMarkerC2S::clicked,
			PlaceMarkerC2S::new);

	/** 使ったブロックを基準の点とする（テスト用）。 */
	public PlaceMarkerC2S(BlockPos anchor, Direction front) {
		this(anchor, front, anchor);
	}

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
		if (!level.isLoaded(clicked) || !player.isWithinBlockInteractionRange(clicked, REACH_BUFFER)) return;
		Optional<HouseRecords.House> house = HouseRecords.get(level.getServer()).at(level.dimension(), clicked);
		if (house.isPresent()) {
			renovate(player, level, house.get(), bp);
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

	/** 完成した家の改築（R120）：印を前の場所に置き直し、前の設計図で建てたことにしてから、新しい設計図にする。 */
	private static void renovate(ServerPlayer player, ServerLevel level, HouseRecords.House house, BlueprintComponent bp) {
		BlockPos pos = house.marker();
		if (!level.isLoaded(pos) || !(level.getBlockEntity(pos) instanceof BuildMarkerBlockEntity) && !level.getBlockState(pos).canBeReplaced()) {
			player.sendOverlayMessage(Component.translatable("message.ak_blueprints.marker.blocked"));
			return;
		}
		if (!(level.getBlockEntity(pos) instanceof BuildMarkerBlockEntity)) level.setBlock(pos, ModBlocks.BUILD_MARKER.defaultBlockState(), Block.UPDATE_ALL);
		if (!(level.getBlockEntity(pos) instanceof BuildMarkerBlockEntity marker)) return;
		if (marker.blueprint() == null) {
			marker.setup(house.blueprint(), new BlueprintPlacement(house.origin(), house.front(), house.width(), house.depth(), house.height()), player.getUUID(),
					house.fillArray());
		}
		String refused = marker.renovate(bp);
		if (refused != null) {
			// 改築できない時は、置き直した印を消して元のまま（家の記録も残す）
			level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
			player.sendOverlayMessage(Component.translatable(refused));
			return;
		}
		HouseRecords.get(level.getServer()).remove(house);
		SoundEvents.WOOD.placeSound().ifPresent(sound -> level.playSound(null, pos, sound.value(), SoundSource.BLOCKS, 1.0F, 1.0F));
		player.sendOverlayMessage(Component.translatable("message.ak_blueprints.renovate.started", BlueprintItem.displayName(bp)));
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
