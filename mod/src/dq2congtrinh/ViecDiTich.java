package dq2congtrinh;

import dq2nen.Chu;
import dq2nen.Goi2;
import dq2nen.Khoi2;
import dq2nen.Kho2;
import dq2nen.Nhip2;
import dq2nen.Noi;
import dq2nen.loi.Json2;
import dqchung.Guc;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** Di tích: thắp 4 tới 6 ngọn đèn đúng thứ tự, mỗi ngọn sáng chỉ đường tới ngọn kế. Cũng là chỗ ghi bốn kiểu việc di_tich, hiem, lang, bia vào KieuViec.SO. */
public final class ViecDiTich implements KieuViec, Goi2 {
	static final String[] TEN = {"Tro", "Sương", "Chuông", "Triều", "Gai", "Trăng"};
	private static final String DEN_TAT = "redstone_lamp", DEN_SANG = "glowstone";
	private static final int QUAI_PHAT = 3;

	@Override
	public void dangKy() {
		SO.put("di_tich", this);
		SO.put("hiem", new ViecHiem());
		SO.put("lang", new ViecLang());
		SO.put("bia", new ViecBia());
		ViecLang.dangTrang();
		Nhip2.RA.add(ViecLang::quen);
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
			ViecHiem.DA_GIU.clear();
			ViecLang.quenHet();
		});
	}

	/**
	 * Tên từng ngọn. Thứ tự phải thắp luôn đúng thứ tự mốc "be" trong tệp, vì lời gợi ("thắp từ đài thấp nhất") viết theo nó; chỉ tên đèn được
	 * xáo theo khoá công trình, để không nơi nào cũng là Tro, Sương, Chuông...
	 */
	static String[] tenDen(String khoa, int n) {
		int[] xao = thuTu(khoa, TEN.length);
		String[] ra = new String[n];
		for (int i = 0; i < n; i++) ra[i] = "Đèn " + TEN[xao[i]];
		return ra;
	}

	/** Một hoán vị của 0..n-1, giữ nguyên theo khoá công trình qua mọi lần mở server. */
	static int[] thuTu(String khoa, int n) {
		int[] ra = new int[n];
		for (int i = 0; i < n; i++) ra[i] = i;
		Random r = new Random(khoa.hashCode() * 0x9E3779B97F4A7C15L);
		for (int i = n - 1; i > 0; i--) {
			int j = r.nextInt(i + 1), t = ra[i];
			ra[i] = ra[j];
			ra[j] = t;
		}
		return ra;
	}

	enum Bam { DUNG, XONG, SAI, DA_SANG }

	/** Dãy đèn: thuTu[k] là ngọn phải bấm thứ k, sang là số ngọn đã thắp đúng. Thuần. */
	static final class DayDen {
		final int[] thuTu;
		int sang;

		DayDen(int[] thuTu) {
			this.thuTu = thuTu;
		}

		/** n ngọn, thắp theo đúng thứ tự danh sách mốc. */
		static DayDen theoMoc(int n) {
			return new DayDen(java.util.stream.IntStream.range(0, n).toArray());
		}

		/** Thứ tự của ngọn i trong dãy phải bấm; -1 khi không có. */
		int buoc(int i) {
			for (int k = 0; k < thuTu.length; k++) if (thuTu[k] == i) return k;
			return -1;
		}

		boolean xong() {
			return sang == thuTu.length;
		}

		Bam bam(int i) {
			int k = buoc(i);
			if (k >= 0 && k < sang) return Bam.DA_SANG;
			if (k != sang) {
				sang = 0;
				return Bam.SAI;
			}
			sang++;
			return xong() ? Bam.XONG : Bam.DUNG;
		}
	}

	/** Đường đi từ ngọn này tới ngọn kế, tính bằng ô: x dương là đông, z dương là nam. */
	static String chiDuong(double dx, double dy, double dz) {
		List<String> ra = new ArrayList<>();
		long x = Math.round(dx), y = Math.round(dy), z = Math.round(dz);
		if (x != 0) ra.add(Math.abs(x) + " bước về phía " + (x > 0 ? "đông" : "tây"));
		if (z != 0) ra.add(Math.abs(z) + " bước về phía " + (z > 0 ? "nam" : "bắc"));
		if (y != 0) ra.add((y > 0 ? "cao hơn " : "thấp hơn ") + Math.abs(y) + " bậc");
		return ra.isEmpty() ? "ngay chỗ này" : String.join(", ", ra);
	}

	// ---- đồ dùng chung của bốn kiểu ----

	/** Lấy điểm mốc theo từng tên cho tới khi đủ, nhiều nhất là nhieu; tệp thiếu mốc thì rải thêm quanh tâm cho đủ it. */
	static List<Vec3> diem(Cho c, int it, int nhieu, String... loai) {
		List<Vec3> co = new ArrayList<>();
		for (String l : loai) if (co.size() < it) for (Vec3 v : c.moc(l)) if (!co.contains(v)) co.add(v);
		List<Vec3> ra = bu(co, ViecCT.tam(c), it, nhieu);
		// điểm rải thêm thì dời xuống sàn của cột đó, để mốc không treo trên không hay chìm trong tường
		for (int i = Math.min(co.size(), nhieu); i < ra.size(); i++) {
			Vec3 v = ra.get(i), s = ViecCT.san(c.w(), c.hop(), v.x, v.z, v.y);
			if (s != null && !ra.contains(s)) ra.set(i, s);
		}
		return ra;
	}

	static List<Vec3> bu(List<Vec3> co, Vec3 tam, int it, int nhieu) {
		List<Vec3> ra = new ArrayList<>(co.subList(0, Math.min(nhieu, co.size())));
		for (int k = 0; ra.size() < it && k < 32; k++) {
			double g = Math.PI * 2 * k / 8, r = 3 + 2 * (k / 8);
			Vec3 v = tam.add(Math.round(r * Math.cos(g)), 0, Math.round(r * Math.sin(g)));
			if (!ra.contains(v)) ra.add(v);
		}
		return ra;
	}

	static void keu(Cho c, Vec3 o, net.minecraft.sounds.SoundEvent tieng, float cao) {
		c.w().playSound(null, o.x, o.y, o.z, tieng, SoundSource.BLOCKS, 1.0F, cao);
	}

	/** Báo cho người vừa bấm và mọi người đang ở trong công trình, để đồng đội cũng hiểu vì sao đèn tắt hay quái tới. */
	static void bao(Cho c, ServerPlayer p, String chu, ChatFormatting mau) {
		for (ServerPlayer q : c.w().players()) if (q == p || c.hop().isInside(q.blockPosition())) Chu.chat(q, chu, mau);
	}

	/** Quái của một phiên: thả theo loài ghi trong tệp công trình, dọn khi phiên đóng. */
	static final class Dan {
		private static final int SONG_TOI_DA = 8;
		private final List<Mob> song = new ArrayList<>();
		private final Cho c;

		Dan(Cho c) {
			this.c = c;
		}

		/** Trả số con thả được thật. */
		int tha(List<Vec3> cho, int so) {
			song.removeIf(m -> {
				if (m.isAlive()) return false;
				ViecCT.quen(m);
				return true;
			});
			List<String> loai = loaiQuai();
			if (loai.isEmpty() || cho.isEmpty()) return 0;
			UUID tran = UUID.nameUUIDFromBytes(("dq2.ct." + c.khoa()).getBytes(StandardCharsets.UTF_8));
			var r = c.w().getRandom();
			int con = Math.min(so, SONG_TOI_DA - song.size()), truoc = song.size();
			for (int k = 0; k < con; k++) try {
				Mob m = Noi.quai.goi(loai.get(r.nextInt(loai.size())), c.w(), cho.get(r.nextInt(cho.size())), tran);
				if (m == null) continue;
				// vào sổ của ViecCT: server sập hay chunk bị gỡ giữa chừng thì lúc nạp lại con này bị xoá, không ở lại mãi
				ViecCT.giu(m);
				song.add(m);
			} catch (RuntimeException e) {
				Khoi2.LOG.error("[2.0] khong tha duoc quai cho {}", c.ma(), e);
			}
			return song.size() - truoc;
		}

		private List<String> loaiQuai() {
			List<String> ra = Json2.dsChu(c.o(), "quai");
			if (!ra.isEmpty()) return ra;
			return Kho2.tatCa("quai").entrySet().stream()
				.filter(e -> c.vung().equals(Json2.chu(e.getValue(), "vung", "")) && "thu_dich".equals(Json2.chu(e.getValue(), "loai", "")) && !Json2.co(e.getValue(), "nhap", false))
				.map(java.util.Map.Entry::getKey).toList();
		}

		void don() {
			for (Mob m : song) {
				ViecCT.quen(m);
				if (!m.isRemoved()) m.discard();
			}
			song.clear();
		}
	}

	// ---- phiên di tích ----

	@Override
	public Phien mo(Cho c, ServerPlayer nguoiDau) {
		List<Vec3> den = diem(c, 4, TEN.length, "be");
		DayDen day = DayDen.theoMoc(den.size());
		String[] ten = tenDen(c.khoa(), den.size());
		Dan quai = new Dan(c);
		for (int i = 0; i < den.size(); i++) moc(c, i, den.get(i), false, ten[i]);
		String dau = ten[day.thuTu[0]];
		return new Phien() {
			@Override
			public KetQua nhip(int tuoi, List<ServerPlayer> trong) {
				return day.xong() ? KetQua.XONG : KetQua.DANG;
			}

			@Override
			public void bam(ServerPlayer p, int i) {
				if (i < 0 || i >= den.size() || day.xong() || Guc.dangGuc(p)) return;
				Bam kq = day.bam(i);
				if (kq == ViecDiTich.Bam.SAI) {
					for (int k = 0; k < den.size(); k++) moc(c, k, den.get(k), false, ten[k]);
					keu(c, den.get(i), SoundEvents.FIRE_EXTINGUISH, 0.8F);
					int ra = quai.tha(den.stream().filter(v -> !v.equals(den.get(i))).toList(), QUAI_PHAT);
					bao(c, p, "Sai ngọn, đèn tắt hết" + (ra > 0 ? " và có thứ bị đánh thức" : "") + ". Bắt đầu lại từ " + dau + ".", ChatFormatting.RED);
				} else if (kq == ViecDiTich.Bam.XONG) {
					moc(c, i, den.get(i), true, ten[i]);
					Chu.chat(p, "Ngọn cuối đã sáng. Di tích nhận ra bạn.", ChatFormatting.GOLD);
					keu(c, den.get(i), SoundEvents.BELL_BLOCK, 1.0F);
				} else {
					int b = day.buoc(i);
					Vec3 nay = den.get(i), ke = den.get(day.thuTu[b + 1]);
					if (kq == ViecDiTich.Bam.DUNG) {
						moc(c, i, nay, true, ten[i]);
						keu(c, nay, SoundEvents.FLINTANDSTEEL_USE, 1.0F + 0.1F * b);
					}
					Chu.chat(p, ten[i] + " đang sáng. Ngọn kế cách đây " + chiDuong(ke.x - nay.x, ke.y - nay.y, ke.z - nay.z) + ".", ChatFormatting.YELLOW);
				}
			}

			@Override
			public String nhac() {
				String su = ViecCT.xoay(Json2.chu(c.o(), "su", ""), c.quay());
				return (su.isEmpty() ? "" : su + " ") + "Thắp đèn theo đúng thứ tự, bắt đầu từ " + dau + ". Mỗi ngọn sáng sẽ chỉ chỗ ngọn kế.";
			}

			@Override
			public void don() {
				ViecCT.goMoc(c);
				quai.don();
			}
		};
	}

	private static void moc(Cho c, int i, Vec3 o, boolean sang, String ten) {
		ViecCT.moc(c, i, o, sang ? DEN_SANG : DEN_TAT, ten);
	}
}
