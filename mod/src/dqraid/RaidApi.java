package dqraid;

import dqchung.SuKien.TrangThaiRaid;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Cửa công khai của chuông raid cho mod khác (duan, quantri). Chỉ gọi trên luồng game.
 * Đổi trạng thái thì nghe ở dqchung.SuKien.ngheRaidDoiTrangThai; thắng thì ngheRaidThang.
 */
public final class RaidApi {
	private RaidApi() {}

	/** Chuông đang sáng, đợi người rung. */
	public static boolean chuongSang() {
		return Chuong.hienTai() == TrangThaiRaid.SANG;
	}

	/** Đã rung (hoặc hẹn giờ), đang đếm lùi. */
	public static boolean dangBao() {
		return Chuong.hienTai() == TrangThaiRaid.BAO;
	}

	public static boolean dangDanh() {
		return Chuong.hienTai() == TrangThaiRaid.DANH;
	}

	/** Rung thay cho chuột phải: vẫn phải đứng cạnh chuông, một mình thì gọi hai lần. Lý do từ chối được gửi cho người chơi. */
	public static boolean rung(ServerPlayer p) {
		return Chuong.rung(p);
	}

	/** Đăng ký chuông raid. Được lưu trong sổ raid, không cần đăng ký lại sau mỗi lần bật. */
	public static void datChuong(ServerLevel w, BlockPos o) {
		Chuong.dat(w, o);
	}

	/** Đưa về căn cứ ngay, khi chuông đang sáng (để rung) hoặc trong 2 phút đếm lùi. false = không được. */
	public static boolean toiCanCu(ServerPlayer p) {
		return Chuong.toiCanCu(p, true);
	}

	/** Hàm này được gọi ngay trước khi "Tới căn cứ" đưa người chơi đi, để ghi điểm Quay lại. */
	public static void ngheTruocKhiToiCanCu(Consumer<ServerPlayer> f) {
		Chuong.truocKhiToi.add(f);
	}

	// ---------- Đấu trường (công tắc "g3.dautruong") ----------
	/** Raid mở lúc này có diễn ra trong đấu trường không: công tắc bật và đã dựng xong. */
	public static boolean coDauTruong() {
		return DauTruong.dungDuoc();
	}

	/** Ô mặt sàn ở tâm đấu trường (đứng ở y + 1), null nếu chưa có. Sàn bát giác phẳng, cách tâm tới 26 khối. */
	public static @org.jspecify.annotations.Nullable BlockPos tamDauTruong() {
		return coDauTruong() ? DauTruong.cho.o(0, 0, 0) : null;
	}

	/** Chiều có đấu trường, null nếu chưa có. */
	public static @org.jspecify.annotations.Nullable ServerLevel theGioiDauTruong(net.minecraft.server.MinecraftServer s) {
		return coDauTruong() ? DauTruong.san(s) : null;
	}

	/** Như bấm "Đồng ý tham gia": chỉ nhận khi đang có phiên raid ở đấu trường. Nhớ chỗ cũ, đưa vào sân, chết thì hồi sinh trong sân, hết trận tự về. */
	public static boolean thamGia(ServerPlayer p) {
		return DauTruong.thamGia(p);
	}

	/**
	 * Mod đặt khối tạm trong trận khai cách nhận ra ô ấy (true = đang là khối tạm). Soát nền đấu trường gặp ô như vậy thì từ chối dựng,
	 * để khối tạm không bị chép làm đất đá cũ. Gọi một lần lúc khởi tạo.
	 */
	public static void khaiKhoiTam(BiPredicate<ServerLevel, BlockPos> la) {
		XayDau.KHOI_TAM.add(la);
	}

	/** Cất vào bốn rương chiến lợi phẩm; trả về phần không vừa (hoặc cả danh sách nếu chưa có kho). Các chồng đưa vào bị trừ dần. */
	public static java.util.List<net.minecraft.world.item.ItemStack> catVaoKho(net.minecraft.server.MinecraftServer s, java.util.List<net.minecraft.world.item.ItemStack> ds) {
		return Kho.cat(s, ds);
	}

	/** Quanh chỗ này (96 khối) có đang đánh raid hay đánh boss không. */
	public static boolean coTranGan(ServerLevel w, BlockPos o) {
		Raid.Phien p = Raid.so.phien;
		String chieu = w.dimension().identifier().toString();
		if (p != null && p.gd.equals("DANH") && chieu.equals(p.chieu)
			&& (Math.hypot(o.getX() - p.x, o.getZ() - p.z) <= Raid.TAM_NHA
				|| p.oNha && CauHinh.vung.stream().anyMatch(v -> v.chieu().equals(chieu) && v.cach(o.getX(), o.getZ()) <= Raid.TAM_NHA))) return true;
		return dqboss.RaidApi.coTranGan(w, Vec3.atCenterOf(o)); // trận boss ngoài raid: sổ trận của mod boss
	}
}
