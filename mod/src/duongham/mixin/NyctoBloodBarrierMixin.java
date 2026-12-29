package duongham.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Nycto rải hạt khiên máu bằng nguồn ngẫu nhiên của chính thực thể; nguồn đó có lúc đang được luồng khác dùng, client tự ngắt
 * ("Accessing LegacyRandomSource from multiple threads"). Cả vị trí lẫn vận tốc hạt lấy từ một nguồn riêng chỉ luồng render dùng, công thức giữ nguyên.
 */
@Pseudo
@Mixin(targets = "moriyashiine.nycto.client.payload.AddBloodBarrierParticlesPayload$Receiver", remap = false)
abstract class NyctoBloodBarrierMixin {
	@Unique
	private static final RandomSource dq$ngauNhien = RandomSource.createThreadLocalInstance();

	@Unique
	private static final String dq$NHAN = "receive(Lmoriyashiine/nycto/client/payload/AddBloodBarrierParticlesPayload;Lnet/fabricmc/fabric/api/client/networking/v1/ClientPlayNetworking$Context;)V";

	@WrapOperation(method = dq$NHAN, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;getRandom()Lnet/minecraft/util/RandomSource;"))
	private RandomSource dq$vanToc(LivingEntity e, Operation<RandomSource> goc) {
		return dq$ngauNhien;
	}

	// getRandomX/getRandomZ cũng rút số từ nguồn của thực thể
	@WrapOperation(method = dq$NHAN, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;getRandomX(D)D"))
	private double dq$viTriX(LivingEntity e, double tiLe, Operation<Double> goc) {
		return e.getX((2.0 * dq$ngauNhien.nextDouble() - 1.0) * tiLe);
	}

	@WrapOperation(method = dq$NHAN, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;getRandomZ(D)D"))
	private double dq$viTriZ(LivingEntity e, double tiLe, Operation<Double> goc) {
		return e.getZ((2.0 * dq$ngauNhien.nextDouble() - 1.0) * tiLe);
	}
}
