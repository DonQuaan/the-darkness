package dq2quai;

import dq2nen.Bat;
import dq2nen.Goi2;
import dq2nen.Khoi2;
import dq2nen.Noi;
import dq2nen.SuatQuai;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.IntPredicate;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.cubemob.AbstractCubeMob;
import net.minecraft.world.entity.monster.zombie.Drowned;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.material.WaterFluid;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Gọi một con quái 2.0 theo mã (Noi.quai): giữ suất của trận, tìm chỗ đứng quanh điểm được cho, mặc loài rồi thả. */
public final class GoiQuai2 implements Goi2 {
	/** Tìm chỗ đứng trong chừng này khối quanh điểm được cho. */
	static final int BAN_KINH = 6;
	/** Các ô lệch so với điểm cho: gần trước xa sau, cùng khoảng cách thì ngang tầm trước, trên trước dưới. */
	static final List<int[]> LECH = lech(BAN_KINH);

	@Override
	public void dangKy() {
		Noi.quai = GoiQuai2::goi;
	}

	// ---------- Phần thuần ----------
	static List<int[]> lech(int bk) {
		List<int[]> ds = new ArrayList<>();
		for (int x = -bk; x <= bk; x++)
			for (int y = -bk; y <= bk; y++)
				for (int z = -bk; z <= bk; z++)
					if (x * x + y * y + z * z <= bk * bk) ds.add(new int[] {x, y, z});
		ds.sort(Comparator.<int[]>comparingInt(o -> o[0] * o[0] + o[1] * o[1] + o[2] * o[2]).thenComparingInt(o -> Math.abs(o[1])).thenComparingInt(o -> -o[1]));
		return List.copyOf(ds);
	}

	/** Ô lệch đầu tiên đứng được, null khi không ô nào. */
	static int @Nullable [] tim(List<int[]> lech, Predicate<int[]> duoc) {
		for (int[] o : lech) if (duoc.test(o)) return o;
		return null;
	}

	/** Thân đi bộ kỵ ngập đầu: zombie, husk ngâm lâu là hoá xác đuối, mất lớp da và nết của loài; dân làng zombie giữ chung một luật. */
	static boolean kyNuoc(EntityType<?> than) {
		return than == EntityTypes.ZOMBIE || than == EntityTypes.HUSK || than == EntityTypes.ZOMBIE_VILLAGER;
	}

	/** Đứng chân ở độ cao y, mắt cao hơn chân mat, thì đầu có ngập không; chỉ xét thân kỵ nước. nuoc: ô ở độ cao ấy trong cột đang đứng có nước. */
	static boolean ngapDau(EntityType<?> than, double y, double mat, IntPredicate nuoc) {
		return kyNuoc(than) && nuoc.test(Mth.floor(y + mat));
	}

	/** Loài này có được ra ở độ khó ấy không. Yên bình: không loài thù địch nào ra, kể cả loài mượn thân thú mà game không tự xoá; loài khác thì theo thân. */
	static boolean raDuoc(Difficulty doKho, SoQuai.Loai l) {
		return doKho != Difficulty.PEACEFUL || !l.dich() && l.than().isAllowedInPeaceful();
	}

	// ---------- Phần đụng game ----------
	/** Con đang sống có được sinh thêm con cùng loài ở độ khó hiện giờ không (tách đôi, gọi bầy). */
	static boolean sinhThemDuoc(Net.Con c) {
		SoQuai.Loai l = SoQuai.loai(c.ma);
		return l != null && raDuoc(c.w().getDifficulty(), l);
	}

	/** Con này to lên bao nhiêu lần khi mặc loài l (gồm cả thân nhầy bị nâng cỡ 2 trong SoQuai.mac). */
	static double phong(Mob m, SoQuai.Loai l) {
		double he = l.co();
		if (l.danh() > 0 && m instanceof AbstractCubeMob x && x.getSize() < 2) he *= 2.0 / x.getSize();
		return he;
	}

	/** Hộp con quái sẽ chiếm khi đã mặc loài l và đứng tại (x, y, z). */
	static AABB hop(Mob m, SoQuai.Loai l, double x, double y, double z) {
		double he = phong(m, l), nua = m.getBbWidth() * he / 2;
		return new AABB(x - nua, y, z - nua, x + nua, y + m.getBbHeight() * he, z + nua);
	}

	static @Nullable Mob goi(String ma, ServerLevel w, Vec3 cho, @Nullable UUID tran) {
		return goi(ma, w, cho, tran, m -> {});
	}

	/** truoc chạy khi con quái đã thành loài nhưng chưa vào thế giới: mod khác (Runeforged) đọc con quái đúng lúc nó vào, sửa sau là muộn. */
	static @Nullable Mob goi(String ma, ServerLevel w, Vec3 cho, @Nullable UUID tran, Consumer<Mob> truoc) {
		try {
			if (ma == null || w == null || cho == null || !Bat.co("nd.quai") || tran != null && SuatQuai.con(tran) <= 0) return null;
			SoQuai.Loai l = SoQuai.loai(ma);
			// thân quái mà vẫn thả ở Yên bình thì game xoá ngay nhịp sau, trận sẽ tưởng đã hạ được nó
			if (l == null || !raDuoc(w.getDifficulty(), l)) return null;
			if (!(l.than().create(w, EntitySpawnReason.MOB_SUMMONED) instanceof Mob m)) return null;
			Vec3 o = choDung(w, m, l, cho);
			if (o == null) return null;
			m.snapTo(o.x, o.y, o.z, m.getRandom().nextFloat() * 360, 0);
			if (!SoQuai.mac(m, ma, tran)) return null;
			boolean vao = false;
			try {
				truoc.accept(m);
				vao = w.addFreshEntity(m);
			} finally {
				if (!vao) SoQuai.bo(m);
			}
			if (!vao) return null;
			if (tran != null) SuatQuai.nhan(tran, m);
			return m;
		} catch (RuntimeException | LinkageError e) {
			Khoi2.LOG.error("[2.0] khong goi duoc quai {}", ma, e);
			return null;
		}
	}

	/** Chỗ đứng gần điểm cho nhất; loài sống dưới nước thì tìm trong nước trước, không có mới lên chỗ có sàn. */
	private static @Nullable Vec3 choDung(ServerLevel w, Mob m, SoQuai.Loai l, Vec3 cho) {
		BlockPos goc = BlockPos.containing(cho);
		int[] o = null;
		if (m instanceof Drowned || m.is(EntityTypeTags.AQUATIC)) o = tim(LECH, x -> duoc(w, m, l, diem(cho, goc, x), true));
		if (o == null) o = tim(LECH, x -> duoc(w, m, l, diem(cho, goc, x), false));
		return o == null ? null : diem(cho, goc, o);
	}

	/** Ô lệch (0,0,0) là đúng điểm được cho; các ô khác là giữa mặt đáy của khối. */
	private static Vec3 diem(Vec3 cho, BlockPos goc, int[] o) {
		if (o[0] == 0 && o[1] == 0 && o[2] == 0) return cho;
		return new Vec3(goc.getX() + o[0] + 0.5, goc.getY() + o[1], goc.getZ() + o[2] + 0.5);
	}

	/** Đứng được: vùng đã nạp, có sàn (hoặc trong nước khi trongNuoc), thân kỵ nước thì đầu phải khô, không kẹt trong tường, không dính dung nham. */
	private static boolean duoc(ServerLevel w, Mob m, SoQuai.Loai l, Vec3 v, boolean trongNuoc) {
		BlockPos o = BlockPos.containing(v);
		if (!w.isLoaded(o) || w.isOutsideBuildHeight(o) || !w.getWorldBorder().isWithinBounds(o)) return false;
		if (trongNuoc) {
			if (w.getFluidState(o).getType() != Fluids.WATER) return false;
		} else {
			BlockPos san = BlockPos.containing(v.x, v.y - 0.1, v.z);
			if (w.getBlockState(san).getCollisionShape(w, san).isEmpty()) return false;
			if (ngapDau(l.than(), v.y, m.getEyeHeight() * phong(m, l), y -> w.getFluidState(o.atY(y)).getType() instanceof WaterFluid)) return false;
		}
		AABB hop = hop(m, l, v.x, v.y, v.z);
		if (!w.noCollision(hop)) return false;
		for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(hop.minX, hop.minY, hop.minZ), BlockPos.containing(hop.maxX, hop.maxY, hop.maxZ)))
			if (!w.isLoaded(p) || w.getFluidState(p).getType() == Fluids.LAVA) return false; // hộp lấn sang chunk chưa nạp thì bỏ, không ép nạp
		return true;
	}
}
