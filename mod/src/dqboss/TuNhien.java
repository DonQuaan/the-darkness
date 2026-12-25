package dqboss;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Difficulty;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Hiếm khi boss tự tìm tới người chơi đủ mạnh: báo trước, chỉ hướng, tránh xa nhà. Mỗi phút xét một lần. */
final class TuNhien {
	private record Sap(LoaiBoss loai, ServerLevel w, Vec3 cho, UUID ai) {}

	private static @Nullable Sap sap;
	private static int con;

	private TuNhien() {}

	static void quen() {
		sap = null;
	}

	static boolean dangBao() {
		return sap != null;
	}

	static void tick(MinecraftServer s) {
		if (sap != null) {
			dem(s);
			return;
		}
		if (s.getTickCount() % 1200 != 600 || !CauHinh.tuNhien) return;
		if (System.currentTimeMillis() - SoTran.lanTuNhien < CauHinh.nghiPhut * 60_000L || !SoTran.dang.isEmpty() || NghiThuc.soHen() > 0) return;
		if (s.overworld().getRandom().nextDouble() < CauHinh.tyLeMoiPhut) thu(s);
	}

	private static void thu(MinecraftServer s) {
		List<ServerPlayer> ds = new ArrayList<>();
		for (ServerPlayer p : s.getPlayerList().getPlayers()) if (duManh(p)) ds.add(p);
		if (ds.isEmpty()) return;
		ServerPlayer p = ds.get(p0(s, ds.size()));
		List<LoaiBoss> con = new ArrayList<>(List.of(LoaiBoss.values()));
		java.util.Collections.shuffle(con);
		for (LoaiBoss l : con) {
			if (l.cuoi() && p.getArmorValue() < 19) continue; // bốn con cuối chém một nhát là xong bộ sắt, chỉ tự tìm người mặc cỡ kim cương
			if (CauHinh.cua(l).bat() && bao(l, p)) return;
		}
	}

	private static int p0(MinecraftServer s, int n) {
		return s.overworld().getRandom().nextInt(n);
	}

	static boolean duManh(ServerPlayer p) {
		return Tran.hopLe(p) && p.getArmorValue() >= CauHinh.giapToiThieu && p.level().getDifficulty() != Difficulty.PEACEFUL;
	}

	/** Tìm chỗ quanh p rồi bắt đầu đếm ngược; false nếu quanh đây không hợp. */
	static boolean bao(LoaiBoss l, ServerPlayer p) {
		if (l.noi.loi(p.level(), p.blockPosition()) != null && l.kieu != LoaiBoss.Kieu.BOI) return false;
		Vec3 c = DiaDiem.choTuNhien(l, p);
		if (c == null) return false;
		sap = new Sap(l, p.level(), c, p.getUUID());
		con = CauHinh.baoTruocGiay * 20;
		SoTran.lanTuNhien = System.currentTimeMillis(); // tính cả lần bị huỷ, để không báo hụt liên tục
		SoTran.luu();
		for (ServerPlayer x : p.level().players()) {
			double xa = x.position().distanceTo(c);
			if (xa < 160) x.sendSystemMessage(DqBoss.hien("Mặt đất rung nhẹ về hướng " + DiaDiem.huong(x.position(), c) + ", cách bạn chừng " + Math.round(xa / 5) * 5 + " khối. " + l.ten + " sẽ xuất hiện sau " + CauHinh.baoTruocGiay + " giây. Muốn né thì chạy hướng ngược lại!", ChatFormatting.GOLD), false);
		}
		return true;
	}

	private static void dem(MinecraftServer s) {
		Sap x = sap;
		if (con % 20 == 0) {
			ServerPlayer p = null;
			for (ServerPlayer y : x.w.players()) if (y.getUUID().equals(x.ai)) p = y;
			String loi = p == null || !Tran.hopLe(p) || p.position().distanceTo(x.cho) > 80 || !Ve.nap(x.w, x.cho.x, x.cho.z) ? "người bỏ đi" : x.loai.noi.loi(x.w, BlockPos.containing(x.cho));
			if (loi != null || !DiaDiem.duCho(x.w, x.loai, x.cho)) {
				sap = null;
				for (ServerPlayer y : x.w.players()) if (y.position().distanceTo(x.cho) < 160) y.sendSystemMessage(DqBoss.hien("Tiếng rung lắng xuống. " + x.loai.ten + " đổi ý, đi ngủ tiếp.", ChatFormatting.GRAY), false);
				return;
			}
			Ve.am(x.w, x.cho, SoundEvents.WARDEN_HEARTBEAT, 4, 0.6);
			for (ServerPlayer y : x.w.players()) if (y.position().distanceTo(x.cho) < 96) y.sendOverlayMessage(Component.literal(x.loai.ten + " tới từ hướng " + DiaDiem.huong(y.position(), x.cho) + ": " + con / 20 + " giây").withColor(x.loai.rgb));
		}
		if (con % 5 == 0) {
			Ve.vong(x.w, Ve.bui(x.loai.rgb, 2.5), x.cho, 3);
			Ve.duong(x.w, Ve.bui(x.loai.rgb, 2.5), x.cho, x.cho.add(0, 12, 0), 1);
			Ve.hat(x.w, ParticleTypes.LARGE_SMOKE, x.cho.add(0, 0.5, 0), 8, 1.2, 0.02);
		}
		if (--con > 0) return;
		sap = null;
		DqBoss.goi(x.loai, x.w, x.cho);
	}
}
