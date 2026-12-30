package dqboss;

import chung.Kiem;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.BossEvent.BossBarColor;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownExperienceBottle;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownSplashPotion;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Lớp nền chiêu boss: vệt báo đi cùng chiêu bị cắt, vệt lao đúng tầm trúng, vật đánh được không nuốt đồ của người chơi. */
public class ThuNenBoss {
	private static sun.misc.Unsafe u;

	public static void main(String[] a) throws Exception {
		Kiem.moGame();
		Field f = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
		f.setAccessible(true);
		u = (sun.misc.Unsafe) f.get(null);
		ngat();
		catLaDon();
		moiKhuonDon();
		voBoc();
		vetLao();
		damTuong();
		mepVuc();
		vatCham();
		tenNhanh();
		Kiem.xong();
	}

	private static Tran tran(LoaiBoss.Kieu kieu) {
		return new Tran(new LoaiBoss("thu_nen", "Thử", 400, 5, 8, 0.27, 1.5, kieu, 0x29B6F6, BossBarColor.BLUE, EntityTypes.ZOMBIE, l -> l.soGd = 3), UUID.randomUUID(), null, Vec3.ZERO);
	}

	private static void ngat() throws Exception {
		Kiem.dung("chieu dung khong khai thi khong ngat duoc", Chieu.dung("A", 1, t -> i -> false).ngat() == 0, "");
		Kiem.dung("chieu di khong khai thi khong ngat duoc", Chieu.di("A", 1, t -> i -> false).ngat() == 0, "");
		Kiem.dung("ham tao bon tham so: ngat 0", new Chieu("A", 2, true, t -> i -> false).ngat() == 0, "");
		Kiem.dung("khai ngat thi giu dung so tick", new Chieu("A", 2, true, t -> i -> false, 30).ngat() == 30, "");
		int moc = 0;
		List<LoaiBoss> goc = truong(LoaiBoss.class, "GOC", null);
		for (LoaiBoss l : goc) for (Chieu c : l.chieu) moc += c.ngat();
		Kiem.dung("12 boss goc khong co chieu ngat duoc", goc.size() == 12 && moc == 0, goc.size() + " boss, " + moc);
	}

	@SuppressWarnings("unchecked")
	private static <T> T truong(Class<?> lop, String ten, Object o) throws Exception {
		Field f = lop.getDeclaredField(ten);
		f.setAccessible(true);
		return (T) f.get(o);
	}

	/** Gỡ vật thật cần thế giới, nên cho sổ trận ở trạng thái đang gỡ: vật cần gỡ được xếp hàng, đếm được. */
	private static void catLaDon() throws Exception {
		Tran t = tran(LoaiBoss.Kieu.BO);
		Map<Entity, Integer> soVet = truong(Tran.class, "vet", t);
		List<Entity> cho = truong(SoTran.class, "boSau", null);
		Entity phap = (Entity) u.allocateInstance(Arrow.class), khac = (Entity) u.allocateInstance(Arrow.class);
		phap.setId(1);
		khac.setId(2);
		soVet.put(phap, 100);
		soVet.put(khac, 100);
		List<Entity> v = new ArrayList<>(List.of(phap));
		int[] chay = {0};
		Chieu.Dien d = Mau.coVet(t, v, i -> ++chay[0] < 3);
		boolean mot = d.tick(0), hai = d.tick(1), ba = d.tick(2);
		Kiem.dung("khong bi cat: dien nhu cu, vet con nguyen", mot && hai && !ba && t.soBao() == 2, t.soBao());
		SoTran.dangGo = true;
		try {
			Mau.noi(List.of(d, i -> false), 5).dut();
			Kiem.dung("bi cat, ke ca trong chieu ghep: go vet cua chieu, khong dung vet khac", t.soBao() == 1 && soVet.containsKey(khac) && cho.contains(phap) && !cho.contains(khac), t.soBao());
			int con = cho.size();
			d.dut();
			Kiem.dung("cat lan hai khong go gi them", cho.size() == con, cho.size());
		} finally {
			SoTran.dangGo = false;
			cho.clear();
		}
	}

	/** Khuôn nào đặt vệt báo thì phải tự khai dut(); khuôn viết gọn bằng lambda dùng dut() rỗng của Chieu.Dien. */
	private static void moiKhuonDon() throws Exception {
		Tran t = tran(LoaiBoss.Kieu.BO);
		Vec3 o = Vec3.ZERO;
		var hat = ParticleTypes.CLOUD;
		Map<String, Chieu.Dien> ds = Map.of(
			"hut", Mau.hut(t, () -> o, 8, 24, 40, 0.1, 3, 1, hat, c -> {}, p -> {}),
			"tiaThang", Mau.tiaThang(t, List::of, 10, 1, 24, 1, hat, () -> {}, p -> {}),
			"tiaXoay", Mau.tiaXoay(t, 2, 10, 24, 40, 2, 1, hat, p -> {}),
			"anToan", Mau.anToan(t, 1, 2, 40, 20, 5, 1, "", hat, null, p -> {}, p -> {}),
			"vongNo", Mau.vongNo(t, List.of(o), 2, 24, 1, c -> {}, p -> {}),
			"vung", Mau.vung(t, List.of(o), 2, 24, 40, 10, 1, hat, p -> {}),
			"song", Mau.song(t, () -> o, 9, 24, 0.5, 1, hat, p -> {}),
			"lao", Mau.lao(t, 1, 10, 1, 24, 0.8, 1, null, p -> {}, null),
			"goi", Mau.goi(t, 1, 24, 1, (i, c) -> {}));
		for (var e : ds.entrySet()) {
			Kiem.dung(e.getKey() + ": co viec don khi bi cat", e.getValue().getClass().getMethod("dut").getDeclaringClass() != Chieu.Dien.class, "");
			e.getValue().dut(); // cắt trước tick đầu: chưa có gì để gỡ, không được ném lỗi
		}
		Kiem.dung("cat truoc tick dau khong sao", t.soBao() == 0, t.soBao());
	}

	/** Các vỏ bọc dùng chung của boss gốc phải chuyển lời "bị cắt" xuống khuôn bên trong, không thì vệt của khuôn vẫn nằm lại sân. */
	private static void voBoc() throws Exception {
		Tran t = tran(LoaiBoss.Kieu.BO);
		int[] don = {0};
		Chieu.Dien trong = Mau.coDut(i -> i < 5, () -> don[0]++), phu = i -> false;
		for (Class<?> c : List.of(MocTinh.class, LoiDieu.class, HaiVuong.class)) boc(c, "chamDoan", don, t, List.of(), trong);
		boc(DiemVuong.class, "kem", don, t, trong, phu);
		boc(BoChieu.class, "keoTheo", don, t, trong, phu);
	}

	private static void boc(Class<?> lop, String ten, int[] don, Object... thamSo) throws Exception {
		for (var m : lop.getDeclaredMethods()) {
			if (!m.getName().equals(ten) || m.getParameterCount() != thamSo.length) continue;
			m.setAccessible(true);
			Chieu.Dien d = (Chieu.Dien) m.invoke(null, thamSo);
			int truoc = don[0];
			d.dut();
			Kiem.dung(lop.getSimpleName() + "." + ten + ": bi cat thi khuon ben trong duoc don", don[0] == truoc + 1, don[0]);
			return;
		}
		Kiem.dung(lop.getSimpleName() + "." + ten + ": con ham de thu", false, "");
	}

	/** Vệt lao vẽ ra phải trùng vùng trúng: đứng vừa quá đầu vệt hay vừa ngoài mép thì thoát, trong vệt thì trúng. */
	private static void vetLao() {
		for (double[] x : new double[][] {{13, 1.5, 0.85}, {18, 1.7, 0.95}, {8, 1, 0.6}, {24, 2.4, 1.3}}) {
			double dai = x[0], rong = x[1], toc = x[2];
			double toi = Mau.daiLao((int) Math.ceil(dai / toc), toc, rong);
			String ten = "lao dai " + dai + " rong " + rong;
			Kiem.dung(ten + ": trong dau vet thi trung", MdLao.trung(toi - 0.05, 0, dai, rong, toc), toi);
			Kiem.dung(ten + ": qua dau vet thi thoat", !MdLao.trung(toi + 0.05, 0, dai, rong, toc), toi);
			Kiem.dung(ten + ": ngoai mep vet thi thoat", !MdLao.trung(dai / 2, rong + 0.51, dai, rong, toc), rong + 0.5);
		}
	}

	private static void damTuong() {
		Vec3 a = new Vec3(3, 70, 3);
		double toc = 1.25;
		Vec3 doc = new Vec3(0.2, -0.98, 0).normalize().scale(toc);
		Kiem.dung("boss bay bo gan thang dung khong phai dam tuong", !Mau.dam(a, a.add(doc), toc, false), "");
		Kiem.dung("boss bay bi dat chan lai thi dung", Mau.dam(a, a.add(doc.x, 0, 0), toc, false), "");
		Kiem.dung("boss bo roi xuong ho ma khong tien duoc van la dam tuong", Mau.dam(a, a.add(0.1, -1, 0), toc, true), "");
		for (LoaiBoss l : List.of(LoaiBoss.LOI_DIEU, LoaiBoss.HAI_VUONG, LoaiBoss.HEO_VUONG)) Kiem.dung(l.ma + " la boss goc: van chi so do doi ngang", Mau.soNgang(l), "");
		Kiem.dung("boss du lieu di bo so do doi ngang", Mau.soNgang(tran(LoaiBoss.Kieu.BO).loai), "");
		Kiem.dung("boss du lieu bay, boi so ca chieu cao", !Mau.soNgang(tran(LoaiBoss.Kieu.BAY).loai) && !Mau.soNgang(tran(LoaiBoss.Kieu.BOI).loai), "");
		Kiem.dung("boss bo chay thong thi khong", !Mau.dam(a, a.add(toc, -0.08, 0), toc, true), "");
	}

	/** Sàn mặt y = 64 tới x = 10, từ đó trở đi thấp hơn sau khối (sau lớn là vực). */
	private static java.util.function.Predicate<Vec3> san(int sau) {
		return c -> c.y < (c.x < 10 ? 64 : 64 - sau);
	}

	/** Số bước boss lao từ x = 0 đi được trước khi dừng, và chỗ dừng. */
	private static double laoToi(int sau, double toc, double nua) {
		Vec3 h = new Vec3(1, 0, 0), a = new Vec3(0.5, 64, 0.5);
		for (int i = 0; i < 40 && !Mau.hetSan(a.add(h.scale(toc)), h, nua, san(sau)); i++) a = a.add(h.scale(toc));
		return a.x;
	}

	private static void mepVuc() {
		for (double toc : new double[] {0.6, 0.95, 1.3}) for (double nua : new double[] {0.3, 0.9, 1.6}) {
			double x = laoToi(200, toc, nua);
			Kiem.dung("lao toc " + toc + " nua than " + nua + ": dung lai con du san duoi tam, sat mep", x < 10 && x >= 10 - toc - nua, x);
		}
		Kiem.dung("bac thap bon khoi la doc, van lao tiep", laoToi(4, 1, 0.9) > 30, laoToi(4, 1, 0.9));
		Kiem.dung("thap nam khoi la vuc", laoToi(5, 1, 0.9) < 10, laoToi(5, 1, 0.9));
		Vec3 h = new Vec3(1, 0, 0), khe = new Vec3(10.5, 64, 0.5);
		java.util.function.Predicate<Vec3> ranh = c -> c.y < 64 && (c.x < 10 || c.x >= 11);
		Kiem.dung("ranh rong mot khoi: than to luot qua, than nho thi dung", !Mau.hetSan(khe, h, 0.9, ranh) && Mau.hetSan(khe, h, 0.3, ranh), "");
		Kiem.dung("phia truoc la tuong thi khong phai vuc", !Mau.hetSan(khe, h, 0.3, c -> c.x >= 10 && c.y < 70), "");
		Tran bay = tran(LoaiBoss.Kieu.BAY), boi = tran(LoaiBoss.Kieu.BOI), goc = new Tran(LoaiBoss.HEO_VUONG, UUID.randomUUID(), null, Vec3.ZERO);
		Kiem.dung("boss bay, boss boi, boss goc khong xet mep vuc", !Mau.toiMep(bay, h, 1) && !Mau.toiMep(boi, h, 1) && !Mau.toiMep(goc, h, 1), "");
	}

	/** Tên kéo căng bay 3 khối mỗi tick: xuất phát lệch kiểu nào thì khung hẹp nhất cũng phải thấy, và chỉ khi đường bay thật sự cắt qua. */
	private static void tenNhanh() {
		AABB khung = new AABB(-0.5, 64, -0.5, 0.5, 65.4, 0.5).inflate(0.4);
		int thay = 0, cu = 0, truot = 0;
		for (int i = 0; i < 30; i++) {
			boolean moi = false, xua = false, ngoai = false;
			for (double x = -20 - 0.1 * i; x < 20; x += 3) {
				Vec3 truoc = new Vec3(x, 64.8, 0), nay = truoc.add(3, 0, 0);
				AABB than = AABB.ofSize(nay, 0.5, 0.5, 0.5);
				moi |= VatCham.quaKhung(khung, than, truoc, nay);
				xua |= khung.intersects(than);
				ngoai |= VatCham.quaKhung(khung, than.move(0, 0, 1.5), truoc.add(0, 0, 1.5), nay.add(0, 0, 1.5));
			}
			if (moi) thay++;
			if (xua) cu++;
			if (ngoai) truot++;
		}
		Kiem.dung("ten bay nhanh xuyen khung van tinh, moi cho xuat phat", thay == 30, thay + "/30, chi xet cuoi tick thi " + cu + "/30");
		Kiem.dung("ten bay lech ra ngoai thi khong tinh", truot == 0, truot);
		Vec3 cam = new Vec3(3, 64.8, 0);
		Kiem.dung("ten dung truoc khung chua toi noi thi khong tinh", !VatCham.quaKhung(khung, AABB.ofSize(cam, 0.5, 0.5, 0.5), new Vec3(6, 64.8, 0), cam), "");
	}

	private static Projectile dan(Class<? extends Projectile> lop) throws Exception {
		return (Projectile) u.allocateInstance(lop);
	}

	private static void vatCham() throws Exception {
		for (Class<? extends Projectile> c : List.of(Arrow.class, ThrownTrident.class, Snowball.class)) Kiem.dung(c.getSimpleName() + " tinh la don", VatCham.laDon(dan(c)), "");
		for (Class<? extends Projectile> c : List.of(ThrownEnderpearl.class, ThrownSplashPotion.class, ThrownExperienceBottle.class, FishingHook.class)) Kiem.dung(c.getSimpleName() + " bay ngang thi de yen", !VatCham.laDon(dan(c)), "");
		Kiem.dung("dinh ba khong bi nuot", VatCham.giuLai(dan(ThrownTrident.class)), "");
		Kiem.dung("ten thuong trung thi mat", !VatCham.giuLai(dan(Arrow.class)), "");
	}
}
