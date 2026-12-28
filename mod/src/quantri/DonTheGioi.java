package quantri;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.LongPredicate;
import java.util.stream.Stream;
import java.util.zip.GZIPInputStream;
import java.util.zip.InflaterInputStream;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Làm mới thế giới MỘT lần, chạy trước khi Minecraft nạp thế giới. Bật bằng biến môi trường RESET_WORLD=<mã>; mã đã chạy thì không chạy lại.
 * RESET_DRY=1: chỉ đếm và ghi báo cáo, không sửa gì.
 * Overworld giữ vùng quanh vị trí cuối, giường của người chơi và trạm dịch chuyển ở gần; Nether và End xóa hết, người đang ở đó về điểm hồi sinh.
 */
final class DonTheGioi {
	private static final Logger LOG = LoggerFactory.getLogger("QuanTri");
	private static final Path WORLD = Path.of("world");
	private static final Path DIMS = WORLD.resolve("dimensions/minecraft");
	private static final int KEEP = 10; // chunk quanh vị trí cuối
	private static final int KEEP_BED = 5;
	private static final long MIN_PLAY = 5 * 60 * 20; // chơi dưới 5 phút: đưa về điểm hồi sinh, không giữ vùng
	private static final double[] SPAWN = {6.5, 75, 3.5};
	/** Khu nhà chung (chunk x1 z1 x2 z2): luôn giữ, kể cả khi lúc làm mới có người đang ở xa. */
	private static final int[] HOME = {-16, -18, 15, 7};
	private static final int SECTOR = 4096;

	private final boolean dry;
	final Set<Long> keep = new HashSet<>();
	private final List<String> report = new ArrayList<>();

	DonTheGioi(boolean dry) {
		this.dry = dry;
	}

	static void run() {
		String id = System.getenv("RESET_WORLD");
		if (id == null || id.isBlank() || !Files.isDirectory(DIMS)) return;
		if (!id.matches("[\\w.-]{1,40}")) throw new IllegalStateException("RESET_WORLD lạ");
		boolean dry = "1".equals(System.getenv("RESET_DRY"));
		Path mark = WORLD.resolve("quantri/reset-" + id + ".txt");
		if (Files.exists(mark)) return;
		try {
			DonTheGioi d = new DonTheGioi(dry);
			d.work();
			Files.createDirectories(mark.getParent());
			Files.write(dry ? mark.resolveSibling("thu-reset-" + id + ".txt") : mark, d.report);
		} catch (IOException e) {
			// dở dang mà cho chơi tiếp thì hỏng thế giới: dừng hẳn, bản lưu trên R2 vẫn nguyên
			throw new IllegalStateException("Lam moi the gioi that bai, dung lai", e);
		}
	}

	/** Đặt điểm hồi sinh mới sau khi làm mới. Worker chỉ gửi RESET_WORLD tới khi có bản lưu đầu tiên, nên về sau đổi bằng lệnh vẫn giữ được. */
	static void datDiemHoiSinh(net.minecraft.server.MinecraftServer s) {
		String id = System.getenv("RESET_WORLD");
		if (id == null || id.isBlank() || "1".equals(System.getenv("RESET_DRY"))) return;
		var pos = net.minecraft.core.BlockPos.containing(SPAWN[0], SPAWN[1], SPAWN[2]);
		s.setRespawnData(net.minecraft.world.level.storage.LevelData.RespawnData.of(net.minecraft.world.level.Level.OVERWORLD, pos, 0, 0));
		s.getGameRules().set(net.minecraft.world.level.gamerules.GameRules.RESPAWN_RADIUS, 0, s);
		LOG.info("[lam-moi] Điểm hồi sinh: {}", pos.toShortString());
	}

	private void say(String s) {
		report.add(s);
		LOG.info("[lam-moi] {}", s);
	}

	private void work() throws IOException {
		say((dry ? "CHẠY THỬ, không sửa gì. " : "") + LocalDateTime.now());
		players();
		if (keep.isEmpty()) throw new IOException("không tìm được vùng nào để giữ");
		for (int x = HOME[0]; x <= HOME[2]; x++) for (int z = HOME[1]; z <= HOME[3]; z++) keep.add(key(x, z));
		area((int) Math.floor(SPAWN[0]) >> 4, (int) Math.floor(SPAWN[2]) >> 4, KEEP);
		Path over = DIMS.resolve("overworld");
		say("Overworld: vùng giữ " + keep.size() + " chunk");
		prune(over.resolve("region"), true);
		prune(over.resolve("entities"), false);
		prune(over.resolve("poi"), false);
		for (String dim : List.of("the_nether", "the_end")) {
			for (String kind : List.of("region", "entities", "poi")) {
				long n = 0;
				for (Path f : list(DIMS.resolve(dim).resolve(kind))) {
					n += Files.size(f);
					if (!dry) Files.delete(f);
				}
				say(dim + "/" + kind + ": xóa " + n / 1048576 + " MB");
			}
		}
		// rồng Ender đánh lại từ đầu; vé giữ chunk và đợt cướp cũ trỏ tới nơi không còn
		drop("the_end/data/minecraft/ender_dragon_fight.dat");
		for (String dim : List.of("overworld", "the_nether", "the_end")) {
			drop(dim + "/data/minecraft/chunk_tickets.dat");
			drop(dim + "/data/minecraft/raids.dat");
		}
		waystones();
	}

	private void drop(String file) throws IOException {
		if (!dry) Files.deleteIfExists(DIMS.resolve(file));
	}

	private static List<Path> list(Path dir) throws IOException {
		if (!Files.isDirectory(dir)) return List.of();
		try (Stream<Path> s = Files.list(dir)) {
			return s.filter(Files::isRegularFile).sorted().toList();
		}
	}

	private void area(int cx, int cz, int r) {
		for (int x = cx - r; x <= cx + r; x++) for (int z = cz - r; z <= cz + r; z++) keep.add(key(x, z));
	}

	private static long key(int x, int z) {
		return (long) x << 32 | z & 0xffffffffL;
	}

	// ---------- Người chơi ----------
	private void players() throws IOException {
		for (Path f : list(WORLD.resolve("players/data"))) {
			String name = f.getFileName().toString();
			if (!name.matches("[0-9a-f-]{36}\\.dat")) continue;
			CompoundTag p = NbtIo.readCompressed(f, NbtAccounter.unlimitedHeap());
			ListTag pos = p.getListOrEmpty("Pos");
			boolean over = "minecraft:overworld".equals(p.getStringOr("Dimension", "minecraft:overworld"));
			int cx = (int) Math.floor(pos.getDoubleOr(0, 0)) >> 4;
			int cz = (int) Math.floor(pos.getDoubleOr(2, 0)) >> 4;
			long played = played(name.replace(".dat", ".json"));
			CompoundTag bed = p.getCompoundOrEmpty("respawn");
			int[] b = bed.getIntArray("pos").orElse(null);
			boolean bedHere = b != null && b.length == 3 && "minecraft:overworld".equals(bed.getStringOr("dimension", "minecraft:overworld"));
			boolean stay = over && played >= MIN_PLAY;
			if (stay) area(cx, cz, KEEP);
			if (bedHere) area(b[0] >> 4, b[2] >> 4, KEEP_BED);
			say("Người chơi " + name.substring(0, 8) + ": chunk " + cx + " " + cz + (over ? "" : " (" + p.getStringOr("Dimension", "?") + ")")
					+ ", chơi " + played / 1200 + " phút, " + (stay ? "giữ quanh vị trí" : "đưa về điểm hồi sinh") + (bedHere ? ", giữ quanh giường" : ""));
			if (stay || dry) continue;
			ListTag to = new ListTag();
			for (double v : SPAWN) to.add(DoubleTag.valueOf(v));
			p.put("Pos", to);
			p.putString("Dimension", "minecraft:overworld");
			p.remove("RootVehicle");
			Path tmp = f.resolveSibling(name + ".moi");
			NbtIo.writeCompressed(p, tmp);
			Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
		}
	}

	private static long played(String stats) throws IOException {
		Path f = WORLD.resolve("players/stats").resolve(stats);
		if (!Files.exists(f)) return MIN_PLAY; // không rõ thì coi như chơi thật, giữ lại
		var m = java.util.regex.Pattern.compile("\"minecraft:play_time\"\\s*:\\s*(\\d+)").matcher(Files.readString(f));
		return m.find() ? Long.parseLong(m.group(1)) : MIN_PLAY;
	}

	// ---------- Trạm dịch chuyển trỏ tới chunk đã xóa ----------
	private void waystones() throws IOException {
		Path f = WORLD.resolve("data/waystones/waystones.dat");
		if (!Files.exists(f)) return;
		CompoundTag root = NbtIo.readCompressed(f, NbtAccounter.unlimitedHeap());
		ListTag all = root.getCompoundOrEmpty("data").getListOrEmpty("Waystones");
		int before = all.size();
		all.removeIf(t -> {
			CompoundTag w = (CompoundTag) t;
			int[] b = w.getIntArray("BlockPos").orElse(new int[3]);
			return !"minecraft:overworld".equals(w.getStringOr("World", "")) || !keep.contains(key(b[0] >> 4, b[2] >> 4));
		});
		say("Trạm dịch chuyển: giữ " + all.size() + "/" + before);
		if (!dry) NbtIo.writeCompressed(root, f);
	}

	// ---------- Tệp vùng ----------
	/** Chép các chunk được giữ sang tệp mới rồi thay tệp cũ; vùng không còn chunk nào thì xóa. */
	void prune(Path dir, boolean count) throws IOException {
		LongPredicate kept = keep::contains;
		long in = 0, out = 0, sizeIn = 0, sizeOut = 0;
		int[] boxes = new int[2], stacks = new int[2];
		TreeMap<Integer, String> lost = new TreeMap<>(java.util.Comparator.reverseOrder());
		List<Path> bo = new java.util.ArrayList<>();
		for (Path f : list(dir)) {
			// lần trước chết giữa lúc ghi: tệp .mca gốc còn nguyên, bản dở bỏ đi
			if (f.getFileName().toString().endsWith(".moi")) {
				if (!dry) Files.deleteIfExists(f);
				continue;
			}
			String[] n = f.getFileName().toString().split("\\.");
			if (n.length != 4 || !n[0].matches("[rc]")) throw new IOException("tệp lạ: " + f);
			int rx = Integer.parseInt(n[1]), rz = Integer.parseInt(n[2]);
			sizeIn += Files.size(f);
			if (n[3].equals("mcc")) { // chunk quá lớn nằm riêng
				if (!kept.test(key(rx, rz))) bo.add(f); // xóa sau cùng: lúc đếm rương còn phải đọc
				continue;
			}
			byte[] raw = Files.readAllBytes(f);
			if (raw.length < 2 * SECTOR) {
				if (!dry) Files.delete(f);
				continue;
			}
			ByteBuffer src = ByteBuffer.wrap(raw);
			var body = new java.io.ByteArrayOutputStream(raw.length / 4);
			ByteBuffer head = ByteBuffer.allocate(2 * SECTOR);
			int sector = 2, left = 0;
			for (int i = 0; i < 1024; i++) {
				int loc = src.getInt(i * 4);
				if (loc == 0) continue;
				in++;
				int cx = rx * 32 + i % 32, cz = rz * 32 + i / 32;
				boolean k = kept.test(key(cx, cz));
				int at = (loc >>> 8) * SECTOR, len = (loc & 255) * SECTOR;
				if (at < 2 * SECTOR || at + 5 > raw.length) throw new IOException("chunk hỏng " + cx + " " + cz + " trong " + f);
				if (count) {
					int[] c = containers(dir, raw, at, cx, cz);
					boxes[k ? 0 : 1] += c[0];
					stacks[k ? 0 : 1] += c[1];
					if (!k && c[1] >= 5) lost.merge(c[1], cx * 16 + "," + cz * 16, (a, b) -> a + " " + b);
				}
				if (!k) continue;
				left++;
				int have = Math.min(len, raw.length - at);
				body.write(raw, at, have);
				body.write(new byte[len - have]);
				head.putInt(i * 4, sector << 8 | loc & 255);
				head.putInt(SECTOR + i * 4, src.getInt(SECTOR + i * 4));
				sector += loc & 255;
			}
			out += left;
			if (left > 0) sizeOut += body.size() + 2 * SECTOR;
			if (dry) continue;
			if (left == 0) {
				Files.delete(f);
				continue;
			}
			Path tmp = f.resolveSibling(f.getFileName() + ".moi");
			try (var o = Files.newOutputStream(tmp)) {
				o.write(head.array());
				body.writeTo(o);
			}
			Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
		}
		if (!dry) for (Path f : bo) Files.delete(f);
		say(dir.getFileName() + ": giữ " + out + "/" + in + " chunk, " + sizeIn / 1048576 + " MB còn " + sizeOut / 1048576 + " MB");
		if (count) {
			say("Rương/thùng có đồ: giữ " + boxes[0] + " (" + stacks[0] + " ô đồ), xóa " + boxes[1] + " (" + stacks[1] + " ô đồ)");
			say("Chunk bị xóa còn nhiều đồ nhất (ô đồ = tọa độ): " + lost.entrySet().stream().limit(15).toList());
		}
	}

	/** {số khối chứa có đồ, số ô đồ}; rương loot chưa mở không tính. */
	private static int[] containers(Path dir, byte[] raw, int at, int cx, int cz) throws IOException {
		int size = ByteBuffer.wrap(raw, at, 4).getInt();
		int type = raw[at + 4];
		InputStream in;
		if ((type & 128) != 0) {
			type &= 127;
			in = new ByteArrayInputStream(Files.readAllBytes(dir.resolve("c." + cx + "." + cz + ".mcc")));
		} else {
			in = new ByteArrayInputStream(raw, at + 5, size - 1);
		}
		in = switch (type) {
			case 1 -> new GZIPInputStream(in);
			case 2 -> new InflaterInputStream(in);
			case 3 -> in;
			case 4 -> new net.jpountz.lz4.LZ4BlockInputStream(in);
			default -> throw new IOException("kiểu nén lạ " + type);
		};
		int[] r = new int[2];
		try (DataInputStream d = new DataInputStream(new java.io.BufferedInputStream(in))) {
			CompoundTag c = NbtIo.read(d, NbtAccounter.unlimitedHeap());
			for (Tag t : c.getListOrEmpty("block_entities")) {
				int n = ((CompoundTag) t).getListOrEmpty("Items").size();
				if (n > 0) {
					r[0]++;
					r[1] += n;
				}
			}
		}
		return r;
	}
}
