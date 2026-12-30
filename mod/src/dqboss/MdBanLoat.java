package dqboss;

import dq2nen.Chu;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

/**
 * Bắn loạt: quạt đạn bay thẳng theo những đường kẻ sẵn. Đợt đầu có một viên nhắm thẳng người, đợt sau chừa khe đúng chỗ đó,
 * nên đứng nguyên hay chạy bừa đều ăn đòn: phải đọc đường kẻ rồi lách.
 */
final class MdBanLoat implements MoDun {
	/** Hai đợt cách nhau chừng này tick, đủ để bước từ khe này sang khe kia. */
	private static final int CACH = 16;
	private static final double TAM = 26;
	private static final double CO_DAN = 0.35;
	/** Nửa bề ngang người cộng bán kính đạn. */
	static final double NUA = 0.3 + CO_DAN;

	@Override
	public Chieu.Dien dung(Tran t, LuotChieu l) {
		int so = l.p.nguyen("so"), dot = l.p.nguyen("dot");
		double toc = l.p.so("toc"), xoe = l.p.so("xoe");
		List<Chieu.Dien> ds = new ArrayList<>();
		for (int k = 0; k < dot; k++) ds.add(motDot(t, l, k, goc(so, xoe, k), toc));
		Chieu.Dien tat = Mau.noi(ds, CACH);
		return new Chieu.Dien() {
			@Override
			public boolean tick(int i) {
				if (i == 0) for (ServerPlayer p : t.gan) Chu.nhanh(p, "Nhìn đường đạn rồi lách vào khe!", ChatFormatting.GOLD);
				return tat.tick(i);
			}

			@Override
			public void dut() {
				tat.dut();
			}
		};
	}

	private static Chieu.Dien motDot(Tran t, LuotChieu l, int k, double[] goc, double toc) {
		Set<UUID> da = new HashSet<>();
		Vec3[] ngam = new Vec3[1];
		Chieu.Dien ban = Mau.banLoat(t, () -> {
			// mỗi đợt ngắm một người, lần lượt
			Vec3 v = t.gan.isEmpty() ? t.boss.getLookAngle() : t.gan.get(k % t.gan.size()).position().add(0, 0.9, 0).subtract(t.bung()).normalize();
			ngam[0] = Mau.huong(Vec3.ZERO, v);
			List<Vec3> ra = new ArrayList<>();
			for (double g : goc) ra.add(Mau.xoayNgang(v, g));
			return ra;
		}, l.bao, toc, TAM, l.rgb, (c, v) -> Ve.khoi(t.w, l.he.khoi(), c, 0.45), CO_DAN, l.he.hat(),
			() -> Ve.am(t.w, t.bung(), SoundEvents.CROSSBOW_SHOOT, 2, 0.7), p -> {
				if (da.add(p.getUUID())) l.trung(t, p);
			}, null);
		return i -> {
			boolean con = ban.tick(i);
			// còn đang báo thì khoanh chân người đang đứng ngay trên một đường đạn
			if (con && i % 5 == 0) for (ServerPlayer p : t.gan) {
				Vec3 d = p.position().subtract(t.boss.position());
				if (trung(d.dot(ngam[0]), d.dot(Mau.xoayNgang(ngam[0], 90)), goc, NUA)) Ve.vong(t.w, Ve.bui(l.rgb, 1.3), p.position(), 0.8);
			}
			return con;
		};
	}

	/**
	 * Góc (độ, so với hướng ngắm) của từng viên trong đợt thứ dot, so từ 2 trở lên. Đợt chẵn có viên ở góc 0;
	 * đợt lẻ dời nửa bước nên góc 0 thành khe. xoe từ 360 là bắn kín vòng.
	 */
	static double[] goc(int so, double xoe, int dot) {
		boolean tron = xoe >= 360;
		double buoc = tron ? 360.0 / so : xoe / (so - 1);
		double dau = tron ? 0 : -xoe / 2;
		if (!tron && so % 2 == 0) dau += buoc / 2; // số viên chẵn thì dời quạt cho có viên ở giữa
		if (dot % 2 == 1) dau += buoc / 2;
		double[] ra = new double[so];
		for (int i = 0; i < so; i++) ra[i] = dau + i * buoc;
		return ra;
	}

	/** doc, ngang: chỗ đứng so với boss, theo hướng ngắm và vuông góc với nó. nua: cách đường đạn chưa tới chừng này là trúng. */
	static boolean trung(double doc, double ngang, double[] goc, double nua) {
		for (double g : goc) {
			double c = Math.cos(Math.toRadians(g)), s = Math.sin(Math.toRadians(g));
			if (doc * c + ngang * s > 0 && Math.abs(doc * s - ngang * c) < nua) return true;
		}
		return false;
	}
}
