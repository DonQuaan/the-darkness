package dq2quai;

import chung.Kiem;
import com.google.gson.JsonObject;
import dq2nen.Kho2;
import dq2nen.loi.Json2;
import dq2nen.loi.ThamSo;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.phys.Vec3;

/** Bốn nết lao tới, mạnh ban đêm, mạnh trong mưa, ném vật: lớp dựng được từ dữ liệu, mọi loài đọc đủ tham số, phần tính cho ra trận công bằng. */
public class ThuNetBonNet {
	/** Người đi bộ được chừng này khối mỗi tick (4,3 khối mỗi giây), nửa bề ngang người 0,3. */
	private static final double DI_BO = 0.215, NUA_NGUOI = 0.3;
	private static final Map<String, List<String>> NET = Map.of("lao_toi", List.of("tam", "luc", "nhip"), "manh_dem", List.of("gay", "toc"),
		"manh_mua", List.of("gay", "hoi"), "nem_vat", List.of("tam", "st", "nhip"));

	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		lop();
		thamSoLoai();
		lao();
		demMua();
		nem();
		Kiem.xong();
	}

	private static void lop() {
		Map<String, Class<?>> can = Map.of("lao_toi", NetLaoToi.class, "manh_dem", NetManhDem.class, "manh_mua", NetManhMua.class, "nem_vat", NetNemVat.class);
		can.forEach((ma, lop) -> {
			Net n = SoQuai.net(ma);
			Kiem.dung("dung duoc net " + ma, n != null && n.getClass() == lop, n);
		});
	}

	/** Tên tham số mã đọc phải đúng tên khai, ở mọi loài đang mang bốn nết. */
	private static void thamSoLoai() {
		List<String> hong = new ArrayList<>();
		int lan = 0;
		for (var e : Kho2.tatCa("quai").entrySet()) {
			for (JsonObject n : Json2.ds(e.getValue(), "net")) {
				String ma = Json2.chu(n, "ma", "");
				if (!NET.containsKey(ma)) continue;
				lan++;
				try {
					ThamSo p = new ThamSo(Kho2.mot("net", ma), n.has("so") ? n.getAsJsonObject("so") : new JsonObject(), 0);
					NET.get(ma).forEach(p::so);
				} catch (RuntimeException x) {
					hong.add(e.getKey() + " " + ma + ": " + x.getMessage());
				}
			}
		}
		Kiem.dung("moi loai mang bon net doc du tham so", lan > 0 && hong.isEmpty(), lan + " lan, hong " + hong);
	}

	private static double[] khoang(String net, String so) {
		JsonObject x = Kho2.mot("net", net).getAsJsonObject("so").getAsJsonObject(so);
		return new double[] {x.get("tu").getAsDouble(), x.get("den").getAsDouble()};
	}

	private static void lao() {
		Kiem.dung("don lao khung it nhat 12 tick, lap chan", NetLaoToi.KHUNG >= 12 && NetLaoToi.KHUNG % 2 == 0, NetLaoToi.KHUNG);
		Kiem.dung("qua gan thi khong lay da", !NetLaoToi.trongTam(2.9, 0, 10, false), 2.9);
		Kiem.dung("trong tam thi lay da", NetLaoToi.trongTam(3, 0, 10, false) && NetLaoToi.trongTam(10, -3, 10, false), "3 va 10");
		Kiem.dung("ngoai tam thi thoi", !NetLaoToi.trongTam(10.1, 0, 10, false), 10.1);
		Kiem.dung("con di bo khong lao len cao, con bay thi duoc", !NetLaoToi.trongTam(6, 4, 10, false) && NetLaoToi.trongTam(6, 4, 10, true), "lech 4");
		double[] luc = khoang("lao_toi", "luc"), tam = khoang("lao_toi", "tam");
		boolean toiNoi = true;
		for (double l = luc[0]; l <= luc[1] + 1e-9; l += 0.1)
			for (double x = 3; x <= tam[1]; x += 0.5) toiNoi &= NetLaoToi.soTickLao(x, l) * l >= x;
		Kiem.dung("lao toi duoc cho nguoi dung o moi luc va moi tam", toiNoi, "luc " + luc[0] + ".." + luc[1] + ", tam " + tam[1]);
		Kiem.dung("so tick lao co san va tran", NetLaoToi.soTickLao(0, 1.6) == 3 && NetLaoToi.soTickLao(100, 0.7) == NetLaoToi.LAO_NHIEU, "3 va 20");
		double[] nhip = khoang("lao_toi", "nhip");
		int dai = NetLaoToi.KHUNG + NetLaoToi.LAO_NHIEU + NetLaoToi.NGHI;
		Kiem.dung("hoi ngan nhat van chua cho nghi giua hai cu lao thuong", nhip[0] > dai, nhip[0] + " > " + dai);
		List<String> cam = new ArrayList<>();
		for (var e : Kho2.tatCa("quai").entrySet())
			for (JsonObject n : Json2.ds(e.getValue(), "net"))
				if (Json2.chu(n, "ma", "").equals("lao_toi") && SoQuai.loai(e.getKey()).than() == EntityTypes.CREEPER) cam.add(e.getKey());
		Kiem.dung("con creeper lao toi khong dung don than (don do khong tru mau)",
			!cam.isEmpty() && !NetLaoToi.danhBangThan(EntityTypes.CREEPER, 5) && NetLaoToi.danhBangThan(EntityTypes.ZOMBIE, 5), cam);
		Kiem.dung("than khong co so danh thi gay don thang", !NetLaoToi.danhBangThan(EntityTypes.ZOMBIE, 0), 0);
		Kiem.gan("goc nhin ve +z", NetLaoToi.gocNhin(0, 1), 0, 1e-4);
		Kiem.gan("goc nhin ve +x", NetLaoToi.gocNhin(1, 0), -90, 1e-4);
	}

	private static void demMua() {
		Kiem.dung("chieu co ngay dem: theo troi, khong theo do sang", NetManhDem.toi(true, true, 15) && !NetManhDem.toi(true, false, 0), "overworld");
		Kiem.dung("chieu khong ngay dem: theo do sang", NetManhDem.toi(false, false, 7) && !NetManhDem.toi(false, false, 8), "nether, end");
		Kiem.gan("cong them vao tay", NetManhDem.themVaoTay(10, 0.35), 3.5, 1e-9);
		Kiem.gan("than khong danh thi khong cong", NetManhDem.themVaoTay(0, 0.6), 0, 1e-9);
		Kiem.dung("don da an chi so, khong boi", !NetManhDem.canBoi(true, true, false), "tay");
		Kiem.dung("phep, than khong chi so tay, vat nem thi boi",
			NetManhDem.canBoi(true, false, false) && NetManhDem.canBoi(false, true, false) && NetManhDem.canBoi(true, true, true), "3 truong hop");
		Kiem.dung("don tay da cong phan them thi da an", NetManhDem.daAnChiSo(true, false, false, false, 7), "zombie dem");
		Kiem.dung("ten ban ra da lay chi so cua con ban, khong cong lan nua", NetManhDem.daAnChiSo(false, true, false, false, 7), "xuong cam cung");
		Kiem.dung("ten cua loai khong co so danh thi chua an", !NetManhDem.daAnChiSo(false, true, false, false, 0), "danh 0");
		Kiem.dung("don cham cua khung: chua an", !NetManhDem.daAnChiSo(true, false, false, true, 7), "meo, phu thuy");
		Kiem.dung("phep, thuoc nem chua an", !NetManhDem.daAnChiSo(false, false, false, false, 7), "gian tiep");
		Kiem.dung("vu no cua than khong an chi so tay", !NetManhDem.daAnChiSo(true, false, true, false, 7), "creeper mua");
		boolean dao = true;
		for (double x = 0.5; x <= 20; x += 0.5) {
			// đúng công thức của Player.hurtServer: dễ, thường, khó
			double de = Math.min(x / 2 + 1, x), kho = x * 3 / 2;
			dao &= Math.abs(NetManhDem.truocDoKho(de, 1) - x) < 1e-9 && NetManhDem.truocDoKho(x, 2) == x && Math.abs(NetManhDem.truocDoKho(kho, 3) - x) < 1e-9;
		}
		Kiem.dung("nhat boi tinh tu so truoc khi game nhan do kho, ca ba muc", dao, "0,5..20");
		Kiem.gan("nhat boi theo don da trung", NetManhDem.nhatBoi(10, 0.4), 4, 1e-9);
		Kiem.gan("nhat boi it nhat mot diem", NetManhDem.nhatBoi(1, 0.2), 1, 1e-9);
		Kiem.gan("don bi chan het thi khong boi", NetManhDem.nhatBoi(0, 0.7), 0, 1e-9);
		Kiem.dung("nhat boi toi sau khoang mien don", NetManhDem.CHO_BOI > 10, NetManhDem.CHO_BOI);
		Kiem.gan("nhat boi tinh theo ca don truoc giap", NetManhDem.gocBoi(2.1, 5, 2, false), 5, 1e-9);
		Kiem.gan("do kho Kho, khong MCEndgame: so truoc giap da nhan 1,5", NetManhDem.gocBoi(3, 7.5, 3, false), 5, 1e-9);
		Kiem.gan("do kho Kho, co MCEndgame: so truoc giap chua nhan", NetManhDem.gocBoi(3, 5, 3, true), 5, 1e-9);
		Kiem.gan("do tron bang khien thi khong co gi de boi", NetManhDem.gocBoi(0, 5, 2, true), 0, 1e-9);
		Kiem.gan("khong do duoc truoc giap thi lay mau mat", NetManhDem.gocBoi(4.5, -1, 3, true), 3, 1e-9);
		dungSat();
		Kiem.gan("hoi 1 phan tram moi giay, xet moi 10 tick", NetManhMua.luongHoi(36, 0.01, 10), 0.18, 1e-6);
		Kiem.gan("hoi 0 thi khong hoi", NetManhMua.luongHoi(96, 0, 10), 0, 1e-9);
		double[] hoi = khoang("manh_mua", "hoi");
		Kiem.dung("hoi toi da van duoi 4 phan tram mau moi giay", NetManhMua.luongHoi(100, hoi[1], 20) < 4, NetManhMua.luongHoi(100, hoi[1], 20));
	}

	/** Người chơi rút gọn: đúng luật miễn đòn của LivingEntity.hurtServer (còn trên 10 tick thì chỉ ăn phần chênh, không thì ăn trọn và mở khoảng 20 tick). */
	private static final class NguoiMau implements NetManhDem.MienDon {
		int con;
		float nang;
		double mat;

		@Override
		public int con() {
			return con;
		}

		@Override
		public float nang() {
			return nang;
		}

		@Override
		public void dat(int c, float n) {
			con = c;
			nang = n;
		}

		boolean an(double st) {
			if (con > 10) {
				if (st <= nang) return false;
				mat += st - nang;
			} else {
				con = 20;
				mat += st;
			}
			nang = (float) st;
			return true;
		}
	}

	/** Đứng sát một con gây đòn chạm cong tick, có so con quái khác cùng đánh xen vào; trả số máu mất. */
	private static double matMau(double danh, double gay, int khac, int tick) {
		NguoiMau p = new NguoiMau();
		List<Integer> boi = new ArrayList<>();
		for (int t = 0; t < tick; t++) {
			if (p.con > 0) p.con--;
			if (boi.remove((Integer) t)) NetManhDem.ngoaiMienDon(p, () -> p.an(NetManhDem.nhatBoi(danh, gay)));
			if (t % DqQuai2.HOI_CHAM == 0 && p.an(danh) && gay > 0) boi.add(t + NetManhDem.CHO_BOI);
			if (khac > 0 && t % khac == 5) p.an(danh * 2); // nhát nặng của con khác
		}
		return p.mat;
	}

	/** Lỗi cũ: nhát bồi mở khoảng miễn đòn mới nên đòn chạm sau chỉ ăn phần chênh, đêm mất máu bằng ngày. */
	private static void dungSat() {
		Kiem.gan("meo dung sat 100 tick, ban ngay", matMau(5, 0, 0, 100), 25, 1e-6);
		Kiem.gan("meo dung sat 100 tick, ban dem manh hon dung phan khai", matMau(5, 0.45, 0, 100), 25 * 1.45, 1e-4);
		double ngay = matMau(5, 0, 20, 400), dem = matMau(5, 0.45, 20, 400);
		Kiem.gan("co con khac danh xen thi nhat boi van vao tron", dem - ngay, 20 * 5 * 0.45, 1e-3);
		List<String> yeu = new ArrayList<>();
		int dem2 = 0;
		for (String ma : Kho2.tatCa("quai").keySet()) {
			SoQuai.Loai l = SoQuai.loai(ma);
			if (l == null || !l.cham()) continue;
			for (SoQuai.DatNet n : l.net()) {
				if (!n.ma().equals("manh_dem") && !n.ma().equals("manh_mua")) continue;
				dem2++;
				double gay = n.p().so("gay"), muon = 1 + Math.max(1, l.danh() * gay) / l.danh();
				if (Math.abs(matMau(l.danh(), gay, 0, 200) / matMau(l.danh(), 0, 0, 200) - muon) > 1e-4) yeu.add(ma);
			}
		}
		Kiem.dung("moi loai danh bang cach cham manh hon dung so trong tep", dem2 > 0 && yeu.isEmpty(), dem2 + " loai, lech " + yeu);
		NguoiMau p = new NguoiMau();
		p.dat(7, 5);
		try {
			NetManhDem.ngoaiMienDon(p, () -> { throw new IllegalStateException("thu"); });
		} catch (IllegalStateException e) {
			p.mat = -1;
		}
		Kiem.dung("don nem loi van tra lai khoang mien don", p.mat == -1 && p.con == 7 && p.nang == 5, p.con + " " + p.nang);
	}

	private static void nem() {
		Kiem.dung("don nem khung it nhat 12 tick, lap chan", NetNemVat.KHUNG >= 12 && NetNemVat.KHUNG % 2 == 0, NetNemVat.KHUNG);
		Kiem.dung("dung sat chan thi khong nem", !NetNemVat.tamNem(3, 12) && NetNemVat.tamNem(4, 12) && !NetNemVat.tamNem(13, 12), "3, 4, 13");
		Kiem.dung("di bo kip buoc khoi vong truoc khi vat roi", NetNemVat.tickBay(0) * DI_BO > NetNemVat.BAN_KINH + NUA_NGUOI, NetNemVat.tickBay(0) * DI_BO);
		Kiem.dung("xa hon bay lau hon, co tran", NetNemVat.tickBay(18) > NetNemVat.tickBay(12) && NetNemVat.tickBay(100) == NetNemVat.tickBay(30), NetNemVat.tickBay(18));
		Vec3 dau = new Vec3(0, 65.6, 0), dich = new Vec3(12, 64.2, 5);
		double cao = NetNemVat.doVong(13);
		Kiem.dung("duong nem bat dau o tay, ket o cho roi",
			NetNemVat.diem(dau, dich, cao, 0).distanceTo(dau) < 1e-9 && NetNemVat.diem(dau, dich, cao, 1).distanceTo(dich) < 1e-9, cao);
		Kiem.gan("giua duong vong cao hon day cung", NetNemVat.diem(dau, dich, cao, 0.5).y, (dau.y + dich.y) / 2 + cao, 1e-9);
		Kiem.dung("vong qua duoc tuong hai khoi giua duong", NetNemVat.diem(dau, dich, cao, 0.5).y > 66, NetNemVat.diem(dau, dich, cao, 0.5).y);
		Kiem.dung("trong vong thi trung", NetNemVat.trongVung(1, 0, 1) && NetNemVat.trongVung(1.5, -0.2, 0), "gan tam");
		Kiem.dung("trung thang vao dau (vo o sat dinh dau) van mat mau", NetNemVat.trongVung(0, -2.1, 0), "-2.1");
		Kiem.dung("ngoai vong hoac lech tang thi truot",
			!NetNemVat.trongVung(1.2, 0, 1.2) && !NetNemVat.trongVung(0, 3, 0) && !NetNemVat.trongVung(0, -3, 0), "ra ngoai");
	}
}
