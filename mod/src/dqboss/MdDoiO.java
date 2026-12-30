package dqboss;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Đổi ô: sàn quanh chân người bị nhắm chia lưới 5x5, vài ô sáng xanh. Hết báo thì mọi ô không xanh nổ, đợt sau lưới dời theo họ và đổi bộ ô khác.
 * Né bằng cách đứng vào ô xanh; ngoài lưới không phải là ô nên không nổ.
 * Ô xanh chỉ đánh dấu bằng tấm phẳng, gỡ đúng lúc nổ. Không viền hạt xanh: hạt bụi sống tới vài giây, sẽ còn lơ lửng sang đợt sau và chỉ nhầm chỗ.
 * Một bộ ô là một số 25 bit: bit (hàng * 5 + cột) bật nghĩa là ô ấy xanh.
 */
final class MdDoiO implements MoDun {
	/** Số ô mỗi cạnh lưới. */
	static final int CANH = 5;
	private static final int SO_O = CANH * CANH;
	/** Một mình thì thêm bấy nhiêu ô xanh. */
	private static final int THEM_MOT_MINH = 3;
	/** Lúc nổ vẫn chừa ít nhất vài ô đỏ, không để cả sàn xanh. */
	private static final int TOI_DA_SANG = SO_O - 3;
	/** Người chơi cần chừng này tick để nhìn ra ô xanh rồi mới bước. */
	private static final int PHAN_XA = 10;
	/** Khoảng lặng giữa hai đợt cho người chơi thấy vụ nổ. */
	private static final int NGHI = 8;
	/** Chân chạm ô xanh trong khoảng này (nửa bề ngang người) là coi như đã đứng trong. */
	private static final double LE = 0.3;
	/** Cao hơn mặt sàn từ chừng này thì vụ nổ không với tới. */
	private static final double CAO_NO = 3.6;
	/** Ô bảo đảm không cao hơn chân quá một cú nhảy, không thấp hơn quá vài khối. */
	private static final double NHAY_LEN = 1.25, TUT_XUONG = 3;
	private static final int XANH = 0x35E065, DO = 0xB03A3A;

	@Override
	public Chieu.Dien dung(Tran t, LuotChieu l) {
		double o = l.p.so("o"), sang = l.p.so("sang");
		int soDot = l.p.nguyen("dot");
		int bao = Mau.bao(t, l.bao);
		int moiDot = bao + NGHI;
		return new Chieu.Dien() {
			private final Set<UUID> daThay = new HashSet<>(); // chỉ người có mặt từ đầu đợt mới ăn đòn đợt ấy
			private final List<Entity> vet = new ArrayList<>();
			private final Vec3[] san = new Vec3[SO_O];
			private Vec3 tam = t.nha; // tâm lưới, khoá từ đầu mỗi đợt
			private int bo;

			@Override
			public boolean tick(int i) {
				int dot = i / moiDot, k = i % moiDot;
				if (k == 0) moDot();
				if (k < bao) {
					if (k % 4 == 0) ve();
					if (k % 5 == 0) Ve.am(t.w, tam, SoundEvents.NOTE_BLOCK_BIT, 2, 0.6 + 1.1 * k / bao);
					return true;
				}
				if (k == bao) {
					no();
					return dot < soDot - 1;
				}
				return true;
			}

			private void moDot() {
				don();
				daThay.clear();
				tam = t.muc == null ? t.nha : Mau.nen(t, t.muc.position());
				int dungDuoc = 0; // ô có chỗ đứng thật ở giữa: không phải trong tường, trên vực hay dung nham
				for (int n = 0; n < SO_O; n++) {
					san[n] = Mau.nen(t, choO(tam, n, o));
					if (Ve.dungDuoc(t.w, san[n])) dungDuoc |= 1 << n;
				}
				double[][] nguoi = new double[t.gan.size()][];
				int[] buoc = new int[nguoi.length];
				Component loi = Component.literal("Đứng vào ô XANH!").withStyle(ChatFormatting.BOLD, ChatFormatting.GREEN);
				for (int n = 0; n < nguoi.length; n++) {
					ServerPlayer p = t.gan.get(n);
					daThay.add(p.getUUID());
					nguoi[n] = new double[] {p.getX() - tam.x, p.getZ() - tam.z};
					for (int m = 0; m < SO_O; m++) if (laXanh(dungDuoc, m) && buocToi(san[m].y, p.getY())) buoc[n] |= 1 << m;
					p.sendOverlayMessage(loi);
				}
				bo = chonKhac(t.rnd.nextLong(), bo, soSang(sang, nguoi.length), nguoi, buoc, o, tamBuoc(bao));
				for (int n = 0; n < SO_O; n++) {
					if (!laXanh(bo, n)) continue;
					// tấm phẳng chạy từ mép bắc của ô về phía nam, chừa viền hẹp để hai ô xanh liền nhau vẫn tách rõ
					double canh = o - 0.4;
					vet.add(t.vatBao(Ve.dai(t.w, san[n].add(0, 0, -canh / 2), 0, canh, canh, XANH), bao + 1));
				}
			}

			private void ve() {
				ParticleOptions doMo = Ve.bui(DO, 0.8);
				for (int n = 0; n < SO_O; n++) if (!laXanh(bo, n)) vien(t, doMo, san[n], o - 0.2);
			}

			private void no() {
				don();
				t.vungTay();
				t.tqVung();
				Ve.am(t.w, tam, l.he.tieng(), 2, 0.8);
				for (int n = 0; n < SO_O; n++) if (!laXanh(bo, n)) Ve.hat(t.w, l.he.hat(), san[n].add(0, 0.4, 0), 10, o * 0.3, 0.35, o * 0.3, 0.04);
				for (ServerPlayer p : List.copyOf(t.gan)) {
					if (!daThay.contains(p.getUUID()) || !t.trongTran(p)) continue;
					double cao = p.getY() - Ve.san(t.w, p.getX(), p.getY(), p.getZ());
					if (!trung(p.getX() - tam.x, p.getZ() - tam.z, cao, o, bo)) continue;
					Ve.hat(t.w, l.he.hat(), p.position().add(0, 0.8, 0), 14, 0.4, 0.05);
					l.trung(t, p);
				}
			}

			private void don() {
				vet.forEach(t::boVat);
				vet.clear();
			}

			@Override
			public void dut() {
				don();
			}
		};
	}

	/** Viền một ô: bốn góc và bốn giữa cạnh. */
	private static void vien(Tran t, ParticleOptions hat, Vec3 c, double canh) {
		double h = canh / 2;
		for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) if (x != 0 || z != 0) Ve.hat(t.w, hat, c.add(x * h, 0.15, z * h), 1, 0, 0);
	}

	/** Số thứ tự của cột (hoặc hàng) chứa toạ độ lệch d so với tâm lưới; ra ngoài 0..4 là ngoài lưới. */
	private static int chiSo(double d, double o) {
		return (int) Math.floor(d / o + CANH / 2.0);
	}

	/** Toạ độ lệch của tâm cột (hoặc hàng) thứ i. */
	static double giua(int i, double o) {
		return (i - CANH / 2) * o;
	}

	/** Tâm ô thứ n của lưới có tâm ở tam, chưa dò sàn. */
	static Vec3 choO(Vec3 tam, int n, double o) {
		return tam.add(giua(n % CANH, o), 0, giua(n / CANH, o));
	}

	/** Ô chứa điểm lệch (dx, dz) so với tâm lưới, 0..24; ngoài lưới thì -1. */
	static int oChua(double dx, double dz, double o) {
		int cot = chiSo(dx, o), hang = chiSo(dz, o);
		return cot >= 0 && cot < CANH && hang >= 0 && hang < CANH ? hang * CANH + cot : -1;
	}

	static boolean laXanh(int bo, int n) {
		return n >= 0 && (bo & 1 << n) != 0;
	}

	/** Trúng khi đứng trên một ô, không cao khỏi vụ nổ, và chân không chạm ô xanh nào. */
	static boolean trung(double dx, double dz, double cao, double o, int bo) {
		if (oChua(dx, dz, o) < 0 || cao >= CAO_NO) return false;
		for (int x = -1; x <= 1; x += 2) for (int z = -1; z <= 1; z += 2) if (laXanh(bo, oChua(dx + x * LE, dz + z * LE, o))) return false;
		return true;
	}

	/** Số ô xanh mỗi đợt: phần sang của 25 ô, ít nhất 3, một mình thì nhiều hơn. */
	static int soSang(double sang, int nguoi) {
		int n = (int) Math.round(sang * SO_O) + (nguoi <= 1 ? THEM_MOT_MINH : 0);
		return Math.clamp(n, 3, TOI_DA_SANG);
	}

	/** Quãng đi bộ được trong phần báo sau khi trừ thời gian phản xạ. */
	static double tamBuoc(int bao) {
		return Math.max(0, bao - PHAN_XA) * 4.317 / 20;
	}

	/** Ô n cứu được người đứng lệch (dx, dz): cách ô của họ dưới 2 ô và mép gần nhất nằm trong tầm bước. */
	static boolean voiToi(double dx, double dz, double o, int n, double tamBuoc) {
		int cot = n % CANH, hang = n / CANH;
		if (Math.abs(cot - chiSo(dx, o)) > 1 || Math.abs(hang - chiSo(dz, o)) > 1) return false;
		double x = Math.max(0, Math.abs(dx - giua(cot, o)) - o / 2), z = Math.max(0, Math.abs(dz - giua(hang, o)) - o / 2);
		return Math.hypot(x, z) <= tamBuoc;
	}

	/** Người đứng ở độ cao caoNguoi có đi bộ kèm một cú nhảy tới được sàn cao caoSan không. */
	static boolean buocToi(double caoSan, double caoNguoi) {
		double len = caoSan - caoNguoi;
		return len <= NHAY_LEN && len >= -TUT_XUONG;
	}

	/**
	 * Bộ ô xanh theo hạt giống: trước hết mỗi người có một ô với tới được (người ở xa ngoài lưới thì không cần), rồi thêm ô ngẫu nhiên
	 * cho đủ so. nguoi: mỗi phần tử là {dx, dz} so với tâm lưới. buoc[i]: các ô người thứ i đứng lên được; ô bảo đảm lấy trong số đó,
	 * không có ô nào như thế thì lấy bất kỳ ô nào trong tầm.
	 */
	static int chonO(long hat, int so, double[][] nguoi, int[] buoc, double o, double tamBuoc) {
		Random r = new Random(hat);
		int bo = 0;
		for (int i = 0; i < nguoi.length; i++) {
			int toi = 0;
			for (int n = 0; n < SO_O; n++) if (voiToi(nguoi[i][0], nguoi[i][1], o, n, tamBuoc)) toi |= 1 << n;
			int ung = (toi & buoc[i]) != 0 ? toi & buoc[i] : toi;
			if (ung == 0 || (bo & ung) != 0) continue;
			for (int bot = r.nextInt(Integer.bitCount(ung)); bot > 0; bot--) ung &= ung - 1;
			bo |= ung & -ung;
		}
		while (Integer.bitCount(bo) < so) bo |= 1 << r.nextInt(SO_O);
		return bo;
	}

	/** Như chonO nhưng khác bộ của đợt trước. */
	static int chonKhac(long hat, int truoc, int so, double[][] nguoi, int[] buoc, double o, double tamBuoc) {
		int bo = chonO(hat, so, nguoi, buoc, o, tamBuoc);
		for (int i = 1; bo == truoc && i <= 16; i++) bo = chonO(hat + i * 0x9E3779B97F4A7C15L, so, nguoi, buoc, o, tamBuoc);
		return bo;
	}
}
