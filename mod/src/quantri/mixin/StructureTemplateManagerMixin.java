package quantri.mixin;

import java.util.Map;
import java.util.function.Function;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Gốc của lỗi treo khi sinh thế giới: Minecraft nạp mẫu công trình ngay trong computeIfAbsent. Mẫu của bản cũ phải nâng cấp, việc đó chờ luồng khác;
 * trong lúc chờ, luồng này nhận luôn một công trình khác và gọi lại chính bảng này: "Recursive update". Nạp bên ngoài bảng thì không còn lồng nhau.
 */
@Mixin(StructureTemplateManager.class)
abstract class StructureTemplateManagerMixin {
	@Redirect(method = "get", require = 0, at = @At(value = "INVOKE", target = "Ljava/util/Map;computeIfAbsent(Ljava/lang/Object;Ljava/util/function/Function;)Ljava/lang/Object;"))
	private Object quantri$loadOutside(Map<Object, Object> map, Object id, Function<Object, Object> load) {
		Object have = map.get(id);
		if (have != null) return have;
		Object made = load.apply(id);
		Object first = map.putIfAbsent(id, made);
		return first != null ? first : made;
	}
}
