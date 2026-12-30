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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * Giấc ngủ đông, chiêu ký tên của Cổ Long Vạn Niên. Báo: rồng hạ xuống giữa sân, băng khép quanh thân, các lò sưởi cổ trồi lên. Căng: ai cũng lạnh dần, đầy
 * thì cóng và mất máu; đánh vào lò để thắp hay dập, đứng cạnh lò cháy thì ấm lại, nhưng lò nào đang cháy cũng làm tan băng giam rồng, lò sát rồng tan gấp
 * đôi. Lật kèo: hết giờ mà băng còn thì khối băng siết lấy rồng, còn càng nhiều nó càng đau; băng tan hết sớm thì nó phá băng, chỉ sát lò mới yên.
 */
final class MdKyNuiBangCoLong implements MoDun {
	static final int LANH_DAY = 100;
	/** Đang lạnh cóng mà vào cạnh lò thì bấy nhiêu tick là ấm hẳn; cóng xong lạnh còn chừng này. */
	static final int SUOI = 30, SAU_CONG = 50;
	/** Từ lúc băng vỡ tới lúc rồng bung cánh: mọi lò tự bùng lên, đủ để đi bộ tới lò gần nhất. */
	static final int BUNG = 50;
	/** Lò xa đứng ngoài lò gần bấy nhiêu khối. */
	static final double LECH_XA = 4;
	/** Rồng bung cánh thì gió rét quét tới bấy nhiêu khối quanh tâm sân, đúng bằng vòng ranh vẽ trên nền. */
	static final double TAM_NO = 26;
	static final int SO_BANG = 8, KHUYU = 36;
	/** Mỗi lò cháy được bấy nhiêu tick rồi tàn hẳn. */
	private static final int CUI = 70;
	private static final int KHOA_GO = 8, QUEN_SAN = 40, GIU_LOI = 30, GIU_RIENG = 25, SUONG_MAT = 80;
	private static final int CAM = 0xFF9E40, TRANG = 0xFFFFFF;

	@Override
	public Chieu.Dien dung(Tran t, LuotChieu l) {
		return new Luot(t, l, Mau.bao(t, l.bao));
	}

	// ---------- Phép tính ----------
	/** Độ lạnh của một người sau một tick; day: số tick từ ấm tới cóng. */
	static double lanh(double cu, boolean am, int day) {
		return am ? Math.max(0, cu - (double) LANH_DAY / SUOI) : Math.min(LANH_DAY, cu + (double) LANH_DAY / day);
	}

	/** Đứng trong vòng ấm của lò cách mình (dx, dz). Lệch 0,3 khối về phía người chơi. */
	static boolean trongAm(double dx, double dz, double banKinh) {
		return Math.hypot(dx, dz) <= banKinh + 0.3;
	}

	/** Chỗ cách tâm sân (dx, dz) có bị gió rét quét tới không. */
	static boolean trongNo(double dx, double dz) {
		return Math.hypot(dx, dz) <= TAM_NO;
	}

	/** Tốc bay (đưa vào Tran.luot) để rồng ở xa mấy cũng về tới giữa sân trong lúc báo. */
	static double tocVe(double xa) {
		return Math.clamp(xa * 0.07, 0.6, 3);
	}

	/** Lò chẵn đứng gần rồng, lò lẻ đứng xa. */
	static boolean loGan(int k) {
		return k % 2 == 0;
	}

	/** Chỗ lò thứ k, tính từ tâm sân. */
	static double[] choLo(int k, int so, double goc, double xaGan) {
		double g = goc + Math.PI * 2 * k / so, r = loGan(k) ? xaGan : xaGan + LECH_XA;
		return new double[] {Math.cos(g) * r, Math.sin(g) * r};
	}

	/** Phần băng còn lại (1 là nguyên) sau một tick có bấy nhiêu lò đang cháy; bang: số tick một lò xa cháy một mình thì tan hết. */
	static double tan(double con, int loGan, int loXa, int bang) {
		return Math.max(0, con - (loXa + 2.0 * loGan) / bang);
	}

	/** Người bị cóng mất hơi ấm vào khối băng: cả đội cùng cóng một lượt thì tan bằng một người cóng khi đi một mình. */
	static double congTan(double con, int nguoi) {
		return Math.max(0, con - 0.35 / Math.max(1, nguoi));
	}

	static int khoiBang(double con) {
		return Math.clamp((int) Math.ceil(con * SO_BANG - 1e-9), 0, SO_BANG);
	}

	/** Băng còn từ chừng này trở lên thì rồng choáng hẳn, ít hơn thì chỉ đau. */
	static boolean duChoang(double con) {
		return con >= 0.4;
	}

	static double mauMat(double con, double mauBoss) {
		return mauBoss * Math.clamp(con, 0, 1);
	}

	/** Dài nhất có thể: băng vỡ đúng tick cuối, hoặc rồng choáng tại chỗ. */
	static int tong(int bao, int lau) {
		return bao + lau + Math.max(BUNG, KHUYU);
	}

	// ---------- Phần chung của hai chiêu ký tên vùng Núi Băng ----------
	/** Boss mất một phần máu tối đa, không bao giờ chết vì việc này. */
	static void matMau(Tran t, double phan) {
		if (t.xong || t.boss == null || !t.boss.isAlive() || !(phan > 0)) return;
		float cu = t.boss.getHealth();
		t.boss.setHealth(Math.min(cu, Math.max(1, (float) (cu - t.boss.getMaxHealth() * phan))));
		Ve.hat(t.w, ParticleTypes.CRIT, t.bung(), 24, 0.8, 0.3);
	}

	/** Sàn đứng được gần chỗ (dx, dz) tính từ tâm: dò vào trong, ra ngoài rồi xoay dần; không có chỗ nào thì trả đúng chỗ đã định. */
	static Vec3 cho(Tran t, Vec3 tam, double dx, double dz) {
		Vec3 v = new Vec3(dx, 0, dz);
		for (double goc : new double[] {0, 12, -12, 24, -24}) for (double nhan : new double[] {1, 0.85, 1.12, 0.7}) {
			Vec3 c = Mau.nen(t, tam.add(Mau.xoayNgang(v, goc).scale(nhan)));
			if (Math.abs(c.y - tam.y) < 3 && Ve.dungDuoc(t.w, c)) return c;
		}
		return Mau.nen(t, tam.add(v));
	}

	/** Dòng lớn trên thanh đồ cho cả sân. */
	static void nhac(Tran t, String loi, ChatFormatting mau) {
		for (ServerPlayer p : t.gan) Chu.nhanh(p, loi, mau);
	}

	// ---------- Diễn ----------
	private static final class Lo {
		final Vec3 c;
		final boolean gan;
		final List<Entity> vat = new ArrayList<>(), lua = new ArrayList<>();
		boolean chay, tan, go;
		int cui = CUI, moKhoa;

		Lo(Vec3 c, boolean gan) {
			this.c = c;
			this.gan = gan;
		}
	}

	private static final class Luot implements Chieu.Dien {
		private final Tran t;
		private final LuotChieu l;
		private final int bao, lau, day, bang, soLo;
		private final double xa, am, mauBoss;
		private final List<Lo> lo = new ArrayList<>();
		private final List<Entity> vo = new ArrayList<>();
		private final Map<UUID, Double> lanh = new HashMap<>();
		private final Map<UUID, Integer> gap = new HashMap<>();
		/** Tới tick nào thì thôi giữ dòng nhắc riêng của từng người. */
		private final Map<UUID, Integer> yenRieng = new HashMap<>();
		private Vec3 tam = Vec3.ZERO;
		private double goc, toc = 0.6, con = 1;
		private int nay, lucVo = -1, khuyu = -1, yenLoi;
		private boolean don;

		Luot(Tran t, LuotChieu l, int bao) {
			this.t = t;
			this.l = l;
			this.bao = bao;
			lau = l.p.nguyen("lau");
			day = l.p.nguyen("day");
			bang = l.p.nguyen("bang");
			soLo = l.p.nguyen("lo");
			xa = l.p.so("xa");
			am = l.p.so("am");
			mauBoss = l.p.so("mau_boss");
		}

		@Override
		public boolean tick(int i) {
			nay = i;
			if (t.xong || t.boss == null) return false;
			if (khuyu >= 0) { // công tắc cách phá đang tắt: rồng vẫn nằm im tại chỗ một lúc cho người chơi đánh
				if (i % 5 == 0) Ve.hat(t.w, ParticleTypes.CRIT, t.dinh(), 8, 0.6, 0.1);
				return i < khuyu + KHUYU;
			}
			if (don) return false;
			if (i == 0) mo();
			for (ServerPlayer p : t.gan) gap.putIfAbsent(p.getUUID(), i);
			t.luot(tam.add(0, 1, 0), toc); // giữ rồng giữa sân suốt chiêu: lò gần, lò xa và khối băng đều tính từ đây
			if (i < bao) {
				dungSan(i);
				veLo(i);
				veVo();
				return true;
			}
			if (lucVo >= 0) return voBang(i - lucVo);
			if (i >= bao + lau) return siet();
			if (i == bao) {
				noi("Rét tới rồi! Lạnh quá thì đánh vào lò để thắp.", ChatFormatting.AQUA);
				Ve.am(t.w, tam, SoundEvents.PLAYER_HURT_FREEZE, 2, 0.5);
			}
			chayLo();
			if (!nguoiLanh(i)) return false;
			veLo(i);
			veVo();
			if (con <= 0) nutVo();
			return true;
		}

		private void mo() {
			tam = Mau.nen(t, t.nha);
			toc = tocVe(t.boss.position().distanceTo(tam));
			goc = t.rnd.nextDouble() * Math.PI * 2;
			noi("Rồng cuộn mình vào băng. Lò cháy sưởi ấm bạn, nhưng làm tan băng giam nó!", ChatFormatting.GOLD);
			Ve.am(t.w, tam, SoundEvents.ENDER_DRAGON_GROWL, 2.5, 0.5);
			Ve.tranPhap(t, tam, 3, l.rgb, bao);
		}

		/** Rải việc tạo vật: mỗi ba tick một lò, rồi mỗi hai tick một khối băng quanh thân rồng. */
		private void dungSan(int i) {
			if (i % 3 == 0 && i / 3 < soLo) {
				int k = i / 3;
				double[] v = choLo(k, soLo, goc, xa);
				Lo o = new Lo(cho(t, tam, v[0], v[1]), loGan(k));
				int song = tong(bao, lau) + 20;
				o.vat.add(t.vat(Ve.khoi(t.w, o.gan ? "chiseled_deepslate" : "chiseled_stone_bricks", o.c, 1.1), song));
				o.vat.add(VatCham.dat(t, o.c, 1.5, 2, song, (p, luc, bam) -> go(o, p)));
				lo.add(o);
				Ve.vo(t.w, o.c, Blocks.STONE, 1.4, 0.7);
				Ve.hat(t.w, ParticleTypes.CLOUD, o.c.add(0, 0.4, 0), 8, 0.4, 0.03);
			}
			int b = i - soLo * 3;
			if (b >= 0 && b % 2 == 0 && b / 2 < SO_BANG) {
				vo.add(t.vat(Ve.khoi(t.w, b % 4 == 0 ? "ice" : "blue_ice", t.boss.position(), 1.5), tong(bao, lau) + 20));
				Ve.vo(t.w, t.boss.position(), Blocks.ICE, 1.2, 0.6 + 0.05 * b);
			}
			if (i % 6 == 0) Ve.am(t.w, tam, SoundEvents.NOTE_BLOCK_BIT, 1, 0.6 + 1.0 * i / bao);
			if (i % 4 == 0) Ve.vong(t.w, ParticleTypes.SNOWFLAKE, tam, 14 - 11.0 * i / bao);
		}

		/** Tới ngoài nhịp của trận nên chỉ ghi lại, chayLo mới thắp hay dập. */
		private void go(Lo o, ServerPlayer p) {
			if (don || lucVo >= 0 || !t.trongTran(p)) return;
			if (nay < bao) Chu.nhanh(p, "Lò còn đóng băng, chờ rét tới đã", ChatFormatting.GRAY);
			else if (o.tan) rieng(p, "Lò này tàn hẳn rồi, thắp lò khác đi", ChatFormatting.GRAY);
			else if (nay >= o.moKhoa && !o.go) {
				o.go = true;
				if (!o.chay) rieng(p, "Lò bén lửa! Ấm rồi thì đánh lần nữa để dập", ChatFormatting.GOLD);
			}
		}

		private void chayLo() {
			int gan = 0, xa = 0;
			for (Lo o : lo) {
				if (o.go) {
					o.go = false;
					o.moKhoa = nay + KHOA_GO;
					if (o.chay) dap(o);
					else thap(o);
				}
				if (!o.chay) continue;
				if (--o.cui <= 0) {
					o.tan = true;
					for (ServerPlayer p : t.gan) if (sat(o, p)) rieng(p, "Lò này cháy hết củi rồi!", ChatFormatting.YELLOW);
					dap(o);
					continue;
				}
				if (o.gan) gan++;
				else xa++;
			}
			con = tan(con, gan, xa, bang);
		}

		private void thap(Lo o) {
			if (o.chay) return;
			o.chay = true;
			int song = tong(bao, lau) + 20 - nay;
			o.lua.add(t.vat(Ve.khoi(t.w, "campfire", o.c.add(0, 1.1, 0), 1), song));
			double canh = am * 1.55;
			for (int j = 0; j < 2; j++) { // vòng ấm trên nền, cùng cỡ với vòng tính đòn
				Vec3 h = Mau.xoayNgang(new Vec3(0, 0, 1), 45 * j);
				o.lua.add(t.vatBao(Ve.dai(t.w, o.c.add(0, 0.015 * j, 0).subtract(h.scale(canh / 2)), Ve.yaw(h), canh, canh, CAM), song));
			}
			Ve.am(t.w, o.c, SoundEvents.FIRECHARGE_USE, 1.2, 0.8);
			Ve.hat(t.w, ParticleTypes.FLAME, o.c.add(0, 1.5, 0), 16, 0.4, 0.04);
		}

		private void dap(Lo o) {
			o.chay = false;
			o.lua.forEach(t::boVat);
			o.lua.clear();
			Ve.am(t.w, o.c, SoundEvents.FIRE_EXTINGUISH, 1, o.tan ? 0.6 : 1.2);
			Ve.hat(t.w, ParticleTypes.LARGE_SMOKE, o.c.add(0, 1.4, 0), 10, 0.3, 0.02);
		}

		private boolean trongAm(ServerPlayer p) {
			for (Lo o : lo) if (o.chay && sat(o, p)) return true;
			return false;
		}

		private boolean sat(Lo o, ServerPlayer p) {
			return Math.abs(p.getY() - o.c.y) < 4 && MdKyNuiBangCoLong.trongAm(p.getX() - o.c.x, p.getZ() - o.c.z, am);
		}

		/** Trả false nếu trận vừa hết giữa chừng. */
		private boolean nguoiLanh(int i) {
			for (ServerPlayer p : List.copyOf(t.gan)) {
				if (!t.trongTran(p)) continue;
				double cu = lanh.getOrDefault(p.getUUID(), 0.0);
				double moi = lanh(cu, trongAm(p), day);
				if (moi >= LANH_DAY) {
					moi = SAU_CONG;
					con = congTan(con, t.gan.size());
					Ve.am(t.w, p.position(), SoundEvents.PLAYER_HURT_FREEZE, 1.4, 0.7);
					Ve.hat(t.w, ParticleTypes.SNOWFLAKE, p.position().add(0, 1, 0), 24, 0.4, 0.06);
					Ve.duong(t.w, l.he.hat(), p.position().add(0, 1, 0), t.bung(), 0.8);
					rieng(p, "Cóng rồi! Hơi ấm của bạn đang làm tan băng giam nó", ChatFormatting.RED);
					l.trung(t, p, 0.5);
					if (don || t.xong || t.boss == null) return false; // gai giáp có thể làm boss đổi giai đoạn: chiêu đã bị cắt và dọn
				}
				lanh.put(p.getUUID(), moi);
				int suong = (int) (SUONG_MAT * moi / LANH_DAY); // sương viền màn hình, dưới ngưỡng game tự gây sát thương
				if (p.getTicksFrozen() < suong) p.setTicksFrozen(suong);
				boolean gap = moi >= 65 && moi >= cu;
				if (gap && i % 10 == 0) Ve.am(t.w, p.position(), SoundEvents.WARDEN_HEARTBEAT, 1.5, 0.8 + moi / 200);
				if (i % 10 == 0 && i >= yenLoi && i >= yenRieng.getOrDefault(p.getUUID(), 0)) Chu.nhanh(p, (gap ? "Sắp cóng! " : "") + "Lạnh " + (int) moi + "% · Băng giam còn " + (int) Math.ceil(con * 100) + "%",
					gap ? ChatFormatting.RED : moi >= 35 ? ChatFormatting.YELLOW : ChatFormatting.AQUA);
			}
			return true;
		}

		private void veLo(int i) {
			if (i % 4 != 0) return;
			for (Lo o : lo) {
				if (!o.chay) {
					if (!o.tan) Ve.hat(t.w, Ve.bui(o.gan ? 0xFF6D3A : 0xFFD180, 1.2), o.c.add(0, 1.5, 0), 2, 0.2, 0);
					continue;
				}
				Ve.vong(t.w, Ve.bui(CAM, 1.5), o.c, am);
				Ve.hat(t.w, ParticleTypes.FLAME, o.c.add(0, 1.6, 0), 4, 0.25, 0.02);
				if (i % 8 == 0 && lucVo < 0 && i >= bao) Ve.duong(t.w, Ve.bui(0xFF6D3A, o.gan ? 2 : 1), o.c.add(0, 1.5, 0), t.bung(), 0.9); // dây hơi nóng, lò gần dày gấp đôi
			}
		}

		/** Số khối băng quanh thân bằng đúng phần băng còn lại. */
		private void veVo() {
			int n = nay < bao ? vo.size() : khoiBang(con);
			while (vo.size() > n) {
				Entity e = vo.removeLast();
				Ve.hat(t.w, ParticleTypes.SPLASH, e.position().add(0, 0.5, 0), 16, 0.4, 0.1);
				Ve.vo(t.w, e.position(), Blocks.ICE, 1.6, 0.8);
				t.boVat(e);
			}
			if (nay % 2 != 0) return;
			Vec3 b = t.boss.position();
			double r = t.boss.getBbWidth() / 2 + 0.6;
			for (int k = 0; k < vo.size(); k++) {
				double g = goc + Math.PI * 2 * k / SO_BANG;
				vo.get(k).setPos(b.x + Math.cos(g) * r, b.y - 0.6 + 0.9 * (k % 2), b.z + Math.sin(g) * r);
			}
		}

		private void nutVo() {
			lucVo = nay;
			for (Lo o : lo) thap(o);
			noi("Băng tan hết, nó sắp bung cánh! Nép sát một lò!", ChatFormatting.RED);
			Ve.am(t.w, tam, SoundEvents.ENDER_DRAGON_GROWL, 3, 0.9);
		}

		/** Rồng phá băng: mọi lò còn sáng tới lúc nổ nên luôn có chỗ nép. */
		private boolean voBang(int k) {
			if (k < BUNG) {
				veLo(nay);
				if (k % 4 == 0) Ve.vong(t.w, Ve.bui(k % 8 == 0 ? l.rgb : TRANG, 2), t.boss.position(), 14 - 12.0 * k / BUNG);
				if (k % 8 == 0) Ve.vong(t.w, Ve.bui(l.rgb, 2.5), tam, TAM_NO); // ranh của luồng gió rét
				if (k % 6 == 0) Ve.am(t.w, tam, SoundEvents.NOTE_BLOCK_BIT, 1.4, 0.6 + 1.1 * k / BUNG);
				if (k == BUNG / 2) noi("Nép sát một lò!", ChatFormatting.RED);
				return true;
			}
			t.vungTay();
			t.tqVung();
			Vec3 b = t.boss.position();
			Ve.am(t.w, b, l.he.tieng(), 2, 0.6);
			Ve.vo(t.w, b, Blocks.GLASS, 3, 0.5);
			for (double r = 2; r <= TAM_NO; r += 4) Ve.vong(t.w, r % 8 == 2 ? ParticleTypes.CLOUD : l.he.hat(), tam.add(0, 0.6, 0), r);
			for (ServerPlayer p : List.copyOf(t.gan)) {
				if (!t.trongTran(p) || trongAm(p) || !trongNo(p.getX() - tam.x, p.getZ() - tam.z) || nay - gap.getOrDefault(p.getUUID(), nay) < QUEN_SAN) continue;
				Ve.hat(t.w, ParticleTypes.SNOWFLAKE, p.position().add(0, 1, 0), 20, 0.5, 0.06);
				l.trung(t, p);
				if (don || t.xong || t.boss == null) return false; // đã dọn lò mà xét tiếp thì người nép đúng chỗ cũng trúng
			}
			dut();
			return false;
		}

		/** Hết giờ mà băng còn: băng khép chặt vào chính con rồng. */
		private boolean siet() {
			double du = con;
			dut();
			Vec3 b = t.bung();
			Ve.hat(t.w, ParticleTypes.SNOWFLAKE, b, 60, 1.5, 0.1);
			Ve.vo(t.w, b, Blocks.BLUE_ICE, 3, 0.5);
			matMau(t, mauMat(du, mauBoss));
			if (!duChoang(du)) {
				nhac(t, "Băng còn mỏng quá, nó vùng ra được. Lần sau dập lò sớm hơn!", ChatFormatting.YELLOW);
				return false;
			}
			String loi = "Băng siết chặt, nó cứng đờ rồi! Đánh đi!";
			Ve.am(t.w, b, SoundEvents.RAVAGER_STUNNED, 2, 0.6);
			if (t.pha(60, loi, null)) return false;
			nhac(t, loi, ChatFormatting.GREEN);
			khuyu = nay;
			return true;
		}

		/** Lời gọi việc: giữ thanh đồ một lúc trước khi số đo lạnh hiện lại. */
		private void noi(String s, ChatFormatting mau) {
			yenLoi = nay + GIU_LOI;
			nhac(t, s, mau);
		}

		/** Dòng nhắc cho một người, giữ đủ lâu để đọc. */
		private void rieng(ServerPlayer p, String s, ChatFormatting mau) {
			yenRieng.put(p.getUUID(), nay + GIU_RIENG);
			Chu.nhanh(p, s, mau);
		}

		@Override
		public void dut() {
			don = true;
			khuyu = -1;
			for (Lo o : lo) {
				o.lua.forEach(t::boVat);
				o.vat.forEach(t::boVat);
			}
			lo.clear();
			vo.forEach(t::boVat);
			vo.clear();
			for (ServerPlayer p : t.gan) if (lanh.containsKey(p.getUUID()) && p.getTicksFrozen() <= SUONG_MAT) p.setTicksFrozen(0);
			lanh.clear();
		}
	}
}
