package com.akf.blueprints.block;

import com.akf.blueprints.registry.ModBlockEntities;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * 道の印のブロックエンティティ（R122、design.md 2.34）。計画の中身は {@link com.akf.blueprints.village.VillagePlans} にあり、
 * ここには、クライアントで道の半透明の形を出すための写し（つないだ印・道の幅・材料）だけを持つ。
 */
public class RoadMarkerBlockEntity extends BlockEntity {
	private static final Set<RoadMarkerBlockEntity> CLIENT_MARKERS = Collections.newSetFromMap(new WeakHashMap<>());

	private List<BlockPos> links = List.of();
	private int width = 3;
	private int material;
	/** クライアントだけ：中身が届くたびに増える。 */
	private int revision;

	public RoadMarkerBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.ROAD_MARKER, pos, state);
	}

	/** クライアントの世界にある道の印。 */
	public static Set<RoadMarkerBlockEntity> clientMarkers() {
		return CLIENT_MARKERS;
	}

	public List<BlockPos> links() {
		return links;
	}

	public int width() {
		return width;
	}

	public int material() {
		return material;
	}

	public int revision() {
		return revision;
	}

	/** 写しを変えて、クライアントへ送る。 */
	public void update(List<BlockPos> links, int width, int material) {
		if (this.links.equals(links) && this.width == width && this.material == material) return;
		this.links = List.copyOf(links);
		this.width = width;
		this.material = material;
		setChanged();
		if (level != null && !level.isClientSide()) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
	}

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

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		if (!links.isEmpty()) output.store("links", BlockPos.CODEC.listOf(), links);
		output.putInt("road_width", width);
		output.putInt("road_material", material);
	}

	@Override
	protected void loadAdditional(ValueInput in) {
		super.loadAdditional(in);
		links = new ArrayList<>(in.read("links", BlockPos.CODEC.listOf()).orElse(List.of()));
		width = in.getIntOr("road_width", 3);
		material = in.getIntOr("road_material", 0);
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
