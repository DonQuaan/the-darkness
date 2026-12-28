package dqcosu;

import dqchung.CongTac;
import dqchung.HoSo;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Đối chiếu sổ với hồ sơ rồi trả TT, sách. Sổ giữ danh sách có công, hồ sơ giữ bit đã nhận (cosu.tra.&lt;mã&gt;: 1 luận, 2 hòm, 4 sách);
 * một bên lùi thì bên kia vẫn đủ để không trả hai lần, không mất.
 */
final class Thuong {
	private static final Logger LOG = LoggerFactory.getLogger("dqcosu");
	private static final String TAC_GIA = "Người chép sử";
	/** Tập Một có chừng này vụ; khép đủ thì ai có công từ CONG_TAP vụ nhận cuốn tổng. */
	private static final int VU_TAP = 12, CONG_TAP = 6;

	/** Kịch bản theo mã; bài thử tráo. */
	static Function<String, KichBan.Bo> boCua = KichBan::bo;

	private Thuong() {}

	static void dangKy() {}

	/** Soát ngay những người có công đang online. */
	static void soatCong(SoSu.Vu v) {
		if (DqCoSu.may == null) return;
		for (UUID u : v.cong) {
			ServerPlayer p = DqCoSu.may.getPlayerList().getPlayer(u);
			if (p != null) soat(p);
		}
	}

	/** Trả phần còn thiếu. */
	static void soat(ServerPlayer p) {
		if (!CongTac.bat("cosu") || SoSu.so.ngung) return;
		UUID u = p.getUUID();
		List<SoSu.Vu> ds = SoSu.so.vu.stream().filter(v -> (v.tt == SoSu.TrangThai.LUAN || v.tt == SoSu.TrangThai.XONG) && v.cong.contains(u)).toList();
		// không có công thì không đụng hồ sơ
		if (ds.isEmpty() || HoSo.phut(p) < CauHinh.phutToiThieu) return;
		for (SoSu.Vu v : ds) {
			String khoa = "cosu.tra." + v.ma;
			long bit = HoSo.docSo(p, khoa);
			if ((bit & 1) == 0 && v.congLuan.contains(u)) {
				bit |= 1;
				tra(p, khoa, bit, Math.round(muc(CauHinh.ttLuan, v.soNguoi) * v.heSai), "Luận đúng");
			}
			if (v.tt != SoSu.TrangThai.XONG) continue;
			if ((bit & 2) == 0) {
				bit |= 2;
				tra(p, khoa, bit, muc(CauHinh.ttHom, v.cong.size()), "Mở hòm");
			}
			if ((bit & 4) == 0 && phatSach(p, v)) HoSo.ghiSo(p, khoa, bit | 4);
		}
		tapMot(p);
	}

	private static int muc(int[] bang, int soNguoi) {
		return bang[Math.clamp(soNguoi, 1, bang.length) - 1];
	}

	/** Ghi bit và cộng TT cùng một nhịp. */
	private static void tra(ServerPlayer p, String khoa, long bit, long tt, String viec) {
		HoSo.ghiSo(p, khoa, bit);
		long them = HoSo.congTanTinh(p, tt, "cosu");
		p.sendSystemMessage(Component.literal("Cổ Sử · " + viec + ": +" + them + " Tàn Tinh."));
	}

	/** false = chưa phát (túi đầy, jar chưa có kịch bản, câu hỏng), lần soát sau thử lại. */
	private static boolean phatSach(ServerPlayer p, SoSu.Vu v) {
		KichBan.Bo b = boCua.apply(v.ma);
		if (b == null || !conCho(p)) return false;
		List<String> trang = new ArrayList<>();
		try {
			for (String t : b.sach()) trang.add(KichBan.rap(t, v, null));
		} catch (IllegalStateException e) {
			LOG.error("[CoSu] khong rap duoc sach vu {}", v.ma, e);
			return false;
		}
		return p.getInventory().add(sach(b.ten(), trang));
	}

	private static void tapMot(ServerPlayer p) {
		List<SoSu.Vu> xong = SoSu.so.vu.stream().filter(v -> {
			KichBan.Bo b = v.tt == SoSu.TrangThai.XONG ? boCua.apply(v.ma) : null;
			return b != null && b.tap() == 1;
		}).toList();
		if (xong.size() < VU_TAP || xong.stream().filter(v -> v.cong.contains(p.getUUID())).count() < CONG_TAP) return;
		if (HoSo.docSo(p, "cosu.tra.tap1") != 0 || !conCho(p)) return;
		List<String> trang = new ArrayList<>();
		try {
			for (SoSu.Vu v : xong) trang.add(KichBan.rap(boCua.apply(v.ma).luan(), v, null));
		} catch (IllegalStateException e) {
			LOG.error("[CoSu] khong rap duoc cuon Tap Mot", e);
			return;
		}
		if (p.getInventory().add(sach("Cổ Sử, Tập Một", trang))) HoSo.ghiSo(p, "cosu.tra.tap1", 1);
	}

	/** Cần một ô trống: không để sách rơi ra đất. */
	private static boolean conCho(ServerPlayer p) {
		return p.isAlive() && p.getInventory().getFreeSlot() >= 0;
	}

	private static ItemStack sach(String ten, List<String> trang) {
		ItemStack s = new ItemStack(Items.WRITTEN_BOOK);
		String tua = ten.length() > 32 ? ten.substring(0, 32) : ten;
		List<Filterable<Component>> t = trang.stream().map(x -> Filterable.passThrough((Component) Component.literal(x))).toList();
		s.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough(tua), TAC_GIA, 0, t, true));
		return s;
	}
}
