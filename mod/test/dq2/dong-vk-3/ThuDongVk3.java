package dq2vukhi;

import chung.Kiem;
import com.google.gson.JsonObject;
import dq2nen.Kho2;
import dq2nen.loi.Json2;
import dq2nen.loi.ThamSo;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.world.phys.Vec3;

/** Sáu dòng chiêu: khuôn dữ liệu khớp lớp, và phần tính toán (đường lướt, vệt quay về, vận tốc kéo, chỗ rơi, nạp, chạm đất). */
public class ThuDongVk3 {
	private static final Map<String, List<String>> KHUON = Map.of(
		"lao_chem", List.of("DongLaoChem", "xa", "he", "hoi"),
		"moc_keo", List.of("DongMocKeo", "tam", "he", "hoi"),
		"mua_ten", List.of("DongMuaTen", "so", "he", "hoi"),
		"nap_song", List.of("DongNapSong", "can", "he", "dai", "hoi"),
		"nem_ve", List.of("DongNemVe", "he", "tam", "hoi"),
		"nhay_dap", List.of("DongNhayDap", "cao", "ban_kinh", "he", "hoi"));

	public static void main(String[] a) throws Exception {
		Kiem.moKho();
		khuon();
		mon();
		luot();
		bayVe();
		keo();
		mua();
		napVaDap();
		Kiem.xong();
	}

	private static void khuon() throws Exception {
		for (var e : KHUON.entrySet()) {
			String ma = e.getKey();
			List<String> y = e.getValue();
			JsonObject o = Kho2.mot("dong", ma);
			Kiem.dung(ma + ": co khuon loai vukhi", o != null && Json2.chu(o, "loai", "").equals("vukhi"), o);
			if (o == null) continue;
			String lop = Json2.chu(o, "lop", "");
			Kiem.dung(ma + ": tro dung lop", lop.equals("dq2vukhi." + y.get(0)), lop);
			Dong d = (Dong) Class.forName(lop).getDeclaredConstructor().newInstance();
			Kiem.dung(ma + ": lop co chuot phai", ChayDong.coDung(d), lop);
			ThamSo p = new ThamSo(o, new JsonObject(), 0);
			for (String t : y.subList(1, y.size())) Kiem.dung(ma + ": co tham so " + t, p.co(t) && p.so(t) > 0, t);
			// tầm chọn mục tiêu, tầm ném, sóng và vùng đập không được vượt tầm quét
			var so = o.getAsJsonObject("so");
			for (String t : List.of("tam", "dai", "ban_kinh", "xa")) if (so.has(t))
				Kiem.dung(ma + ": " + t + " toi da khong qua tam quet", so.getAsJsonObject(t).get("den").getAsDouble() <= DongLaoChem.TAM_QUET, so.getAsJsonObject(t));
		}
		Kiem.dung("thanh trung: nap song nap bang don", DongNapSong.class.getMethod("trung", Dong.Dung.class, net.minecraft.world.entity.LivingEntity.class, net.minecraft.world.damagesource.DamageSource.class, float.class).getDeclaringClass() == DongNapSong.class, "");
	}

	/** Mọi món trong dữ liệu thật dùng sáu dòng này đều dựng được tham số. */
	private static void mon() {
		int so = 0;
		for (String loai : List.of("vukhi", "congcu")) for (var m : Kho2.tatCa(loai).entrySet()) for (JsonObject x : Json2.ds(m.getValue(), "dong")) {
			String ma = Json2.chu(x, "ma", "");
			if (!KHUON.containsKey(ma)) continue;
			so++;
			JsonObject dat = x.has("so") ? x.getAsJsonObject("so") : new JsonObject();
			ThamSo p = new ThamSo(Kho2.mot("dong", ma), dat, 0);
			for (String t : dat.keySet()) Kiem.gan(m.getKey() + "/" + ma + "." + t + " khong bi ep ve bien", p.so(t), dat.get(t).getAsDouble(), 1e-9);
		}
		Kiem.dung("co mon dung sau dong nay", so > 0, so);
	}

	private static void luot() {
		for (double xa = 4; xa <= 9; xa += 0.5) {
			int b = DongLaoChem.soBuoc(xa);
			Kiem.dung("luot " + xa + ": moi tick khong qua 1,5 khoi va di du", xa / b <= 1.5 + 1e-9 && xa / b * b >= xa - 1e-9 && b <= 6, b);
		}
		for (double xa = 4; xa <= 9; xa += 0.5) {
			int b = DongLaoChem.soBuoc(xa);
			Vec3 v = new Vec3(xa / b, 0, 0);
			double di = 0;
			for (int i = 0; i < b; i++) di += DongLaoChem.vanTocNhip(v, i, b).x;
			Kiem.gan("luot " + xa + ": du so nhip day de di het duong", di, xa, 1e-9);
			Kiem.dung("luot " + xa + ": nhip cuoi ham lai", DongLaoChem.vanTocNhip(v, b, b).x < v.x / 4, "");
		}
		Vec3 h = DongLaoChem.huongNgang(new Vec3(0.6, 0.8, 0), 0);
		Kiem.dung("huong luot nam ngang, dai 1", h.y == 0 && Math.abs(h.length() - 1) < 1e-9 && h.x > 0.99, h);
		Vec3 len = DongLaoChem.huongNgang(new Vec3(0, 1, 0), 90);
		Kiem.dung("nhin thang len thi lay huong mat quay", Math.abs(len.x + 1) < 1e-9 && Math.abs(len.z) < 1e-9, len);
		Vec3 a = Vec3.ZERO, b = new Vec3(6, 0, 0);
		Kiem.gan("canh giua duong chem", DongLaoChem.cachDoan(new Vec3(3, 0, 1), a, b), 1, 1e-9);
		Kiem.gan("sau lung thi tinh toi dau doan", DongLaoChem.cachDoan(new Vec3(-2, 0, 0), a, b), 2, 1e-9);
		Kiem.gan("qua dich thi tinh toi cuoi doan", DongLaoChem.cachDoan(new Vec3(9, 4, 0), a, b), 5, 1e-9);
		Kiem.gan("dung yen thi la khoang cach toi diem", DongLaoChem.cachDoan(new Vec3(0, 0, 2), a, a), 2, 1e-9);
		Kiem.dung("trum va con dang giu khong bi keo", DongLaoChem.theTrum(Set.of("dqboss.moc_tinh")) && DongLaoChem.theTrum(Set.of("dqraid.boss")) && DongLaoChem.theTrum(Set.of("dq2.giu.ct")), "");
		Kiem.dung("quai thuong cua raid khong phai trum, trum raid thi co", !DongLaoChem.theTrum(Set.of("dqraid", "dqraid.2.4")) && DongLaoChem.theTrum(Set.of("dqraid", "dqraid.boss")), "");
		Kiem.dung("linh trum goi ra la quai thuong", !DongLaoChem.theTrum(Set.of("dqboss.linh")), "");
		Kiem.dung("than trum, mam hoi mau van khong bi keo", DongLaoChem.theTrum(Set.of("dqboss", "dqboss.moc_tinh")) && DongLaoChem.theTrum(Set.of("dqboss.mamhoi")), "");
		Kiem.gan("mang tot quet them it tick", DongLaoChem.tickTre(0), 3, 0);
		Kiem.gan("tre 300 ms thi quet them 6 tick nua", DongLaoChem.tickTre(300), 9, 0);
		Kiem.dung("do tre am hay qua lon deu bi kep", DongLaoChem.tickTre(-50) == 3 && DongLaoChem.tickTre(Integer.MAX_VALUE) == 20, "");
		Kiem.dung("quai thuong thi keo duoc", !DongLaoChem.theTrum(Set.of()) && !DongLaoChem.theTrum(Set.of("dqquai.hang.khoe", "dq2.thu.x")), "");
	}

	private static void bayVe() {
		Vec3 goc = new Vec3(10, 65, 10), huong = new Vec3(0, 0, 1), ben = new Vec3(-1, 0, 0), nguoi = new Vec3(16, 65, 8);
		double xa = 14;
		Kiem.dung("bat dau o tay", DongNemVe.diem(0, goc, goc, huong, ben, xa).distanceTo(goc) < 1e-9, "");
		Kiem.gan("giua duong ra xa nhat", DongNemVe.diem(0.5, goc, nguoi, huong, ben, xa).distanceTo(goc), xa, 1e-9);
		Kiem.dung("ket thuc ve tay du nguoi da di cho khac", DongNemVe.diem(1, goc, nguoi, huong, ben, xa).distanceTo(nguoi) < 1e-9, DongNemVe.diem(1, goc, nguoi, huong, ben, xa));
		double di = DongNemVe.diem(0.25, goc, goc, huong, ben, xa).x - goc.x, ve = DongNemVe.diem(0.75, goc, goc, huong, ben, xa).x - goc.x;
		Kiem.dung("di lech mot ben, ve lech ben kia", di * ve < 0, di + " / " + ve);
		for (double t : new double[] {4, 14, 16}) {
			int so = DongNemVe.soTick(t);
			double lon = 0;
			Vec3 truoc = goc;
			for (int i = 0; i < so; i++) {
				Vec3 nay = DongNemVe.diem((i + 1.0) / so, goc, goc, huong, ben, t);
				lon = Math.max(lon, nay.distanceTo(truoc));
				truoc = nay;
			}
			Kiem.dung("nem " + t + ": khong nhay coc giua hai tick, ve dung cho", lon < 3 && truoc.distanceTo(goc) < 1e-9, lon);
		}
	}

	private static void keo() {
		Vec3 mat = new Vec3(0, 1.6, 0), nhin = new Vec3(0, 0, 1);
		Kiem.gan("ngam trung con truoc mat", DongMocKeo.doc(mat, nhin, new Vec3(0.2, 1.4, 7), 1, 12), 7, 1e-9);
		Kiem.dung("lech ngoai ban kinh thi khong", DongMocKeo.doc(mat, nhin, new Vec3(3, 1.6, 7), 1, 12) < 0, "");
		Kiem.dung("sau lung thi khong", DongMocKeo.doc(mat, nhin, new Vec3(0, 1.6, -3), 1, 12) < 0, "");
		Kiem.dung("ngoai tam thi khong", DongMocKeo.doc(mat, nhin, new Vec3(0, 1.6, 15), 1, 12) < 0, "");
		Vec3 v = DongMocKeo.vanToc(new Vec3(-9, 0, 0), 1.8);
		Kiem.dung("keo ve phia nguoi va nhac khoi dat", v.x < 0 && v.z == 0 && v.y > 0.2, v);
		Kiem.dung("cang xa keo cang manh, co tran", DongMocKeo.vanToc(new Vec3(14, 0, 0), 1.8).x > -v.x && DongMocKeo.vanToc(new Vec3(100, 50, 0), 1.8).x <= 2.2 && DongMocKeo.vanToc(new Vec3(100, 50, 0), 1.8).y <= 1.1, "");
		Kiem.dung("sat ben thi khong day ngang", DongMocKeo.vanToc(new Vec3(1, 0, 0), 1.8).x == 0 && DongMocKeo.vanToc(Vec3.ZERO, 1.8).x == 0, "");
		// mô phỏng một thân theo vật lý của game: đứng đất thì tick đầu còn ma sát đất 0,546, sau đó bay với ma sát 0,91
		for (double xa : new double[] {6, 10, 14, 16}) for (double dau : new double[] {0.546, 0.91}) {
			Vec3 u = DongMocKeo.vanToc(new Vec3(xa, 0, 0), 1.8);
			double x = 0, y = 0, vx = u.x, vy = u.y, maSat = dau;
			do {
				x += vx;
				y += vy;
				vx *= maSat;
				maSat = 0.91;
				vy = (vy - 0.08) * 0.98;
			} while (y > 0);
			Kiem.dung("keo tu " + xa + " khoi (ma sat dau " + dau + "): lai gan it nhat mot nua, khong bay qua dich", x >= xa / 2 && x < xa, x);
		}
		Kiem.dung("trum, con khong day duoc, con to xac la nang", DongMocKeo.nang(true, 0, 0.6, 1.95) && DongMocKeo.nang(false, 1, 1.4, 2.7) && DongMocKeo.nang(false, 0, 4, 4), "");
		Kiem.dung("zombie va enderman keo duoc", !DongMocKeo.nang(false, 0, 0.6, 1.95) && !DongMocKeo.nang(false, 0, 0.6, 2.9), "");
	}

	private static void mua() {
		for (int so : new int[] {5, 8, 14}) {
			boolean trong = true;
			Set<Vec3> cho = new java.util.HashSet<>();
			for (int i = 0; i < so; i++) {
				Vec3 r = DongMuaTen.diemRoi(i, so, DongMuaTen.BAN_KINH);
				trong &= r.y == 0 && r.length() <= DongMuaTen.BAN_KINH;
				cho.add(r);
			}
			Kiem.dung(so + " mui roi trong vong, khong chong len nhau", trong && cho.size() == so, cho.size());
		}
	}

	private static void napVaDap() {
		double n = 0;
		int can = 8;
		for (int i = 0; i < 20; i++) n = DongNapSong.nap(n, can);
		Kiem.gan("nap khong qua can", n, can, 0);
		Kiem.gan("nap tung nac", DongNapSong.nap(3, can), 4, 0);
		Kiem.gan("so la coi nhu chua nap", DongNapSong.nap(Double.NaN, can), 1, 0);
		Kiem.gan("doi sang mon can it hon thi ep xuong", DongNapSong.nap(12, 5), 5, 0);
		double[] nho = new double[4];
		Kiem.dung("nhat dau duoc nap, ca o tick 0", DongNapSong.nhatMoi(nho, 0), nho[1]);
		Kiem.dung("don quet cung tick khong nap them", !DongNapSong.nhatMoi(nho, 0), nho[1]);
		Kiem.dung("tick sau nap tiep", DongNapSong.nhatMoi(nho, 1) && !DongNapSong.nhatMoi(nho, 1), nho[1]);
		Kiem.dung("chua roi dat thi chua nen", !DongNhayDap.chamDat(2, false, true), "");
		Kiem.dung("roi dat roi cham lai la nen", DongNhayDap.chamDat(9, true, true) && !DongNhayDap.chamDat(9, true, false), "");
		Kiem.dung("khong roi duoc thi nen tai cho", DongNhayDap.chamDat(DongNhayDap.KHONG_ROI, false, true), "");
	}
}
