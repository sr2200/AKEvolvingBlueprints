package com.akf.blueprints.block;

import com.akf.blueprints.config.ModConfig;
import com.akf.blueprints.core.build.MaterialCount;
import com.akf.blueprints.core.build.Progress;
import com.akf.blueprints.core.layout.BuildingRole;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import com.akf.blueprints.data.Definitions;
import com.akf.blueprints.item.BlueprintComponent;
import com.akf.blueprints.item.BlueprintItem;
import com.akf.blueprints.marker.MarkerView;
import com.akf.blueprints.menu.MarkerMenu;
import com.akf.blueprints.net.MarkerStateS2C;
import com.akf.blueprints.registry.ModBlockEntities;
import com.akf.blueprints.world.BlueprintBookData;
import com.akf.blueprints.world.BlueprintPlacement;
import com.akf.blueprints.world.ModAdvancements;
import com.akf.blueprints.world.BlueprintPlacer;
import com.akf.blueprints.world.BuiltBlueprint;
import com.akf.blueprints.world.PaletteResolver;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * 建築の印のブロックエンティティ（design.md 2.8・6.2、R20〜R22）。設計図と置き方を持ち、決まった間隔で敷地のブロックを数える。
 * 合っている割合が {@code completion_ratio} 以上になると完成にする。
 * <p>クライアントにも設計図と置き方を送る（半透明の表示に使う）。クライアントの印は {@link #clientMarkers()} に入る。
 */
public class BuildMarkerBlockEntity extends BlockEntity implements ExtendedMenuProvider<BlockPos> {
	/** 数える間隔（tick）。 */
	public static final int COUNT_INTERVAL = 20;
	/** 完成を知らせる距離（ブロック）。 */
	public static final double ANNOUNCE_DISTANCE = 64.0;

	/** クライアントの世界にある印（クライアントのスレッドでだけ使う）。 */
	private static final Set<BuildMarkerBlockEntity> CLIENT_MARKERS = Collections.newSetFromMap(new WeakHashMap<>());

	private @Nullable BlueprintComponent blueprint;
	/** 敷地の北西の角の、印からの差。 */
	private BlockPos originOffset = BlockPos.ZERO;
	private Direction front = Direction.SOUTH;
	private @Nullable UUID owner;
	private int matched;
	private int total;
	private boolean completed;
	/** クライアントだけ：中身が届くたびに増える（表示の作り直しに使う）。 */
	private int revision;

	public BuildMarkerBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.BUILD_MARKER, pos, state);
	}

	/** クライアントの世界にある印。 */
	public static Set<BuildMarkerBlockEntity> clientMarkers() {
		return CLIENT_MARKERS;
	}

	public @Nullable BlueprintComponent blueprint() {
		return blueprint;
	}

	public Direction front() {
		return front;
	}

	public BlockPos origin() {
		return worldPosition.offset(originOffset);
	}

	public @Nullable UUID owner() {
		return owner;
	}

	public int matched() {
		return matched;
	}

	public int total() {
		return total;
	}

	public int revision() {
		return revision;
	}

	/** 置いた時に、設計図と置き方を入れる。 */
	public void setup(BlueprintComponent bp, BlueprintPlacement placement, @Nullable UUID ownerId) {
		this.blueprint = bp;
		this.originOffset = placement.origin().subtract(worldPosition);
		this.front = placement.front();
		this.owner = ownerId;
		this.matched = 0;
		this.total = 0;
		this.completed = false;
		setChanged();
		if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
	}

	/** 組み立てた設計図（サーバーとクライアントで、それぞれの定義を渡す）。種類が無ければ空。 */
	public Optional<BuiltBlueprint> built(Definitions defs) {
		return blueprint == null ? Optional.empty() : BuiltBlueprint.cached(blueprint, defs);
	}

	/** 置き方（敷地の場所と回した後の大きさ）。 */
	public BlueprintPlacement placement(BuiltBlueprint built) {
		RoleGrid grid = built.rotated(BlueprintPlacer.rotationFor(front)).grid();
		return new BlueprintPlacement(origin(), front, grid.width(), grid.depth(), grid.height());
	}

	// ---- 数える（サーバー） ----

	public static void serverTick(Level level, BlockPos pos, BlockState state, BuildMarkerBlockEntity marker) {
		if ((level.getGameTime() + pos.hashCode()) % COUNT_INTERVAL != 0) return;
		marker.countAndCheck();
		marker.sendToViewers(null);
	}

	/** 敷地を数えて、完成なら知らせる。敷地のチャンクが読み込まれていなければ数えない。 */
	public void countAndCheck() {
		if (!(level instanceof ServerLevel server)) return;
		Optional<BuiltBlueprint> b = built(Definitions.current());
		if (b.isEmpty()) return;
		BlueprintPlacement p = placement(b.get());
		if (!server.hasChunksAt(p.origin(), p.far())) return;
		Progress.Result r = BlueprintPlacer.progress(server, p.origin(), b.get(), p.rotation());
		if (r.matched() != matched || r.total() != total) {
			matched = r.matched();
			total = r.total();
			setChanged();
		}
		if (r.total() > 0 && r.ratio() >= ModAdvancements.RAISING_RATIO) ownerOnline(server).ifPresent(owner -> ModAdvancements.award(owner, ModAdvancements.RAISING));
		boolean complete = r.complete(ModConfig.get().completionRatio);
		if (complete && !completed) {
			completed = true;
			setChanged();
			complete(server);
		} else if (!complete && completed) {
			completed = false;
			setChanged();
		}
	}

	/** 印を置いた人（つないでいれば）。 */
	private Optional<ServerPlayer> ownerOnline(ServerLevel server) {
		return owner == null ? Optional.empty() : Optional.ofNullable(server.getServer().getPlayerList().getPlayer(owner));
	}

	/** 完成（R21）：近くの人に知らせ、印を置いた人の設計図帳に記録し、印を消す（{@code keep_marker_after_complete} なら残す）。 */
	private void complete(ServerLevel server) {
		if (owner != null && blueprint != null) BlueprintBookData.get(server.getServer()).recordBuilt(owner, blueprint, System.currentTimeMillis());
		ownerOnline(server).ifPresent(p -> ModAdvancements.award(p, ModAdvancements.MY_HOUSE));
		Component name = blueprint == null ? Component.empty() : BlueprintItem.displayName(blueprint);
		Component message = Component.translatable("message.ak_blueprints.marker.complete", name);
		for (ServerPlayer p : server.players()) {
			if (p.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(worldPosition)) <= ANNOUNCE_DISTANCE * ANNOUNCE_DISTANCE) p.sendSystemMessage(message);
		}
		server.playSound(null, worldPosition, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 1.0F, 1.0F);
		if (!ModConfig.get().keepMarkerAfterComplete) server.setBlock(worldPosition, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
	}

	// ---- 一度に建てる（R22） ----

	/** 一度に建てる。クリエイティブなら材料を使わない。サバイバルは {@code allow_instant_build} の時だけ、残りの材料を持ち物から使う。 */
	public void instantBuild(ServerPlayer player) {
		if (!(level instanceof ServerLevel server)) return;
		Optional<BuiltBlueprint> b = built(Definitions.current());
		if (b.isEmpty()) {
			sendToViewers("screen.ak_blueprints.marker.notice.unknown_kind");
			return;
		}
		boolean free = player.hasInfiniteMaterials();
		if (!free && !ModConfig.get().allowInstantBuild) {
			sendToViewers("screen.ak_blueprints.marker.notice.not_allowed");
			return;
		}
		BuiltBlueprint built = b.get();
		BlueprintPlacement p = placement(built);
		if (!server.hasChunksAt(p.origin(), p.far())) return;
		RoleGrid grid = built.rotated(p.rotation()).grid();
		PaletteResolver resolver = built.resolver();
		if (!free) {
			Map<String, Integer> need = MaterialCount.remaining(grid, resolver::itemId, resolver::blockId, BlueprintPlacer.lookup(server, p.origin()));
			if (!hasItems(player.getInventory(), need)) {
				sendToViewers("screen.ak_blueprints.marker.notice.no_materials");
				return;
			}
			takeItems(player.getInventory(), need);
			// 水バケツは、空のバケツを返す（design.md 2.16、Q32）
			int buckets = need.getOrDefault(PaletteResolver.WATER_BUCKET, 0);
			for (int i = 0; i < buckets; i++) {
				ItemStack empty = new ItemStack(Items.BUCKET);
				if (!player.getInventory().add(empty) && !empty.isEmpty()) Block.popResource(server, player.blockPosition(), empty);
			}
			// 違うブロックは、壊して落とす（サバイバルで物が消えないように）
			BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
			grid.forEach((x, y, z, cell) -> {
				if (cell.role() == BuildingRole.KEEP) return;
				pos.setWithOffset(p.origin(), x, y, z);
				BlockState now = server.getBlockState(pos);
				if (now.isAir()) return;
				String id = BuiltInRegistries.BLOCK.getKey(now.getBlock()).toString();
				if (!Progress.matches(cell, resolver::blockId, id)) server.destroyBlock(pos, true, player);
			});
		}
		BlueprintPlacer.place(server, p.origin(), built, p.rotation());
		countAndCheck();
		if (!isRemoved()) sendToViewers(null);
	}

	private static Map<String, Integer> inventoryCounts(Inventory inventory) {
		Map<String, Integer> have = new HashMap<>();
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			ItemStack s = inventory.getItem(i);
			if (!s.isEmpty()) have.merge(BuiltInRegistries.ITEM.getKey(s.getItem()).toString(), s.getCount(), Integer::sum);
		}
		return have;
	}

	static boolean hasItems(Inventory inventory, Map<String, Integer> need) {
		Map<String, Integer> have = inventoryCounts(inventory);
		for (Map.Entry<String, Integer> e : need.entrySet()) {
			if (have.getOrDefault(e.getKey(), 0) < e.getValue()) return false;
		}
		return true;
	}

	private static void takeItems(Inventory inventory, Map<String, Integer> need) {
		Map<String, Integer> left = new HashMap<>(need);
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			ItemStack s = inventory.getItem(i);
			if (s.isEmpty()) continue;
			String id = BuiltInRegistries.ITEM.getKey(s.getItem()).toString();
			int want = left.getOrDefault(id, 0);
			if (want <= 0) continue;
			int take = Math.min(want, s.getCount());
			s.shrink(take);
			left.put(id, want - take);
		}
		inventory.setChanged();
	}

	// ---- 画面 ----

	public void open(ServerPlayer player) {
		player.openMenu(this);
		if (player.containerMenu instanceof MarkerMenu menu && menu.pos().equals(worldPosition)) {
			countAndCheck();
			send(player, menu, null);
		}
	}

	/** 画面に出すもの。設計図が無ければ null。 */
	public @Nullable MarkerView view(Player player, @Nullable String notice) {
		if (blueprint == null || level == null) return null;
		boolean free = player.hasInfiniteMaterials();
		boolean instant = free || ModConfig.get().allowInstantBuild;
		Optional<BuiltBlueprint> b = built(Definitions.current());
		if (b.isEmpty()) return new MarkerView(blueprint, 0, 0, List.of(), false, free, "screen.ak_blueprints.marker.notice.unknown_kind");
		BlueprintPlacement p = placement(b.get());
		RoleGrid grid = b.get().rotated(p.rotation()).grid();
		PaletteResolver resolver = b.get().resolver();
		Map<String, Integer> required = MaterialCount.required(grid, resolver::itemId);
		Map<String, Integer> remaining = level.hasChunksAt(p.origin(), p.far())
				? MaterialCount.remaining(grid, resolver::itemId, resolver::blockId, BlueprintPlacer.lookup(level, p.origin()))
				: required;
		List<MarkerView.Material> list = new ArrayList<>();
		for (Map.Entry<String, Integer> e : required.entrySet()) {
			if (list.size() >= MarkerView.MATERIAL_LIMIT) break;
			list.add(new MarkerView.Material(e.getKey(), e.getValue(), remaining.getOrDefault(e.getKey(), 0)));
		}
		return new MarkerView(blueprint, matched, total, list, instant, free, notice == null ? "" : notice);
	}

	/** この印の画面を開いている人に、今の状態を送る。 */
	private void sendToViewers(@Nullable String notice) {
		if (!(level instanceof ServerLevel server)) return;
		for (ServerPlayer p : server.players()) {
			if (p.containerMenu instanceof MarkerMenu menu && menu.pos().equals(worldPosition)) send(p, menu, notice);
		}
	}

	private void send(ServerPlayer player, MarkerMenu menu, @Nullable String notice) {
		MarkerView view = view(player, notice);
		if (view != null && ServerPlayNetworking.canSend(player, MarkerStateS2C.TYPE)) {
			ServerPlayNetworking.send(player, new MarkerStateS2C(menu.containerId, worldPosition, view));
		}
	}

	@Override
	public BlockPos getScreenOpeningData(ServerPlayer player) {
		return worldPosition;
	}

	@Override
	public Component getDisplayName() {
		return Component.translatable("block.ak_blueprints.build_marker");
	}

	@Override
	public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
		return new MarkerMenu(containerId, inventory, this);
	}

	// ---- クライアントの印 ----

	@Override
	public void clearRemoved() {
		super.clearRemoved();
		if (level != null && level.isClientSide()) CLIENT_MARKERS.add(this);
	}

	@Override
	public void setRemoved() {
		super.setRemoved();
		if (level != null && level.isClientSide()) CLIENT_MARKERS.remove(this);
	}

	// ---- 保存・送る ----

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		if (blueprint == null) return;
		output.store("blueprint", BlueprintComponent.CODEC, blueprint);
		output.store("origin", BlockPos.CODEC, originOffset);
		output.putString("front", front.getSerializedName());
		if (owner != null) output.store("owner", UUIDUtil.CODEC, owner);
		output.putInt("matched_count", matched);
		output.putInt("total_count", total);
		if (completed) output.putBoolean("completed", true);
	}

	@Override
	protected void loadAdditional(ValueInput in) {
		super.loadAdditional(in);
		blueprint = in.read("blueprint", BlueprintComponent.CODEC).orElse(null);
		originOffset = in.read("origin", BlockPos.CODEC).orElse(BlockPos.ZERO);
		Direction d = Direction.byName(in.getStringOr("front", "south"));
		front = d == null || d.getAxis().isVertical() ? Direction.SOUTH : d;
		owner = in.read("owner", UUIDUtil.CODEC).orElse(null);
		matched = in.getIntOr("matched_count", 0);
		total = in.getIntOr("total_count", 0);
		completed = in.getBooleanOr("completed", false);
		revision++;
	}

	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		return saveCustomOnly(registries);
	}
}
