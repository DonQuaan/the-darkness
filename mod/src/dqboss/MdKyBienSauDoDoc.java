package dqboss;

import dq2nen.Chu;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Ấn của Đô Đốc Thuyền Ma: sàn đấu thành boong tàu biết nghiêng. Mỗi đợt một mạn chúc xuống nước, ai đứng nửa ấy thì trúng; khẩu đại pháo trên ray
 * ngang trượt một nấc về phía mạn chúc rồi bắn dọc boong. Đánh vào bánh lái thì boong nghiêng sang bên kia: lái cho pháo trượt về ray giữa, đúng chỗ
 * boss đứng, thì đạn của hắn trúng hắn. Trục của boong: x ngang tàu (dương là mạn phải), z dọc tàu (dương là mũi).
 */
final class MdKyBienSauDoDoc implements MoDun {
	/** Ray pháo cách nhau chừng này khối, đánh số từ -RAY_XA tới RAY_XA; ray 0 là chỗ boss đứng. */
	static final double RAY = 4;
	static final int RAY_XA = 2;
	/** Nửa bề rộng đường đạn. */
	static final double NUA = 1.3;
	/** Mép nước lùi qua sống tàu chừng này về phía mạn chúc: đứng ngay vạch giữa thì khô. */
	static final double MEP = 1;
	/** Số tick cuối mỗi đợt bánh lái kẹt cứng, để ai cũng kịp đổi chỗ sau cú bẻ lái muộn nhất. */
	static final int KHOA = 34;
	/** Nửa sau lúc boong nghiêng, cứ chừng này tick người trên boong bị kéo một nhịp; nửa đầu để yên cho người ta kịp đổi mạn. */
	static final int NHIP_KEO = 4;
	private static final int DO = 0xFF5252, TRANG = 0xFFFFFF;

	@Override
	public Chieu.Dien dung(Tran t, LuotChieu l) {
		return new Luot(t, l);
	}

	private static final class Luot implements Chieu.Dien {
		private final Tran t;
		private final LuotChieu l;
		private final int bao, dot, nhip, nhat;
		private final double ban, luc;
		private final List<Entity> hinh = new ArrayList<>(), phao = new ArrayList<>(), thung = new ArrayList<>(), nan = new ArrayList<>();
		private final Set<UUID> thay = new HashSet<>();
		private Entity nuoc, vet;
		/** Tâm boong, hướng mũi tàu, hướng mạn phải, chân bánh lái. */
		private Vec3 c = Vec3.ZERO, d = Vec3.ZERO, n = Vec3.ZERO, lai = Vec3.ZERO;
		private int ray, ben;
		private double don, goc, gocToi;
		private boolean mo, daBe;

		Luot(Tran t, LuotChieu l) {
			this.t = t;
			this.l = l;
			bao = Mau.bao(t, l.bao);
			dot = l.p.nguyen("dot");
			nhip = l.p.nguyen("nhip");
			nhat = l.p.nguyen("nhat");
			ban = l.p.so("ban");
			luc = l.p.so("luc");
		}

		@Override
		public boolean tick(int i) {
			if (i == 0) chonBoong();
			if (i < 3) dungHinh(i);
			quayBanhLai();
			if (i < bao) {
				if (i % 5 == 0) vachGiua();
				if (i % 12 == 0 && i < 36) Ve.am(t.w, c, SoundEvents.BELL_BLOCK, 2, 0.6);
				if (i % 20 == 4) for (ServerPlayer p : t.gan) Chu.nhanh(p, "Boong tàu sắp nghiêng! Nhìn vạch trắng, đứng về mạn cao.", ChatFormatting.AQUA);
				return true;
			}
			int j = i - bao, thu = j / nhip, m = j % nhip;
			if (thu >= dot) {
				dut();
				return false;
			}
			if (m == 0) moDot(thu);
			if (mo && don >= nhat) beLai();
			if (m == nhip - KHOA) khoaLai();
			if (m >= nhip - KHOA) nghieng(m - (nhip - KHOA));
			if (m % 5 == 0) vachGiua();
			if (m % 10 == 2) t.gan.forEach(this::nhac);
			if (m < nhip - 1) return true;
			if (!dap(dot - 1 - thu)) return true;
			dut();
			return false;
		}

		// ---------- Dựng boong ----------
		private void chonBoong() {
			c = Mau.nen(t, t.boss.position());
			int dau = t.rnd.nextInt(4);
			for (int k = 0; k < 4; k++) { // bốn hướng thẳng để khối của pháo khớp nhau; ưu tiên hướng có chỗ đứng cạnh bánh lái
				Vec3 h = huongMui(dau + k);
				Vec3 o = Ve.tren(t.w, c.add(h.scale(6.5)));
				boolean duoc = Ve.dungDuoc(t.w, o) && Math.abs(o.y - c.y) < 2.5;
				if (k > 0 && !duoc) continue;
				d = h;
				lai = duoc ? o : c.add(h.scale(3)); // không hướng nào đứng được thì bánh lái mọc sát hắn
				if (duoc) break;
			}
			n = new Vec3(-d.z, 0, d.x);
			ray = t.rnd.nextBoolean() ? RAY_XA : -RAY_XA;
			ben = benMacDinh(ray, t.rnd.nextBoolean());
		}

		private void dungHinh(int i) {
			int song = bao + dot * nhip + 5;
			if (i == 0) {
				nuoc = them(hinh, t.vatBao(Ve.dai(t.w, choNuoc(), Ve.yaw(d), 2 * ban, ban - MEP, l.rgb), song));
				vet = them(hinh, t.vatBao(Ve.dai(t.w, choVet(), Ve.yaw(d), ban - duoi(), 2 * NUA, DO), song));
				them(hinh, t.vatBao(Ve.khoi(t.w, "stripped_spruce_log", lai, 0.6), song));
				them(hinh, VatCham.dat(t, lai, 2, 2.6, song, this::danhLai));
			} else if (i == 1) {
				for (int k = 0; k < 6; k++) them(nan, t.vatBao(Ve.khoi(t.w, "dark_oak_planks", choNan(k), 0.35), song));
			} else {
				for (int k = 0; k < 3; k++) them(phao, t.vatBao(Ve.khoi(t.w, k == 0 ? "blackstone" : "black_concrete", choPhao(ray, k), 1.3), song));
				for (int k = 0; k < 4; k++) them(thung, t.vatBao(Ve.khoi(t.w, "barrel", choThung(k, 0), 0.9), song));
			}
		}

		private static Entity them(List<Entity> ds, Entity e) {
			ds.add(e);
			return e;
		}

		private Vec3 cho(double x, double z) {
			return c.add(n.scale(x)).add(d.scale(z));
		}

		/** Đuôi boong: pháo nằm ở đây, đạn bay từ đây về phía mũi. */
		private double duoi() {
			return -0.6 * ban;
		}

		private Vec3 choNuoc() {
			return cho(ben * (ban + MEP) / 2, -ban);
		}

		private Vec3 choVet() {
			return cho(truot(ray, ben) * RAY, duoi()).add(0, 0.03, 0);
		}

		private Vec3 choPhao(double r, int k) {
			return cho(r * RAY, duoi() + 1.2 * k).add(0, 0.4, 0);
		}

		private Vec3 choThung(int k, double f) {
			return cho(ben * f * (4 + k), -6 + 4 * k);
		}

		private Vec3 choNan(int k) {
			double g = Math.toRadians(goc + 60 * k);
			return lai.add(n.scale(Math.cos(g) * 0.85)).add(0, 1.5 + Math.sin(g) * 0.85, 0);
		}

		private void vachGiua() {
			Ve.duong(t.w, Ve.bui(TRANG, 1.4), cho(0, -ban * 0.7).add(0, 0.25, 0), cho(0, ban * 0.7).add(0, 0.25, 0), 1.3);
		}

		// ---------- Mỗi đợt ----------
		private void moDot(int thu) {
			if (thu > 0) ben = benMacDinh(ray, t.rnd.nextBoolean()); // đợt đầu giữ đúng mạn đã báo từ trước
			don = 0;
			daBe = false;
			mo = true;
			thay.clear();
			for (int k = 0; k < thung.size(); k++) dat(thung.get(k), choThung(k, 0));
			bayBao();
			Ve.am(t.w, c, SoundEvents.WARDEN_STEP, 2, 0.5);
		}

		private void bayBao() {
			dat(nuoc, choNuoc().add(0, 0.1, 0));
			dat(vet, choVet().add(0, 0.1, 0));
		}

		/** Chạy ngoài nhịp của chiêu (lúc người chơi bấm), nên chỉ cộng nhát; đổi mạn để tick lo. */
		private void danhLai(ServerPlayer p, double lucDanh, boolean bam) {
			if (!mo) {
				Chu.nhanh(p, daBe ? "Đợt này đã bẻ lái rồi, về mạn cao đi!" : "Bánh lái đang kẹt cứng, chờ boong cân lại.", ChatFormatting.GRAY);
				return;
			}
			don += VatCham.nhat(lucDanh);
			Ve.am(t.w, lai, SoundEvents.GRINDSTONE_USE, 1.2, 0.8);
		}

		private void beLai() {
			ben = -ben;
			daBe = true;
			mo = false;
			gocToi += 180;
			bayBao();
			Ve.am(t.w, lai, SoundEvents.IRON_DOOR_CLOSE, 2, 0.5);
			Ve.hat(t.w, ParticleTypes.CRIT, lai.add(0, 1.5, 0), 16, 0.6, 0.1);
			t.gan.forEach(this::nhac);
		}

		private void quayBanhLai() {
			if (goc >= gocToi || nan.isEmpty()) return;
			goc = Math.min(gocToi, goc + 15);
			for (int k = 0; k < nan.size(); k++) dat(nan.get(k), choNan(k));
		}

		private void khoaLai() {
			mo = false;
			for (ServerPlayer p : t.gan) thay.add(p.getUUID()); // ai vào sân sau lúc này thì chưa kịp nhìn, đợt này bỏ qua
			Ve.am(t.w, c, SoundEvents.BELL_RESONATE, 2, 0.7);
		}

		/** k: 0 tới KHOA - 1, boong đang nghiêng: pháo và thùng trượt, nước tràn từ mạn vào, người bị kéo. */
		private void nghieng(int k) {
			double f = (k + 1.0) / KHOA;
			if (k % 2 == 1) {
				double r = ray + (truot(ray, ben) - ray) * f;
				for (int q = 0; q < phao.size(); q++) dat(phao.get(q), choPhao(r, q));
				for (int q = 0; q < thung.size(); q++) dat(thung.get(q), choThung(q, f));
			}
			if (k % 5 == 0) {
				double x = ben * (ban + (MEP - ban) * f);
				Ve.duong(t.w, l.he.hat(), cho(x, -ban * 0.8).add(0, 0.5, 0), cho(x, ban * 0.8).add(0, 0.5, 0), 2);
				Ve.hat(t.w, ParticleTypes.LARGE_SMOKE, choPhao(truot(ray, ben), 2).add(0, 1, 0), 3, 0.2, 0.01);
				Ve.am(t.w, c, SoundEvents.NOTE_BLOCK_BIT, 1.4, 0.6 + f);
			}
			if (coKeo(k)) for (ServerPlayer p : t.gan) {
				if (!p.onGround() || !t.trongTran(p) || p.position().subtract(c).horizontalDistance() > ban) continue;
				Tran.day(p, keo(p.getKnownMovement(), n.scale(ben), luc));
			}
		}

		/** Nước ập vào mạn chúc và pháo nổ. Trả true khi đạn trúng chính Đô Đốc. */
		private boolean dap(int conLai) {
			ray = truot(ray, ben);
			t.vungTay();
			t.tqVung();
			Vec3 nong = choPhao(ray, 2).add(0, 0.7, 0);
			Ve.am(t.w, nong, SoundEvents.GENERIC_EXPLODE, 2.5, 0.8);
			Ve.am(t.w, cho(ben * ban / 2, 0), l.he.tieng(), 2, 0.6);
			Ve.hat(t.w, ParticleTypes.LARGE_SMOKE, nong, 14, 0.5, 0.05);
			Ve.duong(t.w, ParticleTypes.FLAME, nong, cho(ray * RAY, ban).add(0, 1.1, 0), 0.8);
			for (int k = 0; k < 12; k++) Ve.hat(t.w, ParticleTypes.CLOUD, cho(ben * (MEP + t.rnd.nextDouble() * (ban * 0.7)), (t.rnd.nextDouble() * 2 - 1) * ban * 0.7).add(0, 0.5, 0), 4, 0.6, 0.05);
			for (ServerPlayer p : List.copyOf(t.gan)) {
				Vec3 q = p.position().subtract(c);
				if (!thay.contains(p.getUUID()) || !t.trongTran(p) || Math.abs(q.y) > 5) continue;
				if (trung(q.dot(n), q.dot(d), ben, ray, duoi(), ban)) l.trung(t, p);
				if (t.xong || t.boss == null) return true; // hắn chết vì gai giáp ngay giữa đợt
			}
			Vec3 b = t.boss.position().subtract(c);
			if (!trongHong(b.dot(n), b.dot(d), ray, duoi(), ban, t.boss.getBbWidth() / 2)) return false;
			Ve.hat(t.w, ParticleTypes.EXPLOSION, t.bung(), 6, 0.8, 0);
			Ve.am(t.w, t.boss.position(), SoundEvents.ANVIL_LAND, 2, 0.5);
			truMau(t, l.p.so("mau_boss"));
			quy(t, tickQuy(conLai), "Đạn của chính hắn bắn trúng hắn! " + t.loai.ten + " quỵ xuống, xông vào!");
			return true;
		}

		private void nhac(ServerPlayer p) {
			Vec3 q = p.position().subtract(c);
			int toi = truot(ray, ben);
			if (ngap(q.dot(n), q.dot(d), ben, ban)) Chu.nhanh(p, "Mạn này sắp chúc xuống nước, chạy qua vạch trắng!", ChatFormatting.RED);
			else if (trongHong(q.dot(n), q.dot(d), toi, duoi(), ban, 0.3)) Chu.nhanh(p, "Pháo sẽ bắn dọc chỗ này, bước khỏi vệt đỏ!", ChatFormatting.RED);
			else if (toi == 0) Chu.nhanh(p, "Họng pháo đang trượt tới đúng chỗ hắn. Giữ chỗ!", ChatFormatting.GREEN);
			else if (Math.abs(toi) < Math.abs(ray)) Chu.nhanh(p, "Pháo đang trượt lại gần hắn, để yên bánh lái.", ChatFormatting.GREEN);
			else if (mo) Chu.nhanh(p, "Pháo sắp trượt xa hắn. Đánh bánh lái cho boong nghiêng bên kia!", ChatFormatting.GOLD);
			else Chu.nhanh(p, "Đứng vững ở mạn cao!", ChatFormatting.AQUA);
		}

		private static void dat(Entity e, Vec3 o) {
			if (e != null) e.setPos(o.x, o.y, o.z);
		}

		@Override
		public void dut() {
			mo = false;
			for (List<Entity> ds : List.of(hinh, phao, thung, nan)) {
				ds.forEach(t::boVat);
				ds.clear();
			}
		}
	}

	// ---------- Dùng chung với MdKyBienSauNganDong ----------
	/** Lấy đi một phần máu tối đa của boss, không giết và không nhảy qua mốc giai đoạn. */
	static void truMau(Tran t, double phan) {
		float toiDa = t.boss.getMaxHealth();
		t.boss.setHealth((float) mauSau(t.boss.getHealth(), toiDa, phan, t.gd < t.loai.soGd ? t.loai.nguong(t.gd) : 0));
	}

	/** Choáng qua cửa của cách phá; công tắc giai đoạn chưa bật thì dùng choáng thường để phần thưởng không mất. */
	static void quy(Tran t, int tick, String loi) {
		if (!t.pha(tick, loi, null)) t.choang(tick, loi);
	}

	static double mauSau(double mau, double toiDa, double phan, double nguong) {
		return Math.min(mau, Math.max(toiDa * nguong + 1, mau - toiDa * phan));
	}

	/** conLai: số đợt chưa phải dùng tới. Lật kèo càng sớm thì hắn nằm càng lâu. */
	static int tickQuy(int conLai) {
		return Math.min(120, 80 + 20 * Math.max(0, conLai));
	}

	// ---------- Phép tính của boong ----------
	static Vec3 huongMui(int k) {
		return switch (Math.floorMod(k, 4)) {
			case 0 -> new Vec3(0, 0, 1);
			case 1 -> new Vec3(1, 0, 0);
			case 2 -> new Vec3(0, 0, -1);
			default -> new Vec3(-1, 0, 0);
		};
	}

	/** Ray của pháo sau khi boong nghiêng về mạn ben (1 phải, -1 trái). */
	static int truot(int ray, int ben) {
		return Math.clamp(ray + ben, -RAY_XA, RAY_XA);
	}

	/** Mạn boong tự nghiêng khi không ai bẻ lái: không bao giờ tự đưa pháo về ray giữa. */
	static int benMacDinh(int ray, boolean phai) {
		int ben = phai ? 1 : -1;
		return truot(ray, ben) == 0 ? -ben : ben;
	}

	/** k: tick thứ mấy kể từ lúc boong bắt đầu nghiêng. */
	static boolean coKeo(int k) {
		return k >= KHOA / 2 && k % NHIP_KEO == 0;
	}

	/** Vận tốc của người bị boong nghiêng kéo: giữ nửa đà đang có, thêm luc về phía mạn chúc. */
	static Vec3 keo(Vec3 v, Vec3 xuong, double luc) {
		return new Vec3(v.x * 0.5 + xuong.x * luc, 0, v.z * 0.5 + xuong.z * luc);
	}

	/** Nửa boong chúc xuống, đúng bằng tấm màu đã vẽ. */
	static boolean ngap(double x, double z, int ben, double ban) {
		return x * ben > MEP && x * ben <= ban && Math.abs(z) <= ban;
	}

	/** nuaThan: nửa bề ngang của người hay boss đứng ở (x, z). */
	static boolean trongHong(double x, double z, int ray, double zPhao, double ban, double nuaThan) {
		return Math.abs(x - ray * RAY) < NUA + nuaThan && z > zPhao && z <= ban;
	}

	/** Người ở (x, z) có trúng đợt này không; ray là ray của pháo lúc bắn. */
	static boolean trung(double x, double z, int ben, int ray, double zPhao, double ban) {
		return ngap(x, z, ben, ban) || trongHong(x, z, ray, zPhao, ban, 0.3);
	}
}
