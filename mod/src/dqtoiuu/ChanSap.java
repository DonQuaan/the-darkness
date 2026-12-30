package dqtoiuu;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jspecify.annotations.Nullable;

/**
 * Một con quái hay một khối của mod ném lỗi thì cả server sập, và thế giới đã lưu con đó nên bật lại là sập tiếp. Ở đây lỗi được chặn ngay tại vật gây ra:
 * quái hoang, quái raid, thân boss thì bỏ (game thả con khác); vật còn lại (thú nuôi, dân làng, rương, máy...) thì cho nghỉ 10 giây rồi thử lại,
 * lỗi đủ 5 lần thì đứng yên tới khi nạp lại chunk hoặc bật lại server. Không vật nào của người chơi bị xoá. Người chơi đang cưỡi mà lỗi thì được thả xuống; lỗi khác của người chơi và lỗi hết bộ nhớ thì để như game gốc.
 */
public final class ChanSap {
	/** Đánh dấu con bị bỏ vì lỗi: mod raid tính là đã hạ, không thả lại đúng loài đó. */
	public static final String THE = "dq.hong";
	static final int NGHI = 200, TOI_DA = 5, QUEN = 6000;

	private static final class Hong {
		int lan;
		int luc;
	}

	/**
	 * Khoá là chính thực thể hay khối (không theo toạ độ: đập máy hỏng đi đặt máy mới thì máy mới chạy bình thường), vật mất thì mục tự mất.
	 * Bình thường rỗng, nên mỗi tick chỉ tốn một phép hỏi.
	 */
	private static final Map<Object, Hong> SO = new WeakHashMap<>();
	private static final Set<String> DA_IN = new HashSet<>();
	private static int tong;
	/** Lỗi đã từ chối nhận (của người chơi, hết bộ nhớ): lớp bọc của con vật họ đang cưỡi cũng phải ném tiếp, đừng đổ cho con vật. */
	private static @Nullable Throwable tuChoi;

	private ChanSap() {}

	/** Đang nghỉ thì bỏ lượt tick. Người cưỡi chỉ được chạy qua con vật họ cưỡi, nên phải thả xuống, không thì kẹt trên lưng nó. */
	public static boolean nghi(Entity e) {
		if (SO.isEmpty() || !(e.level() instanceof ServerLevel w) || !nghi(e, w.getServer().getTickCount())) return false;
		if (e.isVehicle()) e.ejectPassengers();
		return true;
	}

	public static boolean nghi(BlockEntity b) {
		return !SO.isEmpty() && b.getLevel() instanceof ServerLevel w && nghi(b, w.getServer().getTickCount());
	}

	private static boolean nghi(Object vat, int nay) {
		Hong h = SO.get(vat);
		return h != null && (h.lan >= TOI_DA || nay < h.luc + NGHI);
	}

	/** Lỗi trong tick của thực thể. false = không nhận, cứ ném tiếp như game gốc. */
	public static boolean nhan(Entity e, Throwable loi) {
		if (e instanceof Player p && p.isPassenger() && !hetBoNho(loi)) { // thường là lỗi của con vật đang cưỡi, mà game lưu kèm nó với người chơi nên vào lại là sập tiếp
			String xe = p.getVehicle().getType().toShortString();
			try {
				p.stopRiding();
			} catch (RuntimeException | Error x) {
				p.removeVehicle();
			}
			if (!p.isPassenger()) {
				in("nguoi cuoi " + xe, e.level().dimension().identifier() + " " + e.blockPosition().toShortString(), "tha xuong", loi);
				return true;
			}
		}
		if (khongNhan(loi, e instanceof Player) || !(e.level() instanceof ServerLevel w)) return false;
		String cho = w.dimension().identifier() + " " + e.blockPosition().toShortString(), lam;
		if (e.isRemoved()) lam = "no vua bien mat roi";
		else if (boDuoc(e)) {
			lam = "bo con nay";
			e.addTag(THE);
			e.discard();
		} else {
			lam = hen(e, w.getServer().getTickCount());
			e.ejectPassengers();
		}
		in(e.getType().toShortString(), cho, lam, loi);
		return true;
	}

	/** Lỗi trong tick của khối (rương, lò, máy của mod). */
	public static boolean nhan(BlockEntity b, Throwable loi) {
		if (khongNhan(loi, false) || !(b.getLevel() instanceof ServerLevel w)) return false;
		in(b.getBlockState().getBlock().getDescriptionId(), w.dimension().identifier() + " " + b.getBlockPos().toShortString(), hen(b, w.getServer().getTickCount()), loi);
		return true;
	}

	/** Số vật đang bị cho đứng yên. */
	static int dungHan() {
		return (int) SO.values().stream().filter(h -> h.lan >= TOI_DA).count();
	}

	/** Tổng số lần chặn được từ lúc bật server. */
	static int tong() {
		return tong;
	}

	static void quen() {
		SO.clear();
		DA_IN.clear();
		tong = 0;
	}

	private static boolean khongNhan(Throwable loi, boolean nguoi) {
		if (loi == tuChoi) return true;
		if (!nguoi && !hetBoNho(loi)) return false;
		tuChoi = loi;
		return true;
	}

	private static boolean hetBoNho(Throwable t) {
		for (int i = 0; t != null && i < 20; i++, t = t.getCause()) if (t instanceof OutOfMemoryError) return true;
		return false;
	}

	private static boolean boDuoc(Entity e) {
		for (String t : e.entityTags()) if (t.startsWith("dqraid") || t.startsWith("dq2raid") || t.startsWith("dqboss") || t.startsWith("dq2.giu")) return true;
		if (e instanceof OwnableEntity o && o.getOwnerReference() != null) return false; // đã có chủ
		return e instanceof Mob m && m.getType().getCategory() == MobCategory.MONSTER && !m.isPersistenceRequired() && !m.hasCustomName();
	}

	private static String hen(Object vat, int nay) {
		Hong h = SO.computeIfAbsent(vat, k -> new Hong());
		if (h.lan > 0 && h.lan < TOI_DA && nay - h.luc > QUEN) h.lan = 0; // chạy tốt 5 phút rồi mới lỗi lại: đếm từ đầu
		h.lan++;
		h.luc = nay;
		return h.lan >= TOI_DA ? "loi du " + TOI_DA + " lan, cho dung yen toi khi nap lai chunk hoac bat lai server" : "nghi 10 giay roi thu lai (lan " + h.lan + ")";
	}

	/** Mỗi kiểu lỗi in đủ dấu vết một lần, sau đó một dòng. */
	private static void in(String ten, String cho, String lam, Throwable loi) {
		tong++;
		Throwable goc = loi;
		for (int i = 0; goc.getCause() != null && i < 20; i++) goc = goc.getCause();
		StackTraceElement[] vet = goc.getStackTrace();
		String kieu = ten + " " + goc.getClass().getName() + " " + (vet.length > 0 ? vet[0] : "");
		if (DA_IN.size() < 200 && DA_IN.add(kieu)) DqToiUu.LOG.error("[ChanSap] {} tai {} nem loi, {}", ten, cho, lam, loi);
		else DqToiUu.LOG.warn("[ChanSap] {} tai {} lai loi {}, {}", ten, cho, goc.getClass().getSimpleName(), lam);
	}
}
