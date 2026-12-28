package dqcosu;

import dqchung.CongTac;
import dqchung.HoSo;
import dqchung.SoVung;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.storage.SerializableChunkData;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Tự kiểm lát Nền của Cổ Sử, chỉ có trên server thử (cần Carpet): lệnh dq15-tukiem-cosu-nen, kết quả ở log, dòng [Thu]. */
final class TuKiemCoSuNen {
	private static final Logger LOG = LoggerFactory.getLogger("dqcosu");
	private static final boolean BAT = "local-test-token-000000".equals(System.getenv("BRIDGE_TOKEN"));
	private static final String TEN = "CoSuNenThu";
	private static final Deque<Buoc> VIEC = new ArrayDeque<>();
	/** Các bước dọn: một bước hỏng thì bỏ phần còn lại và nhảy thẳng vào đây. */
	private static final List<Buoc> DON = new ArrayList<>();
	private static final Map<BlockPos, BlockState> CU = new LinkedHashMap<>();
	private static boolean dangDon;
	private static int dem, dat, hong;

	/** i là số tick từ lúc bước bắt đầu; true = xong bước. */
	private interface Buoc {
		boolean chay(int i) throws Exception;
	}

	private interface Viec {
		void chay() throws Exception;
	}

	private TuKiemCoSuNen() {}

	static void khoiDong() {
		if (!BAT) return;
		ServerTickEvents.END_SERVER_TICK.register(s -> {
			while (!VIEC.isEmpty()) {
				Buoc b = VIEC.peek();
				try {
					if (!b.chay(dem++)) return;
					if (VIEC.peek() == b) VIEC.poll();
				} catch (Throwable e) {
					hong++;
					LOG.error("[Thu] HONG: nem loi {}", e.toString(), e);
					if (dangDon) VIEC.poll();
					else sangDon();
				}
				dem = 0;
			}
		});
		CommandRegistrationCallback.EVENT.register((d, r, moi) -> d.register(Commands.literal("dq15-tukiem-cosu-nen")
			.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_OWNERS)).executes(c -> {
				if (c.getSource().getEntity() != null || !VIEC.isEmpty()) return 0;
				dat = 0;
				hong = 0;
				dem = 0;
				dangDon = false;
				DON.clear();
				hen(c.getSource().getServer());
				c.getSource().sendSuccess(() -> Component.literal("da hen, xem log [Thu]"), false);
				return 1;
			})));
	}

	private static void sangDon() {
		dangDon = true;
		VIEC.clear();
		VIEC.addAll(DON);
	}

	private static void kiem(String ten, boolean ok, Object thay) {
		if (ok) dat++;
		else hong++;
		LOG.info("[Thu] {} cosu-nen: {} ({})", ok ? "DAT " : "HONG", ten, thay);
	}

	private static Buoc buoc(Viec v) {
		return i -> {
			v.chay();
			return true;
		};
	}

	private static void lam(Viec v) {
		VIEC.add(buoc(v));
	}

	private static void cho(int tick) {
		VIEC.add(i -> i >= tick);
	}

	private static Buoc doi(String ten, int toiDa, BooleanSupplier x) {
		return i -> {
			if (x.getAsBoolean()) return true;
			if (i < toiDa) return false;
			kiem("qua han " + toiDa + " tick: " + ten, false, i);
			if (!dangDon) sangDon();
			return true;
		};
	}

	private static void lenhMc(MinecraftServer s, String lenh) {
		s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(), lenh);
	}

	private static Field truong(Class<?> lop, String ten) throws Exception {
		Field f = lop.getDeclaredField(ten);
		f.setAccessible(true);
		return f;
	}

	/** Tên, cỡ, giờ sửa của mọi tệp cosu* trong world/quantri. */
	private static Map<String, String> tepCoSu(MinecraftServer s) throws IOException {
		Map<String, String> m = new TreeMap<>();
		Path goc = s.getWorldPath(LevelResource.ROOT).resolve("quantri");
		if (!Files.isDirectory(goc)) return m;
		try (var ds = Files.newDirectoryStream(goc, "cosu*")) {
			for (Path p : ds) m.put(p.getFileName().toString(), Files.size(p) + " " + Files.getLastModifiedTime(p));
		}
		return m;
	}

	private static void hen(MinecraftServer s) {
		ServerLevel w = s.overworld();
		BlockPos sinh = w.getRespawnData().pos();
		BlockPos san = new BlockPos(sinh.getX() - 320, 200, sinh.getZ() + 320);
		Supplier<ServerPlayer> ai = () -> s.getPlayerList().getPlayerByName(TEN);
		UUID[] id = new UUID[1];
		Path[] tam = new Path[1];
		boolean[] cu = new boolean[2];
		boolean[] daDoc = new boolean[1];
		Path tepThat = SoSu.tep, tepDtThat = SoSu.tepDiTich;
		SoSu.So soThat = SoSu.so;
		String daGhiThat = SoSu.daGhi, daGhiDtThat = SoSu.daGhiDiTich;
		QuetDiTich.Kho[] khoThat = new QuetDiTich.Kho[1];
		BlockPos sinhThat = QuetDiTich.sinh;
		boolean chiDemThat = QuetDiTich.chiDem, soatThat = QuetDiTich.soatLai;
		var vungThat = SoVung.cacVung;
		var mayThat = SoVung.hopMay;
		var ctThat = SoVung.hopCongTrinh;
		var loThat = SoVung.loNha;
		CU.clear();

		DON.add(buoc(() -> {
			QuetDiTich.dung();
			if (khoThat[0] != null) QuetDiTich.kho = khoThat[0];
			QuetDiTich.sinh = sinhThat;
			QuetDiTich.chiDem = chiDemThat;
			QuetDiTich.soatLai = soatThat;
			SoSu.tep = tepThat;
			SoSu.tepDiTich = tepDtThat;
			SoSu.so = soThat;
			SoSu.daGhi = daGhiThat;
			SoSu.daGhiDiTich = daGhiDtThat;
			CauHinh.doc(DqCoSu.tepCauHinh());
			SoVung.cacVung = vungThat;
			SoVung.hopMay = mayThat;
			SoVung.hopCongTrinh = ctThat;
			SoVung.loNha = loThat;
			for (String he : List.of("thuCoSuA", "thuCoSuB")) SoVung.khai(he, List.of());
			CU.forEach((p, st) -> w.setBlock(p, st, 18));
			CU.clear();
			ServerPlayer p = ai.get();
			if (p != null) {
				id[0] = p.getUUID();
				((AttachmentTarget) p).removeAttached((AttachmentType<?>) truong(HoSo.class, "LOAI").get(null));
				lenhMc(s, "player " + TEN + " kill");
			}
			if (daDoc[0]) {
				CongTac.dat("cosu", true); // khoá con chỉ ghi đúng nghĩa khi khoá cha bật
				CongTac.dat("cosu.phap", cu[1]);
				CongTac.dat("cosu", cu[0]);
			}
		}));
		DON.add(doi("nguoi gia ra", 200, () -> ai.get() == null));
		DON.add(buoc(() -> {
			if (id[0] != null) {
				((Map<?, ?>) truong(HoSo.class, "BANG").get(null)).remove(id[0]);
				Files.deleteIfExists(s.getWorldPath(LevelResource.ROOT).resolve("quantri/ho-so/ban-sao/" + id[0] + ".json"));
			}
			if (tam[0] != null) {
				try (var ds = Files.newDirectoryStream(tam[0])) {
					for (Path f : ds) Files.delete(f);
				}
				Files.delete(tam[0]);
			}
			LOG.info("[Thu] TONG: {} dat, {} hong", dat, hong);
		}));

		lam(() -> {
			cu[0] = CongTac.bat("cosu");
			CongTac.dat("cosu", true);
			cu[1] = CongTac.bat("cosu.phap");
			daDoc[0] = true;
			khoThat[0] = QuetDiTich.kho;
			Method macDinh = CongTac.class.getDeclaredMethod("macDinh", String.class);
			macDinh.setAccessible(true);
			List<?> khoa = (List<?>) truong(CongTac.class, "KHOA").get(null);
			boolean tat = !(boolean) macDinh.invoke(null, "cosu") && !(boolean) macDinh.invoke(null, "cosu.phap");
			kiem("hai khoa tat san", tat && khoa.containsAll(List.of("cosu", "cosu.phap")), tat);
			CongTac.dat("cosu.phap", true);
			boolean truoc = CongTac.bat("cosu.phap");
			CongTac.dat("cosu", false);
			kiem("tat cha thi cosu.phap tat theo", truoc && !CongTac.bat("cosu.phap"), truoc);
		});
		cho(5);
		lam(() -> lenhMc(s, "save-all flush"));
		cho(40);

		// quét đĩa thật khi hệ tắt
		int[] nap = new int[1];
		List<Map<String, String>> tep = new ArrayList<>();
		lam(() -> {
			QuetDiTich.dung();
			QuetDiTich.kho = new QuetDiTich.Kho();
			QuetDiTich.tenLuong = "";
			tep.add(tepCoSu(s));
			nap[0] = w.getChunkSource().getLoadedChunksCount();
			lenhMc(s, "dq15-cosu dem");
		});
		VIEC.add(doi("quet dia that", 12_000, () -> QuetDiTich.kho.xong && !QuetDiTich.dangQuet()));
		lam(() -> {
			QuetDiTich.BangDem b = QuetDiTich.bang();
			int sau = w.getChunkSource().getLoadedChunksCount();
			String luong = QuetDiTich.tenLuong;
			kiem("quet dia that: co chunk du, 0 loi, khong nap them, khong tren luong server",
				b.chunkDu() >= 1 && QuetDiTich.kho.loi == 0 && sau == nap[0] && luong.equals("cosu-quet") && !luong.equals(Thread.currentThread().getName()),
				b.chunkDu() + " chunk, " + QuetDiTich.kho.loi + " loi, nap " + nap[0] + " -> " + sau + ", luong " + luong);
			lenhMc(s, "dq15-cosu dem");
			lenhMc(s, "player " + TEN + " spawn at " + (san.getX() + 0.5) + " " + (san.getY() + 1) + " " + (san.getZ() + 0.5) + " facing 0 0 in minecraft:overworld in survival");
		});
		VIEC.add(doi("nguoi gia vao", 400, () -> ai.get() != null));
		lam(() -> {
			for (int x = -3; x <= 3; x++) {
				for (int z = -3; z <= 3; z++) datKhoi(w, san.offset(x, 0, z), Blocks.STONE.defaultBlockState());
			}
			ServerPlayer p = ai.get();
			id[0] = p.getUUID();
			p.teleportTo(san.getX() + 0.5, san.getY() + 1, san.getZ() + 0.5);
			// lượt chạy trước có thể để giường lại ngay sân thử
			lenhMc(s, "spawnpoint " + TEN + " " + (san.getX() + 5000) + " 200 " + san.getZ());
			lenhMc(s, "dq15-cosu dem");
			lenhMc(s, "save-all flush");
		});
		cho(40);
		lam(() -> {
			Method cay = HoSo.class.getDeclaredMethod("cay", ServerPlayer.class);
			cay.setAccessible(true);
			String hoSo = cay.invoke(null, ai.get()).toString();
			Map<String, String> sau = tepCoSu(s);
			kiem("cosu tat, chay dem: khong tao hay sua tep cosu*.json, ho so khong co khoa cosu", sau.equals(tep.getFirst()) && SoSu.so == soThat && !hoSo.contains("cosu"), sau.keySet() + " " + hoSo);
		});

		lam(TuKiemCoSuNen::cauHinh);
		lam(TuKiemCoSuNen::bocGia);
		lam(() -> bocThat(w));

		// quét nguồn giả, ngắt sau vùng 1, ghi ra tệp tạm rồi chạy tiếp
		List<int[]> vung = List.of(new int[] {0, 0}, new int[] {1, 0}, new int[] {-1, 2});
		String[] motMach = new String[1];
		lam(() -> {
			tam[0] = Files.createTempDirectory("dq-cosu");
			QuetDiTich.Kho a = new QuetDiTich.Kho();
			QuetDiTich.chay(TuKiemCoSuNen::chunkGia, vung, java.util.Set.of(), v -> 0, m -> QuetDiTich.gop(a, m), () -> false, () -> {});
			motMach[0] = tom(a);

			QuetDiTich.Kho b = new QuetDiTich.Kho();
			int[] xong = {0};
			boolean het = QuetDiTich.chay(TuKiemCoSuNen::chunkGia, vung, java.util.Set.of(), v -> 0, m -> {
				QuetDiTich.gop(b, m);
				xong[0]++;
			}, () -> xong[0] >= 1, () -> {});
			kiem("ngat sau vung 1: bao chua het, chi co 1 vung", !het && b.vungXong.size() == 1, het + " " + b.vungXong);
			SoSu.tep = tam[0].resolve("cosu.json");
			SoSu.tepDiTich = tam[0].resolve("cosu-ditich.json");
			SoSu.so = new SoSu.So();
			SoSu.daGhi = "";
			SoSu.daGhiDiTich = "";
			QuetDiTich.kho = b;
			SoSu.luu();
		});
		VIEC.add(doi("so di tich ghi xong", 200, () -> Files.exists(tam[0].resolve("cosu-ditich.json"))));
		lam(() -> {
			QuetDiTich.kho = new QuetDiTich.Kho();
			SoSu.docDiTich();
			QuetDiTich.Kho k = QuetDiTich.kho;
			QuetDiTich.chay(TuKiemCoSuNen::chunkGia, vung, new LinkedHashSet<>(k.vungXong), v -> 0, m -> QuetDiTich.gop(k, m), () -> false, () -> {});
			kiem("quet tiep sau khi ngat ra dung bang nhu chay mot mach", tom(k).equals(motMach[0]) && !k.ds.isEmpty() && k.dang > 0, k.ds.size() + " di tich, " + k.dang + " do");

			// sổ di tích hỏng
			Files.writeString(SoSu.tepDiTich, "{hong");
			QuetDiTich.kho = new QuetDiTich.Kho();
			SoSu.docDiTich();
			boolean coHong = Files.exists(tam[0].resolve("cosu-ditich.json.hong"));
			kiem("so di tich hong: doi ten .hong, he khong ngung, quet lai tu dau", coHong && !SoSu.so.ngung && QuetDiTich.kho.vungXong.isEmpty(), coHong + " " + SoSu.so.ngung);
		});

		// cờ đổi: chỉ mã hoá sổ di tích khi kho đã đổi
		QuetDiTich.Thay them = new QuetDiTich.Thay("thu:co_doi", 9, 9, new int[] {144, 60, 144, 150, 70, 150});
		lam(() -> {
			QuetDiTich.kho = new QuetDiTich.Kho();
			SoSu.daGhiDiTich = "";
			int truoc = SoSu.demMaDiTich;
			QuetDiTich.them(9, 9, List.of(them));
			SoSu.luu();
			int lan1 = SoSu.demMaDiTich;
			SoSu.luu();
			QuetDiTich.them(9, 9, List.of(new QuetDiTich.Thay("thu:co_doi", 9, 9, them.hop().clone())));
			SoSu.luu();
			kiem("so di tich khong doi thi luu() khong dung lai chuoi di tich", lan1 == truoc + 1 && SoSu.demMaDiTich == lan1, truoc + " " + lan1 + " " + SoSu.demMaDiTich);
		});
		cho(40);
		lam(() -> {
			Path ghiRa = tam[0].resolve("cosu-ditich.json");
			String chu = Files.exists(ghiRa) ? Files.readString(ghiRa) : "";
			kiem("them mot di tich roi luu() thi tep co di tich do", chu.contains("thu:co_doi"), chu.length());
			SoSu.tepDiTich = null;
		});

		lam(() -> vungLoi(vung));
		lam(() -> vungDoi(tam[0]));

		lam(TuKiemCoSuNen::loc);
		lam(TuKiemCoSuNen::chunkMoi);
		lam(TuKiemCoSuNen::boNho);
		lam(() -> soVung(w, san));
		lam(() -> vuong(s, w, san.above(), ai.get()));
		VIEC.add(i -> i >= 2);
		lam(() -> {
			lenhMc(s, "spawnpoint " + TEN + " " + (san.getX() + 5000) + " 200 " + san.getZ());
			SoVung.khai("thuCoSuA", List.of(new SoVung.Vung("minecraft:overworld", san.getX(), san.getZ(), 16, Map.of(SoVung.Loai.LANG, 1.0)),
				new SoVung.Vung("minecraft:the_nether", san.getX(), san.getZ(), 16, Map.of(SoVung.Loai.LANG, 1.0))));
			BlockPos o = san.above();
			boolean coMixin = Arrays.stream(NaturalSpawner.class.getDeclaredMethods()).anyMatch(m -> m.getName().contains("dqchung$datLang"));
			kiem("mixin Dat Lang da ap vao NaturalSpawner", coMixin, coMixin);
			boolean ngoai = SoVung.chanSinh(w, MobCategory.MONSTER, o);
			boolean thu = SoVung.chanSinh(w, MobCategory.CREATURE, o);
			boolean nether = SoVung.chanSinh(s.getLevel(Level.NETHER), MobCategory.MONSTER, o);
			kiem("chanSinh: ngoai troi chan; thu khong chan; Nether khong chan", ngoai && !thu && !nether, ngoai + " " + thu + " " + nether);
			for (int x = -3; x <= 3; x++) {
				for (int z = -3; z <= 3; z++) datKhoi(w, san.offset(x, 4, z), Blocks.STONE.defaultBlockState());
			}
		});
		cho(40);
		lam(() -> {
			boolean mai = SoVung.chanSinh(w, MobCategory.MONSTER, san.above());
			kiem("chanSinh: duoi mai khong chan", !mai && !w.canSeeSky(san.above()), mai);
			SoVung.khai("thuCoSuA", List.of());
			BlockPos tren = san.above(6);
			boolean khong = SoVung.chanSinh(w, MobCategory.MONSTER, tren);
			kiem("chanSinh: khong vung nao thi khong chan", !khong && w.canSeeSky(tren), khong);
		});

		lam(TuKiemCoSuNen::rap);

		// sổ vụ án
		SoSu.So mau = new SoSu.So();
		lam(() -> {
			dienSo(mau);
			SoSu.tep = tam[0].resolve("cosu.json");
			SoSu.so = mau;
			SoSu.daGhi = "";
			SoSu.luu();
		});
		VIEC.add(doi("so ghi xong", 200, () -> Files.exists(tam[0].resolve("cosu.json"))));
		lam(() -> {
			SoSu.doc();
			SoSu.So d = SoSu.so;
			boolean khop = !d.ngung && d != mau && SoSu.ghi(d).equals(SoSu.ghi(mau)) && d.vu.size() == 4
				&& d.vu.stream().map(v -> v.tt).toList().equals(List.of(SoSu.TrangThai.values())) && d.vu.get(2).cx == -1500
				&& d.ten.containsValue("Tên Có Dấu") && new BlockPos(-7, -3, -9).equals(d.di.values().iterator().next().hoKhai);
			kiem("so luu roi doc bang nhau (ten co dau, toa do am, ca bon trang thai)", khop, SoSu.ghi(d));

			Files.writeString(SoSu.tep, "{hong");
			SoSu.doc();
			boolean coHong = Files.exists(tam[0].resolve("cosu.json.hong")), ngung = SoSu.so.ngung;
			SoSu.so.phut = 5;
			SoSu.luu();
			kiem("so hong: co .hong, ngung", coHong && ngung, coHong + " " + ngung);
		});
		cho(40);
		lam(() -> {
			boolean khongGhi = !Files.exists(SoSu.tep) && Files.readString(tam[0].resolve("cosu.json.hong")).equals("{hong");
			SoSu.doc();
			kiem("so hong: khong ghi de, mo lai van ngung", khongGhi && SoSu.so.ngung, khongGhi + " " + SoSu.so.ngung);
		});
		lam(TuKiemCoSuNen::sangDon);
	}

	private static void datKhoi(ServerLevel w, BlockPos p, BlockState st) {
		CU.putIfAbsent(p, w.getBlockState(p));
		w.setBlock(p, st, 18);
	}

	private static void cauHinh() throws IOException {
		Path tam = Files.createTempDirectory("dq-cosu-ch");
		Path tep = tam.resolve("dq-cosu.json");
		try {
			CauHinh.doc(tep);
			boolean thieu = CauHinh.toiThieu == 6 && CauHinh.banKinh == 4000 && CauHinh.ho.size() == 7 && Arrays.equals(CauHinh.ttLuan, new int[] {200, 140, 110});
			Files.writeString(tep, "{\"toiThieu\":0,\"banKinh\":\"xa\",\"ttLuan\":[1,2],\"cachDiTich\":120,\"ho\":[\"thap\",5]}");
			CauHinh.doc(tep);
			boolean rieng = CauHinh.cachDiTich == 120 && CauHinh.toiThieu == 6 && CauHinh.banKinh == 4000 && CauHinh.ho.size() == 7 && CauHinh.ttLuan.length == 3;
			Files.writeString(tep, "{hong");
			CauHinh.doc(tep);
			boolean hongTep = CauHinh.cachDiTich == 96;
			kiem("cau hinh: thieu tep, khoa hong ra mac dinh", thieu && rieng && hongTep, thieu + " " + rieng + " " + hongTep);
		} finally {
			Files.deleteIfExists(tep);
			Files.delete(tam);
			CauHinh.doc(Path.of("khong-co-tep-nay"));
		}
	}

	private static CompoundTag manh(int... bb) {
		CompoundTag t = new CompoundTag();
		t.putIntArray("BB", bb);
		return t;
	}

	private static CompoundTag chunk(String khoa, String trangThai, String ct, CompoundTag... manh) {
		ListTag con = new ListTag();
		for (CompoundTag m : manh) con.add(m);
		CompoundTag st = new CompoundTag();
		st.put("Children", con);
		CompoundTag starts = new CompoundTag();
		starts.put(ct, st);
		CompoundTag cau = new CompoundTag();
		cau.put("starts", starts);
		CompoundTag c = new CompoundTag();
		c.putString(khoa, trangThai);
		c.put("structures", cau);
		return c;
	}

	private static void bocGia() {
		CompoundTag a = manh(0, 60, 5, 10, 70, 9), b = manh(-4, 62, 8, 3, 90, 20);
		QuetDiTich.Thay[] r = QuetDiTich.boc(chunk("status", "minecraft:full", "a:b", a, b), 1, -2);
		boolean dung = r != null && r.length == 1 && r[0].ct().equals("a:b") && r[0].cx() == 1 && r[0].cz() == -2 && Arrays.equals(r[0].hop(), new int[] {-4, 60, 5, 10, 90, 20});
		kiem("boc chunk gia: full co 2 manh ra 1 cong trinh, hop gop dung", dung, r == null ? null : Arrays.toString(r));
		var f = QuetDiTich.boc(chunk("status", "minecraft:features", "a:b", a), 0, 0);
		kiem("trang thai features: null", f == null, f);
		var rong = QuetDiTich.boc(chunk("status", "minecraft:full", "a:b"), 0, 0);
		kiem("Children rong: 0", rong != null && rong.length == 0, rong == null ? null : rong.length);
		var hoa = QuetDiTich.boc(chunk("Status", "minecraft:full", "a:b", a), 0, 0);
		kiem("khoa Status viet hoa: van doc", hoa != null && hoa.length == 1, hoa == null ? null : hoa.length);
	}

	private static StructurePiece manhGame(BoundingBox hop) {
		return new StructurePiece(StructurePieceType.SHIPWRECK_PIECE, 0, hop) {
			@Override
			protected void addAdditionalSaveData(StructurePieceSerializationContext c, CompoundTag t) {}

			@Override
			public void postProcess(WorldGenLevel l, net.minecraft.world.level.StructureManager m, ChunkGenerator g, net.minecraft.util.RandomSource r, BoundingBox b, ChunkPos c, BlockPos p) {}
		};
	}

	private static void bocThat(ServerLevel w) throws Exception {
		var ct = w.registryAccess().lookupOrThrow(Registries.STRUCTURE).getValue(Identifier.parse("minecraft:shipwreck"));
		StructureStart st = new StructureStart(ct, new ChunkPos(3, -4), 0,
			new PiecesContainer(List.of(manhGame(new BoundingBox(48, 60, -64, 60, 70, -50)), manhGame(new BoundingBox(40, 55, -60, 50, 65, -40)))));
		// hàm của game gói mục "structures" khi lưu chunk: id công trình là khoá của "starts", không nằm trong createTag
		Method goi = SerializableChunkData.class.getDeclaredMethod("packStructureData", StructurePieceSerializationContext.class, ChunkPos.class, Map.class, Map.class);
		goi.setAccessible(true);
		CompoundTag c = new CompoundTag();
		c.putString("status", "minecraft:full");
		c.put("structures", (CompoundTag) goi.invoke(null, StructurePieceSerializationContext.fromLevel(w), new ChunkPos(3, -4), Map.of(ct, st), Map.of()));
		int[] hop = {40, 55, -64, 60, 70, -40};
		var r = QuetDiTich.boc(c, 3, -4);
		var n = QuetDiTich.tuStart("minecraft:shipwreck", st, 3, -4);
		kiem("boc StructureStart that do game ma hoa ra dung id va hop",
			r != null && r.length == 1 && r[0].ct().equals("minecraft:shipwreck") && Arrays.equals(r[0].hop(), hop) && n != null && Arrays.equals(n.hop(), hop),
			r == null ? null : Arrays.stream(r).map(x -> x.ct() + Arrays.toString(x.hop())).toList());
	}

	/** Chunk giả tất định: phần lớn không có, một ít dở, một ít đủ, vài cái có công trình. */
	private static CompoundTag chunkGia(int cx, int cz) {
		int h = Math.floorMod(cx * 31 + cz * 17, 97);
		if (h > 20) return null;
		if (h > 15) return chunk("status", "minecraft:features", "a:b");
		if (h > 1) return chunk("status", "minecraft:full", "a:b");
		return chunk("status", "minecraft:full", "a:c", manh(cx * 16, 60, cz * 16, cx * 16 + 9, 70, cz * 16 + 9));
	}

	private static String tom(QuetDiTich.Kho k) {
		Map<String, String> ds = new TreeMap<>(), du = new TreeMap<>();
		k.ds.forEach((ten, t) -> ds.put(ten, Arrays.toString(t.hop())));
		k.du.forEach((ten, a) -> du.put(ten, Arrays.toString(a)));
		return new java.util.TreeSet<>(k.vungXong) + " " + ds + " " + du + " " + k.dang;
	}

	/** Một chunk của vùng 1,0 đọc lỗi. */
	private static void vungLoi(List<int[]> vung) {
		QuetDiTich.Kho k = new QuetDiTich.Kho();
		QuetDiTich.chay((cx, cz) -> {
			if (cx == 32 && cz == 0) throw new IOException("loi gia cua bai thu");
			return chunkGia(cx, cz);
		}, vung, java.util.Set.of(), v -> 7, m -> QuetDiTich.gop(k, m), () -> false, () -> {});
		boolean lan1 = k.vungXong.equals(java.util.Set.of("0,0", "-1,2")) && k.vungLoi.equals(java.util.Set.of("1,0")) && !k.moc.containsKey("1,0");
		QuetDiTich.chay(TuKiemCoSuNen::chunkGia, vung, QuetDiTich.boQua(k.vungXong, k.moc, Map.of(), false, Map.of()), v -> 7, m -> QuetDiTich.gop(k, m), () -> false, () -> {});
		boolean lan2 = k.vungXong.contains("1,0") && k.vungLoi.isEmpty();
		boolean tran = QuetDiTich.boQua(java.util.Set.of(), Map.of(), Map.of(), false, Map.of("1,0", 3)).contains("1,0")
			&& QuetDiTich.boQua(java.util.Set.of(), Map.of(), Map.of(), false, Map.of("1,0", 2)).isEmpty();
		kiem("vung doc loi khong vao vungXong, luot sau thu lai, qua tran thi thoi", lan1 && lan2 && tran, lan1 + " " + lan2 + " " + tran);
	}

	/** Tệp vùng giả trong thư mục tạm: đổi giờ sửa một tệp, và đọc sổ cũ chưa có mốc. */
	private static void vungDoi(Path tam) throws IOException {
		Path r0 = Files.createFile(tam.resolve("r.0.0.mca")), r1 = Files.createFile(tam.resolve("r.1.0.mca"));
		List<int[]> vung = QuetDiTich.lietKe(tam);
		QuetDiTich.Kho k = new QuetDiTich.Kho();
		QuetDiTich.chay(TuKiemCoSuNen::chunkGia, vung, java.util.Set.of(), v -> QuetDiTich.moc(tam, v), m -> QuetDiTich.gop(k, m), () -> false, () -> {});
		Files.setLastModifiedTime(r1, java.nio.file.attribute.FileTime.fromMillis(Files.getLastModifiedTime(r1).toMillis() + 10_000));
		Map<String, Long> dia = new LinkedHashMap<>();
		for (int[] v : vung) dia.put(v[0] + "," + v[1], QuetDiTich.moc(tam, v));
		var soat = QuetDiTich.boQua(k.vungXong, k.moc, dia, true, Map.of());
		var thuong = QuetDiTich.boQua(k.vungXong, k.moc, dia, false, Map.of());
		kiem("bat lai he: chi doc lai vung co gio sua khac", vung.size() == 2 && Files.exists(r0) && soat.equals(java.util.Set.of("0,0")) && thuong.size() == 2, soat + " " + thuong);

		QuetDiTich.kho = k;
		k.xong = true;
		QuetDiTich.batLai(false);
		boolean du = k.xong;
		QuetDiTich.batLai(true);
		kiem("du vu thi khong quet; con kich ban thi hen quet lai", du && !k.xong && QuetDiTich.soatLai, du + " " + k.xong + " " + QuetDiTich.soatLai);

		Path cu = tam.resolve("cosu-ditich.json");
		Files.writeString(cu, "{\"v\":1,\"vungXong\":[\"0,0\"],\"ds\":[],\"du\":{},\"dang\":3}");
		SoSu.tepDiTich = cu;
		QuetDiTich.kho = new QuetDiTich.Kho();
		SoSu.docDiTich();
		QuetDiTich.Kho doc = QuetDiTich.kho;
		kiem("so di tich cu chua co moc: doc duoc, moc coi nhu 0", Files.exists(cu) && doc.vungXong.equals(java.util.Set.of("0,0")) && doc.moc.isEmpty()
			&& QuetDiTich.boQua(doc.vungXong, doc.moc, dia, true, Map.of()).isEmpty(), doc.vungXong + " " + doc.moc);
		SoSu.tepDiTich = null;
	}

	private static void loc() {
		Map<String, QuetDiTich.Ct> them = new LinkedHashMap<>();
		them.put("thu:tot", new QuetDiTich.Ct("Tốt", 2, "thap"));
		them.put("thu:cap3", new QuetDiTich.Ct("Cấp ba", 3, "thap"));
		them.put("thu:lang", new QuetDiTich.Ct("Làng", 1, "lang"));
		them.put("thu:ocean_thap", new QuetDiTich.Ct("Biển", 1, "thap"));
		them.put("thu:bo_di", new QuetDiTich.Ct("Loại trừ", 1, "thap"));
		List<String> loaiTru = CauHinh.loaiTru;
		QuetDiTich.kho = new QuetDiTich.Kho();
		QuetDiTich.sinh = BlockPos.ZERO;
		try {
			QuetDiTich.BANG.putAll(them);
			CauHinh.loaiTru = List.of("thu:bo*");
			int i = 0;
			for (String ct : them.keySet()) {
				int cx = 20 * ++i;
				QuetDiTich.them(cx, 0, List.of(new QuetDiTich.Thay(ct, cx, 0, new int[] {cx * 16, 60, 0, cx * 16 + 8, 70, 8})));
			}
			List<String> ra = QuetDiTich.dungDuoc().stream().map(QuetDiTich.Thay::ct).toList();
			kiem("loc: cap 3 bi bo", ra.contains("thu:tot") && !ra.contains("thu:cap3"), ra);
			kiem("loc: ho lang bi bo", ra.contains("thu:tot") && !ra.contains("thu:lang"), ra);
			kiem("loc: ma co ocean bi bo", ra.contains("thu:tot") && !ra.contains("thu:ocean_thap"), ra);
			kiem("loc: loaiTru bi bo", ra.contains("thu:tot") && !ra.contains("thu:bo_di"), ra);
		} finally {
			them.keySet().forEach(QuetDiTich.BANG::remove);
			CauHinh.loaiTru = loaiTru;
		}
	}

	private static void chunkMoi() {
		QuetDiTich.kho = new QuetDiTich.Kho();
		var t = new QuetDiTich.Thay("a:b", 5, -6, new int[] {80, 60, -96, 90, 70, -80});
		boolean truoc = QuetDiTich.chunkDu(5, -6);
		boolean lan1 = QuetDiTich.them(5, -6, List.of(t));
		boolean lan2 = QuetDiTich.them(5, -6, List.of(new QuetDiTich.Thay("a:b", 5, -6, t.hop().clone())));
		kiem("chunk nap them di tich moi: vao so mot lan, nap lai khong nhan doi",
			!truoc && lan1 && !lan2 && QuetDiTich.kho.ds.size() == 1 && QuetDiTich.chunkDu(5, -6) && !QuetDiTich.chunkDu(6, -6), lan1 + " " + lan2 + " " + QuetDiTich.kho.ds.size());
	}

	private static void themThu(int cx, int cz) {
		QuetDiTich.them(cx, cz, List.of(new QuetDiTich.Thay("thu:nho", cx, cz, new int[] {cx * 16, 60, cz * 16, cx * 16 + 8, 70, cz * 16 + 8})));
	}

	private static void boNho() {
		int cach = CauHinh.cachDiTich;
		QuetDiTich.kho = new QuetDiTich.Kho();
		QuetDiTich.sinh = BlockPos.ZERO;
		try {
			QuetDiTich.BANG.put("thu:nho", new QuetDiTich.Ct("Thử", 1, "thap"));
			themThu(20, 0);
			int truoc = QuetDiTich.demTinhLoc;
			var a = QuetDiTich.dungDuoc();
			var b = QuetDiTich.dungDuoc();
			kiem("dungDuoc hai lan khong doi kho: lan hai khong tinh lai, cung noi dung", QuetDiTich.demTinhLoc == truoc + 1 && a.size() == 1 && a.equals(b),
				(QuetDiTich.demTinhLoc - truoc) + " " + a.size());
			themThu(40, 0);
			int hai = QuetDiTich.dungDuoc().size();
			CauHinh.cachDiTich = 400;
			int mot = QuetDiTich.dungDuoc().size();
			kiem("them di tich hay doi cachDiTich thi ket qua doi ngay", hai == 2 && mot == 1, hai + " " + mot);

			CauHinh.cachDiTich = cach;
			// lưới 100 khối, trong bán kính: không cái nào bị loại nên phép lọc khoảng cách chạy nặng nhất.
			// Đo ba lần trên ba kho mới dựng (lần đầu còn tính cả lúc JVM chưa biên dịch nóng), lấy lần nhanh nhất.
			int lan = QuetDiTich.demTinhLoc, n = 0;
			double ms = Double.MAX_VALUE;
			for (int lap = 0; lap < 3; lap++) {
				QuetDiTich.kho = new QuetDiTich.Kho();
				for (int i = 0; i < 5000; i++) themThu((i % 72 - 36) * 100 / 16, (i / 72 - 35) * 100 / 16);
				long tu = System.nanoTime();
				n = QuetDiTich.dungDuoc().size();
				ms = Math.min(ms, (System.nanoTime() - tu) / 1e6);
			}
			kiem("tinh that voi 5.000 cong trinh gia khong qua 50 ms", QuetDiTich.kho.ds.size() == 5000 && QuetDiTich.demTinhLoc == lan + 3 && n > 1000 && ms <= 50,
				ms + " ms, " + n + "/" + QuetDiTich.kho.ds.size());
		} finally {
			QuetDiTich.BANG.remove("thu:nho");
			CauHinh.cachDiTich = cach;
		}
	}

	private static void soVung(ServerLevel w, BlockPos san) {
		String c = "minecraft:overworld";
		int x = san.getX(), z = san.getZ();
		SoVung.khai("thuCoSuA", List.of(new SoVung.Vung(c, x, z, 10, Map.of(SoVung.Loai.TAM_VOI, 2.0))));
		SoVung.khai("thuCoSuB", List.of(new SoVung.Vung(c, x, z, 10, Map.of(SoVung.Loai.TAM_VOI, 1.0))));
		double hai = SoVung.manh(c, x, z, SoVung.Loai.TAM_VOI), mep = SoVung.manh(c, x + 10, z, SoVung.Loai.TAM_VOI), ngoai = SoVung.manh(c, x + 11, z, SoVung.Loai.TAM_VOI);
		SoVung.khai("thuCoSuA", List.of());
		double mot = SoVung.manh(c, x, z, SoVung.Loai.TAM_VOI);
		SoVung.khai("thuCoSuB", List.of());
		kiem("SoVung: hai he 2 va 1 lay 2; rut he manh con 1; mep tinh vao, ngoai mot khoi 0", hai == 2 && mot == 1 && mep == 2 && ngoai == 0, hai + " " + mot + " " + mep + " " + ngoai);
	}

	private static void vuong(MinecraftServer s, ServerLevel w, BlockPos o, ServerPlayer p) {
		int x = o.getX(), z = o.getZ(), le = 24;
		SoVung.cacVung = c -> List.of();
		SoVung.hopMay = c -> List.of();
		SoVung.hopCongTrinh = c -> List.of();
		SoVung.loNha = List::of;
		BlockPos vua = o.offset(le, 0, 0), xa = o.offset(le + 1, 0, 0);
		// hỏi từ điểm cách mép đúng le rồi le+1
		SoVung.cacVung = c -> List.<int[]>of(new int[] {x - 4, z - 4, x, z});
		haiCau(w, "vung bao ve", vua, xa, le);
		SoVung.cacVung = c -> List.of();
		SoVung.hopMay = c -> List.<int[]>of(new int[] {x - 4, 0, z - 4, x, 250, z});
		haiCau(w, "hop may", vua, xa, le);
		SoVung.hopMay = c -> List.of();
		SoVung.hopCongTrinh = c -> List.<int[]>of(new int[] {x - 4, 0, z - 4, x, 250, z});
		haiCau(w, "cong trinh", vua, xa, le);
		SoVung.hopCongTrinh = c -> List.of();
		SoVung.loNha = () -> List.<int[]>of(new int[] {x, o.getY(), z});
		haiCau(w, "lo Mai Am", vua, xa, le);
		SoVung.loNha = List::of;
		lenhMc(s, "spawnpoint " + TEN + " " + x + " " + o.getY() + " " + z);
		haiCau(w, "giuong", vua, xa, le);
	}

	private static void haiCau(ServerLevel w, String ten, BlockPos vua, BlockPos xa, int le) {
		String co = SoVung.vuong(w, vua, le), khong = SoVung.vuong(w, xa, le);
		kiem("vuong " + ten + ": cach dung le thi co ly do, le+1 thi null", co != null && khong == null, co + " / " + khong);
	}

	private static void rap() {
		SoSu.Vu v = new SoSu.Vu();
		v.ma = "thu";
		v.loi.put("A", "Tháp Gió");
		v.tham.put("m1", new LinkedHashMap<>(Map.of("vet", "một lớp tro dày")));
		String du = KichBan.rap("Ở {A} có {vet}.", v, "m1");
		boolean nem = false;
		try {
			KichBan.rap("Ở {A} có {vet}.", v, null);
		} catch (IllegalStateException e) {
			nem = true;
		}
		kiem("rap: du cho trong thi thay, thieu thi nem loi", du.equals("Ở Tháp Gió có một lớp tro dày.") && nem, du + " " + nem);
		kiem("nap du 4 kich ban va chung.json", KichBan.tatCa().size() >= 4 && KichBan.chung().nuoc().size() == 4, KichBan.tatCa().stream().map(KichBan.Bo::ma).toList());
	}

	private static void dienSo(SoSu.So so) {
		UUID a = UUID.randomUUID();
		so.phut = 1234;
		so.kinhDo.put("thoda", "1,-2@a:b");
		SoSu.DiTich d = new SoSu.DiTich();
		d.id = "1,-2@a:b";
		d.ct = "a:b";
		d.ten = "Tháp Gió Đôi";
		d.ho = "thap";
		d.mx = -100;
		d.mz = -200;
		d.hop = new int[] {-108, -3, -208, -92, 70, -192};
		d.nuoc = "thoda";
		d.hoKhai = new BlockPos(-7, -3, -9);
		d.lan = 2;
		so.di.put(d.id, d);
		for (SoSu.TrangThai tt : SoSu.TrangThai.values()) {
			SoSu.Vu v = new SoSu.Vu();
			v.ma = "vu_" + tt.ordinal();
			v.kieu = "doichieu";
			v.v = 1;
			v.noi.put("A", d.id);
			v.that.put("nuoc", "thoda");
			v.luaChon.put("nuoc", List.of("chuong", "thoda"));
			v.tham.put("m1", new LinkedHashMap<>(Map.of("dau1", "dấu đục ba vạch")));
			v.tim.put("m1", new LinkedHashSet<>(List.of(a)));
			v.cx = tt == SoSu.TrangThai.LUAN ? -1500 : tt.ordinal();
			v.cz = -40;
			v.loi.put("A", d.ten);
			v.sai = 2;
			v.khoaToi = 77;
			v.tt = tt;
			v.cong.add(a);
			v.soNguoi = 1;
			v.heSai = 0.6;
			if (tt == SoSu.TrangThai.LUAN) v.hom = new BlockPos(-1500, 64, -40);
			v.xongPhut = 9;
			so.vu.add(v);
		}
		SoSu.LuatNuoc l = new SoSu.LuatNuoc();
		l.chon = "tamvoi";
		l.doiPhut = 5;
		so.luat.put("thoda", l);
		so.ten.put(a, "Tên Có Dấu");
	}
}
