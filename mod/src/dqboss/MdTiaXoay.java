package dqboss;

import net.minecraft.world.phys.Vec3;

/**
 * Tia xoay: chùm tia quét quanh boss như kim đồng hồ. Né bằng cách đứng gần boss và chạy theo chiều quay, hoặc ra hẳn ngoài tầm tia.
 * Trong lúc báo có chấm trắng chạy quanh boss, cho biết trước tia sẽ quay về bên nào.
 */
final class MdTiaXoay implements MoDun {
	/** Tốc độ chạy nước rút trên đất bằng, khối mỗi tick. */
	private static final double CHAY = 0.28;

	@Override
	public Chieu.Dien dung(Tran t, LuotChieu l) {
		int so = l.p.nguyen("so");
		double dai = l.p.so("dai");
		int bao = Mau.bao(t, l.bao);
		double cach = 360.0 / so;
		return Mau.tiaXoay(t, so, dai, bao, l.p.nguyen("lau"), l.p.so("do"), l.rgb, l.he.hat(), cach, k -> 1, l.cham(t), (i, goc, chieu) -> {
			if (i >= bao || i % 2 != 0) return;
			Vec3 c = t.boss.position().add(0, 0.7, 0);
			for (int k = 0; k < so; k++) {
				Vec3 h = Vec3.directionFromRotation(0, (float) chamChieu(goc + k * cach, chieu, i));
				Ve.hat(t.w, Ve.bui(0xFFFFFF, 1.6), c.add(h.scale(Math.min(5, dai / 2))), 1, 0, 0);
			}
		});
	}

	/** Góc của chấm chỉ chiều ở tick i: xuất phát tại tia, trượt dần về phía sắp quay rồi lặp lại. */
	static double chamChieu(double gocTia, int chieu, int i) {
		return gocTia + chieu * 2.5 * (i % 20);
	}

	/** Đúng điều kiện trúng của Mau.tiaXoay. dx, dy, dz: người so với boss; goc: góc của tia (độ, theo yaw). */
	static boolean trung(double dx, double dy, double dz, double goc, double dai) {
		double hx = -Math.sin(Math.toRadians(goc)), hz = Math.cos(Math.toRadians(goc));
		double doc = dx * hx + dz * hz;
		double ngang = Math.abs(dx * hz - dz * hx);
		return doc > 0.5 && doc < dai && ngang < 0.75 && dy > -2 && dy < 2.2;
	}

	/** Bán kính lớn nhất (khối) mà người chạy nước rút còn chạy kịp tia quay tocQuay độ mỗi tick. */
	static double vongChayKip(double tocQuay) {
		return CHAY / Math.toRadians(tocQuay);
	}
}
