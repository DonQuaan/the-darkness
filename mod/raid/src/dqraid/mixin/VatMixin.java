package dqraid.mixin;

import dqraid.Chan;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.BlockAttachedEntity;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Giá treo đồ, khung tranh, tranh, thuyền, xe, pha lê: quái raid không phá được. */
@Mixin({ArmorStand.class, ItemFrame.class, BlockAttachedEntity.class, VehicleEntity.class, EndCrystal.class})
abstract class VatMixin {
	@Inject(method = "hurtServer", at = @At("HEAD"), cancellable = true)
	private void dqraid$giuVat(ServerLevel w, DamageSource s, float st, CallbackInfoReturnable<Boolean> c) {
		if (!Chan.duocDanh((Entity) (Object) this, s)) c.setReturnValue(false);
	}
}
