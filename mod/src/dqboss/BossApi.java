package dqboss;

import dqchung.CongTac;
import dqchung.Ngay;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.MinecraftServer;
import org.jspecify.annotations.Nullable;

/** Cửa công khai để mod khác (phím G, dự án chung) hỏi về boss. Chỉ đọc; gọi trên luồng game. */
public final class BossApi {
	private BossApi() {}

	/**
	 * nhom: 1 (dễ) tới 4 (khó). giapCan: điểm giáp nên có trước khi rủ nhau đánh. noiGoi: chỗ gọi. vatDan: món cầm tay.
	 * leVat: mọi thứ sẽ mất khi gọi (gồm cả vật dẫn).
	 */
	public record ThongTin(String ma, String ten, int mau, int rgb, int nhom, int giapCan, String noiGoi, String vatDan, String leVat) {}

	/** Lý do nếu trong bán kính r có nhà người chơi, làng hay điểm hồi sinh; null nếu không. Chỉ xem chunk đang nạp. */
	public static @Nullable String ganNha(ServerLevel w, BlockPos pos, int r) {
		return DiaDiem.ganNha(w, pos, r);
	}

	/** Các boss đang bật, xếp từ dễ tới khó. */
	public static List<ThongTin> danhSach() {
		return Arrays.stream(LoaiBoss.values()).filter(l -> CauHinh.cua(l).bat()).map(BossApi::cua).toList();
	}

	/** null nếu không có boss mang mã này. */
	public static @Nullable ThongTin thongTin(String ma) {
		LoaiBoss l = LoaiBoss.theoMa(ma);
		return l == null ? null : cua(l);
	}

	private static ThongTin cua(LoaiBoss l) {
		return new ThongTin(l.ma, l.ten, (int) CauHinh.cua(l).mau(), l.rgb, nhom(l), l.cuoi() ? 19 : 15, l.noi.moTa, SachBoss.tenMon(l.camTay), SachBoss.leVat(l));
	}

	/** Bốn nhóm sức theo thứ tự boss: 1-3, 4-5, 6-8, 9-12. */
	private static int nhom(LoaiBoss l) {
		if (l.laDuLieu()) return l.cuoi() ? 4 : l.mau >= 500 ? 3 : 2;
		int i = l.ordinal();
		return i < 3 ? 1 : i < 5 ? 2 : i < 8 ? 3 : 4;
	}

	/** Con này có thuộc loại đồ bắt, khống chế phải chừa (luật nhãn của KhongBat) không; dùng được cả khi dqboss chưa khởi động. */
	public static boolean khongBat(Entity e) {
		return KhongBat.la(e);
	}

	/** Món huyền thoại của boss mang mã này; rỗng nếu không có mã đó. */
	public static ItemStack monHuyenThoai(String ma, RegistryAccess r) {
		LoaiBoss l = LoaiBoss.theoMa(ma);
		return l == null ? ItemStack.EMPTY : PhanThuong.huyenThoai(l, r);
	}

	/** Người này đã từng hạ boss chưa (chỉ tính boss của mod này). */
	public static boolean daHa(String ma, UUID ai) {
		LoaiBoss l = LoaiBoss.theoMa(ma);
		return l != null && SoTran.daHa(l, ai);
	}

	/** Mọi người đã từng hạ boss này; rỗng nghĩa là cả nhóm chưa ai hạ. */
	public static Set<UUID> daHaBoi(String ma) {
		LoaiBoss l = LoaiBoss.theoMa(ma);
		return l == null ? Set.of() : SoTran.daHaBoi(l);
	}

	/** Còn mấy ngày game nữa người này có quà đủ của boss; 0 = có ngay (hoặc công tắc g10 đang tắt). */
	public static int conNgayQuaDu(String ma, UUID ai, MinecraftServer s) {
		LoaiBoss l = LoaiBoss.theoMa(ma);
		return l == null || !CongTac.bat("g10") ? 0 : SoTran.conNgay(l, ai, Ngay.homNay(s));
	}

	/** Số lượt chọn sách đang đợi; mở màn chọn bằng ManHinh.mo(người, "sach"). */
	public static int soLuotChonSach(UUID ai) {
		return SoTran.chonCua(ai).size();
	}
}
