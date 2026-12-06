package com.akf.blueprints.menu;

import com.akf.blueprints.block.DraftingDeskBlockEntity;
import com.akf.blueprints.desk.DeskView;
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
 * 机の画面のメニュー（design.md 2.6）。中身の枠は無い。開いている人・距離・机が壊れた時に閉じることを、バニラのメニューに任せる。
 * 机の状態はパケット（{@code DeskStateS2C}）で届き、{@link #view()} に入る。
 */
public class DeskMenu extends AbstractContainerMenu {
	private final BlockPos pos;
	private final ContainerLevelAccess access;
	/** サーバーだけ：開いた机。 */
	private final @Nullable DraftingDeskBlockEntity desk;
	/** クライアントだけ：いちばん最近届いた状態。 */
	private @Nullable DeskView view;

	/** クライアントで開く時。 */
	public DeskMenu(int containerId, Inventory inventory, BlockPos pos) {
		super(ModMenus.DRAFTING_DESK, containerId);
		this.pos = pos;
		this.access = ContainerLevelAccess.NULL;
		this.desk = null;
	}

	/** サーバーで開く時。 */
	public DeskMenu(int containerId, Inventory inventory, DraftingDeskBlockEntity desk) {
		super(ModMenus.DRAFTING_DESK, containerId);
		this.pos = desk.getBlockPos();
		this.access = ContainerLevelAccess.create(desk.getLevel(), pos);
		this.desk = desk;
	}

	public BlockPos pos() {
		return pos;
	}

	/** サーバーだけ：開いた机（クライアントでは null）。 */
	public @Nullable DraftingDeskBlockEntity desk() {
		return desk;
	}

	public @Nullable DeskView view() {
		return view;
	}

	public void setView(DeskView view) {
		this.view = view;
	}

	/** その人が今開いている机（メニューの番号が合う時だけ）。 */
	public static @Nullable DraftingDeskBlockEntity openDesk(ServerPlayer player, int containerId) {
		if (player.containerMenu instanceof DeskMenu menu && menu.containerId == containerId && menu.desk != null && !menu.desk.isRemoved()
				&& menu.stillValid(player)) {
			return menu.desk;
		}
		return null;
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		return ItemStack.EMPTY;
	}

	@Override
	public boolean stillValid(Player player) {
		return stillValid(access, player, ModBlocks.DRAFTING_DESK);
	}

	@Override
	public void removed(Player player) {
		super.removed(player);
		if (desk != null) desk.stopUsing(player);
	}
}
