package dev.evvie.waylandcraft.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;

import dev.evvie.waylandcraft.WaylandCraft;
import dev.evvie.waylandcraft.bridge.WLCToplevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemFrameRenderer;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

@Mixin(ItemFrameRenderer.class)
public class ItemFrameRendererMixin {
	
	@WrapOperation(method = "render(Lnet/minecraft/world/entity/decoration/ItemFrame;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/ItemRenderer;renderStatic(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;IILcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/world/level/Level;I)V"))
	private void renderWindowInFrame(ItemRenderer renderer, ItemStack itemStack, ItemDisplayContext displayContext, int light, int overlay, PoseStack poseStack, MultiBufferSource bufferSource, Level level, int seed, Operation<Void> original) {
		WLCToplevel toplevel = WaylandCraft.getToplevel(itemStack);
		
		if(toplevel == null) original.call(renderer, itemStack, displayContext, light, overlay, poseStack, bufferSource, level, seed);
		else WaylandCraft.instance.windowInItemFrameRenderer.render(toplevel, poseStack, bufferSource);
	}
	
	// Use the borderless map model for frames that contain a window
	@ModifyExpressionValue(method = "getFrameModelResourceLoc", at = @At(value = "CONSTANT", args = "classValue=net/minecraft/world/item/MapItem"))
	private boolean changeModelWithWindowItem(boolean isMap, @Local(argsOnly = true) ItemStack itemStack) {
		return isMap || WaylandCraft.getToplevel(itemStack) != null;
	}
	
}
