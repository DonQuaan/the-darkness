package dq2quai;

import chung.Kiem;
import com.google.gson.JsonObject;
import dq2nen.He;
import dq2nen.Kho2;
import dq2nen.Khoi2;
import dq2nen.Vung;
import dq2nen.loi.Json2;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.ToLongFunction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

/** Sổ săn loài, kháng và thích nghi, đột biến: phần tính và dữ liệu thật của 2.0. */
public class ThuQuaiDiaChi {
	/** Lớp nết được dựng theo tên lúc chạy; nêu ở đây để bộ thử biên dịch kèm. */
	static final List<Class<? extends Net>> NET_CAN = List.of(NetNoKhiChet.class, NetDeVung.class, NetDayLui.class, NetLaoToi.class,
		NetGiapTruoc.class, NetKeoGan.class, NetManhMua.class, NetHutMau.class);

	public static void main(String[] a) throws Exception {
		Kiem.moGame();
		Kiem.moKho();
		so();
		trangSo();
		khang();
		dotBien();
		for (String lop : Json2.dsChu(Kho2.mot("dangky", "quai-dia-chi"), "lop"))
			Kiem.dung("lớp đăng ký dựng được: " + lop, Khoi2.dung(lop) instanceof dq2nen.Goi2, lop);
		Kiem.xong();
	}

	private static void so() {
		Map<String, JsonObject> quai = Kho2.tatCa("quai");
		int tong = 0;
		List<String> trong = new ArrayList<>(), lanHien = new ArrayList<>();
		Set<String> khongTrung = new TreeSet<>();
		for (String v : Vung.TAT) {
			List<String> ds = SoSan.cuaVung(quai, v), san = SoSan.canSan(quai, v);
			tong += ds.size();
			if (san.isEmpty()) trong.add(v);
			if (!ds.subList(0, san.size()).equals(san) || san.stream().anyMatch(m -> SoSan.hien(quai.get(m)))) lanHien.add(v);
		}
		quai.forEach((ma, o) -> {
			String than = o.get("than").getAsString();
			if (!BuiltInRegistries.ITEM.containsKey(Identifier.parse(SoSan.hinh(than)))) khongTrung.add(than);
		});
		Kiem.dung("mọi loài nằm trong đúng một trang vùng", tong == quai.size() && tong > 0, tong + "/" + quai.size());
		Kiem.dung("vùng nào cũng có loài để săn", trong.isEmpty(), trong);
		Kiem.dung("loài hiền xếp cuối, không tính vào mốc", lanHien.isEmpty(), lanHien);
		Kiem.dung("thân nào cũng có hình món có thật", khongTrung.isEmpty(), khongTrung);

		List<SoSan.Nac> nac = SoSan.cacNac();
		Kiem.dung("mốc 1, 10, 50", nac.get(0).moc() == 1 && nac.get(1).moc() == 10 && nac.get(2).moc() == 50, nac);
		JsonObject nl = Kho2.mot("bang", "nguyenlieu").getAsJsonObject("muc");
		Kiem.dung("quà mốc là nguyên liệu có thật", nac.stream().allMatch(n -> n.so() > 0 && n.qua().startsWith("nl:") && nl.has(n.qua().substring(3))), nac);

		List<String> ds = List.of("a", "b");
		ToLongFunction<String> dem = m -> m.equals("a") ? 50 : 10;
		Kiem.dung("đếm loài đạt mốc", SoSan.daDat(ds, dem, 50) == 1 && SoSan.daDat(ds, dem, 10) == 2, SoSan.daDat(ds, dem, 50));
		Kiem.gan("cả vùng tới mốc hai", SoSan.bacVung(ds, dem, nac), 2, 0);
		Kiem.gan("thiếu một loài thì chưa mốc nào", SoSan.bacVung(ds, m -> m.equals("a") ? 99 : 0, nac), 0, 0);
		Kiem.gan("vùng không có loài thì không quà", SoSan.bacVung(List.of(), dem, nac), 0, 0);
		Kiem.dung("báo đúng lúc qua mốc", SoSan.vuaQua(9, 10, 10) && SoSan.vuaQua(10, 10, 10) && SoSan.vuaQua(9, 11, 10)
			&& !SoSan.vuaQua(10, 11, 10) && !SoSan.vuaQua(8, 9, 10), "10");
		Kiem.dung("thuộc loài mới đau hơn", SoSan.gay(49, 50, 1.05) == 1 && SoSan.gay(50, 50, 1.05) == 1.05, SoSan.gay(50, 50, 1.05));
		Kiem.gan("số trang bị ép vào khoảng", SoSan.kepTrang(9, 32) * 100 + SoSan.kepTrang(-1, 32) * 10 + SoSan.kepTrang(1, 0), 300, 0);
		SoSan.Xem x = SoSan.docNut("v:sa_mac:2");
		Kiem.dung("đọc nút trang vùng", x != null && x.vung().equals("sa_mac") && x.trang() == 2, x);
		Kiem.dung("nút lạ bị bỏ", SoSan.docNut("v:sao_hoa:0") == null && SoSan.docNut("v:sa_mac:x") == null && SoSan.docNut("goc") == null
			&& SoSan.docNut("v:sa_mac:99999") == null, "null");
	}

	private static void trangSo() {
		List<SoSan.Nac> nac = SoSan.cacNac();
		Map<String, JsonObject> quai = Kho2.tatCa("quai");
		JsonObject o = quai.get("q_sa_mac_nguoi_nam_cat");
		List<String> c0 = SoSan.dong(o, 0, nac), c1 = SoSan.dong(o, 1, nac), c10 = SoSan.dong(o, 10, nac), c50 = SoSan.dong(o, 50, nac);
		Kiem.dung("chưa hạ thì chưa biết tên", !String.join(" ", c0).contains("Kẻ Nằm Cát") && c0.get(1).startsWith("Nơi gặp"), c0);
		Kiem.dung("1 lần: tên, chưa có cách đánh", c1.getFirst().startsWith("Kẻ Nằm Cát") && !c1.contains(o.get("y_tuong").getAsString()), c1);
		Kiem.dung("10 lần: cách đánh và điểm yếu, chưa có chiến lợi phẩm", c10.contains(o.get("y_tuong").getAsString())
			&& c10.stream().anyMatch(s -> s.startsWith("Điểm yếu")) && c10.stream().noneMatch(s -> s.startsWith("Chiến lợi phẩm")), c10.size());
		Kiem.dung("50 lần: chiến lợi phẩm và hệ khắc", c50.stream().anyMatch(s -> s.contains("Cát Mịn Đêm"))
			&& c50.getLast().contains("hệ Gai, sợ món hệ Tro"), c50.getLast());
		JsonObject ban = quai.values().stream().filter(SoSan::hien).findFirst().orElseThrow();
		Kiem.dung("loài hiền hiện ngay", SoSan.dong(ban, 0, nac).getFirst().equals(ban.get("ten").getAsString()), SoSan.dong(ban, 0, nac).getFirst());
		Kiem.dung("hệ nào cũng có hệ khắc nó", He.TAM_HE.stream().noneMatch(h -> SoSan.heKhac(h).isEmpty()), He.TAM_HE);
		Kiem.dung("báo mốc nói người chơi là bên hạ", SoSan.baoMoc("Kẻ Nằm Cát", 10).contains("bạn đã hạ 10 con Kẻ Nằm Cát"), SoSan.baoMoc("Kẻ Nằm Cát", 10));

		int nang = 0, khoi = 0;
		for (String v : Vung.TAT) {
			List<String> ds = SoSan.cuaVung(quai, v);
			for (int i = 0; i < ds.size(); i += SoSan.MOI_TRANG) {
				int byteTrang = 0, soKhoi = 3;
				for (String ma : ds.subList(i, Math.min(ds.size(), i + SoSan.MOI_TRANG))) for (String s : SoSan.dong(quai.get(ma), 50, nac)) {
					byteTrang += s.getBytes(StandardCharsets.UTF_8).length + 80;
					soKhoi++;
				}
				nang = Math.max(nang, byteTrang);
				khoi = Math.max(khoi, soKhoi);
			}
		}
		Kiem.dung("trang nặng nhất vẫn trong trần màn hình", nang < 28_000 && khoi <= 200, nang + " byte, " + khoi + " khối");
	}

	private static void khang() {
		Khang.So so = Khang.So.doc(SoSan.so("khang_va_thich_nghi"));
		Kiem.dung("số kháng đọc từ tệp", so.nho() == 12000 && so.cach() == 10 && so.mien() == 8 && so.toiDa() == 0.15, so);
		Khang.Chuoi c = Khang.sau(null, "tro", 100, so);
		Khang.Chuoi don = Khang.sau(c, "tro", 105, so);
		Kiem.dung("đòn dồn dập chỉ tính một nấc", don.dem() == 1 && don.luc() == 105, don);
		Kiem.gan("đủ giãn cách thì thêm nấc", Khang.sau(don, "tro", 110, so).dem(), 2, 0);
		Kiem.gan("đổi hệ là hết", Khang.sau(new Khang.Chuoi("tro", 30, 100, 100), "loi", 110, so).dem(), 1, 0);
		Kiem.gan("nghỉ quá mười phút thì quên", Khang.sau(new Khang.Chuoi("tro", 30, 100, 100), "tro", 12101, so).dem(), 1, 0);
		Kiem.gan("đúng mười phút vẫn còn nhớ", Khang.sau(new Khang.Chuoi("tro", 30, 100, 100), "tro", 12100, so).dem(), 31, 0);
		Kiem.gan("mấy nấc đầu chưa giảm", so.con(8), 1, 1e-9);
		Kiem.gan("giảm dần", so.con(13), 0.95, 1e-9);
		Kiem.gan("không giảm quá 15 %", so.con(500), 0.85, 1e-9);
		JsonObject la = new JsonObject();
		Kiem.dung("thiếu số thì dùng mặc định", Khang.So.doc(la).equals(so), Khang.So.doc(la));
		la.addProperty("buoc", -1);
		la.addProperty("toi_da", 9);
		Khang.So kep = Khang.So.doc(la);
		Kiem.dung("số lạ bị ép, không bao giờ tăng đòn hay giảm quá 15 %", kep.buoc() == 0 && kep.toiDa() == 0.15 && kep.con(500) == 1, kep);

		// cả một chuỗi đánh dài: báo đúng ba lần (khắc, bắt đầu quen, chai hẳn)
		Khang.Chuoi cu = null;
		List<String> bao = new ArrayList<>();
		for (int t = 0; t < 600; t += 10) {
			Khang.Chuoi moi = Khang.sau(cu, "tro", t, so);
			String noi = Khang.loiNhan(cu, moi, 1.25, so, "Tro");
			if (noi != null) bao.add(noi);
			cu = moi;
		}
		Kiem.dung("chuỗi dài báo ba lần", bao.size() == 3 && bao.get(0).contains("khắc loài này") && bao.get(1).contains("đang quen") && bao.get(2).contains("đã chai"), bao);
		Kiem.dung("đòn dồn ngay đầu chuỗi không báo lại", Khang.loiNhan(c, don, 1.25, so, "Tro") == null, "im");
		Kiem.dung("không khắc, không quen thì im", Khang.loiNhan(null, c, 1, so, "Tro") == null, "im");
		Kiem.dung("loài khắc món thì báo đổi", Khang.loiNhan(null, c, 0.85, so, "Tro").contains("đổi sang hệ khác"), "0.85");
		Kiem.gan("tro khắc gai", He.cua("tro").nhan("gai"), 1.25, 0);
		long coHe = Kho2.tatCa("vukhi").values().stream().filter(v -> He.TAM_HE.contains(Json2.chu(v, "he", ""))).count();
		Kiem.dung("món 2.0 có khai hệ", coHe > 0, coHe);
	}

	private static void dotBien() {
		Kiem.gan("tỉ lệ 6 %", DotBien.tiLe(), 0.06, 1e-9);
		Kiem.dung("trời yên, xa dung nham thì không", DotBien.canh(false, false, false, false) == null, "null");
		Kiem.dung("thứ tự ưu tiên cảnh", DotBien.canh(true, true, false, true) == DotBien.Canh.DUNG_NHAM && DotBien.canh(false, true, false, true) == DotBien.Canh.DONG
			&& DotBien.canh(false, false, true, false) == DotBien.Canh.TUYET && DotBien.canh(false, false, false, true) == DotBien.Canh.MUA, "4 cảnh");
		for (DotBien.Canh c : DotBien.Canh.values()) {
			Kiem.dung("nết của cảnh " + c + " có thật", c.net.size() == 2 && !c.net.get(0).equals(c.net.get(1)) && c.net.stream().allMatch(n -> SoQuai.net(n) != null && NET_CAN.contains(SoQuai.net(n).getClass())), c.net);
			Kiem.dung("thẻ cảnh đọc lại được " + c, DotBien.canhCua(Set.of(DotBien.DA_QUAY, c.the())) == c && c.the().matches("dq2\\.db\\.[a-z_]+"), c.the());
		}
		Kiem.dung("con đã quay mà trượt thì không có cảnh", DotBien.canhCua(Set.of(DotBien.DA_QUAY)) == null, "null");
		Kiem.dung("con lồng và con trong trận không quay", !DotBien.duocQuay(Set.of("quantri.spawner")) && !DotBien.duocQuay(Set.of("dq2raid"))
			&& DotBien.duocQuay(Set.of("dq2.quai.q_sa_mac_nguoi_nam_cat")), "thẻ");
		long dich = Kho2.tatCa("quai").values().stream().filter(DotBien::dich).count();
		Kiem.dung("chỉ loài thù địch đột biến", dich > 0 && Kho2.tatCa("quai").values().stream().noneMatch(o -> SoSan.hien(o) && DotBien.dich(o)), dich);
	}
}
