package com.akf.blueprints.client;

import com.akf.blueprints.block.BuildMarkerBlockEntity;
import com.akf.blueprints.client.render.BlockMesh;
import com.akf.blueprints.client.render.GhostRenderer;
import com.akf.blueprints.config.ModConfig;
import com.akf.blueprints.core.build.Progress;
import com.akf.blueprints.core.layout.BuildingRole;
import com.akf.blueprints.core.layout.GroundFill;
import com.akf.blueprints.core.shared.grid.Cell;
import com.akf.blueprints.core.shared.grid.RoleGrid;
import com.akf.blueprints.data.Definitions;
import com.akf.blueprints.item.BlueprintComponent;
import com.akf.blueprints.item.BlueprintItem;
import com.akf.blueprints.net.PlaceMarkerC2S;
import com.akf.blueprints.world.BlueprintPlacement;
import com.akf.blueprints.world.BlueprintPlacer;
import com.akf.blueprints.world.BuiltBlueprint;
import com.akf.blueprints.world.PaletteResolver;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.jspecify.annotations.Nullable;

/**
 * 建てる時の半透明の表示（design.md 2.8・4.2、R19・R20）。クライアントの tick ごとに、描くものを {@link GhostRenderer} に入れる。
 *
 * <ul>
 *   <li>設計図を持っている時：見ている地面に、置いた時の形。ぶつかる所（地面の段より上で、空気・草・花などでないブロック）は赤</li>
 *   <li>建築の印のまわり（{@code ghost_distance} の中）：置いていない所は半透明、違うブロックの所は赤。合っている所は出さない</li>
 * </ul>
 * 向き（何回まわすか）と、印の表示する高さは、クライアントだけが持つ。クライアントのスレッドでだけ使う。
 */
public final class BuildGhosts implements BlueprintItem.ClientUse {
	/** 立体を組み立て直す間隔（tick）。 */
	private static final int REFRESH_INTERVAL = 10;
	/** 赤い所を、世界のブロックとちらつかないように広げる幅。 */
	private static final float RED_INFLATE = 0.004F;
	/** 半透明の形を、地面などとちらつかないように広げる幅。 */
	private static final float GHOST_INFLATE = 0.002F;
	private static final int RED = 0xFF5050;
	private static final int WHITE = 0xFFFFFF;

	public static final BuildGhosts INSTANCE = new BuildGhosts();

	/** 持っている設計図の向き：見ている人の方から、時計回りに何回まわすか。 */
	private int turns;
	private @Nullable Held held;
	private final Map<BuildMarkerBlockEntity, MarkerGhost> markers = new WeakHashMap<>();
	/** 印ごとの表示する高さ（敷地の下からの段。無ければ全部）。 */
	private final Map<BlockPos, Integer> layers = new HashMap<>();
	private int ticks;

	private BuildGhosts() {
	}

	/** 持っている設計図の、今の置き方。 */
	private record Held(BlueprintComponent blueprint, Definitions defs, BlueprintPlacement placement, BlockPos anchor, int[] fill, BlockMesh mesh,
			@Nullable BlockMesh red, List<BlockPos> collisions) {
	}

	/** 印のまわりの表示。 */
	private static final class MarkerGhost {
		int revision = -1;
		@Nullable Integer layer;
		@Nullable Definitions defs;
		List<Long> missing = List.of();
		List<Long> wrong = List.of();
		@Nullable BlockMesh missingMesh;
		@Nullable BlockMesh wrongMesh;
		@Nullable BlueprintPlacement placement;
	}

	// ---- 印の表示する高さ（印の画面から変える） ----

	/** 表示する段（敷地の下から。null なら全部）。 */
	public @Nullable Integer layer(BlockPos marker) {
		return layers.get(marker);
	}

	public void setLayer(BlockPos marker, @Nullable Integer layer) {
		if (layer == null) layers.remove(marker);
		else layers.put(marker.immutable(), layer);
	}

	// ---- 毎 tick ----

	public void tick(Minecraft mc) {
		ticks++;
		LocalPlayer player = mc.player;
		ClientLevel level = mc.level;
		if (player == null || level == null) {
			held = null;
			markers.clear();
			GhostRenderer.setBuild(List.of());
			return;
		}
		ModConfig config = ModConfig.get();
		int alpha = Math.max(1, Math.min(255, (int) Math.round(config.ghostOpacity * 255)));
		List<GhostRenderer.Ghost> out = new ArrayList<>();

		updateHeld(mc, player, level);
		Held h = held;
		if (h != null) {
			out.add(new GhostRenderer.Ghost(h.mesh(), h.placement().origin(), alpha << 24 | WHITE));
			if (h.red() != null) out.add(new GhostRenderer.Ghost(h.red(), h.placement().origin(), alpha << 24 | RED));
		}

		double max = config.ghostDistance;
		for (BuildMarkerBlockEntity marker : List.copyOf(BuildMarkerBlockEntity.clientMarkers())) {
			if (marker.isRemoved() || marker.getLevel() != level) continue;
			if (player.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(marker.getBlockPos())) > max * max) continue;
			MarkerGhost g = markers.computeIfAbsent(marker, m -> new MarkerGhost());
			updateMarker(marker, g, level);
			if (g.placement == null) continue;
			if (g.missingMesh != null) out.add(new GhostRenderer.Ghost(g.missingMesh, g.placement.origin(), alpha << 24 | WHITE));
			if (g.wrongMesh != null) out.add(new GhostRenderer.Ghost(g.wrongMesh, g.placement.origin(), alpha << 24 | RED));
		}
		roads(player, level, max, alpha, out);
		GhostRenderer.setBuild(out);
	}

	// ---- 道の印（R122） ----

	/** 道の印の間の道の形（つないだ2つの印・幅・材料ごと）。 */
	private final Map<String, GhostRenderer.Ghost> roadGhosts = new HashMap<>();

	/** つないだ道の印の間に、道の半透明の形を出す。 */
	private void roads(LocalPlayer player, ClientLevel level, double max, int alpha, List<GhostRenderer.Ghost> out) {
		java.util.Set<String> used = new java.util.HashSet<>();
		for (com.akf.blueprints.block.RoadMarkerBlockEntity m : List.copyOf(com.akf.blueprints.block.RoadMarkerBlockEntity.clientMarkers())) {
			if (m.isRemoved() || m.getLevel() != level) continue;
			BlockPos a = m.getBlockPos();
			if (player.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(a)) > max * max * 4) continue;
			for (BlockPos b : m.links()) {
				if (a.asLong() > b.asLong()) continue; // 1本の線は片方の印だけが出す
				String key = a.asLong() + ":" + b.asLong() + ":" + m.width() + ":" + m.material();
				used.add(key);
				GhostRenderer.Ghost ghost = roadGhosts.computeIfAbsent(key, k -> roadGhost(a, b, m.width(), m.material()));
				out.add(new GhostRenderer.Ghost(ghost.mesh(), ghost.origin(), alpha << 24 | WHITE));
			}
		}
		roadGhosts.keySet().retainAll(used);
	}

	private static GhostRenderer.Ghost roadGhost(BlockPos a, BlockPos b, int width, int material) {
		com.akf.blueprints.core.village.RoadNetwork network = new com.akf.blueprints.core.village.RoadNetwork(
				List.of(new com.akf.blueprints.core.village.RoadNetwork.Node(a.getX(), a.getY() - 1, a.getZ()),
						new com.akf.blueprints.core.village.RoadNetwork.Node(b.getX(), b.getY() - 1, b.getZ())),
				List.of(new com.akf.blueprints.core.village.RoadNetwork.Edge(0, 1)));
		Map<Long, Integer> cells = network.cells(width);
		int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
		for (Map.Entry<Long, Integer> e : cells.entrySet()) {
			int x = com.akf.blueprints.core.village.RoadNetwork.keyX(e.getKey()), z = com.akf.blueprints.core.village.RoadNetwork.keyZ(e.getKey());
			minX = Math.min(minX, x);
			maxX = Math.max(maxX, x);
			minZ = Math.min(minZ, z);
			maxZ = Math.max(maxZ, z);
			minY = Math.min(minY, e.getValue());
			maxY = Math.max(maxY, e.getValue());
		}
		java.util.List<String> materials = com.akf.blueprints.village.VillageService.ROAD_MATERIALS;
		BlockState road = BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.parse(materials.get(Math.floorMod(material, materials.size()))))
				.defaultBlockState();
		int w = maxX - minX + 1, h = maxY - minY + 1, d = maxZ - minZ + 1;
		BlockState air = Blocks.AIR.defaultBlockState();
		BlockState[] states = new BlockState[w * h * d];
		Arrays.fill(states, air);
		for (Map.Entry<Long, Integer> e : cells.entrySet()) {
			int x = com.akf.blueprints.core.village.RoadNetwork.keyX(e.getKey()) - minX, z = com.akf.blueprints.core.village.RoadNetwork.keyZ(e.getKey()) - minZ;
			states[((e.getValue() - minY) * d + z) * w + x] = road;
		}
		BlockMesh mesh = BlockMesh.build(w, h, d, (x, y, z) -> x < 0 || y < 0 || z < 0 || x >= w || y >= h || z >= d ? air : states[(y * d + z) * w + x],
				GHOST_INFLATE * 3);
		return new GhostRenderer.Ghost(mesh, new BlockPos(minX, minY, minZ), WHITE);
	}

	/** 持っている設計図の形を、見ている所に合わせる。 */
	private void updateHeld(Minecraft mc, LocalPlayer player, ClientLevel level) {
		BlueprintComponent bp = heldBlueprint(player);
		HitResult hit = mc.hitResult;
		if (bp == null || !(hit instanceof BlockHitResult blockHit) || hit.getType() != HitResult.Type.BLOCK) {
			held = null;
			return;
		}
		Definitions defs = ClientDefinitions.current();
		Optional<BuiltBlueprint> built = BuiltBlueprint.cached(bp, defs);
		if (built.isEmpty()) {
			held = null;
			return;
		}
		BlockPos anchor = BlueprintPlacement.anchorOf(blockHit);
		Direction front = front(player);
		BlueprintPlacement site = BlueprintPlacement.at(anchor, front, built.get());
		Held old = held;
		boolean moved = old == null || !old.anchor().equals(anchor);
		boolean sameBlueprint = old != null && old.blueprint().equals(bp) && old.defs() == defs && old.placement().front() == front;
		if (sameBlueprint && !moved && ticks % REFRESH_INTERVAL != 0) {
			held = new Held(bp, defs, old.placement(), anchor, old.fill(), old.mesh(), old.red(), old.collisions());
			return;
		}
		// 斜面に合わせる（R118、Q85）：今の地形で土台を伸ばす深さを見て、伸ばした形を見せる
		RoleGrid base = built.get().rotated(site.rotation()).grid();
		int[] fill = BlueprintPlacer.groundFill(level, site.origin(), base, BlueprintPlacer.stilts(built.get()), ModConfig.get().groundFillDepth);
		int depth = GroundFill.max(fill);
		RoleGrid grid = depth == 0 ? base : GroundFill.extend(base, fill, BlueprintPlacer.stilts(built.get()));
		BlueprintPlacement placement = new BlueprintPlacement(site.origin().below(depth), front, grid.width(), grid.depth(), grid.height());
		boolean sameShape = sameBlueprint && Arrays.equals(old.fill(), fill);
		// 形が変わった時は全部作る。動かない間は、ぶつかる所だけ時々見直す
		PaletteResolver resolver = built.get().resolver();
		BlockMesh mesh = sameShape ? old.mesh() : mesh(grid, resolver, null, false);
		List<BlockPos> collisions = collisions(level, grid, resolver, placement, depth);
		BlockMesh red = sameShape && collisions.equals(old.collisions()) ? old.red() : redMesh(grid, resolver, collisions);
		held = new Held(bp, defs, placement, anchor, fill, mesh, red, collisions);
	}

	/** 正面の向き：見ている人の方を向け、{@link #turns} 回だけ時計回りにまわす。 */
	private Direction front(Player player) {
		Direction d = player.getDirection().getOpposite();
		for (int i = 0; i < Math.floorMod(turns, 4); i++) d = d.getClockWise();
		return d;
	}

	private static @Nullable BlueprintComponent heldBlueprint(Player player) {
		for (InteractionHand hand : InteractionHand.values()) {
			BlueprintComponent bp = BlueprintItem.blueprint(player.getItemInHand(hand));
			if (bp != null) return bp;
		}
		return null;
	}

	/** ぶつかる所（敷地の中の位置）。地面の段（伸ばした土台より上のいちばん下）とその下、残す所は見ない。 */
	private static List<BlockPos> collisions(ClientLevel level, RoleGrid grid, PaletteResolver resolver, BlueprintPlacement p, int ground) {
		List<BlockPos> out = new ArrayList<>();
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		grid.forEach((x, y, z, cell) -> {
			if (y <= ground || cell.role() == BuildingRole.KEEP) return;
			BlockState now = level.getBlockState(pos.setWithOffset(p.origin(), x, y, z));
			if (now.canBeReplaced()) return;
			if (Progress.matches(cell, resolver::blockId, BuiltInRegistries.BLOCK.getKey(now.getBlock()).toString())) return;
			out.add(new BlockPos(x, y, z));
		});
		return out;
	}

	// ---- 印 ----

	private void updateMarker(BuildMarkerBlockEntity marker, MarkerGhost g, ClientLevel level) {
		Integer layer = layers.get(marker.getBlockPos());
		Definitions defs = ClientDefinitions.current();
		boolean changed = g.revision != marker.revision() || g.defs != defs || !java.util.Objects.equals(g.layer, layer);
		if (!changed && (ticks + marker.getBlockPos().hashCode()) % REFRESH_INTERVAL != 0) return;
		Optional<BuiltBlueprint> built = marker.built(defs);
		if (built.isEmpty()) {
			g.placement = null;
			return;
		}
		BuiltBlueprint b = built.get();
		BlueprintPlacement p = marker.placement(b);
		RoleGrid grid = marker.grid(b);
		PaletteResolver resolver = b.resolver();
		List<Long> missing = new ArrayList<>();
		List<Long> wrong = new ArrayList<>();
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		grid.forEach((x, y, z, cell) -> {
			if (cell.role() == BuildingRole.KEEP || layer != null && y != layer) return;
			BlockState now = level.getBlockState(pos.setWithOffset(p.origin(), x, y, z));
			if (Progress.matches(cell, resolver::blockId, BuiltInRegistries.BLOCK.getKey(now.getBlock()).toString())) return;
			long key = BlockPos.asLong(x, y, z);
			if (now.isAir()) missing.add(key);
			else wrong.add(key);
		});
		boolean shape = g.revision != marker.revision() || g.defs != defs;
		if (shape || !missing.equals(g.missing)) g.missingMesh = missing.isEmpty() ? null : cellsMesh(grid, resolver, missing, false);
		if (shape || !wrong.equals(g.wrong)) g.wrongMesh = wrong.isEmpty() ? null : cellsMesh(grid, resolver, wrong, true);
		g.missing = missing;
		g.wrong = wrong;
		g.revision = marker.revision();
		g.defs = defs;
		g.layer = layer;
		g.placement = p;
	}

	// ---- 立体を作る ----

	/** 赤い所の立体。無ければ null。 */
	private static @Nullable BlockMesh redMesh(RoleGrid grid, PaletteResolver resolver, List<BlockPos> cells) {
		if (cells.isEmpty()) return null;
		return cellsMesh(grid, resolver, cells.stream().map(BlockPos::asLong).toList(), true);
	}

	/** 決めたマスだけの立体。赤なら、空気のマスは赤い色付きガラスにする。 */
	private static BlockMesh cellsMesh(RoleGrid grid, PaletteResolver resolver, List<Long> cells, boolean red) {
		java.util.Set<Long> set = new java.util.HashSet<>(cells);
		return mesh(grid, resolver, set, red);
	}

	/**
	 * 回した組み立ての結果を、立体にする。{@code only} が null なら全部のマス、そうでなければそのマスだけ。
	 * 残す所・空気は描かない（赤の時、空気のマスは赤い色付きガラス）。
	 */
	private static BlockMesh mesh(RoleGrid grid, PaletteResolver resolver, java.util.@Nullable Set<Long> only, boolean red) {
		int w = grid.width(), h = grid.height(), d = grid.depth();
		BlockState air = Blocks.AIR.defaultBlockState();
		BlockState[] states = new BlockState[w * h * d];
		Arrays.fill(states, air);
		for (int y = 0; y < h; y++) {
			for (int z = 0; z < d; z++) {
				for (int x = 0; x < w; x++) {
					Cell cell = grid.get(x, y, z);
					if (only != null && !only.contains(BlockPos.asLong(x, y, z))) continue;
					BlockState s = resolver.state(cell);
					if (s == null) continue;
					if (s.isAir()) {
						if (red) states[(y * d + z) * w + x] = Blocks.STAINED_GLASS.red().defaultBlockState();
						continue;
					}
					states[(y * d + z) * w + x] = s;
				}
			}
		}
		com.akf.blueprints.world.BlueprintStates.connectPanes(states, w, h, d);
		return BlockMesh.build(w, h, d, (x, y, z) -> x < 0 || y < 0 || z < 0 || x >= w || y >= h || z >= d ? air : states[(y * d + z) * w + x],
				red ? RED_INFLATE : GHOST_INFLATE);
	}

	// ---- 設計図を使った時（BlueprintItem から） ----

	/** 地面に使った：今の向きで印を置くよう、サーバーに頼む。 */
	@Override
	public InteractionResult useOn(UseOnContext context) {
		Player player = context.getPlayer();
		if (player == null) return InteractionResult.PASS;
		BlockPos anchor = BlueprintPlacement.anchorOf(context.getClickedPos(), context.getClickedFace());
		ClientPlayNetworking.send(new PlaceMarkerC2S(anchor, front(player), context.getClickedPos()));
		return InteractionResult.SUCCESS;
	}

	/** 空中で使った：向きを 90度変える。 */
	@Override
	public InteractionResult use(Player player, InteractionHand hand) {
		rotate(player, 1);
		return InteractionResult.SUCCESS;
	}

	/** 向きを 90度ずつ変え、知らせる。{@code step} が正なら時計回り、負なら反時計回り（R34）。 */
	public void rotate(Player player, int step) {
		if (step == 0) return;
		turns = Math.floorMod(turns + Integer.signum(step), 4);
		player.sendOverlayMessage(Component.translatable("message.ak_blueprints.ghost.rotated",
				Component.translatable("direction.ak_blueprints." + front(player).getSerializedName())));
	}

	/**
	 * しゃがんでホイールで向きを変える時か（R34、design.md 2.8）：どちらかの手に設計図を持ち、しゃがんでいて、観戦ではない。
	 * 画面を開いていない時だけ呼ばれる（{@code MouseHandlerMixin}）。
	 */
	public static boolean scrollRotates(@Nullable Player player) {
		return player != null && !player.isSpectator() && player.isShiftKeyDown() && heldBlueprint(player) != null;
	}

	/** サーバーから出た時。 */
	public void clear() {
		held = null;
		markers.clear();
		layers.clear();
		roadGhosts.clear();
		GhostRenderer.setBuild(List.of());
	}

	/** テスト用：持っている設計図の形が出ているか。 */
	public boolean showingHeld() {
		return held != null;
	}

	/** テスト用：向き（見ている人の方から、時計回りに何回まわすか。0〜3）。 */
	public int turns() {
		return turns;
	}

	/** テスト用：持っている設計図の、ぶつかる所の数。 */
	public int heldCollisions() {
		Held h = held;
		return h == null ? 0 : h.collisions().size();
	}
}
