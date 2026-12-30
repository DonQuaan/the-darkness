package quantri;

import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.CommandDispatcher;
import java.io.RandomAccessFile;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import java.util.zip.Inflater;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.stats.Stats;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.CrafterBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import quantri.GiapHenXui.Dong;
import quantri.GiapHenXui.Loai;

/**
 * Tự kiểm các lỗi soát ra: Quay lại giữa trời, ghép hai giáp, tệp vùng nhà hỏng lúc bật, máy farm đang dán lúc sao lưu, sai chiều và chunk
 * chưa sinh. Chỉ có trên server thử: lệnh console quantri-tukiem-soat, kết quả ở log, dòng [TuKiem]. Phần máy farm cần mod dqmay.
 */
final class TuKiemSoat {
	private static final boolean BAT = "local-test-token-000000".equals(System.getenv("BRIDGE_TOKEN"));
	/** Bệ thử giữa trời; hồ dung nham cạnh bên, cách 20 khối. */
	private static final BlockPos B = new BlockPos(8, 200, 220), HO = B.offset(20, 0, 0);
	/** Chỗ dán máy thử, xa mọi thứ. */
	private static final int MX = 4000, MY = 80, MZ = 2000;
	private static final Deque<Buoc> VIEC = new ArrayDeque<>();
	private static int cho;
	private static BooleanSupplier doi;
	private static int conDoi;
	private static int dat;
	private static int hong;

	interface Buoc {
		void chay() throws Exception;
	}

	private static final class Nguoi extends FakePlayer {
		final List<String> tin = new ArrayList<>();

		Nguoi(ServerLevel w, String ten) {
			super(w, new GameProfile(UUID.randomUUID(), ten));
			setPos(B.getX() + 0.5, B.getY(), B.getZ() + 0.5);
		}

		@Override
		public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
			return false;
		}

		@Override
		public void sendSystemMessage(Component c) {
			tin.add(c.getString());
		}
	}

	private TuKiemSoat() {}

	static void khoiDong() {
		if (!BAT) return;
		ServerTickEvents.END_SERVER_TICK.register(s -> chayViec());
	}

	static void lenh(CommandDispatcher<CommandSourceStack> d) {
		if (!BAT) return;
		d.register(Commands.literal("quantri-tukiem-soat").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_OWNERS)).executes(c -> {
			if (c.getSource().getEntity() != null || !VIEC.isEmpty()) return 0;
			dat = 0;
			hong = 0;
			hen(c.getSource().getServer());
			c.getSource().sendSuccess(() -> Component.literal("da hen, xem log [TuKiem]"), false);
			return 1;
		}));
	}

	private static void chayViec() {
		if (cho > 0) {
			cho--;
			return;
		}
		if (doi != null) {
			if (!doi.getAsBoolean() && --conDoi > 0) return;
			doi = null;
		}
		while (cho == 0 && doi == null && !VIEC.isEmpty()) {
			try {
				VIEC.poll().chay();
			} catch (Throwable e) {
				hong++;
				Bridge.LOG.error("[TuKiem] HONG soat: nem loi", e);
			}
		}
	}

	private static void kiem(String ten, boolean ok, Object thay) {
		if (ok) dat++;
		else hong++;
		Bridge.LOG.info("[TuKiem] {} soat {} ({})", ok ? "DAT " : "HONG", ten, thay);
	}

	private static void doiToi(BooleanSupplier dk, int tick) {
		doi = dk;
		conDoi = tick;
	}

	private static void hen(MinecraftServer s) {
		ServerLevel w = s.overworld();
		Nguoi p = new Nguoi(w, "KiemSoat");
		hienQuayLai(s, p);
		VIEC.add(() -> giap(w));
		VIEC.add(() -> vungNha(s));
		VIEC.add(TuKiemSoat::tepDo);
		VIEC.add(() -> soLieu(s, w));
		if (FabricLoader.getInstance().isModLoaded("dqmay")) mayFarm(s);
		else Bridge.LOG.info("[TuKiem] BO QUA soat may farm: chua cai dqmay");
		VIEC.add(() -> Bridge.LOG.info("[TuKiem] XONG soat: {} dat, {} HONG", dat, hong));
	}

	// ---------- Làm mới thế giới còn sót tệp ghi dở ----------
	private static void tepDo() throws Exception {
		Path dir = Files.createTempDirectory("tukiem-moi");
		Path tot = dir.resolve("r.0.0.mca"), do_ = dir.resolve("r.0.0.mca.moi");
		try {
			byte[] vung = new byte[3 * 4096];
			java.nio.ByteBuffer.wrap(vung).putInt(0, 2 << 8 | 1); // một chunk (0 0), một sector
			vung[2 * 4096] = 7;
			Files.write(tot, vung);
			Files.write(do_, new byte[] {1, 2, 3});
			DonTheGioi d = new DonTheGioi(false);
			d.keep.add(0L);
			d.prune(dir, false);
			kiem("tep .moi ghi do: bo di, giu nguyen ban tot", !Files.exists(do_) && java.util.Arrays.equals(vung, Files.readAllBytes(tot)), Files.exists(do_));
		} finally {
			Files.deleteIfExists(do_);
			Files.deleteIfExists(tot);
			Files.delete(dir);
		}
	}

	// ---------- Số liệu ở tab Thành viên ----------
	private static void soLieu(MinecraftServer s, ServerLevel w) throws Exception {
		Nguoi p = new Nguoi(w, "KiemSoLieu");
		Path thu = s.getWorldPath(LevelResource.PLAYER_STATS_DIR);
		Path song = thu.resolve(p.getUUID() + ".json");
		p.getStats().setValue(p, Stats.CUSTOM.get(Stats.PLAY_TIME), 1234);
		JsonObject c = Members.dang.soLieu(p.getUUID().toString(), p);
		kiem("so lieu nguoi dang choi lay tu bo nho, khong ghi tep", !Files.exists(song) && c.get("minecraft:play_time").getAsInt() == 1234, Files.exists(song) + " " + c);

		String id = UUID.randomUUID().toString();
		Path tep = thu.resolve(id + ".json");
		Files.createDirectories(thu);
		try {
			Files.writeString(tep, "{\"stats\":{\"minecraft:custom\":{\"minecraft:deaths\":5}}}");
			FileTime luc = Files.getLastModifiedTime(tep);
			Members.dang.soLieu(id, null);
			Files.writeString(tep, "{\"stats\":{\"minecraft:custom\":{\"minecraft:deaths\":6}}}");
			Files.setLastModifiedTime(tep, luc);
			JsonObject cu = Members.dang.soLieu(id, null);
			Files.setLastModifiedTime(tep, FileTime.fromMillis(luc.toMillis() + 5000));
			JsonObject moi = Members.dang.soLieu(id, null);
			kiem("so lieu nguoi vang mat nho theo gio sua tep", cu.get("minecraft:deaths").getAsInt() == 5 && moi.get("minecraft:deaths").getAsInt() == 6, cu + " " + moi);
		} finally {
			Files.deleteIfExists(tep);
		}
	}

	// ---------- Quay lại giữa trời ----------
	private static void quayLai(Nguoi p, ServerLevel w, Vec3 chet) {
		p.setPos(B.getX() + 0.5, B.getY(), B.getZ() + 0.5);
		DiChuyen.QUAY_LAI.put(p.getUUID(), new DiChuyen.Diem(w.dimension(), chet, 0, 0, System.currentTimeMillis()));
		p.tin.clear();
		LenhNguoiChoi.xuLy(p, "dq quaylai");
		doiToi(() -> !DiChuyen.dangDi(p.getUUID()), 800);
	}

	private static boolean biTuChoi(Nguoi p) {
		return p.position().distanceTo(Vec3.atBottomCenterOf(B)) < 1 && p.tin.stream().anyMatch(t -> t.contains("nguy hiểm"))
			&& DiChuyen.QUAY_LAI.containsKey(p.getUUID());
	}

	private static void hienQuayLai(MinecraftServer s, Nguoi p) {
		ServerLevel w = s.overworld(), end = s.getLevel(Level.END);
		BlockPos[] trong = new BlockPos[1];
		VIEC.add(() -> {
			w.setChunkForced(B.getX() >> 4, B.getZ() >> 4, true);
			w.setChunkForced(HO.getX() >> 4, HO.getZ() >> 4, true);
			for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) w.setBlock(B.offset(x, -1, z), Blocks.STONE.defaultBlockState(), 2);
			// hồ 7x7, viền và đáy đá, mặt dung nham thấp hơn chỗ chết 10 khối
			for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) {
				w.setBlock(HO.offset(x, -2, z), Blocks.STONE.defaultBlockState(), 18);
				w.setBlock(HO.offset(x, -1, z), (Math.abs(x) < 4 && Math.abs(z) < 4 ? Blocks.LAVA : Blocks.STONE).defaultBlockState(), 18);
			}
			cho = 20;
		});
		VIEC.add(() -> quayLai(p, w, Vec3.atBottomCenterOf(HO.above(10))));
		VIEC.add(() -> {
			kiem("chet tren ho dung nham 10 khoi: tu choi, giu luot", biTuChoi(p), p.position() + " " + p.tin);
			quayLai(p, w, Vec3.atBottomCenterOf(B.above(30)));
		});
		VIEC.add(() -> {
			kiem("chet giua troi tren san: dat thang xuong san", Math.abs(p.getY() - B.getY()) < 0.01 && p.distanceToSqr(Vec3.atBottomCenterOf(B)) < 4, p.position() + " " + p.tin);
			// tìm một cột trống trong End (quanh đảo chính là hư không)
			for (int x = 300; x < 900 && trong[0] == null; x += 23) if (cotTrong(end, x, 0)) trong[0] = new BlockPos(x, 100, 0);
			kiem("tim duoc cho trong o End", trong[0] != null, trong[0]);
			if (trong[0] != null) quayLai(p, end, Vec3.atBottomCenterOf(trong[0]));
		});
		VIEC.add(() -> {
			kiem("chet tren vuc End: tu choi, giu luot", trong[0] != null && p.level() == w && biTuChoi(p), p.level().dimension().identifier() + " " + p.position() + " " + p.tin);
			for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) for (int y = -1; y >= -2; y--) w.setBlock(HO.offset(x, y, z), Blocks.AIR.defaultBlockState(), 18);
			for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) w.setBlock(B.offset(x, -1, z), Blocks.AIR.defaultBlockState(), 2);
			w.setChunkForced(B.getX() >> 4, B.getZ() >> 4, false);
			w.setChunkForced(HO.getX() >> 4, HO.getZ() >> 4, false);
			DiChuyen.QUAY_LAI.remove(p.getUUID());
		});
	}

	private static boolean cotTrong(ServerLevel w, int x, int z) {
		for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) for (int y = w.getMinY(); y < 128; y++) if (!w.getBlockState(new BlockPos(x + dx, y, z + dz)).isAir()) return false;
		return true;
	}

	// ---------- Ghép hai giáp cùng loại ----------
	private static ItemStack mu(Loai l, int cap, boolean daDoi) {
		ItemStack s = new ItemStack(Items.IRON_HELMET);
		GiapHenXui.ghiMoi(s, l, cap, daDoi);
		s.setDamageValue(100);
		return s;
	}

	private static String ta(ItemStack s) {
		return GiapHenXui.doc(s) + (GiapHenXui.laKieuMoi(s) ? " moi" : " cu") + (GiapHenXui.daDoi(s) ? " daDoi" : "");
	}

	private static void giap(ServerLevel w) {
		BlockPos o = B.above(20);
		w.setChunkForced(o.getX() >> 4, o.getZ() >> 4, true);
		List<Dong> ba = List.of(new Dong(Loai.DAO, true, 1, 3, true), new Dong(Loai.DANH, false, 1, 0, false), new Dong(Loai.MAU, true, 1, 0, false));
		ItemStack cu = new ItemStack(Items.IRON_HELMET);
		GiapHenXui.ghi(cu, ba);
		cu.setDamageValue(100);
		ItemStack cap5 = mu(Loai.DAO, 5, false), doiRoi = mu(Loai.MAY, 0, true), moiChe = mu(Loai.DAO, 0, false);
		for (boolean dao : new boolean[] {false, true}) {
			String thuTu = dao ? " (dat sau)" : " (dat truoc)";
			for (boolean may : new boolean[] {false, true}) {
				String o1 = (may ? "crafter" : "ban che tao") + thuTu;
				ItemStack ra = ghep(w, o, may, dao ? doiRoi : cap5, dao ? cap5 : doiRoi);
				kiem("giap moi cap 5 + mon da doi, " + o1 + ": loai cua mon da doi, giu cap 5",
					GiapHenXui.laKieuMoi(ra) && GiapHenXui.daDoi(ra) && GiapHenXui.doc(ra).equals(List.of(new Dong(Loai.MAY, true, 0.8, 5, false))), ta(ra));
				ra = ghep(w, o, may, dao ? doiRoi : cu, dao ? cu : doiRoi);
				kiem("giap cu 3 dong + mon moi da doi, " + o1 + ": giu nguyen 3 dong", !GiapHenXui.laKieuMoi(ra) && GiapHenXui.doc(ra).equals(ba), ta(ra));
				ra = ghep(w, o, may, dao ? moiChe : cap5, dao ? cap5 : moiChe);
				kiem("hai mon moi chua doi, " + o1 + ": giu cap 5, con luot doi", GiapHenXui.laKieuMoi(ra) && !GiapHenXui.daDoi(ra) && GiapHenXui.doc(ra).getFirst().cap() == 5, ta(ra));
			}
		}
		w.setBlock(o, Blocks.AIR.defaultBlockState(), 2);
		w.getEntitiesOfClass(ItemEntity.class, new AABB(o).inflate(6)).forEach(Entity::discard);
		w.setChunkForced(o.getX() >> 4, o.getZ() >> 4, false);
	}

	/** Ghép sửa hai món trên bàn chế tạo hoặc máy Crafter, đúng đường của game. */
	private static ItemStack ghep(ServerLevel w, BlockPos o, boolean may, ItemStack a, ItemStack b) {
		if (!may) {
			Nguoi p = new Nguoi(w, "KiemGhepGiap");
			w.setBlock(o, Blocks.CRAFTING_TABLE.defaultBlockState(), 2);
			CraftingMenu m = new CraftingMenu(1, p.getInventory(), ContainerLevelAccess.create(w, o));
			p.containerMenu = m;
			m.getSlot(1).set(a.copy());
			m.getSlot(2).set(b.copy());
			m.clicked(0, 0, ContainerInput.PICKUP, p);
			return m.getCarried().copy();
		}
		w.getEntitiesOfClass(ItemEntity.class, new AABB(o).inflate(6)).forEach(Entity::discard);
		w.setBlock(o, Blocks.AIR.defaultBlockState(), 2);
		w.setBlock(o, Blocks.CRAFTER.defaultBlockState(), 3);
		var be = (CrafterBlockEntity) w.getBlockEntity(o);
		be.setItem(0, a.copy());
		be.setItem(1, b.copy());
		w.getBlockState(o).tick(w, o, w.getRandom());
		var ra = w.getEntitiesOfClass(ItemEntity.class, new AABB(o).inflate(4), e -> e.getItem().is(Items.IRON_HELMET));
		return ra.isEmpty() ? ItemStack.EMPTY : ra.getFirst().getItem().copy();
	}

	// ---------- vungnha.json hỏng lúc bật ----------
	private static void vungNha(MinecraftServer s) throws Exception {
		ServerLevel w = s.overworld();
		BlockPos o = B.offset(0, 0, 3);
		Path f = Files.createTempDirectory("vungnha").resolve("vungnha.json");
		String tot = "{\"vung\":[{\"chieu\":\"minecraft:overworld\",\"tu\":[" + (o.getX() - 2) + "," + (o.getY() - 2) + "," + (o.getZ() - 2) + "],\"den\":["
			+ (o.getX() + 2) + "," + (o.getY() + 2) + "," + (o.getZ() + 2) + "]}]}";
		FileTime gio = FileTime.fromMillis(1_700_000_000_000L);
		VungBaoVe.docNha(f); // chưa có tệp: như lúc mới bật, chưa có bản nào
		Files.writeString(f, "x".repeat(tot.length()));
		Files.setLastModifiedTime(f, gio);
		VungBaoVe.docNha(f);
		VungBaoVe.docNha(f);
		VungBaoVe.gop();
		boolean chua = !VungBaoVe.gan(w, o, 0);
		// cùng cỡ, cùng giờ sửa: chỉ đọc lại được nếu lần hỏng không bị ghi nhớ là đã đọc
		Files.writeString(f, tot);
		Files.setLastModifiedTime(f, gio);
		VungBaoVe.docNha(f);
		VungBaoVe.gop();
		kiem("doc hong khong bi nho la da doc: lan sau doc lai", chua && VungBaoVe.gan(w, o, 0), "truoc=" + chua + " sau=" + VungBaoVe.gan(w, o, 0));
		Files.delete(f);
		VungBaoVe.docNha(VungBaoVe.tepNha(s));
		VungBaoVe.gop();
	}

	// ---------- Máy farm: sao lưu, dở dang, sai chiều, chunk chưa sinh ----------
	private static JsonObject yeuCau(String viec) {
		JsonObject b = new JsonObject();
		b.addProperty("viec", viec);
		b.addProperty("ten", "may-quai");
		b.addProperty("chieu", "minecraft:overworld");
		b.addProperty("x", MX);
		b.addProperty("y", MY);
		b.addProperty("z", MZ);
		b.addProperty("ep", true);
		return b;
	}

	/** Trạng thái máy trong sổ của bản lưu vừa chụp ("khong co" = sổ không có máy đó). */
	private static String trongBanLuu(Backup bk, String id) throws Exception {
		Manifest m = Manifest.decode(Files.readAllBytes(bk.file("mucluc")));
		var tep = m.files.get("world/quantri/may/so.json");
		if (tep == null) return "khong co so";
		var ra = new java.io.ByteArrayOutputStream();
		try (var goi = new RandomAccessFile(bk.file("1").toFile(), "r")) {
			for (var k : tep.blocks) {
				byte[] nen = new byte[k.packed()], that = new byte[k.len()];
				goi.seek(k.off());
				goi.readFully(nen);
				Inflater z = new Inflater();
				z.setInput(nen);
				z.inflate(that);
				z.end();
				ra.writeBytes(that);
			}
		}
		for (var e : com.google.gson.JsonParser.parseString(ra.toString(java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonArray("may")) {
			if (e.getAsJsonObject().get("id").getAsString().equals(id)) return e.getAsJsonObject().get("trangThai").getAsString();
		}
		return "khong co";
	}

	private static JsonObject mayTrongDs(MinecraftServer s, String id) {
		JsonObject q = new JsonObject();
		q.addProperty("viec", "ds");
		for (var e : TrangQt.may(s, q).getAsJsonArray("may")) if (e.getAsJsonObject().get("id").getAsString().equals(id)) return e.getAsJsonObject();
		return null;
	}

	@SuppressWarnings("unchecked")
	private static void datTrangThai(String id, String moi) throws Exception {
		Field so = Class.forName("dqmay.So").getDeclaredField("may");
		so.setAccessible(true);
		Object may = ((Map<String, Object>) so.get(null)).get(id);
		Field tt = may.getClass().getDeclaredField("trangThai");
		tt.setAccessible(true);
		tt.set(may, moi);
	}

	private static void mayFarm(MinecraftServer s) {
		var chunk = TrangQt.chunkHop(yeuCau("thu"), TrangQt.mau("may-quai"));
		String[] id = new String[1];
		Backup[] bk = new Backup[1];
		CompletableFuture<?>[] nap = new CompletableFuture<?>[1];
		CompletableFuture<JsonObject>[] luu = new CompletableFuture[1];
		VIEC.add(() -> {
			JsonObject b = yeuCau("dat"), mau = TrangQt.mau("blaze");
			b.addProperty("chieu", "minecraft:the_nether");
			JsonObject sai = TrangQt.saiChieu(b, mau);
			kiem("may quy lua o Nether bi tu choi, o the gioi thuong thi qua", sai != null && !sai.get("ok").getAsBoolean() && TrangQt.saiChieu(yeuCau("dat"), mau) == null, sai);
			int xa = 0;
			for (var c : chunk) if (s.overworld().getChunkSource().hasChunk(c.x(), c.z())) xa++;
			kiem("hop may co " + chunk.size() + " chunk, chua nap", chunk.size() >= 9 && xa == 0, xa + " da nap");
			nap[0] = TrangQt.nap(s, "minecraft:overworld", chunk);
			doiToi(nap[0]::isDone, 2400);
		});
		VIEC.add(() -> {
			long co = chunk.stream().filter(c -> s.overworld().getChunkSource().hasChunk(c.x(), c.z())).count();
			kiem("nap san du chunk truoc khi hoi mod may", nap[0].isDone() && co == chunk.size(), co + "/" + chunk.size());
			JsonObject o = TrangQt.may(s, yeuCau("dat"));
			TrangQt.nha(s, "minecraft:overworld", chunk);
			id[0] = o.has("id") ? o.get("id").getAsString() : "";
			kiem("bat dau dan may, bridge thay dang lam", o.get("ok").getAsBoolean() && id[0].equals(TrangQt.mayDangLam()), o + " dang=" + TrangQt.mayDangLam());
			JsonObject m = mayTrongDs(s, id[0]);
			kiem("ds luc dang dan: dangLam = true", m != null && m.get("dangLam").getAsBoolean(), m);
			// sao lưu ngay lúc đang dán, đúng đường của /backup/prepare (chạy ngoài luồng game)
			bk[0] = new Backup(s);
			luu[0] = CompletableFuture.supplyAsync(() -> {
				try {
					return bk[0].prepare("tukiem-soat-dat", Set.of());
				} catch (Exception e) {
					throw new java.util.concurrent.CompletionException(e);
				}
			}, r -> Thread.startVirtualThread(r));
			doiToi(luu[0]::isDone, 3600);
		});
		VIEC.add(() -> {
			String t = trongBanLuu(bk[0], id[0]);
			kiem("ban luu chup luc dang dan: may da xong han", luu[0].isDone() && !luu[0].isCompletedExceptionally() && t.equals("xong"), t);
			bk[0].commit("tukiem-soat-dat", false);
			datTrangThai(id[0], "dang-dat"); // như sổ sau khi server chết giữa chừng
			JsonObject m = mayTrongDs(s, id[0]);
			kiem("so con 'dang-dat' ma khong viec nao chay: dangLam = false", m != null && !m.get("dangLam").getAsBoolean(), m);
			datTrangThai(id[0], "xong");
			JsonObject q = yeuCau("go");
			q.addProperty("id", id[0]);
			JsonObject o = TrangQt.may(s, q);
			kiem("bat dau go may", o.get("ok").getAsBoolean() && id[0].equals(TrangQt.mayDangLam()), o);
			luu[0] = CompletableFuture.supplyAsync(() -> {
				try {
					return bk[0].prepare("tukiem-soat-go", Set.of());
				} catch (Exception e) {
					throw new java.util.concurrent.CompletionException(e);
				}
			}, r -> Thread.startVirtualThread(r));
			doiToi(luu[0]::isDone, 3600);
		});
		VIEC.add(() -> {
			String t = trongBanLuu(bk[0], id[0]);
			// "da-go": khối đã gỡ xong, sổ giữ mục tới khi thế giới lưu xong để nếu mở lại bản cũ thì gỡ tiếp
			kiem("ban luu chup luc dang go: may da go han", luu[0].isDone() && !luu[0].isCompletedExceptionally() && (t.equals("khong co") || t.equals("da-go")), t);
			bk[0].commit("tukiem-soat-go", false);
			luu[0] = CompletableFuture.supplyAsync(() -> {
				try { // gốc một gói (như bản lưu cũ), rồi lần sau thêm 5 MB không nén được với trần 2 MB: gói mới phải nối đúng số sau gói cũ
					bk[0].prepare("tukiem-soat-goc", Set.of());
					Files.copy(bk[0].file("1"), GOC, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
					bk[0].commit("tukiem-soat-goc", true);
					byte[] la = new byte[5_000_000];
					new java.util.Random(7).nextBytes(la);
					Files.write(THEM, la);
					bk[0].tranGoi = 2_000_000;
					return bk[0].prepare("tukiem-soat-nhieu", Set.of("tukiem-soat-goc"));
				} catch (Exception e) {
					throw new java.util.concurrent.CompletionException(e);
				}
			}, r -> Thread.startVirtualThread(r));
			doiToi(luu[0]::isDone, 3600);
		});
		String[] kq = {""};
		VIEC.add(() -> {
			var viec = CompletableFuture.supplyAsync(() -> {
				try {
					return dungLai(bk[0], luu[0].join());
				} catch (Exception e) {
					return "loi " + e;
				}
			}, r -> Thread.startVirtualThread(r)).thenAccept(x -> kq[0] = x);
			doiToi(viec::isDone, 3600);
		});
		VIEC.add(() -> {
			kiem("ban luu cat nhieu goi noi tiep goc mot goi: tung goi dung co, dung ma bam, khoi phuc lai khop tung khoi", kq[0].startsWith("ok"), kq[0]);
			bk[0].commit("tukiem-soat-nhieu", false);
			kiem("chup xong thi ghi nho de bo luot tu luu", Backup.vuaChup(), "");
			Files.deleteIfExists(THEM);
			Files.deleteIfExists(GOC);
		});
		tuLuu(s);
		noiKet(s);
	}

	/** Game bỏ lượt tự lưu khi vừa có bản lưu đủ, và vẫn tự lưu khi bản lưu gần nhất đã cũ. Nhìn vào level.dat để biết có ghi thật không. */
	private static void tuLuu(MinecraftServer s) {
		var dat = s.getWorldPath(net.minecraft.world.level.storage.LevelResource.LEVEL_DATA_FILE);
		var goc = java.nio.file.attribute.FileTime.fromMillis(1_000_000_000_000L);
		long that = Backup.chupXong;
		for (boolean moi : new boolean[] {true, false}) {
			VIEC.add(() -> {
				Files.setLastModifiedTime(dat, goc);
				Backup.chupXong = System.nanoTime() - (moi ? 0 : 361_000_000_000L);
				var m = MinecraftServer.class.getDeclaredMethod("autoSave");
				m.setAccessible(true);
				m.invoke(s);
				cho = 60;
			});
			VIEC.add(() -> {
				boolean ghi = !Files.getLastModifiedTime(dat).equals(goc);
				kiem(moi ? "vua chup xong: game bo luot tu luu" : "ban luu da cu hon 6 phut: game tu luu nhu thuong", ghi != moi, "level.dat duoc ghi = " + ghi);
				Backup.chupXong = that;
			});
		}
	}

	/** Một kết nối có đường ra kẹt cứng: mọi gói gửi đi nằm mãi trên đường. */
	private static final class NoiKep {
		final List<Object> gui = new java.util.concurrent.CopyOnWriteArrayList<>();
		final net.minecraft.network.Connection noi = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
		final io.netty.channel.embedded.EmbeddedChannel kenh = new io.netty.channel.embedded.EmbeddedChannel(new io.netty.channel.ChannelOutboundHandlerAdapter() {
			@Override
			public void write(io.netty.channel.ChannelHandlerContext c, Object goi, io.netty.channel.ChannelPromise p) {
				gui.add(goi);
			}
		});
		final net.minecraft.server.network.ServerConfigurationPacketListenerImpl may;

		NoiKep(MinecraftServer s, boolean noiLai) {
			kenh.pipeline().addLast("timeout", new io.netty.handler.timeout.ReadTimeoutHandler(30));
			kenh.pipeline().addLast("packet_handler", noi);
			kenh.pipeline().fireChannelActive();
			may = new net.minecraft.server.network.ServerConfigurationPacketListenerImpl(s, noi, net.minecraft.server.network.CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "ThuNoiKep"), false));
			if (noiLai) ((NoiLai.Ket) noi).quantri$batNoiLai();
			kenh.runPendingTasks();
		}

		long hanDoc() {
			return ((io.netty.handler.timeout.IdleStateHandler) kenh.pipeline().get("timeout")).getReaderIdleTimeInMillis();
		}

		/** Câu hỏi giữ nối đã treo chừng này giây: có bị đá không. */
		boolean biDa(int giay) throws Exception {
			var c = net.minecraft.server.network.ServerCommonPacketListenerImpl.class;
			var luc = c.getDeclaredField("keepAliveTime");
			var treo = c.getDeclaredField("keepAlivePending");
			var hoi = c.getDeclaredMethod("keepConnectionAlive");
			for (var x : List.of(luc, treo, hoi)) ((java.lang.reflect.AccessibleObject) x).setAccessible(true);
			gui.clear();
			luc.setLong(may, net.minecraft.util.Util.getMillis() - giay * 1000L);
			treo.setBoolean(may, true);
			hoi.invoke(may);
			kenh.runPendingTasks();
			return gui.stream().anyMatch(g -> g instanceof net.minecraft.network.protocol.common.ClientboundDisconnectPacket);
		}
	}

	/** Hạn chờ chỉ nới cho đường nối lại được; bị đá lúc đường kẹt thì kết nối vẫn phải đóng. */
	private static void noiKet(MinecraftServer s) {
		NoiKep[] k = new NoiKep[2];
		VIEC.add(() -> {
			k[0] = new NoiKep(s, false);
			k[1] = new NoiKep(s, true);
			kiem("duong thuong giu han cua game: treo 16 giay la bi da, doc 30 giay", k[0].biDa(16) && k[0].hanDoc() == 30_000, k[0].hanDoc() + " " + k[0].gui);
			boolean som = k[1].biDa(58);
			kiem("duong noi lai duoc: treo 58 giay chua bi da, doc 75 giay", !som && k[1].hanDoc() == 75_000, k[1].hanDoc() + " " + k[1].gui);
			kiem("duong noi lai duoc: treo 61 giay thi bi da", k[1].biDa(61), k[1].gui);
			kiem("loi da chua ghi xong thi ket noi con mo", k[0].noi.isConnected() && k[1].noi.isConnected(), "");
			cho = 100;
		});
		VIEC.add(() -> {
			kiem("loi da ket tren duong thuong: qua 3 giay ket noi duoc dong han", !k[0].noi.isConnected(), "");
			kiem("loi da ket tren duong noi lai duoc: 5 giay chua bi cat, con kip doc ly do", k[1].noi.isConnected(), "");
			cho = 140;
		});
		VIEC.add(() -> kiem("loi da ket tren duong noi lai duoc: qua 10 giay thi dong han", !k[1].noi.isConnected(), ""));
	}

	private static final java.nio.file.Path GOC = java.nio.file.Path.of("backup-tukiem-goc.bin"), THEM = java.nio.file.Path.of("world/quantri/tukiem-ngaunhien.bin");

	/** Đi đúng đường của Worker: mục lục rồi các gói nối tiếp đổ vào Restore, sau đó băm lại từng tệp dựng được. */
	private static String dungLai(Backup bk, JsonObject p) throws Exception {
		var goi = p.getAsJsonArray("goi");
		if (goi.size() < 3 || p.get("full").getAsBoolean()) return "chi co " + goi.size() + " goi moi, luu lai tu dau = " + p.get("full");
		byte[] raw = Files.readAllBytes(bk.file("mucluc"));
		Manifest m = Manifest.decode(raw);
		if (m.packs.size() != goi.size() + 1 || !m.packs.getFirst().name().equals("tukiem-soat-goc")) return "muc luc co " + m.packs.size() + " goi";
		for (int i = 0; i < goi.size(); i++) {
			var g = goi.get(i).getAsJsonObject();
			var sha = java.security.MessageDigest.getInstance("SHA-256");
			long co = 0;
			try (var in = Files.newInputStream(bk.file("" + (i + 1)))) {
				byte[] buf = new byte[1 << 16];
				for (int n; (n = in.read(buf)) > 0; co += n) sha.update(buf, 0, n);
			}
			if (co != g.get("co").getAsLong() || co > bk.tranGoi || !m.packs.get(i + 1).name().equals(g.get("ten").getAsString()) || m.packs.get(i + 1).size() != co) return "goi " + (i + 1) + " sai co: " + co + " " + g;
			if (!java.util.HexFormat.of().formatHex(sha.digest()).equals(g.get("sha256").getAsString())) return "goi " + (i + 1) + " sai ma bam";
		}
		java.nio.file.Path dich = Files.createTempDirectory("tukiem-khoiphuc");
		try {
			// cùng luồng byte mà Restore nhận qua stdin khi chạy riêng (đường chạy riêng do mod/test/test_backup.py thử)
			var dau = new java.io.ByteArrayOutputStream();
			try (var out = new java.io.DataOutputStream(dau)) {
				out.writeLong(raw.length);
				out.write(raw);
			}
			List<java.io.InputStream> ds = new ArrayList<>();
			try {
				ds.add(new java.io.ByteArrayInputStream(dau.toByteArray()));
				ds.add(Files.newInputStream(GOC));
				for (int i = 0; i < goi.size(); i++) ds.add(Files.newInputStream(bk.file("" + (i + 1))));
				Restore.dung(dich, new java.io.SequenceInputStream(java.util.Collections.enumeration(ds)));
			} catch (Exception e) {
				return "Restore hong: " + e;
			} finally {
				for (var x : ds) x.close();
			}
			byte[] buf = new byte[Manifest.BLOCK];
			for (var e : m.files.entrySet()) {
				var tep = dich.resolve(e.getKey());
				if (Files.size(tep) != e.getValue().size) return "sai co tep " + e.getKey();
				try (var in = Files.newInputStream(tep)) {
					for (var k : e.getValue().blocks) if (!Manifest.hash(buf, in.readNBytes(buf, 0, k.len())).equals(k.hash())) return "sai khoi trong " + e.getKey();
				}
			}
			return "ok goc + " + goi.size() + " goi, " + m.files.size() + " tep, " + p.get("packBytes") + " byte";
		} finally {
			try (var s = Files.walk(dich)) {
				for (var x : s.sorted(java.util.Comparator.reverseOrder()).toList()) Files.delete(x);
			}
		}
	}
}
