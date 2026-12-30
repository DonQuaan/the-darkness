package dqboss;

import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Hút: kéo mọi người trong tầm về chân boss rồi nổ ở đó. Né bằng cách chạy ra khỏi vòng trận pháp và giữ chạy ngược lực hút. */
final class MdHut implements MoDun {
	@Override
	public Chieu.Dien dung(Tran t, LuotChieu l) {
		double tamNo = l.p.so("tam_no");
		return Mau.hut(t, () -> chanBoss(t), l.p.so("ban_kinh"), Math.max(l.bao, baoCan(tamNo)), l.p.nguyen("lau"), l.p.so("luc"), tamNo,
			l.rgb, l.he.hat(), c -> no(t, l, c, tamNo), l.cham(t));
	}

	private static void no(Tran t, LuotChieu l, Vec3 c, double r) {
		Ve.hat(t.w, l.he.hat(), c.add(0, 0.5, 0), (int) (r * 14), r * 0.4, 0.5, r * 0.4, 0.08);
		Ve.am(t.w, c, l.he.tieng(), 2, 0.6);
	}

	/** Người boss đang nhắm; chưa chọn được thì người đầu tiên trong sân, sân vắng thì null. */
	static @Nullable ServerPlayer nham(Tran t) {
		return t.muc != null ? t.muc : t.gan.isEmpty() ? null : t.gan.getFirst();
	}

	/**
	 * Chân boss chiếu xuống sàn. Boss bay lượn cao hơn người tới 7,5 khối, quá tầm dò sàn, nên phải dò từ độ cao người bị nhắm.
	 * Boss lượn trên quả đồi cao hơn đầu người ấy thì chỗ dò nằm trong lòng đất: khi đó dò từ chính boss.
	 */
	static Vec3 chanBoss(Tran t) {
		Vec3 c = t.boss.position();
		ServerPlayer p = nham(t);
		if (t.loai.kieu != LoaiBoss.Kieu.BAY || p == null) return Mau.nen(t, c);
		Vec3 thap = Mau.nen(t, new Vec3(c.x, doTu(c.y, p.getY()), c.z));
		return chonNen(thap, x -> Ve.ran(t.w, x.x, x.y + 0.6, x.z), () -> Mau.nen(t, c));
	}

	/** thap: sàn dò từ ngang đầu người. Chỗ ấy bị chôn trong khối thì lấy sàn dò từ boss, trừ khi sàn này cũng bị chôn. */
	static Vec3 chonNen(Vec3 thap, Predicate<Vec3> chon, Supplier<Vec3> tuBoss) {
		if (!chon.test(thap)) return thap;
		Vec3 cao = tuBoss.get();
		return chon.test(cao) ? thap : cao;
	}

	/** Độ cao bắt đầu dò sàn: không cao hơn đầu người bị nhắm. */
	static double doTu(double boss, double nguoi) {
		return Math.min(boss, nguoi + 1);
	}

	/**
	 * Số tick báo ít nhất để người đứng ngay tâm kịp chạy khỏi vùng nổ trước khi lực hút bắt đầu:
	 * 5 tick phản ứng, rồi chạy nước rút 0,28 khối mỗi tick qua hết bán kính cộng mép 0,6.
	 */
	static int baoCan(double tamNo) {
		return 5 + (int) Math.ceil((tamNo + 0.6) / 0.28);
	}

	/** Đúng vùng của Tran.trong. dx, dy, dz: người so với tâm; boi: boss dưới nước thì đo hình cầu. */
	static boolean trongVong(double dx, double dy, double dz, double r, boolean boi) {
		if (boi) return Math.sqrt(dx * dx + (dy + 0.9) * (dy + 0.9) + dz * dz) < r + 0.6;
		return Math.hypot(dx, dz) < r + 0.25 && dy > -2.5 && dy < 3.6;
	}
}
