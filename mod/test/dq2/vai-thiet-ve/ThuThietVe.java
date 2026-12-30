package dq2vai;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dq2nen.He;
import dq2nen.Kho2;
import dq2nen.loi.Json2;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.state.BlockState;

/** Thiết Vệ: cộng thù và chọn mục tiêu, khiêu khích, trần gai 3 % mỗi giây, vạch chịu đòn, hình học của vách, tuyệt kỹ theo bậc; tệp dữ liệu khớp với mã. */
public class ThuThietVe {
	private static final UUID VE = new UUID(0, 1), MANH = new UUID(0, 2), XA = new UUID(0, 3);

	public static void main(String[] a) {
		congThu();
		chonMucTieu();
		khongChe();
		gai();
		vachVaHe();
		vach();
		Kiem.moGame();
		Kiem.moKho();
		duLieu();
		khoiTrungBay();
		Kiem.xong();
	}

	private static void congThu() {
		Kiem.gan("don cua thiet ve sinh thu gap ba", VaiThietVe.thu(10, true), 30, 1e-9);
		Kiem.gan("nguoi khac sinh thu bang sat thuong", VaiThietVe.thu(10, false), 10, 1e-9);
		Kiem.gan("so am khong tinh", VaiThietVe.thu(-4, true), 0, 0);
		Kiem.gan("NaN khong tinh", VaiThietVe.thu(Double.NaN, true), 0, 0);
		Kiem.gan("khieu khich vuot nguoi dung dau", VaiThietVe.khieuKhich(Map.of(MANH, 100.0, VE, 30.0)), 140, 1e-9);
		Kiem.gan("so trong thi nhan diem nen", VaiThietVe.khieuKhich(Map.of()), 20, 1e-9);
	}

	private static void chonMucTieu() {
		Map<UUID, Double> diem = new LinkedHashMap<>();
		diem.put(MANH, 25.0);
		diem.put(VE, 30.0);
		diem.put(XA, 90.0);
		Kiem.dung("chon nguoi nhieu thu nhat", XA.equals(VaiThietVe.chon(diem, MANH, null, u -> true)), "xa");
		Kiem.dung("nguoi ngoai tam bi bo qua", VE.equals(VaiThietVe.chon(diem, null, null, u -> !u.equals(XA))), "ve");
		Kiem.dung("dang khieu khich thi nhin nguoi khieu khich", VE.equals(VaiThietVe.chon(diem, XA, VE, u -> true)), "ve");
		Kiem.dung("nguoi khieu khich ra ngoai tam thi theo diem", XA.equals(VaiThietVe.chon(diem, null, VE, u -> !u.equals(VE))), "xa");
		Kiem.dung("khong ai danh duoc thi de yen", VaiThietVe.chon(diem, VE, null, u -> false) == null, "null");
		diem.put(XA, 30.0);
		diem.put(MANH, 30.0);
		Kiem.dung("bang diem thi giu nguoi dang danh", VE.equals(VaiThietVe.chon(diem, VE, null, u -> true))
			&& XA.equals(VaiThietVe.chon(diem, XA, null, u -> true)), "giu");
	}

	private static void khongChe() {
		Kiem.gan("quai thuong chiu du 4 giay", VaiThietVe.thoiGian(VaiThietVe.GIU_DIA, 1, false), 80, 0);
		Kiem.gan("boss chi mot phan tu", VaiThietVe.thoiGian(VaiThietVe.GIU_DIA, 1, true), 20, 0);
		Kiem.gan("chua chon nhanh thi ngan hon", VaiThietVe.thoiGian(VaiThietVe.GIU_DIA, 0.7, false), 56, 0);
		Kiem.dung("than boss la boss", VaiThietVe.laBoss(Set.of("dqboss")), "");
		Kiem.dung("linh cua boss khong phai boss", !VaiThietVe.laBoss(Set.of("dqboss.linh")), "");
		Kiem.dung("quai thuong khong phai boss", !VaiThietVe.laBoss(Set.of("dqquai.hang.tinhnhue")), "");
	}

	private static void gai() {
		Kiem.gan("tra 40 % so truoc giap", VaiThietVe.phanGai(20, 1), 8, 1e-9);
		Kiem.gan("hieu qua 0,7", VaiThietVe.phanGai(20, 0.7), 5.6, 1e-9);
		Kiem.gan("so hong thi 0", VaiThietVe.phanGai(Double.POSITIVE_INFINITY, 1), 0, 0);
		VaiThietVe.SoGai so = new VaiThietVe.SoGai();
		Kiem.gan("duoi tran thi tra du", so.cho(100, 20, 1000), 20, 1e-9);
		Kiem.gan("chi con 10 trong tran 30", so.cho(105, 25, 1000), 10, 1e-9);
		Kiem.gan("het tran thi 0", so.cho(119, 25, 1000), 0, 1e-9);
		Kiem.gan("qua mot giay thi tra lai phan cu", so.cho(120, 25, 1000), 20, 1e-9);
		Kiem.dung("so het han thi don duoc", so.trong(500), "");
		VaiThietVe.SoGai s2 = new VaiThietVe.SoGai();
		double[] nhan = new double[600];
		for (int t = 0; t < nhan.length; t++) nhan[t] = t % 3 == 0 ? s2.cho(t, 50, 1000) : 0;
		double cao = 0;
		for (int t = 0; t < nhan.length; t++) {
			double c = 0;
			for (int i = Math.max(0, t - 19); i <= t; i++) c += nhan[i];
			cao = Math.max(cao, c);
		}
		Kiem.dung("moi giay khong qua 3 % mau boss", cao <= 30 + 1e-9, cao);
	}

	private static void vachVaHe() {
		Kiem.gan("mat 5 % mau: cong them 4 ngoai 1 diem nen", VaiThietVe.vachChiu(1, 20, 1), 4, 1e-9);
		Kiem.gan("don be chi co diem nen", VaiThietVe.vachChiu(0.1, 20, 1), 0, 0);
		Kiem.gan("do khien thi chi co diem nen", VaiThietVe.vachChiu(0, 20, 1), 0, 0);
		Kiem.gan("mau toi da hong thi 0", VaiThietVe.vachChiu(5, 0, 1), 0, 0);
		Kiem.gan("chua do duoc mau truoc don thi 0", VaiThietVe.vachChiu(-18, 20, 1), 0, 0);
		Kiem.gan("mot minh gay them 20 %", VaiThietVe.heRieng(true, true), 1.20, 0);
		Kiem.gan("mot minh chiu nhe 2 %", VaiThietVe.heRieng(true, false), 0.98, 0);
		Kiem.gan("co dong doi thi khong bu", VaiThietVe.heRieng(false, true), 1, 0);
		Kiem.gan("bac VII vach hep", VaiThietVe.rongVach(7), 5, 0);
		Kiem.gan("bac VIII vach du", VaiThietVe.rongVach(8), 9, 0);
		Kiem.gan("bac VII 5 giay", VaiThietVe.songVach(7), 100, 0);
		Kiem.gan("bac VIII 8 giay", VaiThietVe.songVach(8), 160, 0);
	}

	private static void vach() {
		// nhìn hướng +Z (yaw 0) từ gốc: vách ở z = 2,5, rộng 9
		VaiThietVe.Mat m = VaiThietVe.Mat.truoc(0, 64, 0, 0, 2.5, 9);
		Kiem.gan("tam vach truoc mat", m.z(), 2.5, 1e-9);
		Kiem.gan("phia nguoi dung la am", m.lech(0, 0), -2.5, 1e-9);
		Kiem.gan("phia ben kia la duong", m.lech(3, 4), 1.5, 1e-9);
		Kiem.gan("lech doc theo vach", Math.abs(m.doc(3, 4)), 3, 1e-9);
		Kiem.dung("ten bay qua giua vach bi chan", m.xuyen(0, 65, 5, 0, 65, 1), "");
		Kiem.dung("ten bay qua ngoai mep khong bi chan", !m.xuyen(5, 65, 5, 5, 65, 1), "");
		Kiem.dung("ten bay qua tren dinh khong bi chan", !m.xuyen(0, 68, 5, 0, 68, 1), "");
		Kiem.dung("ten chua toi vach thi chua chan", !m.xuyen(0, 65, 6, 0, 65, 4), "");
		Kiem.dung("ten bay doc theo vach khong bi chan", !m.xuyen(-3, 65, 4, 3, 65, 4), "");
		VaiThietVe.Mat q = VaiThietVe.Mat.truoc(10, 64, 10, 90, 2.5, 5);
		Kiem.gan("quay yaw 90 thi vach nam o phia -X", q.x(), 7.5, 1e-9);
		Kiem.dung("dan tu phia -X bi chan", q.xuyen(5, 65, 11, 9, 65, 11), "");
		Kiem.gan("con o phia xa cham vach thi day lui ra", VaiThietVe.canDay(0.1, 1, 0.4), 0.3, 1e-9);
		Kiem.gan("lot sang ben kia trong mot tick van keo ve", VaiThietVe.canDay(-0.8, 1, 0.4), 1.2, 1e-9);
		Kiem.gan("con phia gan day nguoc lai", VaiThietVe.canDay(-0.1, -1, 0.4), -0.3, 1e-9);
		Kiem.gan("chua cham thi khong dong", VaiThietVe.canDay(0.9, 1, 0.4), 0, 0);
	}

	/** Chuỗi dữ liệu của vách phải đọc ra đúng khối, nếu không game dựng khối rỗng và vách thành vô hình. */
	private static void khoiTrungBay() {
		List<String> ds = new ArrayList<>();
		ds.add(VaiThietVe.KINH_VACH);
		for (String he : He.TAM_HE) ds.add(He.cua(he).khoi());
		for (String khoi : ds) {
			try {
				CompoundTag the = TagParser.parseCompoundFully(VaiThietVe.theVach(khoi, -4.5, 3, 9, 0.25));
				BlockState b = BlockState.CODEC.parse(NbtOps.INSTANCE, the.get("block_state")).result().orElse(null);
				String doc = b == null ? "khong doc duoc" : BuiltInRegistries.BLOCK.getKey(b.getBlock()).getPath();
				Kiem.dung("khoi cua vach doc duoc " + khoi, khoi.equals(doc), doc);
				Kiem.dung("vach mang the de don sau su co " + khoi, the.getListOrEmpty("Tags").toString().contains("dq2.vach"), the);
			} catch (CommandSyntaxException e) {
				Kiem.dung("du lieu vach dung cu phap " + khoi, false, e.getMessage());
			}
		}
	}

	private static void duLieu() {
		JsonObject o = Kho2.mot("vai", "thiet_ve");
		Kiem.dung("co tep vai", o != null, "thiet_ve");
		if (o == null) return;
		Kiem.dung("lop tro dung", VaiThietVe.class.getName().equals(Json2.chu(o, "lop", "")) && Vai.class.isAssignableFrom(VaiThietVe.class), Json2.chu(o, "lop", ""));
		Kiem.gan("gay 0,74", Json2.so(o, "gay", 0), 0.74, 1e-9);
		Kiem.gan("chiu 0,68", Json2.so(o, "chiu", 0), 0.68, 1e-9);
		Kiem.gan("ban cong 3 %", Json2.so(o, "ban_cong", 0), 0.03, 1e-9);
		Kiem.gan("ban song 11 %", Json2.so(o, "ban_song", 0), 0.11, 1e-9);
		Map<String, Integer> hoi = new LinkedHashMap<>();
		Set<String> nhanh = new HashSet<>();
		for (JsonObject c : Json2.ds(o, "chieu")) {
			hoi.put(Json2.chu(c, "ma", ""), Json2.nguyen(c, "hoi", 0));
			nhanh.add(Json2.chu(c, "nhanh", ""));
		}
		Kiem.dung("du hai nhanh", nhanh.equals(Set.of("a", "b")), nhanh);
		Kiem.dung("ma chieu va hoi 18, 20 giay", hoi.equals(Map.of(VaiThietVe.TRAN_DIA, 360, VaiThietVe.DA_GAI, 400)), hoi);
		Kiem.dung("vach danh trong 1..3", SoVai.diem(o, "danh") >= 1 && SoVai.diem(o, "danh") <= 3, SoVai.diem(o, "danh"));
		Kiem.dung("vach bi danh trong 1..6", SoVai.diem(o, "bi_danh") >= 1 && SoVai.diem(o, "bi_danh") <= 6, SoVai.diem(o, "bi_danh"));
		Kiem.dung("du 3 loi dung va 3 meo", Json2.ds(o, "loi_dung").size() >= 3 && Json2.dsChu(o, "meo").size() >= 3, "");
		for (String t : List.of(VaiThietVe.TIENG_DAM, VaiThietVe.TIENG_KHIEN, VaiThietVe.TIENG_GAI, VaiThietVe.TIENG_GIAP, VaiThietVe.TIENG_CONG,
			VaiThietVe.TIENG_CHUONG, VaiThietVe.TIENG_MO)) {
			Kiem.dung("tieng co that " + t, BuiltInRegistries.SOUND_EVENT.containsKey(Identifier.withDefaultNamespace(t)), t);
		}
		Kiem.dung("kinh cua vach co that", BuiltInRegistries.BLOCK.containsKey(Identifier.withDefaultNamespace(VaiThietVe.KINH_VACH)), VaiThietVe.KINH_VACH);
	}
}
