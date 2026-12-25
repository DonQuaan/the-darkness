package dqcanbang;

import com.mojang.authlib.GameProfile;
import com.mojang.datafixers.util.Either;
import dqchung.CongTac;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.blay09.mods.waystones.api.Waystone;
import net.blay09.mods.waystones.api.WaystoneTypes;
import net.blay09.mods.waystones.api.WaystonesAPI;
import net.blay09.mods.waystones.api.event.WaystoneTeleportEvent;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Tự kiểm và đo nạp trước (NapTruoc), chỉ có trên server thử: lệnh dq15-tukiem-nap, kết quả ở log, dòng [Thu].
 * Dòng "SO" là số đo, không tính đạt hay hỏng. Mỗi lượt đo một chỗ khác, cách gốc vài nghìn khối, chọn ngẫu nhiên.
 */
final class TuKiemNap {
	private static final Logger LOG = LoggerFactory.getLogger("dqcanbang");
	private static final boolean BAT = "local-test-token-000000".equals(System.getenv("BRIDGE_TOKEN"));
	private static final int LUOT = 5;
	/** Quá chừng này tick mà chưa đủ chunk thì ghi -1. */
	private static final int HAN = 1200;
	private static final Deque<Buoc> VIEC = new ArrayDeque<>();
	private static int dem;
	private static int dat;
	private static int hong;
	private static long dauTick;
	private static long nhipMax;

	/** i là số tick từ lúc bước bắt đầu; true = xong bước. */
	private interface Buoc {
		boolean chay(int i) throws Exception;
	}

	private record So(int tick, double ms, double nhip) {}

	private TuKiemNap() {}

	static void khoiDong() {
		if (!BAT) return;
		ServerTickEvents.START_SERVER_TICK.register(s -> dauTick = System.nanoTime());
		ServerTickEvents.END_SERVER_TICK.register(s -> {
			nhipMax = Math.max(nhipMax, System.nanoTime() - dauTick);
			while (!VIEC.isEmpty()) {
				boolean xong = true;
				try {
					xong = VIEC.peek().chay(dem++);
				} catch (Throwable e) {
					hong++;
					LOG.error("[Thu] HONG: nem loi", e);
				}
				if (!xong) return;
				VIEC.poll();
				dem = 0;
			}
		});
		CommandRegistrationCallback.EVENT.register((d, r, moi) -> d.register(Commands.literal("dq15-tukiem-nap")
			.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_OWNERS)).executes(c -> {
				if (c.getSource().getEntity() != null || !VIEC.isEmpty()) return 0;
				dat = 0;
				hong = 0;
				dem = 0;
				hen(c.getSource().getServer());
				c.getSource().sendSuccess(() -> Component.literal("da hen, xem log [Thu]"), false);
				return 1;
			})));
	}

	private static void kiem(String ten, boolean ok, Object thay) {
		if (ok) dat++;
		else hong++;
		LOG.info("[Thu] {} {} ({})", ok ? "DAT " : "HONG", ten, thay);
	}

	private static void so(String ten, Object giaTri) {
		LOG.info("[Thu] SO {}: {}", ten, giaTri);
	}

	private static void lam(Runnable v) {
		VIEC.add(i -> {
			v.run();
			return true;
		});
	}

	/** Đợi tới khi điều kiện đúng, quá tối đa thì đi tiếp (bước kiểm sau đó sẽ thấy). */
	private static void doi(int toiDa, BooleanSupplier x) {
		VIEC.add(i -> x.getAsBoolean() || i >= toiDa);
	}

	/** Số chunk đang có mặt trong ô bán kính r quanh chỗ này. */
	private static int coMat(ServerLevel w, BlockPos o, int r) {
		ChunkPos c = ChunkPos.containing(o);
		int n = 0;
		for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) if (w.getChunkSource().getChunkNow(c.x() + x, c.z() + z) != null) n++;
		return n;
	}

	/** Số chunk trong ô 7x7 đang ở mức chạy thực thể. */
	private static int chayThucThe(ServerLevel w, BlockPos o) {
		ChunkPos c = ChunkPos.containing(o);
		int n = 0, r = NapTruoc.BAN_KINH;
		for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) if (w.isPositionEntityTicking(new BlockPos((c.x() + x) * 16 + 8, 64, (c.z() + z) * 16 + 8))) n++;
		return n;
	}

	private static void ve(ServerLevel w, TicketType loai, BlockPos o, int r) {
		w.getChunkSource().addTicketWithRadius(loai, ChunkPos.containing(o), r);
	}

	/** Xin (và xin lại mỗi 10 tick) tới khi đủ chunk trong bán kính r; đo số tick, mili giây và nhịp dài nhất. */
	private static void doNap(ServerLevel w, BlockPos o, int r, Runnable xin, Consumer<So> xong) {
		long[] t0 = new long[1];
		VIEC.add(i -> {
			if (i == 0) {
				t0[0] = System.nanoTime();
				nhipMax = 0;
				xin.run();
				return false;
			}
			boolean du = coMat(w, o, r) == (2 * r + 1) * (2 * r + 1);
			if (!du && i < HAN) {
				if (i % 10 == 0) xin.run();
				return false;
			}
			xong.accept(new So(du ? i : -1, (System.nanoTime() - t0[0]) / 1e6, nhipMax / 1e6));
			return true;
		});
	}

	private static String doc(So x) {
		return String.format(Locale.ROOT, "%d tick, %.0f ms, nhip dai nhat %.1f ms", x.tick(), x.ms(), x.nhip());
	}

	private static void tomTat(String ten, List<So> ds) {
		if (ds.isEmpty()) return;
		int giua = ds.size() / 2;
		so(ten + " trung vi tick", ds.stream().mapToInt(So::tick).sorted().skip(giua).findFirst().orElse(-1));
		so(ten + " trung vi ms", Math.round(ds.stream().mapToDouble(So::ms).sorted().skip(giua).findFirst().orElse(-1)));
		so(ten + " nhip dai nhat ms", String.format(Locale.ROOT, "%.1f", ds.stream().mapToDouble(So::nhip).max().orElse(-1)));
	}

	private static void hen(MinecraftServer s) {
		ServerLevel w = s.overworld();
		int goc = ThreadLocalRandom.current().nextInt(3000, 8000), z = ThreadLocalRandom.current().nextInt(3000, 8000);
		java.util.function.IntFunction<BlockPos> cho = k -> new BlockPos(goc + k * 400, 64, z);
		boolean truoc = CongTac.bat("g4.naptruoc");
		List<So> cu = new ArrayList<>(), them = new ArrayList<>(), moi = new ArrayList<>();
		int[] thucThe = {0}, con = {0};
		lam(() -> {
			CongTac.dat("g4.naptruoc", true);
			so("goc do (x z)", goc + " " + z);
		});
		for (int n = 0; n < LUOT; n++) {
			int luot = n + 1;
			BlockPos a = cho.apply(2 * n), b = cho.apply(2 * n + 1);
			// cách cũ: vé PORTAL bán kính 1
			doNap(w, a, 1, () -> ve(w, TicketType.PORTAL, a, 1), x -> {
				cu.add(x);
				so("cu 3x3 luot " + luot, doc(x));
			});
			// người tới nơi: giả lập bằng một vé nạp bán kính 3 (không có hàng đợi gửi chunk của người chơi, nên là cận dưới)
			doNap(w, a, NapTruoc.BAN_KINH, () -> ve(w, TicketType.PLAYER_SPAWN, a, NapTruoc.BAN_KINH), x -> {
				them.add(x);
				so("cu them toi 49 (gia lap, can duoi) luot " + luot, doc(x));
			});
			lam(() -> w.getChunkSource().removeTicketWithRadius(TicketType.PORTAL, ChunkPos.containing(a), 1));
			doi(600, () -> coMat(w, a, NapTruoc.BAN_KINH) == 0);
			// cách mới
			doNap(w, b, NapTruoc.BAN_KINH, () -> NapTruoc.xin(w, b), x -> {
				moi.add(x);
				so("moi 7x7 luot " + luot, doc(x));
			});
			VIEC.add(i -> {
				NapTruoc.xin(w, b);
				if (i < 10) return false;
				thucThe[0] += chayThucThe(w, b);
				return true;
			});
			doi(600, () -> coMat(w, b, NapTruoc.BAN_KINH) == 0);
			lam(() -> con[0] += coMat(w, b, NapTruoc.BAN_KINH));
		}
		lam(() -> {
			tomTat("cu 3x3", cu);
			tomTat("cu them toi 49", them);
			tomTat("moi 7x7", moi);
			kiem("xin xong thi du 49 chunk trong " + HAN + " tick, ca " + LUOT + " luot", moi.size() == LUOT && moi.stream().allMatch(x -> x.tick() >= 0), moi.stream().map(So::tick).toList());
			kiem("khong chunk nao trong o 7x7 chay thuc the (ve chi nap)", moi.size() == LUOT && thucThe[0] == 0, thucThe[0]);
			kiem("thoi xin thi cac chunk duoc cat", con[0] == 0, con[0] + " chunk con lai");
		});
		// đối chứng: hàm kiểm ở trên phải thấy được vé có chạy thực thể
		BlockPos dc = cho.apply(2 * LUOT);
		doNap(w, dc, NapTruoc.BAN_KINH, () -> ve(w, TicketType.PORTAL, dc, NapTruoc.BAN_KINH), x -> {});
		VIEC.add(i -> i >= 10);
		lam(() -> {
			int n = chayThucThe(w, dc);
			kiem("doi chung: ve PORTAL ban kinh 3 thi co chunk chay thuc the", n > 0, n);
			w.getChunkSource().removeTicketWithRadius(TicketType.PORTAL, ChunkPos.containing(dc), NapTruoc.BAN_KINH);
		});
		// công tắc tắt
		BlockPos tat = cho.apply(2 * LUOT + 1);
		lam(() -> {
			CongTac.dat("g4.naptruoc", false);
			NapTruoc.xin(w, tat);
		});
		VIEC.add(i -> i >= 100);
		lam(() -> {
			int n = coMat(w, tat, NapTruoc.BAN_KINH);
			kiem("tat g4.naptruoc: NapTruoc khong xin gi", n == 0, n);
			CongTac.dat("g4.naptruoc", true);
		});
		if (FabricLoader.getInstance().isModLoaded("waystones")) Ws.hen(w, cho.apply(2 * LUOT + 2), cho.apply(2 * LUOT + 3));
		else lam(() -> kiem("may thu co mod waystones", false, ""));
		lam(() -> {
			CongTac.dat("g4.naptruoc", truoc);
			LOG.info("[Thu] TONG: {} dat, {} hong", dat, hong);
		});
	}

	/** Một lần dịch chuyển thật qua API Waystones, cùng đường tryTeleportAsync mà màn chọn cột, cuộn giấy, đĩa dịch chuyển đi. */
	private static final class Ws {
		private static FakePlayer nguoi;
		private static int soLanToi;
		private static boolean daNghe;

		/** Qua reflection vì kiểu ngữ cảnh kế thừa thư viện shogi lồng trong jar Waystones. null = không dựng được (đã ghi HONG). */
		private static CompletableFuture<?> di(Entity ai, Waystone tu, Waystone toi) {
			try {
				Class<?> nguCanh = Class.forName("net.blay09.mods.waystones.api.WaystoneTeleportContext");
				Consumer<Object> datTu = c -> {
					try {
						nguCanh.getMethod("setFromWaystone", Waystone.class).invoke(c, tu);
					} catch (ReflectiveOperationException e) {
						throw new IllegalStateException(e);
					}
				};
				Either<?, ?> ctx = (Either<?, ?>) WaystonesAPI.class.getMethod("createUncheckedDefaultTeleportContext", Entity.class, Waystone.class, Consumer.class).invoke(null, ai, toi, datTu);
				if (ctx.left().isEmpty()) {
					kiem("waystones: dung duoc chuyen di", false, ctx.right().orElse(null));
					return null;
				}
				return (CompletableFuture<?>) WaystonesAPI.class.getMethod("tryTeleportAsync", nguCanh).invoke(null, ctx.left().get());
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
		}

		static void hen(ServerLevel w, BlockPos di, BlockPos den) {
			Waystone[] cot = new Waystone[2];
			CompletableFuture<?>[] chuyen = new CompletableFuture<?>[1];
			int[] moc = new int[1];
			for (BlockPos o : List.of(di, den)) {
				lam(() -> w.setChunkForced(o.getX() >> 4, o.getZ() >> 4, true));
				doi(HAN, () -> w.getChunkSource().getChunkNow(o.getX() >> 4, o.getZ() >> 4) != null);
			}
			lam(() -> {
				int k = 0;
				for (BlockPos o : List.of(di, den)) {
					BlockPos p = o.atY(200);
					for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) w.setBlock(p.offset(x, -1, z), Blocks.STONE.defaultBlockState(), 2);
					cot[k++] = WaystonesAPI.placeWaystone(w, p, WaystoneTypes.ANDESITE).orElseThrow();
				}
				w.setChunkForced(den.getX() >> 4, den.getZ() >> 4, false);
			});
			doi(600, () -> coMat(w, den, NapTruoc.BAN_KINH) == 0);
			lam(() -> {
				if (!daNghe) WaystoneTeleportEvent.After.EVENT.register(e -> {
					if (e.getTeleportedEntities().contains(nguoi)) soLanToi++;
				});
				daNghe = true;
				nguoi = FakePlayer.get(w, new GameProfile(UUID.randomUUID(), "ThuCot"));
				nguoi.gameMode.changeGameModeForPlayer(GameType.CREATIVE); // khỏi vướng phí dịch chuyển
				nguoi.setPos(di.getX() + 1.5, 200, di.getZ() + 0.5);
				soLanToi = 0;
				moc[0] = NapTruoc.soLanMoc;
				chuyen[0] = di(nguoi, cot[0], cot[1]);
			});
			doi(HAN, () -> chuyen[0] == null || chuyen[0].isDone());
			VIEC.add(i -> i >= 20);
			lam(() -> {
				Object kq = chuyen[0] == null || !chuyen[0].isDone() ? "chua xong" : chuyen[0].join();
				Vec3 v = nguoi.position();
				kiem("waystones: diem moc chay dung mot lan, dung dich", NapTruoc.soLanMoc == moc[0] + 1 && cot[1].getPos().equals(NapTruoc.oMoc), (NapTruoc.soLanMoc - moc[0]) + " lan, " + NapTruoc.oMoc);
				kiem("waystones: nguoi toi noi dung mot lan", soLanToi == 1 && v.distanceTo(Vec3.atBottomCenterOf(cot[1].getPos())) < 4, soLanToi + " lan, o " + v + ", ket qua " + kq);
				for (BlockPos o : List.of(di, den)) w.setChunkForced(o.getX() >> 4, o.getZ() >> 4, true);
			});
			for (BlockPos o : List.of(di, den)) doi(HAN, () -> w.getChunkSource().getChunkNow(o.getX() >> 4, o.getZ() >> 4) != null);
			lam(() -> {
				MinecraftServer s = w.getServer();
				for (Waystone c : cot) if (c != null) WaystonesAPI.removeWaystoneFromDatabase(s, c);
				for (BlockPos o : List.of(di, den)) {
					for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) for (int y = 199; y <= 201; y++) w.setBlock(new BlockPos(o.getX() + x, y, o.getZ() + z), Blocks.AIR.defaultBlockState(), 2);
					w.setChunkForced(o.getX() >> 4, o.getZ() >> 4, false);
				}
			});
		}
	}
}
