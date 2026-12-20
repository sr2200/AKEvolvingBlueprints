package com.akf.blueprints.book;

import com.akf.blueprints.config.ModConfig;
import com.akf.blueprints.item.BlueprintComponent;
import com.akf.blueprints.item.BlueprintItem;
import com.akf.blueprints.menu.DeskMenu;
import com.akf.blueprints.net.BookS2C;
import com.akf.blueprints.registry.ModBlocks;
import com.akf.blueprints.world.BlueprintBookData;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import org.jspecify.annotations.Nullable;

/** 設計図帳の操作（サーバー。design.md 2.12・4.3、R24）。 */
public final class BookService {
	/** 「机のそば」とする距離（ブロック）。 */
	public static final int DESK_DISTANCE = 8;

	private BookService() {
	}

	/** 設計図帳を開く（送る）。{@code target} がほかの人なら、見るだけ。 */
	public static void send(ServerPlayer viewer, UUID target, String targetName, boolean open, @Nullable String notice) {
		BlueprintBookData data = BlueprintBookData.get(viewer.level().getServer());
		boolean own = viewer.getUUID().equals(target);
		BookView view = new BookView(targetName, own, data.book(target), ModConfig.get().favoriteLimit, own && nearDesk(viewer), notice == null ? "" : notice);
		if (ServerPlayNetworking.canSend(viewer, BookS2C.TYPE)) ServerPlayNetworking.send(viewer, new BookS2C(open, view));
	}

	/** 自分の設計図帳の操作。 */
	public static void act(ServerPlayer player, String action, int index) {
		BlueprintBookData data = BlueprintBookData.get(player.level().getServer());
		UUID id = player.getUUID();
		String notice = null;
		boolean open = false;
		switch (action) {
			case "open" -> open = true;
			case "favorite_add" -> {
				BlueprintComponent bp = held(player);
				if (bp == null) notice = "screen.ak_blueprints.book.notice.no_blueprint";
				else notice = switch (data.addFavorite(id, bp, ModConfig.get().favoriteLimit)) {
					case ADDED -> "screen.ak_blueprints.book.notice.added";
					case ALREADY -> "screen.ak_blueprints.book.notice.already";
					case FULL -> "screen.ak_blueprints.book.notice.full";
				};
			}
			case "favorite_remove" -> {
				if (data.removeFavorite(id, index)) notice = "screen.ak_blueprints.book.notice.removed";
			}
			case "grow_toggle" -> {
				notice = switch (data.toggleGrow(id, index)) {
					case ON -> "screen.ak_blueprints.book.notice.grow_on";
					case OFF -> "screen.ak_blueprints.book.notice.grow_off";
					case FULL -> "screen.ak_blueprints.book.notice.grow_full";
					case NONE -> null;
				};
			}
			case "built_add" -> {
				BlueprintComponent bp = held(player);
				if (bp == null) notice = "screen.ak_blueprints.book.notice.no_blueprint";
				else {
					data.recordBuilt(id, bp, System.currentTimeMillis());
					notice = "screen.ak_blueprints.book.notice.built_added";
				}
			}
			case "built_remove" -> {
				if (data.removeBuilt(id, index)) notice = "screen.ak_blueprints.book.notice.built_removed";
			}
			case "favorite_make" -> {
				List<BlueprintComponent> fav = data.book(id).favorites();
				if (index < 0 || index >= fav.size()) return;
				if (!nearDesk(player)) {
					notice = "screen.ak_blueprints.book.notice.no_desk";
				} else {
					ItemStack stack = BlueprintItem.create(fav.get(index));
					if (!player.getInventory().add(stack) && !stack.isEmpty()) Block.popResource(player.level(), player.blockPosition(), stack);
					notice = "screen.ak_blueprints.book.notice.made";
				}
			}
			default -> {
				return;
			}
		}
		send(player, id, player.getPlainTextName(), open, notice);
	}

	/**
	 * お気に入りに入れる・建てた設計図に載せる設計図（R69・R74、design.md 2.18・2.19）。利き手 → もう片方の手 → マウスで持っている物 → 開いている机の枠、の順で
	 * 最初に見つかったもの。
	 */
	static @Nullable BlueprintComponent held(ServerPlayer player) {
		for (InteractionHand hand : InteractionHand.values()) {
			BlueprintComponent bp = BlueprintItem.blueprint(player.getItemInHand(hand));
			if (bp != null) return bp;
		}
		BlueprintComponent carried = BlueprintItem.blueprint(player.containerMenu.getCarried());
		if (carried != null) return carried;
		if (player.containerMenu instanceof DeskMenu menu && menu.desk() != null && !menu.desk().isRemoved()) {
			return BlueprintItem.blueprint(menu.desk().input());
		}
		return null;
	}

	/** 机が {@link #DESK_DISTANCE} ブロックの中にあるか。 */
	public static boolean nearDesk(ServerPlayer player) {
		BlockPos center = player.blockPosition();
		for (BlockPos pos : BlockPos.betweenClosed(center.offset(-DESK_DISTANCE, -DESK_DISTANCE, -DESK_DISTANCE), center.offset(DESK_DISTANCE, DESK_DISTANCE, DESK_DISTANCE))) {
			if (player.level().getBlockState(pos).is(ModBlocks.DRAFTING_DESK)) return true;
		}
		return false;
	}
}
