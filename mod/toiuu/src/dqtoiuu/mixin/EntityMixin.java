package dqtoiuu.mixin;

import dqtoiuu.ChiMuc;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.storage.ValueInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
abstract class EntityMixin implements ChiMuc.Muc {
	@Unique
	private ChiMuc dqtoiuu$chiMuc;
	@Unique
	private long dqtoiuu$stt;
	@Unique
	private Set<String> dqtoiuu$the;

	@Override
	public ChiMuc dqtoiuu$chiMuc() {
		return dqtoiuu$chiMuc;
	}

	@Override
	public void dqtoiuu$vao(ChiMuc c, long stt) {
		dqtoiuu$chiMuc = c;
		dqtoiuu$stt = stt;
	}

	@Override
	public long dqtoiuu$stt() {
		return dqtoiuu$stt;
	}

	@Override
	public Set<String> dqtoiuu$the() {
		if (dqtoiuu$the == null) dqtoiuu$the = new HashSet<>(4);
		return dqtoiuu$the;
	}

	@Inject(method = "addTag", at = @At("RETURN"))
	private void dqtoiuu$themThe(String t, CallbackInfoReturnable<Boolean> cir) {
		if (dqtoiuu$chiMuc != null && cir.getReturnValue()) dqtoiuu$chiMuc.themThe((Entity) (Object) this, t);
	}

	@Inject(method = "removeTag", at = @At("RETURN"))
	private void dqtoiuu$botThe(String t, CallbackInfoReturnable<Boolean> cir) {
		if (dqtoiuu$chiMuc != null && cir.getReturnValue()) dqtoiuu$chiMuc.botThe((Entity) (Object) this, t);
	}

	@Inject(method = "load", at = @At("RETURN"))
	private void dqtoiuu$docLai(ValueInput vao, CallbackInfo ci) {
		if (dqtoiuu$chiMuc != null) dqtoiuu$chiMuc.lamLaiThe((Entity) (Object) this);
	}
}
