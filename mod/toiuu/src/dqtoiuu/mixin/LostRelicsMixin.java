package dqtoiuu.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dqchung.CongTac;
import dqtoiuu.NhoBua;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Lost Relics: mỗi lần quái thây ma xét có được nhắm một người không, mod lục hết ô phụ kiện của người đó tìm bùa bị nguyền.
 * Vài trăm quái hỏi cùng một người trong một tick: lục một lần rồi nhớ tới hết tick. Đeo hay tháo bùa có tác dụng chậm nhất một tick.
 */
@Mixin(targets = "moriyashiine.lostrelics.common.event.CursedAmuletEvent$UndeadNeutrality", remap = false)
abstract class LostRelicsMixin {
	@WrapOperation(method = "preventsTargeting", at = @At(value = "INVOKE", target = "Lmoriyashiine/lostrelics/common/util/LostRelicsUtil;hasRelic(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/Item;)Z"))
	private boolean dqtoiuu$nho(LivingEntity e, Item bua, Operation<Boolean> goc) {
		if (!CongTac.bat("toiuu")) return goc.call(e, bua);
		NhoBua n = (NhoBua) e;
		long nay = e.level().getGameTime();
		if (n.dqtoiuu$buaTick() != nay) n.dqtoiuu$datBua(nay, goc.call(e, bua));
		return n.dqtoiuu$coBua();
	}
}
