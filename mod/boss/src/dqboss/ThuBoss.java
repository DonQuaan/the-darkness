package dqboss;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.CommandDispatcher;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Bộ tự kiểm, chỉ có trên server thử (tools/thu.sh): lệnh console /dqboss-tukiem [ma|phu], kết quả ở log, dòng [Thu]. */
final class ThuBoss {
	private static final boolean BAT = "local-test-token-000000".equals(System.getenv("BRIDGE_TOKEN"));
	/** Giữa sân thử. Sân nửa cạnh 44 khối ở độ cao 200, bể nước cho boss biển ở độ cao 230. */
	private static final BlockPos GIUA = new BlockPos(-632, 200, -72);
	private static final int NUA = 44;
	private static final Deque<Buoc> viec = new ArrayDeque<>();
	private static int dem;
	private static int dat;
	private static int hong;
	private static CommandDispatcher<CommandSourceStack> goc;

	interface Buoc {
		/** t = số tick đã chờ ở bước này; trả true khi xong. */
		boolean tick(int t) throws Exception;
	}

	interface Viec {
		void chay() throws Exception;
	}

	/** Người giả nằm trong danh sách người chơi của thế giới, ăn đòn thật nhưng không bao giờ chết. */
	static final class Nguoi extends FakePlayer {
		int trung;
		int lucDau = -1;
		double tong;
		double nangNhat;
		int gocTick;

		Nguoi(ServerLevel w, String ten) {
			super(w, new GameProfile(UUID.randomUUID(), ten));
		}

		/** MCEndgame lấy sức đánh từ chỉ số người chơi chứ không từ con số truyền vào. */
		void san(float st) {
			getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(Math.min(st, 2000));
			attackStrengthTicker = 1000;
		}

		void quen() {
			trung = 0;
			lucDau = -1;
			tong = 0;
			nangNhat = 0;
			gocTick = level().getServer().getTickCount();
			setHealth(getMaxHealth());
			removeAllEffects();
			damageCooldownTime = 0;
		}

		@Override
		public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
			return false;
		}

		@Override
		public boolean hurtServer(ServerLevel w, DamageSource s, float st) {
			damageCooldownTime = 0;
			setHealth(getMaxHealth());
			float a = getHealth();
			boolean k = super.hurtServer(w, s, st);
			double mat = a - getHealth();
			if (mat > 0.01) {
				trung++;
				if (lucDau < 0) lucDau = w.getServer().getTickCount() - gocTick;
				tong += mat;
				nangNhat = Math.max(nangNhat, st);
			}
			setHealth(getMaxHealth());
			return k;
		}

		@Override
		public void die(DamageSource s) {
			// chỉ ghi nhận, hurtServer hồi đầy máu ngay sau đó
		}
	}

	private final ServerLevel w;
	private Nguoi a;
	private Nguoi b;
	private Nguoi c;
	private Tran t;
	private double tam;
	private int demSo;
	private Arrow ten;

	private ThuBoss(ServerLevel w) {
		this.w = w;
	}

	static void lenh(CommandDispatcher<CommandSourceStack> d) {
		if (!BAT) return;
		goc = d;
		var l = Commands.literal("dqboss-tukiem").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_OWNERS));
		l.executes(x -> bat(x.getSource(), ""));
		l.then(Commands.argument("phan", net.minecraft.commands.arguments.StringArgument.word()).executes(x -> bat(x.getSource(), net.minecraft.commands.arguments.StringArgument.getString(x, "phan"))));
		d.register(l);
		ServerTickEvents.END_SERVER_TICK.register(s -> {
			for (int i = 0; i < 40; i++) { // nhiều bước không cần chờ thì làm luôn trong một tick
				Buoc x = viec.peek();
				if (x == null) return;
				boolean xong = true;
				try {
					xong = x.tick(dem++);
				} catch (Throwable e) {
					hong++;
					DqBoss.LOG.error("[Thu] HONG: nem loi", e);
				}
				if (!xong) return;
				if (viec.peek() == x) viec.poll();
				else viec.remove(x);
				dem = 0;
			}
		});
	}

	private static int bat(CommandSourceStack s, String phan) {
		if (s.getEntity() != null || !viec.isEmpty()) return 0; // chỉ console và rcon
		dat = 0;
		hong = 0;
		new ThuBoss(s.getServer().overworld()).hen(phan);
		s.sendSuccess(() -> Component.literal("da hen, xem log [Thu]"), false);
		return 1;
	}

	// ---------- Khung ----------
	private static void kiem(String ten, boolean ok, Object thay) {
		if (ok) dat++;
		else hong++;
		DqBoss.LOG.info("[Thu] {} {} ({})", ok ? "DAT " : "HONG", ten, thay);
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

	/** Chờ tới khi đúng; quá hạn thì báo hỏng. */
	private void doi(String ten, int toiDa, BooleanSupplier x) {
		viec.add(i -> {
			if (x.getAsBoolean()) return true;
			if (i < toiDa) return false;
			kiem(ten, false, "qua " + toiDa + " tick");
			return true;
		});
	}

	private static String f(double v) {
		return String.format(Locale.ROOT, "%.2f", v);
	}

	private void hen(String phan) {
		lam(this::dungSan);
		cho(40);
		lam(() -> kiem("san da nap", w.areEntitiesLoaded(new net.minecraft.world.level.ChunkPos(GIUA.getX() >> 4, GIUA.getZ() >> 4).pack()), "khoi doi so voi luc dau: " + soKhoi()));
		boolean co = false;
		for (LoaiBoss l : LoaiBoss.values()) if (phan.isEmpty() || phan.equals(l.ma)) {
			mot(l);
			co = true;
		}
		if (phan.isEmpty() || phan.equals("giap")) doGiap();
		if (phan.isEmpty() || phan.equals("phu")) phu();
		if (phan.isEmpty() || phan.equals("sach")) soPhat();
		if (phan.isEmpty() || phan.equals("soat")) soat();
		else if (!co && !phan.equals("giap") && !phan.equals("phu") && !phan.equals("sach")) lam(() -> kiem("ten phan", false, phan));
		lam(() -> {
			donSan();
			DqBoss.LOG.info("[Thu] TONG: {} dat, {} hong", dat, hong);
		});
	}

	/** Sổ phát lúc vào lần đầu, món dq_sach mở ra sổ mới nhất, kinh nghiệm boss. */
	private void soPhat() {
		lam(() -> {
			Nguoi n = new Nguoi(w, "ThuSach");
			n.setPos(san());
			SachBoss.phatLanDau(n);
			SachBoss.phatLanDau(n);
			int so = 0;
			for (int i = 0; i < n.getInventory().getContainerSize(); i++) if (n.getInventory().getItem(i).is(Items.WRITTEN_BOOK)) so += n.getInventory().getItem(i).getCount();
			kiem("so tay phat dung mot lan", so == 1, so);
			ItemStack mon = new ItemStack(Items.BOOK);
			net.minecraft.world.item.component.CustomData.update(DataComponents.CUSTOM_DATA, mon, t -> t.putString("dq_sach", "boss"));
			n.setItemInHand(InteractionHand.MAIN_HAND, mon);
			var kq = SachBoss.moSo(n, w, InteractionHand.MAIN_HAND);
			ItemStack sau = n.getItemInHand(InteractionHand.MAIN_HAND);
			kiem("mon dq_sach bam vao thanh so tay", kq == net.minecraft.world.InteractionResult.SUCCESS && sau.has(DataComponents.WRITTEN_BOOK_CONTENT), sau);
			n.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOOK));
			kiem("sach thuong thi de yen", SachBoss.moSo(n, w, InteractionHand.MAIN_HAND) == net.minecraft.world.InteractionResult.PASS && n.getItemInHand(InteractionHand.MAIN_HAND).is(Items.BOOK), "");
			kiem("kinh nghiem boss 800 toi 5000", PhanThuong.kinhNghiem(LoaiBoss.MOC_TINH) == 800 && PhanThuong.kinhNghiem(LoaiBoss.HU_KHONG) == 5000, PhanThuong.kinhNghiem(LoaiBoss.MOC_TINH) + " " + PhanThuong.kinhNghiem(LoaiBoss.HU_KHONG));
			SoTran.phatSach.remove(n.getUUID());
		});
	}

	// ---------- Sân ----------
	private void lenhMc(String s) {
		w.getServer().getCommands().performPrefixedCommand(w.getServer().createCommandSourceStack().withSuppressedOutput(), s);
	}

	private void dungSan() {
		int cr = (NUA >> 4) + 1;
		for (int x = -cr; x <= cr; x++) for (int z = -cr; z <= cr; z++) w.setChunkForced((GIUA.getX() >> 4) + x, (GIUA.getZ() >> 4) + z, true);
		lenhMc("time set midnight");
		lenhMc("weather clear");
		for (int x = -NUA; x <= NUA; x++) for (int z = -NUA; z <= NUA; z++) {
			w.setBlock(GIUA.offset(x, -1, z), Blocks.SMOOTH_STONE.defaultBlockState(), 2 | 16);
			for (int y = 0; y < 14; y++) if (!w.getBlockState(GIUA.offset(x, y, z)).isAir()) w.setBlock(GIUA.offset(x, y, z), Blocks.AIR.defaultBlockState(), 2 | 16);
		}
		for (int x = -14; x <= 14; x++) for (int z = -14; z <= 14; z++) for (int y = 30; y <= 48; y++) {
			boolean vo = Math.abs(x) == 14 || Math.abs(z) == 14 || y == 30;
			w.setBlock(GIUA.offset(x, y, z), vo ? Blocks.GLASS.defaultBlockState() : Blocks.WATER.defaultBlockState(), 2 | 16);
		}
		a = new Nguoi(w, "ThuA");
		b = new Nguoi(w, "ThuB");
		c = new Nguoi(w, "ThuC");
		vao(a, new Vec3(6, 0, 0));
	}

	private void vao(Nguoi n, Vec3 lech) {
		n.setPos(san().add(lech));
		n.quen();
		if (!w.players().contains(n)) w.players().add(n);
	}

	private void ra(Nguoi n) {
		w.players().remove(n);
	}

	private Vec3 san() {
		return Vec3.atBottomCenterOf(GIUA);
	}

	private Vec3 be() {
		return san().add(0, 36, 0);
	}

	/** Số khối của sân bị đổi so với lúc dựng. */
	private int soKhoi() {
		int n = 0;
		for (int x = -NUA; x <= NUA; x++) for (int z = -NUA; z <= NUA; z++) {
			if (!w.getBlockState(GIUA.offset(x, -1, z)).is(Blocks.SMOOTH_STONE)) n++;
			for (int y = 0; y < 10; y++) if (!w.getBlockState(GIUA.offset(x, y, z)).isAir()) n++;
		}
		return n;
	}

	private int soRac() {
		int n = 0;
		for (Entity e : w.getAllEntities()) if (e.entityTags().contains(DqBoss.THE) || e.entityTags().contains(DqBoss.LINH) || e.entityTags().contains(DqBoss.VAT)) n++;
		return n;
	}

	/** Kể rõ từng entity còn sót để lần ra nguồn gốc. */
	private String keRac() {
		StringBuilder s = new StringBuilder();
		for (Entity e : w.getAllEntities()) if (e.entityTags().contains(DqBoss.THE) || e.entityTags().contains(DqBoss.LINH) || e.entityTags().contains(DqBoss.VAT))
			s.append(e.getType().toShortString()).append(" tuoi ").append(e.tickCount).append(" cuoi ").append(e.getVehicle() == null ? "khong" : e.getVehicle().getType().toShortString()).append(" song ").append(SoTran.song.contains(e.getUUID())).append(' ').append(e.blockPosition().toShortString()).append("; ");
		return s.toString();
	}

	private int soDo() {
		return w.getEntitiesOfClass(ItemEntity.class, new AABB(GIUA).inflate(NUA + 20)).size();
	}

	private void donSan() {
		List.copyOf(SoTran.dang.values()).forEach(Tran::ketThuc);
		ra(a);
		ra(b);
		ra(c);
		for (ItemEntity e : w.getEntitiesOfClass(ItemEntity.class, new AABB(GIUA).inflate(NUA + 20))) e.discard();
		int cr = (NUA >> 4) + 1;
		for (int x = -cr; x <= cr; x++) for (int z = -cr; z <= cr; z++) w.setChunkForced((GIUA.getX() >> 4) + x, (GIUA.getZ() >> 4) + z, false);
	}

	// ---------- Đánh ----------
	private void danh(Nguoi n, Entity e, float st) {
		if (e instanceof Mob m) m.damageCooldownTime = 0;
		n.san(st);
		n.attack(e);
	}

	private Vec3 nhaCua(LoaiBoss l) {
		return switch (l.kieu) {
			case BO -> san();
			case BAY -> san().add(0, 7, 0);
			case BOI -> be();
		};
	}

	private void datCho(LoaiBoss l) {
		Vec3 n = nhaCua(l);
		t.boss.teleportTo(n.x, n.y, n.z);
		Vec3 p = l.kieu == LoaiBoss.Kieu.BOI ? be().add(5, 0, 0) : san().add(6, 0, 0);
		a.setPos(p);
		a.setDeltaMovement(Vec3.ZERO);
		t.muc = a;
		a.quen();
	}

	// ---------- Từng boss ----------
	private void mot(LoaiBoss l) {
		lam(() -> {
			DqBoss.LOG.info("[Thu] ===== {} {}", l.ma, l.ten);
			ra(b);
			ra(c);
			a.getInventory().clearContent();
			vao(a, l.kieu == LoaiBoss.Kieu.BOI ? new Vec3(5, 36, 0) : new Vec3(6, 0, 0));
			t = DqBoss.goi(l, w, nhaCua(l));
			t.thu = true;
			t.khongChem = true;
		});
		cho(12);
		lam(() -> {
			double mau = CauHinh.cua(l).mau();
			kiem(l.ma + " mau dung cau hinh", Math.abs(t.boss.getMaxHealth() - mau) < 1 && Math.abs(t.boss.getHealth() - t.boss.getMaxHealth()) < 1, f(t.boss.getHealth()) + "/" + f(t.boss.getMaxHealth()) + ", can " + mau);
			kiem(l.ma + " dau, thanh mau, trang suc", t.boss.entityTags().contains("dqboss." + l.ma) && t.soThanh() == 1 && t.soTrangSuc() == l.trangSuc.size() && t.boss.getPassengers().size() == l.trangSuc.size(), t.boss.entityTags() + " thanh " + t.soThanh() + " trang suc " + t.boss.getPassengers().size());
			kiem(l.ma + " khoi trang tri hien that", coKhoi(t.boss.getPassengers()), "");
			kiem(l.ma + " it nhat 3 chieu, 2 giai doan", l.chieu.size() >= 4 && l.soGd >= 2 && l.loi.length == l.soGd + 1, l.chieu.size() + " chieu, " + l.soGd + " giai doan");
			danh(a, t.boss, 50);
			kiem(l.ma + " bat tu luc moi hien", t.boss.getHealth() >= t.boss.getMaxHealth() - 0.01, f(t.boss.getHealth()));
		});
		doi(l.ma + " het bat tu", 100, () -> t.batTu == 0);
		lam(() -> {
			float truoc = t.boss.getHealth();
			danh(a, t.boss, 20);
			float mat = truoc - t.boss.getHealth();
			kiem(l.ma + " don 20 cua nguoi choi", mat > 3 && mat <= 21, "mat " + f(mat));
			truoc = t.boss.getHealth();
			t.boss.damageCooldownTime = 0;
			t.boss.hurtServer(w, w.damageSources().fall(), 100);
			t.boss.hurtServer(w, w.damageSources().lava(), 100);
			t.boss.hurtServer(w, w.damageSources().explosion(null, null), 100);
			kiem(l.ma + " moi truong khong lam dau", t.boss.getHealth() == truoc, f(t.boss.getHealth()));
			t.boss.setHealth(t.boss.getMaxHealth());
		});
		// đòn thường
		if (l.kieu != LoaiBoss.Kieu.BAY) lam(() -> {
			datCho(l);
			t.khongChem = false;
		});
		if (l.kieu != LoaiBoss.Kieu.BAY) doi(l.ma + " danh thuong toi noi", 160, () -> a.trung > 0);
		if (l.kieu != LoaiBoss.Kieu.BAY) lam(() -> {
			kiem(l.ma + " don thuong", a.trung > 0, "trung " + a.trung + ", goc " + f(a.nangNhat) + ", mat " + f(a.tong / Math.max(1, a.trung)));
			t.khongChem = true;
		});
		if (l.kieu == LoaiBoss.Kieu.BO || l == LoaiBoss.HAI_VUONG) lam(() -> {
			Arrow m = ten = new Arrow(w, a, new ItemStack(Items.ARROW), new ItemStack(Items.BOW));
			Vec3 b = t.bung();
			m.setPos(b.add(5, 0, 0)); // tên đi 3 khối mỗi tick: đặt ở 5 để không có tick nào dừng ngay trong thân boss đang bước tới
			m.shoot(-1, 0, 0, 3, 0);
			w.addFreshEntity(m);
			tam = t.boss.getHealth();
			t.khongChem = true;
		});
		if (l.kieu == LoaiBoss.Kieu.BO) {
			doi(l.ma + " trung ten", 20, () -> t.boss.getHealth() < tam);
			lam(() -> kiem(l.ma + " an ten", t.boss.getHealth() < tam, f(tam) + " -> " + f(t.boss.getHealth()) + ", ten " + ten.position() + " " + ten.isRemoved() + ", boss " + t.boss.position() + ", nguoi " + a.position() + " " + a.isAlive()));
		}
		for (int gd = 1; gd <= l.soGd; gd++) {
			int g = gd;
			for (Chieu x : l.chieu) if (x.gd() == g) chieu(l, x);
			if (g < l.soGd) {
				lam(() -> demSo = 0);
				viec.add(i -> {
					if (t.gd > g) return true;
					if (t.batTu == 0) {
						float truoc = t.boss.getHealth();
						danh(a, t.boss, 100000);
						demSo++;
						float mat = truoc - t.boss.getHealth();
						if (demSo == 1) kiem(l.ma + " tran moi don", mat <= t.boss.getMaxHealth() * 0.1201 && mat > 0, "mat " + f(mat) + " = " + f(100 * mat / t.boss.getMaxHealth()) + " %");
					}
					if (i > 200) {
						kiem(l.ma + " doi giai doan " + (g + 1), false, "gd " + t.gd);
						return true;
					}
					return false;
				});
				lam(() -> kiem(l.ma + " sang giai doan " + (g + 1), t.gd == g + 1 && Math.abs(t.tyLeMau() - l.nguong(g)) < 0.02 && t.batTu > 0, "sau " + demSo + " don manh, con " + f(100 * t.tyLeMau()) + " %"));
				doi(l.ma + " het bat tu", 100, () -> t.batTu == 0);
			}
		}
		// giết bằng sát thương thật
		lam(() -> {
			tam = soDo();
			demSo = 0;
			a.getInventory().clearContent();
		});
		viec.add(i -> {
			if (t.xong || i > 200) return true;
			danh(a, t.boss, 100000);
			demSo++;
			return t.xong;
		});
		cho(30);
		lam(() -> {
			boolean huyenThoai = false;
			int sach = 0;
			StringBuilder s = new StringBuilder();
			for (int i = 0; i < a.getInventory().getContainerSize(); i++) {
				ItemStack x = a.getInventory().getItem(i);
				if (x.isEmpty()) continue;
				var d = x.get(DataComponents.CUSTOM_DATA);
				if (d != null && d.copyTag().getStringOr("dq_boss", "").equals(l.ma)) huyenThoai = true;
				if (x.is(Items.ENCHANTED_BOOK)) sach++;
				s.append(x.getCount()).append(' ').append(x.getHoverName().getString()).append("; ");
			}
			kiem(l.ma + " chet sau don thuc su", t.xong && !SoTran.dang.containsKey(t.id), demSo + " don cuoi");
			kiem(l.ma + " thuong vao tui", huyenThoai, s + " sach: " + sach);
			kiem(l.ma + " boss khong roi do thuong", soDo() == (int) tam, (soDo() - (int) tam) + " vat pham tren dat " + doRoi());
			kiem(l.ma + " don sach", soRac() == 0 && t.soThanh() == 0 && t.linh.isEmpty() && t.soVat() == 0, "entity sot " + soRac() + ", thanh mau " + t.soThanh());
			kiem(l.ma + " khong pha khoi", soKhoi() == 0, soKhoi() + " khoi bi doi");
			SoTran.quenDaHa(a.getUUID());
		});
	}

	/** Khối trưng bày sai định dạng thì thành không khí, người chơi không thấy gì. */
	private static boolean coKhoi(List<Entity> ds) throws Exception {
		var m = net.minecraft.world.entity.Display.BlockDisplay.class.getDeclaredMethod("getBlockState");
		m.setAccessible(true);
		for (Entity e : ds) if (e instanceof net.minecraft.world.entity.Display.BlockDisplay && ((BlockState) m.invoke(e)).isAir()) return false;
		return true;
	}

	private String doRoi() {
		StringBuilder s = new StringBuilder();
		for (ItemEntity e : w.getEntitiesOfClass(ItemEntity.class, new AABB(GIUA).inflate(NUA + 20))) s.append(e.getItem().getHoverName().getString()).append(", ");
		return s.toString();
	}

	private void chieu(LoaiBoss l, Chieu x) {
		String ten = l.ma + " [" + x.gd() + "] " + x.ten();
		int[] linh = new int[1];
		int[] vat = new int[1];
		double[] phan = {-1, -1};
		boolean[] anh = new boolean[1];
		lam(() -> {
			t.linh.values().stream().map(y -> y.m).toList().forEach(DqBoss::bien);
			t.linh.clear();
			t.khienLinh = 0;
			datCho(l);
			// cho mặt đất trước mặt boss đủ chỗ; boss dùng chiêu đúng tên này
			t.raChieu(x);
			tam = t.boss.getHealth();
			if (x.ten().equals("Mầm Sống")) t.boss.setHealth(t.boss.getMaxHealth() * 0.4f);
		});
		viec.add(i -> {
			if (List.of("Cát Lún", "Xoáy Nước", "Vực Thẳm", "Hố Đen").contains(x.ten())) { // người giả không tự trôi theo lực hút
				a.move(net.minecraft.world.entity.MoverType.SELF, a.getDeltaMovement());
				a.setDeltaMovement(a.getDeltaMovement().scale(0.8).add(0, l.kieu == LoaiBoss.Kieu.BOI ? 0 : -0.08, 0));
			}
			if (!anh[0]) for (Entity e : w.getEntitiesOfClass(Entity.class, new AABB(t.boss.blockPosition()).inflate(40), e -> e.entityTags().contains(DqBoss.VAT))) if (!coKhoi(List.of(e))) anh[0] = true;
			linh[0] = Math.max(linh[0], t.linh.size());
			vat[0] = Math.max(vat[0], t.soVat());
			if (x.ten().equals("Khiên Phản Chiếu") && i == 40) {
				float truoc = t.boss.getHealth();
				danh(a, t.boss, 20);
				phan[0] = truoc - t.boss.getHealth();
				phan[1] = a.tong;
			}
			if (x.ten().equals("Tiếng Thét Câm") && i == 55) a.setPos(a.position().add(2, 0, 0));
			if (x.ten().equals("Phân Thân") && i == 60) for (var y : List.copyOf(t.linh.values())) if (y == t.linh.values().iterator().next()) {
				a.setPos(y.m.position().add(1, 0, 0));
				danh(a, y.m, 50);
			}
			if (x.ten().equals("Phân Thân") && i == 130) danh(a, t.boss, 60);
			return i > 420 || i > 3 && t.ranh() && !t.dangChoang() || x.ten().equals("Mầm Sống") && i > 120;
		});
		lam(() -> {
			boolean goi = List.of("Mầm Sống", "Tắt Đèn", "Vệ Binh Lăng Mộ", "Âm Binh", "Gầm Thét", "Quân Tuyết", "Cận Vệ San Hô", "Phán Quan").contains(x.ten());
			String s = "bao truoc " + a.lucDau + " tick, trung " + a.trung + " lan, goc " + f(a.nangNhat) + ", mat " + f(a.tong) + ", linh " + linh[0] + ", vat " + vat[0];
			if (x.ten().equals("Khiên Phản Chiếu")) kiem(ten, phan[0] == 0 && phan[1] > 0, "boss mat " + f(phan[0]) + ", nguoi danh mat " + f(phan[1]));
			else if (goi) kiem(ten, linh[0] >= 2 && (x.ten().equals("Mầm Sống") ? t.boss.getHealth() > t.boss.getMaxHealth() * 0.4f + 1 : true) && (a.lucDau < 0 || a.lucDau >= 16), s + ", mau boss " + f(100 * t.tyLeMau()) + " %");
			else kiem(ten, a.trung > 0 && a.lucDau >= 16, s);
			if (vat[0] > 0) kiem(ten + ": khoi trung bay hien that", !anh[0], "");
			if (x.ten().equals("Phán Quan")) {
				float truoc = t.boss.getHealth();
				danh(a, t.boss, 50);
				kiem(ten + ": con ho ve thi boss khong dau", t.boss.getHealth() == truoc && t.khienLinh == 2, "khien " + t.khienLinh);
			}
			if (goi) {
				int n = soDo();
				for (var y : List.copyOf(t.linh.values())) danh(a, y.m, 5000);
				kiem(ten + ": linh chet khong roi do", t.linh.isEmpty() && soDo() == n && t.khienLinh == 0, "con " + t.linh.size() + ", do roi " + (soDo() - n));
			}
			if (x.ten().equals("Mầm Sống")) t.boss.setHealth((float) tam);
			kiem(ten + ": boss tro lai binh thuong", !t.dangAn() && Math.abs(t.boss.getAttributeValue(Attributes.SCALE) - l.co) < 0.01, "co " + f(t.boss.getAttributeValue(Attributes.SCALE)));
		});
		doi(ten + " het do trung bay", 200, () -> t.soVat() == 0 && t.ranh());
	}

	// ---------- Các tình huống khác ----------
	private void goiMoi(LoaiBoss l) {
		t = DqBoss.goi(l, w, nhaCua(l));
		t.thu = true;
		t.khongChem = true;
		t.batTu = 0;
	}

	private void phu() {
		lam(() -> DqBoss.LOG.info("[Thu] ===== phu"));
		doNhip("khi ranh");

		// chia thưởng theo sát thương, máu theo số người
		lam(() -> {
			vao(a, new Vec3(6, 0, 0));
			vao(b, new Vec3(0, 0, 6));
			vao(c, new Vec3(-6, 0, 0));
			for (Nguoi n : List.of(a, b, c)) n.getInventory().clearContent();
			goiMoi(LoaiBoss.HEO_VUONG);
		});
		cho(12);
		lam(() -> {
			t.batTu = 0;
			double can = CauHinh.cua(LoaiBoss.HEO_VUONG).mau() * (1 + 2 * CauHinh.mauMoiNguoi);
			kiem("mau theo 3 nguoi", Math.abs(t.boss.getMaxHealth() - can) < 1, f(t.boss.getMaxHealth()) + ", can " + f(can));
			danh(c, t.boss, 6);
			danh(b, t.boss, 200);
			kiem("ghi cong dung nguoi", t.gop.size() == 3 || t.gop.size() == 2, t.gop.values());
			ra(b); // b thoát trước khi boss chết
		});
		viec.add(i -> {
			if (t.batTu == 0) danh(a, t.boss, 100000);
			return t.xong || i > 400;
		});
		cho(2);
		lam(() -> {
			kiem("nguoi danh nhieu co thuong", !a.getInventory().isEmpty(), "xong " + t.xong);
			kiem("gop duoi 3% khong co thuong", c.getInventory().isEmpty(), "c goc " + t.gop.get(c.getUUID()));
			kiem("nguoi da thoat duoc de danh", SoTran.no.containsKey(b.getUUID()) && b.getInventory().isEmpty(), SoTran.no.size() + " nguoi con no");
			vao(b, new Vec3(0, 0, 6));
			PhanThuong.traNo(b);
			kiem("vao lai thi nhan du", !b.getInventory().isEmpty() && !SoTran.no.containsKey(b.getUUID()), b.getInventory().getItem(0).getHoverName().getString());
			ra(b);
			ra(c);
			SoTran.quenDaHa(a.getUUID());
			SoTran.quenDaHa(b.getUUID());
		});

		// đứng trên cột
		lam(() -> {
			goiMoi(LoaiBoss.TUONG_QUAN);
			for (int y = 0; y < 12; y++) w.setBlock(GIUA.offset(8, y, 0), Blocks.DIRT.defaultBlockState(), 2);
			a.setPos(Vec3.atBottomCenterOf(GIUA.offset(8, 12, 0)));
			a.quen();
		});
		doi("dung cot van bi danh", 400, () -> a.trung > 0);
		lam(() -> {
			kiem("dung tren cot 12 khoi van an don", a.trung > 0, "sau " + a.lucDau + " tick");
			for (int y = 0; y < 12; y++) w.setBlock(GIUA.offset(8, y, 0), Blocks.AIR.defaultBlockState(), 2);
			// nhốt boss trong đá
			t.veNha();
			a.setPos(san().add(10, 0, 0));
			for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) for (int y = 0; y < 5; y++) if (Math.abs(x) == 2 || Math.abs(z) == 2 || y == 4) w.setBlock(GIUA.offset(x, y, z), Blocks.OBSIDIAN.defaultBlockState(), 2);
		});
		doi("nhot trong hop da", 400, () -> t.boss.position().distanceTo(san()) > 4);
		lam(() -> {
			kiem("nhot trong hop obsidian thi boss thoat ra", t.boss.position().distanceTo(san()) > 4 && t.trong(t.boss.position()), "cach " + f(t.boss.position().distanceTo(san())));
			int con = 0;
			for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) for (int y = 0; y < 5; y++) {
				if (w.getBlockState(GIUA.offset(x, y, z)).is(Blocks.OBSIDIAN)) con++;
				w.setBlock(GIUA.offset(x, y, z), Blocks.AIR.defaultBlockState(), 2);
			}
			kiem("khong pha hop", con == 89, con + " khoi obsidian con nguyen");
			// bắn từ xa
			t.veNha();
			a.setPos(san().add(42, 0, 0));
			float truoc = t.boss.getHealth();
			danh(a, t.boss, 50);
			kiem("dung xa hon " + CauHinh.tamDanhXa + " khoi thi khong gay sat thuong", t.boss.getHealth() == truoc, f(t.boss.getHealth()));
			// bỏ đi
			a.setPos(san().add(6, 0, 0));
			danh(a, t.boss, 100000);
			tam = t.tyLeMau();
			CauHinh.bienMatSauGiay = 40;
			a.setPos(san().add(300, 0, 0));
		});
		doi("hoi mau khi bi bo", 1200, () -> t.xong || t.tyLeMau() >= 1);
		lam(() -> kiem("nguoi choi bo di thi boss hoi day mau", !t.xong && t.tyLeMau() >= 1 && t.gop.isEmpty(), f(100 * tam) + " % -> " + f(100 * t.tyLeMau()) + " %, thanh mau " + t.soThanh()));
		doi("bien mat khi bi bo lau", 1200, () -> t.xong);
		lam(() -> {
			kiem("bo lau thi bien mat, khong sot gi", t.xong && soRac() == 0 && t.soThanh() == 0, soRac() + " entity sot");
			CauHinh.doc();
			vao(a, new Vec3(6, 0, 0));
		});

		// đâm tường
		lam(() -> {
			goiMoi(LoaiBoss.HEO_VUONG);
			for (int z = -4; z <= 4; z++) for (int y = 0; y < 5; y++) w.setBlock(GIUA.offset(7, y, z), Blocks.STONE.defaultBlockState(), 2);
			a.setPos(san().add(6, 0, 0));
		});
		cho(12);
		lam(() -> {
			t.boss.teleportTo(san().x, san().y, san().z);
			t.muc = a;
			t.raChieu(LoaiBoss.HEO_VUONG.chieu.getFirst());
		});
		doi("huc tuong", 200, () -> t.dangChoang());
		lam(() -> {
			kiem("huc vao tuong thi choang", t.dangChoang(), "");
			float truoc = t.boss.getHealth();
			danh(a, t.boss, 20);
			kiem("choang thi an don dau hon", truoc - t.boss.getHealth() > 10, "mat " + f(truoc - t.boss.getHealth()));
			for (int z = -4; z <= 4; z++) for (int y = 0; y < 5; y++) w.setBlock(GIUA.offset(7, y, z), Blocks.AIR.defaultBlockState(), 2);
			t.ketThuc();
		});

		// vòng an toàn thật sự an toàn
		lam(() -> {
			goiMoi(LoaiBoss.BANG_VUONG);
		});
		cho(12);
		lam(() -> {
			datCho(LoaiBoss.BANG_VUONG);
			t.raChieu(LoaiBoss.BANG_VUONG.chieu.getFirst());
		});
		cho(3);
		lam(() -> {
			Entity v = null;
			for (Entity e : w.getEntitiesOfClass(Entity.class, new AABB(GIUA).inflate(20), e -> e.is(EntityTypes.TEXT_DISPLAY) && e.entityTags().contains(DqBoss.VAT))) v = e;
			a.setPos(v.position());
			a.quen();
		});
		cho(75);
		lam(() -> {
			kiem("dung trong vong lua thi khong sao", a.trung == 0, a.trung + " lan trung");
			t.ketThuc();
		});

		lam(() -> kiem("ket thuc giua chung khong sot gi", soRac() == 0, keRac()));

		goNap(LoaiBoss.THACH_VE, null);
		goNap(LoaiBoss.HU_KHONG, "Phân Thân"); // giữa chiêu có bản sao và khối trưng bày
		goNap(LoaiBoss.DIEM_VUONG, "Phán Quan");

		// chi phí khi đang đánh thật
		lam(() -> {
			goiMoi(LoaiBoss.DIEM_VUONG);
			t.thu = false;
			t.khongChem = false;
			a.setPos(san().add(6, 0, 0));
		});
		doNhip("khi danh Diem Vuong");
		lam(() -> {
			kiem("tu ra chieu", t.demChieu >= 3, t.demChieu + " chieu trong 600 tick");
			t.ketThuc();
		});
		cho(5);

		nghiThuc();
		tuNhien();
		lam(this::chiSo);
		lam(() -> {
			var s = goc.getRoot().getChild("boss");
			kiem("lenh /boss chi cua mod nay", s.getChildren().size() == 4 + LoaiBoss.values().length, s.getChildren().stream().map(x -> x.getName()).toList());
			var b = SachBoss.sach().get(DataComponents.WRITTEN_BOOK_CONTENT);
			int dai = b.getPages(false).stream().mapToInt(x -> x.getString().length()).max().orElse(0);
			kiem("sach huong dan", b.pages().size() == 26 && dai < 330, b.pages().size() + " trang, trang dai nhat " + dai + " chu");
			DqBoss.LOG.info("[Thu] trang sach mau: {}", b.getPages(false).get(2).getString().replace('\n', '|'));
		});
	}

	// ---------- Các lỗi đã gặp: mỗi lỗi một ca, để không tái phát ----------
	private void soat() {
		lam(() -> DqBoss.LOG.info("[Thu] ===== soat"));
		xoaNgang();
		roiTran(LoaiBoss.DIEM_VUONG, "Cột Lửa Địa Ngục", 8, false);
		roiTran(LoaiBoss.DIEM_VUONG, "Cột Lửa Địa Ngục", 8, true);
		roiTran(LoaiBoss.DIEM_VUONG, "Xích Linh Hồn", 12, false);
		roiTran(LoaiBoss.DIEM_VUONG, "Xích Linh Hồn", 12, true);
		roiTran(LoaiBoss.PHARAOH, "Lời Nguyền Xác Ướp", 20, true);
		roiTran(LoaiBoss.TUONG_QUAN, "Ném Đầu", 30, true);
		roiTran(LoaiBoss.TUONG_QUAN, null, 10, false);
		vaoSau(LoaiBoss.HU_KHONG, 20);
		vaoSau(LoaiBoss.HEO_VUONG, 20);
		vaoSau(LoaiBoss.THACH_VE, 100000);
		vang(240, false);
		vang(900, true);
		nhot(LoaiBoss.LOI_DIEU, 3, 3, 4);
		nhot(LoaiBoss.LOI_DIEU, 6, 6, 8);
		nhot(LoaiBoss.HAI_VUONG, 2, 2, 6);
		nhot(LoaiBoss.HAI_VUONG, 5, 5, 8);
		for (int i = 0; i < 3; i++) troi(LoaiBoss.HU_KHONG, "Sụp Đổ", san().add(NUA - 3, 0, 0));
		Vec3 dao = san().add(-30, 20, 0); // đảo nổi 15 x 15: vòng trôi hơn 8 khối nên chắc chắn chạm mép
		lam(() -> datDao(dao, Blocks.END_STONE.defaultBlockState()));
		for (int i = 0; i < 4; i++) troi(LoaiBoss.HU_KHONG, "Sụp Đổ", dao);
		for (int i = 0; i < 3; i++) troi(LoaiBoss.LOI_DIEU, "Mắt Bão", dao);
		lam(() -> datDao(dao, Blocks.AIR.defaultBlockState()));
		day();
		linhDanh(LoaiBoss.THO_MO, "Tắt Đèn");
		linhDanh(LoaiBoss.PHARAOH, "Vệ Binh Lăng Mộ");
		linhDanh(LoaiBoss.TUONG_QUAN, "Âm Binh");
		linhDanh(LoaiBoss.HEO_VUONG, "Gầm Thét");
		linhDanh(LoaiBoss.BANG_VUONG, "Quân Tuyết");
		linhDanh(LoaiBoss.HAI_VUONG, "Cận Vệ San Hô");
		linhDanh(LoaiBoss.DIEM_VUONG, "Phán Quan");

		// mầm sống không được làm boss tụt máu
		lam(() -> {
			vao(a, new Vec3(6, 0, 0));
			goiMoi(LoaiBoss.MOC_TINH);
		});
		cho(12);
		lam(() -> {
			t.gd = 2;
			t.boss.setHealth(t.boss.getMaxHealth() * 0.86f);
			tam = t.boss.getHealth();
			t.raChieu(chieuTen(LoaiBoss.MOC_TINH, "Mầm Sống"));
		});
		cho(110);
		lam(() -> {
			kiem("mam song khong lam boss tut mau", t.linh.size() > 0 && t.boss.getHealth() >= tam, f(tam) + " -> " + f(t.boss.getHealth()));
			t.ketThuc();
		});

		// trả nợ cho người đang nằm ở màn hình chết
		lam(() -> {
			vao(b, new Vec3(0, 0, 6));
			b.getInventory().clearContent();
			SoTran.ghiNo(b.getUUID(), new SoTran.No(LoaiBoss.HU_KHONG, true));
			b.setHealth(0);
			PhanThuong.traNo(b);
			kiem("dang chet thi chua tra no", b.getInventory().isEmpty() && SoTran.no.containsKey(b.getUUID()), "song " + b.isAlive());
			b.setHealth(b.getMaxHealth());
			PhanThuong.traNo(b);
			kiem("hoi sinh roi moi tra", !b.getInventory().isEmpty() && !SoTran.no.containsKey(b.getUUID()), b.getInventory().getItem(0).getHoverName().getString());
			b.getInventory().clearContent();
			ra(b);
		});
		cho(5);
		lam(() -> kiem("soat xong khong sot entity nao", soRac() == 0 && SoTran.dang.isEmpty(), keRac()));
	}

	private static Chieu chieuTen(LoaiBoss l, String ten) {
		for (Chieu x : l.chieu) if (x.ten().equals(ten)) return x;
		throw new IllegalArgumentException(ten);
	}

	/** Boss bị gỡ khỏi thế giới mà không chết. */
	private void xoaNgang() {
		for (LoaiBoss l : List.of(LoaiBoss.TUONG_QUAN, LoaiBoss.THACH_VE)) {
			lam(() -> {
				vao(a, new Vec3(6, 0, 0));
				goiMoi(l);
			});
			cho(12);
			lam(() -> {
				kiem(l.ma + ": truoc khi doi do kho", t.soThanh() == 1 && !t.xong, "thanh " + t.soThanh());
				lenhMc("difficulty peaceful");
			});
			cho(12);
			lam(() -> {
				kiem(l.ma + ": doi sang Yen binh thi tran ket thuc", t.xong && SoTran.dang.isEmpty() && t.soThanh() == 0 && soRac() == 0, "xong " + t.xong + ", thanh " + t.soThanh() + ", tran " + SoTran.dang.size() + ", rac " + soRac());
				kiem(l.ma + ": Yen binh thi khong goi duoc", DqBoss.goi(l, w, nhaCua(l)) == null && SoTran.dang.isEmpty(), "");
				lenhMc("difficulty normal");
			});
			cho(3);
		}
		lam(() -> goiMoi(LoaiBoss.TUONG_QUAN));
		cho(12);
		lam(() -> {
			t.raChieu(chieuTen(LoaiBoss.TUONG_QUAN, "Âm Binh"));
		});
		cho(40);
		lam(() -> {
			demSo = soRac();
			t.boss.discard();
		});
		cho(2);
		lam(() -> kiem("bi mod khac xoa giua tran thi ket thuc sach", t.xong && SoTran.dang.isEmpty() && t.soThanh() == 0 && soRac() == 0, "truoc do " + demSo + " entity, sau " + soRac() + ", thanh " + t.soThanh()));
	}

	/** Hai người đánh, một người rời đi giữa chiêu: không ai được động tới người đó nữa, và không chunk nào bị nạp vì họ. chieu null = cú giật chống mẹo. */
	private void roiTran(LoaiBoss l, String chieu, int luc, boolean doiChieu) {
		String ten = l.ma + " " + (chieu == null ? "giat xuong" : chieu) + ", mot nguoi " + (doiChieu ? "sang Nether" : "di xa 60.000 khoi");
		ServerLevel ne = w.getServer().getLevel(net.minecraft.world.level.Level.NETHER);
		Vec3 xa = doiChieu ? new Vec3(-632 * 8, 90, -72 * 8) : new Vec3(-632 + 60000, 200, -72);
		int[] truoc = new int[1];
		lam(() -> {
			vao(a, new Vec3(9, 0, 0));
			vao(b, new Vec3(0, 0, 4));
			goiMoi(l);
		});
		cho(12);
		lam(() -> {
			t.muc = a;
			if (chieu == null) {
				a.setPos(san().add(6, 10, 0));
				t.batKe(true);
			} else {
				t.raChieu(chieuTen(l, chieu));
			}
		});
		cho(luc);
		lam(() -> {
			w.players().remove(a);
			a.setPos(xa);
			if (doiChieu) {
				a.setServerLevel(ne);
				ne.players().add(a);
			} else {
				w.players().add(a);
			}
			a.quen();
			a.setDeltaMovement(Vec3.ZERO);
			truoc[0] = w.getChunkSource().getLoadedChunksCount();
			DqBoss.nang = 0;
		});
		cho(130);
		lam(() -> {
			boolean nap = Ve.nap(w, xa.x, xa.z);
			kiem(ten + ": khong bi dong toi", a.trung == 0 && a.getDeltaMovement().equals(Vec3.ZERO), "trung " + a.trung + ", van toc " + a.getDeltaMovement() + ", nguoi o lai trung " + b.trung);
			kiem(ten + ": khong nap chunk, khong khung", !nap && DqBoss.nang < 50_000_000L, "chunk " + truoc[0] + " -> " + w.getChunkSource().getLoadedChunksCount() + ", tick nang nhat " + f(DqBoss.nang / 1e6) + " ms");
			if (doiChieu) {
				ne.players().remove(a);
				a.setServerLevel(w);
			} else {
				ra(a);
			}
			ra(b);
			t.ketThuc();
		});
		cho(3);
	}

	/** Người thứ hai, thứ ba vào sau: tỷ lệ máu chỉ được tụt đúng bằng sát thương vừa gây. */
	private void vaoSau(LoaiBoss l, float st) {
		lam(() -> {
			vao(a, new Vec3(4, 0, 0));
			goiMoi(l);
		});
		cho(12);
		lam(() -> {
			t.batTu = 0;
			for (Nguoi n : List.of(a, b, c)) {
				if (n != a) vao(n, new Vec3(-4, 0, n == b ? 2 : -2));
				float max = t.boss.getMaxHealth();
				double tyLe = t.tyLeMau();
				danh(n, t.boss, st);
				double can = Math.max(l.nguong(1), tyLe - t.gop.getOrDefault(n.getUUID(), 0f) / max); // đòn qua mốc giai đoạn thì dừng đúng ở mốc
				int gd = can == l.nguong(1) ? 2 : 1;
				int so = n == a ? 1 : n == b ? 2 : 3;
				double canMax = CauHinh.cua(l).mau() * (1 + (so - 1) * CauHinh.mauMoiNguoi);
				kiem(l.ma + ": nguoi thu " + so + " vao, don " + (int) st, t.gop.containsKey(n.getUUID()) && Math.abs(t.tyLeMau() - can) < 0.001 && Math.abs(t.boss.getMaxHealth() - canMax) < 1 && t.gd == gd,
					f(100 * tyLe) + " % -> " + f(100 * t.tyLeMau()) + " % (can " + f(100 * can) + "), mau " + f(t.boss.getHealth()) + "/" + f(t.boss.getMaxHealth()) + ", giai doan " + t.gd);
			}
			ra(b);
			ra(c);
			t.ketThuc();
		});
		cho(3);
	}

	/** Người chơi chết hoặc đi mất, chunk gỡ nạp: quay lại thì boss đã hồi máu theo thời gian vắng. */
	private void vang(int lau, boolean day) {
		String ten = "vang " + lau + " tick";
		lam(() -> {
			vao(a, new Vec3(6, 0, 0));
			goiMoi(LoaiBoss.THACH_VE);
		});
		cho(12);
		lam(() -> {
			for (int i = 0; i < (day ? 4 : 2); i++) {
				t.batTu = 0;
				danh(a, t.boss, 100000);
			}
			tam = t.tyLeMau();
			demSo = t.gd;
			ra(a);
			napSan(false);
		});
		doi(ten, 1200, () -> t.boss == null);
		cho(lau);
		lam(() -> {
			napSan(true);
			vao(a, new Vec3(6, 0, 0));
		});
		doi(ten + ": nap lai", 600, () -> t.boss != null);
		cho(12);
		lam(() -> {
			double x = t.tyLeMau();
			boolean ok = day ? x >= 1 && t.gop.isEmpty() && t.gd == 1 : x > tam + 0.05 && x < 1 && !t.gop.isEmpty();
			kiem(ten + ", chunk da go nap: boss van hoi mau", ok, f(100 * tam) + " % giai doan " + demSo + " -> " + f(100 * x) + " % giai doan " + t.gd + ", so nguoi con ghi cong " + t.gop.size());
			t.ketThuc();
		});
		cho(5);
	}

	/** Nhốt con bay, con bơi trong hộp obsidian; nua = nửa cạnh trong hộp. Boss đánh thật. */
	private void nhot(LoaiBoss l, int nuaX, int nuaZ, int cao) {
		boolean boi = l.kieu == LoaiBoss.Kieu.BOI;
		String ten = "nhot " + l.ma + " trong hop " + (2 * nuaX + 1) + "x" + cao + "x" + (2 * nuaZ + 1);
		int[] ngoai = {-1, 0};
		BlockPos day = GIUA.offset(0, boi ? 34 : 5, 0);
		AABB trong = new AABB(day.getX() - nuaX - 1, day.getY() - 1, day.getZ() - nuaZ - 1, day.getX() + nuaX + 2, day.getY() + cao + 1, day.getZ() + nuaZ + 2);
		lam(() -> {
			vao(a, boi ? new Vec3(11, 36, 0) : new Vec3(13, 0, 0));
			goiMoi(l);
			t.boss.setPos(Vec3.atBottomCenterOf(day).add(0, 0.5, 0));
			hop(day, nuaX, nuaZ, cao, Blocks.OBSIDIAN.defaultBlockState(), boi);
			t.thu = false;
			t.khongChem = false;
		});
		viec.add(i -> {
			if (t.dangChoang()) ngoai[1]++;
			if (!trong.contains(t.boss.position())) ngoai[0] = i;
			return ngoai[0] >= 0 || i > 1200;
		});
		lam(() -> {
			kiem(ten + ": thoat ra duoc", ngoai[0] >= 0 && ngoai[0] < 700, "sau " + ngoai[0] + " tick, choang " + ngoai[1] + " tick, cach nguoi " + f(t.boss.position().distanceTo(a.position())));
			t.ketThuc();
			int con = hop(day, nuaX, nuaZ, cao, boi ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState(), boi);
			kiem(ten + ": hop con nguyen", con == (2 * nuaX + 3) * (2 * nuaZ + 3) * (cao + 2) - (2 * nuaX + 1) * (2 * nuaZ + 1) * cao, con + " khoi");
		});
		cho(5);
	}

	/** Dựng vỏ hộp bằng khối k, trả số khối obsidian có sẵn trước đó. */
	private int hop(BlockPos day, int nuaX, int nuaZ, int cao, BlockState k, boolean boi) {
		int n = 0;
		for (int x = -nuaX - 1; x <= nuaX + 1; x++) for (int z = -nuaZ - 1; z <= nuaZ + 1; z++) for (int y = -1; y <= cao; y++) {
			if (Math.abs(x) <= nuaX && Math.abs(z) <= nuaZ && y >= 0 && y < cao) continue;
			BlockPos o = day.offset(x, y, z);
			if (w.getBlockState(o).is(Blocks.OBSIDIAN)) n++;
			w.setBlock(o, k, 2 | 16);
		}
		return n;
	}

	private void datDao(Vec3 c, BlockState k) {
		for (int x = -7; x <= 7; x++) for (int z = -7; z <= 7; z++) w.setBlock(BlockPos.containing(c).offset(x, -1, z), k, 2 | 16);
	}

	/** Người đứng gần mép vực: vòng an toàn biết trôi không bao giờ được ra ngoài mép. */
	private void troi(LoaiBoss l, String chieu, Vec3 cho) {
		int[] n = new int[2];
		Vec3[] dau = new Vec3[1];
		double[] xa = new double[1];
		lam(() -> {
			vao(a, cho.subtract(san()));
			goiMoi(l);
			t.boss.setPos(cho.add(-4, l.kieu == LoaiBoss.Kieu.BAY ? 6 : 0, 0));
		});
		cho(12);
		lam(() -> {
			t.muc = a;
			t.raChieu(chieuTen(l, chieu));
		});
		viec.add(i -> {
			for (Entity e : w.getEntitiesOfClass(Entity.class, new AABB(GIUA).inflate(NUA + 24, 28, NUA + 24), e -> e.is(EntityTypes.TEXT_DISPLAY) && e.entityTags().contains(DqBoss.VAT))) {
				n[0]++;
				if (!Ve.ran(w, e.getX(), e.getY() - 0.3, e.getZ())) n[1]++;
				if (dau[0] == null) dau[0] = e.position();
				xa[0] = Math.max(xa[0], e.position().distanceTo(dau[0]));
			}
			return t.ranh() || i > 260;
		});
		lam(() -> {
			kiem(l.ma + " " + chieu + " " + (cho.y > GIUA.getY() + 1 ? "tren dao nho" : "sat mep vuc") + ": vong luon co san", n[0] > 100 && n[1] == 0 && xa[0] > 1, "lo lung " + n[1] + "/" + n[0] + " lan do, troi xa nhat " + f(xa[0]) + " khoi");
			t.ketThuc();
		});
		cho(3);
	}

	/** Sân sát đáy thế giới, và boss bị đưa sang chiều khác. */
	private void day() {
		ServerLevel ne = w.getServer().getLevel(net.minecraft.world.level.Level.NETHER);
		danhDay(LoaiBoss.NUOT_SANG, w, new BlockPos(GIUA.getX(), -61, GIUA.getZ()));
		danhDay(LoaiBoss.DIEM_VUONG, ne, new BlockPos(GIUA.getX(), 2, GIUA.getZ()));
		lam(() -> {
			vao(a, new Vec3(6, 0, 0));
			goiMoi(LoaiBoss.TUONG_QUAN);
		});
		cho(12);
		lam(() -> lenhMc("execute in minecraft:the_nether run tp @e[tag=dqboss.tuong_quan,limit=1] " + GIUA.getX() + " 2 " + GIUA.getZ()));
		cho(5);
		lam(() -> {
			int n = 0;
			for (Entity e : ne.getAllEntities()) if (e.entityTags().contains(DqBoss.THE)) n++;
			kiem("boss bi dua sang chieu khac thi tran dung, khong nhan doi", t.xong && n == 0 && soRac() == 0 && t.soThanh() == 0, "xong " + t.xong + ", ben Nether con " + n);
			t.ketThuc();
			ne.setChunkForced(GIUA.getX() >> 4, GIUA.getZ() >> 4, false);
			for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) ne.setChunkForced((GIUA.getX() >> 4) + x, (GIUA.getZ() >> 4) + z, false);
		});
		cho(3);
	}

	private void danhDay(LoaiBoss l, ServerLevel x, BlockPos o) {
		int[] veNha = new int[1];
		lam(() -> {
			for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) x.setChunkForced((o.getX() >> 4) + i, (o.getZ() >> 4) + j, true);
		});
		viec.add(i -> i > 1200 || i > 20 && Ve.nap(x, o.getX() + 12, o.getZ() + 12) && Ve.nap(x, o.getX() - 12, o.getZ() - 12) && x.areEntitiesLoaded(new net.minecraft.world.level.ChunkPos(o.getX() >> 4, o.getZ() >> 4).pack()));
		lam(() -> {
			for (int i = -11; i <= 11; i++) for (int j = -11; j <= 11; j++) for (int y = -1; y <= 6; y++) {
				boolean vo = y == -1 || y == 6 || Math.abs(i) == 11 || Math.abs(j) == 11;
				x.setBlock(o.offset(i, y, j), vo ? Blocks.SMOOTH_STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), 2 | 16);
			}
			if (x != w) a.setServerLevel(x);
			a.setPos(Vec3.atBottomCenterOf(o).add(4, 0, 0));
			a.quen();
			if (!x.players().contains(a)) x.players().add(a);
			kiem(l.ma + ": noi goi hop le o Y " + o.getY(), l.noi.loi(x, o) == null, l.noi.loi(x, o));
			t = DqBoss.goi(l, x, Vec3.atBottomCenterOf(o));
		});
		cho(700);
		lam(() -> {
			kiem(l.ma + " danh that o san Y " + o.getY() + " sat day the gioi", a.trung >= 5 && t.demChieu >= 3 && !t.xong, t.demChieu + " chieu, trung " + a.trung + " don, mat " + f(a.tong) + ", boss o Y " + f(t.boss.getY()));
			t.ketThuc();
			x.players().remove(a);
			if (x != w) a.setServerLevel(w);
		});
		cho(3);
	}

	/** Quái phụ phải thật sự nhắm và đánh người, kể cả người mặc đồ vàng. */
	private void linhDanh(LoaiBoss l, String chieu) {
		int[] n = new int[2];
		Nguoi[] d = new Nguoi[1];
		lam(() -> {
			ra(a);
			// giáo và não piglin tìm mục tiêu trong kho entity của thế giới, nên người giả ở đây phải vào thế giới thật
			d[0] = new Nguoi(w, "ThuD");
			d[0].setPos(san().add(l.kieu == LoaiBoss.Kieu.BOI ? new Vec3(5, 36, 0) : new Vec3(6, 0, 0)));
			d[0].setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.GOLDEN_HELMET));
			w.addNewPlayer(d[0]);
			goiMoi(l);
		});
		cho(12);
		lam(() -> {
			t.muc = d[0];
			t.raChieu(chieuTen(l, chieu));
		});
		viec.add(i -> {
			if (i < 60) {
				d[0].quen();
				return false;
			}
			int k = 0;
			for (var y : t.linh.values()) if (y.m.getTarget() == d[0]) k++;
			n[0] = Math.max(n[0], k);
			n[1] = Math.max(n[1], t.linh.size());
			return i > 400 || i > 160 && d[0].trung > 0;
		});
		lam(() -> {
			kiem(l.ma + " " + chieu + ": quai phu nham va danh nguoi", n[1] >= 2 && n[0] == n[1] && d[0].trung > 0, n[0] + "/" + n[1] + " co muc tieu, " + d[0].trung + " don trung, mat " + f(d[0].tong));
			t.ketThuc();
			w.removePlayerImmediately(d[0], Entity.RemovalReason.DISCARDED);
		});
		cho(3);
	}

	private void napSan(boolean nap) {
		int cr = (NUA >> 4) + 1;
		for (int x = -cr; x <= cr; x++) for (int z = -cr; z <= cr; z++) w.setChunkForced((GIUA.getX() >> 4) + x, (GIUA.getZ() >> 4) + z, nap);
	}

	/** Chunk gỡ nạp giữa trận rồi nạp lại. */
	private void goNap(LoaiBoss l, String giuaChieu) {
		String ten = "go nap " + l.ma + (giuaChieu == null ? "" : " giua " + giuaChieu);
		lam(() -> {
			vao(a, new Vec3(6, 0, 0));
			goiMoi(l);
		});
		cho(12);
		lam(() -> {
			t.batTu = 0;
			if (giuaChieu == null) danh(a, t.boss, 100000);
			else for (Chieu x : l.chieu) if (x.ten().equals(giuaChieu)) t.raChieu(x);
		});
		cho(giuaChieu == null ? 1 : 45);
		lam(() -> {
			tam = t.boss.getHealth();
			demSo = soRac();
			ra(a);
			napSan(false);
		});
		doi(ten, 1200, () -> t.boss == null);
		cho(60);
		lam(() -> {
			kiem(ten + ": tran cho, khong bar ma", t.boss == null && !t.xong && t.soThanh() == 0 && t.soVat() == 0 && t.soTrangSuc() == 0 && t.linh.isEmpty() && soRac() == 0, "truoc do co " + demSo + " entity, con thay: " + keRac());
			napSan(true);
			vao(a, new Vec3(6, 0, 0));
		});
		doi(ten + ": nap lai", 600, () -> t.boss != null);
		cho(20);
		lam(() -> {
			kiem(ten + ": danh tiep dung mau cu", t.boss != null && Math.abs(t.boss.getHealth() - tam) < 1 && t.soThanh() == 1 && t.boss.getPassengers().size() == l.trangSuc.size(), t.boss == null ? "null" : f(t.boss.getHealth()) + " / truoc " + f(tam) + ", trang suc " + t.boss.getPassengers().size());
			kiem(ten + ": khong co entity thua", soRac() == 1 + l.trangSuc.size(), keRac());
			t.ketThuc();
		});
		cho(5);
	}

	private void doNhip(String ten) {
		lam(() -> DqBoss.ton = 0);
		cho(600);
		lam(() -> kiem("chi phi " + ten + " < 0,3 ms/tick", DqBoss.ton / 600 < 300_000, String.format(Locale.ROOT, "%.4f ms/tick", DqBoss.ton / 600 / 1e6)));
	}

	private void bam(Nguoi n, BlockPos o) {
		NghiThuc.chamKhoi(n, w, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(o), Direction.UP, o, false));
	}

	private void nghiThuc() {
		BlockPos o = GIUA.offset(-30, 0, -20); // ngoài bóng bể nước để vẫn là mặt đất
		BlockState khoc = Blocks.CRYING_OBSIDIAN.defaultBlockState();
		lam(() -> lenhMc("time set midnight")); // các phần trước chạy lâu, trời có thể đã sáng
		cho(5);
		lam(() -> {
			w.setBlock(o, khoc, 2);
			a.setPos(Vec3.atBottomCenterOf(o).add(-2, 0, 0));
			a.setShiftKeyDown(true);
			a.getInventory().clearContent();
			a.getInventory().setSelectedSlot(0);
			a.getInventory().setItem(0, new ItemStack(Items.PUMPKIN_PIE, 2));
			bam(a, o);
			bam(a, o);
			kiem("nghi thuc: thieu le vat thi tu choi", NghiThuc.soHen() == 0 && String.valueOf(NghiThuc.kiem(a, w, o, LoaiBoss.TUONG_QUAN)).contains("thiếu"), NghiThuc.kiem(a, w, o, LoaiBoss.TUONG_QUAN));
			a.getInventory().setItem(1, new ItemStack(Items.JACK_O_LANTERN, 3));
			a.getInventory().setItem(2, new ItemStack(Items.IRON_INGOT, 20));
			kiem("nghi thuc: sai noi thi tu choi", NghiThuc.kiem(a, w, o, LoaiBoss.DIEM_VUONG).startsWith("Sai chỗ"), NghiThuc.kiem(a, w, o, LoaiBoss.DIEM_VUONG));
			for (int i = 0; i < 12; i++) w.setBlock(GIUA.offset(-10, 0, i - 6), Blocks.FURNACE.defaultBlockState(), 2);
			kiem("nghi thuc: gan cong trinh thi tu choi", String.valueOf(NghiThuc.kiem(a, w, o, LoaiBoss.TUONG_QUAN)).contains("công trình"), NghiThuc.kiem(a, w, o, LoaiBoss.TUONG_QUAN));
			for (int i = 0; i < 12; i++) w.setBlock(GIUA.offset(-10, 0, i - 6), Blocks.AIR.defaultBlockState(), 2);
			lenhMc("setblock " + (GIUA.getX() - 20) + " 200 " + GIUA.getZ() + " white_bed[part=head]");
			kiem("nghi thuc: gan giuong thi tu choi", String.valueOf(NghiThuc.kiem(a, w, o, LoaiBoss.TUONG_QUAN)).contains("giường"), NghiThuc.kiem(a, w, o, LoaiBoss.TUONG_QUAN));
			w.setBlock(GIUA.offset(-20, 0, 0), Blocks.AIR.defaultBlockState(), 2);
			lenhMc("time set noon");
		});
		cho(5);
		lam(() -> {
			kiem("nghi thuc: ban ngay thi tu choi", String.valueOf(NghiThuc.kiem(a, w, o, LoaiBoss.TUONG_QUAN)).contains("trời tối"), NghiThuc.kiem(a, w, o, LoaiBoss.TUONG_QUAN));
			lenhMc("time set midnight");
		});
		cho(5);
		lam(() -> {
			bam(a, o);
			kiem("nghi thuc: lan dau chi hoi", NghiThuc.soHen() == 0, NghiThuc.kiem(a, w, o, LoaiBoss.TUONG_QUAN));
			bam(a, o);
			kiem("nghi thuc: lan hai thi bat dau", NghiThuc.soHen() == 1 && a.getInventory().getItem(0).getCount() == 2, "hen " + NghiThuc.soHen());
		});
		cho(105);
		lam(() -> {
			boolean co = SoTran.dang.size() == 1 && SoTran.dang.values().iterator().next().loai == LoaiBoss.TUONG_QUAN;
			kiem("nghi thuc: boss hien, tru dung le vat", co && a.getInventory().getItem(0).getCount() == 1 && a.getInventory().getItem(1).getCount() == 2 && a.getInventory().getItem(2).getCount() == 12, a.getInventory().getItem(0).getCount() + " banh, " + a.getInventory().getItem(1).getCount() + " den, " + a.getInventory().getItem(2).getCount() + " sat");
			kiem("nghi thuc: khoi obsidian khoc con nguyen", w.getBlockState(o).is(Blocks.CRYING_OBSIDIAN), "");
			w.setBlock(o, Blocks.AIR.defaultBlockState(), 2);
			a.setShiftKeyDown(false);
			List.copyOf(SoTran.dang.values()).forEach(Tran::ketThuc);
		});
		cho(3);
	}

	private void tuNhien() {
		lam(() -> {
			a.setPos(san().add(-18, 0, 0));
			a.getInventory().clearContent();
			boolean yeu = TuNhien.duManh(a);
			a.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
			a.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
			a.getAttribute(Attributes.ARMOR).setBaseValue(15);
			kiem("tu nhien: chi tim nguoi du giap", !yeu && TuNhien.duManh(a), "giap " + a.getArmorValue());
			boolean dung = false;
			for (int i = 0; i < 20 && !dung; i++) dung = TuNhien.bao(LoaiBoss.TUONG_QUAN, a);
			kiem("tu nhien: tim duoc cho va bao truoc", dung && TuNhien.dangBao(), "bao truoc " + CauHinh.baoTruocGiay + " giay");
		});
		cho(CauHinh.baoTruocGiay * 20 - 20);
		lam(() -> kiem("tu nhien: chua toi gio thi chua hien", SoTran.dang.isEmpty(), SoTran.dang.size()));
		cho(30);
		lam(() -> {
			Tran x = SoTran.dang.isEmpty() ? null : SoTran.dang.values().iterator().next();
			double xa = x == null ? -1 : x.nha.distanceTo(a.position());
			kiem("tu nhien: hien dung cho", x != null && xa >= 23 && xa <= 37 && x.loai == LoaiBoss.TUONG_QUAN, "cach " + f(xa));
			if (x != null) x.ketThuc();
			a.getAttribute(Attributes.ARMOR).setBaseValue(0);
			a.getInventory().clearContent();
			for (EquipmentSlot o : EquipmentSlot.values()) a.setItemSlot(o, ItemStack.EMPTY);
			kiem("tu nhien: sai noi thi khong tim", !TuNhien.bao(LoaiBoss.DIEM_VUONG, a) && !TuNhien.bao(LoaiBoss.THO_MO, a), "");
		});
		cho(3);
		lam(() -> kiem("cuoi cung khong sot entity nao", soRac() == 0 && SoTran.dang.isEmpty(), keRac()));
	}

	/** Đòn thật vào người mặc giáp: để chỉnh sát thương cho vừa sức từng chặng. */
	private void doGiap() {
		lam(() -> {
			vao(a, new Vec3(6, 0, 0));
			goiMoi(LoaiBoss.DIEM_VUONG);
		});
		cho(12);
		lam(() -> {
			var ench = w.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT).getOrThrow(net.minecraft.world.item.enchantment.Enchantments.PROTECTION);
			net.minecraft.world.item.Item[][] bo = {{}, {Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS}, {Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS}, {Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS}};
			EquipmentSlot[] o = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
			String[] ten = {"khong giap", "sat", "kim cuong Prot 2", "netherite Prot 4"};
			int[] cap = {0, 0, 2, 4};
			for (int b = 0; b < 4; b++) {
				Nguoi n = new Nguoi(w, "Giap" + b);
				n.setPos(san().add(5, 0, 0));
				for (int i = 0; i < bo[b].length; i++) {
					ItemStack s = new ItemStack(bo[b][i]);
					if (cap[b] > 0) s.enchant(ench, cap[b]);
					n.setItemSlot(o[i], s);
					EquipmentSlot oi = o[i];
					s.forEachModifier(oi, (x, m) -> n.getAttribute(x).addOrUpdateTransientModifier(m));
				}
				StringBuilder k = new StringBuilder();
				for (double st : new double[] {8, 12, 16, 20, 26}) {
					n.quen();
					t.danh(n, st, false);
					double vl = n.tong;
					n.quen();
					t.danh(n, st, true);
					k.append(f(st)).append(": ").append(f(vl)).append("/").append(f(n.tong)).append("  ");
				}
				DqBoss.LOG.info("[Thu] giap {}: danh thuong/phep {}", ten[b], k);
			}
			t.ketThuc();
		});
	}

	/** In chỉ số món huyền thoại cạnh món netherite gốc. */
	private void chiSo() {
		for (LoaiBoss l : LoaiBoss.values()) {
			ItemStack m = PhanThuong.huyenThoai(l, w.registryAccess());
			ItemStack g = new ItemStack(m.getItem());
			StringBuilder s = new StringBuilder();
			var goc = g.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, net.minecraft.world.item.component.ItemAttributeModifiers.EMPTY);
			double st = 0, stGoc = 0, toc = 0, tocGoc = 0;
			for (var e : m.get(DataComponents.ATTRIBUTE_MODIFIERS).modifiers()) {
				if (e.modifier().operation() != net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE) continue;
				for (var x : goc.modifiers()) if (x.attribute().equals(e.attribute())) {
					if (e.attribute().equals(Attributes.ATTACK_DAMAGE)) {
						st = e.modifier().amount() + 1;
						stGoc = x.modifier().amount() + 1;
					} else if (e.attribute().equals(Attributes.ATTACK_SPEED)) {
						toc = e.modifier().amount() + 4;
						tocGoc = x.modifier().amount() + 4;
					}
				}
			}
			if (stGoc > 0 && tocGoc > 0) kiem("mon " + l.ma + " manh hon 10-25 % moi giay", st * toc / (stGoc * tocGoc) > 1.1 && st * toc / (stGoc * tocGoc) <= 1.255, f(st) + " x " + f(toc) + " so voi " + f(stGoc) + " x " + f(tocGoc) + " = +" + f(100 * (st * toc / (stGoc * tocGoc) - 1)) + " %");
			for (var e : m.get(DataComponents.ATTRIBUTE_MODIFIERS).modifiers()) {
				double cu = 0;
				for (var x : goc.modifiers()) if (x.attribute().equals(e.attribute())) cu = x.modifier().amount();
				s.append(e.attribute().unwrapKey().get().identifier().getPath()).append(' ').append(f(cu)).append("->").append(f(e.modifier().amount())).append("; ");
			}
			var nl = net.minecraft.world.item.component.ItemAttributeModifiers.CODEC.encodeStart(com.mojang.serialization.JsonOps.INSTANCE, m.get(DataComponents.ATTRIBUTE_MODIFIERS));
			kiem("mon " + l.ma + " " + m.getHoverName().getString(), nl.isSuccess() && ItemStack.CODEC.encodeStart(w.registryAccess().createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE), m).isSuccess(), g.getHoverName().getString() + ": " + s);
		}
	}
}
