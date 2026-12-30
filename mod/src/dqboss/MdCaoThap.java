package dqboss;

import dq2nen.Chu;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

/**
 * Cao thấp: mỗi đợt nổ một tầng. Hạt đỏ sát đất là tầng dưới nổ, phải ở cao hơn mặt sàn (nhảy hoặc đứng trên bệ); hạt tím ngang ngực là
 * tầng trên nổ, phải ngồi thấp. Người chơi nhìn màu rồi đổi độ cao.
 */
final class MdCaoThap implements MoDun {
	private static final int DO = 0xFF3030, TIM = 0xA64DFF;
	/** Tầng dưới: lên đủ cao ở bất kỳ tick nào trong bấy nhiêu tick cuối (tính cả tick nổ) là thoát. */
	static final int CUA_SO = 6;
	/** Hiệu "nhảy" phát trước lúc nổ chừng này tick: phản xạ cộng đường truyền mất 1 tới 9 tick đều còn thoát. */
	static final int NHAC = 13;
	/** Nghỉ giữa hai đợt: đủ một giây để đọc vì sao mình trúng trước khi lời báo đợt sau đè lên. */
	private static final int NGHI = 20;
	/** Máy chủ chỉ thấy vị trí mỗi tick một lần nên có thể lỡ đúng đỉnh cú nhảy (1,25 khối): châm chước chừng này. */
	static final double DU = 0.08;
	/** Chỗ quanh thấp hơn quá chừng này là vực, không tính là đang đứng trên bệ. */
	private static final double VUC = 4;
	/** Đo nền quanh người ở khoảng cách này để nhận ra bệ. */
	private static final double XA_BE = 2.5;

	@Override
	public Chieu.Dien dung(Tran t, LuotChieu l) {
		double cao = l.p.so("cao");
		boolean[] tang = chonTang(l.p.nguyen("dot"), t.rnd::nextBoolean);
		int bao = Mau.bao(t, l.bao), dai = bao + NGHI;
		Map<UUID, Integer> thay = new HashMap<>(); // số tick mỗi người đã ở trong trận từ lúc đợt này bắt đầu báo
		Map<UUID, Double> len = new HashMap<>(); // độ cao lớn nhất trong cửa sổ cuối
		Vec3[] tam = new Vec3[1];
		return i -> {
			int dot = i / dai, k = i % dai;
			if (k > bao) return true;
			boolean duoi = tang[dot];
			if (k == 0) {
				thay.clear();
				len.clear();
				tam[0] = Mau.nen(t, t.boss.position());
				Ve.tranPhap(t, tam[0].add(0, doHat(duoi), 0), Math.min(8, t.banKinh()), duoi ? DO : TIM, bao + 2);
				Ve.am(t.w, tam[0], duoi ? SoundEvents.NOTE_BLOCK_BASEDRUM : SoundEvents.NOTE_BLOCK_BELL, 3, duoi ? 0.6 : 1.6);
			}
			for (ServerPlayer p : t.gan) {
				if (!t.trongTran(p)) continue;
				thay.merge(p.getUUID(), 1, Integer::sum);
				if (duoi && k > bao - CUA_SO) len.merge(p.getUUID(), p.getY() - san(t, p), Math::max);
			}
			if (k < bao) {
				baoHieu(t, tam[0], duoi, k, bao);
				return true;
			}
			t.vungTay();
			t.tqVung();
			Ve.am(t.w, tam[0], l.he.tieng(), 1.6, duoi ? 0.6 : 1.4);
			for (double r = 2; r <= 8; r += 2) Ve.vong(t.w, l.he.hat(), tam[0].add(0, doHat(duoi), 0), r);
			for (ServerPlayer p : List.copyOf(t.gan)) {
				Ve.hat(t.w, Ve.bui(duoi ? DO : TIM, 2), choVe(t, p, duoi), 30, 1.2, 0.08, 1.2, 0);
				if (thay.getOrDefault(p.getUUID(), 0) < Mau.BAO_IT_NHAT) continue; // vừa vào sân, chưa kịp nhìn báo
				if (!trung(duoi, len.getOrDefault(p.getUUID(), 0.0), p.isCrouching(), cao)) continue;
				Chu.nhanh(p, duoi ? "Bạn chưa lên đủ cao lúc tầng dưới nổ." : "Bạn chưa ngồi thấp lúc tầng trên nổ.", ChatFormatting.GRAY);
				l.trung(t, p);
			}
			return dot < tang.length - 1;
		};
	}

	/** Hình và tiếng trong lúc báo: vòng màu ở đúng tầng sắp nổ, khép dần vào từng người. */
	private static void baoHieu(Tran t, Vec3 tam, boolean duoi, int k, int bao) {
		int rgb = duoi ? DO : TIM;
		if (k % 12 == 0 && (!duoi || k < bao - NHAC)) { // không đè lên chữ "NHẢY!"
			for (ServerPlayer p : t.gan) Chu.nhanh(p, duoi ? "Tầng dưới sắp nổ: đợi hiệu rồi nhảy!" : "Tầng trên sắp nổ: ngồi thấp xuống!", duoi ? ChatFormatting.RED : ChatFormatting.LIGHT_PURPLE);
		}
		if (k % 4 == 0) {
			Vec3 c = tam.add(0, doHat(duoi), 0);
			Ve.vong(t.w, Ve.bui(rgb, 2), c, 8);
			Ve.vong(t.w, Ve.bui(rgb, 2), c, 4);
			for (ServerPlayer p : t.gan) Ve.vong(t.w, Ve.bui(rgb, 1.4), choVe(t, p, duoi), 2.2 - 1.6 * k / bao);
		}
		if (k % 6 == 0) Ve.am(t.w, tam, SoundEvents.NOTE_BLOCK_BIT, 2, 0.6 + 1.1 * k / bao);
		if (duoi && k == bao - NHAC) {
			for (ServerPlayer p : t.gan) Chu.nhanh(p, "NHẢY!", ChatFormatting.RED);
			Ve.am(t.w, tam, SoundEvents.NOTE_BLOCK_PLING, 3, 2);
		}
	}

	/** Độ cao vẽ hạt so với sàn: tầng dưới sát đất, tầng trên ngang ngực. */
	private static double doHat(boolean duoi) {
		return duoi ? 0 : 1.2;
	}

	/** Chỗ vẽ hạt của riêng p: tầng dưới nằm trên mặt sàn (kể cả khi p đang đứng trên bệ), tầng trên ngang ngực p. */
	private static Vec3 choVe(Tran t, ServerPlayer p, boolean duoi) {
		return new Vec3(p.getX(), (duoi ? san(t, p) : p.getY()) + doHat(duoi), p.getZ());
	}

	/** Mặt sàn tại chỗ p đứng, có tính đến bệ. */
	private static double san(Tran t, ServerPlayer p) {
		double x = p.getX(), y = p.getY(), z = p.getZ();
		double[] quanh = new double[8];
		for (int i = 0; i < quanh.length; i++) {
			double g = Math.PI / 4 * i;
			quanh[i] = Ve.san(t.w, x + Math.cos(g) * XA_BE, y, z + Math.sin(g) * XA_BE);
		}
		double taiCho = Ve.san(t.w, x, y, z);
		// Ve.san dò từ trên xuống nên có thể bắt phải mái, xà trên đầu (nhất là lúc đang nhảy): cao hơn chân thì không phải sàn, dò lại từ dưới
		if (taiCho > y + 0.5) taiCho = Math.min(y, Ve.san(t.w, x, y - 2, z));
		return sanChuan(taiCho, quanh);
	}

	/**
	 * Mặt sàn để đo độ cao. Thường là sàn ngay dưới người (taiCho). Nếu từ năm trong tám chỗ xung quanh đều thấp hơn thì người ấy đang đứng
	 * trên bệ: lấy nền quanh bệ, trừ khi nó sâu như vực.
	 */
	static double sanChuan(double taiCho, double[] quanh) {
		double[] s = quanh.clone();
		Arrays.sort(s);
		double nen = s[4];
		return nen < taiCho && taiCho - nen <= VUC ? nen : taiCho;
	}

	/** Thứ tự tầng của các đợt (true là tầng dưới). Bốc ngẫu nhiên, không để một tầng nổ ba đợt liền. */
	static boolean[] chonTang(int so, BooleanSupplier may) {
		boolean[] ra = new boolean[so];
		for (int i = 0; i < so; i++) {
			boolean d = may.getAsBoolean();
			if (i >= 2 && ra[i - 1] == d && ra[i - 2] == d) d = !d;
			ra[i] = d;
		}
		return ra;
	}

	/** caoNhat: độ cao lớn nhất so với sàn trong cửa sổ; ngoi: đang ngồi thấp lúc nổ; cao: tham số của chiêu. */
	static boolean trung(boolean duoi, double caoNhat, boolean ngoi, double cao) {
		return duoi ? caoNhat < cao - DU : !ngoi;
	}
}
