package dqtoiuu;

import dqchung.CongTac;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.DigestOutputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.SharedConstants;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.Commands;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.levelgen.structure.templatesystem.loader.TemplateSource;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Kho khuôn công trình đã nâng cấp sẵn. Khoảng 11.000 khuôn của các mod lưu theo bản game cũ; mỗi lần bật server, lần đầu gặp một công trình là game phải nâng
 * cấp mọi khuôn của nó ngay lúc sinh đất. Đo được một chỗ tốn 25 giây, và ai đang chờ chunk đó thì cả server đứng theo.
 * Tên trong kho là sha1 của khuôn gốc nên mod đổi khuôn thì tự thành khuôn chưa có. Riêng mod thêm luật nâng cấp của mình (friendsandfoes, variantsandventures)
 * thì tên không đổi theo, nên đổi bộ mod là phải làm lại kho và soát. Thiếu kho thì chạy như game gốc. Công tắc toiuu.khuon; cách làm kho: khuon/HUONG-DAN.txt.
 */
public final class KhoKhuon {
	private static final Logger LOG = LoggerFactory.getLogger("dqtoiuu");
	private static final boolean THU = "local-test-token-000000".equals(System.getenv("BRIDGE_TOKEN"));
	private static final int BAN = SharedConstants.getCurrentVersion().dataVersion().version();
	private static final Path RA = Path.of("khuon");
	/** Bài thử thay được. */
	static volatile @Nullable ZipFile kho = mo(Path.of("/khuon/khuon.zip"));
	private static final AtomicInteger CO = new AtomicInteger(), THIEU = new AtomicInteger();
	/** THUONG: theo công tắc. Ba kiểu còn lại chỉ dùng trên máy thử: GOC lấy kết quả của game, KHO lấy từ kho, LAM nâng cấp lại từ đầu và ghi ra. */
	private enum Kieu { THUONG, GOC, KHO, LAM }
	private static final ThreadLocal<Kieu> KIEU = ThreadLocal.withInitial(() -> Kieu.THUONG);

	private KhoKhuon() {}

	static @Nullable ZipFile mo(Path p) {
		try {
			if (!Files.exists(p)) return null;
			ZipFile z = new ZipFile(p.toFile());
			if (z.stream().anyMatch(e -> e.getName().startsWith(BAN + "-"))) return z;
			LOG.error("[KhoKhuon] {} la kho cua ban game khac, khong dung", p);
			z.close();
			return null;
		} catch (IOException e) {
			LOG.error("[KhoKhuon] khong mo duoc {}", p, e);
			return null;
		}
	}

	public static CompoundTag nangCap(CompoundTag khuon, int ban, Supplier<CompoundTag> game) {
		Kieu kieu = KIEU.get();
		if (ban >= BAN || kieu == Kieu.GOC || kieu == Kieu.THUONG && !CongTac.bat("toiuu.khuon")) return game.get();
		String ten = tenCua(khuon);
		if (kieu == Kieu.LAM) {
			CompoundTag moi = game.get();
			ghi(ten, moi);
			return moi;
		}
		CompoundTag co = doc(ten);
		if (co != null) {
			CO.incrementAndGet();
			return co;
		}
		THIEU.incrementAndGet();
		return game.get();
	}

	static String tenCua(CompoundTag t) {
		return BAN + "-" + bam(t) + ".nbt";
	}

	private static String bam(CompoundTag t) {
		try {
			MessageDigest d = MessageDigest.getInstance("SHA-1");
			try (DataOutputStream o = new DataOutputStream(new BufferedOutputStream(new DigestOutputStream(OutputStream.nullOutputStream(), d), 65536))) {
				NbtIo.write(t, o);
			}
			return HexFormat.of().formatHex(d.digest());
		} catch (IOException | NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}

	private static @Nullable CompoundTag doc(String ten) {
		try {
			ZipFile z = kho;
			ZipEntry e = z == null ? null : z.getEntry(ten);
			if (e != null) try (InputStream in = z.getInputStream(e)) {
				return NbtIo.readCompressed(in, NbtAccounter.unlimitedHeap());
			}
		} catch (IOException | RuntimeException e) {
			LOG.warn("[KhoKhuon] {} hong, nang cap lai", ten, e);
		}
		return null;
	}

	private static void ghi(String ten, CompoundTag t) {
		try {
			ByteArrayOutputStream b = new ByteArrayOutputStream();
			NbtIo.writeCompressed(t, b);
			Files.createDirectories(RA);
			Path tam = Files.createTempFile(RA, "tam", ".x");
			Files.write(tam, b.toByteArray());
			Files.move(tam, RA.resolve(ten), StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			LOG.warn("[KhoKhuon] khong ghi duoc {}", ten, e);
		}
	}

	static String trangThai() {
		return "kho khuôn: " + (kho == null ? "không có" : kho.size() + " khuôn") + ", lấy từ kho " + CO + ", phải nâng cấp " + THIEU;
	}

	/** Báo tình trạng kho vào log. Lệnh chỉ có trên máy thử: nâng cấp lại mọi khuôn để làm kho, và soát từng khuôn trong kho có đúng kết quả của game. */
	static void dangKy() {
		if (kho == null) LOG.warn("[KhoKhuon] khong co /khuon/khuon.zip: gap cong trinh lan dau se khung nhu game goc");
		else LOG.info("[KhoKhuon] {}", trangThai());
		if (!THU) return;
		CommandRegistrationCallback.EVENT.register((d, r, moi) -> d.register(Commands.literal("dq15-khuon").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_OWNERS))
			.then(Commands.literal("nap").executes(c -> chay(((Nguon) c.getSource().getServer().getStructureTemplateManager()).dqtoiuu$nguon(), false)))
			.then(Commands.literal("soat").executes(c -> chay(((Nguon) c.getSource().getServer().getStructureTemplateManager()).dqtoiuu$nguon(), true)))
			.executes(c -> {
				c.getSource().sendSuccess(() -> Component.literal(trangThai()), false);
				return 1;
			})));
	}

	private static int chay(TemplateSource nguon, boolean soat) {
		List<Identifier> ds = nguon.list().sorted().toList();
		AtomicInteger tiep = new AtomicInteger(), xong = new AtomicInteger(), lech = new AtomicInteger();
		int thieuCu = THIEU.get();
		long dau = System.nanoTime();
		int luong = 3;
		for (int i = 0; i < luong; i++) Thread.ofPlatform().daemon().priority(Thread.MIN_PRIORITY).name("dq-khuon-" + i).start(() -> {
			for (int k; (k = tiep.getAndIncrement()) < ds.size(); ) {
				KIEU.set(soat ? Kieu.KHO : Kieu.LAM);
				var a = nguon.load(ds.get(k));
				if (soat && a.isPresent()) {
					KIEU.set(Kieu.GOC);
					var b = nguon.load(ds.get(k));
					if (b.isEmpty() || !a.get().save(new CompoundTag()).equals(b.get().save(new CompoundTag()))) {
						lech.incrementAndGet();
						LOG.error("[Thu] HONG khuon {} khac ban game", ds.get(k));
					}
				}
				xong.incrementAndGet();
			}
			if (tiep.get() == ds.size() + luong) LOG.info("[Thu] TONG khuon {}: {} khuon, {} lech, {} thieu, {} giay; {}", soat ? "soat" : "nap", xong, lech, THIEU.get() - thieuCu, (System.nanoTime() - dau) / 1_000_000_000L, trangThai());
		});
		return ds.size();
	}

	/** Gắn vào StructureTemplateManager: nguồn khuôn của mod và datapack. */
	public interface Nguon {
		TemplateSource dqtoiuu$nguon();
	}
}
