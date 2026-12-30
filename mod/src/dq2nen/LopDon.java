package dq2nen;

import dq2nen.loi.LuatDon;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.ObjDoubleConsumer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

/**
 * Các lớp hệ số của 2.0 nhân vào sát thương ở bước CUỐI (sau giáp, kháng, MCEndgame, dqchung.HeSoMoi). Mỗi lớp trả một hệ số nhân,
 * 1 là không đổi. Thứ tự và trần gộp nằm ở LuatDon. Không đụng: người đánh người, môi trường, quái lồng, số lạ (NaN, quá lớn).
 */
public final class LopDon {
	/** Một đòn. nguoi: người chơi liên quan (người đánh, hoặc người chịu); doi: bên kia; nguoiDanh: nguoi là bên gây đòn. */
	public record Don(ServerPlayer nguoi, LivingEntity doi, DamageSource nguon, boolean nguoiDanh, boolean tuChieu) {}

	public interface Lop {
		/** Hệ số nhân, 1 là không đổi; riêng lớp ở bậc LuatDon.NEN trả phần máu tối đa một đòn được lấy (0,6 = 60 %). Chạy trên đường nóng: không quét thực thể, không cấp phát lớn. */
		double he(Don d);
	}

	private record Muc(String ma, int bac, Lop lop) {}

	private static volatile List<Muc> lop = List.of();
	private static volatile List<ObjDoubleConsumer<Don>> nghe = List.of();
	/** Một trong hai mixin đã chạy; bài thử đọc. */
	public static volatile boolean mixinDaAp;

	/** Số lần lỗi theo mã lớp, để log không ngập: đây là đường nóng. */
	private static final Map<String, Integer> LOI = new ConcurrentHashMap<>();

	private LopDon() {}

	/** Máu nan vừa mất thật ở đòn đang báo, -1 khi không có số; là Nhip2.vuaMat, để ai đang nghe LopDon khỏi tìm chỗ khác. */
	public static float vuaMat(LivingEntity nan) {
		return Nhip2.vuaMat(nan);
	}

	private static void baoLoi(String ma, RuntimeException e) {
		int n = LOI.merge(ma, 1, Integer::sum);
		if (n <= 5) Khoi2.LOG.error("[2.0] lop don {} loi lan {}, coi nhu khong co{}", ma, n, n == 5 ? "; thoi bao tu day" : "", e);
	}

	/** Một người nghe hỏng không được làm hỏng đòn đánh hay người nghe khác. */
	static void phat(List<ObjDoubleConsumer<Don>> ds, Don d, double st) {
		for (var f : ds) {
			try {
				f.accept(d, st);
			} catch (RuntimeException e) {
				baoLoi("nghe:" + f.getClass().getName(), e);
			}
		}
	}

	/** bac: một trong các hằng LuatDon.BAC, ...; cùng bậc thì theo thứ tự đăng ký. */
	public static synchronized void them(String ma, int bac, Lop l) {
		for (Muc m : lop) if (m.ma.equals(ma)) throw new IllegalStateException("lop don dang ky hai lan: " + ma);
		List<Muc> moi = new ArrayList<>(lop);
		moi.add(new Muc(ma, bac, l));
		moi.sort(Comparator.comparingInt(Muc::bac));
		lop = List.copyOf(moi);
	}

	/** Nghe số sát thương thật của người chơi trước khi chia cho Uy Hiếp (để ghi công, ghi cột mốc sức đánh). */
	public static synchronized void nghe(ObjDoubleConsumer<Don> f) {
		List<ObjDoubleConsumer<Don>> moi = new ArrayList<>(nghe);
		moi.add(f);
		nghe = List.copyOf(moi);
	}

	public static float ap(LivingEntity nan, DamageSource s, float v) {
		mixinDaAp = true;
		List<Muc> ds = lop;
		if (ds.isEmpty() && nghe.isEmpty() || !LuatDon.hopLe(v)) return v;
		Don d = don(nan, s);
		if (d == null) return v;
		for (String t : d.doi.entityTags()) if (t.equals("quantri.spawner")) return v;
		LuatDon l = new LuatDon(d.nguoiDanh, v, nan.getMaxHealth());
		boolean daNghe = false;
		for (Muc m : ds) {
			if (!daNghe && d.nguoiDanh && m.bac >= LuatDon.UY_HIEP) {
				daNghe = true;
				phat(nghe, d, l.hienTai());
			}
			try {
				l.nhan(m.bac, m.lop.he(d));
			} catch (RuntimeException e) {
				baoLoi(m.ma, e);
			}
		}
		if (!daNghe && d.nguoiDanh) phat(nghe, d, l.hienTai());
		return (float) l.xong();
	}

	/** null: đòn không thuộc luật của 2.0. */
	static @Nullable Don don(LivingEntity nan, DamageSource s) {
		Entity ke = s.getEntity();
		if (ke instanceof OwnableEntity o && o.getOwner() instanceof ServerPlayer chu) ke = chu;
		if (nan instanceof ServerPlayer p) return ke instanceof LivingEntity k && !(k instanceof Player) ? new Don(p, k, s, false, false) : null;
		return !(nan instanceof Player) && ke instanceof ServerPlayer p ? new Don(p, nan, s, true, GayDon.dang()) : null;
	}
}
