package dqboss.mixin;

import dqboss.SucBen;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.breeze.Breeze;
import net.minecraft.world.entity.monster.illager.AbstractIllager;
import net.minecraft.world.entity.monster.warden.Warden;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Mọi kiểu tìm mồi (goal, não, cảm biến) đều hỏi canAttack: người vừa hồi sinh thì quái của trận coi như không thấy. Ba loài kia tự viết lại hàm này. */
@Mixin({Mob.class, Breeze.class, AbstractIllager.class, Warden.class})
abstract class ChuaNguoiMixin {
	@Inject(method = "canAttack(Lnet/minecraft/world/entity/LivingEntity;)Z", at = @At("HEAD"), cancellable = true, require = 0)
	private void dqboss$chua(LivingEntity muc, CallbackInfoReturnable<Boolean> c) {
		if (SucBen.phaiChua((LivingEntity) (Object) this, muc)) c.setReturnValue(false);
	}
}
