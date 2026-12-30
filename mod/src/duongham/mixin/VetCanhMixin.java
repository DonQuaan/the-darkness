package duongham.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

/**
 * Elytra Trails 1.6.11 hỏi containsKey rồi get ngay sau; nhóm vệt biến mất giữa hai câu ấy (ngay sau khi hạ boss) thì client crash
 * NullPointerException lúc vẽ. Nhóm không còn thì coi như không có vệt nào.
 */
@Pseudo
@Mixin(targets = "dbrighthd.elytratrails.rendering.TrailManager", remap = false)
abstract class VetCanhMixin {
	@WrapOperation(method = "isActiveTrail", require = 0,
		at = @At(value = "INVOKE", target = "Ldbrighthd/elytratrails/rendering/EntityTrailGroup;trails()Ljava/util/List;"))
	private List<?> dq$nhomDaMat(@Coerce Object nhom, Operation<List<?>> goc) {
		return nhom == null ? List.of() : goc.call(nhom);
	}
}
