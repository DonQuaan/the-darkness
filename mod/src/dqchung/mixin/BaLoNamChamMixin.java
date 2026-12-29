package dqchung.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dqchung.DoNem;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Traveler's Backpack: nâng cấp nam châm đưa đồ chủ nó ném về chân sau 4 giây. Ba lô đang mang thì bỏ qua đồ tự ném, xem DoNem.
 * Ba lô đặt dưới đất hút quanh khối của nó: ném đồ vào đó là có ý, giữ nguyên.
 * require = 0: mod kia đổi hàm thì chỉ mất bản sửa (dqchung-tukiem sẽ báo), game không văng.
 */
@Pseudo
@Mixin(targets = "com.tiviacz.travelersbackpack.inventory.upgrades.magnet.MagnetUpgrade")
abstract class BaLoNamChamMixin {
	@WrapOperation(method = "teleportNearbyItems", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;getEntities(Lnet/minecraft/world/level/entity/EntityTypeTest;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
	private List<ItemEntity> dqchung$boDoNem(Level w, EntityTypeTest<?, ?> loai, AABB o, Predicate<? super ItemEntity> chon, Operation<List<ItemEntity>> goc, @Local(argsOnly = true) Vec3 tam, @Local(argsOnly = true) Player p) {
		return goc.call(w, loai, o, p != null && tam.equals(p.position()) ? DoNem.bot(chon, p) : chon);
	}
}
