package dqboss;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Hàng nổ chạy từ boss về phía mục tiêu, nhiều hàng thì xoè ra hai bên. Né bằng cách bước ngang vào khe giữa hai hàng. */
final class MdHangNo implements MoDun {
	/** Tổng vòng báo tối đa của một lượt; mỗi vòng tốn hai vệt. */
	static final int TOI_DA_O = 40;

	@Override
	public Chieu.Dien dung(Tran t, LuotChieu l) {
		int bao = Mau.bao(t, l.bao);
		ServerPlayer muc = t.muc != null ? t.muc : t.gan.isEmpty() ? null : t.gan.getFirst();
		if (muc == null || t.boss == null) return i -> false;
		int hang = l.p.nguyen("hang"), so = soO(l.p.nguyen("so"), hang), cachTick = l.p.nguyen("cach_tick");
		double cach = l.p.so("cach"), r = l.p.so("ban_kinh");
		Vec3 a = t.boss.position();
		Vec3 d = muc.position().subtract(a);
		boolean boi = t.loai.kieu == LoaiBoss.Kieu.BOI && d.lengthSqr() > 1e-4;
		Vec3 h = boi ? d.normalize() : Mau.huong(a, muc.position());
		double xa = boi ? d.length() : d.horizontalDistance();
		double lech = lechDau(xa, cach);
		Set<UUID> da = new HashSet<>(); // cả lượt chỉ ăn một lần, dù các vòng đè lên nhau
		Consumer<ServerPlayer> trung = p -> {
			if (da.add(p.getUUID())) l.trung(t, p);
		};
		List<Chieu.Dien> ds = new ArrayList<>();
		for (int k = 0; k < hang; k++) {
			Vec3 huong = Mau.xoayNgang(h, gocHang(k, r, xa));
			ds.add(Mau.hangNo(t, a.add(huong.scale(lech)), huong, so, cach, r, bao, cachTick, l.rgb, c -> no(t, l, c, r), trung));
		}
		return Mau.noi(ds, 0);
	}

	private static void no(Tran t, LuotChieu l, Vec3 c, double r) {
		Ve.hat(t.w, l.he.hat(), c.add(0, 0.4, 0), (int) (r * 8), r * 0.4, 0.5, r * 0.4, 0.05);
		Ve.am(t.w, c, l.he.tieng(), 1, 0.9);
	}

	/** Số vòng mỗi hàng: nhiều hàng thì hàng ngắn lại cho đủ trong trần vệt báo. */
	static int soO(int so, int hang) {
		return Math.min(so, TOI_DA_O / Math.max(1, hang));
	}

	/** Dời gốc hàng (âm là lùi) để có một vòng rơi đúng chỗ mục tiêu đang đứng: đứng nguyên là trúng. */
	static double lechDau(double xa, double cach) {
		return xa - cach * Math.max(1, Math.floor(xa / cach));
	}

	/** Góc (độ) của hàng thứ k: 0, rồi hai bên. Đủ rộng để giữa hai hàng còn khe đứng ở tầm mục tiêu. */
	static double gocHang(int k, double r, double xa) {
		double khe = Math.toDegrees(2 * Math.asin(Math.min(1, (r + 0.75) / Math.max(0.1, xa))));
		int bac = (k + 1) / 2;
		return Math.clamp(khe, 36, 72) * (k % 2 == 1 ? bac : -bac);
	}

	/** Phép trúng của một vòng như Tran.trong trên mặt đất; dx, dz tính từ tâm vòng. */
	static boolean trungVong(double dx, double dz, double r) {
		return Math.hypot(dx, dz) < r + 0.25;
	}

	/** (x, z) tính từ boss, mục tiêu lúc khoá hướng ở (xa, 0): điểm này có nằm trong vòng nào của cả lượt không. */
	static boolean trung(double x, double z, double xa, int hang, int so, double cach, double r) {
		for (int i = 1, n = soO(so, hang); i <= n; i++) if (trungDot(x, z, xa, hang, i, cach, r)) return true;
		return false;
	}

	/** Như trung() nhưng chỉ xét đợt nổ thứ i (từ 1): vòng thứ i của mọi hàng nổ cùng một tick. */
	static boolean trungDot(double x, double z, double xa, int hang, int i, double cach, double r) {
		double doc = lechDau(xa, cach) + cach * i;
		for (int k = 0; k < hang; k++) {
			double g = Math.toRadians(gocHang(k, r, xa));
			if (trungVong(x - Math.cos(g) * doc, z - Math.sin(g) * doc, r)) return true;
		}
		return false;
	}
}
