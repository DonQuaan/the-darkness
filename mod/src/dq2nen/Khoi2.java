package dq2nen;

import com.google.gson.JsonObject;
import dq2nen.loi.Json2;
import dqchung.CongTac;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Nơi 2.0 bắt đầu. Không ai sửa tệp này để thêm hệ: thêm một tệp dq2/dangky/&lt;mã gói&gt;.json là được nhận.
 * Thứ tự: đọc dữ liệu, khai mọi công tắc, dựng phần nền, gọi từng Goi2 theo tên tệp, mở từng cơ chế trong dq2/coche.
 * Một hệ hỏng chỉ mất hệ ấy (ghi vào HONG), không kéo sập server.
 */
public final class Khoi2 {
	public static final Logger LOG = LoggerFactory.getLogger("dq2");
	/** Tên hệ hoặc cơ chế không mở được, kèm lỗi; bài tự kiểm đòi danh sách này rỗng. */
	public static final Map<String, String> HONG = new LinkedHashMap<>();
	private static final List<Goi2> GOI = new ArrayList<>();
	/** Khoá cha và các khoá không gắn với một tệp dữ liệu nào. */
	private static final List<String> KHOA = List.of("nd", "nd.boss", "nd.quai", "nd.vukhi", "nd.congcu", "nd.congtrinh", "cc", "vai", "bac", "bac.khac",
		"uyhiep", "uyhiep.the", "raid2", "raid2.sau", "raid2.ruong", "mien", "so2");
	private static boolean daChay;

	private Khoi2() {}

	public static void main() {
		if (daChay) return;
		daChay = true;
		Kho2.doc();
		Set<String> khoa = new LinkedHashSet<>(KHOA);
		Kho2.tatCa("dangky").forEach((ten, o) -> thu("khoa cua dangky/" + ten, () -> khoa.addAll(Json2.dsChu(o, "khoa"))));
		khoa.addAll(khoaCoChe(Kho2.tatCa("coche")));
		for (String ma : Kho2.tatCa("vai").keySet()) khoa.add("vai." + ma);
		for (String k : khoa) thu("khoa/" + k, () -> CongTac.khai(List.of(k))); // khoá sai dạng thì chỉ hệ ấy không bật được
		SoTG.dangKy();
		Nhip2.dangKy();
		Moc.dangKy();
		Lenh2.dangKy();
		Qua2.dangKy();
		KhungCoChe.dangKyDon();
		SuatQuai.dangKy();
		KhoiTam.dangKy();
		So2.dangKy();
		BaiThu2.dangKy();
		Kho2.tatCa("dangky").forEach((ten, o) -> thu("lop cua dangky/" + ten, () -> {
			for (String lop : Json2.dsChu(o, "lop")) thu(lop, () -> {
				Goi2 g = (Goi2) dung(lop);
				g.dangKy();
				GOI.add(g);
			});
		}));
		KhungCoChe.moTatCa();
		LOG.info("[2.0] {} he, {} co che, {} du lieu, hong {}", GOI.size(), KhungCoChe.DANG.size(), Kho2.tong(), HONG);
	}

	/**
	 * Công tắc của các cơ chế: chỉ khai cho tệp có lớp riêng. Tệp không có "lop" nằm trong một hệ lớn ("trong_he") và bật tắt theo khoá của hệ ấy;
	 * khai thêm "cc.&lt;mã&gt;" thì quản trị tắt nó mà chẳng có gì đổi.
	 */
	static List<String> khoaCoChe(Map<String, JsonObject> coche) {
		List<String> ra = new ArrayList<>();
		coche.forEach((ma, o) -> {
			if (o.has("lop") && !Json2.co(o, "nhap", false)) ra.add("cc." + ma);
		});
		return ra;
	}

	/** Phía máy người chơi, sau main(). */
	public static void client() {
		for (Goi2 g : GOI) thu(g.getClass().getName() + " (nguoi choi)", g::phiaNguoiChoi);
	}

	/** Dựng một lớp bằng hàm tạo không tham số; lớp để package-private cũng được. */
	public static Object dung(String lop) throws ReflectiveOperationException {
		var c = Class.forName(lop).getDeclaredConstructor();
		c.setAccessible(true);
		return c.newInstance();
	}

	interface Viec {
		void chay() throws Exception;
	}

	static void thu(String ten, Viec v) {
		try {
			v.chay();
		} catch (Exception | LinkageError e) {
			Throwable goc = e.getCause() != null ? e.getCause() : e;
			HONG.put(ten, goc.toString());
			LOG.error("[2.0] khong mo duoc {}", ten, e);
		}
	}
}
