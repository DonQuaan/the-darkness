package duongham.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Relics and Artifacts 1.0.6 bỏ quên một model thử nặng 409 MB, không hình, không gì trỏ tới. Game đọc mọi tệp trong models/
 * nên riêng nó giữ hơn 2 GB bộ nhớ suốt lúc nạp (đo 24/12/2026). Bỏ đúng tệp đó khỏi danh sách đọc.
 */
@Mixin(ModelManager.class)
abstract class ModelManagerMixin {
	@Unique private static final Identifier duongham$thua = Identifier.fromNamespaceAndPath("relics_artifacts", "models/custom/torus_185x52x185.json");

	// require = 0: hàm đổi tên thì chỉ mất phần đỡ tốn bộ nhớ, game vẫn chạy
	@ModifyReturnValue(method = "lambda$loadBlockModels$0", at = @At("RETURN"), require = 0)
	private static Map<Identifier, Resource> duongham$boModelThua(Map<Identifier, Resource> goc) {
		if (!goc.containsKey(duongham$thua)) return goc;
		Map<Identifier, Resource> m = new LinkedHashMap<>(goc);
		m.remove(duongham$thua);
		LoggerFactory.getLogger("duongham").info("bo qua model thua {}, con {} model", duongham$thua, m.size());
		return m;
	}
}
