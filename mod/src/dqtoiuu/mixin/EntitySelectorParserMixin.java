package dqtoiuu.mixin;

import dqtoiuu.CoThe;
import java.util.List;
import net.minecraft.commands.arguments.selector.EntitySelector;
import net.minecraft.commands.arguments.selector.EntitySelectorParser;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntitySelectorParser.class)
abstract class EntitySelectorParserMixin implements CoThe {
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

	@Inject(method = "getSelector", at = @At("RETURN"))
	private void dqtoiuu$chep(CallbackInfoReturnable<EntitySelector> cir) {
		if (!dqtoiuu$the.isEmpty()) ((CoThe) cir.getReturnValue()).dqtoiuu$datThe(List.copyOf(dqtoiuu$the));
	}
}
