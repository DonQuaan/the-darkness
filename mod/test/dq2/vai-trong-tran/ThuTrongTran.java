package dq2vai;

import chung.Kiem;
import com.google.gson.JsonObject;
import dq2nen.Kho2;
import dq2nen.loi.Json2;
import dq2nen.loi.LuatDon;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

/** Trống Trận: nhận nhịp, sức khúc nhạc, vạch, phần cho bạn, bản đi một mình, rút hồi chiêu; tệp dữ liệu khớp với mã. */
public class ThuTrongTran {
	public static void main(String[] a) {
		nhip();
		khuc();
		doi();
		motMinh();
		tuyetKy();
		apDung();
		canhNhip();
		Kiem.moGame();
		Kiem.moKho();
		duLieu();
		Kiem.xong();
	}

	private static void nhip() {
		Kiem.dung("lan dau la noi khuc", VaiTrongTran.xetNhip(false, 80) == VaiTrongTran.KieuNhip.MOI, "");
		for (int c : new int[] {74, 80, 86}) Kiem.dung("lech duoi 0,35 giay la dung: " + c, VaiTrongTran.xetNhip(true, c) == VaiTrongTran.KieuNhip.DUNG, c);
		for (int c : new int[] {0, 40, 73}) Kiem.dung("som: " + c, VaiTrongTran.xetNhip(true, c) == VaiTrongTran.KieuNhip.SOM, c);
		for (int c : new int[] {87, 120, 159}) Kiem.dung("muon: " + c, VaiTrongTran.xetNhip(true, c) == VaiTrongTran.KieuNhip.MUON, c);
		Kiem.dung("im hai nhip thi noi khuc moi", VaiTrongTran.xetNhip(true, 160) == VaiTrongTran.KieuNhip.MOI, "");
		Kiem.dung("dong ho lui ve 0 khong tinh lech", VaiTrongTran.xetNhip(true, -500) == VaiTrongTran.KieuNhip.MOI, "");
		Kiem.gan("dung nhip du suc", VaiTrongTran.sucNhip(VaiTrongTran.KieuNhip.DUNG), 1, 0);
		Kiem.gan("noi khuc du suc", VaiTrongTran.sucNhip(VaiTrongTran.KieuNhip.MOI), 1, 0);
		Kiem.gan("som con 60 %", VaiTrongTran.sucNhip(VaiTrongTran.KieuNhip.SOM), 0.6, 1e-9);
		Kiem.gan("muon con 60 %", VaiTrongTran.sucNhip(VaiTrongTran.KieuNhip.MUON), 0.6, 1e-9);
		Kiem.gan("dung nhip cong 7 vach", VaiTrongTran.vachSau(10, VaiTrongTran.KieuNhip.DUNG), 17, 1e-9);
		Kiem.gan("vach toi da 100", VaiTrongTran.vachSau(98, VaiTrongTran.KieuNhip.DUNG), 100, 1e-9);
		for (var n : List.of(VaiTrongTran.KieuNhip.MOI, VaiTrongTran.KieuNhip.SOM, VaiTrongTran.KieuNhip.MUON))
			Kiem.gan("khong dung nhip thi vach dung yen: " + n, VaiTrongTran.vachSau(10, n), 10, 0);
		// bấm đúng mỗi 80 tick trong 3 phút: 135 nhịp đúng, đầy vạch sau 15 nhịp (một phút)
		double vach = 0;
		int lan = 0;
		while (vach < 100) {
			vach = VaiTrongTran.vachSau(vach, VaiTrongTran.xetNhip(true, 80));
			lan++;
		}
		Kiem.dung("15 nhip dung thi day vach", lan == 15, lan);
	}

	/** Khúc nhạc ngân bao lâu, tắt khi buông nhạc khí, tự ngân sau tuyệt kỹ. */
	private static void khuc() {
		VaiTrongTran.Khuc k = new VaiTrongTran.Khuc();
		Kiem.gan("chua choi thi im", k.sucLuc(0), 0, 0);
		k.suc = 1;
		k.thay = 1000;
		k.het = 1000 + VaiTrongTran.NGAN;
		Kiem.gan("vua bam thi du suc", k.sucLuc(1000), 1, 0);
		k.thay = 1080;
		Kiem.gan("con ngan het cua so nhip sau", k.sucLuc(1086), 1, 0);
		Kiem.gan("qua cua so thi tat", k.sucLuc(1087), 0, 0);
		k.thay = 1000;
		Kiem.gan("con trong 11 tick khung chua goi lai thi van ngan", k.sucLuc(1011), 1, 0);
		Kiem.gan("buong nhac khi thi tat", k.sucLuc(1012), 0, 0);
		k.suc = 0.6;
		k.thay = 2000;
		k.het = 2050;
		k.giu = 2200;
		Kiem.gan("tu ngan thi du suc du vua lech nhip", k.sucLuc(2001), 1, 0);
		k.thay = 2190;
		Kiem.gan("het tu ngan va het ngan thi im", k.sucLuc(2200), 0, 0);
		// đúng nhịp thì nhạc không đứt: khúc trước còn ngân khi nhịp sau tới trễ nhất
		Kiem.dung("dung nhip thi khong dut", VaiTrongTran.NGAN >= VaiTrongTran.NHIP + VaiTrongTran.LECH - 1, VaiTrongTran.NGAN);
		// bấm lệch đều đặn cũng không lợi hơn giữ nhịp
		double deu = 1, thua = VaiTrongTran.NGAN / (double) VaiTrongTran.QUEN;
		Kiem.dung("bam thua de khoi canh nhip khong loi", thua < VaiTrongTran.LECH_CON && VaiTrongTran.LECH_CON < deu, thua);
	}

	private static void doi() {
		Kiem.gan("Khai Hoan du suc +11 %", VaiTrongTran.heGay(1, 1), 1.11, 1e-9);
		Kiem.gan("Khai Hoan lech nhip", VaiTrongTran.heGay(1, 0.6), 1.066, 1e-9);
		Kiem.gan("nguoi thu hai cung vai chi 45 %", VaiTrongTran.heGay(0.45, 1), 1.0495, 1e-9);
		Kiem.gan("Tran Hon quai -11 %", VaiTrongTran.heChiu(1, 1, false), 0.89, 1e-9);
		Kiem.gan("Tran Hon boss -6 %", VaiTrongTran.heChiu(1, 1, true), 0.94, 1e-9);
		Kiem.gan("het nhac thi khong doi", VaiTrongTran.heGay(1, 0) * VaiTrongTran.heChiu(1, 0, false), 1, 0);
		Kiem.gan("toc ban +5 %", VaiTrongTran.tocThem(false, 1, 1), 0.05, 1e-9);
		Kiem.gan("toc mot minh he so 1,32", VaiTrongTran.tocThem(true, 0.7, 1), 0.066, 1e-9);
		// cộng cả phần của các vai khác và nhiều người đánh trống vẫn không vượt trần đội
		LuatDon gay = new LuatDon(true, 100, 100);
		gay.nhan(LuatDon.DOI, 1.11);
		for (double chia : new double[] {1, 0.45, 0.30, 0.25}) gay.nhan(LuatDon.DOI, VaiTrongTran.heGay(chia, 1));
		Kiem.gan("tran cong cua doi 35 %", gay.xong(), 135, 1e-9);
		LuatDon chiu = new LuatDon(false, 10, 100);
		chiu.nhan(LuatDon.DOI, 1 / 1.085);
		for (int i = 0; i < 4; i++) chiu.nhan(LuatDon.DOI, VaiTrongTran.heChiu(1, 1, false));
		Kiem.gan("tran giam cua doi 31 %", chiu.xong(), 6.9, 1e-9);
		Kiem.dung("than boss tinh la boss", VaiTrongTran.laBoss(Set.of("dqboss.x")) && VaiTrongTran.laBoss(Set.of("dqraid.boss")) && VaiTrongTran.laBoss(Set.of("dqquai.hang.hungthan")), "");
		Kiem.dung("linh cua boss va quai thuong thi khong", !VaiTrongTran.laBoss(Set.of("dqboss.linh", "dqboss.x")) && !VaiTrongTran.laBoss(Set.of()), "");
	}

	private static void motMinh() {
		Kiem.gan("mot minh gay x1,32", VaiTrongTran.heMotMinh(1, true), 1.32, 1e-9);
		Kiem.gan("mot minh chiu x0,82", VaiTrongTran.heMotMinh(1, false), 0.82, 1e-9);
		Kiem.gan("lech nhip con 60 % phan them", VaiTrongTran.heMotMinh(0.6, true), 1.192, 1e-9);
		Kiem.gan("mat nhip thi mat vai (gay)", VaiTrongTran.heMotMinh(0, true), 1, 0);
		Kiem.gan("mat nhip thi mat vai (chiu)", VaiTrongTran.heMotMinh(0, false), 1, 0);
		// khung ép hệ số nhất thời vào [0,5; 1,6], bản một mình phải nằm trong đó
		Kiem.gan("khung nhan du he so mot minh", SoVai.heVai(1, VaiTrongTran.heMotMinh(1, true)), 1.32, 1e-9);
		Kiem.gan("khung nhan du he so chiu", SoVai.heVai(1, VaiTrongTran.heMotMinh(1, false)), 0.82, 1e-9);
	}

	private static void tuyetKy() {
		Kiem.gan("ban du rut 40 %", VaiTrongTran.phanBot(8, 1), 0.40, 1e-9);
		Kiem.gan("ban yeu rut 20 %", VaiTrongTran.phanBot(7, 1), 0.20, 1e-9);
		Kiem.gan("cung vai thu hai 45 %", VaiTrongTran.phanBot(12, 0.45), 0.18, 1e-9);
		Kiem.dung("tam 14 va 20", VaiTrongTran.tamTuyet(7) == 14 && VaiTrongTran.tamTuyet(8) == 20, "");
		Kiem.dung("tu ngan 6 va 10 giay", VaiTrongTran.giuKhuc(7) == 120 && VaiTrongTran.giuKhuc(8) == 200, "");
	}

	/** Khúc nhạc tính vào đòn nào của ai, và tuyệt kỹ rút hồi, để dành hay tự ngân. */
	private static void apDung() {
		Kiem.dung("Khai Hoan cong don cua ban", VaiTrongTran.apDung(true, "a", false, false), "");
		Kiem.dung("Khai Hoan khong tu cong don minh", !VaiTrongTran.apDung(true, "a", true, false) && !VaiTrongTran.apDung(true, "a", true, true), "");
		Kiem.dung("Tran Hon khong cong don danh", !VaiTrongTran.apDung(true, "b", false, false), "");
		Kiem.dung("Tran Hon che ban va ca minh", VaiTrongTran.apDung(false, "b", false, false) && VaiTrongTran.apDung(false, "b", true, false), "");
		Kiem.dung("di mot minh thi khong giam hai lan", !VaiTrongTran.apDung(false, "b", true, true), "");
		Kiem.dung("Khai Hoan khong giam don chiu", !VaiTrongTran.apDung(false, "a", false, false), "");
		Kiem.dung("rut duoc thi rut", VaiTrongTran.ketTuyet(2, 0) == VaiTrongTran.KetTuyet.RUT && VaiTrongTran.ketTuyet(1, 3) == VaiTrongTran.KetTuyet.RUT, "");
		Kiem.dung("ban dang cam vai ma khong cho hoi thi de danh", VaiTrongTran.ketTuyet(0, 1) == VaiTrongTran.KetTuyet.DE_DANH, "");
		Kiem.dung("khong ai cam vai thi tu ngan", VaiTrongTran.ketTuyet(0, 0) == VaiTrongTran.KetTuyet.TU_NGAN, "");
	}

	/** Canh nhịp: bấm đúng tiếng trống khi mạng chậm vẫn đúng, và người chơi thấy vạch lên nhờ nhịp. */
	private static void canhNhip() {
		Kiem.dung("tre am hay 0 thi khong bu", VaiTrongTran.buTre(-200) == 0 && VaiTrongTran.buTre(0) == 0 && VaiTrongTran.buTre(49) == 0, "");
		Kiem.dung("tre 300 ms bu 6 tick", VaiTrongTran.buTre(300) == 6, VaiTrongTran.buTre(300));
		Kiem.dung("bu toi da 10 tick", VaiTrongTran.buTre(60000) == 10 && VaiTrongTran.buTre(Integer.MAX_VALUE) == 10, "");
		for (int ms = 0; ms <= 500; ms += 50) {
			// trống phát ở NHIP - bù, cú bấm theo trống về tới máy chủ sau đó đúng một lượt đi về
			int cach = VaiTrongTran.NHIP - VaiTrongTran.buTre(ms) + ms / 50;
			Kiem.dung("bam dung tieng trong, tre " + ms + " ms", VaiTrongTran.xetNhip(true, cach) == VaiTrongTran.KieuNhip.DUNG, cach);
		}
		Kiem.dung("tieng go dau van sau luc het hoi", VaiTrongTran.NHIP - 20 - VaiTrongTran.buTre(60000) >= 40, "");
		Kiem.dung("dung nhip thi thay vach", VaiTrongTran.duoiVach(VaiTrongTran.KieuNhip.DUNG, 5, 42).equals(". Tuyệt kỹ 42/100"), VaiTrongTran.duoiVach(VaiTrongTran.KieuNhip.DUNG, 5, 42));
		Kiem.dung("lech nhip, chua toi bac V hay da day thi khong ghep",
			VaiTrongTran.duoiVach(VaiTrongTran.KieuNhip.SOM, 8, 42).isEmpty() && VaiTrongTran.duoiVach(VaiTrongTran.KieuNhip.DUNG, 4, 42).isEmpty()
			&& VaiTrongTran.duoiVach(VaiTrongTran.KieuNhip.DUNG, 8, 100).isEmpty(), "");
	}

	private static void duLieu() {
		JsonObject o = Kho2.mot("vai", "trong_tran");
		Kiem.dung("co tep vai/trong_tran.json, het nhap", o != null && !o.has("nhap"), o != null);
		if (o == null) return;
		Kiem.dung("tro dung lop", Json2.chu(o, "lop", "").equals(VaiTrongTran.class.getName()), Json2.chu(o, "lop", ""));
		Kiem.dung("so nen theo de xuat", Json2.so(o, "gay", 0) == 0.74 && Json2.so(o, "chiu", 0) == 0.92 && Json2.so(o, "ban_cong", 0) == 0.11 && Json2.so(o, "ban_song", 0) == 0.085, "");
		Kiem.dung("nhanh b va chieu b cung ten Tran Hon", o.getAsJsonObject("nhanh").get("b").getAsString().equals("Trấn Hồn") && Json2.chu(ChieuVai.chieu(o, "b"), "ten", "").equals("Trấn Hồn"), "");
		double danh = SoVai.diem(o, "danh"), bi = SoVai.diem(o, "bi_danh");
		Kiem.dung("vach danh 1..3, bi danh 1..6", danh >= 1 && danh <= 3 && bi >= 1 && bi <= 6, danh + ", " + bi);
		Set<String> ma = new HashSet<>();
		for (JsonObject c : Json2.ds(o, "chieu")) {
			String m = Json2.chu(c, "ma", "");
			ma.add(m);
			Kiem.dung(m + ": dung nhanh", Json2.chu(c, "nhanh", "").equals(m.equals(VaiTrongTran.KHAI_HOAN) ? "a" : "b"), c.get("nhanh"));
			// hồi phải xong trước khi nhịp sau tới, kể cả khi hệ khác làm hồi lâu gấp rưỡi
			int hoi = ChieuVai.hoi(Json2.nguyen(c, "hoi", 0), 1.5);
			Kiem.dung(m + ": hoi kip nhip", hoi <= VaiTrongTran.NHIP - VaiTrongTran.LECH, hoi);
		}
		Kiem.dung("ma chieu khop voi ma Java", ma.equals(Set.of(VaiTrongTran.KHAI_HOAN, VaiTrongTran.UY_HIEP)), ma);
		for (String t : List.of(VaiTrongTran.TIENG_TRONG, VaiTrongTran.TIENG_CHUONG, VaiTrongTran.TIENG_GAM, VaiTrongTran.TIENG_LAC, VaiTrongTran.TIENG_DEM, VaiTrongTran.TIENG_TU_VA))
			Kiem.dung("co tieng " + t, BuiltInRegistries.SOUND_EVENT.containsKey(Identifier.withDefaultNamespace(t)), "");
	}
}
