package dqboss;

import dq2nen.Chu;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Bổ nhào: boss bay lên cao, bóng tròn bám chân một người rồi khoá lại, boss bổ xuống đúng chỗ khoá; xong lượt cuối thì mắc dưới đất.
 * Né: bước ra khỏi bóng sau khi nó khoá. Chiêu tự dời boss nên boss không được đi lại trong lúc diễn.
 */
final class MdBoNhao implements MoDun {
	/** Số tick bay lên và số tick bóng đứng yên trước khi boss bổ xuống. */
	static final int LEN = 12, KHOA = 10;
	private static final double CAO = 8;
	/** Đi bộ 4,317 khối mỗi giây; thêm chừng một phần tư giây để người chơi kịp nhận ra bóng đã khoá. */
	static final double DI_BO = 0.2158;
	static final int PHAN_XA = 5;
	private static final int DEN = 0x000000, DO = 0xE53935;

	@Override
	public Chieu.Dien dung(Tran t, LuotChieu l) {
		int lan = l.p.nguyen("lan"), dauDat = l.p.nguyen("dau_dat");
		double r = l.p.so("ban_kinh");
		int bao = Mau.bao(t, l.bao), bo = tickBo(r);
		int motLuot = LEN + bao + bo + 1; // tick cuối của lượt là lúc chạm đất
		return new Chieu.Dien() {
			private final List<Entity> bong = new ArrayList<>();
			private @Nullable ServerPlayer nguoi;
			private Vec3 cho = Vec3.ZERO, xuat = Vec3.ZERO;
			private double tocLen;

			@Override
			public boolean tick(int i) {
				if (i >= lan * motLuot) return mac(i - lan * motLuot);
				int k = i % motLuot, b = k - LEN;
				if (k == 0) tocLen = Math.clamp(t.boss.position().distanceTo(diemBay()) / 4.5, 0.5, 1.8);
				if (b < 0) {
					t.luot(diemBay(), tocLen);
					return true;
				}
				if (b == 0 && !chon()) return false;
				if (b < bao) ngam(b);
				else if (b < bao + bo) lao(b - bao + 1);
				else cham();
				return true;
			}

			private Vec3 diemBay() {
				return t.nha.add(0, CAO, 0);
			}

			private boolean chon() {
				List<ServerPlayer> co = t.gan.stream().filter(t::trongTran).toList();
				if (co.isEmpty()) return false;
				nguoi = co.get(t.rnd.nextInt(co.size()));
				cho = Mau.nen(t, nguoi.position());
				veBong(DEN);
				return true;
			}

			/** b: tick trong phần báo. Bóng bám người cho tới lúc còn KHOA tick thì đứng yên và đổi đỏ. */
			private void ngam(int b) {
				t.luot(diemBay(), tocLen);
				int khoa = bao - KHOA;
				if (b <= khoa && nguoi != null && t.trongTran(nguoi)) {
					cho = Mau.nen(t, nguoi.position());
					doiBong();
				}
				if (b == khoa) {
					xoaBong();
					veBong(DO);
					Ve.am(t.w, cho, SoundEvents.NOTE_BLOCK_BELL, 2, 1.6);
					if (nguoi != null && t.trongTran(nguoi)) Chu.nhanh(nguoi, "Bóng đã khoá, bước ra ngoài!", ChatFormatting.RED);
				}
				if (b % 3 == 0) Ve.vong(t.w, Ve.bui(b < khoa ? l.rgb : DO, 1.6), cho, r);
				if (b >= khoa && b % 4 == 0) Ve.duong(t.w, Ve.bui(DO, 1.2), t.boss.position(), cho, 1);
				if (b < khoa && b % 5 == 0) Ve.am(t.w, cho, SoundEvents.NOTE_BLOCK_BIT, 1, 0.6 + 1.1 * b / bao);
			}

			private void lao(int buoc) {
				if (buoc == 1) {
					xuat = t.boss.position();
					Ve.am(t.w, xuat, SoundEvents.PHANTOM_SWOOP, 3, 0.7);
				}
				t.boss.move(MoverType.SELF, xuat.lerp(cho, (double) buoc / bo).subtract(t.boss.position()));
				t.boss.fallDistance = 0;
				Ve.hat(t.w, l.he.hat(), t.boss.position().add(0, 0.8, 0), 6, 0.3, 0.02);
				if (buoc % 4 == 0) Ve.vong(t.w, Ve.bui(DO, 1.6), cho, r);
			}

			private void cham() {
				xoaBong();
				if (t.trong(cho)) t.boss.teleportTo(cho.x, cho.y, cho.z); // đủ chỗ cho thân thì đặt đúng tâm bóng
				t.boss.fallDistance = 0;
				t.vungTay();
				Ve.hat(t.w, ParticleTypes.EXPLOSION, cho.add(0, 0.5, 0), 3, r * 0.35, 0.02);
				Ve.hat(t.w, l.he.hat(), cho.add(0, 0.3, 0), (int) (r * 12), r * 0.45, 0.3, r * 0.45, 0.05);
				Ve.am(t.w, cho, SoundEvents.MACE_SMASH_GROUND_HEAVY, 2, 0.7);
				Ve.am(t.w, cho, l.he.tieng(), 1.4, 0.8);
				// sát thương để cuối cùng: gai giáp có thể hạ boss ngay trong đòn
				for (ServerPlayer p : t.trong(cho, r + 0.5)) if (trung(p.getX() - cho.x, p.getZ() - cho.z, r)) l.trung(t, p);
			}

			/** m: số tick đã mắc dưới đất. */
			private boolean mac(int m) {
				if (m == 0) {
					Ve.am(t.w, t.boss.position(), SoundEvents.ANVIL_LAND, 1.2, 0.6);
					for (ServerPlayer p : t.gan) Chu.nhanh(p, "Nó mắc dưới đất rồi, xông vào đánh!", ChatFormatting.GOLD);
				}
				Vec3 o = t.boss.position();
				double cao = caoHa(o.y, cho.y, Ve.san(t.w, o.x, o.y, o.z));
				if (cao > 0.05) t.boss.move(MoverType.SELF, new Vec3(0, -Math.min(0.6, cao), 0));
				t.boss.fallDistance = 0;
				if (m % 5 == 0) Ve.hat(t.w, ParticleTypes.CRIT, t.dinh().add(0, 0.4, 0), 6, 0.5, 0.1);
				return m < dauDat;
			}

			/** Hai ô vuông lệch nhau 45 độ, sống đủ tới lúc chạm đất. */
			private void veBong(int rgb) {
				for (int n = 0; n < 2; n++) bong.add(t.vatBao(Ve.dai(t.w, goc(n), 45 * n, r * 1.55, r * 1.55, rgb), bao + bo + 2));
			}

			private void doiBong() {
				for (int n = 0; n < bong.size(); n++) {
					Vec3 a = goc(n);
					bong.get(n).setPos(a.x, a.y + 0.1, a.z); // Ve.dai cũng nhấc dải lên 0,1 khối
				}
			}

			/** Giữa cạnh đầu của ô thứ n, để tâm ô rơi đúng vào chỗ ngắm. */
			private Vec3 goc(int n) {
				return cho.add(0, 0.015 * n, 0).subtract(Vec3.directionFromRotation(0, 45 * n).scale(r * 1.55 / 2));
			}

			private void xoaBong() {
				bong.forEach(t::boVat);
				bong.clear();
			}

			@Override
			public void dut() {
				xoaBong();
			}
		};
	}

	/** Số tick bổ xuống: bóng càng rộng boss rơi càng lâu, để người đứng giữa bóng đi bộ vẫn ra kịp. */
	static int tickBo(double r) {
		return Math.max(4, PHAN_XA + (int) Math.ceil((r + 0.2) / DI_BO) - KHOA);
	}

	/**
	 * Số khối boss còn phải hạ khi mắc. boss, khoa, san: độ cao của boss, của chỗ khoá và của sàn ngay dưới boss.
	 * Cú bổ bị vướng có thể để boss treo trên sàn thấp hơn chỗ khoá, khi ấy phải xuống tiếp tới sàn đó.
	 */
	static double caoHa(double boss, double khoa, double san) {
		return boss - Math.min(khoa, san);
	}

	/** dx, dz: lệch ngang so với tâm bóng đã khoá. Đứng trong vòng đã vẽ thì trúng. */
	static boolean trung(double dx, double dz, double r) {
		return Math.hypot(dx, dz) <= r;
	}
}
