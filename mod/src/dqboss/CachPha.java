package dqboss;

import dq2nen.loi.ThamSo;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Một cách phá (dq2/cachpha): việc người chơi chủ động làm để boss choáng. dung() gọi mỗi khi trận bắt đầu và trả một đối tượng MỚI giữ trạng thái
 * của riêng trận ấy. Xong thì gọi t.pha(tick choáng, lời màn hình, null). Phải làm được một mình.
 */
interface CachPha {
	Dang dung(Tran t, ThamSo p);

	interface Dang {
		/** Mỗi tick của trận; tuoi là số tick từ đầu trận. */
		void nhip(int tuoi);

		/** Người chơi vừa gây st máu cho boss. */
		default void danh(ServerPlayer p, DamageSource s, float st) {}

		/** Người chơi bị đòn của boss, chan = đã đỡ bằng khiên. */
		default void dinh(ServerPlayer p, boolean chan) {}

		default InteractionResult cham(ServerPlayer p, InteractionHand tay, BlockHitResult o) {
			return InteractionResult.PASS;
		}

		/** Boss bắt đầu (mo) hoặc kết thúc chiêu của khuôn này ("lao", "do_khien"...). */
		default void chieu(String modun, boolean mo) {}

		/** Người chơi làm được một việc với chiêu: "tra_dan", "vo_khien", "no_moi" (xem DlNghe). */
		default void viec(String viec, ServerPlayer p) {}

		/** Trận xong hay huỷ: dọn mọi thứ đã đặt. */
		default void don() {}
	}
}
