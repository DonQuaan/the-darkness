package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.He;
import dq2nen.Kho2;
import java.lang.reflect.Field;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.projectile.arrow.Arrow;

/** Phân thân: đánh đúng con thật thì yên và boss khựng, đánh bóng thì trúng, ở mọi mức tham số; vòng đứng đủ thưa để một nhát không chạm hai con. */
public class ThuPhanThan {
	/** Tầm với tay 3 khối cộng nửa thân mục tiêu và quét ngang 1 khối. */
	private static final double TAM_VOI = 4.5;

	public static void main(String[] a) throws Exception {
		Kiem.moGame();
		Kiem.moKho();
		JsonObject khai = Kho2.mot("modun", "phan_than"), ds = khai.getAsJsonObject("so");
		for (String muc : new String[] {"tu", "mac", "den"}) {
			int so = ds.getAsJsonObject("so").get(muc).getAsInt(), lau = ds.getAsJsonObject("lau").get(muc).getAsInt();
			for (int nguoi : new int[] {1, 4}) vong(muc + ", " + nguoi + " nguoi", MdPhanThan.soBong(so, nguoi) + 1);
			danh(muc, MdPhanThan.soBong(so, 4), lau);
		}
		Kiem.dung("mot minh toi da hai bong", MdPhanThan.soBong(4, 1) == 2 && MdPhanThan.soBong(2, 1) == 2 && MdPhanThan.soBong(4, 2) == 4, MdPhanThan.soBong(4, 1));
		quay();
		cong();
		tuTay();
		Kiem.dung("mot minh, tham so be nhat van con bong de tim", MdPhanThan.soBong(1, 1) == 1 && MdPhanThan.soBong(2, 0) == 2, MdPhanThan.soBong(1, 1));
		Kiem.dung("vong giua san nho nhat van lot", MdPhanThan.lotSan(0, 24), 24);
		Kiem.dung("vong sat mep van lot, qua mep thi tim tam khac", MdPhanThan.lotSan(49, 48) && !MdPhanThan.lotSan(49.5, 48), 49);
		LuotChieu l = new LuotChieu(khai, JsonParser.parseString("{\"ten\":\"Thử\",\"st\":8,\"so\":{\"so\":4,\"lau\":160}}").getAsJsonObject(), He.cua("tich"));
		Kiem.dung("luot chieu doc dung", l.st == 8 && l.p.nguyen("so") == 4 && l.p.nguyen("lau") == 160 && l.bao >= 24, l.bao);
		Kiem.xong();
	}

	/** Mỗi con là thật một lần: đứng áp sát nó từ phía ngoài hay phía trong vòng thì không con nào khác trong tầm với. */
	private static void vong(String ten, int tong) {
		double ganNhat = 99, lechVong = 0;
		for (int that = 0; that < tong; that++) {
			double g = MdPhanThan.goc(that, tong, 17);
			double[] c = MdPhanThan.diem(g);
			lechVong = Math.max(lechVong, Math.abs(Math.hypot(c[0], c[1]) - MdPhanThan.VONG));
			for (double xa : new double[] {-2, 2}) {
				double px = c[0] * (MdPhanThan.VONG + xa) / MdPhanThan.VONG, pz = c[1] * (MdPhanThan.VONG + xa) / MdPhanThan.VONG;
				for (int k = 0; k < tong; k++) {
					double[] d = MdPhanThan.diem(MdPhanThan.goc(k, tong, 17));
					double cach = Math.hypot(d[0] - px, d[1] - pz);
					if (k != that) ganNhat = Math.min(ganNhat, cach);
				}
			}
		}
		Kiem.gan(ten + ": moi con dung tren vong 6", lechVong, 0, 1e-9);
		Kiem.dung(ten + ": ap sat con that thi khong voi toi bong", ganNhat > TAM_VOI, ganNhat);
	}

	private static void danh(String ten, int bong, int lau) {
		Kiem.dung(ten + ": danh dung con that thi khong trung", !MdPhanThan.trung(false, true, 100, null), "that");
		Kiem.dung(ten + ": quet trung ca hai thi khong trung", !MdPhanThan.trung(true, true, 100, null), "ca hai");
		Kiem.dung(ten + ": danh bong thi trung", MdPhanThan.trung(true, false, 100, null), "bong");
		Kiem.dung(ten + ": dung yen khong danh thi khong trung", !MdPhanThan.trung(false, false, 100, null), "dung yen");
		Kiem.dung(ten + ": tim ra som thi khung", MdPhanThan.xet(true, bong, lau / 2 - 1, lau) == MdPhanThan.Ket.KHUNG, lau / 2 - 1);
		Kiem.dung(ten + ": tim ra muon thi chi tan bong", MdPhanThan.xet(true, bong, lau / 2, lau) == MdPhanThan.Ket.TAN, lau / 2);
		Kiem.dung(ten + ": chua ai tim ra thi con tiep", MdPhanThan.xet(false, bong, lau - 1, lau) == MdPhanThan.Ket.TIEP, lau - 1);
		Kiem.dung(ten + ": het gio thi tan", MdPhanThan.xet(false, bong, lau, lau) == MdPhanThan.Ket.TAN, lau);
		Kiem.dung(ten + ": vo het bong thi tan", MdPhanThan.xet(false, 0, 1, lau) == MdPhanThan.Ket.TAN, 0);
		Kiem.dung(ten + ": duoi 40 vat, duoi 8 quai phu", bong <= 7 && MdPhanThan.SO_KHOI + 2 + bong < 40, bong);
	}

	private static void quay() {
		for (int bao : new int[] {MdPhanThan.QUAY_IT_NHAT, 60, 90}) {
			double truoc = 0, nhanhNhat = 0;
			boolean tien = true;
			for (int i = 0; i < bao; i++) {
				double x = MdPhanThan.quay(i, bao);
				tien &= x > truoc;
				nhanhNhat = Math.max(nhanhNhat, x - truoc);
				truoc = x;
			}
			Kiem.dung("bao " + bao + ": quay mot chieu, khong giat lui", tien, truoc);
			Kiem.gan("bao " + bao + ": dung dung mot vong", truoc, 1, 1e-9);
			Kiem.dung("bao " + bao + ": moi tick di duoi 1,5 khoi", nhanhNhat * 2 * Math.PI * MdPhanThan.VONG < 1.5, nhanhNhat * 2 * Math.PI * MdPhanThan.VONG);
		}
	}

	/** Chỉ đòn chính tay người chơi mới tính là tìm ra hay đánh nhầm. Thực thể chỉ cần đúng lớp, không gọi gì tới nó. */
	private static void tuTay() throws Exception {
		Field f = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
		f.setAccessible(true);
		var u = (sun.misc.Unsafe) f.get(null);
		Entity nguoi = (Entity) u.allocateInstance(ServerPlayer.class), soi = (Entity) u.allocateInstance(Wolf.class), ten = (Entity) u.allocateInstance(Arrow.class);
		var so = VanillaRegistries.createWorldLookup().lookupOrThrow(Registries.DAMAGE_TYPE);
		var danh = so.getOrThrow(DamageTypes.PLAYER_ATTACK);
		Kiem.dung("chem bang tay thi tinh", MdPhanThan.tuTay(new DamageSource(danh, nguoi)), "chem");
		Kiem.dung("chieu cua nguoi choi thi tinh", MdPhanThan.tuTay(new DamageSource(danh, null, nguoi)), "chieu");
		Kiem.dung("ten cua nguoi choi ban thi tinh", MdPhanThan.tuTay(new DamageSource(so.getOrThrow(DamageTypes.ARROW), ten, nguoi)), "ten");
		Kiem.dung("thu nuoi can thi khong tinh", !MdPhanThan.tuTay(new DamageSource(so.getOrThrow(DamageTypes.MOB_ATTACK), soi)), "thu");
		Kiem.dung("gai tren giap cao thi khong tinh", !MdPhanThan.tuTay(new DamageSource(so.getOrThrow(DamageTypes.THORNS), nguoi)), "gai");
		Kiem.dung("nang chay thi khong tinh", !MdPhanThan.tuTay(new DamageSource(so.getOrThrow(DamageTypes.ON_FIRE))), "chay");
	}

	/** Mỗi người một đòn mỗi đợt, và nhận ra cả đòn rất nhỏ lên con thật. */
	private static void cong() {
		Kiem.dung("mot nhat vo hai bong chi an mot don", !MdPhanThan.trung(true, false, 100, 100), 0);
		Kiem.dung("dot sau danh nham lai trung", MdPhanThan.trung(true, false, 100 + MdPhanThan.CACH_PHAT, 100), MdPhanThan.CACH_PHAT);
		UUID x = new UUID(0, 1), y = new UUID(0, 2);
		Kiem.dung("chua ai danh them thi khong tinh", !MdPhanThan.tang(Map.of(x, 5f), Map.of(x, 5f)), 5);
		Kiem.dung("don nho len boss mau lon van nhan ra", MdPhanThan.tang(Map.of(x, 20000f), Map.of(x, 20000.5f)), 0.5);
		Kiem.dung("nguoi moi danh trung lan dau", MdPhanThan.tang(Map.of(x, 5f), Map.of(x, 5f, y, 0.3f)), 0.3);
	}
}
