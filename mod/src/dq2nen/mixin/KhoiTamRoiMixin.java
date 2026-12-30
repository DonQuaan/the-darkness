package dq2nen.mixin;

import dq2nen.KhoiTam;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Hai việc của khối tạm. Khối bên cạnh đổi thì nó không thành khối khác (bột bê tông gặp nước), chỉ được đổi hướng nối. Đường nào tự xoá khối rồi mới nhả đồ,
 * không qua Level.destroyBlock, thì cũng không có món nào rơi ra. require = 0: game đổi hàm thì chỉ mất lớp chặn này.
 */
@Mixin(Block.class)
abstract class KhoiTamRoiMixin {
	@Inject(method = "updateOrDestroy(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;II)V",
		require = 0, at = @At("HEAD"), cancellable = true)
	private static void dq2$khongHoa(BlockState cu, BlockState moi, LevelAccessor w, BlockPos o, int co, int sau, CallbackInfo c) {
		if (cu.getBlock() != moi.getBlock() && KhoiTam.giu(w, o, cu)) c.cancel();
	}

	/** Mọi bản dropResources đều đổ về bản này. */
	@Inject(method = "dropResources(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemStack;)V",
		require = 0, at = @At("HEAD"), cancellable = true)
	private static void dq2$khongRoi(BlockState k, Level w, BlockPos o, BlockEntity be, Entity ai, ItemStack mon, CallbackInfo c) {
		if (KhoiTam.giu(w, o, k)) c.cancel();
	}

	/** Búa đốn cây, cúp đào vỉa, đũa xây hỏi danh sách món trước rồi tự phát, không đợi xem khối có vỡ thật không. Bên hỏi có thể thêm bớt vào danh sách nên trả bản sửa được. */
	@Inject(method = "getDrops(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemInstance;)Ljava/util/List;",
		require = 0, at = @At("HEAD"), cancellable = true)
	private static void dq2$khongCoMon(BlockState k, ServerLevel w, BlockPos o, BlockEntity be, Entity ai, ItemInstance mon, CallbackInfoReturnable<List<ItemStack>> c) {
		if (KhoiTam.giu(w, o, k)) c.setReturnValue(new ArrayList<>());
	}
}
