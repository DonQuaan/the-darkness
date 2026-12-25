package duongham.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import duongham.Bay;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Nghiêng camera và nở góc nhìn khi bay. */
@Mixin(Camera.class)
abstract class CameraMixin {
	@Shadow @Final private static Vector3fc FORWARDS;
	@Shadow @Final private static Vector3fc UP;
	@Shadow @Final private static Vector3fc LEFT;
	@Shadow @Final private Vector3f forwards;
	@Shadow @Final private Vector3f up;
	@Shadow @Final private Vector3f left;
	@Shadow @Final private Quaternionf rotation;

	@Inject(method = "update", at = @At("HEAD"))
	private void duongham$frame(DeltaTracker delta, CallbackInfo ci) {
		Bay.khungHinh();
	}

	@Inject(method = "setRotation", at = @At("TAIL"))
	private void duongham$roll(float yRot, float xRot, CallbackInfo ci) {
		float n = Bay.nghieng();
		if (n == 0) return;
		// nhìn từ phía trước thì hình ngược lại
		if (Minecraft.getInstance().options.getCameraType().isMirrored()) n = -n;
		rotation.rotateZ((float) Math.toRadians(-n));
		FORWARDS.rotate(rotation, forwards);
		UP.rotate(rotation, up);
		LEFT.rotate(rotation, left);
	}

	@ModifyReturnValue(method = "calculateFov", at = @At("RETURN"))
	private float duongham$fov(float fov) {
		return fov * Bay.heSoFov();
	}
}
