package dq2coche;

import com.google.gson.JsonObject;
import dq2nen.Bat;
import dq2nen.Chu;
import dq2nen.CoChe;
import dq2nen.KhungCoChe;
import dq2nen.Kho2;
import dq2nen.Noi;
import dq2nen.Vung;
import dq2nen.loi.Json2;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.Khoi;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;

/** Chương thế giới. Sổ thế giới: chuong (số chương đã khép), boss, quai (chiến công của chương đang viết). Hồ sơ: số chương đã nhận thưởng. */
public final class CcChuongTheGioi implements CoChe {
	private static final String THE = "cc.chuong_the_gioi.san";

	@Override
	public void mo(KhungCoChe k) {
		List<Luat.Chuong> ds = Luat.doc(k.o.getAsJsonObject("so"));
		int quaiGio = k.nguyen("quai_gio", 80), sanGio = k.nguyen("san_gio", 3), nghi = k.nguyen("nghi_giay", 300);
		k.haQuai((p, e, s) -> {
			if (e.entityTags().contains(THE)) {
				if (k.tranGio(p, "san", 1, sanGio) == 1) k.qua(p, "nl:dong_an", 1);
				else k.nhanh(p, "Giờ chơi này bạn đã nhận đủ Đồng Ấn Cũ từ quái chương.", ChatFormatting.YELLOW);
			}
			if (CcXuongGiaCongTheoGio.laDich(e) && moRoi(k, ds) < ds.size() && k.tranGio(p, "quai", 1, quaiGio) == 1) tien(k, ds, "quai", p.level().getServer());
		});
		k.bossHa((s, ma, duCong, lanDau, trongRaid) -> {
			if (!duCong.isEmpty()) tien(k, ds, "boss", s);
		});
		k.vao(p -> {
			if (Luat.duocNhan((int) HoSo.docSo(p, k.khoa("nhan")), moRoi(k, ds)))
				Chu.chat(p, "Bạn còn thưởng chương chưa nhận. Mở trang " + k.ten() + " trong Sổ Thắp Đêm để nhận thưởng chương.", ChatFormatting.GOLD);
		});
		k.trang("minecraft:writable_book", (p, m) -> {
			int mo = moRoi(k, ds), nhan = (int) HoSo.docSo(p, k.khoa("nhan"));
			m.them(Khoi.dong("Cả server cùng viết. Hạ boss và quái để khép từng chương, mỗi chương khép lại mở một vùng săn quái riêng và một phần thưởng."));
			if (mo < ds.size()) {
				Luat.Chuong c = ds.get(mo);
				int boss = Json2.nguyen(k.soTheGioi(), "boss", 0), quai = Json2.nguyen(k.soTheGioi(), "quai", 0);
				m.them(Khoi.the("Đang viết chương " + (mo + 1) + ": " + c.ten).mon("minecraft:writable_book").mau("gold"))
					.them(Khoi.dong(c.truyen))
					.them(Khoi.thanh("Boss " + Math.min(boss, c.boss) + "/" + c.boss, (double) boss / c.boss))
					.them(Khoi.thanh("Quái " + Math.min(quai, c.quai) + "/" + c.quai, (double) quai / c.quai));
			} else m.them(Khoi.the("Mọi chương đã khép. Các vùng săn vẫn mở.").mau("gold"));
			for (int i = 0; i < mo; i++) {
				Luat.Chuong c = ds.get(i);
				m.them(Khoi.muc("Chương " + (i + 1) + ", " + c.ten + ": săn " + Luat.tenQuai(c.loai) + " ở " + Vung.ten(c.vung)).mon("minecraft:iron_sword").nut("san:" + i, "Gọi quái"));
			}
			if (Luat.duocNhan(nhan, mo)) m.nut("nhan", "Nhận thưởng chương " + (nhan + 1));
		}, (p, nut) -> {
			if (nut.equals("nhan")) {
				int nhan = (int) HoSo.docSo(p, k.khoa("nhan"));
				if (Luat.duocNhan(nhan, moRoi(k, ds))) {
					HoSo.ghiSo(p, k.khoa("nhan"), nhan + 1);
					k.qua(p, "nl:trang_su", ds.get(nhan).thuong);
				}
			} else if (nut.matches("san:[0-9]{1,2}")) {
				int i = Integer.parseInt(nut.substring(4));
				if (i < moRoi(k, ds)) goi(k, p, ds.get(i), nghi);
			}
			k.moTrang(p);
		});
	}

	private static void goi(KhungCoChe k, ServerPlayer p, Luat.Chuong c, int nghi) {
		if (Guc.dangGuc(p)) return;
		boolean dungVung = Vung.cua(p.level(), p.blockPosition()).equals(c.vung), ranh = k.conHoi(p, "san") == 0;
		Mob q = dungVung && ranh ? Noi.quai.goi(c.loai, p.level(), p.position().add(p.getLookAngle().multiply(1, 0, 1).normalize().scale(6)), null) : null;
		if (q == null) {
			Chu.nhanh(p, !dungVung ? "Đứng trong vùng " + Vung.ten(c.vung) + " mới gọi được." : !ranh ? "Còn " + k.conHoi(p, "san") / 20 + " giây nữa mới gọi tiếp được."
				: !Bat.co("nd.quai") ? "Máy chủ đang tắt quái mới nên chưa gọi được." : "Chưa gọi được. Cần chỗ rộng, thoáng và độ khó khác Yên bình.", ChatFormatting.YELLOW);
			return;
		}
		q.addTag(THE);
		k.hoi(p, "san", nghi * 20);
		Chu.nhanh(p, Luat.tenQuai(c.loai) + " đã tới, hạ nó để lấy Đồng Ấn Cũ.", ChatFormatting.RED);
	}

	private static void tien(KhungCoChe k, List<Luat.Chuong> ds, String loai, MinecraftServer s) {
		JsonObject so = k.soTheGioi();
		int mo = moRoi(k, ds);
		if (mo >= ds.size()) return;
		so.addProperty(loai, Json2.nguyen(so, loai, 0) + 1);
		Luat.Chuong c = ds.get(mo);
		if (Luat.xong(c, Json2.nguyen(so, "boss", 0), Json2.nguyen(so, "quai", 0))) { // khép chương, đếm lại từ đầu cho chương sau
			so.addProperty("chuong", mo + 1);
			so.addProperty("boss", 0);
			so.addProperty("quai", 0);
			for (ServerPlayer q : s.getPlayerList().getPlayers()) Chu.chat(q, "Cả server đã khép chương " + (mo + 1) + ", " + c.ten + ". Vùng săn " + Vung.ten(c.vung) + " vừa mở, vào Sổ Thắp Đêm nhận thưởng.", ChatFormatting.GOLD);
		}
		k.ghi();
	}

	private static int moRoi(KhungCoChe k, List<Luat.Chuong> ds) {
		return Math.min(ds.size(), Json2.nguyen(k.soTheGioi(), "chuong", 0));
	}

	/** Chương trong dữ liệu và luật khép chương. */
	static final class Luat {
		record Chuong(String ten, String truyen, String vung, String loai, int boss, int quai, int thuong) {}

		static List<Chuong> doc(JsonObject so) {
			return Json2.ds(so, "chuong").stream().map(c -> new Chuong(Json2.chu(c, "ten", ""), Json2.chu(c, "truyen", ""), Json2.chu(c, "vung", ""), Json2.chu(c, "loai", ""),
				Math.max(1, Json2.nguyen(c, "boss", 1)), Math.max(1, Json2.nguyen(c, "quai", 1)), Json2.nguyen(c, "thuong", 1))).toList();
		}

		static String tenQuai(String ma) {
			JsonObject o = Kho2.mot("quai", ma);
			return o == null ? ma : Json2.chu(o, "ten", ma);
		}

		static boolean xong(Chuong c, int boss, int quai) {
			return boss >= c.boss && quai >= c.quai;
		}

		static boolean duocNhan(int daNhan, int moRoi) {
			return daNhan >= 0 && daNhan < moRoi;
		}
	}
}
