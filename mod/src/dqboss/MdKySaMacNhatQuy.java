package dqboss;

import dq2nen.Chu;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Mặt Đồng Hồ Nắng, chiêu ký tên của Chúa Nhật Quỹ. Cây kim đá mọc lên giữa mặt số mười hai giờ; nắng thiêu mọi chỗ trừ bóng kim, bóng trôi mỗi đợt
 * một giờ và ngắn dần về trưa. Cuối mỗi đợt, đúng giờ mà bóng sắp chạm tới nổ tung. Đánh chốt kim đẩy bóng tới một giờ, bấm chuột phải kéo bóng lui một
 * giờ, mỗi đợt chỉ được vài nấc. Boss đứng ở giờ thứ sáu kể từ chỗ bóng bắt đầu: đưa được bóng phủ lên nó thì nó mất nắng và khựng lại.
 * Góc u đo bằng độ, xuôi chiều bóng trôi, 0 là chỗ bóng bắt đầu; boss ở u = 180.
 */
final class MdKySaMacNhatQuy implements MoDun {
	static final int DOT = 4, KHOA = 24, KET = 12;
	/** Một giờ trên mặt số; cũng là quãng bóng trôi mỗi đợt và một nấc của chốt, nên cuối đợt bóng luôn nằm giữa một giờ. */
	static final double GIO = 30;
	/** Kim quay một nấc nhanh nhất chừng này độ mỗi tick. */
	static final double QUAY = 4;
	/** Chân kim nóng rẫy, không nấp được; mặt số; bóng mỗi đợt ngắn đi. */
	static final double CHAN = 1.5, MAT = 12, NGAN = 1.3;
	/** Nửa thân người được châm chước khi xét bóng. */
	static final double THAN = 0.3;
	/** Phơi nắng đủ chừng này tick thì bỏng một lần; bóng phủ boss liền chừng này tick thì nó khựng. */
	static final int PHOI = 20, GIU = 16;
	private static final double XA_KIM = 7;
	private static final int DO = 0xE53935, DEN = 0x10131A, CAM = 0xFF8F00;

	@Override
	public Chieu.Dien dung(Tran t, LuotChieu l) {
		return new Luot(t, l);
	}

	// ---------- Phần tính ----------
	/** Cây kim: góc bóng, số độ đang quay dở, số nấc còn được vặn trong đợt. */
	static final class Kim {
		double u, cho;
		int nac;

		boolean van(int ben) {
			if (nac <= 0) return false;
			nac--;
			cho += ben * GIO;
			return true;
		}

		void tick(double troi) {
			double b = Math.clamp(cho, -QUAY, QUAY);
			cho -= b;
			u += troi + b;
		}

		/** Bóng sẽ nằm ở đâu sau con tick nữa nếu không ai vặn thêm. */
		double toi(double troi, int con) {
			return u + cho + troi * con;
		}
	}

	/** Các giờ sẽ nổ của đợt thu: giờ bóng tự trôi tới; hai đợt cuối thêm giờ kế sau nó, nên đẩy tới một nấc là chưa đủ. */
	static double[] gioNo(double uDau, int thu) {
		double g = Math.round((uDau + GIO) / GIO) * GIO;
		return thu < 2 ? new double[] {g} : new double[] {g, g + GIO};
	}

	static double daiBong(int thu) {
		return MAT - NGAN * Math.max(0, thu);
	}

	/** Chỗ lệch chân kim (dx, dz) có nằm trong dải bóng hướng goc (độ) không; them: phần thân được tính thêm mỗi bên. */
	static boolean trongBong(double dx, double dz, double goc, double dai, double rong, double them) {
		double g = Math.toRadians(goc), doc = dx * Math.cos(g) + dz * Math.sin(g);
		return doc >= CHAN && doc <= dai + them && Math.abs(dx * Math.sin(g) - dz * Math.cos(g)) <= rong + them;
	}

	/** Chỗ lệch chân kim (dx, dz) có nằm trong múi giờ giữa ở goc (độ) không. */
	static boolean trongGio(double dx, double dz, double goc) {
		double xa = Math.hypot(dx, dz);
		return xa >= CHAN && xa <= MAT && Math.abs(Mth.wrapDegrees(Math.toDegrees(Math.atan2(dz, dx)) - goc)) < GIO / 2;
	}

	static int phoi(int cu, boolean trongBong) {
		return trongBong ? Math.max(0, cu - 3) : cu + 1;
	}

	/** conLai: số đợt chưa phải dùng tới. */
	static int tickKhung(int conLai) {
		return Math.min(120, 80 + 15 * Math.max(0, conLai));
	}

	// ---------- Một lượt chiêu ----------
	private static final class Luot implements Chieu.Dien {
		private final Tran t;
		private final LuotChieu l;
		private final int bao, nhip, nac, chieu;
		private final double rong, troi;
		private final Kim kim = new Kim();
		private final Map<UUID, Integer> nang = new HashMap<>();
		private final Set<UUID> thay = new HashSet<>();
		private final List<Entity> hinh = new ArrayList<>(), muiDo = new ArrayList<>();
		private @Nullable Entity bong, troiNang;
		private Vec3 c = Vec3.ZERO;
		private double goc0, dai = MAT, don;
		private double[] no = new double[0];
		private int phu;
		private boolean mo, het;

		Luot(Tran t, LuotChieu l) {
			this.t = t;
			this.l = l;
			bao = Mau.bao(t, l.bao);
			nhip = l.p.nguyen("nhip");
			nac = l.p.nguyen("nac");
			rong = l.p.so("rong");
			troi = GIO / nhip;
			chieu = t.rnd.nextBoolean() ? 1 : -1;
		}

		/** Góc thật ngoài sân của góc u trên mặt số. */
		private double that(double u) {
			return goc0 + chieu * u;
		}

		private Vec3 huong(double u) {
			double g = Math.toRadians(that(u));
			return new Vec3(Math.cos(g), 0, Math.sin(g));
		}

		private boolean conTran() {
			return !het && !t.xong && t.boss != null; // het: đòn vừa rồi làm boss đổi giai đoạn và cắt chính chiêu này
		}

		private boolean trongTam(ServerPlayer p) {
			return t.trongTran(p) && Math.abs(p.getY() - c.y) < 8;
		}

		@Override
		public boolean tick(int i) {
			if (i == 0) datKim();
			if (i < 4) dungHinh(i);
			if (i < bao) {
				veBong(i);
				if (i % 14 == 0) Ve.am(t.w, c, SoundEvents.BELL_BLOCK, 2.4, 0.5 + 0.1 * i / 14);
				if (i % 4 == 0) Ve.vong(t.w, Ve.bui(l.rgb, 1.8), c, MAT * i / bao);
				if (i % 10 == 2) noi("Nắng sắp đổ xuống! Chạy vào dải bóng đen của cây kim đá", ChatFormatting.GOLD);
				return true;
			}
			int k = i - bao, thu = k / nhip, m = k % nhip;
			if (thu >= DOT) {
				if (k - DOT * nhip < KET) return true;
				dut();
				return false;
			}
			if (m == 0) moDot(thu);
			if (m == nhip - KHOA) khoa();
			kim.tick(troi);
			veBong(i);
			if (phuBoss()) {
				khung(DOT - 1 - thu);
				return false;
			}
			phoiNang(i);
			if (!conTran()) return false;
			veGio(m);
			if (m % 8 == 3) for (ServerPlayer p : t.gan) nhac(p, nhip - 1 - m);
			if (m == nhip - 1) gioDiem(thu);
			return conTran();
		}

		// ---------- Mặt đồng hồ ----------
		private void datKim() {
			Vec3 b = t.boss.position(), h = t.muc == null ? new Vec3(1, 0, 0) : Mau.huong(b, t.muc.position()), chon = h;
			for (int j = 0; j < 12; j++) { // kim mọc về phía người chơi để kịp chạy vào bóng; vướng thì dò sang hai bên
				Vec3 g = Mau.xoayNgang(h, (j % 2 == 0 ? 1 : -1) * (j + 1) / 2 * 30);
				Vec3 o = Mau.nen(t, b.add(g.scale(XA_KIM))), nap = Mau.nen(t, b.add(g.scale(XA_KIM + 4)));
				if (!Ve.dungDuoc(t.w, o) || !Ve.dungDuoc(t.w, nap) || Math.abs(o.y - b.y) > 3 || Math.abs(nap.y - o.y) > 2) continue;
				chon = g;
				break;
			}
			c = Mau.nen(t, b.add(chon.scale(XA_KIM)));
			goc0 = Math.toDegrees(Math.atan2(chon.z, chon.x)); // bóng bắt đầu ở phía xa boss
		}

		private int song() {
			return bao + DOT * nhip + KET + 5;
		}

		private void dungHinh(int i) {
			if (i == 0) {
				for (int j = 0; j < 4; j++) hinh.add(t.vatBao(Ve.khoi(t.w, j == 0 ? "chiseled_sandstone" : "sandstone", c.add(0, new double[] {0, 1, 1.85, 2.55}[j], 0), 1 - 0.15 * j), song()));
				hinh.add(t.vatBao(Ve.khoi(t.w, "copper_block", c.add(0, 3.1, 0), 0.7), song()));
				hinh.add(VatCham.dat(t, c, 1.7, 2.8, song(), this::danhChot));
				troiNang = t.vatBao(Ve.khoi(t.w, "glowstone", choTroi(), 1.6), song());
				hinh.add(troiNang);
				taoBong(song());
				return;
			}
			for (int j = i - 1; j < 12; j += 3) { // giờ thứ sáu, chỗ boss đứng, là một khối xanh to
				Vec3 o = Mau.nen(t, c.add(huong(GIO * j).scale(MAT - 1)));
				hinh.add(t.vatBao(Ve.khoi(t.w, j == 6 ? "lapis_block" : "gold_block", o, j == 6 ? 0.8 : 0.4), song()));
			}
		}

		private Vec3 choTroi() {
			return c.add(huong(kim.u).scale(-6)).add(0, 8 + (MAT - dai), 0); // về trưa thì lên cao dần, bóng ngắn lại
		}

		private void taoBong(int song) {
			if (bong != null) {
				t.boVat(bong);
				hinh.remove(bong);
			}
			bong = t.vatBao(Ve.dai(t.w, c.add(0, 0.05, 0), Ve.yaw(huong(kim.u)), dai, rong * 2, DEN), song);
			hinh.add(bong);
		}

		private void veBong(int i) {
			Vec3 h = huong(kim.u);
			if (bong != null) bong.setYRot((float) Mth.wrapDegrees(Ve.yaw(h) + 180)); // Ve.dai đặt vật quay lưng về hướng dải
			if (troiNang != null && i % 2 == 0) {
				Vec3 o = choTroi();
				troiNang.setPos(o.x, o.y, o.z);
			}
			if (i % 5 != 0) return;
			Vec3 ben = new Vec3(-h.z, 0, h.x).scale(rong);
			for (int s = -1; s <= 1; s += 2) Ve.duong(t.w, Ve.bui(0xFFFFFF, 1.1), c.add(h.scale(CHAN)).add(ben.scale(s)).add(0, 0.3, 0), c.add(h.scale(dai)).add(ben.scale(s)).add(0, 0.3, 0), 1.2);
			Ve.vong(t.w, Ve.bui(CAM, 1.3), c, CHAN);
			if (i >= bao) for (int n = 0; n < 6; n++) { // nắng rơi lấm tấm khắp mặt số, chừa dải bóng
				double g = t.rnd.nextDouble() * 360, xa = CHAN + t.rnd.nextDouble() * (MAT - CHAN), x = Math.cos(Math.toRadians(g)) * xa, z = Math.sin(Math.toRadians(g)) * xa;
				if (!trongBong(x, z, that(kim.u), dai, rong, 0)) Ve.hat(t.w, l.he.hat(), c.add(x, 0.6, z), 2, 0.2, 0.01);
			}
		}

		// ---------- Mỗi đợt ----------
		private void moDot(int thu) {
			dai = daiBong(thu);
			if (thu > 0) taoBong((DOT - thu) * nhip + KET);
			kim.nac = nac;
			don = 0;
			mo = true;
			no = gioNo(kim.u, thu);
			for (double u : no) for (int j = 0; j < 3; j++) { // múi giờ ghép từ ba dải rộng dần
				double a = CHAN + (MAT - CHAN) * j / 3, d = (MAT - CHAN) / 3;
				muiDo.add(t.vatBao(Ve.dai(t.w, c.add(huong(u).scale(a)), Ve.yaw(huong(u)), d, 2 * (a + d / 2) * Math.tan(Math.toRadians(GIO / 2)), DO), nhip + 2));
			}
			Ve.am(t.w, c, SoundEvents.BELL_BLOCK, 2, 0.8);
		}

		private void khoa() {
			mo = false;
			thay.clear();
			for (ServerPlayer p : t.gan) thay.add(p.getUUID()); // ai vào sân sau lúc này thì chưa kịp nhìn, đợt này bỏ qua
			Ve.am(t.w, c, SoundEvents.IRON_TRAPDOOR_CLOSE, 2, 0.5);
		}

		/** Chạy lúc người chơi bấm, ngoài nhịp của chiêu: chỉ đổi số của kim. */
		private void danhChot(ServerPlayer p, double luc, boolean bam) {
			if (!mo || kim.nac <= 0) {
				Chu.nhanh(p, mo ? "Đợt này vặn hết nấc rồi, bám theo bóng đi!" : "Chốt kim đang kẹt, chờ giờ kế.", ChatFormatting.GRAY);
				return;
			}
			don += VatCham.nhat(luc);
			if (don < 1) {
				Ve.am(t.w, c, SoundEvents.GRINDSTONE_USE, 0.6, 1.8);
				Chu.nhanh(p, "Đánh nhẹ quá, chốt mới nhích. Đợi hồi đủ lực rồi hãy đánh!", ChatFormatting.GRAY);
				return;
			}
			don = 0;
			kim.van(bam ? -1 : 1);
			Ve.am(t.w, c, SoundEvents.GRINDSTONE_USE, 1.6, bam ? 0.6 : 1);
			noi((bam ? "Bóng lui một giờ" : "Bóng tới một giờ") + ", còn " + kim.nac + " nấc", ChatFormatting.AQUA);
		}

		private void phoiNang(int i) {
			for (ServerPlayer p : List.copyOf(t.gan)) {
				if (!conTran()) return;
				if (!t.trongTran(p)) continue;
				int n = phoi(nang.getOrDefault(p.getUUID(), 0), trongTam(p) && trongBong(p.getX() - c.x, p.getZ() - c.z, that(kim.u), dai, rong, THAN));
				if (n > 5 && i % 4 == 0) Ve.hat(t.w, ParticleTypes.SMALL_FLAME, p.position().add(0, 1, 0), 2, 0.3, 0.01);
				if (n == 6) Chu.nhanh(p, "Nắng đang thiêu bạn, vào bóng kim!", ChatFormatting.RED);
				nang.put(p.getUUID(), n >= PHOI ? 0 : n);
				if (n < PHOI) continue;
				Ve.am(t.w, p.position(), SoundEvents.LAVA_EXTINGUISH, 1, 1.4);
				t.tqVung();
				l.trung(t, p, 0.3);
			}
		}

		private void veGio(int m) {
			if (m % 4 == 0) for (double u : no) for (int s = -1; s <= 1; s += 2) {
				Vec3 h = huong(u + s * GIO / 2);
				Ve.duong(t.w, Ve.bui(DO, 1.6), c.add(h.scale(CHAN)).add(0, 0.3, 0), c.add(h.scale(MAT)).add(0, 0.3, 0), 1.3);
			}
			if (m % 6 == 0) Ve.am(t.w, c, SoundEvents.NOTE_BLOCK_BIT, 1.3, 0.6 + 1.1 * m / nhip);
		}

		private void gioDiem(int thu) {
			t.vungTay();
			t.tqVung();
			boMui();
			Ve.am(t.w, c, SoundEvents.BELL_RESONATE, 2.5, 0.7);
			Ve.am(t.w, c, SoundEvents.GENERIC_EXPLODE, 1.6, 1.1);
			for (double u : no) for (int s = -1; s <= 1; s++) Ve.duong(t.w, ParticleTypes.FLAME, c.add(huong(u + 10 * s).scale(CHAN)).add(0, 0.6, 0), c.add(huong(u + 10 * s).scale(MAT)).add(0, 0.6, 0), 0.8);
			for (ServerPlayer p : List.copyOf(t.gan)) {
				if (!conTran()) return; // boss chết vì gai giáp ngay giữa đợt
				if (thay.contains(p.getUUID()) && trongTam(p) && trungGio(p)) l.trung(t, p, thu == DOT - 1 ? 1.25 : 1);
			}
			no = new double[0];
		}

		private boolean trungGio(ServerPlayer p) {
			for (double u : no) if (trongGio(p.getX() - c.x, p.getZ() - c.z, that(u))) return true;
			return false;
		}

		// ---------- Lật kèo ----------
		private boolean phuBoss() {
			Vec3 q = t.boss.position().subtract(c);
			phu = trongBong(q.x, q.z, that(kim.u), dai, rong, t.boss.getBbWidth() / 4) ? phu + 1 : 0;
			if (phu > 0 && phu % 4 == 1) {
				Ve.hat(t.w, ParticleTypes.LARGE_SMOKE, t.bung(), 8, 0.6, 0.01);
				Ve.am(t.w, t.boss.position(), SoundEvents.BEACON_DEACTIVATE, 1.5, 1.4 - 0.04 * phu);
			}
			return phu >= GIU;
		}

		private void khung(int conLai) {
			Ve.hat(t.w, ParticleTypes.POOF, t.bung(), 24, 0.8, 0.05);
			Ve.am(t.w, t.boss.position(), SoundEvents.ANVIL_LAND, 2, 0.5);
			dut();
			String loi = "Bóng kim phủ kín " + t.loai.ten + "! Mất nắng, nó khựng lại hở lưng, xông vào!";
			if (!t.pha(tickKhung(conLai), loi, null)) t.choang(tickKhung(conLai), loi); // công tắc cách phá chưa bật thì vẫn choáng
		}

		private void nhac(ServerPlayer p, int con) {
			if (nang.getOrDefault(p.getUUID(), 0) > 5) {
				Chu.nhanh(p, "Nắng đang thiêu bạn, vào bóng kim!", ChatFormatting.RED);
				return;
			}
			double toi = kim.toi(troi, con);
			boolean dinh = false;
			for (double u : no) dinh |= Math.abs(Mth.wrapDegrees(u - toi)) < GIO / 2;
			if (phu > 0) Chu.nhanh(p, "Bóng đang phủ lên hắn, để yên chốt!", ChatFormatting.GREEN);
			else if (dinh && mo && kim.nac > 0) Chu.nhanh(p, "Bóng sắp rơi vào giờ đỏ! Đánh chốt đẩy tới, chuột phải kéo lui (" + kim.nac + " nấc)", ChatFormatting.GOLD);
			else if (dinh || trungGio(p)) Chu.nhanh(p, "Chỗ này sắp nổ, bước khỏi múi đỏ rồi vào lại bóng ngay!", ChatFormatting.RED);
			else Chu.nhanh(p, "Bám theo bóng. Đưa bóng tới khối xanh để phủ lên hắn", ChatFormatting.AQUA);
		}

		private void noi(String s, ChatFormatting mau) {
			for (ServerPlayer p : t.gan) Chu.nhanh(p, s, mau);
		}

		private void boMui() {
			muiDo.forEach(t::boVat);
			muiDo.clear();
		}

		@Override
		public void dut() {
			het = true;
			mo = false;
			boMui();
			hinh.forEach(t::boVat);
			hinh.clear();
			bong = troiNang = null;
			nang.clear();
		}
	}
}
