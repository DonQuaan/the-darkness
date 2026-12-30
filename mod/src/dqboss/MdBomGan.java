package dqboss;

import dq2nen.Chu;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Bom gắn người: vài người mang bom, hết giờ mỗi quả nổ tại chỗ người mang. Né bằng cách tản ra: người mang tách khỏi đồng đội,
 * đứng sát boss thì trả được bom (không mất máu, boss ăn 1 % máu). Vắng đồng đội vẫn né được bằng cách chạy tới sát boss.
 */
final class MdBomGan implements MoDun {
	/** Phần sát thương người mang tự chịu khi không trả bom. */
	static final double MANG = 0.4;
	/** Máu boss mất cho mỗi quả được trả, tính theo máu tối đa. */
	static final float TRA = 0.01f;
	private static final int XANH = 0x55FF55;
	/** Quả bom nổi trên đầu người mang để đồng đội thấy từ xa. */
	private static final double TREN_DAU = 2.3, CO = 0.6;

	@Override
	public Chieu.Dien dung(Tran t, LuotChieu l) {
		double r = l.p.so("ban_kinh");
		int so = l.p.nguyen("so");
		int bao = Mau.bao(t, l.bao);
		boolean boi = t.loai.kieu == LoaiBoss.Kieu.BOI;
		List<ServerPlayer> mang = new ArrayList<>();
		List<Entity> hinh = new ArrayList<>(); // hinh.get(i) là quả bom của mang.get(i)
		return new Chieu.Dien() {
			private boolean motMinh;

			@Override
			public boolean tick(int i) {
				if (i == 0) gan();
				// người mang gục, chết, thoát hay rời sân thì quả của họ tắt
				for (int k = mang.size() - 1; k >= 0; k--) {
					if (t.trongTran(mang.get(k))) continue;
					mang.remove(k);
					t.boVat(hinh.remove(k));
				}
				if (mang.isEmpty()) return false;
				if (i < bao) {
					bao(i);
					return true;
				}
				no();
				return false;
			}

			private void gan() {
				List<ServerPlayer> ds = trongSan();
				motMinh = ds.size() == 1;
				Collections.shuffle(ds, new java.util.Random(t.rnd.nextLong()));
				for (ServerPlayer p : ds.subList(0, soBom(so, ds.size()))) {
					mang.add(p);
					hinh.add(t.vatBao(Ve.khoi(t.w, "tnt", p.position().add(0, TREN_DAU, 0), CO), bao + 3));
					Ve.am(t.w, p.position(), SoundEvents.TNT_PRIMED, 1.5, 1);
				}
			}

			private List<ServerPlayer> trongSan() {
				List<ServerPlayer> ds = new ArrayList<>();
				for (ServerPlayer p : t.gan) if (t.trongTran(p)) ds.add(p);
				return ds;
			}

			private void bao(int i) {
				@Nullable Vec3 b = t.boss == null ? null : t.boss.position();
				int giay = (bao - i + 19) / 20;
				for (int k = 0; k < mang.size(); k++) {
					ServerPlayer p = mang.get(k);
					Vec3 c = p.position();
					hinh.get(k).setPos(c.x, c.y + TREN_DAU, c.z);
					if (i % 4 == 0) Ve.vong(t.w, Ve.bui(l.rgb, 1.5), Mau.nen(t, c), r);
					// tiếng tích dồn dập dần khi sắp nổ
					if (i % (giay > 1 ? 10 : 4) == 0) Ve.am(t.w, c, SoundEvents.NOTE_BLOCK_BIT, 1, 0.6 + 1.2 * i / bao);
					if (i % 10 == 0) {
						// hai người mang cùng chạy về boss thì nổ lẫn nhau: phải nhắc tách ra trước
						boolean vuong = ganBomKhac(p), tra = !vuong && b != null && satBoss(c, b, r, boi);
						String viec = vuong ? "Tách xa người mang bom kia" : tra ? "Đang sát boss, giữ chỗ để trả bom" : motMinh ? "Chạy tới sát boss" : "Tách xa đồng đội hoặc chạy sát boss";
						Chu.nhanh(p, "Bom nổ sau " + giay + " giây. " + viec, tra ? ChatFormatting.GREEN : ChatFormatting.RED);
					}
				}
				// vòng trả bom quanh boss; trên cạn hạ xuống sàn người mang đang đứng, để boss bay cao vẫn thấy được vòng
				if (i % 8 == 0 && b != null) Ve.vong(t.w, Ve.bui(XANH, 1.3), Mau.nen(t, boi ? b : new Vec3(b.x, mang.getFirst().getY(), b.z)), r);
				if (i % 10 == 0) for (ServerPlayer p : trongSan()) {
					if (mang.contains(p)) continue;
					if (ganBomKhac(p)) Chu.nhanh(p, "Bạn đang trong tầm bom của đồng đội, tránh ra", ChatFormatting.RED);
					else Chu.nhanh(p, "Đồng đội đang mang bom, giữ khoảng cách", ChatFormatting.YELLOW);
				}
			}

			private boolean ganBomKhac(ServerPlayer p) {
				for (ServerPlayer q : mang) if (q != p && trongNo(p.position().subtract(q.position()), r, boi)) return true;
				return false;
			}

			private void no() {
				// chốt chỗ đứng của mọi người trước khi gây đòn nào, đòn đẩy người đi cũng không đổi kết quả
				List<ServerPlayer> ds = trongSan();
				Vec3[] cho = new Vec3[ds.size()];
				boolean[] coBom = new boolean[ds.size()];
				for (int k = 0; k < cho.length; k++) {
					cho[k] = ds.get(k).position();
					coBom[k] = mang.contains(ds.get(k));
				}
				@Nullable Vec3 b = t.boss == null || !t.boss.isAlive() ? null : t.boss.position();
				double[] nhan = chia(cho, coBom, b, r, boi);
				t.tqVung();
				t.vungTay();
				int tra = 0;
				for (int k = 0; k < cho.length; k++) {
					ServerPlayer p = ds.get(k);
					boolean traDuoc = coBom[k] && b != null && satBoss(cho[k], b, r, boi);
					// nói rõ vì sao mất máu hay không
					if (nhan[k] == 1) Chu.nhanh(p, traDuoc ? "Đã trả bom, nhưng bạn đứng gần bom của đồng đội" : "Dính bom của đồng đội. Lần sau tránh xa người mang bom", ChatFormatting.RED);
					else if (traDuoc) Chu.nhanh(p, "Đã trả bom cho boss", ChatFormatting.GREEN);
					else if (nhan[k] > 0) Chu.nhanh(p, "Bom nổ trên người bạn. Lần sau chạy sát boss để trả bom", ChatFormatting.YELLOW);
					if (!coBom[k]) continue;
					Vec3 c = cho[k];
					Ve.hat(t.w, ParticleTypes.EXPLOSION, c.add(0, 0.8, 0), 3, 0.6, 0);
					Ve.hat(t.w, l.he.hat(), c.add(0, 0.4, 0), (int) (r * 10), r * 0.4, 0.5, r * 0.4, 0.05);
					Ve.vong(t.w, l.he.hat(), c, r);
					Ve.am(t.w, c, l.he.tieng(), 1.4, 0.8);
					if (traDuoc) tra++;
				}
				dut();
				if (tra > 0) {
					t.boss.setHealth(sauTra(t.boss.getHealth(), t.boss.getMaxHealth(), tra, t.loai.nguong(t.gd)));
					Ve.hat(t.w, ParticleTypes.EXPLOSION, t.bung(), 4, 0.8, 0);
				}
				for (int k = 0; k < cho.length; k++) if (nhan[k] > 0) l.trung(t, ds.get(k), nhan[k]);
			}

			@Override
			public void dut() {
				hinh.forEach(t::boVat);
				hinh.clear();
				mang.clear();
			}
		};
	}

	/** Số quả bom: theo tham số, không quá nửa số người, ít nhất một khi còn người. */
	static int soBom(int so, int nguoi) {
		return nguoi <= 0 ? 0 : Math.max(1, Math.min(so, nguoi / 2));
	}

	/** d là độ lệch từ tâm nổ tới người đứng gần: trên cạn xét vòng mặt đất cùng tầng, dưới nước xét hình cầu. */
	static boolean trongNo(Vec3 d, double r, boolean boi) {
		return boi ? d.length() <= r : Math.hypot(d.x, d.z) <= r && d.y > -2.5 && d.y < 3.6;
	}

	/** Người đủ sát boss để trả bom. Trên cạn chỉ đo ngang, để boss bay trên đầu vẫn trả được. */
	static boolean satBoss(Vec3 nguoi, Vec3 boss, double r, boolean boi) {
		Vec3 d = nguoi.subtract(boss);
		return (boi ? d.length() : Math.hypot(d.x, d.z)) < r;
	}

	/**
	 * Hệ số sát thương của từng người trong một đợt nổ, mỗi người chỉ một con số: 1 nếu dính bom của người khác, MANG nếu chỉ dính bom
	 * của mình mà không trả được cho boss, 0 nếu thoát.
	 */
	static double[] chia(Vec3[] cho, boolean[] mang, @Nullable Vec3 boss, double r, boolean boi) {
		double[] ra = new double[cho.length];
		for (int i = 0; i < cho.length; i++) {
			if (mang[i] && (boss == null || !satBoss(cho[i], boss, r, boi))) ra[i] = MANG;
			for (int j = 0; j < cho.length; j++) if (j != i && mang[j] && trongNo(cho[i].subtract(cho[j]), r, boi)) ra[i] = 1;
		}
		return ra;
	}

	/**
	 * Máu boss sau khi nhận lại so quả bom. Không kết liễu và không nhảy qua mốc giai đoạn (nguong là tỷ lệ máu cuối giai đoạn, giai đoạn cuối
	 * là 0): tụt dưới mốc thì đòn đánh kế tiếp sẽ kéo máu ngược lên đúng mốc.
	 */
	static float sauTra(float mau, float toiDa, int so, float nguong) {
		return Math.min(mau, Math.max(toiDa * nguong + 1, mau - toiDa * TRA * so));
	}
}
