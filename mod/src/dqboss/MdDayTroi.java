package dqboss;

import dq2nen.Chu;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Dây trói: vòng xích khép vào chân, rồi một sợi xích chắn ngay trước ngực người bị trói. Chém (hay bắn) đủ nhát thì đứt,
 * chính người bị trói cũng tự chém được; để quá lâu thì ăn đòn một lần rồi xích tự bung. Vẫn đánh và uống thuốc được.
 */
final class MdDayTroi implements MoDun {
	/** Khung nhận đòn: cách người XA khối theo hướng họ đang quay lúc bị trói, đáy cao DAY so với chân. */
	static final double XA = 0.9, DAY = 0.8, RONG = 0.7, CAO = 1.0;
	/** Số mắt xích của vòng dưới chân. */
	static final int MAT_XICH = 6;
	private static final double BK_CHAN = 0.75, BK_BAO = 1.7;
	/** Boss đứng chờ chừng này tick sau khi trói để người chơi kịp chém, rồi đánh tiếp trong lúc xích còn đó. */
	private static final int GIU_BOSS = 30;

	@Override
	public Chieu.Dien dung(Tran t, LuotChieu l) {
		int bao = Mau.bao(t, l.bao);
		Troi d = new Troi(t, l, bao, l.p.nguyen("so"), l.p.nguyen("mau"), l.p.nguyen("lau"));
		return new Chieu.Dien() {
			@Override
			public boolean tick(int i) {
				if (i == 0) t.nen(d);
				return !d.xong && i < bao + GIU_BOSS;
			}

			@Override
			public void dut() {
				d.dut();
			}
		};
	}

	/** Một người đang bị nhắm hay đang bị trói. */
	private static final class Soi {
		final ServerPlayer p;
		final List<Entity> vong = new ArrayList<>();
		@Nullable Entity khung;
		@Nullable Entity nut;
		float yaw;
		double nhat;

		Soi(ServerPlayer p) {
			this.p = p;
		}
	}

	/** Cả lượt trói, chạy nền: báo trước, trói, giữ chân, hết hạn. */
	private static final class Troi implements Chieu.Dien {
		private final Tran t;
		private final LuotChieu l;
		private final int bao, so, mau, lau;
		private final List<Soi> ds = new ArrayList<>();
		boolean xong;

		Troi(Tran t, LuotChieu l, int bao, int so, int mau, int lau) {
			this.t = t;
			this.l = l;
			this.bao = bao;
			this.so = so;
			this.mau = mau;
			this.lau = lau;
		}

		@Override
		public boolean tick(int i) {
			if (xong) return false;
			if (i == 0) nham();
			for (Soi s : List.copyOf(ds)) if (!t.trongTran(s.p)) bo(s);
			if (i < bao) baoTruoc(i);
			else {
				if (i == bao) for (Soi s : List.copyOf(ds)) troi(s);
				giuChan(i - bao);
			}
			if (ds.isEmpty()) xong = true;
			return !xong;
		}

		@Override
		public void dut() {
			xong = true;
			for (Soi s : List.copyOf(ds)) bo(s);
		}

		private void nham() {
			int lech = t.rnd.nextInt(Math.max(1, t.gan.size()));
			BlockState xich = Blocks.IRON_CHAIN.defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.X);
			String hinh = snbt(xich, 0.85, l.rgb);
			for (ServerPlayer p : chon(t.gan, t.muc, so, lech)) {
				Soi s = new Soi(p);
				for (int k = 0; k < MAT_XICH; k++)
					s.vong.add(t.vatBao(Ve.tao(t.w, EntityTypes.BLOCK_DISPLAY, hinh, matXich(p.position(), BK_BAO, k), yawMatXich(k)), bao + lau + 5));
				ds.add(s);
				Chu.nhanh(p, "Xích sắp quấn chân bạn, sẵn sàng chém!", ChatFormatting.YELLOW);
			}
		}

		private void baoTruoc(int i) {
			double r = BK_BAO - (BK_BAO - BK_CHAN) * i / bao;
			for (Soi s : ds) {
				if (i % 2 == 0) doiVong(s, r);
				if (i % 8 == 0) Ve.vong(t.w, Ve.bui(l.rgb, 1.4), s.p.position(), r);
				if (i % 5 == 0) Ve.am(t.w, s.p.position(), SoundEvents.NOTE_BLOCK_BIT, 0.9, 0.6 + 1.1 * i / bao);
			}
		}

		private void troi(Soi s) {
			s.yaw = s.p.getYRot();
			Vec3 cho = khung(s.p.position(), s.yaw);
			s.khung = VatCham.dat(t, cho, RONG, CAO, lau + 4, (ai, luc, bam) -> chem(s, ai, luc, bam));
			if (!VatCham.con(t, s.khung)) { // không dựng được khung thì không có gì để chém: tha
				bo(s);
				return;
			}
			BlockState ngang = Blocks.IRON_CHAIN.defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.X);
			s.nut = t.vatBao(Ve.tao(t.w, EntityTypes.BLOCK_DISPLAY, snbt(ngang, 0.9, l.rgb), cho.add(0, CAO / 2, 0), s.yaw), lau + 4);
			doiVong(s, BK_CHAN);
			t.vungTay();
			Ve.am(t.w, s.p.position(), l.he.tieng(), 1, 0.8);
			Ve.vo(t.w, s.p.position(), Blocks.IRON_CHAIN, 1.5, 0.6);
			Chu.nhanh(s.p, "Bị trói chân! Chém sợi xích trước ngực.", ChatFormatting.RED);
		}

		private void giuChan(int tuoi) {
			for (Soi s : List.copyOf(ds)) {
				if (s.khung == null || !ds.contains(s)) continue; // đòn hết hạn của người trước có thể vừa cắt cả chiêu
				if (trung(s.nhat, mau, tuoi, lau)) {
					bo(s);
					Chu.nhanh(s.p, "Không chém đứt kịp, xích siết mạnh rồi bung ra.", ChatFormatting.RED);
					l.trung(t, s.p);
				} else if (!VatCham.con(t, s.khung)) bo(s);
				else if (tuoi % 2 == 0) {
					Vec3 di = s.p.getKnownMovement();
					if (dangDiNgang(di)) Tran.day(s.p, giu(di)); // đứng yên hay nhảy tại chỗ thì không đụng tới
					Vec3 cho = khung(s.p.position(), s.yaw);
					s.khung.setPos(cho.x, cho.y, cho.z);
					if (s.nut != null) s.nut.setPos(cho.x, cho.y + CAO / 2, cho.z);
					doiVong(s, BK_CHAN);
					if (tuoi % 10 == 0) Ve.hat(t.w, l.he.hat(), s.p.position().add(0, 0.2, 0), 4, 0.4, 0.1, 0.4, 0.01);
					if (tuoi % 20 == 10) Chu.nhanh(s.p, "Chém sợi xích trước ngực, còn " + conLai(s.nhat, mau) + " nhát.", ChatFormatting.YELLOW);
				}
			}
		}

		/** Một nhát trúng khung, của người bị trói hay đồng đội. */
		private void chem(Soi s, ServerPlayer ai, double luc, boolean bam) {
			if (xong || !ds.contains(s)) return;
			if (bam) { // chuột phải không hồi lực: tính nhát thì bấm liên tục là đứt, lại nuốt mất lượt uống thuốc mà không ai hiểu vì sao
				Chu.nhanh(ai, "Phải chém hoặc bắn. Muốn uống thuốc thì quay mặt sang bên.", ChatFormatting.GRAY);
				return;
			}
			s.nhat += nhatTinh(luc, false);
			Vec3 cho = khung(s.p.position(), s.yaw).add(0, CAO / 2, 0);
			Ve.vo(t.w, cho, Blocks.IRON_CHAIN, 1, 1.4);
			if (!daDut(s.nhat, mau)) {
				Chu.nhanh(ai, "Xích còn " + conLai(s.nhat, mau) + " nhát nữa.", ChatFormatting.YELLOW);
				return;
			}
			bo(s);
			if (ds.isEmpty()) xong = true;
			Ve.am(t.w, cho, SoundEvents.ITEM_BREAK, 1.2, 1.1);
			Chu.nhanh(s.p, "Đứt xích rồi!", ChatFormatting.GREEN);
			if (ai != s.p) Chu.nhanh(ai, "Bạn đã chém đứt xích cho đồng đội.", ChatFormatting.GREEN);
		}

		private void doiVong(Soi s, double r) {
			for (int k = 0; k < s.vong.size(); k++) {
				Vec3 c = matXich(s.p.position(), r, k);
				s.vong.get(k).setPos(c.x, c.y, c.z);
			}
		}

		/** Gỡ xích của một người: bỏ hết vật, thôi giữ chân. */
		private void bo(Soi s) {
			ds.remove(s);
			s.vong.forEach(t::boVat);
			if (s.khung != null) t.boVat(s.khung);
			if (s.nut != null) t.boVat(s.nut);
		}
	}

	// ---------- Phần tính thuần, thử được ngoài game ----------
	/** Mục tiêu của boss trước, rồi người khác kể từ chỗ lech cho đủ so người. */
	static <T> List<T> chon(List<T> gan, @Nullable T muc, int so, int lech) {
		List<T> ra = new ArrayList<>();
		if (muc != null && so > 0 && gan.contains(muc)) ra.add(muc);
		for (int i = 0; i < gan.size() && ra.size() < so; i++) {
			T x = gan.get(Math.floorMod(lech + i, gan.size()));
			if (!ra.contains(x)) ra.add(x);
		}
		return ra;
	}

	/** Chỉ đòn chém và đạn bắn mới tính; chuột phải (bam) không tính. */
	static double nhatTinh(double luc, boolean bam) {
		return bam ? 0 : VatCham.nhat(luc);
	}

	static boolean daDut(double tongNhat, int mau) {
		return tongNhat >= mau - 1e-9;
	}

	/** Ăn đòn chỉ khi trói đã đủ lau tick mà xích chưa đứt. */
	static boolean trung(double tongNhat, int mau, int tuoi, int lau) {
		return !daDut(tongNhat, mau) && tuoi >= lau;
	}

	static int conLai(double tongNhat, int mau) {
		return Math.max(0, (int) Math.ceil(mau - tongNhat - 1e-9));
	}

	/** Giữa đáy khung nhận đòn: trước ngực theo hướng yaw (độ). */
	static Vec3 khung(Vec3 chan, float yaw) {
		double g = Math.toRadians(yaw);
		return chan.add(-Math.sin(g) * XA, DAY, Math.cos(g) * XA);
	}

	static Vec3 matXich(Vec3 chan, double r, int k) {
		double g = Math.PI * 2 * k / MAT_XICH;
		return chan.add(Math.cos(g) * r, 0.15, Math.sin(g) * r);
	}

	/** Mắt xích nằm theo tiếp tuyến của vòng. */
	static float yawMatXich(int k) {
		return (float) (360.0 * k / MAT_XICH + 90);
	}

	static boolean dangDiNgang(Vec3 v) {
		return v.x * v.x + v.z * v.z > 1e-6;
	}

	/**
	 * Giữ chân: hết vận tốc ngang, vẫn rơi được. v là quãng máy người chơi vừa đi, tới server trễ: trả lại phần đi LÊN
	 * thì một cú nhảy bị đẩy tiếp mãi, người bay lơ lửng rồi bị đá vì "bay", nên phần dương bị bỏ.
	 */
	static Vec3 giu(Vec3 v) {
		return new Vec3(0, Math.min(0, v.y), 0);
	}

	/** Khối trưng bày phát viền màu rgb, tâm khối nằm đúng chỗ đặt. */
	static String snbt(BlockState khoi, double co, int rgb) {
		return "{block_state:" + BlockState.CODEC.encodeStart(NbtOps.INSTANCE, khoi).getOrThrow()
			+ ",transformation:{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],translation:" + Ve.so(-co / 2, -co / 2, -co / 2) + ",scale:" + Ve.so(co, co, co)
			+ "},Glowing:1b,glow_color_override:" + rgb + ",brightness:{sky:15,block:15},view_range:2f,teleport_duration:2,Tags:[\"" + DqBoss.VAT + "\"]}";
	}
}
