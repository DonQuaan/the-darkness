package dq2coche;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dq2nen.Chu;
import dq2nen.CoChe;
import dq2nen.KhungCoChe;
import dq2nen.NguyenLieu;
import dq2nen.Nhip2;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.Khoi;
import dqchung.Nut;
import com.google.gson.JsonArray;
import java.util.Arrays;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;

/** Điểm Ấn Ký thiên phú. Hồ sơ: ha (quái đã tính), boss (boss đã góp công), n.&lt;ô&gt; (bậc từng nội tại). Điểm = số mốc đã qua. */
public final class CcDiemAnKyThienPhu implements CoChe {
	private static final String[] O = {"sac", "day", "hoi", "nhat"};
	private static final String[] TEN = {"Nhát Sắc", "Da Dày", "Hơi Sức", "Khéo Nhặt"};
	private static final String[] TA = {"đánh đau hơn 2 % mỗi bậc", "chịu đòn nhẹ đi 2 % mỗi bậc", "hạ quái thì hồi nửa tim mỗi bậc (5 giây một lần)", "hạ quái có 5 % mỗi bậc nhặt thêm Tro Canh"};

	@Override
	public void mo(KhungCoChe k) {
		int[] mocHa = Luat.moc(k.o.getAsJsonObject("so"), "moc_ha"), mocBoss = Luat.moc(k.o.getAsJsonObject("so"), "moc_boss");
		int toiDa = k.nguyen("bac_toi_da", 4), haGio = k.nguyen("ha_gio", 120), troGio = k.nguyen("tro_gio", 20);
		double gay = k.so("gay", 0.02), chiu = k.so("chiu", 0.02);
		k.lopDon(d -> Luat.heSo(d.nguoiDanh(), d.nguoiDanh() ? bac(k, d.nguoi(), 0) : bac(k, d.nguoi(), 1), d.nguoiDanh() ? gay : chiu));
		k.haQuai((p, e, s) -> {
			if (!CcXuongGiaCongTheoGio.laDich(e)) return;
			if (k.tranGio(p, "ha", 1, haGio) == 1) {
				int truoc = diemCua(k, p, mocHa, mocBoss);
				HoSo.congSo(p, k.khoa("ha"), 1);
				baoDiem(k, p, truoc, diemCua(k, p, mocHa, mocBoss));
			}
			if (Guc.dangGuc(p)) return;
			int hoi = bac(k, p, 2), nhat = bac(k, p, 3);
			if (hoi > 0 && k.hoi(p, "hoi", 100)) p.heal(hoi);
			if (nhat > 0 && p.getRandom().nextDouble() < 0.05 * nhat && k.tranGio(p, "tro", 1, troGio) == 1) {
				NguyenLieu.cong(p, "tro_canh", 1);
				k.nhanh(p, "Khéo Nhặt: được thêm 1 Tro Canh.", ChatFormatting.AQUA);
			}
		});
		k.bossHa((s, ma, duCong, lanDau, trongRaid) -> {
			for (var u : duCong) if (s.getPlayerList().getPlayer(u) instanceof ServerPlayer p) {
				int truoc = diemCua(k, p, mocHa, mocBoss);
				HoSo.congSo(p, k.khoa("boss"), 1);
				baoDiem(k, p, truoc, diemCua(k, p, mocHa, mocBoss));
			}
		});
		k.trang("minecraft:enchanted_book", (p, m) -> {
			int diem = diemCua(k, p, mocHa, mocBoss), dung = daDung(k, p);
			long ha = HoSo.docSo(p, k.khoa("ha")), boss = HoSo.docSo(p, k.khoa("boss"));
			long tiepHa = Luat.mocTiep(ha, mocHa), tiepBoss = Luat.mocTiep(boss, mocBoss);
			m.them(Khoi.the("Điểm Ấn Ký: còn " + Math.max(0, diem - dung) + " trên " + diem + " điểm đã kiếm.").mau("gold"))
				.them(Khoi.dong((tiepHa < 0 ? "Đã qua mọi mốc quái. " : "Mốc quái kế tiếp: " + ha + "/" + tiepHa + ". ") + (tiepBoss < 0 ? "Đã qua mọi mốc boss." : "Mốc boss kế tiếp: " + boss + "/" + tiepBoss + ".")))
				.them(Khoi.dong("Đổi ý thì tẩy lại hết, miễn phí khi đã ngừng giao chiến 30 giây."));
			for (int i = 0; i < O.length; i++) m.them(Khoi.muc(TEN[i] + " " + bac(k, p, i) + "/" + toiDa + ": " + TA[i]).mon("minecraft:enchanted_book")
				.nut(new Nut("dat:" + i, "Đặt điểm", !Luat.datDuoc(bac(k, p, i), toiDa, dung, diem))));
			if (dung > 0) m.nut("tay", "Tẩy lại");
		}, (p, nut) -> {
			if (nut.matches("dat:[0-9]")) {
				int i = Integer.parseInt(nut.substring(4));
				if (i < O.length && Luat.datDuoc(bac(k, p, i), toiDa, daDung(k, p), diemCua(k, p, mocHa, mocBoss))) HoSo.ghiSo(p, k.khoa("n." + O[i]), bac(k, p, i) + 1);
			} else if (nut.equals("tay")) {
				if (Nhip2.tuGiaoChien(p) < 600) Chu.nhanh(p, "Đang giao chiến, đợi 30 giây yên rồi mới tẩy.", ChatFormatting.YELLOW);
				else for (String o : O) HoSo.ghiSo(p, k.khoa("n." + o), 0);
			}
			k.moTrang(p);
		});
	}

	private static void baoDiem(KhungCoChe k, ServerPlayer p, int truoc, int sau) {
		if (sau > truoc) Chu.chat(p, "Bạn có thêm một điểm Ấn Ký, vào Sổ Thắp Đêm mở trang " + k.ten() + " để đặt.", ChatFormatting.GOLD);
	}

	private static int bac(KhungCoChe k, ServerPlayer p, int i) {
		return (int) HoSo.docSo(p, k.khoa("n." + O[i]));
	}

	private static int daDung(KhungCoChe k, ServerPlayer p) {
		int tong = 0;
		for (int i = 0; i < O.length; i++) tong += bac(k, p, i);
		return tong;
	}

	private static int diemCua(KhungCoChe k, ServerPlayer p, int[] mocHa, int[] mocBoss) {
		return Luat.diem(HoSo.docSo(p, k.khoa("ha")), mocHa) + Luat.diem(HoSo.docSo(p, k.khoa("boss")), mocBoss);
	}

	/** Luật thuần: mốc, điểm, hệ số. */
	static final class Luat {
		static int[] moc(JsonObject so, String khoa) {
			return so.get(khoa) instanceof JsonArray a ? a.asList().stream().mapToInt(JsonElement::getAsInt).sorted().toArray() : new int[0];
		}

		static int diem(long co, int[] moc) {
			return (int) Arrays.stream(moc).filter(m -> co >= m).count();
		}

		static long mocTiep(long co, int[] moc) {
			return Arrays.stream(moc).filter(m -> m > co).findFirst().orElse(-1);
		}

		static boolean datDuoc(int bac, int toiDa, int daDung, int diem) {
			return bac < toiDa && daDung < diem;
		}

		static double heSo(boolean nguoiDanh, int bac, double moiBac) {
			return nguoiDanh ? 1 + moiBac * bac : 1 - moiBac * bac;
		}
	}
}
