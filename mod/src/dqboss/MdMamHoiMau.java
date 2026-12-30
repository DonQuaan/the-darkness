package dqboss;

import dq2nen.Chu;
import dq2nen.SuatQuai;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * Mầm hồi máu: vài mầm đứng yên mọc quanh boss, nối tia vào nó và mỗi giây hồi máu cho nó. Cách né là đánh gãy mầm. Chiêu không gây sát thương;
 * mầm mọc xong thì boss rảnh tay ngay, việc hồi máu chạy nền. Hết giờ thì Tran cho mầm héo. Một mình chỉ có một mầm.
 */
final class MdMamHoiMau implements MoDun {
	/** Trần lính của một trận, khớp với Tran.goi. */
	static final int TRAN_LINH = 8;
	/** Thẻ riêng để lượt gọi sau đếm được mầm còn sống, không mọc chồng. */
	private static final String THE = "dqboss.mamhoi";

	@Override
	public Chieu.Dien dung(Tran t, LuotChieu l) {
		int so = l.p.nguyen("so"), lau = l.p.nguyen("lau");
		double mau = l.p.so("mau"), hoi = l.p.so("hoi");
		int bao = Mau.bao(t, l.bao);
		List<Vec3> cho = new ArrayList<>();
		// vòng báo giữ lại để gỡ: Thương Kỵ ngắt được chiêu này lúc đang báo, khi ấy không mầm nào mọc nên vòng cũng phải mất
		List<Entity> vong = new ArrayList<>();
		return Mau.coVet(t, vong, i -> {
			if (i == 0) {
				int con = (int) t.linh.values().stream().filter(x -> x.m.entityTags().contains(THE)).count();
				int n = soGoi(so, t.gan.size(), con, t.linh.size(), SuatQuai.con(t.id));
				double dau = t.rnd.nextDouble() * 360, r = vong(t.boss.getBbWidth());
				for (int k = 0; k < n; k++) {
					cho.add(choDung(t, dau + 360.0 * k / n, r));
					vong.addAll(Ve.phapGiu(t, cho.get(k), 1.2, l.rgb, bao + 1));
				}
				if (n > 0) Ve.am(t.w, t.boss.position(), SoundEvents.EVOKER_PREPARE_SUMMON, 2, 1.2);
			}
			if (cho.isEmpty()) return false; // mầm cũ còn đủ hoặc trận đã kín lính
			if (i < bao) {
				// cột hạt cao quá đầu người để nhìn từ xa đã biết mầm sắp nhú ở đâu
				if (i % 4 == 0) for (Vec3 c : cho) Ve.hat(t.w, ParticleTypes.HAPPY_VILLAGER, c.add(0, 1.4, 0), 10, 0.2, 1.1, 0.2, 0);
				if (i % 5 == 0) Ve.am(t.w, t.boss.position(), SoundEvents.NOTE_BLOCK_BIT, 1, 0.6 + 1.1 * i / bao);
				return true;
			}
			moc(t, l, cho, mauMam(mau, t.gan.size()), hoi, lau);
			return false;
		});
	}

	private static void moc(Tran t, LuotChieu l, List<Vec3> cho, double mau, double hoi, int lau) {
		List<Mob> ds = new ArrayList<>();
		for (Vec3 c : cho) {
			Mob m = t.goi(EntityTypes.BOGGED, "Mầm Hồi Máu", c, mau, 0, lau, false, x -> {
				x.setNoAi(true);
				x.addTag(THE);
				Tran.dat(x, Attributes.SCALE, 0.6);
				BoChieu.cam(x, EquipmentSlot.HEAD, Items.FLOWERING_AZALEA); // vừa là cái chồi vừa che nắng cho bộ xương
				x.setGlowingTag(true);
				x.setCustomNameVisible(true);
			}, null);
			if (m == null) continue;
			SuatQuai.nhan(t.id, m); // mầm cũng tính vào trần quái toàn server
			ds.add(m);
		}
		if (ds.isEmpty()) return;
		t.vungTay();
		Ve.am(t.w, t.boss.position(), l.he.tieng(), 1.6, 0.7);
		for (ServerPlayer p : t.gan) Chu.nhanh(p, "Mầm đang hồi máu cho " + t.loai.ten + ", đánh gãy mầm trước đã!", ChatFormatting.YELLOW);
		t.nenRieng(nuoi(t, l.rgb, ds, hoi, lau));
	}

	/** Việc nền: vẽ tia từ từng mầm tới boss, mỗi giây hồi máu theo số mầm còn sống. Gãy hay héo hết thì thôi. */
	private static Chieu.Dien nuoi(Tran t, int rgb, List<Mob> ds, double hoi, int lau) {
		return i -> {
			if (t.boss == null) return false;
			ds.removeIf(m -> {
				if (t.linh.containsKey(m.getUUID()) && !m.isRemoved()) return false;
				// Tran đếm tuổi lính theo nửa giây nên mầm có thể héo sớm hơn lau vài tick
				if (i >= lau - 12) Ve.hat(t.w, ParticleTypes.SMOKE, m.position().add(0, 0.6, 0), 12, 0.25, 0.01);
				return true;
			});
			if (ds.isEmpty()) return false;
			if (i % 10 == 0) for (Mob m : ds) Ve.duong(t.w, Ve.bui(rgb, 1.2), m.position().add(0, 0.9, 0), t.bung(), 0.8);
			if (i % 20 == 19 && t.boss.isAlive()) {
				float truoc = t.boss.getHealth();
				float sau = DlBen.hoi(t, truoc, mauSauHoi(truoc, t.boss.getMaxHealth(), hoi, t.loai.tranHoi(t.gd), ds.size()));
				if (sau > truoc) {
					t.boss.setHealth(sau);
					Ve.hat(t.w, ParticleTypes.HEART, t.boss.position().add(0, t.boss.getBbHeight() + 0.3, 0), 3, 0.5, 0);
					Ve.am(t.w, t.boss.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 1.2, 1.4);
				}
			}
			return true;
		};
	}

	/** Chỗ đứng được trong sân, quanh boss gần góc goc nhất; vòng ngoài kẹt thì thử vòng trong, kẹt nữa thì mọc ngay chân boss. */
	private static Vec3 choDung(Tran t, double goc, double r) {
		boolean boi = t.loai.kieu == LoaiBoss.Kieu.BOI;
		Vec3 tam = t.boss.position();
		for (int k = 0; k < 16; k++) {
			Vec3 x = tam.add(Mau.xoayNgang(new Vec3(k < 8 ? r : r / 2, 0, 0), goc + k * 45));
			if (!Ve.nap(t.w, x.x, x.z) || Math.hypot(x.x - t.nha.x, x.z - t.nha.z) > t.banKinh()) continue;
			if (!boi) x = Ve.tren(t.w, x);
			if ((boi ? Ve.nuoc(t.w, x) : Ve.dungDuoc(t.w, x)) && t.w.noCollision(EntityTypes.BOGGED.getSpawnAABB(x.x, x.y + 0.05, x.z))) return x;
		}
		return Mau.nen(t, tam);
	}

	// ---------- Phần tính thuần ----------
	/**
	 * Số mầm cần mọc thêm. Một mình chỉ 1; mầm còn sống được tính vào, gọi lại chỉ bù phần thiếu; cả trận không quá TRAN_LINH lính
	 * và không quá suat, là số quái 2.0 còn được thả.
	 */
	static int soGoi(int so, int nguoi, int mamCon, int linhCon, int suat) {
		int can = nguoi <= 1 ? 1 : so;
		return Math.max(0, Math.min(can - mamCon, Math.min(TRAN_LINH - linhCon, suat)));
	}

	/** Mỗi người thêm thì mầm dày thêm một nửa. */
	static double mauMam(double mau, int nguoi) {
		return mau * (1 + 0.5 * Math.max(0, nguoi - 1));
	}

	/** Bán kính vòng mọc mầm theo bề ngang thân boss: đủ xa để đánh mầm không vướng thân boss. */
	static double vong(double beRong) {
		return beRong / 2 + 4;
	}

	/**
	 * Máu boss sau một giây khi còn mam mầm sống: mỗi mầm hồi hoi phần máu tối đa, không vượt tranPhan của máu tối đa.
	 * Không bao giờ làm tụt máu, boss đã gục thì không sống lại.
	 */
	static float mauSauHoi(float mau, float toiDa, double hoi, float tranPhan, int mam) {
		float tran = toiDa * tranPhan;
		if (mau <= 0 || mam <= 0 || mau >= tran) return mau;
		return (float) Math.min(tran, mau + toiDa * hoi * mam);
	}
}
