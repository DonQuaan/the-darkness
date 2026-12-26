package dqboss.mixin;

import dqboss.DqBoss;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Bộ nhớ thói quen: máu lúc bắt đầu dùng món, báo cho boss khi người chơi uống hoặc ăn xong. */
@Mixin(LivingEntity.class)
abstract class UongMixin {
	@Unique
	private float dqboss$mauDau;

	@Inject(method = "startUsingItem", at = @At("HEAD"))
	private void dqboss$batDauDung(InteractionHand tay, CallbackInfo c) {
		LivingEntity e = (LivingEntity) (Object) this;
		if (e instanceof ServerPlayer && !e.isUsingItem()) dqboss$mauDau = e.getHealth();
	}

	@Inject(method = "completeUsingItem", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/world/item/ItemStack;finishUsingItem(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/LivingEntity;)Lnet/minecraft/world/item/ItemStack;"))
	private void dqboss$dungXong(CallbackInfo c) {
		if ((Object) this instanceof ServerPlayer p) DqBoss.uongXong(p, p.getUseItem(), dqboss$mauDau);
	}
}
