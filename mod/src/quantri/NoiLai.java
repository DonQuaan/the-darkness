package quantri;

import net.fabricmc.fabric.api.networking.v1.FriendlyByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerLoginConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerLoginNetworking;
import net.minecraft.resources.Identifier;
import quantri.mixin.ServerLoginAccessor;

/**
 * Ai đi qua đường nối lại được thì server chờ họ lâu hơn khi mạng khựng (HanChoMixin, NoiKetMixin): đường của họ sẽ tự nối tiếp.
 * Người khác giữ nguyên hạn của game, vì chờ thêm chỉ làm nhân vật đứng giữa đám quái lâu hơn. Client không có mod trả "không hiểu".
 */
public final class NoiLai {
	/** Hạn trả lời câu hỏi giữ nối và hạn đọc của kết nối nối lại được. */
	public static final long CHO_MS = 60_000;
	public static final int DOC_GIAY = 75;
	private static final Identifier KENH = Identifier.fromNamespaceAndPath("dq", "noilai");

	private NoiLai() {}

	/** Gắn vào Connection. */
	public interface Ket {
		boolean quantri$noiLai();

		void quantri$batNoiLai();
	}

	static void dangKy() {
		ServerLoginConnectionEvents.QUERY_START.register((may, s, gui, cho) -> {
			ServerLoginNetworking.registerReceiver(may, KENH, (sv, m, hieu, tra, cho2, gui2) -> {
				if (hieu && tra.readBoolean()) ((Ket) ((ServerLoginAccessor) m).quantri$noi()).quantri$batNoiLai();
			});
			gui.sendPacket(KENH, FriendlyByteBufs.create());
		});
	}
}
