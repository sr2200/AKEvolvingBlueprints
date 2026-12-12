package com.akf.blueprints.item;

import com.akf.blueprints.core.layout.Site;
import com.akf.blueprints.core.shared.gene.Genome;
import com.akf.blueprints.data.MaterialPicks;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

/**
 * 設計図の付加情報 {@code ak_blueprints:blueprint}（design.md 6.1）。読んだ値をそのまま持つ。
 * 遺伝子を種類に合わせる・敷地を収めるのは、組み立てる時（{@code world/BuiltBlueprint}）。
 *
 * @param dataVersion 付加情報の形の版
 * @param kind        種類の ID
 * @param palette     材料の組の ID
 * @param genes       遺伝子（名前 → 整数）
 * @param site        敷地の大きさ
 * @param name        名前（無ければ空）
 * @param author      作った人（無ければ空）
 * @param generation  机で進めた世代の数
 * @param parents     親の記録（2代前まで）
 * @param sample      見本の設計図か（範囲の外の値を残す）
 * @param members     区画図（R55）の中の建物の設計図（4つまで。区画図でなければ空。中の設計図は members を持たない）
 * @param materialPicks 机で選んだ材料（R84。選んでいなければ空）
 */
public record BlueprintComponent(int dataVersion, Identifier kind, Identifier palette, Genome genes, SiteSize site, String name,
		Optional<Author> author, int generation, List<Parent> parents, boolean sample, List<BlueprintComponent> members, MaterialPicks materialPicks) {
	/** 今の形の版。 */
	public static final int DATA_VERSION = 1;

	/** 敷地の大きさ（読んだまま。小さすぎる値もそのまま持つ）。 */
	public record SiteSize(int width, int depth, int height) {
		public static final Codec<SiteSize> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.INT.fieldOf("width").forGetter(SiteSize::width),
				Codec.INT.fieldOf("depth").forGetter(SiteSize::depth),
				Codec.INT.fieldOf("height").forGetter(SiteSize::height)
		).apply(i, SiteSize::new));

		public static SiteSize of(Site site) {
			return new SiteSize(site.width(), site.depth(), site.height());
		}
	}

	/** 作った人。 */
	public record Author(UUID id, String name) {
		public static final Codec<Author> CODEC = RecordCodecBuilder.create(i -> i.group(
				UUIDUtil.CODEC.fieldOf("id").forGetter(Author::id),
				Codec.STRING.fieldOf("name").forGetter(Author::name)
		).apply(i, Author::new));
	}

	/** 親の記録（名前と作った人の名前だけ）。 */
	public record Parent(String name, String author) {
		public static final Codec<Parent> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.STRING.optionalFieldOf("name", "").forGetter(Parent::name),
				Codec.STRING.optionalFieldOf("author", "").forGetter(Parent::author)
		).apply(i, Parent::new));
	}

	public static final Codec<Genome> GENOME_CODEC = Codec.unboundedMap(Codec.STRING, Codec.INT).comapFlatMap(map -> {
		try {
			return DataResult.success(Genome.of(map));
		} catch (IllegalArgumentException e) {
			return DataResult.error(e::getMessage);
		}
	}, Genome::values);

	public static final Codec<BlueprintComponent> CODEC = Codec.recursive("blueprint", self -> RecordCodecBuilder.create(i -> i.group(
			// 既定の値つきの optionalFieldOf は既定と同じ値を書かないので、版はいつも書く。無い時は 1
			Codec.INT.optionalFieldOf("data_version").xmap(v -> v.orElse(1), Optional::of).forGetter(BlueprintComponent::dataVersion),
			Identifier.CODEC.fieldOf("kind").forGetter(BlueprintComponent::kind),
			Identifier.CODEC.fieldOf("palette").forGetter(BlueprintComponent::palette),
			GENOME_CODEC.optionalFieldOf("genes", Genome.EMPTY).forGetter(BlueprintComponent::genes),
			SiteSize.CODEC.fieldOf("site").forGetter(BlueprintComponent::site),
			Codec.STRING.optionalFieldOf("name", "").forGetter(BlueprintComponent::name),
			Author.CODEC.optionalFieldOf("author").forGetter(BlueprintComponent::author),
			Codec.INT.optionalFieldOf("generation", 0).forGetter(BlueprintComponent::generation),
			Parent.CODEC.listOf().optionalFieldOf("parents", List.of()).forGetter(BlueprintComponent::parents),
			Codec.BOOL.optionalFieldOf("sample", false).forGetter(BlueprintComponent::sample),
			self.listOf().optionalFieldOf("members", List.of()).forGetter(BlueprintComponent::members),
			MaterialPicks.CODEC.optionalFieldOf("material_picks", MaterialPicks.EMPTY).forGetter(BlueprintComponent::materialPicks)
	).apply(i, BlueprintComponent::new)));

	public static final StreamCodec<ByteBuf, BlueprintComponent> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC, NbtAccounter::defaultQuota);

	public BlueprintComponent {
		if (kind == null || palette == null || genes == null || site == null) throw new IllegalArgumentException("blueprint needs kind, palette, genes and site");
		name = name == null ? "" : name;
		author = author == null ? Optional.empty() : author;
		generation = Math.max(0, generation);
		parents = parents == null ? List.of() : List.copyOf(parents);
		// 中の設計図は members を持たない（区画図の中に区画図は入れない）
		materialPicks = materialPicks == null ? MaterialPicks.EMPTY : materialPicks;
		members = members == null ? List.of() : members.stream().limit(MAX_MEMBERS).map(m -> m.members().isEmpty() ? m : m.withMembers(List.of())).toList();
	}

	/** 区画図の中の建物の数の上（Q43）。 */
	public static final int MAX_MEMBERS = 4;

	/** 材料を選んでいない設計図（段階18 までの形）。 */
	public BlueprintComponent(int dataVersion, Identifier kind, Identifier palette, Genome genes, SiteSize site, String name, Optional<Author> author,
			int generation, List<Parent> parents, boolean sample, List<BlueprintComponent> members) {
		this(dataVersion, kind, palette, genes, site, name, author, generation, parents, sample, members, MaterialPicks.EMPTY);
	}

	/** 区画図でない設計図（段階12 より前の形）。 */
	public BlueprintComponent(int dataVersion, Identifier kind, Identifier palette, Genome genes, SiteSize site, String name, Optional<Author> author,
			int generation, List<Parent> parents, boolean sample) {
		this(dataVersion, kind, palette, genes, site, name, author, generation, parents, sample, List.of());
	}

	/** 区画図の中の建物を入れかえたもの。 */
	public BlueprintComponent withMembers(List<BlueprintComponent> newMembers) {
		return new BlueprintComponent(dataVersion, kind, palette, genes, site, name, author, generation, parents, sample, newMembers, materialPicks);
	}

	/** 机で作った（または野生の）設計図。 */
	public static BlueprintComponent of(Identifier kind, Identifier palette, Genome genes, Site site, Author author, int generation) {
		return new BlueprintComponent(DATA_VERSION, kind, palette, genes, SiteSize.of(site), "", Optional.ofNullable(author), generation, List.of(), false);
	}

	public BlueprintComponent withName(String newName) {
		return new BlueprintComponent(dataVersion, kind, palette, genes, site, newName, author, generation, parents, sample, members, materialPicks);
	}

	/** 選んだ材料を入れかえたもの（R84）。 */
	public BlueprintComponent withMaterialPicks(MaterialPicks picks) {
		return new BlueprintComponent(dataVersion, kind, palette, genes, site, name, author, generation, parents, sample, members, picks);
	}
}
