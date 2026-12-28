package dqlinh;

import dqboss.BossApi;
import dqchung.CongTac;
import dqchung.DungMay;
import dqchung.HoSo;
import dqchung.TreoMay;
import java.lang.reflect.Field;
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
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Tự kiểm lát Việc ruột, chỉ có trên server thử (cần Carpet): lệnh dq15-tukiem-linh-viec, kết quả ở log, dòng [Thu]. */
final class TuKiemLinhViec {
	private static final Logger LOG = LoggerFactory.getLogger("dqlinh");
	private static final boolean BAT = "local-test-token-000000".equals(System.getenv("BRIDGE_TOKEN"));
	private static final String TEN = "LinhViecThu", TEN_BAN = "LinhViecBan";
	private static final Deque<Buoc> VIEC = new ArrayDeque<>();
	/** Các bước dọn: một bước hỏng thì bỏ phần còn lại và nhảy thẳng vào đây. */
	private static final List<Buoc> DON = new ArrayList<>();
	private static final Map<ServerLevel, Map<BlockPos, BlockState>> CU = new LinkedHashMap<>();
	private static final List<Entity> QUAI = new ArrayList<>();
	private static boolean dangDon;
	private static int dem;
	private static int dat;
	private static int hong;
	/** Cờ thật của đòn đã tới sự kiện, để lộ ra nếu mod khác làm mất. */
	private static boolean thayNen, thayChan;

	/** i là số tick từ lúc bước bắt đầu; true = xong bước. */
	private interface Buoc {
		boolean chay(int i) throws Exception;
	}

	private interface Viec {
		void chay() throws Exception;
	}

	private TuKiemLinhViec() {}

	static void khoiDong() {
		if (!BAT) return;
		ServerLivingEntityEvents.AFTER_DAMAGE.register((e, nguon, goc, nhan, chan) -> {
			if (nguon.is(DamageTypeTags.IS_MACE_SMASH)) thayNen = true;
			if (chan) thayChan = true;
		});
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
		CommandRegistrationCallback.EVENT.register((d, r, moi) -> d.register(Commands.literal("dq15-tukiem-linh-viec")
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
		LOG.info("[Thu] {} linh-viec: {} ({})", ok ? "DAT " : "HONG", ten, thay);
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

	private static void nghi(int nhip) {
		VIEC.add(i -> i >= nhip);
	}

	private static void doi(String ten, int toiDa, BooleanSupplier x) {
		VIEC.add(cho(ten, toiDa, x));
	}

	private static Buoc cho(String ten, int toiDa, BooleanSupplier x) {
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

	private static void goiVao(MinecraftServer s, String ten, BlockPos san) {
		lenhMc(s, "player " + ten + " spawn at " + (san.getX() + 0.5) + " " + (san.getY() + 1) + " " + (san.getZ() + 0.5) + " facing 0 0 in minecraft:overworld in survival");
	}

	private static void sangChieu(MinecraftServer s, String chieu, BlockPos o) {
		lenhMc(s, "execute in " + chieu + " run tp " + TEN + " " + (o.getX() + 0.5) + " " + (o.getY() + 1) + " " + (o.getZ() + 0.5) + " 0 0");
	}

	private static boolean bang(double a, double b) {
		return Math.abs(a - b) <= 1e-6 * Math.max(1, Math.abs(b));
	}

	private static void dat(ServerLevel w, BlockPos o, Block b) {
		CU.computeIfAbsent(w, x -> new LinkedHashMap<>()).putIfAbsent(o.immutable(), w.getBlockState(o));
		w.setBlock(o, b.defaultBlockState(), 18);
	}

	private static void be(ServerLevel w, BlockPos san, int r) {
		for (int x = -r; x <= r; x++) {
			for (int z = -r; z <= r; z++) {
				dat(w, san.offset(x, 0, z), Blocks.STONE);
				for (int y = 1; y <= 4; y++) dat(w, san.offset(x, y, z), Blocks.AIR);
			}
		}
	}

	/** Zombie đứng yên, nhìn theo hướng yaw (0 = +Z). */
	private static Mob quai(ServerLevel w, BlockPos o, float yaw) {
		Mob m = EntityTypes.ZOMBIE.create(w, EntitySpawnReason.COMMAND);
		m.snapTo(o.getX() + 0.5, o.getY(), o.getZ() + 0.5, yaw, 0);
		m.setYBodyRot(yaw);
		m.setYHeadRot(yaw);
		m.setNoAi(true);
		// đội nút đá (không thêm giáp) để không cháy nắng: quái 1 máu từng chết trước khi người giả đánh tới
		m.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.STONE_BUTTON));
		m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
		m.setHealth(1000);
		for (String t : List.copyOf(m.entityTags())) if (t.startsWith("dqquai.hang.")) m.removeTag(t);
		w.addFreshEntity(m);
		QUAI.add(m);
		return m;
	}

	private static void boQuai() {
		QUAI.forEach(Entity::discard);
		QUAI.clear();
	}

	/** Một đòn thật của người chơi: MCEndgame tính từ ATTACK_DAMAGE gốc của người đánh. */
	private static void danh(Mob m, ServerPlayer p, double goc) {
		var st = p.getAttribute(Attributes.ATTACK_DAMAGE);
		double cu = st.getBaseValue();
		st.setBaseValue(goc);
		m.damageCooldownTime = 0;
		m.hurtServer((ServerLevel) m.level(), p.damageSources().playerAttack(p), (float) goc);
		st.setBaseValue(cu);
	}

	private static void ket(Mob m, ServerPlayer p) {
		danh(m, p, 10_000);
	}

	/** Đòn cận chiến thật của quái; người chơi được hồi đầy máu trước. */
	private static void biDanh(Mob m, ServerPlayer p) {
		p.setHealth(p.getMaxHealth());
		p.damageCooldownTime = 0;
		m.doHurtTarget((ServerLevel) m.level(), p);
	}

	/** Về đúng chỗ, nhìn +Z: đòn trúng trước đó hất người giả đi, "trước" và "sau" tính từ chỗ cũ sẽ sai. */
	private static void veCho(ServerPlayer p, BlockPos san) {
		p.teleportTo(san.getX() + 0.5, san.getY() + 1, san.getZ() + 0.5);
		p.setDeltaMovement(Vec3.ZERO);
		p.setYRot(0);
		p.setYHeadRot(0);
		p.setXRot(0);
	}

	private static void chiuThuong(ServerPlayer p) {
		p.damageCooldownTime = 0;
		p.hurtServer((ServerLevel) p.level(), p.damageSources().generic(), 1);
	}

	private static void xoaDiem(ServerPlayer p) {
		for (LoaiLinh l : LoaiLinh.values()) Hon.dat(p, l, 0);
		Hon.quen(p.getUUID());
	}

	/** Điểm về 0, đồ trên người bỏ hết, quái của câu trước bỏ. */
	private static void moi(ServerPlayer p) {
		boQuai();
		p.getInventory().clearContent();
		for (EquipmentSlot o : EquipmentSlot.values()) p.setItemSlot(o, ItemStack.EMPTY);
		p.setHealth(p.getMaxHealth());
		xoaDiem(p);
	}

	private static double diem(ServerPlayer p, LoaiLinh l) {
		return Hon.diem(p, l);
	}

	private static ItemStack mon(ServerPlayer p, LoaiLinh l) {
		ItemStack s = BossApi.monHuyenThoai(l.ma, p.level().registryAccess());
		if (s.isEmpty()) throw new IllegalStateException("khong co mon " + l.ma);
		return s;
	}

	private static void cam(ServerPlayer p, EquipmentSlot o, LoaiLinh l) {
		p.setItemSlot(o, mon(p, l));
	}

	private static Object tinh(Class<?> lop, String ten) throws Exception {
		Field f = lop.getDeclaredField(ten);
		f.setAccessible(true);
		return f.get(null);
	}

	private static void xoaHoSo(ServerPlayer p) throws Exception {
		((AttachmentTarget) p).removeAttached((AttachmentType<?>) tinh(HoSo.class, "LOAI"));
	}

	private static void hen(MinecraftServer s) {
		ServerLevel w = s.overworld(), nether = s.getLevel(net.minecraft.world.level.Level.NETHER), end = s.getLevel(net.minecraft.world.level.Level.END);
		BlockPos sinh = w.getRespawnData().pos();
		BlockPos san = new BlockPos(sinh.getX() + 6, 200, sinh.getZ() + 6);
		BlockPos oNether = new BlockPos(0, 100, 0), oEnd = new BlockPos(1000, 100, 1000);
		Supplier<ServerPlayer> ai = () -> s.getPlayerList().getPlayerByName(TEN);
		Supplier<ServerPlayer> ban = () -> s.getPlayerList().getPlayerByName(TEN_BAN);
		boolean[] cu = new boolean[1];
		List<UUID> id = new ArrayList<>();
		CU.clear();
		QUAI.clear();

		DON.add(buoc(() -> {
			boQuai();
			DungMay.dat(Set.of(), Set.of());
			CongTac.dat("linh", cu[0]);
			CauHinh.doc(DqLinh.tepCauHinh());
			for (ServerPlayer p : new ServerPlayer[] {ai.get(), ban.get()}) {
				if (p == null) continue;
				if (!id.contains(p.getUUID())) id.add(p.getUUID());
				lenhMc(s, "player " + p.getGameProfile().name() + " stop");
				p.getInventory().clearContent();
				for (EquipmentSlot o : EquipmentSlot.values()) p.setItemSlot(o, ItemStack.EMPTY);
				Hon.quen(p.getUUID());
				ViecRuot.quenNguoi(p.getUUID());
				TreoMay.ep(p.getUUID(), null);
				xoaHoSo(p);
				lenhMc(s, "player " + p.getGameProfile().name() + " kill");
			}
			CU.forEach((l, ds) -> ds.forEach((o, st) -> l.setBlock(o, st, 18)));
			CU.clear();
			w.getEntitiesOfClass(ItemEntity.class, new AABB(san).inflate(12)).forEach(Entity::discard);
		}));
		DON.add(cho("nguoi gia ra", 200, () -> ai.get() == null && ban.get() == null));
		DON.add(buoc(() -> {
			for (UUID u : id) {
				((Map<?, ?>) tinh(HoSo.class, "BANG")).remove(u);
				java.nio.file.Files.deleteIfExists(s.getWorldPath(LevelResource.ROOT).resolve("quantri/ho-so/ban-sao/" + u + ".json"));
			}
			LOG.info("[Thu] TONG: {} dat, {} hong", dat, hong);
		}));

		lam(() -> {
			cu[0] = CongTac.bat("linh");
			CongTac.dat("linh", true);
			CauHinh.doc(java.nio.file.Path.of("khong-co-tep-nay")); // số mặc định
			be(w, san, 6);
			goiVao(s, TEN, san);
		});
		doi("nguoi gia vao", 400, () -> ai.get() != null);
		lam(() -> {
			ServerPlayer p = ai.get();
			id.add(p.getUUID());
			p.teleportTo(san.getX() + 0.5, san.getY() + 1, san.getZ() + 0.5);
			TreoMay.ep(p.getUUID(), false);
			moi(p);
		});
		nghi(80); // hết thời gian miễn đòn lúc mới vào

		gocVaQuang(w, san, ai);
		sauLung(w, san, ai);
		chiuQuai(w, san, ai);
		nenChuy(w, san, ai);
		duoiNuoc(w, san, ai);
		vungDat(san, ai);
		diemVuong(ai);
		tatLinh(w, san, ai);
		tuongQuan(s, w, san, ai, ban, id);
		chieuKhac(s, w, san, ai, "minecraft:the_nether", nether, oNether, LoaiLinh.PHARAOH);
		chieuKhac(s, w, san, ai, "minecraft:the_end", end, oEnd, LoaiLinh.HU_KHONG);
		lam(TuKiemLinhViec::sangDon);
	}

	private static void gocVaQuang(ServerLevel w, BlockPos san, Supplier<ServerPlayer> ai) {
		List<BlockPos> cho = new ArrayList<>();
		for (int x = -4; x <= 4; x += 2) for (int z = 3; z <= 5; z += 2) cho.add(san.offset(x, 0, z));
		lam(() -> {
			ServerPlayer p = ai.get();
			moi(p);
			p.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.OAK_LOG, 10));
			for (BlockPos o : cho) {
				p.gameMode.useItemOn(p, w, p.getMainHandItem(), InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(o).add(0, 0.5, 0), Direction.UP, o, false));
			}
			int daDat = (int) cho.stream().filter(o -> w.getBlockState(o.above()).is(Blocks.OAK_LOG)).count();
			cam(p, EquipmentSlot.MAINHAND, LoaiLinh.MOC_TINH);
			for (BlockPos o : cho) p.gameMode.destroyBlock(o.above());
			kiem("moc_tinh: sai dieu kien chi ra 0 (dat 10 go roi pha 10)", daDat == 10 && diem(p, LoaiLinh.MOC_TINH) == 0, "dat " + daDat + ", diem " + diem(p, LoaiLinh.MOC_TINH));
			dat(w, cho.get(0).above(), Blocks.OAK_LOG);
			p.gameMode.destroyBlock(cho.get(0).above());
			kiem("moc_tinh: dung viec ra dung diem (pha them 1 go tu nhien: 1)", bang(diem(p, LoaiLinh.MOC_TINH), 1), diem(p, LoaiLinh.MOC_TINH));

			// thoát rồi vào lại giữa lúc đặt và lúc phá: gỗ tự đặt vẫn là nợ
			xoaDiem(p);
			p.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.OAK_LOG, 10));
			for (BlockPos o : cho) {
				p.gameMode.useItemOn(p, w, p.getMainHandItem(), InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(o).add(0, 0.5, 0), Direction.UP, o, false));
			}
			int datLai = (int) cho.stream().filter(o -> w.getBlockState(o.above()).is(Blocks.OAK_LOG)).count();
			ViecRuot.quenNguoi(p.getUUID());
			ViecRuot.moiGiay(p);
			cam(p, EquipmentSlot.MAINHAND, LoaiLinh.MOC_TINH);
			for (BlockPos o : cho) p.gameMode.destroyBlock(o.above());
			kiem("moc_tinh: dat go, thoat vao lai roi pha: 0", datLai == 10 && diem(p, LoaiLinh.MOC_TINH) == 0, "dat " + datLai + ", diem " + diem(p, LoaiLinh.MOC_TINH));

			BlockPos q = san.offset(-3, 1, -3);
			xoaDiem(p);
			cam(p, EquipmentSlot.MAINHAND, LoaiLinh.THO_MO);
			ItemStack cuoc = p.getMainHandItem();
			var mem = w.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SILK_TOUCH);
			dat(w, q, Blocks.IRON_ORE);
			p.gameMode.destroyBlock(q);
			kiem("tho_mo: dung viec ra dung diem", bang(diem(p, LoaiLinh.THO_MO), 3), diem(p, LoaiLinh.THO_MO));
			xoaDiem(p);
			cuoc = mon(p, LoaiLinh.THO_MO);
			cuoc.enchant(mem, 1);
			p.setItemSlot(EquipmentSlot.MAINHAND, cuoc);
			dat(w, q, Blocks.IRON_ORE);
			p.gameMode.destroyBlock(q);
			kiem("tho_mo: sai dieu kien chi ra 0 (quang voi cuoc Mem Tay)", w.getBlockState(q).isAir() && diem(p, LoaiLinh.THO_MO) == 0, diem(p, LoaiLinh.THO_MO));

			xoaDiem(p);
			cam(p, EquipmentSlot.MAINHAND, LoaiLinh.THO_MO);
			dat(w, q, Blocks.IRON_ORE);
			DungMay.dat(Set.of(), Set.of(p));
			p.gameMode.destroyBlock(q);
			DungMay.dat(Set.of(), Set.of());
			kiem("nguoi dung may: viec ruot x0,1", bang(diem(p, LoaiLinh.THO_MO), 0.3), diem(p, LoaiLinh.THO_MO));
		});
	}

	private static void sauLung(ServerLevel w, BlockPos san, Supplier<ServerPlayer> ai) {
		BlockPos o = san.offset(0, 1, 2);
		Mob[] m = new Mob[1];
		lam(() -> {
			ServerPlayer p = ai.get();
			moi(p);
			p.teleportTo(san.getX() + 0.5, san.getY() + 1, san.getZ() + 0.5);
			cam(p, EquipmentSlot.MAINHAND, LoaiLinh.NUOT_SANG);
			danh(quai(w, o, 180), p, 1);
			kiem("nuot_sang: sai dieu kien chi ra 0 (danh truoc mat)", diem(p, LoaiLinh.NUOT_SANG) == 0, diem(p, LoaiLinh.NUOT_SANG));
			boQuai();
			xoaDiem(p);
			m[0] = quai(w, o, 0);
			danh(m[0], p, 1);
			kiem("nuot_sang: dung viec ra dung diem (trung sau lung)", m[0].isAlive() && bang(diem(p, LoaiLinh.NUOT_SANG), 5), diem(p, LoaiLinh.NUOT_SANG));
		});
		nghi(2);
		lam(() -> {
			ServerPlayer p = ai.get();
			ket(m[0], p);
			kiem("giet nhieu don: moi cu mot lan diem viec", !m[0].isAlive() && bang(diem(p, LoaiLinh.NUOT_SANG), 15), "5 viec + 5 ha quai + 5 viec = " + diem(p, LoaiLinh.NUOT_SANG));
			boQuai();
			xoaDiem(p);
			Mob mot = quai(w, o, 0);
			ket(mot, p);
			kiem("giet mot don: co diem, khong tinh hai lan", !mot.isAlive() && bang(diem(p, LoaiLinh.NUOT_SANG), 10), "5 ha quai + 5 viec = " + diem(p, LoaiLinh.NUOT_SANG));
			boQuai();
			xoaDiem(p);
			Mob long_ = quai(w, o, 0);
			long_.addTag("quantri.spawner");
			danh(long_, p, 1);
			kiem("quai mang quantri.spawner: viec ruot x0,1", bang(diem(p, LoaiLinh.NUOT_SANG), 0.5), diem(p, LoaiLinh.NUOT_SANG));

			moi(p);
			p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
			p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
			p.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
			p.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
			Mob g = quai(w, o, 0);
			ket(g, p);
			kiem("mac 4 giap thuong: mot lan cong", !g.isAlive() && bang(diem(p, LoaiLinh.THUONG_GIAP), 5), diem(p, LoaiLinh.THUONG_GIAP));
			boQuai();
		});
	}

	private static void chiuQuai(ServerLevel w, BlockPos san, Supplier<ServerPlayer> ai) {
		BlockPos truoc = san.offset(0, 1, 1);
		lam(() -> {
			ServerPlayer p = ai.get();
			moi(p);
			p.teleportTo(san.getX() + 0.5, san.getY() + 1, san.getZ() + 0.5);
			p.setYRot(0);
			p.setYHeadRot(0);
			p.setXRot(0);
			cam(p, EquipmentSlot.LEGS, LoaiLinh.HEO_VUONG);
		});
		nghi(5);
		lam(() -> {
			ServerPlayer p = ai.get();
			xoaDiem(p);
			biDanh(quai(w, truoc, 180), p);
			kiem("heo_vuong: dung viec ra dung diem (quai danh can chien)", p.getHealth() < p.getMaxHealth() && bang(diem(p, LoaiLinh.HEO_VUONG), 3),
				p.getHealth() + " " + diem(p, LoaiLinh.HEO_VUONG));
			xoaDiem(p);
			p.setHealth(p.getMaxHealth());
			chiuThuong(p);
			kiem("heo_vuong: sai dieu kien chi ra 0 (mat mau khong do quai)", p.getHealth() < p.getMaxHealth() && diem(p, LoaiLinh.HEO_VUONG) == 0, diem(p, LoaiLinh.HEO_VUONG));
			moi(p);
			cam(p, EquipmentSlot.OFFHAND, LoaiLinh.THACH_VE);
			lenhMc(w.getServer(), "player " + TEN + " use continuous");
		});
		nghi(30);
		lam(() -> {
			ServerPlayer p = ai.get();
			xoaDiem(p);
			thayChan = false;
			boolean gio = p.isBlocking();
			veCho(p, san);
			biDanh(quai(w, truoc, 180), p);
			kiem("thach_ve: dung viec ra dung diem (do don bang khien)", gio && p.getHealth() == p.getMaxHealth() && bang(diem(p, LoaiLinh.THACH_VE), 5),
				"gio khien " + gio + ", mau " + p.getHealth() + ", diem " + diem(p, LoaiLinh.THACH_VE));
			kiem("do don that van giu co chan", thayChan, thayChan);
			boQuai();
			xoaDiem(p);
			veCho(p, san);
			// đòn xuyên khiên trong lúc khiên vẫn giơ
			Mob xuyen = quai(w, truoc, 180);
			thayChan = false;
			boolean conGio = p.isBlocking();
			p.setHealth(p.getMaxHealth());
			p.damageCooldownTime = 0;
			p.hurtServer(w, w.damageSources().sonicBoom(xuyen), 4);
			kiem("thach_ve: sai dieu kien chi ra 0 (don xuyen khien)", conGio && !thayChan && p.getHealth() < p.getMaxHealth() && diem(p, LoaiLinh.THACH_VE) == 0,
				"gio " + conGio + ", chan " + thayChan + ", mau " + p.getHealth() + ", diem " + diem(p, LoaiLinh.THACH_VE));
			lenhMc(w.getServer(), "player " + TEN + " stop");
		});
		nghi(10);
		lam(() -> {
			ServerPlayer p = ai.get();
			boQuai();
			xoaDiem(p);
			veCho(p, san);
			thayChan = false;
			boolean conGio = p.isBlocking();
			biDanh(quai(w, truoc, 180), p);
			kiem("thach_ve: sai dieu kien chi ra 0 (da ha khien)", !conGio && !thayChan && p.getHealth() < p.getMaxHealth() && diem(p, LoaiLinh.THACH_VE) == 0,
				"gio " + conGio + ", chan " + thayChan + ", mau " + p.getHealth() + ", diem " + diem(p, LoaiLinh.THACH_VE));
			moi(p);
		});
	}

	/** Cú nện thật: thả người chơi từ trên cao rồi đánh lúc đang rơi. */
	private static void nenChuy(ServerLevel w, BlockPos san, Supplier<ServerPlayer> ai) {
		BlockPos o = san.offset(0, 1, 2);
		Mob[] m = new Mob[1];
		lam(() -> {
			ServerPlayer p = ai.get();
			moi(p);
			p.teleportTo(san.getX() + 0.5, san.getY() + 1, san.getZ() + 0.5);
			cam(p, EquipmentSlot.MAINHAND, LoaiLinh.LOI_DIEU);
		});
		nghi(40);
		lam(() -> {
			ServerPlayer p = ai.get();
			xoaDiem(p);
			m[0] = quai(w, o, 180);
			p.attack(m[0]);
			kiem("loi_dieu: sai dieu kien chi ra 0 (dap khi dang dung)", m[0].isAlive() && diem(p, LoaiLinh.LOI_DIEU) == 0, diem(p, LoaiLinh.LOI_DIEU));
			boQuai();
			xoaDiem(p);
			m[0] = quai(w, o, 180);
			thayNen = false;
			p.teleportTo(san.getX() + 0.5, san.getY() + 12, san.getZ() + 0.5);
		});
		doi("nguoi gia roi", 60, () -> ai.get().fallDistance > 3);
		lam(() -> {
			ServerPlayer p = ai.get();
			p.attack(m[0]);
			kiem("loi_dieu: dung viec ra dung diem (nen tu tren cao)", m[0].isAlive() && bang(diem(p, LoaiLinh.LOI_DIEU), 10), diem(p, LoaiLinh.LOI_DIEU));
			kiem("cu nen that van giu loai IS_MACE_SMASH", thayNen, thayNen);
		});
		doi("nguoi gia cham dat", 100, () -> ai.get().onGround());
		nghi(40);
		lam(() -> {
			ServerPlayer p = ai.get();
			boQuai();
			xoaDiem(p);
			m[0] = quai(w, o, 180);
			m[0].setHealth(1);
			p.teleportTo(san.getX() + 0.5, san.getY() + 12, san.getZ() + 0.5);
		});
		doi("nguoi gia roi lan hai", 60, () -> ai.get().fallDistance > 3);
		lam(() -> {
			ServerPlayer p = ai.get();
			boolean song = m[0].isAlive();
			p.attack(m[0]);
			kiem("cu nen ket lieu: co diem viec, khong tinh hai lan", song && !m[0].isAlive() && bang(diem(p, LoaiLinh.LOI_DIEU), 15),
				"quai song truoc khi danh " + song + ", 5 ha quai + 10 viec = " + diem(p, LoaiLinh.LOI_DIEU));
			boQuai();
		});
		doi("nguoi gia cham dat lan hai", 100, () -> ai.get().onGround());
	}

	private static void duoiNuoc(ServerLevel w, BlockPos san, Supplier<ServerPlayer> ai) {
		BlockPos o = san.offset(-3, 1, 0), dich = san.offset(0, 1, 4);
		Mob[] m = new Mob[1];
		lam(() -> {
			ServerPlayer p = ai.get();
			moi(p);
			p.teleportTo(san.getX() + 0.5, san.getY() + 1, san.getZ() + 0.5);
			for (Direction d : Direction.Plane.HORIZONTAL) dat(w, o.relative(d), Blocks.GLASS);
			dat(w, o, Blocks.WATER);
			cam(p, EquipmentSlot.MAINHAND, LoaiLinh.HAI_VUONG);
			m[0] = quai(w, o, 0);
		});
		nghi(10);
		lam(() -> {
			ServerPlayer p = ai.get();
			boolean uot = m[0].isInWater();
			ket(m[0], p);
			kiem("hai_vuong: dung viec ra dung diem (ha quai trong nuoc)", uot && bang(diem(p, LoaiLinh.HAI_VUONG), 15), uot + " " + diem(p, LoaiLinh.HAI_VUONG));
			boQuai();
			dat(w, o, Blocks.AIR);
			xoaDiem(p);
			Mob kho = quai(w, san.offset(2, 1, 0), 0);
			ket(kho, p);
			kiem("hai_vuong: sai dieu kien chi ra diem thuong (quai tren can)", !kho.isAlive() && bang(diem(p, LoaiLinh.HAI_VUONG), 5), diem(p, LoaiLinh.HAI_VUONG));

			moi(p);
			p.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.FISHING_ROD));
			cam(p, EquipmentSlot.OFFHAND, LoaiLinh.HAI_VUONG);
		});
		nghi(2);
		lam(() -> ai.get().awardStat(Stats.FISH_CAUGHT));
		nghi(2);
		lam(() -> {
			ServerPlayer p = ai.get();
			kiem("cau ca, dinh ba o tay kia: 15", bang(diem(p, LoaiLinh.HAI_VUONG), 15), diem(p, LoaiLinh.HAI_VUONG));
			moi(p);
			p.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.FISHING_ROD));
			p.awardStat(Stats.FISH_CAUGHT);
		});
		nghi(2);
		lam(() -> {
			ServerPlayer p = ai.get();
			kiem("cau ca khong cam dinh ba: 0", diem(p, LoaiLinh.HAI_VUONG) == 0, diem(p, LoaiLinh.HAI_VUONG));

			moi(p);
			p.setYRot(0);
			p.setYHeadRot(0);
			p.setXRot(0);
			m[0] = quai(w, dich, 180);
			m[0].setHealth(1);
			ItemStack ba = mon(p, LoaiLinh.HAI_VUONG);
			p.setItemSlot(EquipmentSlot.MAINHAND, ba);
			ThrownTrident t = new ThrownTrident(w, p, ba.copy());
			t.shootFromRotation(p, 0, 0, 0, 2.5f, 0);
			w.addFreshEntity(t);
			QUAI.add(t);
			p.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
		});
		doi("dinh ba trung dich", 60, () -> !m[0].isAlive());
		lam(() -> {
			ServerPlayer p = ai.get();
			kiem("nem dinh ba roi doi tay: van tinh cho dinh ba", bang(diem(p, LoaiLinh.HAI_VUONG), 5) && diem(p, LoaiLinh.THUONG_GAN) == 0,
				diem(p, LoaiLinh.HAI_VUONG) + " " + diem(p, LoaiLinh.THUONG_GAN));
			boQuai();
		});
	}

	private static void vungDat(BlockPos san, Supplier<ServerPlayer> ai) {
		lam(() -> {
			ServerPlayer p = ai.get();
			moi(p);
			p.teleportTo(san.getX() + 0.5, san.getY() + 1, san.getZ() + 0.5);
		});
		nghi(10);
		// cả câu nằm trong một nhịp nên moiGiay tự chạy không chen vào giữa
		lam(() -> {
			ServerPlayer p = ai.get();
			HoSo.nhanh(p, "linh").remove("vung");
			xoaDiem(p);
			cam(p, EquipmentSlot.FEET, LoaiLinh.BANG_VUONG);
			boolean dung = p.onGround();
			p.setOnGround(false);
			ViecRuot.moiGiay(p);
			double khong = diem(p, LoaiLinh.BANG_VUONG);
			p.setOnGround(true);
			p.getAbilities().flying = true;
			ViecRuot.moiGiay(p);
			double bay = diem(p, LoaiLinh.BANG_VUONG);
			p.getAbilities().flying = false;
			kiem("bang_vuong: sai dieu kien chi ra 0 (bay ngang o moi)", khong == 0 && bay == 0, khong + " " + bay);
			ViecRuot.moiGiay(p);
			double lan1 = diem(p, LoaiLinh.BANG_VUONG);
			kiem("bang_vuong: dung viec ra dung diem (dat chan o moi: 30)", dung && bang(lan1, 30), lan1);
			xoaDiem(p);
			ViecRuot.moiGiay(p);
			kiem("bang_vuong: quay lai o cu: 0", diem(p, LoaiLinh.BANG_VUONG) == 0, diem(p, LoaiLinh.BANG_VUONG));
		});
	}

	private static void diemVuong(Supplier<ServerPlayer> ai) {
		lam(() -> {
			ServerPlayer p = ai.get();
			moi(p);
			ViecRuot.quenNguoi(p.getUUID());
			cam(p, EquipmentSlot.CHEST, LoaiLinh.DIEM_VUONG);
		});
		nghi(5);
		lam(() -> {
			ServerPlayer p = ai.get();
			xoaDiem(p);
			p.setHealth(p.getMaxHealth());
			chiuThuong(p);
		});
		nghi(240);
		lam(() -> {
			ServerPlayer p = ai.get();
			kiem("diem_vuong: sai dieu kien chi ra 0 (con tren 30% mau)", diem(p, LoaiLinh.DIEM_VUONG) == 0, diem(p, LoaiLinh.DIEM_VUONG));
			p.setHealth(p.getMaxHealth() * 0.25f);
			chiuThuong(p);
			kiem("diem_vuong: chua du 10 giay thi chua co diem", diem(p, LoaiLinh.DIEM_VUONG) == 0, diem(p, LoaiLinh.DIEM_VUONG));
		});
		nghi(240);
		lam(() -> {
			ServerPlayer p = ai.get();
			kiem("diem_vuong: dung viec ra dung diem (con it mau, song them 10 giay)", p.isAlive() && bang(diem(p, LoaiLinh.DIEM_VUONG), 30), diem(p, LoaiLinh.DIEM_VUONG));
			xoaDiem(p);
			p.setHealth(p.getMaxHealth() * 0.25f);
			chiuThuong(p);
		});
		nghi(240);
		lam(() -> {
			ServerPlayer p = ai.get();
			kiem("diem_vuong: chua du 60 giay thi khong duoc nua", diem(p, LoaiLinh.DIEM_VUONG) == 0, diem(p, LoaiLinh.DIEM_VUONG));
			moi(p);
		});
	}

	private static void tatLinh(ServerLevel w, BlockPos san, Supplier<ServerPlayer> ai) {
		BlockPos q = san.offset(-3, 1, -3), go = san.offset(3, 1, -3);
		lam(() -> {
			ServerPlayer p = ai.get();
			moi(p);
			p.teleportTo(san.getX() + 0.5, san.getY() + 1, san.getZ() + 0.5);
		});
		nghi(10);
		lam(() -> {
			ServerPlayer p = ai.get();
			CongTac.dat("linh", false);
			HoSo.nhanh(p, "linh").remove("vung");
			cam(p, EquipmentSlot.FEET, LoaiLinh.BANG_VUONG);
			cam(p, EquipmentSlot.OFFHAND, LoaiLinh.MOC_TINH);
			cam(p, EquipmentSlot.MAINHAND, LoaiLinh.THO_MO);
			dat(w, q, Blocks.IRON_ORE);
			dat(w, go, Blocks.OAK_LOG);
			p.gameMode.destroyBlock(q);
			p.gameMode.destroyBlock(go);
			ViecRuot.moiGiay(p);
			// moiGiay chỉ được DqLinh gọi khi bật; điểm vẫn phải bị Hon chặn
			cam(p, EquipmentSlot.MAINHAND, LoaiLinh.NUOT_SANG);
			danh(quai(w, san.offset(0, 1, 2), 0), p, 1);
			String thay = "";
			for (LoaiLinh l : LoaiLinh.values()) if (diem(p, l) != 0) thay += l.ma + "=" + diem(p, l) + " ";
			kiem("tat linh: moi viec ra 0", thay.isEmpty(), thay);
			CongTac.dat("linh", true);
			moi(p);
		});
	}

	private static void tuongQuan(MinecraftServer s, ServerLevel w, BlockPos san, Supplier<ServerPlayer> ai, Supplier<ServerPlayer> ban, List<UUID> uuid) {
		BlockPos o = san.offset(0, 1, 2);
		lam(() -> {
			ServerPlayer p = ai.get();
			moi(p);
			p.teleportTo(san.getX() + 0.5, san.getY() + 1, san.getZ() + 0.5);
			cam(p, EquipmentSlot.HEAD, LoaiLinh.TUONG_QUAN);
		});
		nghi(5);
		lam(() -> {
			ServerPlayer p = ai.get();
			int online = s.getPlayerList().getPlayers().size();
			xoaDiem(p);
			ket(quai(w, o, 0), p);
			kiem("tuong_quan: sai dieu kien chi ra diem thuong (mot minh, khong thu)", online == 1 && bang(diem(p, LoaiLinh.TUONG_QUAN), 5),
				online + " nguoi, " + diem(p, LoaiLinh.TUONG_QUAN));
			boQuai();
			xoaDiem(p);
			TamableAnimal soi = (TamableAnimal) EntityTypes.WOLF.create(w, EntitySpawnReason.COMMAND);
			soi.snapTo(san.getX() + 2.5, san.getY() + 1, san.getZ() + 0.5, 0, 0);
			soi.setNoAi(true);
			soi.tame(p);
			w.addFreshEntity(soi);
			QUAI.add(soi);
			// thực thể vừa thêm phải qua một nhịp mới tìm thấy theo vùng
		});
		nghi(3);
		lam(() -> {
			ServerPlayer p = ai.get();
			ket(quai(w, o, 0), p);
			kiem("tuong_quan: mot nguoi online, canh thu da thuan: x2", bang(diem(p, LoaiLinh.TUONG_QUAN), 10), diem(p, LoaiLinh.TUONG_QUAN));
			boQuai();
			goiVao(s, TEN_BAN, san);
		});
		doi("ban vao", 400, () -> ban.get() != null);
		nghi(20);
		lam(() -> {
			ServerPlayer p = ai.get(), q = ban.get();
			uuid.add(q.getUUID());
			TreoMay.ep(q.getUUID(), false);
			q.teleportTo(san.getX() + 3.5, san.getY() + 1, san.getZ() + 0.5);
			xoaDiem(p);
			ket(quai(w, o, 0), p);
			kiem("tuong_quan: dung viec ra dung diem (co ban trong 16 khoi)", bang(diem(p, LoaiLinh.TUONG_QUAN), 15), diem(p, LoaiLinh.TUONG_QUAN));
			boQuai();
			xoaDiem(p);
			q.teleportTo(san.getX() + 0.5, san.getY() + 40, san.getZ() + 0.5);
			ket(quai(w, o, 0), p);
			kiem("tuong_quan: ban xa hon 16 khoi: diem thuong", bang(diem(p, LoaiLinh.TUONG_QUAN), 5), diem(p, LoaiLinh.TUONG_QUAN));
			q.teleportTo(san.getX() + 3.5, san.getY() + 1, san.getZ() + 0.5);
			boQuai();
			ViecRuot.quenNguoi(q.getUUID());
			Hon.quen(q.getUUID());
			xoaHoSo(q);
			TreoMay.ep(q.getUUID(), null);
			lenhMc(s, "player " + TEN_BAN + " kill");
		});
		doi("ban thoat", 200, () -> ban.get() == null);
	}

	/** Pharaoh ở Nether, Hư Không ở The End: hạ quái ở Overworld ra 5, ở đúng chiều ra 15. */
	private static void chieuKhac(MinecraftServer s, ServerLevel w, BlockPos san, Supplier<ServerPlayer> ai, String chieu, ServerLevel noi, BlockPos o, LoaiLinh l) {
		lam(() -> {
			ServerPlayer p = ai.get();
			moi(p);
			p.teleportTo(san.getX() + 0.5, san.getY() + 1, san.getZ() + 0.5);
			cam(p, EquipmentSlot.MAINHAND, l);
			ket(quai(w, san.offset(0, 1, 2), 0), p);
			kiem(l.ma + ": sai dieu kien chi ra diem thuong (ha quai o Overworld)", bang(diem(p, l), 5), diem(p, l));
			boQuai();
			be(noi, o, 3);
			sangChieu(s, chieu, o);
		});
		doi("sang " + chieu, 100, () -> ai.get().level() == noi);
		nghi(20);
		lam(() -> {
			ServerPlayer p = ai.get();
			xoaDiem(p);
			Mob m = quai(noi, o.offset(0, 1, 2), 0);
			ket(m, p);
			kiem(l.ma + ": dung viec ra dung diem (" + chieu + ")", !m.isAlive() && bang(diem(p, l), 15), diem(p, l));
			boQuai();
			sangChieu(s, "minecraft:overworld", san);
		});
		doi("ve overworld tu " + chieu, 100, () -> ai.get().level() == w);
		nghi(20);
	}
}
