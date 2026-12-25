package dqmay.mixin;

import dqchung.CongTac;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Công tắc "g5.veinminer" cho mod đào mạch: tắt thì khối vỡ như thường, một ra một. Mod không có nút tắt nạp nóng nên chặn ở đây. */
@Pseudo
@Mixin(targets = "de.miraculixx.veinminer.event.VeinMinerEvent")
abstract class VeinMinerMixin {
	/** true = cứ đào như game gốc; đây là chỗ duy nhất mod đó bắt đầu đào cả mạch. */
	@Inject(method = "onBlockBreakBefore", at = @At("HEAD"), cancellable = true)
	private void dqmay$congTac(Level w, Player p, BlockPos o, BlockState s, CallbackInfoReturnable<Boolean> c) {
		if (!CongTac.bat("g5.veinminer")) c.setReturnValue(true);
	}
}
