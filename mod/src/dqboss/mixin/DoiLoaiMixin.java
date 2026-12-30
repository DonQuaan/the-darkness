package dqboss.mixin;

import dqboss.GiuThan;
import net.minecraft.world.entity.ConversionParams;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Cửa chung của mọi lần đổi loài: skeleton trong tuyết xốp thành stray, zombie ngâm nước thành drowned, piglin và hoglin ngoài Nether hoá xác,
 * sét đánh lợn hay dân làng. Đổi là con cũ bị xoá, trận mất boss. Trả null như khi game không tạo được con mới.
 */
@Mixin(Mob.class)
abstract class DoiLoaiMixin {
	@Inject(method = "convertTo(Lnet/minecraft/world/entity/EntityType;Lnet/minecraft/world/entity/ConversionParams;Lnet/minecraft/world/entity/EntitySpawnReason;Lnet/minecraft/world/entity/ConversionParams$AfterConversion;)Lnet/minecraft/world/entity/Mob;", at = @At("HEAD"), cancellable = true, require = 0)
	private <T extends Mob> void dqboss$khongDoiLoai(EntityType<T> loai, ConversionParams p, EntitySpawnReason ly, ConversionParams.AfterConversion<T> sau, CallbackInfoReturnable<T> c) {
		if (GiuThan.khongDoiLoai((Mob) (Object) this)) c.setReturnValue(null);
	}
}
