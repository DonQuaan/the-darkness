package quantri.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.BlockUtil;
import net.minecraft.world.level.portal.PortalForcer;
import org.spongepowered.asm.mixin.Mixin;
import quantri.VungBaoVe;

/** Quái đi qua cổng Nether mà phải dựng cổng mới: dựng đủ khung như thường, không bị vùng bảo vệ chặn nửa chừng. */
@Mixin(PortalForcer.class)
abstract class VungBaoVeCongMixin {
	@WrapMethod(method = "createPortal")
	private Optional<BlockUtil.FoundRectangle> quantri$cong(BlockPos p, Direction.Axis truc, Operation<Optional<BlockUtil.FoundRectangle>> goc) {
		var cu = VungBaoVe.tac(null);
		try {
			return goc.call(p, truc);
		} finally {
			VungBaoVe.xong(cu);
		}
	}
}
