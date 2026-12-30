package dq2nen;

import com.google.gson.JsonObject;
import dq2nen.loi.Json2;
import dqchung.HoSo;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.ToDoubleFunction;
import net.minecraft.server.level.ServerPlayer;

/** Tám nguyên liệu 2.0 (dq2/bang/nguyenlieu.json) nằm trong hồ sơ, không chiếm ô túi. Khoá hồ sơ "nl.&lt;mã&gt;". */
public final class NguyenLieu {
	private NguyenLieu() {}

	public static String ten(String ma) {
		JsonObject b = Kho2.mot("bang", "nguyenlieu");
		JsonObject o = b == null ? null : b.getAsJsonObject("muc").getAsJsonObject(ma);
		return o == null ? ma : Json2.chu(o, "ten", ma);
	}

	public static long co(ServerPlayer p, String ma) {
		return HoSo.docSo(p, "nl." + ma);
	}

	public static void cong(ServerPlayer p, String ma, long so) {
		if (so > 0) HoSo.congSo(p, "nl." + ma, so);
	}

	/** Hệ số nguyên liệu rơi từ quái, boss, công trình (khế khó, độ sâu, sự kiện): hệ nào có thì them vào trong dangKy(). Mỗi hệ số ép [0,5; 3], tổng ép 4. */
	public static final List<ToDoubleFunction<ServerPlayer>> HE_SO = new CopyOnWriteArrayList<>();

	public static double heSo(ServerPlayer p) {
		double v = 1;
		for (var f : HE_SO) v *= Math.max(0.5, Math.min(3, f.applyAsDouble(p)));
		return Math.min(4, v);
	}

	/** Phần rơi có hệ số: phần lẻ thành xác suất, nên 1 con x 1,2 vẫn đáng. Trả số đã cộng. */
	public static long roi(ServerPlayer p, String ma, double so) {
		long n = lamTron(so * heSo(p), p.getRandom().nextDouble());
		cong(p, ma, n);
		return n;
	}

	public static long lamTron(double v, double rut) {
		if (!(v > 0)) return 0;
		long n = (long) v;
		return rut < v - n ? n + 1 : n;
	}

	/** Trừ đủ cả bảng hoặc không trừ gì. */
	public static boolean tru(ServerPlayer p, Map<String, Long> gia) {
		for (var e : gia.entrySet()) if (e.getValue() < 0 || co(p, e.getKey()) < e.getValue()) return false;
		gia.forEach((ma, so) -> {
			if (so > 0) HoSo.ghiSo(p, "nl." + ma, co(p, ma) - so);
		});
		return true;
	}
}
