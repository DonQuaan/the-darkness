package dqraid;

import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.CommandDispatcher;
import dqboss.RaidApi;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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
	private static int dem;
	private static int dat;
	private static int hong;

	interface Buoc {
		boolean tick(int t) throws Exception;
	}

	interface Viec {
		void chay() throws Exception;
	}

	/** Người giả: ăn đòn thật nhưng không bao giờ chết. */
	static final class Nguoi extends FakePlayer {
		int trung;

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
			boolean k = super.hurtServer(w, s, st);
			if (getHealth() < getMaxHealth()) trung++;
			setHealth(getMaxHealth());
			return k;
		}

		@Override
		public void die(DamageSource s) {
			// không chết thật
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
		d.register(Commands.literal("dqraid-tukiem").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_OWNERS)).executes(c -> {
			if (c.getSource().getEntity() != null || !viec.isEmpty()) return 0;
			dat = 0;
			hong = 0;
			new TuKiem(c.getSource().getServer().overworld()).hen();
			c.getSource().sendSuccess(() -> Component.literal("da hen, xem log [Thu]"), false);
			return 1;
		}));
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
		ServerTickEvents.END_SERVER_TICK.register(s -> {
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
	private void hen() {
		var s = w.getServer();
		java.nio.file.Path tepCu = Raid.tep;
		Raid.So soCu = Raid.so;
		lam(() -> {
			Raid.tep = tepCu.resolveSibling("raid-tukiem.json");
			Raid.so = new Raid.So();
			Raid.ngayEp = 1; // ngày thật của thế giới thử có thể đã tới ngày raid
			dungSan();
			CauHinh.vung = List.of(new CauHinh.Vung("minecraft:overworld", GIUA.getX() - 14, GIUA.getZ() - 8, GIUA.getX() + 14, GIUA.getZ() + 8));
			vao(3);
		});
		cho(100);
		lichVaDot();
		bossHetGio();
		hetHan();
		xoaVaNoiLai();
		phaNha();
		lam(() -> {
			Raid.xoa();
			Raid.nguoiThu = null;
			Raid.ngayEp = -1;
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
			});
		}
		lam(() -> kiem("quai sot khong don qua tran", Raid.sot.size() <= Raid.tranSong(3) / 3, Raid.sot.size()));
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
			kiem("xoa sach khong sot", p() == null && soRaid() == 0 && Raid.quai.isEmpty() && Raid.sot.isEmpty() && Chan.song.isEmpty(), "con " + soRaid());
		});
	}

	/** Cả bầy đủ loại và mọi boss mặt đất quần nhau quanh nhà; so từng khối, đếm vật trước và sau. */
	private void phaNha() {
		var s = w.getServer();
		String[] truoc = new String[1];
		long[] luc = new long[1];
		lam(() -> {
			vao(4);
			dungIm(nguoi.get(3), 7, -7);
		});
		cho(40);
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
			kiem("doi chung: creeper thuong pha tuong", con[0] < 6, con[0] + "/6 con lai");
			kiem("creeper raid khong pha tuong", con[1] == 6, con[1] + "/6 con lai");
			for (int i = 0; i < 2; i++) for (int x = -1; x <= 1; x++) for (int y = 0; y < 2; y++) w.setBlock(GIUA.offset(-40 + i * 16 + x, y, -39), Blocks.AIR.defaultBlockState(), 2 | 16);
			for (ItemEntity e : w.getEntitiesOfClass(ItemEntity.class, new AABB(GIUA).inflate(NUA))) e.discard();
		});
		cho(40);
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
			Raid.xoa();
		});
		cho(10);
		lam(() -> {
			anh = chup();
			truoc[0] = vat();
			batDau();
			p().han = Long.MAX_VALUE / 2;
			p().so = 5; // đủ mọi loại nặng đô
		});
		// từng mẻ 45 con cho tới hết mọi loài
		int lo = (BeQuai.tatCa.size() + 44) / 45;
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
			kiem("nha nguyen ven: dan lang, bo, gia treo, khung, thuyen", sau.equals(truoc[0]), "truoc " + truoc[0] + " | sau " + sau);
			kiem("nguoi choi thi van bi danh", nguoi.stream().mapToInt(n -> n.trung).sum() > 0, nguoi.stream().map(n -> n.trung).toList());
			kiem("mspt duoi 35", msptMax > 0 && msptMax < 35, Math.round(msptMax * 10) / 10.0);
			kiem("don sach sau cung", soRaid() == 0, soRaid());
		});
	}
}
