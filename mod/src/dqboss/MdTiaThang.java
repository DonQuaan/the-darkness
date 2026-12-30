package dqboss;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Tia thẳng: các vệt toả hình quạt từ chân boss, một vệt nhắm đúng người bị chọn, chém cùng lúc. Né bằng cách bước ngang vào khe giữa hai vệt. */
final class MdTiaThang implements MoDun {
	/** Phần khe thừa ra ngoài bề rộng chém, để bước ngang còn chỗ đứng. */
	private static final double DU = 0.3;

	@Override
	public Chieu.Dien dung(Tran t, LuotChieu l) {
		int so = l.p.nguyen("so");
		double dai = l.p.so("dai"), rong = l.p.so("rong"), xoe = l.p.so("xoe");
		return Mau.tiaThang(t, () -> {
			// gốc và hướng khoá ngay lúc hiện vệt báo, người chơi chạy đi thì vệt không đuổi theo
			Vec3 goc = MdHut.chanBoss(t);
			ServerPlayer p = MdHut.nham(t);
			Vec3 ngam = p == null ? Mau.huong(Vec3.ZERO, Vec3.directionFromRotation(0, t.boss.getYRot())) : Mau.huong(goc, p.position());
			double buoc = buoc(so, xoe, rong, p == null ? dai : Math.hypot(p.getX() - goc.x, p.getZ() - goc.z));
			List<Vec3[]> vet = new ArrayList<>();
			for (int i = 0; i < so; i++) vet.add(new Vec3[] {goc, Mau.xoayNgang(ngam, lech(i, so, buoc))});
			return vet;
		}, dai, rong, l.bao, l.rgb, l.he.hat(), () -> Ve.am(t.w, t.boss.position(), l.he.tieng(), 2, 1.1), l.cham(t));
	}

	/**
	 * Góc (độ) giữa hai vệt liền nhau. Lấy "xoe", nhưng nới ra nếu người đứng cách gốc xa khối không còn khe để lách;
	 * cả quạt không quá một vòng.
	 */
	static double buoc(int so, double xoe, double rong, double xa) {
		double khe = 2 * Math.toDegrees(Math.asin(Math.min(1, (rong + 0.3 + DU) / Math.max(1, xa))));
		return Math.min(360.0 / Math.max(1, so), Math.max(xoe, khe));
	}

	/** Góc lệch của vệt thứ i so với hướng ngắm; luôn có một vệt lệch 0, kể cả khi số vệt chẵn. */
	static double lech(int i, int so, double buoc) {
		return (i - so / 2) * buoc;
	}

	/** Đúng điều kiện trúng của Mau.tiaThang. dx, dy, dz: người so với gốc vệt; hx, hz: hướng vệt. */
	static boolean trung(double dx, double dy, double dz, double hx, double hz, double dai, double rong) {
		double doc = dx * hx + dz * hz;
		double ngang = Math.abs(dx * hz - dz * hx);
		return doc > -0.5 && doc < dai && ngang < rong + 0.3 && Math.abs(dy) < 5;
	}
}
