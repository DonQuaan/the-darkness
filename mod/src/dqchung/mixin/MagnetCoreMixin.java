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
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Relics and Artifacts: Magnet Core trong túi không kéo lại đồ chủ nó vừa ném, xem DoNem. require = 0: mod kia đổi hàm thì chỉ mất bản sửa (dqchung-tukiem sẽ báo), game không văng. */
@Pseudo
@Mixin(targets = "net.xsoras.relicsartifacts.item.MagnetCoreItem")
abstract class MagnetCoreMixin {
	@WrapOperation(method = "onPlayerTick", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
	private static List<ItemEntity> dqchung$boDoNem(Level w, Class<ItemEntity> loai, AABB o, Predicate<? super ItemEntity> chon, Operation<List<ItemEntity>> goc, @Local(argsOnly = true) Player p) {
		return goc.call(w, loai, o, DoNem.bot(chon, p));
	}
}
