package dqcosu;

import dqchung.CongTac;
import dqchung.Guc;
import dqchung.SoDo;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;
import org.jspecify.annotations.Nullable;

/** Điều kiện, nộp, khoá, công. */
final class Luan {
	record KetQua(boolean dung, int soVe) {}

	private Luan() {}

	/** Đủ (số mẩu - 1) mẩu và chưa luận đúng. Jar không có kịch bản thì không mở. */
	static boolean moDuoc(SoSu.Vu v) {
		if (v.tt == SoSu.TrangThai.LUAN || v.tt == SoSu.TrangThai.XONG) return false;
		KichBan.Bo b = Thuong.boCua.apply(v.ma);
		if (b == null) return false;
		long co = b.mau().stream().filter(m -> v.tim.containsKey(m.ma())).count();
		return co > 0 && co >= b.mau().size() - 1;
	}

	/** Lý do tiếng Việt người này chưa nộp được; null = nộp được. */
	static @Nullable String lyDo(ServerPlayer p, SoSu.Vu v) {
		if (!CongTac.bat("cosu")) return "Cổ Sử đang tắt.";
		if (SoSu.so.ngung) return "Sổ Cổ Sử đang hỏng, hệ đang ngưng.";
		if (Guc.dangGuc(p)) return Guc.CHUA_DUNG;
		if (p.isCreative() || p.isSpectator()) return "Chế độ này không luận được.";
		if (Thuong.boCua.apply(v.ma) == null) return "Trang này thuộc tập chưa mở.";
		if (v.tt == SoSu.TrangThai.LUAN || v.tt == SoSu.TrangThai.XONG) return "Vụ này đã luận xong.";
		if (!moDuoc(v)) return "Chưa đủ mẩu để luận.";
		// người ngoài nộp sai sẽ kéo phần luận của cả nhóm xuống
		if (!v.cong.contains(p.getUUID()) && !boTrong(v)) return "Phải tự tay quét ít nhất một lớp của vụ này mới được luận.";
		if (SoSu.so.phut < v.khoaToi) return "Đang khoá, còn " + (v.khoaToi - SoSu.so.phut) + " phút.";
		return null;
	}

	/** Số ngày thật mọi người có công đều vắng thì vụ mở cho người khác luận. */
	static final int NGAY_VANG = 7;

	/**
	 * Mọi người có công đã nghỉ chơi: mẩu tìm rồi không quét lại được nên không ai khác vào được danh sách, vụ kẹt mãi. Giờ sửa của tệp người chơi là lần
	 * cuối họ thoát hay được tự lưu. Người có công vẫn giữ nguyên phần của mình. Không thấy tệp của ai thì coi như người đó còn chơi.
	 */
	static boolean boTrong(SoSu.Vu v) {
		if (v.cong.isEmpty() || DqCoSu.may == null) return false;
		var dir = DqCoSu.may.getWorldPath(LevelResource.PLAYER_DATA_DIR);
		long han = System.currentTimeMillis() - NGAY_VANG * 86_400_000L;
		for (var u : v.cong) {
			if (DqCoSu.may.getPlayerList().getPlayer(u) != null) return false;
			long luc = dir.resolve(u + ".dat").toFile().lastModified(); // 0 = không có tệp
			if (luc == 0 || luc > han) return false;
		}
		return true;
	}

	/** null = bị từ chối, không tính lượt. */
	static @Nullable KetQua nop(ServerPlayer p, SoSu.Vu v, Map<String, String> traLoi) {
		if (!CongTac.bat("cosu") || lyDo(p, v) != null || v.that.isEmpty() || !traLoi.keySet().equals(v.that.keySet())) return null;
		int dung = 0;
		for (var e : v.that.entrySet()) {
			String chon = traLoi.get(e.getKey());
			var cho = v.luaChon.get(e.getKey());
			if (chon == null || cho == null || !cho.contains(chon)) return null;
			if (chon.equals(e.getValue())) dung++;
		}
		boolean het = dung == v.that.size();
		if (SoDo.dangMo()) SoDo.ghi("cosuluan", p.getUUID(), Map.of("vu", v.ma, "ve", dung, "sai", v.sai));
		if (!het) {
			if (v.cong.contains(p.getUUID())) v.sai++; // người ngoài luận vụ bỏ trống: chỉ bị khoá, không kéo phần của người có công đang vắng
			v.khoaToi = SoSu.so.phut + CauHinh.khoaPhut;
			SoSu.luu();
			return new KetQua(false, dung);
		}
		v.tt = SoSu.TrangThai.LUAN;
		SoSu.so.ten.put(p.getUUID(), p.getGameProfile().name());
		// chốt số người và hệ số sai cho phần luận tại đây
		v.congLuan.clear();
		v.congLuan.addAll(v.cong);
		v.soNguoi = v.congLuan.size();
		v.heSai = Math.max(CauHinh.saiThap, 1 - CauHinh.giamSai * v.sai);
		SoSu.luu();
		DqCoSu.loa.accept(Component.literal(p.getGameProfile().name() + " đã luận đúng vụ «" + Thuong.boCua.apply(v.ma).ten() + "»."));
		Thuong.soatCong(v);
		return new KetQua(true, dung);
	}

	/** Câu báo khi luận sai: chỉ số vế đúng, không lộ vế nào. */
	static String cauSai(SoSu.Vu v, KetQua k) {
		return "Chưa đúng: đúng " + k.soVe() + " trên " + v.that.size() + " vế.";
	}

	static void coCong(SoSu.Vu v, ServerPlayer p) {
		// vụ đã khép thì danh sách có công đóng lại, phần hòm chia theo nó
		if (!CongTac.bat("cosu") || SoSu.so.ngung || v.tt == SoSu.TrangThai.XONG) return;
		if (!v.cong.add(p.getUUID())) return;
		SoSu.so.ten.put(p.getUUID(), p.getGameProfile().name());
		SoSu.luu();
	}

	/** Hom.mo gọi. */
	static void khep(SoSu.Vu v, ServerPlayer p) {
		if (!CongTac.bat("cosu") || SoSu.so.ngung || v.tt != SoSu.TrangThai.LUAN) return;
		coCong(v, p);
		v.tt = SoSu.TrangThai.XONG;
		v.xongPhut = SoSu.so.phut;
		SoSu.luu();
		CoPhap.khaiLai();
		KichBan.Bo b = Thuong.boCua.apply(v.ma);
		DqCoSu.loa.accept(Component.literal("Vụ «" + (b == null ? v.ma : b.ten()) + "» đã khép."));
		Thuong.soatCong(v);
	}
}
