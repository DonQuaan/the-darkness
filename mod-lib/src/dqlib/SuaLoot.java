package dqlib;

import com.google.gson.JsonElement;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.serialization.DataResult;
import java.io.IOException;
import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.atomic.LongAdder;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.ProblemReporter;
import net.minecraft.util.context.ContextKeySet;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.Validatable;
import net.minecraft.world.level.storage.loot.ValidationContextSource;

/**
 * Phần chạy của móc LoadFromResourceMixin: đổi bảng rơi kiểu cũ bằng LegacyLoot, đếm, và in một dòng tổng kết sau mỗi lần nạp.
 * Game 26.4.1 không từ chối bảng kiểu cũ mà lặng lẽ bỏ qua khoá cũ (functions / conditions / function): vẫn khởi động nhưng rơi sai.
 * Sửa xong thì khoá đó có hiệu lực, nên bảng đã sửa có thể bị codec từ chối trong khi bản gốc được nhận; một bảng như vậy làm hỏng
 * cả lần nạp. Vì thế giaiMa() quay về giải mã bản gốc khi bản đã sửa thất bại: codec từ chối, hoặc bảng đã sửa giải mã được nhưng
 * lượt soát loot riêng của nó báo lỗi (sau khi nạp, game chạy lượt soát này cho mọi bảng và một lỗi là bỏ cả lần nạp).
 *
 * Lượt giải mã hỏng có thể để lại dấu vết: với registry nạp cùng đợt (loot_table, predicate, item_modifier...), tra một id không tồn
 * tại không báo lỗi mà tạo sẵn holder (hay tag) rỗng (MappedRegistry$1.get -> getOrCreateHolderOrThrow), và freeze() ném lỗi nếu còn
 * holder chưa gán. Registry nạp trước (item, enchantment...) thì chỉ trả lỗi, không để lại gì. Vậy quay về bản gốc không bao giờ tệ
 * hơn không quay về, nhưng không cứu được bảng mà bản sửa trỏ tới id cùng đợt không tồn tại (bản sửa giải mã được mà trỏ id thiếu
 * vẫn làm hỏng lần nạp). Lúc soát sớm, holder cùng đợt chưa gán: lượt soát ném ngoại lệ ở đó, phần còn lại của bảng coi là chưa biết.
 *
 * Móc chạy song song trên nhiều luồng: chỉ có bộ đếm an toàn luồng, log theo bảng chỉ khi phải bỏ bản sửa (có giới hạn), phần mã
 * của Lib không ném gì ra ngoài (một ngoại lệ ở đây bị game tính là bảng hỏng và bỏ cả lần nạp).
 * Công tắc (đọc một lần): -Ddqlib.sualoot=false, hoặc sua_loot=false trong config/darkness-lib.properties; không có tệp = bật.
 * Số đếm gắn với một lần nạp, nhận ra bằng RegistryOps: game dựng một cái cho mỗi registry ở mỗi lần nạp. Hai lần nạp chạy
 * chồng nhau thì số đếm của cả hai không tin được.
 */
public final class SuaLoot {
	private static final int TOP = 5;
	private static final int IN_TOI_DA = 20;

	static final boolean BAT = docCongTac();
	private static final AtomicReference<Dem> DEM = new AtomicReference<>(new Dem(null));
	private static volatile boolean daChay;
	private static volatile Lan cho;
	private static volatile Lan lanCuoi;
	/** Chỉ cho đối tượng soát được mà không phải LootTable (bộ thử ngoài game); trong game kết quả luôn là LootTable. */
	private static final ContextKeySet THAM_SO_RONG = new ContextKeySet.Builder().build();

	private SuaLoot() {}

	private static final class Dem {
		final Object lanNap;
		final LongAdder thay = new LongAdder();
		final Map<String, LongAdder> sua = new ConcurrentHashMap<>();
		final Set<String> veGoc = ConcurrentHashMap.newKeySet();
		final Set<String> hongCa = ConcurrentHashMap.newKeySet();
		final AtomicInteger daBao = new AtomicInteger();
		final LongAdder loi = new LongAdder();
		final AtomicReference<Throwable> loiDau = new AtomicReference<>();
		final AtomicReference<ResourceKey<?>> khoaLoi = new AtomicReference<>();

		Dem(Object lanNap) {
			this.lanNap = lanNap;
		}
	}

	/** Số liệu đã chốt của một lần nạp. */
	record Lan(long thay, long sua, List<String> theoNs, List<String> veGoc, List<String> hongCa, long loi) {
		String gon() {
			return "sua " + sua + "/" + thay + ", quay ve ban goc " + veGoc.size() + ", hong ca hai " + hongCa.size() + ", loi " + loi;
		}
	}

	/**
	 * Gọi từ mã đã trộn vào lớp của game: giải mã bản đã sửa, hỏng thì giải mã bản gốc. Không sửa gì: gọi đúng một lần với đúng bản vào.
	 * "Hỏng" = DataResult là lỗi (game gọi getOrThrow(), lỗi nào cũng ném, kể cả lỗi có kết quả một phần), lời gọi ném Exception
	 * (kể cả checked không khai báo), StackOverflowError hay LinkageError, hoặc bảng giải mã được nhưng soát ra lỗi (loiSoat).
	 * Bản gốc cũng hỏng thì trả (hoặc để ném) đúng cái game sẽ nhận khi không có Lib.
	 */
	public static DataResult<?> giaiMa(ResourceKey<?> khoa, Operation<DataResult<?>> goc, Object ma, Object ops, Object json) {
		Object moi = sua(khoa, ops, json);
		if (moi == json) return goc.call(ma, ops, json);
		String lyDo;
		try {
			DataResult<?> kq = goc.call(ma, ops, moi);
			var sai = kq.error();
			lyDo = sai.isPresent() ? sai.get().message() : loiSoat(khoa, kq.result().orElse(null));
			if (lyDo == null) return kq;
		} catch (Exception | StackOverflowError | LinkageError e) {
			lyDo = e.toString();
		}
		DataResult<?> cu;
		try {
			cu = goc.call(ma, ops, json);
		} catch (RuntimeException e) {
			boSua(khoa, ops, true, lyDo);
			throw e; // lỗi của chính bản gốc: để game xử lý như khi không có Lib
		}
		boSua(khoa, ops, cu.isError(), lyDo);
		return cu;
	}

	/**
	 * Soát một bảng như LootDataType.runValidation của game. Trả báo cáo nếu có lỗi (cảnh báo không tính), null nếu không thấy lỗi.
	 * Lượt soát ném ngoại lệ (thường là holder cùng đợt chưa gán) là "chưa biết": chỉ những lỗi đã ghi được trước đó mới tính.
	 */
	private static String loiSoat(ResourceKey<?> khoa, Object bang) {
		if (!(bang instanceof Validatable v)) return null;
		var so = new ProblemReporter.Collector();
		try {
			ContextKeySet thamSo = v instanceof LootTable t ? t.getParamSet() : THAM_SO_RONG;
			v.validate(new ValidationContextSource(so).context(thamSo).enterElement(new ProblemReporter.RootElementPathElement(khoa), khoa));
		} catch (RuntimeException | StackOverflowError | LinkageError e) {
			DarknessLib.LOG.debug("[dqlib] khong soat het duoc bang roi {}", khoa.identifier(), e);
		}
		return so.hasErrors() ? "soat loot bao loi: " + so.getReport() : null;
	}

	/** Bản sửa bị từ chối: trừ lại số đã sửa, ghi id vào đúng nhóm, báo ngay (lần nạp hỏng thì không có dòng tổng kết). */
	private static void boSua(ResourceKey<?> khoa, Object lanNap, boolean hong, String lyDo) {
		try {
			Dem d = dem(lanNap);
			d.sua.get(khoa.identifier().getNamespace()).decrement();
			String id = khoa.identifier().toString();
			(hong ? d.hongCa : d.veGoc).add(id);
			if (d.daBao.incrementAndGet() <= IN_TOI_DA)
				DarknessLib.LOG.warn("[dqlib] bang roi {}: ban da sua bi tu choi, {}: {}", id,
					hong ? "ban goc cung hong" : "dung ban goc", lyDo);
		} catch (Throwable t) {
			ghiLoi(khoa, t);
		}
	}

	private static void ghiLoi(ResourceKey<?> khoa, Throwable t) {
		// không nuốt: đếm, giữ lỗi đầu tiên cho dòng tổng kết
		Dem d = DEM.get();
		d.loi.increment();
		if (d.loiDau.compareAndSet(null, t)) d.khoaLoi.set(khoa);
	}

	/** Gọi từ mã đã trộn vào lớp của game nên phải public. Trả JSON cần giải mã: bản đã sửa, hoặc đúng bản vào. */
	public static Object sua(ResourceKey<?> khoa, Object lanNap, Object json) {
		try {
			if (!khoa.isFor(Registries.LOOT_TABLE)) return json;
			if (!daChay) daChay = true;
			Dem d = dem(lanNap);
			d.thay.increment();
			if (!BAT || !(json instanceof JsonElement el)) return json;
			String id = khoa.identifier().toString();
			if (!LegacyLoot.needsFix(id, el)) return json;
			JsonElement moi = LegacyLoot.fix(id, el);
			if (moi == el) {
				d.veGoc.add(id);
				return json;
			}
			d.sua.computeIfAbsent(khoa.identifier().getNamespace(), k -> new LongAdder()).increment();
			return moi;
		} catch (Throwable t) {
			ghiLoi(khoa, t); // game giải mã bản gốc
			return json;
		}
	}

	/** Bộ đếm của lần nạp này; lần nạp trước hỏng giữa chừng (không có ALL_LOADED) thì số đếm dở của nó bị bỏ ở đây. */
	private static Dem dem(Object lanNap) {
		Dem d = DEM.get();
		while (d.lanNap != lanNap) {
			Dem moi = new Dem(lanNap);
			if (DEM.compareAndSet(d, moi)) return moi;
			d = DEM.get();
		}
		return d;
	}

	static boolean daChay() {
		return daChay;
	}

	static Lan lanCuoi() {
		return lanCuoi;
	}

	/**
	 * ALL_LOADED chạy khi giải mã và đóng băng xong, TRƯỚC validateLootData: lần nạp vẫn có thể hỏng sau đó. Vì vậy số liệu chỉ được
	 * in ra và giữ tạm; nó thành "lần nạp cuối" (cho dqlib-tukiem) khi server lên hoặc /reload thành công, và bị bỏ khi /reload hỏng.
	 */
	static void dangKy() {
		LootTableEvents.ALL_LOADED.register((tai, bang) -> tongKet());
		ServerLifecycleEvents.SERVER_STARTED.register(may -> chotLanNap());
		ServerLifecycleEvents.START_DATA_PACK_RELOAD.register((may, tai) -> boLanNap());
		ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((may, tai, dat) -> {
			if (dat) {
				chotLanNap();
				return;
			}
			DarknessLib.LOG.warn("[dqlib] /reload that bai, bo so dem sua bang roi cua lan nay");
			boLanNap();
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(may -> boLanNap());
	}

	/** Lần nạp đã qua hết các bước của game: số liệu tạm thành số liệu của dữ liệu đang chạy. */
	static void chotLanNap() {
		Lan l = cho;
		if (l == null) return;
		lanCuoi = l;
		cho = null;
	}

	/** Bỏ số đếm dở và số liệu tạm; số liệu của lần nạp đang chạy giữ nguyên. */
	static void boLanNap() {
		DEM.set(new Dem(null));
		cho = null;
	}

	private static void tongKet() {
		try {
			Dem d = DEM.getAndSet(new Dem(null));
			List<Map.Entry<String, LongAdder>> ns = new ArrayList<>(d.sua.entrySet());
			ns.sort(Comparator.<Map.Entry<String, LongAdder>>comparingLong(e -> -e.getValue().sum()).thenComparing(Map.Entry::getKey));
			long sua = 0;
			List<String> theoNs = new ArrayList<>();
			for (var e : ns) {
				if (e.getValue().sum() == 0) continue; // mọi bản sửa của namespace này đều bị bỏ
				sua += e.getValue().sum();
				theoNs.add(e.getKey() + " " + e.getValue().sum());
			}
			Lan l = new Lan(d.thay.sum(), sua, theoNs, d.veGoc.stream().sorted().toList(), d.hongCa.stream().sorted().toList(), d.loi.sum());
			cho = l;
			if (!BAT) {
				DarknessLib.LOG.info("[dqlib] sua bang roi: TAT theo cong tac, moc thay {} bang", l.thay());
			} else if (l.thay() == 0) {
				DarknessLib.LOG.warn("[dqlib] moc sua bang roi KHONG ap duoc: game da nap bang roi ma moc khong chay, khong bang nao duoc sua");
			} else {
				StringBuilder s = new StringBuilder("[dqlib] sua bang roi: ").append(l.sua()).append('/').append(l.thay())
					.append(", quay ve ban goc ").append(l.veGoc().size()).append(", hong ca hai ").append(l.hongCa().size())
					.append(", loi ").append(l.loi());
				if (!theoNs.isEmpty()) s.append(" (").append(String.join(", ", theoNs.subList(0, Math.min(TOP, theoNs.size())))).append(')');
				lietKe(s, "khong sua duoc", l.veGoc());
				lietKe(s, "hong ca hai", l.hongCa());
				if (d.loiDau.get() != null) {
					var khoa = d.khoaLoi.get();
					s.append("; loi dau tien o ").append(khoa == null ? "?" : khoa.identifier()).append(": ").append(d.loiDau.get());
				}
				s.append("; giai ma xong, game chua soat loot o buoc nay");
				if (l.veGoc().isEmpty() && l.hongCa().isEmpty() && l.loi() == 0) DarknessLib.LOG.info(s.toString());
				else DarknessLib.LOG.warn(s.toString());
			}
		} catch (Throwable t) {
			// đang ở giữa lần nạp của game: ghi lại, không để ngoại lệ làm hỏng lần nạp
			DarknessLib.LOG.error("[dqlib] khong in duoc tong ket sua bang roi", t);
		}
	}

	private static void lietKe(StringBuilder s, String ten, List<String> ids) {
		if (ids.isEmpty()) return;
		s.append("; ").append(ten).append(": ").append(ids.subList(0, Math.min(IN_TOI_DA, ids.size())));
		if (ids.size() > IN_TOI_DA) s.append(" va ").append(ids.size() - IN_TOI_DA).append(" bang nua");
	}

	private static boolean docCongTac() {
		try {
			if (tat("-Ddqlib.sualoot", System.getProperty("dqlib.sualoot"))) return false;
			return !tepTat(FabricLoader.getInstance().getConfigDir().resolve("darkness-lib.properties"));
		} catch (IOException | RuntimeException | LinkageError e) {
			// chạy trong khởi tạo lớp mà móc gọi tới: để lọt ra là móc ném vào giữa lần nạp
			DarknessLib.LOG.warn("[dqlib] khong doc duoc config/darkness-lib.properties, giu sua bang roi BAT", e);
			return true;
		}
	}

	/** Tệp công tắc có tắt việc sửa không; không có tệp = không. */
	static boolean tepTat(Path tep) throws IOException {
		String s;
		try {
			s = Files.readString(tep);
		} catch (NoSuchFileException e) {
			return false;
		}
		// BOM của UTF-8 (PowerShell 5.1 ghi ra) dính vào khoá đầu tiên nếu không bỏ
		if (!s.isEmpty() && s.charAt(0) == 0xFEFF) s = s.substring(1);
		Properties p = new Properties();
		p.load(new StringReader(s));
		return tat("sua_loot", p.getProperty("sua_loot"));
	}

	private static boolean tat(String ten, String v) {
		if (v == null) return false;
		if (v.trim().equalsIgnoreCase("false")) return true;
		if (!v.trim().equalsIgnoreCase("true")) DarknessLib.LOG.warn("[dqlib] {}='{}' khong phai true/false, bo qua (chi false moi tat)", ten, v);
		return false;
	}
}
