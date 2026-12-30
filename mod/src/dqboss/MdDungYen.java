package dqboss;

import dq2nen.Chu;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Đứng yên: con mắt trên đầu boss mở ra, ai còn nhúc nhích là trúng. Báo trước, tiếng và nhịp lấy của Mau.dungYen;
 * xét trúng làm ở đây vì dưới nước người chơi tự chìm dù không bấm gì, chìm như thế không tính là nhúc nhích.
 */
final class MdDungYen implements MoDun {
	/** Dời quá chừng này khối kể từ lúc mắt mở là trúng. */
	static final double NGUONG = 0.7;
	/** Dưới nước: mỗi tick được chìm thêm chừng này khối (tự chìm là 0,025; ngồi để lặn nhanh gấp mấy lần). */
	static final double CHIM = 0.03;
	/** Mắt mở rồi còn chừng này tick để trớn đang đi tắt hẳn. */
	static final int AN_HAN = 4;

	@Override
	public Chieu.Dien dung(Tran t, LuotChieu l) {
		int kiem = l.p.nguyen("kiem");
		int bao = Math.max(30, Mau.bao(t, l.bao));
		Chieu.Dien nhip = Mau.dungYen(t, bao, kiem, "Mắt sắp mở. Đứng im!", p -> {});
		Map<UUID, Vec3> cho = new HashMap<>();
		Set<UUID> da = new HashSet<>();
		return new Chieu.Dien() {
			private Entity mat;

			@Override
			public boolean tick(int i) {
				if (i == 0) mat = treo(t, "ender_pearl", 2.2, bao + 2);
				boolean con = nhip.tick(i);
				if (i == bao) {
					go();
					mat = treo(t, "ender_eye", 3.4, kiem + 2);
					for (ServerPlayer p : t.gan) {
						cho.put(p.getUUID(), p.position());
						Chu.nhanh(p, "Mắt đã mở, đừng nhúc nhích!", ChatFormatting.AQUA);
					}
				}
				if (mat != null) {
					Vec3 d = t.dinh().add(0, 1.2, 0);
					mat.setPos(d.x, d.y, d.z);
				}
				if (i > bao + AN_HAN) for (ServerPlayer p : List.copyOf(t.gan)) {
					Vec3 a = cho.get(p.getUUID());
					if (a == null) continue; // vào sân sau lúc mắt mở thì chưa tính
					Vec3 d = p.position().subtract(a);
					if (!nhuc(Math.hypot(d.x, d.z), d.y, p.isInWater(), i - bao) || !da.add(p.getUUID())) continue;
					Ve.hat(t.w, l.he.hat(), p.position().add(0, 1, 0), 14, 0.4, 0.05);
					Chu.nhanh(p, "Bạn nhúc nhích lúc mắt đang mở.", ChatFormatting.RED);
					l.trung(t, p);
				}
				if (!con) {
					go();
					for (ServerPlayer p : t.gan) if (!da.contains(p.getUUID())) Chu.nhanh(p, "Mắt nhắm rồi, đi được.", ChatFormatting.GRAY);
				}
				return con;
			}

			@Override
			public void dut() {
				go();
				nhip.dut();
			}

			private void go() {
				if (mat != null) t.boVat(mat);
				mat = null;
			}
		};
	}

	private static Entity treo(Tran t, String id, double co, int song) {
		return t.vatBao(Ve.mon(t.w, id, t.dinh().add(0, 1.2, 0), t.boss.getYRot(), co), song);
	}

	/** ngang, doc: quãng đã dời kể từ lúc mắt mở (doc âm là xuống); tick: số tick từ lúc mở. */
	static boolean nhuc(double ngang, double doc, boolean trongNuoc, int tick) {
		if (!trongNuoc) return Math.hypot(ngang, doc) > NGUONG;
		return ngang > NGUONG || doc > NGUONG || doc < -(NGUONG + CHIM * tick);
	}
}
