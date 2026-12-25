package dqtoiuu.mixin;

import dqtoiuu.ChiMuc;
import net.minecraft.util.AbortableIterationConsumer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.entity.EntityAccess;
import net.minecraft.world.level.entity.EntityLookup;
import net.minecraft.world.level.entity.EntityTypeTest;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityLookup.class)
abstract class EntityLookupMixin<T extends EntityAccess> {
	@Unique
	private final ChiMuc dqtoiuu$chiMuc = new ChiMuc();

	@Inject(method = "add", at = @At(value = "INVOKE", target = "Lit/unimi/dsi/fastutil/ints/Int2ObjectMap;put(ILjava/lang/Object;)Ljava/lang/Object;"))
	private void dqtoiuu$them(T e, CallbackInfo ci) {
		if (e instanceof Entity x) dqtoiuu$chiMuc.them(x);
	}

	@Inject(method = "remove", at = @At("HEAD"))
	private void dqtoiuu$bot(T e, CallbackInfo ci) {
		if (e instanceof Entity x) dqtoiuu$chiMuc.bot(x);
	}

	@Inject(method = "getEntities", at = @At("HEAD"), cancellable = true)
	@SuppressWarnings("unchecked")
	private <U extends T> void dqtoiuu$timNhanh(EntityTypeTest<T, U> kieu, AbortableIterationConsumer<U> nhan, CallbackInfo ci) {
		var the = ChiMuc.layThe();
		EntityType<?> loai = (Object) kieu instanceof EntityType<?> l ? l : null;
		if (loai == null && the == null) return;
		Entity[] ds = dqtoiuu$chiMuc.ungVien(loai, the);
		if (ds == null) return;
		for (Entity e : ds) {
			U u = kieu.tryCast((T) (Object) e);
			if (u != null && nhan.accept(u).shouldAbort()) break;
		}
		ci.cancel();
	}
}
