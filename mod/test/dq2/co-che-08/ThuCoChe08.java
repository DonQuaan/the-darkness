package dq2coche;

import chung.Kiem;
import com.google.gson.JsonObject;
import dq2nen.Kho2;
import dq2nen.Vung;
import dq2nen.loi.Json2;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

/** Phần tính của bốn cơ chế boss: kho và hướng của chúa vùng, boss ẩn và lễ vật, điều khoản khế, cuộc chạy giữ tín vật. */
public class ThuCoChe08 {
	/** Đi bộ và chạy nước rút, khối mỗi tick. */
	private static final double DI = 4.317 / 20, CHAY = 5.612 / 20;

	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		chuaVung();
		chuaVungDungKhiCoTran();
		doiDang();
		lanMo();
		khe();
		tinVat();
		Kiem.xong();
	}

	private static double so(String coChe, String ten) {
		return Json2.so(Kho2.mot("coche", coChe).getAsJsonObject("so"), ten, -1);
	}

	private static void chuaVung() {
		Kiem.dung("kho tang theo tung thuoc ha va khong vuot tran", CcChuaVungSongNgoaiSan.cuop(0, 2, 30) == 2 && CcChuaVungSongNgoaiSan.cuop(29, 2, 30) == 30, CcChuaVungSongNgoaiSan.cuop(29, 2, 30));
		Kiem.dung("bon huong chinh", List.of(CcChuaVungSongNgoaiSan.huong(1, 0), CcChuaVungSongNgoaiSan.huong(0, 1), CcChuaVungSongNgoaiSan.huong(-1, 0), CcChuaVungSongNgoaiSan.huong(0, -1))
				.equals(List.of("Đông", "Nam", "Tây", "Bắc")), CcChuaVungSongNgoaiSan.huong(-1, 0));
		Kiem.dung("huong cheo", CcChuaVungSongNgoaiSan.huong(5, -5).equals("Đông Bắc") && CcChuaVungSongNgoaiSan.huong(-5, 5).equals("Tây Nam"), CcChuaVungSongNgoaiSan.huong(5, -5));
	}

	/** Chỗ thả chúa vùng: công trình trên cao thì khỏi hỏi, còn lại hỏi quanh đó có trận không. */
	private static void chuaVungDungKhiCoTran() {
		var cu = CcKheNutBongToi.coTran;
		List<BlockPos> hoi = new ArrayList<>();
		CcKheNutBongToi.coTran = (w, o) -> {
			hoi.add(o);
			return o.getX() < 100;
		};
		BlockPos gan = new BlockPos(10, 70, 0), xa = new BlockPos(900, 70, 0);
		Kiem.dung("chua vung: quanh do dang danh boss thi khong ra", CcChuaVungSongNgoaiSan.boCho(null, gan) && hoi.equals(List.of(gan)), hoi);
		Kiem.dung("chua vung: khong co tran thi ra duoc", !CcChuaVungSongNgoaiSan.boCho(null, xa), "");
		hoi.clear();
		Kiem.dung("chua vung: tren cong trinh cua nguoi choi thi bo, khoi hoi tran", CcChuaVungSongNgoaiSan.boCho(null, new BlockPos(900, dqchung.TranCao.GOC + 2, 0)) && hoi.isEmpty(), hoi);
		CcKheNutBongToi.coTran = cu;
	}

	/** Husk ngập nước đổi hai lần: thành zombie rồi drowned, mỗi lần một mã mới. */
	private static void doiDang() {
		JsonObject so = new JsonObject();
		Kiem.dung("chua co chua vung thi khong nhan con doi dang nao", !CcChuaVungSongNgoaiSan.theoMa(so, "a", "b") && !so.has("id"), so);
		so.addProperty("id", "a");
		so.addProperty("kho", 12);
		Kiem.dung("con khac doi dang thi so giu nguyen", !CcChuaVungSongNgoaiSan.theoMa(so, "x", "y") && so.get("id").getAsString().equals("a"), so);
		Kiem.dung("chua vung doi dang hai lan: so theo ma moi, kho con nguyen", CcChuaVungSongNgoaiSan.theoMa(so, "a", "b") && CcChuaVungSongNgoaiSan.theoMa(so, "b", "c")
				&& so.get("id").getAsString().equals("c") && so.get("kho").getAsInt() == 12, so);
	}

	private static void lanMo() {
		Map<String, JsonObject> boss = Kho2.tatCa("boss");
		boolean duVong = true, dungVung = true, khongS = true, khongNhap = true;
		for (String v : Vung.TAT) {
			var thay = new HashSet<String>();
			for (int lan = 0; lan < 40; lan++) {
				String m = CcLanMoGoiBoss.chon(boss, v, lan);
				if (m == null) break;
				thay.add(m);
				dungVung &= v.equals(Json2.chu(boss.get(m), "vung", ""));
				khongS &= !"S".equals(Json2.chu(boss.get(m), "hang", ""));
				khongNhap &= !Json2.co(boss.get(m), "nhap", false);
			}
			long trongTep = boss.values().stream().filter(o -> v.equals(Json2.chu(o, "vung", "")) && !"S".equals(Json2.chu(o, "hang", "")) && !Json2.co(o, "nhap", false)).count();
			duVong &= thay.size() == Math.min(40, trongTep);
		}
		Kiem.dung("cac luot di het moi boss an co trong du lieu cua vung", duVong && !boss.isEmpty(), boss.size());
		Kiem.dung("boss an dung vung va khong phai hang S", dungVung && khongS, dungVung + " " + khongS);
		Kiem.dung("khong bao gio goi boss con nhap", khongNhap, khongNhap);
		JsonObject nhap = new JsonObject(), xong = new JsonObject();
		for (JsonObject o : List.of(nhap, xong)) {
			o.addProperty("vung", "sa_mac");
			o.addProperty("hang", "A");
		}
		nhap.addProperty("nhap", true);
		Kiem.dung("vung chi co boss nhap thi null", CcLanMoGoiBoss.chon(Map.of("a", nhap), "sa_mac", 0) == null, "null");
		Kiem.dung("luot nao cung bo qua boss nhap", "b".equals(CcLanMoGoiBoss.chon(Map.of("a", nhap, "b", xong), "sa_mac", 0))
				&& "b".equals(CcLanMoGoiBoss.chon(Map.of("a", nhap, "b", xong), "sa_mac", 1)), CcLanMoGoiBoss.chon(Map.of("a", nhap, "b", xong), "sa_mac", 1));
		Kiem.dung("vung khong co boss thi null", CcLanMoGoiBoss.chon(Map.of(), "sa_mac", 3) == null, "null");
		boolean monThat = true;
		for (String v : Vung.TAT) for (var l : CcLanMoGoiBoss.leVat(v))
			monThat &= l.so() > 0 && l.so() <= 64 && !l.ten().isBlank() && BuiltInRegistries.ITEM.containsKey(Identifier.parse(l.mon()));
		Kiem.dung("le vat cua 13 vung deu la mon co that", monThat, monThat);
		Kiem.dung("du manh moi trong mot gio choi", so("lan_mo_goi_boss", "can") <= so("lan_mo_goi_boss", "tran_gio"), so("lan_mo_goi_boss", "can"));
	}

	private static void khe() {
		Kiem.dung("mot dieu khoan thi chi ra chieu do", CcBossNhieuBacKhe.chieuThu(4, 0) == 2 && CcBossNhieuBacKhe.chieuThu(4, 7) == 2, CcBossNhieuBacKhe.chieuThu(4, 7));
		Kiem.dung("hai dieu khoan thi luan phien", CcBossNhieuBacKhe.chieuThu(5, 0) == 0 && CcBossNhieuBacKhe.chieuThu(5, 1) == 2 && CcBossNhieuBacKhe.chieuThu(5, 2) == 0, CcBossNhieuBacKhe.chieuThu(5, 1));
		Kiem.dung("ba dieu khoan quay du vong", CcBossNhieuBacKhe.chieuThu(7, 0) == 0 && CcBossNhieuBacKhe.chieuThu(7, 1) == 1 && CcBossNhieuBacKhe.chieuThu(7, 2) == 2 && CcBossNhieuBacKhe.chieuThu(7, 3) == 0, CcBossNhieuBacKhe.chieuThu(7, 2));
		Kiem.dung("tran moi gio du cho it nhat mot tran ky du ba", so("boss_nhieu_bac_khe", "tran_gio") >= 3, so("boss_nhieu_bac_khe", "tran_gio"));
	}

	/** Người cầm đứng ngỡ ngàng treTick rồi chạy thẳng tới bệ với tốc độ toc; true là tới bệ trước khi bóng chạm lưng. */
	private static boolean toiBe(double toc, int treTick) {
		double xaBe = so("cuong_doat_tin_vat", "xa_be"), tocBong = so("cuong_doat_tin_vat", "toc_bong") * 2;
		int cho = (int) so("cuong_doat_tin_vat", "cho"), han = (int) so("cuong_doat_tin_vat", "han");
		Vec3 be = new Vec3(xaBe, 0, 0), bong = CcCuongDoatTinVat.bongDau(Vec3.ZERO, be);
		for (int tuoi = 0; tuoi <= han; tuoi += 2) {
			Vec3 nguoi = new Vec3(toc * Math.max(0, tuoi + 2 - treTick), 0, 0);
			if (nguoi.distanceTo(be) <= 2.5) return true;
			if (tuoi < cho) continue;
			bong = CcCuongDoatTinVat.duoi(bong, nguoi, tocBong);
			if (bong.distanceTo(nguoi) < 1.2) return false;
		}
		return false;
	}

	private static void tinVat() {
		int don = 0;
		for (int i = 0; i < 12; i++) don = CcCuongDoatTinVat.giu(don, 20, 60);
		Kiem.dung("danh don lien tay thi cong dan", don == 12, don);
		Kiem.dung("ngung tay qua lau thi dem lai", CcCuongDoatTinVat.giu(11, 61, 60) == 1, CcCuongDoatTinVat.giu(11, 61, 60));
		Vec3 gan = CcCuongDoatTinVat.duoi(Vec3.ZERO, new Vec3(0.2, 0, 0), 0.6), xa = CcCuongDoatTinVat.duoi(Vec3.ZERO, new Vec3(10, 0, 0), 0.6);
		Kiem.dung("bong tien tung buoc, khong vuot dich", gan.x == 0.2 && Math.abs(xa.x - 0.6) < 1e-9, gan.x + " " + xa.x);
		Kiem.dung("chay nuoc rut thi toi be", toiBe(CHAY, 0), CHAY);
		Kiem.dung("cham mot giay roi chay nuoc rut van toi be", toiBe(CHAY, 20), 20);
		Kiem.dung("dung ngo ba giay thi mat", !toiBe(CHAY, 60), 60);
		Kiem.dung("di bo thi bi duoi kip", !toiBe(DI, 0), DI);
		Vec3 sau = CcCuongDoatTinVat.bongDau(new Vec3(5, 64, 5), new Vec3(29, 66, 5));
		Kiem.dung("bong xuat phat sau lung, khong nam tren duong toi be", Math.abs(sau.x - 2) < 1e-9 && sau.y == 64 && Math.abs(sau.z - 5) < 1e-9, sau);
		var goc = new HashSet<Long>();
		for (int h = 0; h < 8; h++) goc.add(Math.floorMod(Math.round(CcCuongDoatTinVat.lechBe(h) / (Math.PI / 4)), 8L));
		Kiem.dung("thu be du tam huong, huong xa boss truoc", goc.size() == 8 && CcCuongDoatTinVat.lechBe(0) == 0, goc);
	}
}
