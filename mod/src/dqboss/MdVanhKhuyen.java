package dqboss;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

/** Vành khuyên: nổ cả vành ngoài, chỉ vòng sát chân boss là yên. Né bằng cách lao VÀO sát boss, ngược với thói quen lùi ra. */
final class MdVanhKhuyen implements MoDun {
	@Override
	public Chieu.Dien dung(Tran t, LuotChieu l) {
		double trong = l.p.so("trong"), ngoai = l.p.so("ngoai");
		int bao = Mau.bao(t, l.bao);
		Vec3[] tam = new Vec3[1];
		return i -> {
			if (i == 0) {
				tam[0] = MdHut.chanBoss(t); // tâm khoá từ lúc báo, boss có đi tiếp thì vòng yên vẫn đứng chỗ đã vẽ
				Ve.tranPhap(t, tam[0], trong, 0xFFFFFF, bao + 4);
			}
			Vec3 c = tam[0];
			if (i < bao) {
				if (i % 4 == 0) {
					Ve.vong(t.w, Ve.bui(0xFFFFFF, 1.4), c, trong);
					Ve.vong(t.w, Ve.bui(l.rgb, 1.6), c, ngoai - (ngoai - trong) * i / bao); // vành màu khép dần vào mép vòng yên
				}
				if (i % 6 == 0) Ve.am(t.w, c, SoundEvents.NOTE_BLOCK_BIT, 1, 0.6 + 1.0 * i / bao);
				return true;
			}
			t.vungTay();
			Ve.am(t.w, c, l.he.tieng(), 1.6, 0.7);
			for (double r = trong + 1.5; r <= ngoai; r += 2.5) Ve.vong(t.w, l.he.hat(), c, r);
			for (ServerPlayer p : t.trong(c, ngoai + 0.5)) if (trung(p.getX() - c.x, p.getZ() - c.z, trong, ngoai)) l.trung(t, p);
			return false;
		};
	}

	/** Lệch 0,4 khối về phía người chơi ở mép trong. */
	static boolean trung(double dx, double dz, double trong, double ngoai) {
		double xa = Math.hypot(dx, dz);
		return xa > trong + 0.4 && xa <= ngoai;
	}
}
