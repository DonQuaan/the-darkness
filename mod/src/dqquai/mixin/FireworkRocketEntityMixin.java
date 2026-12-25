package dqquai.mixin;

import dqquai.PhaoHoa;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Chỉ hàm tạo gắn pháo vào sinh vật; pháo bắn từ đất, máy phóng và nỏ dùng hàm tạo khác. */
@Mixin(FireworkRocketEntity.class)
abstract class FireworkRocketEntityMixin {
	@Shadow private int lifetime;

	@Inject(method = "<init>(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/LivingEntity;)V", at = @At("RETURN"))
	private void dqquai$chayLau(Level level, ItemStack stack, LivingEntity gan, CallbackInfo ci) {
		lifetime = PhaoHoa.doiSong(lifetime, gan);
	}
}
