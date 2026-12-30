package dqboss;

import dq2nen.Khoi2;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;

/**
 * Bảng tin của trận boss dữ liệu: ai muốn theo dõi trận thì them(...) trong dangKy(); chỗ xảy ra việc thì gọi hàm phát tương ứng. Nhờ vậy bộ nạp chiêu,
 * khuôn chiêu, cách phá, luật sân, phá bộ phận không gọi lớp của nhau.
 * Ai phát: DlTran phát batDau, nhip, danh, dinh, sangGd, xong. DlChieu phát chieu (lúc chiêu bắt đầu và lúc xong hoặc bị cắt). Khuôn chiêu phát viec.
 */
final class DlNghe {
	interface NgheTran {
		default void batDau(Tran t) {}

		default void nhip(Tran t, int tuoi) {}

		/** Người chơi vừa đánh trúng boss; st là sát thương trước lớp bền (DlBen), nên máu thật boss mất có thể ít hơn st. */
		default void danh(Tran t, ServerPlayer p, DamageSource s, float st) {}

		/** Người chơi bị đòn của boss; chan: đã đỡ bằng khiên. */
		default void dinh(Tran t, ServerPlayer p, boolean chan) {}

		/** Chiêu của khuôn modun bắt đầu (mo = true) hoặc kết thúc, kể cả bị cắt ngang (mo = false). Chiêu ghép phát cho từng khuôn. */
		default void chieu(Tran t, String modun, boolean mo) {}

		/** Việc người chơi làm được với một chiêu: "tra_dan" đánh trả một viên đạn, "vo_khien" phá một khiên, "no_moi" kích một mồi. */
		default void viec(Tran t, String viec, ServerPlayer p) {}

		default void sangGd(Tran t, int gd) {}

		default void xong(Tran t) {}
	}

	private static final List<NgheTran> DS = new ArrayList<>();

	private DlNghe() {}

	static void them(NgheTran n) {
		DS.add(n);
	}

	static void phat(Consumer<NgheTran> viec) {
		for (NgheTran n : DS) {
			try {
				viec.accept(n);
			} catch (RuntimeException e) {
				Khoi2.LOG.error("[2.0] loi khi nghe tran boss", e);
			}
		}
	}

	static void viec(Tran t, String viec, ServerPlayer p) {
		phat(n -> n.viec(t, viec, p));
	}
}
