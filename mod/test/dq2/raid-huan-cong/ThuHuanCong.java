package dq2raid;

import chung.Kiem;
import com.google.gson.JsonObject;
import dq2nen.Kho2;
import dq2nen.Noi;
import dq2nen.SoTG;
import dq2nen.loi.Json2;
import dq2raid.MoRaid.KetQua;
import java.util.ArrayList;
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
import net.minecraft.world.phys.Vec3;

public class ThuHuanCong {
	/** Trận giả: không có thế giới, nên mọi người trong đội đều coi như đang vắng và công vào sổ nợ. */
	static class TranGia implements MoRaid.Tran {
		final Set<UUID> doi = new LinkedHashSet<>();
		final Map<String, Object> nho = new HashMap<>();
		final int soDot, tang;
		int dot = 1;

		TranGia(int soDot, int tang, UUID... ai) {
			this.soDot = soDot;
			this.tang = tang;
			doi.addAll(List.of(ai));
		}

		public UUID id() { return new UUID(7, 7); }
		public ServerLevel w() { return null; }
		public Noi.San san() { return null; }
		public List<ServerPlayer> nguoi() { return List.of(); }
		public Set<UUID> doi() { return doi; }
		public int dot() { return dot; }
		public int soDot() { return soDot; }
		public int tang() { return tang; }
		public String chienDich() { return ""; }
		public String he() { return "tro"; }
		public List<String> khe() { return new ArrayList<>(); }
		public int conSong() { return 0; }
		public Mob tha(String ma, int cua) { return null; }
		public void nhanHe(double mau, double st) {}
		public MoRaid.Diem diem(UUID ai) { return new MoRaid.Diem(); }
		public void dung(KetQua kq, String lyDo) {}
		public void bao(String chu) {}
		public Map<String, Object> nho() { return nho; }
	}

	/** Trận giả biết ai còn trong sân lúc hết trận. */
	static final class GiaSan extends TranGia implements MayTrang.Khung {
		final Set<UUID> trong;

		GiaSan(Set<UUID> trong, UUID... ai) {
			super(6, 2, ai);
			this.trong = trong;
		}

		public boolean conTrongSan(UUID ai) { return trong.contains(ai); }
		public void tuDay(UUID ai) {}
	}

	static long no(UUID ai, String k) {
		return SoTG.so(HuanCong.SO_NO).get(ai.toString()) instanceof JsonObject o ? Json2.nguyen(o, k, 0) : -1;
	}

	/** Đánh qua n đợt đúng thứ tự khung gọi. */
	static void danh(HuanCong h, TranGia t, int quaDot) {
		h.batDau(t);
		for (int d = 1; d <= quaDot; d++) {
			t.dot = d;
			h.moDot(t, d);
			h.nhip(t, d * 100);
			if (d < t.soDot) h.nghi(t, d);
		}
	}

	static void congVaSo() {
		Kiem.dung("mỗi đợt tầng 1 được 10, tầng cao được thêm", HuanCong.moiDot(1) == 10 && HuanCong.moiDot(4) == 16, HuanCong.moiDot(4));
		Kiem.dung("phần thêm theo tầng có trần", HuanCong.moiDot(100) == HuanCong.moiDot(21) && HuanCong.moiDot(0) == 10, HuanCong.moiDot(100));
		Kiem.dung("thua còn một nửa", HuanCong.tinh(4, 3, true) == HuanCong.tinh(4, 3, false) / 2 && HuanCong.tinh(4, 3, false) == 56, HuanCong.tinh(4, 3, true));
		Kiem.dung("không đợt nào thì không có công", HuanCong.tinh(0, 9, false) == 0 && HuanCong.dotDuoc(KetQua.THUA, 6, 0, 1) == 0, 0);

		HuanCong h = new HuanCong();
		UUID a = UUID.randomUUID(), b = UUID.randomUUID();
		TranGia thang = new TranGia(6, 3, a);
		danh(h, thang, 6);
		h.het(thang, KetQua.THANG);
		Kiem.dung("thắng 6 đợt tầng 3 được 84 và mở tầng 3", no(a, "cong") == 84 && no(a, "tang") == 3, no(a, "cong"));
		h.het(thang, KetQua.THANG);
		h.don(thang);
		Kiem.dung("gọi hết hai lần chỉ chia một lần", no(a, "cong") == 84, no(a, "cong"));

		TranGia thua = new TranGia(6, 1, b);
		danh(h, thua, 3);
		t4(h, thua);
		h.het(thua, KetQua.THUA);
		Kiem.dung("thua ở đợt 4: 3 đợt đã qua, giữ một nửa, không mở tầng", no(b, "cong") == 15 && no(b, "tang") == 0, no(b, "cong"));

		UUID c = UUID.randomUUID();
		TranGia rut = new TranGia(6, 1, c);
		danh(h, rut, 4);
		h.het(rut, KetQua.RUT);
		Kiem.dung("rút sau 4 đợt giữ nguyên công 4 đợt", no(c, "cong") == 40 && no(c, "tang") == 0, no(c, "cong"));

		UUID cu = UUID.randomUUID(), muon = UUID.randomUUID(), nghi = UUID.randomUUID();
		TranGia tre = new TranGia(6, 1, cu);
		danh(h, tre, 2);
		tre.doi.add(nghi); // vào giữa giờ nghỉ sau đợt 2
		h.nhip(tre, 250);
		tre.dot = 3;
		h.moDot(tre, 3);
		tre.doi.add(muon); // vào giữa đợt 3
		h.nhip(tre, 300);
		for (int d = 3; d <= 6; d++) {
			tre.dot = d;
			h.moDot(tre, d);
			if (d < 6) h.nghi(tre, d);
		}
		h.het(tre, KetQua.THANG);
		Kiem.dung("người vào muộn chỉ tính từ đợt mình có mặt", no(cu, "cong") == 60 && no(nghi, "cong") == 40 && no(muon, "cong") == 40,
			no(cu, "cong") + " " + no(nghi, "cong") + " " + no(muon, "cong"));

		UUID lai = UUID.randomUUID(), bo = UUID.randomUUID();
		GiaSan som = new GiaSan(Set.of(lai), lai, bo);
		danh(h, som, 6);
		h.het(som, KetQua.THANG);
		Kiem.dung("vào rồi bỏ đi không góp gì thì không có công, không mở tầng", no(lai, "cong") == 72 && no(lai, "tang") == 2 && no(bo, "cong") == -1, no(bo, "cong"));

		JsonObject so = new JsonObject();
		HuanCong.ghiNo(so, a, 20, 4);
		HuanCong.ghiNo(so, a, 5, 0);
		JsonObject o = so.getAsJsonObject(a.toString());
		Kiem.dung("sổ nợ cộng dồn công, giữ tầng cao nhất", Json2.nguyen(o, "cong", 0) == 25 && Json2.nguyen(o, "tang", 0) == 4, o);
		HuanCong.ghiNo(so, b, 0, 0);
		Kiem.dung("không có gì thì không ghi sổ", !so.has(b.toString()), so.size());

		Kiem.dung("câu báo thua nói rõ còn một nửa", HuanCong.loiKet(KetQua.THUA, 3, 1, 15).contains("một nửa"), HuanCong.loiKet(KetQua.THUA, 3, 1, 15));
		Kiem.dung("câu báo trận trắng không hứa công", !HuanCong.loiKet(KetQua.THUA, 0, 1, 0).contains("+"), HuanCong.loiKet(KetQua.THUA, 0, 1, 0));
	}

	/** Đợt 4 mở ra rồi thua giữa chừng. */
	static void t4(HuanCong h, TranGia t) {
		t.dot = 4;
		h.moDot(t, 4);
		h.nhip(t, 400);
	}

	static void luatDoi() {
		Kiem.dung("đủ công và còn lượt thì đổi được", HuanCong.lyDoKhongDoi(45, 45, 0, 2) == null, "45/45");
		Kiem.dung("thiếu công thì nói thiếu bao nhiêu", String.valueOf(HuanCong.lyDoKhongDoi(40, 45, 0, 2)).contains("5"), HuanCong.lyDoKhongDoi(40, 45, 0, 2));
		Kiem.dung("hết lượt ngày thì giàu cũng không đổi", HuanCong.lyDoKhongDoi(999, 45, 2, 2) != null, HuanCong.lyDoKhongDoi(999, 45, 2, 2));
		Kiem.dung("trần tính theo ngày game", HuanCong.daMuaHomNay(12, 2, 12) == 2 && HuanCong.daMuaHomNay(12, 2, 13) == 0, HuanCong.daMuaHomNay(12, 2, 13));

		Kiem.dung("đổi đồ trận: tay trống hay món đang mang đã hết thì mang luôn món mới", HuanCong.nenMang(false, 0), "0");
		Kiem.dung("còn món đang mang hoặc đang trong trận thì giữ nguyên", !HuanCong.nenMang(false, 2) && !HuanCong.nenMang(true, 0), "2");

		Set<UUID> choKeo = new LinkedHashSet<>();
		UUID nga = UUID.randomUUID();
		boolean lan1 = HuanCong.chinKeo(choKeo, nga, true), lan2 = HuanCong.chinKeo(choKeo, nga, true);
		Kiem.dung("bùa để người ấy nằm đúng một nhịp rồi mới kéo", !lan1 && lan2, lan1 + " " + lan2);
		Kiem.dung("đứng dậy rồi gục lại thì đếm từ đầu", !HuanCong.chinKeo(choKeo, nga, false) && !HuanCong.chinKeo(choKeo, nga, true), choKeo.size());

		Kiem.dung("dùng được khi đủ điều kiện", HuanCong.lyDoKhongDung(false, true, false, 1, true) == null, "ok");
		Kiem.dung("mỗi trận một lần", HuanCong.lyDoKhongDung(false, true, true, 3, true) != null, "da dung");
		Kiem.dung("không có món, hết món, ngoài sân, trận xong đều bị từ chối", HuanCong.lyDoKhongDung(false, false, false, 1, true) != null
			&& HuanCong.lyDoKhongDung(false, true, false, 0, true) != null && HuanCong.lyDoKhongDung(false, true, false, 1, false) != null
			&& HuanCong.lyDoKhongDung(true, true, false, 1, true) != null, 4);

		List<Vec3> ds = List.of(new Vec3(10, 0, 0), new Vec3(0, 0, 4), new Vec3(30, 0, 0));
		Kiem.dung("tháp bắn con gần nhất", HuanCong.chonGan(ds, Vec3.ZERO, 14) == 1, HuanCong.chonGan(ds, Vec3.ZERO, 14));
		Kiem.dung("ngoài tầm thì không bắn", HuanCong.chonGan(ds, Vec3.ZERO, 3) == -1 && HuanCong.chonGan(List.of(), Vec3.ZERO, 14) == -1, -1);
		Kiem.dung("đạn tháp mạnh theo tầng, có trần", HuanCong.satThuongThap(6, 1, 1) == 6 && HuanCong.satThuongThap(6, 1, 5) == 10
			&& HuanCong.satThuongThap(6, 1, 99) == 26, HuanCong.satThuongThap(6, 1, 99));
	}

	static void duLieu() {
		List<HuanCong.Mon> ds = HuanCong.danhSach(Kho2.tatCa("raid"));
		Kiem.dung("quầy có đúng 12 món", ds.size() == 12, ds.size());
		Set<String> tran = new LinkedHashSet<>(), thuTu = new LinkedHashSet<>();
		for (HuanCong.Mon m : ds) {
			thuTu.add(m.nhom());
			Kiem.dung(m.ma() + ": giá, trần ngày, biểu tượng", m.gia() > 0 && m.tranNgay() >= 1 && coMon(m.bieuTuong()), m.gia() + "/" + m.tranNgay());
			Kiem.dung(m.ma() + ": khoá hồ sơ hợp lệ", ("raid2.ngay." + m.ma()).matches("[a-z0-9_.]{1,48}"), m.ma());
			if (m.nhom().equals("tran")) {
				tran.add(m.tran());
				Kiem.dung(m.ma() + ": đồ trận không phát ra túi, một trận thắng tầng 1 mua được", m.nhan().isEmpty() && m.gia() <= HuanCong.tinh(5, 1, false), m.gia());
				continue;
			}
			Kiem.dung(m.ma() + ": có phần nhận, không phải đồ trận", m.tran().isEmpty() && m.nhan().size() == 1, m.nhan());
			for (var e : m.nhan().entrySet()) {
				Kiem.dung(m.ma() + ": số lượng khớp mô tả", e.getValue() > 0 && m.moTa().startsWith(e.getValue() + " "), e.getValue());
				if (m.nhom().equals("trang_tri")) Kiem.dung(m.ma() + ": vật trang trí có thật", e.getKey().startsWith("minecraft:") && coMon(e.getKey()), e.getKey());
				else {
					String nl = e.getKey().substring(3);
					Kiem.dung(m.ma() + ": nguyên liệu có thật, không bán đồ lên bậc cao", e.getKey().startsWith("nl:")
						&& Kho2.mot("bang", "nguyenlieu").getAsJsonObject("muc").has(nl) && !nl.equals("vat_chung") && !nl.equals("sap_rang_dong"), nl);
				}
			}
		}
		Kiem.dung("bốn đồ trận làm bốn việc khác nhau", tran.equals(Set.of("thuoc", "thap", "dung_day", "chuong")), tran);
		Kiem.dung("trang xếp đồ trận, nguyên liệu rồi trang trí", List.copyOf(thuTu).equals(List.of("tran", "nguyen_lieu", "trang_tri")), thuTu);
		Map<String, HuanCong.Mon> theo = new HashMap<>();
		ds.forEach(m -> theo.put(m.tran(), m));
		HuanCong.Mon thuoc = theo.get("thuoc"), thap = theo.get("thap"), buaDay = theo.get("dung_day"), chuong = theo.get("chuong");
		Kiem.dung("thuốc: số tim và giây khớp mô tả", thuoc.moTa().contains((int) thuoc.so("mau") / 2 + " tim") && thuoc.moTa().contains((int) thuoc.so("giay") + " giây"), thuoc.moTa());
		Kiem.dung("tháp: tầm khớp mô tả, nhịp chia hết cho nhịp trận", thap.moTa().contains((int) thap.so("tam") + " khối") && thap.so("nhip") >= 10 && thap.so("nhip") % 10 == 0
			&& thap.so("st") > 0 && thap.so("tam") <= 16, thap.so("nhip"));
		Kiem.dung("bùa: số tim khớp mô tả, có tầm cứu", buaDay.moTa().contains((int) buaDay.so("mau") / 2 + " tim") && buaDay.so("gan") > 0, buaDay.moTa());
		Kiem.dung("chuông: số giây khớp mô tả", chuong.so("giay") > 0 && chuong.moTa().contains((int) chuong.so("giay") + " giây"), chuong.moTa());
	}

	static boolean coMon(String id) {
		return BuiltInRegistries.ITEM.containsKey(Identifier.parse(id));
	}

	public static void main(String[] args) {
		Kiem.moGame();
		Kiem.moKho();
		congVaSo();
		luatDoi();
		duLieu();
		Kiem.xong();
	}
}
