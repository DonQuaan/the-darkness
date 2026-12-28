package dqlib.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Decoder;
import com.mojang.serialization.DynamicOps;
import dqlib.SuaLoot;
import net.minecraft.resources.ResourceKey;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Game 26.4.1 lặng lẽ bỏ qua khoá kiểu cũ trong bảng rơi của mod khác (server vẫn lên nhưng rơi đồ sai): sửa JSON trong bộ nhớ ngay
 * trước khi game giải mã. Bản đã sửa bị codec từ chối thì SuaLoot.giaiMa giải mã lại bản gốc.
 * Bọc đúng lời gọi Decoder.parse nên chạy sau các mixin sửa JSON khác và sau điều kiện nạp của Fabric.
 * require = 0 và method ghi đủ mô tả: game đổi thì móc chỉ không áp, không làm sập (@Local chỉ được dựng khi đã khớp đúng chữ ký).
 */
@Mixin(targets = "net.minecraft.resources.RegistryLoadTask$PendingRegistration")
abstract class LoadFromResourceMixin {
	@WrapOperation(
		method = "loadFromResource(Lcom/mojang/serialization/Decoder;Lnet/minecraft/resources/RegistryOps;Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/server/packs/resources/Resource;)Lcom/mojang/datafixers/util/Either;",
		at = @At(value = "INVOKE", target = "Lcom/mojang/serialization/Decoder;parse(Lcom/mojang/serialization/DynamicOps;Ljava/lang/Object;)Lcom/mojang/serialization/DataResult;"),
		require = 0)
	private static DataResult<?> dqlib$suaLoot(Decoder<?> ma, DynamicOps<?> ops, Object json, Operation<DataResult<?>> goc,
			@Local(argsOnly = true) ResourceKey<?> khoa) {
		return SuaLoot.giaiMa(khoa, goc, ma, ops, json);
	}
}
