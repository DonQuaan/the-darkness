package quantri.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Lưu playerdata một người ngay (sau khi chuyển kho đồ). */
@Mixin(PlayerList.class)
public interface PlayerListAccessor {
	@Invoker("save")
	void quantri$luu(ServerPlayer p);
}
