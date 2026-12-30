package dqboss;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

/**
 * Theo nhịp: phách BƯỚC và phách ĐỨNG luân phiên. Lúc điểm phách, đi hay đứng sai loại thì trúng. Người chơi không cần tìm chỗ né,
 * chỉ cần nghe: chuông cao thì bước, trống trầm thì dừng.
 */
final class MdTheoNhip implements MoDun {
	private static final int VANG = 0xFFC83D, LAM = 0x4FC3F7;
	/** Quãng đi được đo trong bấy nhiêu tick trước lúc điểm. */
	static final int CUA_SO = 6;

	@Override
	public Chieu.Dien dung(Tran t, LuotChieu l) {
		int nhip = l.p.nguyen("nhip"), so = l.p.nguyen("so");
		int bao = Math.max(Mau.bao(t, l.bao), nhip * 2); // đủ chỗ cho hai phách thử
		Map<UUID, ArrayDeque<Vec3>> vet = new HashMap<>();
		return i -> {
			for (ServerPlayer p : t.gan) {
				ArrayDeque<Vec3> q = vet.computeIfAbsent(p.getUUID(), u -> new ArrayDeque<>());
				q.addLast(p.position());
				if (q.size() > CUA_SO + 1) q.removeFirst();
			}
			// k: số thứ tự phách đang tới, -2 và -1 là hai phách thử nằm cuối phần báo; con: số tick còn lại tới lúc điểm
			int tu = i - (bao - nhip * 2);
			if (tu < 0) {
				if (i % 5 == 0) Ve.vong(t.w, Ve.bui(l.rgb, 1.4), t.boss.position(), 2.5);
				return true;
			}
			int k = Math.floorDiv(tu, nhip) - 2, con = nhip - tu % nhip;
			boolean buoc = laBuoc(k);
			if (tu % nhip == 0) {
				Component loi = Component.literal(buoc ? "BƯỚC" : "ĐỨNG").withStyle(ChatFormatting.BOLD, buoc ? ChatFormatting.GOLD : ChatFormatting.AQUA);
				for (ServerPlayer p : t.gan) p.sendOverlayMessage(loi);
			}
			if (con % 3 == 0) for (ServerPlayer p : t.gan) Ve.vong(t.w, Ve.bui(buoc ? VANG : LAM, 1.3), p.position(), 0.5 + 1.6 * con / nhip);
			if (con > 1) return true;
			t.vungTay();
			for (ServerPlayer p : List.copyOf(t.gan)) {
				Ve.am(t.w, p.position(), buoc ? SoundEvents.NOTE_BLOCK_BELL : SoundEvents.NOTE_BLOCK_BASEDRUM, 1.4, buoc ? 1.5 : 0.7);
				ArrayDeque<Vec3> q = vet.get(p.getUUID());
				if (k < 0 || q == null || q.size() <= CUA_SO || !t.trongTran(p)) continue; // phách thử, hoặc vừa vào sân chưa đủ vết để đo
				Vec3 d = p.position().subtract(q.peekFirst());
				if (trung(buoc, Math.hypot(d.x, d.z))) {
					Ve.hat(t.w, l.he.hat(), p.position().add(0, 0.2, 0), 14, 0.4, 0.05);
					l.trung(t, p);
				}
			}
			return k < so - 1;
		};
	}

	/** Phách 0 (phách thật đầu tiên) và phách thử đầu là BƯỚC, rồi xen kẽ. */
	static boolean laBuoc(int k) {
		return Math.floorMod(k, 2) == 0;
	}

	/** di: quãng đi ngang trong CUA_SO tick. Đi bộ là chừng 1,3 khối, đi rón rén 0,39; khoảng 0,35 tới 0,8 không bao giờ trúng. */
	static boolean trung(boolean buoc, double di) {
		return buoc ? di < 0.35 : di > 0.8;
	}
}
