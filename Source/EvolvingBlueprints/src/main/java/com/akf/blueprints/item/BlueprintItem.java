package com.akf.blueprints.item;

import com.akf.blueprints.data.KindDef;
import com.akf.blueprints.registry.ModDataComponents;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * 設計図（design.md 3.1）。付加情報 {@code ak_blueprints:blueprint} に遺伝子を持つ。
 * 名前は付加情報の {@code name}（空なら「名前のない小屋」など）。金床で付けた名前があれば、そちらが出る。
 * 机に入れる働きは机のブロック（{@code block/DraftingDeskBlock}）にある。
 * <p>地面に使うと建築の印を置き、空中で使うと向きを 90度変える（design.md 2.8）。向きと半透明の表示はクライアントだけが持つので、
 * どちらもクライアントの働き（{@link #clientUse}）が行い、印はパケット（{@code PlaceMarkerC2S}）でサーバーに頼む。サーバーでは何もしない。
 */
public class BlueprintItem extends Item {
	/** クライアントの働き（src/client が入れる）。サーバーだけの時は null。 */
	public interface ClientUse {
		/** 地面に使った時。 */
		InteractionResult useOn(UseOnContext context);

		/** 空中で使った時。 */
		InteractionResult use(Player player, InteractionHand hand);
	}

	public static volatile @Nullable ClientUse clientUse;

	public BlueprintItem(Properties properties) {
		super(properties);
	}

	/** 付加情報。無ければ null。 */
	public static BlueprintComponent blueprint(ItemStack stack) {
		return stack.get(ModDataComponents.BLUEPRINT);
	}

	public static ItemStack create(BlueprintComponent blueprint) {
		ItemStack stack = new ItemStack(com.akf.blueprints.registry.ModItems.BLUEPRINT);
		stack.set(ModDataComponents.BLUEPRINT, blueprint);
		return stack;
	}

	/** 種類の名前（翻訳キーが無ければ ID の名前）。 */
	public static Component kindName(Identifier kind) {
		return Component.translatableWithFallback(KindDef.translationKey(kind), kind.getPath());
	}

	/** 材料の組の名前。 */
	public static Component paletteName(Identifier palette) {
		return Component.translatableWithFallback("palette." + palette.getNamespace() + "." + palette.getPath().replace('/', '.'), palette.getPath());
	}

	@Override
	public Component getName(ItemStack stack) {
		BlueprintComponent bp = blueprint(stack);
		if (bp == null) return super.getName(stack);
		return displayName(bp);
	}

	/** 設計図の名前（空なら「名前のない小屋」など）。 */
	public static Component displayName(BlueprintComponent bp) {
		if (bp.sample() && !bp.name().isEmpty()) return Component.translatableWithFallback(bp.name(), bp.name()); // 見本の名前は翻訳キー
		if (!bp.name().isEmpty()) return Component.literal(bp.name());
		return Component.translatable("item.ak_blueprints.blueprint.unnamed", kindName(bp.kind()));
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		if (blueprint(context.getItemInHand()) == null) return InteractionResult.PASS;
		ClientUse c = clientUse;
		if (context.getLevel().isClientSide() && c != null) return c.useOn(context);
		return InteractionResult.SUCCESS;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (blueprint(player.getItemInHand(hand)) == null) return InteractionResult.PASS;
		ClientUse c = clientUse;
		if (level.isClientSide() && c != null) return c.use(player, hand);
		return InteractionResult.SUCCESS;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
		BlueprintComponent bp = blueprint(stack);
		if (bp == null) {
			tooltip.accept(Component.translatable("tooltip.ak_blueprints.blueprint.empty").withStyle(ChatFormatting.GRAY));
			return;
		}
		tooltip.accept(Component.translatable("tooltip.ak_blueprints.blueprint.kind", kindName(bp.kind()), paletteName(bp.palette())).withStyle(ChatFormatting.GRAY));
		tooltip.accept(Component.translatable("tooltip.ak_blueprints.blueprint.size", bp.site().width(), bp.site().depth(), bp.site().height())
				.withStyle(ChatFormatting.GRAY));
		tooltip.accept(Component.translatable("tooltip.ak_blueprints.blueprint.generation", bp.generation()).withStyle(ChatFormatting.GRAY));
		bp.author().ifPresent(a -> tooltip.accept(Component.translatable("tooltip.ak_blueprints.blueprint.author", a.name()).withStyle(ChatFormatting.GRAY)));
		if (bp.sample()) tooltip.accept(Component.translatable("tooltip.ak_blueprints.blueprint.sample").withStyle(ChatFormatting.GOLD));
		tooltip.accept(Component.translatable("tooltip.ak_blueprints.blueprint.use").withStyle(ChatFormatting.DARK_GRAY));
	}
}
