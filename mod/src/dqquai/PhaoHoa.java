package dqquai;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/** Pháo hoa đẩy người đang bay Elytra cháy lâu hơn. Client chỉ đẩy tới khi server báo pháo tắt nên không cần mod phía client. */
public final class PhaoHoa {
	private PhaoHoa() {}

	public static int doiSong(int goc, LivingEntity gan) {
		return gan instanceof Player && gan.isFallFlying() ? (int) Math.round(goc * CauHinh.phaoHoa) : goc;
	}
}
