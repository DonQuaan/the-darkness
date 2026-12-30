package dq2raid;

import chung.Kiem;
import com.google.gson.JsonObject;
import dq2nen.Kho2;
import dq2nen.Noi;
import dq2nen.SoTG;
import dq2raid.MoRaid.Diem;
import dq2raid.MoRaid.KetQua;
import dq2raid.RuongRaid.Cau;
import dq2raid.RuongRaid.Phieu;
import dq2raid.RuongRaid.Ruong;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;

/** Luật bốn rương và rút lui, chạy bằng trận giả (không có người chơi thật nên quà chỉ vào sổ). */
public class ThuRuong {
	static final UUID A = new UUID(1, 1), B = new UUID(2, 2), C = new UUID(3, 3);

	static class Gia implements MoRaid.Tran {
		final Set<UUID> doi = new LinkedHashSet<>();
		final Map<UUID, Diem> diem = new HashMap<>();
		final Map<String, Object> nho = new HashMap<>();
		final List<KetQua> dung = new ArrayList<>();
		int soDot = 6, tang = 1;

		Gia(UUID... ai) {
			doi.addAll(Arrays.asList(ai));
		}

		public UUID id() { return A; }
		public ServerLevel w() { return null; }
		public Noi.San san() { return null; }
		public List<ServerPlayer> nguoi() { return List.of(); }
		public Set<UUID> doi() { return doi; }
		public int dot() { return 1; }
		public int soDot() { return soDot; }
		public int tang() { return tang; }
		public String chienDich() { return ""; }
		public String he() { return "tro"; }
		public List<String> khe() { return new ArrayList<>(); }
		public int conSong() { return 0; }
		public Mob tha(String ma, int cua) { return null; }
		public void nhanHe(double mau, double st) {}
		public Diem diem(UUID ai) { return diem.computeIfAbsent(ai, k -> new Diem()); }
		public void dung(KetQua kq, String lyDo) { dung.add(kq); }
		public void bao(String chu) {}
		public Map<String, Object> nho() { return nho; }
	}

	/** Trận giả biết ai còn trong sân lúc hết trận. */
	static final class GiaSan extends Gia implements MayTrang.Khung {
		final Set<UUID> trong;

		GiaSan(Set<UUID> trong, UUID... ai) {
			super(ai);
			this.trong = trong;
		}

		public boolean conTrongSan(UUID ai) { return trong.contains(ai); }
		public void tuDay(UUID ai) {}
	}

	static long tong(UUID ai, Ruong r, String ma) {
		return RuongRaid.xem(SoTG.so(RuongRaid.SO), ai, r).getOrDefault(ma, 0L);
	}

	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		Cau c = RuongRaid.doc(Kho2.mot("coche", "bon_ruong_chien_loi_pham"), Kho2.mot("coche", "rut_lui_giu_phan"));

		// dữ liệu
		Kiem.dung("rút từ sau đợt 3, giữ 60 %, thua 25 %", c.tuDot() == 3 && c.rut() == 0.6 && c.thua() == 0.25, c.tuDot() + " " + c.rut() + " " + c.thua());
		JsonObject nl = Kho2.mot("bang", "nguyenlieu").getAsJsonObject("muc");
		List<String> sai = new ArrayList<>();
		for (Ruong r : Ruong.values()) {
			if (c.qua().get(r).isEmpty()) sai.add("rỗng " + r);
			for (var e : c.qua().get(r).entrySet()) {
				String ma = e.getKey();
				boolean co = ma.startsWith("nl:") ? nl.has(ma.substring(3))
					: BuiltInRegistries.ITEM.containsKey(Identifier.parse(ma)) && c.ten().containsKey(ma);
				if (!co || !(e.getValue() > 0)) sai.add(ma);
			}
			if (!BuiltInRegistries.ITEM.containsKey(Identifier.parse(r.mon))) sai.add(r.mon);
		}
		Kiem.dung("mã quà, tên tiếng Việt và biểu tượng đều có thật", sai.isEmpty(), sai);

		// hàm thuần
		long[] p = RuongRaid.chia(10, new double[] {3, 1, 0});
		Kiem.dung("chia theo công, không thừa không thiếu", p[0] == 8 && p[1] == 2 && p[2] == 0, Arrays.toString(p));
		p = RuongRaid.chia(7, new double[] {0, 0, 0});
		Kiem.dung("không ai có công thì chia đều", p[0] == 3 && p[1] == 2 && p[2] == 2, Arrays.toString(p));
		p = RuongRaid.chia(100, new double[] {0.1, 0.1, 0.1});
		Kiem.dung("phần lẻ không làm mất quà", p[0] + p[1] + p[2] == 100, Arrays.toString(p));
		Kiem.dung("đi một mình lấy trọn", RuongRaid.chia(5, new double[] {0})[0] == 5 && RuongRaid.chia(0, new double[] {1})[0] == 0, "");
		Kiem.dung("thắng tính đủ đợt, còn lại tính đợt đã dọn",
			RuongRaid.daQua(KetQua.THANG, 6, 5) == 6 && RuongRaid.daQua(KetQua.RUT, 6, 3) == 3 && RuongRaid.daQua(KetQua.THUA, 6, 0) == 0, "");
		Kiem.gan("số quà theo đợt", RuongRaid.luong(2, 4, 1, 1), 8, 1e-9);
		Kiem.gan("tầng 4 gấp đôi tầng 1", RuongRaid.luong(2, 4, 4, 1), 16, 1e-9);
		Kiem.gan("rút giữ 60 %", RuongRaid.phanGiu(KetQua.RUT, c), 0.6, 1e-9);
		Kiem.gan("thua giữ 25 %", RuongRaid.phanGiu(KetQua.THUA, c), 0.25, 1e-9);
		Kiem.dung("quá nửa nghĩa là hơn một nửa",
			RuongRaid.quaNua(1, 1) && !RuongRaid.quaNua(1, 2) && RuongRaid.quaNua(2, 3) && !RuongRaid.quaNua(2, 4) && !RuongRaid.quaNua(0, 0), "");
		Kiem.dung("phiếu của người đã rời sân không tính", RuongRaid.demPhieu(Set.of(A, B), List.of(B, C)) == 1, "");

		Map<UUID, Diem> d = new HashMap<>();
		for (UUID u : List.of(A, B, C)) d.put(u, new Diem());
		d.get(A).gay = 900;
		d.get(B).gay = 100;
		d.get(B).chiu = 80;
		d.get(C).tro = 20;
		var chia = RuongRaid.chiaRuong(c, List.of(A, B, C), d::get, 6, 1, 1, () -> 0.99);
		long thA = chia.get(A).get(Ruong.CONG).get("nl:than_hon"), thB = chia.get(B).get(Ruong.CONG).getOrDefault("nl:than_hon", 0L);
		Kiem.dung("gây nhiều hơn thì Rương Công đầy hơn", thA == 8 && thB == 1, thA + " " + thB);
		Kiem.dung("người không gây gì không có Rương Công", !chia.get(C).containsKey(Ruong.CONG), chia.get(C).keySet());
		Kiem.dung("chỉ người chịu đòn có Rương Thủ", chia.get(B).containsKey(Ruong.THU) && !chia.get(A).containsKey(Ruong.THU), "");
		Kiem.dung("chỉ người đỡ bạn có Rương Trợ", chia.get(C).containsKey(Ruong.TRO) && !chia.get(A).containsKey(Ruong.TRO), "");
		Kiem.dung("Rương Cả đội ai cũng bằng nhau",
			chia.get(A).get(Ruong.DOI).equals(chia.get(B).get(Ruong.DOI)) && chia.get(B).get(Ruong.DOI).equals(chia.get(C).get(Ruong.DOI)), chia.get(A).get(Ruong.DOI));
		var thua = RuongRaid.chiaRuong(c, List.of(A, B, C), d::get, 1, 1, 0.25, () -> 0.99);
		Kiem.dung("thua ở đợt đầu vẫn có phần chung", thua.get(C).get(Ruong.DOI).get("nl:tro_canh") >= 1, thua.get(C));
		Kiem.dung("chưa qua đợt nào thì rỗng", RuongRaid.chiaRuong(c, List.of(A), d::get, 0, 1, 1, () -> 0).get(A).isEmpty(), "");

		// bỏ phiếu rút
		RuongRaid r = new RuongRaid();
		List<UUID> ba = List.of(A, B, C);
		Gia t = new Gia(A, B, C);
		Kiem.dung("đang đánh thì không rút được", RuongRaid.boPhieu(t, A, ba, c) == Phieu.CHUA_LUC, t.dung);
		r.nghi(t, 2);
		Kiem.dung("nghỉ sau đợt 2 chưa được rút", RuongRaid.boPhieu(t, A, ba, c) == Phieu.CHUA_LUC, t.dung);
		r.moDot(t, 3);
		r.nghi(t, 3);
		Kiem.dung("chưa ai bấm thì không xin thêm giờ", r.nghiXong(t), "");
		Kiem.dung("một trên ba chưa đủ", RuongRaid.boPhieu(t, A, ba, c) == Phieu.GHI && t.dung.isEmpty(), t.dung);
		Kiem.dung("có người muốn rút thì xin thêm giờ nghỉ", !r.nghiXong(t), "");
		Kiem.dung("bấm hai lần không thành hai phiếu", RuongRaid.boPhieu(t, A, ba, c) == Phieu.DA_BO && t.dung.isEmpty(), t.dung);
		r.moDot(t, 4);
		r.nghi(t, 4);
		Kiem.dung("phiếu cũ mất khi sang đợt mới", RuongRaid.boPhieu(t, B, ba, c) == Phieu.GHI && t.dung.isEmpty(), t.dung);
		Kiem.dung("người ngoài sân không bỏ phiếu được", RuongRaid.boPhieu(t, new UUID(9, 9), ba, c) == Phieu.CHUA_LUC, "");
		Kiem.dung("hai trên ba thì rút", RuongRaid.boPhieu(t, C, ba, c) == Phieu.RUT && t.dung.equals(List.of(KetQua.RUT)), t.dung);
		Kiem.dung("rút rồi thì không gọi dừng lần nữa", RuongRaid.boPhieu(t, A, ba, c) == Phieu.CHUA_LUC && t.dung.size() == 1, t.dung);

		// hết trận ghi sổ rồi mở rương
		t.diem(A).gay = 100;
		r.het(t, KetQua.RUT);
		long kc = tong(A, Ruong.DOI, "nl:tro_canh");
		Kiem.dung("rút sau đợt 4: 4 Tro Canh x 4 đợt x 60 % làm tròn lên", kc == 10 && tong(C, Ruong.DOI, "nl:tro_canh") == 10, kc);
		r.het(t, KetQua.RUT);
		Kiem.dung("một trận chỉ chia một lần", tong(A, Ruong.DOI, "nl:tro_canh") == kc, tong(A, Ruong.DOI, "nl:tro_canh"));
		Gia t2 = new Gia(A);
		t2.soDot = 5;
		r.nghi(t2, 4);
		r.moDot(t2, 5);
		r.het(t2, KetQua.THANG);
		Kiem.dung("trận sau cộng dồn vào cùng rương", tong(A, Ruong.DOI, "nl:tro_canh") == kc + 20, tong(A, Ruong.DOI, "nl:tro_canh"));
		Gia t3 = new Gia(new UUID(7, 7));
		r.het(t3, KetQua.THUA);
		Kiem.dung("thua ở đợt đầu không ghi gì", !SoTG.so(RuongRaid.SO).has(new UUID(7, 7).toString()), "");

		JsonObject so = SoTG.so(RuongRaid.SO);
		Map<String, Long> lay = RuongRaid.lay(so, A, Ruong.DOI);
		Kiem.dung("mở rương lấy đủ", lay.get("nl:tro_canh") == kc + 20, lay);
		Kiem.dung("mở lần nữa là trống", RuongRaid.lay(so, A, Ruong.DOI).isEmpty(), "");
		Kiem.dung("rương khác còn nguyên", !RuongRaid.xem(so, A, Ruong.CONG).isEmpty(), so.get(A.toString()));
		for (Ruong x : Ruong.values()) RuongRaid.lay(so, A, x);
		Kiem.dung("lấy hết thì bỏ tên khỏi sổ", !so.has(A.toString()), so.keySet());
		// giờ nghỉ: phiếu tính theo người còn đứng được
		Gia mot = new Gia(A);
		r.nghi(mot, 3);
		Kiem.dung("đi một mình bấm là rút", RuongRaid.boPhieu(mot, A, List.of(A), c) == Phieu.RUT && mot.dung.equals(List.of(KetQua.RUT)), mot.dung);
		Gia hai = new Gia(A, B);
		r.nghi(hai, 3);
		Kiem.dung("hai người thì một phiếu chưa đủ", RuongRaid.boPhieu(hai, A, List.of(A, B), c) == Phieu.GHI && hai.dung.isEmpty(), hai.dung);
		Kiem.dung("bạn gục hay thoát thì bấm lại là đủ", RuongRaid.boPhieu(hai, A, List.of(A), c) == Phieu.RUT && hai.dung.equals(List.of(KetQua.RUT)), hai.dung);
		Kiem.dung("không còn ai đứng thì không rút được", RuongRaid.boPhieu(new Gia(A), A, List.of(), c) == Phieu.CHUA_LUC, "");
		UUID d4 = new UUID(4, 4);
		Gia t4 = new Gia(d4);
		r.nghi(t4, 2);
		r.moDot(t4, 3);
		r.het(t4, KetQua.THUA);
		Kiem.dung("thua ở đợt 3 giữ 25 % của hai đợt đã dọn", tong(d4, Ruong.DOI, "nl:tro_canh") == 2 && tong(d4, Ruong.DOI, "minecraft:diamond") == 1,
			RuongRaid.xem(SoTG.so(RuongRaid.SO), d4, Ruong.DOI));

		// rời trận sớm: góp đủ sức mới có phần
		UUID o = new UUID(5, 1), rot = new UUID(5, 2), bo = new UUID(5, 3);
		GiaSan t5 = new GiaSan(Set.of(o), o, rot, bo);
		t5.diem(o).gay = 900;
		t5.diem(rot).chiu = 300;
		t5.diem(bo).gay = 10;
		r.nghi(t5, 5);
		r.het(t5, KetQua.THANG);
		Kiem.dung("rớt mạng mà đã góp sức vẫn có rương, vào rồi bỏ đi thì không", tong(o, Ruong.DOI, "nl:tro_canh") == 24 && tong(rot, Ruong.DOI, "nl:tro_canh") == 24
			&& !SoTG.so(RuongRaid.SO).has(bo.toString()), SoTG.so(RuongRaid.SO).keySet());
		Kiem.dung("câu của Rương Cả đội nói đúng luật chia", Ruong.DOI.cach.contains("tới cuối") && Ruong.DOI.cach.contains("góp sức"), Ruong.DOI.cach);

		// trao món: gom lâu ngày vẫn phải trao được
		Kiem.dung("món chia từng chồng", RuongRaid.cacLuot("minecraft:diamond", 200).equals(List.of(64, 64, 64, 8)), RuongRaid.cacLuot("minecraft:diamond", 200));
		Kiem.dung("nguyên liệu trao một lượt", RuongRaid.cacLuot("nl:tro_canh", 5000).equals(List.of(5000)), RuongRaid.cacLuot("nl:tro_canh", 5000));
		Kiem.dung("số không hay số âm thì không trao", RuongRaid.cacLuot("minecraft:diamond", 0).isEmpty() && RuongRaid.cacLuot("nl:tro_canh", -3).isEmpty(), "");

		// câu cuối trận
		String thuaSo = RuongRaid.loiBao(KetQua.THUA, 2, c, true), rutTay = RuongRaid.loiBao(KetQua.RUT, 4, c, false);
		Kiem.dung("thua thì nói còn giữ bao nhiêu và mở ở đâu", thuaSo.contains("25 %") && thuaSo.contains("2 đợt") && thuaSo.contains("Rương raid"), thuaSo);
		Kiem.dung("không dùng rương thì không bảo mở Sổ", rutTay.contains("60 %") && !rutTay.contains("Sổ"), rutTay);
		Kiem.xong();
	}
}
