package quantri.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dqchung.CongTac;
import java.util.Map;
import java.util.Set;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementNode;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.advancements.AdvancementTree;
import net.minecraft.resources.Identifier;
import net.minecraft.server.PlayerAdvancements;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Màn hình L chỉ còn cây Hành trình DQ (cả các nút chinhmod đã gộp vào). Chỉ chặn phần GỬI cho client:
 * cây của Minecraft và của mod vẫn chạy ngầm, vẫn lưu tiến độ, vẫn trao thưởng. Công tắc g11.loc tắt thì gửi đủ như cũ.
 */
@Mixin(PlayerAdvancements.class)
abstract class CayTienDoMixin {
	@Unique private static final Identifier quantri$GOC = Identifier.fromNamespaceAndPath("dqhd", "root");
	@Shadow private AdvancementTree tree;
	@Shadow @Final private Map<AdvancementHolder, AdvancementProgress> progress;
	@Shadow @Final private Set<AdvancementHolder> visible;
	@Shadow @Final private Set<AdvancementHolder> progressChanged;
	@Shadow @Final private Set<AdvancementNode> rootsToUpdate;
	@Shadow private boolean isFirstPacket;
	@Unique private boolean quantri$dangLoc;

	@Inject(method = "flushDirty", at = @At("HEAD"))
	private void quantri$doiCongTac(ServerPlayer p, boolean hienToast, CallbackInfo ci) {
		// thiếu datapack hướng dẫn thì không lọc, kẻo màn hình L trống trơn
		boolean loc = CongTac.bat("g11.loc") && tree.get(quantri$GOC) != null;
		if (loc == quantri$dangLoc) return;
		quantri$dangLoc = loc;
		// vừa đổi: gửi lại từ đầu, client xoá cây cũ nên không hiện lại hàng loạt thông báo
		isFirstPacket = true;
		visible.clear();
		progressChanged.addAll(progress.keySet());
		tree.roots().forEach(rootsToUpdate::add);
	}

	@WrapOperation(method = "flushDirty", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/server/PlayerAdvancements;updateTreeVisibility(Lnet/minecraft/advancements/AdvancementNode;Ljava/util/Set;Ljava/util/Set;)V"))
	private void quantri$chiCayDQ(PlayerAdvancements tienDo, AdvancementNode goc, Set<AdvancementNode> them, Set<Identifier> bot, Operation<Void> cu) {
		if (!quantri$dangLoc || goc.root().holder().id().equals(quantri$GOC)) cu.call(tienDo, goc, them, bot);
	}
}
