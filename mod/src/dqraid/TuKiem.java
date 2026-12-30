package dqraid;

import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.arguments.IntegerArgument;
import java.nio.file.Files;
import dqboss.RaidApi;
import dqchung.CongTac;
import dqchung.Guc;
import dqchung.LenhChoi;
import dqchung.SuKien;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Bộ tự kiểm, chỉ có trên server thử (tools/thu.sh): lệnh console dqraid-tukiem, kết quả ở log, dòng [Thu]. */
final class TuKiem {
	private static final boolean BAT = "local-test-token-000000".equals(System.getenv("BRIDGE_TOKEN"));
	private static final BlockPos GIUA = new BlockPos(168, 200, -72);
	private static final int NUA = 64;
	private static final Deque<Buoc> viec = new ArrayDeque<>();
	/** Vật đứng yên trong nhà mẫu -> chỗ thấy lần trước. */
	private static final java.util.Map<Entity, Vec3> choCu = new java.util.HashMap<>();
	private static int soLanDoi;
	private static int dem;
	private static int dat;
	private static int hong;
	/** Những gì hàm nghe sự kiện và hàm gửi Discord thử đã nhận. */
	private static final List<String> doiTrangThai = new ArrayList<>();
	private static final List<Set<UUID>> thangNghe = new ArrayList<>();
	private static final List<String> discord = new ArrayList<>();
	private static final List<UUID> truocKhiToi = new ArrayList<>();

	interface Buoc {
		boolean tick(int t) throws Exception;
	}

	interface Viec {
		void chay() throws Exception;
	}

	/** Người giả: ăn đòn thật nhưng không bao giờ chết. */
	static final class Nguoi extends FakePlayer {
		int trung;
		/** Máu mất ở đòn gần nhất. */
		float mat;
		final List<Component> tin = new ArrayList<>();

		Nguoi(ServerLevel w, String ten) {
			super(w, new GameProfile(UUID.randomUUID(), ten));
		}

		@Override
		public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
			return false;
		}

		@Override
		public boolean hurtServer(ServerLevel w, DamageSource s, float st) {
			damageCooldownTime = 0;
			setHealth(getMaxHealth());
			boolean gucSan = Guc.dangGuc(this);
			boolean k = super.hurtServer(w, s, st);
			if (!gucSan) Guc.ep(this, false); // đòn đủ chết làm người giả gục, các ca sau thành thiếu người
			mat = getMaxHealth() - getHealth();
			if (mat > 0) trung++;
			setHealth(getMaxHealth());
			return k;
		}

		@Override
		public void die(DamageSource s) {
			// không chết thật
		}

		@Override
		public void sendSystemMessage(Component c, boolean tren) {
			tin.add(c);
		}

		/** Các lệnh bấm được trong những tin đã nhận từ lần xoá trước. */
		List<String> nut() {
			return tin.stream().flatMap(c -> c.getSiblings().stream()).map(c -> c.getStyle().getClickEvent())
				.filter(e -> e instanceof net.minecraft.network.chat.ClickEvent.RunCommand).map(e -> ((net.minecraft.network.chat.ClickEvent.RunCommand) e).command()).toList();
		}
	}

	private final ServerLevel w;
	private final List<Nguoi> nguoi = new ArrayList<>();
	private final List<Entity> vatNha = new ArrayList<>();
	private BlockState[] anh;
	private double msptMax;
	private int soLoai;
	private final List<Creeper> no = new ArrayList<>();

	private TuKiem(ServerLevel w) {
		this.w = w;
	}

	static void lenh(CommandDispatcher<CommandSourceStack> d) {
		if (!BAT) return;
		lenhDo(d);
		// không tham số: cả bộ; "pha", "chuong", "guc", "moi" hoặc "dautruong": chỉ nhóm đó, để chẩn đoán nhanh
		d.register(Commands.literal("dqraid-tukiem").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_OWNERS)).executes(c -> chayBo(c.getSource(), ""))
			.then(Commands.argument("nhom", net.minecraft.commands.arguments.StringArgument.word()).executes(c -> chayBo(c.getSource(), net.minecraft.commands.arguments.StringArgument.getString(c, "nhom")))));
		net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AFTER_DEATH.register((e, nguon) -> {
			if (e.entityTags().contains("thu.nha")) DqRaid.LOG.warn("[Thu] vat trong nha chet: {} do {} boi {}", e.getType().toShortString(), nguon.getMsgId(), nguon.getEntity() == null ? "?" : nguon.getEntity().getType().toShortString() + " " + nguon.getEntity().entityTags());
		});
		net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AFTER_DAMAGE.register((e, nguon, goc, nhan, chan) -> {
			if (e.entityTags().contains("thu.nha")) DqRaid.LOG.warn("[Thu] vat trong nha dau: {} {} do {} boi {} tai {}", e.getType().toShortString(), nhan, nguon.getMsgId(), nguon.getEntity() == null ? "?" : nguon.getEntity().getType().toShortString() + " " + nguon.getEntity().entityTags(), e.blockPosition().toShortString());
		});
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents.ENTITY_UNLOAD.register((e, w) -> {
			if (e.entityTags().contains("thu.nha") && e.getRemovalReason() != null && e.getRemovalReason().shouldDestroy() && !viec.isEmpty())
				DqRaid.LOG.warn("[Thu] vat trong nha mat: {} {} tai {}", e.getType().toShortString(), e.getRemovalReason(), e.blockPosition().toShortString(), new Throwable("cho goi"));
		});
		SuKien.ngheRaidDoiTrangThai((cu, moi) -> doiTrangThai.add(cu + ">" + moi));
		SuKien.ngheRaidThang(thangNghe::add);
		dqraid.RaidApi.ngheTruocKhiToiCanCu(p -> truocKhiToi.add(p.getUUID()));
		ServerTickEvents.END_SERVER_TICK.register(s -> {
			if (!viec.isEmpty()) theoDoiNha();
			for (int i = 0; i < 40; i++) {
				Buoc x = viec.peek();
				if (x == null) return;
				boolean xong = true;
				try {
					xong = x.tick(dem++);
				} catch (Throwable e) {
					hong++;
					DqRaid.LOG.error("[Thu] HONG: nem loi", e);
				}
				if (!xong) return;
				viec.poll();
				dem = 0;
			}
		});
	}

	/** Lỗi sập server 24/12: quái mutant của raid bị hai con vật khác đánh, goal trả đòn đo khoảng cách tới mục tiêu rỗng. */
	private void traDon() {
		for (String id : List.of("mutant_creeper", "mutant_skeleton", "mutant_enderman", "mutant_zombie", "spider_pig")) {
			var loai = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getOptional(net.minecraft.resources.Identifier.parse("mutantmonsters:" + id)).orElse(null);
			if (loai == null || !(loai.create(w, EntitySpawnReason.COMMAND) instanceof net.minecraft.world.entity.PathfinderMob m)) {
				kiem("co loai " + id, false, "khong tao duoc");
				continue;
			}
			m.setPos(GIUA.getX(), GIUA.getY() + 1, GIUA.getZ());
			m.addTag(Chan.THE);
			var bo1 = net.minecraft.world.entity.EntityTypes.COW.create(w, EntitySpawnReason.COMMAND);
			var bo2 = net.minecraft.world.entity.EntityTypes.COW.create(w, EntitySpawnReason.COMMAND);
			bo1.setPos(m.position().add(3, 0, 0));
			bo2.setPos(m.position().add(1, 0, 0));
			String loi = "";
			int thay = 0;
			boolean bo = false;
			try {
				var o = Mob.class.getDeclaredField("targetSelector");
				o.setAccessible(true);
				for (var g : ((net.minecraft.world.entity.ai.goal.GoalSelector) o.get(m)).getAvailableGoals()) {
					if (!g.getGoal().getClass().getSimpleName().equals("HurtByNearestTargetGoal")) continue;
					thay++;
					m.tickCount = 100;
					m.setLastHurtByMob(bo1);
					bo = g.getGoal().canUse();
					g.getGoal().start();
					bo &= m.getTarget() == null; // rào của raid không cho nhắm con bò
					m.setTarget(nguoi.get(0));
					m.tickCount = 140;
					m.setLastHurtByMob(bo2);
					g.getGoal().canContinueToUse();
				}
			} catch (ReflectiveOperationException | RuntimeException e) {
				loi = e.toString();
			}
			kiem(id + " cua raid bi hai con khac danh thi khong nem loi", thay == 1 && bo && loi.isEmpty(), thay + " goal, dung canh " + bo + " " + loi);
		}
	}

	private static int chayBo(CommandSourceStack nguon, String nhom) {
		if (nguon.getEntity() != null || !viec.isEmpty() || !List.of("", "pha", "chuong", "guc", "moi", "dautruong").contains(nhom)) return 0;
		dat = 0;
		hong = 0;
		new TuKiem(nguon.getServer().overworld()).hen(nhom);
		nguon.sendSuccess(() -> Component.literal("da hen, xem log [Thu]"), false);
		return 1;
	}

	/** Dân làng (không AI), giá treo, khung, thuyền không được tự dời chỗ: ghi lại tick dời và quái đang ở gần. */
	private static void theoDoiNha() {
		for (var it = choCu.entrySet().iterator(); it.hasNext();) {
			var x = it.next();
			Entity e = x.getKey();
			Vec3 cu = x.getValue(), moi = e.position();
			if (e.isRemoved() || cu.distanceTo(moi) < 0.5) continue;
			x.setValue(moi);
			if (++soLanDoi > 40) continue;
			List<String> gan = e.level().getEntitiesOfClass(Mob.class, e.getBoundingBox().inflate(12), m -> Chan.cam(m)).stream()
				.map(m -> m.getType().toShortString() + "@" + Math.round(m.distanceTo(e))).limit(12).toList();
			DqRaid.LOG.warn("[Thu] vat trong nha doi cho: {} {} -> {} (tick {}, cuoi {}, quai gan {})", e.getType().toShortString(), cu, moi, e.level().getServer().getTickCount(), e.getVehicle() == null ? "khong cuoi" : e.getVehicle().getType().toShortString(), gan);
		}
	}

	// ---------- Khung ----------
	private static void kiem(String ten, boolean ok, Object thay) {
		if (ok) dat++;
		else hong++;
		DqRaid.LOG.info("[Thu] {} {} ({})", ok ? "DAT " : "HONG", ten, thay);
	}

	private void lam(Viec v) {
		viec.add(i -> {
			v.chay();
			return true;
		});
	}

	private void cho(int n) {
		viec.add(i -> i >= n);
	}

	private void doi(String ten, int toiDa, BooleanSupplier x) {
		viec.add(i -> {
			if (x.getAsBoolean()) return true;
			if (i < toiDa) return false;
			kiem(ten, false, "qua " + toiDa + " tick");
			return true;
		});
	}

	private void lenhMc(String s) {
		w.getServer().getCommands().performPrefixedCommand(w.getServer().createCommandSourceStack().withSuppressedOutput(), s);
	}

	private Raid.Phien p() {
		return Raid.so.phien;
	}

	private boolean daTha() {
		return p() != null && p().gd.equals("DANH") && p().choDot == 0 && p().hang.isEmpty() && (p().trum == null || !p().trum.canGoi);
	}

	private void giet(Mob m) {
		m.damageCooldownTime = 0;
		var st = nguoi.getFirst().getAttribute(Attributes.ATTACK_DAMAGE); // MCEndgame lấy sức đánh từ chỉ số người đánh
		st.setBaseValue(2000);
		m.setHealth(Math.min(m.getHealth(), 1));
		m.removeAllEffects();
		m.hurtServer(w, w.damageSources().playerAttack(nguoi.getFirst()), 2000);
		st.setBaseValue(1);
	}

	private static int soTheRaid() {
		return dqchung.SuatTai.soDangGiu(dqchung.SuatTai.Loai.RAID);
	}

	private int soRaid() {
		int n = 0;
		for (Entity e : w.getAllEntities()) if (!e.isRemoved() && Chan.cuaRaid(e) && !(e instanceof LivingEntity l && l.isDeadOrDying())) n++;
		return n;
	}

	private int soVat(Nguoi n, net.minecraft.world.item.Item i) {
		int c = 0;
		for (int k = 0; k < n.getInventory().getContainerSize(); k++) if (n.getInventory().getItem(k).is(i)) c += n.getInventory().getItem(k).getCount();
		return c;
	}

	private void dungIm(Nguoi n, double x, double z) {
		n.setPos(Vec3.atBottomCenterOf(GIUA).add(x, 0, z));
	}

	private void batDau() {
		Raid.xoa();
		String loi = Raid.batDauTay(w.getServer());
		if (loi != null) throw new IllegalStateException(loi);
	}

	// ---------- Sân và nhà mẫu ----------
	private void dungSan() {
		int cr = (NUA >> 4) + 1;
		for (int x = -cr; x <= cr; x++) for (int z = -cr; z <= cr; z++) w.setChunkForced((GIUA.getX() >> 4) + x, (GIUA.getZ() >> 4) + z, true);
		lenhMc("time set midnight");
		lenhMc("weather clear");
		lenhMc("difficulty hard");
		lenhMc("gamerule random_tick_speed 0");
		lenhMc("gamerule spawn_mobs false");
		for (int x = -NUA; x <= NUA; x++) for (int z = -NUA; z <= NUA; z++) {
			dat(x, -1, z, Blocks.STONE.defaultBlockState());
			for (int y = 0; y < 16; y++) if (!w.getBlockState(GIUA.offset(x, y, z)).isAir()) dat(x, y, z, Blocks.AIR.defaultBlockState());
		}
		// nhà 11x11: tường gỗ, cửa gỗ, kính, TNT
		for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) {
			boolean tuong = Math.abs(x) == 5 || Math.abs(z) == 5;
			for (int y = 0; y < 3; y++) if (tuong) dat(x, y, z, y == 1 && (x + z) % 2 == 0 ? Blocks.GLASS.defaultBlockState() : Blocks.OAK_PLANKS.defaultBlockState());
		}
		lenhMc("setblock " + (GIUA.getX()) + " " + GIUA.getY() + " " + (GIUA.getZ() + 5) + " oak_door[half=lower]");
		lenhMc("setblock " + (GIUA.getX()) + " " + (GIUA.getY() + 1) + " " + (GIUA.getZ() + 5) + " oak_door[half=upper]");
		for (int x = -4; x <= 4; x += 2) dat(x, 0, -4, Blocks.TNT.defaultBlockState());
		// ruộng có nước, rào nhốt bò
		for (int x = 8; x <= 12; x++) for (int z = -3; z <= 3; z++) {
			if (z == 0) dat(x, -1, z, Blocks.WATER.defaultBlockState());
			else {
				dat(x, -1, z, Blocks.FARMLAND.defaultBlockState());
				dat(x, 0, z, Blocks.WHEAT.defaultBlockState());
			}
		}
		for (int x = -13; x <= -8; x++) for (int z = -3; z <= 3; z++) if (x == -13 || x == -8 || Math.abs(z) == 3) dat(x, 0, z, Blocks.OAK_FENCE.defaultBlockState());
		int gx = GIUA.getX(), gy = GIUA.getY(), gz = GIUA.getZ();
		lenhMc("summon villager " + (gx - 2) + " " + gy + " " + (gz - 2) + " {Tags:[\"thu.nha\"],PersistenceRequired:1b,NoAI:1b}");
		lenhMc("summon villager " + (gx + 2) + " " + gy + " " + (gz + 2) + " {Tags:[\"thu.nha\"],PersistenceRequired:1b,NoAI:1b}");
		lenhMc("summon cow " + (gx - 10) + " " + gy + " " + gz + " {Tags:[\"thu.nha\"],PersistenceRequired:1b}");
		lenhMc("summon cow " + (gx - 11) + " " + gy + " " + (gz + 1) + " {Tags:[\"thu.nha\"],PersistenceRequired:1b}");
		lenhMc("summon armor_stand " + (gx + 3) + " " + gy + " " + (gz - 2) + " {Tags:[\"thu.nha\"]}");
		lenhMc("summon item_frame " + gx + " " + (gy + 1) + " " + (gz - 4) + " {Tags:[\"thu.nha\"],Facing:3b,Item:{id:\"minecraft:diamond\",count:1}}");
		lenhMc("summon oak_boat " + (gx + 7) + " " + gy + " " + (gz + 6) + " {Tags:[\"thu.nha\"]}");
		for (int i = 0; i < 4; i++) {
			Nguoi n = new Nguoi(w, "Thu" + i);
			nguoi.add(n);
		}
		dungIm(nguoi.get(0), 0, 0);
		dungIm(nguoi.get(1), 6, 6);
		dungIm(nguoi.get(2), -7, -7);
		dungIm(nguoi.get(3), 7, -7);
	}

	private void dat(int x, int y, int z, BlockState s) {
		w.setBlock(GIUA.offset(x, y, z), s, 2 | 16);
	}

	private void vao(int n) {
		for (int i = 0; i < nguoi.size(); i++) {
			w.players().remove(nguoi.get(i));
			if (i < n) w.players().add(nguoi.get(i));
		}
		Raid.nguoiThu = new ArrayList<>(nguoi.subList(0, n));
	}

	private BlockState[] chup() {
		List<BlockState> ds = new ArrayList<>();
		for (int x = -NUA; x <= NUA; x++) for (int z = -NUA; z <= NUA; z++) for (int y = -1; y < 10; y++) ds.add(w.getBlockState(GIUA.offset(x, y, z)));
		return ds.toArray(BlockState[]::new);
	}

	private String khacKhoi() {
		BlockState[] m = chup();
		int n = 0;
		StringBuilder s = new StringBuilder();
		for (int i = 0; i < m.length; i++) if (m[i] != anh[i] && ++n <= 5) s.append(' ').append(anh[i]).append(" -> ").append(m[i]).append(';');
		return n == 0 ? "" : n + " khoi:" + s;
	}

	/** Chỗ của từng vật trong nhà, tính từ giữa sân. */
	private String choVat() {
		List<String> ds = new ArrayList<>();
		for (Entity e : w.getAllEntities()) if (e.entityTags().contains("thu.nha") && !e.isRemoved())
			ds.add(e.getType().toShortString() + " " + e.blockPosition().subtract(GIUA).toShortString());
		ds.sort(null);
		return ds.toString();
	}

	private String vat() {
		int n = 0;
		double mau = 0;
		for (Entity e : w.getAllEntities()) if (e.entityTags().contains("thu.nha") && !e.isRemoved()) {
			n++;
			if (e instanceof LivingEntity l) mau += l.getHealth();
		}
		return n + " vat, tong mau " + Math.round(mau) + " " + w.getEntitiesOfClass(Entity.class, new AABB(GIUA).inflate(NUA), e -> e.entityTags().contains("thu.nha")).stream().map(e -> e.getType().toShortString()).sorted().toList();
	}

	// ---------- Các ca ----------
	private void hen(String nhom) {
		var s = w.getServer();
		java.nio.file.Path tepCu = Raid.tep;
		Raid.So soCu = Raid.so;
		boolean[] tac = new boolean[2];
		lam(() -> {
			choCu.clear();
			soLanDoi = 0;
			tac[0] = CongTac.bat("g3");
			tac[1] = CongTac.bat("g3.danhtiep");
			CongTac.dat("g3", false); // các ca cũ là hành vi trước khi có chuông
			Raid.thuTuCu = true; // các ca cũ dựng trận theo đúng loài của từng đợt
			Raid.tep = tepCu.resolveSibling("raid-tukiem.json");
			Raid.so = new Raid.So();
			Raid.ngayEp = 1; // ngày thật của thế giới thử có thể đã tới ngày raid
			dungSan();
			CauHinh.vung = List.of(new CauHinh.Vung("minecraft:overworld", GIUA.getX() - 14, GIUA.getZ() - 8, GIUA.getX() + 14, GIUA.getZ() + 8));
			vao(3);
		});
		cho(100);
		lam(() -> {
			for (Entity e : w.getAllEntities()) if (e.entityTags().contains("thu.nha") && !(e instanceof net.minecraft.world.entity.animal.cow.Cow)) choCu.put(e, e.position());
		});
		if (nhom.isEmpty()) {
			lichVaDot();
			bossHetGio();
			hetHan();
			xoaVaNoiLai();
		}
		if (nhom.isEmpty() || nhom.equals("pha")) phaNha();
		if (nhom.isEmpty() || nhom.equals("chuong")) {
			chuongSang();
			rungVaDemLui();
			tranChuong();
			chuKyTang();
		}
		if (nhom.isEmpty()) {
			danhTiep();
			quaChuaLuu();
			quaCuongHoa();
			soHong();
			theHuongDan();
			bossSang();
		}
		if (nhom.isEmpty() || nhom.equals("guc")) guc();
		if (nhom.isEmpty() || nhom.equals("moi")) {
			moi();
			tranhLap();
		}
		if (nhom.isEmpty() || nhom.equals("dautruong")) dauTruong();
		lam(() -> {
			choCu.clear();
			CongTac.dat("g3", tac[0]);
			CongTac.dat("g3.danhtiep", tac[1]);
			Chuong.guiTin = dqchung.Discord::gui;
			Raid.homNayEp = -1;
			Raid.xoa();
			Raid.nguoiThu = null;
			Raid.ngayEp = -1;
			Raid.thuTuCu = false;
			for (Nguoi n : nguoi) w.players().remove(n);
			for (Entity e : w.getEntitiesOfClass(Entity.class, new AABB(GIUA).inflate(NUA + 20), e -> !(e instanceof ServerPlayer))) e.discard();
			int cr = (NUA >> 4) + 1;
			for (int x = -cr; x <= cr; x++) for (int z = -cr; z <= cr; z++) w.setChunkForced((GIUA.getX() >> 4) + x, (GIUA.getZ() >> 4) + z, false);
			Raid.tep = tepCu;
			Raid.so = soCu;
			CauHinh.doc();
			lenhMc("difficulty normal");
			lenhMc("gamerule random_tick_speed 3");
			lenhMc("gamerule spawn_mobs true");
			DqRaid.LOG.info("[Thu] TONG: {} dat, {} hong", dat, hong);
		});
	}

	// ---------- Đấu trường (g3.dautruong) ----------
	/** Bãi đất trống để dựng thử, xa nhà mẫu. */
	private static final BlockPos BAI = GIUA.offset(0, 0, 200);
	private static final int BAI_NUA = 48;

	private java.util.Map<Long, BlockState> chupBai() {
		java.util.Map<Long, BlockState> m = new java.util.HashMap<>();
		for (int x = -BAI_NUA; x <= BAI_NUA; x++) for (int z = -BAI_NUA; z <= BAI_NUA; z++) for (int y = -32; y <= 46; y++) {
			BlockState s = w.getBlockState(BAI.offset(x, y, z));
			if (!s.isAir()) m.put(BAI.offset(x, y, z).asLong(), s);
		}
		return m;
	}

	private int trongKho(net.minecraft.world.item.Item i) {
		int n = 0;
		for (int[] o : DauTruong.cho.ruong) if (w.getBlockEntity(new BlockPos(o[0], o[1], o[2])) instanceof net.minecraft.world.Container r)
			for (int k = 0; k < r.getContainerSize(); k++) if (r.getItem(k).is(i)) n += r.getItem(k).getCount();
		return n;
	}

	private void datKho(ItemStack m) {
		for (int[] o : DauTruong.cho.ruong) if (w.getBlockEntity(new BlockPos(o[0], o[1], o[2])) instanceof net.minecraft.world.Container r)
			for (int k = 0; k < r.getContainerSize(); k++) r.setItem(k, m.copy());
	}

	/** Đưa ba người giả về chỗ đứng quen ở nhà mẫu, trả về ba chỗ ấy. */
	private Vec3[] choNha() {
		dungIm(nguoi.get(0), 4.25, 7.5);
		dungIm(nguoi.get(1), 7.75, 7);
		dungIm(nguoi.get(2), -7, -7);
		for (Nguoi n : nguoi) n.setYRot(37);
		return new Vec3[] {nguoi.get(0).position(), nguoi.get(1).position(), nguoi.get(2).position()};
	}

	private boolean trongDau(int i) {
		return DauTruong.trongVung(nguoi.get(i));
	}

	private static boolean coDau(XayDau.Soat k, String ten, @org.jspecify.annotations.Nullable BlockPos o) {
		return k.dau().stream().anyMatch(d -> d.contains(ten) && (o == null || d.contains(o.toShortString())));
	}

	private long maRuong(int[] o) {
		return w.getBlockEntity(new BlockPos(o[0], o[1], o[2])).components().getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.EMPTY).copyTag().getLongOr("dqraid_lan", 0);
	}

	/** Dữ liệu chunk đọc thẳng từ tệp vùng trên đĩa, không qua bộ đệm ghi của game. Chép tệp ra rồi mới mở để không đụng tệp game đang giữ. */
	private net.minecraft.nbt.CompoundTag tepVung(BlockPos o) {
		var c = net.minecraft.world.level.ChunkPos.containing(o);
		String ten = "r." + (c.x() >> 5) + "." + (c.z() >> 5) + ".mca";
		try {
			var goc = w.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT);
			var tam = Files.createTempDirectory("thu-vung");
			var chep = tam.resolve(ten);
			Files.copy(net.minecraft.world.level.dimension.DimensionType.getStorageFolder(w.dimension(), goc).resolve("region").resolve(ten), chep);
			try (var f = new net.minecraft.world.level.chunk.storage.RegionFile(new net.minecraft.world.level.chunk.storage.RegionStorageInfo("thu", w.dimension(), "chunk"), chep, tam, false); var vao = f.getChunkDataInputStream(c)) {
				return vao == null ? new net.minecraft.nbt.CompoundTag() : net.minecraft.nbt.NbtIo.read(vao);
			} finally {
				Files.deleteIfExists(chep);
				Files.deleteIfExists(tam);
			}
		} catch (java.io.IOException e) {
			DqRaid.LOG.error("[Thu] khong doc duoc tep vung {}", ten, e);
			return new net.minecraft.nbt.CompoundTag();
		}
	}

	private List<net.minecraft.core.component.DataComponentMap> temRuong() {
		return DauTruong.cho.ruong.stream().map(o -> w.getBlockEntity(new BlockPos(o[0], o[1], o[2])).components()).toList();
	}

	private void traTem(List<net.minecraft.core.component.DataComponentMap> cu) {
		for (int i = 0; i < cu.size(); i++) {
			int[] o = DauTruong.cho.ruong.get(i);
			w.getBlockEntity(new BlockPos(o[0], o[1], o[2])).setComponents(cu.get(i));
		}
	}

	/** Sổ đọc không được, sổ sửa tay sai chỗ, thiếu bản chép đất đá, có khối lạ trong nền: bật lại thì không đổi khối nào và để nguyên tệp. Bãi đang trống, chưa có đấu trường. */
	private void soDauHong() {
		var s = w.getServer();
		// bậc cổng đúng của lần dựng vừa gỡ (cổng đông cao hơn một bậc vì tấm ván sát mép): sổ chỉ sai đúng chỗ mỗi ca nói
		String dung = "{\"chieu\":\"minecraft:overworld\",\"x\":" + BAI.getX() + ",\"y\":" + (BAI.getY() - 4) + ",\"z\":" + BAI.getZ() + ",\"bac\":[3,4,3,3]}";
		String[][] ca = {{"ten the gioi sai ky tu", dung.replace("minecraft:overworld", "Khong Co!")}, {"the gioi khong co", dung.replace("minecraft:overworld", "minecraft:khong_co")}, {"sai do cao", dung.replace("\"y\":" + (BAI.getY() - 4), "\"y\":" + (BAI.getY() - 1))},
			{"so ghi xong ma cho do trong khong", dung.replace("}", ",\"xong\":true}")}, {"tep rac", "{{{"}, {"thieu truong", "{\"bac\":null}"}, {"sai toa do", dung.replace("\"x\":" + BAI.getX(), "\"x\":" + (BAI.getX() + 90))}, {"thieu ban chep dat da", dung}, {"co khoi la trong nen", dung}};
		java.util.List<java.util.Map<Long, BlockState>> truoc = new ArrayList<>();
		byte[][] banChep = new byte[1][];
		BlockPos la = BAI.offset(2, 0, 2);
		for (String[] c : ca) {
			boolean coLa = c[0].equals("co khoi la trong nen");
			lam(() -> {
				var goc = DauTruong.tep.resolveSibling("dautruong-tukiem-goc.bin.gz");
				if (coLa) w.setBlock(la, Blocks.OAK_PLANKS.defaultBlockState(), 2 | 16);
				truoc.clear();
				truoc.add(chupBai());
				try {
					if (banChep[0] == null) banChep[0] = Files.readAllBytes(goc);
					if (c[0].startsWith("thieu ban chep")) Files.delete(goc);
					else Files.write(goc, banChep[0]);
					Files.writeString(DauTruong.tep, c[1]);
				} catch (java.io.IOException e) {
					kiem("dau truong: soan so hong", false, e);
				}
				DauTruong.docSo(s, DauTruong.tep);
			});
			doi("dau truong: " + c[0] + " thi bat lai khong dung tiep", 400, () -> DauTruong.hong);
			lam(() -> {
				DauTruong.luu(); // không được đè lên sổ hỏng
				String con;
				boolean giu;
				try {
					con = Files.readString(DauTruong.tep);
					giu = !c[0].equals("tep rac") || Files.readString(DauTruong.tep.resolveSibling("dautruong-tukiem.json.hong")).equals(c[1]);
				} catch (java.io.IOException e) {
					con = e.toString();
					giu = false;
				}
				kiem("dau truong: " + c[0] + ": khong doi khoi nao, giu nguyen tep, khong nhan dung cai moi", DauTruong.cho == null && chupBai().equals(truoc.getFirst()) && con.equals(c[1]) && giu
					&& XayDau.dung(w, BAI.getX(), BAI.getZ(), List.of()) != null && DauTruong.cho == null, con + " " + giu);
				if (coLa) w.setBlock(la, Blocks.AIR.defaultBlockState(), 2 | 16);
			});
		}
		lam(() -> {
			try {
				Files.writeString(DauTruong.tep, "null");
			} catch (java.io.IOException e) {
				kiem("dau truong: soan so da go", false, e);
			}
			DauTruong.docSo(s, DauTruong.tep);
			kiem("dau truong: so ghi da go thi khong phai so hong", !DauTruong.hong && DauTruong.cho == null, "");
			XayDau.TimCho.quen();
			XayDau.TimCho.lap(BAI);
		});
	}

	private void dauTruong() {
		var s = w.getServer();
		java.nio.file.Path[] tepCu = new java.nio.file.Path[1];
		DauTruong.Cho[] choCuDau = new DauTruong.Cho[1];
		java.util.List<java.util.Map<Long, BlockState>> anhBai = new ArrayList<>();
		Vec3[][] nha = new Vec3[1][];
		String[] sanCu = new String[1];
		BlockPos[] hang = new BlockPos[1];
		BlockState[] nenHang = new BlockState[1];
		int[] so = new int[4];
		boolean[] congTac = new boolean[1];
		List<List<CauHinh.Vung>> vungCu = new ArrayList<>();
		lam(() -> {
			Raid.xoa();
			tepCu[0] = DauTruong.tep;
			choCuDau[0] = DauTruong.cho;
			congTac[0] = CongTac.bat("g3.dautruong");
			CongTac.dat("g3", true);
			DauTruong.tep = tepCu[0].resolveSibling("dautruong-tukiem.json");
			DauTruong.cho = null;
			XayDau.mo(s);
			Raid.thuTuCu = true;
			Raid.homNayEp = 500;
			Raid.so = new Raid.So();
			Raid.so.ngayXong = 500;
			vao(3);
			// thuyền của nhà mẫu đậu sát chỗ đứng quen của người thứ hai, bị nổ hất lệch là chiếm chỗ ấy và người về phải đứng tránh sang bên
			w.getEntitiesOfClass(net.minecraft.world.entity.vehicle.VehicleEntity.class, new AABB(GIUA).inflate(NUA)).forEach(Entity::discard);
			dat(2, 0, 0, Blocks.BELL.defaultBlockState());
			dqraid.RaidApi.datChuong(w, chuong());
			int cr = (BAI_NUA >> 4) + 1;
			for (int x = -cr; x <= cr; x++) for (int z = -cr; z <= cr; z++) w.setChunkForced((BAI.getX() >> 4) + x, (BAI.getZ() >> 4) + z, true);
			for (int x = -BAI_NUA; x <= BAI_NUA; x++) for (int z = -BAI_NUA; z <= BAI_NUA; z++) for (int y = -32; y <= 46; y++) {
				BlockState k = y < -14 || y >= 0 || y >= -8 && y <= -6 && x >= 28 && x <= 32 && z >= 5 && z <= 8 ? Blocks.AIR.defaultBlockState() : y == -1 ? Blocks.GRASS_BLOCK.defaultBlockState() : Blocks.DIRT.defaultBlockState();
				if (w.getBlockState(BAI.offset(x, y, z)) != k) w.setBlock(BAI.offset(x, y, z), k, 2 | 16);
			}
			for (int i = 0; i < 5; i++) w.setBlock(BAI.offset(i * 5 - 10, 0, 7), Blocks.TORCH.defaultBlockState(), 2 | 16);
			for (int y = 0; y < 5; y++) w.setBlock(BAI.offset(-12, y, -12), Blocks.OAK_LOG.defaultBlockState(), 2 | 16);
			w.setBlock(BAI.offset(BanVe.R + 1, 0, 0), Blocks.OAK_PLANKS.defaultBlockState(), 2 | 16); // sát ngay ngoài mép: phải còn nguyên
		});
		cho(20);
		lam(() -> {
			// chỗ có nhà thì từ chối, không đổi khối nào
			XayDau.Soat k = XayDau.soat(w, GIUA.getX(), GIUA.getZ());
			kiem("dau truong: co nha trong nen thi vuong", k.vuong().stream().anyMatch(v -> v.startsWith("minecraft:")), k.vuong().size() + " cho vuong");
			String loi = XayDau.dung(w, GIUA.getX(), GIUA.getZ(), k.du());
			kiem("dau truong: vuong thi khong dung", loi != null && DauTruong.cho == null && XayDau.tienDo() < 0, loi == null ? "da dung" : loi.substring(0, Math.min(80, loi.length())));
			kiem("dau truong: tu tim cho cung bo qua cho co nha", !XayDau.TimCho.xet(w, GIUA.getX(), GIUA.getZ()) && DauTruong.cho == null, "");
			w.setBlock(BAI.offset(3, 0, 3), Blocks.CHEST.defaultBlockState(), 2 | 16);
			kiem("dau truong: mot cai ruong cua nguoi choi cung lam vuong", !XayDau.soat(w, BAI.getX(), BAI.getZ()).vuong().isEmpty(), "");
			w.setBlock(BAI.offset(3, 0, 3), Blocks.AIR.defaultBlockState(), 2 | 16);
			k = XayDau.soat(w, BAI.getX(), BAI.getZ());
			kiem("dau truong: bai co cot go nguyen cay va duoc: khong co khoi che tac nen khong vuong, nhung phai neu dau nguoi kem toa do", k.vuong().isEmpty() && k.duoc() == 5 && k.y() == BAI.getY() - 4
				&& coDau(k, "đuốc", BAI.offset(-10, 0, 7)) && coDau(k, "khúc gỗ", BAI.offset(-12, 0, -12)), k.vuong() + " dau " + k.dau() + " y " + k.y());
			// khối tạm của trận khác bằng đá tự nhiên: nhìn khối thì không biết, phải hỏi mod đã khai
			BlockPos tam = BAI.offset(3, -1, 3);
			java.util.function.BiPredicate<ServerLevel, BlockPos> khai = (l, o) -> l == w && o.equals(tam);
			dqraid.RaidApi.khaiKhoiTam(khai);
			List<String> vuongTam = XayDau.soat(w, BAI.getX(), BAI.getZ()).vuong();
			XayDau.KHOI_TAM.remove(khai);
			kiem("dau truong: khoi tam cua mot tran trong nen thi vuong", vuongTam.equals(List.of("khối tạm của một trận ở " + tam.toShortString())), vuongTam);
			// cây còn lá mọc tự nhiên thì không phải dấu người; lá người đặt thì vẫn là
			BlockPos la = BAI.offset(-12, 5, -12);
			w.setBlock(la, Blocks.OAK_LEAVES.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true), 2 | 16);
			kiem("dau truong: cot go doi la nguoi dat van la dau nguoi", coDau(XayDau.soat(w, BAI.getX(), BAI.getZ()), "khúc gỗ", BAI.offset(-12, 0, -12)), "");
			w.setBlock(la, Blocks.OAK_LEAVES.defaultBlockState(), 2 | 16);
			k = XayDau.soat(w, BAI.getX(), BAI.getZ());
			kiem("dau truong: cay con la tu nhien thi khong bi coi la cot nha", k.dau().stream().noneMatch(d -> d.contains("khúc gỗ")), k.dau());
			w.setBlock(la, Blocks.AIR.defaultBlockState(), 2 | 16);
			// giếng hở dưới chân tường
			kiem("dau truong: hom nong duoi chan tuong thi lap, khong coi la gieng", k.dau().stream().noneMatch(d -> d.contains("giếng")), k.dau());
			for (int y = -13; y <= -1; y++) w.setBlock(BAI.offset(30, y, 0), Blocks.AIR.defaultBlockState(), 2 | 16);
			kiem("dau truong: gieng ho duoi chan tuong thi neu ra", coDau(XayDau.soat(w, BAI.getX(), BAI.getZ()), "1 hố hay giếng", new BlockPos(BAI.getX() + 30, BAI.getY() - 11, BAI.getZ())), XayDau.soat(w, BAI.getX(), BAI.getZ()).dau());
			for (int y = -13; y <= -1; y++) w.setBlock(BAI.offset(30, y, 0), (y == -1 ? Blocks.GRASS_BLOCK : Blocks.DIRT).defaultBlockState(), 2 | 16);
			// đất từng có người ở lâu: nhà toàn đất, đá không có đuốc cũng bắt được
			var ch = w.getChunk(BAI);
			long o = ch.getInhabitedTime();
			ch.setInhabitedTime(30000);
			k = XayDau.soat(w, BAI.getX(), BAI.getZ());
			kiem("dau truong: dat tung co nguoi o lau thi neu ra manh dat va so phut", coDau(k, "có người ở lâu", null) && coDau(k, "quanh " + ch.getPos().getMiddleBlockX() + " " + ch.getPos().getMiddleBlockZ() + " (25 phút)", null), k.dau());
			k = null;
			ch.setInhabitedTime(o);
			// đường lệnh: soát, đặt, xác nhận
			int bx = BAI.getX(), bz = BAI.getZ();
			String[] t = XayDau.lamLenh(w, bx, bz, "dat");
			kiem("dau truong: lenh dat ma chua soat thi khong dung", t[0] != null && DauTruong.cho == null, t[0]);
			t = XayDau.lamLenh(w, bx, bz, "soat");
			for (int i = 0; i < 12; i++) w.setBlock(BAI.offset(i, 0, 9), Blocks.TORCH.defaultBlockState(), 2 | 16);
			k = XayDau.soat(w, bx, bz);
			String cuoi = BAI.offset(11, 0, 9).toShortString();
			kiem("dau truong: nhieu dau thi tin gon, nhung danh sach du van co o cuoi", k.dau().stream().noneMatch(d -> d.contains(cuoi)) && k.du().stream().anyMatch(d -> d.contains(cuoi)), k.dau());
			for (int i = 0; i < 12; i++) w.setBlock(BAI.offset(i, 0, 9), Blocks.AIR.defaultBlockState(), 2 | 16);
			kiem("dau truong: lenh soat thay cot go, duoc thi khong bao dat duoc", t[0] != null && t[0].contains("CHƯA đặt được") && t[0].contains("xacnhan"), t[0]);
			t = XayDau.lamLenh(w, bx, bz, "dat");
			kiem("dau truong: co dau nguoi ma khong xac nhan thi khong dung", t[0] != null && DauTruong.cho == null, t[0]);
			w.setBlock(BAI.offset(6, 0, 6), Blocks.TORCH.defaultBlockState(), 2 | 16);
			t = XayDau.lamLenh(w, bx, bz, "xacnhan");
			kiem("dau truong: nen doi khac luc soat thi xac nhan cung khong dung", t[0] != null && DauTruong.cho == null, t[0]);
			w.setBlock(BAI.offset(6, 0, 6), Blocks.AIR.defaultBlockState(), 2 | 16);
			anhBai.add(chupBai());
			// công tắc bật sẵn: chỉ còn "chưa dựng xong" giữ raid ở nhà
			CongTac.dat("g3.dautruong", true);
			XayDau.lamLenh(w, bx, bz, "soat");
			t = XayDau.lamLenh(w, bx, bz, "xacnhan");
			kiem("dau truong: soat, xem, xac nhan thi bat dau dung", t[0] == null && DauTruong.cho != null && !DauTruong.cho.xong, t[0]);
			kiem("dau truong: dang dung thi khong nhan lenh dung nua", XayDau.dung(w, bx, bz, k.du()) != null, "");
			choNha();
			Raid.batDauTay(s);
			kiem("dau truong: cong tac bat ma chua dung xong thi raid van o nha", DauTruong.cho != null && !DauTruong.cho.xong && laGd("DANH") && !p().dauTruong && p().oNha, gd());
			Raid.xoa();
		});
		cho(5);
		lam(() -> {
			// như tắt server giữa chừng: quên việc đang làm, đọc lại sổ
			so[0] = XayDau.tienDo();
			// lúc ấy có người đào nền đặc dưới chân tường: ô không có trong bản chép, vẫn phải dựng tiếp và để ô ấy yên
			hang[0] = DauTruong.cho.o(31, BanVe.THAP - 1, 12); // xa chỗ khoét sẵn ở z 5 tới 8
			nenHang[0] = w.getBlockState(hang[0]);
			w.setBlock(hang[0], Blocks.AIR.defaultBlockState(), 2 | 16);
			XayDau.quen();
		});
		doi("dau truong: dung xong sau khi tat giua chung", 3000, () -> DauTruong.cho != null && DauTruong.cho.xong);
		cho(100); // đợi máy ánh sáng tính xong
		lam(() -> {
			kiem("dau truong: nen duoi chan tuong bi dao luc tat may thi van dung tiep, khong lap o ay", nenHang[0].isSolidRender() && w.getBlockState(hang[0]).isAir(), nenHang[0] + " -> " + w.getBlockState(hang[0]));
			w.setBlock(hang[0], nenHang[0], 2 | 16);
			DauTruong.Cho c = DauTruong.cho;
			BanVe v = new BanVe(c.bac);
			int sai = 0, phang = 0, san = 0;
			String vd = "";
			for (int y = BanVe.THAP; y <= BanVe.CAO; y++) for (int x = -BanVe.R - 2; x <= BanVe.R + 2; x++) for (int z = -BanVe.R - 2; z <= BanVe.R + 2; z++) {
				short k = v.lay(x, y, z);
				if (k == BanVe.GIU) continue;
				String ten = BuiltInRegistries.BLOCK.getKey(w.getBlockState(c.o(x, y, z)).getBlock()).toString();
				if (!v.bang.get(k).split("\\[")[0].equals(ten)) {
					sai++;
					vd = v.bang.get(k) + " -> " + ten + " o " + x + " " + y + " " + z;
				}
				if (y >= 0 && y <= 4 && BanVe.vong(x, z) <= BanVe.SAN) {
					san++;
					if (y == 0 ? !w.getBlockState(c.o(x, 0, z)).isCollisionShapeFullBlock(w, c.o(x, 0, z)) : !w.getBlockState(c.o(x, y, z)).isAir()) phang++;
				}
			}
			kiem("dau truong: dung dung ban ve (dang dung do " + so[0] + " % thi tat)", sai == 0, sai + " o sai " + vd);
			kiem("dau truong: san phang, trong, rong tu 2000 o", phang == 0 && san / 5 >= 2000, san / 5 + " o, " + phang + " o vuong");
			// không ô nào ngoài bản vẽ, móng và rương bị đổi
			var moi = chupBai();
			int la = 0;
			java.util.Set<Long> o = new java.util.HashSet<>(anhBai.getFirst().keySet());
			o.addAll(moi.keySet());
			for (long p : o) {
				if (java.util.Objects.equals(anhBai.getFirst().get(p), moi.get(p))) continue;
				BlockPos b = BlockPos.of(p);
				int x = b.getX() - c.x, y = b.getY() - c.y, z = b.getZ() - c.z;
				boolean mong = y < BanVe.THAP && BanVe.vong(x, z) > BanVe.SAN && BanVe.vong(x, z) <= BanVe.R;
				if (v.lay(x, y, z) == BanVe.GIU && !mong) la++;
			}
			kiem("dau truong: khong o nao ngoai ban ve bi doi", la == 0 && w.getBlockState(BAI.offset(BanVe.R + 1, 0, 0)).is(Blocks.OAK_PLANKS), la + " o la");
			// quái đêm không tự sinh: ô nào đứng được cũng có ánh sáng khối
			int toi = 0;
			String oToi = "";
			for (int x = -BanVe.R; x <= BanVe.R; x++) for (int z = -BanVe.R; z <= BanVe.R; z++) for (int y = 1; y <= 27; y++) {
				if (BanVe.vong(x, z) > 33) continue;
				BlockPos p = c.o(x, y, z);
				if (!w.getBlockState(p).isAir() || !w.getBlockState(p.above()).isAir() || !w.getBlockState(p.below()).isValidSpawn(w, p.below(), net.minecraft.world.entity.EntityTypes.ZOMBIE)) continue;
				if (w.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, p) == 0) {
					toi++;
					oToi = x + " " + y + " " + z;
				}
			}
			kiem("dau truong: khong co cho toi de quai la tu sinh", toi == 0, toi + " o toi, vd " + oToi);
			kiem("dau truong: bac cong cua bai thu dung nhu so soan trong soDauHong", java.util.Arrays.equals(c.bac, new int[] {3, 4, 3, 3}), java.util.Arrays.toString(c.bac));
			kiem("dau truong: bon ruong doi, tra lai du duoc", c.ruong.size() == 8 && c.ruong.stream().allMatch(r -> w.getBlockEntity(new BlockPos(r[0], r[1], r[2])) instanceof net.minecraft.world.Container) && trongKho(Items.TORCH) == 5, c.ruong.size() + " o, duoc " + trongKho(Items.TORCH));
			int[] r0 = c.ruong.getFirst();
			var t = dqduan.DuAnApi.thungGop();
			BlockPos neo = t != null ? t.o() : chuong();
			kiem("dau truong: ruong dat canh thung gop", neo.closerThan(new BlockPos(r0[0], r0[1], r0[2]), 16), "cach " + Math.round(Math.sqrt(neo.distSqr(new BlockPos(r0[0], r0[1], r0[2])))));
			long doi = c.ruong.stream().filter(r -> w.getBlockState(new BlockPos(r[0], r[1], r[2])).getValue(net.minecraft.world.level.block.ChestBlock.TYPE) != net.minecraft.world.level.block.state.properties.ChestType.SINGLE
				&& net.minecraft.world.level.block.ChestBlock.getContainer((net.minecraft.world.level.block.ChestBlock) Blocks.CHEST, w.getBlockState(new BlockPos(r[0], r[1], r[2])), w, new BlockPos(r[0], r[1], r[2]), false) instanceof net.minecraft.world.Container k && k.getContainerSize() == 54).count();
			kiem("dau truong: ruong nao cung la ruong lon 54 o, mo duoc", doi == 8, doi);
			// chống phá
			BlockPos giua = c.o(5, 0, 5), ru = new BlockPos(r0[0], r0[1], r0[2]);
			BlockState cu = w.getBlockState(giua);
			boolean dat = w.setBlock(giua, Blocks.AIR.defaultBlockState(), 3) || w.destroyBlock(giua, false) || w.setBlock(c.o(0, 1, 0), Blocks.DIRT.defaultBlockState(), 3) || w.destroyBlock(ru, true);
			kiem("dau truong: khong ai doi duoc khoi cua san va ruong", !dat && w.getBlockState(giua) == cu && w.getBlockEntity(ru) != null, dat);
			var suKien = net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents.BEFORE.invoker();
			kiem("dau truong: nguoi choi dap san, dap ruong deu bi chan; dap ngoai thi duoc", !suKien.beforeBlockBreak(w, nguoi.get(0), giua, cu, null) && !suKien.beforeBlockBreak(w, nguoi.get(0), ru, w.getBlockState(ru), w.getBlockEntity(ru))
				&& suKien.beforeBlockBreak(w, nguoi.get(0), BAI.offset(BanVe.R + 1, 0, 0), Blocks.OAK_PLANKS.defaultBlockState(), null), "");
			var truoc = chupBai();
			java.util.Map<BlockPos, BlockState> quanhRuong = new java.util.LinkedHashMap<>(); // nổ cạnh rương hất cả chuông và nhà mẫu: chép lại rồi trả
			for (BlockPos b : BlockPos.betweenClosed(ru.offset(-10, -8, -10), ru.offset(10, 12, 10))) quanhRuong.put(b.immutable(), w.getBlockState(b));
			for (BlockPos p : List.of(c.o(0, 1, 0), c.o(27, 3, 0), ru.above(2))) w.explode(null, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 6, true, net.minecraft.world.level.Level.ExplosionInteraction.TNT);
			var sau = chupBai();
			long no = truoc.entrySet().stream().filter(e -> !e.getValue().equals(sau.get(e.getKey()))).filter(e -> DauTruong.khoa(w, BlockPos.of(e.getKey()))).count();
			no += c.ruong.stream().filter(r -> !(w.getBlockEntity(new BlockPos(r[0], r[1], r[2])) instanceof net.minecraft.world.Container)).count();
			for (Entity e : w.getEntities((Entity) null, new AABB(ru).inflate(24), e -> e instanceof net.minecraft.world.entity.item.PrimedTnt)) e.discard(); // TNT của nhà mẫu bị châm lây
			boolean coNo = quanhRuong.entrySet().stream().anyMatch(e -> w.getBlockState(e.getKey()) != e.getValue());
			quanhRuong.forEach((b, x) -> {
				if (w.getBlockState(b) != x) w.setBlock(b, x, 2 | 16);
			});
			kiem("dau truong: vu no co that, chung quanh bi hong", coNo, "");
			kiem("dau truong: no TNT khong ha duoc san, tuong, ruong", no == 0 && trongKho(Items.TORCH) == 5, no + " o mat");
			// piston ngoài mép không kéo được khối của tường (kéo được là nhân đôi khối), khối ngoài thì vẫn kéo được
			BlockPos tuong = null;
			for (int z = 6; z <= 12 && tuong == null; z++) for (int y = 1; y <= 8 && tuong == null; y++)
				if (w.getBlockState(c.o(BanVe.R, y, z)).is(net.minecraft.tags.BlockTags.STONE_BRICKS) || w.getBlockState(c.o(BanVe.R, y, z)).is(Blocks.POLISHED_BLACKSTONE_BRICKS) || w.getBlockState(c.o(BanVe.R, y, z)).is(Blocks.DEEPSLATE_TILES) || w.getBlockState(c.o(BanVe.R, y, z)).is(Blocks.DEEPSLATE_BRICKS)) tuong = c.o(BanVe.R, y, z);
			BlockPos ngoai = c.o(BanVe.R + 8, 6, 0);
			w.setBlock(ngoai, Blocks.STONE.defaultBlockState(), 2 | 16);
			boolean keoTuong = tuong != null && new net.minecraft.world.level.block.piston.PistonStructureResolver(w, tuong.east(2), net.minecraft.core.Direction.WEST, false).resolve();
			boolean keoNgoai = new net.minecraft.world.level.block.piston.PistonStructureResolver(w, ngoai.east(2), net.minecraft.core.Direction.WEST, false).resolve();
			w.setBlock(ngoai, Blocks.AIR.defaultBlockState(), 2 | 16);
			kiem("dau truong: piston khong keo duoc khoi cua tuong, khoi ngoai thi duoc", tuong != null && !keoTuong && keoNgoai, tuong + " " + keoTuong + " " + keoNgoai);
			Object be = "khong co Carry On";
			String beThat = "khong co Carry On";
			boolean beDuoc = true;
			try {
				var m = Class.forName("tschipp.carryon.common.carry.PlacementHandler").getDeclaredMethod("canReplace", net.minecraft.world.level.Level.class, BlockPos.class, net.minecraft.world.item.context.BlockPlaceContext.class);
				m.setAccessible(true);
				be = m.invoke(null, w, c.o(3, 1, 3), null);
				// đi đúng đường Carry On đặt khối: trong sân thì không đặt và còn nguyên đang bê; ngoài sân thì đặt được, đồ còn đủ
				Class<?> ql = Class.forName("tschipp.carryon.common.carry.CarryOnDataManager");
				Nguoi b = nguoi.get(0);
				BlockPos ngoaiSan = c.o(BanVe.R + 6, 12, 0);
				w.setBlock(ngoaiSan.below(), Blocks.STONE.defaultBlockState(), 2 | 16);
				w.setBlock(ngoaiSan, Blocks.CHEST.defaultBlockState(), 2 | 16);
				var bk = w.getBlockEntity(ngoaiSan);
				((net.minecraft.world.Container) bk).setItem(0, new ItemStack(Items.DIAMOND, 9));
				Object d = ql.getMethod("getCarryData", net.minecraft.world.entity.player.Player.class).invoke(null, b);
				d.getClass().getMethod("setBlock", BlockState.class, net.minecraft.world.level.block.entity.BlockEntity.class, net.minecraft.server.level.ServerPlayer.class, BlockPos.class).invoke(d, w.getBlockState(ngoaiSan), bk, b, ngoaiSan);
				ql.getMethod("setCarryData", net.minecraft.world.entity.player.Player.class, d.getClass()).invoke(null, b, d);
				b.tickCount += 10; // Carry On không cho đặt ngay trong nhịp vừa bê lên
				((net.minecraft.world.Container) bk).clearContent();
				w.setBlock(ngoaiSan, Blocks.AIR.defaultBlockState(), 2 | 16);
				var dat1 = Class.forName("tschipp.carryon.common.carry.PlacementHandler").getMethod("tryPlaceBlock", net.minecraft.server.level.ServerPlayer.class, BlockPos.class, net.minecraft.core.Direction.class, java.util.function.BiFunction.class);
				Object trong = dat1.invoke(null, b, c.o(3, 0, 3), net.minecraft.core.Direction.UP, null);
				Object conBe = d.getClass().getMethod("isCarrying").invoke(ql.getMethod("getCarryData", net.minecraft.world.entity.player.Player.class).invoke(null, b));
				Object raNgoai = dat1.invoke(null, b, ngoaiSan, net.minecraft.core.Direction.UP, null);
				int con = w.getBlockEntity(ngoaiSan) instanceof net.minecraft.world.Container r ? r.getItem(0).getCount() : -1;
				beDuoc = Boolean.FALSE.equals(trong) && Boolean.TRUE.equals(conBe) && Boolean.TRUE.equals(raNgoai) && con == 9;
				beThat = "trong san " + trong + ", con be " + conBe + ", ngoai san " + raNgoai + ", con " + con + " kim cuong";
				if (w.getBlockEntity(ngoaiSan) instanceof net.minecraft.world.Container r) r.clearContent();
				w.setBlock(ngoaiSan, Blocks.AIR.defaultBlockState(), 2 | 16);
				w.setBlock(ngoaiSan.below(), Blocks.AIR.defaultBlockState(), 2 | 16);
			} catch (ClassNotFoundException e) {
				// không cài Carry On thì khỏi thử
			} catch (ReflectiveOperationException e) {
				be = e;
				beDuoc = false;
				beThat = e + " " + e.getCause();
			}
			kiem("dau truong: be ruong day do vao san: khong dat, khong mat; ra ngoai dat lai con du", beDuoc, beThat);
			kiem("dau truong: ruong dang be khong dat vao san duoc (dat duoc la mat do)", !(be instanceof Throwable) && !Boolean.TRUE.equals(be), be);
			for (ItemEntity e : w.getEntitiesOfClass(ItemEntity.class, new AABB(BAI).inflate(60))) e.discard();
			datKho(ItemStack.EMPTY);
			// như sập ngay sau khi dựng xong mà chunk chưa kịp ghi: bật lại thì vá đúng bản vẽ
			DauTruong.duocDoi = true;
			for (int x = -4; x <= 4; x++) for (int y = 0; y <= 3; y++) w.setBlock(c.o(x, y, 0), Blocks.DIRT.defaultBlockState(), 2 | 16);
			DauTruong.duocDoi = false;
			kiem("dau truong: vua dung xong thi con danh dau phai soat lai", c.kiem, c.kiem);
			XayDau.mo(s);
			nha[0] = choNha();
		});
		doi("dau truong: va lai sau khi sap", 400, () -> !XayDau.dangVa());
		lam(() -> {
			// tắt tử tế rồi bật lại: sổ ghi đã xong, phải nhìn khối thật rồi mới dùng
			DauTruong.cho.kiem = false;
			DauTruong.luu();
			DauTruong.docSo(s, DauTruong.tep);
			kiem("dau truong: vua bat lai, chua doi chieu xong thi chua dung", DauTruong.cho != null && !DauTruong.dungDuoc(), "");
		});
		doi("dau truong: doi chieu so da xong", 400, () -> !XayDau.dangXem());
		lam(() -> {
			kiem("dau truong: so dung thi bat lai dung tiep nhu cu", DauTruong.cho != null && DauTruong.dungDuoc() && !DauTruong.hong && DauTruong.cho.ruong.size() == 8, "");
			DauTruong.cho.kiem = true;
			// cửa, giường sát ngoài mà nửa kia lọt vào trong
			BlockPos sat = DauTruong.cho.o(3, BanVe.THAP - 1, 3); // trong hầm đào ngay dưới nền sân: ô này không khoá, ô trên thì có
			BlockState cuSat = w.getBlockState(sat);
			w.setBlock(sat, Blocks.AIR.defaultBlockState(), 2 | 16);
			boolean canh = !DauTruong.khoa(w, sat) && DauTruong.khoa(w, sat.above());
			Nguoi a = nguoi.get(0);
			var tay = net.minecraft.world.InteractionHand.MAIN_HAND;
			a.setItemInHand(tay, new ItemStack(Items.OAK_DOOR));
			// qua đúng sự kiện của game, không gọi thẳng hàm
			java.util.function.Predicate<net.minecraft.world.phys.BlockHitResult> chan = h -> net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.invoker().interact(a, w, tay, h) == net.minecraft.world.InteractionResult.FAIL;
			boolean lot = canh && chan.test(new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(sat), net.minecraft.core.Direction.UP, sat, false));
			BlockPos xa = DauTruong.cho.o(BanVe.R + 10, 20, 0);
			boolean xaOk = !chan.test(new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(xa), net.minecraft.core.Direction.UP, xa, false));
			a.setItemInHand(tay, new ItemStack(Items.STONE));
			boolean daOk = !chan.test(new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(sat), net.minecraft.core.Direction.UP, sat, false));
			// giường ngoài tường, đầu quay vào trong
			BlockPos men = DauTruong.cho.o(30, 6, 5);
			while (DauTruong.khoa(w, men)) men = men.east();
			float quay = a.getYRot();
			boolean[] giuong = new boolean[2];
			a.setItemInHand(tay, new ItemStack(BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.parse("minecraft:red_bed"))));
			for (int i = 0; i < 2; i++) {
				a.setYRot(i == 0 ? 90 : -90); // tây: vào trong; đông: ra ngoài
				giuong[i] = chan.test(new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(men), net.minecraft.core.Direction.UP, men, false));
			}
			a.setYRot(quay);
			a.setItemInHand(tay, ItemStack.EMPTY);
			w.setBlock(sat, cuSat, 2 | 16);
			kiem("dau truong: cua, giuong o ngoai ma nua kia lot vao thi khong cho dat; cho khac, khoi khac van dat", lot && xaOk && daOk && giuong[0] && !giuong[1], canh + " " + lot + " " + xaOk + " " + daOk + " giuong " + giuong[0] + " " + giuong[1]);
			// kho luôn nằm trọn một chunk, dù thùng góp ở đâu trong chunk
			int thay = 0, vat = 0;
			for (int i = 0; i < 16; i++) {
				net.minecraft.core.Direction[] h = new net.minecraft.core.Direction[1];
				BlockPos g = Kho.tim(w, BAI.offset(BanVe.R + 8 - i, 0, BanVe.R + 8 - i), h);
				if (g == null) continue;
				thay++;
				BlockPos c = g.relative(h[0].getClockWise(), 3);
				if (c.getX() >> 4 != g.getX() >> 4 || c.getZ() >> 4 != g.getZ() >> 4) vat++;
			}
			kiem("dau truong: kho khong vat qua hai chunk", thay >= 8 && vat == 0, thay + " cho, " + vat + " vat");
		});
		lam(() -> {
			boolean du = w.getBlockState(DauTruong.cho.o(4, 1, 0)).isAir() && !w.getBlockState(DauTruong.cho.o(4, 0, 0)).is(Blocks.DIRT);
			kiem("dau truong: o hong vi sap duoc va dung ban ve", du, w.getBlockState(DauTruong.cho.o(4, 1, 0)));
			for (Nguoi n : nguoi) n.getInventory().clearContent();
			xoaTin();
			Raid.so.sang = true;
			bamChuong(nguoi.get(0));
		});
		cho(3);
		lam(() -> {
			kiem("dau truong: rung chuong thi phien dien ra o dau truong", laGd("BAO") && p().dauTruong, gd());
			kiem("dau truong: moi nguoi deu nhan loi moi co nut dong y", java.util.stream.IntStream.range(0, 3).allMatch(i -> nguoi.get(i).nut().contains("/dq thamgia")), nguoi.get(2).nut());
			kiem("dau truong: chua dong y thi khong ai bi dua di", !trongDau(0) && !trongDau(1) && !trongDau(2), "");
			sanCu[0] = DauTruong.sanKhac;
			DauTruong.sanKhac = w.dimension().identifier().toString();
			kiem("dau truong: dang o san cua he raid khac thi khong nhan loi moi, khong ghi cho cu", !DauTruong.thamGia(nguoi.get(0)) && !DauTruong.laThanhVien(nguoi.get(0)) && Raid.so.veCho.isEmpty(), "");
			DauTruong.sanKhac = sanCu[0];
			LenhChoi.chay(nguoi.get(0), "dq thamgia");
			LenhChoi.chay(nguoi.get(1), "dq thamgia");
		});
		cho(20);
		lam(() -> {
			kiem("dau truong: ai dong y thi duoc dua vao, nguoi kia o yen", trongDau(0) && trongDau(1) && !trongDau(2) && nguoi.get(2).position().distanceTo(nha[0][2]) < 0.1, nguoi.get(0).position() + " " + nguoi.get(2).position());
			DauTruong.ViTriCu v = Raid.so.veCho.get(nguoi.get(0).getStringUUID());
			kiem("dau truong: nho dung cho cu", v != null && new Vec3(v.x(), v.y(), v.z()).distanceTo(nha[0][0]) < 0.01 && Raid.so.veCho.size() == 2, v);
			xoaTin();
			p().dem = 2;
		});
		cho(5);
		lam(() -> {
			kiem("dau truong: het dem lui thi danh, chi tinh nguoi da dong y", laGd("DANH") && !p().oNha && Raid.soNguoi(s) == 2 && Raid.trongTran(s).size() == 2, gd() + " " + Raid.soNguoi(s));
			kiem("dau truong: nguoi chua vao van duoc moi", nguoi.get(2).nut().contains("/dq thamgia"), nguoi.get(2).nut());
		});
		doi("dau truong: tha du", 900, this::daTha);
		lam(() -> {
			long ngoai = Raid.quai.values().stream().filter(c -> !DauTruong.trongSan(c.m)).count();
			kiem("dau truong: quai ra het tren san", ngoai == 0 && !Raid.quai.isEmpty(), ngoai + "/" + Raid.quai.size() + " o ngoai");
			kiem("dau truong: song sat da ha", DauTruong.cho.dong && w.getBlockState(DauTruong.cho.o(0, 2, 27)).is(Blocks.IRON_BARS), DauTruong.cho.dong);
			// người chưa đồng ý mà đứng trên sàn: đưa ra ngoài cổng
			nguoi.get(2).setPos(Vec3.atBottomCenterOf(DauTruong.cho.o(2, 1, 2)));
			xoaTin();
			// xô ra ngoài đủ kiểu: ra hẳn ngoài tường, lên khán đài, bay cao, rơi xuống dưới
			Vec3[] ra = {Vec3.atCenterOf(DauTruong.cho.o(60, 5, 0)), Vec3.atCenterOf(DauTruong.cho.o(0, 12, 31)), Vec3.atCenterOf(DauTruong.cho.o(3, 60, 3)), Vec3.atCenterOf(DauTruong.cho.o(-20, -8, -18))};
			int i = 0;
			for (Raid.Con c : Raid.quai.values()) if (i < ra.length) c.m.setPos(ra[i++]);
			so[1] = i;
		});
		cho(3);
		lam(() -> {
			long ngoai = Raid.quai.values().stream().filter(c -> !DauTruong.trongSan(c.m) || c.m.getY() < DauTruong.cho.y || c.m.getY() > DauTruong.cho.y + 33).count();
			kiem("dau truong: quai bi xo ra ngoai thi ve san ngay", ngoai == 0 && so[1] == 4, ngoai + " con o ngoai, da xo " + so[1]);
			// quái chạy, dịch chuyển tự do 20 giây
			so[2] = 0;
		});
		cho(20);
		lam(() -> {
			kiem("dau truong: nguoi chua dong y khong bi nhot tren san", DauTruong.cach(nguoi.get(2).getX(), nguoi.get(2).getZ()) > BanVe.R && nguoi.get(2).nut().contains("/dq thamgia"), nguoi.get(2).position());
			nguoi.get(2).setPos(nha[0][2]);
		});
		for (int i = 0; i < 40; i++) {
			cho(10);
			lam(() -> so[2] += (int) Raid.quai.values().stream().filter(c -> !c.m.isRemoved() && !DauTruong.trongSan(c.m)).count());
		}
		lam(() -> {
			kiem("dau truong: 20 giay danh nhau khong con nao lot ra", so[2] == 0, so[2] + " luot thay o ngoai");
			// chiến lợi phẩm
			Mob m = Raid.quai.values().iterator().next().m;
			so[3] = trongKho(Items.EMERALD);
			Entity cu = Chan.tac(m);
			m.setHealth(0);
			m.spawnAtLocation(w, new ItemStack(Items.EMERALD, 7));
			Chan.xong(cu);
			nguoi.get(0).drop(new ItemStack(Items.APPLE, 3), true, net.minecraft.util.Prediction.SERVER_ONLY);
			kiem("dau truong: qua boss trong raid cung vao kho", RaidApi.khoRaid.test(nguoi.get(0), new ItemStack(Items.LAPIS_LAZULI, 9)) && trongKho(Items.LAPIS_LAZULI) == 9 && soVat(nguoi.get(0), Items.LAPIS_LAZULI) == 0, trongKho(Items.LAPIS_LAZULI));
		});
		cho(45);
		lam(() -> {
			kiem("dau truong: do quai roi vao thang ruong, do nguoi choi vut thi khong", trongKho(Items.EMERALD) - so[3] == 7 && trongKho(Items.APPLE) == 0, trongKho(Items.EMERALD) + " ngoc, " + trongKho(Items.APPLE) + " tao");
			// chết trong trận
			var tp = DqRaid.hoiSinh(nguoi.get(0), net.minecraft.world.level.portal.TeleportTransition.DO_NOTHING);
			kiem("dau truong: chet thi hoi sinh trong san", tp != null && tp.newLevel() == w && DauTruong.cach(tp.position().x, tp.position().z) <= BanVe.SAN, tp == null ? "null" : tp.position());
			// đi đúng đường game: PlayerList.respawn
			for (boolean trongTran : new boolean[] {true, false}) {
				Nguoi r = new Nguoi(w, "ThuHoiSinh");
				r.setPos(Vec3.atBottomCenterOf(DauTruong.cho.o(4, 1, 4)));
				if (trongTran) {
					p().thamGia.add(r.getStringUUID());
					Raid.so.veCho.put(r.getStringUUID(), new DauTruong.ViTriCu("minecraft:overworld", nha[0][0].x, nha[0][0].y, nha[0][0].z, 0, 0));
				}
				r.setHealth(0);
				ServerPlayer moi = s.getPlayerList().respawn(r, false, Entity.RemovalReason.KILLED);
				boolean oSan = moi.level() == w && DauTruong.cach(moi.getX(), moi.getZ()) <= BanVe.SAN;
				kiem(trongTran ? "dau truong: chet that thi game cho hoi sinh trong san" : "dau truong: nguoi ngoai tran chet thi game khong dua vao san", oSan == trongTran, moi.position());
				s.getPlayerList().remove(moi);
				p().thamGia.remove(r.getStringUUID());
				Raid.so.veCho.remove(r.getStringUUID());
				Raid.so.veLuu.remove(r.getStringUUID());
			}
			kiem("dau truong: nguoi khong vao tran hoi sinh nhu thuong", DqRaid.hoiSinh(nguoi.get(2), net.minecraft.world.level.portal.TeleportTransition.DO_NOTHING) == null, "");
			// trèo lên khán đài
			nguoi.get(1).setPos(Vec3.atBottomCenterOf(DauTruong.cho.o(0, 11, 31)));
		});
		cho(25);
		lam(() -> {
			kiem("dau truong: treo len khan dai giua tran thi bi dua xuong san", DauTruong.trongSan(nguoi.get(1)), nguoi.get(1).position());
			// boss
			Raid.Trum t = new Raid.Trum();
			t.ma = "moc_tinh";
			p().trum = t;
			p().vien = 99999;
		});
		doi("dau truong: boss ra", 200, () -> Raid.bossDq != null && Raid.bossDq.than() != null);
		lam(() -> {
			Mob b = Raid.bossDq.than();
			boolean trong = DauTruong.trongSan(b);
			b.setPos(Vec3.atCenterOf(DauTruong.cho.o(-50, 3, 10)));
			kiem("dau truong: boss ra trong san", trong, b.position());
		});
		cho(3);
		lam(() -> {
			kiem("dau truong: boss bi xo ra ngoai cung ve san", DauTruong.trongSan(Raid.bossDq.than()), Raid.bossDq.than().position());
			// thắng
			for (Nguoi n : nguoi) n.getInventory().clearContent();
			datKho(ItemStack.EMPTY);
			so(0).ha = 5;
			so(1).ha = 3;
			Raid.tanBoss();
			p().trum = null;
			p().vang = 0;
			p().tuoi = p().han - 2;
		});
		cho(5);
		lam(() -> {
			kiem("dau truong: thang", p() == null, gd());
			kiem("dau truong: qua thang raid nam trong ruong, tui trong", trongKho(Items.DIAMOND) > 0 && kimCuong(0) == 0 && kimCuong(1) == 0 && trongKho(Items.GOLDEN_APPLE) > 0, trongKho(Items.DIAMOND) + " kim cuong");
			kiem("dau truong: kinh nghiem con la no toi khi nguoi duoc ghi", Raid.so.choKn.size() == 2 && Raid.so.choKn.values().stream().allMatch(x -> x > 0) && !Raid.so.choLuu.containsKey(nguoi.get(0).getStringUUID()), Raid.so.choKho.size() + " do, kinh nghiem " + Raid.so.choKn);
			kiem("dau truong: con " + DauTruong.DOI_VE / 20 + " giay an mung truoc khi ve", trongDau(0) && trongDau(1), "");
			DauTruong.sanKhac = w.dimension().identifier().toString();
		});
		cho(DauTruong.DOI_VE + 60);
		lam(() -> {
			kiem("dau truong: dang o san cua he raid khac thi khong bi keo ve, van nho cho cu", trongDau(0) && trongDau(1) && Raid.so.veCho.size() == 2, Raid.so.veCho.size());
			DauTruong.sanKhac = sanCu[0];
		});
		cho(45);
		lam(() -> {
			kiem("dau truong: thang xong ve dung cho cu", nguoi.get(0).position().distanceTo(nha[0][0]) < 0.1 && nguoi.get(1).position().distanceTo(nha[0][1]) < 0.1 && Raid.so.veCho.isEmpty(), nguoi.get(0).position() + " / " + nha[0][0] + ", " + nguoi.get(1).position() + " / " + nha[0][1]);
			kiem("dau truong: song sat keo len, khong con quai", !DauTruong.cho.dong && w.getBlockState(DauTruong.cho.o(0, 2, 27)).isAir() && soRaid() == 0, soRaid());
			kiem("dau truong: chua ghi cho moi xuong dia thi so con nho duong ve", Raid.so.veLuu.size() == 2, Raid.so.veLuu.size());
			Raid.luu();
			Raid.doc();
			kiem("dau truong: sap luc do thi bat lai van dua ve", Raid.so.veCho.size() == 2 && Raid.so.veLuu.isEmpty(), Raid.so.veCho.size());
		});
		cho(45);
		lam(() -> {
			kiem("dau truong: dua ve lan nua, dung cho", Raid.so.veCho.isEmpty() && nguoi.get(0).position().distanceTo(nha[0][0]) < 0.1, nguoi.get(0).position());
			Raid.daLuu(nguoi.get(0));
			Raid.daLuu(nguoi.get(1));
			kiem("dau truong: game ghi nguoi xong thi het nho", Raid.so.veLuu.isEmpty(), Raid.so.veLuu.size());
		});
		lam(() -> kiem("dau truong: bat lai ma ruong tren dia da co mon do thi khong tra lan hai", Raid.so.choKho.isEmpty() && Raid.so.noDo.isEmpty() && !Kho.canDoi, Raid.so.noDo.size()));
		lam(() -> {
			Nguoi a = nguoi.get(0);
			String u = a.getStringUUID();
			Thuong.No n = new Thuong.No(6, 1, 0, true);
			int[] du = Thuong.dem(6, 1, true);
			// nợ của lần sập ở trên: kinh nghiệm chưa ghi thì trả lại, đồ thì không
			Raid.so.noKn.clear();
			for (int kieu = 0; kieu < 3; kieu++) {
				Raid.so.choKho.clear();
				Raid.so.choKn.clear();
				datKho(ItemStack.EMPTY);
				a.getInventory().clearContent();
				a.totalExperience = 0;
				var truoc = temRuong();
				Raid.so.no.put(u, n);
				Thuong.traNo(a);
				boolean trao = trongKho(Items.DIAMOND) == du[0] && kimCuong(0) == 0 && a.totalExperience == du[6];
				if (kieu == 1) Raid.daLuu(a); // người đã ghi, rương chưa
				if (kieu >= 1) { // chunk có rương chưa kịp ghi: trên đĩa còn bản cũ
					datKho(ItemStack.EMPTY);
					traTem(truoc);
				}
				int xpDia = kieu == 1 ? du[6] : 0;
				Raid.luu();
				Raid.doc();
				a.totalExperience = xpDia;
				Thuong.traNo(a);
				Thuong.traNo(a);
				String ten = new String[] {"ruong da ghi, nguoi chua: chi tra lai kinh nghiem", "nguoi da ghi, ruong chua: chi tra lai do", "ca hai chua ghi: tra lai ca hai"}[kieu];
				kiem("dau truong: sap sau khi trao, " + ten, trao && trongKho(Items.DIAMOND) == du[0] && kimCuong(0) == 0 && a.totalExperience == du[6], trao + ", " + trongKho(Items.DIAMOND) + "/" + du[0] + " kim cuong, " + a.totalExperience + "/" + du[6] + " kinh nghiem");
			}
			Raid.daLuu(a);
			kiem("dau truong: nguoi duoc ghi thi het no kinh nghiem", Raid.so.choKn.isEmpty() && Raid.so.choKho.size() == 1, Raid.so.choKn);
		});
		doi("dau truong: ruong duoc ghi thi het no", 200, () -> Raid.so.choKho.isEmpty());
		lam(() -> {
			Nguoi a = nguoi.get(0);
			String u = a.getStringUUID();
			var use = net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.invoker();
			BlockPos r0 = new BlockPos(DauTruong.cho.ruong.getFirst()[0], DauTruong.cho.ruong.getFirst()[1], DauTruong.cho.ruong.getFirst()[2]);
			var cham = new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(r0), net.minecraft.core.Direction.UP, r0, false);
			var tay = net.minecraft.world.InteractionHand.MAIN_HAND;
			Raid.so.choKn.clear();
			datKho(ItemStack.EMPTY);
			boolean truoc = use.interact(a, w, tay, cham) != net.minecraft.world.InteractionResult.FAIL;
			// đang mở kho thì bị đóng lại; đang đóng gói bản lưu thì không được ghi
			var b = nguoi.get(1);
			b.containerMenu = net.minecraft.world.inventory.ChestMenu.threeRows(7, b.getInventory(), (net.minecraft.world.Container) w.getBlockEntity(r0));
			w.noSave = true;
			Raid.so.no.put(u, new Thuong.No(6, 1, 0, true));
			Thuong.traNo(a);
			boolean dong = b.containerMenu == b.inventoryMenu;
			boolean khoa = use.interact(a, w, tay, cham) == net.minecraft.world.InteractionResult.FAIL;
			kiem("dau truong: qua vua vao kho: ai dang mo thi dong lai, chua xuong dia thi chua mo duoc", truoc && dong && khoa && Raid.so.choKho.size() == 1, truoc + " " + dong + " " + khoa);
		});
		cho(60);
		lam(() -> {
			kiem("dau truong: dang dong goi ban luu thi khong ghi, kho van khoa", Raid.so.choKho.size() == 1 && Kho.dangGhi(), Raid.so.choKho.size());
			w.noSave = false;
			so[2] = s.getTickCount();
		});
		doi("dau truong: dong goi xong thi kho xuong dia", 200, () -> Raid.so.choKho.isEmpty());
		lam(() -> {
			Nguoi a = nguoi.get(0);
			int[] r = DauTruong.cho.ruong.getFirst();
			BlockPos r0 = new BlockPos(r[0], r[1], r[2]);
			var kq = net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.invoker().interact(a, w, net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(r0), net.minecraft.core.Direction.UP, r0, false));
			var dia = tepVung(r0);
			boolean coDo = dia.getListOrEmpty("block_entities").toString().contains("minecraft:diamond");
			long tem = Kho.temDia(List.of(dia), DauTruong.cho.ruong);
			kiem("dau truong: xuong dia roi thi mo duoc; doc tep vung thay ca do lan ma", kq != net.minecraft.world.InteractionResult.FAIL && coDo && tem > 0, "sau " + (s.getTickCount() - so[2]) + " tick, ma " + tem);
			// lấy hết ra, túi đã ghi, rồi sập: rương trên đĩa có mã nên không trả lần nữa
			datKho(ItemStack.EMPTY);
			a.getInventory().clearContent();
			Raid.so.choKn.clear();
			Raid.luu();
			Raid.doc();
			Thuong.traNo(a);
			kiem("dau truong: lay qua khoi kho roi sap thi khong duoc tra lan hai", trongKho(Items.DIAMOND) == 0 && kimCuong(0) == 0 && Raid.so.noDo.isEmpty() && Raid.so.choKho.isEmpty(), trongKho(Items.DIAMOND) + " " + kimCuong(0));
			// ghi hỏng một lần: game gỡ dấu bẩn rồi mới ghi, ghi hỏng thì coi như đã lưu. Giả đúng trạng thái ấy
			Raid.so.no.put(a.getStringUUID(), new Thuong.No(6, 1, 0, true));
			Thuong.traNo(a);
			w.getChunkAt(r0).tryMarkSaved();
			so[2] = (int) Raid.so.choKho.getFirst().ma();
		});
		doi("dau truong: ghi kho hong mot lan thi tu ghi lai", 200, () -> Raid.so.choKho.isEmpty());
		lam(() -> {
			int[] r = DauTruong.cho.ruong.getFirst();
			BlockPos r0 = new BlockPos(r[0], r[1], r[2]);
			long tem = Kho.temDia(List.of(tepVung(r0)), DauTruong.cho.ruong);
			kiem("dau truong: ghi hong roi ghi lai: tep vung co dung ma, kho mo lai", Kho.thuGhi >= 1 && tem == so[2] && !Kho.dangGhi(), "ghi lai " + Kho.thuGhi + " lan, ma " + tem + "/" + so[2]);
			// ghi hỏng rồi tắt tử tế: món chờ ghi phải còn trong tệp sổ
			Raid.so.choKn.clear();
			Raid.so.no.put(nguoi.get(0).getStringUUID(), new Thuong.No(6, 1, 0, true));
			Thuong.traNo(nguoi.get(0));
			var tepSo = Raid.tep;
			var soCu = Raid.so;
			var dt = DauTruong.cho;
			var dtTep = DauTruong.tep;
			var thu = Raid.nguoiThu;
			Raid.dong();
			String t;
			try {
				t = Files.readString(tepSo);
			} catch (java.io.IOException e) {
				t = e.toString();
			}
			Raid.tat = false;
			Raid.tep = tepSo;
			Raid.so = soCu;
			Raid.nguoiThu = thu;
			DauTruong.cho = dt;
			DauTruong.tep = dtTep;
			DauTruong.hong = false;
			kiem("dau truong: tat tu te luc kho chua xuong dia thi so van nho mon cho ghi", t.contains("\"choKho\":[{"), t.length() > 400 ? t.substring(0, 400) : t);
			// mất một rương (mở khoá rồi phá): quà mới vào túi, đặt lại rương thì rương ấy nhận đúng mã cũ, kho mở được
			Raid.so.choKho.clear();
			Raid.so.choKn.clear();
			datKho(ItemStack.EMPTY);
			nguoi.get(0).getInventory().clearContent();
			int[] mat = DauTruong.cho.ruong.get(5);
			BlockPos pm = new BlockPos(mat[0], mat[1], mat[2]);
			DauTruong.duocDoi = true;
			w.setBlock(pm, Blocks.AIR.defaultBlockState(), 2 | 16);
			DauTruong.duocDoi = false;
			boolean vao = Thuong.trao(nguoi.get(0), new Thuong.No(6, 1, 0, true), false);
			int tui = kimCuong(0);
			long lon = 0;
			for (int[] x : DauTruong.cho.ruong) if (w.getBlockEntity(new BlockPos(x[0], x[1], x[2])) != null) lon = Math.max(lon, maRuong(x));
			String loi = Kho.dat(s);
			kiem("dau truong: thieu mot ruong thi qua vao tui; dat lai thi ruong moi mang ma cu", !vao && tui > 0 && loi == null && lon > 0 && maRuong(mat) == lon, vao + " " + tui + " " + loi + " ma " + maRuong(mat) + "/" + lon);
			nguoi.get(0).getInventory().clearContent();
		});
		// kho vắt hai chunk (sổ cũ, sửa tay): vẫn ghi đủ và mở được
		List<List<int[]>> khoCu = new ArrayList<>();
		lam(() -> {
			khoCu.add(DauTruong.cho.ruong);
			BlockPos g = BAI.offset(BanVe.R + 6, 0, 0);
			g = new BlockPos((g.getX() >> 4 << 4) + 14, BAI.getY() + 10, g.getZ()); // x 14, 15 | 16, 17
			List<int[]> o = new ArrayList<>();
			for (int y = 0; y < 2; y++) for (int x = 0; x < 4; x++) o.add(new int[] {g.getX() + x, g.getY() + y, g.getZ()});
			DauTruong.cho.ruong = o;
			String loi = Kho.dat(s);
			Raid.so.no.put(nguoi.get(0).getStringUUID(), new Thuong.No(6, 1, 0, true));
			Thuong.traNo(nguoi.get(0));
			kiem("dau truong: kho vat hai chunk van nhan qua", loi == null && Raid.so.choKho.size() == 1, loi);
		});
		doi("dau truong: kho vat hai chunk van xuong dia du", 200, () -> Raid.so.choKho.isEmpty());
		lam(() -> {
			kiem("dau truong: kho vat hai chunk: ghi xong thi mo lai", !Kho.dangGhi() && trongKho(Items.DIAMOND) > 0, trongKho(Items.DIAMOND));
			datKho(ItemStack.EMPTY);
			DauTruong.duocDoi = true;
			for (int[] x : DauTruong.cho.ruong) w.setBlock(new BlockPos(x[0], x[1], x[2]), Blocks.AIR.defaultBlockState(), 2 | 16);
			DauTruong.duocDoi = false;
			DauTruong.cho.ruong = khoCu.getFirst();
			Raid.so.choKn.clear();
			nguoi.get(0).getInventory().clearContent();
		});
		lam(() -> {
			datKho(ItemStack.EMPTY);
			nguoi.get(0).getInventory().clearContent();
			// huỷ giữa trận, rời trận sớm
			nha[0] = choNha();
			xoaTin();
			String loi = Raid.batDauTay(s);
			kiem("dau truong: tha tay cung moi roi dem mot phut", loi == null && laGd("BAO") && p().dem > 1100 && nguoi.get(1).nut().contains("/dq thamgia"), gd());
			for (int i = 0; i < 3; i++) LenhChoi.chay(nguoi.get(i), "dq thamgia");
		});
		cho(20);
		lam(() -> {
			p().dem = 2;
			LenhChoi.chay(nguoi.get(2), "dq roitran");
		});
		cho(20);
		lam(() -> {
			nguoi.get(1).setPos(nguoi.get(1).position().add(0, 0, -60)); // tự đi khỏi đấu trường
			kiem("dau truong: roi tran thi ve ngay, hai nguoi kia danh tiep", laGd("DANH") && nguoi.get(2).position().distanceTo(nha[0][2]) < 0.1 && trongDau(0) && Raid.trongTran(s).size() == 1, gd());
		});
		cho(DauTruong.RA_NGOAI * 20 + 40);
		lam(() -> {
			kiem("dau truong: tu di khoi 15 giay thi thoi la nguoi cua tran, khong bi keo ve", p() != null && p().thamGia.size() == 1 && !Raid.so.veCho.containsKey(nguoi.get(1).getStringUUID()) && !trongDau(1), nguoi.get(1).position());
			dungIm(nguoi.get(1), 7.75, 7);
			LenhChoi.chay(nguoi.get(1), "dq thamgia");
		});
		cho(20);
		lam(Raid::huy);
		cho(45);
		lam(() -> {
			kiem("dau truong: huy raid thi ve cho cu", p() == null && nguoi.get(0).position().distanceTo(nha[0][0]) < 0.1 && nguoi.get(1).position().distanceTo(nha[0][1]) < 0.1 && Raid.so.veCho.isEmpty(), nguoi.get(0).position());
			nguoi.forEach(Raid::daLuu); // game đã ghi mọi người
			// server tắt giữa trận
			nha[0] = choNha();
			Raid.batDauTay(s);
			LenhChoi.chay(nguoi.get(0), "dq thamgia");
			LenhChoi.chay(nguoi.get(1), "dq thamgia");
		});
		cho(20);
		lam(() -> p().dem = 2);
		doi("dau truong: tha du lan ba", 900, this::daTha);
		lam(() -> {
			Raid.luu();
			Raid.donSach();
			Raid.so = null;
			Raid.doc();
			kiem("dau truong: bat lai server con so duong ve va tran dang do", p() != null && p().dauTruong && p().thamGia.isEmpty() && Raid.so.veCho.size() == 2, p() == null ? "mat phien" : "ve " + Raid.so.veCho.size());
		});
		cho(45);
		lam(() -> {
			kiem("dau truong: vao lai sau khi server tat thi ve dung cho cu", nguoi.get(0).position().distanceTo(nha[0][0]) < 0.1 && nguoi.get(1).position().distanceTo(nha[0][1]) < 0.1 && Raid.so.veCho.isEmpty(), nguoi.get(0).position());
			LenhChoi.chay(nguoi.get(0), "dq thamgia");
		});
		cho(20);
		lam(() -> {
			kiem("dau truong: dong y lai thi vao danh tiep tran do", trongDau(0) && laGd("DANH") && Raid.trongTran(s).size() == 1, gd());
			LenhChoi.chay(nguoi.get(0), "dq roitran");
			so[0] = Raid.so.soRaid;
			p().khongAi = DauTruong.VANG_HET - 20;
		});
		cho(45);
		lam(() -> {
			kiem("dau truong: khong con ai trong san thi thua, khep tran", p() == null && nguoi.get(0).position().distanceTo(nha[0][0]) < 0.1, gd());
			// không ai đồng ý: chuông vẫn sáng
			Raid.so.sang = true;
			Raid.so.ngayXong = 480;
			xoaTin();
			bamChuong(nguoi.get(0));
			kiem("dau truong: chuong sang lai rung duoc", laGd("BAO"), nguoi.get(0).tin.stream().map(Component::getString).toList() + " cach chuong " + nguoi.get(0).position().distanceTo(Vec3.atCenterOf(chuong())) + " " + w.getBlockState(chuong()) + " " + Raid.so.chuong);
			p().dem = 2;
		});
		cho(5);
		lam(() -> {
			kiem("dau truong: khong ai dong y thi chuong van sang", p() == null && Raid.so.sang, gd());
			// kho đầy
			datKho(new ItemStack(Items.COBBLESTONE, 64));
			ItemStack m = new ItemStack(Items.DIAMOND, 5);
			List<ItemStack> con = Kho.cat(s, List.of(m));
			kiem("dau truong: kho day thi tra lai nguyen phan du", con.size() == 1 && con.getFirst().getCount() == 5, con);
			// còn đúng một ô: không chứa hết món quà thì cả món vào túi, không chia đôi
			((net.minecraft.world.Container) w.getBlockEntity(new BlockPos(DauTruong.cho.ruong.get(0)[0], DauTruong.cho.ruong.get(0)[1], DauTruong.cho.ruong.get(0)[2]))).setItem(3, ItemStack.EMPTY);
			nguoi.get(0).getInventory().clearContent();
			boolean vao = Thuong.trao(nguoi.get(0), new Thuong.No(6, 1, 0, true), false);
			kiem("dau truong: kho khong chua het thi ca mon qua vao tui nhu cu", !vao && kimCuong(0) == Thuong.dem(6, 1, true)[0] && trongKho(Items.DIAMOND) == 0 && Raid.so.choKho.isEmpty(), kimCuong(0));
			String tuChoi = XayDau.go(s);
			kiem("dau truong: kho con do thi khong cho go", tuChoi != null && tuChoi.contains("còn đồ"), tuChoi);
			datKho(ItemStack.EMPTY);
			// chỗ cũ bị lấp, và đang bay lúc bấm
			Vec3 lap = Vec3.atBottomCenterOf(GIUA.offset(20, 0, 20));
			w.setBlock(GIUA.offset(20, 0, 20), Blocks.STONE.defaultBlockState(), 2 | 16);
			Vec3 v = DauTruong.choVe(w, nguoi.get(0), new DauTruong.ViTriCu("minecraft:overworld", lap.x, lap.y, lap.z, 0, 0));
			kiem("dau truong: cho cu bi lap thi ve o trong ben canh", v.distanceTo(lap) > 0.5 && v.distanceTo(lap) < 4 && w.noCollision(nguoi.get(0), nguoi.get(0).getDimensions(net.minecraft.world.entity.Pose.STANDING).makeBoundingBox(v).deflate(1e-3)), v);
			w.setBlock(GIUA.offset(20, 0, 20), Blocks.AIR.defaultBlockState(), 2 | 16);
			v = DauTruong.choVe(w, nguoi.get(0), new DauTruong.ViTriCu("minecraft:overworld", lap.x, lap.y + 40, lap.z, 0, 0));
			kiem("dau truong: dang bay luc bam thi ve mat dat ngay duoi", v.distanceTo(lap) < 1, v);
			// gỡ: đất đá cũ về nguyên
			String loi = XayDau.go(s);
			var moi = chupBai();
			long khac = anhBai.getFirst().entrySet().stream().filter(e -> !e.getValue().is(Blocks.TORCH) && !e.getValue().equals(moi.get(e.getKey()))).count() + moi.keySet().stream().filter(k -> !anhBai.getFirst().containsKey(k)).count();
			long duoc = moi.values().stream().filter(b -> b.is(Blocks.TORCH)).count();
			kiem("dau truong: go thi dat da cu ve nguyen tung o, duoc da tra vao kho thi khong moc lai", loi == null && khac == 0 && duoc == 0 && DauTruong.cho == null, loi + ", " + khac + " o khac, " + duoc + " duoc");
			for (int i = 0; i < 5; i++) w.setBlock(BAI.offset(i * 5 - 10, 0, 7), Blocks.TORCH.defaultBlockState(), 2 | 16);
			// tắt công tắc: raid ở nhà như trước
			XayDau.TimCho.quen();
			XayDau.TimCho.lap(BAI);
			vungCu.add(CauHinh.vung);
			CauHinh.vung = List.of(new CauHinh.Vung("minecraft:overworld", BAI.getX() + 40, BAI.getZ() - 10, BAI.getX() + 90, BAI.getZ() + 10));
			kiem("dau truong: tu tim: sat vung nha thi bo qua", !XayDau.TimCho.xet(w, BAI.getX(), BAI.getZ()) && DauTruong.cho == null, "");
			CauHinh.vung = List.of();
			kiem("dau truong: tu tim: co duoc cua nguoi choi thi bo qua", !XayDau.TimCho.xet(w, BAI.getX(), BAI.getZ()) && DauTruong.cho == null, "");
			for (int i = 0; i < 5; i++) w.setBlock(BAI.offset(i * 5 - 10, 0, 7), Blocks.AIR.defaultBlockState(), 2 | 16);
			kiem("dau truong: tu tim: co cot go nguoi dung thi bo qua", !XayDau.TimCho.xet(w, BAI.getX(), BAI.getZ()) && DauTruong.cho == null, "");
			for (int y = 0; y < 5; y++) w.setBlock(BAI.offset(-12, y, -12), Blocks.AIR.defaultBlockState(), 2 | 16);
		});
		soDauHong();
		lam(() -> {
			kiem("dau truong: tu tim: co danh sach cho thu, gan truoc xa sau", XayDau.TimCho.ds.size() > 100 && Math.hypot(XayDau.TimCho.ds.getFirst()[0] - BAI.getX(), XayDau.TimCho.ds.getFirst()[1] - BAI.getZ()) < 100, XayDau.TimCho.ds.size());
			kiem("dau truong: tu tim: gap bai trong thi dung", XayDau.TimCho.xet(w, BAI.getX(), BAI.getZ()) && DauTruong.cho != null, "");
			CauHinh.vung = vungCu.getFirst();
		});
		doi("dau truong: tu tim roi dung xong", 3000, () -> DauTruong.cho != null && DauTruong.cho.xong);
		lam(() -> {
			CongTac.dat("g3.dautruong", false);
			datKho(ItemStack.EMPTY);
			// đúng trạng thái giữa chừng trên server thật: đấu trường đứng đó, công tắc còn tắt
			veChoCu();
			Raid.batDauTay(s);
			kiem("dau truong: dung xong ma cong tac tat: tha tay la danh ngay o nha", DauTruong.cho != null && DauTruong.cho.xong && laGd("DANH") && !p().dauTruong && p().oNha, gd());
			Raid.xoa();
			Raid.so.sang = true;
			bamChuong(nguoi.get(0));
			kiem("dau truong: dung xong ma cong tac tat: rung chuong cung danh o nha", p() != null && !p().dauTruong, gd());
			Raid.xoa();
			nguoi.get(0).getInventory().clearContent();
			boolean vao = Thuong.trao(nguoi.get(0), new Thuong.No(6, 1, 0, true), false);
			kiem("dau truong: dung xong ma cong tac tat: qua vao tui, kho khong doi", !vao && kimCuong(0) > 0 && Kho.rong(s), kimCuong(0));
			nguoi.get(0).getInventory().clearContent();
			String loi = XayDau.go(s);
			kiem("dau truong: go lan hai", loi == null, loi);
			veChoCu();
			Raid.batDauTay(s);
			kiem("dau truong: tat cong tac: tha tay la danh ngay o nha", laGd("DANH") && !p().dauTruong && p().oNha, gd());
			Raid.xoa();
			CongTac.dat("g3.dautruong", congTac[0]);
			for (int x = -BAI_NUA; x <= BAI_NUA; x++) for (int z = -BAI_NUA; z <= BAI_NUA; z++) for (int y = -32; y <= 46; y++)
				if (!w.getBlockState(BAI.offset(x, y, z)).isAir()) w.setBlock(BAI.offset(x, y, z), Blocks.AIR.defaultBlockState(), 2 | 16);
			for (ItemEntity e : w.getEntitiesOfClass(ItemEntity.class, new AABB(BAI).inflate(80))) e.discard();
			int cr = (BAI_NUA >> 4) + 1;
			for (int x = -cr; x <= cr; x++) for (int z = -cr; z <= cr; z++) w.setChunkForced((BAI.getX() >> 4) + x, (BAI.getZ() >> 4) + z, false);
			for (String t : List.of("dautruong-tukiem.json", "dautruong-tukiem.json.hong", "dautruong-tukiem-goc.bin.gz")) try {
				java.nio.file.Files.deleteIfExists(tepCu[0].resolveSibling(t));
			} catch (java.io.IOException e) {
				DqRaid.LOG.warn("khong xoa duoc {}", t);
			}
			DauTruong.tep = tepCu[0];
			DauTruong.cho = choCuDau[0];
			XayDau.mo(s);
			Raid.thuTuCu = false;
		});
	}

	/** Gọi thẳng hàm bốc và hàm tìm chỗ, không dựng trận. */
	private void tranhLap() {
		lam(() -> {
			Raid.So cu = Raid.so;
			var vungCu = CauHinh.vung;
			boolean thuTu = Raid.thuTuCu;
			Raid.thuTuCu = false;
			Raid.so = new Raid.So();
			var g = net.minecraft.util.RandomSource.create(11);
			List<String> trum = new ArrayList<>();
			List<List<String>> chuDe = new ArrayList<>();
			List<String> lap = new ArrayList<>();
			for (int so = 1; so <= 10; so++) {
				Raid.Phien p = new Raid.Phien();
				p.so = so;
				List<String> dot = new ArrayList<>();
				for (p.dot = 1; p.dot <= 4; p.dot++) {
					List<String> daRa = new ArrayList<>(dot);
					if (so > 1) daRa.addAll(chuDe.getLast());
					String ten = Raid.chonChuDe(p, g);
					// đủ lựa chọn = trong trần của đợt còn chủ đề chưa ra ở raid này và raid trước
					if (!(so <= 2 && p.dot == 1) && daRa.contains(ten) && !daRa.containsAll(BeQuai.tenHopLe(p.dot))) lap.add("raid " + so + " dot " + p.dot + " " + ten);
					dot.add(ten);
				}
				chuDe.add(dot);
				p.dot = 3;
				Raid.Trum t = new Raid.Trum();
				Raid.chonBoss(t, p, 2);
				Raid.ghiTrum(so, t.ma);
				trum.add(t.ma);
			}
			boolean lienTrum = true;
			for (int i = 1; i < 10; i++) {
				lienTrum &= !trum.get(i).equals(trum.get(i - 1));
			}
			kiem("10 raid lien: khong hai raid lien cung trum", lienTrum, trum);
			boolean ba = true;
			for (int i = 5; i < 10; i++) ba &= !trum.subList(i - 2, i).contains(trum.get(i));
			kiem("du lua chon thi khong lap trum trong 3 raid lien", ba, trum);
			kiem("khong lap chu de trong 2 raid lien", lap.isEmpty(), lap + " " + chuDe);
			Raid.so = new Raid.So();
			Raid.Phien q = new Raid.Phien();
			boolean de = true;
			for (int i = 0; i < 200; i++) {
				q.so = 1 + i % 2;
				q.dot = 1;
				de &= Raid.chonChuDe(q, g).equals(BeQuai.cua(1).ten());
			}
			kiem("raid cap 1-2, dot 1: luon la chu de de nhat", de, BeQuai.cua(1).ten());
			List<String> vuot = new ArrayList<>();
			var thang = BeQuai.chuDe.stream().map(BeQuai.ChuDe::ten).toList();
			for (int i = 0; i < 1000; i++) {
				q.so = 1 + i / 20;
				q.dot = 1 + i % 20;
				String ten = Raid.chonChuDe(q, g);
				if (thang.indexOf(ten) > (q.dot - 1) % thang.size() + CauHinh.cuaSoChuDe) vuot.add("dot " + q.dot + " " + ten);
			}
			kiem("1.000 lan boc: khong dot nao ra chu de vuot tran cua dot do", vuot.isEmpty(), vuot);
			Raid.ghiTrum(11, "mot");
			String mot = Raid.boc(List.of("mot"), x -> x.trum, 11, 3, g);
			kiem("chi mot lua chon thi van boc duoc", mot.equals("mot"), mot);
			Raid.so.nho.clear();
			Raid.ghiTrum(1, "a");
			Raid.ghiTrum(2, "b");
			String lau = Raid.boc(List.of("b", "a"), x -> x.trum, 3, 3, g);
			kiem("het lua chon moi thi lay cai ra lau nhat", lau.equals("a"), lau);
			Raid.luu();
			Raid.doc();
			var nho = Raid.so.nho.getOrDefault("", List.of());
			kiem("so nho doc lai sau khi luu", nho.size() == 2 && nho.get(1).so == 2 && nho.get(1).trum.equals(List.of("b")), nho.size());
			Raid.so = cu;
			Raid.thuTuCu = thuTu;

			var ds = new ArrayList<ServerPlayer>(nguoi.subList(0, 3));
			CauHinh.vung = List.of(new CauHinh.Vung("minecraft:overworld", GIUA.getX() - 30, GIUA.getZ() - 30, GIUA.getX() + 30, GIUA.getZ() + 30));
			int trong = 0, hut = 0;
			for (int i = 0; i < 200; i++) {
				Vec3 c = Canh.tim(w, nguoi.get(0), ds, net.minecraft.world.entity.EntityTypes.ZOMBIE, g);
				if (c == null) hut++;
				else if (Canh.trongVung(w, c)) trong++;
			}
			kiem("200 lan tim cho: khong diem nao trong vung bao ve", trong == 0 && hut == 0, "trong " + trong + ", hut " + hut);
			CauHinh.vung = List.of(new CauHinh.Vung("minecraft:overworld", GIUA.getX() - 1000, GIUA.getZ() - 1000, GIUA.getX() + 1000, GIUA.getZ() + 1000));
			Vec3 kin = Canh.tim(w, nguoi.get(0), ds, net.minecraft.world.entity.EntityTypes.ZOMBIE, g);
			kiem("vung bao ve vay kin thi van co cho tha", kin != null && Canh.trongVung(w, kin), kin);
			CauHinh.vung = vungCu;
		});
	}

	private void lichVaDot() {
		var s = w.getServer();
		lam(() -> {
			Raid.ngayEp = 9;
			Raid.lich(s);
			kiem("ngay 9 chua co raid", p() == null, "");
			// cả 3 người đi xa nhà
			for (int i = 0; i < 3; i++) nguoi.get(i).setPos(Vec3.atBottomCenterOf(GIUA).add(300 + i, 0, 0));
			Raid.ngayEp = 10;
		});
		doi("ngay 10 bat dau dem nguoc", 40, () -> p() != null);
		lam(() -> {
			kiem("dem nguoc 6 phut", p().gd.equals("BAO") && p().dem > 7100 && p().dem <= 7200, p().gd + " " + p().dem);
			p().dem = 2;
		});
		cho(5);
		lam(() -> {
			kiem("khong ai o nha thi cho", p() != null && p().gd.equals("CHO"), p() == null ? "mat" : p().gd);
			dungIm(nguoi.get(0), 0, 0);
			dungIm(nguoi.get(1), 6, 6);
			dungIm(nguoi.get(2), -7, -7);
		});
		cho(25);
		lam(() -> {
			kiem("co nguoi ve la danh, raid 1 dai 1 ngay", p() != null && p().gd.equals("DANH") && p().so == 1 && p().han == 24000 && p().dot == 1, p() == null ? "mat" : p().gd + " so " + p().so + " han " + p().han);
			Raid.ngayEp = -1;
			Raid.so.kXong = Long.MAX_VALUE / 2;
		});
		doi("tha du dot 1", 600, this::daTha);
		lam(() -> {
			int tong = p().tong;
			kiem("server nang thi tha thua hon, nhe thi du tran", Raid.tranTheoTai(30, 30) == 30 && Raid.tranTheoTai(30, 40) == 24 && Raid.tranTheoTai(30, 43) == 18 && Raid.tranTheoTai(10, 60) == 8, Raid.tranTheoTai(30, 43));
			kiem("dot 1 raid 1 (3 nguoi) du quai", tong == Raid.soQuai(1, 1, 3, 1) && Raid.quai.size() == tong && soRaid() >= tong, tong + " con, dang song " + Raid.quai.size());
			double gan = 1e9, xa = 0;
			for (Raid.Con c : Raid.quai.values()) for (Nguoi n : nguoi.subList(0, 3)) gan = Math.min(gan, c.m.distanceTo(n));
			kiem("quai ra khong sat nguoi", gan > 8, "gan nhat " + Math.round(gan));
			var o = JsonParser.parseString(Raid.trangThai(s, null).toString()).getAsJsonObject();
			kiem("trang thai dung hop dong", o.get("ok").getAsBoolean() && o.get("dangCo").getAsBoolean() && o.get("dot").getAsInt() == 1 && o.get("tongQuai").getAsInt() == tong && o.has("boss") && o.get("noi").isJsonObject() && o.has("ngayKe"), o);
			int can = Raid.canGiet(tong);
			kiem("80 % lam tron len", can == (int) Math.ceil(tong * 0.8), can + "/" + tong);
			List<Mob> ds = Raid.quai.values().stream().map(c -> c.m).toList();
			for (int i = 0; i < can - 1; i++) giet(ds.get(i));
		});
		cho(30);
		lam(() -> {
			kiem("thieu 1 con thi chua qua dot", p().dot == 1 && p().daGiet == Raid.canGiet(p().tong) - 1, "dot " + p().dot + " giet " + p().daGiet);
			Mob m = Raid.quai.values().iterator().next().m;
			m.setHealth(m.getMaxHealth());
			giet(m);
		});
		cho(5);
		lam(() -> {
			kiem("du 80 % thi qua dot 2", p().dot == 2, "dot " + p().dot);
			boolean dung = !Raid.sot.isEmpty();
			StringBuilder mo = new StringBuilder(Raid.sot.size() + " con sot");
			for (Raid.Con c : Raid.sot.values()) {
				Mob m = c.m;
				if (m.getHealth() > m.getMaxHealth() * 0.2501f || !m.hasEffect(MobEffects.WEAKNESS) || !m.hasEffect(MobEffects.SLOWNESS)) {
					dung = false;
					mo.append("; ").append(m.getType().toShortString()).append(' ').append(m.getHealth()).append('/').append(m.getMaxHealth());
				}
			}
			kiem("quai sot mat 75 % mau va suy yeu", dung, mo);
			kiem("danh nhanh thi boss ra som o dot 2", p().somKe == false && p().trum != null && p().trum.som, p().trum == null ? "khong co boss" : p().trum.ma);
			kiem("danh nhanh thi manh len", Raid.so.tiLe > 1.05, Raid.so.tiLe);
		});
		doi("boss som ra", 400, () -> Raid.bossDq != null && Raid.bossDq.than() != null);
		lam(() -> {
			Mob b = Raid.bossDq.than();
			float maxSom = b.getMaxHealth();
			double tocSom = b.getAttributeBaseValue(Attributes.MOVEMENT_SPEED);
			var thuong = RaidApi.goi(p().trum.ma, w, b.position(), 0.55, 1, 1, "dqraid.boss"); // cùng chỗ thì tính cùng số người
			Chan.song.add(thuong.than().getUUID());
			double mauTl = maxSom / thuong.than().getMaxHealth();
			double tocTl = tocSom / thuong.than().getAttributeBaseValue(Attributes.MOVEMENT_SPEED);
			thuong.tan();
			kiem("boss som mau it hon va cham hon", mauTl < 0.87 && Math.abs(tocTl - 0.8) < 0.01, "mau x" + mauTl + ", toc x" + tocTl);
			Raid.boQua();
			kiem("dot 3 co boss", p().dot == 3 && p().trum != null && !p().trum.som, "dot " + p().dot);
		});
		for (int dot = 4; dot <= 9; dot++) {
			int d = dot;
			lam(() -> {
				Raid.boQua();
				if (d % 3 == 0) kiem("dot " + d + " co boss", p().dot == d && p().trum != null, "dot " + p().dot);
				if (d == 8) Raid.msEp = 60;
			});
			if (dot == 8) serverNang();
		}
		lam(() -> kiem("quai sot khong don qua tran", Raid.sot.size() <= Raid.tranSong(3) / 3, Raid.sot.size()));
	}

	/** Đợt đông hơn trần: ép số đo nặng thì chỉ thả tới trần đã bớt, hết nặng thì nhả dần chứ không ùa ra. */
	private void serverNang() {
		int day = Raid.tranSong(3), bot = Raid.tranTheoTai(day, 60);
		IntSupplier co = () -> Raid.quai.size() + Raid.sot.size();
		doi("server nang: tha toi tran da bot", 600, () -> co.getAsInt() >= bot);
		cho(60);
		lam(() -> {
			kiem("server nang: dung o tran da bot, phan con lai van cho", co.getAsInt() <= bot && !p().hang.isEmpty(), co.getAsInt() + " con, cho " + p().hang.size());
			Raid.msEp = 0;
		});
		cho(60);
		lam(() -> kiem("het nang 3 giay: moi nha vai con", co.getAsInt() > bot - 2 && co.getAsInt() <= bot + 4, co.getAsInt() + " con"));
		doi("het nang: day lai tran", 600, () -> co.getAsInt() >= day || p().hang.isEmpty());
		lam(() -> Raid.msEp = -1);
	}

	private void bossHetGio() {
		int[] truoc = new int[2];
		doi("boss dot 9 ra", 600, () -> Raid.bossDq != null || Raid.bossMod != null);
		lam(() -> {
			truoc[0] = w.getEntitiesOfClass(ItemEntity.class, new AABB(GIUA).inflate(NUA + 20)).size();
			for (Nguoi n : nguoi) n.getInventory().clearContent();
			p().trum.con = 2;
		});
		cho(10);
		lam(() -> {
			int roi = w.getEntitiesOfClass(ItemEntity.class, new AABB(GIUA).inflate(NUA + 20)).size() - truoc[0];
			int tui = 0;
			for (Nguoi n : nguoi) for (int k = 0; k < n.getInventory().getContainerSize(); k++) if (!n.getInventory().getItem(k).isEmpty()) tui++;
			kiem("tai: raid that bai thi tra the RAID", soTheRaid() == 0, soTheRaid());
			kiem("boss qua 1 ngay thi tu chet, raid that bai", p() == null && Raid.bossDq == null && Raid.bossMod == null && soRaid() == 0, "phien " + (p() != null) + ", quai con " + soRaid());
			kiem("boss het gio khong roi do, khong thuong", roi == 0 && tui == 0, "do roi " + roi + ", o trong tui " + tui);
		});
	}

	private void hetHan() {
		lam(this::batDau);
		doi("tha du", 600, this::daTha);
		lam(() -> {
			kiem("raid thu hai", p().so == 2 && p().han == 24000, p().so);
			giet(Raid.quai.values().iterator().next().m);
			for (Nguoi n : nguoi) n.getInventory().clearContent();
			// người thứ hai góp công rồi thoát
			p().nguoi.get(nguoi.get(1).getStringUUID()).ha = 1;
			vao(1);
			p().tuoi = p().han - 2;
		});
		int[] kc = new int[1];
		cho(5);
		lam(() -> {
			kc[0] = soVat(nguoi.get(0), Items.DIAMOND);
			kiem("het han thi thang va tra thuong", p() == null && soRaid() == 0 && kc[0] > 0, "kim cuong " + kc[0] + ", quai con " + soRaid());
			kiem("nguoi vang duoc no lai", Raid.so.no.containsKey(nguoi.get(1).getStringUUID()) && soVat(nguoi.get(1), Items.DIAMOND) == 0, Raid.so.no.size());
		});
		cho(100);
		lam(() -> {
			kiem("thuong chi tra mot lan", soVat(nguoi.get(0), Items.DIAMOND) == kc[0], soVat(nguoi.get(0), Items.DIAMOND));
			Thuong.traNo(nguoi.get(1));
			int a = soVat(nguoi.get(1), Items.DIAMOND);
			Thuong.traNo(nguoi.get(1));
			kiem("vao lai nhan no dung mot lan", a > 0 && soVat(nguoi.get(1), Items.DIAMOND) == a, a);
			vao(3);
		});
	}

	private void xoaVaNoiLai() {
		var s = w.getServer();
		lam(this::batDau);
		doi("tha du", 600, this::daTha);
		lam(() -> kiem("tai: raid that dang danh thi giu dung 1 the RAID", soTheRaid() == 1, soTheRaid()));
		int[] con = new int[2];
		lam(() -> {
			giet(Raid.quai.values().iterator().next().m);
			con[0] = Raid.quai.size();
			con[1] = p().dot;
			Raid.luu();
			// như tắt server: dọn quái, quên hết, rồi đọc lại từ tệp
			Raid.donSach();
			Raid.so = null;
			Raid.doc();
			kiem("noi lai: dung dot, du so con thieu", p() != null && p().dot == con[1] && p().hang.size() == con[0], p() == null ? "mat" : "dot " + p().dot + ", cho tha " + p().hang.size() + "/" + con[0]);
		});
		doi("tha lai", 600, this::daTha);
		lam(() -> {
			kiem("noi lai: quai ra lai du", Raid.quai.size() == con[0], Raid.quai.size() + "/" + con[0]);
			// đồ mồ côi mang dấu raid
			var e = BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.parse("minecraft:zombie")).create(w, EntitySpawnReason.COMMAND);
			e.setPos(Vec3.atBottomCenterOf(GIUA).add(20, 0, 20));
			e.addTag("dqraid");
			w.addFreshEntity(e);
			con[0] = e.getId();
		});
		cho(3);
		lam(() -> {
			kiem("quai mo coi bi don", w.getEntity(con[0]) == null, "");
			Raid.xoa();
			kiem("tai: go raid thi tra the RAID", soTheRaid() == 0, soTheRaid());
			kiem("xoa sach khong sot", p() == null && soRaid() == 0 && Raid.quai.isEmpty() && Raid.sot.isEmpty() && Chan.song.isEmpty(), "con " + soRaid());
		});
	}

	// ---------- Chuông raid (G3) ----------
	private BlockPos chuong() {
		return GIUA.offset(2, 0, 0);
	}

	private boolean laGd(String gd) {
		return p() != null && p().gd.equals(gd);
	}

	private String gd() {
		return p() == null ? (Raid.so.sang ? "SANG" : "NGU") : p().gd + " " + p().dem;
	}

	private void veChoCu() {
		dungIm(nguoi.get(0), 0, 0);
		dungIm(nguoi.get(1), 6, 6);
		dungIm(nguoi.get(2), -7, -7);
	}

	private void xoaTin() {
		for (Nguoi n : nguoi) n.tin.clear();
	}

	private Raid.Nguoi so(int i) {
		return p().nguoi.computeIfAbsent(nguoi.get(i).getStringUUID(), k -> new Raid.Nguoi());
	}

	private void bamChuong(Nguoi n) {
		UseBlockCallback.EVENT.invoker().interact(n, w, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(chuong()), Direction.WEST, chuong(), false));
	}

	private int kimCuong(int i) {
		return soVat(nguoi.get(i), Items.DIAMOND);
	}

	private void chuongSang() {
		var s = w.getServer();
		int[] dem = new int[2];
		lam(() -> {
			Raid.xoa();
			Raid.ngayEp = -1;
			Raid.homNayEp = 28;
			CongTac.dat("g3", true);
			CongTac.dat("g3.danhtiep", true);
			Chuong.guiTin = discord::add;
			discord.clear();
			doiTrangThai.clear();
			vao(3);
			veChoCu();
			dat(2, 0, 0, Blocks.BELL.defaultBlockState());
			// sổ của bản cũ, đang dở một raid
			Raid.so = new Raid.So();
			Files.writeString(Raid.tep, "{\"kXong\":2,\"soRaid\":3,\"tiLe\":1.2,\"no\":{\"x\":{\"dot\":5,\"phan\":0.5}},\"phien\":{\"gd\":\"DANH\",\"so\":3,\"dot\":4,\"han\":72000,\"tuoi\":100,\"hang\":[\"minecraft:zombie\"],\"nguoi\":{}}}");
			Raid.doc();
			Thuong.No no = Raid.so.no.get("x");
			kiem("doc duoc so cu", p() != null && !p().chuong && p().dot == 4 && Raid.so.soRaid == 3 && Raid.so.tiLe == 1.2 && no.dot() == 5 && no.tu() == 0 && !no.moi() && Raid.so.ngayXong == Raid.CHUA, no);
			Chuong.lenBan(s);
			kiem("len ban: bo raid cu do, cho chuong sang san", p() == null && Raid.so.ngayXong == 12, "phien " + (p() != null) + ", ngayXong " + Raid.so.ngayXong);
		});
		cho(45);
		lam(() -> {
			kiem("chuong sang ngay khi len ban, Discord dung mot tin", Raid.so.sang && dqraid.RaidApi.chuongSang() && discord.size() == 1 && doiTrangThai.contains("NGU>SANG"), discord.size() + " tin, " + doiTrangThai);
			Raid.so = new Raid.So();
			Raid.so.ngayXong = 28; // raid vừa xong ở ngày 28
			discord.clear();
			Raid.homNayEp = 30;
			Raid.ngayEp = 1000; // đổi mốc /dokho không được làm chuông đổi
		});
		cho(45);
		lam(() -> {
			kiem("rung ngay 28 thi ngay 30 chuong khong sang (du doi moc dokho)", !Raid.so.sang && !Chuong.rung(nguoi.get(0)) && p() == null, gd());
			var o = JsonParser.parseString(Raid.trangThai(s, null).toString()).getAsJsonObject();
			kiem("trang thai cho trang quan tri", o.get("chuong").getAsString().equals("NGU") && o.get("ngayKe").getAsLong() == 1008, "chuong " + o.get("chuong") + ", ngayNay " + o.get("ngayNay") + ", ngayKe " + o.get("ngayKe"));
			Raid.ngayEp = -1;
			Raid.homNayEp = 37;
		});
		cho(45);
		lam(() -> {
			kiem("ngay 37 (du 9 ngay) chua sang", !Raid.so.sang, gd());
			Raid.homNayEp = 38;
		});
		cho(45);
		lam(() -> {
			kiem("ngay 38 (du 10 ngay) thi sang", Raid.so.sang && discord.size() == 1, discord.size() + " tin");
			Raid.homNayEp = 75; // bỏ quên rất lâu: không cộng dồn
		});
		cho(200);
		lam(() -> {
			kiem("chuong doi mai, khong tu danh, khong bao lai", Raid.so.sang && p() == null && discord.size() == 1, gd() + ", " + discord.size() + " tin");
			Raid.luu();
			Raid.so = null;
			Raid.doc();
			kiem("tat bat lai khi dang sang van sang", Raid.so.sang && Raid.so.ngayXong == 28, gd());
			// đặt chuông bằng lệnh op tại chỗ đang nhìn
			Nguoi n = nguoi.get(0);
			n.lookAt(EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(chuong()).add(0, -0.1, 0));
			s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withEntity(n).withSuppressedOutput(), "dqraid chuong");
			kiem("/dqraid chuong dat chuong dang nhin", Raid.so.chuong != null && Raid.so.chuong.o().equals(chuong()), Raid.so.chuong);
			n.lookAt(EntityAnchorArgument.Anchor.EYES, n.getEyePosition().add(0, 5, 0));
			s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withEntity(n).withSuppressedOutput(), "dqraid chuong");
			kiem("/dqraid chuong nhin len troi thi khong doi", Raid.so.chuong != null && Raid.so.chuong.o().equals(chuong()), Raid.so.chuong);
			kiem("chi chuong da dang ky moi tinh", Chuong.laChuong(w, chuong()) && !Chuong.laChuong(w, chuong().above()), "");
			dungIm(n, 40, 0);
			kiem("dung xa chuong thi khong rung duoc", !Chuong.rung(n) && p() == null, gd());
			// một mình
			vao(1);
			veChoCu();
			xoaTin();
			kiem("mot minh: rung lan dau chi hoi lai", Chuong.rung(n) && p() == null && !n.tin.isEmpty(), gd());
		});
		for (int i = 0; i < 15; i++) {
			cho(4);
			lam(() -> Chuong.rung(nguoi.get(0))); // giữ chuột
		}
		lam(() -> kiem("giu chuot khong tinh la rung lan hai", p() == null, gd()));
		cho(230);
		lam(() -> {
			Chuong.rung(nguoi.get(0));
			kiem("qua 10 giay thi phai rung lai tu dau", p() == null, gd());
		});
		cho(30);
		lam(() -> {
			Chuong.rung(nguoi.get(0));
			kiem("mot minh: rung lan hai trong 10 giay thi dem lui 2 phut", laGd("BAO") && p().dem == 2400 && p().chuong, gd());
			Raid.xoa();
			Raid.so.ngayXong = 28;
		});
	}

	private void rungVaDemLui() {
		var s = w.getServer();
		int[] dem = new int[2];
		cho(45);
		lam(() -> {
			vao(3);
			veChoCu();
			nguoi.get(2).setPos(Vec3.atBottomCenterOf(GIUA).add(300, 0, 0));
			xoaTin();
			discord.clear();
			doiTrangThai.clear();
			bamChuong(nguoi.get(0));
		});
		cho(3);
		lam(() -> {
			kiem("chuot phai vao chuong thi dem lui", laGd("BAO") && p().dem > 2390 && dqraid.RaidApi.dangBao() && doiTrangThai.equals(List.of("SANG>BAO")), gd() + " " + doiTrangThai);
			kiem("nguoi o nha thay Toi can cu va De sau", nguoi.get(1).nut().equals(List.of("/dq cancu", "/dq desau")), nguoi.get(1).nut());
			kiem("nguoi o xa chi thay Toi can cu", nguoi.get(2).nut().equals(List.of("/dq cancu")), nguoi.get(2).nut());
			kiem("moi tin mang qt:hien", nguoi.stream().flatMap(n -> n.tin.stream()).allMatch(c -> "qt:hien".equals(c.getStyle().getInsertion())), "");
			LenhChoi.chay(nguoi.get(2), "dq desau");
			kiem("nguoi o xa khong De sau duoc", laGd("BAO"), gd());
			LenhChoi.chay(nguoi.get(1), "dq desau");
			kiem("De sau: ve lai chuong sang, khong gui them Discord", p() == null && Raid.so.sang && discord.isEmpty() && doiTrangThai.getLast().equals("BAO>SANG"), gd() + " " + doiTrangThai);
			xoaTin();
			bamChuong(nguoi.get(0));
			kiem("da De sau thi lan nay khong thay nut", nguoi.get(1).nut().equals(List.of("/dq cancu")), nguoi.get(1).nut());
			LenhChoi.chay(nguoi.get(1), "dq desau");
			kiem("moi nguoi De sau mot lan moi tran", laGd("BAO"), gd());
			p().dem = 1500;
			Raid.luu();
			Raid.so = null;
			Raid.doc();
			kiem("tat bat giua 2 phut cho: dem tiep", laGd("BAO") && p().chuong && p().dem == 1500 && Raid.so.deSau.size() == 1, gd() + " " + Raid.so.deSau.size());
			truocKhiToi.clear();
			LenhChoi.chay(nguoi.get(2), "dq cancu");
		});
		cho(10);
		lam(() -> {
			double xa = nguoi.get(2).position().distanceTo(Vec3.atCenterOf(chuong()));
			kiem("Toi can cu dua ve canh chuong, co bao cho ham nghe", xa < 6 && truocKhiToi.equals(List.of(nguoi.get(2).getUUID())), "cach chuong " + Math.round(xa * 10) / 10.0);
		});
		// chuông ở chunk chưa nạp: phải nạp nền rồi mới đi. Cách 2000 khối có thể là biển
		// và game từ chối đưa người xuống nước, nên phải lát sàn dưới chuông trước rồi thả chunk cho gỡ khỏi bộ nhớ.
		chuongXa();
		lam(() -> {
			kiem("chunk dich chua nap", w.getChunkSource().getChunkNow(xaNha().getX() >> 4, xaNha().getZ() >> 4) == null, "");
			nguoi.get(2).tin.clear();
			dqraid.RaidApi.toiCanCu(nguoi.get(2));
		});
		cho(100);
		lam(() -> {
			Nguoi n = nguoi.get(2);
			BlockPos dich = GIUA.offset(2000, 0, 0);
			kiem("Toi can cu nap chunk roi moi dua di", n.blockPosition().distManhattan(dich) <= 2 && !w.getBlockState(n.blockPosition().below()).isAir(),
				n.blockPosition().toShortString() + ", dich " + dich.toShortString() + " duoi " + w.getBlockState(dich.below()) + ", gd " + gd() + ", tick " + w.getServer().getTickCount() + ", tin " + n.tin.stream().map(Component::getString).toList());
			dqraid.RaidApi.datChuong(w, chuong());
			dem[0] = Raid.so.soRaid;
			for (int i = 0; i < 3; i++) nguoi.get(i).setPos(Vec3.atBottomCenterOf(GIUA).add(300 + i, 0, 0));
			p().dem = 2;
		});
		cho(5);
		lam(() -> {
			kiem("het 2 phut khong ai o nha thi ve chuong sang, khong mat luot", p() == null && Raid.so.sang && Raid.so.soRaid == dem[0] && Raid.so.ngayXong == 28, gd() + " soRaid " + Raid.so.soRaid);
			truocKhiToi.clear();
			LenhChoi.chay(nguoi.get(2), "dq cancu");
			kiem("dq cancu chi mo trong 2 phut sau khi rung", truocKhiToi.isEmpty(), "");
			kiem("luc chuong sang chua co tran gan", !dqraid.RaidApi.coTranGan(w, GIUA), "");
			veChoCu();
			CongTac.dat("g3", false);
			bamChuong(nguoi.get(0));
			kiem("tat g3: chuong khong sang, rung khong co gi", p() == null && !dqraid.RaidApi.chuongSang() && !dqraid.RaidApi.rung(nguoi.get(0)) && !dqraid.RaidApi.toiCanCu(nguoi.get(2)) && Raid.so.sang, gd());
			CongTac.dat("g3", true);
		});
	}

	/** Chu kỳ tăng dần 10, 12, 14... (trần 30); gỡ tay trả lại số raid, thua thì không. */
	private void chuKyTang() {
		var s = w.getServer();
		Raid.So[] soCu = new Raid.So[1];
		long[] homCu = new long[1];
		int[] cu = new int[3];
		lam(() -> {
			Raid.xoa();
			soCu[0] = Raid.so;
			homCu[0] = Raid.homNayEp;
			cu[0] = CauHinh.chuKy;
			cu[1] = CauHinh.chuKyThem;
			cu[2] = CauHinh.chuKyTran;
			CauHinh.chuKy = 10;
			CauHinh.chuKyThem = 2;
			CauHinh.chuKyTran = 30;
			CongTac.dat("g3", true);
			Chuong.guiTin = discord::add;
			List<Integer> co = java.util.stream.IntStream.of(0, 1, 2, 5, 10, 11, 50).map(CauHinh::chuKyCua).boxed().toList();
			kiem("chu ky: raid 0, 1, 2, 5, 10, 11, 50", co.equals(List.of(10, 12, 14, 20, 30, 30, 30)), co);
			CauHinh.chuKyTran = 0;
			kiem("chu ky: tran 0 la khong tran", CauHinh.chuKyCua(50) == 110, CauHinh.chuKyCua(50));
			CauHinh.chuKyTran = 30;
			CauHinh.chuKy = 40;
			kiem("chu ky: tran thap hon muc goc thi giu muc goc", CauHinh.chuKyCua(5) == 40, CauHinh.chuKyCua(5));
			CauHinh.chuKy = 10;
			Raid.so = new Raid.So();
			Raid.homNayEp = 500;
			Raid.ngayEp = 57;
			for (int[] ca : new int[][] {{5, 19, 0}, {5, 20, 1}, {0, 9, 0}, {0, 10, 1}}) {
				Raid.so.soRaid = ca[0];
				Raid.so.sang = false;
				Raid.so.ngayXong = 500 - ca[1];
				Chuong.xet(s);
				kiem("chuong sau raid " + ca[0] + ", qua " + ca[1] + " ngay thi " + (ca[2] == 1 ? "sang" : "chua sang"), Raid.so.sang == (ca[2] == 1), gd());
			}
			Raid.so.soRaid = 5;
			Raid.so.sang = false;
			Raid.so.ngayXong = 495;
			Chuong.xet(s);
			kiem("ngay ke theo chu ky tang", Chuong.ngayKe(s) == 57 + 15, Chuong.ngayKe(s));
			kiem("lich cu van chia theo chu ky goc", Raid.so.kXong == 5, Raid.so.kXong);
			Raid.ngayEp = -1;
			vao(3);
			veChoCu();
			Raid.so.soRaid = 4;
			String loi = Raid.batDauTay(s);
			kiem("tha tay raid so 5", loi == null && Raid.so.soRaid == 5, loi + ", soRaid " + Raid.so.soRaid);
		});
		cho(5);
		lam(() -> {
			Raid.so.ngayXong = 0;
			Raid.so.deSau.put(nguoi.get(0).getStringUUID(), 5); // đã bấm Để sau cho trận số 5 đang đánh
			Raid.so.deSau.put(nguoi.get(1).getStringUUID(), 3); // lượt của trận cũ không liên quan
			lenhMc("dqraid xoa");
			kiem("go tay giua luc danh thi tra lai so", p() == null && Raid.so.soRaid == 4 && Raid.so.ngayXong == 500, "soRaid " + Raid.so.soRaid + ", ngayXong " + Raid.so.ngayXong);
			kiem("go tay: tran danh lai thi duoc bam De sau lai, luot cua tran khac giu nguyen", !Raid.so.deSau.containsKey(nguoi.get(0).getStringUUID()) && Raid.so.deSau.getOrDefault(nguoi.get(1).getStringUUID(), 0) == 3, Raid.so.deSau);
			Raid.batDauTay(s);
			xoaTin();
			p().tuoi = p().han - 2;
			p().vang = p().han;
		});
		cho(5);
		lam(() -> {
			kiem("thua thi van tinh la mot raid", p() == null && Raid.so.soRaid == 5, gd() + " soRaid " + Raid.so.soRaid);
			kiem("raid xong bao so ngay cho", nguoi.get(0).tin.stream().anyMatch(c -> c.getString().contains("sáng lại sau 20 ngày")), nguoi.get(0).tin.stream().map(Component::getString).toList());
			Raid.xoa();
			Raid.so = soCu[0];
			Raid.homNayEp = homCu[0];
			CauHinh.chuKy = cu[0];
			CauHinh.chuKyThem = cu[1];
			CauHinh.chuKyTran = cu[2];
		});
	}

	private static BlockPos xaNha() {
		return GIUA.offset(2000, 0, 0);
	}

	/** Đăng ký chuông ở một chunk đã lát sàn rồi thả cho gỡ khỏi bộ nhớ. */
	private void chuongXa() {
		int cx = xaNha().getX() >> 4, cz = xaNha().getZ() >> 4;
		lam(() -> {
			w.setChunkForced(cx, cz, true);
			for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) w.setBlock(xaNha().offset(x, -1, z), Blocks.STONE.defaultBlockState(), 2 | 16);
			w.setChunkForced(cx, cz, false);
		});
		doi("chunk dich duoc go khoi bo nho", 600, () -> w.getChunkSource().getChunkNow(cx, cz) == null);
		lam(() -> dqraid.RaidApi.datChuong(w, xaNha()));
	}

	// ---------- Gục (mod Hardcore Revival): còn isAlive, không ăn đòn ----------
	private void ngaHet(boolean guc) {
		for (int i = 0; i < 3; i++) if (!Guc.ep(nguoi.get(i), guc)) throw new IllegalStateException("khong doi duoc trang thai guc");
	}

	/** Đang gục thì không giữ nhà, không làm mồi; cả nhóm gục thì đúng như không còn ai. */
	private void guc() {
		long[] v = new long[2];
		int[] dem = new int[1];
		lam(() -> {
			Raid.xoa();
			Raid.ngayEp = -1;
			Raid.homNayEp = 300;
			CongTac.dat("g3", true);
			CongTac.dat("g3.danhtiep", true);
			Chuong.guiTin = discord::add;
			vao(3);
			veChoCu();
			dat(2, 0, 0, Blocks.BELL.defaultBlockState());
			dqraid.RaidApi.datChuong(w, chuong());
			ngaHet(true);
			ngaHet(false);
		});
		moTran();
		lam(() -> {
			// hai người gục đứng giữa đám quái, người còn đứng ở góc: quái (tắt AI để chỉ raid chọn mồi) phải nhắm người còn đứng
			Guc.ep(nguoi.get(0), true);
			Guc.ep(nguoi.get(2), true);
			for (Raid.Con c : Raid.quai.values()) {
				c.m.setNoAi(true);
				c.m.setTarget(null);
			}
		});
		cho(45);
		lam(() -> {
			List<String> lac = Raid.quai.values().stream().map(c -> c.m).filter(m -> m.getTarget() != nguoi.get(1)).map(m -> m.getType().toShortString() + " -> " + m.getTarget()).toList();
			kiem("guc: ca dam quai nham nguoi con dung", !Raid.quai.isEmpty() && lac.isEmpty(), Raid.quai.size() + " con, khong nham " + lac);
			// đêm trăng máu mod ssbm cứ chỉ vào người gần nhất, dù đang gục
			for (Raid.Con c : Raid.quai.values()) c.m.setTarget(nguoi.get(0));
			kiem("guc: mod khac chi vao nguoi guc thi quai giu muc tieu cu", Raid.quai.values().stream().allMatch(c -> c.m.getTarget() == nguoi.get(1)), "");
			v[0] = p().vang;
		});
		cho(65);
		lam(() -> {
			kiem("guc: con mot nguoi dung thi van tinh la co nguoi giu nha", p().vang == v[0], v[0] + " -> " + p().vang);
			ngaHet(true);
			dem[0] = Raid.quai.size();
			p().tong = 100000;
			p().hang = new ArrayList<>(List.of("minecraft:zombie", "minecraft:zombie", "minecraft:zombie"));
			Raid.Trum t = new Raid.Trum();
			t.ma = RaidApi.ma().getFirst();
			p().trum = t;
		});
		cho(65);
		lam(() -> {
			kiem("guc: ca nhom guc thi tinh la khong ai giu nha", p().vang >= v[0] + 40, v[0] + " -> " + p().vang);
			kiem("guc: ca nhom guc thi khong tha them quai, khong tha boss", p().hang.size() == 3 && Raid.quai.size() == dem[0] && p().trum.canGoi && Raid.bossDq == null, "cho " + p().hang.size() + ", boss " + (Raid.bossDq != null));
			Guc.ep(nguoi.get(1), false);
		});
		doi("guc: co nguoi day thi quai va boss ra tiep", 300, () -> p().hang.isEmpty() && Raid.bossDq != null);
		lam(() -> {
			Raid.tanBoss();
			p().trum = null;
			p().choDot = 100000; // đứng yên ở đợt này
			p().tuoi = p().han - 1200;
			p().vang = 0;
		});
		cho(5);
		lam(() -> {
			LenhChoi.chay(nguoi.get(0), "dq danhtiep");
			kiem("guc: nguoi guc khong bo phieu duoc", p().hoi && p().phieu.isEmpty(), p().phieu);
			LenhChoi.chay(nguoi.get(1), "dq danhtiep");
			kiem("guc: qua nua so nguoi con dung la du phieu", p().them == Raid.NGAY, "them " + p().them);
			// cả nhóm gục vài giây cuối, vừa đủ làm thời gian vắng vượt nửa trận
			p().them = 0;
			ngaHet(true);
			p().tuoi = p().han - 45;
			p().vang = p().han / 2 - 20;
			dem[0] = thangNghe.size();
		});
		cho(60);
		lam(() -> {
			kiem("guc: ca nhom guc qua nua tran thi thua nhu khong ai giu nha", p() == null && thangNghe.size() == dem[0], gd() + ", su kien thang " + (thangNghe.size() - dem[0]));
			ngaHet(false);
			veChoCu();
			Raid.so.ngayXong = Raid.homNay(w.getServer()) - CauHinh.chuKyCua(Raid.so.soRaid);
		});
		cho(45);
		lam(() -> {
			bamChuong(nguoi.get(0));
			nguoi.get(1).setPos(Vec3.atBottomCenterOf(GIUA).add(300, 0, 0));
			nguoi.get(2).setPos(Vec3.atBottomCenterOf(GIUA).add(302, 0, 0));
			Guc.ep(nguoi.get(0), true);
			Guc.ep(nguoi.get(2), true);
			xoaTin();
			Vec3 cu = nguoi.get(2).position();
			boolean di = dqraid.RaidApi.toiCanCu(nguoi.get(2));
			kiem("guc: Toi can cu bi tu choi, co cau bao", laGd("BAO") && !di && nguoi.get(2).position().equals(cu) && nguoi.get(2).tin.stream().anyMatch(c -> c.getString().equals(Guc.CHUA_DUNG)), gd() + " " + nguoi.get(2).tin);
			Guc.ep(nguoi.get(2), false);
		});
		chuongXa();
		Vec3[] cho = new Vec3[1];
		lam(() -> {
			cho[0] = nguoi.get(2).position();
			boolean di = dqraid.RaidApi.toiCanCu(nguoi.get(2));
			Guc.ep(nguoi.get(2), true); // gục trong lúc đợi nạp chunk
			kiem("guc: dang doi nap cho den", di && laGd("BAO"), gd());
		});
		cho(100);
		lam(() -> {
			kiem("guc trong luc doi nap thi khong bi keo di", nguoi.get(2).position().equals(cho[0]), nguoi.get(2).blockPosition().toShortString());
			dqraid.RaidApi.datChuong(w, chuong());
			p().dem = 2;
		});
		cho(5);
		lam(() -> {
			kiem("guc: het 2 phut ma o nha chi co nguoi guc thi ve chuong sang", p() == null && Raid.so.sang, gd());
			ngaHet(false);
			veChoCu();
			Raid.xoa();
		});
	}

	// ---------- Lỗi và phản hồi tối 25/12 ----------
	private int demLoai(net.minecraft.world.entity.EntityType<?> loai) {
		int n = 0;
		for (Entity e : w.getAllEntities()) if (e.getType() == loai && !e.isRemoved() && !(e instanceof LivingEntity l && l.isDeadOrDying())) n++;
		return n;
	}

	private void giuChunk(boolean giu) {
		int cr = (NUA >> 4) + 1;
		for (int x = -cr; x <= cr; x++) for (int z = -cr; z <= cr; z++) w.setChunkForced((GIUA.getX() >> 4) + x, (GIUA.getZ() >> 4) + z, giu);
	}

	/** Phiên số 5 đứng yên ở một đợt, chỉ thả đúng những con này. */
	private void phienRieng(int soNguoi, String... ds) {
		Raid.xoa();
		vao(soNguoi);
		veChoCu();
		batDau();
		p().so = 5;
		p().han = Long.MAX_VALUE / 2;
		p().trum = null;
		p().luat = "";
		p().dot = 1;
		p().choDot = 0;
		p().hang = new ArrayList<>(List.of(ds));
		p().tong = 1000;
	}

	/** Máu mất của người này sau một đòn cận chiến của con kia. */
	private float don(Nguoi n, Entity m) {
		n.mat = 0;
		n.hurtServer(w, w.damageSources().mobAttack((LivingEntity) m), 6);
		return n.mat;
	}

	private void chet(Nguoi n) {
		Raid.khiChet(n, w.damageSources().generic());
	}

	private void moi() {
		donRac();
		capNhatChunk();
		hangNguyHiem();
		liDon();
		lam(() -> {
			Raid.xoa();
			CauHinh.doc();
			CauHinh.vung = List.of(new CauHinh.Vung("minecraft:overworld", GIUA.getX() - 14, GIUA.getZ() - 8, GIUA.getX() + 14, GIUA.getZ() + 8));
			vao(3);
			veChoCu();
		});
	}

	/** 18:31:41: slime mồ côi đang chết bị dọn thì tách con ngay giữa vòng duyệt, ConcurrentModificationException huỷ cả raid. */
	private void donRac() {
		lam(() -> phienRieng(1, "minecraft:zombie"));
		cho(20);
		Entity[] vet = new Entity[2];
		lam(() -> {
			for (int i = 0; i < 2; i++) { // con 0 bị đánh rơi khỏi vai giữa đòn của quái raid; con 1 đã dính dấu raid từ bản trước
				var v = net.minecraft.world.entity.EntityTypes.PARROT.create(w, EntitySpawnReason.COMMAND);
				v.setPos(Vec3.atBottomCenterOf(GIUA).add(18, 0, i * 2));
				v.setPersistenceRequired();
				v.tame(nguoi.getFirst());
				if (i == 1) v.addTag(Chan.DO);
				Entity cu = i == 0 ? Chan.tac(Raid.quai.values().iterator().next().m) : null;
				w.addFreshEntity(v);
				if (i == 0) Chan.xong(cu);
				vet[i] = v;
			}
			kiem("vet cua nguoi choi: khong mang dau raid", !Chan.cuaRaid(vet[0]) && !Chan.cuaRaid(vet[1]), vet[0].entityTags() + " " + vet[1].entityTags());
			vet[1].addTag(Chan.DO);
		});
		lam(() -> {
			for (int i = 0; i < 6; i++) { // như con đang chết thì chunk gỡ nạp, lúc nạp lại không còn trong sổ
				var x = net.minecraft.world.entity.EntityTypes.SLIME.create(w, EntitySpawnReason.COMMAND);
				x.setSize(4, true);
				x.setPos(Vec3.atBottomCenterOf(GIUA).add(20 + i * 3, 0, 20));
				x.addTag(Chan.THE);
				w.addFreshEntity(x);
				x.setHealth(0); // sau khi vào thế giới: mod nâng cấp quái đặt lại máu lúc nạp
			}
			kiem("don: co slime dang chet cho don", Chan.huy.size() == 6 && Chan.huy.stream().allMatch(e -> ((LivingEntity) e).isDeadOrDying()), Chan.huy.size());
		});
		cho(3);
		lam(() -> kiem("don: slime tach con giua luc don thi raid van chay, don het", p() != null && Chan.huy.isEmpty() && demLoai(net.minecraft.world.entity.EntityTypes.SLIME) == 0, gd() + ", slime " + demLoai(net.minecraft.world.entity.EntityTypes.SLIME)));
		lam(() -> {
			if (p() == null) phienRieng(1, "minecraft:zombie");
			for (int i = 0; i < 4; i++) {
				var x = net.minecraft.world.entity.EntityTypes.SLIME.create(w, EntitySpawnReason.COMMAND);
				x.setSize(4, true);
				x.setPos(Vec3.atBottomCenterOf(GIUA).add(20 + i * 3, 0, 20));
				x.addTag(Chan.THE);
				Chan.song.add(x.getUUID());
				Raid.quai.put(x.getUUID(), new Raid.Con(x, "minecraft:slime", false));
				w.addFreshEntity(x);
				if (i > 0) giet(x); // đang nằm chờ hết hoạt cảnh chết
				else x.setHealth(0); // chết mà sổ chưa kịp biết: tách con thì doiXac sửa sổ giữa vòng xoá
			}
			String loi = "";
			try {
				Raid.xoa();
			} catch (RuntimeException e) {
				loi = e.toString();
			}
			kiem("ket thuc luc slime dang chet: khong nem loi", loi.isEmpty(), loi);
			kiem("vet cua nguoi choi: het raid van con", !vet[0].isRemoved() && !vet[1].isRemoved() && !Chan.cuaRaid(vet[1]), vet[0].isRemoved() + " " + vet[1].isRemoved());
			for (Entity v : vet) v.discard();
		});
		cho(5);
		lam(() -> kiem("ket thuc luc slime dang chet: khong con nao tach ra o lai", soRaid() == 0 && demLoai(net.minecraft.world.entity.EntityTypes.SLIME) == 0, soRaid() + " con mang dau raid, " + demLoai(net.minecraft.world.entity.EntityTypes.SLIME) + " slime"));
	}

	/** Đánh một mình, nằm ở màn hình chết: không còn ai trong thế giới nên chunk gỡ nạp. */
	private void vangChunk() {
		lam(() -> {
			vao(0);
			giuChunk(false);
		});
		doi("ca bay bi cat theo chunk", 1200, () -> Raid.quai.values().stream().allMatch(c -> c.m.isRemoved()));
		cho(10);
	}

	private void veLai() {
		lam(() -> {
			giuChunk(true);
			vao(1);
		});
		doi("chunk nap lai", 600, () -> w.areEntitiesLoaded(new net.minecraft.world.level.ChunkPos(GIUA.getX() >> 4, GIUA.getZ() >> 4).pack()));
		cho(100);
	}

	private void capNhatChunk() {
		List<UUID> cu = new ArrayList<>(); // chỉ đếm husk: husk con đôi khi ra kèm con gà để cưỡi, gà cũng mang dấu raid mà không có trong sổ đợt
		String[] nam = {"minecraft:husk", "minecraft:husk", "minecraft:husk", "minecraft:husk", "minecraft:husk"};
		// con được gọi thêm (không có trong sổ đợt) cũng phải qua được lượt chunk cất rồi nạp: lỗ ở Chan.khiNap thấy từ mã lúc làm 1.4.0
		String wd = BeQuai.WARDEN;
		var loaiWd = net.minecraft.world.entity.EntityTypes.WARDEN;
		UUID[] goi = new UUID[3];
		lam(() -> phienRieng(1, nam));
		doi("tha 5 con", 300, () -> Raid.quai.size() == 5);
		lam(() -> {
			for (Raid.Con c : Raid.quai.values()) {
				c.m.setNoAi(true);
				c.m.setHealth(5);
				cu.add(c.m.getUUID());
			}
			goi[0] = goiThem();
		});
		cho(3);
		lam(() -> kiem("con goi them: vao so, tinh vao tran", Chan.keoCua(goi[0]) != null && Raid.dangSong(wd) == 1 && demLoai(loaiWd) == 1, "dang song " + Raid.dangSong(wd) + ", trong the gioi " + demLoai(loaiWd)));
		vangChunk();
		doi("con goi them bi cat theo chunk", 600, () -> w.getEntity(goi[0]) == null);
		lam(() -> kiem("con goi them nam trong chunk da cat: van tinh vao tran", Raid.dangSong(wd) == 1, "dang song " + Raid.dangSong(wd)));
		veLai();
		lam(() -> {
			Entity moi = w.getEntity(goi[0]);
			kiem("con goi them nap lai: so nhan than moi, van tinh vao tran, khong bi don", moi != null && !moi.isRemoved() && Chan.keoCua(goi[0]) == moi && Raid.dangSong(wd) == 1 && demLoai(loaiWd) == 1,
				"than " + (moi == null ? "mat" : moi == Chan.keoCua(goi[0]) ? "moi" : "cu") + ", dang song " + Raid.dangSong(wd) + ", trong the gioi " + demLoai(loaiWd));
			kiem("con goi them nap lai: qua dot thi rut lui", Chan.boKeo() == 1, "");
		});
		cho(3);
		lam(() -> {
			kiem("con goi them da rut: roi the gioi, het tinh vao tran", demLoai(loaiWd) == 0 && Raid.dangSong(wd) == 0, demLoai(loaiWd) + " warden, dang song " + Raid.dangSong(wd));
			goi[1] = goiThem();
		});
		cho(3);
		lam(() -> {
			List<Float> mau = Raid.quai.values().stream().map(c -> c.m.getHealth()).toList();
			kiem("chet mot minh, chunk go nap roi nap lai: van dung bay cu, mau cu, khong nhan doi", new ArrayList<>(Raid.quai.keySet()).containsAll(cu) && Raid.quai.size() == 5 && demLoai(net.minecraft.world.entity.EntityTypes.HUSK) == 5
				&& mau.stream().allMatch(x -> x <= 5.01f) && Raid.quai.values().stream().allMatch(c -> !c.m.isRemoved() && w.getEntity(c.m.getUUID()) == c.m), "trong so " + Raid.quai.size() + " (cu " + Raid.quai.keySet().stream().filter(cu::contains).count() + "), trong the gioi " + demLoai(net.minecraft.world.entity.EntityTypes.HUSK) + ", mau " + mau);
			CauHinh.doiNapLai = 2;
			vao(1);
			giuChunk(false);
		});
		doi("mai khong nap lai thi xep hang tha con khac", 1200, () -> p() != null && Raid.quai.keySet().stream().noneMatch(cu::contains));
		doi("con goi them thu hai bi cat theo chunk", 600, () -> w.getEntity(goi[1]) == null);
		lam(() -> {
			kiem("qua dot luc con goi them nam trong chunk da cat: gach ten, het tinh vao tran", Chan.boKeo() == 1 && Raid.dangSong(wd) == 0 && !Chan.song.contains(goi[1]), "dang song " + Raid.dangSong(wd));
			giuChunk(true);
			CauHinh.doiNapLai = 10;
		});
		cho(200);
		lam(() -> kiem("con goi them da gach ten luc vang: nap lai thi bi don", demLoai(loaiWd) == 0 && w.getEntity(goi[1]) == null, demLoai(loaiWd) + " warden"));
		lam(() -> kiem("con cu nap lai sau khi da co con thay thi bi don", Raid.quai.size() + p().hang.size() == 5 && demLoai(net.minecraft.world.entity.EntityTypes.HUSK) == Raid.quai.size() && Raid.quai.keySet().stream().noneMatch(cu::contains), "trong so " + Raid.quai.size() + ", cho " + p().hang.size() + ", trong the gioi " + demLoai(net.minecraft.world.entity.EntityTypes.HUSK)));
		// con được gọi thêm vắng theo chunk quá doiNapLai giây thì thôi giữ chỗ trong trần loài (không thì một con bay khỏi vùng nạp chiếm chỗ tới hết raid)
		doi("con quai raid de goi them lan ba", 400, () -> !Raid.quai.isEmpty());
		lam(() -> goi[2] = Raid.quai.isEmpty() ? null : goiThem());
		cho(3);
		vangChunk();
		doi("con goi them thu ba bi cat theo chunk", 600, () -> goi[2] != null && w.getEntity(goi[2]) == null);
		lam(() -> {
			CauHinh.doiNapLai = 2;
			kiem("con goi them vua vang: con giu cho trong tran", Raid.dangSong(wd) == 1 && Chan.song.contains(goi[2]), "dang song " + Raid.dangSong(wd));
		});
		cho(60);
		lam(() -> {
			kiem("con goi them vang qua han: thoi giu cho, gach ten", Raid.dangSong(wd) == 0 && !Chan.song.contains(goi[2]) && Chan.keoCua(goi[2]) == null, "dang song " + Raid.dangSong(wd));
			CauHinh.doiNapLai = 10;
		});
		lam(Raid::xoa);
		veLai();
		lam(() -> kiem("raid xong luc quai nam trong chunk go nap: nap lai thi bi don", soRaid() == 0 && demLoai(net.minecraft.world.entity.EntityTypes.HUSK) == 0, soRaid() + " con mang dau raid"));
	}

	/** Một con Warden do quái raid gọi thêm (như tinh anh Runeforged gọi đồng loại): mang dấu raid, không nằm trong sổ đợt. Đứng im, gần giữa sân. */
	private UUID goiThem() {
		Mob me = Raid.quai.values().iterator().next().m;
		Entity cu = Chan.tac(me);
		var them = net.minecraft.world.entity.EntityTypes.WARDEN.create(w, EntitySpawnReason.REINFORCEMENT);
		them.setPos(Vec3.atBottomCenterOf(GIUA).add(8, 0, 8));
		them.setNoAi(true);
		them.setPersistenceRequired();
		w.addFreshEntity(them);
		Chan.xong(cu);
		return them.getUUID();
	}

	private void hangNguyHiem() {
		String wd = BeQuai.WARDEN, rv = "minecraft:ravager";
		var loai = net.minecraft.world.entity.EntityTypes.WARDEN;
		var g = net.minecraft.util.RandomSource.create(7);
		lam(() -> {
			int mot = 0, hai = 0, nhieu = 0, trumMot = 0, trumHai = 0;
			Raid.Phien p = new Raid.Phien();
			p.so = 5;
			p.dot = 8;
			for (int i = 0; i < 300; i++) {
				mot += (int) BeQuai.chon(5, 8, 25, 1, g).stream().filter(wd::equals).count();
				int n = (int) BeQuai.chon(5, 8, 25, 2, g).stream().filter(wd::equals).count();
				hai += n;
				if (n > 1) nhieu++;
				for (int k = 1; k <= 2; k++) {
					Raid.Trum t = new Raid.Trum();
					Raid.chonBoss(t, p, k);
					if (t.ma.equals(wd)) if (k == 1) trumMot++;
					else trumHai++;
				}
			}
			kiem("warden: mot nguoi thi khong bao gio vao dot hay lam trum, hai nguoi thi co", mot == 0 && trumMot == 0 && hai > 0 && trumHai > 0 && nhieu == 0, "dot " + mot + "/" + hai + ", trum " + trumMot + "/" + trumHai + ", dot co hai con " + nhieu);
			phienRieng(2, wd, "minecraft:husk", wd, wd, rv, rv, rv);
		});
		doi("ra du phan duoc ra", 400, () -> Raid.dangSong(rv) == 2 && Raid.dangSong(wd) == 1 && Raid.dangSong("minecraft:husk") == 1);
		cho(80);
		lam(() -> {
			kiem("warden: dung 1 con song, con khac van cho; ravager dung 2", demLoai(loai) == 1 && demLoai(net.minecraft.world.entity.EntityTypes.RAVAGER) == 2 && p().hang.stream().filter(wd::equals).count() == 2 && p().hang.stream().filter(rv::equals).count() == 1, demLoai(loai) + " warden, " + demLoai(net.minecraft.world.entity.EntityTypes.RAVAGER) + " ravager, cho " + p().hang);
			// con khác của raid gọi thêm đồng loại (tinh anh Runeforged, shulker nhân đôi)
			Mob me = Raid.quai.values().iterator().next().m;
			Entity cu = Chan.tac(me);
			var them = loai.create(w, EntitySpawnReason.REINFORCEMENT);
			them.setPos(Vec3.atBottomCenterOf(GIUA).add(25, 0, 25));
			w.addFreshEntity(them);
			Chan.xong(cu);
		});
		cho(3);
		lam(() -> {
			kiem("warden: con duoc goi them cung khong vuot tran", demLoai(loai) == 1, demLoai(loai));
			giet(Raid.quai.values().stream().filter(c -> c.id.equals(wd)).findFirst().orElseThrow().m);
		});
		doi("warden guc thi con ke moi ra", 200, () -> Raid.dangSong(wd) == 1);
		lam(() -> {
			kiem("warden: con ke ra sau khi con truoc guc", demLoai(loai) == 1 && p().hang.stream().filter(wd::equals).count() == 1, demLoai(loai) + ", cho " + p().hang);
			Raid.boQua();
			p().hang = new ArrayList<>();
			kiem("qua dot: warden, ravager khong o lai, husk thi co", demLoai(loai) == 0 && demLoai(net.minecraft.world.entity.EntityTypes.RAVAGER) == 0 && Raid.sot.size() == 1 && Raid.dangSong(wd) == 0, "sot " + Raid.sot.values().stream().map(c -> c.id).toList() + ", warden " + demLoai(loai));
			phienRieng(1, wd, "minecraft:husk");
		});
		doi("mot nguoi: husk ra", 300, () -> Raid.dangSong("minecraft:husk") == 1);
		cho(40);
		lam(() -> kiem("warden: nhom con mot nguoi thi bo khoi hang, tong bot theo", demLoai(loai) == 0 && p().hang.isEmpty() && p().tong == 999, demLoai(loai) + ", cho " + p().hang + ", tong " + p().tong));
	}

	private void liDon() {
		float[] goc = new float[3];
		Mob[] m = new Mob[1];
		lam(() -> {
			var s = CauHinh.liDon; // số thật trong cấu hình, chỉ rút ngắn thời gian đợi để tính là một mình
			CauHinh.liDon = new dqboss.SucBen.So(s.tuLan(), s.moiLan(), s.tran(), s.motMinh(), 40, s.che());
			phienRieng(2, "minecraft:husk");
		});
		doi("husk ra", 300, () -> Raid.quai.size() == 1);
		cho(25);
		lam(() -> {
			m[0] = Raid.quai.values().iterator().next().m;
			m[0].setNoAi(true);
			m[0].setTarget(null);
			for (Nguoi n : nguoi) n.removeAllEffects();
			nguoi.get(0).tin.clear();
			nguoi.get(1).tin.clear();
			goc[0] = don(nguoi.get(0), m[0]);
			goc[1] = don(nguoi.get(1), m[0]);
			kiem("li don: hai nguoi thi don nguyen ven", goc[0] > 0.5 && Raid.suc.he(nguoi.get(0)) == 1 && Raid.suc.he(nguoi.get(1)) == 1, goc[0] + " " + goc[1]);
			chet(nguoi.get(0));
			Raid.veSan(nguoi.get(0));
			// vừa hồi sinh: quái của trận không làm đau, không nhắm; thứ khác thì vẫn đau
			float che = don(nguoi.get(0), m[0]);
			m[0].setTarget(nguoi.get(0));
			boolean nham = m[0].getTarget() == nguoi.get(0) || m[0].canAttack(nguoi.get(0));
			var warden = net.minecraft.world.entity.EntityTypes.WARDEN.create(w, EntitySpawnReason.COMMAND);
			boolean truoc = warden.canTargetEntity(nguoi.get(0));
			warden.addTag(Chan.THE);
			boolean tich = warden.canTargetEntity(nguoi.get(0));
			var la = net.minecraft.world.entity.EntityTypes.HUSK.create(w, EntitySpawnReason.COMMAND);
			la.setPos(m[0].position());
			la.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(6);
			float ngoai = don(nguoi.get(0), la);
			kiem("hoi sinh: quai cua tran khong lam dau, khong nham; warden khong tich gian; quai ngoai tran van danh duoc", che == 0 && !nham && truoc && !tich && ngoai > 0, "mat " + che + ", nham " + nham + ", warden " + truoc + " " + tich + ", quai ngoai " + ngoai);
			kiem("hoi sinh: khong che lay cho nguoi khac", don(nguoi.get(1), m[0]) > 0, "");
			kiem("li don: chet lan dau chua duoc bot, chua bao", Raid.suc.he(nguoi.get(0)) == 1 && nguoi.get(0).tin.stream().noneMatch(c -> c.getString().contains("Lì Đòn")), Raid.suc.he(nguoi.get(0)));
			nguoi.get(0).setPos(m[0].position().add(1, 0, 0));
			m[0].damageCooldownTime = 0;
			m[0].hurtServer(w, w.damageSources().playerAttack(nguoi.get(0)), 1);
			kiem("hoi sinh: danh trung mot don la het che", don(nguoi.get(0), m[0]) > 0, nguoi.get(0).mat);
			chet(nguoi.get(0));
			Raid.veSan(nguoi.get(0));
			kiem("hoi sinh: lan chet sau lai duoc che", don(nguoi.get(0), m[0]) == 0, nguoi.get(0).mat);
			goc[2] = w.getServer().getTickCount();
		});
		viec.add(i -> don(nguoi.get(0), m[0]) > 0 || i > 200);
		lam(() -> {
			int lau = (int) (w.getServer().getTickCount() - goc[2]);
			kiem("hoi sinh: het 5 giay thi an don lai", lau >= 99 && lau <= 102, lau + " tick");
			float nhe = don(nguoi.get(0), m[0]) / goc[0];
			long bao = nguoi.get(0).tin.stream().filter(c -> c.getString().contains("Lì Đòn")).count();
			kiem("li don: chet lan 2 thi nhe hon 8 %, bao mot dong, nguoi kia nhu cu", Math.abs(nhe - 0.92) < 0.01 && bao == 1 && Math.abs(don(nguoi.get(1), m[0]) / goc[1] - 1) < 0.01
				&& nguoi.get(1).tin.stream().noneMatch(c -> c.getString().contains("Lì Đòn")), "x" + nhe + ", nguoi kia " + nguoi.get(1).mat + ", " + nguoi.get(0).tin.stream().map(Component::getString).toList());
			var het = new DamageSource(w.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.DAMAGE_TYPE).getOrThrow(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DAMAGE_TYPE, Identifier.parse("hardcorerevival:not_rescued_in_time"))), m[0]);
			kiem("li don: don ket lieu cua Hardcore Revival giu nguyen", quantri.SatThuong.tinh(nguoi.get(0), het, Float.MAX_VALUE) == Float.MAX_VALUE, "");
			for (int i = 0; i < 10; i++) {
				chet(nguoi.get(0));
				Raid.veSan(nguoi.get(0));
			}
			bao = nguoi.get(0).tin.stream().filter(c -> c.getString().contains("Lì Đòn")).count();
			kiem("li don: co tran 50 %, toi tran thi thoi bao", Math.abs(Raid.suc.he(nguoi.get(0)) - 0.5) < 1e-6 && bao == 7, "x" + Raid.suc.he(nguoi.get(0)) + ", " + bao + " dong");
			kiem("li don: so lan chet van tinh trong so raid nhu cu", so(0).chet == 12, so(0).chet);
			Raid.luu();
			Raid.doc();
			kiem("li don: bat lai server thi con nguyen", Math.abs(Raid.suc.he(nguoi.get(0)) - 0.5) < 1e-6, Raid.suc.he(nguoi.get(0)));
			phienRieng(2, "minecraft:husk");
			kiem("li don: raid khac thi tu dau", Raid.suc.lan(nguoi.get(0).getUUID()) == 0, "");
			vao(1);
		});
		doi("husk ra", 300, () -> Raid.quai.size() == 1);
		cho(80);
		lam(() -> {
			m[0] = Raid.quai.values().iterator().next().m;
			double mot = Raid.suc.he(nguoi.get(0));
			vao(2);
			kiem("mot minh: vang nguoi kia du lau thi don nhan 0,8", Math.abs(mot - 0.8) < 1e-6, "x" + mot);
		});
		cho(25);
		lam(() -> {
			kiem("mot minh: co nguoi thu hai thi het, ca hai nhu cu", Raid.suc.he(nguoi.get(0)) == 1 && Raid.suc.he(nguoi.get(1)) == 1, Raid.suc.he(nguoi.get(0)));
			Raid.xoa();
			kiem("li don: het raid thi het", dqboss.SucBen.heSo(nguoi.get(0), w.damageSources().mobAttack(m[0])) == 1, "");
		});
	}

	/** Rung rồi ép hết đếm lùi. */
	private void moTran() {
		lam(() -> {
			veChoCu();
			Raid.so.ngayXong = Raid.homNay(w.getServer()) - CauHinh.chuKyCua(Raid.so.soRaid);
		});
		cho(45);
		lam(() -> {
			bamChuong(nguoi.get(0));
			p().dem = 2;
		});
		doi("tha du", 600, this::daTha);
	}

	private void goiBossThu() {
		lam(() -> {
			p().tuoi = 2000;
			Raid.Trum t = new Raid.Trum();
			t.ma = RaidApi.ma().getFirst();
			p().trum = t;
			p().choDot = 0;
			p().hang = new ArrayList<>();
			p().tong = 100000;
		});
		doi("boss ra", 200, () -> Raid.bossDq != null && p().trum != null && p().trum.daRa);
	}

	/** Trùm do raid gọi (boss nhà và boss mod khác): viền sáng đúng màu, tên có màu, gỡ khỏi đội khi rời trận. */
	private void bossSang() {
		boolean[] tac = new boolean[1];
		Raid.So[] soCu = new Raid.So[1];
		lam(() -> {
			Raid.xoa();
			soCu[0] = Raid.so;
			Raid.so = new Raid.So(); // hai raid thử ở đây không được làm các ca sau đánh raid số lớn hơn (đông quái hơn)
			tac[0] = CongTac.bat("g3.bosssang");
			CongTac.dat("g3.bosssang", true);
		});
		bossSang("moc_tinh", 0x7CB342, net.minecraft.world.scores.TeamColor.GREEN);
		bossSang("minecraft:ravager", 0xFFFF55, net.minecraft.world.scores.TeamColor.YELLOW);
		lam(() -> {
			CongTac.dat("g3.bosssang", tac[0]);
			Raid.so = soCu[0];
		});
	}

	private Mob than() {
		return Raid.bossDq != null ? Raid.bossDq.than() : Raid.bossMod;
	}

	/** Gọi đúng hàm lặn/nổi của trận (dqboss.Tran.an), và cấm boss tự ra chiêu trong lúc thử. */
	private void lan(boolean an) {
		try {
			var f = Raid.bossDq.getClass().getDeclaredField("t");
			f.setAccessible(true);
			Object tran = f.get(Raid.bossDq);
			var thu = tran.getClass().getDeclaredField("thu");
			thu.setAccessible(true);
			thu.setBoolean(tran, true);
			var m = tran.getClass().getDeclaredMethod("an", boolean.class);
			m.setAccessible(true);
			m.invoke(tran, an);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	private String tenDoi(String than) {
		var doi = w.getScoreboard().getPlayersTeam(than);
		return doi == null ? "khong doi" : doi.getName();
	}

	private boolean trongDoi(Mob b, net.minecraft.world.scores.TeamColor mau) {
		var doi = w.getScoreboard().getPlayersTeam(b.getScoreboardName());
		return doi != null && doi.getName().startsWith("dqboss.") && doi.getColor().equals(java.util.Optional.of(mau));
	}

	private void bossSang(String ma, int rgb, net.minecraft.world.scores.TeamColor mau) {
		boolean mod = ma.contains(":");
		lam(() -> {
			vao(3);
			veChoCu();
			batDau();
			xoaTin();
			Raid.Trum t = new Raid.Trum();
			t.ma = ma;
			t.mod = mod;
			p().trum = t;
			p().vien = 100000;
			p().choDot = 0;
			p().hang = new ArrayList<>();
			p().tong = 100000;
		});
		doi("boss sang: " + ma + " ra", 400, () -> than() != null);
		cho(80); // qua 3 giây bất tử lúc ra mắt
		lam(() -> {
			Mob b = than();
			kiem("boss sang " + ma + ": than sang, vao doi dung mau", b.hasGlowingTag() && trongDoi(b, mau), b.hasGlowingTag() + " " + tenDoi(b.getScoreboardName()));
			var st = b.getCustomName().getStyle();
			kiem("boss sang " + ma + ": ten in dam co mau", st.isBold() && st.getColor() != null && st.getColor().getValue() == rgb && (!mod || b.getCustomName().getString().startsWith("☠ Trùm Raid: ")), b.getCustomName().getString() + " " + st);
			kiem("boss sang " + ma + ": cau chat co ten boss dung mau", nguoi.get(0).tin.stream().filter(c -> c.getString().startsWith("☠ BOSS ")).flatMap(c -> c.getSiblings().stream())
				.anyMatch(c -> c.getStyle().isBold() && c.getStyle().getColor() != null && c.getStyle().getColor().getValue() == rgb), nguoi.get(0).tin.stream().map(Component::getString).toList());
			nguoi.get(0).setPos(b.position().add(1.5, 0, 0));
			b.setTarget(nguoi.get(0));
			kiem("boss sang " + ma + ": van nham duoc nguoi choi", !b.isAlliedTo(nguoi.get(0)) && b.canAttack(nguoi.get(0)) && b.getTarget() == nguoi.get(0), b.getTarget());
			float truoc = b.getHealth();
			b.damageCooldownTime = 0;
			b.hurtServer(w, w.damageSources().playerAttack(nguoi.get(0)), 10);
			kiem("boss sang " + ma + ": nguoi choi van danh trung", b.getHealth() < truoc, truoc + " -> " + b.getHealth());
			veChoCu();
			if (!mod) {
				lan(true);
				kiem("boss sang " + ma + ": dang lan thi tat sang", !b.hasGlowingTag(), b.hasGlowingTag());
			}
		});
		if (!mod) {
			cho(25);
			lam(() -> {
				Mob b = than();
				kiem("boss sang " + ma + ": lan qua nhip kiem van tat", !b.hasGlowingTag(), b.hasGlowingTag());
				lan(false);
				kiem("boss sang " + ma + ": noi len thi sang lai", b.hasGlowingTag() && trongDoi(b, mau), b.hasGlowingTag() + " " + tenDoi(b.getScoreboardName()));
			});
		}
		lam(() -> CongTac.dat("g3.bosssang", false));
		cho(25);
		lam(() -> {
			Mob b = than();
			kiem("boss sang " + ma + ": tat cong tac thi het sang", !b.hasGlowingTag() && b.getTeam() == null, b.hasGlowingTag() + " " + tenDoi(b.getScoreboardName()));
			CongTac.dat("g3.bosssang", true);
		});
		cho(25);
		String[] ten = new String[1];
		lam(() -> {
			Mob b = than();
			kiem("boss sang " + ma + ": bat lai thi sang lai", b.hasGlowingTag() && trongDoi(b, mau), b.hasGlowingTag() + " " + tenDoi(b.getScoreboardName()));
			ten[0] = b.getScoreboardName();
			if (mod) {
				nguoi.get(0).setPos(b.position().add(1.5, 0, 0));
				giet(b);
			} else Raid.xoa();
		});
		cho(5);
		lam(() -> {
			kiem("boss sang " + ma + (mod ? ": trum chet" : ": go raid") + " thi doi khong con ten than", than() == null && w.getScoreboard().getPlayersTeam(ten[0]) == null, tenDoi(ten[0]));
			Raid.xoa();
			veChoCu();
		});
	}

	private void tranChuong() {
		var s = w.getServer();
		int[] dem = new int[3];
		moTran();
		lam(() -> {
			kiem("tran chuong dai 20 phut", p().han == 24000 && p().chuong && !Raid.so.sang && dqraid.RaidApi.dangDanh(), "han " + p().han);
			kiem("coTranGan: o nha co, o xa khong", dqraid.RaidApi.coTranGan(w, GIUA) && !dqraid.RaidApi.coTranGan(w, GIUA.offset(500, 0, 0)), "");
			LenhChoi.chay(nguoi.get(1), "dq desau");
			kiem("dang danh thi khong De sau duoc", laGd("DANH"), gd());
			// người thứ ba chỉ chịu đòn
			Mob m = Raid.quai.values().iterator().next().m;
			so(2).biTrung = 0;
			for (int i = 0; i < 5; i++) {
				nguoi.get(2).damageCooldownTime = 0;
				nguoi.get(2).hurtServer(w, w.damageSources().mobAttack(m), 2);
			}
			kiem("don tu quai raid duoc dem", so(2).biTrung >= 5, so(2).biTrung);
			// người giả không tick nên hiệu ứng dính từ các ca trước (Yếu đuối...) không bao giờ hết: đòn thành 0 sát thương, không phải "đánh trúng"
			Nguoi danhThu = nguoi.get(0);
			List<String> dinh = danhThu.getActiveEffects().stream().map(x -> x.getEffect().getRegisteredName()).toList();
			danhThu.removeAllEffects();
			m.damageCooldownTime = 0;
			float truocDon = m.getHealth();
			boolean an = m.hurtServer(w, w.damageSources().playerAttack(nguoi.get(0)), 1);
			kiem("danh trung duoc dem", so(0).trung >= 1, so(0).trung + " lan; " + m.getType().toShortString() + " hurtServer " + an + ", mau " + truocDon + " -> " + m.getHealth() + "/" + m.getMaxHealth()
				+ ", con song " + m.isAlive() + ", da go " + m.isRemoved() + ", trong so quai " + Raid.quai.containsKey(m.getUUID()) + ", mien " + m.isInvulnerableTo(w, w.damageSources().playerAttack(nguoi.get(0)))
				+ ", suc danh " + danhThu.getAttributeValue(Attributes.ATTACK_DAMAGE) + ", hieu ung nguoi danh truoc khi xoa " + dinh + ", tai " + m.blockPosition().toShortString() + ", tick " + w.getServer().getTickCount() + ", tuoi " + m.tickCount + ", hieu ung " + m.getActiveEffects().stream().map(x -> x.getDescriptionId()).toList());
			// 5 phút cuối: đợt chia 3 cũng không có boss
			p().tuoi = p().han - 6000;
			Raid.boQua();
			Raid.boQua();
			kiem("5 phut cuoi khong tha boss", p().dot == 3 && p().trum == null, "dot " + p().dot + " trum " + (p().trum != null));
			p().tuoi = 2000;
			Raid.Trum t = new Raid.Trum();
			t.ma = RaidApi.ma().getFirst();
			p().trum = t;
			p().choDot = 1000; // boss chưa kịp ra
			p().tuoi = p().han - 5999;
		});
		cho(3);
		lam(() -> kiem("boss chua ra ma da vao 5 phut cuoi thi bo", p().trum == null && Raid.bossDq == null, ""));
		goiBossThu();
		lam(() -> {
			p().trum.con = 2; // hết một ngày của boss
		});
		cho(5);
		lam(() -> kiem("boss doi mai khong ai ha thi bo di, khong thua", laGd("DANH") && p().trum == null && Raid.bossDq == null, gd()));
		goiBossThu();
		lam(() -> p().tuoi = p().han + 10);
		cho(5);
		lam(() -> {
			long con = JsonParser.parseString(Raid.trangThai(s, null).toString()).getAsJsonObject().getAsJsonObject("boss").get("conGiay").getAsLong();
			kiem("het 20 phut con boss thi danh them toi da 5 phut", laGd("DANH") && Raid.bossDq != null && con <= 300 && con > 290, gd() + ", con " + con + " giay");
			for (Nguoi n : nguoi) n.getInventory().clearContent();
			// người thứ hai có mặt nhưng không đánh, không chịu đòn
			Raid.Nguoi b = so(1);
			b.ha = 0;
			b.don = 0;
			b.chet = 0;
			b.trung = 0;
			b.biTrung = 4;
			Raid.Nguoi c = so(2);
			c.ha = 0;
			c.don = 0;
			c.chet = 0;
			so(0).ha = 100;
			so(2).coMat = (int) (p().tuoi / 20); // mốc giờ được nhảy cóc nên phải bù số giây có mặt
			so(1).coMat = (int) (p().tuoi / 20);
			so(0).coMat = (int) (p().tuoi / 20);
			Raid.Nguoi it = new Raid.Nguoi();
			it.trung = 1;
			it.coMat = (int) (p().tuoi / 40) - 1;
			kiem("co mat chua toi nua tran thi khong duoc muc toi thieu", !Raid.duNuaTran(p(), it) && Raid.duNuaTran(p(), so(2)), it.coMat + " giay / " + p().tuoi / 20);
			dem[0] = p().dot;
			dem[1] = thangNghe.size();
			p().tuoi = p().han + 5998;
		});
		cho(5);
		lam(() -> {
			kiem("qua 25 phut boss bo di, van thang", p() == null && Raid.bossDq == null && thangNghe.size() == dem[1] + 1 && Raid.so.ngayXong == 75 && !Raid.so.sang, gd() + ", su kien thang " + (thangNghe.size() - dem[1]));
			int toiThieu = Thuong.dem(dem[0], 0.8, true)[0];
			kiem("chi chiu don van co qua tu he so 0,8", kimCuong(2) == toiThieu, kimCuong(2) + " kim cuong, can " + toiThieu + " (dot " + dem[0] + ")");
			kiem("khong danh khong chiu du thi khong co qua", kimCuong(1) == 0 && !thangNghe.getLast().contains(nguoi.get(1).getUUID()) && thangNghe.getLast().contains(nguoi.get(2).getUUID()), kimCuong(1));
		});
	}

	private void danhTiep() {
		var s = w.getServer();
		int[] dem = new int[4];
		lam(this::tuLuu);
		moTran();
		lam(() -> {
			for (Nguoi n : nguoi) n.getInventory().clearContent();
			giet(Raid.quai.values().iterator().next().m);
			so(0).ha = 100;
			Raid.Nguoi b = so(1);
			b.ha = 10; // người thứ hai đủ điều kiện nhận quà
			xoaTin();
			p().tuoi = p().han - 1200;
		});
		cho(5);
		lam(() -> {
			kiem("phut cuoi thi hoi danh tiep", p().hoi && nguoi.get(0).nut().contains("/dq danhtiep"), nguoi.get(0).nut());
			LenhChoi.chay(nguoi.get(0), "dq danhtiep");
			LenhChoi.chay(nguoi.get(0), "dq danhtiep");
			kiem("1 trong 3 nguoi chua du", p().them == 0 && p().phieu.size() == 1, p().phieu.size() + " phieu");
			LenhChoi.chay(nguoi.get(1), "dq danhtiep");
			kiem("2 trong 3 la qua nua", p().them == 24000 && p().han == 24000, "them " + p().them);
			Raid.luu();
			Raid.donSach();
			Raid.so = null;
			Raid.doc();
			kiem("tat bat giua tran: giu luat chuong va phieu", p() != null && p().chuong && p().them == 24000 && p().phieu.size() == 2 && p().han == 24000, p() == null ? "mat" : "them " + p().them);
			vao(1); // người thứ hai vắng lúc tới mốc: nợ
			dem[0] = p().dot;
			p().tuoi = p().han - 2;
		});
		cho(5);
		lam(() -> {
			Thuong.No no = Raid.so.no.get(nguoi.get(1).getStringUUID());
			kiem("qua moc: tra qua, cong 20 phut, tran tiep", laGd("DANH") && p().han == 48000 && p().lanThem == 1 && kimCuong(0) == Thuong.dem(dem[0], 1, true)[0], "han " + p().han + ", kim cuong " + kimCuong(0));
			kiem("vang o moc thi no", no != null && no.dot() == dem[0] && no.tu() == 0, no);
			p().choDot = 0;
			for (int i = 0; i < 5; i++) Raid.boQua();
			dem[1] = p().dot;
			p().tuoi = p().han - 1200;
		});
		cho(5);
		lam(() -> {
			LenhChoi.chay(nguoi.get(0), "dq danhtiep");
			p().tuoi = p().han - 2;
		});
		cho(5);
		lam(() -> {
			Thuong.No no = Raid.so.no.get(nguoi.get(1).getStringUUID());
			kiem("moc sau chi tra phan chenh", p().lanThem == 2 && p().han == 72000 && kimCuong(0) == Thuong.dem(dem[1], 1, true)[0],
				"dot " + dem[0] + " -> " + dem[1] + ", kim cuong " + kimCuong(0) + " = " + Thuong.dem(dem[1], 1, true)[0]);
			kiem("no hai moc duoc gop, tinh tu dau", no != null && no.dot() == dem[1] && no.tu() == 0, no);
			Thuong.traNo(nguoi.get(1));
			kiem("vao lai nhan du no", kimCuong(1) == Thuong.dem(dem[1], 0.5 + 0.5 * no.phan(), true)[0], kimCuong(1));
			xoaTin();
			p().tuoi = p().han - 1200;
		});
		cho(5);
		lam(() -> {
			LenhChoi.chay(nguoi.get(0), "dq danhtiep");
			kiem("toi da 2 lan danh tiep", !p().hoi && p().them == 0 && !nguoi.get(0).nut().contains("/dq danhtiep"), "lan " + p().lanThem);
			dem[2] = kimCuong(0);
			dem[3] = thangNghe.size();
			p().vang = p().han; // chẳng ai giữ nhà ở phần thêm
			p().tuoi = p().han - 2;
		});
		cho(5);
		lam(() -> kiem("thua o phan them khong lay lai qua", p() == null && kimCuong(0) == dem[2] && thangNghe.size() == dem[3], "kim cuong " + kimCuong(0)));
		lam(() -> {
			vao(3);
			CongTac.dat("g3.danhtiep", false);
		});
		moTran();
		lam(() -> p().tuoi = p().han - 1200);
		cho(5);
		lam(() -> {
			LenhChoi.chay(nguoi.get(0), "dq danhtiep");
			kiem("tat g3.danhtiep thi khong hoi, khong bo phieu", !p().hoi && p().them == 0, "");
			CongTac.dat("g3.danhtiep", true);
			Raid.xoa();
		});
	}

	// ---------- Sập giữa lúc trao quà và lần tự lưu ----------
	/** Ghi túi người giả bằng đúng hàm game dùng (tự lưu, save-all, thoát), để đi qua LuuNguoiMixin. */
	private void tuLuu() throws Exception {
		var luu = net.minecraft.server.players.PlayerList.class.getDeclaredMethod("save", ServerPlayer.class);
		luu.setAccessible(true);
		for (Nguoi n : nguoi) luu.invoke(w.getServer().getPlayerList(), n);
	}

	/** Trong tệp còn gì để trả cho người này nếu sập ngay bây giờ. */
	private boolean tepConNo(int i) throws Exception {
		var o = JsonParser.parseString(Files.readString(Raid.tep)).getAsJsonObject();
		String u = nguoi.get(i).getStringUUID();
		return o.getAsJsonObject("no").has(u) || o.has("choLuu") && o.getAsJsonObject("choLuu").has(u);
	}

	/** Như kill -9: mất những gì chưa ghi (túi rỗng), đọc lại sổ từ tệp. */
	private void sap() {
		Raid.donSach();
		Raid.so = null;
		Raid.doc();
		for (Nguoi n : nguoi) n.getInventory().clearContent();
	}

	private void quaChuaLuu() {
		int[] dem = new int[3];
		lam(() -> {
			Raid.xoa();
			Raid.so = new Raid.So();
			Raid.so.ngayXong = Raid.homNay(w.getServer()) - 10;
			vao(3);
			dat(2, 0, 0, Blocks.BELL.defaultBlockState());
			dqraid.RaidApi.datChuong(w, chuong());
		});
		moTran();
		lam(() -> {
			for (Nguoi n : nguoi) n.getInventory().clearContent();
			giet(Raid.quai.values().iterator().next().m);
			so(0).ha = 100;
			dem[0] = p().dot;
			p().tuoi = p().han - 2; // thắng
		});
		cho(5);
		lam(() -> {
			dem[1] = kimCuong(0);
			kiem("trao qua thang roi: tep van giu toi khi tui duoc ghi", p() == null && dem[1] > 0 && tepConNo(0) && !Raid.so.no.containsKey(nguoi.get(0).getStringUUID()), "kim cuong " + dem[1]);
			Thuong.traNo(nguoi.get(0));
			kiem("chua sap thi khong tra lan hai", kimCuong(0) == dem[1], kimCuong(0));
			sap();
			Thuong.traNo(nguoi.get(0));
			kiem("sap truoc lan tu luu: vao lai nhan du qua thang", kimCuong(0) == dem[1] && tepConNo(0), kimCuong(0) + "/" + dem[1]);
			tuLuu();
			kiem("tui da ghi xuong dia thi xoa no trong tep", !tepConNo(0), "");
			sap();
			Thuong.traNo(nguoi.get(0));
			kiem("da luu roi thi sap cung khong tra lan hai", kimCuong(0) == 0, kimCuong(0));
		});
		// qua mốc rồi thắng, cả hai lần trao đều chưa kịp lưu: sập thì phải trả từ đầu
		lam(() -> Raid.so.ngayXong = Raid.homNay(w.getServer()) - 10);
		moTran();
		lam(() -> {
			for (Nguoi n : nguoi) n.getInventory().clearContent();
			giet(Raid.quai.values().iterator().next().m);
			so(0).ha = 100;
			p().them = Raid.NGAY;
			dem[0] = p().dot;
			p().tuoi = p().han - 2;
		});
		cho(5);
		lam(() -> {
			kiem("qua moc: tep giu qua cua moc", laGd("DANH") && kimCuong(0) == Thuong.dem(dem[0], 1, true)[0] && tepConNo(0), kimCuong(0));
			p().choDot = 0;
			for (int i = 0; i < 5; i++) Raid.boQua();
			dem[2] = p().dot;
			p().tuoi = p().han - 2;
		});
		cho(5);
		lam(() -> {
			int du = Thuong.dem(dem[2], 1, true)[0];
			kiem("thang sau moc: du qua hai lan trao", p() == null && kimCuong(0) == du, kimCuong(0) + "/" + du);
			sap();
			Thuong.traNo(nguoi.get(0));
			kiem("sap sau moc va thang: tra lai tu dau, dung mot phan", kimCuong(0) == du, "dot " + dem[0] + " -> " + dem[2] + ", " + kimCuong(0) + "/" + du);
			// nợ trả lúc vào game cũng vậy: chưa lưu đã sập thì còn nguyên
			Raid.so.no.put(nguoi.get(1).getStringUUID(), new Thuong.No(dem[2], 1, 0, true));
			Raid.luu();
			Thuong.traNo(nguoi.get(1));
			sap();
			Thuong.traNo(nguoi.get(1));
			kiem("tra no luc vao game roi sap: vao lai nhan lai", kimCuong(1) == du, kimCuong(1) + "/" + du);
			Thuong.traNo(nguoi.get(0)); // lần sập vừa rồi cũng trả món chưa lưu của người này về sổ
			kiem("chua luu lan nao thi sap may lan van con", kimCuong(0) == du, kimCuong(0) + "/" + du);
			tuLuu();
			kiem("luu xong het no", !tepConNo(0) && !tepConNo(1), "");
		});
	}

	private static boolean laCuongHoa(ItemStack s) {
		var d = s.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
		return d != null && d.copyTag().getStringOr("giap_sach", "").equals("cuong_hoa");
	}

	private int cuongHoa(int i) {
		int c = 0;
		var tui = nguoi.get(i).getInventory();
		for (int k = 0; k < tui.getContainerSize(); k++) if (laCuongHoa(tui.getItem(k))) c += tui.getItem(k).getCount();
		return c;
	}

	private static final String[] DA_RUNE = {"reinforcement_stone", "tempering_stone", "ascension_stone"};

	/** Số Đá Gia Cố, Tôi Luyện, Thăng Hoa trong túi người thứ i. */
	private List<Integer> daRune(int i) {
		return java.util.Arrays.stream(DA_RUNE).map(t -> {
			var mon = net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(net.minecraft.resources.Identifier.parse("runeforged:" + t)).orElseThrow();
			return soVat(nguoi.get(i), mon);
		}).toList();
	}

	private static List<Integer> daCan(int dot, double he) {
		int[] c = Thuong.dem(dot, he, true);
		return List.of(c[8], c[9], c[10]);
	}

	/** Sách Cường Hoá trong quà raid: số theo đợt, qua mốc rồi thắng không cộng dồn, xếp chồng được với sách từ bảng. */
	private void quaCuongHoa() {
		int[] dem = new int[2];
		lam(() -> {
			int a = Thuong.dem(12, 1, true)[7], b = Thuong.dem(12, 0.5, true)[7], c = Thuong.dem(2, 1, true)[7];
			kiem("cuong hoa: dot 12 he 1 co 4, he 0,5 co 2, dot 2 khong co", a == 4 && b == 2 && c == 0, a + " " + b + " " + c);
			var d12 = daCan(12, 1);
			var d9 = daCan(9, 1);
			var nua = daCan(12, 0.5);
			kiem("da rune: dot 12 la 4, 2, 1; dot 9 la 3, 1, 0; he 0,5 dot 12 la 2, 1, 1", d12.equals(List.of(4, 2, 1)) && d9.equals(List.of(3, 1, 0)) && nua.equals(List.of(2, 1, 1)), d12 + " " + d9 + " " + nua);
			kiem("da rune: mon khong co that thi rong, khong nem loi", dqchung.QuaSuc.da("runeforged:khong_co_that", 3).isEmpty() && dqchung.QuaSuc.da("modvangmat:da", 1).isEmpty(), "");
			Raid.xoa();
			Raid.so = new Raid.So();
			Raid.so.ngayXong = Raid.homNay(w.getServer()) - 10;
			vao(3);
			dat(2, 0, 0, Blocks.BELL.defaultBlockState());
			dqraid.RaidApi.datChuong(w, chuong());
		});
		moTran();
		lam(() -> {
			for (Nguoi n : nguoi) n.getInventory().clearContent();
			giet(Raid.quai.values().iterator().next().m);
			so(0).ha = 100;
			p().choDot = 0;
			for (int i = 0; i < 5; i++) Raid.boQua();
			dem[0] = p().dot;
			p().them = Raid.NGAY;
			p().tuoi = p().han - 2;
		});
		cho(5);
		lam(() -> {
			int can = Thuong.dem(dem[0], 1, true)[7];
			kiem("cuong hoa: qua moc nhan du theo dot", laGd("DANH") && can > 0 && cuongHoa(0) == can, "dot " + dem[0] + ": " + cuongHoa(0) + "/" + can);
			kiem("da rune: qua moc nhan du theo dot", daRune(0).equals(daCan(dem[0], 1)) && daCan(dem[0], 1).get(0) > 0, "dot " + dem[0] + ": " + daRune(0) + "/" + daCan(dem[0], 1));
			p().choDot = 0;
			for (int i = 0; i < 6; i++) Raid.boQua();
			dem[1] = p().dot;
			p().tuoi = p().han - 2;
		});
		cho(5);
		lam(() -> {
			int can = Thuong.dem(dem[1], 1, true)[7];
			kiem("cuong hoa: thang sau moc thi tong bang moc sau, khong cong don", p() == null && can > Thuong.dem(dem[0], 1, true)[7] && cuongHoa(0) == can, "dot " + dem[0] + " -> " + dem[1] + ": " + cuongHoa(0) + "/" + can);
			kiem("da rune: thang sau moc thi tong bang moc sau, khong cong don", dem[1] >= 10 && daRune(0).equals(daCan(dem[1], 1)), "dot " + dem[0] + " -> " + dem[1] + ": " + daRune(0) + "/" + daCan(dem[1], 1));
			Nguoi n = nguoi.get(0);
			var s = w.getServer();
			var bang = s.reloadableRegistries().getLootTable(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE, net.minecraft.resources.Identifier.parse("giap:sach/cuong_hoa")));
			var g = new net.minecraft.world.level.storage.loot.LootParams.Builder(w).withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.THIS_ENTITY, n)
				.withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, n.position()).create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.GIFT);
			ItemStack moi = bang.getRandomItems(g).stream().findFirst().orElse(ItemStack.EMPTY);
			ItemStack co = ItemStack.EMPTY;
			for (int k = 0; k < n.getInventory().getContainerSize(); k++) if (laCuongHoa(n.getInventory().getItem(k))) co = n.getInventory().getItem(k);
			kiem("cuong hoa: sach tu qua xep chong duoc voi sach quay thang tu bang", !co.isEmpty() && ItemStack.isSameItemSameComponents(co, moi), co + " / " + moi);
			Raid.xoa();
		});
	}

	private void soHong() {
		lam(() -> {
			Raid.xoa();
			java.nio.file.Path hong = Raid.tep.resolveSibling(Raid.tep.getFileName() + ".hong");
			for (String chu : new String[] {"{\"soRaid\":7,\"no\":{\"x\":{\"dot\":9", ""}) {
				Files.deleteIfExists(hong);
				Files.writeString(Raid.tep, chu);
				Raid.doc();
				Raid.luu();
				kiem("so hong (" + chu.length() + " ky tu) duoc giu o .hong truoc khi ghi de", Files.exists(hong) && Files.readString(hong).equals(chu) && Raid.so.soRaid == 0, Files.exists(hong) ? Files.readString(hong) : "khong co .hong");
			}
			Files.deleteIfExists(hong);
		});
	}

	/** Thẻ "Một mình" của phím G lấy nguyên chữ nút này: không được nói trái luật chuông. */
	private void theHuongDan() {
		lam(() -> {
			var a = w.getServer().getAdvancements().get(Identifier.parse("dqhd:raid_chuan_bi"));
			String t = a == null ? "" : a.value().display().orElseThrow().description().getString();
			kiem("nut Chuan bi don raid noi dung luat chuong", t.toLowerCase(java.util.Locale.ROOT).contains("chuông sáng") && !t.contains("10 ngày"), t);
		});
	}

	// ---------- Đo số đợt trong 20 phút ----------
	/**
	 * dqraid-do <số raid> <tick giữa hai con> <tick hạ boss>: 3 người giả mặc giáp kim cương, chạy đúng raid chuông,
	 * ép giết quái theo nhịp (con trâu hơn thì lâu hơn theo hệ số máu của đợt; quái phải sống 8 giây mới tới tầm đánh).
	 */
	private static void lenhDo(CommandDispatcher<CommandSourceStack> d) {
		d.register(Commands.literal("dqraid-do").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_OWNERS))
			.then(Commands.argument("soraid", IntegerArgument.integer(1, 20))
				.then(Commands.argument("nhip", IntegerArgument.integer(1, 1200))
					.then(Commands.argument("boss", IntegerArgument.integer(1, 24000)).executes(c -> {
						if (!viec.isEmpty()) return 0;
						new TuKiem(c.getSource().getServer().overworld()).doDot(IntegerArgument.getInteger(c, "soraid"), IntegerArgument.getInteger(c, "nhip"), IntegerArgument.getInteger(c, "boss"));
						return 1;
					})))));
	}

	private void doDot(int soRaid, int nhip, int tickBoss) {
		var s = w.getServer();
		java.nio.file.Path tepCu = Raid.tep;
		Raid.So soCu = Raid.so;
		boolean g3 = CongTac.bat("g3");
		long[] tt = new long[3]; // lúc giết kế, lúc boss ra, đợt đã ghi
		StringBuilder moc = new StringBuilder();
		int[] epChet = new int[1];
		lam(() -> {
			CongTac.dat("g3", true);
			Chuong.guiTin = t -> {};
			Raid.tep = tepCu.resolveSibling("raid-tukiem.json");
			Raid.so = new Raid.So();
			Raid.homNayEp = 100;
			dungSan();
			CauHinh.vung = List.of(new CauHinh.Vung("minecraft:overworld", GIUA.getX() - 14, GIUA.getZ() - 8, GIUA.getX() + 14, GIUA.getZ() + 8));
			vao(3);
			for (Nguoi n : nguoi.subList(0, 3)) {
				n.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
				n.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
				n.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
				n.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
				n.getAttribute(Attributes.ARMOR).setBaseValue(20);
			}
			dat(2, 0, 0, Blocks.BELL.defaultBlockState());
		});
		cho(100);
		lam(() -> {
			Raid.so.soRaid = soRaid - 1;
			Raid.so.sang = true;
			bamChuong(nguoi.get(0));
			p().dem = 2;
		});
		viec.add(i -> {
			Raid.Phien p = p();
			if (p == null) return true;
			if (!p.gd.equals("DANH")) return false;
			if (p.dot != tt[2]) {
				tt[2] = p.dot;
				moc.append(' ').append(p.dot).append('@').append(p.tuoi / 20).append('s');
			}
			if (p.tuoi >= p.han - 1) return true;
			if (p.trum != null && !p.trum.canGoi) {
				if (tt[1] == 0) tt[1] = p.tuoi;
				if (p.tuoi - tt[1] >= tickBoss) {
					Raid.tanBoss();
					p.trum = null;
					Raid.vienHang.clear();
					tt[1] = 0;
				}
			} else tt[1] = 0;
			if (p.tuoi < tt[0]) return false;
			var con = Raid.quai.values().stream().filter(c -> c.m.tickCount >= 160 && !c.m.isRemoved()).findFirst().orElse(null);
			if (con == null) return false;
			giet(con.m);
			if (!con.m.isDeadOrDying() && !con.m.isRemoved()) { // có con không đánh thường được: ép chết, không để phép đo kẹt
				con.m.kill(w);
				if (!con.m.isDeadOrDying()) {
					Raid.quai.remove(con.m.getUUID());
					Chan.song.remove(con.m.getUUID());
					con.m.discard();
					p.daGiet++;
				}
				epChet[0]++;
			}
			double mau = Raid.heMau(p.so, p.dot, Raid.so.tiLe, 1.15);
			tt[0] = p.tuoi + Math.round(nhip * Math.max(1, mau));
			return false;
		});
		lam(() -> {
			DqRaid.LOG.info("[Do] raid {} nhip {} boss {}: dot {} luc het 20 phut, manh {}, ep chet {}; moc{}", soRaid, nhip, tickBoss, p() == null ? -1 : p().dot, Math.round(Raid.so.tiLe * 100) / 100.0, epChet[0], moc);
			Raid.xoa();
			for (Nguoi n : nguoi) w.players().remove(n);
			Raid.nguoiThu = null;
			Raid.homNayEp = -1;
			Raid.tep = tepCu;
			Raid.so = soCu;
			Chuong.guiTin = dqchung.Discord::gui;
			CongTac.dat("g3", g3);
			CauHinh.doc();
		});
	}

	/** Cả bầy đủ loại và mọi boss mặt đất quần nhau quanh nhà; so từng khối, đếm vật trước và sau. */
	private static String trangMau() {
		try {
			return String.valueOf(Class.forName("anchikai.ssbm.ServerSideBloodMoon").getField("bloodMoonActive").getBoolean(null));
		} catch (ReflectiveOperationException e) {
			return "khong ro";
		}
	}

	private void phaNha() {
		var s = w.getServer();
		String[] truoc = new String[1];
		long[] luc = new long[1];
		lam(() -> {
			vao(4);
			dungIm(nguoi.get(3), 7, -7);
		});
		cho(40);
		// đêm trăng máu (ngày 0, 13, 26...) ssbm cấm mọi creeper phá khối, đối chứng vô nghĩa: sang trưa hôm sau rồi trả đồng hồ lại
		long[] gioCu = new long[1];
		lam(() -> {
			gioCu[0] = w.getOverworldClockTime();
			lenhMc("time set " + ((gioCu[0] / Raid.NGAY + 1) * Raid.NGAY + 6000));
		});
		cho(10);
		lam(() -> {
			// đối chứng: creeper thường nổ thì có đổi khối, creeper raid thì không
			for (int i = 0; i < 2; i++) {
				BlockPos o = GIUA.offset(-40 + i * 16, 0, -40);
				for (int x = -1; x <= 1; x++) for (int y = 0; y < 2; y++) w.setBlock(o.offset(x, y, 1), Blocks.OAK_PLANKS.defaultBlockState(), 2 | 16);
				Creeper c = (Creeper) BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.parse("minecraft:creeper")).create(w, EntitySpawnReason.COMMAND);
				c.setPos(Vec3.atBottomCenterOf(o));
				if (i == 1) {
					c.addTag("dqraid");
					Chan.song.add(c.getUUID());
				}
				w.addFreshEntity(c);
				c.ignite();
				no.add(c);
			}
		});
		cho(60);
		lam(() -> {
			for (Creeper c : no) DqRaid.LOG.info("[Thu] creeper doi chung: da no {}, tuoi {}, do phong {}, cho {}", c.isRemoved(), c.tickCount, c.getSwelling(1), c.blockPosition().toShortString());
			int[] con = new int[2];
			for (int i = 0; i < 2; i++) for (int x = -1; x <= 1; x++) for (int y = 0; y < 2; y++) if (w.getBlockState(GIUA.offset(-40 + i * 16 + x, y, -39)).is(Blocks.OAK_PLANKS)) con[i]++;
			kiem("doi chung: creeper thuong pha tuong", con[0] < 6, con[0] + "/6 con lai, gio " + w.getOverworldClockTime() + " (truoc khi doi " + gioCu[0] + "), trang mau " + trangMau()
				+ ", creeper " + no.stream().map(c -> "no " + c.isRemoved() + " tuoi " + c.tickCount + " tai " + c.blockPosition().toShortString()).toList());
			kiem("creeper raid khong pha tuong", con[1] == 6, con[1] + "/6 con lai");
			for (int i = 0; i < 2; i++) for (int x = -1; x <= 1; x++) for (int y = 0; y < 2; y++) w.setBlock(GIUA.offset(-40 + i * 16 + x, y, -39), Blocks.AIR.defaultBlockState(), 2 | 16);
			for (ItemEntity e : w.getEntitiesOfClass(ItemEntity.class, new AABB(GIUA).inflate(NUA))) e.discard();
			lenhMc("time set " + gioCu[0]);
		});
		cho(40);
		// nanh pháp sư không còn chủ đánh 6 máu mà không mang tên ai: của raid thì không đau dân làng, nanh thường thì đau
		LivingEntity[] dan = new LivingEntity[1];
		Entity[] nanh = new Entity[1];
		for (boolean cuaRaid : new boolean[] {true, false}) {
			lam(() -> {
				dan[0] = w.getEntitiesOfClass(net.minecraft.world.entity.npc.villager.Villager.class, new AABB(GIUA).inflate(20), e -> e.entityTags().contains("thu.nha")).getFirst();
				var goi = BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.parse("minecraft:evoker")).create(w, EntitySpawnReason.COMMAND);
				goi.addTag(Chan.THE);
				nanh[0] = new net.minecraft.world.entity.projectile.EvokerFangs(w, dan[0].getX(), dan[0].getY(), dan[0].getZ(), 0, 0, null);
				Entity cu = cuaRaid ? Chan.tac(goi) : null;
				w.addFreshEntity(nanh[0]); // sinh ra trong lượt của quái raid thì tự mang dấu raid
				if (cuaRaid) Chan.xong(cu);
			});
			cho(30);
			lam(() -> {
				float mat = dan[0].getMaxHealth() - dan[0].getHealth();
				kiem(cuaRaid ? "nanh cua raid mat chu khong lam dau dan lang" : "doi chung: nanh thuong mat chu thi dan lang dau 6 mau", nanh[0].tickCount >= 20 && mat == (cuaRaid ? 0 : 6), "mat " + mat + ", nanh song " + nanh[0].tickCount + " tick, dau " + nanh[0].entityTags());
				dan[0].setHealth(dan[0].getMaxHealth());
			});
		}
		lam(() -> {
			// lửa: quái raid châm thì không cháy, còn lại cháy như thường
			var bo = w.getEntitiesOfClass(net.minecraft.world.entity.animal.cow.Cow.class, new AABB(GIUA).inflate(20)).getFirst();
			var ai = BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.parse("minecraft:blaze")).create(w, EntitySpawnReason.COMMAND);
			ai.addTag("dqraid");
			Entity cu = Chan.tac(ai);
			bo.igniteForSeconds(5);
			bo.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.WITHER, 100, 0));
			Chan.xong(cu);
			boolean giu = !bo.isOnFire() && !bo.hasEffect(MobEffects.WITHER);
			bo.igniteForSeconds(5);
			boolean doiChung = bo.isOnFire();
			bo.clearFire();
			kiem("quai raid khong dot duoc bo (doi chung: lua thuong thi chay)", giu && doiChung, giu + " " + doiChung);
			// dịch chuyển ngẫu nhiên (Concussion Creeper): quái raid không ném được dân làng, giá treo; ngoài raid thì như thường
			for (Entity v : w.getEntitiesOfClass(Entity.class, new AABB(GIUA).inflate(20), e -> e.entityTags().contains("thu.nha") && (e instanceof net.minecraft.world.entity.npc.villager.Villager || e instanceof net.minecraft.world.entity.decoration.ArmorStand))) {
				LivingEntity l = (LivingEntity) v;
				Vec3 choDau = l.position();
				Entity truocTac = Chan.tac(ai);
				boolean trongRaid = l.randomTeleport(choDau.x + 1, choDau.y, choDau.z, false, x -> false);
				Chan.xong(truocTac);
				boolean yen = l.position().equals(choDau);
				boolean thuong = l.randomTeleport(choDau.x + 1, choDau.y, choDau.z, false, x -> false);
				l.setPos(choDau);
				l.setDeltaMovement(Vec3.ZERO); // đặt về 0 trước khi rào: trong lúc quái raid tick thì lệnh này cũng bị chặn, còn lại vận tốc rơi
				truocTac = Chan.tac(ai);
				l.push(0.5, 0.4, 0);
				double bay = l.getDeltaMovement().length();
				var moi = net.minecraft.world.entity.EntityTypes.ZOMBIE.create(w, EntitySpawnReason.COMMAND);
				moi.setDeltaMovement(0.5, 0, 0); // con vừa gọi ra: vẫn ném đi được
				boolean nemDuoc = moi.getDeltaMovement().x == 0.5;
				Chan.xong(truocTac);
				l.push(0.5, 0.4, 0);
				double bayThuong = l.getDeltaMovement().length();
				l.setDeltaMovement(Vec3.ZERO);
				kiem("quai raid khong day duoc " + l.getType().toShortString() + " (doi chung: ngoai raid thi duoc, con vua goi ra thi duoc)", bay == 0 && bayThuong > 0.5 && nemDuoc, bay + " " + bayThuong + " " + nemDuoc);
				kiem("quai raid khong doi cho duoc " + l.getType().toShortString() + " (doi chung: ngoai raid thi duoc)", !trongRaid && yen && thuong, "trong raid " + trongRaid + " yen " + yen + ", ngoai raid " + thuong + ", tai " + l.blockPosition().toShortString());
			}
			// khung, tranh bị đẩy là rớt: nổ của quái raid không được làm rớt, ngoài raid thì như thường (thử trên khung dựng riêng)
			for (Entity k : w.getEntitiesOfClass(net.minecraft.world.entity.decoration.ItemFrame.class, new AABB(GIUA).inflate(20), e -> e.entityTags().contains("thu.nha"))) {
				Entity truocTac = Chan.tac(ai);
				k.pushFromExplosion(new Vec3(0.5, 0.4, 0));
				Chan.xong(truocTac);
				var rieng = new net.minecraft.world.entity.decoration.ItemFrame(w, k.blockPosition().above(3), net.minecraft.core.Direction.SOUTH);
				w.addFreshEntity(rieng);
				rieng.pushFromExplosion(new Vec3(0.5, 0.4, 0));
				kiem("quai raid khong lam rot duoc khung (doi chung: ngoai raid thi rot)", !k.isRemoved() && rieng.isRemoved(), "khung trong nha con " + !k.isRemoved() + ", khung doi chung rot " + rieng.isRemoved());
			}
			traDon();
			// ravager của raid không kéo theo golem của datapack
			truoc[0] = vat();
			batDau();
			p().hang = new ArrayList<>(List.of("minecraft:ravager", "minecraft:ravager"));
			p().tong = 100000;
			p().choDot = 0;
		});
		lam(() -> {
			// lửa châm ngoài tick của quái (không biết ai châm)
			for (Entity e : w.getEntitiesOfClass(Entity.class, new AABB(GIUA).inflate(20), e -> e.entityTags().contains("thu.nha"))) if (e instanceof LivingEntity) e.setRemainingFireTicks(200);
		});
		cho(220);
		lam(() -> kiem("dang raid thi lua khong giet duoc dan lang, bo, gia treo", vat().equals(truoc[0]), vat()));
		doi("ravager ra", 400, () -> p().hang.isEmpty());
		cho(60);
		lam(() -> {
			int n = w.getEntitiesOfClass(net.minecraft.world.entity.animal.golem.IronGolem.class, new AABB(GIUA).inflate(NUA + 16)).size();
			kiem("ravager raid khong goi golem la", n == 0, n + " golem");
			// hai con ném lỗi thật giữa tick, một con ném đúng lúc gục: qua lưới của dqtoiuu rồi tới sổ của raid
			for (boolean guc : new boolean[] {false, true}) {
				Mob m = new net.minecraft.world.entity.monster.zombie.Zombie(w) {
					@Override
					public void tick() {
						if (guc) setHealth(0);
						throw new IllegalStateException("thu raid: quai nem loi, dang guc " + guc);
					}
				};
				m.setPos(GIUA.getX() + 0.5, GIUA.getY() + 1, GIUA.getZ() + 0.5);
				m.addTag(Chan.THE);
				Chan.song.add(m.getUUID());
				Raid.quai.put(m.getUUID(), new Raid.Con(m, "minecraft:zombie", false));
				w.addFreshEntity(m);
			}
		});
		cho(30);
		lam(() -> {
			kiem("quai nem loi thi server chay tiep, tinh la da ha, khong tha lai", p().daGiet == 2 && p().hang.isEmpty() && Raid.quai.size() == 2, "giet " + p().daGiet + ", cho " + p().hang + ", song " + Raid.quai.size());
		});
		// boss bị bỏ vì lỗi thì không gọi lại (gọi lại là lỗi tiếp, đợt kẹt mãi)
		for (String ma : List.of(RaidApi.ma().getFirst(), "minecraft:ravager")) {
			lam(() -> {
				Raid.donSach();
				Raid.Trum t = new Raid.Trum();
				t.ma = ma;
				t.mod = ma.contains(":");
				p().trum = t;
				p().vien = 100000;
				p().choDot = 0;
			});
			doi("boss " + ma + " ra de thu loi", 200, () -> Raid.bossDq != null || Raid.bossMod != null);
			cho(25);
			lam(() -> {
				Mob b = Raid.bossDq != null ? Raid.bossDq.than() : Raid.bossMod;
				b.addTag("dq.hong");
				b.discard();
			});
			cho(60);
			lam(() -> kiem("boss " + ma + " bi bo vi loi thi khong goi lai", p() != null && p().trum == null && Raid.bossDq == null && Raid.bossMod == null, p() == null ? "mat phien" : "trum " + (p().trum != null)));
		}
		lam(Raid::xoa);
		cho(10);
		java.util.Map<Entity, Vec3> dungYen = new java.util.HashMap<>();
		lam(() -> {
			anh = chup();
			truoc[0] = vat();
			// bò tự đi, thuyền bị quái chen thì trôi: chỉ những vật không tự nhúc nhích
			for (Entity e : w.getAllEntities()) if (e.entityTags().contains("thu.nha") && (e instanceof net.minecraft.world.entity.npc.villager.Villager || e instanceof net.minecraft.world.entity.decoration.ArmorStand || e instanceof net.minecraft.world.entity.decoration.ItemFrame)) dungYen.put(e, e.position());
			batDau();
			p().han = Long.MAX_VALUE / 2;
			p().so = 5; // đủ mọi loại nặng đô
		});
		// từng mẻ 45 con cho tới hết mọi loài
		int lo = (BeQuai.tatCa.size() + 44) / 45;
		int tranCu = CauHinh.tranSong; // cấu hình phát hành thấp hơn: ở đây cần cả mẻ cùng có mặt
		lam(() -> CauHinh.tranSong = 45);
		for (int m = 0; m < lo; m++) {
			int me = m;
			lam(() -> {
				Raid.donSach();
				p().trum = null;
				p().dot = 1;
				p().daGiet = 0;
				p().choDot = 0;
				List<String> ds = new ArrayList<>(BeQuai.tatCa.subList(me * 45, Math.min(BeQuai.tatCa.size(), (me + 1) * 45)));
				for (int i = 0; ds.size() < 45; i++) ds.add(BeQuai.tatCa.get(i % BeQuai.tatCa.size()));
				p().hang = ds;
				p().tong = 100000;
				soLoai += Math.min(45, BeQuai.tatCa.size() - me * 45);
			});
			doi("tha me " + me, 600, () -> p().hang.isEmpty());
			lam(() -> {
				DqRaid.LOG.info("[Thu] me {}: {} con song, {}", me, Raid.quai.size(), Raid.quai.values().stream().map(c -> c.id.replace("minecraft:", "")).distinct().toList());
				// dí sát nhà, ruộng, chuồng bò cho chúng có cái mà phá
				int i = 0;
				double[][] cho = {{0, 6.6}, {6.6, 0}, {-6.6, 0}, {0, -6.6}, {10, 2}, {-7, 2}, {3, 0}, {-3, 2}};
				for (Raid.Con c : Raid.quai.values()) {
					double[] d = cho[i++ % cho.length];
					if (i <= 32) c.m.teleportTo(GIUA.getX() + 0.5 + d[0], GIUA.getY(), GIUA.getZ() + 0.5 + d[1]);
					if (c.m instanceof Creeper x && i % 2 == 0) x.ignite();
				}
			});
			cho(600);
			lam(() -> luc[0] = System.nanoTime());
			cho(200);
			lam(() -> {
				double mspt = w.getServer().getAverageTickTimeNanos() / 1e6;
				msptMax = Math.max(msptMax, mspt);
				DqRaid.LOG.info("[Thu] me {}: con {} con, mspt {} (200 tick het {} ms)", me, Raid.quai.size(), Math.round(mspt * 10) / 10.0, (System.nanoTime() - luc[0]) / 1_000_000);
				kiem("me " + me + " khong doi khoi nao", khacKhoi().isEmpty(), khacKhoi());
			});
		}
		// boss mặt đất, lần lượt từng con
		lam(() -> {
			CauHinh.tranSong = tranCu;
			Raid.donSach();
			p().hang = new ArrayList<>();
			p().tong = 100000;
		});
		List<String> boss = new ArrayList<>(RaidApi.ma());
		boss.remove("hai_vuong");
		boss.addAll(List.of("mutantmonsters:mutant_skeleton", "mutantmonsters:mutant_enderman", "minecraft:wither", "minecraft:warden"));
		for (String ma : boss) {
			lam(() -> {
				Raid.donSach();
				Raid.Trum t = new Raid.Trum();
				t.ma = ma;
				t.mod = ma.contains(":");
				p().trum = t;
				p().vien = 100000;
				p().choDot = 0;
			});
			doi("boss " + ma + " ra", 200, () -> Raid.bossDq != null || Raid.bossMod != null);
			cho(20);
			lam(() -> {
				Mob b = Raid.bossDq != null ? Raid.bossDq.than() : Raid.bossMod;
				if (b != null) b.teleportTo(GIUA.getX() + 0.5, GIUA.getY() + (ma.equals("loi_dieu") ? 6 : 0), GIUA.getZ() + 8.5);
			});
			cho(500);
			lam(() -> {
				String k = khacKhoi();
				kiem("boss " + ma + " khong doi khoi nao", k.isEmpty(), k);
				if (!k.isEmpty()) anh = chup();
			});
		}
		lam(() -> {
			kiem("du loai da quan nhau", soLoai >= BeQuai.tatCa.size(), soLoai + " loai, mod " + BeQuai.mod.size());
			Raid.xoa();
			kiem("nha nguyen ven: khoi", khacKhoi().isEmpty(), khacKhoi());
			String sau = vat();
			kiem("nha nguyen ven: dan lang, bo, gia treo, khung, thuyen", sau.equals(truoc[0]), "truoc " + truoc[0] + " | sau " + sau + " | cho (tu giua san) " + choVat() + ", doi cho " + soLanDoi + " lan");
			List<String> doi = dungYen.entrySet().stream().filter(x -> x.getKey().position().distanceTo(x.getValue()) > 1)
				.map(x -> x.getKey().getType().toShortString() + " " + BlockPos.containing(x.getValue()).subtract(GIUA).toShortString() + " -> " + x.getKey().blockPosition().subtract(GIUA).toShortString()).toList();
			kiem("nha nguyen ven: dan lang, gia treo, khung khong bi doi cho", dungYen.size() == 4 && doi.isEmpty(), dungYen.size() + " vat, doi " + doi);
			kiem("nguoi choi thi van bi danh", nguoi.stream().mapToInt(n -> n.trung).sum() > 0, nguoi.stream().map(n -> n.trung).toList());
			kiem("mspt duoi 35", msptMax > 0 && msptMax < 35, Math.round(msptMax * 10) / 10.0);
			kiem("don sach sau cung", soRaid() == 0, soRaid());
		});
	}
}
