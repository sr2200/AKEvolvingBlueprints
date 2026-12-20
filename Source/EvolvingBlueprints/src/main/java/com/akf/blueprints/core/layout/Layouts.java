package com.akf.blueprints.core.layout;

import java.util.List;
import java.util.Optional;

/** 組み立ての手順の一覧。 */
public final class Layouts {
	public static final TowerLayout TOWER = new TowerLayout();
	public static final WellLayout WELL = new WellLayout();
	public static final FountainLayout FOUNTAIN = new FountainLayout();
	public static final StreetlampLayout STREETLAMP = new StreetlampLayout();
	public static final GazeboLayout GAZEBO = new GazeboLayout();
	public static final StallLayout STALL = new StallLayout();
	public static final WatchtowerLayout WATCHTOWER = new WatchtowerLayout();
	public static final ToriiLayout TORII = new ToriiLayout();
	public static final StoneLanternLayout STONE_LANTERN = new StoneLanternLayout();
	/**
	 * 小屋。付ける物は同梱の種類のデータ（{@code kind/cottage.json} の {@code attachments}）と同じ並び（R51、design.md 2.16）。
	 * 読み込んだデータの並びは、種類ごとに {@link HouseLayout#withAttachments} で入れかえる。
	 */
	public static final HouseLayout COTTAGE = new HouseLayout(List.of(
			attachment(TOWER, Attachment.Mode.JOIN), attachment(WELL, Attachment.Mode.YARD), attachment(STREETLAMP, Attachment.Mode.YARD),
			attachment(GAZEBO, Attachment.Mode.YARD), attachment(WATCHTOWER, Attachment.Mode.YARD), attachment(STALL, Attachment.Mode.YARD),
			attachment(FOUNTAIN, Attachment.Mode.YARD), attachment(TORII, Attachment.Mode.YARD), attachment(STONE_LANTERN, Attachment.Mode.YARD),
			presetYard("bell_tower_jp", () -> Presets.BELL_TOWER_JP), presetYard("tea_house", () -> Presets.TEA_HOUSE)));
	public static final LighthouseLayout LIGHTHOUSE = new LighthouseLayout();
	public static final GateLayout GATE = new GateLayout();
	public static final WindmillLayout WINDMILL = new WindmillLayout();
	public static final BarnLayout BARN = new BarnLayout();
	public static final WatermillLayout WATERMILL = new WatermillLayout();
	public static final VillageLayout VILLAGE = new VillageLayout();
	public static final BridgeLayout BRIDGE = new BridgeLayout();
	/** 層を重ねる作り（段階12f）。五重塔・和風の城が使う（段階12g）。 */
	public static final TieredLayout TIERED = new TieredLayout();
	/** 全部の手順。{@link Presets} がこのクラスの手順を使うので、初めて使う時に作る（初期化の順で null にならないように）。 */
	private static final class All {
		static final List<LayoutBuilder> LIST = join(List.of(COTTAGE, TOWER, WELL, FOUNTAIN, STREETLAMP, GAZEBO, STALL, WATCHTOWER,
				LIGHTHOUSE, GATE, WINDMILL, BARN, WATERMILL, BRIDGE, TIERED, VILLAGE), Presets.JAPANESE, Presets.WESTERN, Presets.MODERN, Presets.OTHER);

		@SafeVarargs
		private static List<LayoutBuilder> join(List<LayoutBuilder>... lists) {
			List<LayoutBuilder> out = new java.util.ArrayList<>();
			for (List<LayoutBuilder> l : lists) out.addAll(l);
			return List.copyOf(out);
		}
	}

	private Layouts() {
	}

	/**
	 * 使い回しの種類（{@link Presets}）を庭に置く付ける物にする。{@link Presets} は小屋を使うので、ここでは引かず、初めて組み立てる時に引く
	 * （茶室は小屋の使い回しで、小屋の付ける物でもある）。
	 */
	private static Attachment presetYard(String id, java.util.function.Supplier<PresetLayout> preset) {
		return new Attachment("ak_blueprints:" + id, Attachment.Mode.YARD, new LazyPreset(id, preset));
	}

	/** 初めて使う時に {@link Presets} の種類を引く、庭に置く付ける物。 */
	private record LazyPreset(String id, java.util.function.Supplier<PresetLayout> preset) implements LayoutBuilder, Attachable {
		@Override
		public com.akf.blueprints.core.shared.gene.KindSpec defaultSpec() {
			return preset.get().defaultSpec();
		}

		@Override
		public Site minSite() {
			return preset.get().minSite();
		}

		@Override
		public Layout build(com.akf.blueprints.core.shared.gene.Genome genome, Site site, MaterialLookup materials) {
			return preset.get().build(genome, site, materials);
		}

		@Override
		public java.util.Set<Attachment.Mode> attachModes() {
			return java.util.Set.of(Attachment.Mode.YARD);
		}

		@Override
		public List<Reading> attachReadings() {
			return preset.get().attachReadings();
		}
	}

	/** 同梱の種類（{@code ak_blueprints:<手順の名前>}）を付ける物にする。 */
	private static Attachment attachment(LayoutBuilder b, Attachment.Mode mode) {
		return new Attachment("ak_blueprints:" + b.id(), mode, b);
	}

	public static List<LayoutBuilder> all() {
		return All.LIST;
	}

	/** 手順の名前から引く（知らない名前なら空。その種類は読み込まない）。 */
	public static Optional<LayoutBuilder> byId(String id) {
		return All.LIST.stream().filter(b -> b.id().equals(id)).findFirst();
	}
}
