package quantri;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CancellationException;
import java.util.concurrent.Executor;
import java.util.zip.GZIPOutputStream;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;

/** Ô bản đồ nền 64 x 64 mẫu: biome và độ cao tính thẳng từ bộ sinh thế giới, không nạp hay sinh chunk nào. */
final class OBanDo {
	static final int KHONG = -32768;
	private static final int N = 64, SO = N * N;
	private static final int NHO = 512, CHO_TOI_DA = 64;
	private static final int BU_CAO = 13;

	/** Những thứ của một chiều mà luồng nền cần; dựng trên luồng chính. */
	static final class Chieu {
		final String id;
		final ServerLevel w;
		final ChunkGenerator sinh;
		final RandomState rs;
		/** Hàm độ cao mặt đất ước lượng (rẻ); null nếu chiều này không có. */
		private final DensityFunction mat;
		private final LevelHeightAccessor cao;
		private final boolean tran;

		Chieu(ServerLevel w) {
			this.w = w;
			id = w.dimension().identifier().toString();
			sinh = w.getChunkSource().getGenerator();
			rs = w.getChunkSource().randomState();
			cao = LevelHeightAccessor.create(w.getMinY(), w.getHeight());
			tran = w.dimensionType().hasCeiling();
			// ở End hàm này không phải toạ độ Y (vanilla trả 0, Nullscape trả mật độ) nên phải dò cột
			mat = !tran && w.dimension() != Level.END && sinh instanceof NoiseBasedChunkGenerator n ? n.generatorSettings().value().noiseRouter().chunkSurfaceLevel() : null;
		}

		/** Độ cao chính xác của địa hình tự nhiên tại một cột (đắt); KHONG nếu là hư không hoặc chiều có trần. */
		int caoCot(int x, int z) {
			if (tran) return KHONG;
			int y = sinh.getFirstOccupiedHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, cao, rs);
			return y < cao.getMinY() ? KHONG : y;
		}

		/** Độ cao dùng để tô bản đồ; x, z nên chia hết 16 (rẻ hơn khoảng 4 lần). */
		int caoMau(int x, int z) {
			// hàm này là mặt đất "sơ bộ", thấp hơn thật (đo trên hạt giống của server: trung vị 13-14 khối); không bù thì đồng bằng bị tô thành nước
			return mat != null ? Math.round(rs.sampleBlockValueUncached(mat, x, 0, z)) + BU_CAO : caoCot(x, z);
		}

		/** Y để hỏi biome: mặt đất hoặc mặt biển (lấy sâu hơn sẽ ra biome hang); Nether và End lấy ở 64. */
		int yBiome(int h) {
			return tran || w.dimension() == Level.END ? 64 : Math.max(h, sinh.getSeaLevel());
		}

		/**
		 * Biome theo toạ độ khối, đúng như level.getBiome (kể cả bước làm mép gồ ghề theo seed của BiomeManager).
		 * Mỗi luồng một bản vì có bộ đệm riêng; phải lấy qua resolver của nguồn biome để giữ biome của TerraBlender.
		 */
		BiomeManager boPhanGiai() {
			return new BiomeManager(sinh.getBiomeSource().createCachingResolver(rs), BiomeManager.obfuscateSeed(w.getSeed()));
		}
	}

	static String ten(Holder<Biome> b) {
		return b.unwrapKey().map(k -> k.identifier().toString()).orElse("?");
	}

	/** Kết quả tính của một ô, chưa lọc theo vùng đã tới. */
	record Manh(List<String> pal, byte[] biome, short[] cao) {}

	private record Khoa(String chieu, int buoc, int tx, int tz) {}

	private final Map<Khoa, Manh> kho = new LinkedHashMap<>(16, 0.75f, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<Khoa, Manh> e) {
			return size() > NHO;
		}
	};
	/** Ô đang chờ tính; đầy thì bỏ yêu cầu cũ nhất (trang đã kéo đi chỗ khác). */
	private final LinkedHashMap<Khoa, Chieu> cho = new LinkedHashMap<>();
	private final Executor luong;
	private final Runnable nhuong;
	private final DaToi daToi;

	OBanDo(Executor luong, Runnable nhuong, DaToi daToi) {
		this.luong = luong;
		this.nhuong = nhuong;
		this.daToi = daToi;
	}

	/** Gọi được từ luồng HTTP bất kỳ: trả ô nếu đã có, chưa có thì xếp hàng và trả {cho:true}. */
	JsonObject xem(Chieu c, int buoc, int tx, int tz, boolean congKhai, boolean moHet) {
		if (buoc != 16 && buoc != 32 && buoc != 64) throw new IllegalArgumentException("buoc phải là 16, 32 hoặc 64");
		int toiDa = 30_000_000 / (N * buoc);
		if (Math.abs(tx) > toiDa || Math.abs(tz) > toiDa) throw new IllegalArgumentException("ô ngoài thế giới");
		byte[] toi = new byte[SO];
		boolean coToi = false;
		for (int i = 0; i < SO; i++) {
			int cx = (tx * N + i % N) * buoc >> 4, cz = (tz * N + i / N) * buoc >> 4;
			if (!(congKhai ? daToi.coCong(c.id, cx, cz) : daToi.co(c.id, cx, cz))) continue;
			toi[i] = 1;
			coToi = true;
		}
		// dấu "đã tới" của bản công khai luôn là ảnh cũ; mở cả bản đồ thì chỉ thôi xoá mẫu chưa tới
		boolean che = congKhai && !moHet;
		// ô chưa ai tới thì bản công khai không cần tính, cũng không để người lạ bắt server làm việc
		if (che && !coToi) return goi(tx, tz, buoc, new Manh(List.of(), null, null), toi, true);
		Khoa k = new Khoa(c.id, buoc, tx, tz);
		Manh m;
		synchronized (kho) {
			m = kho.get(k);
			if (m == null) {
				cho.putIfAbsent(k, c);
				if (cho.size() > CHO_TOI_DA) cho.pollFirstEntry();
			}
		}
		if (m != null) return goi(tx, tz, buoc, m, toi, che);
		luong.execute(this::motO);
		JsonObject o = new JsonObject();
		o.addProperty("cho", true);
		return o;
	}

	private void motO() {
		Map.Entry<Khoa, Chieu> e;
		synchronized (kho) {
			e = cho.pollFirstEntry();
			if (e == null || kho.containsKey(e.getKey())) return;
		}
		Khoa k = e.getKey();
		Manh m;
		try {
			m = tinh(e.getValue(), k.buoc, k.tx, k.tz, nhuong);
		} catch (CancellationException x) {
			return;
		} catch (Throwable x) {
			// nhớ ô rỗng để trang không hỏi lại mãi một ô lỗi
			Bridge.LOG.error("[BanDo] loi o {}", k, x);
			byte[] trong = new byte[SO];
			Arrays.fill(trong, (byte) 255);
			short[] cao = new short[SO];
			Arrays.fill(cao, (short) KHONG);
			m = new Manh(List.of(), trong, cao);
		}
		synchronized (kho) {
			kho.put(k, m);
		}
	}

	/** Mẫu (i, j) nằm ở khối ((tx*64+i)*buoc, (tz*64+j)*buoc), thứ tự hàng z rồi x. */
	static Manh tinh(Chieu c, int buoc, int tx, int tz, Runnable nhuong) {
		BiomeManager bo = c.boPhanGiai();
		Map<Holder<Biome>, Integer> so = new LinkedHashMap<>();
		List<String> pal = new ArrayList<>();
		byte[] biome = new byte[SO];
		short[] cao = new short[SO];
		for (int i = 0; i < SO; i++) {
			if (i % 256 == 0) nhuong.run();
			int x = (tx * N + i % N) * buoc, z = (tz * N + i / N) * buoc;
			int h = c.caoMau(x, z);
			Holder<Biome> b = bo.getBiome(x, c.yBiome(h), z);
			Integer n = so.get(b);
			if (n == null) {
				n = pal.size() < 255 ? pal.size() : 255;
				if (n < 255) pal.add(ten(b));
				so.put(b, n);
			}
			biome[i] = (byte) (int) n;
			cao[i] = (short) (h == KHONG ? KHONG : Math.clamp(h, -32767, 32767));
		}
		return new Manh(pal, biome, cao);
	}

	/** Đóng gói; bản công khai xoá mẫu chưa ai tới, kể cả tên biome của chúng, ngay tại đây. */
	private static JsonObject goi(int tx, int tz, int buoc, Manh m, byte[] toi, boolean congKhai) {
		// 20480 byte theo hợp đồng: biome 4096, độ cao 8192, đã tới 4096, phần còn lại để trống
		ByteBuffer b = ByteBuffer.allocate(SO * 5).order(ByteOrder.LITTLE_ENDIAN);
		JsonArray pal = new JsonArray();
		int[] moi = new int[256]; // số trong bảng gốc -> số mới + 1
		if (!congKhai) m.pal.forEach(pal::add);
		for (int i = 0; i < SO; i++) {
			boolean an = congKhai && toi[i] == 0;
			int so = an ? 255 : m.biome[i] & 255;
			if (congKhai && so != 255) {
				if (moi[so] == 0) {
					pal.add(m.pal.get(so));
					moi[so] = pal.size();
				}
				so = moi[so] - 1;
			}
			b.put(i, (byte) so);
			b.putShort(SO + i * 2, an ? (short) KHONG : m.cao[i]);
			b.put(SO * 3 + i, toi[i]);
		}
		JsonObject o = new JsonObject();
		JsonArray vt = new JsonArray();
		vt.add(tx);
		vt.add(tz);
		o.add("o", vt);
		o.addProperty("buoc", buoc);
		o.add("pal", pal);
		o.addProperty("b64", Base64.getEncoder().encodeToString(nen(b.array())));
		return o;
	}

	private static byte[] nen(byte[] tho) {
		var ra = new ByteArrayOutputStream();
		try (var g = new GZIPOutputStream(ra)) {
			g.write(tho);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		return ra.toByteArray();
	}
}
