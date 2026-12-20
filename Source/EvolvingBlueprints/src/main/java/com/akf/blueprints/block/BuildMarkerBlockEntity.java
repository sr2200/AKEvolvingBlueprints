package com.akf.blueprints.block;

import com.akf.blueprints.config.ModConfig;
import com.akf.blueprints.core.build.AutoBuild;
import com.akf.blueprints.core.build.BlockLookup;
import com.akf.blueprints.core.build.MaterialCount;
import com.akf.blueprints.core.build.Progress;
import com.akf.blueprints.core.shared.grid.Pos;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import com.akf.blueprints.core.shared.grid.Rotation;
import com.akf.blueprints.world.HouseRecords;
import com.akf.blueprints.data.Definitions;
import com.akf.blueprints.item.BlueprintComponent;
import com.akf.blueprints.item.BlueprintItem;
import com.akf.blueprints.marker.MarkerView;
import com.akf.blueprints.menu.MarkerMenu;
import com.akf.blueprints.net.MarkerStateS2C;
import com.akf.blueprints.registry.ModBlockEntities;
import com.akf.blueprints.world.BlueprintPlacement;
import com.akf.blueprints.world.ModAdvancements;
import com.akf.blueprints.world.BlueprintPlacer;
import com.akf.blueprints.world.BuiltBlueprint;
import com.akf.blueprints.core.layout.GroundFill;
import com.mojang.serialization.Codec;
import java.util.Arrays;
import com.akf.blueprints.world.PaletteResolver;
import java.util.ArrayList;
import java.util.Collections;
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
import net.minecraft.core.HolderGetter;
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
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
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
	/** 自動で建てる時に、1回に置くブロックの数の上（だれもいなかった間の分をまとめて置く時）。 */
	public static final int AUTO_MAX_STEPS = 4096;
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
	/** 斜面に合わせて土台を伸ばす深さ（R118。回した後の格子の列ごと、添え字は z * 幅 + x。空なら伸ばさない）。 */
	private int[] groundFill = new int[0];
	/** 自動で建てている（R85）。 */
	private boolean autoBuild;
	/** 最後に自動で建てるのを進めたワールドの時刻。 */
	private long autoLastTick;
	/** 持ちこした分（ブロックの数）。 */
	private double autoCarry;
	/** 待っている材料（保存しない。無ければ空）。 */
	private String autoWaiting = "";
	/** 材料の箱が無い（保存しない）。 */
	private boolean autoNoChest;
	/** クライアントだけ：中身が届くたびに増える（表示の作り直しに使う）。 */
	private int revision;
	/** 改築（R120）：前の設計図（改築でなければ null）。 */
	private @Nullable BlueprintComponent previous;
	/** 前の設計図の敷地の北西の角の、印からの差。 */
	private BlockPos previousOffset = BlockPos.ZERO;
	/** 前の設計図の土台を伸ばした深さ（R118）。 */
	private int[] previousFill = new int[0];
	/** 最後に組み立てに使った定義（前の設計図を同じ定義で組み立てるため）。 */
	private @Nullable Definitions lastDefs;
	/** 重ねた格子を覚えておく（同じ組み立ての結果なら作り直さない）。 */
	private @Nullable BuiltBlueprint mergedNew;
	private @Nullable BuiltBlueprint mergedOld;
	private com.akf.blueprints.core.build.Renovation.@Nullable Merged merged;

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
		setup(bp, placement, ownerId, new int[0]);
	}

	/** 置いた時に、設計図と置き方と、土台を伸ばす深さ（R118）を入れる。 */
	public void setup(BlueprintComponent bp, BlueprintPlacement placement, @Nullable UUID ownerId, int[] fill) {
		this.previous = null;
		this.groundFill = fill.clone();
		this.blueprint = bp;
		this.originOffset = placement.origin().subtract(worldPosition);
		this.front = placement.front();
		this.owner = ownerId;
		this.matched = 0;
		this.total = 0;
		this.completed = false;
		this.autoBuild = false;
		this.autoCarry = 0;
		setChanged();
		if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
	}

	/** 組み立てた設計図（サーバーとクライアントで、それぞれの定義を渡す）。種類が無ければ空。 */
	public Optional<BuiltBlueprint> built(Definitions defs) {
		lastDefs = defs;
		return blueprint == null ? Optional.empty() : BuiltBlueprint.cached(blueprint, defs);
	}

	/** 改築しているか（R120）。 */
	public boolean renovating() {
		return previous != null;
	}

	public @Nullable BlueprintComponent previous() {
		return previous;
	}

	/**
	 * 置き方（敷地の場所と回した後の大きさ）。土台を伸ばす時（R118）は、その深さの分だけ下から。
	 * 改築の時（R120）は、前の設計図と重ねた範囲。
	 */
	public BlueprintPlacement placement(BuiltBlueprint built) {
		com.akf.blueprints.core.build.Renovation.Merged m = merged(built);
		if (m != null) {
			RoleGrid g = m.grid();
			return new BlueprintPlacement(new BlockPos(m.origin().x(), m.origin().y(), m.origin().z()), front, g.width(), g.depth(), g.height());
		}
		RoleGrid grid = grid(built);
		return new BlueprintPlacement(origin().below(fillDepth(built, groundFill)), front, grid.width(), grid.depth(), grid.height());
	}

	/** 回した後の格子。土台を伸ばす時（R118）は、下へ広げた格子。改築の時（R120）は、前の設計図と重ねた格子。 */
	public RoleGrid grid(BuiltBlueprint built) {
		com.akf.blueprints.core.build.Renovation.Merged m = merged(built);
		return m != null ? m.grid() : ownGrid(built, groundFill);
	}

	/** 1つの設計図の、回して土台を伸ばした格子。 */
	private RoleGrid ownGrid(BuiltBlueprint built, int[] fill) {
		RoleGrid grid = built.rotated(BlueprintPlacer.rotationFor(front)).grid();
		if (fill.length != grid.width() * grid.depth()) return grid;
		return GroundFill.extend(grid, fill, BlueprintPlacer.stilts(built));
	}

	/** 土台を伸ばす深さ（格子の大きさが合わない時は 0）。 */
	private int fillDepth(BuiltBlueprint built, int[] fill) {
		RoleGrid grid = built.rotated(BlueprintPlacer.rotationFor(front)).grid();
		return fill.length == grid.width() * grid.depth() ? GroundFill.max(fill) : 0;
	}

	/** 改築の時の重ねた格子（改築でない・前の設計図を組み立てられない時は null）。 */
	private com.akf.blueprints.core.build.Renovation.@Nullable Merged merged(BuiltBlueprint built) {
		if (previous == null || lastDefs == null) return null;
		Optional<BuiltBlueprint> old = BuiltBlueprint.cached(previous, lastDefs);
		if (old.isEmpty()) return null;
		if (merged != null && mergedNew == built && mergedOld == old.get()) return merged;
		BlockPos o = worldPosition.offset(previousOffset).below(fillDepth(old.get(), previousFill));
		BlockPos n = origin().below(fillDepth(built, groundFill));
		merged = com.akf.blueprints.core.build.Renovation.merge(ownGrid(old.get(), previousFill), new Pos(o.getX(), o.getY(), o.getZ()),
				ownGrid(built, groundFill), new Pos(n.getX(), n.getY(), n.getZ()),
				(a, b) -> java.util.Objects.equals(built.resolver().blockId(a), old.get().resolver().blockId(b)));
		mergedNew = built;
		mergedOld = old.get();
		return merged;
	}

	// ---- 改築（R120） ----

	/**
	 * 新しい設計図で改築する（印を新しい設計図で右クリックした時）。前の設計図との違いだけが表示に出る。基準の点（正面のふちの真ん中）と向きは
	 * 前のまま。改築の途中でもう一度使うと、新しい設計図だけを置きかえる（前の設計図は最初の家のまま）。完成した後なら、今の家を前の設計図にする。
	 *
	 * @return 断った訳の翻訳キー（改築にした時は null）
	 */
	public @Nullable String renovate(BlueprintComponent bp) {
		if (!(level instanceof ServerLevel server) || blueprint == null) return "message.ak_blueprints.renovate.no_blueprint";
		if (bp.equals(blueprint) && previous == null) return "message.ak_blueprints.renovate.same";
		Optional<BuiltBlueprint> now = built(Definitions.current());
		Optional<BuiltBlueprint> next = BuiltBlueprint.cached(bp, Definitions.current());
		if (now.isEmpty() || next.isEmpty()) return "message.ak_blueprints.marker.unknown_kind";
		// 基準の点：今の設計図（改築中なら前の設計図ではなく今の設計図の置き方）の正面のふちの真ん中の、いちばん下
		RoleGrid unrotated = now.get().layout().grid();
		Rotation rotation = BlueprintPlacer.rotationFor(front);
		Pos a = rotation.apply(new Pos(unrotated.width() / 2, 0, unrotated.depth() - 1), unrotated.width(), unrotated.depth());
		BlockPos anchor = origin().offset(a.x(), 0, a.z());
		BlueprintPlacement p = BlueprintPlacement.at(anchor, front, next.get());
		if (p.contains(worldPosition)) return "message.ak_blueprints.renovate.marker_inside";
		if (previous == null || completed) {
			previous = blueprint;
			previousOffset = originOffset;
			previousFill = groundFill.clone();
		}
		groundFill = BlueprintPlacer.groundFill(server, p.origin(), next.get().rotated(p.rotation()).grid(), BlueprintPlacer.stilts(next.get()),
				ModConfig.get().groundFillDepth);
		blueprint = bp;
		originOffset = p.origin().subtract(worldPosition);
		resetProgress();
		countAndCheck();
		return null;
	}

	/** 改築をやめて、前の設計図に戻す（印の画面の「元に戻す」）。 */
	public void undoRenovation() {
		if (previous == null) return;
		blueprint = previous;
		originOffset = previousOffset;
		groundFill = previousFill.clone();
		previous = null;
		resetProgress();
		countAndCheck();
		sendToViewers(null);
	}

	private void resetProgress() {
		matched = 0;
		total = 0;
		completed = false;
		if (autoBuild) stopAutoBuild();
		merged = null;
		setChanged();
		if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
	}

	/** 完成して印を消す時に、家を覚える（あとで改築できるように）。 */
	private void remember(ServerLevel server) {
		if (blueprint == null) return;
		Optional<BuiltBlueprint> b = built(Definitions.current());
		if (b.isEmpty()) return;
		RoleGrid grid = b.get().rotated(BlueprintPlacer.rotationFor(front)).grid();
		HouseRecords.get(server.getServer()).add(new HouseRecords.House(server.dimension(), worldPosition, blueprint, origin(), front,
				Arrays.stream(groundFill).boxed().toList(), grid.width(), grid.depth(), grid.height()));
	}

	// ---- 数える（サーバー） ----

	public static void serverTick(Level level, BlockPos pos, BlockState state, BuildMarkerBlockEntity marker) {
		if ((level.getGameTime() + pos.hashCode()) % COUNT_INTERVAL != 0) return;
		marker.advanceAutoBuild();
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
		Progress.Result r = BlueprintPlacer.progress(server, p.origin(), grid(b.get()), b.get().resolver());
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

	/**
	 * 完成（R21）：近くの人に知らせ、印を消す（{@code keep_marker_after_complete} なら残す）。
	 * 設計図帳の「建てた設計図」には載せない（遊ぶ人が自分で載せる。R74）。
	 */
	private void complete(ServerLevel server) {
		ownerOnline(server).ifPresent(p -> ModAdvancements.award(p, ModAdvancements.MY_HOUSE));
		Component name = blueprint == null ? Component.empty() : BlueprintItem.displayName(blueprint);
		Component message = Component.translatable("message.ak_blueprints.marker.complete", name);
		for (ServerPlayer p : server.players()) {
			if (p.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(worldPosition)) <= ANNOUNCE_DISTANCE * ANNOUNCE_DISTANCE) p.sendSystemMessage(message);
		}
		server.playSound(null, worldPosition, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 1.0F, 1.0F);
		if (!ModConfig.get().keepMarkerAfterComplete) {
			remember(server);
			server.setBlock(worldPosition, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
		}
	}

	// ---- 一度に建てる（R22）・自動で建てる（R85） ----

	/** 印の画面の右下のボタン：クリエイティブなら一度に建て、そうでなければ自動で建てるのを始める・止める（design.md 2.24）。 */
	public void buildButton(ServerPlayer player) {
		if (player.hasInfiniteMaterials()) instantBuild();
		else toggleAutoBuild();
	}

	/** 一度に建てる（クリエイティブ）。材料は使わず、全部のマスを置く。 */
	public void instantBuild() {
		if (!(level instanceof ServerLevel server)) return;
		Optional<BuiltBlueprint> b = built(Definitions.current());
		if (b.isEmpty()) {
			sendToViewers("screen.ak_blueprints.marker.notice.unknown_kind");
			return;
		}
		BlueprintPlacement p = placement(b.get());
		if (!server.hasChunksAt(p.origin(), p.far())) return;
		BlueprintPlacer.place(server, p.origin(), grid(b.get()), b.get().resolver());
		countAndCheck();
		if (!isRemoved()) sendToViewers(null);
	}

	/** 自動で建てているか。 */
	public boolean autoBuilding() {
		return autoBuild;
	}

	/** 自動で建てるのを始める・止める。始めるのは、速さが 0 でなく、材料の箱がある時だけ。 */
	public void toggleAutoBuild() {
		if (level == null) return;
		if (autoBuild) {
			stopAutoBuild();
			sendToViewers(null);
			return;
		}
		if (ModConfig.get().autoBuildSpeed <= 0) {
			sendToViewers("screen.ak_blueprints.marker.notice.not_allowed");
			return;
		}
		Optional<BuiltBlueprint> b = built(Definitions.current());
		if (b.isEmpty()) {
			sendToViewers("screen.ak_blueprints.marker.notice.unknown_kind");
			return;
		}
		if (boxes(placement(b.get())).isEmpty()) {
			sendToViewers("screen.ak_blueprints.marker.notice.no_chest");
			return;
		}
		autoBuild = true;
		autoLastTick = level.getGameTime();
		autoCarry = 0;
		autoWaiting = "";
		autoNoChest = false;
		setChanged();
		sendToViewers(null);
	}

	private void stopAutoBuild() {
		autoBuild = false;
		autoCarry = 0;
		autoWaiting = "";
		autoNoChest = false;
		setChanged();
	}

	/**
	 * 自動で建てるのを進める。前に進めた時からたった時間 × 速さの数だけ、下の段から置く（だれもいなかった間の分もまとめて）。
	 * 材料は置くたびに箱から1つ取り、無い材料のマスは飛ばす。違うブロックは壊して箱に入れる。
	 */
	public void advanceAutoBuild() {
		if (!autoBuild || !(level instanceof ServerLevel server)) return;
		double speed = ModConfig.get().autoBuildSpeed;
		if (speed <= 0) {
			stopAutoBuild();
			return;
		}
		Optional<BuiltBlueprint> b = built(Definitions.current());
		if (b.isEmpty()) return;
		BuiltBlueprint built = b.get();
		BlueprintPlacement p = placement(built);
		if (!server.hasChunksAt(p.origin(), p.far())) return;
		long now = server.getGameTime();
		double budget = autoCarry + Math.max(0, now - autoLastTick) / 20.0 * speed;
		autoLastTick = now;
		setChanged();
		List<Container> boxes = boxes(p);
		autoNoChest = boxes.isEmpty();
		if (autoNoChest) {
			autoCarry = 0;
			return;
		}
		int allowed = (int) Math.min(AUTO_MAX_STEPS, Math.floor(budget));
		RoleGrid grid = grid(built);
		PaletteResolver resolver = built.resolver();
		BlockLookup world = BlueprintPlacer.lookup(server, p.origin());
		List<AutoBuild.Step> steps = AutoBuild.steps(grid, resolver::itemId, resolver::blockId, world);
		if (steps.isEmpty()) {
			// 全部合った（印を残す設定の時）
			stopAutoBuild();
			return;
		}
		int used = 0;
		String waiting = "";
		List<BlockPos> placed = new ArrayList<>();
		// 置けないマスがある段より上には進まない（下の段から建てる。design.md 2.24）
		AutoBuild.LayerGate gate = new AutoBuild.LayerGate();
		for (AutoBuild.Step s : steps) {
			if (used >= allowed || !gate.allows(s)) break;
			BlockPos pos = p.origin().offset(s.x(), s.y(), s.z());
			if (s.kind() == AutoBuild.Kind.CLEAR) {
				breakInto(server, pos, boxes);
				used++;
				continue;
			}
			if (s.needsBelow()) {
				if (s.y() == 0 || !Progress.matches(grid.get(s.x(), s.y() - 1, s.z()), resolver::blockId, world.blockAt(s.x(), s.y() - 1, s.z()))) {
					gate.skipped(s);
					continue;
				}
			} else if (s.item() != null) {
				if (!takeOne(boxes, s.item())) {
					if (waiting.isEmpty()) waiting = s.item();
					gate.skipped(s);
					continue;
				}
				// 水バケツは、空のバケツを箱に返す（design.md 2.16、Q32）
				if (PaletteResolver.WATER_BUCKET.equals(s.item())) putInto(server, boxes, new ItemStack(Items.BUCKET));
			}
			if (s.clearFirst()) breakInto(server, pos, boxes);
			if (BlueprintPlacer.placeOne(server, pos, resolver, s.cell())) placed.add(pos);
			used++;
		}
		BlueprintPlacer.reconnect(server, placed);
		autoWaiting = waiting;
		// 置けるマスが尽きた時は、余った時間をためない（材料を入れた時に一度に建たないように）
		double left = budget - used;
		autoCarry = used < allowed ? Math.min(left, 1.0) : left;
	}

	/** 材料の箱：印に隣り合った入れ物（敷地の中は使わない）。下・上・北・南・西・東の順。 */
	private List<Container> boxes(BlueprintPlacement p) {
		List<Container> out = new ArrayList<>();
		if (level == null) return out;
		for (Direction d : Direction.values()) {
			BlockPos at = worldPosition.relative(d);
			if (p.contains(at)) continue;
			Container c = HopperBlockEntity.getContainerAt(level, at);
			if (c != null && !out.contains(c)) out.add(c);
		}
		return out;
	}

	/** 箱からアイテムを1つ取る。無ければ false。 */
	private static boolean takeOne(List<Container> boxes, String itemId) {
		for (Container box : boxes) {
			for (int i = 0; i < box.getContainerSize(); i++) {
				ItemStack s = box.getItem(i);
				if (s.isEmpty() || !BuiltInRegistries.ITEM.getKey(s.getItem()).toString().equals(itemId)) continue;
				s.shrink(1);
				box.setChanged();
				return true;
			}
		}
		return false;
	}

	/** 箱に入れる。入りきらない分は印の上に落とす。 */
	private void putInto(ServerLevel server, List<Container> boxes, ItemStack stack) {
		for (Container box : boxes) {
			if (stack.isEmpty()) return;
			stack = HopperBlockEntity.addItem(null, box, stack, null);
		}
		if (!stack.isEmpty()) Block.popResource(server, worldPosition.above(), stack);
	}

	/** 今あるブロックを壊し、落ちる物（道具なしで壊した時の物）を箱に入れる。 */
	private void breakInto(ServerLevel server, BlockPos pos, List<Container> boxes) {
		BlockState now = server.getBlockState(pos);
		if (now.isAir()) return;
		List<ItemStack> drops = Block.getDrops(now, server, pos, server.getBlockEntity(pos), null, ItemStack.EMPTY);
		server.setBlock(pos, Blocks.AIR.defaultBlockState(), BlueprintPlacer.FLAGS);
		for (ItemStack drop : drops) putInto(server, boxes, drop);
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
		Optional<BuiltBlueprint> b = built(Definitions.current());
		if (b.isEmpty()) return new MarkerView(blueprint, 0, 0, List.of(), false, free, "screen.ak_blueprints.marker.notice.unknown_kind", MarkerView.Auto.NONE,
				Optional.ofNullable(previous));
		BlueprintPlacement p = placement(b.get());
		RoleGrid grid = grid(b.get());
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
		return new MarkerView(blueprint, matched, total, list, free, free, notice == null ? "" : notice, autoView(free), Optional.ofNullable(previous));
	}

	/** 画面に出す、自動で建てるの状態。 */
	private MarkerView.Auto autoView(boolean free) {
		double speed = ModConfig.get().autoBuildSpeed;
		MarkerView.AutoState state = !autoBuild ? MarkerView.AutoState.OFF
				: autoNoChest ? MarkerView.AutoState.NO_CHEST
				: !autoWaiting.isEmpty() ? MarkerView.AutoState.WAITING
				: MarkerView.AutoState.RUNNING;
		int seconds = speed > 0 ? (int) Math.ceil(Math.max(0, total - matched) / speed) : 0;
		return new MarkerView.Auto(!free && speed > 0, state, speed, seconds, autoWaiting);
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
		if (GroundFill.max(groundFill) > 0) output.store("ground_fill", Codec.INT.listOf(), Arrays.stream(groundFill).boxed().toList());
		if (owner != null) output.store("owner", UUIDUtil.CODEC, owner);
		if (previous != null) {
			output.store("previous", BlueprintComponent.CODEC, previous);
			output.store("previous_origin", BlockPos.CODEC, previousOffset);
			if (GroundFill.max(previousFill) > 0) output.store("previous_ground_fill", Codec.INT.listOf(), Arrays.stream(previousFill).boxed().toList());
		}
		output.putInt("matched_count", matched);
		output.putInt("total_count", total);
		if (completed) output.putBoolean("completed", true);
		if (autoBuild) {
			output.putBoolean("auto_build", true);
			output.putLong("auto_last_tick", autoLastTick);
			output.putDouble("auto_carry", autoCarry);
		}
	}

	@Override
	protected void loadAdditional(ValueInput in) {
		super.loadAdditional(in);
		blueprint = in.read("blueprint", BlueprintComponent.CODEC).orElse(null);
		originOffset = in.read("origin", BlockPos.CODEC).orElse(BlockPos.ZERO);
		Direction d = Direction.byName(in.getStringOr("front", "south"));
		front = d == null || d.getAxis().isVertical() ? Direction.SOUTH : d;
		groundFill = in.read("ground_fill", Codec.INT.listOf()).map(l -> l.stream().mapToInt(Integer::intValue).toArray()).orElse(new int[0]);
		owner = in.read("owner", UUIDUtil.CODEC).orElse(null);
		previous = in.read("previous", BlueprintComponent.CODEC).orElse(null);
		previousOffset = in.read("previous_origin", BlockPos.CODEC).orElse(BlockPos.ZERO);
		previousFill = in.read("previous_ground_fill", Codec.INT.listOf()).map(l -> l.stream().mapToInt(Integer::intValue).toArray()).orElse(new int[0]);
		merged = null;
		matched = in.getIntOr("matched_count", 0);
		total = in.getIntOr("total_count", 0);
		completed = in.getBooleanOr("completed", false);
		autoBuild = in.getBooleanOr("auto_build", false);
		autoLastTick = in.getLongOr("auto_last_tick", 0L);
		autoCarry = in.getDoubleOr("auto_carry", 0.0);
		revision++;
	}

	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public CompoundTag getUpdateTag(HolderGetter.Provider registries) {
		return saveCustomOnly(registries);
	}
}
