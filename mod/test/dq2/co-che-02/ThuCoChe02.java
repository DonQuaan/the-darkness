package dq2coche;

import chung.Kiem;
import com.google.gson.JsonObject;
import dq2nen.Kho2;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.hoglin.Hoglin;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.monster.piglin.PiglinBrute;
import net.minecraft.world.phys.Vec3;

/** Phần tính thuần của bốn cơ chế gói co-che-02 và bốn tệp dữ liệu. */
public class ThuCoChe02 {
	public static void main(String[] a) throws Exception {
		khiLuc();
		donTu();
		chuoi();
		thuHan();
		xaTam();
		duLieu();
		doiThu();
		giuThu();
		thuNgoaiTam();
		Kiem.xong();
	}

	private static void khiLuc() {
		Kiem.gan("khi chua het tre thi chua hoi", CcThanhKhiLuc.hoiKhi(40, 20, 20, 12, 100), 40, 1e-9);
		Kiem.gan("qua tre mot giay hoi 12", CcThanhKhiLuc.hoiKhi(40, 40, 20, 12, 100), 52, 1e-9);
		Kiem.gan("khong qua toi da", CcThanhKhiLuc.hoiKhi(90, 2000, 20, 12, 100), 100, 1e-9);
		Kiem.gan("vua tieu xong thi giu nguyen, khi 0 khong am", CcThanhKhiLuc.hoiKhi(0, 0, 20, 12, 100), 0, 1e-9);
		Kiem.dung("khien chan that moi tinh la do", CcThanhKhiLuc.daDo(true, 0) && !CcThanhKhiLuc.daDo(true, 3) && !CcThanhKhiLuc.daDo(false, 0), "gio khien, khong mat mau");
	}

	private static void donTu() {
		Kiem.dung("kiem quet, giao va dinh ba xuyen",
			CcDonTu.loai("iron_sword").equals("quet") && CcDonTu.loai("copper_spear").equals("xuyen") && CcDonTu.loai("trident").equals("xuyen"), "quet, xuyen");
		Kiem.dung("riu va chuy nen, cuoc khong tu",
			CcDonTu.loai("netherite_axe").equals("nen") && CcDonTu.loai("mace").equals("nen") && CcDonTu.loai("diamond_pickaxe").isEmpty() && CcDonTu.loai("air").isEmpty() && CcDonTu.loai("").isEmpty(), "nen");
		Kiem.dung("phai ngoi du lau", !CcDonTu.du(-1, 500, 20) && !CcDonTu.du(100, 119, 20) && CcDonTu.du(100, 120, 20), "20 tick");
		Vec3 goc = Vec3.ZERO, huong = new Vec3(1, 0, 0);
		Kiem.gan("cach doan o giua", CcDonTu.cachDoan(goc, huong, 6, new Vec3(3, 2, 0)), 2, 1e-9);
		Kiem.gan("sau lung tinh tu dau doan", CcDonTu.cachDoan(goc, huong, 6, new Vec3(-4, 3, 0)), 5, 1e-9);
		Kiem.gan("qua dau kia tinh tu cuoi doan", CcDonTu.cachDoan(goc, huong, 6, new Vec3(9, 4, 0)), 5, 1e-9);
	}

	private static void chuoi() {
		int hoi = 12;
		int mot = CcChuoiBaDon.buoc(0, 1000, hoi, 10), hai = CcChuoiBaDon.buoc(mot, 12, hoi, 10), ba = CcChuoiBaDon.buoc(hai, 22, hoi, 10);
		Kiem.dung("ba nhat dung nhip", mot == 1 && hai == 2 && ba == 3, mot + " " + hai + " " + ba);
		Kiem.dung("xong ba thi dem lai", CcChuoiBaDon.buoc(3, 12, hoi, 10) == 1, "sau 3");
		Kiem.dung("danh voi hoac tre deu ve 1", CcChuoiBaDon.buoc(2, 6, hoi, 10) == 1 && CcChuoiBaDon.buoc(2, 23, hoi, 10) == 1 && CcChuoiBaDon.buoc(1, 11, hoi, 10) == 2, "lo nhip");
		Kiem.dung("he cua mon thang loai do", CcChuoiBaDon.hieu("tro", "iron_sword").equals("chay") && CcChuoiBaDon.hieu("huyet", "mace").equals("hut"), "tro, huyet");
		Kiem.dung("do thuong theo loai", CcChuoiBaDon.hieu("", "iron_sword").equals("yeu") && CcChuoiBaDon.hieu("", "mace").equals("day") && CcChuoiBaDon.hieu("", "iron_axe").equals("cham"), "loai");
		Kiem.dung("moc duoi va tren cua nhip", CcChuoiBaDon.buoc(1, 22, hoi, 10) == 2 && CcChuoiBaDon.buoc(1, 0, hoi, 10) == 1 && CcChuoiBaDon.buoc(0, 12, hoi, 10) == 1, "bien");
		for (String he : new String[] {"tro", "gai", "loi", "trieu", "huyet", "suong", "tich", "quang"})
			Kiem.dung("he " + he + " co chu mo ta", !CcChuoiBaDon.moTa(CcChuoiBaDon.hieu(he, "stick")).isBlank(), CcChuoiBaDon.hieu(he, "stick"));
	}

	private static void thuHan() {
		UUID a = new UUID(0, 1), b = new UUID(0, 2);
		Map<UUID, Double> diem = new HashMap<>(Map.of(a, 100.0, b, 105.0));
		Kiem.dung("hon it thi chua doi muc tieu", a.equals(CcBangThuHan.chon(diem, a, 1.1)), CcBangThuHan.chon(diem, a, 1.1));
		diem.put(b, 111.0);
		Kiem.dung("hon qua 10 % thi doi", b.equals(CcBangThuHan.chon(diem, a, 1.1)), CcBangThuHan.chon(diem, a, 1.1));
		Kiem.dung("chua danh ai thi lay nguoi dau bang", b.equals(CcBangThuHan.chon(diem, null, 1.1)), "null");
		Kiem.dung("bang rong thi khong ep", CcBangThuHan.chon(new HashMap<>(), a, 1.1) == null, "rong");
		diem.put(a, CcBangThuHan.khieuKhich(diem, 20));
		Kiem.dung("khieu khich keo duoc quai", a.equals(CcBangThuHan.chon(diem, b, 1.1)), diem.get(a));
		Kiem.gan("khieu khich khi chua ai co thu", CcBangThuHan.khieuKhich(new HashMap<>(), 20), 20, 1e-9);
		Kiem.dung("dang danh nguoi ngoai bang thi sang nguoi dau bang", a.equals(CcBangThuHan.chon(diem, new UUID(0, 3), 1.1)), "ngoai bang");
		Kiem.dung("dung 45 mau la tinh nhue, kem hon thi khong", CcBangThuHan.tinhNhue(Set.of(), 45, 45) && !CcBangThuHan.tinhNhue(Set.of(), 44.9, 45), "nguong");
		Kiem.dung("trum va quai tinh nhue duoc tinh", CcBangThuHan.tinhNhue(Set.of("dqboss"), 20, 45) && CcBangThuHan.tinhNhue(Set.of("dqquai.hang.tinhnhue"), 20, 45) && CcBangThuHan.tinhNhue(Set.of(), 100, 45), "tinh nhue");
		Kiem.dung("quai thuong va linh cua trum thi khong", !CcBangThuHan.tinhNhue(Set.of(), 20, 45) && !CcBangThuHan.tinhNhue(Set.of("dqboss.linh"), 20, 45), "thuong");
	}

	/** Thân nhắm bằng não chỉ giữ được người trong tầm nhìn: người nhiều thù nhất mà đứng xa thì nhường người ở gần, thù cũ vẫn còn. */
	private static void xaTam() {
		UUID xa = new UUID(0, 1), gan = new UUID(0, 2);
		Map<UUID, Double> diem = new HashMap<>(Map.of(xa, 75.0, gan, 20.0)), cach = Map.of(xa, 18.0, gan, 8.5);
		Kiem.dung("trong tam 32 thi danh nguoi nhieu thu nhat", CcBangThuHan.chon(CcBangThuHan.trongTam(diem, cach::get, 32), gan, 1.1).equals(xa), "32");
		Kiem.dung("trong tam 12 thi danh nguoi o gan", CcBangThuHan.chon(CcBangThuHan.trongTam(diem, cach::get, 12), null, 1.1).equals(gan), "12");
		Kiem.dung("khong ai trong tam thi khong ep ai", CcBangThuHan.chon(CcBangThuHan.trongTam(diem, cach::get, 5), null, 1.1) == null, "5");
		Kiem.dung("thu cua nguoi dung xa van con", diem.size() == 2 && diem.get(xa) == 75, diem);
	}

	/** Não thật của ba thân: đổi người bị nhắm phải đổi cả mối thù, nếu không họ piglin bỏ mục tiêu ngay tick sau. */
	private static void doiThu() throws Exception {
		Kiem.moGame();
		ServerPlayer mot = nguoi(1), hai = nguoi(2);
		for (Class<? extends LivingEntity> lop : java.util.List.of(PiglinBrute.class, Piglin.class, Hoglin.class)) {
			Brain<?> nao = nao(lop);
			boolean coThu = lop != Hoglin.class;
			for (ServerPlayer p : new ServerPlayer[] {mot, hai, mot}) {
				CcBangThuHan.nhoDich(nao, p);
				Object dich = nao.getMemoryInternal(MemoryModuleType.ATTACK_TARGET), thu = nao.getMemoryInternal(MemoryModuleType.ANGRY_AT);
				boolean dungThu = coThu ? java.util.Optional.of(p.getUUID()).equals(thu) : thu == null;
				Kiem.dung(lop.getSimpleName() + " nham nguoi " + p.getUUID().getLeastSignificantBits() + (coThu ? ", moi thu theo cung" : ", khong co o moi thu"),
					dich instanceof java.util.Optional<?> o && o.isPresent() && o.get() == p && dungThu, thu);
			}
		}
	}

	/** Game tự chuyển sang người ở gần mà mối thù còn của người đứng xa: nhịp giữ phải ghi lại mối thù, để yên ô mục tiêu. */
	private static void giuThu() throws Exception {
		ServerPlayer xa = nguoi(1), gan = nguoi(2);
		for (Class<? extends LivingEntity> lop : java.util.List.of(PiglinBrute.class, Piglin.class, Hoglin.class)) {
			Brain<?> nao = nao(lop);
			CcBangThuHan.nhoDich(nao, xa);
			nao.setMemory(MemoryModuleType.ATTACK_TARGET, gan);
			CcBangThuHan.ghiThu(nao, gan);
			Object thu = nao.getMemoryInternal(MemoryModuleType.ANGRY_AT);
			Kiem.dung(lop.getSimpleName() + " dang danh nguoi o gan: moi thu theo nguoi ay, muc tieu giu nguyen",
				nao.isMemoryValue(MemoryModuleType.ATTACK_TARGET, gan) && (lop == Hoglin.class ? thu == null : nao.isMemoryValue(MemoryModuleType.ANGRY_AT, gan.getUUID())), thu);
		}
	}

	/** Phép xét chạy mỗi tick: chỉ báo khi mối thù là của người đứng ngoài tầm nhìn 12 khối; sửa xong thì thôi báo. */
	private static void thuNgoaiTam() throws Exception {
		ServerPlayer xa = nguoi(1), gan = nguoi(2);
		Map<UUID, Double> cach = Map.of(xa.getUUID(), 13.4, gan.getUUID(), 1.0);
		for (Class<? extends LivingEntity> lop : java.util.List.of(PiglinBrute.class, Piglin.class, Hoglin.class)) {
			Brain<?> nao = nao(lop);
			boolean coThu = lop != Hoglin.class;
			String ten = lop.getSimpleName();
			Kiem.dung(ten + " chua thu ai: khong bao", !CcBangThuHan.thuNgoaiTam(nao, cach::get, 12), "");
			CcBangThuHan.nhoDich(nao, xa);
			nao.setMemory(MemoryModuleType.ATTACK_TARGET, gan);
			Kiem.dung(ten + " thu nguoi cach 13.4 khoi, tam 12", CcBangThuHan.thuNgoaiTam(nao, cach::get, 12) == coThu, coThu);
			Kiem.dung(ten + " tam 16 thi nguoi ay van trong tam", !CcBangThuHan.thuNgoaiTam(nao, cach::get, 16), "");
			CcBangThuHan.ghiThu(nao, gan);
			Kiem.dung(ten + " ghi lai moi thu xong thi thoi bao", !CcBangThuHan.thuNgoaiTam(nao, cach::get, 12), "");
		}
	}

	private static ServerPlayer nguoi(long so) throws Exception {
		ServerPlayer p = rong(ServerPlayer.class);
		dat("uuid", p, new UUID(0, so));
		return p;
	}

	@SuppressWarnings("unchecked")
	private static <T extends LivingEntity> Brain<T> nao(Class<T> lop) throws Exception {
		T than = rong(lop);
		dat("random", than, RandomSource.create(1));
		Field nguon = lop.getDeclaredField("BRAIN_PROVIDER");
		nguon.setAccessible(true);
		return ((Brain.Provider<T>) nguon.get(null)).makeBrain(than, Brain.Packed.EMPTY);
	}

	@SuppressWarnings("unchecked")
	private static <T> T rong(Class<T> lop) throws Exception {
		Field f = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
		f.setAccessible(true);
		return (T) ((sun.misc.Unsafe) f.get(null)).allocateInstance(lop);
	}

	private static void dat(String ten, Entity cua, Object gt) throws Exception {
		Field f = Entity.class.getDeclaredField(ten);
		f.setAccessible(true);
		f.set(cua, gt);
	}

	private static void duLieu() {
		Kiem.moKho();
		for (String ma : new String[] {"thanh_khi_luc", "don_tu", "chuoi_ba_don", "bang_thu_han"}) {
			JsonObject o = Kho2.mot("coche", ma);
			boolean co = o != null && !o.has("nhap") && o.get("cach_choi").getAsString().length() >= 40 && o.getAsJsonObject("so").size() > 0;
			boolean lop = false;
			try {
				lop = co && dq2nen.CoChe.class.isAssignableFrom(Class.forName(o.get("lop").getAsString()));
			} catch (ClassNotFoundException e) {
				System.out.println(e);
			}
			Kiem.dung("du lieu va lop cua " + ma, co && lop, ma);
		}
	}
}
