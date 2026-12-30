package dq2coche;

import com.google.gson.*;
import dq2nen.*;
import dq2nen.loi.Json2;
import dqchung.*;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;

/** Uy tín với phe: thợ săn, thợ rèn, học giả. Làm việc thì tăng bậc và mở quầy; thân một phe hơn thì hai phe kia bán đắt hơn. */
public final class CcUyTinVoiPhe implements CoChe {
	@Override
	public void mo(KhungCoChe k) {
		List<JsonObject> phe = Json2.ds(k.o, "phe");
		int[] moc = {k.nguyen("moc1", 40), k.nguyen("moc2", 120), k.nguyen("moc3", 300)};
		double phu = k.so("phu_thu", 0.25);
		int tranDiem = k.nguyen("tran_diem", 30), tranMua = k.nguyen("tran_mua", 6), tranNop = k.nguyen("tran_nop", 3), diemSach = k.nguyen("diem_sach", 10), sach = k.nguyen("sach", 4);
		k.haQuai((p, e, nguon) -> { if (CcXuongGiaCongTheoGio.laDich(e)) cong(k, p, "san", "Thợ săn", tranDiem, moc); });
		k.phaKhoi((p, o, cu) -> { if (CcXuongGiaCongTheoGio.daoQuang(p, cu)) cong(k, p, "ren", "Thợ rèn", tranDiem, moc); });
		k.trang("minecraft:emerald", (p, man) -> {
			man.them(Khoi.dong("Ba phe trả công bằng uy tín, quầy mở dần theo bậc. Phe khác hơn phe này bao nhiêu bậc thì quầy này thu thêm " + Math.round(phu * 100) + "% cho mỗi bậc."));
			man.them(Khoi.dong("Mỗi giờ chơi: thợ săn, thợ rèn tính tối đa " + tranDiem + " điểm mỗi phe, học giả nhận sách " + tranNop + " lần, các quầy bán " + tranMua + " lượt."));
			if (CcXuongGiaCongTheoGio.doc(k, p, "theo") == 0) {
				man.them(Khoi.the("Chưa ghi danh. Ghi danh rồi việc bạn làm mới được tính.").nut("ghi", "Ghi danh"));
				return;
			}
			for (JsonObject f : phe) {
				String ma = Json2.chu(f, "ma", "");
				long diem = CcXuongGiaCongTheoGio.doc(k, p, "d." + ma);
				int b = bac(diem, moc), dich = moc[Math.min(b, moc.length - 1)];
				man.them(Khoi.thanh(Json2.chu(f, "ten", "") + " bậc " + b + ", " + diem + (b < moc.length ? "/" + dich : "") + " điểm. "+ Json2.chu(f, "viec", ""), (double) diem / dich));
				List<JsonObject> quay = Json2.ds(f, "quay");
				for (int i = 0; i < quay.size(); i++) {
					JsonObject h = quay.get(i);
					String hang = CcXuongGiaCongTheoGio.mot(h.getAsJsonObject("duoc"));
					if (b < Json2.nguyen(h, "bac", 1)) man.them(Khoi.muc("Bậc " + Json2.nguyen(h, "bac", 1) + " mở: " + hang));
					else man.them(Khoi.the(hang + ", giá " + gia(Json2.nguyen(h, "gia", 1), phu, b, bacKhac(k, p, phe, ma, moc)) + " ngọc lục bảo").nut("mua:" + ma + ":" + i, "Mua"));
				}
				if (ma.equals("hoc")) man.them(Khoi.muc("Giao " + sach + " quyển sách, được " + diemSach + " điểm.").nut("sach", "Nộp sách"));
			}
		}, (p, nut) -> {
			if (nut.equals("ghi")) CcXuongGiaCongTheoGio.ghi(k, p, "theo", 1);
			else if (CcXuongGiaCongTheoGio.doc(k, p, "theo") == 0) return;
			else if (nut.equals("sach")) {
				JsonArray can = gom("minecraft:book", sach);
				if (!CcXuongGiaCongTheoGio.du(p, can)) Chu.nhanh(p, "Cần " + sach + " quyển sách trơn.", ChatFormatting.RED);
				else if (k.tranGio(p, "nop", 1, tranNop) == 0) Chu.nhanh(p, "Học giả đã nhận đủ sách cho giờ chơi này.", ChatFormatting.YELLOW);
				else if (CcXuongGiaCongTheoGio.lay(p, can)) baoBac(p, "Học giả", HoSo.congSo(p, k.khoa("d.hoc"), diemSach), diemSach, moc);
			}
			for (JsonObject f : phe) {
				String ma = Json2.chu(f, "ma", "");
				List<JsonObject> quay = Json2.ds(f, "quay");
				int b = bac(CcXuongGiaCongTheoGio.doc(k, p, "d." + ma), moc);
				for (int i = 0; i < quay.size(); i++) if (nut.equals("mua:" + ma + ":" + i) && b >= Json2.nguyen(quay.get(i), "bac", 1))
					mua(k, p, quay.get(i).getAsJsonObject("duoc"), gia(Json2.nguyen(quay.get(i), "gia", 1), phu, b, bacKhac(k, p, phe, ma, moc)), tranMua);
			}
			k.moTrang(p);
		});
	}
	private static JsonArray gom(String mon, int so) {
		JsonObject g = new JsonObject();
		g.addProperty("mon", mon); g.addProperty("so", so);
		JsonArray a = new JsonArray(); a.add(g); return a;
	}
	private static void mua(KhungCoChe k, ServerPlayer p, JsonObject duoc, int gia, int tran) {
		JsonArray tra = gom("minecraft:emerald", gia);
		if (!CcXuongGiaCongTheoGio.du(p, tra)) Chu.nhanh(p, "Cần " + gia + " ngọc lục bảo.", ChatFormatting.RED);
		else if (k.tranGio(p, "mua", 1, tran) == 0) Chu.nhanh(p, "Các quầy đã bán đủ " + tran + " lượt cho giờ chơi này.", ChatFormatting.YELLOW);
		else if (CcXuongGiaCongTheoGio.lay(p, tra)) k.qua(p, Json2.chu(duoc, "mon", ""), Json2.nguyen(duoc, "so", 1));
	}
	private static void cong(KhungCoChe k, ServerPlayer p, String ma, String ten, int tran, int[] moc) {
		if (CcXuongGiaCongTheoGio.doc(k, p, "theo") == 0 || k.tranGio(p, "d." + ma, 1, tran) == 0) return;
		long diem = HoSo.congSo(p, k.khoa("d." + ma), 1);
		if (!baoBac(p, ten, diem, 1, moc)) k.nhanh(p, "Uy tín " + ten + ": " + diem, ChatFormatting.GRAY);
	}
	private static boolean baoBac(ServerPlayer p, String ten, long diem, int vua, int[] moc) {
		if (bac(diem, moc) <= bac(diem - vua, moc)) return false;
		Chu.chat(p, ten + " tin bạn hơn: lên bậc " + bac(diem, moc) + ", quầy có thêm hàng.", ChatFormatting.GOLD);
		return true;
	}
	private static int bacKhac(KhungCoChe k, ServerPlayer p, List<JsonObject> phe, String minh, int[] moc) {
		return phe.stream().map(f -> Json2.chu(f, "ma", "")).filter(m -> !m.equals(minh)).mapToInt(m -> bac(CcXuongGiaCongTheoGio.doc(k, p, "d." + m), moc)).max().orElse(0);
	}
	static int bac(long diem, int[] moc) {
		int b = 0; while (b < moc.length && diem >= moc[b]) b++;
		return b;
	}
	static int gia(int goc, double phu, int bacMinh, int bacKhac) { return (int) Math.ceil(goc * (1 + phu * Math.max(0, bacKhac - bacMinh)) - 1e-9); }
}
