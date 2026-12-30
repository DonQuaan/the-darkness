package dqboss;

import com.google.gson.JsonObject;
import dq2nen.He;
import dq2nen.Kho2;
import dq2nen.Khoi2;
import dq2nen.loi.Json2;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;

/** "chieu" của tệp boss thành danh sách Chieu. Mỗi khuôn chạy trong một lớp bọc báo mở, báo đóng cho DlNghe và giữ lỗi của khuôn lại trong chiêu. */
final class DlChieu {
	/** Ít hơn bấy nhiêu chiêu thì con boss chưa đáng đánh. */
	static final int IT_NHAT = 3;
	/** Mỗi nửa của chiêu ghép nhẹ hơn chiêu thường. */
	static final double GHEP = 0.8;
	/**
	 * Khuôn cắn theo nhịp: đứng sai chỗ là ăn đòn lặp lại nhiều lần trong một lượt, nên st khai trong tệp khuôn là số của một nhịp. Khuôn kéo dài mà
	 * chỉ đánh một lần (hut, trong_luc, day_troi, guong_nguoi...) hay chia đợt có báo riêng (doi_o, cao_thap, ban_loat...) thì không thuộc nhóm này.
	 */
	static final Set<String> CAN_NHIP = Set.of("vung", "tia_xoay", "loc_duoi", "cuong_phong", "mat_den", "theo_nhip");
	private static final String BO_NHAO = "bo_nhao";
	/** Khuôn đã dựng; rỗng là chưa có lớp (đã ghi log). Theo mã trong jar nên giữ suốt đời máy chủ. */
	private static final Map<String, Optional<MoDun>> KHUON = new HashMap<>();
	/** Khuôn đã ghi log lỗi lúc chạy, để một khuôn hỏng không ghi mỗi lượt chiêu một lần. */
	private static final Set<String> DA_BAO = new HashSet<>();

	private DlChieu() {}

	/** Đối tượng dùng chung của một khuôn; null là khuôn chưa khai hoặc chưa có lớp. */
	static @Nullable MoDun khuon(String ma) {
		return KHUON.computeIfAbsent(ma, DlChieu::docKhuon).orElse(null);
	}

	private static Optional<MoDun> docKhuon(String ma) {
		JsonObject khai = Kho2.mot("modun", ma);
		try {
			if (khai != null) return Optional.of((MoDun) Khoi2.dung(khai.get("lop").getAsString()));
			Khoi2.LOG.warn("[2.0] chua khai khuon chieu {}", ma);
		} catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
			Khoi2.LOG.warn("[2.0] khuon chieu {} chua dung duoc: {}", ma, e.toString());
		}
		return Optional.empty();
	}

	/** phep: thân không có sát thương đánh gần, mọi chiêu phải đi đường phép. */
	static List<Chieu> dung(List<JsonObject> ds, He he, LoaiBoss.Kieu kieu, int soGd, boolean phep, Function<String, @Nullable MoDun> khuon) {
		List<Chieu> ra = new ArrayList<>();
		int nhao = -1;
		for (JsonObject goc : ds) {
			List<String> ma = goc.has("ghep") ? Json2.dsChu(goc, "ghep") : List.of(goc.get("modun").getAsString());
			if (goc.has("ghep") && ma.size() != 2) throw new IllegalArgumentException("chieu ghep phai dung hai khuon: " + goc.get("ten").getAsString());
			List<MoDun> md = new ArrayList<>();
			for (String m : ma) if (khuon.apply(m) instanceof MoDun x) md.add(x);
			if (md.size() < ma.size()) continue;
			JsonObject o = goc.deepCopy();
			if (phep) o.addProperty("phep", true);
			// boss bay: ưu tiên cú bổ nhào đang đứng đúng chỗ thứ hai
			if (ma.equals(List.of(BO_NHAO)) && (nhao < 0 || ra.size() == 1)) nhao = ra.size();
			ra.add(new Chieu(o.get("ten").getAsString(), Math.clamp(Json2.nguyen(o, "gd", 1), 1, soGd), Json2.co(o, "di", false),
				ma.size() == 1 ? mot(ma.getFirst(), md.getFirst(), luot(ma.getFirst(), o, he)) : ghep(ma, md, o, he), hanNgat(Kho2.mot("modun", ma.getFirst()))));
		}
		if (ra.size() < IT_NHAT) throw new IllegalStateException("con " + ra.size() + "/" + ds.size() + " chieu co khuon, can " + IT_NHAT);
		if (kieu == LoaiBoss.Kieu.BAY) {
			// Tran lấy chiêu thứ hai làm cú sà xuống xen kẽ; bỏ chiêu thiếu khuôn có thể làm lệch chỗ
			if (nhao < 0) throw new IllegalStateException("boss bay thieu " + BO_NHAO);
			if (nhao != 1) Collections.swap(ra, nhao, 1);
		}
		moDau(ra);
		return List.copyOf(ra);
	}

	/** Giai đoạn 1 phải có ít nhất hai chiêu, vì boss không ra một chiêu hai lần liền. Thiếu thì mở sớm chiêu của giai đoạn gần nhất. */
	static void moDau(List<Chieu> ds) {
		while (ds.size() > 1 && ds.stream().filter(c -> c.gd() <= 1).count() < 2) {
			int chon = -1;
			for (int i = 0; i < ds.size(); i++) if (ds.get(i).gd() > 1 && (chon < 0 || ds.get(i).gd() < ds.get(chon).gd())) chon = i;
			Chieu c = ds.get(chon);
			ds.set(chon, new Chieu(c.ten(), 1, c.diDuoc(), c.tao(), c.ngat()));
		}
	}

	/** Số tick đầu của chiêu mà người chơi còn ngắt được: khuôn có cờ "ngat" thì là lúc báo trước ngắn nhất của nó, không thì 0. */
	static int hanNgat(@Nullable JsonObject khai) {
		return khai != null && Json2.co(khai, "ngat", false) ? Math.max(0, Json2.nguyen(khai, "bao", 24)) : 0;
	}

	private static LuotChieu luot(String ma, JsonObject o, He he) {
		JsonObject khai = Kho2.mot("modun", ma);
		if (khai == null) throw new IllegalArgumentException("chua khai khuon " + ma);
		return new LuotChieu(khai, o, he);
	}

	/**
	 * Phần của một khuôn trong chiêu ghép: tham số mặc định của khuôn, sát thương của chiêu bớt lại. st của chiêu ghép là số của đòn nặng, nên nửa
	 * thuộc CAN_NHIP không được vượt st khai của chính khuôn, không thì mỗi nhịp ăn trọn một đòn nặng.
	 */
	static LuotChieu luotGhep(String ma, JsonObject o, He he) {
		JsonObject x = o.deepCopy();
		x.remove("so");
		if (x.has("st")) x.addProperty("st", stGhep(ma, Json2.so(x, "st", 0), Kho2.mot("modun", ma)));
		return luot(ma, x, he);
	}

	/** st: số của cả chiêu ghép; khai: tệp khuôn. */
	static double stGhep(String ma, double st, @Nullable JsonObject khai) {
		double nua = st * GHEP;
		return CAN_NHIP.contains(ma) && khai != null ? Math.min(nua, Json2.so(khai, "st", nua)) : nua;
	}

	private static Function<Tran, Chieu.Dien> mot(String ma, MoDun md, LuotChieu l) {
		return t -> boc(ma, () -> md.dung(t, l), mo -> DlNghe.phat(n -> n.chieu(t, ma, mo)));
	}

	private static Function<Tran, Chieu.Dien> ghep(List<String> ma, List<MoDun> md, JsonObject o, He he) {
		var a = mot(ma.get(0), md.get(0), luotGhep(ma.get(0), o, he));
		var b = mot(ma.get(1), md.get(1), luotGhep(ma.get(1), o, he));
		int cach = Math.clamp(Json2.nguyen(o, "cach_tick", 30), 1, 200);
		return t -> Mau.noi(List.of(a.apply(t), b.apply(t)), cach);
	}

	/**
	 * Khuôn dựng ở tick đầu của chính nó, nên nửa sau của chiêu ghép ngắm theo chỗ đứng lúc nó bắt đầu. bao nhận true đúng một lần lúc mở và false
	 * đúng một lần lúc xong, bị cắt hoặc lỗi; chưa mở thì không báo gì. Khuôn ném lỗi thì chiêu kết thúc, trận chạy tiếp.
	 */
	static Chieu.Dien boc(String ma, Supplier<Chieu.Dien> tao, Consumer<Boolean> bao) {
		return new Chieu.Dien() {
			private Chieu.@Nullable Dien trong;
			private boolean mo;
			private boolean dong;

			@Override
			public boolean tick(int t) {
				if (dong) return false;
				if (!mo) {
					mo = true;
					bao.accept(true);
					if (dong) return false; // người nghe cho trận dừng ngay: chưa dựng gì nên không có gì phải dọn
				}
				try {
					if (trong == null) {
						Chieu.Dien d = tao.get();
						if (dong) { // bị cắt đúng lúc đang dựng: dut() khi ấy chưa có khuôn để dọn
							d.dut();
							return false;
						}
						trong = d;
					}
					// trong lúc tick, đòn có thể làm boss đổi giai đoạn và cắt chính chiêu này: khi ấy dong đã bật
					if (trong.tick(t) && !dong) return true;
					dongLai();
				} catch (RuntimeException e) {
					loi(ma, e);
					dut();
				}
				return false;
			}

			@Override
			public void dut() {
				if (dong) return;
				boolean daMo = mo;
				dong = true;
				try {
					if (trong != null) trong.dut();
				} catch (RuntimeException e) {
					loi(ma, e);
				}
				if (daMo) bao.accept(false);
			}

			private void dongLai() {
				if (dong) return;
				dong = true;
				bao.accept(false);
			}
		};
	}

	private static void loi(String ma, RuntimeException e) {
		if (DA_BAO.add(ma)) Khoi2.LOG.error("[2.0] khuon chieu {} loi khi chay", ma, e);
	}
}
