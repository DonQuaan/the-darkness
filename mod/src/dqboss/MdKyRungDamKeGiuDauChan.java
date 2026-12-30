package dqboss;

import dq2nen.Chu;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * Chữ ký của Kẻ Giữ Dấu Chân. Báo: rừng ghi từng bước của mỗi người thành vệt màu riêng. Căng: hai cái bóng lần lượt đi lại đúng đường ấy, chậm hơn
 * chủ một quãng cố định; đứng lì hay vòng về đúng lúc bóng tới là đâm vào chính mình. Vòng lá mục giữ mọi người trong sân nên phải biết uốn đường.
 * Lật kèo: bóng tan, cả con đường đã đi sáng lên rồi nổ, chỉ chỗ chính mình chưa từng giẫm là yên. Ai dắt được bóng hay con đường
 * của mình xuyên qua thân boss thì nó đau; đủ số lần thì nó đứng sững. Quá khứ của người nào chỉ hại người ấy.
 */
final class MdKyRungDamKeGiuDauChan implements MoDun {
	static final int SO_BONG = 2, KET = 10;
	/** Mỗi người tối đa bấy nhiêu dải trên sàn; nhiều người hơn mức này thì rừng chỉ kịp nhớ chừng ấy người. */
	static final int DAI_MOI_NGUOI = 14, NGUOI_NHIEU_NHAT = 6;
	/** Bóng gần chủ dưới chừng này là đâm trúng. */
	static final double CHAM = 0.9;
	/** Một tick mà dời quá chừng này là dịch chuyển: rừng mất dấu quãng ấy, không nối vệt qua. */
	static final double NHAY_COC = 1.6;
	private static final int DUNG_CHO = 16, KHUYU = 40;
	private static final int[] MAU = {0xFFC83D, 0x4FC3F7, 0xF06EAA, 0x7ED957, 0xFF8A3D, 0xE0E0E0};
	private static final String[] DAU = {"yellow_concrete", "light_blue_concrete", "pink_concrete", "lime_concrete", "orange_concrete", "white_concrete"};
	private static final String[] TEN = {"vàng", "xanh lam", "hồng", "xanh lục", "cam", "trắng"};

	@Override
	public Chieu.Dien dung(Tran t, LuotChieu l) {
		return new Lan(t, l, Mau.bao(t, l.bao));
	}

	// ---------- Phép tính ----------
	/** Điểm của đường đi là {x, z}, mỗi tick một điểm. Chỉ số điểm mà bóng thứ g (từ 0) đang đứng khi đường đã dài n điểm; âm là bóng chưa đi. */
	static int cho(int n, int g, int tre) {
		return n - 1 - tre * (g + 1);
	}

	static boolean dam(double[] nguoi, double[] bong) {
		return Math.hypot(nguoi[0] - bong[0], nguoi[1] - bong[1]) < CHAM;
	}

	static double xaDoan(double x, double z, double[] a, double[] b) {
		double dx = b[0] - a[0], dz = b[1] - a[1], dai = dx * dx + dz * dz;
		double k = dai < 1e-9 ? 0 : Math.clamp(((x - a[0]) * dx + (z - a[1]) * dz) / dai, 0, 1);
		return Math.hypot(x - a[0] - k * dx, z - a[1] - k * dz);
	}

	/** Lúc con đường cũ nổ: đứng trên dải nào thì trúng. Dải vẽ rộng đúng rong mỗi bên, lệch 0,1 khối về phía người chơi. */
	static boolean trung(double x, double z, List<double[][]> dai, double rong) {
		for (double[][] d : dai) if (xaDoan(x, z, d[0], d[1]) < rong - 0.1) return true;
		return false;
	}

	/** Con đường gọn thành tối đa toiDa đoạn thẳng {đầu, cuối}; đòn và hình cùng dùng các đoạn này nên thấy sao trúng vậy. Quãng dịch chuyển bị bỏ. */
	static List<double[][]> gon(List<double[]> duong, int toiDa) {
		List<double[][]> ra = new ArrayList<>();
		for (double sai = 0.3; sai < 60; sai *= 1.4) {
			ra.clear();
			int dau = 0;
			for (int k = 1; k <= duong.size(); k++) {
				if (k < duong.size() && buoc(duong, k) <= NHAY_COC) continue;
				chia(duong, dau, k - 1, sai, ra);
				dau = k;
			}
			if (ra.size() <= toiDa) return ra;
		}
		return new ArrayList<>(ra.subList(ra.size() - toiDa, ra.size())); // dịch chuyển quá nhiều lần: chỉ nhớ các quãng cuối
	}

	private static double buoc(List<double[]> duong, int k) {
		return Math.hypot(duong.get(k)[0] - duong.get(k - 1)[0], duong.get(k)[1] - duong.get(k - 1)[1]);
	}

	private static void chia(List<double[]> duong, int a, int b, double sai, List<double[][]> ra) {
		double xa = sai;
		int giua = -1;
		for (int k = a + 1; k < b; k++) {
			double d = xaDoan(duong.get(k)[0], duong.get(k)[1], duong.get(a), duong.get(b));
			if (d <= xa) continue;
			xa = d;
			giua = k;
		}
		if (giua < 0) {
			ra.add(new double[][] {duong.get(a), duong.get(b)});
			return;
		}
		chia(duong, a, giua, sai, ra);
		chia(duong, giua, b, sai, ra);
	}

	/** Dải thò thêm mỗi đầu đoạn: phải trùm được đầu tròn của vùng nổ. */
	static double tho(double rong) {
		return rong;
	}

	/** Con đường có đi từ ngoài vào sát thân boss rồi lại ra không: đứng cạnh boss lúc rừng bắt đầu nhớ thì chưa tính là dắt xuyên qua. */
	static boolean xuyen(List<double[]> duong, double x, double z, double r) {
		int nac = 0; // 0 chưa ở ngoài, 1 đã ở ngoài, 2 đã vào
		for (double[] d : duong) {
			boolean trong = Math.hypot(d[0] - x, d[1] - z) < r;
			if (nac == 0 && !trong) nac = 1;
			else if (nac == 1 && trong) nac = 2;
			else if (nac == 2 && !trong) return true;
		}
		return false;
	}

	/** Số lần quá khứ phải xuyên qua boss để nó đứng sững: một mình hai lần (một lượt chạy sớm đủ cho cả hai bóng), thêm hai người thì thêm một. */
	static int can(int nguoi) {
		return 2 + Math.max(0, nguoi - 1) / 2;
	}

	static int khoa(int tre, int lau) {
		return tre + lau;
	}

	static int tong(int tre, int lau, int chot) {
		return khoa(tre, lau) + chot + KET;
	}

	/** Vòng lá mục chỉ quất người sau bấy nhiêu tick kể từ lúc rừng bắt đầu nhớ người ấy: người đứng xa cũng kịp chạy vào. */
	static int choVong(int tre) {
		return tre + 40;
	}

	// ---------- Diễn ----------
	/** Một người và quá khứ của họ. */
	private static final class Vet {
		final ServerPlayer p;
		final int so;
		/** {x, z, y} từng tick. */
		final List<double[]> duong = new ArrayList<>();
		final List<List<Entity>> hinh = List.of(new ArrayList<>(), new ArrayList<>());
		final boolean[] tan = new boolean[SO_BONG];
		/** Bóng đã từng ra khỏi thân boss: chỉ khi ấy đi vào mới tính. Mỗi bóng tính một lần, kẻo đi rập rình ở mép thân là rút máu boss liên tục. */
		final boolean[] ngoaiBoss = new boolean[SO_BONG], daXuyen = new boolean[SO_BONG];
		List<double[][]> dai = List.of();
		final List<Entity> nen = new ArrayList<>();
		int ngoaiVong;

		Vet(ServerPlayer p, int so) {
			this.p = p;
			this.so = so;
		}
	}

	private static final class Lan implements Chieu.Dien {
		private final Tran t;
		private final LuotChieu l;
		private final int bao, tre, khoa, chot;
		private final double vong, rong, mauBoss;
		private final List<Vet> ds = new ArrayList<>();
		private Vec3 tam = Vec3.ZERO;
		private int xuyen, khuyu = -1;
		private boolean don;

		Lan(Tran t, LuotChieu l, int bao) {
			this.t = t;
			this.l = l;
			this.bao = bao;
			tre = Math.max(bao, l.p.nguyen("tre"));
			khoa = khoa(tre, l.p.nguyen("lau"));
			chot = l.p.nguyen("chot");
			vong = l.p.so("vong");
			rong = l.p.so("rong");
			mauBoss = l.p.so("mau_boss");
		}

		@Override
		public boolean tick(int i) {
			if (don && khuyu < 0 || t.xong || t.boss == null) return false;
			if (khuyu >= 0) { // công tắc cách phá đang tắt: boss vẫn đứng sững tại chỗ một lúc cho người chơi đánh
				if (i % 5 == 0) Ve.hat(t.w, ParticleTypes.CRIT, t.dinh(), 8, 0.6, 0.1);
				return i < khuyu + KHUYU;
			}
			if (i == 0) {
				tam = Mau.nen(t, t.boss.position());
				Ve.am(t.w, tam, SoundEvents.WARDEN_HEARTBEAT, 2.5, 0.7);
			}
			if (i < khoa) {
				nhanNguoi(i);
				if (i < bao && i % 8 == 0) Ve.am(t.w, tam, SoundEvents.NOTE_BLOCK_BIT, 1.2, 0.6 + 0.9 * i / bao);
				if (i == tre) {
					t.vungTay();
					Ve.am(t.w, tam, SoundEvents.WARDEN_EMERGE, 1.6, 1.4);
				}
				for (Vet v : List.copyOf(ds)) {
					Vec3 c = v.p.position();
					v.duong.add(new double[] {c.x, c.z, c.y});
					veDuong(v, i);
					for (int g = 0; g < SO_BONG; g++) if (!v.tan[g] && !bong(v, g, i)) return cat();
					if (!xetVong(v)) return cat();
				}
				if (i % 4 == 0) Ve.vong(t.w, Ve.bui(l.rgb, 1.8), tam, vong);
				return true;
			}
			locNguoi();
			int k = i - khoa;
			if (k < chot) {
				sangDuong(k);
				return true;
			}
			if (k == chot && !noDuong()) return cat();
			return k < chot + KET || ket(i);
		}

		/** Đòn vừa rồi làm trận kết thúc hoặc chiêu bị cắt. */
		private boolean cat() {
			xoaHet();
			return false;
		}

		/** Người vừa vào sân được rừng bắt đầu nhớ từ lúc ấy, nên bóng của họ cũng đi muộn đúng bấy nhiêu. */
		private void nhanNguoi(int i) {
			locNguoi();
			if (i > khoa - tre) return;
			for (ServerPlayer p : t.gan) {
				if (ds.size() >= NGUOI_NHIEU_NHAT) return;
				if (!t.trongTran(p) || ds.stream().anyMatch(v -> v.p == p)) continue;
				int so = 0;
				while (coSo(so)) so++;
				ds.add(new Vet(p, so));
				Ve.am(t.w, p.position(), SoundEvents.SCULK_CLICKING, 1.2, 0.8);
			}
		}

		private boolean coSo(int so) {
			for (Vet v : ds) if (v.so == so) return true;
			return false;
		}

		/** Chết, gục, thoát, sang chiều khác hay hồi sinh thành thân mới: quá khứ của người ấy tan. */
		private void locNguoi() {
			for (Iterator<Vet> x = ds.iterator(); x.hasNext();) {
				Vet v = x.next();
				if (t.gan.contains(v.p) && t.trongTran(v.p)) continue;
				xoa(v);
				x.remove();
			}
		}

		private void veDuong(Vet v, int i) {
			int n = v.duong.size();
			if (n == 10) Chu.nhanh(v.p, "Rừng đang nhớ từng bước của bạn, vệt màu " + TEN[v.so] + ". Đi tiếp đi, đừng đứng lại!", ChatFormatting.GOLD);
			if (n == tre) Chu.nhanh(v.p, "Bóng của bạn đi lại đúng đường ấy! Dắt nó xuyên qua " + t.loai.ten + ".", ChatFormatting.RED);
			if (i % 4 != 0) return;
			for (int k = i / 4 % 3 * 3; k < n; k += 9) {
				double[] d = v.duong.get(k);
				Ve.hat(t.w, Ve.bui(MAU[v.so], 1), new Vec3(d[0], d[2] + 0.1, d[1]), 1, 0, 0);
			}
		}

		// ---------- Bóng ----------
		/** Trả false nếu đòn vừa rồi làm trận kết thúc hoặc chiêu bị cắt. */
		private boolean bong(Vet v, int g, int i) {
			int o = cho(v.duong.size(), g, tre);
			if (o < -DUNG_CHO) return true;
			double[] d = v.duong.get(Math.max(0, o));
			Vec3 c = new Vec3(d[0], d[2], d[1]);
			List<Entity> hinh = v.hinh.get(g);
			if (hinh.isEmpty()) {
				hinh.add(t.vatBao(Ve.khoi(t.w, "sculk", c, 0.7), khoa));
				hinh.add(t.vatBao(Ve.khoi(t.w, DAU[v.so], c.add(0, 0.9, 0), 0.55), khoa));
				Ve.vo(t.w, c, Blocks.SCULK, 1.6, 0.7);
			}
			if (o < 0) { // bóng đứng chờ ở đầu đường: thấy trước chỗ nó sẽ bước ra
				if (i % 4 == 0) Ve.vong(t.w, Ve.bui(MAU[v.so], 1.3), c, CHAM);
				return true;
			}
			if (i % 2 == 0) {
				hinh.get(0).setPos(c.x, c.y, c.z);
				hinh.get(1).setPos(c.x, c.y + 0.9, c.z);
			}
			if (i % 4 == 0) for (int k = 6; k <= 18; k += 6) { // ba đốm sáng chỉ quãng bóng sắp đi
				double[] s = v.duong.get(Math.min(o + k, v.duong.size() - 1));
				Ve.hat(t.w, Ve.bui(0xFFFFFF, 1.4), new Vec3(s[0], s[2] + 0.3, s[1]), 1, 0, 0);
			}
			if (i % 12 == 0) Ve.am(t.w, c, SoundEvents.SCULK_CLICKING, 1.4, 0.7);
			quaBoss(v, g, c);
			Vec3 p = v.p.position();
			if (!dam(new double[] {p.x, p.z}, d) || Math.abs(p.y - c.y) > 1.8) return true;
			tanBong(v, g);
			Ve.hat(t.w, l.he.hat(), p.add(0, 1, 0), 20, 0.4, 0.05);
			Ve.am(t.w, p, l.he.tieng(), 1.4, 0.8);
			t.tqVung();
			Chu.nhanh(v.p, "Bạn vừa đâm vào chính dấu chân cũ của mình!", ChatFormatting.RED);
			l.trung(t, v.p, 0.7);
			return !don && !t.xong && t.boss != null;
		}

		private double thanBoss() {
			return t.boss.getBbWidth() / 2 + 0.8;
		}

		private void quaBoss(Vet v, int g, Vec3 c) {
			Vec3 b = t.boss.position();
			if (Math.hypot(c.x - b.x, c.z - b.z) >= thanBoss()) {
				v.ngoaiBoss[g] = true;
				return;
			}
			if (!v.ngoaiBoss[g] || v.daXuyen[g]) return;
			v.daXuyen[g] = true;
			daXuyen(v, "Bóng của bạn xuyên qua nó!");
		}

		private void daXuyen(Vet v, String loi) {
			xuyen++;
			Chu.nhanh(v.p, loi + " (" + Math.min(xuyen, can(ds.size())) + "/" + can(ds.size()) + ")", ChatFormatting.GREEN);
			Ve.am(t.w, t.boss.position(), SoundEvents.WARDEN_HURT, 1.6, 0.8);
			Ve.hat(t.w, Ve.bui(MAU[v.so], 2), t.bung(), 30, 0.6, 0);
			MdKyRungDamChuaReNgap.matMau(t, mauBoss, v.p);
			DlNghe.viec(t, "bong_xuyen", v.p);
		}

		private void tanBong(Vet v, int g) {
			v.tan[g] = true;
			for (Entity e : v.hinh.get(g)) {
				Ve.hat(t.w, ParticleTypes.POOF, e.position().add(0, 0.4, 0), 6, 0.3, 0.02);
				t.boVat(e);
			}
			v.hinh.get(g).clear();
		}

		/** Ra khỏi vòng lá mục quá một giây thì cứ mỗi giây bị quất một roi nhẹ. Trả false như bong(). */
		private boolean xetVong(Vet v) {
			if (v.duong.size() < choVong(tre) || Math.hypot(v.p.getX() - tam.x, v.p.getZ() - tam.z) <= vong + 0.4) {
				v.ngoaiVong = 0;
				return true;
			}
			if (++v.ngoaiVong % 20 == 1) Chu.nhanh(v.p, "Ngoài vòng lá, cành cây quất đấy! Vào lại trong.", ChatFormatting.RED);
			if (v.ngoaiVong % 20 != 0) return true;
			Ve.am(t.w, v.p.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 1.2, 0.7);
			l.trung(t, v.p, 0.25);
			return !don && !t.xong && t.boss != null;
		}

		// ---------- Con đường nổ ----------
		private void sangDuong(int k) {
			if (k == 0) {
				Ve.am(t.w, tam, SoundEvents.WARDEN_ROAR, 2.5, 0.8);
				for (Vet v : ds) {
					for (int g = 0; g < SO_BONG; g++) if (!v.tan[g]) tanBong(v, g);
					v.dai = gon(v.duong, DAI_MOI_NGUOI);
					Chu.nhanh(v.p, "Vệt " + TEN[v.so] + " sắp nổ! Đứng ra chỗ bạn CHƯA từng giẫm.", ChatFormatting.RED);
				}
			}
			for (Vet v : ds) if (v.nen.isEmpty() && !v.dai.isEmpty()) { // mỗi tick một người, không dồn việc tạo vật; có người rời sân giữa chừng cũng không sót ai
				veDai(v);
				break;
			}
			if (k % 6 == 0) Ve.am(t.w, tam, SoundEvents.NOTE_BLOCK_BASEDRUM, 2.5, 0.6 + 0.9 * k / chot);
			if (k % 4 == 0) for (Vet v : ds) for (double[][] d : v.dai) {
				double q = t.rnd.nextDouble();
				Ve.hat(t.w, Ve.bui(MAU[v.so], 1.8), new Vec3(d[0][0] + (d[1][0] - d[0][0]) * q, Math.max(d[0][2], d[1][2]) + 0.3, d[0][1] + (d[1][1] - d[0][1]) * q), 2, 0.3, 0);
			}
		}

		/** Mỗi đoạn một dải phẳng, thò thêm hai đầu cho khớp vùng nổ tròn quanh đầu đoạn. */
		private void veDai(Vet v) {
			for (double[][] d : v.dai) {
				Vec3 a = Mau.nen(t, new Vec3(d[0][0], d[0][2], d[0][1])), b = Mau.nen(t, new Vec3(d[1][0], d[1][2], d[1][1]));
				Vec3 h = Mau.huong(a, b);
				Vec3 dau = new Vec3(a.x, Math.max(a.y, b.y) + 0.004 * v.nen.size(), a.z).subtract(h.scale(tho(rong)));
				v.nen.add(t.vatBao(Ve.dai(t.w, dau, Ve.yaw(h), b.subtract(a).horizontal().length() + tho(rong) * 2, rong * 2, MAU[v.so]), chot + 2));
			}
		}

		private boolean noDuong() {
			t.vungTay();
			t.tqVung();
			Ve.am(t.w, tam, l.he.tieng(), 2, 0.7);
			Vec3 b = t.boss.position();
			for (Vet v : List.copyOf(ds)) {
				for (double[][] d : v.dai) {
					int n = Math.clamp((int) (Math.hypot(d[1][0] - d[0][0], d[1][1] - d[0][1]) / 1.5), 1, 8);
					for (int k = 0; k <= n; k++) {
						double q = (double) k / n;
						Ve.hat(t.w, l.he.hat(), new Vec3(d[0][0] + (d[1][0] - d[0][0]) * q, Math.max(d[0][2], d[1][2]) + 0.5, d[0][1] + (d[1][1] - d[0][1]) * q), 3, rong * 0.4, 0.05);
					}
				}
				v.nen.forEach(t::boVat);
				v.nen.clear();
				if (xuyen(v.duong, b.x, b.z, thanBoss())) daXuyen(v, "Con đường cũ nổ ngay dưới chân nó!");
				if (!t.trongTran(v.p) || !trung(v.p.getX(), v.p.getZ(), v.dai, rong)) continue;
				l.trung(t, v.p);
				if (don || t.xong || t.boss == null) return false;
			}
			return true;
		}

		/** Đủ số lần quá khứ xuyên qua thân thì boss đứng sững. Trả true khi còn phải đứng sững bằng chính chiêu này. */
		private boolean ket(int i) {
			boolean du = !ds.isEmpty() && xuyen >= can(ds.size());
			xoaHet();
			if (!du) return false;
			Ve.am(t.w, t.boss.position(), SoundEvents.WARDEN_DEATH, 2, 0.8);
			String loi = "Nó lạc trong ký ức của bạn, đứng sững rồi! Đánh đi!";
			if (t.pha(60, loi, null)) return false;
			MdKyRungDamChuaReNgap.nhac(t, loi, ChatFormatting.YELLOW);
			khuyu = i;
			return true;
		}

		private void xoa(Vet v) {
			for (List<Entity> h : v.hinh) {
				h.forEach(t::boVat);
				h.clear();
			}
			v.nen.forEach(t::boVat);
			v.nen.clear();
		}

		private void xoaHet() {
			don = true;
			ds.forEach(this::xoa);
			ds.clear();
		}

		@Override
		public void dut() {
			xoaHet();
			khuyu = -1;
		}
	}
}
