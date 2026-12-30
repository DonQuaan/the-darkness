package dqboss;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Vùng ở lại dưới chân người, đứng trong là mất máu theo nhịp. Né bằng cách bước ra khỏi vòng và đừng quay lại. */
final class MdVung implements MoDun {
	/** Vùng bù đặt cách mục tiêu hai lần bán kính cộng khoảng này, để quanh vùng giữa luôn còn lối đứng. */
	private static final double HO = 1.5;
	/** Boss còn bận thêm bấy nhiêu tick sau khi vùng bắt đầu cắn. */
	private static final int GIU_THEM = 10;

	@Override
	public Chieu.Dien dung(Tran t, LuotChieu l) {
		int bao = Mau.bao(t, l.bao);
		double r = l.p.so("ban_kinh");
		List<Vec3> tam = tam(t, r, l.p.nguyen("so"));
		if (tam.isEmpty()) return i -> false;
		Set<UUID> daNhip = new HashSet<>(); // hai vùng chồng nhau vẫn chỉ cắn một lần mỗi nhịp
		Chieu.Dien vung = Mau.vung(t, tam, r, bao, l.p.nguyen("lau"), l.p.nguyen("nhip"), l.rgb, l.he.hat(), p -> {
			if (daNhip.add(p.getUUID())) l.trung(t, p);
		});
		return Mau.nenRoi(t, i -> {
			daNhip.clear();
			if (i == bao) Ve.am(t.w, tam.getFirst(), l.he.tieng(), 1.4, 0.8);
			return vung.tick(i);
		}, bao + GIU_THEM);
	}

	/** Một vùng dưới chân mục tiêu, rồi tới những người khác; còn thiếu thì đặt quanh mục tiêu. */
	private static List<Vec3> tam(Tran t, double r, int so) {
		ServerPlayer chinh = t.muc != null ? t.muc : t.gan.isEmpty() ? null : t.gan.getFirst();
		if (chinh == null) return List.of();
		Vec3 c = chinh.position();
		List<Vec3> ra = new ArrayList<>();
		ra.add(Mau.nen(t, c));
		for (ServerPlayer p : t.gan) if (p != chinh && ra.size() < so) ra.add(Mau.nen(t, p.position()));
		double dau = t.rnd.nextDouble() * 360;
		for (int k = 0; ra.size() < so; k++) {
			double[] d = lechBu(k, r, dau);
			ra.add(Mau.nen(t, c.add(d[0], 0, d[1])));
		}
		return ra;
	}

	/** Độ dời (x, z) của vùng bù thứ k (từ 0) so với mục tiêu; ba vùng đầu chia đều quanh một vòng. */
	static double[] lechBu(int k, double r, double gocDau) {
		double g = Math.toRadians(gocDau + 120 * k), xa = 2 * r + HO;
		return new double[] {Math.cos(g) * xa, Math.sin(g) * xa};
	}

	/** (x, z) tính từ mục tiêu lúc đặt vùng, trận một người: có đứng trong vùng nào không (phép đo như Tran.trong). */
	static boolean trung(double x, double z, double r, int so, double gocDau) {
		if (Math.hypot(x, z) < r + 0.25) return true;
		for (int k = 0; k < so - 1; k++) {
			double[] d = lechBu(k, r, gocDau);
			if (Math.hypot(x - d[0], z - d[1]) < r + 0.25) return true;
		}
		return false;
	}
}
