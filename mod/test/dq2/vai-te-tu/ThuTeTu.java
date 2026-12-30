package dq2vai;

import chung.Kiem;
import com.google.gson.JsonObject;
import dq2nen.Kho2;
import dq2nen.loi.Json2;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

/** Tế Tư: chia lửa, trần hồi 25 % mỗi 10 giây, Hơi Ấm không cộng, vạch, chọn hiệu ứng để xoá, tuyệt kỹ theo bậc; tệp dữ liệu khớp với mã. */
public class ThuTeTu {
	public static void main(String[] a) {
		chiaLua();
		loiBao();
		tranHoi();
		suoi();
		vach();
		goiSuong();
		tuyetKy();
		Kiem.moGame();
		Kiem.moKho();
		xoaDuoc();
		lopVoHan();
		duLieu();
		Kiem.xong();
	}

	private static void chiaLua() {
		Kiem.gan("lua dau 14 %", VaiTeTu.phanLua(0, false, 1), 0.14, 1e-9);
		Kiem.gan("lua thu hai con 60 %", VaiTeTu.phanLua(1, false, 1), 0.084, 1e-9);
		Kiem.gan("lua thu ba", VaiTeTu.phanLua(2, false, 1), 0.0504, 1e-9);
		Kiem.gan("mot minh 20 %", VaiTeTu.phanLua(0, true, 1), 0.20, 1e-9);
		Kiem.gan("hieu qua 0,7", VaiTeTu.phanLua(0, false, 0.7), 0.098, 1e-9);
		thuTu("ban thap nhat truoc, toi da ba nguoi", List.of(2, 4, 3), 1, 0.9, 0.2, 0.7, 0.5);
		thuTu("Te Tu thap nhat van nhuong ban luot dau", List.of(2, 0, 1), 0.1, 0.8, 0.5);
		thuTu("Te Tu dung giua thi giu dung cho", List.of(1, 0, 2), 0.5, 0.3, 0.6);
		thuTu("chi Te Tu can thi lua ve minh", List.of(0), 0.4, 1, 1);
		thuTu("di mot minh", List.of(0), 0.4);
		thuTu("ca doi day mau thi khong ra chieu", List.of(), 1, 1, 1);
	}

	private static void thuTu(String y, List<Integer> can, double... mau) {
		List<Integer> ra = VaiTeTu.thuTuLua(mau);
		Kiem.dung(y, ra.equals(can), ra);
	}

	private static void loiBao() {
		Kiem.dung("ban dang tiec thi noi ro la chua hoi duoc", VaiTeTu.khongAi(false, true, true).contains("Bữa Tiệc Tro"), VaiTeTu.khongAi(false, true, true));
		Kiem.dung("khong ai tiec thi giu loi cu", VaiTeTu.khongAi(false, false, true).contains("25 %") && VaiTeTu.khongAi(false, false, false).contains("Chưa ai"), "");
		Kiem.dung("di mot minh day mau", VaiTeTu.khongAi(true, false, false).contains("đầy máu"), "");
	}

	private static void tranHoi() {
		Kiem.gan("khong hoi qua cho dang thieu", VaiTeTu.phanHoi(0.14, 0.95, 0.25), 0.05, 1e-9);
		Kiem.gan("khong qua phan con duoc nhan", VaiTeTu.phanHoi(0.14, 0.3, 0.02), 0.02, 1e-9);
		Kiem.gan("day mau hoac qua mau thi 0", VaiTeTu.phanHoi(0.14, 1.2, 0.25), 0, 0);
		Kiem.gan("mau hong (NaN) thi 0", VaiTeTu.phanHoi(0.14, Double.NaN, 0.25), 0, 0);
		// hai Tế Tư dồn hết vào một người đang nguy: trong mọi cửa sổ 200 tick không ai nhận quá 25 %
		VaiTeTu.SoHoi so = new VaiTeTu.SoHoi();
		double[] nhan = new double[2000];
		for (int t = 0; t < nhan.length; t++) {
			double xin = 0;
			if (t % 10 == 0) xin += VaiTeTu.AM_NHIP;
			if (t % 180 == 0) xin += VaiTeTu.LUA;
			if (t % 180 == 40) xin += VaiTeTu.LUA;
			nhan[t] = VaiTeTu.phanHoi(xin, 0.1, so.con(t));
			so.ghi(t, nhan[t]);
		}
		double cao = 0, tong = 0;
		for (int t = 0; t < nhan.length; t++) {
			tong += nhan[t];
			double c = 0;
			for (int i = Math.max(0, t - VaiTeTu.CUA_SO + 1); i <= t; i++) c += nhan[i];
			cao = Math.max(cao, c);
		}
		Kiem.dung("moi 10 giay khong qua 25 % mau", cao <= VaiTeTu.TRAN_HOI + 1e-9, cao);
		Kiem.dung("nhung khong bi khoa han", tong > 1.5, tong);
		VaiTeTu.SoHoi s2 = new VaiTeTu.SoHoi();
		s2.ghi(100, 0.25);
		Kiem.gan("het phan thi 0", s2.con(299), 0, 1e-9);
		Kiem.gan("du 200 tick thi tra lai", s2.con(300), 0.25, 1e-9);
		s2.ghi(300, 0.1);
		Kiem.gan("dong ho lui ve 0 thi bo so cu", s2.con(5), 0.25, 1e-9);
		Kiem.dung("so rong thi don duoc", s2.trong(5), "");
	}

	/** Hai Tế Tư lệch nhịp nhau cùng sưởi một người, tự chạy luật giữ chỗ như trong nhip(). */
	private static void suoi() {
		int den = -1, luc = 0, lan = 0;
		Set<Integer> ai = new HashSet<>();
		for (int t = 0; t < 400; t++) for (int d = 0; d < 2; d++) {
			if (t % 10 != d * 3) continue;
			if (den >= 0 && !VaiTeTu.duocSuoi(den == d, luc, t)) continue;
			den = d;
			luc = t;
			lan++;
			ai.add(d);
		}
		Kiem.dung("hai Te Tu chi suoi bang mot", lan == 40 && ai.size() == 1, lan + " lan, " + ai);
		Kiem.gan("mot giay hoi 0,6 %", lan * VaiTeTu.AM_NHIP / 20, 0.006, 1e-9);
		Kiem.dung("nguoi truoc bo di mot giay thi nguoi sau thay", !VaiTeTu.duocSuoi(false, 100, 119) && VaiTeTu.duocSuoi(false, 100, 120), "");
	}

	private static void vach() {
		Kiem.gan("1 % mau la 1 diem", VaiTeTu.vachSau(3, 0.14), 17, 1e-9);
		Kiem.gan("giu toi da 100", VaiTeTu.vachSau(95, 0.2), 100, 1e-9);
		Kiem.gan("so am khong tru vach", VaiTeTu.vachSau(10, -1), 10, 1e-9);
		Kiem.dung("vua day thi bao mot lan", VaiTeTu.baoVach(99.7, 100, 0) == 2 && VaiTeTu.baoVach(100, 100, 999) == 0, "");
		Kiem.dung("qua nac muoi diem moi ve, cach nhau 2 giay", VaiTeTu.baoVach(18, 21, 40) == 1 && VaiTeTu.baoVach(18, 21, 39) == 0 && VaiTeTu.baoVach(21, 29, 999) == 0, "");
		Kiem.gan("mot minh danh manh hon", VaiTeTu.heDanh(true, true), 1.32, 1e-9);
		Kiem.gan("co ban thi khong cong", VaiTeTu.heDanh(false, true), 1, 0);
		Kiem.gan("bi danh thi khong nhan he so danh", VaiTeTu.heDanh(true, false), 1, 0);
	}

	/** Hiệu ứng vô hạn và hiệu ứng tốt không bao giờ bị gỡ, kể cả bởi vòng miễn 4 giây. */
	private static void xoaDuoc() {
		Kiem.dung("doc co han thi xoa duoc", VaiTeTu.xoaDuoc(new MobEffectInstance(MobEffects.POISON, 200, 0)), "");
		Kiem.dung("doc vo han thi khong dung", !VaiTeTu.xoaDuoc(new MobEffectInstance(MobEffects.POISON, MobEffectInstance.INFINITE_DURATION, 0)), "");
		Kiem.dung("hieu ung tot thi khong dung", !VaiTeTu.xoaDuoc(new MobEffectInstance(MobEffects.REGENERATION, 200, 0)), "");
		Kiem.dung("khong co hieu ung thi thoi", !VaiTeTu.xoaDuoc(null), "");
	}

	/** Trận đặt chậm vô hạn, quái đè thêm chậm có hạn: gội phần có hạn thì phần của trận phải hiện lại nguyên vẹn. */
	private static void lopVoHan() {
		MobEffectInstance x = new MobEffectInstance(MobEffects.SLOWNESS, MobEffectInstance.INFINITE_DURATION, 0, true, false);
		x.update(new MobEffectInstance(MobEffects.SLOWNESS, 600, 1));
		x.update(new MobEffectInstance(MobEffects.SLOWNESS, 100, 2));
		MobEffectInstance duoi = VaiTeTu.lopVoHan(x);
		Kiem.dung("lop ngoai la phan co han nen goi duoc", VaiTeTu.xoaDuoc(x) && x.getAmplifier() == 2, x);
		Kiem.dung("lop vo han nam duoi hai lop khac van tim ra", duoi != null && duoi.getEffect().equals(MobEffects.SLOWNESS) && duoi.isInfiniteDuration() && duoi.getAmplifier() == 0 && duoi.isAmbient() && !duoi.isVisible(), duoi);
		MobEffectInstance y = new MobEffectInstance(MobEffects.SLOWNESS, 600, 0);
		y.update(new MobEffectInstance(MobEffects.SLOWNESS, 100, 1));
		Kiem.dung("lop duoi cung co han thi go het", VaiTeTu.lopVoHan(y) == null && VaiTeTu.lopVoHan(new MobEffectInstance(MobEffects.POISON, 200)) == null, VaiTeTu.lopVoHan(y));
	}

	private static void goiSuong() {
		Kiem.dung("mien 4 giay, giam theo hieu qua, it nhat 1 giay", VaiTeTu.soMien(1) == 80 && VaiTeTu.soMien(0.7) == 56 && VaiTeTu.soMien(0.7 * 0.25) == 20 && VaiTeTu.soMien(0) == 20, "");
		int heo = VaiTeTu.nang("minecraft:wither", 0, 200);
		Kiem.dung("heo truoc doc, doc truoc cham", heo > VaiTeTu.nang("minecraft:poison", 0, 200) && VaiTeTu.nang("minecraft:poison", 0, 200) > VaiTeTu.nang("minecraft:slowness", 0, 200), heo);
		Kiem.dung("troi chan (cham VII) truoc doc I", VaiTeTu.nang("minecraft:slowness", 6, 32) > VaiTeTu.nang("minecraft:poison", 0, 200), "");
		Kiem.dung("sap het thi nhuong cai con lau", VaiTeTu.nang("minecraft:poison", 0, 15) < VaiTeTu.nang("minecraft:slowness", 0, 200), "");
		Kiem.dung("hieu ung cua mod khac truoc doi bung", VaiTeTu.nang("mod:la", 0, 200) > VaiTeTu.nang("minecraft:hunger", 2, 200), "");
		Kiem.dung("cap am hay khong lo khong lam tran", VaiTeTu.nang("mod:la", -1, 200) == 45 && VaiTeTu.nang("mod:la", 255, 200) == 93, "");
	}

	private static void tuyetKy() {
		Kiem.gan("ban du 35 %", VaiTeTu.phanDay(8, 1), 0.35, 1e-9);
		Kiem.gan("ban yeu 20 %", VaiTeTu.phanDay(7, 1), 0.20, 1e-9);
		Kiem.gan("Te Tu thu hai do day yeu hon", VaiTeTu.phanDay(8, SoVai.phan(1)), 0.1575, 1e-9);
		Kiem.gan("Te Tu thu hai chuyen lua con 45 %", VaiTeTu.phanLua(0, false, SoVai.phan(1)), 0.063, 1e-9);
		Kiem.gan("hieu qua thap van du dung day", VaiTeTu.phanDay(5, 0.25), 0.10, 1e-9);
		Kiem.dung("ban yeu mot nguoi, ban du moi nguoi", VaiTeTu.soDay(7) == 1 && VaiTeTu.soDay(8) > 100, "");
		Kiem.dung("tam 12 va 20", VaiTeTu.tamDay(7) == 12 && VaiTeTu.tamDay(8) == 20, "");
	}

	private static void duLieu() {
		JsonObject o = Kho2.mot("vai", "te_tu");
		Kiem.dung("co tep vai/te_tu.json, het nhap", o != null && !o.has("nhap"), o != null);
		if (o == null) return;
		Kiem.dung("tro dung lop", Json2.chu(o, "lop", "").equals(VaiTeTu.class.getName()), Json2.chu(o, "lop", ""));
		Kiem.dung("so nen theo de xuat", Json2.so(o, "gay", 0) == 0.72 && Json2.so(o, "chiu", 0) == 0.92 && Json2.so(o, "ban_cong", 0) == 0.035 && Json2.so(o, "ban_song", 0) == 0.2, "");
		Set<String> ma = new HashSet<>();
		for (JsonObject c : Json2.ds(o, "chieu")) {
			String m = Json2.chu(c, "ma", "");
			ma.add(m);
			boolean lua = m.equals(VaiTeTu.CHUYEN_LUA);
			Kiem.dung(m + ": nhanh, hoi", Json2.chu(c, "nhanh", "").equals(lua ? "a" : "b") && Json2.nguyen(c, "hoi", 0) == (lua ? 180 : 280), c.get("hoi"));
		}
		Kiem.dung("ma chieu khop voi ma Java", ma.equals(Set.of(VaiTeTu.CHUYEN_LUA, VaiTeTu.GOI_SUONG)), ma);
		for (String t : List.of(VaiTeTu.TIENG_LUA, VaiTeTu.TIENG_CHAM, VaiTeTu.TIENG_GOI, VaiTeTu.TIENG_TRONG, VaiTeTu.TIENG_DEN, VaiTeTu.TIENG_DAY))
			Kiem.dung("co tieng " + t, BuiltInRegistries.SOUND_EVENT.containsKey(Identifier.withDefaultNamespace(t)), "");
		for (String h : List.of("wither", "poison", "freezing", "levitation", "slowness", "weakness", "blindness", "darkness", "mining_fatigue", "nausea", "hunger", "unluck", "glowing"))
			Kiem.dung("co hieu ung " + h, BuiltInRegistries.MOB_EFFECT.containsKey(Identifier.withDefaultNamespace(h)), "");
	}
}
