package dqmaiam;

import dqchung.CongTac;
import dqchung.DungMay;
import dqchung.Guc;
import dqchung.HeSoMoi;
import dqchung.HoSo;
import dqchung.TreoMay;
import dqquai.XepHang;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.LongSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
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

/** Tự kiểm Hơi Ấm và Nếp, chỉ có trên server thử (cần Carpet): lệnh dq15-tukiem-maiam-hoi, kết quả ở log, dòng [Thu]. */
final class TuKiemMaiAmHoi {
	private static final Logger LOG = LoggerFactory.getLogger("dqmaiam");
	private static final boolean BAT = "local-test-token-000000".equals(System.getenv("BRIDGE_TOKEN"));
	private static final String TEN = "MaiAmHoiThu", TEN_BAN = "MaiAmHoiBan";
	private static final List<String> KHOA = List.of("maiam", "maiam.nep", "maiam.vang", "maiam.khach");
	private static final long NAY = 1_000_000_000_000L, GIO = 3_600_000L;
	private static final Deque<Buoc> VIEC = new ArrayDeque<>();
	private static final List<Buoc> DON = new ArrayList<>();
	private static final Map<BlockPos, BlockState> CU = new LinkedHashMap<>();
	private static final List<Entity> QUAI = new ArrayList<>();
	private static boolean dangDon;
	private static int dem, dat, hong;

	/** i là số tick từ lúc bước bắt đầu; true = xong bước. */
	private interface Buoc {
		boolean chay(int i) throws Exception;
	}

	private interface Viec {
		void chay() throws Exception;
	}

	private TuKiemMaiAmHoi() {}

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
		CommandRegistrationCallback.EVENT.register((d, r, moi) -> d.register(Commands.literal("dq15-tukiem-maiam-hoi")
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
		LOG.info("[Thu] {} maiam-hoi: {} ({})", ok ? "DAT " : "HONG", ten, thay);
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

	private static Object tinh(Class<?> lop, String ten) throws Exception {
		Field f = lop.getDeclaredField(ten);
		f.setAccessible(true);
		return f.get(null);
	}

	private static boolean gan(double a, double b) {
		return Math.abs(a - b) < 1e-6;
	}

	private static void dat(ServerLevel w, BlockPos o, Block b) {
		CU.putIfAbsent(o.immutable(), w.getBlockState(o));
		w.setBlock(o, b.defaultBlockState(), 18);
	}

	/** Mọi thứ của một lần chạy: hai người giả, sân, sổ tạm. */
	private static final class San {
		MinecraftServer s;
		ServerLevel w;
		BlockPos o;
		SoNha.Lo nha, banNha;
		Boolean chay = Boolean.TRUE;
		int dong;

		ServerPlayer p() {
			return s.getPlayerList().getPlayerByName(TEN);
		}

		ServerPlayer ban() {
			return s.getPlayerList().getPlayerByName(TEN_BAN);
		}

		/** Đứng lệch khỏi bếp của lò 1. */
		void dung(ServerPlayer p, double x, double y) {
			p.teleportTo(o.getX() + 0.5 + x, o.getY() + 1 + y, o.getZ() + 0.5);
		}

		/** Đồng hồ chạy giay nhịp, gọn trong một tick thật. */
		void troi(int giay) {
			for (int i = 0; i < giay; i++) HoiAm.nhip(s);
		}

		/** Đặt người về trạng thái sạch tại bếp. */
		void moi(ServerPlayer p, int bac, double hoi) {
			HoiAm.quen(p.getUUID());
			p.setGameMode(GameType.SURVIVAL);
			TreoMay.ep(p.getUUID(), false);
			dung(p, 0, 0);
			p.setYRot(0);
			p.setXRot(0);
			p.setHealth(p.getMaxHealth());
			HoSo.ghiSo(p, "maiam.bac", bac);
			HoSo.ghiThuc(p, "maiam.hoi", hoi);
			HoSo.ghiChu(p, "maiam.nep", "");
			HoSo.ghiSo(p, "maiam.nghi", 0);
			Nep.go(p);
			p.setAbsorptionAmount(0);
		}

		/** Chọn Nếp, nghỉ gần nhất ở nhà bạn có đủ bốn phòng, bếp tắt để không nạp chen vào. */
		void nep(ServerPlayer p, int bac, String nep) {
			moi(p, bac, 1000);
			HoSo.ghiChu(p, "maiam.nep", nep);
			HoSo.ghiSo(p, "maiam.nghi", banNha.id);
			chay = Boolean.FALSE;
		}

		double them(ServerPlayer p, int giay) {
			double truoc = HoiAm.giay(p);
			troi(giay);
			return HoiAm.giay(p) - truoc;
		}
	}

	private static Mob quai(San san, int x, int z) {
		Mob m = EntityTypes.ZOMBIE.create(san.w, EntitySpawnReason.COMMAND);
		m.snapTo(san.o.getX() + x + 0.5, san.o.getY() + 1, san.o.getZ() + z + 0.5, 0, 0);
		m.setNoAi(true);
		m.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.STONE_BUTTON));
		m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
		m.setHealth(1000);
		for (String t : List.copyOf(m.entityTags())) if (t.startsWith("dqquai.hang.")) m.removeTag(t);
		san.w.addFreshEntity(m);
		QUAI.add(m);
		return m;
	}

	private static void boQuai() {
		QUAI.forEach(Entity::discard);
		QUAI.clear();
	}

	/** Đòn thật của người chơi: MCEndgame tính từ ATTACK_DAMAGE gốc. */
	private static void danh(Mob m, ServerPlayer p, double goc) {
		var st = p.getAttribute(Attributes.ATTACK_DAMAGE);
		double cu = st.getBaseValue();
		st.setBaseValue(goc);
		m.damageCooldownTime = 0;
		m.hurtServer((ServerLevel) m.level(), p.damageSources().playerAttack(p), (float) goc);
		st.setBaseValue(cu);
	}

	private static void biDanh(Mob m, ServerPlayer p) {
		p.setHealth(p.getMaxHealth());
		p.damageCooldownTime = 0;
		m.doHurtTarget((ServerLevel) m.level(), p);
	}

	/** Trung bình máu và hấp thụ mất qua 40 đòn, hồi đầy trước mỗi đòn. */
	private static double don(ServerLevel w, LivingEntity nan, DamageSource s) {
		double tong = 0;
		for (int i = 0; i < 40; i++) {
			nan.setHealth(nan.getMaxHealth());
			nan.setAbsorptionAmount(nan.getMaxAbsorption());
			nan.damageCooldownTime = 0;
			double truoc = nan.getHealth() + nan.getAbsorptionAmount();
			nan.hurtServer(w, s, 8);
			tong += truoc - nan.getHealth() - nan.getAbsorptionAmount();
		}
		nan.setHealth(nan.getMaxHealth());
		return tong / 40;
	}

	private static void hen(MinecraftServer s) {
		San san = new San();
		san.s = s;
		san.w = s.overworld();
		BlockPos sinh = san.w.getRespawnData().pos();
		san.o = new BlockPos(sinh.getX() + 40, 200, sinh.getZ() + 40);
		boolean[] cu = new boolean[4];
		List<UUID> id = new ArrayList<>();
		var trongNhaThat = HoiAm.trongNha;
		var chayThat = HoiAm.chay;
		var riengThat = HoiAm.rieng;
		var guiThat = HoiAm.gui;
		LongSupplier gioThat = DqMaiAm.gio;
		int heSoThat = DqMaiAm.heSoThu;
		var thaThat = Nep.tha;
		List<NangLo.Bac> bacThat = CauHinh.bac;
		var tepThat = SoNha.tep;
		SoNha.So soThat = SoNha.so;
		String daGhiThat = SoNha.daGhi;
		CU.clear();
		QUAI.clear();

		DON.add(buoc(() -> {
			boQuai();
			Vat.goHet(); // gỡ thực thể dựng cho lò thử trước khi trả sổ
			SoNha.tep = tepThat;
			SoNha.so = soThat;
			SoNha.daGhi = daGhiThat;
			HoiAm.trongNha = trongNhaThat;
			HoiAm.chay = chayThat;
			HoiAm.rieng = riengThat;
			HoiAm.gui = guiThat;
			DqMaiAm.gio = gioThat;
			DqMaiAm.heSoThu = heSoThat;
			Nep.tha = thaThat;
			CauHinh.bac = bacThat;
			DungMay.dat(Set.of(), Set.of());
			CongTac.dat("maiam", true);
			for (int i = 1; i < 4; i++) CongTac.dat(KHOA.get(i), cu[i]);
			CongTac.dat("maiam", cu[0]);
			for (ServerPlayer p : new ServerPlayer[] {san.p(), san.ban()}) {
				if (p == null) continue;
				if (!id.contains(p.getUUID())) id.add(p.getUUID());
				Guc.ep(p, false);
				Nep.go(p);
				TreoMay.ep(p.getUUID(), null);
				HoiAm.quen(p.getUUID());
				p.getInventory().clearContent();
				p.setExperienceLevels(0);
				p.setExperiencePoints(0);
				((AttachmentTarget) p).removeAttached((AttachmentType<?>) tinh(HoSo.class, "LOAI"));
				lenhMc(s, "player " + p.getGameProfile().name() + " kill");
			}
			AABB quanh = new AABB(san.o).inflate(20);
			san.w.getEntitiesOfClass(ItemEntity.class, quanh).forEach(Entity::discard);
			san.w.getEntitiesOfClass(ExperienceOrb.class, quanh).forEach(Entity::discard);
			CU.forEach((p, st) -> san.w.setBlock(p, st, 18));
			CU.clear();
		}));
		DON.add(doi("nguoi gia ra", 200, () -> san.p() == null && san.ban() == null));
		DON.add(buoc(() -> {
			for (UUID u : id) {
				((Map<?, ?>) tinh(HoSo.class, "BANG")).remove(u);
				Files.deleteIfExists(s.getWorldPath(LevelResource.ROOT).resolve("quantri/ho-so/ban-sao/" + u + ".json"));
			}
			LOG.info("[Thu] TONG: {} dat, {} hong", dat, hong);
		}));

		lam(() -> {
			cu[0] = CongTac.bat("maiam");
			CongTac.dat("maiam", true);
			for (int i = 1; i < 4; i++) cu[i] = CongTac.bat(KHOA.get(i));
			CongTac.dat("maiam.nep", true);
			CongTac.dat("maiam.vang", true);
			CongTac.dat("maiam.khach", false);

			SoNha.So so = new SoNha.So();
			san.nha = new SoNha.Lo();
			san.nha.id = 1;
			san.nha.x = san.o.getX();
			san.nha.y = san.o.getY() + 1;
			san.nha.z = san.o.getZ();
			san.banNha = new SoNha.Lo();
			san.banNha.id = 2;
			san.banNha.x = san.o.getX();
			san.banNha.y = san.o.getY() + 1;
			san.banNha.z = san.o.getZ() + 100;
			san.banNha.do_ = new SoNha.DoSo();
			san.banNha.do_.phong.addAll(List.of("thu", "kho", "xuong", "ngu"));
			so.lo.put(1, san.nha);
			so.lo.put(2, san.banNha);
			SoNha.tep = null; // sổ thử không bao giờ ghi ra đĩa
			SoNha.so = so;
			SoNha.daGhi = "";
			HoiAm.trongNha = p -> p.level() == san.w ? SoNha.loGan(p.getX(), p.getY(), p.getZ(), CauHinh.vungNgang, CauHinh.vungCao) : null;
			HoiAm.chay = l -> san.chay;
			HoiAm.rieng = x -> true;
			HoiAm.gui = (p, t) -> {
				if (p == san.p()) san.dong++;
			};
			DqMaiAm.gio = () -> NAY;
			DqMaiAm.heSoThu = 1;

			for (int x = -5; x <= 5; x++) {
				for (int z = -5; z <= 5; z++) {
					dat(san.w, san.o.offset(x, 0, z), Blocks.STONE);
					for (int y = 1; y <= 3; y++) dat(san.w, san.o.offset(x, y, z), Blocks.AIR);
				}
			}
			for (String ten : List.of(TEN, TEN_BAN)) {
				lenhMc(s, "player " + ten + " spawn at " + (san.o.getX() + 0.5) + " " + (san.o.getY() + 1) + " " + (san.o.getZ() + 0.5) + " facing 0 0 in minecraft:overworld in survival");
			}
		});
		VIEC.add(doi("nguoi gia vao", 400, () -> san.p() != null && san.ban() != null));
		VIEC.add(i -> i >= 105); // hết thời gian được che lúc mới vào
		lam(() -> {
			id.add(san.p().getUUID());
			id.add(san.ban().getUUID());
		});

		lam(() -> nap(san));
		lam(() -> voi(san));
		lam(() -> vang(san));
		for (String khoa : List.of("maiam", "maiam.vang")) vangQuaQuangTat(san, khoa);
		// đúng đường thật: vao rồi đợi tick sau
		lam(() -> {
			san.chay = Boolean.FALSE;
			san.moi(san.p(), 10, 0);
			HoSo.ghiSo(san.p(), "maiam.thay", NAY - 5 * GIO);
			HoiAm.vao(san.p());
			kiem("vao: chua tra ngay trong tick vao", HoiAm.giay(san.p()) == 0, HoiAm.giay(san.p()));
		});
		VIEC.add(i -> i >= 3);
		lam(() -> kiem("vao: tick sau tra 50 phut va dong dau", gan(HoiAm.giay(san.p()), 3000) && HoSo.docSo(san.p(), "maiam.thay") == NAY, HoiAm.giay(san.p())));
		lam(() -> chonNep(san));
		lam(() -> thuPhong(san));
		lam(() -> xuongKho(san));
		lam(() -> xuongCay(san));
		lam(() -> khongHieuLuc(san));
		lam(() -> satThuong(san));
		lam(() -> phongNgu(san));
		VIEC.add(i -> i >= 21);
		lam(() -> phongNguHet(san));
		// công tắc tắt: nhịp của DqMaiAm tự gỡ trong 1 giây
		lam(() -> CongTac.dat("maiam.nep", false));
		VIEC.add(i -> i >= 21);
		lam(() -> {
			kiem("Phong Ngu: tat maiam.nep thi ve 0 trong 1 giay", san.p().getAbsorptionAmount() == 0 && san.p().getMaxAbsorption() == 0, san.p().getAbsorptionAmount());
			CongTac.dat("maiam.nep", true);
			Nep.moiGiay(san.p());
			kiem("Phong Ngu: bat lai thi co mau", san.p().getMaxAbsorption() == 8, san.p().getMaxAbsorption());
			CongTac.dat("maiam", false);
		});
		VIEC.add(i -> i >= 21);
		lam(() -> {
			kiem("Phong Ngu: tat maiam thi ve 0 trong 1 giay", san.p().getAbsorptionAmount() == 0 && san.p().getMaxAbsorption() == 0, san.p().getAbsorptionAmount());
			CongTac.dat("maiam", true);
			CongTac.dat("maiam.nep", true);
			CongTac.dat("maiam.vang", true);
			Nep.moiGiay(san.p());
			Nep.moiGiay(san.p());
			kiem("Phong Ngu: goi lai khong cong doi", san.p().getMaxAbsorption() == 8, san.p().getMaxAbsorption());
			lenhMc(s, "player " + TEN + " kill");
		});
		VIEC.add(doi("nguoi gia ra de vao lai", 200, () -> san.p() == null));
		lam(() -> lenhMc(s, "player " + TEN + " spawn at " + (san.o.getX() + 0.5) + " " + (san.o.getY() + 1) + " " + (san.o.getZ() + 0.5) + " facing 0 0 in minecraft:overworld in survival"));
		VIEC.add(doi("nguoi gia vao lai", 400, () -> san.p() != null));
		VIEC.add(i -> i >= 25);
		lam(() -> vuaVao(san));
		lam(() -> {
			san.nep(san.p(), 8, "ngu");
			Nep.moiGiay(san.p());
			kiem("Phong Ngu: vao lai khong cong doi", san.p().getMaxAbsorption() == 8, san.p().getMaxAbsorption());
		});
		hoSoSach(san);
		lam(TuKiemMaiAmHoi::sangDon);
	}

	private static void nap(San san) throws Exception {
		ServerPlayer p = san.p(), ban = san.ban();
		ban.setGameMode(GameType.CREATIVE); // không tính là nghỉ, khỏi chung lò
		san.chay = Boolean.TRUE;
		int[][] ca = {{1, 180}, {4, 240}, {8, 360}};
		for (int[] c : ca) {
			san.moi(p, c[0], 0);
			double them = san.them(p, 60);
			kiem("bac " + c[0] + ", 60 giay nghi: +" + c[1], gan(them, c[1]) && HoSo.docSo(p, "maiam.nghi") == 1 && HoiAm.nghiLien(p) == 60, them);
		}

		san.moi(p, 1, 0);
		san.moi(ban, 1, 0);
		san.dung(ban, 2, 0);
		san.troi(60);
		kiem("hai nguoi cung nghi: x1,5", gan(HoiAm.giay(p), 270) && gan(HoiAm.giay(ban), 270), HoiAm.giay(p) + " " + HoiAm.giay(ban));
		san.moi(p, 1, 0);
		san.moi(ban, 1, 0);
		san.dung(ban, 2, 0);
		TreoMay.ep(ban.getUUID(), true);
		san.troi(60);
		kiem("mot trong hai treo may: nguoi kia x1", gan(HoiAm.giay(p), 180) && HoiAm.giay(ban) == 0, HoiAm.giay(p) + " " + HoiAm.giay(ban));
		TreoMay.ep(ban.getUUID(), false);
		ban.setGameMode(GameType.CREATIVE);

		san.moi(p, 1, 0);
		san.chay = Boolean.FALSE;
		double a = san.them(p, 60);
		san.chay = null;
		double b = san.them(p, 60);
		san.chay = Boolean.TRUE;
		kiem("bep tat hay chunk chua nap: +0", a == 0 && b == 0, a + " " + b);
		san.moi(p, 1, 0);
		san.dung(p, 17, 0);
		kiem("cach 17 khoi: +0", san.them(p, 60) == 0, HoiAm.giay(p));
		san.moi(p, 1, 0);
		san.dung(p, 0, 9);
		kiem("cao hon 9: +0", san.them(p, 60) == 0, HoiAm.giay(p));

		san.moi(p, 1, 0);
		Mob m = quai(san, 2, 0);
		danh(m, p, 1);
		san.troi(9);
		kiem("vua danh quai 9 giay truoc: +0", m.getHealth() < 1000 && HoiAm.giay(p) == 0, m.getHealth() + " " + HoiAm.giay(p));
		san.moi(p, 1, 0);
		biDanh(m, p);
		san.troi(9);
		kiem("vua bi quai danh: +0", HoiAm.giay(p) == 0 && HoiAm.yen(p) == 9, HoiAm.yen(p));
		boQuai();

		san.moi(p, 1, 0);
		boolean guc = Guc.ep(p, true);
		double g = san.them(p, 60);
		Guc.ep(p, false);
		kiem("guc: +0", guc && g == 0, guc + " " + g);
		san.moi(p, 1, 0);
		p.setGameMode(GameType.CREATIVE);
		kiem("sang tao: +0", san.them(p, 60) == 0, HoiAm.giay(p));
		san.moi(p, 1, 0);
		p.setGameMode(GameType.SPECTATOR);
		kiem("khan gia: +0", san.them(p, 60) == 0, HoiAm.giay(p));
		san.moi(p, 1, 0);
		TreoMay.ep(p.getUUID(), true);
		kiem("treo may: +0", san.them(p, 60) == 0, HoiAm.giay(p));

		san.moi(p, 1, 0);
		double dau = san.them(p, 121), sau = san.them(p, 10);
		p.setYRot(90);
		double quay = san.them(p, 1);
		kiem("121 giay khong quay dau thi dung; quay dau la nap lai", gan(dau, 363) && sau == 0 && gan(quay, 3), dau + " " + sau + " " + quay);
		san.moi(p, 1, 0);
		for (int i = 0; i < 131; i++) {
			p.setPos(san.o.getX() + 0.5 + (i % 3), san.o.getY() + 1, san.o.getZ() + 0.5);
			san.troi(1);
		}
		kiem("bi nuoc day ma khong quay dau: van dung nap", gan(HoiAm.giay(p), 363), HoiAm.giay(p));

		san.moi(p, 1, 3598);
		san.troi(10);
		kiem("toi tran thi dung dung tran", gan(HoiAm.giay(p), 3600), HoiAm.giay(p));
		san.moi(p, 0, 0);
		double khach = san.them(p, 60);
		kiem("chua co nha ngoi nho: nap nhu bac 1, tran 60 phut", gan(khach, 180) && HoiAm.tranGiay(p) == 3600 && SoNha.loCua(p.getUUID()) == null, khach);

		san.moi(p, 1, 0);
		CongTac.dat("maiam", false);
		double tat = san.them(p, 60);
		CongTac.dat("maiam", true);
		CongTac.dat("maiam.nep", true);
		CongTac.dat("maiam.vang", true);
		kiem("maiam tat: +0", tat == 0, tat);

		san.moi(p, 1, 0);
		san.dong = 0;
		san.troi(10);
		int thuong = san.dong;
		san.moi(p, 1, 3597);
		san.dong = 0;
		san.troi(30);
		kiem("thanh hanh dong: 5 giay mot lan, cham tran bao mot lan", thuong == 2 && san.dong == 1, thuong + " " + san.dong);
	}

	/** Đánh liên tục giay giây, mỗi giây một đòn thật; trả số Hơi Ấm mất. */
	private static double danhLien(San san, ServerPlayer p, Mob m, int giay) {
		double truoc = HoiAm.giay(p);
		for (int i = 0; i < giay; i++) {
			danh(m, p, 1);
			san.troi(1);
		}
		return truoc - HoiAm.giay(p);
	}

	private static double dao(San san, ServerPlayer p, Block b) {
		BlockPos o = san.o.offset(0, 1, 2);
		dat(san.w, o, b);
		double truoc = HoiAm.giay(p);
		boolean duoc = p.gameMode.destroyBlock(o);
		san.troi(1);
		if (!duoc) throw new IllegalStateException("khong pha duoc khoi thu");
		return truoc - HoiAm.giay(p);
	}

	private static void voi(San san) {
		ServerPlayer p = san.p();
		san.ban().setGameMode(GameType.CREATIVE);
		Mob m = quai(san, 2, 0);
		san.nep(p, 1, "ngu");
		double a = danhLien(san, p, m, 30), b = san.them(p, 10), c = san.them(p, 20);
		kiem("30 giay danh lien tuc tru dung 30; them 10 giay roi thoi", gan(a, 30) && gan(b, -10) && c == 0, a + " " + b + " " + c);
		san.nep(p, 1, "ngu");
		biDanh(m, p);
		san.troi(1);
		kiem("bi quai danh cung la cay", HoiAm.dangCay(p) && gan(HoiAm.giay(p), 999), HoiAm.giay(p));
		san.nep(p, 1, "");
		double chua = danhLien(san, p, m, 10);
		kiem("khong voi: chua chon Nep", chua == 0 && HoiAm.dangCay(p), chua);
		san.nep(p, 1, "ngu");
		m.addTag("quantri.spawner");
		double long_ = danhLien(san, p, m, 10);
		kiem("khong voi: danh quai long", long_ == 0 && !HoiAm.dangCay(p), long_);
		m.removeTag("quantri.spawner");
		san.nep(p, 1, "ngu");
		DungMay.dat(Set.of(p), Set.of());
		double may = danhLien(san, p, m, 10);
		DungMay.dat(Set.of(), Set.of());
		kiem("khong voi: dung may farm", may == 0, may);
		san.nep(p, 1, "ngu");
		CongTac.dat("maiam.nep", false);
		double tat = danhLien(san, p, m, 10);
		CongTac.dat("maiam.nep", true);
		kiem("khong voi: maiam.nep tat", tat == 0, tat);
		boQuai();

		san.nep(p, 1, "ngu");
		double da = dao(san, p, Blocks.STONE);
		san.nep(p, 1, "ngu");
		double go = dao(san, p, Blocks.OAK_LOG);
		kiem("dao da, chat go la cay", gan(da, 1) && gan(go, 1), da + " " + go);
		san.nep(p, 1, "ngu");
		dat(san.w, san.o.offset(0, 0, 2), Blocks.FARMLAND);
		double lua = dao(san, p, Blocks.WHEAT);
		dat(san.w, san.o.offset(0, 0, 2), Blocks.STONE);
		kiem("khong voi: gat lua", lua == 0 && !HoiAm.dangCay(p), lua);
		san.nep(p, 1, "ngu");
		SoNha.so.o.put(p.getUUID(), new SoNha.O(1, TEN, 1));
		double nha = dao(san, p, Blocks.STONE);
		SoNha.so.o.remove(p.getUUID());
		kiem("khong voi: dao trong vung nha minh", nha == 0 && HoiAm.dangCay(p), nha);

		san.nep(p, 1, "ngu");
		HoSo.ghiThuc(p, "maiam.hoi", 5);
		san.dong = 0;
		dao(san, p, Blocks.STONE);
		san.troi(30);
		kiem("het Hoi Am: ve 0, khong gui dong nao", HoiAm.giay(p) == 0 && san.dong == 0, HoiAm.giay(p) + " " + san.dong);
	}

	private static double vangThu(San san, int bac, double hoi, long truoc) {
		ServerPlayer p = san.p();
		san.moi(p, bac, hoi);
		HoiAm.vaoXong(p, NAY - truoc);
		return HoiAm.giay(p);
	}

	private static void vang(San san) {
		san.chay = Boolean.FALSE;
		double a = vangThu(san, 10, 0, 5 * GIO), b = vangThu(san, 10, 0, 100 * GIO), c = vangThu(san, 10, 12_000, 5 * GIO);
		kiem("vang 5 gio bac 10: +50 phut", gan(a, 3000), a);
		kiem("vang 100 gio: dung o 120 phut", gan(b, 7200), b);
		kiem("dang co 200 phut: van 200", gan(c, 12_000), c);
		kiem("bac 0: +0", vangThu(san, 0, 0, 5 * GIO) == 0, HoiAm.giay(san.p()));
		kiem("dong ho lui: +0", vangThu(san, 10, 0, -5 * GIO) == 0, HoiAm.giay(san.p()));
		CongTac.dat("maiam.vang", false);
		double tat = vangThu(san, 10, 0, 5 * GIO);
		CongTac.dat("maiam.vang", true);
		HoiAm.vaoXong(san.p(), HoSo.docSo(san.p(), "maiam.thay"));
		kiem("maiam.vang tat: +0, bat lai khong tra bu", tat == 0 && HoiAm.giay(san.p()) == 0, tat + " " + HoiAm.giay(san.p()));
		HoiAm.rieng = x -> false;
		double don = vangThu(san, 10, 0, 5 * GIO);
		HoiAm.rieng = x -> true;
		kiem("choi don: +0", don == 0, don);
	}

	/** Dấu đóng lúc NAY, tắt khoá 2 giờ rồi bật, 6 phút sau mới vào: chỉ 6 phút được tính (+60 giây). */
	private static void vangQuaQuangTat(San san, String khoa) {
		lam(() -> CongTac.dat(khoa, false));
		VIEC.add(i -> i >= 40);
		lam(() -> DqMaiAm.gio = () -> NAY + 2 * GIO);
		VIEC.add(i -> i >= 40);
		lam(() -> {
			CongTac.dat(khoa, true);
			CongTac.dat("maiam.nep", true);
			CongTac.dat("maiam.vang", true);
		});
		VIEC.add(i -> i >= 40);
		lam(() -> {
			DqMaiAm.gio = () -> NAY + 2 * GIO + GIO / 10;
			san.moi(san.p(), 10, 0);
			HoiAm.vaoXong(san.p(), NAY);
			kiem("vang qua quang tat " + khoa + ": chi tinh luc bat", gan(HoiAm.giay(san.p()), 60), HoiAm.giay(san.p()));
			DqMaiAm.gio = () -> NAY;
			SoNha.so.tat.clear();
		});
	}

	private static void chonNep(San san) {
		ServerPlayer p = san.p();
		san.chay = Boolean.FALSE;
		san.moi(p, 1, 1000);
		HoSo.ghiSo(p, "maiam.nghi", 1);
		String khong = Nep.doi(p, Nep.Loai.THU);
		kiem("khong co Thu Phong thi chon bi tu choi", khong != null && Nep.chon(p).isEmpty(), khong);
		HoSo.ghiSo(p, "maiam.nghi", 2);
		String co = Nep.doi(p, Nep.Loai.THU);
		kiem("nghi o nha ban co Thu Phong thi chon duoc", co == null && Nep.chon(p).equals(Set.of(Nep.Loai.THU)), co);
		String hai = Nep.doi(p, Nep.Loai.NGU);
		kiem("bac 1 chon Nep thu hai: tu choi", hai != null && Nep.chon(p).size() == 1, hai);
		HoSo.ghiSo(p, "maiam.bac", 4);
		kiem("bac 4 co hai o", Nep.doi(p, Nep.Loai.NGU) == null && Nep.chon(p).size() == 2, Nep.chon(p));
		san.dung(p, 17, 0);
		String xa = Nep.doi(p, Nep.Loai.THU);
		kiem("xa nha: tu choi doi", xa != null && Nep.chon(p).size() == 2, xa);
		san.dung(p, 0, 0);
		kiem("chon lai la bo", Nep.doi(p, Nep.Loai.THU) == null && Nep.chon(p).equals(Set.of(Nep.Loai.NGU)), Nep.chon(p));
	}

	/** Hạ 40 xác sống bằng đòn thật; trả {XP gốc, XP thêm}. */
	private static int[] ha(San san, ServerPlayer p, String the) {
		int[] ra = new int[2];
		Nep.tha = (w, cho, xp) -> ra[1] += xp;
		for (int i = 0; i < 40; i++) {
			Mob m = quai(san, 2, 0);
			if (the != null) m.addTag(the);
			ra[0] += m.getExperienceReward(san.w, p);
			danh(m, p, 10_000);
			if (m.isAlive()) throw new IllegalStateException("quai thu khong chet");
			boQuai();
		}
		return ra;
	}

	private static void thuPhong(San san) {
		ServerPlayer p = san.p();
		san.nep(p, 1, "thu");
		int[] x = ha(san, p, null);
		double ty = (x[0] + x[1]) / (double) x[0];
		kiem("Thu Phong: 40 xac song, tong XP x1,25", x[0] > 0 && Math.abs(ty / 1.25 - 1) <= 0.05, x[0] + " +" + x[1]);
		san.nep(p, 1, "thu");
		int[] l = ha(san, p, "quantri.spawner"), b = ha(san, p, "dqboss.thu");
		kiem("Thu Phong: quai long va quai dqboss: x1", l[1] == 0 && b[1] == 0, l[1] + " " + b[1]);
		san.nep(p, 1, "");
		kiem("Thu Phong: khong chon thi x1", ha(san, p, null)[1] == 0, "");
	}

	/** Số lần hao thật trong 2000 lần, mỗi lần một cuốc mới. */
	private static int hao(San san, ServerPlayer p) {
		int tong = 0;
		for (int i = 0; i < 2000; i++) {
			ItemStack cuoc = new ItemStack(Items.IRON_PICKAXE);
			cuoc.hurtAndBreak(1, san.w, p, x -> {});
			tong += cuoc.getDamageValue();
		}
		return tong;
	}

	private static void xuongKho(San san) {
		ServerPlayer p = san.p(), ban = san.ban();
		san.moi(ban, 8, 1000);
		san.nep(p, 8, "xuong");
		int a = hao(san, p), b = hao(san, ban);
		kiem("Xuong bac 8: 2000 lan hao con 50 %; nguoi khac 100 %", Math.abs(a / 2000.0 - 0.5) <= 0.04 && b == 2000, a + " " + b);

		san.nep(p, 5, "kho");
		double co = XepHang.heHiem.applyAsDouble(p), khac = XepHang.heHiem.applyAsDouble(ban);
		HoSo.ghiThuc(p, "maiam.hoi", 0);
		double het = XepHang.heHiem.applyAsDouble(p);
		kiem("Kho: heHiem 1,35 o bac 5; het Hoi Am ra 1; doi nguoi ra 1", gan(co, 1.35) && het == 1 && khac == 1, co + " " + het + " " + khac);
	}

	private static void xuongCay(San san) {
		ServerPlayer p = san.p();
		san.nep(p, 8, "xuong");
		double truoc = HoiAm.giay(p);
		for (int i = 0; i < 30; i++) {
			new ItemStack(Items.IRON_SHOVEL).hurtAndBreak(1, san.w, p, x -> {});
			san.troi(1);
		}
		kiem("Xuong hieu luc, 30 lan hao bang xeng: Hoi Am voi", gan(truoc - HoiAm.giay(p), 30), truoc - HoiAm.giay(p));
		san.nep(p, 8, "thu");
		truoc = HoiAm.giay(p);
		for (int i = 0; i < 30; i++) {
			new ItemStack(Items.IRON_SHOVEL).hurtAndBreak(1, san.w, p, x -> {});
			san.troi(1);
		}
		kiem("khong chon Xuong ma hao do ben: khong voi", HoiAm.giay(p) == truoc && !HoiAm.dangCay(p), truoc - HoiAm.giay(p));

		san.nep(p, 8, "xuong");
		int bat = haoTram(san, p);
		CongTac.dat("maiam", false);
		int tat = haoTram(san, p);
		CongTac.dat("maiam", true);
		CongTac.dat("maiam.nep", true);
		CongTac.dat("maiam.vang", true);
		kiem("tat maiam giua luc Xuong hieu luc: 100 lan hao du 100", bat < 100 && tat == 100, bat + " " + tat);
	}

	private static int haoTram(San san, ServerPlayer p) {
		int tong = 0;
		for (int i = 0; i < 100; i++) {
			ItemStack cuoc = new ItemStack(Items.IRON_PICKAXE);
			cuoc.hurtAndBreak(1, san.w, p, x -> {});
			tong += cuoc.getDamageValue();
		}
		return tong;
	}

	/** Đặt một Nếp đang dùng được rồi làm hỏng đúng một điều kiện: lợi phải về 0. */
	private static void khongHieuLuc(San san) {
		ServerPlayer p = san.p();
		Runnable khong = () -> {};
		san.nep(p, 1, "thu");
		HoSo.ghiThuc(p, "maiam.hoi", 0);
		kiem("Thu Phong: het Hoi Am ra 0", ha(san, p, null)[1] == 0, "");
		san.nep(p, 8, "xuong");
		HoSo.ghiThuc(p, "maiam.hoi", 0);
		int con = haoTram(san, p);
		kiem("Xuong: het Hoi Am ra 0", con == 100, con);

		motDieuKien(san, "maiam.nep tat", () -> CongTac.dat("maiam.nep", false), () -> CongTac.dat("maiam.nep", true));
		motDieuKien(san, "trong vung nha minh", () -> SoNha.so.o.put(p.getUUID(), new SoNha.O(1, TEN, 1)), () -> SoNha.so.o.remove(p.getUUID()));
		motDieuKien(san, "dung may farm", () -> DungMay.dat(Set.of(p), Set.of()), () -> DungMay.dat(Set.of(), Set.of()));
		motDieuKien(san, "doi chung", khong, khong);
	}

	private static void motDieuKien(San san, String ten, Runnable hong_, Runnable tra) {
		ServerPlayer p = san.p();
		san.nep(p, 1, "thu");
		hong_.run();
		int them = ha(san, p, null)[1];
		tra.run();
		san.nep(p, 8, "xuong");
		hong_.run();
		int con = haoTram(san, p);
		tra.run();
		san.nep(p, 5, "kho");
		hong_.run();
		double he = XepHang.heHiem.applyAsDouble(p);
		tra.run();
		if (ten.equals("doi chung")) kiem("doi chung: du dieu kien thi ca ba co loi", them > 0 && con < 100 && he > 1, them + " " + con + " " + he);
		else kiem("Thu Phong, Xuong, Kho ra 0: " + ten, them == 0 && con == 100 && he == 1, them + " " + con + " " + he);
	}

	/** Người vừa vào thật (không quên trạng thái) phải yên đủ 60 giây mới đầy máu. */
	private static void vuaVao(San san) {
		ServerPlayer p = san.p();
		int yen = HoiAm.yen(p);
		HoSo.ghiSo(p, "maiam.bac", 8);
		HoSo.ghiThuc(p, "maiam.hoi", 1000);
		HoSo.ghiChu(p, "maiam.nep", "ngu");
		HoSo.ghiSo(p, "maiam.nghi", san.banNha.id);
		Nep.moiGiay(p);
		p.setAbsorptionAmount(0);
		Nep.moiGiay(p);
		float dau = p.getAbsorptionAmount();
		while (HoiAm.yen(p) < 59) san.troi(1);
		Nep.moiGiay(p);
		float chua = p.getAbsorptionAmount();
		san.troi(1);
		Nep.moiGiay(p);
		kiem("vua vao: yen tu 0, du 60 giay moi day mau", yen < 5 && dau == 0 && chua == 0 && p.getAbsorptionAmount() == 8, yen + " " + dau + " " + chua + " " + p.getAbsorptionAmount());

		san.moi(p, 8, 1000);
		san.troi(70);
		HoiAm.hoiSinh(p, true);
		int ve = HoiAm.yen(p);
		HoiAm.hoiSinh(p, false);
		kiem("song lai thi yen ve 0; ve tu End thi giu nguyen", ve >= 60 && HoiAm.yen(p) == 0, ve + " " + HoiAm.yen(p));
	}

	/** Các khoá "maiam.*" đang có trong hồ sơ. */
	private static List<String> khoaHoSo(ServerPlayer p) throws Exception {
		var cay = HoSo.class.getDeclaredMethod("cay", ServerPlayer.class);
		cay.setAccessible(true);
		CompoundTag goc = (CompoundTag) cay.invoke(null, p);
		List<String> ra = new ArrayList<>();
		for (String muc : List.of("so", "thuc", "chu")) {
			for (String k : goc.getCompoundOrEmpty(muc).keySet()) if (k.startsWith("maiam.")) ra.add(k);
		}
		return ra;
	}

	/** Người thứ hai thoát ra vào lại đúng đường thật, soát hồ sơ ở ba trạng thái. */
	private static void hoSoSach(San san) {
		ServerPlayer[] cu = new ServerPlayer[1];
		Viec ra = () -> {
			cu[0] = san.ban();
			lenhMc(san.s, "player " + TEN_BAN + " kill");
		};
		Viec vao = () -> lenhMc(san.s, "player " + TEN_BAN + " spawn at " + (san.o.getX() + 0.5) + " " + (san.o.getY() + 1) + " " + (san.o.getZ() + 0.5) + " facing 0 0 in minecraft:overworld in survival");
		Buoc daRa = doi("nguoi thu hai ra", 200, () -> san.ban() == null);
		Buoc daVao = doi("nguoi thu hai vao", 400, () -> san.ban() != null);
		for (boolean bat : new boolean[] {false, true}) {
			lam(() -> {
				HoiAm.trongNha = x -> null;
				CongTac.dat("maiam", bat);
				((AttachmentTarget) san.ban()).removeAttached((AttachmentType<?>) tinh(HoSo.class, "LOAI"));
				ra.chay();
			});
			VIEC.add(daRa);
			lam(vao);
			VIEC.add(daVao);
			VIEC.add(i -> i >= 45);
			lam(() -> {
				List<String> trong = khoaHoSo(san.ban());
				ra.chay();
				kiem((bat ? "he bat, bac 0, khong lai gan lo" : "he tat, vao") + ": ho so khong co khoa maiam", trong.isEmpty(), trong);
			});
			VIEC.add(daRa);
			lam(() -> {
				List<String> sau = khoaHoSo(cu[0]);
				kiem((bat ? "he bat, bac 0" : "he tat") + ", ra: ho so van khong co khoa maiam", sau.isEmpty(), sau);
			});
			lam(vao);
			VIEC.add(daVao);
			VIEC.add(i -> i >= 5);
		}
		lam(() -> {
			HoSo.ghiSo(san.ban(), "maiam.bac", 1);
			ra.chay();
		});
		VIEC.add(daRa);
		lam(() -> kiem("bac tu 1: co maiam.thay", khoaHoSo(cu[0]).contains("maiam.thay") && HoSo.docSo(cu[0], "maiam.thay") == NAY, khoaHoSo(cu[0])));
	}

	private static void satThuong(San san) throws Exception {
		ServerPlayer p = san.p();
		Mob m = quai(san, 2, 0);
		DamageSource gay = san.w.damageSources().playerAttack(p), chiu = san.w.damageSources().mobAttack(m);
		// bảng thử cho bậc 8 bốn ô, để bật đủ bốn Nếp cùng lúc
		List<NangLo.Bac> goc = CauHinh.bac;
		NangLo.Bac b = goc.get(7);
		List<NangLo.Bac> bon = new ArrayList<>(goc);
		bon.set(7, new NangLo.Bac(b.tienNghi(), b.nop(), b.xp(), b.tran(), 4, b.nap(), b.suc(), b.mau()));
		CauHinh.bac = bon;
		san.nep(p, 8, "");
		double g = don(san.w, m, gay), c = don(san.w, p, chiu);
		san.nep(p, 8, "thu,kho,xuong,ngu");
		Nep.moiGiay(p);
		boolean du = true;
		for (Nep.Loai l : Nep.Loai.values()) du &= Nep.suc(p, l) > 0;
		double g2 = don(san.w, m, gay), c2 = don(san.w, p, chiu);
		CauHinh.bac = goc;
		kiem("du bon Nep: sat thuong gay va chiu khong doi", du && g > 0 && c > 0 && Math.abs(g2 / g - 1) <= 0.008 && Math.abs(c2 / c - 1) <= 0.008,
			du + " " + g + " " + g2 + " " + c + " " + c2);
		boQuai();

		List<Object> ten = new ArrayList<>();
		for (String mang : List.of("gay", "chiu")) {
			for (Object x : (Object[]) tinh(HeSoMoi.class, mang)) {
				var he = x.getClass().getDeclaredMethod("he");
				he.setAccessible(true);
				ten.add(he.invoke(x));
			}
		}
		kiem("HeSoMoi khong co nguon maiam", ten.stream().noneMatch(x -> x.toString().startsWith("maiam")), ten);
	}

	private static void phongNgu(San san) {
		ServerPlayer p = san.p();
		san.nep(p, 8, "ngu");
		Nep.moiGiay(p);
		kiem("Phong Ngu bac 8: 8 mau", p.getAbsorptionAmount() == 8 && p.getMaxAbsorption() == 8, p.getAbsorptionAmount());
		Mob m = quai(san, 2, 0);
		biDanh(m, p);
		p.setAbsorptionAmount(0);
		for (int i = 0; i < 59; i++) {
			san.troi(1);
			Nep.moiGiay(p);
		}
		float chua = p.getAbsorptionAmount();
		san.troi(1);
		Nep.moiGiay(p);
		kiem("Phong Ngu: yen 59 giay chua day, 60 giay day", chua == 0 && p.getAbsorptionAmount() == 8, chua + " " + p.getAbsorptionAmount());
		boQuai();
		HoSo.ghiThuc(p, "maiam.hoi", 0);
		Nep.moiGiay(p);
		kiem("Phong Ngu: het Hoi Am thi go modifier ngay", p.getMaxAbsorption() == 0, p.getMaxAbsorption());
	}

	/** Game chỉ kẹp lượng hấp thụ theo trần mới ở tick sau của người chơi, nên đo sau khi đã đợi. */
	private static void phongNguHet(San san) {
		ServerPlayer p = san.p();
		kiem("Phong Ngu: het Hoi Am thi ve 0 trong 1 giay", p.getAbsorptionAmount() == 0 && p.getMaxAbsorption() == 0, p.getAbsorptionAmount() + " / " + p.getMaxAbsorption());
		HoSo.ghiThuc(p, "maiam.hoi", 1000);
		SoNha.so.o.put(p.getUUID(), new SoNha.O(1, TEN, 1));
		Nep.moiGiay(p);
		kiem("Phong Ngu: trong vung nha minh van giu mau, suc = 0", p.getAbsorptionAmount() == 8 && Nep.suc(p, Nep.Loai.NGU) == 0, p.getAbsorptionAmount());
		HoSo.ghiThuc(p, "maiam.hoi", 0);
		Nep.moiGiay(p);
		kiem("Phong Ngu: trong nha minh ma het Hoi Am thi khong giu", p.getMaxAbsorption() == 0, p.getMaxAbsorption());
		SoNha.so.o.remove(p.getUUID());
		HoSo.ghiThuc(p, "maiam.hoi", 1000);
		Nep.moiGiay(p);
	}
}
