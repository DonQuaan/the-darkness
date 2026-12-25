package dqtoiuu.mixin;

import dqchung.CongTac;
import dqtoiuu.DungHinh;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Đồ rơi nằm yên trên mặt đất: game vốn chỉ cho nó dịch chuyển 1 trong 4 tick, nhưng ba tick kia vẫn xét va chạm, lửa, nước, khối đang đè.
 * Ở đây ba tick đó chỉ đếm tuổi và thời gian chờ nhặt. Bị piston, nổ, nước hay người đụng tới (đổi chỗ, đổi vận tốc) là chạy đủ ngay; khối
 * dưới chân mất hay nước tràn tới thì chậm nhất ba tick sau thấy. Phễu hút đồ và người nhặt đồ không đi qua hàm này.
 */
@Mixin(ItemEntity.class)
abstract class ItemEntityMixin extends Entity implements DungHinh {
	@Shadow
	private int age;
	@Shadow
	private int pickupDelay;
	@Unique
	private Vec3 dqtoiuu$cho;
	@Unique
	private boolean dqtoiuu$yen;
	@Unique
	private long dqtoiuu$lucNhan;

	private ItemEntityMixin(EntityType<?> loai, Level w) {
		super(loai, w);
	}

	@Override
	public long dqtoiuu$luc() {
		return dqtoiuu$lucNhan;
	}

	@Override
	public void dqtoiuu$luc(long luc) {
		dqtoiuu$lucNhan = luc;
	}

	@Inject(method = "tick", at = @At("HEAD"), cancellable = true)
	private void dqtoiuu$nam(CallbackInfo ci) {
		boolean yen = dqtoiuu$yen && dqtoiuu$cho == position() && onGround() && getDeltaMovement().lengthSqr() < 0.01 && getDeltaMovement().horizontalDistanceSqr() < 1.0E-5;
		if (!yen || (tickCount + getId()) % 4 == 0 || tickCount % 40 == 0 || age < 0 || age > 5900 || isOnFire() || isInWater() || isInLava() || isPassenger() || !CongTac.bat("toiuu")) return;
		if (pickupDelay > 0 && pickupDelay != 32767) pickupDelay--;
		age++;
		ci.cancel();
	}

	@Inject(method = "tick", at = @At("TAIL"))
	private void dqtoiuu$nho(CallbackInfo ci) {
		dqtoiuu$yen = onGround() && dqtoiuu$cho == position();
		dqtoiuu$cho = position();
	}
}
