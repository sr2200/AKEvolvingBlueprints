package com.akf.blueprints.client.mixin;

import com.akf.blueprints.client.BuildGhosts;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.ScrollWheelHandler;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * しゃがんでホイールで、設計図の向きを変える（R34、design.md 2.8）。
 *
 * <p>バニラがホイールでホットバーの次の枠を決める所（{@link ScrollWheelHandler#getNextScrollWheelSelection}）だけを包む。
 * ここに来るのは、画面を開いておらず、観戦でなく、細かい量がたまって1回分になった時（バニラの {@link ScrollWheelHandler} のまま）。
 * 設計図を持ってしゃがんでいれば、向きを変えて、ホットバーの選択は今のままにする。
 */
@Mixin(MouseHandler.class)
abstract class MouseHandlerMixin {
	@Shadow
	@Final
	private Minecraft minecraft;

	@WrapOperation(method = "onScroll", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/ScrollWheelHandler;getNextScrollWheelSelection(DII)I"))
	private int ak_blueprints$rotateBlueprint(double wheel, int currentSelected, int limit, Operation<Integer> original) {
		if (BuildGhosts.scrollRotates(minecraft.player)) {
			// 上へ回す（正）と時計回り（Q21）
			BuildGhosts.INSTANCE.rotate(minecraft.player, (int) Math.signum(wheel));
			return currentSelected;
		}
		return original.call(wheel, currentSelected, limit);
	}
}
