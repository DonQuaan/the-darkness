package dqboss.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Runeforged gắn cấp cho mọi quái thù địch vừa vào thế giới: thêm sức đánh, cứ 25 cấp thêm máu và giáp, đổ đầy máu, đặt lại tỷ lệ rơi vũ khí.
 * Boss dữ liệu cùng lính của nó đã có số riêng trong tệp nên bỏ qua. Boss gốc và lính của chúng không mang thẻ này, vẫn nhận cấp như cũ.
 */
@Pseudo
@Mixin(targets = "com.ultimatearpg.monster.ArpgMonsterService")
abstract class RuneforgedCapMixin {
	/** Chuỗi của Tran.THE_KHONG_CAP. */
	@Unique
	private static boolean dqboss$khongCap(LivingEntity e) {
		return e != null && e.entityTags().contains("dq2.khongcap");
	}

	@Inject(method = "applyLevelScaling", at = @At("HEAD"), cancellable = true, require = 0)
	private static void dqboss$khongGanCap(LivingEntity e, int cap, boolean moi, CallbackInfo c) {
		if (dqboss$khongCap(e)) c.cancel();
	}

	@Inject(method = "refreshMainhandWeaponDropChance", at = @At("HEAD"), cancellable = true, require = 0)
	private static void dqboss$khongRoiVuKhi(Mob m, CallbackInfo c) {
		if (dqboss$khongCap(m)) c.cancel();
	}

	/** Mũi tên không đọc chỉ số sức đánh, nó hỏi thẳng cấp của con bắn ở đây. */
	@Inject(method = "scaleOutgoingDamageByMonsterLevel", at = @At("HEAD"), cancellable = true, require = 0)
	private static void dqboss$khongNhanTen(LivingEntity e, float st, CallbackInfoReturnable<Float> c) {
		if (dqboss$khongCap(e)) c.setReturnValue(st);
	}
}
