package dqchung.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dqchung.DoNem;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Arcana Novum: Charm of Magnetism đang bật trong túi không kéo lại đồ chủ nó vừa ném, xem DoNem. Hàm này chỉ nhận tâm hút (mắt người mang bùa, hoặc bia đá
 * Geomantic Stele), nên nhận ra chủ bằng chỗ ấy; bùa đặt ở bia đá vẫn hút mọi thứ. Bấm dùng bùa để kéo đồ về là chủ ý, không đụng tới. require = 0 như MagnetCoreMixin.
 */
@Pseudo
@Mixin(targets = "net.borisshoes.arcananovum.items.charms.MagnetismCharm")
abstract class BuaNamChamMixin {
	@WrapOperation(method = "passiveSuck", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;getEntities(Lnet/minecraft/world/level/entity/EntityTypeTest;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
	private List<ItemEntity> dqchung$boDoNem(ServerLevel w, EntityTypeTest<Entity, ItemEntity> loai, AABB o, Predicate<? super ItemEntity> chon, Operation<List<ItemEntity>> goc, @Local(argsOnly = true) Vec3 tam) {
		return goc.call(w, loai, o, DoNem.botTai(chon, tam));
	}
}
