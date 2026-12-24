package dqduan;

import dqmay.MayApi;
import java.util.List;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Mọi chỗ mod này hỏi mod khác nằm ở đây, đổi một chỗ là xong. dqboss và dqraid gọi thẳng; dqmay, dqtoiuu, quantri
 * không bắt buộc: thiếu thì coi như không có, không văng (hai mod sau hỏi qua ObjectShare của Fabric, như dqtoiuu đã làm).
 */
final class Cau {
	/** Bốn boss cuối (LoaiBoss.cuoi()): cần giáp từ 19. */
	private static final Set<String> CUOI = Set.of("thach_ve", "nuot_sang", "diem_vuong", "hu_khong");

	private Cau() {}

	/** Mã các boss đang bật, từ dễ tới khó. */
	static List<String> bossMa() {
		return dqboss.RaidApi.ma();
	}

	static int giapCan(String ma) {
		return CUOI.contains(ma) ? 19 : 15;
	}

	/** Đang có trận boss (kể cả boss trong raid) trong 96 khối. */
	static boolean coBossGan(ServerLevel w, Vec3 c) {
		return dqboss.RaidApi.coTranGan(w, c);
	}

	/** Đưa tới căn cứ để rung chuông (mod raid tự kiểm điều kiện và báo lý do). */
	static void toiCanCu(ServerPlayer p) {
		dqraid.RaidApi.toiCanCu(p);
	}

	/** Đăng ký chuông raid: mod raid giữ sổ chuông. */
	static void datChuong(ServerLevel w, BlockPos o) {
		dqraid.RaidApi.datChuong(w, o);
	}

	/** Có máy farm đang bị ngắt vì server nặng (mod dqmay). */
	static boolean mayNghi() {
		return FabricLoader.getInstance().isModLoaded("dqmay") && !MayApi.dangNghi().isEmpty();
	}

	private static @Nullable Object chung(String khoa) {
		return FabricLoader.getInstance().getObjectShare().get(khoa);
	}

	/** Van quái đang khép hoặc tầm mô phỏng đang bị bớt (mod dqtoiuu). */
	static boolean serverNang() {
		return chung("dqtoiuu:dangKhep") instanceof BooleanSupplier b && b.getAsBoolean();
	}

	/** Người này còn "Quay lại" được không (mod quản trị). Chưa có hàm hỏi thì cứ cho bấm, lệnh tự kiểm lại. */
	@SuppressWarnings("unchecked")
	static boolean coQuayLai(ServerPlayer p) {
		return !(chung("dqquantri:coQuayLai") instanceof Predicate<?> f) || ((Predicate<ServerPlayer>) f).test(p);
	}

	/** Bậc khó của riêng người này (G8, mod quản trị); -1 nếu chưa có. */
	@SuppressWarnings("unchecked")
	static int bacCua(ServerPlayer p) {
		return chung("dqquantri:bacCua") instanceof ToIntFunction<?> f ? ((ToIntFunction<ServerPlayer>) f).applyAsInt(p) : -1;
	}

	/** Báo mod quản trị đọc lại world/quantri/vungnha.json ngay. */
	static void docVungNha() {
		if (chung("dqquantri:docVungNha") instanceof Runnable r) r.run();
	}
}
