package dqquai.mixin;

import dqquai.XacSong;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "net.petemc.zombifiedplayer.entity.ZombifiedPlayerEntity")
abstract class ZombifiedPlayerMixin extends Zombie {
	private ZombifiedPlayerMixin(Level level) {
		super(level);
	}

	@Inject(method = "spawnZombifiedPlayer(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/damagesource/DamageSource;)Lnet/petemc/zombifiedplayer/entity/ZombifiedPlayerEntity;", at = @At("RETURN"))
	private static void dqquai$macDoSao(Player player, DamageSource source, CallbackInfoReturnable<?> cir) {
		if (cir.getReturnValue() instanceof Mob z) XacSong.sinhRa(z, player);
	}

	@Inject(method = "dropEquipment", at = @At("HEAD"))
	private void dqquai$coiDoSao(ServerLevel level, CallbackInfo ci) {
		XacSong.coiDoSao(this);
	}

	/** Vũ khí sao chỉ để nhìn: đánh như tay không, nên hiệu ứng riêng của vũ khí mod (sét, lửa...) không nổ ra từ tay nó. */
	@Override
	public ItemStack getWeaponItem() {
		return XacSong.la(this) ? ItemStack.EMPTY : super.getWeaponItem();
	}
}
