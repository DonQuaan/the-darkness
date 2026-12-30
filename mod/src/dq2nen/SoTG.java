package dq2nen;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dqchung.Dia;
import dqchung.NenChung;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.storage.LevelResource;
import quantri.LuuNen;

/**
 * Sổ chung của thế giới (không của riêng ai): mỗi hệ một tệp world/quantri/dq2/&lt;mã&gt;.json. Đọc hết lúc mở server,
 * sửa trên bộ nhớ rồi gọi ghi(mã); việc ghi đĩa dồn 30 giây một lần trên luồng đĩa, và luôn xả khi thế giới được lưu hay có người thoát, để sổ khớp
 * với túi đồ và chunk trong cùng bản lưu. Tệp hỏng được giữ lại thành .hong-&lt;lúc&gt;; không giữ được thì khoá sổ ấy, không ghi đè tệp trên đĩa.
 */
public final class SoTG {
	private static final Map<String, JsonObject> SO = new HashMap<>();
	private static final Set<String> BAN = new HashSet<>();
	/** Sổ có tệp trên đĩa không đọc được mà cũng không cất đi được: hệ chạy trên sổ trống, nhưng không ghi đè tệp ấy. */
	private static final Set<String> KHOA = new HashSet<>();
	private static final Set<String> DA_BAO = new HashSet<>();
	/** Chạy sau mọi hệ khác nghe cùng sự kiện, để thứ chúng vừa ghi cũng xuống đĩa. */
	private static final Identifier CUOI = Identifier.fromNamespaceAndPath("dq2", "so_cuoi");
	private static boolean khoaHet;
	private static Path goc;
	private static int dem;

	private SoTG() {}

	static void dangKy() {
		ServerLifecycleEvents.SERVER_STARTING.register(s -> mo(s.getWorldPath(LevelResource.ROOT).resolve("quantri/dq2")));
		ServerLifecycleEvents.SERVER_STOPPING.register(s -> xa());
		ServerLifecycleEvents.BEFORE_SAVE.addPhaseOrdering(Event.DEFAULT_PHASE, CUOI);
		ServerLifecycleEvents.BEFORE_SAVE.register(CUOI, (s, flush, force) -> {
			xa();
			if (flush) doiDia();
		});
		ServerPlayerEvents.LEAVE.addPhaseOrdering(Event.DEFAULT_PHASE, CUOI);
		ServerPlayerEvents.LEAVE.register(CUOI, p -> xaCungTui(p.level().getServer())); // game chỉ ghi tệp của người vừa thoát
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
			xa(); // những gì các hệ ghi sau SERVER_STOPPING và lúc game ngắt người chơi
			SO.clear();
			BAN.clear();
			goc = null;
		});
	}

	/** Lưu kiểu phải xuống đĩa hẳn: đang sao lưu thì luồng sao lưu chờ hộ, còn lại (tắt server, /save-all flush) chờ tại chỗ như game chờ chunk. */
	private static void doiDia() {
		CompletableFuture<Void> f = NenChung.diaXong();
		if (LuuNen.choHo(f)) return;
		try {
			f.get(10, TimeUnit.SECONDS);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		} catch (ExecutionException | TimeoutException e) {
			Khoi2.LOG.error("[2.0] so chua xuong dia xong khi luu the gioi", e);
		}
	}

	static void mo(Path thuMuc) {
		SO.clear();
		BAN.clear();
		KHOA.clear();
		DA_BAO.clear();
		khoaHet = false;
		goc = thuMuc;
		if (!Files.isDirectory(thuMuc)) return;
		try (var ds = Files.list(thuMuc)) {
			for (Path f : ds.filter(x -> x.toString().endsWith(".json")).toList()) {
				String ma = f.getFileName().toString().replace(".json", "");
				try {
					SO.put(ma, JsonParser.parseString(docTep(f)).getAsJsonObject());
				} catch (IOException | RuntimeException e) {
					Khoi2.LOG.error("[2.0] so {} hong, bat dau so moi, ban cu giu thanh .hong-<luc>", f, e);
					cat(f, ma);
				}
			}
		} catch (IOException | UncheckedIOException e) {
			khoaHet = true;
			Khoi2.LOG.error("[2.0] khong doc duoc {}, phien nay khong ghi so nao de khoi de mat", thuMuc, e);
		}
	}

	/** Đĩa có thể trục trặc nhất thời: đọc lại một lần trước khi coi là hỏng. */
	private static String docTep(Path f) throws IOException {
		try {
			return Files.readString(f);
		} catch (IOException e) {
			return Files.readString(f);
		}
	}

	private static void cat(Path f, String ma) {
		try {
			Files.move(f, f.resolveSibling(ma + ".json.hong-" + System.currentTimeMillis()));
		} catch (IOException e) {
			KHOA.add(ma);
			Khoi2.LOG.error("[2.0] khong cat duoc {}, phien nay khong ghi so {}", f, ma, e);
		}
	}

	/** Sổ của một hệ, sửa thẳng vào rồi gọi ghi(ma). Đừng giữ tham chiếu qua lần đóng server. */
	public static JsonObject so(String ma) {
		return SO.computeIfAbsent(ma, k -> new JsonObject());
	}

	public static void ghi(String ma) {
		BAN.add(ma);
	}

	static void nhip(MinecraftServer s) {
		if (++dem < 600) return;
		for (ServerLevel w : s.getAllLevels()) if (w.noSave) return; // đang đóng gói bản lưu: ghi lúc này thì gói có sổ mới mà túi cũ
		dem = 0;
		xaCungTui(s);
	}

	/**
	 * Sổ giữ đồ của người chơi, nên tệp của mọi người đang chơi phải xuống đĩa cùng lúc với sổ. Chỉ xả sổ thì server chết trước lượt lưu kế là món vừa gửi
	 * nằm ở cả sổ lẫn túi, món vừa rút thì mất ở cả hai. Sổ không đổi gì thì không ghi ai.
	 */
	private static void xaCungTui(MinecraftServer s) {
		if (goc == null || BAN.isEmpty()) return;
		long dau = System.nanoTime();
		s.getPlayerList().saveAll();
		long ms = (System.nanoTime() - dau) / 1_000_000;
		if (ms >= 100) Khoi2.LOG.info("[2.0] ghi so kem {} nguoi choi het {} ms", s.getPlayerList().getPlayerCount(), ms);
		xa();
	}

	static void xa() {
		if (goc == null) return;
		BAN.forEach(SoTG::viet);
		BAN.clear();
	}

	/** Xả riêng một sổ ngay, không đợi lượt 30 giây. */
	static void xaNgay(String ma) {
		if (goc != null && BAN.remove(ma)) viet(ma);
	}

	private static void viet(String ma) {
		if (!khoaHet && !KHOA.contains(ma)) Dia.viet(goc.resolve(ma + ".json"), so(ma).toString());
		else if (DA_BAO.add(ma)) Khoi2.LOG.error("[2.0] so {} dang bi khoa, thay doi cua phien nay khong duoc ghi", ma);
	}
}
