package com.akf.blueprints.menu;

import com.akf.blueprints.block.BuildMarkerBlockEntity;
import com.akf.blueprints.marker.MarkerView;
import com.akf.blueprints.registry.ModBlocks;
import com.akf.blueprints.registry.ModMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * 建築の印の画面のメニュー（design.md 4.3）。中身の枠は無い。距離・印が消えた時に閉じることは、バニラのメニューに任せる
 * （完成して印が消えると、画面も閉じる）。印の状態はパケット（{@code MarkerStateS2C}）で届き、{@link #view()} に入る。
 */
public class MarkerMenu extends AbstractContainerMenu {
	private final BlockPos pos;
	private final ContainerLevelAccess access;
	/** サーバーだけ：開いた印。 */
	private final @Nullable BuildMarkerBlockEntity marker;
	/** クライアントだけ：いちばん最近届いた状態。 */
	private @Nullable MarkerView view;

	/** クライアントで開く時。 */
	public MarkerMenu(int containerId, Inventory inventory, BlockPos pos) {
		super(ModMenus.BUILD_MARKER, containerId);
		this.pos = pos;
		this.access = ContainerLevelAccess.NULL;
		this.marker = null;
	}

	/** サーバーで開く時。 */
	public MarkerMenu(int containerId, Inventory inventory, BuildMarkerBlockEntity marker) {
		super(ModMenus.BUILD_MARKER, containerId);
		this.pos = marker.getBlockPos();
		this.access = ContainerLevelAccess.create(marker.getLevel(), pos);
		this.marker = marker;
	}

	public BlockPos pos() {
		return pos;
	}

	public @Nullable MarkerView view() {
		return view;
	}

	public void setView(MarkerView view) {
		this.view = view;
	}

	/** その人が今開いている印（メニューの番号が合う時だけ）。 */
	public static @Nullable BuildMarkerBlockEntity openMarker(ServerPlayer player, int containerId) {
		if (player.containerMenu instanceof MarkerMenu menu && menu.containerId == containerId && menu.marker != null && !menu.marker.isRemoved()
				&& menu.stillValid(player)) {
			return menu.marker;
		}
		return null;
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		return ItemStack.EMPTY;
	}

	@Override
	public boolean stillValid(Player player) {
		return stillValid(access, player, ModBlocks.BUILD_MARKER);
	}
}
