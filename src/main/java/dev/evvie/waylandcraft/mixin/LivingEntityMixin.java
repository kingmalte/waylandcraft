package dev.evvie.waylandcraft.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;

import dev.evvie.waylandcraft.item.WindowItem;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.gameevent.GameEvent;

@Mixin(LivingEntity.class)
public class LivingEntityMixin {
	
	// Using a window item doesn't cause any vibrations
	@WrapWithCondition(method = {"startUsingItem", "stopUsingItem"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;gameEvent(Lnet/minecraft/core/Holder;)V"))
	private boolean stopWindowItemVibrations(LivingEntity entity, Holder<GameEvent> event) {
		return !(entity.getUseItem().getItem() instanceof WindowItem);
	}
	
}
