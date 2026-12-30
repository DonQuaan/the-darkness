package dq2nen.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Số của đòn mạnh nhất trong khung bất tử; GayDon trả lại nó sau mỗi đòn chiêu. MCEndgame dùng chung trường này. */
@Mixin(LivingEntity.class)
public interface LivingEntity2Accessor {
	@Accessor("lastHurt")
	float dq2$lastHurt();

	@Accessor("lastHurt")
	void dq2$lastHurt(float v);
}
