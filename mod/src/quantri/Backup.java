package quantri;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import java.util.zip.Deflater;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

/**
 * Sao lưu chỉ phần thay đổi. Tệp không đổi (cùng cỡ và giờ sửa) không cần đọc lại; tệp đổi được cắt khối 64 KB,
 * chỉ khối có mã băm mới được nén vào gói. Trong lúc đọc, Minecraft vẫn chạy bình thường, chỉ tạm ngừng ghi đĩa.
 */
public final class Backup {
	private static final Path DIR = Path.of(System.getProperty("java.io.tmpdir"), "quantri");
	private static final List<String> EXTRA = List.of("ops.json", "whitelist.json", "banned-players.json", "banned-ips.json", "usercache.json");
	private static final int MAX_PACKS_IDLE = 30;
	private static final int MAX_PACKS = 400;
	/** R2 nhận tối đa 5 GB một lần đẩy: bản lưu lớn hơn thì cắt thành nhiều gói. */
	long tranGoi = 4_000_000_000L;

	private final MinecraftServer server;
	private Manifest last;
	private Manifest next;
	private String nextId;

	/** Đang chép thế giới: chuyển đồ lúc này thì bản lưu có thể ghi đồ ở cả hai người, hoặc không ở ai. */
	static volatile boolean dangLuu;

	Backup(MinecraftServer server) {
		this.server = server;
		try {
			last = Manifest.decode(Files.readAllBytes(Path.of(Manifest.LAST)));
			Bridge.LOG.info("Sao luu: noi tiep ban truoc, {} goi", last.packs.size());
		} catch (NoSuchFileException e) {
			last = new Manifest();
		} catch (IOException e) {
			Bridge.LOG.warn("Muc luc cu khong dung duoc, ban luu toi se la ban day du: {}", e.toString());
			last = new Manifest();
		}
	}

	/** stored: các gói R2 còn giữ. Mục lục trong máy trỏ tới gói không còn thì lưu lại toàn bộ. */
	synchronized JsonObject prepare(String id, java.util.Set<String> stored) throws Exception {
		if (!id.matches("[\\w-]{8,40}")) throw new IllegalArgumentException("mã bản lưu lạ");
		Files.createDirectories(DIR);
		if (!last.packs.stream().allMatch(p -> stored.contains(p.name()))) last = new Manifest();
		dangLuu = true;
		try {
			long stall = pauseSaving();
			return build(id, stall, System.nanoTime());
		} catch (Exception | Error e) { // bỏ gói dở trước khi game ghi đĩa lại, kẻo đĩa đầy vì chính bản lưu hỏng
			try {
				xoaTam();
			} catch (IOException x) {
				e.addSuppressed(x);
			}
			throw e;
		} finally {
			dangLuu = false;
			server.executeIfPossible(() -> server.getAllLevels().forEach(l -> l.noSave = false));
		}
	}

	/** Máy farm dán hay gỡ chạy nhiều tick, sổ máy ghi ra đĩa riêng: đợi xong hẳn chừng này rồi mới chụp. */
	private static final long CHO_MAY = 90_000_000_000L;

	/** Chụp hết thay đổi, tạm ngừng ghi, đợi ổ đĩa ghi xong (không bắt game đợi). Trả về số ms luồng game phải dừng. */
	private long pauseSaving() throws Exception {
		long han = System.nanoTime() + CHO_MAY;
		for (boolean bao = false;; bao = true) {
			Long stall = thuChup();
			if (stall != null) return stall;
			if (System.nanoTime() > han) throw new IllegalStateException("máy farm đang dán hoặc gỡ lâu quá, chưa lưu được; lát nữa lưu lại");
			if (!bao) Bridge.LOG.info("Sao luu: doi may farm dan/go xong roi moi chup");
			Thread.sleep(500);
		}
	}

	/** Lần chụp gần nhất đã nằm hẳn trên đĩa. Chỉ được đặt sau khi mọi việc ghi đĩa của lần chụp ấy xong. */
	static volatile long chupXong = System.nanoTime() - 3_600_000_000_000L;

	/** Trong 6 phút vừa rồi đã có lần chụp ghi hết thế giới ra đĩa. */
	public static boolean vuaChup() {
		return System.nanoTime() - chupXong < 360_000_000_000L;
	}

	/** null = máy farm đang dán hoặc gỡ, chưa chụp gì. Hỏi và chụp trong cùng một việc của luồng game nên không chen được lượt mới. */
	private Long thuChup() throws Exception {
		CompletableFuture<Long> f = new CompletableFuture<>();
		CompletableFuture<Void> ghi = new CompletableFuture<>();
		server.executeIfPossible(() -> {
			if (TrangQt.mayDangLam() != null) {
				f.complete(null);
				return;
			}
			long t = System.nanoTime();
			LuuNen.mo();
			try {
				for (ServerLevel l : server.getAllLevels()) l.noSave = false;
				server.saveEverything(true, true, true);
				for (ServerLevel l : server.getAllLevels()) l.noSave = true;
				f.complete((System.nanoTime() - t) / 1_000_000);
			} catch (Throwable e) {
				f.completeExceptionally(e);
			} finally {
				LuuNen.dong().whenComplete((k, e) -> {
					if (e == null) ghi.complete(null);
					else ghi.completeExceptionally(e);
				});
			}
		});
		Long stall = f.get(120, TimeUnit.SECONDS);
		if (stall != null) {
			ghi.get(120, TimeUnit.SECONDS); // game đã chạy tiếp; ở đây mới đợi ổ đĩa
			chupXong = System.nanoTime();
		}
		return stall;
	}

	private JsonObject build(String id, long stall, long started) throws Exception {
		Map<String, Manifest.Block> known = new HashMap<>();
		long live = 0;
		for (var f : last.files.values()) for (var b : f.blocks) if (known.putIfAbsent(b.hash(), b) == null) live += b.packed();
		long stored = last.packs.stream().mapToLong(Manifest.Pack::size).sum();
		boolean idle = server.getPlayerList().getPlayers().isEmpty();
		// Phần thừa của các bản cũ quá nhiều thì gom lại thành một gói mới, ưu tiên lúc không có ai chơi
		boolean full = last.packs.isEmpty() || last.packs.size() > MAX_PACKS
			|| idle && (last.packs.size() > MAX_PACKS_IDLE + live / tranGoi || stored > 2 * live + (32L << 20));
		if (full) known.clear();

		Manifest m = new Manifest();
		if (!full) m.packs.addAll(last.packs);
		JsonArray goi = new JsonArray();
		long off = 0, tong = 0;
		int changed = 0;
		long total = 0;
		MessageDigest sha = MessageDigest.getInstance("SHA-256");
		Deflater z = new Deflater(Deflater.BEST_SPEED);
		byte[] buf = new byte[Manifest.BLOCK];
		byte[] out = new byte[Manifest.BLOCK + 1024];
		xoaTam();
		OutputStream w = moGoi(1);
		try {
			for (Path p : listFiles()) {
				String name = p.toString().replace('\\', '/');
				Manifest.FileEntry e = new Manifest.FileEntry();
				try {
					e.mtime = Files.getLastModifiedTime(p).toMillis();
					e.size = Files.size(p);
					Manifest.FileEntry old = last.files.get(name);
					if (!full && old != null && old.size == e.size && old.mtime == e.mtime) {
						m.files.put(name, old);
						total += e.size;
						continue;
					}
					changed++;
					long size = 0;
					try (InputStream in = Files.newInputStream(p)) {
						for (int n; (n = in.readNBytes(buf, 0, buf.length)) > 0; ) {
							size += n;
							String h = Manifest.hash(buf, n);
							Manifest.Block b = known.get(h);
							if (b == null) {
								z.reset();
								z.setInput(buf, 0, n);
								z.finish();
								int k = z.deflate(out);
								if (!z.finished()) throw new IOException("khối nén vượt cỡ");
								if (off > 0 && off + k > tranGoi) {
									w.close();
									tong += off;
									xongGoi(m, goi, id, off, sha);
									off = 0;
									w = moGoi(goi.size() + 1);
								}
								w.write(out, 0, k);
								sha.update(out, 0, k);
								b = new Manifest.Block(h, m.packs.size(), off, k, n);
								off += k;
								known.put(h, b);
							}
							e.blocks.add(b);
						}
					}
					e.size = size;
				} catch (NoSuchFileException gone) {
					continue; // tệp tạm vừa bị game xóa
				}
				total += e.size;
				m.files.put(name, e);
			}
		} finally {
			z.end();
			w.close();
		}
		tong += off;
		if (off > 0) xongGoi(m, goi, id, off, sha);
		byte[] enc = m.encode();
		Files.write(DIR.resolve("mucluc"), enc);
		next = m;
		nextId = id;

		JsonObject o = new JsonObject();
		o.addProperty("id", id);
		o.addProperty("packBytes", tong);
		o.add("goi", goi);
		o.addProperty("manifestBytes", enc.length);
		o.addProperty("manifestSha256", HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(enc)));
		o.addProperty("changed", changed + (m.files.size() != last.files.size() ? 1 : 0));
		o.addProperty("files", m.files.size());
		o.addProperty("size", total);
		o.addProperty("full", full);
		o.addProperty("stallMs", stall);
		o.addProperty("ms", (System.nanoTime() - started) / 1_000_000);
		JsonArray packs = new JsonArray();
		m.packs.forEach(p -> packs.add(p.name()));
		o.add("packs", packs);
		return o;
	}

	private static OutputStream moGoi(int so) throws IOException {
		return new BufferedOutputStream(Files.newOutputStream(DIR.resolve("goi" + so)), 1 << 20);
	}

	/** Gói thứ nhất mang đúng mã bản lưu, gói sau thêm số. Đọc sha là đặt nó về đầu cho gói kế. */
	private static void xongGoi(Manifest m, JsonArray goi, String id, long co, MessageDigest sha) {
		String ten = goi.isEmpty() ? id : id + "_" + (goi.size() + 1);
		m.packs.add(new Manifest.Pack(ten, co));
		JsonObject g = new JsonObject();
		g.addProperty("ten", ten);
		g.addProperty("co", co);
		g.addProperty("sha256", HexFormat.of().formatHex(sha.digest()));
		goi.add(g);
	}

	private static void xoaTam() throws IOException {
		try (Stream<Path> s = Files.list(DIR)) {
			for (Path p : s.filter(x -> x.getFileName().toString().matches("goi\\d*|mucluc")).toList()) Files.delete(p);
		}
	}

	private static List<Path> listFiles() throws IOException {
		List<Path> out = new ArrayList<>();
		try (Stream<Path> s = Files.walk(Path.of("world"))) {
			s.filter(p -> {
				String n = p.toString().replace('\\', '/');
				return !n.endsWith("session.lock") && !n.endsWith(".tmp") && !n.startsWith("world/datapacks/bonusloot") && !n.startsWith("world/datapacks/congtrinh") && Files.isRegularFile(p);
			}).forEach(out::add);
		}
		for (String n : EXTRA) if (Files.isRegularFile(Path.of(n))) out.add(Path.of(n));
		return out;
	}

	/** "mucluc" hoặc số thứ tự gói, tính từ 1. */
	Path file(String what) {
		if (what.equals("mucluc")) return DIR.resolve(what);
		if (what.matches("[1-9]\\d{0,3}")) return DIR.resolve("goi" + what);
		throw new IllegalArgumentException("tệp lạ: " + what);
	}

	/** Chỉ khi R2 đã giữ đủ gói và mục lục thì bản này mới thành gốc cho bản sau. */
	synchronized JsonObject commit(String id, boolean ok) throws IOException {
		if (ok) {
			if (!id.equals(nextId)) throw new IllegalStateException("bản lưu đã cũ");
			last = next;
			// game có thể tự bật lại trong cùng máy: lần đó phải nối tiếp đúng bản này
			Path tmp = Path.of(Manifest.LAST + ".tmp");
			Files.copy(DIR.resolve("mucluc"), tmp, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
			Files.move(tmp, Path.of(Manifest.LAST), java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE);
		}
		next = null;
		nextId = null;
		xoaTam();
		JsonObject o = new JsonObject();
		o.addProperty("ok", true);
		return o;
	}
}
