package dqboss;

import dq2nen.Chu;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Lửa nước: quanh boss đặt xen kẽ bệ đỏ (magma) và bệ xanh (băng xanh). Mỗi đợt nền báo một màu rồi đợt sau đổi màu: nền rực đỏ thì
 * đứng lên bệ xanh, nền phủ băng thì đứng lên bệ đỏ. Hết báo ai không đứng đúng bệ thì trúng. Boss bơi: bệ nổi ngang người, đo theo hình cầu.
 */
final class MdLuaNuoc implements MoDun {
	/** Nửa bề rộng một bệ. */
	static final double NUA = 1.1;
	/** Mép chân chạm bệ trong khoảng này (nửa bề ngang người) là coi như đã đứng trên bệ. */
	static final double LE = 0.3;
	/** Bệ nổi: tâm người cách tâm bệ không quá chừng này. */
	static final double CAU = NUA + 0.6;
	/** Chân được thấp hơn hay cao hơn mặt đặt bệ chừng này: đủ cho bậc thềm và một cú nhảy tại chỗ. */
	private static final double THAP = -1.0, CAO = 1.7;
	/** Hai tâm bệ liền nhau cách ít nhất chừng này để một người không đứng được trên cả hai màu. */
	private static final double CACH_BE = 4.0;
	/** Vòng đặt bệ không sát boss hơn chừng này. */
	private static final double VONG_NHO = 4.0;
	/** Người chơi cần chừng này tick để nhìn màu nền rồi mới bước. */
	private static final int PHAN_XA = 10;
	/** Người đứng xa thì đợt đó báo lâu thêm, nhiều nhất chừng này tick. */
	static final int BAO_THEM = 100;
	/** Khối mỗi tick khi đi bộ và khi lội nước, lấy thấp hơn thật một chút. */
	private static final double TOC_KHO = 0.2, TOC_NUOC = 0.12;
	/** Nghỉ giữa hai đợt cho người chơi thấy vụ nổ. */
	private static final int NGHI = 12;
	private static final int NEN_NONG = 0xFF3B1F, NEN_LANH = 0xD8F4FF, BE_DO = 0xFF4A30, BE_XANH = 0x35A7FF;

	@Override
	public Chieu.Dien dung(Tran t, LuotChieu l) {
		int soDot = l.p.nguyen("dot"), so = l.p.nguyen("so");
		int bao = Mau.bao(t, l.bao);
		boolean dauDo = t.rnd.nextBoolean();
		boolean cau = t.loai.kieu == LoaiBoss.Kieu.BOI;
		return new Chieu.Dien() {
			private final Set<UUID> daThay = new HashSet<>(); // chỉ người có mặt từ đầu đợt mới ăn đòn đợt ấy
			private final List<Entity> hinh = new ArrayList<>(); // các bệ, sống suốt chiêu
			private final List<Entity> nen = new ArrayList<>(); // tấm màu của đợt đang báo
			private double[][] be; // mỗi bệ {x, y, z}; bệ số chẵn là đỏ
			private Vec3 tam;
			private double vong;
			private int dot, k, baoNay;

			@Override
			public boolean tick(int i) {
				if (be == null) datBe();
				if (k == 0) moDot();
				if (k < baoNay) {
					baoHieu();
					k++;
					return true;
				}
				if (k == baoNay) {
					no();
					if (++dot >= soDot) {
						don();
						return false;
					}
				}
				if (++k > baoNay + NGHI) k = 0;
				return true;
			}

			private void datBe() {
				tam = t.boss.position();
				if (cau) {
					double y = 0;
					for (ServerPlayer p : t.gan) y += p.getY() + p.getBbHeight() / 2;
					if (!t.gan.isEmpty()) tam = new Vec3(tam.x, y / t.gan.size(), tam.z);
				} else tam = Mau.nen(t, tam);
				vong = banKinhRai(so, t.boss.getBbWidth() / 2);
				double[][] lech = raiBe(so, vong, t.rnd.nextDouble() * 360);
				be = new double[lech.length][];
				int song = soDot * (bao + BAO_THEM + NGHI + 1) + 20;
				for (int n = 0; n < lech.length; n++) {
					Vec3 c = choDat(t, tam, lech[n], be, n, cau);
					be[n] = new double[] {c.x, c.y, c.z};
					hinh.add(t.vatBao(veBe(t, laDo(n) ? "magma_block" : "blue_ice", c, cau), song));
				}
			}

			private void moDot() {
				boNen();
				daThay.clear();
				boolean nenDo = mauNen(dot, dauDo);
				int can = 0;
				for (ServerPlayer p : t.gan) {
					daThay.add(p.getUUID());
					can = Math.max(can, tickCan(canDi(p.getX(), doCao(p, cau), p.getZ(), be, nenDo, cau), p.isInWater()));
				}
				baoNay = baoDot(bao, can);
				if (!cau) {
					double canh = 2 * (vong + NUA + 1.5);
					// tấm nền nằm thấp hơn mặt bệ để bệ vẫn nổi rõ
					nen.add(t.vatBao(Ve.dai(t.w, tam.add(0, -0.07, -canh / 2), 0, canh, canh, nenDo ? NEN_NONG : NEN_LANH), baoNay + 1));
				}
				// đợt băng nghe tiếng băng nứt chứ không dùng tiếng người chơi bị đau: lúc mở đợt chưa ai trúng gì
				if (nenDo) Ve.am(t.w, tam, SoundEvents.FIRECHARGE_USE, 3, 0.6);
				else Ve.vo(t.w, tam, Blocks.BLUE_ICE, 3, 0.8);
			}

			private void baoHieu() {
				boolean nenDo = mauNen(dot, dauDo);
				ParticleOptions troi = nenDo ? ParticleTypes.FLAME : ParticleTypes.SNOWFLAKE;
				if (k % 12 == 0) {
					String loi = loiBao(nenDo, cau);
					for (ServerPlayer p : t.gan) Chu.nhanh(p, loi, nenDo ? ChatFormatting.RED : ChatFormatting.AQUA);
				}
				if (k % 4 == 0) {
					// cột hạt dựng trên bệ phải đứng, nhìn được từ xa
					for (int n = 0; n < be.length; n++) {
						if (!beDung(n, nenDo)) continue;
						Vec3 c = new Vec3(be[n][0], be[n][1], be[n][2]);
						ParticleOptions mau = Ve.bui(laDo(n) ? BE_DO : BE_XANH, 1.6);
						Ve.hat(t.w, mau, c.add(0, 2, 0), 8, 0.08, 0.8, 0.08, 0);
						if (cau) Ve.vong(t.w, mau, c, NUA);
					}
					Ve.hat(t.w, troi, tam.add(0, 0.4, 0), 24, vong * 0.7, cau ? 1.2 : 0.15, vong * 0.7, 0.01);
					for (ServerPlayer p : t.gan) Ve.hat(t.w, troi, p.position().add(0, 0.2, 0), 5, 0.5, 0.1, 0.5, 0.01);
				}
				if (k % 8 == 0) Ve.vong(t.w, Ve.bui(nenDo ? NEN_NONG : NEN_LANH, 2), tam, vong + NUA + 1.5);
				if (k % 6 == 0) Ve.am(t.w, tam, SoundEvents.NOTE_BLOCK_BIT, 2, 0.6 + 1.1 * k / baoNay);
			}

			private void no() {
				boNen();
				boolean nenDo = mauNen(dot, dauDo);
				ParticleOptions troi = nenDo ? ParticleTypes.FLAME : ParticleTypes.SNOWFLAKE;
				t.vungTay();
				t.tqVung();
				Ve.am(t.w, tam, l.he.tieng(), 2, nenDo ? 0.7 : 1.3);
				Ve.hat(t.w, troi, tam.add(0, 0.6, 0), 120, vong * 0.8, cau ? 1.5 : 0.4, vong * 0.8, 0.08);
				for (ServerPlayer p : List.copyOf(t.gan)) {
					if (!daThay.contains(p.getUUID()) || !t.trongTran(p)) continue;
					if (!trung(p.getX(), doCao(p, cau), p.getZ(), be, nenDo, cau)) continue;
					Ve.hat(t.w, l.he.hat(), p.position().add(0, 0.8, 0), 14, 0.4, 0.05);
					Chu.nhanh(p, nenDo ? "Trúng đòn! Đợt này phải ở bệ XANH." : "Trúng đòn! Đợt này phải ở bệ ĐỎ.", ChatFormatting.GOLD);
					l.trung(t, p);
				}
			}

			private void boNen() {
				nen.forEach(t::boVat);
				nen.clear();
			}

			private void don() {
				boNen();
				hinh.forEach(t::boVat);
				hinh.clear();
			}

			@Override
			public void dut() {
				don();
			}
		};
	}

	/** Độ cao đem so với bệ: bệ trên sàn đo từ chân, bệ nổi đo từ giữa người. */
	private static double doCao(ServerPlayer p, boolean cau) {
		return cau ? p.getY() + p.getBbHeight() / 2 : p.getY();
	}

	/**
	 * Chỗ đặt bệ thứ n: đúng vị trí trên vòng nếu đứng được, không đè bệ trước và không bị vách che khỏi tâm sân; không thì dịch ra vào,
	 * xoay nhẹ hay lui hẳn vào trong. Chỗ nào cũng bị che thì lấy chỗ đứng được đầu tiên, hết cách thì giữ vị trí gốc.
	 */
	private static Vec3 choDat(Tran t, Vec3 tam, double[] lech, double[][] be, int n, boolean cau) {
		double xa = Math.hypot(lech[0], lech[1]);
		Vec3 ra = new Vec3(lech[0] / xa, 0, lech[1] / xa), khuat = null;
		for (double r : new double[] {xa, xa - 1, xa + 1, xa - 2, xa * 0.6, xa * 0.4}) {
			for (double xoay : new double[] {0, 12, -12}) {
				Vec3 c = tam.add(Mau.xoayNgang(ra, xoay).scale(r));
				if (!cau) c = Mau.nen(t, c);
				boolean duoc = cau ? Ve.nuoc(t.w, c) : Ve.dungDuoc(t.w, c) && Math.abs(c.y - tam.y) < 3;
				for (int m = 0; duoc && m < n; m++) duoc = tach(c.x - be[m][0], c.y - be[m][1], c.z - be[m][2], cau);
				if (!duoc) continue;
				if (thong(t, tam, c, cau)) return c;
				if (khuat == null) khuat = c;
			}
		}
		if (khuat != null) return khuat;
		Vec3 goc = tam.add(lech[0], 0, lech[1]);
		return cau ? goc : Mau.nen(t, goc);
	}

	/** Đi thẳng từ tâm sân tới bệ không vướng khối nào; trên sàn thì xét ngang ngực để bậc thềm không tính là vách. */
	private static boolean thong(Tran t, Vec3 a, Vec3 b, boolean cau) {
		double cao = cau ? 0 : 1.2;
		return t.w.clip(new ClipContext(a.add(0, cao, 0), b.add(0, cao, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, t.boss)).getType() == HitResult.Type.MISS;
	}

	/** Tấm khối phẳng rộng 2 x NUA, cao 0,1; bệ nổi thì tâm tấm nằm đúng điểm c. */
	private static Entity veBe(Tran t, String khoi, Vec3 c, boolean cau) {
		String s = "{block_state:{id:\"minecraft:" + khoi + "\"},transformation:{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],translation:"
			+ Ve.so(-NUA, cau ? -0.05 : 0, -NUA) + ",scale:" + Ve.so(2 * NUA, 0.1, 2 * NUA) + "},brightness:{sky:15,block:15},view_range:2f,Tags:[\"" + DqBoss.VAT + "\"]}";
		return Ve.tao(t.w, EntityTypes.BLOCK_DISPLAY, s, c, 0);
	}

	// ---------- Phần tính thuần ----------
	/** Bán kính vòng đặt 2 x so bệ: đủ rộng để hai bệ liền nhau tách nhau và nằm ngoài thân boss. */
	static double banKinhRai(int so, double nuaBoss) {
		return Math.max(Math.max(VONG_NHO, nuaBoss + NUA + 1), CACH_BE / (2 * Math.sin(Math.PI / (2 * so))));
	}

	/** Độ lệch {dx, dz} của 2 x so bệ rải đều trên vòng, đỏ và xanh xen nhau; gocDau tính bằng độ. */
	static double[][] raiBe(int so, double vong, double gocDau) {
		double[][] ra = new double[2 * so][];
		for (int i = 0; i < ra.length; i++) {
			double g = Math.toRadians(gocDau + i * 180.0 / so);
			ra[i] = new double[] {Math.cos(g) * vong, Math.sin(g) * vong};
		}
		return ra;
	}

	static boolean laDo(int i) {
		return i % 2 == 0;
	}

	/** Chữ trên thanh đồ lúc đang báo. Boss bơi thì không có sàn để đứng: nói theo nước và bơi. */
	static String loiBao(boolean nenDo, boolean cau) {
		if (cau) return nenDo ? "Nước sôi đỏ: bơi vào bệ XANH!" : "Nước đóng băng: bơi vào bệ ĐỎ!";
		return nenDo ? "Nền rực đỏ: đứng lên bệ XANH!" : "Nền phủ băng: đứng lên bệ ĐỎ!";
	}

	/** Màu nền của đợt thứ dot (true là rực đỏ): hai đợt liền luôn khác nhau. */
	static boolean mauNen(int dot, boolean dauDo) {
		return (dot % 2 == 0) == dauDo;
	}

	/** Bệ thứ i có phải bệ cần đứng khi nền đang mang màu ấy không: nền đỏ cần bệ xanh, nền băng cần bệ đỏ. */
	static boolean beDung(int i, boolean nenDo) {
		return laDo(i) != nenDo;
	}

	/** (dx, dy, dz): người so với tâm bệ. */
	static boolean trenBe(double dx, double dy, double dz, boolean cau) {
		if (cau) return dx * dx + dy * dy + dz * dz <= CAU * CAU;
		return Math.abs(dx) <= NUA + LE && Math.abs(dz) <= NUA + LE && dy >= THAP && dy <= CAO;
	}

	/** Hai bệ đủ xa nhau, không có chỗ nào đứng được trên cả hai. */
	static boolean tach(double dx, double dy, double dz, boolean cau) {
		if (cau) return dx * dx + dy * dy + dz * dz > 4 * CAU * CAU;
		return Math.max(Math.abs(dx), Math.abs(dz)) > 2 * (NUA + LE);
	}

	/** Trúng khi không đứng trên bệ nào đúng màu. (x, y, z): người; be: tâm các bệ. */
	static boolean trung(double x, double y, double z, double[][] be, boolean nenDo, boolean cau) {
		for (int i = 0; i < be.length; i++) if (beDung(i, nenDo) && trenBe(x - be[i][0], y - be[i][1], z - be[i][2], cau)) return false;
		return true;
	}

	/** Quãng còn phải đi tới mép bệ đúng màu gần nhất. */
	static double canDi(double x, double y, double z, double[][] be, boolean nenDo, boolean cau) {
		double gan = Double.MAX_VALUE;
		for (int i = 0; i < be.length; i++) {
			if (!beDung(i, nenDo)) continue;
			double dx = x - be[i][0], dy = cau ? y - be[i][1] : 0, dz = z - be[i][2];
			gan = Math.min(gan, Math.sqrt(dx * dx + dy * dy + dz * dz));
		}
		return gan == Double.MAX_VALUE ? 0 : Math.max(0, gan - NUA);
	}

	/** Số tick một người cần để kịp tới bệ, kể cả lúc nhìn màu. */
	static int tickCan(double quang, boolean trongNuoc) {
		return PHAN_XA + (int) Math.ceil(quang / (trongNuoc ? TOC_NUOC : TOC_KHO));
	}

	/** Số tick báo của một đợt: không ngắn hơn bao, người xa nhất cần lâu hơn thì chờ thêm, có trần. */
	static int baoDot(int bao, int can) {
		return Math.clamp(can, bao, bao + BAO_THEM);
	}
}
