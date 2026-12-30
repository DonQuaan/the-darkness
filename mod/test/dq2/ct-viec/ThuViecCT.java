package dq2congtrinh;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.Kho2;
import dq2nen.loi.Json2;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;

/** Khung việc trong công trình: mốc theo hướng quay, hồi mở lại, số thưởng, máy trạng thái của sân boss và ổ quái, cách bốc boss và loài. */
public class ThuViecCT {
	public static void main(String[] a) throws Exception {
		Kiem.moGame();
		Kiem.moKho();
		mocQuay();
		hoiMoLai();
		thuong();
		boPhien();
		sanBoss();
		bocBoss();
		oQuai();
		loai();
		caoSan();
		nguoiNhan();
		huong();
		khuonThat();
		boBien();
		sanBien();
		khoiMoc();
		dangKy();
		Kiem.xong();
	}

	private static JsonObject o(String s) {
		return JsonParser.parseString(s).getAsJsonObject();
	}

	/** Khuôn 7 x 5 x 11, hộp đặt ở (100, 60, -200); quay lẻ thì hai cạnh đổi chỗ. */
	private static void mocQuay() {
		JsonObject t = o("{\"moc\":{\"be\":[[1,2,3],[6,1,10]]},\"kich_thuoc\":[7,5,11]}");
		Vec3[] can = {new Vec3(101.5, 62, -196.5), new Vec3(107.5, 62, -198.5), new Vec3(105.5, 62, -192.5), new Vec3(103.5, 62, -194.5)};
		for (int q = 0; q < 4; q++) {
			int x = q % 2 == 0 ? 7 : 11, z = q % 2 == 0 ? 11 : 7;
			var c = new KieuViec.Cho(null, "k", "t_1", t, new BoundingBox(100, 60, -200, 100 + x - 1, 64, -200 + z - 1), q);
			List<Vec3> m = c.moc("be");
			Kiem.dung("mốc quay " + q * 90 + " độ", m.size() == 2 && m.getFirst().distanceTo(can[q]) < 1e-9, m);
			Kiem.dung("mốc ở góc khuôn vẫn trong hộp, quay " + q * 90, ViecCT.xa(c.hop(), m.get(1)) == 0, m.get(1));
			Kiem.dung("loại mốc không khai thì rỗng", c.moc("boss").isEmpty(), "");
		}
	}

	private static void hoiMoLai() {
		JsonObject so = new JsonObject();
		Kiem.dung("chưa xong lần nào thì mở", ViecCT.conNgay(so, "a|1|2|3", 40) == 0, "");
		ViecCT.ghiNgay(so, "a|1|2|3", 40);
		int[] con = new int[5];
		for (int i = 0; i < 5; i++) con[i] = ViecCT.conNgay(so, "a|1|2|3", 40 + i);
		Kiem.dung("xong ngày 40 thì mở lại ngày 43", con[0] == 3 && con[1] == 2 && con[2] == 1 && con[3] == 0 && con[4] == 0, List.of(con[0], con[1], con[2], con[3], con[4]));
		Kiem.dung("công trình khác không dính hồi", ViecCT.conNgay(so, "b|1|2|3", 40) == 0, "");
		Kiem.dung("đồng hồ chỉnh lùi thì không khoá mãi", ViecCT.conNgay(so, "a|1|2|3", 5) == 0, "");
		ViecCT.ghiNgay(so, "b|1|2|3", 42);
		Kiem.dung("dòng còn hồi được giữ khi ghi dòng khác", so.has("a|1|2|3") && so.size() == 2, so);
		ViecCT.ghiNgay(so, "c|1|2|3", 43);
		Kiem.dung("nơi hết hồi vẫn còn trong sổ (trạm, tái chiếm hỏi sổ này) mà không bị khoá", so.has("a|1|2|3") && so.size() == 3 && ViecCT.conNgay(so, "a|1|2|3", 43) == 0, so);
		ViecCT.ghiNgay(so, "a|1|2|3", 50);
		Kiem.dung("xong lần nữa thì hồi tính từ ngày mới", ViecCT.conNgay(so, "a|1|2|3", 51) == 2 && so.size() == 3, so);
	}

	private static void thuong() {
		int[] can = {9, 14, 19, 24};
		for (int h = 1; h <= 4; h++) {
			Kiem.dung("rương hạng " + h + " thì " + can[h - 1], ViecCT.soThuong(h) == can[h - 1], ViecCT.soThuong(h));
			for (String k : List.of("o_quai", "di_tich", "hiem", "bia")) {
				int tong = ViecCT.phanThuong(k, h).values().stream().mapToInt(x -> x).sum();
				Kiem.dung("tổng nguyên liệu " + k + " hạng " + h, tong == can[h - 1], ViecCT.phanThuong(k, h));
			}
		}
		Kiem.dung("ổ quái cho Đồng Ấn và Than Hồn", ViecCT.phanThuong("o_quai", 2).equals(Map.of("dong_an", 11, "than_hon", 3)), "");
		Kiem.dung("di tích, bia cho Trang Sử", ViecCT.phanThuong("di_tich", 1).keySet().equals(Set.of("trang_su")) && ViecCT.phanThuong("bia", 1).keySet().equals(Set.of("trang_su")), "");
		Kiem.dung("hiểm địa cho Đồng Ấn", ViecCT.phanThuong("hiem", 1).keySet().equals(Set.of("dong_an")), "");
		Kiem.dung("sân boss, làng không cho thêm nguyên liệu", ViecCT.phanThuong("san_boss", 3).isEmpty() && ViecCT.phanThuong("lang", 3).isEmpty(), "");
		Kiem.dung("hạng ghi sai không cho số âm hay số khổng lồ", ViecCT.soThuong(-9) == 9 && ViecCT.soThuong(999) == 29, "");
		JsonObject nl = Kho2.mot("bang", "nguyenlieu").getAsJsonObject("muc");
		boolean co = true;
		for (String k : List.of("o_quai", "di_tich", "hiem", "bia")) for (String m : ViecCT.phanThuong(k, 1).keySet()) co &= nl.has(m);
		Kiem.dung("mã nguyên liệu có thật trong bảng", co, "");
	}

	private static void boPhien() {
		BoundingBox h = new BoundingBox(0, 60, 0, 9, 69, 9);
		Kiem.dung("trong hộp là 0", ViecCT.xa(h, new Vec3(9.9, 60, 0.1)) == 0, "");
		Kiem.gan("cách theo một trục", ViecCT.xa(h, new Vec3(110, 65, 5)), 100, 1e-9);
		Kiem.gan("cách theo hai trục", ViecCT.xa(h, new Vec3(13, 65, -4)), 5, 1e-9);
		Kiem.dung("vắng chưa đủ 60 giây thì giữ", !ViecCT.nenBo(1190, 20), "");
		Kiem.dung("vắng đủ 60 giây thì bỏ", ViecCT.nenBo(1200, 20), "");
		Kiem.dung("mọi người đi quá 96 khối thì bỏ ngay", ViecCT.nenBo(10, 96.5) && !ViecCT.nenBo(10, 96), "");
		Kiem.dung("không còn ai trong chiều thì bỏ", ViecCT.nenBo(0, Double.MAX_VALUE), "");
		List<Vec3> v = ViecCT.vong(new Vec3(5, 61, 5), 4, 4);
		boolean deu = v.size() == 4;
		for (Vec3 x : v) deu &= Math.abs(x.distanceTo(new Vec3(5, 61, 5)) - 4) < 1e-9;
		Kiem.dung("bốn điểm cách đều tâm", deu, v);
		Kiem.dung("vòng mốc nằm gọn trong hộp to nhỏ", ViecCT.banKinh(new BoundingBox(0, 0, 0, 46, 17, 46)) == 11.75 && ViecCT.banKinh(new BoundingBox(0, 0, 0, 200, 9, 200)) == 12, "");
	}

	private static void sanBoss() {
		var m = new ViecBoss.May();
		Kiem.dung("đốt từng bệ", m.thap(0) && m.thap(2) && m.thap(3) && m.soSang() == 3, m.soSang());
		Kiem.dung("bệ đã cháy, bệ không có thì không tính", !m.thap(0) && !m.thap(4) && !m.thap(-1) && m.soSang() == 3, m.soSang());
		boolean som = false;
		for (int i = 0; i < 100; i++) som |= m.nhip();
		Kiem.dung("ba bệ thì boss không ra", !som && m.buoc() == ViecBoss.May.Buoc.THAP, m.buoc());
		m.thap(1);
		int n = 1;
		while (!m.nhip() && n < 100) n++;
		Kiem.dung("đủ bốn bệ thì 3 giây sau boss ra", n == ViecBoss.May.CHO_RA, n);
		Kiem.dung("gọi hụt lần đầu thì lửa còn", !m.daGoi(false) && m.soSang() == 4, "");
		n = 1;
		while (!m.nhip() && n < 100) n++;
		Kiem.dung("thử lại sau 5 giây", n == ViecBoss.May.CHO_LAI, n);
		Kiem.dung("ra được thì vào trận", !m.daGoi(true) && m.buoc() == ViecBoss.May.Buoc.DANH && !m.nhip() && !m.thap(0), m.buoc());
		m.het(false);
		Kiem.dung("boss bỏ đi thì lửa tắt, đốt lại được", m.buoc() == ViecBoss.May.Buoc.THAP && m.soSang() == 0 && m.thap(0), m.buoc());
		for (int i = 1; i < 4; i++) m.thap(i);
		m.het(true);
		Kiem.dung("chưa đánh thì không thể xong", m.buoc() == ViecBoss.May.Buoc.GOI, m.buoc());
		m.daGoi(true);
		m.het(true);
		m.het(false);
		Kiem.dung("hạ được thì xong và không lùi lại", m.buoc() == ViecBoss.May.Buoc.XONG, m.buoc());
		var h = new ViecBoss.May();
		for (int i = 0; i < 4; i++) h.thap(i);
		int lan = 1;
		while (!h.daGoi(false) && lan < 100) lan++;
		Kiem.dung("gọi hụt đủ lần thì tắt lửa, không kẹt", lan == ViecBoss.May.LAN_THU && h.buoc() == ViecBoss.May.Buoc.THAP && h.soSang() == 0, lan);
	}

	private static void bocBoss() {
		Map<String, JsonObject> t = new TreeMap<>();
		t.put("a", o("{\"vung\":\"x\",\"kieu\":\"BO\"}"));
		t.put("b", o("{\"vung\":\"x\",\"kieu\":\"BAY\"}"));
		t.put("c", o("{\"vung\":\"x\",\"kieu\":\"BOI\"}"));
		t.put("d", o("{\"vung\":\"x\",\"kieu\":\"BO\",\"nhap\":true}"));
		t.put("e", o("{\"vung\":\"y\",\"kieu\":\"BO\"}"));
		Kiem.dung("sân khô không có con bơi, bỏ bản nháp", ViecBoss.ungVien(t, "x", false).equals(List.of("a", "b")), ViecBoss.ungVien(t, "x", false));
		Kiem.dung("sân có nước thì con bơi ra được", ViecBoss.ungVien(t, "x", true).equals(List.of("a", "b", "c")), "");
		Kiem.dung("vùng chưa có boss, không có vùng thay thì lấy của mọi vùng", ViecBoss.ungVien(t, "z", false).equals(List.of("a", "b", "e")) && ViecBoss.ungVien(t, "co_may", false).equals(List.of("a", "b", "e")), "");
		t.put("g", o("{\"vung\":\"long_dat\",\"kieu\":\"BO\"}"));
		Kiem.dung("vùng chưa có boss thì mượn của vùng thay", ViecBoss.ungVien(t, "co_may", false).equals(List.of("g")), ViecBoss.ungVien(t, "co_may", false));
		t.put("h", o("{\"vung\":\"co_may\",\"kieu\":\"BO\"}"));
		Kiem.dung("có boss riêng rồi thì thôi mượn", ViecBoss.ungVien(t, "co_may", false).equals(List.of("h")), "");
		Random r = new Random(7);
		List<String> ung = List.of("a", "b", "c", "d", "e"), gap = List.of();
		int lapLien = 0, vongThieu = 0;
		String vua = "";
		for (int v = 0; v < 200; v++) {
			Set<String> vong = new HashSet<>();
			for (int i = 0; i < ung.size(); i++) {
				String m = ViecBoss.boc(ung, gap, r);
				if (m.equals(vua)) lapLien++;
				vong.add(m);
				vua = m;
				gap = ViecBoss.nho(gap, m);
			}
			if (vong.size() != ung.size()) vongThieu++;
		}
		Kiem.dung("1.000 lần bốc, không lần nào gặp lại con vừa gặp", lapLien == 0, lapLien);
		Kiem.dung("mỗi vòng gặp đủ cả vùng rồi mới lặp", vongThieu == 0, vongThieu);
		Kiem.dung("vùng chỉ có một con thì vẫn ra", ViecBoss.boc(List.of("a"), List.of("a"), r).equals("a"), "");
		// dữ liệu thật: bỏ cờ nháp để soát trước khi các gói boss xong
		Map<String, JsonObject> that = boNhap("boss");
		int khoIt = 99;
		Set<String> vung = new HashSet<>();
		that.values().forEach(x -> vung.add(Json2.chu(x, "vung", "")));
		for (String v : vung) khoIt = Math.min(khoIt, ViecBoss.ungVien(that, v, false).size());
		StringBuilder la = new StringBuilder();
		for (var e : Kho2.tatCa("congtrinh").entrySet()) if (Json2.chu(e.getValue(), "kieu", "").equals("san_boss")) {
			String v = Json2.chu(e.getValue(), "vung", "");
			if (vung.contains(v)) continue;
			for (String ma : ViecBoss.ungVien(that, v, false)) if (!Json2.chu(that.get(ma), "vung", "").equals(ViecBoss.VUNG_THAY.get(v))) la.append(e.getKey()).append(' ');
			// vùng không có boss riêng thì lời việc không được hẹn đích danh con nào
			String viec = Json2.chu(e.getValue(), "viec", "").toLowerCase(java.util.Locale.ROOT);
			if (!viec.contains("kẻ canh sân")) la.append(e.getKey()).append("(lời) ");
		}
		Kiem.dung("dữ liệu thật: sân ở vùng không có boss mượn đúng vùng thay, lời việc chỉ hẹn kẻ canh sân", la.isEmpty(), la);
		Kiem.dung("dữ liệu thật: vùng nào có boss cũng còn ít nhất 5 con đánh được trên cạn", khoIt >= 5, vung.size() + " vùng, ít nhất " + khoIt);
	}

	private static Map<String, JsonObject> boNhap(String loai) {
		Map<String, JsonObject> ra = new TreeMap<>();
		Kho2.tatCa(loai).forEach((k, v) -> {
			JsonObject x = v.deepCopy();
			x.remove("nhap");
			ra.put(k, x);
		});
		return ra;
	}

	private static void oQuai() {
		var m = new ViecQuai.May();
		int song = 0, tha = 0, dauDan = 0, nhip = 0, nghi = 0;
		List<Integer> luot = new ArrayList<>();
		ViecQuai.May.Viec v = null;
		boolean raKhiConQuai = false;
		while (v != ViecQuai.May.Viec.XONG && nhip++ < 1000) {
			v = m.nhip(song);
			switch (v) {
				case NGHI -> nghi++;
				case MO -> {
					raKhiConQuai |= song > 0;
					luot.add(m.conTha());
				}
				case THA -> {
					boolean d = m.dauDan();
					if (d) dauDan++;
					m.daTha(true, d);
					tha++;
					song++;
				}
				case DANH -> song--;
				default -> {}
			}
		}
		Kiem.dung("ba lượt 4, 6, 8", luot.equals(List.of(4, 6, 8)) && tha == 18, luot + ", thả " + tha);
		Kiem.dung("dọn sạch rồi mới sang lượt", !raKhiConQuai, "");
		Kiem.dung("đúng một con đầu đàn, ở lượt cuối", dauDan == 1, dauDan);
		Kiem.dung("có nghỉ trước cả ba lượt", nghi == 3 * (ViecQuai.May.NGHI - 1), nghi);

		var t = new ViecQuai.May();
		int n = 0;
		do {
			v = t.nhip(0);
			if (v == ViecQuai.May.Viec.THA) t.daTha(false, t.dauDan());
		} while (v != ViecQuai.May.Viec.TAC && v != ViecQuai.May.Viec.XONG && ++n < 1000);
		Kiem.dung("không gọi được con nào thì báo tắc, không cho thắng", v == ViecQuai.May.Viec.TAC && n < 100, v + " sau " + n + " nhịp");

		var b = new ViecQuai.May();
		while (b.nhip(0) != ViecQuai.May.Viec.MO) {}
		for (int i = 0; i < 4; i++) b.daTha(true, false);
		b.thaBu();
		Kiem.dung("con biến mất không do bị hạ thì thả bù", b.nhip(3) == ViecQuai.May.Viec.THA && b.conTha() == 1, b.conTha());
		for (int i = 0; i < 50; i++) b.thaBu();
		Kiem.dung("thả bù có trần", b.conTha() == ViecQuai.May.BU, b.conTha());
		Kiem.dung("quái cứ biến mất quá trần thì tắc, không cho thắng", b.nhip(0) == ViecQuai.May.Viec.TAC && b.nhip(3) == ViecQuai.May.Viec.TAC, "");

		// thế giới Yên bình: con nào ra cũng bị game xoá ngay
		var y = new ViecQuai.May();
		n = 0;
		do {
			v = y.nhip(0);
			if (v == ViecQuai.May.Viec.THA) {
				y.daTha(true, y.dauDan());
				y.thaBu();
			}
		} while (v != ViecQuai.May.Viec.TAC && v != ViecQuai.May.Viec.XONG && ++n < 1000);
		Kiem.dung("con nào ra cũng bị xoá thì hỏng chứ không thắng", v == ViecQuai.May.Viec.TAC, v + " sau " + n + " nhịp");

		var c = new ViecQuai.May();
		song = 0;
		while (c.luot() < 2) if (c.nhip(0) == ViecQuai.May.Viec.THA) c.daTha(true, false);
		for (int i = 0; i < ViecQuai.May.HUT_DAU_DAN; i++) c.daTha(false, true);
		Kiem.dung("đầu đàn gọi hụt mãi thì con thường ra trước", !c.dauDan(), "");
		c.daTha(true, false);
		Kiem.dung("rồi vẫn thử lại đầu đàn", c.dauDan(), "");

		List<Vec3> cho = List.of(new Vec3(0, 0, 0), new Vec3(10, 0, 0), new Vec3(20, 0, 0));
		Random r = new Random(3);
		boolean xa = true;
		for (int i = 0; i < 200; i++) xa &= ViecQuai.choRa(cho, List.of(new Vec3(1, 0, 0)), r).x >= 10;
		Kiem.dung("quái không ra ngay trên đầu người", xa, "");
		Kiem.dung("chỗ nào cũng gần người thì chọn chỗ xa nhất", ViecQuai.choRa(List.of(new Vec3(0, 0, 0), new Vec3(4, 0, 0)), List.of(new Vec3(1, 0, 0)), r).x == 4, "");
		Kiem.dung("không còn ai trong hộp vẫn chọn được chỗ", cho.contains(ViecQuai.choRa(cho, List.of(), r)), "");
	}

	private static void loai() {
		Map<String, JsonObject> t = new TreeMap<>();
		t.put("a", o("{\"vung\":\"x\",\"loai\":\"thu_dich\"}"));
		t.put("b", o("{\"vung\":\"x\",\"loai\":\"tinh_anh\"}"));
		t.put("c", o("{\"vung\":\"x\",\"loai\":\"trung_lap\"}"));
		t.put("d", o("{\"vung\":\"y\",\"loai\":\"thu_dich\"}"));
		t.put("e", o("{\"vung\":\"x\",\"loai\":\"thu_dich\",\"nhap\":true}"));
		Kiem.dung("tệp có khai thì theo tệp", ViecQuai.loai(t, List.of("d", "b", "khong_co"), "x", false).equals(List.of("d")), "");
		Kiem.dung("tệp không khai thì loài thù địch cùng vùng, không lẫn thú lành", ViecQuai.loai(t, List.of(), "x", false).equals(List.of("a")), "");
		Kiem.dung("đầu đàn lấy tinh anh cùng vùng", ViecQuai.loai(t, List.of("a"), "x", true).equals(List.of("b")), "");
		Map<String, JsonObject> that = boNhap("quai");
		StringBuilder thieu = new StringBuilder();
		for (String v : dq2nen.Vung.TAT) if (ViecQuai.loai(that, List.of(), v, false).size() < 3 || ViecQuai.loai(that, List.of(), v, true).isEmpty()) thieu.append(v).append(' ');
		Kiem.dung("dữ liệu thật: cả 13 vùng đủ quái thường và tinh anh cho ổ", thieu.isEmpty(), thieu);
	}

	private static void caoSan() {
		// nền ở 0, sàn gác ở 5, trần ở 9
		java.util.function.IntPredicate ran = y -> y == 0 || y == 5 || y == 9;
		Kiem.dung("đứng ngay trên nền", ViecCT.caoSan(ran, 0, 12, 1) == 1, ViecCT.caoSan(ran, 0, 12, 1));
		Kiem.dung("mốc trùng khối đặc thì lên chỗ trống gần nhất", ViecCT.caoSan(ran, 0, 12, 5) == 6, ViecCT.caoSan(ran, 0, 12, 5));
		Kiem.dung("cột đặc hay cột rỗng thì không có sàn", ViecCT.caoSan(y -> true, 0, 12, 3) == ViecCT.KHONG_SAN && ViecCT.caoSan(y -> false, 0, 12, 3) == ViecCT.KHONG_SAN, "");
		Kiem.dung("không ra khỏi hộp", ViecCT.caoSan(y -> y == 20, 0, 12, 3) == ViecCT.KHONG_SAN, "");
		Kiem.dung("trần thấp một ô thì không đứng được", ViecCT.caoSan(y -> y == 0 || y == 2, 0, 1, 1) == ViecCT.KHONG_SAN, "");
		Vec3 tam = new Vec3(0, 60, 0);
		ViecCT.DoSan bang = (x, z, y) -> new Vec3(Math.floor(x) + 0.5, 60, Math.floor(z) + 0.5);
		Kiem.dung("không bệ thì vòng quanh tâm, một bệ thì vòng quanh bệ", ViecQuai.choTha(List.of(), tam, 7, bang).size() == 6
			&& ViecQuai.choTha(List.of(new Vec3(9, 60, 9)), tam, 7, bang).stream().allMatch(x -> Math.abs(x.distanceTo(new Vec3(9, 60, 9)) - 7) < 1.5), "");
		List<Vec3> be = List.of(new Vec3(10, 60, 0), new Vec3(-10, 60, 0), new Vec3(0, 60, 10));
		boolean moiBe = true;
		for (Vec3 b : be) moiBe &= ViecQuai.choTha(be, tam, 7, bang).stream().filter(x -> x.distanceTo(b) < 4).count() == 2;
		Kiem.dung("nhiều bệ thì bệ nào cũng có quái ra", moiBe, "");

		// đảo tròn bán kính 4, tường ở x >= 2, một bậc cao 1 ở z >= 2, ngoài đảo là vực
		ViecCT.DoSan dao = (x, z, y) -> Math.hypot(x, z) > 4 || x >= 2 ? null : new Vec3(x, z >= 2 ? 61 : 60, z);
		List<Vec3> t = ViecCT.toa(dao, tam, 7, 8, 2);
		Kiem.dung("toả ra tám phía: dừng trước tường và mép đảo, bước qua bậc một khối", t.stream().allMatch(v -> v.x < 2 && Math.hypot(v.x, v.z) <= 4)
			&& t.stream().anyMatch(v -> v.y == 61) && t.size() >= 4, t);
		Kiem.dung("chỗ hẹp quá thì không có điểm nào", ViecCT.toa((x, z, y) -> null, tam, 7, 8, 2).isEmpty() && ViecCT.toa(dao, tam, 7, 8, 5).isEmpty(), "");
		Kiem.dung("vách cao hai khối thì không trèo", ViecCT.toa((x, z, y) -> new Vec3(x, Math.hypot(x, z) > 3 ? 62 : 60, z), tam, 7, 8, 2).stream().allMatch(v -> v.y == 60), "");

		List<Vec3> bon = List.of(new Vec3(5, 60, 5), new Vec3(-5, 60, 5), new Vec3(5, 60, -5), new Vec3(-5, 60, -5));
		Kiem.dung("giữa bốn bệ trống thì boss ra đúng giữa", ViecBoss.giuaSan(bon, new Vec3(40, 3, 40), (x, z, y) -> new Vec3(x, 60, z)).equals(tam), "");
		Vec3 ne = ViecBoss.giuaSan(bon, tam, (x, z, y) -> new Vec3(x, Math.max(Math.abs(x), Math.abs(z)) <= 2 ? 78 : 60, z));
		Kiem.dung("giữa sân là tháp thì boss ra cạnh tháp, chỗ thoáng", ne.y == 60 && Math.max(Math.abs(ne.x), Math.abs(ne.z)) == 4, ne);
		Kiem.dung("không có bệ thì lấy tâm công trình", ViecBoss.giuaSan(List.of(), tam, (x, z, y) -> null).equals(tam), "");
		var hop = new BoundingBox(0, 40, 0, 20, 80, 20);
		Kiem.dung("khuôn ăn sâu thì tâm nằm ở mặt đất chứ không ở đáy hầm", ViecCT.tam(new KieuViec.Cho(null, "k", "x", o("{\"chim\":12}"), hop, 0)).y == 53
			&& ViecCT.tam(new KieuViec.Cho(null, "k", "x", o("{}"), hop, 0)).y == 41, "");
	}

	private static void nguoiNhan() {
		Kiem.dung("bị đẩy ra sát ngoài hộp vẫn có phần", ViecCT.ngoaiVanNhan(true, 16, false) && !ViecCT.ngoaiVanNhan(true, 16.5, false), "");
		Kiem.dung("người chưa từng bước vào thì không có phần", !ViecCT.ngoaiVanNhan(false, 1, false) && !ViecCT.ngoaiVanNhan(false, 1, true), "");
		Kiem.dung("hộp trống thì tính tới 96 khối", ViecCT.ngoaiVanNhan(true, 96, true) && !ViecCT.ngoaiVanNhan(true, 96.5, true), "");
	}

	/** Lời kể nói hướng theo khuôn chưa xoay. */
	private static void huong() {
		Kiem.dung("xoay một lần: bắc thành đông, đông nam thành tây nam", ViecCT.xoay("Cửa bắc, góc đông nam.", 1).equals("Cửa đông, góc tây nam."), ViecCT.xoay("Cửa bắc, góc đông nam.", 1));
		Kiem.dung("không xoay thì giữ nguyên", ViecCT.xoay("phía tây", 0).equals("phía tây") && ViecCT.xoay("phía tây", 4).equals("phía tây"), "");
		Kiem.dung("đông cứng, bắc cầu không phải hướng", ViecCT.xoay("cháo đông đá, tay đông cứng, rồi bắc cầu qua", 1).equals("cháo đông đá, tay đông cứng, rồi bắc cầu qua"), "");
		// mọi lời kể thật: chữ đông tây nam bắc nào không đổi khi xoay thì phải nằm trong danh sách đã biết là không chỉ chỗ
		var tu = java.util.regex.Pattern.compile("(?<![\\p{L}])(?:đông bắc|đông nam|tây bắc|tây nam|đông|tây|nam|bắc)(?![\\p{L}])");
		Set<String> ngoai = Set.of("đông cứng", "đông đá", "đông tây nam bắc", "đã bắc ba nhịp", "rồi bắc cầu", "này bắc ngang");
		List<String> sot = new ArrayList<>();
		int so = 0;
		for (var e : Kho2.tatCa("congtrinh").entrySet()) for (String k : List.of("viec", "su")) {
			String s = Json2.chu(e.getValue(), k, ""), m = s;
			for (String b : ngoai) m = m.replace(b, "");
			String x = ViecCT.xoay(m, 1);
			var a = tu.matcher(m);
			var c = tu.matcher(x);
			while (a.find() && c.find()) {
				so++;
				if (a.group().equals(c.group()) && a.start() == c.start() && m.substring(0, a.end()).equals(x.substring(0, c.end()))) sot.add(e.getKey() + "." + k + ": " + m.substring(Math.max(0, a.start() - 12), a.end()));
			}
			if (!ViecCT.xoay(ViecCT.xoay(m, 1), 3).equals(m)) sot.add(e.getKey() + "." + k + ": xoay đi xoay lại không về như cũ");
		}
		Kiem.dung("dữ liệu thật: chữ chỉ hướng nào cũng xoay theo khuôn", so > 40 && sot.isEmpty(), so + " chữ, sót " + sot);
	}

	/** Một khuôn thật đã ghép đủ mảnh: ô cản người, ô có nước, cỡ. */
	private record Khuon(Set<BlockPos> dac, Set<BlockPos> uot, int dai, int cao, int rong) {
		/** Chỗ đứng khô sau khi khuôn quay quay lần, y như ViecCT.san tìm trong thế giới. */
		ViecCT.DoSan san(int quay, boolean kho) {
			Set<BlockPos> k = new HashSet<>(), u = new HashSet<>();
			for (BlockPos o : dac) k.add(xoay(o, quay));
			for (BlockPos o : uot) u.add(xoay(o, quay));
			int d = quay % 2 == 0 ? dai : rong, r = quay % 2 == 0 ? rong : dai;
			return (x, z, y) -> {
				BlockPos p = BlockPos.containing(x, y, z);
				if (p.getX() < 0 || p.getX() >= d || p.getZ() < 0 || p.getZ() >= r) return null;
				int c = ViecCT.caoSan(h -> k.contains(p.atY(h)), 0, cao - 1, p.getY());
				return c == ViecCT.KHONG_SAN || kho && u.contains(p.atY(c)) ? null : new Vec3(p.getX() + 0.5, c, p.getZ() + 0.5);
			};
		}

		private BlockPos xoay(BlockPos o, int quay) {
			double[] v = KieuViec.doi(o.getX(), o.getZ(), dai, rong, quay);
			return new BlockPos((int) v[0], o.getY(), (int) v[1]);
		}
	}

	private static BlockPos huongTruoc(String huong) {
		return switch (huong.split("_")[0]) {
			case "up" -> new BlockPos(0, 1, 0);
			case "down" -> new BlockPos(0, -1, 0);
			case "north" -> new BlockPos(0, 0, -1);
			case "south" -> new BlockPos(0, 0, 1);
			case "east" -> new BlockPos(1, 0, 0);
			default -> new BlockPos(-1, 0, 0);
		};
	}

	/** Đọc khuôn, ghép các mảnh qua ô nối như game; ô nối đổi thành khối thật của nó. */
	private static Khuon docKhuon(Path goc, String ma, JsonObject o) throws Exception {
		List<Path> tep = new ArrayList<>();
		if (Files.exists(goc.resolve(ma + ".nbt"))) tep.add(goc.resolve(ma + ".nbt"));
		else for (int i = 0; Files.exists(goc.resolve(ma + "/" + i + ".nbt")); i++) tep.add(goc.resolve(ma + "/" + i + ".nbt"));
		record O(BlockPos p, BlockState s, String huong, CompoundTag n) {}
		List<List<O>> manh = new ArrayList<>();
		for (Path f : tep) {
			CompoundTag t = NbtIo.readCompressed(f, NbtAccounter.unlimitedHeap());
			var bang = t.getListOrEmpty("palette");
			List<O> ds = new ArrayList<>();
			for (var x : t.getListOrEmpty("blocks")) {
				CompoundTag b = (CompoundTag) x, n = b.getCompoundOrEmpty("nbt"), muc = bang.getCompoundOrEmpty(b.getIntOr("state", 0));
				var p = b.getListOrEmpty("pos");
				BlockState s = NbtUtils.readBlockState(BuiltInRegistries.BLOCK, muc);
				boolean noi = s.is(Blocks.JIGSAW);
				ds.add(new O(new BlockPos(p.getIntOr(0, 0), p.getIntOr(1, 0), p.getIntOr(2, 0)), noi ? ViecCT.khoi(n.getStringOr("final_state", "air")) : s,
					noi ? muc.getCompoundOrEmpty("properties").getStringOr("orientation", "") : "", n));
			}
			manh.add(ds);
		}
		Map<Integer, BlockPos> cho = new TreeMap<>(Map.of(0, BlockPos.ZERO));
		List<Integer> hang = new ArrayList<>(List.of(0));
		for (int i = 0; i < hang.size(); i++) for (O c : manh.get(hang.get(i))) {
			String pool = c.n.getStringOr("pool", "minecraft:empty");
			if (c.huong.isEmpty() || !pool.startsWith("thapdem:")) continue;
			int m = Integer.parseInt(pool.substring(pool.lastIndexOf('/') + 1));
			for (O d : manh.get(m)) if (!d.huong.isEmpty() && d.n.getStringOr("name", "").equals(c.n.getStringOr("target", "?")) && cho.putIfAbsent(m, cho.get(hang.get(i)).offset(c.p).offset(huongTruoc(c.huong)).subtract(d.p)) == null) hang.add(m);
		}
		if (cho.size() != manh.size()) throw new IllegalStateException(ma + ": ghép được " + cho.size() + "/" + manh.size() + " mảnh");
		int thapX = cho.entrySet().stream().mapToInt(e -> e.getValue().getX()).min().orElse(0), thapY = cho.entrySet().stream().mapToInt(e -> e.getValue().getY()).min().orElse(0),
			thapZ = cho.entrySet().stream().mapToInt(e -> e.getValue().getZ()).min().orElse(0);
		Set<BlockPos> dac = new HashSet<>(), uot = new HashSet<>();
		for (var e : cho.entrySet()) for (O x : manh.get(e.getKey())) {
			BlockPos p = x.p.offset(e.getValue()).offset(-thapX, -thapY, -thapZ);
			if (!x.s.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty()) dac.add(p);
			if (!x.s.getFluidState().isEmpty()) uot.add(p);
		}
		var kt = o.getAsJsonArray("kich_thuoc");
		return new Khuon(dac, uot, kt.get(0).getAsInt(), kt.get(1).getAsInt(), kt.get(2).getAsInt());
	}

	/** Khuôn thật trong jar, cả bốn hướng quay: bệ của sân boss và chỗ ra của ổ quái phải nằm trên mặt sàn, không ở nóc tháp. */
	private static void khuonThat() throws Exception {
		Path goc = Path.of(System.getProperty("dq2.res")).resolveSibling("data/thapdem/structure");
		List<String> kem = new ArrayList<>(), hiem = new ArrayList<>();
		int soCho = 0, soKhuon = 0;
		for (var e : Kho2.tatCa("congtrinh").entrySet()) {
			String kieu = Json2.chu(e.getValue(), "kieu", "");
			if (!Set.of("san_boss", "o_quai", "hiem").contains(kieu) || !Files.exists(goc.resolve(e.getKey() + ".nbt")) && !Files.exists(goc.resolve(e.getKey() + "/0.nbt"))) continue;
			soKhuon++;
			Khuon k = docKhuon(goc, e.getKey(), e.getValue());
			for (int q = 0; q < 4; q++) {
				var c = new KieuViec.Cho(null, "k", e.getKey(), e.getValue(), new BoundingBox(0, 0, 0, (q % 2 == 0 ? k.dai : k.rong) - 1, k.cao - 1, (q % 2 == 0 ? k.rong : k.dai) - 1), q);
				ViecCT.DoSan san = k.san(q, false), kho = k.san(q, true);
				List<Vec3> be = c.moc("be");
				if (kieu.equals("hiem")) {
					List<Vec3> ra = ViecCT.toa(kho, be.getFirst(), 7, 8, 5);
					soCho += ra.size();
					if (!ra.stream().allMatch(v -> v.equals(kho.tim(v.x, v.z, v.y)) && v.distanceTo(be.getFirst()) < 12)) hiem.add(e.getKey() + " quay " + q * 90 + ": " + ra);
					continue;
				}
				// sân boss: bốn bệ rồi tới chỗ boss ra; ổ quái: những chỗ game chọn để thả
				List<Vec3> cot = new ArrayList<>(kieu.equals("san_boss") ? be : ViecQuai.choTha(be, ViecCT.tam(c), ViecCT.banKinh(c.hop()), kho));
				if (kieu.equals("san_boss")) cot.add(ViecBoss.giuaSan(be.subList(0, 4), ViecCT.tam(c), san));
				int dat = 0;
				for (Vec3 o : cot) {
					Vec3 s = san.tim(o.x, o.z, o.y);
					double gan = be.stream().mapToDouble(b -> Math.abs(b.y - o.y)).min().orElse(0);
					if (s != null && Math.abs(s.y - o.y) <= (kieu.equals("san_boss") ? 1 : 0) && gan <= ViecQuai.LECH_CAO) dat++;
				}
				soCho += dat;
				// sân boss: đủ bốn bệ và giữa sân; ổ quái: mỗi hướng ít nhất bốn chỗ ra để quái không dồn một góc
				if (kieu.equals("san_boss") ? dat != 5 : dat < 4 || dat != cot.size()) kem.add(e.getKey() + " quay " + q * 90 + ": " + dat + "/" + cot.size());
			}
		}
		Kiem.dung("khuôn thật: bệ, giữa sân và chỗ quái ra đều ở trên sàn", soKhuon > 0 && kem.isEmpty(), soKhuon + " khuôn, " + soCho + " chỗ, kém: " + kem);
		Kiem.dung("khuôn thật: chỗ quái kéo tới vòng sáng đều đứng được, khô ráo", hiem.isEmpty(), hiem);
	}

	/** Biển mặt nước ở y = 62, đáy ở day; dac: cột bị công trình hay đất chiếm. */
	private static ViecBoss.DoBien bien(int mat, int day, java.util.function.BiPredicate<Integer, Integer> dac) {
		return new ViecBoss.DoBien() {
			@Override
			public int mat(int x, int z) {
				return dac.test(x, z) ? ViecBoss.KHONG_BIEN : mat;
			}

			@Override
			public boolean nuoc(int x, int y, int z) {
				return !dac.test(x, z) && y <= mat && y > day;
			}
		};
	}

	private static void boBien() {
		Vec3 giua = new Vec3(0.5, 64, 0.5);
		Vec3 o = ViecBoss.choBien(giua, bien(62, 30, (x, z) -> Math.abs(x) <= 20 && Math.abs(z) <= 23));
		Kiem.dung("sân nổi giữa biển: con bơi ra sát mép sân gần nhất, cách mép đủ rộng", o != null && Math.abs(Math.abs(o.x - 0.5) - 25) < 1e-9 && o.z == 0.5, o);
		Kiem.dung("thân chìm hẳn, đầu dưới mặt nước", o != null && o.y == 62 + 2 - ViecBoss.SAU_BIEN, o);
		Kiem.dung("biển nông quá thì không ra", ViecBoss.choBien(giua, bien(62, 56, (x, z) -> false)) == null && ViecBoss.choBien(giua, bien(62, 54, (x, z) -> false)) != null, "");
		Kiem.dung("sân trên cạn, chưa nạp hay xa biển quá thì không ra", ViecBoss.choBien(giua, bien(62, 30, (x, z) -> true)) == null && ViecBoss.choBien(giua, bien(62, 30, (x, z) -> x < ViecBoss.XA_BIEN)) == null, "");
		int[] doc = {0};
		ViecBoss.DoBien nong = bien(62, 56, (x, z) -> false), dem = new ViecBoss.DoBien() {
			@Override
			public int mat(int x, int z) {
				return nong.mat(x, z);
			}

			@Override
			public boolean nuoc(int x, int y, int z) {
				doc[0]++;
				return nong.nuoc(x, y, z);
			}
		};
		ViecBoss.choBien(giua, dem);
		Kiem.dung("biển nông: mỗi cột chỉ đọc một ô đáy, không dò cả khối nước trên luồng chính", doc[0] > 0 && doc[0] <= 4 * ViecBoss.XA_BIEN * ViecBoss.XA_BIEN, doc[0]);
		Kiem.dung("lạch hẹp hơn thân thì không ra", ViecBoss.choBien(giua, bien(62, 30, (x, z) -> x < 10 || x > 10 + 2 * ViecBoss.NUA_BIEN - 1)) == null, "");
		Kiem.dung("đáy giếng thấp hơn mặt biển nhiều thì không ra ngoài vách", ViecBoss.choBien(new Vec3(0.5, 54, 0.5), bien(62, 30, (x, z) -> Math.hypot(x, z) < 23)) == null, "");
		Vec3 g = Vec3.ZERO;
		Kiem.dung("báo đúng hướng", ViecBoss.huong(g, new Vec3(0, 0, -9)).equals("bắc") && ViecBoss.huong(g, new Vec3(9, 0, 0)).equals("đông") && ViecBoss.huong(g, new Vec3(0, 0, 9)).equals("nam")
			&& ViecBoss.huong(g, new Vec3(-9, 0, 0)).equals("tây") && ViecBoss.huong(g, new Vec3(9, 0, -9)).equals("đông bắc") && ViecBoss.huong(g, new Vec3(-9, 0, 8)).equals("tây nam"), "");
	}

	/** Sân boss thật ở Biển Sâu, đặt lên mặt biển như lúc sinh thế giới: giữa sân có nước sâu không, không thì ngoài mép có chỗ cho con bơi không. */
	private static void sanBien() throws Exception {
		Path goc = Path.of(System.getProperty("dq2.res")).resolveSibling("data/thapdem/structure");
		List<String> trongSan = new ArrayList<>(), ngoaiBien = new ArrayList<>(), khong = new ArrayList<>(), chim = new ArrayList<>();
		for (var e : Kho2.tatCa("congtrinh").entrySet()) {
			JsonObject t = e.getValue();
			if (!Json2.chu(t, "kieu", "").equals("san_boss") || !Json2.chu(t, "vung", "").equals("bien_sau")) continue;
			Khuon k = docKhuon(goc, e.getKey(), t);
			var hop = new BoundingBox(0, 0, 0, k.dai - 1, k.cao - 1, k.rong - 1);
			var c = new KieuViec.Cho(null, "k", e.getKey(), t, hop, 0);
			List<Vec3> khai = c.moc("boss"), be = c.moc("be").subList(0, 4);
			Vec3 m = khai.isEmpty() ? null : khai.getFirst(), dat = m == null ? null : k.san(0, false).tim(m.x, m.z, m.y);
			Vec3 giua = m == null ? ViecBoss.giuaSan(be, ViecCT.tam(c), k.san(0, false)) : dat != null ? dat : m;
			int sau = 0;
			for (int x = -4; x <= 4; x += 4) for (int z = -4; z <= 4; z += 4) {
				BlockPos o = BlockPos.containing(giua.x + x, giua.y, giua.z + z);
				if (k.uot.contains(o) && k.uot.contains(o.above())) sau++;
			}
			// lớp thứ "chim" của khuôn nằm ngay trên mặt nước; cả hộp coi là bị công trình chiếm
			Vec3 b = ViecBoss.choBien(giua, bien(Json2.nguyen(t, "chim", 0) - 1, -40, (x, z) -> x >= 0 && x < k.dai && z >= 0 && z < k.rong));
			if (sau >= 5) {
				trongSan.add(e.getKey());
				// giữa sân là hồ thì con đi bộ phải có chỗ khô, đứng được, ngang tầm bốn bệ
				Vec3 kho = ViecBoss.giuaSan(be, giua, k.san(0, true));
				if (kho.equals(giua) || !kho.equals(k.san(0, true).tim(kho.x, kho.z, kho.y))) chim.add(e.getKey());
			}
			else if (b != null) ngoaiBien.add(e.getKey() + String.format(" cách %.0f", Math.hypot(b.x - giua.x, b.z - giua.z)));
			else khong.add(e.getKey());
		}
		Kiem.dung("sân boss Biển Sâu: sân nào cũng gọi được con bơi", trongSan.size() + ngoaiBien.size() >= 4 && khong.isEmpty(), "nước giữa sân " + trongSan + ", ngoài mép " + ngoaiBien + ", không có chỗ " + khong);
		Kiem.dung("sân boss Biển Sâu có hồ ở giữa: con đi bộ có chỗ khô để ra", chim.isEmpty(), chim);
		StringBuilder to = new StringBuilder();
		int so = 0;
		for (var e : Kho2.tatCa("boss").entrySet()) if (Json2.chu(e.getValue(), "kieu", "").equals("BOI")) {
			so++;
			var d = BuiltInRegistries.ENTITY_TYPE.getValue(net.minecraft.resources.Identifier.withDefaultNamespace(Json2.chu(e.getValue(), "than", ""))).getDimensions();
			double co = Json2.so(e.getValue().getAsJsonObject("chi_so"), "co", 1);
			if (d.width() * co / 2 > ViecBoss.NUA_BIEN || d.height() * co > ViecBoss.SAU_BIEN - 2) to.append(e.getKey()).append(' ');
		}
		Kiem.dung("con bơi nào cũng lọt trong khối nước đã tìm", so >= 3 && to.isEmpty(), so + " con, quá cỡ: " + to);
	}

	/** Trạng thái khối phải qua được đúng bộ mã mà vật trưng bày dùng. */
	private static void khoiMoc() {
		BlockState tat = ViecCT.khoi("campfire[lit=false]"), chay = ViecCT.khoi("campfire[lit=true]");
		Kiem.dung("bệ nguội và bệ cháy khác nhau", !tat.getValue(BlockStateProperties.LIT) && chay.getValue(BlockStateProperties.LIT), tat);
		Kiem.dung("mã trần và mã đủ tên", ViecCT.khoi("lantern").is(Blocks.LANTERN) && ViecCT.khoi("minecraft:lantern").is(Blocks.LANTERN), "");
		Kiem.dung("mã sai thì về đèn lồng, không ném lỗi", ViecCT.khoi("khong_co_khoi_nay").is(Blocks.LANTERN), "");
		CompoundTag g = new CompoundTag();
		g.put("block_state", BlockState.CODEC.encodeStart(NbtOps.INSTANCE, tat).getOrThrow());
		Kiem.dung("ghi rồi đọc lại đúng trạng thái", BlockState.CODEC.parse(NbtOps.INSTANCE, g.get("block_state")).getOrThrow() == tat, g);
	}

	private static void dangKy() throws Exception {
		JsonObject d = Kho2.mot("dangky", "ct-viec");
		boolean du = d != null;
		if (du) for (String lop : Json2.dsChu(d, "lop")) du &= dq2nen.Khoi2.dung(lop) instanceof dq2nen.Goi2;
		Kiem.dung("tệp đăng ký trỏ đúng lớp Goi2 dựng được", du, d);
		new ViecBoss().dangKy();
		new ViecQuai().dangKy();
		Kiem.dung("hai kiểu đã ghi vào sổ kiểu việc", KieuViec.SO.get("san_boss") instanceof ViecBoss && KieuViec.SO.get("o_quai") instanceof ViecQuai, KieuViec.SO.keySet());
	}
}
