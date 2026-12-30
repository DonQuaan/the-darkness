package dqboss;

import java.util.function.Function;

/**
 * Một chiêu: tên hiện cho người chơi, mở từ giai đoạn nào, boss có đi lại được lúc tung không. ngat: số tick đầu mà người chơi còn ngắt được
 * chiêu này, 0 là không ngắt được.
 */
record Chieu(String ten, int gd, boolean diDuoc, Function<Tran, Chieu.Dien> tao, int ngat) {
	Chieu(String ten, int gd, boolean diDuoc, Function<Tran, Dien> tao) {
		this(ten, gd, diDuoc, tao, 0);
	}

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
