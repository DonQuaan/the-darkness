package dqchung;

import net.minecraft.server.level.ServerPlayer;

/** Đọc và trừ XP theo điểm. Tính từ cấp và phần lẻ (totalExperience không trừ khi tiêu cấp). */
public final class KinhNghiem {
	private KinhNghiem() {}

	/** XP đang có. */
	public static long co(ServerPlayer p) {
		long tong = Math.round((double) p.experienceProgress * p.getXpNeededForNextLevel());
		for (int c = 0; c < p.experienceLevel; c++) tong += xpCuaCap(c);
		return tong;
	}

	/** Thiếu thì không trừ, trả false. */
	public static boolean tru(ServerPlayer p, long so) {
		if (so < 0) throw new IllegalArgumentException("tru XP am: " + so);
		long co = co(p);
		if (co < so) return false;
		dat(p, co - so);
		return true;
	}

	private static void dat(ServerPlayer p, long diem) {
		int c = 0;
		while (diem >= xpCuaCap(c)) diem -= xpCuaCap(c++);
		p.setExperienceLevels(c);
		p.setExperiencePoints((int) diem);
	}

	/** XP để đi từ cấp c lên c+1, theo bảng của trò chơi gốc. */
	private static int xpCuaCap(int c) {
		if (c >= 30) return 112 + (c - 30) * 9;
		return c >= 15 ? 37 + (c - 15) * 5 : 7 + c * 2;
	}
}
