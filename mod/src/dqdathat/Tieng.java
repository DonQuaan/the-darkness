package dqdathat;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.NoteBlock;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Server làm nhạc công: hàng đợi nốt, mỗi gói chỉ gửi cho đúng người nghe. Nốt mới thêm hạt và dòng thanh cao thấp. */
final class Tieng {
	/** Bài thử tráo để đếm gói. */
	static BiConsumer<ServerPlayer, Packet<?>> gui = (p, g) -> p.connection.send(g);
	static BiConsumer<ServerPlayer, Component> chu = ServerPlayer::sendOverlayMessage;

	/** Trần số nốt gửi cho một người trong một nhịp; quá thì bỏ. */
	static final int TRAN_NHIP = 8;

	/** thanh = null: nốt đã biết, chỉ có tiếng. */
	private record Not(long luc, UUID ai, Vec3 cho, HoDat nhacCu, int bac, float to, @Nullable String thanh) {}

	private static final List<Not> CHO = new ArrayList<>();
	private static long nhip;

	private Tieng() {}

	static void dangKy() {}

	static void hen(Collection<ServerPlayer> ai, Vec3 cho, HoDat nhacCu, List<int[]> cau, float to) {
		hen(ai, cho, nhacCu, cau, to, Integer.MAX_VALUE);
	}

	/** moiTu: số thứ tự (đếm xuyên các câu) của nốt mới đầu tiên. Giữa hai câu nghỉ thêm một nhịp nốt. */
	static void hen(Collection<ServerPlayer> ai, Vec3 cho, HoDat nhacCu, List<int[]> cau, float to, int moiTu) {
		long luc = nhip + 1;
		int stt = 0;
		for (int[] c : cau) {
			for (int k = 0; k < c.length; k++, stt++, luc += CauHinh.nhipNot) {
				String thanh = stt >= moiTu ? "♪ " + Cau.thanh(Arrays.copyOf(c, k + 1)) : null;
				for (ServerPlayer p : ai) CHO.add(new Not(luc, p.getUUID(), cho, nhacCu, c[k], to, thanh));
			}
			luc += CauHinh.nhipNot;
		}
	}

	static void tick() {
		nhip++;
		if (CHO.isEmpty()) return;
		Map<UUID, Integer> daGui = new HashMap<>();
		for (var it = CHO.iterator(); it.hasNext();) {
			Not n = it.next();
			if (n.luc() > nhip) continue;
			it.remove();
			if (daGui.merge(n.ai(), 1, Integer::sum) <= TRAN_NHIP) phat(n);
		}
	}

	private static void phat(Not n) {
		ServerPlayer p = DqDatHat.may.getPlayerList().getPlayer(n.ai());
		if (p == null) return;
		int so = Cau.not(n.bac());
		Vec3 c = n.cho();
		if (!SoHat.so.cam.contains(n.ai())) {
			gui.accept(p, new ClientboundSoundPacket(n.nhacCu().nhacCu.getSoundEvent(), SoundSource.RECORDS, c.x, c.y, c.z, n.to(),
				NoteBlock.getPitchFromNote(so), p.getRandom().nextLong()));
		}
		if (n.thanh() == null) return;
		// count = 0 thì độ lệch x là màu của hạt nốt
		p.level().sendParticles(p, ParticleTypes.NOTE, false, false, c.x, c.y + 2.2, c.z, 0, so / 24.0, 0, 0, 1);
		chu.accept(p, Component.literal(n.thanh()));
	}

	/** Người này thoát: bỏ mọi nốt còn chờ gửi cho họ. */
	static void huy(UUID nguoi) {
		CHO.removeIf(n -> n.ai().equals(nguoi));
	}

	/** Hệ tắt hay server dừng. */
	static void xoaHet() {
		CHO.clear();
	}
}
