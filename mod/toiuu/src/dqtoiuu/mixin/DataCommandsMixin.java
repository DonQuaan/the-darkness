package dqtoiuu.mixin;

import dqchung.CongTac;
import net.minecraft.commands.arguments.NbtPathArgument;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.commands.data.DataAccessor;
import net.minecraft.server.commands.data.DataCommands;
import net.minecraft.server.commands.data.EntityDataAccessor;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Fighting Styles hỏi "data get entity @s SelectedItemSlot" cho từng người ở mọi tick; bản gốc ghi cả người chơi (túi đồ, phụ kiện, sổ công thức)
 * ra NBT chỉ để lấy một số. Trả thẳng số đó, cùng kiểu và cùng giá trị.
 */
@Mixin(DataCommands.class)
abstract class DataCommandsMixin {
	@Inject(method = "getSingleTag", at = @At("HEAD"), cancellable = true)
	private static void dqtoiuu$oDangCam(NbtPathArgument.NbtPath duong, DataAccessor noi, CallbackInfoReturnable<Tag> cir) {
		if (noi instanceof EntityDataAccessor && duong.asString().equals("SelectedItemSlot") && ((EntityDataAccessorMixin) noi).dqtoiuu$ai() instanceof Player p && CongTac.bat("toiuu"))
			cir.setReturnValue(IntTag.valueOf(p.getInventory().getSelectedSlot()));
	}
}
