package dqduan;

import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Giao thừa 2027: nhắc trước 10 phút và 1 phút, rồi 23:59:52 giờ Việt Nam gọi pháo hoa của datapack phaohoa (nổ đúng 0 giờ, chữ "2027" nằm sẵn trong datapack
 * nên chỉ chạy năm đó). Nơi bắn: phía bắc điểm hồi sinh nếu có người ở gần, không thì phía bắc một người đang ở Overworld. Phải lùi ra vì chữ
 * xếp thành vòng tròn quay mặt ra ngoài: đứng ngay bên dưới là đứng trong vòng, đọc thấy chữ ngược.
 */
final class GiaoThua {
	/** Đồng hồ đếm 5-4-3-2-1 trong datapack dài 8 giây (160 tick). */
	static final long NO = ZonedDateTime.of(2027, 1, 1, 0, 0, 0, 0, ZoneId.of("Asia/Ho_Chi_Minh")).toEpochSecond(), BAN = NO - 8;
	/** Lỡ đúng giây đó (server vừa mở lại) vẫn bắn bù trong 5 phút. */
	private static final long BU = NO + 300;
	private static final int GAN = 64, CAO = 10, LUI = 45;
	private static int buoc = -1; // -1: chưa xem giờ lần nào (hoặc 3 nếu sổ ghi đã bắn); 0: chờ; 1: đã nhắc 10 phút; 2: đã nhắc 1 phút; 3: đã bắn hoặc đã qua

	private GiaoThua() {}

	static void mo() {
		buoc = So.d.daBanPhao ? 3 : -1;
	}

	static void tick(MinecraftServer s) {
		if (buoc == 3 || s.getTickCount() % 10 != 0) return;
		int moi = xem(Instant.now().getEpochSecond(), buoc, !s.getPlayerList().getPlayers().isEmpty());
		if (moi == buoc) return;
		int cu = buoc;
		buoc = moi;
		if (cu == -1 && moi != 3) return; // vừa mở server: không nhắc lại
		switch (moi) {
			case 1 -> DqDuan.noi("🎆 Còn 10 phút nữa là giao thừa! Pháo hoa bắn ở phía bắc điểm hồi sinh, về đó cùng xem nhé.", ChatFormatting.GOLD);
			case 2 -> DqDuan.noi("🎆 Còn 1 phút! Ra chỗ thoáng, nhìn lên trời phía bắc.", ChatFormatting.GOLD);
			case 3 -> {
				// chưa ai đứng yên ở Overworld (đang ở Nether, vừa vào nên đất chưa nạp): giữ bước cũ, nửa giây sau thử lại tới hết giờ bù
				if (Instant.now().getEpochSecond() > BU) return;
				if (ban(s) == null) buoc = 2;
				else {
					So.d.daBanPhao = true;
					So.luu();
				}
			}
			default -> {}
		}
	}

	/** Bước đúng ở giây này. Không có ai online thì chưa bắn, để người vào trễ vài phút vẫn được xem. */
	static int xem(long giay, int buoc, boolean coNguoi) {
		if (giay > BU) return 3;
		if (giay >= BAN) return coNguoi ? 3 : Math.max(buoc, 2);
		if (giay >= NO - 60) return 2;
		if (giay >= NO - 600) return 1;
		return 0;
	}

	/** Trả nơi đã bắn, null nếu chưa có ai ở Overworld đủ 10 giây hoặc chỗ bắn chưa chạy (lệnh trong mảnh đất chưa nạp là mất pháo). */
	static BlockPos ban(MinecraftServer s) {
		ServerLevel w = s.overworld();
		List<ServerPlayer> ds = s.getPlayerList().getPlayers().stream().filter(p -> p.level() == w && p.tickCount >= 200).toList();
		if (ds.isEmpty()) return null;
		BlockPos sinh = s.getRespawnData().pos();
		boolean gan = s.getRespawnData().dimension().equals(Level.OVERWORLD) && ds.stream().anyMatch(p -> p.blockPosition().closerThan(sinh, GAN));
		BlockPos o = Stream.concat(gan ? Stream.of(sinh) : Stream.empty(), ds.stream().map(ServerPlayer::blockPosition))
			.map(v -> v.north(LUI)).filter(w::isPositionEntityTicking).findFirst().orElse(null);
		if (o == null) return null;
		int y = Math.min(w.getHeight(Heightmap.Types.MOTION_BLOCKING, o.getX(), o.getZ()) + CAO, w.getMaxY() - 60);
		s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(),
			"execute in minecraft:overworld positioned " + o.getX() + " " + y + " " + o.getZ() + " run function nye2027:start");
		DqDuan.LOG.info("[GiaoThua] ban phao hoa o {} {} {}", o.getX(), y, o.getZ());
		return new BlockPos(o.getX(), y, o.getZ());
	}
}
