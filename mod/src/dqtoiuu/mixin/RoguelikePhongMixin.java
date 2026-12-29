package dqtoiuu.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dqchung.CongTac;
import dqtoiuu.DqToiUu;
import java.util.stream.Stream;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Roguelike Dungeons xây tới 50 phòng trong một nhịp ngay khi người chơi lại gần đất mới: đo được cú khựng 170 tới 400 ms.
 * Vẫn đúng các phòng ấy, đúng thứ tự ấy, nhưng xây quá 5 ms thì để phần còn lại cho nhịp sau (mod tự hỏi lại mỗi nhịp tới khi hết phòng).
 */
@Pseudo
@Mixin(targets = "com.greymerk.roguelike.events.WorldTickGenerateRooms")
abstract class RoguelikePhongMixin {
	@WrapOperation(method = "onStartTick", at = @At(value = "INVOKE", target = "Ljava/util/stream/Stream;limit(J)Ljava/util/stream/Stream;"))
	private Stream<?> dqtoiuu$vuaSuc(Stream<?> phong, long toiDa, Operation<Stream<?>> goc) {
		Stream<?> s = goc.call(phong, toiDa);
		return CongTac.bat("toiuu.phong") ? DqToiUu.trongHan(s, 5_000_000) : s;
	}
}
