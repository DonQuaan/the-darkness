package dqboss;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Chỗ an toàn: cả sân sắp nổ, chỉ đứng trong vòng sáng là yên. Vòng đặt cách người chơi từ 4 tới 8 khối. */
final class MdAnToan implements MoDun {
	/** Phải thấy vòng ít nhất chừng này tick trước lúc nổ thì đòn mới tính. */
	private static final int KIP_THAY = 30;
	/** Khuôn Mau.anToan không báo ngắn hơn số này. */
	private static final int BAO_SAN = 40;

	@Override
	public Chieu.Dien dung(Tran t, LuotChieu l) {
		int bao = Math.max(BAO_SAN, Mau.bao(t, l.bao));
		double r = l.p.so("ban_kinh");
		int so = l.p.nguyen("so");
		Set<UUID> thay = new HashSet<>();
		Consumer<ServerPlayer> trung = p -> {
			if (!thay.contains(p.getUUID())) return;
			l.trung(t, p);
			Ve.hat(t.w, l.he.hat(), p.position().add(0, 1, 0), 12, 0.4, 0.05);
		};
		// đứng đúng chỗ thì có hạt xanh trên đầu, khỏi phải đoán
		Consumer<ServerPlayer> yen = p -> Ve.hat(t.w, ParticleTypes.HAPPY_VILLAGER, p.position().add(0, 2.2, 0), 3, 0.3, 0);
		// vòng đứng yên; khai "troi" khác null chỉ để khuôn cho xem chỗ các vòng, biết ai còn chạy tới kịp
		Mau.Troi xem = new Mau.Troi() {
			@Override
			public boolean di(int k) {
				return false;
			}

			@Override
			public void ve(int k, List<Vec3> vong, List<Vec3> huong) {
				if (k >= 0) return;
				for (ServerPlayer p : t.gan) if (kip(vong.stream().mapToDouble(p.position()::distanceTo).min().orElse(0), r, -k)) thay.add(p.getUUID());
			}
		};
		return new Chieu.Dien() {
			private Chieu.Dien khuon;

			@Override
			public boolean tick(int i) {
				if (i == 0) {
					if (t.gan.isEmpty()) return false; // khuôn đặt vòng quanh người trong sân, sân vắng thì bỏ lượt
					khuon = Mau.anToan(t, soVong(so, t.gan.size()), r, bao, 1, 5, l.rgb, "Chạy vào vòng sáng!", l.he.hat(), Vec3.ZERO, trung, yen, xem);
				}
				if (khuon == null) return false;
				if (i == bao) {
					t.vungTay();
					Ve.am(t.w, t.boss.position(), l.he.tieng(), 3, 0.6);
				}
				return khuon.tick(i);
			}

			@Override
			public void dut() {
				if (khuon != null) khuon.dut();
			}
		};
	}

	/** Mỗi người (tối đa 6) có một vòng đặt gần mình; ít người thì vẫn đủ số vòng ghi trong tệp. */
	static int soVong(int so, int nguoi) {
		return Math.max(so, Math.min(6, nguoi));
	}

	/**
	 * Người cách vòng gần nhất xa khối, còn con tick nữa thì nổ: đã đủ thời gian nhìn và chạy tới chưa (5 tick phản ứng, 0,28 khối mỗi tick).
	 * Người vào sân muộn, hay đông quá không có vòng gần mình, thì không bị tính đòn này.
	 */
	static boolean kip(double xa, double r, int con) {
		return con >= KIP_THAY && xa <= r + 0.28 * (con - 5);
	}

	/** lech: từng cặp (dx, dz) từ tâm mỗi vòng tới người. Đứng ngoài mọi vòng thì trúng. */
	static boolean trung(double r, double... lech) {
		for (int i = 0; i + 1 < lech.length; i += 2) if (MdHut.trongVong(lech[i], 0, lech[i + 1], r, false)) return false;
		return true;
	}
}
