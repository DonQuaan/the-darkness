package dqboss;

import net.minecraft.world.phys.Vec3;

/** Vòng nổ dưới chân từng người và vài chỗ quanh họ. Mẫu cho 39 khuôn còn lại. */
final class MdVongNo implements MoDun {
	@Override
	public Chieu.Dien dung(Tran t, LuotChieu l) {
		double r = l.p.so("ban_kinh");
		return Mau.vongNo(t, Mau.chan(t, l.p.nguyen("them"), l.p.so("xa")), r, l.bao, l.rgb, c -> no(t, l, c, r), l.cham(t));
	}

	private static void no(Tran t, LuotChieu l, Vec3 c, double r) {
		Ve.hat(t.w, l.he.hat(), c.add(0, 0.4, 0), (int) (r * 14), r * 0.4, 0.5, r * 0.4, 0.05);
		Ve.am(t.w, c, l.he.tieng(), 1, 0.9);
	}
}
