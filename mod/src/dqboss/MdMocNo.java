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
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Mồi nổ: vài quả mồi đếm ngược quanh người chơi. Đánh đủ một nhát đầy thì mồi văng về boss rồi nổ nhỏ, boss mất 1 % máu;
 * để hết giờ thì mọi mồi còn lại nổ, người đứng trong vòng ăn đòn. Một mình chỉ có một mồi.
 */
final class MdMocNo implements MoDun {
	/** Số tick mồi bay về boss. */
	static final int BAY = 12;
	/** Mồi luôn cách nhau ít nhất chừng này khối. */
	static final double CACH = 5;
	/** Mồi hiện cách người được nhắm trong khoảng này, đủ gần để chạy tới đánh kịp. */
	static final double GAN = 3, XA = 6;
	/** Phần máu tối đa boss mất cho mỗi mồi bị kích sớm. */
	static final float PHAN = 0.01f;
	/** Người vừa vào sân chưa đủ chừng này tick để nhìn thấy mồi thì không dính đợt nổ. */
	static final int QUEN = 24;
	/** Boss đứng gọi mồi chừng này tick rồi đánh tiếp, mồi vẫn đếm. */
	private static final int GIU_BOSS = 30;
	private static final double RONG = 0.9, CAO = 1.0, CO = 0.8;
	/** Dấu trên khung của mồi còn đang đếm: đợt sau nhìn vào đó để không đặt chen vào mồi đợt trước. */
	private static final String THE = "dq2.moc_no";

	@Override
	public Chieu.Dien dung(Tran t, LuotChieu l) {
		int bao = Mau.bao(t, l.bao);
		Dot d = new Dot(t, l, l.p.nguyen("so"), l.p.so("ban_kinh"), Math.max(bao, l.p.nguyen("han")));
		return new Chieu.Dien() {
			@Override
			public boolean tick(int i) {
				if (i == 0) t.nen(d);
				return !d.xong && i < GIU_BOSS;
			}

			@Override
			public void dut() {
				d.dut();
			}
		};
	}

	/** Một quả mồi: còn đang đếm (bay âm) hoặc đang văng về boss. */
	private static final class Moi {
		final Vec3 cho;
		final List<Entity> vong = new ArrayList<>();
		@Nullable Entity hinh;
		@Nullable Entity khung;
		@Nullable ServerPlayer ai;
		double nhat;
		int bay = -1;

		Moi(Vec3 cho) {
			this.cho = cho;
		}
	}

	/** Cả đợt mồi của một lượt chiêu, chạy nền. */
	private static final class Dot implements Chieu.Dien {
		private final Tran t;
		private final LuotChieu l;
		private final int so, han;
		private final double r;
		private final List<Moi> ds = new ArrayList<>();
		/** Tick đầu tiên thấy mỗi người trong sân. */
		private final Map<UUID, Integer> thay = new HashMap<>();
		private int tiengSau;
		boolean xong;

		Dot(Tran t, LuotChieu l, int so, double r, int han) {
			this.t = t;
			this.l = l;
			this.so = so;
			this.r = r;
			this.han = han;
		}

		@Override
		public boolean tick(int i) {
			if (xong) return false;
			if (t.xong || t.boss == null) {
				dut();
				return false;
			}
			if (i == 0) dat();
			for (ServerPlayer p : t.gan) thay.putIfAbsent(p.getUUID(), i);
			for (Moi m : List.copyOf(ds)) {
				if (m.bay >= 0) bay(m);
				else if (m.khung == null || !VatCham.con(t, m.khung)) bo(m); // mất khung thì không đánh được: cho tắt
				if (xong || t.xong || t.boss == null) break;
			}
			if (!xong && t.boss != null) {
				if (i < han) dem(i);
				else if (i == han) no(i);
			}
			if (ds.isEmpty()) xong = true;
			return !xong;
		}

		@Override
		public void dut() {
			xong = true;
			for (Moi m : List.copyOf(ds)) bo(m);
		}

		private boolean boi() {
			return t.loai.kieu == LoaiBoss.Kieu.BOI;
		}

		/** Chọn chỗ và đặt mồi: quanh từng người, đứng được, cách nhau và không lẫn vào thân boss. */
		private void dat() {
			List<ServerPlayer> nguoi = new ArrayList<>();
			for (ServerPlayer p : t.gan) if (t.trongTran(p)) nguoi.add(p);
			if (nguoi.isEmpty()) return;
			int can = soMoi(so, nguoi.size());
			int lech = t.rnd.nextInt(nguoi.size());
			List<Vec3> cho = new ArrayList<>();
			double xaBoss = t.boss.getBbWidth() / 2 + 1.5;
			for (int k = 0; k < can; k++) {
				for (int lan = 0; lan < 24; lan++) {
					ServerPlayer p = nguoi.get((lech + k + lan / 8) % nguoi.size());
					Vec3 c = Mau.nen(t, Mau.quanh(t, p.position(), GAN, XA + lan / 6.0));
					if (Math.abs(c.y - p.getY()) >= 3 || !duXa(c, cho, CACH) || !duXa(c, List.of(t.boss.position()), xaBoss)) continue;
					if (boi() ? !Ve.nuoc(t.w, c) : !Ve.dungDuoc(t.w, c)) continue;
					if (!thayDuoc(p, c) || !xaMoiCu(c)) continue;
					cho.add(c);
					break;
				}
			}
			// sân quá chật thì vẫn phải có một mồi, đặt ngay chỗ một người đang đứng
			if (cho.isEmpty()) {
				Vec3 c = Mau.nen(t, nguoi.get(lech).position());
				if (xaMoiCu(c)) cho.add(c);
			}
			for (Vec3 c : cho) dat(c);
			if (ds.isEmpty()) return;
			t.vungTay();
			Ve.am(t.w, t.boss.position(), SoundEvents.EVOKER_PREPARE_SUMMON, 2, 1.2);
			for (ServerPlayer p : t.gan) Chu.nhanh(p, "Đánh vào mồi để nó văng về phía boss, đừng để nó nổ!", ChatFormatting.YELLOW);
		}

		/** Không đặt mồi sau tường: từ mắt người được nhắm phải nhìn thấy nó thì mới chạy tới đánh được. */
		private boolean thayDuoc(ServerPlayer p, Vec3 c) {
			return t.w.clip(new ClipContext(p.getEyePosition(), c.add(0, CAO / 2, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.MISS;
		}

		private boolean xaMoiCu(Vec3 c) {
			List<Vec3> cu = new ArrayList<>();
			for (Interaction e : t.w.getEntitiesOfClass(Interaction.class, new AABB(c, c).inflate(CACH), x -> x.entityTags().contains(THE))) cu.add(e.position());
			return duXa(c, cu, CACH);
		}

		private void dat(Vec3 c) {
			Moi m = new Moi(c);
			m.khung = VatCham.dat(t, c, RONG, CAO, han + 4, (ai, luc, bam) -> danh(m, ai, luc, bam));
			if (!VatCham.con(t, m.khung)) return; // hết chỗ cho vật: thà thiếu mồi còn hơn có mồi không đánh được
			m.khung.addTag(THE);
			m.hinh = t.vatBao(Ve.khoi(t.w, "tnt", c.add(0, 0.05, 0), CO), han + BAY + 4);
			// hai tấm vuông lệch nhau thành vòng nguy hiểm, tự giữ để gỡ ngay khi mồi bị kích
			double canh = r * 1.55;
			for (int k = 0; k < 2; k++) {
				float yaw = 45 * k;
				Vec3 goc = c.add(0, 0.015 * k, 0).subtract(Vec3.directionFromRotation(0, yaw).scale(canh / 2));
				m.vong.add(t.vatBao(Ve.dai(t.w, goc, yaw, canh, canh, l.rgb), han + 2));
			}
			ds.add(m);
		}

		/** Đang đếm ngược: vòng khép dần, tiếng tích nhanh dần. */
		private void dem(int i) {
			int con = han - i;
			boolean tich = i >= tiengSau;
			if (tich) tiengSau = i + nhipTieng(con, han);
			for (Moi m : ds) {
				if (m.bay >= 0) continue;
				if (tich) Ve.am(t.w, m.cho, SoundEvents.NOTE_BLOCK_BIT, 1, 0.6 + 1.2 * i / han);
				if (i % 4 != 0) continue;
				Ve.vong(t.w, Ve.bui(l.rgb, 1.6), m.cho, banKinhKhep(r, i, han));
				// cột sáng trên đầu mồi để nhìn ra từ xa
				Ve.hat(t.w, ParticleTypes.END_ROD, m.cho.add(0, 2, 0), 3, 0.05, 0.6, 0.05, 0.005);
			}
			if (i > 0 && con == 30) for (ServerPlayer p : t.gan) if (dinhAi(p)) Chu.nhanh(p, "Mồi sắp nổ! Đánh nó hoặc chạy ra khỏi vòng.", ChatFormatting.RED);
		}

		private boolean dinhAi(ServerPlayer p) {
			List<Vec3> cho = new ArrayList<>();
			for (Moi m : ds) if (m.bay < 0) cho.add(m.cho);
			return dinh(p.position(), cho, r, boi());
		}

		/** Hết giờ: mọi mồi còn lại nổ cùng lúc, mỗi người ăn tối đa một đòn. */
		private void no(int i) {
			List<ServerPlayer> trung = new ArrayList<>();
			for (ServerPlayer p : t.gan) if (t.trongTran(p) && i - thay.getOrDefault(p.getUUID(), i) >= QUEN && dinhAi(p)) trung.add(p);
			boolean co = false;
			for (Moi m : List.copyOf(ds)) {
				if (m.bay >= 0) continue;
				co = true;
				Ve.hat(t.w, ParticleTypes.EXPLOSION, m.cho.add(0, 0.8, 0), 3, r * 0.3, 0);
				Ve.hat(t.w, l.he.hat(), m.cho.add(0, 0.4, 0), (int) (r * 14), r * 0.4, 0.5, r * 0.4, 0.05);
				Ve.vong(t.w, l.he.hat(), m.cho, r);
				Ve.am(t.w, m.cho, l.he.tieng(), 1.4, 0.8);
				bo(m);
			}
			if (!co) return;
			t.vungTay();
			t.tqVung();
			for (ServerPlayer p : trung) l.trung(t, p);
		}

		/** Một nhát trúng mồi. Chuột phải không có nhịp hồi nên chỉ tính như bấm liên tục. */
		private void danh(Moi m, ServerPlayer ai, double luc, boolean bam) {
			if (xong || m.bay >= 0 || !ds.contains(m) || !t.trongTran(ai)) return;
			m.nhat += bam ? VatCham.nhat(0) : VatCham.nhat(luc);
			if (!daKich(m.nhat)) {
				Ve.am(t.w, m.cho, SoundEvents.NOTE_BLOCK_BASEDRUM, 1, 1.5);
				Chu.nhanh(ai, "Nhẹ quá, chờ đòn hồi đầy rồi đánh mạnh vào mồi.", ChatFormatting.YELLOW);
				return;
			}
			m.ai = ai;
			m.bay = 0;
			if (m.khung != null) t.boVat(m.khung);
			m.vong.forEach(t::boVat);
			m.vong.clear();
			Ve.am(t.w, m.cho, SoundEvents.MACE_SMASH_AIR, 1.2, 1.3);
			Chu.nhanh(ai, "Mồi văng về phía boss!", ChatFormatting.GREEN);
			DlNghe.viec(t, "no_moi", ai);
		}

		private void bay(Moi m) {
			Vec3 c = duongBay(m.cho, t.bung(), ++m.bay);
			if (m.hinh != null) m.hinh.setPos(c.x, c.y, c.z);
			Ve.hat(t.w, ParticleTypes.SMOKE, c.add(0, 0.4, 0), 3, 0.15, 0.01);
			if (m.bay < BAY) return;
			Ve.hat(t.w, ParticleTypes.EXPLOSION, c, 2, 0.4, 0);
			Ve.hat(t.w, l.he.hat(), c, 16, 0.5, 0.08);
			Ve.am(t.w, c, l.he.tieng(), 1, 1.4);
			ServerPlayer ai = m.ai;
			bo(m);
			if (t.boss == null || !t.boss.isAlive()) return;
			float cu = t.boss.getHealth(), moi = sauNo(cu, t.boss.getMaxHealth(), t.loai.nguong(t.gd));
			t.boss.setHealth(moi);
			if (ai != null) t.gop.computeIfPresent(ai.getUUID(), (u, st) -> st + cu - moi);
		}

		private void bo(Moi m) {
			ds.remove(m);
			if (m.hinh != null) t.boVat(m.hinh);
			if (m.khung != null) t.boVat(m.khung);
			m.vong.forEach(t::boVat);
			m.vong.clear();
		}
	}

	// ---------- Phần tính thuần, thử được ngoài game ----------
	/** Một mình thì chỉ một mồi; đông người thì theo tham số. */
	static int soMoi(int so, int nguoi) {
		if (nguoi <= 0) return 0;
		return nguoi == 1 ? 1 : Math.max(1, so);
	}

	/** c cách mọi chỗ trong ds ít nhất cach khối theo mặt ngang. */
	static boolean duXa(Vec3 c, List<Vec3> ds, double cach) {
		for (Vec3 x : ds) if (Math.hypot(c.x - x.x, c.z - x.z) < cach) return false;
		return true;
	}

	/** Người đứng tại nguoi có nằm trong vòng nổ của ít nhất một mồi không. Dưới nước xét hình cầu. */
	static boolean dinh(Vec3 nguoi, List<Vec3> moi, double r, boolean boi) {
		for (Vec3 c : moi) {
			Vec3 d = nguoi.subtract(c);
			if (boi ? d.add(0, 0.9, 0).length() <= r : Math.hypot(d.x, d.z) <= r && d.y > -2.5 && d.y < 3.6) return true;
		}
		return false;
	}

	static boolean daKich(double tongNhat) {
		return tongNhat >= 1 - 1e-9;
	}

	/** Số tick giữa hai tiếng tích: càng gần nổ càng dồn. */
	static int nhipTieng(int con, int han) {
		return 2 + 10 * Math.clamp(con, 0, han) / Math.max(1, han);
	}

	/** Bán kính vòng đếm giờ: bắt đầu bằng vòng nổ, khép về tâm đúng lúc nổ. */
	static double banKinhKhep(double r, int i, int han) {
		return r * Math.max(0, han - i) / Math.max(1, han);
	}

	/** Chỗ của mồi sau k tick bay từ a tới b, vồng lên một chút; k đạt BAY thì tới đích. */
	static Vec3 duongBay(Vec3 a, Vec3 b, int k) {
		double p = Math.clamp((double) k / BAY, 0, 1);
		return a.lerp(b, p).add(0, p < 1 ? Math.sin(Math.PI * p) * 1.2 : 0, 0);
	}

	/**
	 * Máu boss sau một mồi bị kích. Không kết liễu và không nhảy qua mốc giai đoạn (nguong là tỷ lệ máu cuối giai đoạn, giai đoạn cuối là 0):
	 * tụt dưới mốc thì đòn đánh kế tiếp sẽ kéo máu ngược lên đúng mốc.
	 */
	static float sauNo(float mau, float toiDa, float nguong) {
		return Math.min(mau, Math.max(toiDa * nguong + 1, mau - toiDa * PHAN));
	}
}
