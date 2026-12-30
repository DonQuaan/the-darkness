package dq2congtrinh;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import dq2nen.BaiThu2;
import dq2nen.Bat;
import dq2nen.Goi2;
import dq2nen.Khoi2;
import dq2nen.Kho2;
import dq2nen.Nhip2;
import dq2nen.Noi;
import dq2nen.SoTG;
import dq2nen.Vung;
import dq2nen.loi.Json2;
import dqchung.CongTac;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.LenhChoi;
import dqchung.Ngay;
import dqchung.TreoMay;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicLongArray;
import java.util.function.BooleanSupplier;
import java.util.function.IntUnaryOperator;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.Util;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Bài tự kiểm "the-gioi-1" (chỉ có trên máy thử): vào Miền Thắp Đêm, sinh đất mười ba vùng, đặt công trình, nhận đúng mã, sân boss, mốc bấm, boss kéo đi xa.
 * Tên phép kiểm mở đầu bằng số dòng của bảng 5A. Mỗi dòng tự chịu lỗi của mình: một dòng hỏng không làm mất các dòng sau.
 */
public final class Thu2A implements Goi2 {
	private static final String TEN_BAI = "the-gioi-1", A = "ThuTg1A", B = "ThuTg1B";
	private static final String MIEN = "thapdem:mien", BOSS = "dq2.boss";
	/** Khoá cha đứng trước khoá con: cha tắt thì con luôn đọc ra tắt. */
	private static final List<String> KHOA = List.of("mien", "nd", "nd.congtrinh", "nd.quai", "nd.boss", "so2");
	private static final List<String> SO = List.of("diachi", "ctviec", "ctviec_boss", "boss_goi");
	private static final TicketType VE = new TicketType(TicketType.NO_TIMEOUT, TicketType.FLAG_LOADING | TicketType.FLAG_SIMULATION | TicketType.FLAG_KEEP_DIMENSION_ACTIVE);
	/** Đặt khối chỉ báo cho người chơi: không rơi đồ, không đẩy khối bên cạnh cập nhật. */
	private static final int CO_DAT = Block.UPDATE_CLIENTS | Block.UPDATE_SKIP_ALL_SIDEEFFECTS;
	/** Quá chừng này giây thì các dòng còn lại bị bỏ qua (có in ra), để cả bài nằm dưới 10 phút. */
	private static final int HAN_GIAY = 510;
	/** Đang đợi dở mà quá chừng này thêm nữa thì cũng thôi: một lần đợi chunk có thể dài tới hai phút. */
	private static final int THEM_GIAY = 20;
	/**
	 * Bộ lọc bệ đang cháy. Game ghi khối ở trạng thái mặc định thành tên trơn, mà lửa trại mặc định là đang cháy, nên bệ cháy không có mục
	 * properties để so; chỉ bệ tắt mới ghi lit:"false".
	 */
	static final String BE_CHAY = ",type=minecraft:block_display,nbt=!{block_state:{properties:{lit:\"false\"}}}";
	/** Mỗi lượt chọn chỗ đặt công trình thử tối đa chừng này lần ghép, để không giữ một tick quá lâu. Mô phỏng 2.600 vùng: chưa vùng nào cần tới 240. */
	private static final int THU_GHEP = 360;
	/** Công trình mọc tự nhiên: hỏi game chừng này chỗ gần nhất, rồi nạp đất thật của mấy chỗ đầu để đi thử. */
	private static final int TU_NHIEN = 60, DI_THU = 8, TIM_O = 150;
	private static final int BO_NHO = 6400, CHUNK_CANH = 8, MOC_SAN = 12;

	@Override
	public void dangKy() {
		BaiThu2.dang(TEN_BAI, b -> new Luot(b).soan());
	}

	// ---------- Phần thuần ----------
	/** Loại ô theo hệ trục của cửa: a sang ngang, y độ cao, c đi ra ngoài (0 là hàng cuối trong hộp). Mã ô như CongMien. */
	interface O {
		int o(int a, int y, int c);
	}

	/** Hướng "nam" của khuôn sau khi quay, {dx, dz}: đi theo hướng này từ cửa là ra ngoài. */
	static int[] huongNam(int quay) {
		return switch (Math.floorMod(quay, 4)) {
			case 1 -> new int[] {-1, 0};
			case 2 -> new int[] {0, -1};
			case 3 -> new int[] {1, 0};
			default -> new int[] {0, 1};
		};
	}

	/** Kiểu đất từ các độ cao đo được và số điểm có nước. */
	static String loaiDat(int[] cao, int nuoc) {
		if (nuoc > 0) return nuoc < cao.length ? "bo nuoc" : "nuoc";
		int d = chenh(cao);
		return d <= 3 ? "phang" : d >= 8 ? "doc" : "thoai";
	}

	static int chenh(int[] cao) {
		return cao.length == 0 ? 0 : Arrays.stream(cao).max().getAsInt() - Arrays.stream(cao).min().getAsInt();
	}

	/** Chín cột ngay ngoài cửa: {số cột bị đất vùi ngang người, số cột hở chân từ hai khối}. */
	static int[] vuiHo(O o, int y) {
		int vui = 0, ho = 0;
		for (int a = -1; a <= 1; a++) for (int c = 1; c <= 3; c++) {
			if (o.o(a, y, c) == CongMien.SAN || o.o(a, y + 1, c) == CongMien.SAN) vui++;
			else if (trong(o.o(a, y - 1, c)) && trong(o.o(a, y - 2, c))) ho++;
		}
		return new int[] {vui, ho};
	}

	private static boolean trong(int loai) {
		return loai == CongMien.TRONG;
	}

	private static boolean lot(int loai) {
		return loai == CongMien.TRONG || loai == CongMien.NUOC;
	}

	private static boolean dung(O o, int a, int y, int c) {
		if (!lot(o.o(a, y, c)) || !lot(o.o(a, y + 1, c))) return false;
		int duoi = o.o(a, y - 1, c);
		return o.o(a, y, c) == CongMien.NUOC || duoi == CongMien.SAN || duoi == CongMien.LA;
	}

	static final int NGANG = 8, NGOAI = 6, SAU_CUA = 2, CAO = 10;

	/** Đi bộ (nhảy lên 1, rơi xuống tối đa 3, bơi được) từ một chỗ cách cửa NGOAI khối tới chỗ sau cửa SAU_CUA khối, gần độ cao y của cửa. */
	static boolean diVao(O o, int y) {
		Deque<int[]> hang = new ArrayDeque<>();
		Set<List<Integer>> da = new LinkedHashSet<>();
		for (int a = -NGANG; a <= NGANG; a++) for (int cao = y - CAO; cao <= y + CAO; cao++) if (dung(o, a, cao, NGOAI)) them(hang, da, a, cao, NGOAI);
		return loang(o, y, hang, da, x -> x[2] == -SAU_CUA && Math.abs(x[1] - y) <= 3);
	}

	/** Chiều ngược lại, cùng luật đi: từ ngay ô cửa ra tới chỗ cách cửa NGOAI khối. Nhảy xuống hố mà vào thì phép này mới lộ ra là không leo lên được. */
	static boolean diRa(O o, int y) {
		Deque<int[]> hang = new ArrayDeque<>();
		Set<List<Integer>> da = new LinkedHashSet<>();
		for (int a = -1; a <= 1; a++) for (int cao = y - 1; cao <= y + 1; cao++) if (dung(o, a, cao, 0)) them(hang, da, a, cao, 0);
		return loang(o, y, hang, da, x -> x[2] == NGOAI);
	}

	/**
	 * Đất gốc trước cửa có lối thẳng để đi cả hai chiều không: từ ngưỡng cửa ở độ cao y ra tới NGOAI, mỗi bước lên xuống tối đa 1;
	 * ngay ô đầu ngoài cửa thì không được cao hơn ngưỡng, vì cửa chỉ cao hai khối, đứng trong đó không nhảy lên được.
	 * mat là độ cao đặt chân trên mặt cột cách cửa c ô; mặt nước thì chân người bơi thấp hơn một khối.
	 */
	static boolean coLoi(O o, IntUnaryOperator mat, int y) {
		int truoc = y;
		for (int c = 1; c <= NGOAI; c++) {
			int h = mat.applyAsInt(c);
			if (o.o(0, h - 1, c) == CongMien.NUOC) h--;
			if (h - truoc > (c == 1 ? 0 : 1) || truoc - h > 1 || !dung(o, 0, h, c) || !lot(o.o(0, h + 2, c))) return false;
			truoc = h;
		}
		return true;
	}

	private static boolean loang(O o, int y, Deque<int[]> hang, Set<List<Integer>> da, Predicate<int[]> toi) {
		while (!hang.isEmpty()) {
			int[] x = hang.poll();
			if (toi.test(x)) return true;
			for (int[] h : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
				int a = x[0] + h[0], c = x[2] + h[1];
				if (Math.abs(a) > NGANG || c > NGOAI || c < -SAU_CUA) continue;
				if (lot(o.o(x[0], x[1] + 2, x[2])) && dung(o, a, x[1] + 1, c)) them(hang, da, a, x[1] + 1, c);
				if (!lot(o.o(a, x[1] + 1, c))) continue;
				for (int sau = 0; sau <= 3 && lot(o.o(a, x[1] - sau, c)); sau++) if (dung(o, a, x[1] - sau, c)) {
					them(hang, da, a, x[1] - sau, c);
					break;
				}
			}
			for (int dy : new int[] {1, -1}) if (o.o(x[0], x[1], x[2]) == CongMien.NUOC && Math.abs(x[1] + dy - y) <= CAO && dung(o, x[0], x[1] + dy, x[2])) them(hang, da, x[0], x[1] + dy, x[2]);
		}
		return false;
	}

	private static void them(Deque<int[]> hang, Set<List<Integer>> da, int a, int y, int c) {
		if (da.add(List.of(a, y, c))) hang.add(new int[] {a, y, c});
	}

	private static final Pattern TOA_DO = Pattern.compile("\\[(-?\\d+), ~, (-?\\d+)]");

	/** Toạ độ {x, z} trong câu trả lời của lệnh locate; null khi không có. */
	static int @Nullable [] docToaDo(String chu) {
		Matcher m = TOA_DO.matcher(chu);
		return m.find() ? new int[] {Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2))} : null;
	}

	/** Khuôn có cửa nằm đúng mép nam, để đo được chỗ bước vào. */
	static boolean cuaNam(JsonObject o) {
		return o.has("moc") && o.getAsJsonObject("moc").get("cua") instanceof JsonArray a && !a.isEmpty()
			&& a.get(0).getAsJsonArray().get(2).getAsInt() == o.getAsJsonArray("kich_thuoc").get(2).getAsInt() - 1;
	}

	// ---------- Trong game ----------
	/** Một dòng của bảng (hoặc một lượt của dòng ấy): hỏng giữa chừng thì chỉ bỏ các bước còn lại của chính nó. */
	private static final class Dong {
		final String so;
		boolean bo;

		Dong(String so) {
			this.so = so;
		}
	}

	private record DatVe(ServerLevel w, ChunkPos c, int r) {}

	/** Đo nạp 64 chunk của một vùng, mỗi lượt xin một hàng 8 chunk. */
	private static final class Nap {
		final String ma;
		@Nullable BlockPos tam;
		ChunkPos goc = new ChunkPos(0, 0);
		final long[] xin = new long[CHUNK_CANH * CHUNK_CANH];
		final AtomicLongArray xong = new AtomicLongArray(CHUNK_CANH * CHUNK_CANH);
		int hang;
		long dau, truoc, nhipMax;

		Nap(String ma) {
			this.ma = ma;
		}
	}

	/** Một công trình đã đặt, kèm mọi thứ cũ của chỗ ấy để trả lại. */
	private static final class Dat {
		final String ma;
		final StructureStart st;
		final BoundingBox hop;
		final int quay;
		final BlockState[] cu;
		final Map<ChunkPos, Map<Structure, LongSet>> thamChieu = new HashMap<>();
		final Map<ChunkPos, Map<Structure, StructureStart>> batDau = new HashMap<>();
		int tra;

		Dat(String ma, StructureStart st, BoundingBox hop, int quay) {
			this.ma = ma;
			this.st = st;
			this.hop = hop;
			this.quay = quay;
			cu = new BlockState[hop.getXSpan() * hop.getYSpan() * hop.getZSpan()];
		}

		BlockPos o(int i) {
			int n = hop.getXSpan(), m = hop.getZSpan();
			return new BlockPos(hop.minX() + i % n, hop.minY() + i / (n * m), hop.minZ() + i / n % m);
		}

		String khoa() {
			return ChiMuc.khoa(MIEN, hop.minX(), hop.minY(), hop.minZ());
		}
	}

	/** Người giả không nằm trong danh sách người chơi, chỉ để đọc câu chữ gửi cho mình. */
	private static final class Nghe extends FakePlayer {
		final List<String> tin = new ArrayList<>();

		Nghe(ServerLevel w) {
			super(w, new GameProfile(UUID.randomUUID(), "ThuTg1Nghe"));
		}

		@Override
		public void sendSystemMessage(Component m, boolean tren) {
			tin.add(m.getString());
		}

		@Override
		public boolean isInvulnerableTo(ServerLevel w, DamageSource s) {
			return false;
		}
	}

	/** Một lần chạy bài; mọi trạng thái nằm ở đây nên không có gì sót lại trong biến tĩnh. */
	private static final class Luot {
		private final BaiThu2.Bai b;
		private final MinecraftServer s;
		private final ServerLevel dat;
		private final ServerLevel mien;
		private final long luc = System.nanoTime();
		private final Map<String, Boolean> khoaCu = new LinkedHashMap<>();
		private final Map<String, JsonObject> soCu = new HashMap<>();
		private final Set<UUID> ai = new LinkedHashSet<>();
		private final Set<DatVe> ve = new LinkedHashSet<>();
		private final Map<BlockPos, BlockState> beCu = new LinkedHashMap<>(), giuongCu = new LinkedHashMap<>();
		private final List<Entity> tam = new ArrayList<>();
		private final Map<String, BlockPos> tamVung = new HashMap<>();
		private final BlockPos be;
		private final Vec3 tren;
		private final Noi.GoiBoss bossGoc = Noi.boss;
		private final Noi.OCongTrinh ngheVao, ngheRa;
		private final Path log;
		private final long logDau;
		private BlockPos goc = BlockPos.ZERO;
		private @Nullable Dat da;
		private @Nullable ChunkPos san;
		private int sanChenh = Integer.MAX_VALUE;
		/** Chỗ đặt chân hở trời trong hộp của một công trình mọc tự nhiên, để đặt sẵn làm chỗ nhớ cũ ở dòng 3. */
		private @Nullable BlockPos choCu;
		private @Nullable BoundingBox hopCu;
		private int vao, ra, tamNhin, tamMoPhong;
		private String maVao = "", khoaVao = "", bossMa = "";
		private int quayVao;
		private boolean daForce, donXong;
		private long ghiLuc = System.nanoTime();

		Luot(BaiThu2.Bai b) {
			this.b = b;
			s = b.s;
			dat = s.overworld();
			mien = s.getLevel(CongMien.MIEN);
			BlockPos sinh = dat.getRespawnData().pos();
			be = new BlockPos(sinh.getX() + 6, 200, sinh.getZ() + 6);
			tren = new Vec3(be.getX() + 0.3, be.getY() + 1, be.getZ() + 0.7);
			ngheVao = (p, ma, hop, quay, khoa) -> {
				if (!p.getScoreboardName().equals(A)) return;
				vao++;
				maVao = ma;
				khoaVao = khoa;
				quayVao = quay;
			};
			ngheRa = (p, ma, hop, quay, khoa) -> {
				if (p.getScoreboardName().equals(A)) ra++;
			};
			log = s.getServerDirectory().resolve("logs/latest.log");
			long n = 0;
			try {
				if (Files.isRegularFile(log)) n = Files.size(log);
			} catch (IOException e) {
				ghi("khong do duoc co cua tep log: " + e);
			}
			logDau = n;
		}

		// ----- khung bước -----
		private void ghi(String chu) {
			ghiLuc = System.nanoTime();
			Khoi2.LOG.info("[Thu] ghi chu {}: {}", TEN_BAI, chu);
		}

		/** Im quá 30 giây thì bộ chạy máy thử tưởng bài đã xong, nên lúc đợi lâu cứ 8 giây in một dòng. */
		private void nhac(String chu) {
			if (System.nanoTime() - ghiLuc > 8_000_000_000L) ghi(chu);
		}

		private void boQua(String so, String ly) {
			Khoi2.LOG.info("[Thu] BO QUA {}: {}", so, ly);
		}

		private void kiem(Dong d, String y, boolean dung, Object thay) {
			ghiLuc = System.nanoTime();
			b.kiem(d.so + " " + y, dung, thay);
		}

		private long giay() {
			return (System.nanoTime() - luc) / 1_000_000_000L;
		}

		private void loi(Dong d, String y, Throwable e) {
			d.bo = true;
			Khoi2.LOG.error("[2.0] bai thu {}, dong {}", TEN_BAI, d.so, e);
			kiem(d, y + " nem loi", false, e);
		}

		private void lam(Dong d, BaiThu2.Viec v) {
			b.lam(() -> {
				if (d.bo) return;
				if (giay() > HAN_GIAY) {
					d.bo = true;
					boQua(d.so, "da chay " + giay() + " giay, de danh thoi gian don dep");
					return;
				}
				try {
					v.chay();
				} catch (Exception | LinkageError e) {
					loi(d, "mot buoc", e);
				}
			});
		}

		/** Đợi tới khi đúng; quá hạn thì ghi một phép hỏng và bỏ các bước còn lại của dòng này, bài vẫn chạy tiếp. */
		private void doi(Dong d, String y, int han, BooleanSupplier x) {
			int[] n = {0};
			b.doi(d.so + " " + y, han + 20, () -> {
				if (d.bo) return true;
				try {
					if (x.getAsBoolean()) return true;
				} catch (RuntimeException | LinkageError e) {
					loi(d, "luc doi " + y, e);
					return true;
				}
				if (giay() > HAN_GIAY + THEM_GIAY) {
					boQua(d.so, "da chay " + giay() + " giay ma con dang doi " + y + " (" + n[0] + " tick), de danh thoi gian don dep");
					return d.bo = true;
				}
				if (++n[0] >= han) {
					kiem(d, "doi " + y, false, "qua " + han + " tick");
					return d.bo = true;
				}
				nhac(d.so + " con doi " + y + ", " + n[0] + " tick");
				return false;
			});
		}

		private void nghi(Dong d, int tick) {
			int[] n = {0};
			b.doi(d.so + " nghi", tick + 5, () -> d.bo || ++n[0] >= tick);
		}

		/** Bước dọn: chạy cả khi dòng đã hỏng. */
		private void luon(BaiThu2.Viec v) {
			b.lam(() -> thu(v));
		}

		private void thu(BaiThu2.Viec v) {
			try {
				v.chay();
			} catch (Exception | LinkageError e) {
				Khoi2.LOG.error("[2.0] bai thu {} don loi", TEN_BAI, e);
			}
		}

		/** Chạy lệnh từ máy chủ, trả con số của lệnh; lệnh hỏng thì -1. */
		private int lenh(String l, @Nullable StringBuilder chu) {
			int[] so = {-1};
			CommandSourceStack n = s.createCommandSourceStack();
			n = chu == null ? n.withSuppressedOutput() : n.withSource(new CommandSource() {
				@Override public void sendSystemMessage(Component m) { chu.append(m.getString()).append('\n'); }

				@Override public boolean acceptsSuccess() { return true; }

				@Override public boolean acceptsFailure() { return true; }

				@Override public boolean shouldInformAdmins() { return false; }
			});
			s.getCommands().performPrefixedCommand(n.withCallback((duoc, x) -> so[0] = duoc ? x : -1), l);
			return so[0];
		}

		private static Object tinh(Class<?> lop, String ten) {
			try {
				Field f = lop.getDeclaredField(ten);
				f.setAccessible(true);
				return f.get(null);
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
		}

		// ----- người giả -----
		private ServerPlayer nguoi(String ten) {
			ServerPlayer p = b.nguoi(ten);
			if (p == null) throw new IllegalStateException("khong thay nguoi gia " + ten);
			return p;
		}

		private void goi(Dong d, String ten, Supplier<ServerLevel> w, Supplier<Vec3> cho) {
			lam(d, () -> {
				Vec3 v = cho.get();
				b.lenh(String.format(Locale.ROOT, "player %s spawn at %.3f %.3f %.3f facing 0 0 in %s in survival", ten, v.x, v.y, v.z, w.get().dimension().identifier()));
			});
			doi(d, "nguoi gia " + ten + " vao", 400, () -> b.nguoi(ten) != null);
			lam(d, () -> khoe(nguoi(ten)));
		}

		/** Đứng dậy, đầy máu, gần như không ăn đòn, tính là đang chơi. */
		private void khoe(ServerPlayer p) {
			ai.add(p.getUUID());
			TreoMay.ep(p.getUUID(), false);
			if (Guc.dangGuc(p)) Guc.ep(p, false);
			p.setGameMode(GameType.SURVIVAL);
			p.setHealth(p.getMaxHealth());
			for (var h : List.of(MobEffects.RESISTANCE, MobEffects.FIRE_RESISTANCE, MobEffects.WATER_BREATHING)) p.addEffect(new MobEffectInstance(h, 20 * 1200, 4, false, false));
		}

		private void dua(ServerPlayer p, ServerLevel w, Vec3 v, float yaw, float pitch) {
			p.teleportTo(w, v.x, v.y, v.z, Set.of(), yaw, pitch, true);
			p.setDeltaMovement(Vec3.ZERO);
			p.resetFallDistance();
		}

		private void veBe(ServerPlayer p) {
			dua(p, dat, tren, 37.5f, 12.25f);
		}

		private static void quenHoSo(ServerPlayer p) {
			((AttachmentTarget) p).removeAttached((AttachmentType<?>) tinh(HoSo.class, "LOAI"));
			p.getInventory().clearContent();
		}

		private static boolean dangDi(ServerPlayer p) {
			return ((Map<?, ?>) tinh(CongMien.class, "DANG")).containsKey(p.getUUID());
		}

		private boolean oMien(String ten) {
			ServerPlayer p = b.nguoi(ten);
			return p != null && p.level() == mien;
		}

		private boolean oDat(String ten) {
			ServerPlayer p = b.nguoi(ten);
			return p != null && p.level() == dat;
		}

		private static String cho(Entity e) {
			return String.format(Locale.ROOT, "%s %.2f %.2f %.2f", e.level().dimension().identifier(), e.getX(), e.getY(), e.getZ());
		}

		// ----- vé chunk, khối, công trình -----
		private CompletableFuture<?> datVe(ServerLevel w, ChunkPos c, int r) {
			DatVe v = new DatVe(w, c, r);
			if (!ve.add(v)) return CompletableFuture.completedFuture(null);
			return w.getChunkSource().addTicketAndLoadWithRadius(VE, c, r);
		}

		private void thoiVe(ServerLevel w, ChunkPos c, int r) {
			if (ve.remove(new DatVe(w, c, r))) w.getChunkSource().removeTicketWithRadius(VE, c, r);
		}

		private boolean daNap(ChunkPos c, int r) {
			return ChunkPos.rangeClosed(c, r).allMatch(x -> mien.getChunkSource().getChunkNow(x.x(), x.z()) != null);
		}

		private static void datKhoi(ServerLevel w, Map<BlockPos, BlockState> cu, BlockPos o, BlockState moi) {
			cu.putIfAbsent(o, w.getBlockState(o));
			w.setBlock(o, moi, CO_DAT);
		}

		private static void traKhoi(ServerLevel w, Map<BlockPos, BlockState> cu) {
			cu.forEach((o, st) -> w.setBlock(o, st, CO_DAT));
			cu.clear();
		}

		private Holder.Reference<Structure> loai(String ma) {
			return mien.registryAccess().lookupOrThrow(Registries.STRUCTURE).get(Identifier.fromNamespaceAndPath("thapdem", ma))
				.orElseThrow(() -> new IllegalStateException("sinh the gioi khong co cong trinh " + ma));
		}

		/** Đúng cách lệnh place tính một công trình; đổi hat thì khuôn quay hướng khác. */
		private StructureStart sinh(String ma, ChunkPos c, long hat) {
			var h = loai(ma);
			var nguon = mien.getChunkSource();
			var gen = nguon.getGenerator();
			return h.value().generate(h, mien.dimension(), s.createCommandSourceStack().holderGetters(), gen, gen.getBiomeSource(), nguon.randomState().createClimateSampler(SamplerContext.EMPTY_UNCACHED),
				nguon.randomState(), mien.getStructureTemplateManager(), hat, c, mien, x -> true);
		}

		private static BoundingBox hop(StructureStart st) {
			return BoundingBox.encapsulatingBoxes(st.getPieces().stream().map(StructurePiece::getBoundingBox).toList()).orElseThrow();
		}

		private static List<ChunkPos> cacChunk(BoundingBox h) {
			return h.intersectingChunks().toList();
		}

		private boolean dungDuoc(StructureStart st) {
			return st != null && !st.getPieces().isEmpty() && cacChunk(hop(st)).stream().allMatch(c -> mien.getChunkSource().getChunkNow(c.x(), c.z()) != null);
		}

		/** Chụp lại đất cũ trước khi đặt. */
		private Dat chup(String ma, StructureStart st) {
			Dat x = new Dat(ma, st, hop(st), ChiMuc.quay(st.getPieces().getFirst().getRotation()));
			for (int i = 0; i < x.cu.length; i++) x.cu[i] = mien.getBlockState(x.o(i));
			for (ChunkPos c : cacChunk(x.hop)) {
				LevelChunk k = mien.getChunk(c.x(), c.z());
				Map<Structure, LongSet> tc = new HashMap<>();
				k.getAllReferences().forEach((l, ds) -> tc.put(l, new LongOpenHashSet(ds)));
				x.thamChieu.put(c, tc);
				x.batDau.put(c, new HashMap<>(k.getAllStarts()));
			}
			x.batDau.computeIfAbsent(st.getChunkPos(), c -> new HashMap<>(mien.getChunk(c.x(), c.z()).getAllStarts()));
			return da = x;
		}

		/** Đặt như lúc sinh thế giới: có khối và có tên trong sổ công trình của chunk (lệnh place không ghi sổ này). */
		private void datXuong(Dat x) {
			var gen = mien.getChunkSource().getGenerator();
			for (ChunkPos c : cacChunk(x.hop)) {
				x.st.placeInChunk(mien, mien.structureManager(), gen, mien.getRandom(),
					new BoundingBox(c.getMinBlockX(), mien.getMinY(), c.getMinBlockZ(), c.getMaxBlockX(), mien.getMaxY() + 1, c.getMaxBlockZ()), c);
				LevelChunk k = mien.getChunk(c.x(), c.z());
				k.setAllReferences(new HashMap<>());
				k.addReferenceForStructure(x.st.getStructure(), x.st.getChunkPos().pack());
			}
			ChunkPos c = x.st.getChunkPos();
			mien.getChunk(c.x(), c.z()).setStartForStructure(x.st.getStructure(), x.st);
		}

		/** Trả đất cũ, mỗi lần tối đa n khối; true là xong hẳn. */
		private boolean tra(int n) {
			Dat x = da;
			if (x == null) return true;
			if (x.tra == 0) {
				x.thamChieu.forEach((c, m) -> mien.getChunk(c.x(), c.z()).setAllReferences(m));
				x.batDau.forEach((c, m) -> mien.getChunk(c.x(), c.z()).setAllStarts(m));
			}
			int het = (int) Math.min(x.cu.length, (long) x.tra + n);
			for (; x.tra < het; x.tra++) if (x.cu[x.tra] != null) {
				BlockPos o = x.o(x.tra);
				if (mien.getBlockState(o) != x.cu[x.tra]) mien.setBlock(o, x.cu[x.tra], CO_DAT);
			}
			if (x.tra < x.cu.length) return false;
			for (Entity e : mien.getEntities((Entity) null, AABB.of(x.hop).inflate(8), e -> !(e instanceof Player))) e.discard();
			SoTG.so("ctviec").remove(x.khoa());
			da = null;
			return true;
		}

		private void traDat() {
			b.doi("tra lai dat", 400, () -> {
				try {
					return tra(20_000);
				} catch (RuntimeException e) {
					Khoi2.LOG.error("[2.0] bai thu {} khong tra duoc dat", TEN_BAI, e);
					da = null;
					return true;
				}
			});
		}

		private KieuViec.Cho cho(Dat x) {
			return new KieuViec.Cho(mien, x.khoa(), x.ma, Kho2.mot("congtrinh", x.ma), x.hop, x.quay);
		}

		private static Vec3 giua(KieuViec.Cho c) {
			return ViecBoss.giuaSan(c.moc("be"), ViecCT.tam(c), (x, z, y) -> ViecCT.san(c.w(), c.hop(), x, z, y));
		}

		/** Chỗ đứng trên mặt đất ở cột (x, z), chunk phải nạp rồi. */
		private Vec3 mat(int x, int z) {
			return new Vec3(x + 0.5, mien.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z), z + 0.5);
		}

		private List<Entity> moc(BoundingBox h) {
			return mien.getEntities((Entity) null, AABB.of(h).inflate(4), e -> e.entityTags().contains(ViecCT.THE));
		}

		private static String oChon(BoundingBox h) {
			return "tag=" + ViecCT.THE + ",x=" + (h.minX() - 4) + ",y=" + (h.minY() - 4) + ",z=" + (h.minZ() - 4) + ",dx=" + (h.getXSpan() + 8) + ",dy=" + (h.getYSpan() + 8) + ",dz=" + (h.getZSpan() + 8);
		}

		/** Đếm bằng đúng lệnh trong bảng, giới hạn trong hộp. */
		private int demMoc(BoundingBox h, String them) {
			return Math.max(0, lenh("execute in " + MIEN + " if entity @e[" + oChon(h) + them + "]", null));
		}

		private static boolean coPhien(String khoa) {
			return ((Map<?, ?>) tinh(ViecCT.class, "PHIEN")).containsKey(khoa);
		}

		private int conNgay(String khoa) {
			return ViecCT.conNgay(SoTG.so("ctviec"), khoa, Ngay.homNay(s));
		}

		// ----- bài -----
		void soan() {
			for (String k : KHOA) { // bật cha rồi mới đọc được trạng thái thật của con
				khoaCu.put(k, Bat.co(k));
				CongTac.dat(k, true);
			}
			for (String m : SO) soCu.put(m, SoTG.so(m).deepCopy());
			b.don(() -> {
				donMot();
				donHai();
			});
			if (mien == null) {
				b.kiem("5A-1 co chieu " + MIEN, false, "may chu chua dung duoc chieu nay");
				return;
			}
			Noi.VAO_CONG_TRINH.add(ngheVao);
			Noi.RA_CONG_TRINH.add(ngheRa);
			Noi.boss = new Noi.GoiBoss() {
				@Override
				public boolean goi(String ma, ServerLevel w, Vec3 o, double heMau, double heSt, @Nullable UUID raid, Noi.KhiXong khi) {
					boolean duoc = bossGoc.goi(ma, w, o, heMau, heSt, raid, khi);
					if (duoc) bossMa = ma;
					return duoc;
				}

				@Override
				public void tan(UUID raid) {
					bossGoc.tan(raid);
				}
			};
			var bien = mien.getWorldBorder();
			int r = (int) Math.clamp(Math.min(bien.getMaxX(), bien.getMaxZ()) - 8000, 0, 20_000);
			var rnd = ThreadLocalRandom.current();
			goc = new BlockPos(rnd.nextInt(-r, r + 1), 72, rnd.nextInt(-r, r + 1));
			ghi("hat giong " + mien.getSeed() + ", tim dat moi quanh x " + goc.getX() + " z " + goc.getZ());
			dong1();
			for (int i = 0; i < Vung.TAT.size(); i++) dong2va7(Vung.TAT.get(i), new String[] {"phang", "doc", "bo nuoc"}[i % 3]);
			dong7TuNhien();
			dongBe();
			dong3();
			dong4();
			dong5();
			dong6();
			dong8();
			dong9();
			dong10toi12();
			dongLog();
			// đường thường: đóng phiên và trận trước, đợi các hệ tự khép rồi mới trả công tắc
			luon(this::donMot);
			b.nghi(40);
			luon(this::donHai);
		}

		/** Dòng 1: thứ tự sinh cây và quặng của mọi mod xếp được, và 121 chunk sinh xong thật. */
		private void dong1() {
			Dong d = new Dong("5A-1");
			long[] t = {0};
			lam(d, () -> {
				for (ServerLevel w : s.getAllLevels()) {
					String loi = "";
					long a = System.nanoTime();
					try {
						w.getChunkSource().getGenerator().validate();
					} catch (RuntimeException e) {
						loi = e.toString();
					}
					kiem(d, "thu tu sinh cay va quang xep duoc o " + w.dimension().identifier(), loi.isEmpty(), loi.isEmpty() ? (System.nanoTime() - a) / 1_000_000 + " ms" : loi);
				}
				daForce = true;
				t[0] = System.nanoTime();
				int n = lenh("execute in " + MIEN + " run forceload add 0 0 160 160", null);
				kiem(d, "forceload nhan 121 chunk", n == 121, n);
			});
			doi(d, "121 chunk sinh xong", 2400, () -> ChunkPos.rangeClosed(new ChunkPos(0, 0), new ChunkPos(10, 10)).allMatch(c -> mien.getChunkSource().getChunkNow(c.x(), c.z()) != null));
			lam(d, () -> kiem(d, "121 chunk sinh xong", true, (System.nanoTime() - t[0]) / 1_000_000 + " ms"));
			luon(this::thoiForce);
		}

		private void thoiForce() {
			if (daForce) lenh("execute in " + MIEN + " run forceload remove 0 0 160 160", null);
			daForce = false;
		}

		/** Dòng 2 và 7 của một vùng: nạp 64 chunk có đo, rồi đặt một công trình của vùng ấy lên kiểu đất muốn có. */
		private void dong2va7(String vung, String kieuDat) {
			Dong d = new Dong("5A-2"), e = new Dong("5A-7");
			Nap v = new Nap(vung);
			lam(d, () -> {
				long a = System.nanoTime();
				var o = mien.findClosestBiome3d(h -> h.unwrapKey().map(k -> k.identifier().toString().equals("thapdem:" + vung)).orElse(false), goc, BO_NHO, 64, 64);
				if (o == null) {
					kiem(d, vung + ": co vung trong " + BO_NHO + " khoi", false, "tim " + (System.nanoTime() - a) / 1_000_000 + " ms");
					d.bo = true;
					return;
				}
				v.tam = o.getFirst();
				tamVung.put(vung, v.tam);
				ChunkPos c = ChunkPos.containing(v.tam);
				v.goc = new ChunkPos(c.x() - CHUNK_CANH / 2, c.z() - CHUNK_CANH / 2);
				ghi(vung + " o x " + v.tam.getX() + " z " + v.tam.getZ() + ", tim quan xa " + (System.nanoTime() - a) / 1_000_000 + " ms");
				v.dau = v.truoc = System.nanoTime();
			});
			doi(d, "nap 64 chunk " + vung, 2400, () -> nap(v));
			lam(d, () -> {
				long tong = 0, dai = 0;
				for (int i = 0; i < v.xin.length; i++) {
					tong = Math.max(tong, v.xong.get(i) - v.dau);
					dai = Math.max(dai, v.xong.get(i) - v.xin[i]);
				}
				String thay = String.format(Locale.ROOT, "trung binh %.1f ms mot chunk, lau nhat %.0f ms tu luc xin, nhip server dai nhat %.0f ms", tong / 64e6, dai / 1e6, v.nhipMax / 1e6);
				// chỗ tìm được nằm ngay mép vùng, nên đếm trên cả mảnh đất chứ không hỏi một điểm
				long n = cacO(v).stream().filter(c -> Vung.cua(mien, c.getMiddleBlockPosition(mien.getHeight(Heightmap.Types.WORLD_SURFACE, c.getMiddleBlockX(), c.getMiddleBlockZ()))).equals(vung)).count();
				kiem(d, vung + ": 64 chunk nap xong, dung vung", n > 0, thay + ", " + n + " chunk thuoc vung nay");
			});
			lam(e, () -> {
				if (d.bo) {
					e.bo = true;
					boQua("5A-7", vung + " khong nap duoc dat de dat cong trinh");
					return;
				}
				datBangLenh(e, v, kieuDat);
			});
			traDat();
			luon(() -> cacO(v).forEach(c -> thoiVe(mien, c, 0)));
		}

		private static List<ChunkPos> cacO(Nap v) {
			return ChunkPos.rangeClosed(v.goc, new ChunkPos(v.goc.x() + CHUNK_CANH - 1, v.goc.z() + CHUNK_CANH - 1)).toList();
		}

		private boolean nap(Nap v) {
			long nay = System.nanoTime();
			v.nhipMax = Math.max(v.nhipMax, nay - v.truoc);
			v.truoc = nay;
			for (int i = 0; i < v.hang * CHUNK_CANH; i++) if (v.xong.get(i) == 0) return false;
			if (v.hang == CHUNK_CANH) return cacO(v).stream().allMatch(c -> mien.getChunkSource().getChunkNow(c.x(), c.z()) != null);
			for (int x = 0; x < CHUNK_CANH; x++) {
				int i = v.hang * CHUNK_CANH + x;
				v.xin[i] = System.nanoTime();
				datVe(mien, new ChunkPos(v.goc.x() + x, v.goc.z() + v.hang), 0).whenComplete((k, loi) -> v.xong.set(i, System.nanoTime()));
			}
			v.hang++;
			return false;
		}

		private void datBangLenh(Dong d, Nap v, String kieuDat) {
			record Cho(ChunkPos c, String loai, int chenh) {}
			List<Cho> ds = new ArrayList<>();
			for (int x = 1; x < CHUNK_CANH - 1; x++) for (int z = 1; z < CHUNK_CANH - 1; z++) {
				ChunkPos c = new ChunkPos(v.goc.x() + x, v.goc.z() + z);
				int[] cao = new int[25];
				int nuoc = 0;
				for (int i = 0; i < 25; i++) {
					int ox = c.getMiddleBlockX() + (i % 5 - 2) * 9, oz = c.getMiddleBlockZ() + (i / 5 - 2) * 9;
					if (mien.getChunkSource().getChunkNow(ox >> 4, oz >> 4) == null) continue;
					cao[i] = mien.getHeight(Heightmap.Types.WORLD_SURFACE, ox, oz);
					if (!mien.getFluidState(new BlockPos(ox, cao[i] - 1, oz)).isEmpty()) nuoc++;
				}
				ds.add(new Cho(c, loaiDat(cao, nuoc), chenh(cao)));
				if (nuoc == 0 && x > 1 && z > 1 && x < CHUNK_CANH - 2 && z < CHUNK_CANH - 2 && chenh(cao) < sanChenh) {
					sanChenh = chenh(cao);
					san = c;
				}
			}
			var tatCa = Kho2.tatCa("congtrinh");
			List<String> cac = DiaChi.theoVung(tatCa).getOrDefault(v.ma, List.of()).stream().filter(m -> cuaNam(tatCa.get(m))).toList();
			int doc = 0, vach = 0, thieu = 0;
			for (boolean dungKieu : new boolean[] {true, false}) {
				int thu = 0;
				for (String ma : cac) for (Cho o : ds) {
					if (o.loai.equals(kieuDat) != dungKieu || thu >= THU_GHEP) continue;
					thu++;
					StructureStart st = sinh(ma, o.c, mien.getSeed());
					if (!dungDuoc(st)) continue;
					if (!duChunk(st)) {
						thieu++;
						continue;
					}
					// lệnh place không hỏi StructureSet nên bài tự bỏ chỗ mà game sẽ không cho mọc
					if (!DiaHinh.hop(loai(ma), st, mien.getChunkSource().getGenerator(), mien, mien.getChunkSource().randomState())) {
						doc++;
						continue;
					}
					if (!coLoiCua(ma, st)) {
						vach++;
						continue;
					}
					Dat x = chup(ma, st);
					int kq = lenh("execute in " + MIEN + " run place structure thapdem:" + ma + " " + o.c.getMinBlockX() + " 64 " + o.c.getMinBlockZ(), null);
					int doi = 0;
					for (int i = 0; i < x.cu.length; i++) if (mien.getBlockState(x.o(i)) != x.cu[i]) doi++;
					kiem(d, v.ma + ": dat duoc " + ma, kq > 0 && doi > 0, "lenh tra " + kq + ", dat " + o.loai + " (muon " + kieuDat + "), chenh " + o.chenh + " khoi, dat truoc cua lech " + lechCua(ma, st) + ", da bo " + doc + " cho qua doc, "
						+ vach + " cho khong co loi thang, " + thieu + " cho sat mep dat da nap, doi " + doi + " tren " + x.cu.length + " khoi");
					doCua(d, v.ma, x);
					return;
				}
			}
			kiem(d, v.ma + ": tim duoc cho dat cong trinh", false, ds.size() + " cho da xet, bo " + doc + " vi qua doc, " + vach + " vi khong co loi thang, " + thieu + " vi sat mep dat da nap");
		}

		private int lechCua(String ma, StructureStart st) {
			var nguon = mien.getChunkSource();
			return DiaHinh.lech(DiaHinh.cua(Kho2.mot("congtrinh", ma), hop(st), ChiMuc.quay(st.getPieces().getFirst().getRotation())), nguon.getGenerator(), mien, nguon.randomState());
		}

		/** Lệnh place đòi mọi chunk trong hộp đã nới của StructureStart (khuôn được đắp đất nới 12 khối mỗi phía) phải nạp rồi, thiếu một là không đặt; phép đi thử cũng cần đất quanh cửa. */
		private boolean duChunk(StructureStart st) {
			return Stream.of(st.getBoundingBox(), hop(st).inflatedBy(NGANG + 1)).flatMap(BoundingBox::intersectingChunks).allMatch(c -> mien.getChunkSource().getChunkNow(c.x(), c.z()) != null);
		}

		/**
		 * Lệnh place không đắp đất, còn DiaHinh.hop chỉ đo một cột, nên hỏng ở đây không nói được là khuôn sai hay đất xấu. Bài lấy chỗ mà đất gốc
		 * có sẵn lối thẳng tới cửa: đi vào, đi ra còn hỏng thì chắc là do khuôn. Đất xấu lọt qua hop thì đo ở dòng công trình mọc tự nhiên.
		 */
		private boolean coLoiCua(String ma, StructureStart st) {
			DiaHinh.Cua c = DiaHinh.cua(Kho2.mot("congtrinh", ma), hop(st), ChiMuc.quay(st.getPieces().getFirst().getRotation()));
			return coLoi(quanhCua(new BlockPos(c.x(), c.y(), c.z()), new int[] {c.dx(), c.dz()}),
				k -> mien.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, c.x() + c.dx() * k, c.z() + c.dz() * k), c.y());
		}

		private void doCua(Dong d, String vung, Dat x) {
			BlockPos c0 = BlockPos.containing(cho(x).moc("cua").getFirst());
			Loi l = doLoi(c0, huongNam(x.quay));
			String thay = "cua nam o " + c0.toShortString() + ", quay " + x.quay + ", " + l.chu;
			kiem(d, vung + ": di bo vao duoc " + x.ma, l.vao, thay);
			kiem(d, vung + ": di bo ra duoc " + x.ma, l.ra, thay);
		}

		private record Loi(boolean vao, boolean ra, String chu) {}

		/** Các ô quanh ô cửa c0 theo hệ trục của cửa, h là hướng ra ngoài. */
		private O quanhCua(BlockPos c0, int[] h) {
			return (a, y, c) -> loaiO(new BlockPos(c0.getX() + h[0] * c - h[1] * a, y, c0.getZ() + h[1] * c + h[0] * a));
		}

		/** Đi thử qua ô cửa c0, h là hướng ra ngoài. */
		private Loi doLoi(BlockPos c0, int[] h) {
			O o = quanhCua(c0, h);
			int y = c0.getY();
			for (int dy : new int[] {0, 1, -1, 2}) if (dung(o, 0, c0.getY() + dy, 0)) {
				y = c0.getY() + dy;
				break;
			}
			int[] vh = vuiHo(o, y);
			return new Loi(diVao(o, y), diRa(o, y), "bi vui " + vh[0] + " va ho chan " + vh[1] + " tren 9 cot truoc cua");
		}

		/** Một công trình tự nhiên mà game bốc được. */
		private record Moc(String ma, StructureStart st, BoundingBox hop, DiaHinh.Cua cua) {
			List<ChunkPos> dat() {
				return cacChunk(hop.inflatedBy(NGANG + 1));
			}
		}

		/**
		 * Công trình mọc tự nhiên, đúng đường game dùng lúc sinh chunk: hỏi StructureSet ở các chỗ gần nhất (chưa nạp chunk nào),
		 * rồi nạp đất thật của mấy chỗ đầu mà đi vào, đi ra.
		 */
		private void dong7TuNhien() {
			Dong d = new Dong("5A-7 tu nhien");
			List<ChunkPos> cho = new ArrayList<>();
			List<Moc> ds = new ArrayList<>();
			int[] n = new int[6]; // đã hỏi, chỗ trống, chỗ quá dốc mà vẫn mọc, không vào được, vào được mà không ra được, chunk thật không có công trình ấy
			long[] ns = {0, 0};
			List<String> hong = new ArrayList<>();
			var bo = mien.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET).listElements().filter(x -> x.key().identifier().getNamespace().equals("thapdem")).toList();
			lam(d, () -> {
				var tt = mien.getChunkSource().getGeneratorState();
				ChunkPos g = ChunkPos.containing(goc);
				for (int x = g.x() - TIM_O; x <= g.x() + TIM_O; x++) for (int z = g.z() - TIM_O; z <= g.z() + TIM_O; z++) if (bo.getFirst().value().placement().isStructureChunk(tt, x, z)) cho.add(new ChunkPos(x, z));
				cho.sort(Comparator.comparingInt(c -> Math.max(Math.abs(c.x() - g.x()), Math.abs(c.z() - g.z()))));
				if (cho.size() > TU_NHIEN) cho.subList(TU_NHIEN, cho.size()).clear();
			});
			doi(d, "hoi " + TU_NHIEN + " cho moc tu nhien", 400, () -> {
				var nguon = mien.getChunkSource();
				for (int i = 0; i < 2 && n[0] < cho.size(); i++) {
					long a = System.nanoTime();
					StructureStart st = bo.getFirst().value().tryGenerateStartInChunk(nguon.getGenerator(), s.createCommandSourceStack().holderGetters(), nguon.getGeneratorState(), cho.get(n[0]++), mien,
						mien.getStructureTemplateManager(), mien.dimension(), nguon.randomState().createClimateSampler(SamplerContext.EMPTY_UNCACHED));
					long mat = System.nanoTime() - a;
					ns[0] += mat;
					ns[1] = Math.max(ns[1], mat);
					if (st == null || st.getPieces().isEmpty()) {
						n[1]++;
						continue;
					}
					String ma = mien.registryAccess().lookupOrThrow(Registries.STRUCTURE).getKey(st.getStructure()).getPath();
					if (!DiaHinh.hop(loai(ma), st, nguon.getGenerator(), mien, nguon.randomState())) n[2]++;
					DiaHinh.Cua c = DiaHinh.cua(Kho2.mot("congtrinh", ma), hop(st), ChiMuc.quay(st.getPieces().getFirst().getRotation()));
					if (c != null && ds.size() < DI_THU) ds.add(new Moc(ma, st, hop(st), c));
				}
				return n[0] >= cho.size();
			});
			lam(d, () -> kiem(d, "game khong cho cong trinh nao moc o cho qua doc", n[0] == TU_NHIEN && n[2] == 0, String.format(Locale.ROOT, "hoi %d cho, trong %d, qua doc ma van moc %d, trung binh %.1f ms va lau nhat %.1f ms mot cho",
				n[0], n[1], n[2], ns[0] / 1e6 / Math.max(1, n[0]), ns[1] / 1e6)));
			for (int i = 0; i < DI_THU; i++) {
				int k = i;
				lam(d, () -> {
					if (k < ds.size()) ds.get(k).dat().forEach(c -> datVe(mien, c, 0));
				});
				doi(d, "dat quanh cong trinh tu nhien", 1200, () -> k >= ds.size() || ds.get(k).dat().stream().allMatch(c -> daNap(c, 0)));
				lam(d, () -> {
					if (k >= ds.size()) return;
					Moc m = ds.get(k);
					ChunkPos c = m.st.getChunkPos();
					StructureStart that = mien.getChunk(c.x(), c.z()).getStartForStructure(m.st.getStructure());
					if (that == null || !hop(that).equals(m.hop)) {
						hong.add(m.ma + ": chunk da nap khong co cong trinh nay");
						n[5]++;
						return;
					}
					if (choCu == null && (choCu = choTrong(m.hop)) != null) hopCu = m.hop;
					Loi l = doLoi(new BlockPos(m.cua.x(), m.cua.y(), m.cua.z()), new int[] {m.cua.dx(), m.cua.dz()});
					if (!l.vao) n[3]++;
					if (l.vao && !l.ra) n[4]++;
					if (!l.vao || !l.ra) hong.add(m.ma + " cua " + m.cua.x() + " " + m.cua.y() + " " + m.cua.z() + " vao " + l.vao + " ra " + l.ra + ", dat lech " + lechCua(m.ma, m.st) + ", " + l.chu);
				});
				luon(() -> {
					if (k < ds.size()) ds.get(k).dat().forEach(c -> thoiVe(mien, c, 0));
				});
			}
			// một cột đo trước cửa không bắt được mọi vách: mô phỏng ngoài game còn 2,6 phần trăm không vào được và 3,7 phần trăm vào được mà không ra được
			lam(d, () -> {
				kiem(d, "chunk sinh that co dung cong trinh da hoi", n[5] == 0, n[5] + " tren " + ds.size() + " khong co");
				kiem(d, "cong trinh moc tu nhien di bo vao duoc", ds.size() == DI_THU && n[3] <= 1, "khong vao duoc " + n[3] + " tren " + ds.size() + ", cho phep 1; " + hong);
				kiem(d, "cong trinh moc tu nhien di bo ra duoc", ds.size() == DI_THU && n[3] + n[4] <= 2, "vao duoc ma khong ra duoc " + n[4] + " tren " + ds.size() + ", ca hai loai cong lai cho phep 2; " + hong);
			});
		}

		/** Như CongMien.loai, nhưng cửa mở được thì coi như lối trống; chunk chưa nạp là chỗ nguy. */
		private int loaiO(BlockPos o) {
			if (mien.getChunkSource().getChunkNow(o.getX() >> 4, o.getZ() >> 4) == null) return CongMien.NGUY;
			BlockState st = mien.getBlockState(o);
			return st.getBlock() instanceof DoorBlock || st.getBlock() instanceof FenceGateBlock || st.getBlock() instanceof TrapDoorBlock ? CongMien.TRONG : CongMien.loai(st);
		}

		/** Bệ đá trên cao ở overworld làm chỗ xuất phát, và người giả thứ nhất. */
		private void dongBe() {
			Dong d = new Dong("5A-3 chuan bi");
			lam(d, () -> datVe(dat, ChunkPos.containing(be), 2));
			doi(d, "chunk cua be", 600, () -> ChunkPos.rangeClosed(ChunkPos.containing(be), 1).allMatch(c -> dat.getChunkSource().getChunkNow(c.x(), c.z()) != null));
			lam(d, () -> {
				for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) datKhoi(dat, beCu, be.offset(x, 0, z), Blocks.STONE.defaultBlockState());
			});
			goi(d, A, () -> dat, () -> tren);
		}

		private void xinDi(Dong d, String y) {
			ServerPlayer p = nguoi(A);
			boolean nhan = LenhChoi.chay(p, "mien");
			kiem(d, y + ": /mien nhan loi, bat dau dem", nhan && dangDi(p), "lenh nhan " + nhan + ", dang di " + dangDi(p));
			if (!dangDi(p)) d.bo = true; // không có chuyến nào thì các bước đợi sau chỉ tốn giờ
		}

		private void vaoMien(Dong d) {
			lam(d, () -> {
				khoe(nguoi(A));
				veBe(nguoi(A));
				xinDi(d, "luot vao");
			});
			doi(d, "toi mien", 1500, () -> oMien(A));
			nghi(d, 20);
		}

		private void kiemDap(Dong d, String y) {
			ServerPlayer p = nguoi(A);
			BlockPos o = p.blockPosition();
			boolean kho = mien.getFluidState(o).isEmpty() && mien.getFluidState(o.above()).isEmpty(), thoang = mien.noCollision(p);
			kiem(d, y + ": dap cho kho, khong ket trong khoi", kho && thoang && p.isAlive(), cho(p) + ", duoi chan " + mien.getBlockState(o.below()).getBlock().getName().getString() + ", kho " + kho + ", thoang " + thoang);
			String trong = congTrinhTai(o);
			kiem(d, y + ": cho dap khong nam trong cong trinh 2.0 nao", trong.isEmpty(), trong.isEmpty() ? cho(p) : cho(p) + " trong " + trong);
		}

		/** Chỗ mà luật không xét công trình sẽ chọn trong hộp này: khối đặc đầu tiên từ trên xuống, đứng được; null là không có. */
		private @Nullable BlockPos choTrong(BoundingBox h) {
			BlockPos g = h.getCenter();
			int[] a = CongMien.chonCho(CongMien.luoi(mien), g.getX(), g.getZ(), Math.max(h.getXSpan(), h.getZSpan()) / 2 + 1, mien.getMinY() + 1, h::isInside);
			return a == null ? null : new BlockPos(a[0], a[1], a[2]);
		}

		/** Mã công trình 2.0 có hộp chứa ô này, rỗng là không có. Hỏi thẳng game, không dùng phép của CongMien. */
		private String congTrinhTai(BlockPos o) {
			var ten = mien.registryAccess().lookupOrThrow(Registries.STRUCTURE);
			for (StructureStart st : mien.structureManager().startsForStructure(o.getX() >> 4, o.getZ() >> 4, x -> ten.getKey(x) instanceof Identifier id && id.getNamespace().equals("thapdem")))
				if (!st.getPieces().isEmpty() && hop(st).isInside(o)) return ten.getKey(st.getStructure()).getPath();
			return "";
		}

		private void dong3() {
			Dong d = new Dong("5A-3");
			Nghe[] n = {null};
			lam(d, () -> {
				n[0] = new Nghe(dat);
				n[0].snapTo(tren);
				CongMien.vao(n[0]);
				kiem(d, "chua ha boss nao thi loi con khep", !dangDi(n[0]) && n[0].tin.stream().anyMatch(t -> t.contains("Lối vào còn khép")), n[0].tin);
				HoSo.ghiSo(nguoi(A), "mien.boss", 1);
			});
			vaoMien(d);
			lam(d, () -> {
				kiemDap(d, "luot goc");
				xinDi(d, "luot ve");
			});
			doi(d, "ve lai", 900, () -> oDat(A));
			lam(d, () -> {
				ServerPlayer p = nguoi(A);
				double lech = p.position().distanceTo(tren);
				kiem(d, "ve dung toa do va huong nhin cu", lech < 0.05 && Math.abs(p.getYRot() - 37.5f) < 0.1 && Math.abs(p.getXRot() - 12.25f) < 0.1,
					String.format(Locale.ROOT, "lech %.3f khoi, nhin %.2f %.2f", lech, p.getYRot(), p.getXRot()));
			});
			// một thế giới chỉ có một hạt giống: gốc là biển thì giả bằng cách nhớ sẵn chỗ vào giữa biển sâu
			Dong e = new Dong("5A-3 bien");
			lam(e, () -> {
				BlockPos bien = tamVung.get("bien_sau");
				if (bien == null) {
					e.bo = true;
					boQua("5A-3 bien", "khong tim thay vung bien sau");
					return;
				}
				khoe(nguoi(A));
				veBe(nguoi(A));
				HoSo.ghiChu(nguoi(A), "mien.vao", new CongMien.Cho(MIEN, bien.getX(), 64, bien.getZ(), 0, 0).ma());
				xinDi(e, "goc la bien");
			});
			int[] cho = {0};
			b.doi("5A-3 bien", 1240, () -> {
				nhac("5A-3 bien: con dang thu cac cho quanh giua bien, " + cho[0] + " tick");
				return e.bo || b.nguoi(A) == null || !dangDi(b.nguoi(A)) || ++cho[0] >= 1200;
			});
			nghi(e, 20);
			lam(e, () -> {
				ServerPlayer p = nguoi(A);
				if (dangDi(p)) boQua("5A-3 bien", "1200 tick chua thu het cac cho quanh giua bien va quanh tam mien, dung o day");
				else if (oMien(A)) {
					kiemDap(e, "goc la bien");
					BlockPos bien = tamVung.get("bien_sau");
					ghi("goc la bien: dap cach giua bien " + Math.round(Math.hypot(p.getX() - bien.getX(), p.getZ() - bien.getZ())) + " khoi");
				} else kiem(e, "goc la bien, khong co cho kho thi dung yen o overworld", oDat(A) && p.position().distanceTo(tren) < 0.05, cho(p));
			});
			luon(() -> {
				if (b.nguoi(A) == null) return;
				HoSo.ghiChu(nguoi(A), "mien.vao", "");
				dua(nguoi(A), dat, tren.add(1, 0, 0), 0, 0); // lệch chỗ cũ một khối thì chuyến còn dở tự huỷ
			});
			b.nghi(3);
			dong3ChoCu();
			lam(new Dong("5A-3"), () -> boQua("5A-3 (vai hat giong)", "mot may chu chi co mot hat giong; da thay bang luot goc la bien"));
		}

		/** Chỗ nhớ từ trước nằm trong một công trình (bản cũ có thể đã nhớ như vậy): phải được đưa tới chỗ khác, và chỗ mới thay chỗ cũ. */
		private void dong3ChoCu() {
			Dong d = new Dong("5A-3 cho cu");
			lam(d, () -> {
				String trong = choCu == null ? "" : congTrinhTai(choCu);
				kiem(d, "co cho dat chan trong mot cong trinh moc tu nhien de dat san", !trong.isEmpty(), choCu == null ? "khong cong trinh nao co" : choCu.toShortString() + " trong " + trong);
				if (trong.isEmpty()) {
					d.bo = true;
					return;
				}
				khoe(nguoi(A));
				veBe(nguoi(A));
				HoSo.ghiChu(nguoi(A), "mien.vao", new CongMien.Cho(MIEN, choCu.getX() + 0.5, choCu.getY(), choCu.getZ() + 0.5, 0, 0).ma());
				xinDi(d, "cho nho nam trong cong trinh");
			});
			doi(d, "toi mien", 2000, () -> oMien(A));
			nghi(d, 20);
			lam(d, () -> {
				ServerPlayer p = nguoi(A);
				kiemDap(d, "cho nho nam trong cong trinh");
				kiem(d, "duoc dua toi cho khac, ngoai cong trinh cu", !hopCu.isInside(p.blockPosition()), cho(p) + ", cach cho cu " + Math.round(p.position().distanceTo(Vec3.atBottomCenterOf(choCu))) + " khoi");
				CongMien.Cho v = CongMien.Cho.doc(HoSo.docChu(p, "mien.vao"));
				kiem(d, "cho nho duoc thay bang cho moi", v != null && new Vec3(v.x(), v.y(), v.z()).distanceTo(p.position()) < 0.6, v == null ? "khong con cho nho" : v.ma());
			});
			luon(() -> {
				if (b.nguoi(A) == null) return;
				HoSo.ghiChu(nguoi(A), "mien.vao", "");
				dua(nguoi(A), dat, tren.add(1, 0, 0), 0, 0);
			});
			b.nghi(3);
		}

		private void dong4() {
			Dong d = new Dong("5A-4");
			Vec3[] dau = {Vec3.ZERO};
			lam(d, () -> {
				khoe(nguoi(A));
				veBe(nguoi(A));
				xinDi(d, "luot buoc di");
				dau[0] = nguoi(A).position();
			});
			nghi(d, 20);
			lam(d, () -> b.lenh("player " + A + " move forward"));
			nghi(d, 6);
			luon(() -> b.lenh("player " + A + " stop"));
			nghi(d, 3);
			lam(d, () -> kiem(d, "buoc mot buoc thi thoi di", !dangDi(nguoi(A)), String.format(Locale.ROOT, "da xe dich %.2f khoi", nguoi(A).position().distanceTo(dau[0]))));
			nghi(d, 110);
			lam(d, () -> {
				kiem(d, "buoc roi thi khong dich chuyen", oDat(A), cho(nguoi(A)));
				khoe(nguoi(A));
				veBe(nguoi(A));
				xinDi(d, "luot bi danh");
			});
			nghi(d, 20);
			lam(d, () -> {
				ServerPlayer p = nguoi(A);
				Mob z = xacSong(dat, tren.add(2, 0, 0));
				p.removeEffect(MobEffects.RESISTANCE);
				float mau = p.getHealth();
				int kq = lenh("damage " + A + " 2 minecraft:mob_attack by " + z.getStringUUID(), null);
				kiem(d, "bi quai danh thi thoi di", !dangDi(p) && p.getHealth() < mau, "lenh tra " + kq + ", mau " + mau + " con " + p.getHealth());
				z.discard();
				khoe(p);
			});
			nghi(d, 110);
			lam(d, () -> kiem(d, "bi danh roi thi khong dich chuyen", oDat(A), cho(nguoi(A))));
			// người giả của Carpet không đọc được chat, nên câu chữ hỏi bằng người giả chỉ nghe
			Nghe[] n = {null};
			lam(d, () -> {
				n[0] = new Nghe(dat);
				n[0].snapTo(tren);
				HoSo.ghiSo(n[0], "mien.boss", 1);
				CongMien.vao(n[0]);
			});
			nghi(d, 5);
			lam(d, () -> n[0].snapTo(tren.add(0.5, 0, 0)));
			nghi(d, 3);
			lam(d, () -> {
				kiem(d, "cau bao khi xe dich", n[0].tin.stream().anyMatch(t -> t.contains("lối đã khép")), n[0].tin);
				n[0].tin.clear();
				CongMien.vao(n[0]);
				Mob z = xacSong(dat, tren.add(2, 0, 0));
				n[0].hurtServer(dat, dat.damageSources().mobAttack(z), 1); // CHO-PHEP: người giả chỉ nghe không nằm trong thế giới, lệnh damage không chọn được
				z.discard();
				kiem(d, "cau bao khi bi danh", n[0].tin.stream().anyMatch(t -> t.contains("lối đi đã khép")) && !dangDi(n[0]), n[0].tin);
			});
		}

		private Mob xacSong(ServerLevel w, Vec3 v) {
			Mob z = EntityTypes.ZOMBIE.create(w, EntitySpawnReason.COMMAND);
			z.snapTo(v.x, v.y, v.z, 0, 0);
			z.setNoAi(true);
			z.setPersistenceRequired();
			tam.add(z);
			w.addFreshEntity(z);
			return z;
		}

		private void dong5() {
			Dong d = new Dong("5A-5");
			Vec3[] trong = {Vec3.ZERO};
			int[] t = {0};
			vaoMien(d);
			lam(d, () -> {
				CongTac.dat("mien", false);
				Nghe n = new Nghe(dat);
				n.snapTo(tren);
				HoSo.ghiSo(n, "mien.boss", 1);
				boolean nhan = LenhChoi.chay(n, "mien");
				kiem(d, "tat mien: nguoi ngoai thay mien dang dong", nhan && !dangDi(n) && n.tin.stream().anyMatch(x -> x.contains("đang đóng")), n.tin);
				xinDi(d, "tat mien, nguoi trong mien");
			});
			doi(d, "tat mien van ve duoc", 900, () -> oDat(A));
			lam(d, () -> {
				kiem(d, "tat mien van ve duoc cho cu", nguoi(A).position().distanceTo(tren) < 0.05, cho(nguoi(A)));
				CongTac.dat("mien", true);
			});
			vaoMien(d);
			lam(d, () -> {
				trong[0] = nguoi(A).position();
				CongTac.dat("mien", false);
				b.lenh("player " + A + " kill");
			});
			doi(d, "nguoi gia thoat", 200, () -> b.nguoi(A) == null);
			lam(d, () -> t[0] = Nhip2.tick());
			goi(d, A, () -> mien, () -> trong[0]);
			lam(d, () -> {
				kiem(d, "vao lai game dung trong mien da tat", oMien(A), cho(nguoi(A)));
				t[0] = Nhip2.tick();
			});
			doi(d, "duoc dua ra", 600, () -> oDat(A));
			lam(d, () -> kiem(d, "vao lai thi tu duoc dua ra cho cu", nguoi(A).position().distanceTo(tren) < 0.05, (Nhip2.tick() - t[0]) + " tick, " + cho(nguoi(A))));
			luon(() -> CongTac.dat("mien", true));
			// hỏng giữa chừng thì người giả có thể đã thoát: các dòng sau vẫn cần
			Dong e = new Dong("5A-5 goi lai");
			lam(e, () -> e.bo = b.nguoi(A) != null);
			goi(e, A, () -> dat, () -> tren);
		}

		private void dong6() {
			Dong d = new Dong("5A-6");
			ServerPlayer.RespawnConfig[] cu = {null};
			goi(d, B, () -> dat, () -> tren.add(2, 0, 0));
			lam(d, () -> {
				b.lenh("execute in minecraft:overworld run spawnpoint " + B + " " + be.getX() + " " + (be.getY() + 1) + " " + be.getZ());
				ServerPlayer p = nguoi(B);
				cu[0] = p.getRespawnConfig();
				CongMien.Cho v = CongMien.Cho.doc(HoSo.docChu(nguoi(A), "mien.vao"));
				if (cu[0] == null || v == null) throw new IllegalStateException("chua co diem hoi sinh hoac chua biet cho dap trong mien");
				dua(p, mien, new Vec3(v.x(), v.y(), v.z()), 0, 0);
			});
			nghi(d, 20);
			lam(d, () -> {
				ServerPlayer p = nguoi(B);
				BlockPos chan = p.blockPosition().offset(1, 0, 0), dauGiuong = chan.east();
				BlockState g = Blocks.BED.pick(DyeColor.RED).defaultBlockState().setValue(BedBlock.FACING, Direction.EAST);
				for (BlockPos o : List.of(chan.above(), dauGiuong.above())) datKhoi(mien, giuongCu, o, Blocks.AIR.defaultBlockState());
				datKhoi(mien, giuongCu, chan, g.setValue(BedBlock.PART, BedPart.FOOT));
				datKhoi(mien, giuongCu, dauGiuong, g.setValue(BedBlock.PART, BedPart.HEAD));
				InteractionResult kq = p.gameMode.useItemOn(p, mien, ItemStack.EMPTY, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(chan), Direction.UP, chan, false));
				boolean ngu = p.isSleeping();
				if (ngu) p.stopSleepInBed(true, true);
				kiem(d, "bam giuong trong mien khong dat diem hoi sinh, giuong khong no", cu[0].equals(p.getRespawnConfig()) && mien.getBlockState(chan).getBlock() instanceof BedBlock,
					"ket qua " + kq + ", ngu duoc " + ngu + ", troi toi " + mien.isDarkOutside() + ", diem " + p.getRespawnConfig());
				traKhoi(mien, giuongCu);
				if (!ngu) boQua("5A-6 (ngu qua dem)", "khong nam xuong duoc (" + kq + "), bai khong doi gio cua may chu; moi thu cu bam giuong. Muon thu ca giac ngu thi chay bai luc troi toi");
			});
			lam(d, () -> {
				// cùng đường PlayerList.respawn của người chết thật; người giả Carpet mà chết thì tự thoát
				ServerPlayer moi = s.getPlayerList().respawn(nguoi(B), false, Entity.RemovalReason.KILLED);
				moi.connection.player = moi;
				kiem(d, "chet trong mien thi ve diem hoi sinh cu", moi.level() == dat && moi.position().distanceTo(Vec3.atBottomCenterOf(be.above())) < 2.5 && cu[0].equals(moi.getRespawnConfig()),
					cho(moi) + ", muon " + be.above().toShortString());
				boQua("5A-6 (chet bang don that)", "nguoi gia bi giet that thi tu thoat, khong hoi sinh; bai goi thang buoc hoi sinh cua game");
			});
			luon(() -> {
				traKhoi(mien, giuongCu);
				boHan(B);
			});
		}

		/** Gỡ một người đã qua respawn (không còn là người giả của Carpet) hoặc người giả còn sót, xoá hồ sơ của họ. */
		private void boHan(String ten) {
			ServerPlayer p = b.nguoi(ten);
			if (p == null) return;
			quenHoSo(p);
			s.getPlayerList().remove(p);
		}

		private void dong8() {
			Dong d = new Dong("5A-8");
			String ma = "o01_1";
			ChunkPos[] c = {null};
			BoundingBox[] h = {null};
			Vec3[] cho = {Vec3.ZERO, Vec3.ZERO};
			lam(d, () -> {
				BlockPos tu = tamVung.getOrDefault("bai_trieu", goc);
				StringBuilder chu = new StringBuilder();
				long a = System.nanoTime();
				int xa = lenh("execute in " + MIEN + " positioned " + tu.getX() + " 64 " + tu.getZ() + " run locate structure thapdem:" + ma, chu);
				int[] o = docToaDo(chu.toString());
				kiem(d, "locate thay " + ma, o != null && xa >= 0, chu.toString().strip() + ", mat " + (System.nanoTime() - a) / 1_000_000 + " ms");
				if (o == null) {
					d.bo = true;
					return;
				}
				c[0] = new ChunkPos(o[0] >> 4, o[1] >> 4);
				datVe(mien, c[0], 5);
			});
			doi(d, "dat quanh cong trinh", 1200, () -> daNap(c[0], 5));
			lam(d, () -> {
				StructureStart st = mien.getChunk(c[0].x(), c[0].z()).getStartForStructure(loai(ma).value());
				if (st == null || st.getPieces().isEmpty()) throw new IllegalStateException("cho locate chi khong co cong trinh");
				h[0] = hop(st);
				KieuViec.Cho x = new KieuViec.Cho(mien, "", ma, Kho2.mot("congtrinh", ma), h[0], ChiMuc.quay(st.getPieces().getFirst().getRotation()));
				cho[0] = giua(x);
				cho[1] = mat(h[0].minX() - 12, h[0].minZ() - 12);
				vao = ra = 0;
			});
			buocVao(d, "buoc vao", () -> cho[0]);
			lam(d, () -> kiem(d, "nhan dung ma, khoa va huong", maVao.equals(ma) && khoaVao.equals(ChiMuc.khoa(MIEN, h[0].minX(), h[0].minY(), h[0].minZ())), maVao + " " + khoaVao + " quay " + quayVao));
			buocRa(d, "buoc ra ngoai", () -> dua(nguoi(A), mien, cho[1], 0, 0));
			buocVao(d, "vao lan hai", () -> cho[0]);
			buocRa(d, "doi chieu", () -> veBe(nguoi(A)));
			buocVao(d, "vao lan ba", () -> cho[0]);
			buocRa(d, "tat nd.congtrinh", () -> CongTac.dat("nd.congtrinh", false));
			luon(() -> CongTac.dat("nd.congtrinh", true));
			doi(d, "bat lai thi bao vao", 120, () -> vao == 1);
			buocRa(d, "chet", () -> {
				ServerPlayer moi = s.getPlayerList().respawn(nguoi(A), false, Entity.RemovalReason.KILLED);
				moi.connection.player = moi;
			});
			luon(() -> boHan(A));
			b.nghi(20);
			lam(d, () -> {
				boQua("5A-8 (chet bang don that)", "nguoi gia bi giet that thi tu thoat, khong hoi sinh; bai goi thang buoc hoi sinh cua game");
				vao = ra = 0;
			});
			goi(d, A, () -> mien, () -> cho[0]);
			doi(d, "vao game ngay trong cong trinh thi bao vao", 160, () -> vao >= 1);
			buocRa(d, "thoat", () -> b.lenh("player " + A + " kill"));
			luon(() -> {
				CongTac.dat("nd.congtrinh", true);
				if (c[0] != null) thoiVe(mien, c[0], 5);
				boHan(A);
			});
			b.nghi(20);
			goi(new Dong("5A-8 goi lai"), A, () -> dat, () -> tren);
		}

		private void buocVao(Dong d, String y, Supplier<Vec3> cho) {
			lam(d, () -> {
				khoe(nguoi(A));
				vao = ra = 0;
				dua(nguoi(A), mien, cho.get(), 0, 0);
			});
			doi(d, y, 160, () -> vao >= 1);
			lam(d, () -> kiem(d, y + ": bao vao dung mot lan", vao == 1 && ra == 0, "vao " + vao + ", ra " + ra));
		}

		/** Làm một việc khiến người rời công trình, đợi quá hai nhịp của ChiMuc rồi đếm; xong thì xoá số đếm vào. */
		private void buocRa(Dong d, String y, BaiThu2.Viec v) {
			lam(d, () -> {
				vao = ra = 0;
				v.chay();
			});
			nghi(d, 90);
			lam(d, () -> {
				kiem(d, y + ": dung mot lan bao ra", ra == 1 && vao == 0, "ra " + ra + ", vao " + vao);
				vao = ra = 0;
			});
		}

		// ----- sân boss -----
		private void napSan(Dong d) {
			lam(d, () -> {
				if (san == null) {
					d.bo = true;
					boQua(d.so, "khong vung nao co cho dat kho rao de dung san");
					return;
				}
				datVe(mien, san, 6);
			});
			doi(d, "dat dung san", 1200, () -> daNap(san, 5));
		}

		/** Đặt sân với đúng hướng quay muốn có rồi đưa người vào, đợi đủ bốn mốc. */
		private void moSan(Dong d, String ma, int quay) {
			lam(d, () -> {
				StructureStart st = null;
				for (int k = 0; k < 64 && st == null; k++) {
					StructureStart x = sinh(ma, san, mien.getSeed() + k * 7919L);
					if (dungDuoc(x) && ChiMuc.quay(x.getPieces().getFirst().getRotation()) == quay) st = x;
				}
				if (st == null) throw new IllegalStateException("64 hat khong ra huong quay " + quay);
				Dat x = chup(ma, st);
				datXuong(x);
				SoTG.so("ctviec").remove(x.khoa());
				bossMa = "";
				khoe(nguoi(A));
				dua(nguoi(A), mien, giua(cho(x)), 0, 0);
			});
			doi(d, "du " + MOC_SAN + " thuc the moc cua " + ma, 240, () -> moc(da.hop).size() >= MOC_SAN);
		}

		private void bam(Dong d, int i, boolean phai) {
			lam(d, () -> {
				ServerPlayer p = nguoi(A);
				Vec3 v = cho(da).moc("be").get(i);
				Entity gan = moc(da.hop).stream().filter(e -> e instanceof Interaction).min((x, y) -> Double.compare(x.distanceToSqr(v), y.distanceToSqr(v))).orElseThrow();
				if (phai) UseEntityCallback.EVENT.invoker().interact(p, mien, InteractionHand.MAIN_HAND, gan, new EntityHitResult(gan));
				else p.attack(gan);
			});
			nghi(d, 7); // hai cú bấm sát nhau bị tính là một
		}

		private @Nullable Mob boss() {
			var ds = mien.getEntities((Entity) null, AABB.of(da.hop).inflate(48), e -> e instanceof Mob && e.isAlive() && e.entityTags().contains(BOSS));
			return ds.isEmpty() ? null : (Mob) ds.getFirst();
		}

		private void bossRa(Dong d) {
			doi(d, "boss ra san", 500, () -> !bossMa.isEmpty() && boss() != null);
		}

		private boolean daKhep() {
			return !coPhien(da.khoa()) && moc(da.hop).isEmpty() && conNgay(da.khoa()) > 0;
		}

		/** Đưa người ra ngoài, trả đất. */
		private void dongSan() {
			luon(() -> {
				if (b.nguoi(A) != null) veBe(nguoi(A));
				if (da != null && boss() instanceof Mob m) m.kill(mien);
			});
			b.nghi(22);
			traDat();
		}

		private void dong9() {
			Dong chung = new Dong("5A-9");
			lam(chung, () -> {
				var tat = Kho2.tatCa("boss");
				ViecBoss.VUNG_THAY.forEach((v, thay) -> {
					List<String> ung = ViecBoss.ungVien(tat, v, false);
					boolean dung = !ung.isEmpty() && ung.stream().allMatch(m -> List.of(v, thay).contains(Json2.chu(tat.get(m), "vung", "")));
					kiem(chung, "boss cho vung " + v + " lay tu vung ay hoac " + thay, dung, ung.size() + " con");
				});
			});
			napSan(chung);
			boolean[] dau = {true};
			for (String ma : List.of("o01_1", "o01_2", "o01_7")) for (int quay = 0; quay < 4; quay++) {
				Dong d = new Dong("5A-9");
				String ten = ma + " quay " + quay;
				int q = quay;
				lam(d, () -> d.bo = chung.bo);
				moSan(d, ma, quay);
				lam(d, () -> {
					List<String> thay = new ArrayList<>();
					boolean dung = true;
					for (Vec3 v : cho(da).moc("be")) {
						Entity gan = moc(da.hop).stream().filter(e -> e instanceof Interaction).min((x, y) -> Double.compare(x.distanceToSqr(v), y.distanceToSqr(v))).orElseThrow();
						BlockPos o = BlockPos.containing(gan.position());
						BlockState ke = mien.getBlockState(o.below());
						dung &= gan.position().distanceTo(v) < 0.05 && !ke.getCollisionShape(mien, o.below()).isEmpty() && mien.getBlockState(o).getCollisionShape(mien, o).isEmpty();
						thay.add(String.format(Locale.ROOT, "lech %.2f tren %s", gan.position().distanceTo(v), ke.getBlock().getName().getString()));
					}
					int dem = demMoc(da.hop, "");
					kiem(d, ten + ": bon be nam dung tren khoi ke", dung && dem == MOC_SAN, dem + " thuc the, " + thay);
					int chay = demMoc(da.hop, BE_CHAY);
					kiem(d, ten + ": chua bam thi khong be nao chay", chay == 0, chay + " be chay");
				});
				for (int i = 0; i < 4; i++) bam(d, i, (i + q) % 2 == 0);
				lam(d, () -> {
					int chay = demMoc(da.hop, BE_CHAY);
					kiem(d, ten + ": bam hai chuot xen ke thi bon be chay", chay == 4, chay + " be chay");
					if (dau[0]) HoSo.ghiSo(nguoi(A), "mien.boss", 0);
				});
				bossRa(d);
				lam(d, () -> {
					String v = Json2.chu(Kho2.mot("boss", bossMa), "vung", ""), can = cho(da).vung();
					double xa = boss().position().distanceTo(giua(cho(da)));
					kiem(d, ten + ": boss ra dung vung, o giua san", (v.equals(can) || v.equals(ViecBoss.VUNG_THAY.get(can))) && xa < 12, String.format(Locale.ROOT, "%s cua %s, san cua %s, cach giua %.1f khoi", bossMa, v, can, xa));
				});
				int[] cho = {0};
				b.doi("5A-9 co mat", 60, () -> d.bo || !dau[0] || ++cho[0] >= 45); // lượt đầu đứng đủ lâu để được tính công
				doi(d, "ha boss xong thi moc mat", 200, () -> {
					if (boss() instanceof Mob m) m.kill(mien);
					return daKhep();
				});
				lam(d, () -> {
					kiem(d, ten + ": xong thi moc mat, dong cua " + ViecCT.NGAY_MO_LAI + " ngay", conNgay(da.khoa()) == ViecCT.NGAY_MO_LAI, "con " + moc(da.hop).size() + " moc, con " + conNgay(da.khoa()) + " ngay");
					if (dau[0]) kiem(d, "ha boss that thi loi vao mien mo cho nguoi du cong", HoSo.docSo(nguoi(A), "mien.boss") == 1, HoSo.docSo(nguoi(A), "mien.boss"));
					dau[0] = false;
				});
				dongSan();
			}
		}

		private void dong10toi12() {
			Dong d = new Dong("5A-10"), e = new Dong("5A-11"), f = new Dong("5A-12");
			napSan(d);
			moSan(d, "o01_2", 0);
			Entity[] cu = {null, null, null, null};
			ChunkPos[] xa = {null, null};
			lam(e, () -> {
				if (d.bo) {
					e.bo = true;
					boQua("5A-11", "khong mo duoc san de thu (xem dong 10)");
					return;
				}
				Vec3 v = giua(cho(da));
				for (int i = 0; i < 4; i++) {
					cu[i] = i % 2 == 0 ? EntityTypes.INTERACTION.create(mien, EntitySpawnReason.COMMAND) : EntityTypes.ZOMBIE.create(mien, EntitySpawnReason.COMMAND);
					if (cu[i] instanceof Mob m) {
						m.setNoAi(true);
						m.setPersistenceRequired();
						m.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 20 * 1200, 0, false, false)); // ban ngày xác sống cháy, chết trước khi kịp đếm
					}
					cu[i].snapTo(v.x + 1, v.y, v.z + i, 0, 0);
					// hai cái đầu mang thẻ từ lúc nạp; hai cái sau gắn thẻ sau khi đã có mặt, để còn nằm lại trong chunk như sau một lần sập máy chủ
					if (i < 2) cu[i].addTag(ViecCT.THE);
					tam.add(cu[i]);
					mien.addFreshEntity(cu[i]);
					if (i >= 2) cu[i].addTag(ViecCT.THE);
				}
			});
			nghi(e, 12);
			lam(e, () -> kiem(e, "do mo coi vua nap thi mat trong nua giay, bo dang dung con du", cu[0].isRemoved() && cu[1].isRemoved() && !cu[2].isRemoved() && moc(da.hop).size() == MOC_SAN + 2,
				"moc cu mat " + cu[0].isRemoved() + ", quai cu mat " + cu[1].isRemoved() + ", trong hop " + moc(da.hop).size()));
			// dòng 10: đứng ngoài hộp chưa tới 96 khối, thu tầm nhìn lại cho chunk của sân gỡ ra
			lam(d, () -> {
				xa[0] = new ChunkPos(da.hop.maxX() + 76 >> 4, da.hop.getCenter().getZ() >> 4);
				xa[1] = new ChunkPos(da.hop.maxX() + 136 >> 4, da.hop.getCenter().getZ() >> 4);
				for (ChunkPos c : xa) datVe(mien, c, 1);
			});
			doi(d, "cho dung ngoai xa", 600, () -> daNap(xa[0], 1) && daNap(xa[1], 1));
			lam(d, () -> {
				dua(nguoi(A), mien, mat(xa[0].getMiddleBlockX(), xa[0].getMiddleBlockZ()), 0, 0);
				tamNhin = s.getPlayerList().getViewDistance();
				tamMoPhong = s.getPlayerList().getSimulationDistance();
				s.getPlayerList().setViewDistance(2);
				s.getPlayerList().setSimulationDistance(2);
				thoiVe(mien, san, 6);
				thoiVe(mien, xa[1], 1);
			});
			int[] go = {0, 0};
			b.doi("5A-10 chunk go", 620, () -> {
				nhac("5A-10 con doi chunk cua san go, " + go[0] + " tick");
				return d.bo || (go[1] = daGo() ? 1 : 0) == 1 || ++go[0] >= 600;
			});
			luon(this::traTam);
			lam(d, () -> {
				boolean con = coPhien(da.khoa());
				if (go[1] == 1) kiem(d, "chunk cua san da go, phien van giu", con, "sau " + go[0] + " tick, nguoi cach hop " + Math.round(ViecCT.xa(da.hop, nguoi(A).position())) + " khoi");
				else boQua("5A-10", "600 tick ma chunk cua san chua go (may chu giu chunk lau hon), khong thu duoc lan nap lai");
				datVe(mien, san, 6);
			});
			doi(d, "san nap lai", 400, () -> daNap(san, 5) && cho(da).moc("be").stream().allMatch(v -> mien.areEntitiesLoaded(ChunkPos.pack(BlockPos.containing(v)))));
			lam(d, () -> {
				khoe(nguoi(A));
				dua(nguoi(A), mien, giua(cho(da)), 0, 0);
			});
			nghi(d, 60);
			lam(d, () -> {
				int dem = demMoc(da.hop, "");
				boolean dung = go[1] == 1 ? dem == MOC_SAN : dem == MOC_SAN + 2;
				kiem(d, "moc con dung sau khi quay lai, khong nhan doi", dung && coPhien(da.khoa()), dem + " thuc the, phien con " + coPhien(da.khoa()));
				if (go[1] == 1) {
					boolean sach = mien.getEntity(cu[2].getUUID()) == null && mien.getEntity(cu[3].getUUID()) == null;
					kiem(e, "do cua phien truoc nam trong chunk thi mat khi nap lai", sach, "moc cu mat " + (mien.getEntity(cu[2].getUUID()) == null) + ", quai cu mat " + (mien.getEntity(cu[3].getUUID()) == null));
				} else for (int i = 2; i < 4; i++) cu[i].discard();
			});
			// dòng 11: đóng phiên êm rồi mở lại
			lam(e, () -> {
				e.bo = d.bo;
				CongTac.dat("nd.congtrinh", false);
			});
			nghi(e, 60);
			lam(e, () -> {
				kiem(e, "dong phien em thi khong con moc nao", moc(da.hop).isEmpty() && !coPhien(da.khoa()), moc(da.hop).size() + " thuc the");
				CongTac.dat("nd.congtrinh", true);
			});
			nghi(e, 90);
			lam(e, () -> {
				kiem(e, "mo lai thi dung mot bo moc moi", demMoc(da.hop, "") == MOC_SAN && coPhien(da.khoa()), demMoc(da.hop, "") + " thuc the");
				boQua("5A-11 (giet tien trinh, tat may chu)", "bai chay ngay trong may chu nen khong tu giet duoc; da gia bang do cu nam trong chunk va bang tat cong tac");
			});
			luon(() -> CongTac.dat("nd.congtrinh", true));
			// dòng 12: boss ra rồi mọi người bỏ đi xa
			lam(f, () -> {
				f.bo = d.bo || e.bo;
				if (f.bo) boQua("5A-12", "san khong con mo sau dong 10, 11");
				else datVe(mien, xa[1], 1);
			});
			for (int i = 0; i < 4; i++) bam(f, i, i % 2 == 0);
			bossRa(f);
			doi(f, "cho dung cach hon 96 khoi", 600, () -> daNap(xa[1], 1));
			Mob[] con = {null};
			lam(f, () -> {
				con[0] = boss();
				dua(nguoi(A), mien, mat(xa[1].getMiddleBlockX(), xa[1].getMiddleBlockZ()), 0, 0);
			});
			doi(f, "roi qua 96 khoi thi dong phien", 100, () -> !coPhien(da.khoa()) && moc(da.hop).isEmpty());
			lam(f, () -> {
				kiem(f, "di xa: phien dong, moc mat, boss con song", con[0].isAlive() && conNgay(da.khoa()) == 0, "cach hop " + Math.round(ViecCT.xa(da.hop, nguoi(A).position())) + " khoi, boss con " + con[0].getHealth() + " mau");
			});
			// ChiMuc xem mỗi người 40 tick một lần: quay lại trước nhịp ấy thì nó coi như chưa hề rời, không báo vào và không có phiên mới
			doi(f, "duoc ghi la da roi cong trinh", 100, () -> !((Map<?, ?>) tinh(ChiMuc.class, "TRONG")).containsKey(nguoi(A).getUUID()));
			lam(f, () -> {
				khoe(nguoi(A));
				dua(nguoi(A), mien, giua(cho(da)), 0, 0);
			});
			doi(f, "quay lai thi co phien moi", 160, () -> coPhien(da.khoa()) && moc(da.hop).size() == MOC_SAN);
			lam(f, () -> con[0].kill(mien));
			doi(f, "ha boss thi cong trinh tinh la xong", 100, this::daKhep);
			lam(f, () -> {
				kiem(f, "quay lai ha boss: cong trinh da xong, moc mat", conNgay(da.khoa()) == ViecCT.NGAY_MO_LAI, "con " + conNgay(da.khoa()) + " ngay, " + moc(da.hop).size() + " moc");
				dua(nguoi(A), mien, mat(xa[1].getMiddleBlockX(), xa[1].getMiddleBlockZ()), 0, 0);
			});
			nghi(f, 60);
			lam(f, () -> dua(nguoi(A), mien, giua(cho(da)), 0, 0));
			nghi(f, 100);
			lam(f, () -> {
				kiem(f, "buoc vao lai khong dot lai duoc", !coPhien(da.khoa()) && moc(da.hop).isEmpty(), "co phien " + coPhien(da.khoa()) + ", " + moc(da.hop).size() + " moc");
				Nghe n = new Nghe(mien);
				n.snapTo(giua(cho(da)));
				ViecCT.vao(n, da.ma, da.hop, da.quay, da.khoa());
				((Map<?, ?>) tinh(ViecCT.class, "NHAC")).remove(n.getUUID());
				kiem(f, "buoc vao cong trinh da xong thi duoc bao con may ngay", n.tin.stream().anyMatch(t -> t.contains("đang vắng lặng") && t.contains("Còn " + ViecCT.NGAY_MO_LAI + " ngày")), n.tin);
			});
			dongSan();
			luon(() -> {
				if (san != null) thoiVe(mien, san, 6);
				for (ChunkPos c : xa) if (c != null) thoiVe(mien, c, 1);
			});
		}

		/** Bốn bệ của sân đều nằm ở chunk đã gỡ. */
		private boolean daGo() {
			return cho(da).moc("be").stream().noneMatch(v -> mien.areEntitiesLoaded(ChunkPos.pack(BlockPos.containing(v))));
		}

		private void traTam() {
			if (tamNhin > 0) {
				s.getPlayerList().setViewDistance(tamNhin);
				s.getPlayerList().setSimulationDistance(tamMoPhong);
			}
			tamNhin = 0;
		}

		/** Đọc tệp log ở luồng đọc đĩa của game: cả tệp cho dòng 1, phần của bài này cho dòng 3. */
		private void dongLog() {
			Dong d = new Dong("5A-1");
			List<CompletableFuture<int[]>> f = new ArrayList<>();
			lam(d, () -> {
				if (!Files.isRegularFile(log)) {
					d.bo = true;
					boQua("5A-1 (doc log)", "khong thay " + log);
					return;
				}
				f.add(CompletableFuture.supplyAsync(this::docLog, Util.ioPool()));
			});
			doi(d, "doc xong log", 1200, () -> f.getFirst().isDone());
			lam(d, () -> {
				int[] n = f.getFirst().join();
				kiem(d, "log khong bao vong tron thu tu sinh cay", n[0] == 0, n[0] + " dong");
				kiem(new Dong("5A-3"), "log cua loi vao mien khong co loi", n[1] == 0, n[1] + " dong loi trong " + giay() + " giay");
				if (n[2] > 0) ghi("trong luc chay co " + n[2] + " dong muc ERROR trong log, can xem lai");
			});
		}

		private int[] docLog() {
			int[] n = new int[3];
			try (RandomAccessFile f = new RandomAccessFile(log.toFile(), "r")) {
				byte[] du = new byte[1 << 16];
				StringBuilder dong = new StringBuilder();
				long o = 0;
				for (int k; (k = f.read(du)) > 0; o += k) {
					long dongDau = o - dong.length(); // một ký tự là một byte nên đếm được đúng chỗ của từng dòng trong tệp
					dong.append(new String(du, 0, k, StandardCharsets.ISO_8859_1));
					int dau = 0;
					for (int x; (x = dong.indexOf("\n", dau)) >= 0; dau = x + 1) {
						String t = dong.substring(dau, x);
						if (t.toLowerCase(Locale.ROOT).contains("feature order cycle")) n[0]++;
						if (dongDau + dau < logDau || !t.contains("/ERROR]")) continue;
						n[2]++;
						if (t.contains("[mien]")) n[1]++;
					}
					dong.delete(0, dau);
				}
			} catch (IOException e) {
				throw new IllegalStateException(e);
			}
			return n;
		}

		// ----- dọn -----
		/** Gỡ mọi thứ đã làm ra thế giới, tắt công tắc để phiên và trận còn dở tự khép (không trao thưởng). Gọi lại nhiều lần được. */
		private void donMot() {
			if (donXong) return;
			for (String k : KHOA) CongTac.dat(k, false);
			Noi.boss = bossGoc;
			Noi.VAO_CONG_TRINH.remove(ngheVao);
			Noi.RA_CONG_TRINH.remove(ngheRa);
			thu(this::traTam);
			thu(() -> tam.forEach(Entity::discard));
			tam.clear();
			for (String ten : List.of(A, B)) thu(() -> {
				ServerPlayer p = b.nguoi(ten);
				if (p == null) return;
				ai.add(p.getUUID());
				quenHoSo(p);
				b.lenh("player " + ten + " kill");
			});
			if (mien != null) {
				thu(this::thoiForce);
				thu(() -> traKhoi(mien, giuongCu));
				thu(() -> tra(Integer.MAX_VALUE));
			}
			thu(() -> traKhoi(dat, beCu));
			thu(() -> List.copyOf(ve).forEach(v -> thoiVe(v.w, v.c, v.r)));
		}

		/** Trả sổ và công tắc như lúc đầu, xoá dấu vết của người giả. */
		private void donHai() {
			if (donXong) return;
			donXong = true;
			thu(() -> soCu.forEach((ma, cu) -> {
				JsonObject so = SoTG.so(ma);
				List.copyOf(so.keySet()).forEach(so::remove);
				cu.entrySet().forEach(x -> so.add(x.getKey(), x.getValue()));
				SoTG.ghi(ma);
			}));
			// quà chưa nhận kịp của người giả; chỉ gỡ đúng dòng của họ, sổ này còn nợ của người khác
			thu(() -> {
				for (UUID u : ai) if (SoTG.so("qua").remove(u.toString()) != null) SoTG.ghi("qua");
			});
			khoaCu.forEach(CongTac::dat);
			Path hoSo = s.getWorldPath(LevelResource.ROOT).resolve("quantri/ho-so");
			for (UUID u : ai) thu(() -> {
				TreoMay.ep(u, null);
				((Map<?, ?>) tinh(HoSo.class, "BANG")).remove(u);
				for (String noi : List.of("ban-sao", "ban-sao/giu")) Files.deleteIfExists(hoSo.resolve(noi + "/" + u + ".json")); // CHO-PHEP: bản sao hồ sơ người giả do chính bài này sinh ra, chỉ có trên máy thử
			});
			ghi("chay het " + giay() + " giay");
		}
	}
}
