package dqlib;

import com.google.gson.JsonParser;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.serialization.DataResult;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.storage.loot.Validatable;

/** Thử ngoài game phần bộ đếm và công tắc của SuaLoot. Chạy qua thu_sua_loot.sh. */
public final class ThuSuaLoot {
	private static int hong;

	private static void can(String ten, Object mong, Object co) {
		boolean ok = mong.equals(co);
		if (!ok) hong++;
		System.out.println((ok ? "DAT   " : "TRUOT ") + ten + ": mong " + mong + ", co " + co);
	}

	/** Bộ giải mã giả: ghi lại từng JSON được đưa vào, kết quả do `cach` quyết định theo bản gốc hay bản đã sửa. */
	private static final class Gia implements Operation<DataResult<?>> {
		final List<Object> vao = new ArrayList<>();
		private final Function<Boolean, DataResult<?>> cach;
		private final Object banGoc;

		Gia(Object banGoc, Function<Boolean, DataResult<?>> cach) {
			this.banGoc = banGoc;
			this.cach = cach;
		}

		@Override
		public DataResult<?> call(Object... a) {
			vao.add(a[2]);
			return cach.apply(a[2] == banGoc);
		}
	}

	private static void thuGiaiMa(ResourceKey<?> khoa, Method tongKet) throws Exception {
		var cu = JsonParser.parseString("{\"pools\":[{\"rolls\":1,\"entries\":[],\"functions\":[{\"function\":\"thu:khong_co\"}]}]}");
		String cuChu = cu.toString();
		can("ban sua cua bang thu", "{\"pools\":[{\"rolls\":1,\"entries\":[],\"modifier\":[{\"type\":\"thu:khong_co\"}]}]}",
			LegacyLoot.fix("thu:bang", cu).toString());
		DataResult<?> datSua = DataResult.success("moi");
		DataResult<?> datGoc = DataResult.success("goc");
		DataResult<?> loiSua = DataResult.error(() -> "loi ban sua", "mot phan");
		DataResult<?> loiGoc = DataResult.error(() -> "loi ban goc");

		var g = new Gia(cu, laGoc -> laGoc ? datGoc : loiSua);
		can("sua hong: tra ket qua ban goc", true, SuaLoot.giaiMa(khoa, g, "ma", "ops1", cu) == datGoc);
		can("sua hong: so lan giai ma", 2, g.vao.size());
		can("sua hong: lan hai dung doi tuong goc, chua bi sua", true, g.vao.get(1) == cu && cu.toString().equals(cuChu));
		chot(tongKet, "sua 0/1, quay ve ban goc 1, hong ca hai 0, loi 0");
		can("sua hong: id duoc ghi", List.of("thu:bang"), SuaLoot.lanCuoi().veGoc());

		g = new Gia(cu, laGoc -> laGoc ? datGoc : datSua);
		can("sua dat: tra ket qua ban sua", true, SuaLoot.giaiMa(khoa, g, "ma", "ops2", cu) == datSua);
		can("sua dat: so lan giai ma", 1, g.vao.size());
		chot(tongKet, "sua 1/1, quay ve ban goc 0, hong ca hai 0, loi 0");

		var sach = JsonParser.parseString("{\"pools\":[]}");
		g = new Gia(sach, laGoc -> loiGoc);
		can("khong can sua: tra nguyen ket qua", true, SuaLoot.giaiMa(khoa, g, "ma", "ops3", sach) == loiGoc);
		can("khong can sua: dung mot lan, cung doi tuong", true, g.vao.size() == 1 && g.vao.get(0) == sach);
		chot(tongKet, "sua 0/1, quay ve ban goc 0, hong ca hai 0, loi 0");

		g = new Gia(cu, laGoc -> {
			if (!laGoc) throw new IllegalStateException("nem o ban sua");
			return datGoc;
		});
		can("sua nem: tra ket qua ban goc", true, SuaLoot.giaiMa(khoa, g, "ma", "ops4", cu) == datGoc);
		can("sua nem: so lan giai ma", 2, g.vao.size());
		chot(tongKet, "sua 0/1, quay ve ban goc 1, hong ca hai 0, loi 0");

		g = new Gia(cu, laGoc -> laGoc ? loiGoc : loiSua);
		can("hong ca hai: tra dung loi cua ban goc", true, SuaLoot.giaiMa(khoa, g, "ma", "ops5", cu) == loiGoc);
		can("hong ca hai: so lan giai ma", 2, g.vao.size());
		chot(tongKet, "sua 0/1, quay ve ban goc 0, hong ca hai 1, loi 0");
		can("hong ca hai: id duoc ghi", List.of("thu:bang"), SuaLoot.lanCuoi().hongCa());

		var nemGoc = new IllegalStateException("nem o ban goc");
		g = new Gia(cu, laGoc -> {
			if (laGoc) throw nemGoc;
			return loiSua;
		});
		Object bat = "khong nem";
		try {
			SuaLoot.giaiMa(khoa, g, "ma", "ops6", cu);
		} catch (IllegalStateException e) {
			bat = e;
		}
		can("ban goc nem: nem dung ngoai le do", true, bat == nemGoc);
		can("ban goc nem: so lan giai ma", 2, g.vao.size());
		chot(tongKet, "sua 0/1, quay ve ban goc 0, hong ca hai 1, loi 0");
	}

	private static void chot(Method tongKet, String mong) throws Exception {
		tongKet.invoke(null);
		SuaLoot.chotLanNap();
		can("tong ket", mong, SuaLoot.lanCuoi().gon());
	}

	/** Ném ngoại lệ checked mà không khai báo, như codec viết bằng Kotlin. */
	@SuppressWarnings("unchecked")
	private static <E extends Throwable> void nemLen(Throwable t) throws E {
		throw (E) t;
	}

	/** Bản sửa giải mã được: lượt soát riêng của bảng quyết định giữ hay bỏ; và các loại ném ngoài RuntimeException. */
	private static void thuSoat(ResourceKey<?> khoa, Method tongKet) throws Exception {
		var cu = JsonParser.parseString("{\"pools\":[{\"functions\":[{\"function\":\"set_count\"}]}]}");
		ProblemReporter.Error thieu = () -> "thieu tham so";
		Validatable sach = nc -> {};
		Validatable loi = nc -> nc.reportProblem(thieu);
		Validatable chuaBiet = nc -> {
			throw new IllegalStateException("holder chua gan");
		};
		Validatable loiRoiNem = nc -> {
			nc.reportProblem(thieu);
			throw new IllegalStateException("holder chua gan");
		};
		String giu = "sua 1/1, quay ve ban goc 0, hong ca hai 0, loi 0";
		String bo = "sua 0/1, quay ve ban goc 1, hong ca hai 0, loi 0";
		Object[][] ca = {{"soat sach", sach, false}, {"soat bao loi", loi, true}, {"soat nem, chua biet", chuaBiet, false},
			{"soat bao loi roi nem", loiRoiNem, true}};
		for (Object[] c : ca) {
			DataResult<?> datSua = DataResult.success(c[1]);
			DataResult<?> datGoc = DataResult.success("goc");
			var g = new Gia(cu, laGoc -> laGoc ? datGoc : datSua);
			boolean veGoc = (Boolean) c[2];
			can(c[0] + ": dung ket qua", true, SuaLoot.giaiMa(khoa, g, "ma", new Object(), cu) == (veGoc ? datGoc : datSua));
			can(c[0] + ": so lan giai ma", veGoc ? 2 : 1, g.vao.size());
			chot(tongKet, veGoc ? bo : giu);
		}
		for (Throwable t : new Throwable[] {new java.io.IOException("checked"), new StackOverflowError(), new NoClassDefFoundError("x")}) {
			DataResult<?> datGoc = DataResult.success("goc");
			var g = new Gia(cu, laGoc -> {
				if (!laGoc) ThuSuaLoot.<RuntimeException>nemLen(t);
				return datGoc;
			});
			Object kq;
			try {
				kq = SuaLoot.giaiMa(khoa, g, "ma", new Object(), cu);
			} catch (Throwable lot) {
				kq = lot;
			}
			can("sua nem " + t.getClass().getSimpleName() + ": tra ket qua ban goc", true, kq == datGoc);
			chot(tongKet, bo);
		}
	}

	/** Số liệu của lần nạp chỉ thành "lần nạp cuối" sau khi được chốt; lần nạp hỏng sau ALL_LOADED không đè lên. */
	private static void thuChot(ResourceKey<?> khoa, Method tongKet) throws Exception {
		var bang = JsonParser.parseString("{\"pools\":[]}");
		SuaLoot.sua(khoa, new Object(), bang);
		chot(tongKet, "sua 0/1, quay ve ban goc 0, hong ca hai 0, loi 0");
		var truoc = SuaLoot.lanCuoi();
		SuaLoot.sua(khoa, "lan moi", bang);
		SuaLoot.sua(khoa, "lan moi", bang);
		tongKet.invoke(null);
		can("chua chot: lan nap cuoi giu nguyen", true, SuaLoot.lanCuoi() == truoc);
		SuaLoot.boLanNap();
		SuaLoot.chotLanNap();
		can("nap hong sau tong ket: lan nap cuoi giu nguyen", true, SuaLoot.lanCuoi() == truoc);
	}

	/** Công tắc đọc một lần lúc khởi tạo lớp nên phải thử trong JVM riêng có -Ddqlib.sualoot=false. */
	private static void thuTat(ResourceKey<?> khoa) throws Exception {
		var cu = JsonParser.parseString("{\"pools\":[{\"functions\":[{\"function\":\"set_count\"}]}]}");
		var g = new Gia(cu, laGoc -> DataResult.success("goc"));
		SuaLoot.giaiMa(khoa, g, "ma", "ops", cu);
		can("cong tac tat: dung mot lan voi ban goc", true, g.vao.size() == 1 && g.vao.get(0) == cu);
		var tongKet = SuaLoot.class.getDeclaredMethod("tongKet");
		tongKet.setAccessible(true);
		chot(tongKet, "sua 0/1, quay ve ban goc 0, hong ca hai 0, loi 0");
	}

	private static void ketThuc() {
		System.out.println(hong == 0 ? "thu SuaLoot: DAT" : "thu SuaLoot: TRUOT " + hong);
		System.exit(hong == 0 ? 0 : 1);
	}

	public static void main(String[] args) throws Exception {
		var khoa = ResourceKey.create(Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath("thu", "bang"));
		if (args.length == 0) {
			thuTat(khoa);
			ketThuc();
		}
		var bang = JsonParser.parseString("{\"pools\":[]}");
		Object lanHong = new Object();
		Object lanSau = new Object();
		for (int i = 0; i < 100; i++) SuaLoot.sua(khoa, lanHong, bang); // lần nạp hỏng: không có ALL_LOADED
		SuaLoot.sua(khoa, lanSau, bang);
		var tongKet = SuaLoot.class.getDeclaredMethod("tongKet");
		tongKet.setAccessible(true);
		tongKet.invoke(null);
		SuaLoot.chotLanNap();
		can("so dem khong cong don lan nap hong", "sua 0/1, quay ve ban goc 0, hong ca hai 0, loi 0", SuaLoot.lanCuoi().gon());
		thuGiaiMa(khoa, tongKet);
		thuSoat(khoa, tongKet);
		thuChot(khoa, tongKet);

		Path tep = Path.of(args[0], "darkness-lib.properties");
		can("khong co tep", false, SuaLoot.tepTat(tep));
		String bom = String.valueOf((char) 0xFEFF);
		String[][] ca = {
			{"false", "sua_loot=false", "true"}, {"hoa va cach", "sua_loot = FALSE ", "true"}, {"BOM", bom + "sua_loot=false", "true"},
			{"true", "sua_loot=true", "false"}, {"off (phai co WARN)", "sua_loot=off", "false"}};
		for (String[] c : ca) {
			Files.writeString(tep, c[1]);
			can("cong tac " + c[0], Boolean.parseBoolean(c[2]), SuaLoot.tepTat(tep));
		}
		ketThuc();
	}
}
