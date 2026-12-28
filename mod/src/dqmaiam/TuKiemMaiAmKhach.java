package dqmaiam;

import dqchung.CongTac;
import dqchung.HoSo;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Tự kiểm khách ghé, chỉ có trên server thử (cần Carpet): lệnh dq15-tukiem-maiam-khach, kết quả ở log, dòng [Thu]. */
final class TuKiemMaiAmKhach {
	private static final Logger LOG = LoggerFactory.getLogger("dqmaiam");
	private static final boolean BAT = "local-test-token-000000".equals(System.getenv("BRIDGE_TOKEN"));
	private static final String TEN = "MaiAmKhachThu";
	private static final List<String> KHOA = List.of("maiam", "maiam.nep", "maiam.vang", "maiam.khach");
	private static final Deque<Buoc> VIEC = new ArrayDeque<>();
	/** Các bước dọn: một bước hỏng thì bỏ phần còn lại và nhảy thẳng vào đây. */
	private static final List<Buoc> DON = new ArrayList<>();
	private static final Map<BlockPos, BlockState> CU = new LinkedHashMap<>();
	/** Vat giả: "id lò/vai" -> thực thể. */
	private static final Map<String, Entity> GIA = new LinkedHashMap<>();
	private static final Map<String, SoNha.Lo> GIA_LO = new LinkedHashMap<>();
	private static final List<String> NGHE = new ArrayList<>();
	private static final List<String> GHI = new ArrayList<>();
	private static boolean dangDon;
	private static int dem;
	private static int dat;
	private static int hong;
	private static String buocDang = "";

	/** i là số tick từ lúc bước bắt đầu; true = xong bước. */
	private interface Buoc {
		boolean chay(int i) throws Exception;
	}

	private interface Viec {
		void chay() throws Exception;
	}

	private TuKiemMaiAmKhach() {}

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
					StackTraceElement[] vet = e.getStackTrace();
					LOG.error("[Thu] HONG: buoc '{}' nem loi {} tai {}", buocDang, e.toString(), vet.length == 0 ? "?" : vet[0], e);
					if (dangDon) VIEC.poll();
					else sangDon();
				}
				dem = 0;
			}
		});
		CommandRegistrationCallback.EVENT.register((d, r, moi) -> d.register(Commands.literal("dq15-tukiem-maiam-khach")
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
		LOG.info("[Thu] {} maiam-khach: {} ({})", ok ? "DAT " : "HONG", ten, thay);
	}

	private static Buoc buoc(Viec v) {
		return i -> {
			v.chay();
			return true;
		};
	}

	private static void lam(String ten, Viec v) {
		VIEC.add(i -> {
			buocDang = ten;
			v.chay();
			return true;
		});
	}

	private static void cho(int tick) {
		VIEC.add(i -> {
			buocDang = "cho " + tick + " tick";
			return i >= tick;
		});
	}

	private static Buoc doi(String ten, int toiDa, BooleanSupplier x) {
		return i -> {
			buocDang = ten;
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

	// ---------- Vat giả ----------
	private static @Nullable Entity giaDung(ServerLevel w, SoNha.Lo l, String vai, Function<ServerLevel, Entity> tao) {
		String k = l.id + "/" + vai;
		if (giaCua(l, vai) != null) return null;
		Entity e = tao.apply(w);
		if (e == null) return null;
		e.addTag(Vat.THE);
		l.vat.put(vai, e.getUUID()); // ghi sổ trước, không thì Vat thật dọn như thực thể mồ côi
		if (!w.addFreshEntity(e)) return null;
		GIA.put(k, e);
		GIA_LO.put(k, l);
		return e;
	}

	private static @Nullable Entity giaCua(SoNha.Lo l, String vai) {
		Entity e = GIA.get(l.id + "/" + vai);
		return e == null || e.isRemoved() ? null : e;
	}

	private static void giaGo(SoNha.Lo l, String vai) {
		Entity e = GIA.remove(l.id + "/" + vai);
		GIA_LO.remove(l.id + "/" + vai);
		l.vat.remove(vai);
		if (e != null) e.discard();
	}

	private static SoNha.@Nullable Lo giaLoCua(Entity e, String vai) {
		for (var x : GIA.entrySet()) if (x.getValue() == e && x.getKey().endsWith("/" + vai)) return GIA_LO.get(x.getKey());
		return null;
	}

	private static void vatGia() {
		KhachGhe.dung = TuKiemMaiAmKhach::giaDung;
		KhachGhe.cua = TuKiemMaiAmKhach::giaCua;
		KhachGhe.go = TuKiemMaiAmKhach::giaGo;
		KhachGhe.loCua = TuKiemMaiAmKhach::giaLoCua;
	}

	/** Thực thể khách của lò l; không có thì ghi một câu hỏng kèm lý do và trả null. */
	private static @Nullable Entity khach(SoNha.Lo l, String luc) {
		Entity e = KhachGhe.cua.apply(l, Vat.KHACH);
		if (e != null) return e;
		Entity cu = GIA.get(l.id + "/" + Vat.KHACH);
		kiem("co khach de thu " + luc, false, "dang ghe: " + KhachGhe.dangO(l) + ", ly do khong dung: '" + KhachGhe.lyDo + "', thuc the gia: "
			+ (cu == null ? "khong co" : cu.getRemovalReason()) + ", so: " + l.vat);
		return null;
	}

	/** Lò thử trong sổ tạm; nhom = các nhóm có đủ hai loại. */
	private static SoNha.Lo lo(int id, BlockPos p, String... nhom) {
		SoNha.Lo l = new SoNha.Lo();
		l.id = id;
		l.x = p.getX();
		l.y = p.getY();
		l.z = p.getZ();
		l.do_ = new SoNha.DoSo();
		for (String n : nhom) l.do_.nhom.put(n, List.of("a", "b"));
		SoNha.so.lo.put(id, l);
		return l;
	}

	private static void hen(MinecraftServer s) {
		ServerLevel w = s.overworld();
		BlockPos sinh = w.getRespawnData().pos();
		BlockPos san = new BlockPos(sinh.getX() - 40, 200, sinh.getZ() + 40);
		BlockPos bep = san.above();
		Supplier<ServerPlayer> ai = () -> s.getPlayerList().getPlayerByName(TEN);
		boolean[] cu = new boolean[4];
		UUID[] id = new UUID[1];
		List<ItemStack> tui = new ArrayList<>();
		Path[] tam = new Path[1];
		Path tepThat = SoNha.tep;
		SoNha.So soThat = SoNha.so;
		String daGhiThat = SoNha.daGhi;
		var nghiCu = KhachGhe.nghiLien;
		var nhaCu = KhachGhe.trongNha;
		var dungCu = KhachGhe.dung;
		var cuaCu = KhachGhe.cua;
		var goCu = KhachGhe.go;
		var loCuaCu = KhachGhe.loCua;
		var ghiCu = KhachGhe.ghi;
		var noiCu = KhachGhe.noi;
		int[] nghi = {0};
		SoNha.Lo[] o = new SoNha.Lo[1];
		Object[] truoc = new Object[3];
		Map<BlockPos, BlockState> khoi = new LinkedHashMap<>();
		CU.clear();
		GIA.clear();
		GIA_LO.clear();

		DON.add(buoc(() -> {
			KhachGhe.goHet();
			Vat.goHet();
			for (Entity e : List.copyOf(GIA.values())) e.discard();
			GIA.clear();
			GIA_LO.clear();
			KhachGhe.nghiLien = nghiCu;
			KhachGhe.trongNha = nhaCu;
			KhachGhe.dung = dungCu;
			KhachGhe.cua = cuaCu;
			KhachGhe.go = goCu;
			KhachGhe.loCua = loCuaCu;
			KhachGhe.ghi = ghiCu;
			KhachGhe.noi = noiCu;
			KhachGhe.tuNhip = true;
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
			var inv = p.getInventory();
			for (int i = 0; i < tui.size(); i++) inv.setItem(i, tui.get(i).copy());
			p.setGameMode(GameType.SURVIVAL);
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

		lam("chuan bi", () -> {
			cu[0] = CongTac.bat("maiam");
			CongTac.dat("maiam", true);
			for (int i = 1; i < 4; i++) cu[i] = CongTac.bat(KHOA.get(i));
			CongTac.dat("maiam", false);
			lenhMc(s, "player " + TEN + " spawn at " + (san.getX() + 0.5) + " " + (san.getY() + 1) + " " + (san.getZ() + 0.5) + " facing 0 0 in minecraft:overworld in survival");
		});
		VIEC.add(doi("nguoi gia vao", 400, () -> ai.get() != null));
		lam("dung san", () -> {
			for (int x = -10; x <= 10; x++) {
				for (int z = -10; z <= 10; z++) {
					BlockPos p = san.offset(x, 0, z);
					CU.put(p, w.getBlockState(p));
					w.setBlock(p, Blocks.STONE.defaultBlockState(), 18);
				}
			}
			ServerPlayer p = ai.get();
			id[0] = p.getUUID();
			p.teleportTo(san.getX() + 0.5, san.getY() + 1, san.getZ() + 0.5);
			p.setGameMode(GameType.SURVIVAL);
			var inv = p.getInventory();
			for (int i = 0; i < inv.getContainerSize(); i++) tui.add(inv.getItem(i).copy());
			inv.clearContent();

			KhachGhe.goHet(); // lượt ghé và giờ thử lại còn từ trước, khoá theo id lò nên trùng với lò thử
			Vat.goHet(); // vật của sổ thật: hết bài thì dựng lại
			tam[0] = Files.createTempDirectory("dq-maiam-khach");
			SoNha.tep = tam[0].resolve("maiam.json");
			SoNha.so = new SoNha.So();
			SoNha.daGhi = "";
			CauHinh.doc(Path.of("khong-co-tep-nay"));
			KhachGhe.tuNhip = false;
			KhachGhe.nghiLien = x -> x.getUUID().equals(id[0]) ? nghi[0] : 0;
			KhachGhe.trongNha = x -> o[0];
			KhachGhe.ghi = (l, ma, nguoi, them) -> GHI.add(l.id + "|" + ma + "|" + them);
			KhachGhe.noi = (x, c) -> NGHE.add(c.getString());
			vatGia();
			NGHE.clear();
			GHI.clear();
			CongTac.dat("maiam", true);
			CongTac.dat("maiam.khach", true);
		});
		cho(40);

		lam("van ban", TuKiemMaiAmKhach::vanBan);
		// ---- điều kiện ghé ----
		lam("dieu kien nghi 180", () -> {
			ServerPlayer p = ai.get();
			p.getInventory().clearContent();
			truoc[0] = p.totalExperience + " " + p.experienceLevel + " " + HoSo.tanTinh(p) + " " + HoSo.docThuc(p, "maiam.hoi");
			khoi.clear();
			for (BlockPos q : BlockPos.betweenClosed(san.offset(-10, 0, -10), san.offset(10, 4, 10))) khoi.put(q.immutable(), w.getBlockState(q));
			o[0] = lo(1, bep, "sach");
			nghi[0] = 179;
			KhachGhe.giay(s, 1);
			boolean chua = giaCua(o[0], Vat.KHACH) == null;
			nghi[0] = 180;
			KhachGhe.giay(s, 1);
			kiem("nghi 179 giay chua co khach, 180 co", chua && giaCua(o[0], Vat.KHACH) != null, chua + " " + KhachGhe.dangO(o[0]));
			kiem("khach toi ghi chuyen 'la' mot lan", GHI.equals(List.of("1|la|ong_do")), GHI);
			Entity e = khach(o[0], "cho dung");
			if (e == null) return;
			double xa = Math.hypot(e.getX() - bep.getX() - 0.5, e.getZ() - bep.getZ() - 0.5);
			kiem("cho dung cach bep 2-5 khoi, tren san", xa >= 2 && xa <= 5 && e.getY() == bep.getY(), xa + " " + e.getY());
			boolean hinh = e instanceof Mannequin m && m.getProfile().skinPatch().body().map(t -> t.id().toString().equals("minecraft:entity/player/wide/noor")).orElse(false)
				&& m.getProfile().skinPatch().model().map(x -> x.getSerializedName().equals("wide")).orElse(false);
			kiem("hinh nguoi: dung da, bat tu, im, co ten noi", hinh && e.isInvulnerable() && e.isSilent() && e.isCustomNameVisible() && e.getCustomName().getString().equals("Ông đồ lỡ đường"),
				e.getType() + " " + hinh);
			KhachGhe.giay(s, 1);
			kiem("moi lo toi da mot khach", GIA.size() == 1 && GHI.size() == 1, GIA.size() + " " + GHI);
		});
		lam("loc nha va chon khach", () -> {
			KhachGhe.goHet();
			o[0].do_.nhom.put("sach", List.of("a"));
			o[0].khachSau = 0;
			KhachGhe.giay(s, 1);
			boolean motLoai = GIA.isEmpty();
			o[0].do_ = null;
			KhachGhe.giay(s, 1);
			kiem("nha khong du 2 loai hop ai, hay chua do: khong co khach", motLoai && GIA.isEmpty(), motLoai + " " + GIA.size());

			// đặt ngay ở đây: đồng hồ phút của DqMaiAm vẫn chạy trên sổ tạm, đặt sớm thì có lúc đã nhảy thêm một phút
			SoNha.so.phut = 1000;
			o[0] = lo(1, bep, "sach");
			KhachGhe.giay(s, 1);
			long moc = o[0].khachSau;
			KhachGhe.goHet();
			SoNha.so.phut = moc - 1;
			KhachGhe.giay(s, 1);
			boolean chua = GIA.isEmpty();
			SoNha.so.phut = moc;
			KhachGhe.giay(s, 1);
			kiem("chua du 60 phut co nguoi choi: khong co; du thi co", moc == 1060 && chua && GIA.size() == 1, moc + " " + chua + " " + GIA.size());

			int dung = 0;
			for (int i = 0; i < 20; i++) {
				KhachGhe.goHet();
				o[0].khachSau = 0;
				KhachGhe.giay(s, 1);
				if ("ong_do".equals(KhachGhe.dangO(o[0]))) dung++;
			}
			kiem("nha chi co ke sach: chi ong do toi (20 luot)", dung == 20, dung);

			KhachGhe.goHet();
			o[0] = lo(1, bep, "sach", "bep");
			o[0].khach.put("ong_do", 1);
			int chiBep = 0;
			for (int i = 0; i < 20; i++) {
				o[0].khachSau = 0;
				KhachGhe.giay(s, 1);
				if ("chi_bep".equals(KhachGhe.dangO(o[0]))) chiBep++;
				KhachGhe.goHet();
			}
			kiem("uu tien nguoi ghe it lan nhat", chiBep == 20, chiBep);
		});

		// ---- nghe chuyện, kỷ vật ----
		lam("bam that: dung cho", () -> {
			o[0] = lo(1, bep, "sach");
			KhachGhe.giay(s, 1);
			KhachGhe.goHet();
			kiem("khong ai bam: khong tinh luot", o[0].khach.getOrDefault("ong_do", 0) == 0, o[0].khach);
			o[0].khachSau = 0;
			KhachGhe.giay(s, 1);
			Entity e = khach(o[0], "bam that");
			if (e == null) return;
			// đứng cách khách 2 khối về phía bếp rồi bấm chuột phải thật
			double dx = bep.getX() + 0.5 - e.getX(), dz = bep.getZ() + 0.5 - e.getZ(), d = Math.hypot(dx, dz);
			ai.get().teleportTo(e.getX() + dx / d * 2, e.getY(), e.getZ() + dz / d * 2);
			NGHE.clear();
		});
		cho(10);
		lam("bam that: goi tuong tac", () -> {
			ServerPlayer p = ai.get();
			Entity e = khach(o[0], "bam that");
			if (e == null) return;
			kiem("khach nhan tia nhin va trong tam voi", e.isPickable() && p.isWithinEntityInteractionRange(e, 0), e.isPickable() + " " + p.distanceTo(e));
			// đúng gói máy người chơi gửi; lệnh use của Carpet gọi thẳng hàm tương tác nên không qua UseEntityCallback
			p.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
			p.connection.handleInteract(new ServerboundInteractPacket(e.getId(), InteractionHand.MAIN_HAND, new Vec3(0, 1, 0), false));
			kiem("bam that: dung chuyen thu nhat, tinh mot luot", NGHE.equals(chuyen("ong_do", 0)) && o[0].khach.getOrDefault("ong_do", 0) == 1, NGHE + " " + o[0].khach);
		});
		lam("bam that: bam lai", () -> {
			ServerPlayer p = ai.get();
			NGHE.clear();
			Entity e = khach(o[0], "bam lai");
			if (e == null) return;
			boolean nhan = bam(p, e, InteractionHand.MAIN_HAND);
			kiem("bam lai trong cung luot: cung chuyen, khong tinh them", nhan && NGHE.equals(chuyen("ong_do", 0)) && o[0].khach.get("ong_do") == 1, NGHE);
			NGHE.clear();
			boolean phu = bam(p, e, InteractionHand.OFF_HAND);
			kiem("tay phu: nuot, khong noi", phu && NGHE.isEmpty(), NGHE);
			kiem("chua du 3 chuyen: chua co ky vat", o[0].khach.get("ong_do") < 3, o[0].khach);
		});
		lam("ba chuyen", () -> {
			ServerPlayer p = ai.get();
			for (int lan = 1; lan < 3; lan++) {
				KhachGhe.goHet();
				o[0].khachSau = 0;
				KhachGhe.giay(s, 1);
				NGHE.clear();
				Entity e = khach(o[0], "ghe lan " + (lan + 1));
				if (e == null) return;
				bam(p, e, InteractionHand.MAIN_HAND);
				kiem("ghe lan " + (lan + 1) + ": chuyen thu " + (lan + 1), NGHE.equals(chuyen("ong_do", lan)), NGHE);
				if (lan == 1) kiem("sau hai chuyen: chua co ky vat", o[0].khach.get("ong_do") == 2, o[0].khach);
			}
			kiem("nghe du 3 chuyen: co ky vat", o[0].khach.get("ong_do") == 3 && MonKhoe.KY_VAT.get("ong_do").hinh().asItem() == Items.BOOK, o[0].khach);
			kiem("chin khach deu co ky vat trong bang mon khoe", KhachGhe.DS.stream().allMatch(k -> MonKhoe.KY_VAT.containsKey(k.ma())), MonKhoe.KY_VAT.keySet());
		});

		// ---- đánh khách ----
		lam("danh khach", () -> {
			ServerPlayer p = ai.get();
			Entity e = khach(o[0], "danh");
			if (e == null) return;
			LivingEntity k = (LivingEntity) e;
			float mau = k.getHealth();
			AABB quanh = e.getBoundingBox().inflate(6);
			int roi = w.getEntitiesOfClass(ItemEntity.class, quanh).size();
			for (GameType kieu : List.of(GameType.SURVIVAL, GameType.CREATIVE)) {
				p.setGameMode(kieu);
				k.damageCooldownTime = 0;
				k.hurtServer(w, p.damageSources().playerAttack(p), 100);
				p.attack(e);
			}
			p.setGameMode(GameType.SURVIVAL);
			kiem("danh khach (sinh ton va sang tao): khong mat mau, khong roi gi", mau > 0 && k.getHealth() == mau && !e.isRemoved() && w.getEntitiesOfClass(ItemEntity.class, quanh).size() == roi,
				mau + " -> " + k.getHealth());
		});

		lam("thuyen va day lech", () -> {
			Entity e = khach(o[0], "len thuyen");
			if (e == null) return;
			Vec3 cho = e.position();
			Entity thuyen = EntityTypes.OAK_BOAT.create(w, EntitySpawnReason.COMMAND);
			thuyen.snapTo(cho.x + 1, cho.y, cho.z, 0, 0);
			w.addFreshEntity(thuyen);
			boolean len = e.startRiding(thuyen, true, true);
			thuyen.teleportTo(cho.x + 3, cho.y, cho.z);
			KhachGhe.giay(s, 1);
			kiem("dat khach len thuyen: sau 1 giay da xuong va ve cho", len && !e.isPassenger() && e.position().distanceTo(cho) <= 0.5, len + " " + e.isPassenger() + " " + e.position().distanceTo(cho));
			thuyen.discard();
			e.teleportTo(cho.x + 1.5, cho.y, cho.z);
			KhachGhe.giay(s, 1);
			kiem("khach bi day lech: ve cho cu", e.position().distanceTo(cho) <= 0.5, e.position().distanceTo(cho));
		});

		// ---- đi ----
		lam("di sau 300 giay", () -> {
			KhachGhe.goHet();
			o[0].khachSau = 0;
			KhachGhe.giay(s, 1);
			nghi[0] = 0;
			o[0].khachSau = 0;
			KhachGhe.giay(s, 299);
			boolean con = GIA.size() == 1;
			KhachGhe.giay(s, 1);
			kiem("khach di sau 300 giay", con && GIA.isEmpty() && KhachGhe.dangO(o[0]) == null, con + " " + GIA.size());

			nghi[0] = 180;
			KhachGhe.giay(s, 1);
			nghi[0] = 0;
			Entity e = khach(o[0], "go tu ngoai");
			if (e == null) return;
			e.discard();
			KhachGhe.giay(s, 1);
			kiem("thuc the bi go tu ngoai: khach da di", KhachGhe.dangO(o[0]) == null, KhachGhe.dangO(o[0]));

			nghi[0] = 180;
			o[0].khachSau = 0;
			KhachGhe.giay(s, 1);
			nghi[0] = 0;
			ai.get().setGameMode(GameType.CREATIVE);
			ai.get().teleportTo(san.getX() + 48.5, san.getY() + 1, san.getZ() + 0.5);
		});
		cho(2);
		lam("di khi vang nguoi", () -> {
			KhachGhe.giay(s, 60);
			boolean con = GIA.size() == 1;
			KhachGhe.giay(s, 1);
			kiem("moi nguoi roi qua 32 khoi: 60 giay con, qua 60 giay di", con && GIA.isEmpty(), con + " " + GIA.size());
			ai.get().teleportTo(san.getX() + 0.5, san.getY() + 1, san.getZ() + 0.5);
			ai.get().setGameMode(GameType.SURVIVAL);
		});
		cho(5);

		// ---- giới hạn cả server, chỗ đứng, công tắc ----
		lam("gioi han, cho dung, cong tac", () -> {
			SoNha.so.lo.clear();
			nghi[0] = 180;
			List<SoNha.Lo> bon = new ArrayList<>();
			for (int i = 1; i <= 4; i++) {
				o[0] = lo(i, bep.offset(i - 2, 0, 0), "sach");
				bon.add(o[0]);
				KhachGhe.giay(s, 1);
			}
			kiem("lo thu tu cung luc: khong co khach", GIA.size() == 3 && KhachGhe.dangO(bon.get(3)) == null && bon.get(3).khachSau == 0, GIA.size() + " " + KhachGhe.dangO(bon.get(3)));
			CongTac.dat("maiam.khach", false);
			KhachGhe.giay(s, 1);
			boolean go = GIA.isEmpty();
			o[0].khachSau = 0;
			KhachGhe.giay(s, 1);
			kiem("maiam.khach tat: khach dang ghe bi go, khong co khach moi", go && GIA.isEmpty(), go + " " + GIA.size());
			CongTac.dat("maiam.khach", true);

			SoNha.so.lo.clear();
			o[0] = lo(1, bep.above(12), "sach");
			KhachGhe.giay(s, 1);
			boolean khongCho = GIA.isEmpty() && o[0].khachSau == 0;
			o[0].y = bep.getY();
			KhachGhe.giay(s, 58);
			boolean cho = GIA.isEmpty();
			KhachGhe.giay(s, 2);
			kiem("khong cho dung: thoi luot, 60 giay sau thu lai", khongCho && cho && GIA.size() == 1, khongCho + " " + cho + " " + GIA.size());

			KhachGhe.goHet();
			o[0].khachSau = 0;
			CauHinh.khachHinh = "chu";
			KhachGhe.giay(s, 1);
			Entity e = giaCua(o[0], Vat.KHACH);
			NGHE.clear();
			boolean nhan = e != null && bam(ai.get(), e, InteractionHand.MAIN_HAND);
			kiem("khachHinh chu: o bam co ten noi, bam nghe duoc", e != null && e.getType() == EntityTypes.INTERACTION && e.isCustomNameVisible() && nhan && !NGHE.isEmpty(), e + " " + NGHE);
			CauHinh.khachHinh = "nguoi";
			KhachGhe.goHet();

			// thực thể còn trong sổ mà không có lượt ghé nào (sau khi server sập)
			giaDung(w, o[0], Vat.KHACH, v -> {
				Entity x = EntityTypes.INTERACTION.create(v, EntitySpawnReason.COMMAND);
				x.snapTo(bep.getX() + 0.5, bep.getY(), bep.getZ() + 0.5, 0, 0);
				return x;
			});
			nghi[0] = 0;
			KhachGhe.giay(s, 1);
			kiem("khach sot tu lan chay truoc bi go", GIA.isEmpty(), GIA.size());
		});

		// ---- nhịp thật ----
		lam("bat nhip that", () -> {
			nghi[0] = 180;
			o[0].khachSau = 0;
			KhachGhe.tuNhip = true;
		});
		VIEC.add(doi("nhip cua DqMaiAm dua khach toi", 60, () -> giaCua(o[0], Vat.KHACH) != null));
		lam("khong doi khoi, khong thuong", () -> {
			kiem("nhip that: khach toi", true, KhachGhe.dangO(o[0]));
			KhachGhe.tuNhip = false;
			KhachGhe.goHet();

			ServerPlayer p = ai.get();
			List<BlockPos> doiKhoi = khoi.entrySet().stream().filter(x -> w.getBlockState(x.getKey()) != x.getValue()).map(Map.Entry::getKey).toList();
			kiem("khong khoi nao doi", !khoi.isEmpty() && doiKhoi.isEmpty(), doiKhoi);
			String sau = p.totalExperience + " " + p.experienceLevel + " " + HoSo.tanTinh(p) + " " + HoSo.docThuc(p, "maiam.hoi");
			kiem("khong thuong: XP, Tan Tinh, Hoi Am, tui do nguyen", sau.equals(truoc[0]) && p.getInventory().isEmpty(), truoc[0] + " -> " + sau);
		});

		// ---- Vat thật ----
		lam("Vat that: dung", () -> {
			KhachGhe.dung = dungCu;
			KhachGhe.cua = cuaCu;
			KhachGhe.go = goCu;
			KhachGhe.loCua = loCuaCu;
			SoNha.so.lo.clear();
			o[0] = lo(1, bep, "sach");
			nghi[0] = 180;
			KhachGhe.giay(s, 1);
		});
		cho(5);
		lam("Vat that: kiem", () -> {
			nghi[0] = 0;
			KhachGhe.giay(s, 1);
			Entity e = Vat.cua(o[0], Vat.KHACH);
			boolean co = e instanceof Mannequin && e.entityTags().contains(Vat.THE) && Vat.loCua(e, Vat.KHACH) == o[0];
			kiem("Vat that: khach duoc dung, co the, tra nguoc ra lo", co && "ong_do".equals(KhachGhe.dangO(o[0])), e + " " + KhachGhe.dangO(o[0]));
			NGHE.clear();
			boolean nhan = e != null && bam(ai.get(), e, InteractionHand.MAIN_HAND);
			kiem("Vat that: bam nghe duoc", nhan && NGHE.equals(chuyen("ong_do", 0)), NGHE);
			CongTac.dat("maiam.khach", false);
			KhachGhe.giay(s, 1);
			kiem("Vat that: tat cong tac thi go", e != null && e.isRemoved() && Vat.cua(o[0], Vat.KHACH) == null, e);
			SoNha.so.lo.remove(o[0].id);
		});
		lam("don", TuKiemMaiAmKhach::sangDon);
	}

	private static boolean bam(ServerPlayer p, Entity e, InteractionHand tay) {
		return UseEntityCallback.EVENT.invoker().interact(p, p.level(), tay, e, new EntityHitResult(e)) == InteractionResult.SUCCESS;
	}

	/** Những dòng người bấm phải thấy. */
	private static List<String> chuyen(String ma, int lan) {
		KhachGhe.Khach k = KhachGhe.DS.stream().filter(x -> x.ma().equals(ma)).findFirst().orElseThrow();
		List<String> ds = new ArrayList<>();
		ds.add(k.ten() + ":");
		ds.addAll(List.of(k.chuyen()[lan]));
		return ds;
	}

	private static void vanBan() {
		List<String> sai = new ArrayList<>();
		List<String> cau = new ArrayList<>();
		for (KhachGhe.Khach k : KhachGhe.DS) {
			if (k.chuyen().length != 3) sai.add(k.ma() + " co " + k.chuyen().length + " chuyen");
			for (String[] c : k.chuyen()) {
				if (c.length < 2 || c.length > 4) sai.add(k.ma() + " chuyen " + c.length + " cau");
				for (String x : c) {
					if (x.length() > 140) sai.add(k.ma() + " cau " + x.length());
					cau.add(x);
				}
			}
		}
		kiem("9 khach x 3 chuyen, moi chuyen 2-4 cau, cau <= 140, khong cau nao lap", KhachGhe.DS.size() == 9 && sai.isEmpty() && cau.stream().distinct().count() == cau.size(), sai + " " + cau.size());
	}
}
