package dqboss.mixin;

import dqboss.DqBoss;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Boss và lính mang hình Zombie không hoá thành loài khác giữa trận khi dính tuyết xốp (chuyện ngâm nước do Tran lo). */
@Mixin(Zombie.class)
abstract class ZombieMixin extends Monster {
	protected ZombieMixin(EntityType<? extends Monster> t, Level l) {
		super(t, l);
	}

	@Inject(method = "convertsWhenFreezing", at = @At("HEAD"), cancellable = true, require = 0)
	private void dqboss$khongDoiLoai(CallbackInfoReturnable<Boolean> c) {
		if (entityTags().contains(DqBoss.THE) || entityTags().contains(DqBoss.LINH)) c.setReturnValue(false);
	}
}
