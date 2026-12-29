package dqcuudao;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.InteractionHand;
import dqchung.CongTac;
import dqchung.HoSo;
import dqchung.KinhNghiem;
import dqchung.SoVung;
import dqchung.TreoMay;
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
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Tự kiểm chân ý của Cửu Đạo, chỉ có trên server thử (cần Carpet): lệnh dq15-tukiem-cuudao-chany, kết quả ở log, dòng [Thu]. */
final class TuKiemCuuDaoChanY {
	private static final Logger LOG = LoggerFactory.getLogger("dqcuudao");
	private static final boolean BAT = "local-test-token-000000".equals(System.getenv("BRIDGE_TOKEN"));
	private static final String TEN = "ThuChanY1", TEN_B = "ThuChanY2";
	private static final List<String> KHOA = List.of("cuudao", "cuudao.suc", "cuudao.kiep", "cuudao.chany");
	private static final Deque<Buoc> VIEC = new ArrayDeque<>();
	/** Các bước dọn: một bước hỏng thì bỏ phần còn lại và nhảy thẳng vào đây. */
	private static final List<Buoc> DON = new ArrayList<>();
	private static final Map<BlockPos, BlockState> CU = new LinkedHashMap<>();
	private static final List<Entity> THU = new ArrayList<>();
	/** Người nhận của từng gói hạt quặng. */
	private static final List<UUID> GUI = new ArrayList<>();
	private static boolean dangDon;
	private static int dem, dat, hong;

	/** i là số tick từ lúc bước bắt đầu; true = xong bước. */
	private interface Buoc {
		boolean chay(int i) throws Exception;
	}

	private interface Viec {
		void chay() throws Exception;
	}

	private TuKiemCuuDaoChanY() {}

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
		CommandRegistrationCallback.EVENT.register((d, r, moi) -> d.register(Commands.literal("dq15-tukiem-cuudao-chany")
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
		LOG.info("[Thu] {} cuudao-chany: {} ({})", ok ? "DAT " : "HONG", ten, thay);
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

	private static void dat(ServerLevel w, BlockPos o, BlockState st) {
		CU.putIfAbsent(o.immutable(), w.getBlockState(o));
		w.setBlock(o, st, 18);
	}

	/** Đặt một khối lên ô nen bằng đường thật của người chơi. */
	private static void datTay(ServerPlayer p, BlockPos nen, net.minecraft.world.item.Item mon) {
		p.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(mon));
		p.gameMode.useItemOn(p, p.level(), p.getMainHandItem(), InteractionHand.MAIN_HAND, new net.minecraft.world.phys.BlockHitResult(
			net.minecraft.world.phys.Vec3.atCenterOf(nen).add(0, 0.5, 0), net.minecraft.core.Direction.UP, nen, false));
	}

	private static void dung(ServerPlayer p, BlockPos san, double dx, double dz) {
		p.teleportTo(san.getX() + 0.5 + dx, san.getY() + 1, san.getZ() + 0.5 + dz);
	}

	/** Đặt chính đạo thẳng vào hồ sơ, bỏ qua phí và hạn đổi. */
	private static void chinh(ServerPlayer p, Dao d) {
		HoSo.ghiChu(p, "cuudao.chinh", d.ma);
		ChanY.go(p);
	}

	/** Đứng dậy một nhịp rồi khom đứng yên đúng số mẫu; mẫu đầu chỉ ghi chỗ đứng. */
	private static void khom(ServerPlayer p, int mau) {
		p.setShiftKeyDown(false);
		ChanY.giay(p);
		p.setShiftKeyDown(true);
		for (int i = 0; i < mau; i++) ChanY.giay(p);
	}

	/** Mỗi mẫu dời 5 khối khi đang chạy nhanh, tới lui trên sàn. */
	private static void chay(ServerPlayer p, BlockPos san, int mau) {
		for (int i = 0; i < mau; i++) {
			p.setSprinting(true);
			p.setPos(san.getX() + 0.5 + (p.getX() > san.getX() + 1 ? -2.5 : 2.5), p.getY(), p.getZ());
			ChanY.giay(p);
		}
	}

	private static boolean co(LivingEntity ai, net.minecraft.resources.Identifier id, boolean mau) {
		return ai.getAttribute(mau ? Attributes.MAX_HEALTH : Attributes.MOVEMENT_SPEED).getModifier(id) != null;
	}

	private static Mob sinhVat(ServerLevel w, Mob m, BlockPos o) {
		m.snapTo(o.getX() + 0.5, o.getY(), o.getZ() + 0.5, 0, 0);
		m.setNoAi(true);
		w.addFreshEntity(m);
		THU.add(m);
		return m;
	}

	private static int lua(ServerLevel w, BlockPos o) {
		BlockState st = w.getBlockState(o);
		return st.getBlock() instanceof CropBlock c ? c.getAge(st) : -1;
	}

	private static void hen(MinecraftServer s) {
		ServerLevel w = s.overworld();
		BlockPos sinh = w.getRespawnData().pos();
		BlockPos san = new BlockPos(sinh.getX() - 24, 200, sinh.getZ() - 48);
		Supplier<ServerPlayer> a = () -> s.getPlayerList().getPlayerByName(TEN);
		Supplier<ServerPlayer> b = () -> s.getPlayerList().getPlayerByName(TEN_B);
		boolean[] cu = new boolean[KHOA.size()];
		boolean[] daLuu = new boolean[1];
		List<UUID> id = new ArrayList<>();
		BiConsumer<ServerPlayer, BlockPos> hatCu = ChanY.hat;
		Function<String, List<int[]>> vungCu = SoVung.cacVung;
		AABB quanh = new AABB(san).inflate(30);
		CU.clear();
		THU.clear();
		GUI.clear();

		DON.add(buoc(() -> {
			ChanY.hat = hatCu;
			SoVung.cacVung = vungCu;
			TuVi.batKipThu = null;
			TuVi.nhanThu = null;
			DoTuoi.xoaHet();
			if (daLuu[0]) {
				CongTac.dat("cuudao", true); // khoá con chỉ ghi đúng nghĩa khi khoá cha bật
				for (int i = 1; i < KHOA.size(); i++) CongTac.dat(KHOA.get(i), cu[i]);
				CongTac.dat("cuudao", cu[0]);
			}
			for (ServerPlayer p : new ServerPlayer[] {a.get(), b.get()}) {
				if (p == null) continue;
				if (!id.contains(p.getUUID())) id.add(p.getUUID());
				p.stopRiding();
				ChanY.go(p);
				ChanY.CHO_NHAN.remove(p.getUUID());
				ChanY.CHO_DAT.remove(p.getUUID());
				p.setShiftKeyDown(false);
				p.setSprinting(false);
				TreoMay.ep(p.getUUID(), null);
				TuVi.quen(p.getUUID());
				p.getInventory().clearContent();
				p.setExperienceLevels(0);
				p.setExperiencePoints(0);
				((AttachmentTarget) p).removeAttached((AttachmentType<?>) truong(HoSo.class, "LOAI").get(null));
				TuKiemCuuDaoNen.xoaThongKe(p);
				lenhMc(s, "player " + p.getGameProfile().name() + " kill");
			}
			THU.forEach(Entity::discard);
			THU.clear();
			w.getEntitiesOfClass(ItemEntity.class, quanh).forEach(Entity::discard);
			CU.forEach((p, st) -> w.setBlock(p, st, 18));
			CU.clear();
		}));
		DON.add(buoc(() -> {
			for (BlockPos o : List.of(san.offset(-9, 1, 2), san.offset(-6, 1, 2), san.offset(-9, 1, -2), san.offset(-8, 1, -2), san.offset(-9, 1, 4))) DauViTri.boBen(DauViTri.Cho.cua(w, o));
			for (int i = -2; i <= 3; i++) for (int z : new int[] {0, -4}) DauViTri.boBen(DauViTri.Cho.cua(w, san.offset(-13 + i, 1, z)));
		}));
		DON.add(doi("nguoi gia ra", 200, () -> a.get() == null && b.get() == null));
		DON.add(buoc(() -> {
			for (UUID u : id) {
				((Map<?, ?>) truong(HoSo.class, "BANG").get(null)).remove(u);
				Path goc = s.getWorldPath(LevelResource.ROOT).resolve("quantri/ho-so");
				Files.deleteIfExists(goc.resolve("ban-sao/" + u + ".json"));
			}
			if (daLuu[0]) {
				boolean dung = true;
				for (int i = 0; i < KHOA.size(); i++) dung &= CongTac.bat(KHOA.get(i)) == cu[i];
				kiem("cong tac ve dung nhu truoc bai", dung, dung);
			}
			LOG.info("[Thu] TONG: {} dat, {} hong", dat, hong);
		}));

		lam(() -> {
			cu[0] = CongTac.bat("cuudao");
			CongTac.dat("cuudao", true);
			for (int i = 1; i < KHOA.size(); i++) cu[i] = CongTac.bat(KHOA.get(i));
			daLuu[0] = true;
			CongTac.dat("cuudao.suc", false);
			CongTac.dat("cuudao.kiep", false);
			CongTac.dat("cuudao.chany", true);
			for (int x = -16; x <= 16; x++) for (int z = -4; z <= 4; z++) dat(w, san.offset(x, 0, z), Blocks.STONE.defaultBlockState());
			for (String ten : List.of(TEN, TEN_B)) {
				lenhMc(s, "player " + ten + " spawn at " + (san.getX() + 0.5) + " " + (san.getY() + 1) + " " + (san.getZ() + 0.5) + " facing 0 0 in minecraft:overworld in survival");
			}
		});
		VIEC.add(doi("nguoi gia vao", 400, () -> a.get() != null && b.get() != null));
		cho(110); // đồ phát lúc vào tới muộn vài nhịp
		lam(() -> {
			for (ServerPlayer p : new ServerPlayer[] {a.get(), b.get()}) {
				id.add(p.getUUID());
				p.setGameMode(GameType.SURVIVAL);
				p.getInventory().clearContent();
				p.setExperienceLevels(0);
				p.setExperiencePoints(0);
				TreoMay.ep(p.getUUID(), false);
				TuKiemCuuDaoNen.xoaThongKe(p);
				TuVi.khaiMo(p);
			}
			dung(a.get(), san, 0, 0);
			dung(b.get(), san, 5, 0);
		});
		cho(25);

		lam(() -> {
			ServerPlayer p = a.get();
			for (Dao d : Dao.values()) TuVi.dat(p, d, 0);
			HoSo.ghiSo(p, "cuudao.canh", 2);
			TuVi.dat(p, Dao.KHAISON, Dao.diemCap(20));
			String truc = ChanY.chon(p, Dao.KHAISON);
			HoSo.ghiSo(p, "cuudao.canh", 3);
			TuVi.dat(p, Dao.KHAISON, Dao.diemCap(20) - 1);
			String thieu = ChanY.chon(p, Dao.KHAISON);
			TuVi.dat(p, Dao.KHAISON, Dao.diemCap(20));
			String du = ChanY.chon(p, Dao.KHAISON);
			kiem("chon: Truc Co khong duoc, cap 19 bi tu choi, cap 20 duoc", truc != null && thieu != null && du == null && ChanY.chinh(p) == Dao.KHAISON,
				truc + " | " + thieu + " | " + du);

			TuVi.dat(p, Dao.DIENVIEN, Dao.diemCap(20));
			p.giveExperiencePoints(1500);
			long xp = KinhNghiem.co(p);
			String som = ChanY.chon(p, Dao.DIENVIEN);
			boolean giu = KinhNghiem.co(p) == xp && ChanY.chinh(p) == Dao.KHAISON;
			HoSo.ghiSo(p, "cuudao.chinhphut", HoSo.phut(p) - 600);
			String sau = ChanY.chon(p, Dao.DIENVIEN);
			kiem("doi som bi tu choi khong mat XP; sau 600 phut mat 1000 XP", som != null && giu && sau == null && KinhNghiem.co(p) == xp - 1000 && ChanY.chinh(p) == Dao.DIENVIEN,
				som + " | " + sau + " | " + xp + " " + KinhNghiem.co(p));
		});

		lam(() -> {
			ServerPlayer p = a.get();
			chinh(p, Dao.KHAISON);
			dung(p, san, 0, 0);
			BlockPos o = p.blockPosition();
			List<BlockPos> trong = List.of(o.offset(5, 0, 0), o.offset(-3, 4, 2), o.offset(0, 9, -9));
			dat(w, trong.get(0), Blocks.IRON_ORE.defaultBlockState());
			dat(w, trong.get(1), Blocks.DIAMOND_ORE.defaultBlockState());
			dat(w, trong.get(2), Blocks.ANCIENT_DEBRIS.defaultBlockState());
			dat(w, o.offset(12, 0, 0), Blocks.IRON_ORE.defaultBlockState());
			p.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_PICKAXE));
			ChanY.hat = (ai, q) -> GUI.add(ai.getUUID());
			ChanY.CHO_NHAN.remove(p.getUUID());
			GUI.clear();
			khom(p, 3);
			boolean chua = GUI.isEmpty();
			ChanY.giay(p);
			List<BlockPos> thay = ChanY.NGUOI.get(p.getUUID()).quang;
			kiem("dia nhan: 2 giay chua chay, 3 giay thay dung 3 quang trong tam", chua && thay.size() == 3 && thay.containsAll(trong), thay);
			kiem("dia nhan: chi gui cho nguoi quet", GUI.size() == 3 && GUI.stream().allMatch(p.getUUID()::equals), GUI.size());
						for (int i = 0; i < 10; i++) ChanY.giay(p);
			kiem("dia nhan: hat 8 giay, giu khom khong quet lai", GUI.size() == 3 * 8, GUI.size());
			GUI.clear();
			khom(p, 6);
			kiem("dia nhan: bam lai trong 90 giay khong chay", GUI.isEmpty(), GUI.size());
			ChanY.CHO_NHAN.put(p.getUUID(), w.getGameTime());
		});
		cho(2); // lần quét kế phải ở nhịp khác
		lam(() -> {
			ServerPlayer p = a.get();
			khom(p, 4);
			kiem("dia nhan: het hoi thi chay lai", GUI.size() == 3, GUI.size());
			ChanY.hat = hatCu;

			// quét ở nơi chưa nạp, xa mọi người chơi: không được kéo chunk vào
			BlockPos xaTit = new BlockPos(p.getBlockX() + 200_000, p.getBlockY(), p.getBlockZ());
			boolean chuaNap = !w.hasChunk(xaTit.getX() >> 4, xaTit.getZ() >> 4);
			ChanY.quet(w, xaTit);
			kiem("dia nhan khong nap them chunk", chuaNap && !w.hasChunk(xaTit.getX() >> 4, xaTit.getZ() >> 4), chuaNap);

			// mã quặng viết sai phải bị bỏ lúc nạp, không ném trong lúc quét
			Path tam = Files.createTempFile("dq-cuudao", ".json");
			try {
				Files.writeString(tam, "{\"quangThem\":[\"new_ores:Ruby_ore\",\"co dau cach\",\"minecraft:obsidian\"]}");
				CauHinh.doc(tam);
				List<String> con = CauHinh.quangThem;
				ChanY.quet(w, p.blockPosition());
				kiem("ma quang sai dang bi bo, ma dung giu lai", con.equals(List.of("minecraft:obsidian")), con);
			} finally {
				CauHinh.doc(DqCuuDao.tepCauHinh());
				Files.delete(tam);
			}
			p.setShiftKeyDown(false);
			p.getInventory().clearContent();
			ChanY.go(p);
		});

		lam(() -> {
			ServerPlayer p = a.get();
			chinh(p, Dao.SATPHAT);
			ChanY.haQuai(p, false);
			boolean thuong = ChanY.gay(p) == 0 && !co(p, ChanY.MA_DOAT_THE, false);
			ChanY.haQuai(p, true);
			ChanY.haQuai(p, true);
			kiem("doat the: quai thuong khong co gi, quai hang 0.02, khong cong don", thuong && ChanY.gay(p) == 0.02 && co(p, ChanY.MA_DOAT_THE, false),
				thuong + " " + ChanY.gay(p));
		});
		cho(190);
		lam(() -> {
			ServerPlayer p = a.get();
			kiem("doat the het sau 8 giay", ChanY.gay(p) == 0 && !co(p, ChanY.MA_DOAT_THE, false), ChanY.gay(p));
		});

		lam(() -> {
			ServerPlayer p = a.get();
			chinh(p, Dao.VIENDU);
			dung(p, san, 0, 0);
			ChanY.giay(p);
			chay(p, san, 9);
			boolean chin = co(p, ChanY.MA_VAN_LY, false);
			chay(p, san, 2);
			boolean muoiMot = co(p, ChanY.MA_VAN_LY, false);
			ChanY.giay(p);
			boolean motGiay = co(p, ChanY.MA_VAN_LY, false);
			ChanY.giay(p);
			kiem("van ly: 9 giay chua, 11 giay co, dung qua 1 giay thi mat", !chin && muoiMot && motGiay && !co(p, ChanY.MA_VAN_LY, false),
				chin + " " + muoiMot + " " + motGiay);

			chay(p, san, 11);
			boolean co1 = co(p, ChanY.MA_VAN_LY, false);
			Mob z = sinhVat(w, EntityTypes.ZOMBIE.create(w, EntitySpawnReason.COMMAND), san.offset(0, 1, 3));
			p.hurtServer(w, w.damageSources().mobAttack(z), 1);
			boolean bi = co(p, ChanY.MA_VAN_LY, false);
			chay(p, san, 11);
			boolean co2 = co(p, ChanY.MA_VAN_LY, false);
			z.hurtServer(w, w.damageSources().playerAttack(p), 1);
			kiem("van ly: bi danh hoac danh thi mat ngay", co1 && !bi && co2 && !co(p, ChanY.MA_VAN_LY, false), co1 + " " + bi + " " + co2);
			chay(p, san, 11);
			boolean co3 = co(p, ChanY.MA_VAN_LY, false);
			Mob mot = sinhVat(w, EntityTypes.ZOMBIE.create(w, EntitySpawnReason.COMMAND), san.offset(0, 1, 3));
			mot.setHealth(0.01f);
			mot.hurtServer(w, w.damageSources().playerAttack(p), 1);
			kiem("van ly: ha quai bang mot don cung mat", co3 && !mot.isAlive() && !co(p, ChanY.MA_VAN_LY, false), co3 + " " + mot.isAlive());
			z.discard();
			p.setSprinting(false);
			p.setHealth(p.getMaxHealth());
		});

		lam(() -> {
			ServerPlayer p = a.get(), q = b.get();
			chinh(p, Dao.KIENTAO);
			chinh(q, Dao.KHAISON);
			HoSo.ghiSo(q, "cuudao.canh", 3);
			dung(p, san, 0, 0);
			dung(q, san, 5, 0);
			ChanY.XAY.clear();
			double mot = ChanY.nhanDiem(p, Dao.KIENTAO);
			double ban = ChanY.nhanDiem(q, Dao.KIENTAO), toi = ChanY.nhanDiem(p, Dao.KIENTAO);
			double khac = ChanY.nhanDiem(p, Dao.KHAISON);
			chinh(q, Dao.KIENTAO);
			ChanY.nhanDiem(q, Dao.KIENTAO);
			double haiTho = ChanY.nhanDiem(p, Dao.KIENTAO);
			kiem("tho ca: ca hai x1,1, hai tho ca van 1,1", mot == 1 && ban == 1.1 && toi == 1.1 && khac == 1 && haiTho == 1.1,
				mot + " " + ban + " " + toi + " " + khac + " " + haiTho);
			ChanY.XAY.put(q.getUUID(), w.getGameTime() - ChanY.HAN_THO_CA - 1);
			double nghi = ChanY.nhanDiem(p, Dao.KIENTAO);
			ChanY.nhanDiem(q, Dao.KIENTAO);
			dung(q, san, 15, 0);
			dung(p, san, -5, 0);
			double xa = ChanY.nhanDiem(p, Dao.KIENTAO);
			kiem("tho ca: ban dung khong hoac o xa thi 1", nghi == 1 && xa == 1, nghi + " " + xa);
			dung(p, san, 0, 0);
			dung(q, san, 5, 0);

			// bạn chưa có chính đạo: dấu vừa đặt khối phải sống qua nhịp giây
			HoSo.ghiChu(q, "cuudao.chinh", "");
			ChanY.go(q);
			ChanY.XAY.clear();
			ChanY.nhanDiem(q, Dao.KIENTAO);
			ChanY.giay(q);
			double sauGiay = ChanY.nhanDiem(p, Dao.KIENTAO);
			kiem("tho ca: ban chua co chinh dao van tinh sau nhip giay", sauGiay == 1.1, sauGiay);
		});

		lam(() -> {
			ServerPlayer p = a.get();
			chinh(p, Dao.DIENVIEN);
			dung(p, san, 0, 0);
		});
		cho(5);
		lam(() -> {
			ServerPlayer p = a.get();
			BlockPos ruong = p.getOnPos();
			BlockState dat3 = ((CropBlock) Blocks.WHEAT).getStateForAge(3), chin = ((CropBlock) Blocks.WHEAT).getStateForAge(7);
			dat(w, ruong, Blocks.FARMLAND.defaultBlockState());
			BlockPos gan = ruong.offset(2, 1, 2), daChin = ruong.offset(-2, 1, 0), ngoai = ruong.offset(3, 1, 0);
			for (BlockPos o : List.of(gan, daChin, ngoai)) dat(w, o.below(), Blocks.FARMLAND.defaultBlockState());
			dat(w, gan, dat3);
			dat(w, daChin, chin);
			dat(w, ngoai, dat3);
			p.setPos(ruong.getX() + 0.5, ruong.getY() + 0.9375, ruong.getZ() + 0.5);
			ChanY.CHO_DAT.remove(p.getUUID());

			SoVung.cacVung = chieu -> List.<int[]>of(new int[] {gan.getX(), gan.getZ(), gan.getX(), gan.getZ()});
			khom(p, 4);
			int cam = lua(w, gan);
			SoVung.cacVung = vungCu;
			kiem("dat lanh: ruong trong vung bao ve khong lon", cam == 3, cam);
			khom(p, 4);
			kiem("dat lanh: tuoi 3 thanh 4, ngoai vong va tuoi 7 giu nguyen", lua(w, gan) == 4 && lua(w, ngoai) == 3 && lua(w, daChin) == 7,
				lua(w, gan) + " " + lua(w, ngoai) + " " + lua(w, daChin));
			khom(p, 4);
			int hoi = lua(w, gan);
			ChanY.CHO_DAT.put(p.getUUID(), w.getGameTime());
			khom(p, 4);
			kiem("dat lanh hoi 5 phut", hoi == 4 && lua(w, gan) == 5, hoi + " " + lua(w, gan));
			p.setShiftKeyDown(false);
			// gỡ ruộng từ trên xuống để lúa không rơi thành đồ
			for (BlockPos o : List.of(gan, daChin, ngoai)) w.setBlock(o, Blocks.AIR.defaultBlockState(), 18);
			dung(p, san, 0, 0);
		});

		lam(() -> {
			ServerPlayer p = a.get(), q = b.get();
			chinh(p, Dao.HOATHUC);
			chinh(q, Dao.HOATHUC);
			dung(p, san, 0, 0);
			dung(q, san, 5, 0);
			ItemStack banh = new ItemStack(Items.BREAD);
			FoodProperties an = banh.get(DataComponents.FOOD);
			p.getFoodData().setFoodLevel(10);
			p.getFoodData().setSaturation(0);
			q.getFoodData().setFoodLevel(10);
			q.getFoodData().setSaturation(0);
			ChanY.anXong(p, banh);
			int no = q.getFoodData().getFoodLevel();
			float baoHoa = q.getFoodData().getSaturationLevel();
			kiem("dai khach: ban cach 5 khoi no va bao hoa nua mon, khong lan tiep",
				no == 10 + an.nutrition() / 2 && baoHoa == an.saturation() / 2 && p.getFoodData().getFoodLevel() == 10, no + " " + baoHoa + " " + p.getFoodData().getFoodLevel());
			q.removeAllEffects();
			ChanY.anXong(p, new ItemStack(Items.GOLDEN_APPLE));
			kiem("dai khach: tao vang khong chia hieu ung", q.getActiveEffects().isEmpty() && q.getFoodData().getFoodLevel() > no, q.getActiveEffects());
			dung(q, san, 12, 0);
			q.getFoodData().setFoodLevel(10);
			ChanY.anXong(p, banh);
			kiem("dai khach: cach 12 khoi khong duoc gi", q.getFoodData().getFoodLevel() == 10, q.getFoodData().getFoodLevel());
			dung(q, san, 5, 0);
		});

		lam(() -> {
			ServerPlayer p = a.get();
			chinh(p, Dao.NGUAN);
			w.getEntitiesOfClass(ItemEntity.class, quanh).forEach(Entity::discard);
			UUID u = p.getUUID();
			DoTuoi.xoaHet();
			for (int i = 0; i < 19; i++) ChanY.me(p, "ben-thu");
			int truoc = w.getEntitiesOfClass(ItemEntity.class, quanh).size();
			// độ tươi do NgheStat quyết: mẻ ở bến đã mệt đi qua đường thống kê thật thì không tới Lưới Trời
			DoTuoi.met(u, Dao.NGUAN, NgheStat.ben(p), 100_000);
			NgheStat.dangBat = true;
			for (int i = 0; i < 5; i++) NgheStat.nhan(p, Stats.CUSTOM.get(Stats.FISH_CAUGHT), 1);
			int met = w.getEntitiesOfClass(ItemEntity.class, quanh).size();
			ChanY.me(p, "ben-thu");
			int sau = w.getEntitiesOfClass(ItemEntity.class, quanh).size();
			kiem("luoi troi: me met khong dem, me thu 20 co them mon", truoc == 0 && met == 0 && sau >= 1, truoc + " " + met + " " + sau);
			w.getEntitiesOfClass(ItemEntity.class, quanh).forEach(Entity::discard);
			DoTuoi.xoaHet();

			chinh(p, Dao.PHUKHI);
			int[] tra = {10, 2, 50}, hoan = new int[3];
			for (int i = 0; i < 3; i++) {
				p.setExperienceLevels(0);
				ChanY.sauDe(p, tra[i]);
				hoan[i] = p.experienceLevel;
			}
			p.setExperienceLevels(0);
			kiem("tiet linh: 10 hoan 3, 2 hoan 0, 50 hoan 10", hoan[0] == 3 && hoan[1] == 0 && hoan[2] == 10, hoan[0] + " " + hoan[1] + " " + hoan[2]);
		});

		// ---- ba chân ý đi qua đường thật của game ----
		lam(() -> {
			ServerPlayer p = a.get(), q = b.get();
			chinh(p, Dao.HOATHUC);
			dung(p, san, 0, 0);
			dung(q, san, 5, 0);
			p.getFoodData().setFoodLevel(10);
			q.getFoodData().setFoodLevel(10);
			q.getFoodData().setSaturation(0);
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BREAD));
			p.startUsingItem(InteractionHand.MAIN_HAND);
		});
		cho(50);
		lam(() -> {
			ServerPlayer p = a.get(), q = b.get();
			kiem("dai khach qua an that: ban duoc nua mon", q.getFoodData().getFoodLevel() == 12 && NgheViec.DA_CHAY.contains("an"),
				p.getFoodData().getFoodLevel() + " " + q.getFoodData().getFoodLevel() + " " + NgheViec.DA_CHAY);
			p.getInventory().clearContent();

			chinh(p, Dao.PHUKHI);
			p.setExperienceLevels(100);
			AnvilMenu m = new AnvilMenu(0, p.getInventory(), ContainerLevelAccess.create(w, p.blockPosition()));
			ItemStack cuoc = new ItemStack(Items.IRON_PICKAXE);
			cuoc.enchant(w.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.EFFICIENCY), 4);
			cuoc.setDamageValue(100);
			m.getSlot(0).set(cuoc.copy());
			m.getSlot(1).set(cuoc);
			m.createResult();
			int k = m.getCost();
			m.getSlot(2).onTake(p, m.getSlot(2).getItem().copy());
			kiem("tiet linh qua de that: hoan 30 %", k >= 4 && p.experienceLevel == 100 - k + Math.min(10, k * 3 / 10), k + " " + p.experienceLevel);
			p.setExperienceLevels(0);

			chinh(p, Dao.NGUAN);
			w.getEntitiesOfClass(ItemEntity.class, quanh).forEach(Entity::discard);
			DoTuoi.xoaHet();
			CauHinh.tranPhutDao = 1_000_000;
			CauHinh.tranPhutTong = 1_000_000;
			NgheStat.dangBat = true;
			for (int i = 0; i < 19; i++) p.awardStat(Stats.CUSTOM.get(Stats.FISH_CAUGHT), 1);
			int truoc = w.getEntitiesOfClass(ItemEntity.class, quanh).size();
			p.awardStat(Stats.CUSTOM.get(Stats.FISH_CAUGHT), 1);
			int sau = w.getEntitiesOfClass(ItemEntity.class, quanh).size();
			kiem("luoi troi qua thong ke that: me thu 20 them mon", truoc == 0 && sau >= 1, truoc + " " + sau);
			CauHinh.doc(DqCuuDao.tepCauHinh());
			w.getEntitiesOfClass(ItemEntity.class, quanh).forEach(Entity::discard);
			DoTuoi.xoaHet();
		});

		// ---- cày điểm hai người: dấu theo vị trí chung cho mọi người ----
		BlockPos cayNen = san.offset(-9, 0, 2), cayO = cayNen.above(), dayNen = san.offset(-9, 0, -2), dayO = dayNen.above();
		double[] diemB = new double[2];
		lam(() -> {
			ServerPlayer p = a.get(), q = b.get();
			chinh(p, Dao.KHAISON);
			DoTuoi.xoaHet();
			CauHinh.tranPhutDao = 1_000_000;
			CauHinh.tranPhutTong = 1_000_000;
			q.setShiftKeyDown(false);
			p.setShiftKeyDown(false);
			q.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_PICKAXE));
			for (BlockPos o : List.of(cayNen, dayNen)) dat(w, o, Blocks.STONE.defaultBlockState());
			dat(w, cayO, Blocks.AIR.defaultBlockState());
			for (BlockPos o : List.of(cayO, cayO.east(3), dayO, dayO.east())) DauViTri.boBen(DauViTri.Cho.cua(w, o));
			dat(w, cayO.east(3), Blocks.ANCIENT_DEBRIS.defaultBlockState());
			double dau = TuVi.diem(q, Dao.KHAISON);
			q.gameMode.destroyBlock(cayO.east(3));
			double tuNhien = TuVi.diem(q, Dao.KHAISON) - dau;
			kiem("manh vo tu nhien: nguoi B dao duoc +20 (doi chung)", Math.abs(tuNhien - 20) < 0.01, tuNhien);

			double truoc = TuVi.diem(q, Dao.KHAISON);
			boolean du = true;
			for (int i = 0; i < 3; i++) {
				datTay(p, cayNen, Items.ANCIENT_DEBRIS);
				du &= w.getBlockState(cayO).is(Blocks.ANCIENT_DEBRIS);
				q.gameMode.destroyBlock(cayO);
			}
			datTay(p, cayNen, Items.COBBLESTONE);
			du &= w.getBlockState(cayO).is(Blocks.COBBLESTONE);
			q.gameMode.destroyBlock(cayO);
			double them = TuVi.diem(q, Dao.KHAISON) - truoc;
			kiem("hai nguoi thay nhau dat va dao: +0", du && them == 0, du + " " + them);

			// người đặt chưa khai mở vẫn để lại dấu
			long mo = HoSo.docSo(p, TuVi.KHOA_MO);
			HoSo.ghiSo(p, TuVi.KHOA_MO, 0);
			TuVi.nap(p);
			boolean chuaMo = !TuVi.daMo(p);
			datTay(p, cayNen, Items.ANCIENT_DEBRIS);
			boolean coDau = DauViTri.ben(DauViTri.Cho.cua(w, cayO));
			truoc = TuVi.diem(q, Dao.KHAISON);
			q.gameMode.destroyBlock(cayO);
			double chua = TuVi.diem(q, Dao.KHAISON) - truoc;
			HoSo.ghiSo(p, TuVi.KHOA_MO, mo);
			TuVi.nap(p);
			kiem("nguoi dat chua khai mo: nguoi khac dao van +0", chuaMo && coDau && chua == 0, chuaMo + " " + coDau + " " + chua);

			// sổ đầy: quặng tự rơi ngừng cho điểm qua đúng đường đào; còn chỗ lại thì ô sạch có điểm
			int tran = DauViTri.tranBen;
			double[] day = new double[2];
			try {
				for (int i = 0; i < 2; i++) {
					DauViTri.tranBen = i == 0 ? 0 : tran;
					dat(w, cayO.east(3), Blocks.ANCIENT_DEBRIS.defaultBlockState());
					DauViTri.xoaNho();
					truoc = TuVi.diem(q, Dao.KHAISON);
					q.gameMode.destroyBlock(cayO.east(3));
					day[i] = TuVi.diem(q, Dao.KHAISON) - truoc;
				}
			} finally {
				DauViTri.tranBen = tran;
			}
			kiem("so day: dao manh vo tu nhien +0, con cho thi +20", day[0] == 0 && Math.abs(day[1] - 20) < 0.01, day[0] + " " + day[1]);

			datTay(p, cayNen, Items.ANCIENT_DEBRIS);
			// đi qua đường lưu thật của server rồi đọc tệp
			s.getPlayerList().saveAll();
			DauViTri.Cho cho = DauViTri.Cho.cua(w, cayO);
			boolean trongTep;
			try {
				trongTep = Files.readAllLines(s.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("quantri/cuudao-quang-dat.txt"))
					.contains(cho.chieu() + " " + cho.o());
			} catch (java.io.IOException e) {
				throw new java.io.UncheckedIOException(e);
			}
			kiem("luu nguoi choi ghi dau manh vo ra tep", trongTep, cho);

			// phần ghi lúc dừng server, với một dấu mới chưa lưu
			BlockPos dungNen = san.offset(-9, 0, 4);
			dat(w, dungNen, Blocks.STONE.defaultBlockState());
			dat(w, dungNen.above(), Blocks.AIR.defaultBlockState());
			DauViTri.boBen(DauViTri.Cho.cua(w, dungNen.above()));
			datTay(p, dungNen, Items.ANCIENT_DEBRIS);
			DqCuuDao.xaKhiDung(s);
			DauViTri.Cho choDung = DauViTri.Cho.cua(w, dungNen.above());
			boolean coDong;
			try {
				coDong = Files.readAllLines(s.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("quantri/cuudao-quang-dat.txt"))
					.contains(choDung.chieu() + " " + choDung.o());
			} catch (java.io.IOException e) {
				throw new java.io.UncheckedIOException(e);
			}
			kiem("dung server ghi dau moi ra tep", coDong, choDung);
			DauViTri.boBen(choDung);
			DauViTri.xoaHet();
			boolean quen = !DauViTri.ben(cho);
			DauViTri.doc(s);
			boolean conSo = DauViTri.ben(cho); // đọc trước khi đào: đào xong thì dấu được gỡ
			truoc = TuVi.diem(q, Dao.KHAISON);
			q.gameMode.destroyBlock(cayO);
			double sau = TuVi.diem(q, Dao.KHAISON) - truoc;
			kiem("dau manh vo con sau khi nap lai so", quen && conSo && sau == 0, quen + " " + sau);

			// pit-tông đẩy mảnh vỡ người đặt sang ô chưa ai đụng
			datTay(p, dayNen, Items.ANCIENT_DEBRIS);
			dat(w, dayO.west(), Blocks.PISTON.defaultBlockState().setValue(net.minecraft.world.level.block.piston.PistonBaseBlock.FACING, net.minecraft.core.Direction.EAST));
			dat(w, dayO.west(2), Blocks.AIR.defaultBlockState());
			dat(w, dayO.east(), Blocks.AIR.defaultBlockState());
			diemB[1] = DauViTri.soBen();
			w.setBlock(dayO.west(2), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
		});
		cho(20);
		lam(() -> {
			ServerPlayer q = b.get();
			boolean day = w.getBlockState(dayO.east()).is(Blocks.ANCIENT_DEBRIS);
			boolean doi = DauViTri.ben(DauViTri.Cho.cua(w, dayO.east())) && !DauViTri.ben(DauViTri.Cho.cua(w, dayO)) && DauViTri.soBen() == diemB[1];
			kiem("pit-tong: dau ben doi theo quang, so khong phinh", day && doi, doi + " " + diemB[1] + " " + DauViTri.soBen());
			double truoc = TuVi.diem(q, Dao.KHAISON);
			q.gameMode.destroyBlock(dayO.east());
			diemB[0] = TuVi.diem(q, Dao.KHAISON) - truoc;
			kiem("pit-tong day manh vo nguoi dat sang o khac: van +0", day && diemB[0] == 0 && NgheViec.DA_CHAY.contains("pittong"), day + " " + diemB[0]);
			w.setBlock(dayO.west(2), Blocks.AIR.defaultBlockState(), 3);
			w.setBlock(dayO.west(), Blocks.AIR.defaultBlockState(), 3);
			// khối thường đi qua ô có dấu không kéo dấu theo
			w.setBlock(dayO.east(), Blocks.AIR.defaultBlockState(), 3);
			w.setBlock(dayO, Blocks.STONE.defaultBlockState(), 3);
			DauViTri.datBen(DauViTri.Cho.cua(w, dayO));
			w.setBlock(dayO.west(), Blocks.PISTON.defaultBlockState().setValue(net.minecraft.world.level.block.piston.PistonBaseBlock.FACING, net.minecraft.core.Direction.EAST), 3);
			w.setBlock(dayO.west(2), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
		});
		cho(20);
		lam(() -> {
			ServerPlayer q = b.get();
			boolean day = w.getBlockState(dayO.east()).is(Blocks.STONE);
			kiem("pit-tong day khoi thuong qua o co dau: dau ben khong lan", day && !DauViTri.ben(DauViTri.Cho.cua(w, dayO.east())), day);
			w.setBlock(dayO.west(2), Blocks.AIR.defaultBlockState(), 3);
			w.setBlock(dayO.west(), Blocks.AIR.defaultBlockState(), 3);
			for (BlockPos o : List.of(cayO, cayO.east(3), dayO, dayO.east())) DauViTri.boBen(DauViTri.Cho.cua(w, o));
			q.getInventory().clearContent();
			CauHinh.doc(DqCuuDao.tepCauHinh());
			w.getEntitiesOfClass(ItemEntity.class, quanh).forEach(Entity::discard);
		});

		// ---- pit-tông đẩy hai mảnh vỡ liền nhau, và pit-tông dính kéo về ----
		BlockPos hai = san.offset(-13, 1, 0), dinh = san.offset(-13, 1, -4);
		int[] soBen = new int[2];
		var day = Blocks.PISTON.defaultBlockState().setValue(net.minecraft.world.level.block.piston.PistonBaseBlock.FACING, net.minecraft.core.Direction.EAST);
		var keo = Blocks.STICKY_PISTON.defaultBlockState().setValue(net.minecraft.world.level.block.piston.PistonBaseBlock.FACING, net.minecraft.core.Direction.EAST);
		lam(() -> {
			ServerPlayer p = a.get();
			for (BlockPos goc : List.of(hai, dinh)) {
				for (int i = -2; i <= 3; i++) {
					dat(w, goc.east(i).below(), Blocks.STONE.defaultBlockState());
					dat(w, goc.east(i), Blocks.AIR.defaultBlockState());
					DauViTri.boBen(DauViTri.Cho.cua(w, goc.east(i)));
				}
			}
			DauViTri.xoaNho();
			p.setShiftKeyDown(false);
			datTay(p, hai.below(), Items.ANCIENT_DEBRIS);
			datTay(p, hai.east().below(), Items.ANCIENT_DEBRIS);
			soBen[0] = DauViTri.soBen();
			w.setBlock(hai.west(), day, 3);
			w.setBlock(hai.west(2), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
			w.setBlock(dinh.west(), keo, 3);
			w.setBlock(dinh.west(2), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
		});
		cho(20);
		lam(() -> {
			ServerPlayer p = a.get(), q = b.get();
			q.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_PICKAXE));
			boolean dayDuoc = w.getBlockState(hai.east()).is(Blocks.ANCIENT_DEBRIS) && w.getBlockState(hai.east(2)).is(Blocks.ANCIENT_DEBRIS);
			boolean dau = DauViTri.ben(DauViTri.Cho.cua(w, hai.east())) && DauViTri.ben(DauViTri.Cho.cua(w, hai.east(2))) && !DauViTri.ben(DauViTri.Cho.cua(w, hai));
			boolean cung = DauViTri.soBen() == soBen[0];
			double truoc = TuVi.diem(q, Dao.KHAISON);
			q.gameMode.destroyBlock(hai.east());
			q.gameMode.destroyBlock(hai.east(2));
			double them = TuVi.diem(q, Dao.KHAISON) - truoc;
			kiem("pit-tong day hai manh vo lien nhau: ca hai o moi co dau, dao +0", dayDuoc && dau && cung && them == 0, dayDuoc + " " + dau + " " + cung + " " + them);
			// pit-tông dính đã duỗi: đặt mảnh vỡ trước đầu rồi ngắt nguồn để kéo về
			datTay(p, dinh.east().below(), Items.ANCIENT_DEBRIS);
			soBen[1] = DauViTri.soBen();
			w.setBlock(dinh.west(2), Blocks.AIR.defaultBlockState(), 3);
		});
		cho(20);
		lam(() -> {
			ServerPlayer q = b.get();
			boolean keoDuoc = w.getBlockState(dinh).is(Blocks.ANCIENT_DEBRIS);
			boolean dau = DauViTri.ben(DauViTri.Cho.cua(w, dinh)) && !DauViTri.ben(DauViTri.Cho.cua(w, dinh.east())) && DauViTri.soBen() == soBen[1];
			double truoc = TuVi.diem(q, Dao.KHAISON);
			q.gameMode.destroyBlock(dinh);
			double them = TuVi.diem(q, Dao.KHAISON) - truoc;
			kiem("pit-tong dinh keo manh vo ve: dau di theo, dao +0", keoDuoc && dau && them == 0, keoDuoc + " " + dau + " " + them);
			for (BlockPos goc : List.of(hai, dinh)) {
				w.setBlock(goc.west(2), Blocks.AIR.defaultBlockState(), 3);
				w.setBlock(goc.west(), Blocks.AIR.defaultBlockState(), 3);
				for (int i = -2; i <= 3; i++) DauViTri.boBen(DauViTri.Cho.cua(w, goc.east(i)));
			}
			q.getInventory().clearContent();
			w.getEntitiesOfClass(ItemEntity.class, quanh.inflate(16)).forEach(Entity::discard);
		});

		Mob[] ngua = new Mob[1];
		double[] goc = new double[1];
		lam(() -> {
			ServerPlayer p = a.get();
			chinh(p, Dao.NGUTHU);
			dung(p, san, 0, 0);
			ngua[0] = sinhVat(w, EntityTypes.HORSE.create(w, EntitySpawnReason.COMMAND), p.blockPosition());
		});
		cho(30); // mod khác chỉnh máu ngựa ở những nhịp đầu: đo gốc sau đó
		lam(() -> {
			goc[0] = ngua[0].getMaxHealth();
			a.get().startRiding(ngua[0], true, true);
		});
		cho(30);
		lam(() -> {
			ServerPlayer p = a.get();
			double them = ngua[0].getMaxHealth() - goc[0];
			kiem("dong tam: ngua them 30 % mau toi da cua chu", p.getVehicle() == ngua[0] && Math.abs(them - 0.3 * p.getMaxHealth()) < 0.01, them);
			ngua[0].setHealth(ngua[0].getMaxHealth());
			p.stopRiding();
		});
		cho(30);
		lam(() -> {
			kiem("dong tam: xuong thi go, mau khong vuot toi da", ngua[0].getMaxHealth() == goc[0] && ngua[0].getHealth() <= goc[0],
				ngua[0].getHealth() + " / " + ngua[0].getMaxHealth());
			ServerPlayer p = a.get();
			dung(p, san, 0, 0);
			p.startRiding(ngua[0], true, true);
		});
		cho(30);
		lam(() -> {
			boolean truoc = co(ngua[0], ChanY.MA_DONG_TAM, true);
			CongTac.dat("cuudao.chany", false);
			kiem("tat chany: ngua dang co buff truoc khi tat", truoc, truoc);
		});
		cho(30);
		lam(() -> {
			ServerPlayer p = a.get();
			boolean goBo = !co(ngua[0], ChanY.MA_DONG_TAM, true) && !co(p, ChanY.MA_DOAT_THE, false) && !co(p, ChanY.MA_VAN_LY, false);
			p.stopRiding();
			ChanY.haQuai(p, true);
			p.setExperienceLevels(0);
			ChanY.sauDe(p, 10);
			boolean im = ChanY.chinh(p) == null && ChanY.gay(p) == 0 && ChanY.nhanDiem(p, Dao.KIENTAO) == 1 && p.experienceLevel == 0 && ChanY.chon(p, Dao.KHAISON) != null;
			kiem("tat chany: trong 1 giay moi chan y ngung, lua chon con", goBo && im && HoSo.docChu(p, "cuudao.chinh").equals(Dao.NGUTHU.ma),
				goBo + " " + im + " " + HoSo.docChu(p, "cuudao.chinh"));
		});
		lam(TuKiemCuuDaoChanY::sangDon);
	}
}
