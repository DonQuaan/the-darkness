package dqraid.mixin;

import dqchung.Guc;
import dqraid.Chan;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Quái raid chỉ nhắm người chơi (và golem, thú đang đánh nó). Đêm trăng máu mod ssbm mỗi tick bắt quái nhắm người gần nhất, kể cả người đang gục:
 * bỏ qua thì nó giữ mục tiêu cũ, không thì cả đám đứng ngẩn quanh người gục.
 */
@Mixin(Mob.class)
abstract class NhamMixin {
	@Inject(method = "setTarget", at = @At("HEAD"), cancellable = true)
	private void dqraid$nham(LivingEntity muc, CallbackInfo c) {
		if (muc != null && ((Mob) (Object) this).entityTags().contains("dqraid")
			&& (!Chan.duocNham(muc) || muc instanceof ServerPlayer p && Guc.dangGuc(p))) c.cancel();
	}
}
