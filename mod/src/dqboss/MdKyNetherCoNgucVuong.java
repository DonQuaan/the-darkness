package dqboss;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Bảy Khoá, chiêu ký tên của Cổ Ngục Vương. Bảy ổ khoá sáng quanh sân giữ cho nó bất hoại; xích của nó quất dọc một đường về phía một người, quét trúng
 * khoá nào thì vỡ khoá ấy. Người chơi đứng cùng hướng với ổ khoá, đợi xích khoá hướng rồi bước ngang.
 * Khoá vỡ thả luật ngục: vỡ 1 thì vòng gông khép dần, vỡ 3 thì xích quất cả hai đầu (đứng đúng giữa hai ổ khoá là một cú vỡ được hai),
 * vỡ 5 thì sát chân nó cũng cháy. Vỡ đủ bảy: nó khuỵu ngay. Còn sót: mỗi khoá sót phóng một xích về tâm sân.
 */
final class MdKyNetherCoNgucVuong implements MoDun {
	static final int SO_KHOA = 7;
	/** Khoá cách tâm; xích dài; nửa bề rộng ổ khoá; số tick xích đứng yên hướng trước khi quất. */
	static final double XA_KHOA = 9, DAI = 20, NUA_KHOA = 1.4;
	static final int KHOA_HUONG = 16;
	/** Vòng gông lúc đầu, mỗi khoá vỡ khép thêm, tốc độ khép mỗi tick, và vòng cháy sát chân. */
	static final double GONG = 15, KHEP = 1, TOC_KHEP = 0.06, CHAN = 3;
	/** Cú xích cuối của các khoá còn sót, báo trước chừng này tick; cả chiêu không quá TOI_DA tick. */
	static final int CUOI = 30, TOI_DA = 280;
	private static final int DANG_NHAM = 0x9A6BFF, DA_KHOA = 0xFF6A3C, CUA_MO = 0x7BE08A;

	@Override
	public Chieu.Dien dung(Tran t, LuotChieu l) {
		return new Dang(t, l);
	}

	// ---------- Phần tính ----------
	/** Số cú quất vừa trong TOI_DA tick. */
	static int soNhat(int bao, int nhat, int nhip) {
		return Math.max(1, Math.min(nhat, (TOI_DA - bao - CUOI) / nhip));
	}

	static double gocKhoa(double goc0, int i) {
		return goc0 + Math.PI * 2 * i / SO_KHOA;
	}

	/** Người đứng lệch tâm (dx, dz) có bị xích quất theo hướng goc (radian) trúng không; 0,3 là nửa thân người. */
	static boolean trungXich(double dx, double dz, double goc, double rong, boolean haiDau) {
		double doc = dx * Math.cos(goc) + dz * Math.sin(goc), ngang = Math.abs(dx * Math.sin(goc) - dz * Math.cos(goc));
		return (haiDau || doc > -0.5) && Math.abs(doc) < DAI && ngang < rong + 0.3;
	}

	static boolean voKhoa(double gocXich, double gocKhoa, double rong, boolean haiDau) {
		return trungXich(Math.cos(gocKhoa) * XA_KHOA, Math.sin(gocKhoa) * XA_KHOA, gocXich, rong + NUA_KHOA - 0.3, haiDau);
	}

	/** Bán kính vòng gông ở tick sau: khép từ từ về mức của số khoá đã vỡ, không bao giờ giật. */
	static double khep(double gong, int vo) {
		return Math.max(GONG - KHEP * vo, gong - TOC_KHEP);
	}

	/** Chỗ đứng bị luật ngục đốt: ngoài vòng gông khi đã vỡ 1 khoá, sát chân nó khi đã vỡ 5. Xa quá tầm xích thì ở ngoài ngục, không tính. */
	static boolean chay(double xa, double gong, int vo) {
		return vo >= 1 && xa > gong + 0.3 && xa < DAI || vo >= 5 && xa < CHAN - 0.2;
	}

	static boolean haiDau(int vo) {
		return vo >= 3;
	}

	/** Câu nhắc đầu mỗi cú quất; vừa qua mốc có luật mới thì nói luật ấy. */
	static String loi(int truoc, int vo) {
		String dau = "Khoá vỡ " + vo + "/" + SO_KHOA + ". ";
		if (truoc < 5 && vo >= 5) return dau + "Luật mới: đứng sát chân nó cũng cháy";
		if (truoc < 3 && vo >= 3) return dau + "Luật mới: xích quất cả hai đầu";
		if (truoc < 1 && vo >= 1) return dau + "Luật mới: vòng gông khép dần, đừng ra ngoài";
		return dau + "Đứng trước ổ khoá sáng, xích đổi màu thì bước ngang";
	}

	/** Vì sao đang cháy và phải đi hướng nào. */
	static String loiChay(double xa) {
		return xa < CHAN ? "Sát chân nó đang cháy: lùi ra khỏi vòng nhỏ!" : "Ngoài vòng gông đang cháy: vào bên trong vòng sáng!";
	}

	/** Cú xích cuối né ở đâu; chưa vỡ khoá nào thì không có cửa, chỉ còn khe giữa hai vệt. */
	static String loiCuoi(int vo) {
		return "Khoá còn sót kéo xích về! " + (vo > 0 ? "Đứng trước khoá đã vỡ" : "Đứng vào khe giữa hai vệt đỏ");
	}

	// ---------- Một lượt chiêu ----------
	private static final class Dang implements Chieu.Dien {
		private final Tran t;
		private final LuotChieu l;
		private final double rong;
		private final int nhip, bao, nhat;
		private final double goc0;
		private final boolean[] vo = new boolean[SO_KHOA];
		private final Entity[] than = new Entity[SO_KHOA], den = new Entity[SO_KHOA];
		private final List<Entity> vet = new ArrayList<>();
		private Vec3 c = Vec3.ZERO;
		private double gong = GONG, goc;
		private int soVo, voTruoc, ketTu = -1, chayTu = -1, chanTu = -1;

		Dang(Tran t, LuotChieu l) {
			this.t = t;
			this.l = l;
			rong = l.p.so("rong");
			nhip = l.p.nguyen("nhip");
			bao = Mau.bao(t, l.bao);
			nhat = soNhat(bao, l.p.nguyen("nhat"), nhip);
			goc0 = t.rnd.nextDouble() * Math.PI * 2;
		}

		@Override
		public boolean tick(int i) {
			if (i == 0) moDau();
			if (ketTu < 0 || soVo < SO_KHOA) t.batTu = Math.max(t.batTu, 2); // giữ từng chút một: chiêu bị cắt là tự hết
			veSan(i);
			if (i < bao) {
				dungKhoa(i);
				return true;
			}
			if (ketTu >= 0) return ket(i - ketTu);
			int k = (i - bao) / nhip, j = (i - bao) % nhip;
			quat(k, j);
			if (!conTran()) return false;
			luatNguc(i);
			if (j == nhip - 1 && (soVo == SO_KHOA || k + 1 >= nhat)) ketTu = i + 1;
			return conTran();
		}

		private boolean conTran() {
			return !t.xong && t.boss != null;
		}

		/** Nó về giữa sân nếu đứng được, để vòng khoá không cắm vào vách. */
		private void moDau() {
			c = Mau.nen(t, t.boss.position());
			Vec3 giua = Mau.nen(t, t.nha);
			if (giua.distanceTo(c) > 2 && Ve.dungDuoc(t.w, giua) && t.trong(giua)) {
				t.dich(giua);
				c = giua;
			}
			Ve.am(t.w, c, SoundEvents.BELL_BLOCK, 3, 0.5);
			for (ServerPlayer p : t.gan) nhac(p, "Bảy khoá còn sáng thì nó bất hoại. Dụ xích của nó đập vỡ khoá!");
		}

		private void dungKhoa(int i) {
			if (i % 3 != 0 || i / 3 >= SO_KHOA) return;
			int n = i / 3;
			Vec3 o = cho(gocKhoa(goc0, n), XA_KHOA);
			than[n] = t.vatBao(Ve.khoi(t.w, "crying_obsidian", o, 1.4), TOI_DA + 40);
			den[n] = t.vatBao(Ve.khoi(t.w, "soul_lantern", o.add(0, 1.4, 0), 1.6), TOI_DA + 40);
			Ve.am(t.w, o, SoundEvents.IRON_DOOR_CLOSE, 1.6, 0.6 + 0.08 * n);
			Ve.hat(t.w, ParticleTypes.SOUL_FIRE_FLAME, o.add(0, 1.6, 0), 10, 0.3, 0.03);
		}

		private Vec3 cho(double goc, double xa) {
			return Mau.nen(t, c.add(Math.cos(goc) * xa, 0, Math.sin(goc) * xa));
		}

		private void veSan(int i) {
			if (i % 6 == 0) {
				Ve.vong(t.w, Ve.bui(l.rgb, soVo > 0 ? 2 : 1.1), c, gong);
				if (soVo >= 5) Ve.vong(t.w, Ve.bui(DA_KHOA, 1.6), c, CHAN);
			}
			if (i % 10 != 0) return;
			for (int n = 0; n < SO_KHOA; n++) {
				if (than[n] == null) continue;
				Vec3 o = than[n].position().add(0, 2.4, 0);
				if (vo[n]) Ve.hat(t.w, Ve.bui(CUA_MO, 1.3), o.add(0, -1.6, 0), 4, 0.5, 0);
				else Ve.duong(t.w, ParticleTypes.SOUL_FIRE_FLAME, o, t.bung(), 2); // sợi nối khoá với nó: còn sợi là còn bất hoại
			}
		}

		// ---------- Quất xích ----------
		private void quat(int k, int j) {
			int mo = nhip - KHOA_HUONG;
			if (j == 0) {
				ServerPlayer p = nham(k);
				for (ServerPlayer q : t.gan) nhac(q, loi(voTruoc, soVo));
				voTruoc = soVo;
				if (p != null) ngam(p);
				keVet(DANG_NHAM, nhip);
				Ve.am(t.w, c, SoundEvents.ARMOR_EQUIP_CHAIN, 2, 0.5);
			}
			if (j < mo) {
				ServerPlayer p = nham(k);
				if (p != null) {
					ngam(p);
					if (j % 4 == 0) Ve.vong(t.w, Ve.bui(DANG_NHAM, 1.3), p.position(), 0.9); // đi đông: ai có vòng dưới chân là người đang bị nhắm
				}
				doiVet();
				if (j % 5 == 0) Ve.am(t.w, c, SoundEvents.ARMOR_EQUIP_CHAIN, 1.6, 0.6 + 0.6 * j / mo);
			} else if (j == mo) {
				boVet();
				keVet(DA_KHOA, KHOA_HUONG + 1);
				Ve.am(t.w, c, SoundEvents.ANVIL_LAND, 1.4, 1.5);
			}
			Vec3 h = huong();
			t.nhinVe(c.add(h.scale(5)));
			if (j % 4 == 0) Ve.duong(t.w, Ve.bui(j < mo ? DANG_NHAM : DA_KHOA, 1.4), haiDau(soVo) ? c.add(h.scale(-DAI)) : c, c.add(h.scale(DAI)), 1.5);
			if (j == nhip - 1) quatXuong(h);
		}

		private void quatXuong(Vec3 h) {
			boVet();
			boolean hai = haiDau(soVo);
			t.vungTay();
			t.tqVung();
			Ve.am(t.w, c, SoundEvents.IRON_GOLEM_DAMAGE, 2, 0.6);
			Ve.duong(t.w, ParticleTypes.CRIT, (hai ? c.add(h.scale(-DAI)) : c).add(0, 0.8, 0), c.add(h.scale(DAI)).add(0, 0.8, 0), 0.7);
			for (int n = 0; n < SO_KHOA; n++) if (!vo[n] && voKhoa(goc, gocKhoa(goc0, n), rong, hai)) pha(n);
			for (ServerPlayer p : List.copyOf(t.gan)) {
				if (!conTran()) return;
				if (t.trongTran(p) && gan(p) && trungXich(p.getX() - c.x, p.getZ() - c.z, goc, rong, hai)) l.trung(t, p, 0.75);
			}
		}

		private void pha(int n) {
			vo[n] = true;
			soVo++;
			if (den[n] != null) t.boVat(den[n]);
			if (than[n] == null) return;
			Vec3 o = than[n].position().add(0, 1, 0);
			Ve.vo(t.w, o, Blocks.IRON_BARS, 3, 0.5);
			Ve.am(t.w, o, SoundEvents.NOTE_BLOCK_BELL, 2, 0.7 + 0.12 * soVo); // mỗi khoá vỡ cao hơn một nấc: nghe là biết gần xong
			Ve.hat(t.w, ParticleTypes.SOUL, o, 20, 0.5, 0.06);
			Ve.duong(t.w, l.he.hat(), o, t.bung(), 0.8);
		}

		private @Nullable ServerPlayer nham(int k) {
			int so = t.gan.size();
			for (int x = 0; x < so; x++) {
				ServerPlayer p = t.gan.get((k + x) % so);
				if (t.trongTran(p)) return p;
			}
			return null;
		}

		private void ngam(ServerPlayer p) {
			double dx = p.getX() - c.x, dz = p.getZ() - c.z;
			if (dx * dx + dz * dz > 0.04) goc = Math.atan2(dz, dx);
		}

		private Vec3 huong() {
			return new Vec3(Math.cos(goc), 0, Math.sin(goc));
		}

		private void keVet(int rgb, int song) {
			boolean hai = haiDau(soVo);
			vet.add(t.vatBao(Ve.dai(t.w, hai ? c.add(huong().scale(-DAI)) : c, Ve.yaw(huong()), hai ? DAI * 2 : DAI, rong * 2, rgb), song));
		}

		private void doiVet() {
			Vec3 a = haiDau(soVo) ? c.add(huong().scale(-DAI)) : c;
			for (Entity e : vet) {
				e.setPos(a.x, a.y + 0.1, a.z);
				e.setYRot((float) Mth.wrapDegrees(Ve.yaw(huong()) + 180));
			}
		}

		private void boVet() {
			vet.forEach(t::boVat);
			vet.clear();
		}

		// ---------- Luật ngục ----------
		private void luatNguc(int i) {
			gong = khep(gong, soVo);
			if (soVo == 0) return;
			if (chayTu < 0) chayTu = i + 30;
			if (chanTu < 0 && soVo >= 5) chanTu = i + 30;
			if (i < chayTu || (i - chayTu) % 20 != 0) return;
			int vo = chanTu >= 0 && i < chanTu ? 4 : soVo; // luật sát chân vừa thả thì cho 30 tick để bước ra
			for (ServerPlayer p : List.copyOf(t.gan)) {
				if (!conTran()) return;
				double xa = Math.hypot(p.getX() - c.x, p.getZ() - c.z);
				if (!t.trongTran(p) || !gan(p) || !chay(xa, gong, vo)) continue;
				Ve.hat(t.w, ParticleTypes.SOUL_FIRE_FLAME, p.position().add(0, 0.3, 0), 14, 0.3, 0.02);
				nhac(p, loiChay(xa));
				l.trung(t, p, 0.2);
			}
		}

		private boolean gan(ServerPlayer p) {
			return Math.abs(p.getY() - c.y) < 5;
		}

		// ---------- Kết ----------
		private boolean ket(int k) {
			if (soVo == SO_KHOA) {
				if (k == 0) {
					Ve.vo(t.w, c, Blocks.IRON_BARS, 3, 0.4);
					for (int n = 0; n < SO_KHOA; n++) Ve.duong(t.w, ParticleTypes.SOUL_FIRE_FLAME, cho(gocKhoa(goc0, n), XA_KHOA).add(0, 1, 0), t.bung(), 1);
				}
				if (k < 16) return true;
				don();
				t.choang(110, "Bảy khoá vỡ sạch! Cổ Ngục Vương khuỵu xuống, xông vào!");
				return false;
			}
			if (k == 0) {
				for (ServerPlayer p : t.gan) nhac(p, loiCuoi(soVo));
				for (int n = 0; n < SO_KHOA; n++) if (!vo[n]) vet.add(t.vatBao(Ve.dai(t.w, c, Ve.yaw(new Vec3(Math.cos(gocKhoa(goc0, n)), 0, Math.sin(gocKhoa(goc0, n)))), DAI, rong * 2, DA_KHOA), CUOI + 1));
			}
			if (k < CUOI) {
				if (k % 5 == 0) Ve.am(t.w, c, SoundEvents.NOTE_BLOCK_BIT, 1.4, 0.6 + 1.1 * k / CUOI);
				return true;
			}
			boVet();
			t.vungTay();
			t.tqVung();
			Ve.am(t.w, c, l.he.tieng(), 2, 0.6);
			for (int n = 0; n < SO_KHOA; n++) if (!vo[n]) Ve.duong(t.w, ParticleTypes.CRIT, cho(gocKhoa(goc0, n), DAI).add(0, 0.8, 0), c.add(0, 0.8, 0), 0.8);
			for (ServerPlayer p : List.copyOf(t.gan)) {
				if (!conTran()) return false;
				if (t.trongTran(p) && gan(p) && trungCuoi(p.getX() - c.x, p.getZ() - c.z, goc0, vo, rong)) l.trung(t, p, 1.2);
			}
			int da = soVo;
			don();
			if (da >= 4 && conTran()) t.choang(50, "Quá nửa số khoá đã vỡ, nó khựng lại lấy hơi!");
			return false;
		}

		private void don() {
			boVet();
			for (int n = 0; n < SO_KHOA; n++) {
				if (than[n] != null) t.boVat(than[n]);
				if (den[n] != null) t.boVat(den[n]);
				than[n] = den[n] = null;
			}
		}

		@Override
		public void dut() {
			don();
		}
	}

	/** Cú cuối: chỉ những khoá chưa vỡ kéo xích. */
	static boolean trungCuoi(double dx, double dz, double goc0, boolean[] vo, double rong) {
		for (int n = 0; n < SO_KHOA; n++) if (!vo[n] && trungXich(dx, dz, gocKhoa(goc0, n), rong, false)) return true;
		return false;
	}

	private static void nhac(ServerPlayer p, String chu) {
		p.sendOverlayMessage(Component.literal(chu).withStyle(ChatFormatting.BOLD, ChatFormatting.LIGHT_PURPLE));
	}
}
