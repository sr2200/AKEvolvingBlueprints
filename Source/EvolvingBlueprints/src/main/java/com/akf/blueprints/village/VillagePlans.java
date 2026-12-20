package com.akf.blueprints.village;

import com.akf.blueprints.AkBlueprints;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.core.village.RoadNetwork;
import com.akf.blueprints.item.BlueprintComponent;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.Nullable;

/**
 * 村づくりの計画（R122、design.md 2.34）。ワールド全体で1つ（サーバーの保存データ {@code ak_blueprints:villages}）。
 * 1つの計画は、つながった道の印の集まり・道の幅と材料・設計図の枠・並べ方の案と記録を持つ。
 */
public final class VillagePlans extends SavedData {
	/** 1つの計画の道の印の数の上。 */
	public static final int MAX_NODES = 64;
	/** 戻れる世代の数。 */
	public static final int HISTORY = 10;

	/** 設計図の枠（{@code index} は 0〜3）。 */
	public record Slot(int index, BlueprintComponent blueprint) {
		public static final Codec<Slot> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.INT.fieldOf("index").forGetter(Slot::index),
				BlueprintComponent.CODEC.fieldOf("blueprint").forGetter(Slot::blueprint)
		).apply(i, Slot::new));
	}

	/** 1つの計画（中身は {@link VillageService} が変える）。 */
	public static final class Plan {
		public static final Codec<Plan> CODEC = RecordCodecBuilder.create(i -> i.group(
				UUIDUtil.CODEC.fieldOf("id").forGetter(p -> p.id),
				ResourceKey.codec(Registries.DIMENSION).fieldOf("dimension").forGetter(p -> p.dimension),
				BlockPos.CODEC.listOf().optionalFieldOf("nodes", List.of()).forGetter(p -> p.nodes),
				Codec.INT.listOf().optionalFieldOf("edges", List.of()).forGetter(p -> p.edges),
				Codec.INT.optionalFieldOf("road_width", 3).forGetter(p -> p.width),
				Codec.INT.optionalFieldOf("road_material", 0).forGetter(p -> p.material),
				Slot.CODEC.listOf().optionalFieldOf("slots", List.of()).forGetter(Plan::slotList),
				BlueprintComponent.GENOME_CODEC.listOf().optionalFieldOf("candidates", List.of()).forGetter(p -> p.candidates),
				Codec.INT.listOf().optionalFieldOf("picked", List.of()).forGetter(p -> p.picked),
				BlueprintComponent.GENOME_CODEC.listOf().listOf().optionalFieldOf("history", List.of()).forGetter(p -> p.history),
				Codec.INT.optionalFieldOf("generation", 0).forGetter(p -> p.generation)
		).apply(i, Plan::new));

		public final UUID id;
		public final ResourceKey<Level> dimension;
		/** 道の印の場所。 */
		public final List<BlockPos> nodes;
		/** つないだ印の番号（2つずつ）。 */
		public final List<Integer> edges;
		public int width;
		public int material;
		public final @Nullable BlueprintComponent[] slots = new BlueprintComponent[com.akf.blueprints.core.village.VillageGenes.SLOTS];
		public List<Genome> candidates;
		public List<Integer> picked;
		public final List<List<Genome>> history;
		public int generation;

		Plan(UUID id, ResourceKey<Level> dimension, List<BlockPos> nodes, List<Integer> edges, int width, int material, List<Slot> slots,
				List<Genome> candidates, List<Integer> picked, List<List<Genome>> history, int generation) {
			this.id = id;
			this.dimension = dimension;
			this.nodes = new ArrayList<>(nodes);
			this.edges = new ArrayList<>(edges.size() % 2 == 0 ? edges : edges.subList(0, edges.size() - 1));
			this.width = Math.max(RoadNetwork.MIN_WIDTH, Math.min(RoadNetwork.MAX_WIDTH, width));
			this.material = Math.floorMod(material, VillageService.ROAD_MATERIALS.size());
			for (Slot s : slots) if (s.index() >= 0 && s.index() < this.slots.length) this.slots[s.index()] = s.blueprint();
			this.candidates = new ArrayList<>(candidates);
			this.picked = new ArrayList<>(picked);
			this.history = new ArrayList<>(history);
			this.generation = generation;
		}

		public Plan(ResourceKey<Level> dimension) {
			this(UUID.randomUUID(), dimension, List.of(), List.of(), 3, 0, List.of(), List.of(), List.of(), List.of(), 0);
		}

		List<Slot> slotList() {
			List<Slot> out = new ArrayList<>();
			for (int i = 0; i < slots.length; i++) if (slots[i] != null) out.add(new Slot(i, slots[i]));
			return out;
		}

		public int indexOf(BlockPos pos) {
			return nodes.indexOf(pos);
		}

		/** 2つの印がつながっているか。 */
		public boolean linked(int a, int b) {
			for (int k = 0; k + 1 < edges.size(); k += 2) {
				int x = edges.get(k), y = edges.get(k + 1);
				if (x == a && y == b || x == b && y == a) return true;
			}
			return false;
		}

		/** 印 {@code i} とつながっている印の場所。 */
		public List<BlockPos> neighbors(int i) {
			List<BlockPos> out = new ArrayList<>();
			for (int k = 0; k + 1 < edges.size(); k += 2) {
				if (edges.get(k) == i) out.add(nodes.get(edges.get(k + 1)));
				else if (edges.get(k + 1) == i) out.add(nodes.get(edges.get(k)));
			}
			return out;
		}

		/** 道（印の下の地面の高さで）。 */
		public RoadNetwork network() {
			List<RoadNetwork.Node> ns = new ArrayList<>();
			for (BlockPos p : nodes) ns.add(new RoadNetwork.Node(p.getX(), p.getY() - 1, p.getZ()));
			List<RoadNetwork.Edge> es = new ArrayList<>();
			for (int k = 0; k + 1 < edges.size(); k += 2) es.add(new RoadNetwork.Edge(edges.get(k), edges.get(k + 1)));
			return new RoadNetwork(ns, es);
		}

		/** 印 {@code i} を消す（つないだ線も）。後ろの印の番号は1つずつ詰める。 */
		void removeNode(int i) {
			nodes.remove(i);
			List<Integer> next = new ArrayList<>();
			for (int k = 0; k + 1 < edges.size(); k += 2) {
				int a = edges.get(k), b = edges.get(k + 1);
				if (a == i || b == i) continue;
				next.add(a > i ? a - 1 : a);
				next.add(b > i ? b - 1 : b);
			}
			edges.clear();
			edges.addAll(next);
		}

		List<BlueprintComponent> slotsView() {
			return Arrays.asList(slots.clone());
		}
	}

	private static final Codec<VillagePlans> CODEC = RecordCodecBuilder.create(i -> i.group(
			Plan.CODEC.listOf().optionalFieldOf("plans", List.of()).forGetter(d -> d.plans)
	).apply(i, VillagePlans::new));

	public static final SavedDataType<VillagePlans> TYPE = new SavedDataType<>(AkBlueprints.id("villages"), VillagePlans::new, CODEC, null);

	private final List<Plan> plans;

	public VillagePlans() {
		this(List.of());
	}

	private VillagePlans(List<Plan> plans) {
		this.plans = new ArrayList<>(plans);
	}

	public static VillagePlans get(MinecraftServer server) {
		return server.getDataStorage().computeIfAbsent(TYPE);
	}

	/** {@code pos} に道の印がある計画。 */
	public Optional<Plan> at(ResourceKey<Level> dim, BlockPos pos) {
		for (Plan p : plans) if (p.dimension.equals(dim) && p.nodes.contains(pos)) return Optional.of(p);
		return Optional.empty();
	}

	public void add(Plan plan) {
		plans.add(plan);
		setDirty();
	}

	public void remove(Plan plan) {
		plans.remove(plan);
		setDirty();
	}

	/** 中身を変えた（保存する）。 */
	public void changed() {
		setDirty();
	}

	/** テスト用。 */
	public List<Plan> all() {
		return List.copyOf(plans);
	}
}
