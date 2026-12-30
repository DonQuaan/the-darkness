package dqboss.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dqboss.KhongBat;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Vòng nhốt đặt trong máy phát (dispenser): đường này không đi qua useOnEntity, nên lọc luôn lúc nó tìm con để nhốt. */
@Pseudo
@Mixin(targets = "net.borisshoes.arcananovum.dispenser.ContainmentCircletDispenseBehavior")
abstract class ContainmentCircletDispenseMixin {
	@WrapOperation(method = "execute", require = 0, at = @At(value = "INVOKE",
		target = "Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
	private <T extends Entity> List<T> dqboss$khongNhotQuaiLon(ServerLevel w, Class<T> loai, AABB hop, Predicate<T> loc, Operation<List<T>> goc) {
		Predicate<T> them = m -> loc.test(m) && !KhongBat.la(m);
		return goc.call(w, loai, hop, them);
	}
}
