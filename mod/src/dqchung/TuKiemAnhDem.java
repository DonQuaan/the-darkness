package dqchung;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.stream.LongStream;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.storage.LevelData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Tự kiểm AnhDem, chỉ có trên server thử (cần Carpet): lệnh dq15-tukiem-anhdem, kết quả ở log, dòng [Thu]. */
final class TuKiemAnhDem {
	private static final Logger LOG = LoggerFactory.getLogger("dqchung");
	private static final boolean BAT = "local-test-token-000000".equals(System.getenv("BRIDGE_TOKEN"));
	private static final String TEN = "AnhDemThu";
	private static final Deque<Buoc> VIEC = new ArrayDeque<>();
	/** Khối gốc ở những chỗ bài thử đặt, để trả lại. */
	private static final Map<BlockPos, BlockState> CU = new LinkedHashMap<>();
	private static int dem;
	private static int dat;
	private static int hong;

	/** i là số tick từ lúc bước bắt đầu; true = xong bước. */
	private interface Buoc {
		boolean chay(int i) throws Exception;
	}

	private interface Viec {
		void chay() throws Exception;
	}

	private TuKiemAnhDem() {}

	static void khoiDong() {
		if (!BAT) return;
		ServerTickEvents.END_SERVER_TICK.register(s -> {
			while (!VIEC.isEmpty()) {
				boolean xong = true;
				try {
					xong = VIEC.peek().chay(dem++);
				} catch (Throwable e) {
					hong++;
					LOG.error("[Thu] HONG: nem loi {}", e.toString(), e);
				}
				if (!xong) return;
				VIEC.poll();
				dem = 0;
			}
		});
		CommandRegistrationCallback.EVENT.register((d, r, moi) -> d.register(Commands.literal("dq15-tukiem-anhdem")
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
		LOG.info("[Thu] {} anhdem: {} ({})", ok ? "DAT " : "HONG", ten, thay);
	}

	private static void lam(Viec v) {
		VIEC.add(i -> {
			v.chay();
			return true;
		});
	}

	/** Đợi tới khi điều kiện đúng; quá hạn thì in HONG rồi đi tiếp. */
	private static void doi(String ten, int toiDa, BooleanSupplier x) {
		VIEC.add(i -> {
			if (x.getAsBoolean()) return true;
			if (i < toiDa) return false;
			kiem("qua han " + toiDa + " tick: " + ten, false, i);
			return true;
		});
	}

	private static void lenhMc(MinecraftServer s, String lenh) {
		s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(), lenh);
	}

	private static void dat(ServerLevel w, BlockPos p, BlockState st) {
		CU.putIfAbsent(p, w.getBlockState(p));
		w.setBlock(p, st, 18);
	}

	private static void datGiuong(ServerLevel w, BlockPos dau) {
		BlockState g = Blocks.BED.pick(DyeColor.RED).defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH);
		dat(w, dau.south(), g.setValue(BedBlock.PART, BedPart.FOOT));
		dat(w, dau, g.setValue(BedBlock.PART, BedPart.HEAD));
	}

	private static void hoiSinh(ServerPlayer p, BlockPos cho) {
		p.setRespawnPosition(new ServerPlayer.RespawnConfig(LevelData.RespawnData.of(Level.OVERWORLD, cho, 0, 0), false), false);
	}

	private static AnhDem.Anh docAnh(Path t) {
		try {
			return AnhDem.doc(t);
		} catch (IOException e) {
			throw new IllegalStateException(e);
		}
	}

	private static void hen(MinecraftServer s) {
		ServerLevel w = s.overworld();
		BlockPos sinh = w.getRespawnData().pos();
		BlockPos giuong = new BlockPos(sinh.getX() + 8, 150, sinh.getZ() + 8);
		BlockPos kimCuong = giuong.offset(5, 2, -7), thang = giuong.offset(-6, 1, 4), ruong = giuong.offset(3, 0, 6);
		BlockPos ngoai = giuong.offset(AnhDem.RONG / 2, 0, 0), giuong2 = giuong.offset(-4, 0, -4);
		BlockPos xa = giuong.offset(5000, 0, 0);
		BlockState bacThang = Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST);
		UUID[] id = new UUID[1];
		Path[] tep = new Path[1];
		Path[] tam = new Path[1];
		boolean[] cu = new boolean[1];
		Path[] thuMucCu = new Path[1];
		List<Map<UUID, AnhDem.Giuong>> soCu = new java.util.ArrayList<>();
		boolean[] napCu = new boolean[1];
		java.util.function.Supplier<ServerPlayer> ai = () -> s.getPlayerList().getPlayerByName(TEN);

		lam(() -> {
			cu[0] = CongTac.bat("anhdem");
			thuMucCu[0] = AnhDem.thuMuc;
			soCu.add(AnhDem.soGiuong);
			napCu[0] = AnhDem.daNapSo;
			// sổ và ảnh của bài thử nằm ở thư mục tạm, không đụng dữ liệu của thế giới
			tam[0] = Files.createTempDirectory("dq-anhdem");
			AnhDem.thuMuc = tam[0].resolve("anh-dem");
			AnhDem.soGiuong = new LinkedHashMap<>();
			AnhDem.daNapSo = false;
			AnhDem.HANG.clear();
			CongTac.dat("anhdem", false);
			CU.clear();
			lenhMc(s, "player " + TEN + " spawn at " + (giuong.getX() + 0.5) + " " + (giuong.getY() + 1) + " " + (giuong.getZ() + 0.5) + " facing 0 0 in minecraft:overworld in creative");
		});
		doi("nguoi gia vao", 400, () -> ai.get() != null);
		doi("vung quanh giuong nap du", 600, () -> AnhDem.daNap(w, giuong) && AnhDem.daNap(w, giuong2));
		lam(() -> {
			ServerPlayer p = ai.get();
			id[0] = p.getUUID();
			datGiuong(w, giuong);
			dat(w, kimCuong, Blocks.DIAMOND_BLOCK.defaultBlockState());
			dat(w, thang, bacThang);
			dat(w, ruong, Blocks.CHEST.defaultBlockState());
			((ChestBlockEntity) w.getBlockEntity(ruong)).setItem(0, new ItemStack(Items.NETHER_STAR, 7));
			dat(w, ngoai, Blocks.EMERALD_BLOCK.defaultBlockState());
			hoiSinh(p, giuong);
			// công tắc tắt
			AnhDem.sang(s, Ngay.homNay(s));
			kiem("cong tac tat: sang ngay khong tao thu muc, khong ghi so, khong xep hang", !Files.exists(AnhDem.thuMuc) && AnhDem.soGiuong.isEmpty() && AnhDem.HANG.isEmpty() && AnhDem.chup(p) != null, AnhDem.soGiuong);
			CongTac.dat("anhdem", true);
			AnhDem.demLopNhieuNhat = 0;
			AnhDem.demNhipChup = 0;
			tep[0] = AnhDem.tepAnh(id[0], Ngay.homNay(s));
			String loi = AnhDem.chup(p);
			kiem("bat: goi thang ham chup thi xep hang", loi == null, loi);
		});
		doi("tep anh xuat hien", 200, () -> Files.exists(tep[0]));
		lam(() -> {
			AnhDem.choGhi();
			AnhDem.Anh a = AnhDem.doc(tep[0]);
			kiem("kich thuoc 48x48x48, goc dung", a.dx() == 48 && a.dy() == 48 && a.dz() == 48 && a.mang().length == 48 * 48 * 48 && a.goc().equals(giuong.offset(-24, -16, -24)), a.dx() + "x" + a.dy() + "x" + a.dz());
			BlockState k = AnhDem.khoiTai(a, kimCuong.getX(), kimCuong.getY(), kimCuong.getZ());
			kiem("khoi kim cuong dung cho", k != null && k.is(Blocks.DIAMOND_BLOCK), k);
			BlockState t = AnhDem.khoiTai(a, thang.getX(), thang.getY(), thang.getZ());
			kiem("cau thang giu dung huong", bacThang.equals(t), t);
			BlockState r = AnhDem.khoiTai(a, ruong.getX(), ruong.getY(), ruong.getZ());
			String tho = NbtIo.readCompressed(tep[0], NbtAccounter.unlimitedHeap()).toString();
			kiem("cho ruong la khoi ruong, tep khong chua do hay du lieu block entity", r != null && r.is(Blocks.CHEST) && !tho.contains("nether_star") && !tho.contains("Items") && !tho.contains("block_entit"), r);
			kiem("khoi ngoai hop khong co", AnhDem.khoiTai(a, ngoai.getX(), ngoai.getY(), ngoai.getZ()) == null && a.bang().stream().noneMatch(x -> x.is(Blocks.EMERALD_BLOCK)), a.bang().size() + " mau");
			kiem("khong qua 16 lop mot nhip, 48 lop xong trong 3 nhip", AnhDem.demLopNhieuNhat == 16 && AnhDem.demNhipChup == 3, AnhDem.demLopNhieuNhat + " lop, " + AnhDem.demNhipChup + " nhip");
			kiem("so co giuong cua nguoi gia", AnhDem.soGiuong.get(id[0]) != null && AnhDem.soGiuong.get(id[0]).cho().equals(giuong), AnhDem.soGiuong);
			// cùng ngày, đường sáng ngày không chụp lại
			dat(w, kimCuong, Blocks.GOLD_BLOCK.defaultBlockState());
			AnhDem.demNhipChup = 0;
			AnhDem.sang(s, Ngay.homNay(s));
		});
		VIEC.add(i -> i >= 10);
		lam(() -> {
			AnhDem.choGhi();
			BlockState k = AnhDem.khoiTai(docAnh(tep[0]), kimCuong.getX(), kimCuong.getY(), kimCuong.getZ());
			kiem("cung ngay sang lai khong chup lan hai", AnhDem.demNhipChup == 0 && k != null && k.is(Blocks.DIAMOND_BLOCK), AnhDem.demNhipChup + " nhip, " + k);
			tep[0] = AnhDem.tepAnh(id[0], Ngay.homNay(s));
			lenhMc(s, "dq15-anhdem chup " + TEN);
		});
		doi("anh hom nay duoc ghi de", 200, () -> {
			if (!AnhDem.HANG.isEmpty() || !Files.exists(tep[0])) return false;
			AnhDem.choGhi();
			BlockState k = AnhDem.khoiTai(docAnh(tep[0]), kimCuong.getX(), kimCuong.getY(), kimCuong.getZ());
			return k != null && k.is(Blocks.GOLD_BLOCK);
		});
		lam(() -> {
			BlockState k = AnhDem.khoiTai(docAnh(tep[0]), kimCuong.getX(), kimCuong.getY(), kimCuong.getZ());
			kiem("lenh chup ghi de anh hom nay", k != null && k.is(Blocks.GOLD_BLOCK), k);
		});
		// hộp chưa nạp
		UUID nguoiXa = UUID.randomUUID();
		lam(() -> {
			kiem("chunk o xa chua nap truoc khi goi", w.getChunkSource().getChunkNow(xa.getX() >> 4, xa.getZ() >> 4) == null, xa.getX() >> 4);
			AnhDem.ghiMuc(nguoiXa, new AnhDem.Giuong(Level.OVERWORLD.identifier().toString(), xa.getX(), xa.getY(), xa.getZ(), "XaThu"));
			AnhDem.sang(s, Ngay.homNay(s));
		});
		VIEC.add(i -> i >= 40);
		lam(() -> {
			AnhDem.choGhi();
			kiem("hop chua nap thi bo qua, khong ep nap chunk", w.getChunkSource().getChunkNow(xa.getX() >> 4, xa.getZ() >> 4) == null && !Files.exists(AnhDem.thuMuc.resolve(nguoiXa.toString())), "");
			// đổi giường, mất giường
			ServerPlayer p = ai.get();
			datGiuong(w, giuong2);
			hoiSinh(p, giuong2);
			AnhDem.capNhat(p);
			kiem("doi giuong thi muc doi", AnhDem.soGiuong.get(id[0]).cho().equals(giuong2), AnhDem.soGiuong.get(id[0]));
			p.setRespawnPosition(null, false);
			AnhDem.capNhat(p);
			kiem("khong con giuong thi giu muc cu", AnhDem.soGiuong.get(id[0]).cho().equals(giuong2), AnhDem.soGiuong.get(id[0]));
			AnhDem.soGiuong.clear();
			UUID dau = UUID.randomUUID(), nhi = UUID.randomUUID();
			var g = new AnhDem.Giuong(Level.OVERWORLD.identifier().toString(), xa.getX(), xa.getY(), xa.getZ(), "Gia");
			AnhDem.ghiMuc(dau, g);
			AnhDem.ghiMuc(nhi, g);
			for (int i = 2; i < AnhDem.TOI_DA_NGUOI; i++) AnhDem.ghiMuc(UUID.randomUUID(), g);
			AnhDem.ghiMuc(dau, g); // vừa cập nhật nên mục thứ hai thành cũ nhất
			AnhDem.ghiMuc(UUID.randomUUID(), g);
			kiem("qua 200 muc thi bo muc lau khong cap nhat nhat", AnhDem.soGiuong.size() == AnhDem.TOI_DA_NGUOI && AnhDem.soGiuong.containsKey(dau) && !AnhDem.soGiuong.containsKey(nhi), AnhDem.soGiuong.size());
			// chọn giữ
			List<Long> giu = AnhDem.chonGiu(LongStream.rangeClosed(1, 40).boxed().toList());
			kiem("ngay 1..40: anh dau, 3 moi nhat, anh som nhat moi nhom ngay/8 = 1 8 16 24 32 38 39 40", giu.equals(List.of(1L, 8L, 16L, 24L, 32L, 38L, 39L, 40L)), giu);
			List<Long> it = AnhDem.chonGiu(List.of(3L, 4L, 20L)), thua = AnhDem.chonGiu(List.of(3L, 4L, 20L, 30L, 40L));
			kiem("danh sach thua: 3 4 20 giu het; 3 4 20 30 40 giu anh dau, bo 4", it.equals(List.of(3L, 4L, 20L)) && thua.equals(List.of(3L, 20L, 30L, 40L)), it + " " + thua);
		});
		// dọn
		lam(() -> {
			for (var e : CU.entrySet()) {
				if (w.getBlockEntity(e.getKey()) instanceof ChestBlockEntity c) c.clearContent();
				w.setBlock(e.getKey(), e.getValue(), 18);
			}
			CU.clear();
			AnhDem.HANG.clear();
			ServerPlayer p = ai.get();
			if (p != null) p.setRespawnPosition(null, false);
			lenhMc(s, "player " + TEN + " kill");
		});
		doi("nguoi gia roi di", 200, () -> ai.get() == null);
		lam(() -> {
			AnhDem.choGhi();
			AnhDem.thuMuc = thuMucCu[0];
			AnhDem.soGiuong = soCu.getFirst();
			AnhDem.daNapSo = napCu[0];
			CongTac.dat("anhdem", cu[0]);
			choDia();
			try (var ds = Files.walk(tam[0])) {
				for (Path t : ds.sorted(Comparator.reverseOrder()).toList()) Files.delete(t);
			}
			kiem("don xong thu muc tam", !Files.exists(tam[0]), tam[0]);
			LOG.info("[Thu] TONG: {} dat, {} hong", dat, hong);
		});
	}

	/** Đợi luồng đĩa ghi xong sổ. */
	private static void choDia() throws Exception {
		var l = new CountDownLatch(1);
		Dia.sau(l::countDown);
		if (!l.await(10, TimeUnit.SECONDS)) throw new IOException("luong dia ket");
	}
}
