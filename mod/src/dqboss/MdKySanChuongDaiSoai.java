package dqboss;

import dq2nen.Chu;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Soái Ấn, chiêu ký tên của Đại Soái Hắc Kỳ. Suốt chiêu hắn không đau vì ai, trừ người đang giữ soái ấn. Ấn đeo trên một phó tướng, hạ phó tướng ấy thì rơi.
 * Giữ ấn càng lâu nhát chém càng nặng, và quân đoàn dồn vào càng dữ: vòng dưới chân, rồi giáo phóng từ từng phó tướng còn sống, rồi cả vòng vây chỉ hở một cửa.
 * Ngồi xuống là ném ấn theo hướng nhìn: đồng đội bắt được thì cơn dồn đếm lại từ đầu; một mình thì ném đi, thoát ra rồi nhặt lại.
 * Lật kèo: chém đủ thì ấn rực. Vứt ấn rực xuống đất, đại soái cúi xuống đoạt lại; đánh đúng lúc tay hắn chạm ấn thì hắn quỳ, đánh hụt thì hắn quật cả vòng.
 */
final class MdKySanChuongDaiSoai implements MoDun {
	/** Hình của một loạt khoá chỗ trước lúc nổ bấy nhiêu tick; loạt cuối không muộn hơn HET_LOAT. */
	static final int KHOA = 26, HET_LOAT = 216;
	/** Giữ liền tay bấy nhiêu tick thì lên một nấc nóng. */
	static final int NAC = 40, NONG_NHAT = 2;
	/** Vây: SO_VAY chỗ chia đều quanh người giữ ấn, bỏ trống một. */
	static final int SO_VAY = 8;
	static final double XA_VAY = 4.6, R_VAY = 1.6, NUA_GIAO = 0.7, DAI_GIAO = 9, THAN = 0.25;
	/** Đại soái bước tới ấn, rồi cúi CUI tick; chỉ MO tick cuối tay mới chạm ấn. PHAT: đánh sớm thì hụt đà bấy nhiêu tick. */
	static final int BUOC = 20, CUI = 32, MO = 15, PHAT = 16;
	static final double R_DOAT = 4.5;
	static final int BAY = 8, KET = 10;
	private static final double XA_TUONG = 7, NEM = 6, NHAT = 1.3, BAT = 1.7;
	/** Vừa ném thì chính người ấy chưa nhặt lại được ngay. */
	private static final int CHO_NHAT = 16, NHAT_SAU = 4, SONG = 400;
	private static final int SANG = 0xFFD54F, DO = 0xE53935;

	private enum An { TUONG, DAT, BAY, CAM, MAT }

	@Override
	public Chieu.Dien dung(Tran t, LuotChieu l) {
		return new Luot(t, l);
	}

	// ---------- Phần tính ----------
	static int soLoat(int bao, int nhip) {
		return Math.max(1, (HET_LOAT - bao) / nhip + 1);
	}

	static int lucNo(int k, int bao, int nhip) {
		return bao + k * nhip;
	}

	/** Dài nhất có thể: ấn rực còn trên tay lúc loạt cuối vừa nổ, hoặc đang bay. */
	static int daiNhat(int bao, int nhip) {
		return lucNo(soLoat(bao, nhip) - 1, bao, nhip) + BAY + BUOC + CUI;
	}

	static int nong(int giu) {
		return Math.clamp(giu / NAC, 0, NONG_NHAT);
	}

	/** Sức một nhát của người giữ ấn: nhat là 1 khi đủ lực; mỗi nấc nóng thêm một nửa. */
	static double suc(double nhat, int nong) {
		return nhat * (1 + 0.5 * nong);
	}

	/** Một mình thì hai phó tướng, có đồng đội thì theo tham số. */
	static int soTuong(int so, int nguoi) {
		return nguoi <= 1 ? 2 : so;
	}

	static double mauTuong(double mau, int nguoi) {
		return mau * (1 + 0.5 * Math.max(0, nguoi - 1));
	}

	static double gocVay(double goc0, int i) {
		return goc0 + Math.PI * 2 * i / SO_VAY;
	}

	/**
	 * Người lệch (dx, dz) so với chỗ khoá có trúng loạt này không. r: vòng dưới chân; giao: hướng các đường giáo đi qua chỗ khoá (radian);
	 * nấc 2 thêm vòng vây, cửa hở ở chỗ thứ cua. Nhiều hình chồng nhau vẫn là một lần trúng.
	 */
	static boolean trung(double dx, double dz, int nong, double r, double[] giao, double goc0, int cua) {
		double xa = Math.hypot(dx, dz);
		if (xa < r + THAN) return true;
		if (xa < DAI_GIAO) for (double g : giao) if (Math.abs(dx * Math.sin(g) - dz * Math.cos(g)) < NUA_GIAO + THAN) return true;
		if (nong >= NONG_NHAT) for (int i = 0; i < SO_VAY; i++) {
			if (i != cua && Math.hypot(dx - Math.cos(gocVay(goc0, i)) * XA_VAY, dz - Math.sin(gocVay(goc0, i)) * XA_VAY) < R_VAY + THAN) return true;
		}
		return false;
	}

	/** j: tick kể từ lúc đại soái bắt đầu cúi. -1 còn sớm, 0 tay đang chạm ấn, 1 đã muộn. */
	static int xetBay(int j) {
		return j < CUI - MO ? -1 : j < CUI ? 0 : 1;
	}

	// ---------- Phần diễn ----------
	private static final class Tuong {
		final @Nullable Mob m;
		Vec3 cho;
		@Nullable Entity giao;

		Tuong(@Nullable Mob m, Vec3 cho) {
			this.m = m;
			this.cho = cho;
		}
	}

	private record Nhat(ServerPlayer p, double luc) {}

	private static final class Luot implements Chieu.Dien {
		private final Tran t;
		private final LuotChieu l;
		private final int bao, nhip, soLoat;
		private final double r, can, mauBoss;
		private final List<Tuong> tuong = new ArrayList<>();
		private final List<Entity> vet = new ArrayList<>();
		private final List<Nhat> nhat = new ArrayList<>();
		private final Map<UUID, Integer> thay = new HashMap<>(), hut = new HashMap<>();
		private Vec3 cho = Vec3.ZERO, choTot = Vec3.ZERO, tu = Vec3.ZERO, tam = Vec3.ZERO;
		private An an = An.TUONG;
		private @Nullable Entity hinh, khung;
		private @Nullable UUID ai, nem;
		private boolean ruc, ngoi, het;
		private int nay, lucDoi, giu, k, nongLoat, cua, nhuTu = -1, cuiTu = -1, im;
		private double goc0, tich;

		Luot(Tran t, LuotChieu l) {
			this.t = t;
			this.l = l;
			bao = Mau.bao(t, l.bao);
			nhip = l.p.nguyen("nhip");
			soLoat = soLoat(bao, nhip);
			r = l.p.so("ban_kinh");
			can = l.p.so("can");
			mauBoss = l.p.so("mau_boss");
		}

		@Override
		public boolean tick(int i) {
			nay = i;
			if (het || !MdKySanChuongChuongCuoi.conTran(t)) return false;
			if (i == 0) moDau();
			for (ServerPlayer p : t.gan) thay.putIfAbsent(p.getUUID(), i);
			t.batTu = Math.max(t.batTu, 2); // giữ từng chút một: chiêu bị cắt là tự hết
			if (khung != null) khung.setPos(t.boss.getX(), t.boss.getY(), t.boss.getZ());
			theoTuong();
			theoAn();
			if (xuLyNhat()) return false;
			veAn();
			if (nhuTu >= 0) return nhu(i);
			if (ruc && an == An.DAT) {
				batDauNhu();
				return true;
			}
			if (k < soLoat) loat(i);
			else if (ruc && an == An.CAM) roi(giuAn()); // hết giờ mà ấn rực còn trên tay: ấn tự tuột, vẫn được một lần nhử
			else if (an != An.BAY && i >= lucNo(soLoat - 1, bao, nhip) + KET) {
				noi("Soái ấn bay về tay hắn. Lần sau chém nhiều hơn nữa!", ChatFormatting.GRAY);
				don();
				return false;
			}
			if (!MdKySanChuongChuongCuoi.conTran(t)) return false;
			chiViec();
			return true;
		}

		private void moDau() {
			int n = soTuong(l.p.nguyen("tuong"), t.gan.size());
			double g = t.rnd.nextDouble() * 360, mau = mauTuong(l.p.so("mau"), t.gan.size());
			for (int i = 0; i < n; i++) {
				Vec3 o = choTuong(g + 360.0 * i / n);
				boolean deo = i == 0;
				tuong.add(new Tuong(t.goi(EntityTypes.VINDICATOR, deo ? "Phó Tướng Mang Ấn" : "Phó Tướng", o, mau, 0, SONG, false, m -> {
					m.setNoAi(true);
					BoChieu.cam(m, EquipmentSlot.HEAD, Items.NETHERITE_HELMET);
					BoChieu.cam(m, EquipmentSlot.MAINHAND, Items.TRIDENT);
					Tran.dat(m, net.minecraft.world.entity.ai.attributes.Attributes.SCALE, deo ? 1.35 : 1.1);
					m.setCustomNameVisible(true);
					if (deo) m.setGlowingTag(true);
				}, null), o));
			}
			cho = choTot = tuong.getFirst().cho;
			hinh = Ve.mon(t.w, "heavy_core", cho.add(0, 3, 0), 0, 1.1);
			hinh.setGlowingTag(true); // viền sáng: ở đâu trên sân cũng biết ấn đang nằm chỗ nào
			t.vatBao(hinh, SONG);
			khung = VatCham.dat(t, t.boss.position(), t.boss.getBbWidth() + 0.7, t.boss.getBbHeight() + 0.3, SONG, (p, luc, bam) -> {
				if (!het && nhat.size() < 20) nhat.add(new Nhat(p, bam ? VatCham.nhat(0) : VatCham.nhat(luc)));
			});
			Ve.am(t.w, t.boss.position(), SoundEvents.RAID_HORN, 3, 0.7);
			im = 14;
		}

		private Vec3 choTuong(double g) {
			Vec3 c = Mau.nen(t, t.boss.position());
			for (int n = 0; n < 10; n++) {
				Vec3 o = Mau.nen(t, c.add(Mau.xoayNgang(new Vec3(n < 6 ? XA_TUONG : XA_TUONG * 0.6, 0, 0), g + (n % 2 == 0 ? 1 : -1) * (n + 1) / 2 * 18)));
				if (Math.abs(o.y - c.y) < 3 && Ve.dungDuoc(t.w, o)) return o;
			}
			return c;
		}

		private void theoTuong() {
			for (Tuong x : tuong) {
				if (song(x)) {
					x.cho = x.m.position();
					if (nay % 10 == 0) quay(x);
				} else if (x.giao != null) { // phó tướng ngã giữa chừng thì đường giáo của hắn tắt theo
					t.boVat(x.giao);
					x.giao = null;
				}
			}
			if (an == An.TUONG && !song(tuong.getFirst())) {
				noi("Soái ấn rơi rồi! Ai giữ ấn mới chém được đại soái", ChatFormatting.GOLD);
				Ve.am(t.w, tuong.getFirst().cho, SoundEvents.ANVIL_LAND, 2, 0.8);
				datXuong(tuong.getFirst().cho);
			}
		}

		private void quay(Tuong x) {
			float y = Ve.yaw((an == An.TUONG ? t.boss.position() : cho).subtract(x.cho));
			x.m.setYRot(y);
			x.m.setYBodyRot(y);
			x.m.setYHeadRot(y);
		}

		private boolean song(Tuong x) {
			return x.m != null && x.m.isAlive() && t.linh.containsKey(x.m.getUUID());
		}

		// ---------- Soái ấn ----------
		private @Nullable ServerPlayer giuAn() {
			if (ai != null) for (ServerPlayer p : t.gan) if (ai.equals(p.getUUID()) && t.trongTran(p)) return p;
			return null;
		}

		private void theoAn() {
			switch (an) {
				case TUONG -> cho = tuong.getFirst().cho;
				case DAT -> {
					if (nhuTu < 0 && !ruc && nay - lucDoi >= NHAT_SAU) nhatAn(NHAT);
				}
				case BAY -> {
					double q = Math.min(1, (nay - lucDoi) / (double) BAY);
					cho = tu.lerp(choTot, q);
					if (nhatAn(BAT)) return;
					if (q >= 1) datXuong(choTot);
				}
				case CAM -> {
					ServerPlayer p = giuAn();
					if (p == null) { // chết, gục, thoát hay rời sân: ấn nằm lại chỗ đứng được cuối cùng của họ
						roi(null);
						return;
					}
					giu++;
					cho = p.position();
					if (p.onGround() && Ve.dungDuoc(t.w, cho)) choTot = cho;
					boolean gio = p.isShiftKeyDown();
					if (gio && !ngoi) nemAn(p);
					ngoi = gio;
				}
				default -> {}
			}
		}

		/** Người gần ấn nhất trong tầm thì cầm; người vừa ném phải đợi một nhịp. */
		private boolean nhatAn(double tamNhat) {
			ServerPlayer chon = null;
			double gan = tamNhat;
			for (ServerPlayer p : t.gan) {
				double xa = Math.hypot(p.getX() - cho.x, p.getZ() - cho.z);
				if (xa > gan || Math.abs(p.getY() - cho.y) > 2.5 || !t.trongTran(p) || p.getUUID().equals(nem) && nay - lucDoi < CHO_NHAT) continue;
				gan = xa;
				chon = p;
			}
			if (chon == null) return false;
			an = An.CAM;
			ai = chon.getUUID();
			nem = null;
			giu = 0;
			ngoi = true; // đang ngồi sẵn lúc nhặt thì phải đứng lên rồi ngồi lại mới tính là ném
			if (Ve.dungDuoc(t.w, chon.position())) choTot = chon.position();
			Ve.am(t.w, chon.position(), SoundEvents.ITEM_PICKUP, 2, 0.6);
			Ve.hat(t.w, ParticleTypes.END_ROD, chon.position().add(0, 1, 0), 14, 0.4, 0.06);
			noi(chon.getName().getString() + " đang giữ soái ấn, quân đoàn dồn vào đó!", ChatFormatting.YELLOW);
			Chu.nhanh(chon, "Ấn trong tay bạn: chém đại soái! Ngồi xuống để ném ấn đi", ChatFormatting.GREEN);
			return true;
		}

		/** Ném theo hướng nhìn, dừng trước vách, mép vực hay dung nham nên ấn luôn nằm chỗ tới được. */
		private void nemAn(ServerPlayer p) {
			Vec3 h = Vec3.directionFromRotation(0, p.getYRot()), a = choTot;
			for (double x = 0.5; x <= NEM; x += 0.5) {
				Vec3 o = Ve.tren(t.w, new Vec3(choTot.x + h.x * x, a.y, choTot.z + h.z * x));
				if (Math.abs(o.y - a.y) > 1.2 || !Ve.dungDuoc(t.w, o) || Math.hypot(o.x - t.nha.x, o.z - t.nha.z) > t.banKinh()) break;
				a = o;
			}
			tu = p.position();
			choTot = a;
			doi(An.BAY, p);
			Ve.am(t.w, tu, SoundEvents.TRIDENT_THROW.value(), 1.4, 0.7);
		}

		private void roi(@Nullable ServerPlayer p) {
			doi(An.DAT, p);
			cho = choTot;
			noi(ruc ? "Ấn rực tuột khỏi tay!" : "Soái ấn rơi xuống đất, nhặt lấy!", ChatFormatting.YELLOW);
		}

		private void doi(An moi, @Nullable ServerPlayer p) {
			an = moi;
			nem = p == null ? null : p.getUUID();
			ai = null;
			giu = 0;
			lucDoi = nay;
		}

		private void datXuong(Vec3 o) {
			an = An.DAT;
			ai = null;
			cho = choTot = Ve.dungDuoc(t.w, o) ? o : Mau.nen(t, t.boss.position());
			if (nem == null) lucDoi = nay;
			Ve.am(t.w, cho, SoundEvents.ANVIL_LAND, 1, 1.5);
		}

		private void veAn() {
			double cao = switch (an) {
				case TUONG -> 3.1;
				case CAM -> 2.4;
				case BAY -> 1 + 1.6 * Math.sin(Math.PI * Math.min(1, (nay - lucDoi) / (double) BAY));
				default -> 0.5;
			};
			if (hinh != null) {
				hinh.setPos(cho.x, cho.y + cao, cho.z);
				hinh.setYRot(nay * 6 % 360);
			}
			if (nay % 5 != 0) return;
			int mau = ruc ? SANG : l.rgb;
			if (an == An.DAT || ruc) Ve.duong(t.w, Ve.bui(mau, 1.6), cho.add(0, cao + 0.6, 0), cho.add(0, cao + 5, 0), 0.7);
			if (an == An.DAT && nhuTu < 0) Ve.vong(t.w, Ve.bui(SANG, 1.4), cho, NHAT);
			if (an == An.CAM) for (Tuong x : tuong) if (song(x)) Ve.duong(t.w, Ve.bui(DO, 0.9), x.cho.add(0, 1.6, 0), cho.add(0, 1.2, 0), 1.2); // mọi mắt lính đổ về người giữ ấn
		}

		// ---------- Chém đại soái ----------
		/** Nhát chém tới từ sự kiện, gom lại rồi xử ở nhịp chiêu. Trả true khi chiêu kết thúc vì cú nhử thành công. */
		private boolean xuLyNhat() {
			for (Nhat x : List.copyOf(nhat)) {
				ServerPlayer p = x.p;
				if (!t.trongTran(p)) continue;
				if (nhuTu >= 0) {
					if (danhBay(p)) return true;
				} else if (an == An.CAM && p.getUUID().equals(ai)) {
					double suc = suc(x.luc, nong(giu));
					tich += suc;
					MdKySanChuongChuongCuoi.matMau(t, mauBoss * suc, p);
					Ve.hat(t.w, ParticleTypes.CRIT, t.bung(), (int) (8 + 10 * suc), 0.5, 0.25);
					Ve.am(t.w, t.boss.position(), SoundEvents.PLAYER_ATTACK_CRIT, 1.4, 0.8 + 0.2 * nong(giu));
					if (!ruc && tich >= can - 1e-6) {
						ruc = true;
						im = nay + 30;
						Ve.am(t.w, cho, SoundEvents.BEACON_ACTIVATE, 2, 1.4);
						noi("Ấn rực lên rồi! Ném nó xuống đất, hắn sẽ cúi xuống đoạt lại", ChatFormatting.GOLD);
					}
				} else {
					Ve.am(t.w, t.boss.position(), SoundEvents.SHIELD_BLOCK, 1, 0.6);
					Chu.nhanh(p, an == An.TUONG ? "Chưa có ấn thì chém không vào. Hạ phó tướng mang ấn trước!" : "Chỉ người giữ soái ấn mới làm hắn đau!", ChatFormatting.GRAY);
				}
			}
			nhat.clear();
			return false;
		}

		// ---------- Quân đoàn dồn ----------
		private void loat(int i) {
			int no = lucNo(k, bao, nhip), con = no - i;
			if (con == KHOA) khoa();
			if (con < KHOA && con >= KHOA - 3 && nongLoat >= NONG_NHAT) vay(KHOA - con - 1);
			if (con > 0 && con <= KHOA) {
				if (con % 5 == 0) Ve.vong(t.w, Ve.bui(DO, 1.5), tam, r * con / KHOA + 0.2);
				if (con % 5 == 0) Ve.am(t.w, tam, SoundEvents.NOTE_BLOCK_BASEDRUM, 1.6, 1.7 - 1.1 * con / KHOA);
			}
			if (con > 0) return;
			no(i);
			k++;
		}

		private void khoa() {
			ServerPlayer p = an == An.CAM ? giuAn() : null;
			tam = Mau.nen(t, p != null ? p.position() : an == An.TUONG && t.muc != null ? t.muc.position() : cho);
			nongLoat = p == null ? 0 : nong(giu);
			goc0 = t.rnd.nextDouble() * Math.PI * 2;
			cua = t.rnd.nextInt(SO_VAY);
			dia(tam, r, l.rgb, KHOA + 1);
			if (nongLoat >= 1) for (Tuong x : tuong) {
				if (!song(x)) continue;
				Vec3 h = Mau.huong(x.cho, tam);
				x.giao = t.vatBao(Ve.dai(t.w, tam.subtract(h.scale(DAI_GIAO)).add(0, 0.05, 0), Ve.yaw(h), DAI_GIAO * 2, NUA_GIAO * 2, DO), KHOA + 1);
			}
			if (nongLoat >= NONG_NHAT && p != null) {
				im = nay + KHOA;
				Chu.nhanh(p, "Bị vây! Lách sát vòng giữa, hoặc thoát qua cửa hở", ChatFormatting.RED);
			}
		}

		/** Vòng vây dựng rải ba tick cho nhẹ; cửa hở có cột sáng xanh. */
		private void vay(int dot) {
			for (int n = dot * 3; n < Math.min(SO_VAY, dot * 3 + 3); n++) {
				Vec3 o = Mau.nen(t, tam.add(Math.cos(gocVay(goc0, n)) * XA_VAY, 0, Math.sin(gocVay(goc0, n)) * XA_VAY));
				if (n == cua) Ve.duong(t.w, ParticleTypes.HAPPY_VILLAGER, o.add(0, 0.3, 0), o.add(0, 3, 0), 0.3);
				else dia(o, R_VAY, DO, KHOA - dot);
			}
		}

		/** Đĩa màu như Ve.tranPhap nhưng giữ lại vật để gỡ được khi chiêu bị cắt. */
		private void dia(Vec3 o, double rong, int rgb, int song) {
			double canh = rong * 1.55;
			for (int n = 0; n < 2; n++) {
				Vec3 h = Vec3.directionFromRotation(0, 45 * n);
				vet.add(t.vatBao(Ve.dai(t.w, o.subtract(h.scale(canh / 2)).add(0, 0.015 * n, 0), 45 * n, canh, canh, rgb), song));
			}
		}

		private void no(int i) {
			List<Double> g = new ArrayList<>();
			for (Tuong x : tuong) if (x.giao != null) {
				Vec3 h = Mau.huong(x.cho, tam);
				g.add(Math.atan2(h.z, h.x));
				Ve.duong(t.w, ParticleTypes.CRIT, tam.subtract(h.scale(DAI_GIAO)).add(0, 0.8, 0), tam.add(h.scale(DAI_GIAO)).add(0, 0.8, 0), 0.8);
			}
			double[] giao = g.stream().mapToDouble(Double::doubleValue).toArray();
			boVet();
			t.vungTay();
			t.tqVung();
			Ve.am(t.w, tam, l.he.tieng(), 1.4, 0.8);
			Ve.am(t.w, tam, SoundEvents.TRIDENT_HIT_GROUND, 2, 0.7);
			Ve.hat(t.w, l.he.hat(), tam.add(0, 0.5, 0), 26, r * 0.45, 0.4, r * 0.45, 0.05);
			if (nongLoat >= NONG_NHAT) for (int n = 0; n < SO_VAY; n++) if (n != cua)
				Ve.hat(t.w, ParticleTypes.POOF, tam.add(Math.cos(gocVay(goc0, n)) * XA_VAY, 0.4, Math.sin(gocVay(goc0, n)) * XA_VAY), 6, 0.7, 0.02);
			for (ServerPlayer p : List.copyOf(t.gan)) {
				if (!MdKySanChuongChuongCuoi.conTran(t)) return;
				if (!t.trongTran(p) || Math.abs(p.getY() - tam.y) > 5 || thay.getOrDefault(p.getUUID(), i) > i - KHOA) continue;
				if (trung(p.getX() - tam.x, p.getZ() - tam.z, nongLoat, r, giao, goc0, cua)) l.trung(t, p, k == soLoat - 1 ? 1 : 0.7);
			}
		}

		// ---------- Nhử đại soái ----------
		private void batDauNhu() {
			nhuTu = nay;
			boVet(); // quân đoàn nín thở: cả sân chỉ còn một việc để nhìn
			Ve.am(t.w, t.boss.position(), SoundEvents.RAVAGER_ROAR, 2, 0.7);
			noi("Hắn tới đoạt ấn! Đợi tay hắn CHẠM ấn hãy đánh", ChatFormatting.GOLD);
		}

		private boolean nhu(int i) {
			Vec3 b = t.boss.position();
			t.nhinVe(cho);
			if (cuiTu < 0) {
				double xa = Math.hypot(b.x - cho.x, b.z - cho.z);
				if (xa > 1.8 && i - nhuTu < BUOC) {
					t.luot(new Vec3(cho.x, b.y - 0.2, cho.z), 0.8);
					return true;
				}
				if (xa > 3 || Math.abs(cho.y - b.y) > 2.5) cho = choTot = Mau.nen(t, b); // vướng vách, hay ấn nằm trên cột cao không tới được: hắn vẫy tay, ấn trượt về chân hắn
				cuiTu = i;
				dia(cho, R_DOAT, DO, CUI + 1);
				Ve.am(t.w, cho, SoundEvents.RAVAGER_STUNNED, 1.4, 0.6);
			}
			int j = i - cuiTu;
			t.boss.setXRot(50); // cúi gằm xuống ấn
			if (j == CUI - MO) {
				Ve.am(t.w, cho, SoundEvents.NOTE_BLOCK_BELL, 3, 1.6);
				noi("ĐÁNH!", ChatFormatting.GREEN);
			}
			if (j % 3 == 0) Ve.vong(t.w, Ve.bui(xetBay(j) == 0 ? 0x69F0AE : SANG, 1.8), cho, 0.4 + 2.2 * Math.max(0, CUI - MO - j) / (CUI - MO));
			if (j < CUI) return true;
			doatLai(i);
			return false;
		}

		/** Trả true khi nhát này trúng lúc tay hắn chạm ấn: chiêu kết thúc, hắn quỳ. */
		private boolean danhBay(ServerPlayer p) {
			int x = cuiTu < 0 ? -1 : xetBay(nay - cuiTu);
			if (x < 0) {
				hut.put(p.getUUID(), nay + PHAT);
				Chu.nhanh(p, "Sớm quá! Bạn hụt đà, đợi tay hắn chạm ấn", ChatFormatting.RED);
				return false;
			}
			if (x > 0) return false;
			if (hut.getOrDefault(p.getUUID(), 0) > nay) {
				Chu.nhanh(p, "Bạn còn đang hụt đà vì đánh sớm!", ChatFormatting.RED);
				return false;
			}
			don();
			t.batTu = 0;
			MdKySanChuongChuongCuoi.matMau(t, mauBoss * 5, p);
			Ve.am(t.w, cho, SoundEvents.MACE_SMASH_GROUND_HEAVY, 2.5, 0.8);
			Ve.hat(t.w, ParticleTypes.END_ROD, cho.add(0, 0.6, 0), 40, 0.6, 0.25);
			String loi = p.getName().getString() + " đánh trúng lúc hắn cúi, đại soái quỳ một gối! Xông lên!";
			if (!t.pha(100, loi, null) && !t.dangChoang()) t.choang(100, loi);
			return true;
		}

		private void doatLai(int i) {
			Vec3 c = cho;
			don();
			t.vungTay();
			t.tqVung();
			Ve.am(t.w, c, SoundEvents.MACE_SMASH_GROUND_HEAVY, 3, 0.5);
			for (double x = 1; x <= R_DOAT; x += 1.2) Ve.vong(t.w, l.he.hat(), c.add(0, 0.3, 0), x);
			noi("Chậm tay rồi, hắn đoạt lại soái ấn!", ChatFormatting.RED);
			for (ServerPlayer p : t.trong(c, R_DOAT)) {
				if (!MdKySanChuongChuongCuoi.conTran(t)) return;
				if (thay.getOrDefault(p.getUUID(), i) <= i - CUI) l.trung(t, p, 1.2);
			}
		}

		// ---------- Lời và dọn ----------
		/** Câu chỉ việc cho từng người, nhường chỗ cho tên chiêu và các tin vừa báo. */
		private void chiViec() {
			if (nay < im || nay % 15 != 0) return;
			for (ServerPlayer p : t.gan) {
				boolean cam = p.getUUID().equals(ai);
				String s = switch (an) {
					case TUONG -> "Hạ Phó Tướng Mang Ấn (đang phát sáng) để cướp soái ấn";
					case CAM -> !cam ? "Đứng gần để bắt ấn, hoặc hạ phó tướng cho bớt giáo" : ruc ? "Ngồi xuống để ném ấn rực, nhử hắn cúi xuống"
						: "Chém đại soái! Ấn đầy " + (int) Math.min(99, 100 * tich / can) + " %" + (nong(giu) > 0 ? ", càng giữ càng bị dồn" : "");
					default -> "Nhặt soái ấn!";
				};
				Chu.nhanh(p, s, cam ? nong(giu) == NONG_NHAT ? ChatFormatting.RED : ChatFormatting.GREEN : ChatFormatting.YELLOW);
			}
		}

		private void noi(String s, ChatFormatting mau) {
			im = Math.max(im, nay + 25);
			for (ServerPlayer p : t.gan) Chu.nhanh(p, s, mau);
		}

		private void boVet() {
			vet.forEach(t::boVat);
			vet.clear();
			for (Tuong x : tuong) if (x.giao != null) {
				t.boVat(x.giao);
				x.giao = null;
			}
		}

		private void don() {
			het = true;
			an = An.MAT;
			boVet();
			nhat.clear();
			if (hinh != null) t.boVat(hinh);
			if (khung != null) t.boVat(khung);
			hinh = khung = null;
			for (Tuong x : tuong) if (x.m != null && t.linh.remove(x.m.getUUID()) != null) DqBoss.bien(x.m);
			tuong.clear();
		}

		@Override
		public void dut() {
			don();
		}
	}
}
