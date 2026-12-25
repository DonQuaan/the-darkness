package dqtoiuu.mixin;

import de.maucon.mauconframework.command.CommandBus;
import de.maucon.mauconframework.command.CommandHandlerData;
import de.maucon.mauconframework.command.cancellable.Cancellable;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Bản gốc lọc và sắp xếp lại toàn bộ danh sách hàm xử lý ở mỗi lần phát sự kiện. Ở đây nhớ danh sách theo loại sự kiện, đăng ký thêm thì làm lại. */
@Mixin(value = CommandBus.class, remap = false)
abstract class CommandBusMixin {
	@Shadow
	@Final
	private static List<CommandHandlerData<?>> handlers;

	@Shadow
	protected abstract void invokeCommandHandlers(List<CommandHandlerData<?>> ds, Object lenh);

	@Shadow
	protected abstract void invokeCancellableCommandHandlers(Cancellable lenh, List<CommandHandlerData<?>> ds);

	@Unique
	private static final Map<Class<?>, List<CommandHandlerData<?>>> dqtoiuu$nho = new ConcurrentHashMap<>();

	@Inject(method = "register", at = @At("TAIL"))
	private void dqtoiuu$quen(CallbackInfo ci) {
		dqtoiuu$nho.clear();
	}

	@Inject(method = "dispatch", at = @At("HEAD"), cancellable = true)
	private void dqtoiuu$phat(Object lenh, CallbackInfoReturnable<Object> cir) {
		List<CommandHandlerData<?>> ds = dqtoiuu$nho.get(lenh.getClass());
		if (ds == null) {
			ds = List.copyOf(handlers.stream().filter(h -> h.getCommandType().isAssignableFrom(lenh.getClass()))
				.sorted(Comparator.comparingInt(h -> h.getPriority())).toList());
			dqtoiuu$nho.put(lenh.getClass(), ds);
		}
		if (!ds.isEmpty()) {
			if (lenh instanceof Cancellable c) invokeCancellableCommandHandlers(c, ds);
			else invokeCommandHandlers(ds, lenh);
		}
		cir.setReturnValue(lenh);
	}
}
