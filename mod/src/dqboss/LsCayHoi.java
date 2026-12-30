package dqboss;

import dq2nen.Chu;
import dq2nen.loi.ThamSo;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * Cây hồi: ai đứng gần cây cũng được hồi máu, kể cả boss. Chém 4 nhát thì cây héo 30 giây rồi mọc lại: đội phải chọn giữ cây cho mình
 * và dụ boss ra xa, hay chặt đi. Lớp này còn giữ phần chọn chỗ dùng chung cho đèn và cột.
 */
final class LsCayHoi implements LuatSan {
	static final double TAM = 3;
	static final int NHAT = 4, HEO = 600, NHIP = 20;
	/** Phần máu tối đa cây trả cho boss mỗi giây khi nó đứng cạnh. tools/v2/can_bang.py đọc cùng số. */
	static final float BOSS_HOI = 0.001f;
	/** Vật trưng bày của luật sân sống tới khi don(); con số này chỉ để vật không nằm mãi nếu trận hỏng. */
	static final int SONG = 72_000;
	private static final int LUC = 0x6FD66F;
	/** Số chỗ thử cho mỗi vật trước khi chịu thiếu. */
	static final int THU = 14;

	@Override
	public Dang dung(Tran t, ThamSo p) {
		return new Cua(t, p.nguyen("so"), (float) p.so("hoi"));
	}

	/** Sổ của một cây: đã chịu mấy nhát, còn héo bao lâu. */
	static final class So {
		double nhat;
		int heo;

		boolean tuoi() {
			return heo == 0;
		}

		/** Thêm một nhát; true: nhát này làm cây héo. */
		boolean chat(double nang) {
			if (!tuoi()) return false;
			nhat += nang;
			if (nhat < NHAT - 1e-6) return false;
			nhat = 0;
			heo = HEO;
			return true;
		}

		/** Mỗi tick; true: cây vừa mọc lại. */
		boolean nhip() {
			return heo > 0 && --heo == 0;
		}

		int con() {
			return (int) Math.ceil(NHAT - nhat - 1e-6);
		}
	}

	/** Lệch ngang dx, dz và dọc dy tính từ gốc vật; rong: nửa bề ngang của người hay boss đang xét. */
	static boolean gan(double dx, double dy, double dz, double tam, double rong) {
		return Math.hypot(dx, dz) - rong <= tam && dy > -3 && dy < 4;
	}

	static boolean gan(Entity e, Vec3 c, double tam, double rong) {
		return gan(e.getX() - c.x, e.getY() - c.y, e.getZ() - c.z, tam, rong);
	}

	// ---------- Chọn chỗ quanh tâm sân ----------
	/** Góc của vật thứ i ở lần thử thứ thu: chia đều vòng tròn rồi lệch dần hai bên, không bao giờ sang phần của vật bên cạnh. */
	static double goc(int i, int so, double dau, int thu) {
		double lech = (thu + 1) / 2 * (thu % 2 == 0 ? 1 : -1) * 0.8 / THU;
		return dau + Math.PI * 2 / so * (i + lech);
	}

	/** Cách tâm của vật thứ i ở lần thử thứ thu, rải trong khoảng tu tới den. */
	static double xa(double tu, double den, int i, int thu) {
		double x = i * 0.618 + thu * 0.382;
		return tu + (den - tu) * (x - Math.floor(x));
	}

	/** Tối đa so chỗ đứng được quanh tâm sân, cách nhau ít nhất cach khối. Sân dưới nước không có đáy gần thì vật lơ lửng ngang tâm. */
	static List<Vec3> cho(Tran t, int so, double tu, double den, double cach, Predicate<Vec3> them) {
		List<Vec3> ra = new ArrayList<>();
		double dau = t.rnd.nextDouble() * Math.PI * 2, xaNhat = Math.min(den, t.banKinh() - 4);
		for (int i = 0; i < so; i++) for (int thu = 0; thu < THU; thu++) {
			double g = goc(i, so, dau, thu), r = xa(Math.min(tu, xaNhat), xaNhat, i, thu);
			Vec3 tho = t.nha.add(Math.cos(g) * r, 0, Math.sin(g) * r);
			if (!Ve.nap(t.w, tho.x, tho.z)) continue;
			Vec3 c = Ve.tren(t.w, tho);
			if (!Ve.dungDuoc(t.w, c)) {
				if (t.loai.kieu != LoaiBoss.Kieu.BOI || Ve.ran(t.w, tho.x, tho.y + 0.5, tho.z)) continue;
				c = tho;
			}
			Vec3 o = c;
			if (Math.abs(c.y - t.nha.y) > 5 || ra.stream().anyMatch(x -> x.subtract(o).horizontalDistance() < cach) || !them.test(c)) continue;
			ra.add(c);
			break;
		}
		return ra;
	}

	/** Vật e đáng lẽ phải có mà không còn (chunk gỡ rồi nạp lại, hoặc lúc đặt chạm trần): cần dựng lại. */
	static boolean mat(Tran t, Entity e) {
		return Ve.nap(t.w, e.getX(), e.getZ()) && t.w.areEntitiesLoaded(e.chunkPosition().pack()) && !VatCham.con(t, e);
	}

	private static final class Cay {
		final Vec3 c;
		final So so = new So();
		final List<Entity> vat = new ArrayList<>();

		Cay(Vec3 c) {
			this.c = c;
		}
	}

	private static final class Cua implements Dang {
		private final Tran t;
		private final int so;
		private final float hoi;
		private final List<Cay> ds = new ArrayList<>();
		private int dem;
		private boolean daNhac;

		Cua(Tran t, int so, float hoi) {
			this.t = t;
			this.so = so;
			this.hoi = hoi;
		}

		@Override
		public void nhip(int tuoi) {
			if (ds.isEmpty() && dem % 100 == 0) for (Vec3 c : cho(t, so, 8, 11, TAM * 2 + 0.5, x -> true)) {
				Cay k = new Cay(c);
				ds.add(k);
				ve(k);
			}
			dem++;
			for (Cay k : ds) {
				if (k.so.nhip()) {
					ve(k);
					Ve.am(t.w, k.c, SoundEvents.BONE_MEAL_USE, 1.5, 0.9);
					Ve.hat(t.w, ParticleTypes.HAPPY_VILLAGER, k.c.add(0, 1.4, 0), 12, 0.6, 0);
				} else if (dem % 40 == 20 && k.vat.stream().anyMatch(e -> mat(t, e))) ve(k);
			}
			if (dem % NHIP == 0) hoiQuanh();
		}

		private void ve(Cay k) {
			xoa(k);
			k.vat.add(t.vat(Ve.khoi(t.w, "oak_log", k.c, 0.5), SONG));
			k.vat.add(t.vat(Ve.khoi(t.w, "oak_log", k.c.add(0, 0.5, 0), 0.5), SONG));
			if (!k.so.tuoi()) return; // cây héo chỉ còn thân và không đỡ nhát chém
			k.vat.add(t.vat(Ve.khoi(t.w, "flowering_azalea_leaves", k.c.add(0, 0.95, 0), 1.1), SONG));
			k.vat.add(VatCham.dat(t, k.c, 1.1, 2.1, SONG, (p, luc, bam) -> chat(k, p, luc, bam)));
		}

		private void xoa(Cay k) {
			k.vat.forEach(t::boVat);
			k.vat.clear();
		}

		private void chat(Cay k, ServerPlayer p, double luc, boolean bam) {
			if (!k.so.tuoi()) return;
			if (!bam && k.so.chat(VatCham.nhat(luc))) {
				ve(k);
				Ve.vo(t.w, k.c, Blocks.OAK_LOG, 1.6, 0.7);
				Ve.hat(t.w, ParticleTypes.LARGE_SMOKE, k.c.add(0, 1.4, 0), 16, 0.5, 0.02);
				for (ServerPlayer x : t.gan) Chu.nhanh(x, "Cây héo 30 giây, đứng đó không hồi máu nữa", ChatFormatting.GOLD);
				return;
			}
			if (!bam) {
				Ve.vo(t.w, k.c, Blocks.OAK_LEAVES, 1, 1);
				Ve.hat(t.w, ParticleTypes.COMPOSTER, k.c.add(0, 1.4, 0), 6, 0.5, 0);
			}
			Chu.nhanh(p, "Chém thêm " + k.so.con() + " nhát thì cây héo", ChatFormatting.YELLOW);
		}

		private void hoiQuanh() {
			List<Cay> song = ds.stream().filter(k -> k.so.tuoi()).toList();
			for (Cay k : song) Ve.vong(t.w, Ve.bui(LUC, 1.1), k.c, TAM);
			for (ServerPlayer p : t.gan) {
				if (p.getHealth() >= p.getMaxHealth() || !t.trongTran(p) || song.stream().noneMatch(k -> gan(p, k.c, TAM, 0))) continue;
				p.heal(hoi);
				Ve.hat(t.w, ParticleTypes.HEART, p.position().add(0, p.getBbHeight() + 0.2, 0), 1, 0.2, 0);
			}
			var b = t.boss;
			if (b == null || !b.isAlive() || b.getHealth() >= b.getMaxHealth()) return;
			for (Cay k : song) {
				if (!gan(b, k.c, TAM, b.getBbWidth() / 2)) continue;
				b.setHealth(DlBen.hoi(t, b.getHealth(), Math.min(b.getMaxHealth(), b.getHealth() + b.getMaxHealth() * BOSS_HOI)));
				Ve.duong(t.w, Ve.bui(LUC, 1.5), k.c.add(0, 1.5, 0), t.bung(), 0.6);
				if (!daNhac) {
					daNhac = true;
					for (ServerPlayer p : t.gan) Chu.nhanh(p, "Cây đang hồi máu cho boss: dụ nó ra xa hoặc chém cây 4 nhát", ChatFormatting.RED);
				}
				return;
			}
		}

		@Override
		public void don() {
			ds.forEach(this::xoa);
			ds.clear();
		}
	}
}
