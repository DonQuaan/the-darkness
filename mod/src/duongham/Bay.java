package duongham;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Cảm giác bay Elytra, chỉ trên server nhà (xem ServerNha). */
public final class Bay {
	private static final KhiDong KHI = new KhiDong();
	private static int nguon;
	private static long truoc;
	private static float yawTruoc, nghieng, tocFov;

	private Bay() {}

	/** Cờ lúc nối cộng máy chủ hiện tại: rời server, chơi đơn hay Realms đều thành false. */
	public static boolean trongServer() {
		Minecraft mc = Minecraft.getInstance();
		if (!ServerNha.dangVao() || mc.level == null || mc.hasSingleplayerServer()) return false;
		ServerData s = mc.getCurrentServer();
		return s != null && ServerNha.laNha(ServerAddress.parseString(s.ip).getHost().toLowerCase(java.util.Locale.ROOT));
	}

	public static Vec3 dongLuc(LocalPlayer p, Vec3 cu, Vec3 moi) {
		// rơi chậm thì để nguyên vanilla
		if (!CauHinh.dongLuc || !trongServer() || p.hasEffect(net.minecraft.world.effect.MobEffects.SLOW_FALLING)) return moi;
		if (p.getFallFlyingTicks() <= 1) {
			KHI.datLai();
			nguon = 0;
		}
		double k = KHI.heSoNgang(cu.length(), p.getXRot());
		if (p.tickCount % 4 == 0) nguon = timNhiet(p);
		return new Vec3(moi.x * k, KhiDong.nang(moi.y, nguon), moi.z * k);
	}

	/** Số khối xuống tới lửa/dung nham/lửa trại ngay dưới chân; 0 nếu không có hoặc bị khối đặc che. */
	private static int timNhiet(LocalPlayer p) {
		BlockPos.MutableBlockPos o = p.blockPosition().mutable();
		for (int d = 1; d <= 20; d++) {
			o.move(0, -1, 0);
			BlockState s = p.level().getBlockState(o);
			if (s.getBlock() instanceof BaseFireBlock || s.getFluidState().is(FluidTags.LAVA)
					|| s.getBlock() instanceof CampfireBlock && s.getValue(CampfireBlock.LIT)) return d;
			if (!s.getCollisionShape(p.level(), o).isEmpty()) return 0;
		}
		return 0;
	}

	/** Mỗi khung hình: lọc theo thời gian thật nên không phụ thuộc FPS. */
	public static void khungHinh() {
		long nay = System.nanoTime();
		float dt = (nay - truoc) / 1e9f;
		truoc = nay;
		LocalPlayer p = Minecraft.getInstance().player;
		if (p == null || !trongServer()) {
			nghieng = 0;
			tocFov = 0;
			return;
		}
		float yaw = p.getYRot();
		float xoay = Mth.wrapDegrees(yaw - yawTruoc);
		yawTruoc = yaw;
		if (dt <= 0 || dt > 0.25f) return;
		boolean bay = p.isFallFlying();
		// xoay 175 độ/giây là nghiêng hết mức
		float dich = bay && CauHinh.nghiengCamera ? Math.clamp(xoay / dt * 0.2f, -CauHinh.nghiengToiDa, CauHinh.nghiengToiDa) : 0;
		nghieng += (dich - nghieng) * (1 - (float) Math.exp(-dt / 0.18f));
		float toc = bay && CauHinh.fov ? (float) p.getDeltaMovement().length() * 20 : 0;
		tocFov += (toc - tocFov) * (1 - (float) Math.exp(-dt / 0.3f));
	}

	/** Độ nghiêng (dương = nghiêng phải) kèm rung rất nhỏ khi bổ nhào trên 35 khối/giây. */
	public static float nghieng() {
		float rung = 0;
		LocalPlayer p = Minecraft.getInstance().player;
		if (CauHinh.fov && p != null && p.isFallFlying() && p.getDeltaMovement().y < 0 && tocFov > 35 && trongServer()) {
			double t = System.nanoTime() / 1e9;
			rung = (float) (Math.sin(t * 47) + Math.sin(t * 73)) * 0.12f * Math.min(1, (tocFov - 35) / 15);
		}
		return nghieng + rung;
	}

	/** Nở tối đa 12 %, bắt đầu từ 20 và đủ ở 60 khối/giây. */
	public static float heSoFov() {
		float t = Math.clamp((tocFov - 20) / 40, 0, 1);
		return 1 + 0.12f * t * t * (3 - 2 * t);
	}
}
