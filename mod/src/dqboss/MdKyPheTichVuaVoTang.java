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
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Chữ ký của Đế Vương Vô Táng. Báo: bốn huyệt và hai mảnh bia trồi lên quanh boss; mỗi huyệt khác nhau ở màu lửa (vàng, xanh) và màu đá (trắng, đen).
 * Căng: boss lê bước theo người gần nhất, cứ một nhịp lại dừng và nện rìu quanh mình. Mỗi mảnh bia nói về một nét của huyệt đúng, ghép hai mảnh thì ra đúng một huyệt.
 * Đập nắp huyệt sai thì huyệt ấy nổ. Lật kèo: mở đúng huyệt rồi dụ boss bước vào, nó bị chôn và khuỵu. Hết giờ mà chưa chôn được thì mọi huyệt còn lại cùng vỡ.
 * Phần cho người giỏi: chôn càng sớm nó càng mất nhiều máu; đứng sẵn cho boss giẫm lên nắp rồi mới đập thì nó sụp xuống ngay.
 */
final class MdKyPheTichVuaVoTang implements MoDun {
	static final int SO_HUYET = 4;
	/** Hai nét của một huyệt: màu lửa (0 vàng, 1 xanh) và màu đá (0 trắng, 1 đen). */
	static final int LUA = 0, DA = 1, SO_NET = 2;
	static final double XA_HUYET = 6, XA_BIA = 4.5;
	/** Lại gần bia chừng này thì đọc được; boss vào gần giữa huyệt chừng này thì sụp. */
	static final double DOC = 2, SUP = 1.5;
	/** Vòng nổ của một huyệt đào nhầm và số tick báo; số tick boss đứng giơ rìu trước khi nện. */
	static final double NO_HUYET = 2.8;
	static final int BAO_HUYET = 28, GIO_RIU = 26;
	/** Sau nhịp rìu cuối, các huyệt rung chừng này tick rồi vỡ. */
	static final int VO = 30, DAI_NHAT = 280;
	/** Boss tới gần người nó theo chừng này thì thôi bước. */
	static final double SAT = 0.9;
	private static final int KHUYU = 40;
	private static final int DO = 0xE5484D, VANG = 0xFFC83D;
	private static final String[][][] BIA = {
		{{"Bia đề: Lửa canh mộ trẫm VÀNG như lúa chín.", "Bia đề: Chớ tìm trẫm bên ngọn lửa XANH.", "Bia đề: Kẻ giữ mộ thắp đèn VÀNG suốt đêm."},
			{"Bia đề: Lửa canh mộ trẫm XANH và lạnh như nước.", "Bia đề: Ngọn lửa VÀNG kia là của kẻ khác.", "Bia đề: Đêm hạ huyệt, đèn hoá màu XANH."}},
		{{"Bia đề: Đá trên đầu trẫm TRẮNG như xương.", "Bia đề: Trẫm không nằm dưới tấm đá ĐEN.", "Bia đề: Thợ đục cho trẫm một khối đá TRẮNG."},
			{"Bia đề: Đá trên đầu trẫm ĐEN như đêm.", "Bia đề: Trẫm không nằm dưới tấm đá TRẮNG.", "Bia đề: Thợ khiêng về cho trẫm một khối đá ĐEN."}}};

	@Override
	public Chieu.Dien dung(Tran t, LuotChieu l) {
		return new Dang(t, l, Mau.bao(t, l.bao));
	}

	// ---------- Phép tính ----------
	/** Số nhịp rìu vừa trong 14 giây, kể cả khi boss khai báo trước dài hơn khuôn. */
	static int soNhip(int bao, int so, int nhip) {
		return Math.max(1, Math.min(so, (DAI_NHAT - bao - VO) / nhip));
	}

	static int tong(int bao, int so, int nhip) {
		return bao + soNhip(bao, so, nhip) * nhip + VO;
	}

	/** Giá trị một nét của huyệt thứ h: bốn huyệt là đủ bốn cách ghép, nên hai mảnh bia chỉ ra đúng một huyệt. */
	static int net(int h, int net) {
		return h >> net & 1;
	}

	static String loiBia(int net, int giaTri, int cau) {
		String[] ds = BIA[net][giaTri];
		return ds[Math.floorMod(cau, ds.length)];
	}

	/** Trong vòng đỏ đã vẽ, tính theo giữa thân người. */
	static boolean trungVong(double dx, double dz, double r) {
		return Math.hypot(dx, dz) < r;
	}

	/** Đợt vỡ cuối: trong vòng rìu quanh boss, hoặc cạnh một huyệt còn lại. */
	static boolean trungVo(double x, double z, double[] boss, double tamNo, List<double[]> huyet) {
		if (trungVong(x - boss[0], z - boss[1], tamNo)) return true;
		for (double[] h : huyet) if (trungVong(x - h[0], z - h[1], NO_HUYET)) return true;
		return false;
	}

	/** Boss đang lê bước (true) hay đang đứng giơ rìu ở tick j của nhịp. */
	static boolean dangBuoc(int j, int nhip) {
		return j < nhip - GIO_RIU;
	}

	/** Bước của boss về phía người nó theo. */
	static double[] buoc(double dx, double dz, double toc) {
		double xa = Math.hypot(dx, dz);
		if (xa <= SAT) return new double[] {0, 0};
		double k = Math.min(toc, xa - SAT) / xa;
		return new double[] {dx * k, dz * k};
	}

	static boolean sup(double dx, double dz) {
		return Math.hypot(dx, dz) <= SUP;
	}

	/** Chôn sớm thì đau hơn: gấp 2 lúc vừa vào, còn 1 lúc sát giờ. */
	static double thuong(int i, int bao, int tong) {
		return 1 + Math.clamp((double) (tong - i) / (tong - bao), 0, 1);
	}

	/** Đánh đông thì nắp nặng thêm một chút, để cả đội vẫn phải đọc bia thay vì đập bừa. */
	static double suc(int nguoi) {
		return 1 / (1 + 0.4 * Math.max(0, nguoi - 1));
	}

	static double gocHuyet(double goc0, int cho) {
		return goc0 + Math.PI * 2 * cho / SO_HUYET;
	}

	/** Bia đứng ở khe giữa hai huyệt. */
	static double gocBia(double goc0, int khe) {
		return gocHuyet(goc0, khe) + Math.PI / SO_HUYET;
	}

	// ---------- Một lượt chiêu ----------
	private static final class Huyet {
		final int ma;
		final Vec3 c, dau;
		final List<Entity> hinh = new ArrayList<>(), nap = new ArrayList<>();
		double nhat;
		boolean mo, het;
		int noLuc = -1;
		@Nullable ServerPlayer ai;

		Huyet(int ma, Vec3 c, Vec3 dau) {
			this.ma = ma;
			this.c = c;
			this.dau = dau;
		}
	}

	private static final class Bia {
		final int net;
		final Vec3 c;
		boolean doc;
		@Nullable Entity hinh;

		Bia(int net, Vec3 c) {
			this.net = net;
			this.c = c;
		}
	}

	private static final class Dang implements Chieu.Dien {
		private final Tran t;
		private final LuotChieu l;
		private final int bao, nhip, so, tong, song;
		private final double tamNo, toc, canNhat, mauBoss;
		private final List<Huyet> huyet = new ArrayList<>();
		private final List<Bia> bia = new ArrayList<>();
		private final List<Entity> vet = new ArrayList<>();
		private final Set<UUID> thay = new HashSet<>();
		private Vec3 c = Vec3.ZERO, choRiu = Vec3.ZERO;
		private double goc0, suc = 1;
		private int dung, khuyu = -1;
		private @Nullable ServerPlayer theo;
		private boolean don;

		Dang(Tran t, LuotChieu l, int bao) {
			this.t = t;
			this.l = l;
			this.bao = bao;
			nhip = l.p.nguyen("nhip");
			so = soNhip(bao, l.p.nguyen("so"), nhip);
			tong = MdKyPheTichVuaVoTang.tong(bao, so, nhip);
			tamNo = l.p.so("tam_no");
			toc = l.p.so("toc");
			canNhat = l.p.nguyen("nhat");
			mauBoss = l.p.so("mau_boss");
			song = DAI_NHAT + 240;
		}

		/** Đòn vừa gây có thể làm boss chết hoặc sang giai đoạn (gai giáp): khi ấy dut() đã chạy, phần còn lại của tick phải thôi ngay. */
		private boolean conTran() {
			return !don && !t.xong && t.boss != null;
		}

		@Override
		public boolean tick(int i) {
			if (t.xong || t.boss == null) return false;
			if (khuyu >= 0) {
				if (i % 5 == 0) Ve.hat(t.w, ParticleTypes.CRIT, t.dinh(), 8, 0.6, 0.1);
				return i < khuyu + KHUYU;
			}
			if (don) return false;
			if (i == 0) moDau();
			moc(i);
			veSan(i);
			docBia(i);
			for (Huyet h : huyet) {
				xetHuyet(h, i);
				if (!conTran()) return false;
			}
			for (Huyet h : huyet) if (h.mo && !h.het && sup(t.boss.getX() - h.c.x, t.boss.getZ() - h.c.z)) return chon(h, i);
			if (i < bao) return true;
			int j = (i - bao) % nhip;
			if (i < bao + so * nhip) {
				if (dangBuoc(j, nhip)) leBuoc(j);
				else riu(j - nhip + GIO_RIU);
				return conTran();
			}
			return vo(i - bao - so * nhip);
		}

		private void moDau() {
			c = Mau.nen(t, t.boss.position());
			goc0 = t.rnd.nextDouble() * Math.PI * 2;
			suc = suc(t.gan.size());
			List<Integer> ma = new ArrayList<>(List.of(0, 1, 2, 3));
			for (int k = 0; k < SO_HUYET; k++) {
				double g = gocHuyet(goc0, k);
				Vec3 o = MdKyPheTichThuChuong.cho(t, c, g, XA_HUYET);
				huyet.add(new Huyet(ma.remove(t.rnd.nextInt(ma.size())), o, Mau.nen(t, o.add(Math.cos(g) * 1.5, 0, Math.sin(g) * 1.5))));
			}
			List<Huyet> toi = huyet.stream().filter(h -> Ve.dungDuoc(t.w, h.c)).toList(); // huyệt kẹt trong tường thì không ai tới được: không chọn làm huyệt đúng
			if (toi.isEmpty()) toi = huyet;
			dung = toi.get(t.rnd.nextInt(toi.size())).ma;
			int khe = t.rnd.nextInt(SO_HUYET), cach = 1 + t.rnd.nextInt(SO_HUYET - 1);
			for (int n = 0; n < SO_NET; n++) bia.add(new Bia(n, MdKyPheTichThuChuong.cho(t, c, gocBia(goc0, khe + n * cach), XA_BIA)));
			MdKyPheTichThuChuong.nhac(t, "Đọc hai mảnh bia, đào đúng huyệt rồi dụ nó bước vào!", ChatFormatting.GOLD);
			Ve.am(t.w, c, SoundEvents.WARDEN_ROAR, 2, 0.6);
		}

		/** Mỗi hai tick trồi một thứ: hai mảnh bia trước để người chơi có thêm thì giờ đọc, rồi tới bốn huyệt. */
		private void moc(int i) {
			if (i % 2 != 0 || i / 2 >= SO_NET + SO_HUYET) return;
			int n = i / 2;
			if (n < SO_NET) {
				Bia b = bia.get(n);
				b.hinh = t.vatBao(Ve.khoi(t.w, "chiseled_stone_bricks", b.c, 1.1), song);
				Ve.vo(t.w, b.c, Blocks.STONE_BRICKS, 1.6, 0.7);
				return;
			}
			Huyet h = huyet.get(n - SO_NET);
			String da = net(h.ma, DA) == 0 ? "smooth_quartz" : "polished_blackstone";
			for (int y = 0; y < 2; y++) h.hinh.add(t.vatBao(Ve.khoi(t.w, da, h.dau.add(0, y, 0), 1), song));
			h.hinh.add(t.vatBao(Ve.khoi(t.w, net(h.ma, LUA) == 0 ? "shroomlight" : "sea_lantern", h.dau.add(0, 2, 0), 0.6), song));
			h.nap.add(t.vatBao(Ve.khoi(t.w, da, h.c.add(0, -1.5, 0), 1.7), song));
			h.nap.add(VatCham.dat(t, h.c, 1.9, 0.9, song, (p, luc, bam) -> {
				if (don || h.mo || h.het) return; // chạy ngoài nhịp của trận nên chỉ ghi lại
				h.nhat += VatCham.nhat(bam ? 0 : luc) * suc;
				h.ai = p;
				Ve.vo(t.w, h.c, Blocks.STONE, 1.4, 0.7);
				Ve.hat(t.w, ParticleTypes.CRIT, h.c.add(0, 0.4, 0), 8, 0.5, 0.1);
			}));
			Ve.vo(t.w, h.c, Blocks.STONE, 1.6, 0.5);
			Ve.hat(t.w, ParticleTypes.CLOUD, h.c.add(0, 0.3, 0), 10, 0.6, 0.04);
		}

		private void veSan(int i) {
			if (i % 5 != 0) return;
			for (int n = 0; n < huyet.size(); n++) {
				Huyet h = huyet.get(n);
				if (h.het || i < (SO_NET + n) * 2) continue;
				Ve.hat(t.w, net(h.ma, LUA) == 0 ? ParticleTypes.FLAME : ParticleTypes.SOUL_FIRE_FLAME, h.dau.add(0, 2.9, 0), 6, 0.2, 0.3, 0.2, 0.01);
				if (h.mo) {
					Ve.vong(t.w, Ve.bui(VANG, 1.7), h.c, SUP);
					Ve.duong(t.w, ParticleTypes.END_ROD, h.c, h.c.add(0, 5, 0), 0.8);
				}
			}
			for (Bia b : bia) if (!b.doc) Ve.duong(t.w, ParticleTypes.ENCHANT, b.c.add(0, 1.2, 0), b.c.add(0, 3.5, 0), 0.4);
		}

		private void docBia(int i) {
			if (i < SO_NET * 2) return;
			for (Bia b : bia) {
				if (b.doc) continue;
				for (ServerPlayer p : t.gan) {
					if (!t.trongTran(p) || Math.abs(p.getY() - b.c.y) > 3 || !trungVong(p.getX() - b.c.x, p.getZ() - b.c.z, DOC)) continue;
					b.doc = true;
					String loi = loiBia(b.net, net(dung, b.net), t.rnd.nextInt(3));
					for (ServerPlayer q : t.gan) Chu.chat(q, loi, ChatFormatting.AQUA); // còn trong khung chat để xem lại
					MdKyPheTichThuChuong.nhac(t, loi, ChatFormatting.AQUA);
					Ve.am(t.w, b.c, SoundEvents.BOOK_PAGE_TURN, 2, 0.8);
					Ve.hat(t.w, ParticleTypes.ENCHANT, b.c.add(0, 1.4, 0), 30, 0.4, 0.5);
					if (b.hinh != null) t.boVat(b.hinh);
					break;
				}
			}
		}

		// ---------- Huyệt ----------
		private void xetHuyet(Huyet h, int i) {
			if (h.het) return;
			if (h.noLuc < 0) {
				if (h.mo || h.nhat < canNhat - 1e-6) return;
				MdKyPheTichThuChuong.bo(t, h.nap);
				if (h.ma == dung) {
					h.mo = true;
					MdKyPheTichThuChuong.dia(t, h.hinh, h.c, SUP, 0x101014, song);
					MdKyPheTichThuChuong.nhac(t, i < bao + so * nhip ? "Đúng huyệt rồi! Đứng sau huyệt, dụ nó bước vào." : "Đúng huyệt, nhưng muộn mất rồi. Tránh ra!", ChatFormatting.GREEN);
					Ve.am(t.w, h.c, SoundEvents.BELL_RESONATE, 2.5, 0.9);
					if (h.ai != null && t.gan.contains(h.ai)) DlNghe.viec(t, "mo_huyet", h.ai);
					return;
				}
				h.noLuc = i + BAO_HUYET;
				MdKyPheTichThuChuong.dia(t, h.hinh, h.c, NO_HUYET, DO, song);
				MdKyPheTichThuChuong.nhac(t, "Huyệt của người khác! Tránh ra, nó sắp nổ.", ChatFormatting.RED);
				Ve.am(t.w, h.c, SoundEvents.WARDEN_ANGRY, 2, 0.7);
				return;
			}
			int con = h.noLuc - i;
			if (con % 5 == 0) Ve.vong(t.w, Ve.bui(DO, 1.6), h.c, NO_HUYET);
			if (con % 6 == 0) Ve.am(t.w, h.c, SoundEvents.NOTE_BLOCK_BIT, 1.2, 1.6 - 1.0 * con / BAO_HUYET);
			if (con > 0) return;
			dong(h);
			no(h.c);
			for (ServerPlayer p : t.trong(h.c, NO_HUYET)) {
				if (trungVong(p.getX() - h.c.x, p.getZ() - h.c.z, NO_HUYET)) l.trung(t, p, 0.7);
				if (!conTran()) return;
			}
		}

		private void no(Vec3 o) {
			Ve.hat(t.w, ParticleTypes.EXPLOSION, o.add(0, 0.6, 0), 4, 0.8, 0);
			Ve.hat(t.w, l.he.hat(), o.add(0, 0.6, 0), 24, 1, 0.05);
			Ve.am(t.w, o, SoundEvents.MACE_SMASH_GROUND_HEAVY, 2, 0.6);
		}

		private void dong(Huyet h) {
			h.het = true;
			MdKyPheTichThuChuong.bo(t, h.hinh);
			MdKyPheTichThuChuong.bo(t, h.nap);
		}

		/** Boss đã bước vào đúng huyệt. */
		private boolean chon(Huyet h, int i) {
			ServerPlayer cong = theo != null && t.gan.contains(theo) ? theo : h.ai != null && t.gan.contains(h.ai) ? h.ai : null;
			xoaHet();
			Ve.hat(t.w, ParticleTypes.POOF, h.c.add(0, 1, 0), 40, 1, 0.08);
			Ve.vong(t.w, Ve.bui(VANG, 2), h.c, 3);
			Ve.vo(t.w, h.c, Blocks.STONE, 2.5, 0.4);
			MdKyPheTichThuChuong.matMau(t, mauBoss * thuong(i, bao, tong), cong);
			if (MdKyPheTichThuChuong.khuyu(t, "Nó sụp xuống đúng huyệt của mình! Đánh đi!")) khuyu = i;
			return khuyu >= 0;
		}

		// ---------- Boss ----------
		private void leBuoc(int j) {
			if (j == 0 || theo == null || !t.trongTran(theo)) {
				ServerPlayer cu = theo;
				theo = null;
				double gan = Double.MAX_VALUE;
				for (ServerPlayer p : t.gan) {
					double xa = p.distanceToSqr(t.boss);
					if (!t.trongTran(p) || xa >= gan) continue;
					gan = xa;
					theo = p;
				}
				if (theo == null) return;
				t.bamMuc(theo);
				if (theo != cu) Chu.nhanh(theo, "Nó đang lê bước theo bạn.", ChatFormatting.YELLOW);
			}
			Vec3 b = t.boss.position();
			double[] v = buoc(theo.getX() - b.x, theo.getZ() - b.z, toc);
			t.nhinVe(theo.position());
			Vec3 di = new Vec3(v[0], 0, v[1]);
			if (!Mau.toiMep(t, di.normalize(), di.length())) t.boss.move(MoverType.SELF, di.add(0, -0.08, 0)); // người đứng bên kia vực thì nó dừng ở mép
			if (j % 8 == 0) {
				Ve.vo(t.w, b, Blocks.GRAVEL, 1.2, 0.5);
				Ve.hat(t.w, ParticleTypes.SMOKE, b.add(0, 0.2, 0), 6, 0.5, 0.01);
			}
		}

		private void khoa(int k) {
			if (k != 0) return;
			thay.clear();
			for (ServerPlayer p : t.gan) thay.add(p.getUUID()); // vào sân sau lúc này thì chưa kịp thấy báo
			choRiu = Mau.nen(t, t.boss.position());
			MdKyPheTichThuChuong.dia(t, vet, choRiu, tamNo, DO, song);
			Ve.am(t.w, choRiu, SoundEvents.RAVAGER_ROAR, 1.6, 0.6);
		}

		/** k: tick thứ mấy từ lúc boss giơ rìu; nện ở tick cuối. */
		private void riu(int k) {
			khoa(k);
			if (k % 5 == 0) Ve.vong(t.w, Ve.bui(DO, 1.7), choRiu, tamNo);
			if (k % 6 == 0) Ve.am(t.w, choRiu, SoundEvents.NOTE_BLOCK_BIT, 1.2, 0.6 + 1.0 * k / GIO_RIU);
			if (k < GIO_RIU - 1) return;
			MdKyPheTichThuChuong.bo(t, vet);
			t.vungTay();
			no(choRiu);
			danh(0.75, List.of());
		}

		/** Hết giờ an táng: rìu và mọi huyệt còn lại vỡ cùng lúc. Trả false khi chiêu xong. */
		private boolean vo(int k) {
			khoa(k);
			if (k == 0) {
				for (Huyet h : huyet) if (!h.het && h.noLuc < 0) MdKyPheTichThuChuong.dia(t, vet, h.c, NO_HUYET, DO, song);
				MdKyPheTichThuChuong.nhac(t, "Hết giờ an táng! Tránh xa nó và mọi huyệt.", ChatFormatting.RED);
			}
			if (k % 5 == 0) {
				Ve.vong(t.w, Ve.bui(DO, 1.7), choRiu, tamNo);
				for (Huyet h : huyet) if (!h.het) Ve.vong(t.w, Ve.bui(DO, 1.7), h.c, NO_HUYET);
			}
			if (k % 6 == 0) Ve.am(t.w, choRiu, SoundEvents.WARDEN_HEARTBEAT, 3, 0.7 + 0.8 * k / VO);
			if (k < VO - 1) return true;
			List<double[]> con = new ArrayList<>();
			for (Huyet h : huyet) if (!h.het) {
				con.add(new double[] {h.c.x, h.c.z});
				no(h.c);
			}
			t.vungTay();
			no(choRiu);
			danh(1, con);
			xoaHet();
			return false;
		}

		private void danh(double nhan, List<double[]> them) {
			t.tqVung();
			double[] b = {choRiu.x, choRiu.z};
			for (ServerPlayer p : List.copyOf(t.gan)) {
				if (!thay.contains(p.getUUID()) || !t.trongTran(p) || Math.abs(p.getY() - choRiu.y) > 5 || !trungVo(p.getX(), p.getZ(), b, tamNo, them)) continue;
				l.trung(t, p, nhan);
				if (!conTran()) return;
			}
		}

		private void xoaHet() {
			don = true;
			for (Huyet h : huyet) dong(h);
			for (Bia b : bia) if (b.hinh != null) t.boVat(b.hinh);
			MdKyPheTichThuChuong.bo(t, vet);
		}

		@Override
		public void dut() {
			xoaHet();
			khuyu = -1;
		}
	}
}
