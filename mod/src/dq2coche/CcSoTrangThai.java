package dq2coche;

import dq2nen.CoChe;
import dq2nen.GayDon;
import dq2nen.KhungCoChe;
import dq2nen.Nhip2;
import dqchung.HoSo;
import dqchung.Khoi;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;

/** Sổ Trạng Thái: mỗi con quái có bốn vạch; đầy vạch thì chờ một cú nhảy chém để bùng, để nhiều vạch cùng đầy thì bùng mạnh hơn. */
public final class CcSoTrangThai implements CoChe {
	static final String[] TEN = {"Chảy máu", "Cháy", "Buốt", "Choáng"}, HAT = {"damage_indicator", "flame", "snowflake", "crit"}, MAU = {"red", "gold", "aqua", "yellow"};
	private static final Map<UUID, So> SO = new HashMap<>();
	private static KhungCoChe khung;

	private static final class So { final double[] v = new double[4]; int luc, nghi; String ten = ""; }

	/** Đòn mang nguyên tố nào thì đầy vạch nào; đòn thường tính là chảy máu. */
	static int loai(String nguyenTo) { return switch (nguyenTo) { case "chay" -> 1; case "buot", "uot" -> 2; case "nen", "set" -> 3; default -> 0; }; }

	/** Phần vạch được thêm: từ 8 tới 34 theo sức đòn so với máu tối đa; tẩm khác nết của món thì chỉ được 7 phần 10. */
	static double nap(double st, double mauToiDa, boolean tamKhac) { return Math.clamp(8 + 60 * st / Math.max(1, mauToiDa), 8, 34) * (tamKhac ? 0.7 : 1); }

	/** Vạch còn lại sau dt tick không ai đánh: giữ nguyên trong giu tick rồi tụt dần mỗi giây. */
	static double con(double v, int dt, int giu, double tut) { return Math.max(0, v - Math.max(0, dt - giu) / 20.0 * tut); }

	/** Hệ số khi bùng n vạch một lượt; mỗi vạch thêm được cộng phần thưởng them. */
	static double bung(double he, int n, double them) { return n <= 0 ? 0 : he * n * (1 + them * (n - 1)); }

	/** Vạch i của con này đang ở mức nào (0 tới 100); 0 khi cơ chế tắt. */
	static double vach(LivingEntity e, int i) {
		So s = khung != null && khung.bat() ? SO.get(e.getUUID()) : null;
		return s == null ? 0 : con(s.v[i], Nhip2.tick() - s.luc, khung.nguyen("giu", 120), khung.so("tut", 15));
	}

	@Override
	public void mo(KhungCoChe k) {
		khung = k;
		k.dongServer(SO::clear);
		k.moiNhip(200, s -> SO.values().removeIf(x -> Nhip2.tick() - x.luc > 600));
		k.danhTrung((p, e, nguon, st) -> {
			if (st <= 0 || !CcDoChuan.tuTay(p, nguon) || !GayDon.duoc(p, e)) return;
			int nay = Nhip2.tick();
			boolean day = false;
			So s = SO.computeIfAbsent(e.getUUID(), x -> new So());
			k.nho(p, "doi", () -> new So[1])[0] = s;
			s.ten = e.getName().getString();
			for (int i = 0; i < 4; i++) day |= (s.v[i] = con(s.v[i], nay - s.luc, k.nguyen("giu", 120), k.so("tut", 15))) >= 100;
			s.luc = nay;
			if (day && CcVachTheThu.nhay(p, nguon, st)) no(k, p, e, s, CcVachTheThu.gocDon(GayDon.goc(p), st));
			if (nay < s.nghi) return;
			int nep = loai(CcPhanUngNguyenTo.nguyenTo(p, nguon)), tam = (int) HoSo.docSo(p, k.khoa("tam")), i = tam > 0 && tam <= 4 ? tam - 1 : nep;
			double cu = s.v[i];
			s.v[i] = Math.min(100, cu + nap(st, e.getMaxHealth(), i != nep));
			if ((int) (s.v[i] / 25) == (int) (cu / 25)) return;
			CcVachTheThu.hieu(e, HAT[i], 2 + (int) (s.v[i] / 10), s.v[i] >= 100 ? "block.note_block.bell" : "block.note_block.hat", 0.6 + s.v[i] / 100);
			if (s.v[i] >= 100) k.nhanh(p, TEN[i] + " đã đầy: nhảy chém hoặc bắn tên kéo căng để bùng.", ChatFormatting.GOLD);
		});
		k.trang("minecraft:ink_sac", (p, man) -> {
			man.them(Khoi.dong("Mỗi đòn trúng làm đầy một vạch trên quái. Vạch đầy thì nhảy chém để bùng; chờ hai, ba vạch cùng đầy thì bùng mạnh hơn hẳn."));
			So s = k.nho(p, "doi", () -> new So[1])[0];
			if (s != null) man.them(Khoi.the("Con vừa đánh: " + s.ten));
			for (int i = 0; s != null && i < 4; i++) man.them(Khoi.thanh(TEN[i], con(s.v[i], Nhip2.tick() - s.luc, k.nguyen("giu", 120), k.so("tut", 15)) / 100).mau(MAU[i]));
			long tam = HoSo.docSo(p, k.khoa("tam"));
			man.them(Khoi.the("Đang tẩm: " + (tam > 0 && tam <= 4 ? TEN[(int) tam - 1] : "theo nết của món")).mon("minecraft:honey_bottle").nut("tam:0", "Theo món"));
			for (int i = 0; i < 4; i++) man.them(Khoi.muc("Tẩm " + TEN[i] + (tam == i + 1 ? " (đang dùng)" : "")).mau(MAU[i]).nut("tam:" + (i + 1), "Chọn"));
			man.them(Khoi.dong("Kiếm, tên: chảy máu. Đồ lửa: cháy. Đinh ba, đồ sương: buốt. Rìu, chuỳ, đồ đồng: choáng. Tẩm khác nết thì đầy chậm hơn.").mau("gray"));
			CcDoChuan.veQuen(k, p, man);
		}, (p, nut) -> {
			if (!nut.matches("tam:[0-4]")) return;
			HoSo.ghiSo(p, k.khoa("tam"), nut.charAt(4) - '0');
			k.moTrang(p);
		});
	}

	private static void no(KhungCoChe k, ServerPlayer p, LivingEntity e, So s, double goc) {
		boolean[] co = new boolean[4];
		int n = 0;
		for (int i = 0; i < 4; i++) if (co[i] = s.v[i] >= 100) {
			n++;
			s.v[i] = 0;
			CcVachTheThu.hieu(e, HAT[i], 24, "entity.player.attack.crit", 0.7 + 0.15 * i);
		}
		s.nghi = Nhip2.tick() + k.nguyen("nghi", 60);
		double st = goc * bung(k.so("he", 1.2), n, k.so("them", 0.35)) * CcDoChuan.heQuen(k, p);
		boolean boss = CcVachTheThu.laBoss(e);
		if (co[0]) for (int i = 1; i <= 3; i++) k.sau(1 + 20 * i, () -> GayDon.don(p, e, goc * k.so("mau", 0.2)));
		k.sau(1, () -> {
			GayDon.don(p, e, st);
			if (co[1]) e.igniteForSeconds(5);
			if (co[2] && !boss) CcVachTheThu.lam(e, MobEffects.SLOWNESS, 80, 2);
			if (co[2] && !boss) CcVachTheThu.lam(e, MobEffects.WEAKNESS, 80, 0);
			if (co[3] && !boss) CcVachTheThu.lam(e, MobEffects.SLOWNESS, 30, 6);
		});
		k.nhanh(p, n > 1 ? "Bùng " + n + " vạch một lượt!" : "Bùng hiệu lực!", ChatFormatting.GOLD);
		CcDoChuan.ghiCong(k, p, e);
	}
}
