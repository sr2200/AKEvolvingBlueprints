package com.akf.blueprints.village;

import com.akf.blueprints.block.BuildMarkerBlockEntity;
import com.akf.blueprints.block.RoadMarkerBlockEntity;
import com.akf.blueprints.config.ModConfig;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.shared.grid.Dir;
import com.akf.blueprints.core.village.RoadNetwork;
import com.akf.blueprints.core.village.VillageEvolver;
import com.akf.blueprints.core.village.VillageGenes;
import com.akf.blueprints.core.village.VillagePlanner;
import com.akf.blueprints.data.Definitions;
import com.akf.blueprints.item.BlueprintComponent;
import com.akf.blueprints.item.BlueprintItem;
import com.akf.blueprints.net.VillageS2C;
import com.akf.blueprints.registry.ModBlocks;
import com.akf.blueprints.registry.ModItems;
import com.akf.blueprints.world.BlueprintPlacement;
import com.akf.blueprints.world.BlueprintPlacer;
import com.akf.blueprints.world.BuiltBlueprint;
import com.akf.blueprints.world.WorldHouses;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jspecify.annotations.Nullable;

/**
 * 村づくり（サーバー。R122、design.md 2.34）：道の印をつなぎ、設計図の枠と並べ方の案を育て、「決める」で道・街灯・建築の印を置く。
 */
public final class VillageService {
	/** 道の材料（ブロックの名前）。{@code dirt_path} は土の上だけに敷き、サバイバルでも材料を使わない（シャベルで作れるため）。 */
	public static final List<String> ROAD_MATERIALS = List.of("minecraft:dirt_path", "minecraft:gravel", "minecraft:cobblestone",
			"minecraft:stone_bricks", "minecraft:oak_planks", "minecraft:mud_bricks");
	/** つなげる印の間の距離（横、ブロック）。 */
	public static final int LINK_DISTANCE = 64;
	/** 画面を使える、印からの距離（ブロック）。 */
	public static final double USE_DISTANCE = 8.0;
	/** 地面の高さを、道の線の高さからどれだけ離れてよいとするか。 */
	private static final int GROUND_TOLERANCE = 4;
	/** 土の道を敷ける地面。 */
	private static final Set<Block> DIRT = Set.of(Blocks.GRASS_BLOCK, Blocks.DIRT, Blocks.COARSE_DIRT, Blocks.PODZOL, Blocks.MYCELIUM, Blocks.ROOTED_DIRT);

	public static final String NOTICE = "screen.ak_blueprints.village.notice.";

	/** 人ごとの、前に選んだ（置いた）道の印。 */
	private static final Map<UUID, GlobalPos> SELECTED = new HashMap<>();

	private VillageService() {
	}

	// ---- 道の印 ----

	/** 道の印を置いた：前に選んだ印とつなぐ（遠い・無い時は新しい計画）。 */
	public static void placed(ServerPlayer player, ServerLevel level, BlockPos pos) {
		VillagePlans data = VillagePlans.get(level.getServer());
		VillagePlans.Plan plan = null;
		BlockPos from = selected(player, level);
		if (from != null && near(from, pos)) {
			plan = data.at(level.dimension(), from).filter(p -> p.nodes.size() < VillagePlans.MAX_NODES).orElse(null);
		}
		if (plan == null) {
			plan = new VillagePlans.Plan(level.dimension());
			plan.nodes.add(pos.immutable());
			data.add(plan);
			player.sendOverlayMessage(Component.translatable(from != null && !near(from, pos) ? "message.ak_blueprints.road.too_far" : "message.ak_blueprints.road.started",
					LINK_DISTANCE));
		} else {
			plan.nodes.add(pos.immutable());
			plan.edges.add(plan.indexOf(from));
			plan.edges.add(plan.nodes.size() - 1);
			data.changed();
			player.sendOverlayMessage(Component.translatable("message.ak_blueprints.road.linked", plan.nodes.size()));
		}
		select(player, level, pos);
		sync(level, plan);
	}

	/** しゃがんで右クリック：前に選んだ印とこの印をつなぐ（つないであれば切る）。選んだ印が無ければ、この印を選ぶ。 */
	public static void toggleLink(ServerPlayer player, ServerLevel level, BlockPos pos) {
		VillagePlans data = VillagePlans.get(level.getServer());
		Optional<VillagePlans.Plan> here = data.at(level.dimension(), pos);
		BlockPos from = selected(player, level);
		if (here.isEmpty()) return;
		if (from == null || from.equals(pos) || data.at(level.dimension(), from).isEmpty()) {
			select(player, level, pos);
			player.sendOverlayMessage(Component.translatable("message.ak_blueprints.road.selected"));
			return;
		}
		if (!near(from, pos)) {
			player.sendOverlayMessage(Component.translatable("message.ak_blueprints.road.too_far", LINK_DISTANCE));
			return;
		}
		VillagePlans.Plan a = data.at(level.dimension(), from).get(), b = here.get();
		if (a == b) {
			int i = a.indexOf(from), j = a.indexOf(pos);
			if (a.linked(i, j)) {
				unlink(a, i, j);
				player.sendOverlayMessage(Component.translatable("message.ak_blueprints.road.unlinked"));
			} else {
				a.edges.add(i);
				a.edges.add(j);
				player.sendOverlayMessage(Component.translatable("message.ak_blueprints.road.linked", a.nodes.size()));
			}
		} else {
			if (a.nodes.size() + b.nodes.size() > VillagePlans.MAX_NODES) {
				player.sendOverlayMessage(Component.translatable("message.ak_blueprints.road.full", VillagePlans.MAX_NODES));
				return;
			}
			// 選んでいた印の計画に、この印の計画をまとめる
			int base = a.nodes.size();
			a.nodes.addAll(b.nodes);
			for (int e : b.edges) a.edges.add(e + base);
			a.edges.add(a.indexOf(from));
			a.edges.add(a.indexOf(pos));
			data.remove(b);
			player.sendOverlayMessage(Component.translatable("message.ak_blueprints.road.linked", a.nodes.size()));
		}
		data.changed();
		select(player, level, pos);
		sync(level, a);
	}

	/** 道の印が無くなった：計画から外す。 */
	public static void removed(ServerLevel level, BlockPos pos) {
		VillagePlans data = VillagePlans.get(level.getServer());
		Optional<VillagePlans.Plan> found = data.at(level.dimension(), pos);
		if (found.isEmpty()) return;
		VillagePlans.Plan plan = found.get();
		plan.removeNode(plan.indexOf(pos));
		if (plan.nodes.isEmpty()) data.remove(plan);
		else data.changed();
		sync(level, plan);
	}

	private static void unlink(VillagePlans.Plan plan, int a, int b) {
		for (int k = 0; k + 1 < plan.edges.size(); k += 2) {
			int x = plan.edges.get(k), y = plan.edges.get(k + 1);
			if (x == a && y == b || x == b && y == a) {
				plan.edges.remove(k + 1);
				plan.edges.remove(k);
				return;
			}
		}
	}

	private static boolean near(BlockPos a, BlockPos b) {
		return Math.abs(a.getX() - b.getX()) <= LINK_DISTANCE && Math.abs(a.getZ() - b.getZ()) <= LINK_DISTANCE;
	}

	private static void select(ServerPlayer player, ServerLevel level, BlockPos pos) {
		SELECTED.put(player.getUUID(), GlobalPos.of(level.dimension(), pos.immutable()));
	}

	/** 前に選んだ道の印（この次元で、まだある物）。 */
	private static @Nullable BlockPos selected(ServerPlayer player, ServerLevel level) {
		GlobalPos g = SELECTED.get(player.getUUID());
		if (g == null || !g.dimension().equals(level.dimension())) return null;
		return VillagePlans.get(level.getServer()).at(level.dimension(), g.pos()).isPresent() ? g.pos() : null;
	}

	/** 道の印のブロックエンティティに、つないだ印・幅・材料を写す（クライアントの半透明の形のため）。 */
	static void sync(ServerLevel level, VillagePlans.Plan plan) {
		for (int i = 0; i < plan.nodes.size(); i++) {
			BlockPos p = plan.nodes.get(i);
			if (level.isLoaded(p) && level.getBlockEntity(p) instanceof RoadMarkerBlockEntity be) be.update(plan.neighbors(i), plan.width, plan.material);
		}
	}

	// ---- 画面 ----

	/** 村づくりの画面を開く。 */
	public static void open(ServerPlayer player, ServerLevel level, BlockPos pos) {
		Optional<VillagePlans.Plan> plan = VillagePlans.get(level.getServer()).at(level.dimension(), pos);
		if (plan.isEmpty()) return;
		select(player, level, pos);
		if (plan.get().candidates.isEmpty()) {
			plan.get().candidates = new ArrayList<>(VillageEvolver.first(random(level)));
			VillagePlans.get(level.getServer()).changed();
		}
		send(player, pos, plan.get(), VillageS2C.OPEN, "", List.of());
	}

	/** 画面の操作。 */
	public static void act(ServerPlayer player, BlockPos pos, String action, int index) {
		ServerLevel level = player.level();
		if (!level.isLoaded(pos) || player.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(pos)) > USE_DISTANCE * USE_DISTANCE) return;
		VillagePlans data = VillagePlans.get(level.getServer());
		Optional<VillagePlans.Plan> found = data.at(level.dimension(), pos);
		if (found.isEmpty()) return;
		VillagePlans.Plan plan = found.get();
		String notice = "";
		List<Integer> args = List.of();
		switch (action) {
			case "slot_add" -> {
				if (index < 0 || index >= VillageGenes.SLOTS) return;
				BlueprintComponent bp = held(player);
				if (bp == null) notice = NOTICE + "no_blueprint";
				else if (WorldHouses.EXCLUDED_KINDS.contains(bp.kind()) || BuiltBlueprint.cached(bp, Definitions.current()).isEmpty()) notice = NOTICE + "bad_kind";
				else plan.slots[index] = bp;
			}
			case "slot_remove" -> {
				if (index < 0 || index >= VillageGenes.SLOTS) return;
				plan.slots[index] = null;
			}
			case "pick" -> {
				if (index < 0 || index >= plan.candidates.size()) return;
				if (plan.picked.contains(index)) plan.picked.remove(Integer.valueOf(index));
				else {
					if (plan.picked.size() >= 2) plan.picked.removeFirst();
					plan.picked.add(index);
				}
			}
			case "next" -> {
				List<Genome> parents = new ArrayList<>();
				for (int i : plan.picked) parents.add(plan.candidates.get(i));
				plan.history.add(plan.candidates);
				while (plan.history.size() > VillagePlans.HISTORY) plan.history.removeFirst();
				plan.candidates = new ArrayList<>(VillageEvolver.next(parents, random(level)));
				plan.picked = new ArrayList<>(parents.isEmpty() ? List.of() : List.of(0));
				plan.generation++;
			}
			case "back" -> {
				if (plan.history.isEmpty()) return;
				plan.candidates = new ArrayList<>(plan.history.removeLast());
				plan.picked = new ArrayList<>();
				plan.generation = Math.max(0, plan.generation - 1);
			}
			case "width" -> plan.width = Math.max(RoadNetwork.MIN_WIDTH, Math.min(RoadNetwork.MAX_WIDTH, plan.width + Integer.signum(index)));
			case "material" -> plan.material = Math.floorMod(plan.material + Integer.signum(index), ROAD_MATERIALS.size());
			case "decide" -> {
				if (index < 0 || index >= plan.candidates.size()) return;
				Decision d = decide(player, level, plan, plan.candidates.get(index));
				if (d.notice != null) {
					notice = d.notice;
					args = d.args;
				} else {
					player.sendSystemMessage(Component.translatable("message.ak_blueprints.road.decided", d.args.get(0), d.args.get(1), d.args.get(2)));
					send(player, pos, plan, VillageS2C.CLOSE, "", List.of());
					return;
				}
			}
			default -> {
				return;
			}
		}
		data.changed();
		sync(level, plan);
		send(player, pos, plan, VillageS2C.UPDATE, notice, args);
	}

	private static void send(ServerPlayer player, BlockPos marker, VillagePlans.Plan plan, int mode, String notice, List<Integer> args) {
		VillageView view = new VillageView(marker, List.copyOf(plan.nodes), List.copyOf(plan.edges), plan.width, plan.material, plan.slotList(),
				List.copyOf(plan.candidates), List.copyOf(plan.picked), plan.generation, !plan.history.isEmpty(), notice, args);
		if (ServerPlayNetworking.canSend(player, VillageS2C.TYPE)) ServerPlayNetworking.send(player, new VillageS2C(mode, view));
	}

	private static @Nullable BlueprintComponent held(ServerPlayer player) {
		for (InteractionHand hand : InteractionHand.values()) {
			BlueprintComponent bp = BlueprintItem.blueprint(player.getItemInHand(hand));
			if (bp != null) return bp;
		}
		return null;
	}

	private static SplittableRandom random(ServerLevel level) {
		return new SplittableRandom(level.getRandom().nextLong());
	}

	// ---- 決める ----

	/** 決めた結果。{@code notice} があれば決められなかった（{@code args} はその数）。無ければ {@code args} は道・街灯・建築の印の数。 */
	record Decision(@Nullable String notice, List<Integer> args) {
	}

	/** 枠ごとの設計図の大きさ（回す前）。 */
	public static List<int[]> footprints(List<BlueprintComponent> slots, Definitions defs) {
		List<int[]> out = new ArrayList<>();
		for (BlueprintComponent bp : slots) {
			Optional<BuiltBlueprint> b = bp == null ? Optional.empty() : BuiltBlueprint.cached(bp, defs);
			out.add(b.map(x -> new int[] {x.layout().grid().width(), x.layout().grid().depth()}).orElse(null));
		}
		return out;
	}

	/** 道を敷き、街灯を立て、区画ごとに建築の印を置く。道の印と計画は消す（サバイバルなら道の印は返す）。 */
	static Decision decide(ServerPlayer player, ServerLevel level, VillagePlans.Plan plan, Genome genome) {
		Definitions defs = Definitions.current();
		List<BlueprintComponent> slots = plan.slotsView();
		List<int[]> footprints = footprints(slots, defs);
		if (footprints.stream().allMatch(f -> f == null)) return new Decision(NOTICE + "need_blueprint", List.of());
		if (plan.edges.isEmpty()) return new Decision(NOTICE + "no_road", List.of());
		for (BlockPos p : plan.nodes) if (!level.isLoaded(p)) return new Decision(NOTICE + "not_loaded", List.of());
		VillagePlanner.Arrangement arr = VillagePlanner.arrange(plan.network(), plan.width, genome, footprints);

		// 敷く所を先に決めて、材料を数える
		Block material = BuiltInRegistries.BLOCK.getValue(Identifier.parse(ROAD_MATERIALS.get(plan.material)));
		boolean path = material == Blocks.DIRT_PATH;
		List<BlockPos> road = new ArrayList<>();
		for (Map.Entry<Long, Integer> e : arr.road().entrySet()) {
			int x = RoadNetwork.keyX(e.getKey()), z = RoadNetwork.keyZ(e.getKey());
			BlockPos ground = new BlockPos(x, ground(level, x, z, e.getValue()), z);
			BlockState s = level.getBlockState(ground);
			if (s.is(material)) continue;
			if (path ? DIRT.contains(s.getBlock()) : !s.hasBlockEntity() && s.isCollisionShapeFullBlock(level, ground)) road.add(ground);
		}
		List<BlockPos> lamps = new ArrayList<>();
		for (RoadNetwork.Point p : arr.lamps()) {
			BlockPos base = new BlockPos(p.x(), ground(level, p.x(), p.z(), p.y() - 1) + 1, p.z());
			if (level.getBlockState(base).canBeReplaced() && level.getBlockState(base.above()).canBeReplaced() && level.getBlockState(base.above(2)).canBeReplaced()) {
				lamps.add(base);
			}
		}
		boolean creative = player.getAbilities().instabuild;
		if (!creative) {
			int needRoad = path ? 0 : road.size(), needFence = lamps.size() * 2, needLantern = lamps.size();
			int haveRoad = path ? 0 : count(player.getInventory(), material.asItem());
			int haveFence = count(player.getInventory(), Blocks.OAK_FENCE.asItem()), haveLantern = count(player.getInventory(), Blocks.LANTERN.asItem());
			if (haveRoad < needRoad || haveFence < needFence || haveLantern < needLantern) {
				return new Decision(NOTICE + "missing", List.of(Math.max(0, needRoad - haveRoad), Math.max(0, needFence - haveFence),
						Math.max(0, needLantern - haveLantern)));
			}
			if (!path) take(player.getInventory(), material.asItem(), needRoad);
			take(player.getInventory(), Blocks.OAK_FENCE.asItem(), needFence);
			take(player.getInventory(), Blocks.LANTERN.asItem(), needLantern);
		}

		// 計画を先に消す（道の印を消す時に、計画を変えないように）
		VillagePlans.get(level.getServer()).remove(plan);
		for (BlockPos p : plan.nodes) {
			if (level.getBlockState(p).is(ModBlocks.ROAD_MARKER)) {
				level.removeBlock(p, false);
				if (!creative) give(player, new ItemStack(ModItems.ROAD_MARKER));
			}
		}
		for (BlockPos g : road) {
			level.setBlock(g, material.defaultBlockState(), Block.UPDATE_ALL);
			BlockState above = level.getBlockState(g.above());
			if (!above.isAir() && above.canBeReplaced() && above.getFluidState().isEmpty()) level.setBlock(g.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
		}
		for (BlockPos b : lamps) {
			level.setBlock(b, Blocks.OAK_FENCE.defaultBlockState(), Block.UPDATE_ALL);
			level.setBlock(b.above(), Blocks.OAK_FENCE.defaultBlockState(), Block.UPDATE_ALL);
			level.setBlock(b.above(2), Blocks.LANTERN.defaultBlockState(), Block.UPDATE_ALL);
		}
		int markers = 0;
		for (VillagePlanner.Plot plot : arr.plots()) {
			if (placeMarker(player, level, plot, slots.get(plot.slot()), defs)) markers++;
		}
		SoundEvents.WOOD.placeSound().ifPresent(sound -> level.playSound(null, player.blockPosition(), sound.value(), SoundSource.BLOCKS, 1.0F, 1.0F));
		return new Decision(null, List.of(road.size(), lamps.size(), markers));
	}

	/** 区画に建築の印を置く。 */
	private static boolean placeMarker(ServerPlayer player, ServerLevel level, VillagePlanner.Plot plot, @Nullable BlueprintComponent bp, Definitions defs) {
		if (bp == null) return false;
		Optional<BuiltBlueprint> built = BuiltBlueprint.cached(bp, defs);
		if (built.isEmpty()) return false;
		Direction front = direction(plot.front());
		BlockPos anchor = new BlockPos(plot.anchorX(), ground(level, plot.anchorX(), plot.anchorZ(), plot.y()), plot.anchorZ());
		BlueprintPlacement placement = BlueprintPlacement.at(anchor, front, built.get());
		BlockPos pos = placement.markerPos(ModConfig.get().markerPosition);
		if (!level.isLoaded(pos) || !level.isInWorldBounds(pos) || !level.getBlockState(pos).canBeReplaced()) return false;
		level.setBlock(pos, ModBlocks.BUILD_MARKER.defaultBlockState(), Block.UPDATE_ALL);
		if (!(level.getBlockEntity(pos) instanceof BuildMarkerBlockEntity marker)) return false;
		int[] fill = BlueprintPlacer.groundFill(level, placement.origin(), built.get().rotated(placement.rotation()).grid(), BlueprintPlacer.stilts(built.get()),
				ModConfig.get().groundFillDepth);
		marker.setup(bp, placement, player.getUUID(), fill);
		marker.countAndCheck();
		return true;
	}

	public static Direction direction(Dir d) {
		return switch (d) {
			case NORTH -> Direction.NORTH;
			case EAST -> Direction.EAST;
			case WEST -> Direction.WEST;
			default -> Direction.SOUTH;
		};
	}

	/** 地面の高さ（木の葉と草は除く）。道の線の高さ {@code fallback} から遠ければ、その高さにする。 */
	private static int ground(ServerLevel level, int x, int z, int fallback) {
		int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
		return Math.abs(y - fallback) <= GROUND_TOLERANCE ? y : fallback;
	}

	private static int count(Inventory inv, Item item) {
		int n = 0;
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack s = inv.getItem(i);
			if (s.is(item)) n += s.getCount();
		}
		return n;
	}

	private static void take(Inventory inv, Item item, int count) {
		for (int i = 0; i < inv.getContainerSize() && count > 0; i++) {
			ItemStack s = inv.getItem(i);
			if (!s.is(item)) continue;
			int t = Math.min(count, s.getCount());
			s.shrink(t);
			count -= t;
		}
	}

	private static void give(ServerPlayer player, ItemStack stack) {
		if (!player.getInventory().add(stack) && !stack.isEmpty()) Block.popResource(player.level(), player.blockPosition(), stack);
	}

	/** テスト用：選んだ印を忘れる。 */
	public static void forget(UUID player) {
		SELECTED.remove(player);
	}
}
