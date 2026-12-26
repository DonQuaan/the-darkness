package dqchung;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.context.CommandContext;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Util;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.storage.LevelResource;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Ảnh khối quanh giường mỗi ngày game (công tắc "anhdem"), lưu world/quantri/anh-dem. Chỉ lấy BlockState.
 * Tắt thì không chụp, không ghi. Đọc khối trên luồng server, nén và ghi trên bộ thực thi IO.
 */
public final class AnhDem {
	static final int PHIEN_BAN = 1;
	static final int RONG = 48;
	static final int DUOI = 16, TREN = 31;
	static final int LOP_MOI_NHIP = 16;
	static final int TOI_DA_NGUOI = 200;
	private static final int MOI_NHAT = 3;
	private static final int NHOM_NGAY = 8;
	private static final Pattern TEN_ANH = Pattern.compile("(-?\\d{1,18})\\.nbt");
	private static final Logger LOG = LoggerFactory.getLogger("dqchung");

	/** Một mục của sổ giường. */
	record Giuong(String chieu, int x, int y, int z, String ten) {
		BlockPos cho() {
			return new BlockPos(x, y, z);
		}
	}

	/** Một ảnh đọc lại: góc nhỏ nhất, kích thước, bảng màu, mảng chỉ số theo thứ tự y, z, x. */
	public record Anh(int phienBan, long ngay, String chieu, BlockPos goc, int dx, int dy, int dz, List<BlockState> bang, int[] mang) {}

	/** Ảnh đang chụp dở. */
	private static final class Viec {
		final UUID ai;
		final long ngay;
		final Path tep;
		final BlockPos goc;
		final int dy;
		final int[] mang;
		final List<BlockState> bang = new ArrayList<>();
		final Map<BlockState, Integer> so = new IdentityHashMap<>();
		int lop;

		Viec(UUID ai, long ngay, Path tep, BlockPos goc, int dy) {
			this.ai = ai;
			this.ngay = ngay;
			this.tep = tep;
			this.goc = goc;
			this.dy = dy;
			mang = new int[RONG * dy * RONG];
		}
	}

	/** world/quantri/anh-dem; bài thử trỏ sang thư mục tạm. */
	static @Nullable Path thuMuc;
	/** Thứ tự là độ mới: mục đầu lâu không cập nhật nhất. */
	static Map<UUID, Giuong> soGiuong = new LinkedHashMap<>();
	static boolean daNapSo;
	static final Deque<Viec> HANG = new ArrayDeque<>();
	/** Tệp đã đưa sang luồng IO mà chưa ghi xong. */
	private static final Set<Path> DANG_GHI = ConcurrentHashMap.newKeySet();
	/** Chuỗi việc ghi: nối tiếp nhau nên không hai việc nào đụng cùng tệp. */
	private static CompletableFuture<Void> ghiTiep = CompletableFuture.completedFuture(null);
	private static @Nullable MinecraftServer may;
	/** Bộ đếm cho bài thử: số lớp nhiều nhất từng đọc trong một nhịp, số nhịp có đọc. */
	static int demLopNhieuNhat, demNhipChup;

	private AnhDem() {}

	public static void dangKy() {
		ServerLifecycleEvents.SERVER_STARTING.register(s -> {
			may = s;
			thuMuc = s.getWorldPath(LevelResource.ROOT).resolve("quantri/anh-dem");
			soGiuong = new LinkedHashMap<>();
			daNapSo = false;
			HANG.clear();
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(s -> {
			HANG.clear(); // ảnh dở bị bỏ
			choGhi();
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> may = null);
		ServerTickEvents.END_SERVER_TICK.register(AnhDem::nhip);
		ServerPlayerEvents.LEAVE.register(p -> {
			if (CongTac.bat("anhdem") && capNhat(p)) luuSo();
		});
		SuKien.ngheSangNgay(ngay -> {
			if (may != null) sang(may, ngay);
		});
		CommandRegistrationCallback.EVENT.register((d, r, moi) -> d.register(Commands.literal("dq15-anhdem")
			.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_ADMINS))
			.then(Commands.literal("xem").executes(AnhDem::xem)
				.then(Commands.argument("ten", StringArgument.word()).executes(AnhDem::xemNguoi)))
			.then(Commands.literal("chup").then(Commands.argument("ten", StringArgument.word()).executes(AnhDem::chupLenh)))));
		TuKiemAnhDem.khoiDong();
	}

	// ---------- Sổ giường ----------
	private static void napSo() {
		if (daNapSo || thuMuc == null) return;
		daNapSo = true;
		Path t = thuMuc.resolve("so.json");
		try {
			for (var e : JsonParser.parseString(Files.readString(t)).getAsJsonObject().entrySet()) {
				JsonObject o = e.getValue().getAsJsonObject();
				soGiuong.put(UUID.fromString(e.getKey()), new Giuong(o.get("chieu").getAsString(), o.get("x").getAsInt(), o.get("y").getAsInt(), o.get("z").getAsInt(), o.get("ten").getAsString()));
			}
		} catch (NoSuchFileException e) {
			// thế giới chưa có sổ
		} catch (IOException | RuntimeException e) {
			LOG.error("[AnhDem] khong doc duoc {}", t, e);
			soGiuong.clear();
			try {
				Files.move(t, t.resolveSibling("so.json.hong"), StandardCopyOption.REPLACE_EXISTING);
			} catch (IOException e2) {
				LOG.error("[AnhDem] khong cat duoc so hong", e2);
			}
		}
	}

	private static void luuSo() {
		if (thuMuc == null) return;
		JsonObject o = new JsonObject();
		soGiuong.forEach((u, g) -> {
			JsonObject m = new JsonObject();
			m.addProperty("chieu", g.chieu());
			m.addProperty("x", g.x());
			m.addProperty("y", g.y());
			m.addProperty("z", g.z());
			m.addProperty("ten", g.ten());
			o.add(u.toString(), m);
		});
		Dia.viet(thuMuc.resolve("so.json"), o.toString());
	}

	static void ghiMuc(UUID u, Giuong g) {
		napSo();
		soGiuong.remove(u);
		soGiuong.put(u, g);
		while (soGiuong.size() > TOI_DA_NGUOI) soGiuong.remove(soGiuong.keySet().iterator().next());
	}

	/** Người có điểm hồi sinh ở giường Overworld thì ghi vào sổ; không thì giữ mục cũ. Trả true nếu có ghi. */
	static boolean capNhat(ServerPlayer p) {
		var cauHinh = p.getRespawnConfig();
		if (cauHinh == null || cauHinh.respawnData().dimension() != Level.OVERWORLD) return false;
		BlockPos c = cauHinh.respawnData().pos();
		ServerLevel w = p.level().getServer().overworld();
		LevelChunk k = w.getChunkSource().getChunkNow(c.getX() >> 4, c.getZ() >> 4);
		// chunk đang nạp thì nhìn khối; chưa nạp thì điểm không ép buộc ở Overworld chỉ đến từ giường
		if (k != null ? !(k.getBlockState(c).getBlock() instanceof BedBlock) : cauHinh.forced()) return false;
		ghiMuc(p.getUUID(), new Giuong(Level.OVERWORLD.identifier().toString(), c.getX(), c.getY(), c.getZ(), p.getGameProfile().name()));
		return true;
	}

	// ---------- Chụp ----------
	/** Sáng ngày: cập nhật sổ rồi xếp hàng chụp những giường đã nạp đủ và hôm nay chưa có ảnh. */
	static void sang(MinecraftServer s, long ngay) {
		if (!CongTac.bat("anhdem") || thuMuc == null) return;
		napSo();
		boolean doi = false;
		for (ServerPlayer p : s.getPlayerList().getPlayers()) doi |= capNhat(p);
		if (doi) luuSo();
		for (var e : soGiuong.entrySet()) {
			Path tep = tepAnh(e.getKey(), ngay);
			if (Files.exists(tep) || DANG_GHI.contains(tep) || HANG.stream().anyMatch(v -> v.tep.equals(tep))) continue;
			Viec v = moViec(s.overworld(), e.getKey(), e.getValue(), ngay);
			if (v != null) HANG.addLast(v);
		}
	}

	/** Chụp ngay, ghi đè ảnh hôm nay. null = đã xếp hàng, khác null = lý do không chụp. */
	static @Nullable String chup(ServerPlayer p) {
		if (!CongTac.bat("anhdem")) return "cong tac anhdem dang tat";
		napSo();
		if (capNhat(p)) luuSo();
		Giuong g = soGiuong.get(p.getUUID());
		if (g == null) return "chua co giuong trong so";
		MinecraftServer s = p.level().getServer();
		Viec v = moViec(s.overworld(), p.getUUID(), g, Ngay.homNay(s));
		if (v == null) return "vung quanh giuong chua nap du";
		HANG.removeIf(x -> x.ai.equals(v.ai));
		HANG.addFirst(v);
		return null;
	}

	/** Mọi chunk của hộp quanh giường đang nạp; không ép nạp. */
	static boolean daNap(ServerLevel w, BlockPos giuong) {
		return daNapGoc(w, giuong.getX() - RONG / 2, giuong.getZ() - RONG / 2);
	}

	private static boolean daNapGoc(ServerLevel w, int x0, int z0) {
		for (int x = x0 >> 4; x <= (x0 + RONG - 1) >> 4; x++)
			for (int z = z0 >> 4; z <= (z0 + RONG - 1) >> 4; z++)
				if (w.getChunkSource().getChunkNow(x, z) == null) return false;
		return true;
	}

	private static @Nullable Viec moViec(ServerLevel w, UUID u, Giuong g, long ngay) {
		if (!g.chieu().equals(Level.OVERWORLD.identifier().toString()) || !daNap(w, g.cho())) return null;
		int y0 = Math.max(g.y() - DUOI, w.getMinY()), y1 = Math.min(g.y() + TREN, w.getMaxY());
		if (y1 < y0) return null;
		return new Viec(u, ngay, tepAnh(u, ngay), new BlockPos(g.x() - RONG / 2, y0, g.z() - RONG / 2), y1 - y0 + 1);
	}

	/** Mỗi nhịp chỉ một người, tối đa LOP_MOI_NHIP lớp. */
	private static void nhip(MinecraftServer s) {
		if (HANG.isEmpty()) return;
		if (!CongTac.bat("anhdem")) {
			HANG.clear();
			return;
		}
		try (var dem = DemMs.do_("anhdem")) {
			Viec v = HANG.peekFirst();
			ServerLevel w = s.overworld();
			if (!daNapGoc(w, v.goc.getX(), v.goc.getZ())) {
				HANG.removeFirst();
				return;
			}
			var cho = new BlockPos.MutableBlockPos();
			int het = Math.min(v.lop + LOP_MOI_NHIP, v.dy);
			demNhipChup++;
			demLopNhieuNhat = Math.max(demLopNhieuNhat, het - v.lop);
			for (int y = v.lop; y < het; y++) {
				int i = y * RONG * RONG;
				for (int z = 0; z < RONG; z++) {
					for (int x = 0; x < RONG; x++) {
						cho.set(v.goc.getX() + x, v.goc.getY() + y, v.goc.getZ() + z);
						BlockState st = w.getBlockState(cho);
						Integer n = v.so.get(st);
						if (n == null) {
							n = v.bang.size();
							v.bang.add(st);
							v.so.put(st, n);
						}
						v.mang[i++] = n;
					}
				}
			}
			v.lop = het;
			if (het == v.dy) {
				HANG.removeFirst();
				gui(v);
			}
		}
	}

	private static void gui(Viec v) {
		Path tep = v.tep;
		long ngay = v.ngay;
		BlockPos goc = v.goc;
		int dy = v.dy;
		int[] mang = v.mang; // không còn ai sửa sau đây
		List<BlockState> bang = List.copyOf(v.bang);
		DANG_GHI.add(tep);
		ghiTiep = ghiTiep.thenRunAsync(() -> {
			try {
				viet(tep, ngay, goc, dy, bang, mang);
				don(tep.getParent());
			} catch (IOException | RuntimeException e) {
				LOG.error("[AnhDem] khong ghi duoc {}", tep, e);
			} finally {
				DANG_GHI.remove(tep);
			}
		}, Util.ioPool());
	}

	/** Đợi các việc ghi đã gửi xong. */
	static void choGhi() {
		try {
			ghiTiep.get(10, TimeUnit.SECONDS);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		} catch (ExecutionException | TimeoutException e) {
			LOG.error("[AnhDem] ghi anh chua xong", e);
		}
	}

	// ---------- Tệp ảnh ----------
	static Path tepAnh(UUID u, long ngay) {
		return thuMuc.resolve(u.toString()).resolve(ngay + ".nbt");
	}

	private static void viet(Path tep, long ngay, BlockPos goc, int dy, List<BlockState> bang, int[] mang) throws IOException {
		CompoundTag t = NbtUtils.addCurrentDataVersion(new CompoundTag());
		t.putInt("phienBan", PHIEN_BAN);
		t.putLong("ngay", ngay);
		t.putString("chieu", Level.OVERWORLD.identifier().toString());
		t.putIntArray("goc", new int[] {goc.getX(), goc.getY(), goc.getZ()});
		t.putIntArray("kich", new int[] {RONG, dy, RONG});
		ListTag ds = new ListTag();
		for (BlockState st : bang) ds.add(NbtUtils.writeBlockState(st));
		t.put("bang", ds);
		t.putIntArray("khoi", mang);
		Files.createDirectories(tep.getParent());
		Path tam = tep.resolveSibling(tep.getFileName() + ".tmp");
		NbtIo.writeCompressed(t, tam);
		Files.move(tam, tep, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
	}

	public static Anh doc(Path tep) throws IOException {
		CompoundTag t = NbtIo.readCompressed(tep, NbtAccounter.unlimitedHeap());
		int phienBan = t.getIntOr("phienBan", -1);
		if (phienBan != PHIEN_BAN) throw new IOException("sai phien ban anh: " + phienBan);
		int[] goc = t.getIntArray("goc").orElseThrow(() -> new IOException("thieu goc"));
		int[] kich = t.getIntArray("kich").orElseThrow(() -> new IOException("thieu kich"));
		int[] mang = t.getIntArray("khoi").orElseThrow(() -> new IOException("thieu khoi"));
		ListTag ds = t.getListOrEmpty("bang");
		List<BlockState> bang = new ArrayList<>(ds.size());
		for (int i = 0; i < ds.size(); i++) bang.add(NbtUtils.readBlockState(BuiltInRegistries.BLOCK, ds.getCompoundOrEmpty(i)));
		if (goc.length != 3 || kich.length != 3 || mang.length != kich[0] * kich[1] * kich[2]) throw new IOException("anh sai kich thuoc");
		for (int n : mang) if (n < 0 || n >= bang.size()) throw new IOException("chi so ngoai bang mau: " + n);
		return new Anh(phienBan, t.getLongOr("ngay", 0), t.getStringOr("chieu", ""), new BlockPos(goc[0], goc[1], goc[2]), kich[0], kich[1], kich[2], List.copyOf(bang), mang);
	}

	/** Khối ở toạ độ thế giới; null nếu ngoài hộp. */
	public static @Nullable BlockState khoiTai(Anh a, int x, int y, int z) {
		int i = x - a.goc().getX(), j = y - a.goc().getY(), k = z - a.goc().getZ();
		if (i < 0 || j < 0 || k < 0 || i >= a.dx() || j >= a.dy() || k >= a.dz()) return null;
		return a.bang().get(a.mang()[(j * a.dz() + k) * a.dx() + i]);
	}

	// ---------- Giữ ảnh ----------
	/** Giữ ảnh đầu tiên, 3 ảnh mới nhất, và ảnh sớm nhất của mỗi nhóm ngày/8. Trả danh sách tăng dần. */
	static List<Long> chonGiu(Collection<Long> ngay) {
		List<Long> xep = new ArrayList<>(new TreeSet<>(ngay));
		List<Long> giu = new ArrayList<>();
		for (int i = 0; i < xep.size(); i++) {
			boolean dauNhom = i == 0 || Math.floorDiv(xep.get(i), NHOM_NGAY) != Math.floorDiv(xep.get(i - 1), NHOM_NGAY);
			if (dauNhom || i >= xep.size() - MOI_NHAT) giu.add(xep.get(i));
		}
		return giu;
	}

	/** Số ngày của các ảnh trong một thư mục, tăng dần. */
	static List<Long> cacNgay(Path dir) throws IOException {
		if (!Files.isDirectory(dir)) return List.of();
		try (var ds = Files.list(dir)) {
			return ds.map(t -> TEN_ANH.matcher(t.getFileName().toString())).filter(Matcher::matches).map(m -> Long.parseLong(m.group(1))).sorted().toList();
		}
	}

	private static void don(Path dir) throws IOException {
		List<Long> co = cacNgay(dir);
		Set<Long> giu = new TreeSet<>(chonGiu(co));
		for (long n : co) if (!giu.contains(n)) Files.delete(dir.resolve(n + ".nbt"));
	}

	// ---------- Lệnh ----------
	private static int xem(CommandContext<CommandSourceStack> c) {
		napSo();
		long anh = 0, byteTong = 0;
		if (thuMuc != null && Files.isDirectory(thuMuc)) {
			try (var ds = Files.walk(thuMuc)) {
				for (Path t : ds.filter(x -> TEN_ANH.matcher(x.getFileName().toString()).matches()).toList()) {
					anh++;
					byteTong += Files.size(t);
				}
			} catch (IOException e) {
				LOG.error("[AnhDem] khong doc duoc thu muc anh", e);
				c.getSource().sendFailure(Component.literal("khong doc duoc: " + e.getMessage()));
				return 0;
			}
		}
		String bao = "Anh dem: " + soGiuong.size() + " nguoi trong so, " + anh + " anh, " + byteTong / 1024 + " KB" + (CongTac.bat("anhdem") ? "" : " (cong tac anhdem tat)");
		c.getSource().sendSuccess(() -> Component.literal(bao), false);
		return 1;
	}

	private static int xemNguoi(CommandContext<CommandSourceStack> c) {
		napSo();
		String ten = StringArgument.getString(c, "ten");
		ServerPlayer p = c.getSource().getServer().getPlayerList().getPlayerByName(ten);
		UUID u = p != null ? p.getUUID() : soGiuong.entrySet().stream().filter(e -> e.getValue().ten().equalsIgnoreCase(ten)).map(Map.Entry::getKey).findFirst().orElse(null);
		if (u == null || thuMuc == null) {
			c.getSource().sendFailure(Component.literal("khong biet nguoi choi " + ten));
			return 0;
		}
		try {
			String bao = ten + " dang giu cac ngay: " + cacNgay(thuMuc.resolve(u.toString()));
			c.getSource().sendSuccess(() -> Component.literal(bao), false);
			return 1;
		} catch (IOException e) {
			LOG.error("[AnhDem] khong doc duoc anh cua {}", ten, e);
			c.getSource().sendFailure(Component.literal("khong doc duoc: " + e.getMessage()));
			return 0;
		}
	}

	private static int chupLenh(CommandContext<CommandSourceStack> c) {
		String ten = StringArgument.getString(c, "ten");
		ServerPlayer p = c.getSource().getServer().getPlayerList().getPlayerByName(ten);
		String loi = p == null ? ten + " khong online" : chup(p);
		if (loi != null) {
			c.getSource().sendFailure(Component.literal("khong chup: " + loi));
			return 0;
		}
		c.getSource().sendSuccess(() -> Component.literal("dang chup cho " + ten), true);
		return 1;
	}
}
