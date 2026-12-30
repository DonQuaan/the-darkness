package dqboss;

import dq2nen.Chu;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * Khiên phản đòn: boss phủ gương, ai đánh vào là ăn lại. Né bằng cách dừng tay.
 * <p>
 * Việc trả đòn là của Tran (t.phanDon), khuôn này không tự gây sát thương nên st, phep và hiệu ứng của lượt chiêu không dùng tới.
 * Tham số "phan" chỉ để nhớ: Tran luôn trả 50 % sát thương của đòn đánh vào, tối đa 14, đổi số trong tệp không đổi gì trong trận.
 * Cả đội không ai đánh trong suốt lúc gương bật thì hết gương boss khựng {@link #KHUNG_TICK} tick.
 */
final class MdKhienPhan implements MoDun {
	/** Bốn đoạn của một lượt chiêu. */
	static final int BAO = 0, GUONG = 1, KHUNG = 2, XONG = 3;
	static final int KHUNG_TICK = 20;
	private static final int TANG = 3;
	private static final int MOI_TANG = 8;
	static final int SO_KINH = TANG * MOI_TANG;

	@Override
	public Chieu.Dien dung(Tran t, LuotChieu l) {
		int lau = l.p.nguyen("lau");
		int bao = Mau.bao(t, l.bao);
		return new Chieu.Dien() {
			private final List<Entity> kinh = new ArrayList<>();
			/** Sổ đòn bị phản của trận lúc gương bật: số ấy tăng là có người vừa đánh vào gương. */
			private int donTruoc;
			private boolean bat;
			private boolean coDanh;
			private double r, cao;
			private Vec3 cho;

			@Override
			public boolean tick(int i) {
				if (i == 0) {
					r = Math.max(1.3, t.boss.getBbWidth() / 2 + 0.9);
					cao = Math.max(2.0, t.boss.getBbHeight());
					cho = t.boss.position();
					// vòng chỉ sống hết lúc báo, lúc gương bật đã có kính và vòng hạt; chiêu bị cắt trước đó thì trận gỡ vòng theo
					Ve.tranPhap(t, Mau.nen(t, cho), r + 0.6, l.rgb, bao);
				}
				if (bat && !coDanh && i <= bao + lau) coDanh = t.soDonPhan != donTruoc;
				theoBoss();
				int pha = pha(i, bao, lau, coDanh);
				if (pha == BAO) dangBao(i);
				else if (pha == GUONG) dangGuong(i);
				else {
					if (i == bao + lau) vo(pha == KHUNG);
					if (pha == XONG) return false;
					t.dung();
					if (i % 5 == 0) Ve.hat(t.w, ParticleTypes.CRIT, t.dinh().add(0, 0.4, 0), 6, 0.5, 0.1);
				}
				return true;
			}

			private void dangBao(int i) {
				for (int k = kinh.size(); k < soKinh(i, bao); k++) {
					Vec3 lech = choKinh(k, r, cao);
					Entity e = Ve.khoi(t.w, "red_stained_glass", cho.add(lech), Math.clamp(r * 0.65, 0.7, 2.5));
					e.setYRot(Ve.yaw(lech));
					kinh.add(t.vatBao(e, bao + lau + 2));
				}
				if (i % 4 == 0) Ve.vong(t.w, Ve.bui(l.rgb, 1.5), cho.add(0, 0.3 + (i % 12) * 0.2, 0), r + 0.6);
				if (i % 5 == 0) Ve.am(t.w, cho, SoundEvents.AMETHYST_BLOCK_RESONATE, 3, 0.6 + 1.1 * i / bao);
				if (i % 10 == 0) noi("DỪNG TAY! Gương sắp phủ kín, đánh vào là ăn lại.", ChatFormatting.RED);
			}

			private void dangGuong(int i) {
				if (i == bao) {
					donTruoc = t.soDonPhan;
					t.phanDon(lau);
					bat = true;
					t.vungTay();
					Ve.am(t.w, cho, SoundEvents.BEACON_ACTIVATE, 2, 1.5);
				}
				if (i % 4 == 0) Ve.vong(t.w, ParticleTypes.END_ROD, cho.add(0, 0.3 + (i % 12) * 0.2, 0), r + 0.6);
				if ((i - bao) % 10 == 0) noi("DỪNG TAY! Gương còn " + (bao + lau - i + 19) / 20 + " giây.", ChatFormatting.RED);
			}

			/** Gương hết giờ: cất kính, trả boss về bình thường. */
			private void vo(boolean khung) {
				dut();
				Ve.vo(t.w, cho, Blocks.GLASS, 2, 0.8);
				if (khung) noi("Gương tan, " + t.loai.ten + " khựng lại. Đánh ngay!", ChatFormatting.GREEN);
				else noi("Gương tan. Có đòn đánh trúng gương nên " + t.loai.ten + " không khựng.", ChatFormatting.GRAY);
			}

			private void theoBoss() {
				Vec3 moi = t.boss.position();
				if (moi.distanceToSqr(cho) < 1e-4) return;
				cho = moi;
				for (int k = 0; k < kinh.size(); k++) {
					Vec3 c = cho.add(choKinh(k, r, cao));
					kinh.get(k).setPos(c.x, c.y, c.z);
				}
			}

			private void noi(String chu, ChatFormatting mau) {
				for (ServerPlayer p : t.gan) Chu.nhanh(p, chu, mau);
			}

			@Override
			public void dut() {
				kinh.forEach(t::boVat);
				kinh.clear();
				if (bat) t.phanDon(0);
				bat = false;
			}
		};
	}

	/** Đoạn của lượt chiêu ở tick i. Đòn đánh ngay sau tick i bị phản khi và chỉ khi đoạn là GUONG. */
	static int pha(int i, int bao, int lau, boolean coDanh) {
		if (i < bao) return BAO;
		if (i < bao + lau) return GUONG;
		return !coDanh && i < bao + lau + KHUNG_TICK ? KHUNG : XONG;
	}

	/** Số tấm kính đã dựng ở tick i của lúc báo: thêm dần, đủ cả ở tick báo cuối. */
	static int soKinh(int i, int bao) {
		return Math.clamp((long) SO_KINH * (i + 1) / Math.max(1, bao), 0, SO_KINH);
	}

	/** Chỗ tấm kính thứ k so với chân boss: ba tầng từ thấp lên, tầng trên so le nửa ô với tầng dưới. */
	static Vec3 choKinh(int k, double r, double cao) {
		int tang = k / MOI_TANG;
		double g = Math.toRadians(360.0 / MOI_TANG * (k % MOI_TANG + 0.5 * (tang % 2)));
		return new Vec3(Math.cos(g) * r, cao / TANG * tang, Math.sin(g) * r);
	}
}
