package dqboss.mixin;

import dqboss.DqBoss;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Enderman thường miễn nhiễm tên và dịch chuyển khi trúng. Boss mang hình Enderman thì phải ăn tên như mọi con khác. */
@Mixin(Enderman.class)
abstract class EndermanMixin extends Monster {
	protected EndermanMixin(EntityType<? extends Monster> t, Level l) {
		super(t, l);
	}

	@Inject(method = "hurtServer", at = @At("HEAD"), cancellable = true, require = 0)
	private void dqboss$trungTen(ServerLevel w, DamageSource nguon, float st, CallbackInfoReturnable<Boolean> c) {
		if (entityTags().contains(DqBoss.THE) || entityTags().contains(DqBoss.LINH)) c.setReturnValue(super.hurtServer(w, nguon, st));
	}
}
