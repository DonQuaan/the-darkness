package dq2quai;

import dq2nen.Chu;
import dq2nen.He;
import dq2nen.KhoiTam;
import dq2nen.Nhip2;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;
import quantri.VungBaoVe;

/**
 * Dựng tường: con quái đứng khựng, một vệt hạt hiện sau lưng người, rồi tường tạm mọc đúng vệt đó chắn đường lui. Thấy vệt thì chạy qua trước khi
 * tường mọc hoặc vòng ngang; đã mọc rồi thì đào mà mở lối, hạ con dựng tường thì tường đổ ngay. Khối đi qua KhoiTam nên tự trả ô như cũ, không rơi món.
 */
public final class NetDungTuong implements Net {
	/** Vệt báo được vẽ SO_BAO lần, tường mọc ở lần cuối (tick NHIP_BAO * SO_BAO). */
	static final int NHIP_BAO = 4;
	static final int SO_BAO = 4;
	private static final int CAO = 2;
	private static final int CHO_DAU = 40;
	private static final double TAM = 12;
	/** Người sát hơn thì đang giáp lá cà, không chắn. */
	private static final double SAT = 3;
	/** Tường mọc cách người chừng này khối, phía xa con quái. */
	static final double SAU_LUNG = 2.5;
	/** Một người được nhắc nhiều nhất một lần trong chừng này tick, dù mấy con cùng dựng tường quanh mình. */
	static final int CACH_NHAC = 100;
	/** Người chơi và tick được nhắc lần kế. */
	private static final Map<UUID, Integer> NHAC = new HashMap<>();

	static {
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> NHAC.clear());
	}

	@Override
	public void nhip(Con c, int nay) {
		Mob m = c.m;
		if (NetDonTho.boQua(m) || NetDayLui.dangBan(m) || !NetDonTho.toiLuot(c.nho, nay, CHO_DAU)) return;
		ServerPlayer p = NetDonTho.doiThu(c, TAM);
		if (p == null || m.distanceToSqr(p) < SAT * SAT || !m.hasLineOfSight(p)) return;
		ServerLevel w = c.w();
		List<BlockPos> chan = new ArrayList<>();
		for (int[] o : chanTuong(p.getX(), p.getZ(), m.getX(), m.getZ(), c.p.nguyen("dai"), SAU_LUNG)) {
			BlockPos day = nen(w, o[0], p.getBlockY(), o[1]);
			if (day != null) chan.add(day);
		}
		if (chan.isEmpty()) {
			c.nho[0] = nay + CHO_DAU;
			return;
		}
		c.nho[0] = nay + c.p.nguyen("nhip");
		NetDonTho.khung(m, NHIP_BAO * SO_BAO);
		w.playSound(null, m.getX(), m.getY(), m.getZ(), c.he.tieng(), SoundSource.HOSTILE, 1.2f, 0.5f);
		bao(w, c.he, chan);
		// vệt báo nằm sau lưng, không có dòng này thì người ấy không biết
		if (toiNhac(NHAC, p.getUUID(), nay)) Chu.nhanh(p, "Tường sắp mọc sau lưng bạn, vòng sang bên mà lùi!", ChatFormatting.GOLD);
		Nhip2.lap(NHIP_BAO, SO_BAO, i -> {
			if (!NetDonTho.conDien(m, w)) return false;
			bao(w, c.he, chan);
			if (i == SO_BAO - 1) dung(w, m, c.he, chan, c.p.nguyen("lau"));
			return true;
		});
	}

	@Override
	public void chet(Con c, DamageSource s) {
		KhoiTam.go(c.m.getUUID());
	}

	/** Tới lúc nhắc người này chưa; tới thì hẹn luôn lần kế. */
	static boolean toiNhac(Map<UUID, Integer> hen, UUID nguoi, int nay) {
		if (nay < hen.getOrDefault(nguoi, 0)) return false;
		hen.put(nguoi, nay + CACH_NHAC);
		return true;
	}

	/**
	 * Chân tường (x, z) nhìn từ con quái là ở sau lưng người, cách người xa khối. Tường chạy thẳng theo một trục cho kín, ngang với hướng người
	 * lùi ra xa.
	 */
	static int[][] chanTuong(double px, double pz, double mx, double mz, int dai, double xa) {
		double dx = px - mx, dz = pz - mz;
		boolean theoX = Math.abs(dx) >= Math.abs(dz);
		int gx = (int) Math.floor(theoX ? px + Math.copySign(xa, dx) : px);
		int gz = (int) Math.floor(theoX ? pz : pz + Math.copySign(xa, dz));
		int[][] o = new int[dai][];
		for (int i = 0; i < dai; i++) {
			int l = i - (dai - 1) / 2;
			o[i] = theoX ? new int[] {gx, gz + l} : new int[] {gx + l, gz};
		}
		return o;
	}

	/** Ô trống ngay trên mặt đất ở cột (x, z), quanh độ cao y; null khi không có nền hoặc ở vùng bảo vệ (quái không được đổi khối ở đó). */
	private static @Nullable BlockPos nen(ServerLevel w, int x, int y, int z) {
		for (int lech : new int[] {0, -1, 1, -2}) {
			BlockPos o = new BlockPos(x, y + lech, z);
			if (!w.isLoaded(o)) return null;
			if (w.getBlockState(o).canBeReplaced() && !w.getBlockState(o.below()).getCollisionShape(w, o.below()).isEmpty())
				return VungBaoVe.gan(w, o, 0) || VungBaoVe.gan(w, o.above(CAO - 1), 0) ? null : o;
		}
		return null;
	}

	private static void bao(ServerLevel w, He he, List<BlockPos> chan) {
		var bui = new DustParticleOptions(he.rgb(), 1.4f);
		for (BlockPos o : chan) {
			w.sendParticles(bui, o.getX() + 0.5, o.getY() + 0.2, o.getZ() + 0.5, 3, 0.3, 0.1, 0.3, 0);
			w.sendParticles(he.hat(), o.getX() + 0.5, o.getY() + 0.2, o.getZ() + 0.5, 4, 0.3, 0.15, 0.3, 0.01);
		}
	}

	static void dung(ServerLevel w, Mob m, He he, List<BlockPos> chan, int lau) {
		AABB bao = new AABB(chan.getFirst());
		for (BlockPos o : chan) bao = bao.minmax(new AABB(o.above(CAO - 1)));
		// người, thú, thuyền, xe, khung tranh đều chừa ra; đồ rơi, ngọc kinh nghiệm, đạn thì không tính
		List<Entity> gan = w.getEntitiesOfClass(Entity.class, bao.inflate(1), e -> !(e instanceof ItemEntity || e instanceof ExperienceOrb || e instanceof Projectile));
		BlockState khoi = khoi(he);
		for (BlockPos day : chan) for (int cao = 0; cao < CAO; cao++) {
			BlockPos o = day.above(cao);
			AABB hop = new AABB(o);
			// không chôn ai, không đè vỡ khung tranh; ô dưới hỏng thì bỏ cả cột
			if (gan.stream().anyMatch(e -> e.getBoundingBox().intersects(hop)) || !KhoiTam.dat(w, o, khoi, lau, m.getUUID(), true)) break;
		}
	}

	/** Khối của hệ; mã lạ thì đá cuội. */
	private static BlockState khoi(He he) {
		BlockState s = BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace(he.khoi())).defaultBlockState();
		return s.isAir() || s.hasBlockEntity() ? Blocks.COBBLESTONE.defaultBlockState() : s;
	}
}
