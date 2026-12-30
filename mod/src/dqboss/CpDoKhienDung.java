package dqboss;

import dq2nen.Chu;
import dq2nen.loi.ThamSo;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Bẻ Thế Đánh: cả đội đỡ khiên đủ số đòn liên tiếp thì thế đánh của boss vỡ. Ai không cầm khiên thì đánh trúng boss ngay lúc nó vừa ra chiêu cũng tính. */
final class CpDoKhienDung implements CachPha {
	/** Số tick đầu chiêu mà nhát đánh của người không khiên được tính là một lần đỡ. */
	static final int DAU_CHIEU = 10;
	/** Chùm đòn dồn dập chỉ xoá đếm một lần trong chừng này tick. */
	static final int CACH_XOA = 20;
	/** Việc khuôn do_khien báo khi có người đỡ đúng nhịp. Nhát ấy bị chặn ngay trong khuôn nên không tới dinh(). */
	static final String DO_NHIP = "do_khien";

	/** Tin này có được tính thêm một lần đỡ không. */
	static boolean laDoNhip(String viec, int dem, int so) {
		return DO_NHIP.equals(viec) && dem < so;
	}

	@Override
	public Dang dung(Tran t, ThamSo p) {
		return new Be(t, p.nguyen("so"), p.nguyen("choang"));
	}

	/** Phần đếm, không đụng game. */
	static final class Dem {
		private int dem;
		private int lucXoa = -CACH_XOA;
		private int lucChieu = -DAU_CHIEU;
		private final Set<UUID> daTinh = new HashSet<>();

		int dem() {
			return dem;
		}

		int cong() {
			return ++dem;
		}

		/** Ăn đòn không đỡ. Trả true khi số đếm vừa bị xoá thật. */
		boolean truot(int nay) {
			if (nay - lucXoa < CACH_XOA) return false;
			lucXoa = nay;
			boolean co = dem > 0;
			dem = 0;
			return co;
		}

		void moChieu(int nay) {
			lucChieu = nay;
			daTinh.clear();
		}

		/** Nhát đánh của người không khiên: chỉ tính trong đầu chiêu, mỗi người mỗi chiêu một lần. */
		boolean danhSom(UUID ai, int nay) {
			return nay - lucChieu < DAU_CHIEU && daTinh.add(ai);
		}

		void xoa() {
			dem = 0;
			daTinh.clear();
		}
	}

	/** Chỗ tay phải so với tâm boss, theo hướng thân (độ, kiểu Minecraft: 0 là nhìn về +z). */
	static Vec3 tay(double yaw, double rong, double cao) {
		double g = Math.toRadians(yaw);
		return new Vec3(-Math.cos(g) * rong * 0.6 - Math.sin(g) * rong * 0.35, cao * 0.5, -Math.sin(g) * rong * 0.6 + Math.cos(g) * rong * 0.35);
	}

	// Boss mang khuôn này có con cầm đao, có con là sói, hươu, ngựa xương: câu chữ nói về thế đánh, đúng cho mọi thân.
	static String cauNhac(boolean khien, int so) {
		return khien ? "Giơ khiên đỡ " + so + " đòn liền nhau để phá thế đánh của nó!" : "Đánh trúng nó ngay lúc nó vừa ra chiêu, đủ " + so + " lần liền là vỡ thế!";
	}

	static String cauDem(int n, int so) {
		return "Thế đánh rạn dần: " + n + "/" + so;
	}

	static String cauVo(String ten) {
		return "Rắc! " + ten + " vỡ thế rồi, đánh đi!";
	}

	private static boolean coKhien(ServerPlayer p) {
		return p.getMainHandItem().has(DataComponents.BLOCKS_ATTACKS) || p.getOffhandItem().has(DataComponents.BLOCKS_ATTACKS);
	}

	private static final class Be implements Dang {
		private final Tran t;
		private final int so;
		private final int choang;
		private final CpCanDu.SoPha sp = new CpCanDu.SoPha(80);
		private final Dem d = new Dem();
		private final Set<UUID> daNhac = new HashSet<>();
		private int nay;

		Be(Tran t, int so, int choang) {
			this.t = t;
			this.so = so;
			this.choang = choang;
		}

		private boolean mo() {
			return !t.xong && t.boss != null && sp.duoc(nay, t.mienChoang) && !t.dangChoang();
		}

		@Override
		public void nhip(int tuoi) {
			if (t.xong || t.boss == null) return;
			nay++;
			if (d.dem() >= so) {
				boolean gay = t.pha(choang, cauVo(t.loai.ten), null);
				if (sp.ghi(nay, gay, 0)) {
					d.xoa();
					if (!gay) return; // đợi mãi boss vẫn bận choáng vì chuyện khác: bỏ lượt, không diễn cảnh vỡ thế
					Vec3 c = choTay();
					Ve.vo(t.w, c, Blocks.IRON_BLOCK, 2, 0.6);
					Ve.hat(t.w, CpDuTuong.vun(Blocks.IRON_BLOCK), c, 30, 0.4, 0.1);
				}
				return;
			}
			if (!mo()) return;
			CpCanDu.nhac(t, daNhac, p -> cauNhac(coKhien(p), so));
			veNut();
		}

		private Vec3 choTay() {
			return t.boss.position().add(tay(t.boss.yBodyRot, t.boss.getBbWidth(), t.boss.getBbHeight()));
		}

		/** Mỗi lần đỡ thêm một đường nứt gãy khúc dọc cánh tay; chưa đỡ lần nào thì chỉ loé nhẹ để biết phải nhìn vào đó. */
		private void veNut() {
			if (d.dem() == 0) {
				if (nay % 20 == 0) Ve.hat(t.w, ParticleTypes.WAX_OFF, choTay(), 2, 0.15, 0.01);
				return;
			}
			if (nay % 5 != 0) return;
			Vec3 c = choTay();
			double dai = t.boss.getBbHeight() * 0.12;
			for (int i = 0; i < d.dem(); i++) for (int k = 0; k < 4; k++)
				Ve.hat(t.w, Ve.bui(0xFF5252, 0.8), c.add((k % 2 == 0 ? 0.08 : -0.08), dai * (i - 1) + dai * k / 4, (k % 2 == 0 ? -0.08 : 0.08)), 1, 0, 0);
		}

		@Override
		public void dinh(ServerPlayer p, boolean chan) {
			if (!mo() || d.dem() >= so) return;
			if (chan) cong(p);
			else if (d.truot(nay)) {
				for (ServerPlayer x : t.gan) Chu.nhanh(x, "Đỡ hụt rồi, đếm lại từ đầu!", ChatFormatting.RED);
				Ve.am(t.w, t.boss.position(), SoundEvents.NOTE_BLOCK_BASS, 1.5, 0.6);
			}
		}

		/** Chỉ nhát của chính tay người còn trong trận: thú nuôi cắn hộ hay người đang gục thì không tính. */
		@Override
		public void danh(ServerPlayer p, DamageSource s, float st) {
			if (st > 0 && s.getEntity() == p && t.trongTran(p) && mo() && d.dem() < so && !coKhien(p) && d.danhSom(p.getUUID(), nay)) cong(p);
		}

		@Override
		public void chieu(String modun, boolean mo) {
			if (mo) d.moChieu(nay);
		}

		@Override
		public void viec(String viec, ServerPlayer p) {
			if (laDoNhip(viec, d.dem(), so) && mo()) cong(p);
		}

		private void cong(ServerPlayer p) {
			int n = d.cong();
			for (ServerPlayer x : t.gan) Chu.nhanh(x, cauDem(n, so), ChatFormatting.GOLD);
			Ve.am(t.w, p.position(), SoundEvents.ANVIL_LAND, 0.8, 1.2 + 0.2 * n);
			Ve.hat(t.w, ParticleTypes.CRIT, choTay(), 12, 0.3, 0.2);
		}

		@Override
		public void don() {
			d.xoa();
			daNhac.clear();
		}
	}
}
