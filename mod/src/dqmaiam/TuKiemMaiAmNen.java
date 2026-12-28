package dqmaiam;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import dqchung.CongTac;
import dqchung.HoSo;
import dqchung.KinhNghiem;
import dqquai.XepHang;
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
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import java.util.function.ToDoubleFunction;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Tự kiểm lát Nền của Mái Ấm, chỉ có trên server thử (cần Carpet): lệnh dq15-tukiem-maiam-nen, kết quả ở log, dòng [Thu]. */
final class TuKiemMaiAmNen {
	private static final Logger LOG = LoggerFactory.getLogger("dqmaiam");
	private static final boolean BAT = "local-test-token-000000".equals(System.getenv("BRIDGE_TOKEN"));
	private static final String TEN = "MaiAmNenThu";
	private static final List<String> KHOA = List.of("maiam", "maiam.nep", "maiam.vang", "maiam.khach");
	private static final Deque<Buoc> VIEC = new ArrayDeque<>();
	/** Các bước dọn: một bước hỏng thì bỏ phần còn lại và nhảy thẳng vào đây. */
	private static final List<Buoc> DON = new ArrayList<>();
	private static final Map<BlockPos, BlockState> CU = new LinkedHashMap<>();
	private static boolean dangDon;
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

	private TuKiemMaiAmNen() {}

	static void khoiDong() {
		if (!BAT) return;
		ServerTickEvents.END_SERVER_TICK.register(s -> {
			while (!VIEC.isEmpty()) {
				Buoc b = VIEC.peek();
				try {
					if (!b.chay(dem++)) return;
					if (VIEC.peek() == b) VIEC.poll(); // bước đã nhảy sang dọn thì hàng đã thay
				} catch (Throwable e) {
					hong++;
					LOG.error("[Thu] HONG: nem loi {}", e.toString(), e);
					if (dangDon) VIEC.poll();
					else sangDon();
				}
				dem = 0;
			}
		});
		CommandRegistrationCallback.EVENT.register((d, r, moi) -> d.register(Commands.literal("dq15-tukiem-maiam-nen")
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
		LOG.info("[Thu] {} maiam-nen: {} ({})", ok ? "DAT " : "HONG", ten, thay);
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

	private static void hen(MinecraftServer s) {
		ServerLevel w = s.overworld();
		BlockPos sinh = w.getRespawnData().pos();
		BlockPos san = new BlockPos(sinh.getX() - 8, 200, sinh.getZ() + 8);
		Supplier<ServerPlayer> ai = () -> s.getPlayerList().getPlayerByName(TEN);
		boolean[] cu = new boolean[4];
		UUID[] id = new UUID[1];
		List<ItemStack> tui = new ArrayList<>();
		Path[] tam = new Path[1];
		Path tepThat = SoNha.tep;
		SoNha.So soThat = SoNha.so;
		String daGhiThat = SoNha.daGhi;
		CU.clear();

		DON.add(buoc(() -> {
			SoNha.tep = tepThat;
			SoNha.so = soThat;
			SoNha.daGhi = daGhiThat;
			CauHinh.doc(DqMaiAm.tepCauHinh());
			CauHinh.dungBang();
			CU.forEach((p, st) -> w.setBlock(p, st, 18));
			CU.clear();
			CongTac.dat("maiam", true); // khoá con chỉ ghi đúng nghĩa khi khoá cha bật
			for (int i = 1; i < 4; i++) CongTac.dat(KHOA.get(i), cu[i]);
			CongTac.dat("maiam", cu[0]);
			ServerPlayer p = ai.get();
			if (p == null) return;
			id[0] = p.getUUID();
			var inv = p.getInventory();
			boolean khop = tui.size() == inv.getContainerSize();
			for (int i = 0; i < tui.size(); i++) {
				inv.setItem(i, tui.get(i).copy());
				khop &= ItemStack.matches(inv.getItem(i), tui.get(i));
			}
			kiem("tui do tra lai nhu cu", khop, tui.size());
			p.setExperienceLevels(0);
			p.setExperiencePoints(0);
			((AttachmentTarget) p).removeAttached((AttachmentType<?>) truong(HoSo.class, "LOAI").get(null));
			lenhMc(s, "player " + TEN + " kill");
		}));
		DON.add(doi("nguoi gia ra", 200, () -> ai.get() == null));
		DON.add(buoc(() -> {
			if (id[0] != null) {
				((Map<?, ?>) truong(HoSo.class, "BANG").get(null)).remove(id[0]);
				Path goc = s.getWorldPath(LevelResource.ROOT).resolve("quantri/ho-so");
				Files.deleteIfExists(goc.resolve("ban-sao/" + id[0] + ".json"));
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
			cu[0] = CongTac.bat("maiam");
			CongTac.dat("maiam", true);
			for (int i = 1; i < 4; i++) cu[i] = CongTac.bat(KHOA.get(i));

			Method macDinh = CongTac.class.getDeclaredMethod("macDinh", String.class);
			macDinh.setAccessible(true);
			boolean tat = true;
			for (String k : KHOA) tat &= !(boolean) macDinh.invoke(null, k);
			kiem("bon khoa tat san", tat && ((List<?>) truong(CongTac.class, "KHOA").get(null)).containsAll(KHOA), KHOA);

			for (String k : KHOA) CongTac.dat(k, true);
			boolean truoc = KHOA.stream().allMatch(CongTac::bat);
			CongTac.dat("maiam", false);
			boolean sau = KHOA.stream().noneMatch(CongTac::bat);
			kiem("tat cha thi ba khoa con tat theo", truoc && sau, truoc + " " + sau);
			// từ đây hệ tắt: nhịp của DqMaiAm không đụng vào sổ đang bị tráo
			lenhMc(s, "player " + TEN + " spawn at " + (san.getX() + 0.5) + " " + (san.getY() + 1) + " " + (san.getZ() + 0.5) + " facing 0 0 in minecraft:overworld in survival");
		});
		VIEC.add(doi("nguoi gia vao", 400, () -> ai.get() != null));
		lam(() -> {
			for (int x = -3; x <= 3; x++) {
				for (int z = -3; z <= 3; z++) {
					BlockPos o = san.offset(x, 0, z);
					CU.put(o, w.getBlockState(o));
					w.setBlock(o, Blocks.STONE.defaultBlockState(), 18);
				}
			}
			ServerPlayer p = ai.get();
			id[0] = p.getUUID();
			p.teleportTo(san.getX() + 0.5, san.getY() + 1, san.getZ() + 0.5);
			p.setGameMode(GameType.SURVIVAL);
			var inv = p.getInventory();
			for (int i = 0; i < inv.getContainerSize(); i++) tui.add(inv.getItem(i).copy());
			inv.clearContent();
		});
		VIEC.add(i -> i >= 20);

		lam(TuKiemMaiAmNen::cauHinh);
		lam(TuKiemMaiAmNen::bangTra);
		lam(() -> kinhNghiem(ai.get()));
		lam(() -> heHiem(w, san.above(), FakePlayer.get(w, new GameProfile(UUID.randomUUID(), "MaiAmNenBan"))));
		lam(() -> doBen(w, ai.get()));

		// sổ: tráo sang tệp tạm
		SoNha.So mau = new SoNha.So();
		lam(() -> {
			tam[0] = Files.createTempDirectory("dq-maiam");
			dienSo(mau);
			SoNha.tep = tam[0].resolve("maiam.json");
			SoNha.so = mau;
			SoNha.daGhi = "";
			SoNha.luu();
		});
		VIEC.add(doi("so ghi xong", 200, () -> Files.exists(tam[0].resolve("maiam.json"))));
		lam(() -> {
			SoNha.doc();
			kiem("so luu roi doc bang nhau (ten co dau, toa do am)", bangNhau(mau, SoNha.so), SoNha.ghi());
			kiem("so luu roi doc: con quang tat", java.util.Arrays.deepEquals(mau.tat.toArray(), SoNha.so.tat.toArray()), SoNha.ghi().get("tat"));

			Files.writeString(SoNha.tep, "{hong");
			SoNha.doc();
			Path hongTep = tam[0].resolve("maiam.json.hong");
			boolean coHong = Files.exists(hongTep), ngung = SoNha.so.ngung;
			SoNha.so.lo.put(1, new SoNha.Lo());
			SoNha.luu();
			kiem("so hong: co .hong, ngung", coHong && ngung, coHong + " " + ngung);
		});
		VIEC.add(i -> i >= 40);
		lam(() -> {
			boolean khongGhi = !Files.exists(SoNha.tep) && Files.readString(tam[0].resolve("maiam.json.hong")).equals("{hong");
			SoNha.doc();
			kiem("so hong: khong ghi de, mo lai van ngung", khongGhi && SoNha.so.ngung, khongGhi + " " + SoNha.so.ngung);
		});
		// lần ghi hỏng (chỗ thư mục là một tệp), sổ không đổi: lần luu sau vẫn phải ghi
		lam(() -> {
			Path chan = Files.writeString(tam[0].resolve("chan"), "");
			SoNha.So so = new SoNha.So();
			so.lo.put(1, new SoNha.Lo());
			so.tat.add(new long[] {12, 0});
			SoNha.tep = chan.resolve("maiam.json");
			SoNha.so = so;
			SoNha.daGhi = "";
			SoNha.luu();
		});
		VIEC.add(i -> i >= 40);
		lam(() -> {
			Files.delete(tam[0].resolve("chan"));
			SoNha.luu();
		});
		VIEC.add(i -> i >= 40);
		lam(() -> {
			boolean co = Files.exists(SoNha.tep);
			if (co) SoNha.doc();
			kiem("so ghi hong: lan luu sau ghi lai", co && SoNha.so.lo.size() == 1, co + " " + SoNha.so.lo.size());
			Files.deleteIfExists(SoNha.tep);
			Files.deleteIfExists(tam[0].resolve("chan"));
		});
		lam(TuKiemMaiAmNen::sangDon);
	}

	private static JsonObject jsonBac(NangLo.Bac b) {
		JsonObject o = new JsonObject();
		o.addProperty("tienNghi", b.tienNghi());
		o.addProperty("xp", b.xp());
		o.addProperty("tran", b.tran());
		o.addProperty("o", b.o());
		o.addProperty("nap", b.nap());
		o.addProperty("suc", b.suc());
		o.addProperty("mau", b.mau());
		JsonObject nop = new JsonObject();
		b.nop().forEach(nop::addProperty);
		o.add("nop", nop);
		return o;
	}

	private static void cauHinh() throws IOException {
		Path tam = Files.createTempDirectory("dq-maiam-ch");
		Path tep = tam.resolve("dq-maiam.json");
		try {
			CauHinh.doc(tep);
			List<NangLo.Bac> goc = CauHinh.bac;
			boolean thieu = CauHinh.loToiDa == 200 && goc.size() == 10 && CauHinh.dongNguoi == 1.5 && CauHinh.khachHinh.equals("nguoi");

			JsonArray chin = new JsonArray();
			for (int i = 0; i < 9; i++) chin.add(jsonBac(goc.get(i)));
			chin.get(0).getAsJsonObject().addProperty("tran", 61);
			JsonObject o = new JsonObject();
			o.add("bac", chin);
			o.addProperty("loToiDa", 0);
			o.addProperty("cachLo", "xa");
			o.addProperty("khachHinh", "ma");
			o.addProperty("keDong", 2);
			Files.writeString(tep, o.toString());
			CauHinh.doc(tep);
			boolean rieng = CauHinh.keDong == 2 && CauHinh.loToiDa == 200 && CauHinh.cachLo == 24 && CauHinh.khachHinh.equals("nguoi");
			kiem("cau hinh: thieu tep, khoa hong ra mac dinh", thieu && rieng, thieu + " " + rieng);
			boolean ca = CauHinh.bac.equals(goc);

			JsonArray muoi = chin.deepCopy();
			muoi.add(jsonBac(goc.get(9)));
			Files.writeString(tep, "{\"bac\":" + muoi + "}");
			CauHinh.doc(tep);
			boolean nhan = CauHinh.bac.get(0).tran() == 61 && CauHinh.bac.size() == 10;
			muoi.get(4).getAsJsonObject().addProperty("xp", -1);
			Files.writeString(tep, "{\"bac\":" + muoi + "}");
			CauHinh.doc(tep);
			kiem("cau hinh: bac thieu hay hong mot dong thi ca mang ve mac dinh", ca && nhan && CauHinh.bac.equals(goc), ca + " " + nhan);

			int netherite = goc.stream().mapToInt(b -> b.nop().getOrDefault("minecraft:netherite_ingot", 0)).sum();
			int xp = goc.stream().mapToInt(NangLo.Bac::xp).sum();
			kiem("tong bang bac: 6 netherite, 52700 XP", netherite == 6 && xp == 52_700, netherite + " " + xp);
			boolean tang = true;
			for (int i = 1; i < goc.size(); i++) tang &= goc.get(i).tienNghi() > goc.get(i - 1).tienNghi() && goc.get(i).tran() > goc.get(i - 1).tran();
			kiem("tien nghi, tran tang dan", tang, goc.stream().map(b -> b.tienNghi() + "/" + b.tran()).toList());
			int toiDa = CauHinh.NHOM.size() * Arrays.stream(CauHinh.diemLoai).sum();
			kiem("tien nghi bac 10 <= 126", goc.get(9).tienNghi() <= 126 && toiDa == 126, goc.get(9).tienNghi() + " / " + toiDa);
		} finally {
			Files.deleteIfExists(tep);
			Files.delete(tam);
			CauHinh.doc(Path.of("khong-co-tep-nay"));
		}
	}

	private static String nhomCua(Block b) {
		return CauHinh.traKhoi.get(b);
	}

	private static void bangTra() throws IOException {
		CauHinh.doc(Path.of("khong-co-tep-nay"));
		CauHinh.dungBang();
		Block giuong = BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace("red_bed"));
		kiem("giuong ra nhom giuong", "giuong".equals(nhomCua(giuong)) && "ghe".equals(nhomCua(Blocks.OAK_STAIRS)), nhomCua(giuong) + " " + nhomCua(Blocks.OAK_STAIRS));
		Path tam = Files.createTempDirectory("dq-maiam-nhom");
		Path tep = tam.resolve("dq-maiam.json");
		try {
			Files.writeString(tep, "{\"nhom\":{\"ban\":[\"minecraft:oak_stairs\",\"khong_co:gi\",\"Sai Id\",\"#khong_co:the\"],"
				+ "\"den\":[\"minecraft:*_stairs\",\"minecraft:*_planks\"],\"tham\":[\"minecraft:spruce_*\"],\"trung\":[\"#minecraft:stairs\"]}}");
			CauHinh.doc(tep);
			CauHinh.dungBang();
			String a = nhomCua(Blocks.OAK_STAIRS), b = nhomCua(Blocks.BIRCH_STAIRS), c = nhomCua(Blocks.SPRUCE_PLANKS);
			kiem("bang tra mot nhom moi khoi: id thang the, the thang mau, cung muc nhom truoc thang; id la bi bo",
				"ban".equals(a) && "ghe".equals(b) && "den".equals(c), a + " " + b + " " + c);
		} finally {
			Files.deleteIfExists(tep);
			Files.delete(tam);
		}
	}

	private static void kinhNghiem(ServerPlayer p) {
		p.setExperienceLevels(0);
		p.setExperiencePoints(0);
		p.giveExperiencePoints(1000);
		long a = KinhNghiem.co(p);
		boolean thieu = !KinhNghiem.tru(p, 1001) && KinhNghiem.co(p) == 1000;
		boolean du = KinhNghiem.tru(p, 400) && KinhNghiem.co(p) == 600;
		kiem("KinhNghiem: co 1000 tru 1001 thi thoi; tru 400 con 600", a == 1000 && thieu && du, a + " " + thieu + " " + du + " " + KinhNghiem.co(p));

		// cấp, điểm lẻ trong cấp, tổng XP theo bảng gốc
		int[][] ca = {{0, 3, 3}, {15, 0, 315}, {15, 10, 325}, {30, 0, 1395}, {30, 50, 1445}};
		List<String> sai = new ArrayList<>();
		for (int[] c : ca) {
			p.setExperienceLevels(c[0]);
			p.setExperiencePoints(c[1]);
			boolean ok = KinhNghiem.co(p) == c[2] && !KinhNghiem.tru(p, c[2] + 1) && KinhNghiem.co(p) == c[2] && KinhNghiem.tru(p, 1) && KinhNghiem.co(p) == c[2] - 1;
			if (!ok) sai.add(Arrays.toString(c) + " -> " + KinhNghiem.co(p));
		}
		kiem("KinhNghiem o cap 0, 15, 30 va phan le", sai.isEmpty(), sai);
		p.setExperienceLevels(0);
		p.setExperiencePoints(0);
	}

	/** Quay quaHiem thật với tỉ lệ biết trước; kết quả mỗi lượt: 0 trượt, 1 kim cương, 2 sách. */
	private static void heHiem(ServerLevel w, BlockPos cho, ServerPlayer p) throws Exception {
		Class<?> hang = Class.forName("dqquai.Hang");
		Object h = Arrays.stream(hang.getEnumConstants()).filter(x -> x.toString().equals("HUNGTHAN")).findFirst().orElseThrow();
		Method qua = XepHang.class.getDeclaredMethod("quaHiem", ServerLevel.class, Mob.class, ServerPlayer.class, hang);
		qua.setAccessible(true);
		Map<?, ?> lanHiem = (Map<?, ?>) truong(XepHang.class, "lanHiem").get(null);
		Field kc = truong(hang, "kimCuong"), sach = truong(hang, "sach"), bang = truong(hang, "sachBang");
		Object kcCu = kc.get(h), sachCu = sach.get(h), bangCu = bang.get(h);
		boolean g9 = CongTac.bat("g9"), sodo = CongTac.bat("sodo");
		ToDoubleFunction<ServerPlayer> heCu = XepHang.heHiem;
		Mob m = EntityTypes.ZOMBIE.create(w, EntitySpawnReason.COMMAND);
		m.snapTo(cho.getX() + 0.5, cho.getY(), cho.getZ() + 0.5, 0, 0);
		AABB quanh = new AABB(cho).inflate(3);
		try {
			CongTac.dat("g9", false);
			CongTac.dat("sodo", false);
			kc.set(h, 0.2);
			sach.set(h, 0.1);
			bang.set(h, Identifier.fromNamespaceAndPath("dqmaiam", "khong_co")); // bảng rỗng: trúng sách thì không thả gì
			boolean macDinh = heCu.applyAsDouble(p) == 1;
			int[][] so = new int[2][3];
			int lech = 0;
			for (int lan = 0; lan < 2; lan++) {
				if (lan == 1) XepHang.heHiem = x -> 1.5;
				RandomSource hat = RandomSource.create(7);
				for (int i = 0; i < 20_000; i++) {
					long giong = hat.nextLong();
					m.getRandom().setSeed(giong);
					lanHiem.remove(p.getUUID());
					qua.invoke(null, w, m, p, h);
					List<ItemEntity> roi = w.getEntitiesOfClass(ItemEntity.class, quanh);
					int ra = !lanHiem.containsKey(p.getUUID()) ? 0 : roi.stream().anyMatch(e -> e.getItem().is(Items.DIAMOND)) ? 1 : 2;
					roi.forEach(ItemEntity::discard);
					so[lan][ra]++;
					if (lan == 0) {
						double x = RandomSource.create(giong).nextDouble();
						if (ra != (x < 0.2 ? 1 : x < 0.2 + 0.1 ? 2 : 0)) lech++;
					}
				}
			}
			kiem("heHiem 1: 20000 luot cung hat giong ra y nhu khong co moc", macDinh && lech == 0 && so[0][1] > 0 && so[0][2] > 0, macDinh + " lech " + lech + " " + Arrays.toString(so[0]));
			double rKc = (double) so[1][1] / Math.max(1, so[0][1]), rSach = (double) so[1][2] / Math.max(1, so[0][2]);
			kiem("heHiem 1,5: so lan trung tang 1,5 (ca kim cuong lan sach)", Math.abs(rKc - 1.5) <= 0.1 && Math.abs(rSach - 1.5) <= 0.1, rKc + " " + rSach);
		} finally {
			XepHang.heHiem = heCu;
			kc.set(h, kcCu);
			sach.set(h, sachCu);
			bang.set(h, bangCu);
			lanHiem.remove(p.getUUID());
			CongTac.dat("g9", g9);
			CongTac.dat("sodo", sodo);
		}
	}

	private static void doBen(ServerLevel w, ServerPlayer p) {
		boolean coMixin = Arrays.stream(ItemStack.class.getDeclaredMethods()).anyMatch(m -> m.getName().contains("dqchung$doBen"));
		kiem("mixin do ben da ap vao ItemStack", coMixin, coMixin);
		ItemStack cuoc = new ItemStack(Items.IRON_PICKAXE);
		for (int i = 0; i < 100; i++) cuoc.hurtAndBreak(1, w, p, x -> {});
		kiem("maiam tat: 100 lan hao du 100", !CongTac.bat("maiam") && cuoc.getDamageValue() == 100, cuoc.getDamageValue());
	}

	private static void dienSo(SoNha.So so) {
		UUID a = UUID.randomUUID(), b = UUID.randomUUID();
		so.ke = 3;
		so.phut = 1234;
		SoNha.Lo l = new SoNha.Lo();
		l.id = 1;
		l.x = -120;
		l.y = -5;
		l.z = -7;
		l.ten = "Nhà của Thử Nghiệm";
		l.chu = a;
		l.lap = 99;
		SoNha.DoSo d = new SoNha.DoSo();
		d.luc = 5;
		d.diem = 9;
		d.nhom.put("giuong", List.of("minecraft:red_bed"));
		d.phong.add("ngu");
		l.do_ = d;
		l.seq = 7;
		l.chuyen.add(new SoNha.Chuyen(6, 3, "lap", a, "Tên Có Dấu", ""));
		l.chuyen.add(new SoNha.Chuyen(7, 4, "moc", null, "", "50"));
		l.khach.put("ong_do", 2);
		l.khachSau = 61;
		JsonObject tp = new JsonObject();
		tp.addProperty("minecraft:enchantment_glint_override", true);
		l.khoe.put(a, new SoNha.Khoe("Tên Có Dấu", "minecraft:iron_sword", tp, true));
		l.loi.put(b, new SoNha.Loi("Bạn", 4, "Để phần cơm nhé \"§\""));
		so.lo.put(1, l);
		SoNha.Lo trong = new SoNha.Lo(); // lò trống, chưa đo
		trong.id = 2;
		so.lo.put(2, trong);
		so.o.put(a, new SoNha.O(1, "Tên Có Dấu", 10));
		so.o.put(b, new SoNha.O(1, "Bạn", 20));
		so.tat.add(new long[] {5, 9});
		so.tat.add(new long[] {12, 0}); // đang tắt: nhịp giây không sửa sổ mẫu
	}

	private static boolean bangNhau(SoNha.So a, SoNha.So b) {
		if (a == b || b.ngung || a.ke != b.ke || a.phut != b.phut || !a.o.equals(b.o) || !a.lo.keySet().equals(b.lo.keySet())) return false;
		for (var e : a.lo.entrySet()) {
			SoNha.Lo x = e.getValue(), y = b.lo.get(e.getKey());
			if (x.id != y.id || !x.cho().equals(y.cho()) || !x.ten.equals(y.ten) || !java.util.Objects.equals(x.chu, y.chu) || x.lap != y.lap || x.seq != y.seq
				|| !x.chuyen.equals(y.chuyen) || !x.khach.equals(y.khach) || x.khachSau != y.khachSau || !x.khoe.equals(y.khoe) || !x.loi.equals(y.loi)) return false;
			if ((x.do_ == null) != (y.do_ == null)) return false;
			if (x.do_ != null && (x.do_.luc != y.do_.luc || x.do_.diem != y.do_.diem || !x.do_.nhom.equals(y.do_.nhom) || !x.do_.phong.equals(y.do_.phong))) return false;
		}
		return true;
	}
}
