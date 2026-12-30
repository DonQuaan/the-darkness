package dq2vukhi;

import dq2nen.Chu;
import dq2nen.He;
import dq2nen.Nhip2;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.scores.Team;
import org.jspecify.annotations.Nullable;

/** Gọi Bạn: đánh dấu chỗ đang đứng bằng một cột sáng và báo toạ độ cho cả đội. Người không vào đội nào thì báo cho mọi người. */
public final class DongGoiBan implements Dong {
	/** Cột sáng cao chừng này khối, sống chừng này tick, vẽ lại mỗi VE tick. */
	private static final int CAO = 20, LAU = 600, VE = 10;

	/** nho: [0] lượt gọi, để lượt mới thay cột cũ. */
	@Override
	public boolean dung(Dung d) {
		ServerPlayer p = d.nguoi();
		ServerLevel w = p.level();
		BlockPos o = p.blockPosition().immutable();
		String toaDo = o.getX() + " " + o.getY() + " " + o.getZ(), ten = p.getName().getString(), chieu = w.dimension().identifier().toString();
		for (ServerPlayer q : w.getServer().getPlayerList().getPlayers()) {
			if (q == p || !cungDoi(doiCua(p), doiCua(q))) continue;
			String dau = q.level() == w
				? ten + " gọi bạn tới " + toaDo + ", " + DongDoQuang.chiDuong(o.getX() - q.getBlockX(), o.getY() - q.getBlockY(), o.getZ() - q.getBlockZ())
				: ten + " gọi bạn ở " + tenChieu(chieu) + ", toạ độ " + toaDo;
			Chu.chat(q, dau, ChatFormatting.GOLD);
		}
		Chu.chat(p, "Gọi Bạn: đã đánh dấu chỗ " + toaDo + ", cột sáng giữ " + ChayDong.giay(LAU) + " giây", ChatFormatting.GOLD);
		He he = d.he();
		w.playSound(null, o.getX() + 0.5, o.getY() + 1, o.getZ() + 0.5, he.tieng(), SoundSource.PLAYERS, 4.0F, 1.0F);
		double[] n = d.nho();
		double luot = ++n[0];
		Team doi = doiCua(p);
		cot(w, o, he, doi);
		Nhip2.lap(VE, LAU / VE, i -> {
			if (n[0] != luot || p.isRemoved() || !p.isAlive()) return false;
			cot(w, o, he, doi);
			return true;
		});
		return true;
	}

	/** Gửi riêng cho từng người trong đội đang ở cùng chiều, thấy được từ xa. */
	private static void cot(ServerLevel w, BlockPos o, He he, @Nullable Team doi) {
		for (ServerPlayer q : w.players()) {
			if (q.connection == null || !cungDoi(doi, doiCua(q))) continue;
			for (int k = 1; k <= CAO; k++) w.sendParticles(q, k % 2 == 0 ? he.hat() : ParticleTypes.END_ROD, true, true, o.getX() + 0.5, o.getY() + k, o.getZ() + 0.5, 1, 0.05, 0.2, 0.05, 0);
		}
	}

	/** Đội chơi chung của người này; đội chỉ để gắn chữ cạnh tên thì coi như không có. */
	private static @Nullable Team doiCua(ServerPlayer p) {
		Team doi = p.getTeam();
		return doi == null || doiTrangTri(doi.getName()) ? null : doi;
	}

	// ---- tính toán, thử được ngoài game

	/** Đội do danh hiệu đeo được và khung tên theo vùng (dq2coche) tự lập, không phải nhóm người chơi cùng nhau. */
	static boolean doiTrangTri(String ten) {
		return ten.startsWith("dq2dh.") || ten.startsWith("cc195_");
	}

	/** doiGoi null nghĩa là người gọi không vào đội nào, khi đó ai cũng được báo. */
	static boolean cungDoi(@Nullable Object doiGoi, @Nullable Object doiNghe) {
		return doiGoi == null || doiGoi == doiNghe;
	}

	/** Tên chiều cho người chơi đọc. */
	static String tenChieu(String ma) {
		return switch (ma) {
			case "minecraft:overworld" -> "Thế Giới Thường";
			case "minecraft:the_nether" -> "Địa Ngục";
			case "minecraft:the_end" -> "Vùng Kết Thúc";
			case "thapdem:mien" -> "Miền Thắp Đêm";
			case "thapdem:san" -> "sân đấu";
			default -> "một nơi khác";
		};
	}
}
