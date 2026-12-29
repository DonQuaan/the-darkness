package dqcosu;

import dqchung.CongTac;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.SoVung;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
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
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Tự kiểm thực địa, chỉ có trên server thử (cần Carpet): lệnh dq15-tukiem-cosu-dao, kết quả ở log, dòng [Thu]. */
final class TuKiemCoSuDao {
	private static final Logger LOG = LoggerFactory.getLogger("dqcosu");
	private static final boolean BAT = "local-test-token-000000".equals(System.getenv("BRIDGE_TOKEN"));
	private static final String TEN_A = "CoSuDaoA";
	private static final String TEN_B = "CoSuDaoB";
	private static final Deque<Buoc> VIEC = new ArrayDeque<>();
	/** Các bước dọn: một bước hỏng thì bỏ phần còn lại và nhảy thẳng vào đây. */
	private static final List<Buoc> DON = new ArrayList<>();
	private static final Map<BlockPos, BlockState> CU = new LinkedHashMap<>();
	private static boolean dangDon;
	private static int dem, dat, hong;
	private static String buocDang = "";

	/** i là số tick từ lúc bước bắt đầu; true = xong bước. */
	private interface Buoc {
		boolean chay(int i) throws Exception;
	}

	private interface Viec {
		void chay() throws Exception;
	}

	private TuKiemCoSuDao() {}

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
					StackTraceElement[] vet = e.getStackTrace();
					LOG.error("[Thu] HONG: buoc '{}' nem loi {} tai {}", buocDang, e.toString(), vet.length == 0 ? "?" : vet[0], e);
					if (dangDon) VIEC.poll();
					else sangDon();
				}
				dem = 0;
			}
		});
		CommandRegistrationCallback.EVENT.register((d, r, moi) -> d.register(Commands.literal("dq15-tukiem-cosu-dao")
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
		LOG.info("[Thu] {} cosu-dao: {} ({})", ok ? "DAT " : "HONG", ten, thay);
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

	/** Phép tìm hố gần nhất của màn Niên Biểu. */
	private static Object hoGan(ServerPlayer p) throws Exception {
		var m = ManCoSu.class.getDeclaredMethod("hoGan", ServerPlayer.class);
		m.setAccessible(true);
		return m.invoke(null, p);
	}

	private static Field truong(Class<?> lop, String ten) throws Exception {
		Field f = lop.getDeclaredField(ten);
		f.setAccessible(true);
		return f;
	}

	/** Trả người giả về trạng thái lành: hết gục, sinh tồn, đầy máu, không còn đà rơi (dữ liệu này được lưu qua lần chạy). */
	private static void lanhLan(ServerPlayer p) {
		if (Guc.dangGuc(p)) Guc.ep(p, false);
		p.setGameMode(GameType.SURVIVAL);
		p.setHealth(p.getMaxHealth());
		p.setDeltaMovement(Vec3.ZERO);
		p.resetFallDistance();
	}

	/** Đúng gói máy người chơi gửi khi bấm chuột phải. */
	private static void bam(ServerPlayer p, UUID dich, InteractionHand tay) {
		Entity e = p.level().getEntity(dich);
		if (e == null) throw new IllegalStateException("khong thay thuc the de bam");
		p.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
		p.connection.handleInteract(new ServerboundInteractPacket(e.getId(), tay, new Vec3(0, 0.5, 0), false));
	}

	private static int thucThe(ServerLevel w, BlockPos san) {
		return w.getEntitiesOfClass(Entity.class, new AABB(san).inflate(48), e -> e.entityTags().contains(VatSu.THE)).size();
	}

	private static Map<BlockPos, BlockState> hop(ServerLevel w, BlockPos giua) {
		Map<BlockPos, BlockState> m = new LinkedHashMap<>();
		for (BlockPos q : BlockPos.betweenClosed(giua.offset(-10, -10, -10), giua.offset(10, 10, 10))) m.put(q.immutable(), w.getBlockState(q));
		return m;
	}

	private static long khac(ServerLevel w, Map<BlockPos, BlockState> m) {
		return m.entrySet().stream().filter(x -> w.getBlockState(x.getKey()) != x.getValue()).count();
	}

	private static void hen(MinecraftServer s) {
		ServerLevel w = s.overworld();
		BlockPos sinh = w.getRespawnData().pos();
		BlockPos san = new BlockPos(sinh.getX() + 60, 200, sinh.getZ() - 60);
		Supplier<ServerPlayer> a = () -> s.getPlayerList().getPlayerByName(TEN_A);
		Supplier<ServerPlayer> b = () -> s.getPlayerList().getPlayerByName(TEN_B);

		boolean[] cu = new boolean[1];
		Object[] giu = new Object[5];
		boolean[] daTrao = new boolean[1];
		Path[] tam = new Path[1];
		List<UUID> ids = new ArrayList<>();
		Map<String, List<ItemStack>> tui = new LinkedHashMap<>();
		var coCongCu = HoKhai.coCong;
		var khepCu = Hom.khep;
		var loaCu = DqCoSu.loa;
		var loNhaCu = SoVung.loNha;
		var vungCu = SoVung.cacVung;
		var mayCu = SoVung.hopMay;
		var congTrinhCu = SoVung.hopCongTrinh;
		List<String> bao = new ArrayList<>();
		int[] soKhep = {0};
		SoSu.DiTich d = new SoSu.DiTich();
		SoSu.Vu v = new SoSu.Vu();
		int[] n = {0};
		List<Map<BlockPos, BlockState>> anh = new ArrayList<>();
		CU.clear();

		Viec traSo = () -> {
			if (!daTrao[0]) return;
			SoSu.tep = (Path) giu[0];
			SoSu.tepDiTich = (Path) giu[1];
			SoSu.so = (SoSu.So) giu[2];
			SoSu.daGhi = (String) giu[3];
			SoSu.daGhiDiTich = (String) giu[4];
		};
		QuetDiTich.Kho[] kho = new QuetDiTich.Kho[1];

		DON.add(buoc(() -> {
			for (ServerPlayer p : new ServerPlayer[] {a.get(), b.get()}) if (p != null && Guc.dangGuc(p)) Guc.ep(p, false);
			CongTac.dat("cosu", false);
		}));
		DON.add(i -> i >= 3);
		DON.add(buoc(() -> {
			VatSu.goHet();
			HoKhai.coCong = coCongCu;
			Hom.khep = khepCu;
			DqCoSu.loa = loaCu;
			SoVung.loNha = loNhaCu;
			SoVung.cacVung = vungCu;
			SoVung.hopMay = mayCu;
			SoVung.hopCongTrinh = congTrinhCu;
			HoKhai.quenLuot();
			Hom.LAN.clear();
			traSo.chay();
			if (kho[0] != null) QuetDiTich.kho = kho[0];
			CauHinh.doc(DqCoSu.tepCauHinh());
			CU.forEach((p, st) -> w.setBlock(p, st, 18));
			CU.clear();
			CongTac.dat("cosu", cu[0]);
			for (String ten : List.of(TEN_A, TEN_B)) {
				ServerPlayer p = s.getPlayerList().getPlayerByName(ten);
				if (p == null) continue;
				var inv = p.getInventory();
				List<ItemStack> cuTui = tui.getOrDefault(ten, List.of());
				for (int i = 0; i < cuTui.size(); i++) inv.setItem(i, cuTui.get(i).copy());
				lanhLan(p);
				((AttachmentTarget) p).removeAttached((AttachmentType<?>) truong(HoSo.class, "LOAI").get(null));
				lenhMc(s, "player " + ten + " kill");
			}
		}));
		DON.add(doi("nguoi gia ra", 200, () -> a.get() == null && b.get() == null));
		DON.add(buoc(() -> {
			for (UUID id : ids) {
				((Map<?, ?>) truong(HoSo.class, "BANG").get(null)).remove(id);
				Files.deleteIfExists(s.getWorldPath(LevelResource.ROOT).resolve("quantri/ho-so/ban-sao/" + id + ".json"));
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
			cu[0] = CongTac.bat("cosu");
			CongTac.dat("cosu", false);
		});
		cho(3);
		lam("trao so", () -> {
			tam[0] = Files.createTempDirectory("dq-cosu-dao");
			giu[0] = SoSu.tep;
			giu[1] = SoSu.tepDiTich;
			giu[2] = SoSu.so;
			giu[3] = SoSu.daGhi;
			giu[4] = SoSu.daGhiDiTich;
			daTrao[0] = true;
			SoSu.tep = tam[0].resolve("cosu.json");
			SoSu.tepDiTich = tam[0].resolve("cosu-ditich.json");
			SoSu.so = new SoSu.So();
			SoSu.daGhi = "";
			SoSu.daGhiDiTich = "";
			// kho giả đánh dấu hỏng: không quét đĩa, không viết sử vào sổ thử
			kho[0] = QuetDiTich.kho;
			QuetDiTich.kho = new QuetDiTich.Kho();
			QuetDiTich.kho.vo = true;
			CauHinh.doc(Path.of("khong-co-tep-nay"));
			SoVung.loNha = List::of;
			SoVung.cacVung = c -> List.of();
			SoVung.hopMay = c -> List.of();
			SoVung.hopCongTrinh = c -> List.of();
			HoKhai.coCong = (vu, p) -> vu.cong.add(p.getUUID());
			Hom.khep = (vu, p) -> {
				soKhep[0]++;
				vu.tt = SoSu.TrangThai.XONG;
			};
			DqCoSu.loa = c -> bao.add(c.getString());
			HoKhai.quenLuot();
			Hom.LAN.clear();
			for (String ten : List.of(TEN_A, TEN_B)) {
				lenhMc(s, "player " + ten + " spawn at " + (san.getX() + 0.5) + " " + (san.getY() + 1) + " " + (san.getZ() + 0.5) + " facing 0 0 in minecraft:overworld in survival");
			}
		});
		VIEC.add(doi("nguoi gia vao", 400, () -> a.get() != null && b.get() != null));
		lam("dung san", () -> {
			for (int x = -22; x <= 22; x++) {
				for (int z = -22; z <= 22; z++) {
					BlockPos p = san.offset(x, 0, z);
					CU.put(p, w.getBlockState(p));
					w.setBlock(p, Blocks.STONE.defaultBlockState(), 18);
				}
			}
			for (ServerPlayer p : new ServerPlayer[] {a.get(), b.get()}) {
				ids.add(p.getUUID());
				p.teleportTo(san.getX() + 0.5, san.getY() + 1, san.getZ() + 0.5);
				lanhLan(p);
				var inv = p.getInventory();
				List<ItemStack> ds = new ArrayList<>();
				for (int i = 0; i < inv.getContainerSize(); i++) ds.add(inv.getItem(i).copy());
				tui.put(p.getGameProfile().name(), ds);
				inv.clearContent();
				p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BRUSH));
			}
		});
		cho(30);
		lam("dung so gia", () -> {
			KichBan.Bo bo = KichBan.tatCa().get(0);
			d.ct = "dqcosu:thu";
			d.id = (san.getX() >> 4) + "," + (san.getZ() >> 4) + "@" + d.ct;
			d.ten = "Di tích thử";
			d.ho = "thap";
			d.mx = san.getX();
			d.mz = san.getZ();
			d.hop = new int[] {san.getX() - 4, san.getY() + 1, san.getZ() - 4, san.getX() + 4, san.getY() + 6, san.getZ() + 4};
			v.ma = bo.ma();
			v.kieu = bo.kieu();
			v.cx = san.getX() - 6;
			v.cz = san.getZ() + 15;
			for (String vai : bo.vai().keySet()) v.noi.put(vai, d.id);
			SoSu.so.di.put(d.id, d);
			SoSu.so.vu.add(v);
			n[0] = bo.mau().size();
			CongTac.dat("cosu", true);
		});
		cho(30);

		// ---- chỗ hố ----
		lam("cho ho", () -> {
			BlockPos p = d.hoKhai;
			kiem("ho duoc dung, 3 thuc the", p != null && VatSu.cua("h:" + d.id) != null && thucThe(w, san) == 3, p + " " + thucThe(w, san));
			boolean ngoai = p.getX() < d.hop[0] || p.getX() > d.hop[3] || p.getZ() < d.hop[2] || p.getZ() > d.hop[5];
			kiem("ho ngoai hop, tren nen dac, khong trong nuoc", ngoai && w.getBlockState(p.below()).isFaceSturdy(w, p.below(), net.minecraft.core.Direction.UP)
				&& w.getFluidState(p).isEmpty() && w.getFluidState(p.below()).isEmpty(), p);

			SoVung.loNha = () -> List.of(new int[] {p.getX(), p.getY(), p.getZ()});
			VatSu.goHet();
			VatSu.soat(w);
			BlockPos moi = d.hoKhai;
			kiem("cho dau vuong nha gia: chon cho khac", moi != null && !moi.equals(p) && SoVung.vuong(w, moi, 8) == null, p + " -> " + moi);

			SoVung.cacVung = c -> List.of(new int[] {san.getX() - 100, san.getZ() - 100, san.getX() + 100, san.getZ() + 100});
			d.hoKhai = null;
			d.lan = 0;
			VatSu.goHet();
			VatSu.soat(w);
			kiem("vuong ca 16: van co ho o moc", d.hoKhai != null && d.hoKhai.getX() == d.mx && d.hoKhai.getZ() == d.mz && d.lan == HoKhai.THU_CHO && thucThe(w, san) == 3,
				d.hoKhai + " " + d.lan);

			SoVung.loNha = List::of;
			SoVung.cacVung = c -> List.of();
			d.hoKhai = null;
			d.lan = 0;
			VatSu.goHet();
			VatSu.soat(w);
			anh.add(hop(w, d.hoKhai));
			a.get().teleportTo(d.hoKhai.getX() + 2.0, d.hoKhai.getY(), d.hoKhai.getZ() + 0.5);
			b.get().teleportTo(d.hoKhai.getX() - 1.0, d.hoKhai.getY(), d.hoKhai.getZ() + 0.5);
		});
		cho(15);

		// ---- không được gì ----
		lam("khong duoc gi", () -> {
			ServerPlayer p = a.get();
			UUID o = VatSu.cua("h:" + d.id)[2];
			BooleanSupplier khongGi = () -> HoKhai.luotDo(d) == 0 && v.tim.isEmpty();

			p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
			bam(p, o, InteractionHand.MAIN_HAND);
			kiem("tay khong: khong duoc gi", khongGi.getAsBoolean() && !HoKhai.quet(p, d), HoKhai.luotDo(d));
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SHOVEL));
			bam(p, o, InteractionHand.MAIN_HAND);
			kiem("cam xeng: khong duoc gi", khongGi.getAsBoolean() && !HoKhai.quet(p, d) && p.getMainHandItem().getDamageValue() == 0, HoKhai.luotDo(d));
			p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
			p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.BRUSH));
			bam(p, o, InteractionHand.OFF_HAND);
			kiem("tay phu: khong duoc gi", khongGi.getAsBoolean() && p.getOffhandItem().getDamageValue() == 0, HoKhai.luotDo(d));
			p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BRUSH));

			p.setGameMode(GameType.CREATIVE);
			bam(p, o, InteractionHand.MAIN_HAND);
			kiem("sang tao: khong duoc gi", khongGi.getAsBoolean() && !HoKhai.quet(p, d), HoKhai.luotDo(d));
			p.setGameMode(GameType.SPECTATOR);
			bam(p, o, InteractionHand.MAIN_HAND);
			kiem("khan gia: khong duoc gi", khongGi.getAsBoolean() && !HoKhai.quet(p, d), HoKhai.luotDo(d));
			p.setGameMode(GameType.SURVIVAL);

			boolean guc = Guc.ep(p, true);
			bam(p, o, InteractionHand.MAIN_HAND);
			boolean khong = khongGi.getAsBoolean() && !HoKhai.quet(p, d);
			Guc.ep(p, false);
			kiem("dang guc: khong duoc gi", guc && khong, guc + " " + HoKhai.luotDo(d));

			CongTac.dat("cosu", false);
			bam(p, o, InteractionHand.MAIN_HAND);
			boolean tat = khongGi.getAsBoolean() && !HoKhai.quet(p, d);
			CongTac.dat("cosu", true);
			kiem("cosu tat: khong duoc gi", tat && p.getMainHandItem().getDamageValue() == 0, HoKhai.luotDo(d));
		});
		cho(12);

		// ---- lớp 1: một người quét, một người đứng xem ----
		lam("4 luot don", () -> bam(a.get(), VatSu.cua("h:" + d.id)[2], InteractionHand.MAIN_HAND));
		for (int i = 0; i < 3; i++) {
			cho(1);
			lam("4 luot don", () -> bam(a.get(), VatSu.cua("h:" + d.id)[2], InteractionHand.MAIN_HAND));
		}
		lam("4 luot don trong 5 nhip", () -> kiem("4 luot don trong 5 nhip: chi tinh 1", HoKhai.luotDo(d) == 1 && a.get().getMainHandItem().getDamageValue() == 1,
			HoKhai.luotDo(d) + " " + a.get().getMainHandItem().getDamageValue()));
		for (int i = 0; i < 3; i++) {
			cho(10);
			lam("luot cach 10 nhip", () -> bam(a.get(), VatSu.cua("h:" + d.id)[2], InteractionHand.MAIN_HAND));
		}
		lam("xong lop 1", () -> {
			int hao = a.get().getMainHandItem().getDamageValue();
			kiem("bam that 4 luot: co mau, choi hao dung 4", v.tim.size() == 1 && v.tt == SoSu.TrangThai.MO && hao == 4 && bao.size() == 1, v.tim + " " + hao + " " + bao);
			kiem("nguoi dung xem khong co cong", v.cong.equals(Set.of(a.get().getUUID())), v.cong);
			kiem("so duoc ghi ngay", Files.exists(SoSu.tep), SoSu.tep);
			v.cong.clear();
		});

		// ---- lớp 2: hai người cùng quét, chổi của A còn 1 độ bền ----
		cho(10);
		lam("choi sap gay", () -> {
			ItemStack choi = new ItemStack(Items.BRUSH);
			choi.setDamageValue(choi.getMaxDamage() - 1);
			a.get().setItemInHand(InteractionHand.MAIN_HAND, choi);
			bam(a.get(), VatSu.cua("h:" + d.id)[2], InteractionHand.MAIN_HAND);
			kiem("choi con 1 do ben: gay dung luot, luot van tinh", a.get().getMainHandItem().isEmpty() && HoKhai.luotDo(d) == 1, a.get().getMainHandItem() + " " + HoKhai.luotDo(d));
			a.get().setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BRUSH));
		});
		for (int i = 0; i < 3; i++) {
			int luot = i;
			cho(10);
			lam("hai nguoi quet", () -> bam(luot % 2 == 0 ? b.get() : a.get(), VatSu.cua("h:" + d.id)[2], InteractionHand.MAIN_HAND));
		}
		lam("xong lop 2", () -> kiem("hai nguoi cung quet mot lop: ca hai co cong", v.tim.size() == 2 && v.cong.equals(Set.of(a.get().getUUID(), b.get().getUUID())), v.cong));

		// ---- đào hết ----
		lam("dao het", () -> {
			// nhiều lượt trong một nhịp: bỏ khoảng cách lượt cho đoạn này
			CauHinh.cachLuot = 0;
			// B luôn bấm ngay sau A, rơi vào nhịp chờ chung của hố: không tính lượt nhưng vẫn có công ở lớp đó
			int daCo = v.tim.size();
			boolean aDuoc = HoKhai.quet(a.get(), d);
			CauHinh.cachLuot = 10;
			boolean bDuoc = HoKhai.quet(b.get(), d);
			int dem = HoKhai.luotDo(d);
			CauHinh.cachLuot = 0;
			for (int i = 0; i < 40 && v.tim.size() == daCo; i++) HoKhai.quet(a.get(), d);
			kiem("B bam trong nhip cho cua A: khong tinh luot, van co cong o lop do", aDuoc && !bDuoc && dem == 1 && v.tim.size() == daCo + 1
				&& List.copyOf(v.tim.values()).getLast().contains(b.get().getUUID()), dem + " " + daCo + " -> " + v.tim.size());
			for (int i = 0; i < 40 && HoKhai.lopQuet(d) > 1; i++) HoKhai.quet(a.get(), d);
			boolean truoc = hoGan(a.get()) == d && HoKhai.lopCon(d) == 1;
			v.tt = SoSu.TrangThai.XONG;
			Object gan = hoGan(a.get());
			int viec = HoKhai.lopCon(d);
			boolean quetDuoc = HoKhai.quet(a.get(), d);
			v.tt = SoSu.TrangThai.MO;
			kiem("vu XONG con mot lop: phep tim ho gan nhat khong tra ho do", truoc && gan == null && viec == 0 && quetDuoc, truoc + " " + (gan == null) + " " + viec + " " + quetDuoc);
			for (int i = 0; i < 40 && HoKhai.lopQuet(d) > 0; i++) HoKhai.quet(a.get(), d);
			CauHinh.cachLuot = 10;
			UUID[] id = VatSu.cua("h:" + d.id);
			int hao = a.get().getMainHandItem().getDamageValue();
			boolean them = HoKhai.quet(a.get(), d);
			kiem("dao het lop: o cham mat, quet them khong ra mau", v.tim.size() == n[0] && id != null && id[2] == null && !them && a.get().getMainHandItem().getDamageValue() == hao,
				v.tim.size() + "/" + n[0] + " " + them);
			kiem("khong khoi nao doi quanh ho", khac(w, anh.get(0)) == 0, khac(w, anh.get(0)));
		});
		cho(2);
		lam("2 thuc the", () -> kiem("ho khai het: con khoi va chu", thucThe(w, san) == 2, thucThe(w, san)));

		// ---- đào thử ----
		lam("dao thu", () -> {
			ServerPlayer p = a.get();
			double x = v.cx + 0.5, y = san.getY() + 1, z = v.cz + 0.5;
			anh.add(hop(w, new BlockPos(v.cx + 12, san.getY() + 1, v.cz)));
			p.teleportTo(x, y, z);
			v.tt = SoSu.TrangThai.MO;
			String chua = Hom.daoThu(p);
			kiem("vu chua luan: dung dung diem cung khong", v.hom == null && Hom.TRUOT.equals(chua), chua);
			v.tt = SoSu.TrangThai.LUAN;
			String lai = Hom.daoThu(p);
			kiem("hai lan trong 30 giay: lan hai bi tu choi", v.hom == null && Hom.CHO.equals(lai), lai);

			Hom.LAN.clear();
			p.teleportTo(x + 13, y, z);
			String xa13 = Hom.daoThu(p);
			kiem("13 khoi: khong co hom", v.hom == null, xa13);
			Hom.LAN.clear();
			p.teleportTo(x + 500, y, z);
			String xa500 = Hom.daoThu(p);
			kiem("cau truot giong het o 13 va 500 khoi", xa13 != null && xa13.equals(xa500), xa13 + " | " + xa500);

			Hom.LAN.clear();
			lenhMc(s, "execute in minecraft:the_nether run tp " + TEN_A + " " + x + " " + y + " " + z);
			boolean oNether = a.get().level().dimension() == net.minecraft.world.level.Level.NETHER;
			String nether = Hom.daoThu(a.get());
			kiem("o Nether cung x, z: khong", oNether && v.hom == null && Hom.TRUOT.equals(nether), oNether + " " + nether);
			lenhMc(s, "execute in minecraft:overworld run tp " + TEN_A + " " + (x + 12) + " " + y + " " + z + " 0 0");
			Hom.LAN.clear();
			String trung = Hom.daoThu(a.get());
			kiem("12 khoi: hom hien truoc mat", v.hom != null && Hom.CO_HOM.equals(trung) && VatSu.cua("o:" + v.ma) != null, v.hom + " " + trung);
		});
		cho(5);

		// ---- mồ côi, đi xa, tắt bật ----
		lam("mo coi", () -> {
			Entity e = EntityTypes.INTERACTION.create(w, EntitySpawnReason.COMMAND);
			e.snapTo(san.getX() + 0.5, san.getY() + 1, san.getZ() + 0.5, 0, 0);
			e.addTag(VatSu.THE);
			w.addFreshEntity(e);
			giu_moCoi = e;
		});
		cho(2);
		lam("mo coi bi xoa", () -> {
			kiem("mo coi bi xoa sau 2 nhip", giu_moCoi.isRemoved() && thucThe(w, san) == 5, giu_moCoi.getRemovalReason() + " " + thucThe(w, san));
			// bệ đá ở chỗ xa: người giả không rơi, không dồn đà rơi mang về sân
			for (BlockPos q : BlockPos.betweenClosed(san.offset(119, 0, -1), san.offset(121, 0, 1))) {
				CU.put(q.immutable(), w.getBlockState(q));
				w.setBlock(q, Blocks.STONE.defaultBlockState(), 18);
			}
			for (ServerPlayer p : new ServerPlayer[] {a.get(), b.get()}) {
				p.setGameMode(GameType.CREATIVE);
				p.teleportTo(san.getX() + 120.5, san.getY() + 1, san.getZ() + 0.5);
			}
		});
		cho(25);
		lam("di xa", () -> {
			kiem("moi nguoi di xa: go het", VatSu.soBo() == 0 && thucThe(w, san) == 0, VatSu.soBo() + " " + thucThe(w, san));
			for (ServerPlayer p : new ServerPlayer[] {a.get(), b.get()}) {
				p.teleportTo(san.getX() + 0.5, san.getY() + 1, san.getZ() + 0.5);
				lanhLan(p);
			}
		});
		cho(45);
		lam("ve lai", () -> {
			kiem("ve: dung mot bo moi thu", VatSu.soBo() == 2 && thucThe(w, san) == 5, VatSu.soBo() + " " + thucThe(w, san));
			CongTac.dat("cosu", false);
		});
		cho(40);
		lam("tat", () -> {
			kiem("tat cosu: 0 thuc the trong 2 giay", thucThe(w, san) == 0, thucThe(w, san));
			CongTac.dat("cosu", true);
		});
		cho(45);
		lam("bat lai", () -> {
			kiem("bat lai: hom chua mo van con", v.hom != null && VatSu.cua("o:" + v.ma) != null && thucThe(w, san) == 5, v.hom + " " + thucThe(w, san));
			a.get().teleportTo(v.hom.getX() + 0.5, v.hom.getY(), v.hom.getZ() - 1.0);
		});
		cho(10);
		lam("mo hom", () -> {
			ServerPlayer p = a.get();
			kiem("truoc khi mo: nguoi bam con dao duoc", HoKhai.duocLam(p), p.gameMode() + " mau " + p.getHealth() + " guc " + Guc.dangGuc(p) + " " + v.tt);
			UUID o = VatSu.cua("o:" + v.ma)[2];
			bam(a.get(), o, InteractionHand.MAIN_HAND);
			Entity cuaHom = w.getEntity(o);
			if (cuaHom != null && !cuaHom.isRemoved()) bam(a.get(), o, InteractionHand.MAIN_HAND);
			boolean lanHai = Hom.mo(a.get(), v);
			kiem("mo hom hai lan lien: khep chay dung mot lan", soKhep[0] == 1 && !lanHai && v.hom == null, soKhep[0] + " " + lanHai);
			kiem("khong khoi nao doi quanh hom", khac(w, anh.get(1)) == 0, khac(w, anh.get(1)));
		});
		cho(2);
		lam("hom go", () -> kiem("mo xong: hom bien mat", VatSu.cua("o:" + v.ma) == null && thucThe(w, san) == 2, thucThe(w, san)));
		// ---- hai vụ chung một di tích: vụ đã khép phải nhường vụ đang mở ----
		lam("vu khep nhuong vu mo", () -> {
			List<KichBan.Bo> bo = KichBan.tatCa().stream().sorted(java.util.Comparator.comparingInt(KichBan.Bo::thu)).toList();
			SoSu.DiTich chung = new SoSu.DiTich();
			chung.id = "0,0@dqcosu:thu-chung";
			SoSu.Vu khep = new SoSu.Vu(), mo = new SoSu.Vu();
			khep.ma = bo.get(0).ma();
			mo.ma = bo.get(1).ma();
			for (String vai : bo.get(0).vai().keySet()) khep.noi.put(vai, chung.id);
			for (String vai : bo.get(1).vai().keySet()) mo.noi.put(vai, chung.id);
			// vụ khép còn sót đúng một mẩu
			List<String> mau = SoSu.mauO(khep, chung);
			for (String m : mau.subList(1, mau.size())) khep.tim.put(m, Set.of());
			khep.tt = SoSu.TrangThai.XONG;
			mo.tt = SoSu.TrangThai.MO;
			SoSu.So soTruoc = SoSu.so;
			SoSu.so = new SoSu.So();
			SoSu.so.vu.add(khep);
			SoSu.so.vu.add(mo);
			ServerPlayer p = a.get();
			lanhLan(p);
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BRUSH));
			HoKhai.quenLuot();
			CauHinh.cachLuot = 0;
			int truoc = khep.tim.size();
			for (int i = 0; i < CauHinh.luotMoiLop; i++) HoKhai.quet(p, chung);
			kiem("chung di tich: lop dau thuoc vu dang mo", mo.tim.size() == 1 && khep.tim.size() == truoc, mo.tim.size() + " " + khep.tim.size() + "/" + truoc);
			for (int i = 0; i < 200 && HoKhai.lopQuet(chung) > 0; i++) {
				p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BRUSH));
				HoKhai.quet(p, chung);
			}
			kiem("chung di tich: het vu mo thi lop vu khep van quet duoc", khep.tim.size() == truoc + 1, khep.tim.size() + "/" + truoc);
			CauHinh.cachLuot = 10;
			HoKhai.quenLuot();
			SoSu.so = soTruoc;
		});
		lam("don", TuKiemCoSuDao::sangDon);
	}

	/** Thực thể mồ côi đang theo dõi. */
	private static Entity giu_moCoi;
}
