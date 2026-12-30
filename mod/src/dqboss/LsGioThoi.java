package dqboss;

import dq2nen.Chu;
import dq2nen.loi.ThamSo;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Gió thổi: gió đẩy đều một hướng, tới nhịp thì lặng, hạt bay báo hướng mới 40 tick rồi mới thổi tiếp. Đứng yên bắn hay né vòng nổ
 * đều phải bù theo chiều gió. Vào chỗ có mái thì không bị đẩy.
 */
final class LsGioThoi implements LuatSan {
	static final int BAO = 40, NGHI_SAU = 20, CACH = 4;
	static final double TRAN = 0.25;
	/** Vừa bị hất thì gió nhường chừng này tick, đủ cho cú hất đi tới máy người chơi mạng trễ rồi báo về. */
	static final int NHUONG = 10;
	/** Không quá chừng này người được vẽ hạt mỗi lượt. */
	private static final int NGUOI_VE = 6;

	enum Pha { LANG, BAO, THOI }

	@Override
	public Dang dung(Tran t, ThamSo p) {
		return new Cua(t, p.nguyen("nhip"), p.so("luc"));
	}

	/** dem: tick từ lúc luật chạy. Gió đổi hướng ở tick 60 rồi cứ nhip tick một lần; lặng từ 40 tick trước tới 20 tick sau lúc đổi. */
	static Pha pha(int dem, int nhip) {
		if (dem < NGHI_SAU) return Pha.LANG;
		int k = Math.floorMod(dem - BAO - NGHI_SAU, nhip);
		return k < NGHI_SAU ? Pha.LANG : k >= nhip - BAO ? Pha.BAO : Pha.THOI;
	}

	/** Hướng mới lệch hướng cũ từ 60 tới 300 độ, để lần đổi nào cũng thấy rõ. u: 0 tới 1. */
	static double huongMoi(double cu, double u) {
		return (cu + Math.toRadians(60 + 240 * u)) % (Math.PI * 2);
	}

	/** Vận tốc ngang sau khi cộng gió. Đang nhanh hơn trần (lướt, bị đòn hất) thì trả null: gió không đẩy thêm cũng không hãm lại. */
	static double @Nullable [] congGio(double vx, double vz, double gx, double gz) {
		if (Math.hypot(vx, vz) >= TRAN) return null;
		double x = vx + gx, z = vz + gz, d = Math.hypot(x, z);
		return d <= TRAN ? new double[] {x, z} : new double[] {x / d * TRAN, z / d * TRAN};
	}

	/**
	 * Vận tốc phía server cho thấy người này vừa bị đòn hất hay vừa lướt. Phải hỏi ở đây vì máy họ chưa kịp báo về: gió gửi thêm một gói vận tốc
	 * lúc ấy là xoá mất cú hất. Gió tự nó không quá TRAN và không đẩy lên; cú nhảy thường có đẩy lên nhưng ngang rất nhỏ.
	 */
	static boolean biHat(double vx, double vy, double vz) {
		double ngang = Math.hypot(vx, vz);
		return ngang > TRAN + 0.01 || ngang > 0.17 && vy > 0.05 || vy > 0.45;
	}

	private static final class Cua implements Dang {
		private final Tran t;
		private final int nhip;
		private final double luc;
		private double goc;
		private int dem;
		private Pha truoc = Pha.LANG;
		private boolean daNhac;
		/** Người vừa bị hất: tới tick nào thì gió mới đẩy lại. */
		private final Map<UUID, Integer> nhuong = new HashMap<>();

		Cua(Tran t, int nhip, double luc) {
			this.t = t;
			this.nhip = nhip;
			this.luc = luc;
			goc = t.rnd.nextDouble() * Math.PI * 2;
		}

		@Override
		public void nhip(int tuoi) {
			Pha nay = pha(++dem, nhip);
			boolean moi = nay != truoc;
			truoc = nay;
			if (nay == Pha.LANG) return;
			if (moi && nay == Pha.BAO) {
				goc = huongMoi(goc, t.rnd.nextDouble());
				Ve.am(t.w, t.nha, SoundEvents.BREEZE_INHALE, 3, 0.7);
				if (!daNhac) for (ServerPlayer p : t.gan) Chu.nhanh(p, "Gió sắp nổi, nhìn hạt bay để biết chiều đẩy", ChatFormatting.AQUA);
				if (!t.gan.isEmpty()) daNhac = true;
			}
			if (moi && nay == Pha.THOI) Ve.am(t.w, t.nha, SoundEvents.BREEZE_WHIRL, 3, 0.8);
			if (nay == Pha.THOI) for (ServerPlayer p : t.gan) {
				Vec3 v = p.getDeltaMovement();
				if (biHat(v.x, v.y, v.z)) nhuong.put(p.getUUID(), dem + NHUONG);
			}
			if (dem % CACH != 0) return;
			double hx = Math.cos(goc), hz = Math.sin(goc);
			List<ServerPlayer> ds = t.gan.stream().filter(p -> t.trongTran(p) && ngoaiTroi(p)).toList();
			if (nay == Pha.BAO || dem % (CACH * 3) == 0) for (int i = 0; i < Math.min(NGUOI_VE, ds.size()); i++) hatBay(ds.get(i), hx, hz, nay == Pha.BAO ? 4 : 2);
			if (nay == Pha.THOI) for (ServerPlayer p : ds) day(p, hx * luc, hz * luc);
		}

		private void hatBay(ServerPlayer p, double hx, double hz, int n) {
			for (int i = 0; i < n; i++) {
				Vec3 c = p.position().add(t.rnd.nextDouble() * 8 - 4 - hx * 3, 0.4 + t.rnd.nextDouble() * 2, t.rnd.nextDouble() * 8 - 4 - hz * 3);
				Ve.hat(t.w, ParticleTypes.CLOUD, c, 0, hx, 0, hz, 0.45); // số hạt 0: ba số sau là hướng bay
			}
		}

		private void day(ServerPlayer p, double gx, double gz) {
			if (dem < nhuong.getOrDefault(p.getUUID(), 0) || p.isPassenger() || p.isInWater() || p.isInLava() || p.isFallFlying() || p.onClimbable() || p.getAbilities().flying) return;
			boolean dat = p.onGround();
			Vec3 v = p.getKnownMovement();
			// đang bật lên hay đang giữ phím nhảy thì để yên: gói vận tốc tới trễ sẽ làm hỏng cú nhảy né đòn
			if (dat ? p.getLastClientInput().jump() : v.y > 0) return;
			// quãng đi vừa rồi trừ ma sát mới là vận tốc máy người chơi đang giữ
			double masat = dat ? 0.91 * t.w.getBlockState(p.getOnPos()).getBlock().getFriction() : 0.91;
			double[] m = congGio(v.x * masat, v.z * masat, gx, gz);
			if (m != null) Tran.day(p, new Vec3(m[0], dat ? -0.0784 : (v.y - 0.08) * 0.98, m[1])); // -0,0784 giữ chân chạm đất như đang đứng
		}

		/** Thấy trời. Chiều không có ánh trời (Nether) thì chỉ cần 12 ô trên đầu trống. */
		private boolean ngoaiTroi(ServerPlayer p) {
			BlockPos o = BlockPos.containing(p.getEyePosition());
			if (t.w.dimensionType().hasSkyLight()) return t.w.canSeeSky(o);
			for (int i = 1; i <= 12; i++) if (Ve.ran(t.w, p.getX(), o.getY() + i, p.getZ())) return false;
			return true;
		}
	}
}
