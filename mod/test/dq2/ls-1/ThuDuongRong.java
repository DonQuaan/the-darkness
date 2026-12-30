package dqboss;

import chung.Kiem;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.function.IntBinaryOperator;
import java.util.function.IntFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.dedicated.DedicatedServer;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.debug.ServerDebugSubscribers;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeMap;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WallClimberNavigation;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.entity.EntityInLevelCallback;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.PathTypeCache;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Boss thân rộng tự đi vòng qua cột của luật sân. Bộ tìm đường là mã thật của game chạy trên sân phẳng giả; phần dời thân (đà, va cột) dựng lại ở đây.
 * Chạy cả bộ đi đường của game lẫn DuongRong trên cùng những sân bốc ngẫu nhiên.
 */
public class ThuDuongRong {
	private static final int LAN = 16, CAO = 3, Y = 64;
	/** STEP_HEIGHT mà Tran đặt cho mọi boss. */
	private static final double BUOC = 1.6;
	private static Set<BlockPos> cot = Set.of();
	/** Mặt đất cao hơn Y chừng nào ở mỗi ô. */
	private static IntBinaryOperator dat = (x, z) -> 0;
	private static double rongNay;
	private static long gio;
	/** Sổ nhớ loại ô như của game; đổi sân là phải thay sổ. */
	private static PathTypeCache kho;

	private static BlockState khoi(BlockPos o) {
		int h = o.getY() - Y - dat.applyAsInt(o.getX(), o.getZ());
		if (h < 0) return Blocks.STONE.defaultBlockState();
		return h < CAO && cot.contains(new BlockPos(o.getX(), 0, o.getZ())) ? Blocks.STONE_BRICKS.defaultBlockState() : Blocks.AIR.defaultBlockState();
	}

	private static class May extends DedicatedServer {
		private May() {
			super(null, null, null, null, null, null, null, null, null, null);
		}

		@Override public ServerDebugSubscribers debugSubscribers() { return new ServerDebugSubscribers(this); }
	}

	private static class Chunk extends LevelChunk {
		private Chunk() {
			super(null, null);
		}

		@Override public BlockState getBlockState(BlockPos o) { return khoi(o); }
		@Override public FluidState getFluidState(BlockPos o) { return Fluids.EMPTY.defaultFluidState(); }
		@Override public boolean isYSpaceEmpty(int a, int b) { return false; }
	}

	private static class Nguon extends ServerChunkCache {
		private Nguon() {
			super(null, null, null, null, null, null, 0, 0, false, null);
		}

		@Override public LevelChunk getChunkNow(int x, int z) { return CHUNK; }
	}

	private static class TheGioi extends ServerLevel {
		private TheGioi() {
			super(null, null, null, null, null, null, null, false);
		}

		@Override public BlockState getBlockState(BlockPos o) { return khoi(o); }
		@Override public FluidState getFluidState(BlockPos o) { return Fluids.EMPTY.defaultFluidState(); }
		@Override public ServerChunkCache getChunkSource() { return NGUON; }
		@Override public PathTypeCache getPathTypeCache() { return kho; }
		@Override public MinecraftServer getServer() { return MAY; }
		@Override public long getGameTime() { return gio; }
		@Override public int getMinY() { return -64; }
		@Override public int getHeight() { return 384; }
	}

	/** Luôn đứng trên đất khô: bộ tìm đường hỏi những điều này, còn thân thật thì cần cả thế giới mới trả lời được. */
	private static class Than extends Ravager {
		private Than() {
			super(EntityTypes.RAVAGER, null);
		}

		@Override public boolean onGround() { return true; }
		@Override public boolean isInLiquid() { return false; }
		@Override public boolean isInWater() { return false; }
		@Override public boolean isDescending() { return false; }
		@Override public boolean isInFloatableFluid() { return false; }
		@Override public LivingEntity getControllingPassenger() { return null; }
		@Override public boolean canStandOnFluid(FluidState f) { return false; }
	}

	private static May MAY;
	private static Chunk CHUNK;
	private static Nguon NGUON;
	private static TheGioi W;

	@SuppressWarnings("unchecked")
	private static <T> T vo(Class<T> lop) {
		try {
			Field f = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
			f.setAccessible(true);
			return (T) ((sun.misc.Unsafe) f.get(null)).allocateInstance(lop);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	private static void dat(Class<?> lop, String ten, Object chu, Object v) throws Exception {
		Field f = lop.getDeclaredField(ten);
		f.setAccessible(true);
		f.set(chu, v);
	}

	private static Object lay(PathNavigation d, String ten) throws Exception {
		Field f = PathNavigation.class.getDeclaredField(ten);
		f.setAccessible(true);
		return f.get(d);
	}

	/** Thân thú phá rộng chừng này, có đủ những gì bộ tìm đường hỏi tới. */
	private static Mob than(double rong) throws Exception {
		Than m = vo(Than.class);
		dat(Entity.class, "type", m, EntityTypes.RAVAGER);
		dat(Entity.class, "level", m, W);
		dat(Entity.class, "dimensions", m, EntityDimensions.scalable((float) rong, (float) rong * 1.1f));
		dat(Entity.class, "levelCallback", m, EntityInLevelCallback.NULL);
		dat(Entity.class, "position", m, Vec3.ZERO);
		dat(Entity.class, "blockPosition", m, BlockPos.ZERO);
		dat(Entity.class, "chunkPosition", m, new ChunkPos(0, 0));
		dat(Entity.class, "bb", m, new AABB(0, 0, 0, 1, 1, 1));
		dat(Entity.class, "passengers", m, com.google.common.collect.ImmutableList.of());
		dat(LivingEntity.class, "attributes", m, new AttributeMap(DefaultAttributes.getSupplier(EntityTypes.RAVAGER)));
		m.getAttribute(Attributes.STEP_HEIGHT).setBaseValue(BUOC);
		m.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(64);
		dat(Mob.class, "pathfindingMalus", m, new EnumMap<PathType, Float>(PathType.class));
		dat(Mob.class, "navigation", m, new GroundPathNavigation(m, W));
		dat(Mob.class, "moveControl", m, new MoveControl(m));
		return m;
	}

	/** Chỗ đứng của thân có tâm ở x, z: mặt đất hoặc đỉnh cột cao nhất bên dưới. */
	private static double nen(double x, double z, double rong) {
		double n = rong / 2 - 1e-6;
		int cao = -99;
		for (int i = Mth.floor(x - n); i <= Mth.floor(x + n); i++) for (int j = Mth.floor(z - n); j <= Mth.floor(z + n); j++) {
			cao = Math.max(cao, dat.applyAsInt(i, j) + (cot.contains(new BlockPos(i, 0, j)) ? CAO : 0));
		}
		return Y + cao;
	}

	/** Dời theo một trục: bước lên được BUOC khối, gặp thứ cao hơn thì dừng sát nó. */
	private static double ap(double x, double y, double z, double v, double rong, boolean trucX) {
		double tu = trucX ? x : z, toi = tu + v, mep = v > 0 ? Math.floor(toi + rong / 2) - rong / 2 : Math.ceil(toi - rong / 2) + rong / 2;
		if ((trucX ? nen(toi, z, rong) : nen(x, toi, rong)) <= y + BUOC) return toi;
		return Math.abs(mep - tu) <= Math.abs(v) + 1e-5 && (trucX ? nen(mep, z, rong) : nen(x, mep, rong)) <= y + BUOC ? mep : tu;
	}

	/** toc: quãng đi được chia số tick. im: số lượt 20 tick liền nhau gần như đứng yên, lúc nhiều nhất. */
	private record Ket(int tick, Vec3 cho, double toc, int im) {}

	/** Đi tới người theo nhịp của Tran.diLai; chay: người chạy vòng quanh giữa sân chừng này radian mỗi tick. tick là -1 khi đứng im 60 tick (bộ chống kẹt sẽ dịch nó đi) hoặc quá 500 tick; cho là chỗ đứng cuối. */
	private static Ket di(double rong, double toc, Vec3 tu, Vec3 nguoi, double chay, boolean moi) throws Exception {
		kho = new PathTypeCache();
		Mob m = than(rong);
		if (moi) DuongRong.lap(m, rong);
		if (moi != m.getNavigation() instanceof DuongRong) throw new IllegalStateException("thay nham bo di duong, rong " + rong);
		PathNavigation d = m.getNavigation();
		m.setPos(tu);
		dat(LivingEntity.class, "speed", m, (float) toc);
		double vx = 0, vz = 0, tam = Tran.tamDanh((float) rong), gia = toc * toc * 0.98;
		Vec3 cu = tu;
		int yen = 0, im = 0, luc = 0;
		double quang = 0;
		for (int t = 1; t <= 500; t++) {
			gio++;
			Vec3 p = m.position();
			if (chay != 0) {
				double g = Math.atan2(nguoi.z - 0.5, nguoi.x - 0.5) + chay;
				nguoi = new Vec3(0.5 + Math.cos(g) * 12, nguoi.y, 0.5 + Math.sin(g) * 12);
			}
			if (Math.hypot(nguoi.x - p.x, nguoi.z - p.z) < tam) return new Ket(t, p, quang / t, im);
			if (t % 5 == 0) d.moveTo(nguoi.x, nguoi.y, nguoi.z, 1);
			d.tick();
			if (!d.isDone()) {
				Vec3 h = d.getPath().getNextEntityPos(m).subtract(p).horizontal();
				if (h.lengthSqr() > 1e-6) {
					h = h.normalize();
					vx += h.x * gia;
					vz += h.z * gia;
				}
			}
			double x = p.x, z = p.z;
			boolean xTruoc = Math.abs(vx) >= Math.abs(vz); // trục đi nhanh hơn xét trước, như Entity.collide
			for (int k = 0; k < 2; k++) if ((k == 0) == xTruoc) {
				double n = ap(x, p.y, z, vx, rong, true);
				if (n != x + vx) vx = 0;
				x = n;
			} else {
				double n = ap(x, p.y, z, vz, rong, false);
				if (n != z + vz) vz = 0;
				z = n;
			}
			m.setPos(x, nen(x, z, rong), z);
			luc = t;
			quang += Math.hypot(x - p.x, z - p.z);
			vx *= 0.546;
			vz *= 0.546;
			if (t % 20 == 0) {
				yen = m.position().distanceTo(cu) <= 1.2 ? yen + 1 : 0;
				cu = m.position();
				im = Math.max(im, yen);
				if (yen >= 3) break;
			}
		}
		return new Ket(-1, m.position(), quang / luc, im);
	}

	/** Vòng cột đúng như LsCotSup.dat dựng trên sân phẳng, chừa lối theo bề ngang thân. */
	private static Set<BlockPos> san(Random r, int so, double rong, Vec3 tam) {
		double dau = r.nextDouble() * Math.PI * 2;
		List<double[]> ds = new ArrayList<>();
		List<BlockPos> ra = new ArrayList<>();
		for (int i = 0; i < so; i++) for (int thu = 0; thu < LsCayHoi.THU; thu++) {
			double g = LsCayHoi.goc(i, so, dau, thu), d = LsCayHoi.xa(7.5, 8.5, i, thu), x = tam.x + Math.cos(g) * d, z = tam.z + Math.sin(g) * d;
			BlockPos o = new BlockPos(Mth.floor(x), 0, Mth.floor(z));
			if (ds.stream().anyMatch(c -> Math.hypot(c[0] - x, c[1] - z) < 4) || !LsCotSup.conLoi(o, ra, rong)) continue;
			ds.add(new double[] {x, z});
			ra.add(o);
			break;
		}
		return new HashSet<>(ra);
	}

	/** Bề ngang và tốc chạy: gấu ngủ (hẹp nhất được thay bộ), golem đứt vòm, golem xích thạch, lâu thuyền, bát đà thành. */
	private static final double[][] THAN = {{2.8, 0.25}, {3.08, 0.24}, {5.04, 0.24}, {7.02, 0.26}, {7.8, 0.23}};
	private static int ketGame;

	/** Cùng những sân ấy chạy cả hai bộ. DuongRong không được kẹt lần nào; số lần bộ của game kẹt in ra để so. */
	private static void nhieu(String ten, boolean tuGiua, IntFunction<Set<BlockPos>> dung, IntFunction<IntBinaryOperator> nenDat) throws Exception {
		for (double[] c : THAN) {
			double rong = rongNay = c[0];
			int[] ket = {0, 0}, lau = {0, 0};
			int lan = 0;
			Random r = new Random(25);
			String o = "";
			for (int i = 0; i < LAN; i++) {
				cot = dung.apply(i);
				dat = nenDat.apply(i);
				Vec3 tu = new Vec3(0.5, Y, 0.5);
				for (int thu = 0; !tuGiua && (thu == 0 || nen(tu.x, tu.z, rong) >= Y + CAO); thu++) tu = new Vec3(r.nextDouble() * 24 - 12, Y, r.nextDouble() * 24 - 12);
				double g = i % 4 == 0 ? 0 : r.nextDouble() * Math.PI * 2;
				BlockPos q = BlockPos.containing(0.5 + Math.cos(g) * 12, 0, 0.5 + Math.sin(g) * 12);
				if (cot.contains(q) || nen(tu.x, tu.z, rong) >= Y + CAO) continue; // người đứng trong cột, hay boss sinh ra đã vướng cột
				Vec3 nguoi = new Vec3(0.5 + Math.cos(g) * 12, Y + dat.applyAsInt(q.getX(), q.getZ()), 0.5 + Math.sin(g) * 12);
				tu = new Vec3(tu.x, nen(tu.x, tu.z, rong), tu.z);
				lan++;
				for (int k = 0; k < 2; k++) {
					Ket t = di(rong, c[1], tu, nguoi, 0, k == 1);
					if (t.tick < 0) ket[k]++;
					else lau[k] = Math.max(lau[k], t.tick);
					if (t.tick < 0 && k == 1) o = ", vd tu " + tu + " toi " + nguoi + " dung " + t.cho + " cot " + cot;
				}
			}
			ketGame += ket[0];
			Kiem.dung(ten + ", rong " + rong, ket[1] == 0 && lan >= LAN / 2, "bo cua game ket " + ket[0] + "/" + lan + ", lau nhat " + lau[0] + " tick; bo moi ket " + ket[1] + ", lau nhat " + lau[1] + " tick" + o);
		}
	}

	public static void main(String[] a) throws Exception {
		Kiem.moGame();
		MAY = vo(May.class);
		CHUNK = vo(Chunk.class);
		NGUON = vo(Nguon.class);
		W = vo(TheGioi.class);

		kho = new PathTypeCache();
		Kiem.dung("o goc cua than tam khoi, tam lech", DuongRong.goc(0.5, 8) == -3 && DuongRong.goc(4, 8) == 0 && DuongRong.goc(-3.6, 8) == -8, DuongRong.goc(-3.6, 8));
		Mob nho = than(2.66), leo = than(7);
		nho.getNavigation().getNodeEvaluator().setCanFloat(true);
		DuongRong.lap(nho, 2.66);
		dat(Mob.class, "navigation", leo, new WallClimberNavigation(leo, W));
		DuongRong.lap(leo, 7);
		Kiem.dung("than hep va than leo tuong giu bo cua game", nho.getNavigation().getClass() == GroundPathNavigation.class && leo.getNavigation() instanceof WallClimberNavigation, leo.getNavigation().getClass());
		DuongRong.lap(nho, 7.02);
		Kiem.dung("thay bo thi giu cac quyen da dat", nho.getNavigation() instanceof DuongRong && nho.getNavigation().getNodeEvaluator().canFloat() && !nho.getNavigation().getNodeEvaluator().canOpenDoors(), nho.getNavigation());

		// tới một ô thì game đếm lại lúc xét đứng im: 100 tick không đi xa hơn chỗ xét trước mới là kẹt
		Mob dem = than(7.02);
		DuongRong.lap(dem, 7.02);
		dem.setPos(0.5, Y, 0.5);
		PathNavigation dd = dem.getNavigation();
		dd.moveTo(12.5, Y, 0.5, 1);
		for (int i = 0; i < 40; i++) dd.tick();
		dem.setPos(dd.getPath().getNextEntityPos(dem));
		int oTruoc = dd.getPath().getNextNodeIndex();
		dd.tick();
		Kiem.dung("toi mot o thi dem lai luc xet dung im", dd.getPath().getNextNodeIndex() > oTruoc && lay(dd, "lastStuckCheck").equals(lay(dd, "tick")) && dem.position().equals(lay(dd, "lastStuckCheckPos")), lay(dd, "lastStuckCheck") + " " + lay(dd, "tick"));

		// jar 5: cột ở (8, 2) tính từ giữa sân, người ở (12, 0), boss đứng im ở (4,0; 4,9) sát cột
		cot = Set.of(new BlockPos(8, 0, 2), new BlockPos(-2, 0, 8), new BlockPos(-3, 0, -8));
		Vec3 giua = new Vec3(0.5, Y, 0.5), nguoi = new Vec3(12.5, Y, 0.5);
		Ket cu = di(7.02, 0.26, giua, nguoi, 0, false), moi = di(7.02, 0.26, giua, nguoi, 0, true);
		Kiem.dung("dung lai jar 5: bo cua game ket sat cot, mep than cham cot", cu.tick < 0 && Math.abs(cu.cho.x + 3.51 - 8) < 0.01 && cu.cho.z - 3.51 < 3, cu);
		Kiem.dung("dung lai jar 5: bo moi vong qua cot trong 80 tick", moi.tick > 0 && moi.tick <= 80, moi);

		IntFunction<Set<BlockPos>> vong = i -> san(new Random(i * 31L), LsCotSup.soCot(rongNay, 6), rongNay, giua);
		IntFunction<Set<BlockPos>> goc = i -> {
			Set<BlockPos> ra = new HashSet<>();
			for (LsGocKhuat.Tuong t : LsGocKhuat.boTri(i * 0x9E3779B97F4A7C15L, 5, LsGocKhuat.XA, rongNay)) for (int k = 0; k < LsGocKhuat.RONG; k++) ra.add(new BlockPos(t.o(k)[0], 0, t.o(k)[1]));
			return ra;
		};
		IntFunction<IntBinaryOperator> phang = i -> (x, z) -> 0, doc = i -> (x, z) -> Math.floorDiv(x + i % 3, 3), goGhe = i -> (x, z) -> Math.floorMod(x * 73856093 ^ z * 19349663 ^ i * 83492791, 11) == 0 ? 1 : 0;
		nhieu("vong cot", true, vong, phang);
		nhieu("vong cot, boss tu cho bat ky", false, vong, phang);
		nhieu("goc khuat", true, goc, phang);
		nhieu("goc khuat, boss tu cho bat ky", false, goc, phang);
		nhieu("vong cot tren doc", true, vong, doc);
		nhieu("vong cot tren dat go ghe", true, vong, goGhe);
		// người chạy vòng thì đường đổi liên tục: không được khựng, cũng không được lùi lại lấy đà mỗi lần đổi. Nhanh hơn boss thì không bắt kịp là phải
		dat = phang.apply(0);
		for (double[] c : THAN) for (double chay : new double[] {0.006, 0.012}) {
			rongNay = c[0];
			int im = 0;
			double toc = 0, hetToc = c[1] * c[1] * 0.98 / (1 - 0.546);
			for (int i = 0; i < LAN; i++) {
				cot = vong.apply(i);
				Ket t = di(c[0], c[1], giua, nguoi, i % 2 == 0 ? chay : -chay, true);
				im = Math.max(im, t.im);
				toc += t.toc / LAN;
			}
			Kiem.dung("vong cot, nguoi chay " + Math.round(chay * 12000) + " phan nghin khoi moi tick, rong " + c[0], im < 3 && toc > hetToc * 0.8, "dung yen lau nhat " + im * 20 + " tick, toc trung binh " + toc + " tren " + hetToc);
		}
		Kiem.dung("phep thu bat duoc loi: bo cua game co ket", ketGame > 15, ketGame);
		Kiem.xong();
	}
}
