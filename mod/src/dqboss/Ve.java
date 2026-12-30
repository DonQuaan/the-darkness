package dqboss;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.material.LavaFluid;
import net.minecraft.world.phys.Vec3;

/** Hạt, âm thanh và vật trưng bày (display). Vệt báo trước dùng tấm màu phẳng (text display) nên rất nhẹ mạng. */
final class Ve {
	private Ve() {}

	// ---------- Hạt ----------
	static ParticleOptions bui(int rgb, double co) {
		return new DustParticleOptions(rgb, (float) co);
	}

	static void hat(ServerLevel w, ParticleOptions p, Vec3 c, int n, double toa, double v) {
		hat(w, p, c, n, toa, toa, toa, v);
	}

	static void hat(ServerLevel w, ParticleOptions p, Vec3 c, int n, double dx, double dy, double dz, double v) {
		w.sendParticles(p, true, true, c.x, c.y, c.z, n, dx, dy, dz, v);
	}

	static void vong(ServerLevel w, ParticleOptions p, Vec3 c, double r) {
		int n = Math.clamp((int) (r * 5), 8, 40);
		double lech = w.getRandom().nextDouble();
		for (int i = 0; i < n; i++) {
			double g = Math.PI * 2 * (i + lech) / n;
			hat(w, p, c.add(Math.cos(g) * r, 0.1, Math.sin(g) * r), 1, 0, 0);
		}
	}

	static void duong(ServerLevel w, ParticleOptions p, Vec3 a, Vec3 b, double buoc) {
		if (a.distanceToSqr(b) > 80 * 80) return; // không ai thấy hết, chỉ tốn mạng
		int n = Math.max(1, (int) (a.distanceTo(b) / buoc));
		for (int i = 0; i <= n; i++) hat(w, p, a.lerp(b, (double) i / n), 1, 0, 0);
	}

	// ---------- Âm thanh ----------
	static void am(ServerLevel w, Vec3 c, SoundEvent s, double to, double cao) {
		w.playSound(null, c.x, c.y, c.z, s, SoundSource.HOSTILE, (float) to, (float) cao);
	}

	static void am(ServerLevel w, Vec3 c, Holder<SoundEvent> s, double to, double cao) {
		am(w, c, s.value(), to, cao);
	}

	/** Tiếng vỡ của một loại khối. */
	static void vo(ServerLevel w, Vec3 c, Block b, double to, double cao) {
		b.defaultBlockState().getSounds(w).breakSound().ifPresent(s -> am(w, c, s, to, cao));
	}

	// ---------- Mặt đất ----------
	/** Chunk đã nạp xong. Mọi chỗ đọc khối phải qua đây: đọc chunk chưa có thì game sinh nó ngay trên luồng chính, đứng cả server. */
	static boolean nap(ServerLevel w, double x, double z) {
		return w.getChunkSource().getChunkNow(Mth.floor(x) >> 4, Mth.floor(z) >> 4) != null;
	}

	static boolean nuoc(ServerLevel w, Vec3 c) {
		return nap(w, c.x, c.z) && w.getFluidState(BlockPos.containing(c)).getType() == Fluids.WATER;
	}

	/** Khối có va chạm (đứng lên được). */
	static boolean ran(ServerLevel w, double x, double y, double z) {
		if (!nap(w, x, z)) return false;
		BlockPos p = BlockPos.containing(x, y, z);
		return !w.getBlockState(p).getCollisionShape(w, p).isEmpty();
	}

	/** Mặt sàn gần nhất quanh độ cao cho trước (tìm lên 2, xuống 7 khối); không có thì trả độ cao cũ. */
	static double san(ServerLevel w, double x, double y, double z) {
		if (!nap(w, x, z)) return y;
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		int goc = Mth.floor(y + 0.01);
		for (int i = goc + 2; i >= goc - 7; i--) {
			p.set(Mth.floor(x), i, Mth.floor(z));
			var h = w.getBlockState(p).getCollisionShape(w, p);
			if (h.isEmpty()) continue;
			double mat = i + h.max(net.minecraft.core.Direction.Axis.Y);
			p.setY(i + 1);
			if (mat <= y + 2.6 && w.getBlockState(p).getCollisionShape(w, p).isEmpty()) return mat;
		}
		return y;
	}

	static Vec3 tren(ServerLevel w, Vec3 c) {
		return new Vec3(c.x, san(w, c.x, c.y, c.z), c.z);
	}

	/** c là mặt sàn thật: có khối đỡ, đủ cao cho người đứng, không phải đáy hồ dung nham. */
	static boolean dungDuoc(ServerLevel w, Vec3 c) {
		if (!ran(w, c.x, c.y - 0.2, c.z) || ran(w, c.x, c.y + 0.6, c.z) || ran(w, c.x, c.y + 1.6, c.z)) return false;
		return !(w.getFluidState(BlockPos.containing(c.x, c.y + 0.1, c.z)).getType() instanceof LavaFluid);
	}

	// ---------- Vật trưng bày ----------
	/** Tạo entity từ SNBT, chưa cho vào thế giới. */
	static Entity tao(ServerLevel w, EntityType<?> loai, String snbt, Vec3 c, float yaw) {
		CompoundTag t;
		try {
			t = TagParser.parseCompoundFully(snbt);
		} catch (CommandSyntaxException e) {
			throw new IllegalArgumentException(snbt, e);
		}
		Entity e = EntityType.loadEntityRecursive(loai, t, w, EntitySpawnReason.COMMAND, x -> x);
		if (e == null) throw new IllegalStateException("khong tao duoc " + loai);
		e.snapTo(c.x, c.y, c.z, yaw, 0);
		return e;
	}

	static String so(double... v) {
		StringBuilder b = new StringBuilder("[");
		for (double x : v) b.append(b.length() > 1 ? "," : "").append(String.format(Locale.ROOT, "%.4ff", x));
		return b.append(']').toString();
	}

	private static final String SANG = ",brightness:{sky:15,block:15},view_range:2f,teleport_duration:2,Tags:[\"" + DqBoss.VAT + "\"]";

	private static Entity tam(ServerLevel w, Vec3 c, float yaw, double rong, double dai, double lui, int argb) {
		// nền chữ của một dấu cách: phóng 8 x 4 lần thành ô vuông 1 khối; xoay -90 độ quanh trục X cho nằm ngửa
		String s = "{text:\" \",background:" + argb + ",transformation:{left_rotation:[-0.70711f,0f,0f,0.70711f],right_rotation:[0f,0f,0f,1f],translation:"
			+ so(-0.1 * rong, 0, lui) + ",scale:" + so(8 * rong, 4 * dai, 1) + "}" + SANG + "}";
		return tao(w, EntityTypes.TEXT_DISPLAY, s, c, yaw);
	}

	/** Trận pháp tròn báo trước: hai ô vuông lệch nhau 45 độ. Chiêu của boss dữ liệu vẽ thì trận nhớ hộ, chiêu bị cắt là vòng mất theo. */
	static void tranPhap(Tran t, Vec3 c, double r, int rgb, int song) {
		t.nhoVongBao(phapGiu(t, c, r, rgb, song));
	}

	/** Như tranPhap, trả hai ô vuông để người gọi gỡ sớm bằng t.boVat khi chiêu bị cắt. */
	static List<Entity> phapGiu(Tran t, Vec3 c, double r, int rgb, int song) {
		return List.of(oPhap(t, c, r, rgb, song, 0), oPhap(t, c, r, rgb, song, 1));
	}

	private static Entity oPhap(Tran t, Vec3 c, double r, int rgb, int song, int i) {
		double canh = r * 1.55;
		return t.vatBao(tam(t.w, c.add(0, 0.08 + 0.015 * i, 0), 45 * i, canh, canh, canh / 2, 0x58000000 | rgb), song);
	}

	/** Dải thẳng từ c theo hướng yaw (độ) để báo đường lao, tia. */
	static Entity dai(ServerLevel w, Vec3 c, float yaw, double dai, double rong, int rgb) {
		return tam(w, c.add(0, 0.1, 0), yaw + 180, rong, dai, 0, 0x66000000 | rgb);
	}

	/** Khối trưng bày, tâm ở giữa đáy. */
	static Entity khoi(ServerLevel w, String id, Vec3 c, double co) {
		return tao(w, EntityTypes.BLOCK_DISPLAY, "{block_state:{id:\"minecraft:" + id + "\"},transformation:{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],translation:"
			+ so(-co / 2, 0, -co / 2) + ",scale:" + so(co, co, co) + "}" + SANG + "}", c, 0);
	}

	/** Khối gắn quanh thân boss (là hành khách của boss): đứng cách trục lech khối, xoay theo yaw nên quay vòng được. */
	static Entity khoiGan(ServerLevel w, String id, double lech, double cao, double co, double yaw, Vec3 c) {
		return tao(w, EntityTypes.BLOCK_DISPLAY, "{block_state:{id:\"minecraft:" + id + "\"},transformation:{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],translation:"
			+ so(-co / 2, cao, lech - co / 2) + ",scale:" + so(co, co, co) + "}" + SANG + "}", c, (float) yaw);
	}

	/** Vật phẩm trưng bày luôn hướng theo yaw. */
	static Entity mon(ServerLevel w, String id, Vec3 c, float yaw, double co) {
		return tao(w, EntityTypes.ITEM_DISPLAY, "{item:{id:\"minecraft:" + id + "\",count:1},transformation:{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],translation:[0f,0f,0f],scale:"
			+ so(co, co, co) + "}" + SANG + "}", c, yaw);
	}

	static float yaw(Vec3 huong) {
		return (float) Math.toDegrees(Math.atan2(-huong.x, huong.z));
	}
}
