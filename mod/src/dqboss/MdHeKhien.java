package dqboss;

import dq2nen.Chu;
import dq2nen.SuatQuai;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * Hộ vệ khiên: vài hộ vệ hiện thành vòng quanh boss, còn đứa nào thì boss chưa ăn đòn. Cách né là phá hết hộ vệ. Chiêu không gây sát thương;
 * gọi xong thì boss rảnh tay ngay, việc canh hộ vệ chạy nền. Hết giờ thì Tran tự cho hộ vệ tan và khiên hết theo.
 */
final class MdHeKhien implements MoDun {
	/** Trần lính của một trận, khớp với Tran.goi. */
	static final int TRAN_LINH = 8;
	/** Hộ vệ đuổi người quá vòng đứng chừng này khối thì bị kéo về. */
	static final double LAC = 5;
	/** Tụt dưới sàn sân quá chừng này khối cũng kéo về. */
	static final double TUT = 8;
	/** Đánh yếu: chỉ để quấy tay người đang phá khiên. */
	private static final double DANH = 2;

	/** Một hộ vệ đang đứng và góc chỗ đứng của nó quanh boss. */
	private record HoVe(Mob m, double goc) {}

	@Override
	public Chieu.Dien dung(Tran t, LuotChieu l) {
		int so = l.p.nguyen("so"), lau = l.p.nguyen("lau");
		int bao = Mau.bao(t, l.bao);
		List<Vec3> cho = new ArrayList<>();
		List<Double> goc = new ArrayList<>();
		return i -> {
			if (i == 0) {
				int n = Math.min(soGoi(so, t.gan.size(), t.khienLinh, t.linh.size()), SuatQuai.con(t.id));
				double dau = t.rnd.nextDouble() * 360, r = vong(t.boss.getBbWidth());
				for (int k = 0; k < n; k++) {
					goc.add(gocThu(k, n, dau));
					cho.add(choDung(t, goc.get(k), r));
					Ve.tranPhap(t, cho.get(k), 1, l.rgb, bao + 1);
				}
				if (n > 0) Ve.am(t.w, t.boss.position(), SoundEvents.EVOKER_PREPARE_SUMMON, 2, 0.8);
			}
			if (cho.isEmpty()) return false; // khiên cũ còn đủ hoặc trận đã kín lính
			if (i < bao) {
				if (i % 4 == 0) for (Vec3 c : cho) Ve.hat(t.w, ParticleTypes.ENCHANTED_HIT, c.add(0, 1, 0), 8, 0.3, 0.7, 0.3, 0.02);
				if (i % 5 == 0) Ve.am(t.w, t.boss.position(), SoundEvents.NOTE_BLOCK_BIT, 1, 0.6 + 1.1 * i / bao);
				return true;
			}
			goiRa(t, l, cho, goc, lau);
			return false;
		};
	}

	private static void goiRa(Tran t, LuotChieu l, List<Vec3> cho, List<Double> goc, int lau) {
		boolean boi = t.loai.kieu == LoaiBoss.Kieu.BOI;
		double mau = mauHoVe(t.gan.size());
		List<HoVe> ds = new ArrayList<>();
		for (int k = 0; k < cho.size(); k++) {
			Mob[] m = new Mob[1];
			m[0] = t.goi(than(boi), "Hộ Vệ Khiên", cho.get(k), mau, DANH, lau, true, x -> {
				BoChieu.cam(x, EquipmentSlot.MAINHAND, Items.SHIELD); // tay có đồ thì husk không gieo đói
				BoChieu.cam(x, EquipmentSlot.OFFHAND, Items.SHIELD);
				BoChieu.cam(x, EquipmentSlot.HEAD, Items.GOLDEN_HELMET);
				x.setGlowingTag(true);
			}, noiGuc -> {
				if (m[0].getLastHurtByPlayer() instanceof ServerPlayer p) DlNghe.viec(t, "vo_khien", p);
			});
			if (m[0] == null) continue;
			SuatQuai.nhan(t.id, m[0]); // hộ vệ cũng tính vào trần quái toàn server
			ds.add(new HoVe(m[0], goc.get(k)));
		}
		if (ds.isEmpty()) return;
		t.vungTay();
		Ve.am(t.w, t.boss.position(), l.he.tieng(), 1.6, 0.7);
		for (ServerPlayer p : t.gan) Chu.nhanh(p, "Hạ hết hộ vệ đang phát sáng thì mới đánh được " + t.loai.ten + "!", ChatFormatting.YELLOW);
		t.nenRieng(canh(t, l.rgb, ds));
	}

	/** Việc nền: nối sợi sáng từ mỗi hộ vệ tới boss, đứa nào lạc xa thì kéo về chỗ. Hết hộ vệ thì báo khiên đã hết rồi thôi. */
	private static Chieu.Dien canh(Tran t, int rgb, List<HoVe> ds) {
		boolean boi = t.loai.kieu == LoaiBoss.Kieu.BOI;
		return i -> {
			ds.removeIf(h -> !t.linh.containsKey(h.m().getUUID()) || h.m().isRemoved());
			if (ds.isEmpty()) {
				// còn hộ vệ của đợt khác thì boss vẫn miễn đòn, chưa được báo
				if (t.khienLinh == 0) for (ServerPlayer p : t.gan) Chu.nhanh(p, "Hết hộ vệ rồi, đánh " + t.loai.ten + " đi!", ChatFormatting.GREEN);
				return false;
			}
			if (i % 10 != 0) return true;
			double r = vong(t.boss.getBbWidth());
			for (HoVe h : ds) {
				Vec3 d = h.m().position().subtract(t.boss.position());
				if (lac(d.x, d.y, d.z, t.nha.y - h.m().getY(), r, boi)) {
					Vec3 c = choDung(t, h.goc(), r);
					h.m().teleportTo(c.x, c.y, c.z);
					h.m().getNavigation().stop();
					Ve.hat(t.w, ParticleTypes.POOF, c.add(0, 1, 0), 10, 0.3, 0.03);
				}
				Ve.duong(t.w, Ve.bui(rgb, 1.2), h.m().position().add(0, 1.2, 0), t.bung(), 0.9);
			}
			return true;
		};
	}

	private static EntityType<? extends Mob> than(boolean boi) {
		return boi ? EntityTypes.DROWNED : EntityTypes.HUSK;
	}

	/** Chỗ đứng được quanh boss gần góc goc nhất; không có thì dưới nước đứng ngay chỗ boss, trên cạn đứng giữa sân. */
	private static Vec3 choDung(Tran t, double goc, double r) {
		boolean boi = t.loai.kieu == LoaiBoss.Kieu.BOI;
		Vec3 tam = t.boss.position();
		for (int k = 0; k < 8; k++) {
			Vec3 x = tam.add(lech(goc + k * 45, r));
			if (!boi) {
				x = Ve.tren(t.w, x);
				if (!Ve.dungDuoc(t.w, x)) x = Ve.tren(t.w, new Vec3(x.x, t.nha.y, x.z)); // boss bay cao: dò sàn từ độ cao của sân
			}
			if ((boi ? Ve.nuoc(t.w, x) : Ve.dungDuoc(t.w, x)) && t.w.noCollision(than(boi).getSpawnAABB(x.x, x.y + 0.05, x.z))) return x;
		}
		return boi ? tam : Mau.nen(t, t.nha);
	}

	// ---------- Phần tính thuần ----------
	/**
	 * Số hộ vệ cần gọi thêm. Một mình thì bớt (2 còn 1). Khiên còn đứng được tính vào, gọi lại chỉ bù phần thiếu;
	 * cả trận không quá TRAN_LINH lính.
	 */
	static int soGoi(int so, int nguoi, int khienCon, int linhCon) {
		int can = nguoi <= 1 ? (so + 1) / 2 : so;
		return Math.max(0, Math.min(can - khienCon, TRAN_LINH - linhCon));
	}

	static double mauHoVe(int nguoi) {
		return 20 + 8 * Math.max(0, nguoi - 1);
	}

	/** Bán kính vòng hộ vệ theo bề ngang thân boss. */
	static double vong(double beRong) {
		return beRong / 2 + 2.5;
	}

	/** Góc (độ) của hộ vệ thứ k trong n đứa chia đều, bắt đầu từ dau. */
	static double gocThu(int k, int n, double dau) {
		return dau + 360.0 * k / n;
	}

	static Vec3 lech(double goc, double r) {
		double a = Math.toRadians(goc);
		return new Vec3(Math.cos(a) * r, 0, Math.sin(a) * r);
	}

	/** dx, dy, dz: từ boss tới hộ vệ; tut: thấp hơn sàn sân bao nhiêu. Trên cạn chỉ đo ngang vì boss bay thì ở tít trên đầu. */
	static boolean lac(double dx, double dy, double dz, double tut, double r, boolean boi) {
		double xa = boi ? Math.sqrt(dx * dx + dy * dy + dz * dz) : Math.hypot(dx, dz);
		return xa > r + LAC || !boi && tut > TUT;
	}
}
