package dqchung;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.function.LongConsumer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Sự kiện giữa các mod: mod gây ra gọi hàm phát, mod quan tâm đăng ký nghe. Chỉ gọi trên luồng game. */
public final class SuKien {
	/** NGU: chưa tới lượt; SANG: chuông sáng đợi rung; BAO: đã rung, đang đếm lùi; DANH: đang đánh. */
	public enum TrangThaiRaid { NGU, SANG, BAO, DANH }

	public interface BossHa {
		void nghe(String maBoss, Set<UUID> duCong, Set<UUID> lanDau, boolean trongRaid);
	}

	/** Nơi một con boss vừa ngã. */
	public record NoiHa(ServerLevel w, Vec3 cho) {}

	public interface DoiRaid {
		void nghe(TrangThaiRaid cu, TrangThaiRaid moi);
	}

	private static final List<Consumer<Set<UUID>>> THANG = new CopyOnWriteArrayList<>();
	private static final List<BossHa> BOSS = new CopyOnWriteArrayList<>();
	private static final List<DoiRaid> RAID = new CopyOnWriteArrayList<>();
	private static final List<LongConsumer> SANG_NGAY = new CopyOnWriteArrayList<>();
	private static TrangThaiRaid raid = TrangThaiRaid.NGU;
	private static @Nullable NoiHa noiHa;

	private SuKien() {}

	/** Nghe khi nhóm thắng raid (UUID những người dự trận). */
	public static void ngheRaidThang(Consumer<Set<UUID>> f) {
		THANG.add(f);
	}

	/** Nghe khi một boss bị hạ. */
	public static void ngheBossHa(BossHa f) {
		BOSS.add(f);
	}

	/** Nghe khi raid đổi trạng thái. */
	public static void ngheRaidDoiTrangThai(DoiRaid f) {
		RAID.add(f);
	}

	/** Nghe khi sang ngày game mới (NgayChoi đã cộng xong). */
	public static void ngheSangNgay(LongConsumer f) {
		SANG_NGAY.add(f);
	}

	/** Raid gọi khi thắng một trận. */
	public static void raidThang(Set<UUID> ai) {
		for (var f : THANG) chay(() -> f.accept(ai));
	}

	/** Boss gọi khi một boss bị hạ. */
	public static void bossHa(String maBoss, Set<UUID> duCong, Set<UUID> lanDau, boolean trongRaid) {
		for (var f : BOSS) chay(() -> f.nghe(maBoss, duCong, lanDau, trongRaid));
	}

	/** Như trên, kèm nơi boss ngã: trong lúc phát tin, người nghe hỏi noiHa(). */
	public static void bossHa(String maBoss, Set<UUID> duCong, Set<UUID> lanDau, boolean trongRaid, ServerLevel w, Vec3 cho) {
		NoiHa cu = noiHa;
		noiHa = new NoiHa(w, cho);
		try {
			bossHa(maBoss, duCong, lanDau, trongRaid);
		} finally {
			noiHa = cu;
		}
	}

	/** Nơi boss vừa ngã; chỉ có trong lúc đang phát tin hạ boss, null khi bên phát không cho biết. Việc hẹn sang tick sau phải tự giữ lại. */
	public static @Nullable NoiHa noiHa() {
		return noiHa;
	}

	/** Raid gọi mỗi khi đổi trạng thái; trùng trạng thái cũ thì không phát. */
	public static void raidDoiTrangThai(TrangThaiRaid moi) {
		TrangThaiRaid cu = raid;
		if (cu == moi) return;
		raid = moi;
		for (var f : RAID) chay(() -> f.nghe(cu, moi));
	}

	/** Raid gọi một lần lúc mở thế giới, sau khi đọc sổ: ghi nhớ trạng thái mà không báo ai (tránh báo "chuông sáng" lại sau mỗi lần bật). */
	public static void napTrangThaiRaid(TrangThaiRaid t) {
		raid = t;
	}

	/** Trạng thái raid hiện tại (NGU nếu mod raid chưa báo gì). */
	public static TrangThaiRaid trangThaiRaid() {
		return raid;
	}

	static void sangNgay(long homNay) {
		for (var f : SANG_NGAY) chay(() -> f.accept(homNay));
	}

	static void dong() {
		raid = TrangThaiRaid.NGU;
	}

	/** Một mod nghe bị lỗi không được kéo sập server hay chặn mod khác. */
	private static void chay(Runnable r) {
		try {
			r.run();
		} catch (RuntimeException e) {
			DqChung.LOG.error("[SuKien] ham nghe loi", e);
		}
	}
}
