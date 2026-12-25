package dqtoiuu.mixin;

import dqtoiuu.ChiMuc;
import dqtoiuu.CoThe;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.commands.arguments.selector.EntitySelector;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntitySelector.class)
abstract class EntitySelectorMixin implements CoThe {
	@Unique
	private List<String> dqtoiuu$the = List.of();

	@Override
	public List<String> dqtoiuu$the() {
		return dqtoiuu$the;
	}

	@Override
	public void dqtoiuu$datThe(List<String> ds) {
		dqtoiuu$the = ds;
	}

	@Inject(method = "addEntities", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;getEntities(Lnet/minecraft/world/level/entity/EntityTypeTest;Ljava/util/function/Predicate;Ljava/util/List;I)V"))
	private void dqtoiuu$baoThe(List<Entity> ra, ServerLevel l, AABB hop, Predicate<Entity> loc, CallbackInfo ci) {
		if (!dqtoiuu$the.isEmpty()) ChiMuc.canThe(dqtoiuu$the);
	}
}
