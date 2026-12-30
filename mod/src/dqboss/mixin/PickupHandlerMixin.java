package dqboss.mixin;

import dqboss.KhongBat;
import java.util.function.Function;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Carry On (ngồi, tay không, bấm chuột phải) không bế con trong {@link KhongBat}. */
@Pseudo
@Mixin(targets = "tschipp.carryon.common.carry.PickupHandler")
abstract class PickupHandlerMixin {
	@Inject(method = "tryPickupEntity", at = @At("HEAD"), cancellable = true, require = 0)
	private static void dqboss$khongBe(ServerPlayer ai, Entity m, Function<Entity, Boolean> hoi, CallbackInfoReturnable<Boolean> c) {
		if (KhongBat.la(m)) c.setReturnValue(false);
	}
}
