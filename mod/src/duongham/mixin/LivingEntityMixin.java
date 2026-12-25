package duongham.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import duongham.Bay;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Lực cản và luồng khí khi lượn; chỉ áp cho chính người chơi trên máy này. */
@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
	@ModifyReturnValue(method = "updateFallFlyingMovement", at = @At("RETURN"))
	private Vec3 duongham$glide(Vec3 moi, Vec3 cu) {
		return (Object) this instanceof LocalPlayer p ? Bay.dongLuc(p, cu, moi) : moi;
	}
}
