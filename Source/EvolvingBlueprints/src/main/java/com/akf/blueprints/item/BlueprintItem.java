package com.akf.blueprints.item;

import com.akf.blueprints.data.KindDef;
import com.akf.blueprints.registry.ModDataComponents;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/**
 * 設計図（design.md 3.1）。付加情報 {@code ak_blueprints:blueprint} に遺伝子を持つ。
 * 名前は付加情報の {@code name}（空なら「名前のない小屋」など）。金床で付けた名前があれば、そちらが出る。
 * 机に入れる働きは机のブロック（{@code block/DraftingDeskBlock}）にある。地面に使う働きは段階6で足す。
 */
public class BlueprintItem extends Item {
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
		if (!bp.name().isEmpty()) return Component.literal(bp.name());
		return Component.translatable("item.ak_blueprints.blueprint.unnamed", kindName(bp.kind()));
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
	}
}
