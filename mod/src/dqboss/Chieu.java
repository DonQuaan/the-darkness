package dqboss;

import java.util.function.Function;

/** Một chiêu: tên hiện cho người chơi, mở từ giai đoạn nào, boss có đi lại được lúc tung không. */
record Chieu(String ten, int gd, boolean diDuoc, Function<Tran, Chieu.Dien> tao) {
	/** Chiêu đang diễn ra: tick nhận số tick đã trôi từ lúc bắt đầu, trả false khi xong. */
	interface Dien {
		boolean tick(int t);

		/** Bị cắt ngang (đổi giai đoạn, trận kết thúc, chunk bị gỡ): trả boss về bình thường. */
		default void dut() {}
	}

	static Chieu dung(String ten, int gd, Function<Tran, Dien> tao) {
		return new Chieu(ten, gd, false, tao);
	}

	static Chieu di(String ten, int gd, Function<Tran, Dien> tao) {
		return new Chieu(ten, gd, true, tao);
	}
}
