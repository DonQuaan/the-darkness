package dqboss;

import dq2nen.Chu;
import dq2nen.Khoi2;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.component.BlocksAttacks;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Trả đạn: boss thả những quả cầu chậm đuổi theo mục tiêu. Đánh, bắn hay bấm trúng một nhát là cầu bay ngược về boss, chạm boss thì boss mất máu.
 * Cầu vừa hiện còn treo tại chỗ một nhịp ngắn rồi mới phóng. Giơ khiên quay mặt về phía cầu thì chặn được. Cầu đổi hướng chậm nên đợi nó tới gần
 * rồi chạy ngang cũng tránh được.
 */
final class MdTraDan implements MoDun {
	/** Số tick một quả cầu sống trước khi bị đánh trả, tính cả lúc treo. */
	static final int SONG = 160;
	/** Cầu vừa hiện thì treo chừng này tick mới phóng: người áp sát boss kịp đánh trả hay giơ khiên (khiên cần 5 tick mới đỡ). */
	static final int CHO = 10;
	/** Góc đổi hướng tối đa mỗi tick (độ). */
	static final double LAI = 3;
	/** Cầu bị đánh trả bay về nhanh gấp chừng này. */
	static final double NHANH = 3;
	/** Hai quả liền nhau thả cách nhau chừng này tick, đủ để một người đánh trả từng quả. */
	static final int CACH = 12;
	/** Nửa cỡ quả cầu khi xét chạm người, chạm boss. */
	static final double NUA = 0.3;
	/** Cạnh khung nhận đòn: rộng hơn hình một chút cho dễ đánh. */
	static final double KHUNG = 1.2;
	/** Thời hạn của đường bay về. */
	private static final int VE_LAU = 100;
	/** Góc xoè giữa hai quả liền nhau lúc mới rời tay boss (độ). */
	private static final double XOE = 20;

	@Override
	public Chieu.Dien dung(Tran t, LuotChieu l) {
		int so = l.p.nguyen("so");
		double toc = l.p.so("toc"), mauBoss = l.p.so("mau_boss");
		int bao = Mau.bao(t, l.bao);
		return new Chieu.Dien() {
			/** Quả cầu đang tụ trước ngực boss. */
			private @Nullable Entity mam;

			@Override
			public boolean tick(int i) {
				if (i < bao) {
					baoTruoc(i);
					return true;
				}
				goMam();
				t.vungTay();
				Ve.am(t.w, t.bung(), l.he.tieng(), 1.4, 0.8);
				t.nen(new Dot(t, l, so, toc, mauBoss)); // cầu bay nền, boss rảnh tay ngay
				return false;
			}

			private void baoTruoc(int i) {
				ServerPlayer m = mucTieu(t);
				Vec3 cho = m == null ? t.bung() : mieng(t.bung(), tam(m), t.boss.getBbWidth() / 2);
				if (i == 0) {
					mam = t.vatBao(hinh(t, cho, l.rgb, 0.6), bao + 2);
					for (ServerPlayer p : t.gan) Chu.nhanh(p, "Cầu sắp bay tới: đánh trả nó hoặc giơ khiên đỡ!", ChatFormatting.YELLOW);
				} else if (mam != null) mam.setPos(cho.x, cho.y, cho.z);
				if (i % 4 == 0) {
					Ve.vong(t.w, Ve.bui(l.rgb, 1.5), cho, 1.4 - (double) i / bao);
					if (m != null) Ve.duong(t.w, Ve.bui(l.rgb, 1.2), cho, tam(m), 0.8);
				}
				if (i % 6 == 0) Ve.am(t.w, cho, SoundEvents.NOTE_BLOCK_BIT, 1.2, 0.6 + 1.1 * i / bao);
			}

			private void goMam() {
				if (mam != null) t.boVat(mam);
				mam = null;
			}

			@Override
			public void dut() {
				goMam();
			}
		};
	}

	/** Một quả cầu đang bay. */
	private static final class Cau {
		final ServerPlayer duoi;
		Vec3 p, v;
		Entity hinh, khung;
		int song = SONG;
		boolean ve;
		/** Người vừa đánh trúng, xử ở nhịp kế. */
		@Nullable ServerPlayer ai;

		Cau(ServerPlayer duoi, Vec3 p, Vec3 v) {
			this.duoi = duoi;
			this.p = p;
			this.v = v;
		}
	}

	/** Cả đợt cầu của một lượt chiêu, chạy nền. */
	private static final class Dot implements Chieu.Dien {
		private final Tran t;
		private final LuotChieu l;
		private final int so;
		private final double toc, mauBoss;
		private final List<Cau> ds = new ArrayList<>();
		/** Người đã ăn đòn của đợt này. */
		private final Set<UUID> da = new HashSet<>();
		private int daTha;
		private boolean xong;

		Dot(Tran t, LuotChieu l, int so, double toc, double mauBoss) {
			this.t = t;
			this.l = l;
			this.so = so;
			this.toc = toc;
			this.mauBoss = mauBoss;
		}

		@Override
		public boolean tick(int i) {
			if (xong) return false;
			try {
				if (daTha < so && i >= daTha * CACH) tha(daTha++);
				for (Cau c : List.copyOf(ds)) {
					if (t.xong || t.boss == null) return false;
					if (c.ai != null && !c.ve) traLai(c, c.ai);
					if (t.xong || t.boss == null) return false;
					if (c.ve) bayVe(c, i);
					else bayToi(c, i);
				}
			} catch (RuntimeException e) {
				Khoi2.LOG.error("[2.0] chieu tra_dan loi", e);
				dut();
			}
			return !xong && (daTha < so || !ds.isEmpty());
		}

		@Override
		public void dut() {
			xong = true;
			for (Cau c : List.copyOf(ds)) go(c);
		}

		private void tha(int k) {
			ServerPlayer m = mucTieu(t);
			if (m == null) return;
			Vec3 a = mieng(t.bung(), tam(m), t.boss.getBbWidth() / 2);
			Cau c = new Cau(m, a, huongTha(a, tam(m), k, so).scale(toc));
			c.khung = VatCham.dat(t, duoiKhung(a), KHUNG, KHUNG, SONG + VE_LAU, (ai, luc, bam) -> {
				if (!c.ve) c.ai = ai;
			});
			if (!VatCham.con(t, c.khung)) return; // không dựng được khung thì không đánh trả được: bỏ quả này
			c.hinh = t.vatBao(hinh(t, a, l.rgb, 0.9), SONG + VE_LAU);
			ds.add(c);
			Ve.am(t.w, a, SoundEvents.AMETHYST_BLOCK_CHIME, 2, 0.8);
		}

		private void bayToi(Cau c, int i) {
			if (!daPhong(--c.song)) { // còn treo trước mặt boss: đánh được, chưa chạm ai
				if (i % 2 == 0) Ve.hat(t.w, Ve.bui(l.rgb, 1.3), c.p, 2, 0.25, 0);
				return;
			}
			if (t.trongTran(c.duoi)) c.v = lai(c.v, tam(c.duoi).subtract(c.p), LAI);
			Vec3 b = c.p.add(c.v);
			boolean tan = c.song <= 0 || !Ve.nap(t.w, b.x, b.z);
			if (!tan) {
				BlockHitResult h = t.w.clip(new ClipContext(c.p, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, t.boss));
				if (h.getType() != HitResult.Type.MISS) {
					b = h.getLocation();
					tan = true;
				}
			}
			t.tqVung();
			for (ServerPlayer p : t.gan) {
				if (!t.trongTran(p) || !cham(c.p, b, p.getBoundingBox(), NUA)) continue;
				chamNguoi(c, p);
				tan = true;
				break;
			}
			if (tan) {
				Ve.hat(t.w, ParticleTypes.POOF, b, 8, 0.2, 0.02);
				go(c);
			} else doi(c, b, i);
		}

		private void chamNguoi(Cau c, ServerPlayer p) {
			if (chanDuoc(p.isBlocking(), Vec3.directionFromRotation(0, p.getYHeadRot()), c.v)) {
				t.tqCham(p);
				DlNghe.viec(t, "do_khien", p); // quả cầu bị chặn trọn nên không qua Tran.danh, cách phá đỡ khiên phải nghe ở đây
				// khiên chặn sạch thì không có sát thương, vai không tự thấy; giơ sẵn từ lâu thì vẫn chặn được nhưng không có dấu
				if (dungNhip(p.getTicksUsingItem(), treKhien(p))) dq2vai.VaiHiepSi.doSach(p);
				Ve.am(t.w, p.position(), SoundEvents.SHIELD_BLOCK, 1.6, 1);
				Chu.nhanh(p, "Khiên chặn được quả cầu!", ChatFormatting.GREEN);
			} else if (da.add(p.getUUID())) {
				Ve.am(t.w, p.position(), l.he.tieng(), 1, 1.2);
				l.trung(t, p);
			}
		}

		private void traLai(Cau c, ServerPlayer ai) {
			c.ve = true;
			c.ai = null;
			c.song = VE_LAU;
			t.boVat(c.khung);
			Ve.am(t.w, c.p, SoundEvents.SHIELD_BLOCK, 1.6, 1.6);
			Ve.hat(t.w, ParticleTypes.CRIT, c.p, 12, 0.3, 0.3);
			Chu.nhanh(ai, "Trả đạn về phía " + t.loai.ten + "!", ChatFormatting.GREEN); // boss nam, nữ hay quái đều gọi bằng tên
			DlNghe.viec(t, "tra_dan", ai);
		}

		private void bayVe(Cau c, int i) {
			c.v = t.bung().subtract(c.p).normalize().scale(toc * NHANH);
			Vec3 b = c.p.add(c.v);
			if (cham(c.p, b, t.boss.getBoundingBox(), NUA)) {
				trungBoss();
				go(c);
			} else if (--c.song <= 0) go(c);
			else doi(c, b, i);
		}

		private void trungBoss() {
			Vec3 o = t.bung();
			if (t.batTu > 0 || t.dangAn() || t.khienLinh > 0) { // boss bất tử, đang ẩn hay còn quái hộ vệ thì đạn trả cũng không ăn
				Ve.am(t.w, o, SoundEvents.AMETHYST_BLOCK_CHIME, 2, 0.6);
				for (ServerPlayer p : t.gan) Chu.nhanh(p, t.loai.ten + " đang không hề hấn gì, quả cầu vỡ vô ích!", ChatFormatting.GRAY);
				return;
			}
			Ve.hat(t.w, ParticleTypes.EXPLOSION, o, 3, 0.4, 0);
			Ve.am(t.w, o, SoundEvents.ANVIL_LAND, 1.4, 1.2);
			MdKyBienSauDoDoc.truMau(t, mauBoss);
		}

		private void doi(Cau c, Vec3 b, int i) {
			c.p = b;
			c.hinh.setPos(b.x, b.y, b.z);
			if (!c.ve) {
				Vec3 d = duoiKhung(b);
				c.khung.setPos(d.x, d.y, d.z);
			}
			Ve.hat(t.w, Ve.bui(c.ve ? 0xFFFFFF : l.rgb, 1.3), b, 1, 0.05, 0);
			if (i % 4 == 0) Ve.hat(t.w, l.he.hat(), b, 2, 0.2, 0.01);
			if (i % 10 == 0) Ve.am(t.w, b, SoundEvents.NOTE_BLOCK_BIT, 0.8, c.ve ? 1.8 : 0.7);
		}

		private void go(Cau c) {
			ds.remove(c);
			t.boVat(c.hinh);
			t.boVat(c.khung);
		}
	}

	private static @Nullable ServerPlayer mucTieu(Tran t) {
		if (t.muc != null && t.trongTran(t.muc)) return t.muc;
		for (ServerPlayer p : t.gan) if (t.trongTran(p)) return p;
		return null;
	}

	/** Khối trưng bày của quả cầu, phát viền màu rgb để nhìn thấy từ xa. */
	private static Entity hinh(Tran t, Vec3 c, int rgb, double co) {
		String s = "{item:{id:\"minecraft:ender_pearl\",count:1},billboard:\"center\",transformation:{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],"
			+ "translation:[0f,0f,0f],scale:" + Ve.so(co, co, co) + "},Glowing:1b,glow_color_override:" + rgb
			+ ",brightness:{sky:15,block:15},view_range:2f,teleport_duration:2,Tags:[\"" + DqBoss.VAT + "\"]}";
		return Ve.tao(t.w, EntityTypes.ITEM_DISPLAY, s, c, 0);
	}

	// ---------- Phần tính thuần, thử được ngoài game ----------
	/** Điểm ngắm trên người: giữa thân. */
	private static Vec3 tam(ServerPlayer p) {
		return p.position().add(0, p.getBbHeight() / 2, 0);
	}

	/** Chỗ cầu rời boss: trước bụng, ra khỏi thân, về phía đích. */
	static Vec3 mieng(Vec3 bung, Vec3 dich, double nuaRong) {
		return bung.add(dich.subtract(bung).normalize().scale(nuaRong + 0.6));
	}

	/** Quả cầu còn song tick thì đã phóng đi chưa (chưa phóng thì treo tại chỗ, không chạm ai). */
	static boolean daPhong(int song) {
		return song <= SONG - CHO;
	}

	/** Đáy khung nhận đòn khi tâm quả cầu ở c. */
	static Vec3 duoiKhung(Vec3 c) {
		return c.add(0, -KHUNG / 2, 0);
	}

	/** Hướng thả quả thứ k trong so quả: xoè đều hai bên đường ngắm. */
	static Vec3 huongTha(Vec3 tu, Vec3 dich, int k, int so) {
		return Mau.xoayNgang(dich.subtract(tu).normalize(), (k - (so - 1) / 2.0) * XOE);
	}

	/** Bẻ vận tốc v về hướng muon, mỗi lần không quá doToiDa độ, giữ nguyên tốc độ. */
	static Vec3 lai(Vec3 v, Vec3 muon, double doToiDa) {
		double toc = v.length();
		if (toc < 1e-6 || muon.lengthSqr() < 1e-8) return v;
		Vec3 a = v.scale(1 / toc), b = muon.normalize();
		double cos = Math.clamp(a.dot(b), -1, 1), buoc = Math.toRadians(doToiDa);
		if (Math.acos(cos) <= buoc) return b.scale(toc);
		Vec3 vuong = b.subtract(a.scale(cos));
		// đích nằm ngược hẳn sau lưng thì quay theo một trục vuông góc bất kỳ
		if (vuong.lengthSqr() < 1e-8) vuong = a.cross(Math.abs(a.y) < 0.9 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0));
		return a.scale(Math.cos(buoc)).add(vuong.normalize().scale(Math.sin(buoc))).scale(toc);
	}

	/** Quả cầu đi từ a tới b có chạm hộp không; xét cả đoạn nên bay nhanh cũng không xuyên qua. */
	static boolean cham(Vec3 a, Vec3 b, AABB hop, double nua) {
		AABB h = hop.inflate(nua);
		return h.contains(a) || h.contains(b) || h.clip(a, b).isPresent();
	}

	/** Khiên đang giơ cần mấy tick mới bắt đầu đỡ. */
	private static int treKhien(ServerPlayer p) {
		BlocksAttacks chan = p.getUseItem().get(DataComponents.BLOCKS_ATTACKS);
		return chan == null ? 0 : chan.blockDelayTicks();
	}

	/** Khiên đã đỡ được và mới giơ chừng 0,4 giây, cùng cửa với đòn thường của vai Hiệp Sĩ. */
	static boolean dungNhip(int daGio, int tre) {
		return daGio >= tre && daGio <= Math.max(8, tre + 4);
	}

	/** Khiên đã giơ (game tính sau 5 tick) và mặt quay về phía cầu bay tới. nhin: hướng nhìn ngang; bay: vận tốc của cầu. */
	static boolean chanDuoc(boolean giuKhien, Vec3 nhin, Vec3 bay) {
		return giuKhien && nhin.x * bay.x + nhin.z * bay.z <= 0;
	}
}
