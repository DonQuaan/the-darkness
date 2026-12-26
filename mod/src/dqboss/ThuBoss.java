package dqboss;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.CommandDispatcher;
import dqchung.CongTac;
import dqchung.Guc;
import dqchung.LenhChoi;
import dqchung.Ngay;
import dqchung.SuKien;
import dqchung.TreoMay;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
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
import net.minecraft.world.phys.EntityHitResult;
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
		/** Trong đó bao nhiêu đòn là của quái phụ. */
		int trungLinh;
		int lucDau = -1;
		double tong;
		double nangNhat;
		int gocTick;
		final List<Component> tin = new ArrayList<>();

		Nguoi(ServerLevel w, String ten) {
			super(w, new GameProfile(UUID.randomUUID(), ten));
		}

		@Override
		public void sendSystemMessage(Component m, boolean tren) {
			tin.add(m);
		}

		String chu() {
			return String.join(" | ", tin.stream().map(Component::getString).toList());
		}

		/** MCEndgame lấy sức đánh từ chỉ số người chơi chứ không từ con số truyền vào. */
		void san(float st) {
			getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(Math.min(st, 2000));
			attackStrengthTicker = 1000;
		}

		void quen() {
			trung = 0;
			trungLinh = 0;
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
			boolean gucSan = Guc.dangGuc(this);
			boolean k = super.hurtServer(w, s, st);
			if (!gucSan) Guc.ep(this, false); // đòn đủ chết làm người giả gục, các ca sau thành thiếu người
			double mat = a - getHealth();
			if (mat > 0.01) {
				trung++;
				if (s.getEntity() != null && s.getEntity().entityTags().contains(DqBoss.LINH)) trungLinh++;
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
	private Nguoi d;
	private Nguoi e;
	private Tran t;
	private double tam;
	private int demSo;
	private Arrow ten;

	private ThuBoss(ServerLevel w) {
		this.w = w;
	}

	/** Sự kiện boss gần nhất mà mod khác sẽ nghe được. */
	private static String suKien = "";
	private static Set<UUID> suKienCong = Set.of();
	private static Set<UUID> suKienLan = Set.of();

	static void khoiDong() {
		if (!BAT) return;
		SuKien.ngheBossHa((ma, cong, lan, raid) -> {
			suKien = ma + " " + raid;
			suKienCong = Set.copyOf(cong);
			suKienLan = Set.copyOf(lan);
		});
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
		ThuBoss thu = new ThuBoss(s.getServer().overworld());
		if (phan.equals("tat1")) thu.tat1();
		else if (phan.equals("tat2")) thu.tat2();
		else if (phan.matches("sap[1-5]")) thu.sap(phan.charAt(3) - '0');
		else thu.hen(phan);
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
		if (phan.isEmpty() || phan.equals("loi")) loiThoai();
		if (phan.isEmpty() || phan.equals("loi15")) soan("loi15", this::loi15);
		if (phan.isEmpty() || phan.equals("giap")) doGiap();
		if (phan.isEmpty() || phan.equals("phu")) phu();
		if (phan.isEmpty() || phan.equals("sach")) soPhat();
		if (phan.isEmpty() || phan.equals("g10")) g10();
		if (phan.isEmpty() || phan.equals("khongqua")) khongQua();
		if (phan.isEmpty() || phan.equals("vang")) luatVang();
		if (phan.isEmpty() || phan.equals("khung")) khung();
		if (phan.isEmpty() || phan.equals("saochep")) saoChep();
		if (phan.isEmpty() || phan.equals("guc")) guc();
		if (phan.isEmpty() || phan.equals("lidon")) liDon();
		if (phan.isEmpty() || phan.equals("thong")) {
			thongLong();
			vongNhot();
			vongNhotQuaDispenser();
			beQuai();
		}
		if (phan.equals("linh")) linhDanh(); // chạy riêng cho nhanh; chạy trọn bộ thì nằm trong soat()
		if (phan.isEmpty() || phan.equals("soat")) soat();
		else if (!co && !phan.equals("loi") && !phan.equals("loi15") && !phan.equals("linh") &&!phan.equals("giap") && !phan.equals("phu") && !phan.equals("sach") && !phan.equals("g10") && !phan.equals("khongqua") && !phan.equals("vang") && !phan.equals("khung") && !phan.equals("saochep") && !phan.equals("guc") && !phan.equals("lidon") && !phan.equals("thong")) lam(() -> kiem("ten phan", false, phan));
		ketBai();
	}

	/** Phần bài ném lỗi ngay lúc xếp bước thì các phần sau và dòng TONG vẫn phải được xếp. */
	private void soan(String phan, Runnable r) {
		try {
			r.run();
		} catch (Throwable e) {
			lam(() -> kiem(phan + " nem loi luc xep buoc", false, e));
			DqBoss.LOG.error("[Thu] HONG: nem loi", e);
		}
	}

	private void ketBai() {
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

	/** Dây buộc quái (moblassos) bấm đúng đường người chơi bấm: con thường thì bắt được, boss, quái raid, tinh nhuệ, hung thần thì không. */
	private void thongLong() {
		lam(() -> {
			var day = BuiltInRegistries.ITEM.getOptional(Identifier.fromNamespaceAndPath("moblassos", "creative_lasso"));
			if (day.isEmpty()) {
				kiem("thong: may thu co mod moblassos", false, "khong co moblassos:creative_lasso");
				return;
			}
			Nguoi n = new Nguoi(w, "ThuDay");
			n.setPos(san());
			for (String the : new String[] {"", "dqboss", "dqboss.moc_tinh", "dqraid", "dqraid.boss", "dqquai.hang.tinhnhue", "dqquai.hang.hungthan", "dqquai.hang.khoe", "dqmay.sach"}) {
				boolean cam = !the.isEmpty() && !the.equals("dqquai.hang.khoe");
				Mob m = EntityTypes.ZOMBIE.create(w, EntitySpawnReason.COMMAND);
				m.setPos(san().add(2, 0, 0));
				w.addFreshEntity(m);
				if (!the.isEmpty()) m.addTag(the);
				n.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(day.get()));
				UseEntityCallback.EVENT.invoker().interact(n, w, InteractionHand.MAIN_HAND, m, new EntityHitResult(m));
				kiem("thong " + (the.isEmpty() ? "con thuong" : the) + (cam ? ": khong bat duoc" : ": bat duoc"), m.isRemoved() == !cam, "mat " + m.isRemoved());
				m.discard();
			}
		});
		cho(3);
	}

	/** Thẻ thử cho các đường bắt, nhốt: rỗng và "khoe" là con thường (đối chứng: bắt được), còn lại phải chừa. */
	private static final String[] THE_THU = {"", "dqboss", "dqboss.moc_tinh", "dqraid", "dqraid.boss", "dqquai.hang.tinhnhue", "dqquai.hang.hungthan", "dqquai.hang.khoe", "dqmay.sach"};

	private static boolean phaiChua(String the) {
		return !the.isEmpty() && !the.equals("dqquai.hang.khoe");
	}

	private Mob dung(net.minecraft.world.entity.EntityType<? extends Mob> loai, Vec3 cho, String the) {
		Mob m = loai.create(w, EntitySpawnReason.COMMAND);
		m.setPos(cho);
		m.setNoAi(true);
		m.setPersistenceRequired();
		w.addFreshEntity(m);
		if (!the.isEmpty()) m.addTag(the); // gắn sau: gắn trước thì mod boss, raid tưởng là quái mồ côi mà dọn mất ở tick sau
		return m;
	}

	/** Vòng nhốt của Arcana Novum (lấy qua phản chiếu vì mod boss không biên dịch cùng nó); giuChat = có nâng cấp Confinement. */
	private ItemStack vong(boolean giuChat) throws Exception {
		Object v = Class.forName("net.borisshoes.arcananovum.ArcanaRegistry").getField("CONTAINMENT_CIRCLET").get(null);
		ItemStack s = (ItemStack) v.getClass().getMethod("getNewItem").invoke(v);
		if (!giuChat) return s;
		Class<?> augs = Class.forName("net.borisshoes.arcananovum.augments.ArcanaAugments");
		Class<?> aug = Class.forName("net.borisshoes.arcananovum.augments.ArcanaAugment");
		Object giu = augs.getField("CONFINEMENT").get(null);
		augs.getMethod("applyAugment", ItemStack.class, aug, int.class, boolean.class).invoke(null, s, giu, 1, false);
		if ((int) augs.getMethod("getAugmentOnItem", ItemStack.class, aug).invoke(null, s, giu) != 1) throw new IllegalStateException("khong gan duoc Confinement");
		return s;
	}

	/** Cầm vòng bấm vào con vật: vòng thường thử trên golem sắt (không phải Enemy), vòng Confinement thử trên zombie. */
	private void vongNhot() {
		lam(() -> {
			Nguoi n = new Nguoi(w, "ThuVong");
			n.setPos(san());
			for (boolean giuChat : new boolean[] {false, true}) for (String the : THE_THU) {
				Mob m = dung(giuChat ? EntityTypes.ZOMBIE : EntityTypes.IRON_GOLEM, san().add(2, 0, 0), the);
				n.setItemInHand(InteractionHand.MAIN_HAND, vong(giuChat));
				UseEntityCallback.EVENT.invoker().interact(n, w, InteractionHand.MAIN_HAND, m, new EntityHitResult(m));
				kiem((giuChat ? "vong Confinement " : "vong thuong ") + (the.isEmpty() ? "con thuong" : the) + (phaiChua(the) ? ": khong nhot duoc" : ": nhot duoc"),
					m.isRemoved() == !phaiChua(the), "mat " + m.isRemoved());
				m.discard();
			}
		});
		cho(3);
	}

	/** Máy phát (dispenser) chứa vòng rồi cấp điện: cùng điều kiện như cầm tay. */
	private void vongNhotQuaDispenser() {
		List<Mob> con = new ArrayList<>();
		List<BlockPos> may = new ArrayList<>();
		lam(() -> {
			for (boolean giuChat : new boolean[] {false, true}) for (int i = 0; i < THE_THU.length; i++) {
				BlockPos p = GIUA.offset(giuChat ? 8 : 2, 0, -14 + i * 4);
				w.setBlock(p, Blocks.DISPENSER.defaultBlockState().setValue(net.minecraft.world.level.block.DispenserBlock.FACING, Direction.EAST), 2);
				((net.minecraft.world.level.block.entity.DispenserBlockEntity) w.getBlockEntity(p)).setItem(0, vong(giuChat));
				con.add(dung(giuChat ? EntityTypes.ZOMBIE : EntityTypes.IRON_GOLEM, Vec3.atBottomCenterOf(p.east()), THE_THU[i]));
				may.add(p);
			}
		});
		cho(10);
		lam(() -> may.forEach(p -> w.setBlockAndUpdate(p.west(), Blocks.REDSTONE_BLOCK.defaultBlockState())));
		cho(20);
		lam(() -> {
			for (int i = 0; i < con.size(); i++) {
				String the = THE_THU[i % THE_THU.length];
				kiem("dispenser " + (i < THE_THU.length ? "vong thuong " : "vong Confinement ") + (the.isEmpty() ? "con thuong" : the) + (phaiChua(the) ? ": khong nhot duoc" : ": nhot duoc"),
					con.get(i).isRemoved() == !phaiChua(the), "mat " + con.get(i).isRemoved());
				con.get(i).discard();
				w.setBlock(may.get(i).west(), Blocks.AIR.defaultBlockState(), 2);
				w.setBlock(may.get(i), Blocks.AIR.defaultBlockState(), 2);
			}
		});
	}

	/** Carry On (ngồi, tay không) cũng gỡ con vật khỏi thế giới. Nó chừa quái dữ và con quá to theo cấu hình: kiểm 12 boss đúng cỡ thật vẫn lọt vào một trong hai. */
	private void beQuai() {
		lam(() -> {
			Class<?> quan = Class.forName("tschipp.carryon.common.carry.CarryOnDataManager");
			Class<?> du = Class.forName("tschipp.carryon.common.carry.CarryOnData");
			var be = Class.forName("tschipp.carryon.common.carry.PickupHandler").getMethod("tryPickupEntity", ServerPlayer.class, Entity.class, java.util.function.Function.class);
			java.util.function.Function<Mob, Boolean> thu = m -> {
				try {
					Nguoi n = new Nguoi(w, "ThuBe");
					n.setPos(m.position().add(-1.5, 0, 0));
					Object d = quan.getMethod("getCarryData", net.minecraft.world.entity.player.Player.class).invoke(null, n);
					du.getMethod("setKeyPressed", boolean.class).invoke(d, true);
					quan.getMethod("setCarryData", net.minecraft.world.entity.player.Player.class, du).invoke(null, n, d);
					n.tickCount = 100; // setCarryData ghi tick hiện tại, Carry On bỏ qua lượt bế trùng tick đó
					return (Boolean) be.invoke(null, n, m, null);
				} catch (ReflectiveOperationException e) {
					throw new IllegalStateException(e);
				}
			};
			Mob bo = dung(EntityTypes.COW, san().add(2, 0, 0), "");
			kiem("be: con bo thuong thi be duoc (doi chung)", thu.apply(bo) && bo.isRemoved(), "mat " + bo.isRemoved());
			bo.discard();
			for (String the : new String[] {"", "dqmay.sach"}) {
				Mob dan = dung(EntityTypes.VILLAGER, san().add(2, 0, 0), the);
				boolean duoc = thu.apply(dan);
				kiem("be dan lang " + (the.isEmpty() ? "thuong: be duoc" : "cua may farm: khong be duoc"), duoc == the.isEmpty() && dan.isRemoved() == the.isEmpty(), "duoc " + duoc + " mat " + dan.isRemoved());
				dan.discard();
			}
			for (LoaiBoss l : LoaiBoss.values()) {
				Mob m = dung(l.than, san().add(2, 0, 0), DqBoss.THE);
				m.getAttribute(Attributes.SCALE).setBaseValue(l.co);
				m.refreshDimensions();
				kiem("be boss " + l.ma + ": khong be duoc", !thu.apply(m) && !m.isRemoved(), "mat " + m.isRemoved() + " cao " + f(m.getBbHeight()));
				m.discard();
			}
		});
		cho(3);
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

	/** Runeforged cho mọi quái, kể cả boss, một cơ hội nhỏ rơi đá rèn (currency_drops): không phải đồ boss làm rơi. */
	private int soDo() {
		return w.getEntitiesOfClass(ItemEntity.class, new AABB(GIUA).inflate(NUA + 20), e -> !BuiltInRegistries.ITEM.getKey(e.getItem().getItem()).getNamespace().equals("runeforged")).size();
	}

	private void donSan() {
		ra(a);
		ra(b);
		ra(c);
		donSanChung();
	}

	private void donSanChung() {
		List.copyOf(SoTran.dang.values()).forEach(Tran::ketThuc);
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

	// ---------- Lời thoại ----------
	/** Kho lời của 12 boss: ba thời điểm đều có câu, màu lời khác nhau từng đôi. */
	private void loiThoai() {
		lam(() -> {
			Set<Integer> mau = new java.util.HashSet<>();
			for (LoaiBoss l : LoaiBoss.values()) {
				boolean du = l.loi.size() == l.soGd + 1;
				for (var kho : l.loi) {
					// đánh một mình hay đông người đều phải có câu để nói
					du &= !LoiBoss.hop(kho, 1).isEmpty() && !LoiBoss.hop(kho, 2).isEmpty();
					for (LoiBoss.Cau x : kho) du &= !LoiBoss.dung(x.chu(), l.mauLoi, l.mauNhan).chat().getString().isBlank() && !LoiBoss.dung(x.chu(), l.mauLoi, l.mauNhan).chat().getString().contains("[");
				}
				kiem(l.ma + " loi du ba thoi diem, khong cau rong", du, l.loi.stream().map(k -> String.valueOf(k.size())).toList());
				mau.add(l.mauLoi);
			}
			kiem("mau loi 12 boss khac nhau", mau.size() == LoaiBoss.values().length, mau.size());
		});
	}

	// ---------- Lời ở các thời điểm mới (boss15.loi) ----------
	/** Sự thật giả đủ rộng để mọi điều kiện đều có lúc đúng: dùng để soát chữ của từng câu. */
	private static XepLoi.Ca caThu(LoiBoss.Cau x, UUID ai, UUID ban) {
		XepLoi.Ca ca = new XepLoi.Ca();
		ca.ai = ai;
		ca.ten = "ThuTen";
		ca.trung = 7;
		ca.soLanRoi = 3;
		ca.doDuoc = true;
		ca.namPhut = true;
		ca.vangGiay = 40;
		return ca;
	}

	private void khoLoi15() {
		UUID ai = UUID.randomUUID();
		UUID ban = UUID.randomUUID();
		for (LoaiBoss l : LoaiBoss.values()) {
			LoiMoi.Kho k = LoiMoi.cua(l);
			boolean sach = true;
			String loi = "";
			for (var kho : List.of(k.dinh(), k.guc(), k.roi(), k.ve(), k.thua())) {
				sach &= !kho.isEmpty();
				for (LoiBoss.Cau x : kho) {
					XepLoi.Ca ca = caThu(x, ai, ban);
					var guc = new java.util.LinkedHashMap<UUID, Integer>();
					guc.put(ai, 2);
					ca.truoc = new XepLoi.Thua(Set.of(ai, ban), guc, 40, 0);
					ca.coMat = Set.of(ai, ban);
					LoiBoss.Dung d = LoiBoss.dung(LoiBoss.dien(x, ca), l.mauLoi, l.mauNhan);
					String chu = d.chat().getString() + (d.tieuDe() == null ? "" : d.tieuDe().getString());
					if (chu.isBlank() || chu.contains("{") || chu.contains("[") || chu.contains("}") || chu.contains("]")) {
						sach = false;
						loi = x.chu();
					}
				}
			}
			kiem(l.ma + " loi15: moi thoi diem co cau, khong lot dau dien cho", sach, loi);
			XepLoi.Ca rong = new XepLoi.Ca(); // không chiêu, không trận trước: câu có điều kiện phải im
			kiem(l.ma + " loi15: cau co dieu kien khong noi khi thieu su that", new XepLoi().dungDuoc(k.ve(), 2, rong).stream().allMatch(x -> x.neu() == null && x.so() == null), "");
			XepLoi.Ca mot = new XepLoi.Ca();
			mot.ai = ai;
			mot.ten = "ThuTen";
			mot.doDuoc = true;
			int so = new XepLoi().dungDuoc(k.guc(), 1, mot).size();
			kiem(l.ma + " loi15: it nhat hai cau co nguoi guc khi mot minh", so >= 2, so);
			mot.nguoiTung = 2;
			kiem(l.ma + " loi15: dong doi da guc thi khong noi cau mot minh", new XepLoi().dungDuoc(k.guc(), 1, mot).stream().allMatch(x -> x.den() > 1), "");
		}
	}

	/** Chữ lời (không kèm tên boss) của câu vừa phát có nằm trong kho không. */
	private boolean thuoc(List<LoiBoss.Cau> kho) {
		return t.cauVua != null && kho.contains(t.cauVua);
	}

	/** Đẩy đồng hồ bộ xếp đi rồi xả câu đang chờ; trả true nếu boss vừa mở miệng. */
	private boolean xa(int them) {
		t.xep.gioThu += them;
		XepLoi.Cho x = t.xep.lay(0);
		if (x == null) return false;
		t.cauVua = x.cau();
		t.noi(x.chu(), x.them());
		return true;
	}

	private void cauThu(XepLoi.Muc muc, List<LoiBoss.Cau> kho) {
		XepLoi.Ca ca = new XepLoi.Ca();
		ca.ten = "ThuTen";
		ca.doDuoc = true;
		t.muonNoi(muc, kho, 1, ca, Set.of());
	}

	private void loi15() {
		boolean[] cu = new boolean[2];
		LoiMoi.Kho k = LoiMoi.cua(LoaiBoss.MOC_TINH);
		lam(() -> {
			DqBoss.LOG.info("[Thu] ===== loi15");
			khoLoi15();
			cu[0] = CongTac.bat("boss15");
			cu[1] = CongTac.bat("boss15.loi");
			Tran.THUA.clear();
			CongTac.dat("boss15", true);
			CongTac.dat("boss15.loi", true);
		});
		tranVang();
		cho(40);
		lam(() -> {
			t.xep.gioThu = 1_000_000;
			t.xep.xoa();
			cauThu(XepLoi.Muc.DINH, k.thua()); // kho bốn câu, không cạn giữa chừng
			boolean mot = xa(1000);
			Component c = t.loiVua;
			kiem("loi15: cau moi mang qt:hien va mau loi cua boss", mot && DqBoss.DAU_HIEN.equals(c.getStyle().getInsertion())
					&& c.getSiblings().get(0).getStyle().getColor().getValue() == LoaiBoss.MOC_TINH.mauLoi, c);
			cauThu(XepLoi.Muc.DINH, k.thua()); // kho bốn câu, không cạn giữa chừng
			kiem("loi15: duoi 8 giay thi cau thuong khong ra", !xa(100), "");
			t.noiLuc(0);
			kiem("loi15: cau chot van ra trong 8 giay", LoaiBoss.MOC_TINH.loi.get(0).contains(t.cauVua) && t.loiVua.getString().length() > 0 && !t.loiVua.equals(c), t.loiVua.getString());
			cauThu(XepLoi.Muc.DINH, k.thua()); // kho bốn câu, không cạn giữa chừng
			kiem("loi15: sau cau chot cung cho du 8 giay", !xa(159), "");
			cauThu(XepLoi.Muc.DINH, k.thua()); // kho bốn câu, không cạn giữa chừng
			kiem("loi15: du 8 giay thi ra", xa(1), "");

			// không lặp: bắn nhiều hơn số câu
			t.xep.xoa();
			Set<String> da = new java.util.HashSet<>();
			int ra = 0;
			boolean lap = false;
			for (int i = 0; i < k.thua().size() + 5; i++) {
				cauThu(XepLoi.Muc.DINH, k.thua());
				if (xa(200)) {
					ra++;
					lap |= !da.add(t.cauVua.chu());
				}
			}
			kiem("loi15: khong cau nao ra hai lan trong mot tran", !lap && ra == k.thua().size(), ra + " / " + k.thua().size());

			for (boolean gucTruoc : new boolean[] {true, false}) {
				t.xep.xoa();
				t.xep.gioThu += 200;
				cauThu(gucTruoc ? XepLoi.Muc.GUC : XepLoi.Muc.DINH, gucTruoc ? k.guc() : k.dinh());
				cauThu(gucTruoc ? XepLoi.Muc.DINH : XepLoi.Muc.GUC, gucTruoc ? k.dinh() : k.guc());
				kiem("loi15: cung luc thi guc thang dinh don (" + gucTruoc + ")", xa(0) && thuoc(k.guc()), t.loiVua.getString());
				kiem("loi15: cau thua khong duoc noi bu", !xa(1000), "");
			}

			// sắp thua: đòn thật qua ngưỡng, chỉ một lần
			t.xep.xoa();
			t.xep.gioThu += 1000;
			t.gd = LoaiBoss.MOC_TINH.soGd;
			t.batTu = 0;
			t.boss.setHealth(t.boss.getMaxHealth() * 0.1f);
			danh(a, t.boss, 1);
			kiem("loi15: mau duoi nguong thi noi cau sap thua", xa(0) && thuoc(k.thua()), t.cauVua);
			danh(a, t.boss, 1);
			kiem("loi15: sap thua chi noi mot lan", !xa(1000), t.cauVua);

			// dính đòn thật
			t.xep.xoa();
			t.xep.gioThu += 1000;
			a.quen();
			t.danh(a, 1, false);
			kiem("loi15: dinh don that thi giu", xa(0) && thuoc(k.dinh()), t.cauVua);
			t.xep.xoa();
			t.xep.gioThu += 1000;
			t.nguoiChet(a);
			kiem("loi15: nguoi chet han thi noi cau guc, khong bao do day", xa(0) && thuoc(k.guc()) && !t.cauVua.chu().contains("đỡ {ten}"), t.cauVua);
		});
		cho(20);
		lam(() -> {
			t.xep.xoa();
			t.xep.gioThu += 1000;
			t.cauVua = null;
			Guc.ep(a, true);
		});
		cho(15);
		lam(() -> {
			kiem("loi15: nguoi guc (mod cuu) thi noi cau guc", thuoc(k.guc()), t.cauVua);
			Guc.ep(a, false);
		});
		cho(15);
		lam(() -> {
			t.xep.gioThu += 1000;
			t.cauVua = null;
			a.setPos(ngoaiSan());
		});
		cho(15);
		lam(() -> {
			kiem("loi15: nguoi cuoi roi san thi noi cau bo chay", thuoc(k.roi()), t.cauVua);
			t.xep.gioThu += 1000;
			t.cauVua = null;
			// trận thua giả: để câu gặp lại có dữ liệu "lần trước"
			a.setPos(san().add(6, 0, 0));
		});
		cho(15);
		lam(() -> {
			kiem("loi15: quay lai trong tran khong noi cau can tran truoc", t.cauVua == null, t.cauVua);
			danh(a, t.boss, 1);
			t.ketThuc();
			kiem("loi15: tran thua duoc ghi", Tran.THUA.containsKey("moc_tinh"), Tran.THUA.keySet());
		});
		lam(() -> goiMoi(LoaiBoss.MOC_TINH));
		cho(15);
		lam(() -> {
			t.xep.gioThu = 2_000_000;
			t.tuoi = 400;
			t.cauVua = null;
		});
		cho(15);
		lam(() -> {
			kiem("loi15: gap lai sau tran thua thi nhac lan truoc", thuoc(k.ve()), t.cauVua);
			CongTac.dat("boss15.loi", false);
			t.xep.xoa();
			t.xep.gioThu += 1000;
			t.cauVua = null;
			t.batTu = 0;
			t.gd = LoaiBoss.MOC_TINH.soGd;
			t.boss.setHealth(t.boss.getMaxHealth() * 0.1f);
			danh(a, t.boss, 1);
			t.danh(a, 1, false);
			t.nguoiChet(a);
			a.setPos(ngoaiSan());
			kiem("loi15 tat: dinh don, guc, sap thua khong ra cau nao", !xa(0) && t.cauVua == null, t.cauVua);
		});
		cho(15);
		lam(() -> {
			kiem("loi15 tat: roi san khong noi", t.cauVua == null, t.cauVua);
			t.ketThuc();
			Tran.THUA.clear();
			SoTran.quen(a.getUUID());
			CongTac.dat("boss15.loi", cu[1]);
			CongTac.dat("boss15", cu[0]);
			danSan();
			moiNguoi(a);
		});
		cho(5);
	}

	/** Gọi ngay sau khi boss hiện: câu vừa nói phải nằm trong kho ra mắt và mang màu lời của boss. */
	private void loiRaMat(LoaiBoss l) {
		LoiBoss.Cau x = t.cauVua;
		Component c = t.loiVua;
		boolean ok = x != null && c != null && l.loi.get(0).contains(x) && c.getSiblings().size() == 1;
		if (ok) {
			Component than = c.getSiblings().get(0);
			int so = (int) w.players().stream().filter(p -> Tran.hopLe(p) && p.position().distanceTo(t.nha) < CauHinh.banKinhSan).count();
			String cho = LoiBoss.dung(x.chu().replace("{so}", Integer.toString(Math.max(1, so))), l.mauLoi, l.mauNhan).chat().getString();
			ok = than.getString().equals(cho) && than.getStyle().getColor() != null && than.getStyle().getColor().getValue() == l.mauLoi;
		}
		kiem(l.ma + " loi ra mat dung kho, dung mau", ok, c == null ? "im lang" : c.getString());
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
			loiRaMat(l);
		});
		cho(12);
		lam(() -> {
			double mau = CauHinh.cua(l).mau();
			kiem(l.ma + " mau dung cau hinh", Math.abs(t.boss.getMaxHealth() - mau) < 1 && Math.abs(t.boss.getHealth() - t.boss.getMaxHealth()) < 1, f(t.boss.getHealth()) + "/" + f(t.boss.getMaxHealth()) + ", can " + mau);
			kiem(l.ma + " dau, thanh mau, trang suc", t.boss.entityTags().contains("dqboss." + l.ma) && t.soThanh() == 1 && t.soTrangSuc() == l.trangSuc.size() && t.boss.getPassengers().size() == l.trangSuc.size(), t.boss.entityTags() + " thanh " + t.soThanh() + " trang suc " + t.boss.getPassengers().size());
			kiem(l.ma + " khoi trang tri hien that", coKhoi(t.boss.getPassengers()), "");
			kiem(l.ma + " it nhat 3 chieu, 2 giai doan", l.chieu.size() >= 4 && l.soGd >= 2 && l.loi.size() == l.soGd + 1,l.chieu.size() + " chieu, " + l.soGd + " giai doan");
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
				if (x.is(Items.ENCHANTED_BOOK) && !laCuongHoa(x)) sach++;
				s.append(x.getCount()).append(' ').append(x.getHoverName().getString()).append("; ");
			}
			kiem(l.ma + " chet sau don thuc su", t.xong && !SoTran.dang.containsKey(t.id), demSo + " don cuoi");
			var cho = SoTran.chonCua(a.getUUID());
			kiem(l.ma + " thuong vao tui", huyenThoai && sach == 0 && cho.size() == 1 && cho.getFirst().sach().size() == 3, s + " sach trong tui: " + sach + ", luot chon: " + cho.size());
			kiem(l.ma + " qua du kem Sach Cuong Hoa", cuongHoa(a) == (l.cuoi() ? 6 : 3), cuongHoa(a));
			kiem(l.ma + " qua du kem da rune trong tui", daRune(a).equals(List.of(2, 1, l.cuoi() ? 1 : 0)), daRune(a));
			kiem(l.ma + " boss khong roi do thuong", soDo() == (int) tam, (soDo() - (int) tam) + " vat pham tren dat " + doRoi());
			kiem(l.ma + " don sach", soRac() == 0 && t.soThanh() == 0 && t.linh.isEmpty() && t.soVat() == 0, "entity sot " + soRac() + ", thanh mau " + t.soThanh());
			kiem(l.ma + " khong pha khoi", soKhoi() == 0, soKhoi() + " khoi bi doi");
			SoTran.quen(a.getUUID());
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
			double mot = CauHinh.cua(LoaiBoss.HEO_VUONG).mau();
			kiem("chua ai danh thi mau cua 1 nguoi", Math.abs(t.boss.getMaxHealth() - mot) < 1, f(t.boss.getMaxHealth()) + ", can " + f(mot));
			danh(c, t.boss, 6);
			danh(b, t.boss, 200);
			danh(a, t.boss, 1);
			double can = mot * (1 + 2 * CauHinh.mauMoiNguoi);
			kiem("mau theo 3 nguoi da danh", Math.abs(t.boss.getMaxHealth() - can) < 1, f(t.boss.getMaxHealth()) + ", can " + f(can));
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
			SoTran.quen(a.getUUID());
			SoTran.quen(b.getUUID());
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
		linhDanh();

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

	private void linhDanh() {
		linhDanh(LoaiBoss.THO_MO, "Tắt Đèn");
		linhDanh(LoaiBoss.PHARAOH, "Vệ Binh Lăng Mộ");
		linhDanh(LoaiBoss.TUONG_QUAN, "Âm Binh");
		linhDanh(LoaiBoss.HEO_VUONG, "Gầm Thét");
		linhDanh(LoaiBoss.BANG_VUONG, "Quân Tuyết");
		linhDanh(LoaiBoss.HAI_VUONG, "Cận Vệ San Hô");
		linhDanh(LoaiBoss.DIEM_VUONG, "Phán Quan");
	}

	/**
	 * Quái hoang quanh sân. Bài thả người giả vào thế giới thật giữa đêm nên quái tự nhiên ra liên tục: chúng bắn trúng quái phụ thì quái phụ quay sang đánh trả,
	 * đánh người giả thì bị tính nhầm là đòn của quái phụ.
	 */
	private void donQuaiHoang() {
		for (Mob m : w.getEntitiesOfClass(Mob.class, new AABB(GIUA).inflate(80), x -> x instanceof net.minecraft.world.entity.monster.Enemy && !x.entityTags().contains(DqBoss.THE) && !x.entityTags().contains(DqBoss.LINH))) m.discard();
	}

	/** Quái phụ phải thật sự nhắm và đánh người, kể cả người mặc đồ vàng. */
	private void linhDanh(LoaiBoss l, String chieu) {
		int[] n = new int[2];
		Nguoi[] d = new Nguoi[1];
		Set<String> khac = new java.util.TreeSet<>();
		lam(() -> {
			ra(a);
			donQuaiHoang();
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
			donQuaiHoang();
			if (i < 60) {
				d[0].quen();
				return false;
			}
			int k = 0;
			for (var y : t.linh.values()) {
				if (y.m.getTarget() == d[0]) k++;
				else khac.add(y.m.getTarget() == null ? "khong ai" : y.m.getTarget().getName().getString());
			}
			n[0] = Math.max(n[0], k);
			n[1] = Math.max(n[1], t.linh.size());
			return i > 400 || i > 160 && d[0].trungLinh > 0;
		});
		lam(() -> {
			kiem(l.ma + " " + chieu + ": quai phu nham va danh nguoi", n[1] >= 2 && n[0] == n[1] && d[0].trungLinh > 0,
				n[0] + "/" + n[1] + " co muc tieu, " + d[0].trungLinh + " don cua quai phu / " + d[0].trung + " don trung, mat " + f(d[0].tong) + ", co luc nham " + khac + ", cach boss " + f(d[0].distanceTo(t.boss)));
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

	// ---------- G10: dìu bạn ----------
	private static boolean gan(double x, double y) {
		return Math.abs(x - y) < 0.01;
	}

	private int dem(Nguoi n, net.minecraft.world.item.Item i) {
		int so = 0;
		for (int k = 0; k < n.getInventory().getContainerSize(); k++) if (n.getInventory().getItem(k).is(i) && !laCuongHoa(n.getInventory().getItem(k))) so += n.getInventory().getItem(k).getCount();
		return so;
	}

	private static boolean laCuongHoa(ItemStack s) {
		var d = s.get(DataComponents.CUSTOM_DATA);
		return d != null && d.copyTag().getStringOr("giap_sach", "").equals("cuong_hoa");
	}

	private static int cuongHoa(ServerPlayer p) {
		int n = 0;
		for (int k = 0; k < p.getInventory().getContainerSize(); k++) if (laCuongHoa(p.getInventory().getItem(k))) n += p.getInventory().getItem(k).getCount();
		return n;
	}

	/** Số Đá Gia Cố, Tôi Luyện, Thăng Hoa trong túi. */
	private static List<Integer> daRune(ServerPlayer p) {
		return java.util.stream.Stream.of("reinforcement_stone", "tempering_stone", "ascension_stone")
			.map(t -> dem(p, BuiltInRegistries.ITEM.getOptional(net.minecraft.resources.Identifier.parse("runeforged:" + t)).orElseThrow())).toList();
	}

	private static int luot(Nguoi n) {
		return SoTran.chonCua(n.getUUID()).size();
	}

	private long homNay() {
		return Ngay.homNay(w.getServer());
	}

	private void gioChoi(Nguoi n, int tick) {
		n.getStats().setValue(n, Stats.CUSTOM.get(Stats.PLAY_TIME), tick);
	}

	/** Đứng quanh sân, sạch sổ, sạch túi, không treo máy. */
	private void moiNguoi(Nguoi... ds) {
		Vec3[] cho = {new Vec3(6, 0, 0), new Vec3(0, 0, 6), new Vec3(-6, 0, 0), new Vec3(0, 0, -6), new Vec3(6, 0, 6)};
		for (int i = 0; i < ds.length; i++) {
			vao(ds[i], cho[i]);
			ds[i].getInventory().clearContent();
			ds[i].setShiftKeyDown(false);
			ds[i].tin.clear();
			ds[i].totalExperience = 0;
			ds[i].experienceLevel = 0;
			ds[i].experienceProgress = 0;
			TreoMay.ep(ds[i].getUUID(), false);
			SoTran.quen(ds[i].getUUID());
		}
	}

	/** Gọi boss, mỗi người đánh một đòn đủ quá 3 % máu, rồi người đầu kết liễu. */
	private void giet(LoaiBoss l, Supplier<List<Nguoi>> ds) {
		lam(() -> goiMoi(l));
		cho(12);
		lam(() -> ds.get().forEach(n -> danh(n, t.boss, 30)));
		ketLieu(() -> ds.get().getFirst());
	}

	private void ketLieu(Supplier<Nguoi> ai) {
		viec.add(i -> {
			if (!t.xong && t.batTu == 0) danh(ai.get(), t.boss, 100000);
			return t.xong || i > 400;
		});
		cho(2);
	}

	/** Người gục (mod Hardcore Revival) còn isAlive: với boss thì như đã chết, với phần thưởng thì như còn trong trận. */
	private void guc() {
		lam(() -> {
			DqBoss.LOG.info("[Thu] ===== guc");
			List.copyOf(SoTran.dang.values()).forEach(Tran::ketThuc);
			if (d == null) d = new Nguoi(w, "ThuE");
			moiNguoi(a, b, d);
			goiMoi(LoaiBoss.MOC_TINH);
		});
		cho(12);
		lam(() -> {
			danh(a, t.boss, 30);
			danh(b, t.boss, 30);
			t.muc = a;
			kiem("guc: may thu co mod Hardcore Revival", Guc.ep(a, true) && Guc.ep(d, true), "");
		});
		cho(12);
		lam(() -> {
			kiem("guc: boss bo nguoi guc, quay sang nguoi con dung", t.gan.equals(List.of(b)) && t.muc != a && !t.danh(a, 5, true), t.gan.size() + " nguoi, nham " + t.muc);
			t.coMat.put(d.getUUID(), 118); // d chưa đánh nhát nào, còn thiếu một giây có mặt
		});
		cho(40);
		ketLieu(() -> b);
		lam(() -> {
			kiem("guc luc boss chet: nguoi da danh van co qua", luot(a) == 1 && luot(b) == 1 && Guc.dangGuc(a), "a " + luot(a) + ", b " + luot(b));
			kiem("guc doi cuu van tinh la co mat", luot(d) == 1 && Guc.dangGuc(d), "d " + luot(d));
			ra(d);
			moiNguoi(a, b);
			Guc.ep(a, false);
			Guc.ep(d, false);
			goiMoi(LoaiBoss.MOC_TINH);
		});
		cho(12);
		lam(() -> {
			Guc.ep(a, true);
			Guc.ep(b, true);
			CauHinh.bienMatSauGiay = 2;
		});
		doi("guc: ca nhom cung guc thi tran tan nhu khong con ai", 300, () -> t.xong);
		lam(() -> {
			CauHinh.doc();
			kiem("guc: ca nhom cung guc thi tran tan, khong sot gi", t.xong && soRac() == 0, keRac());
			t.ketThuc();
			Guc.ep(a, false);
			Guc.ep(b, false);
			ra(b); // các phần sau đếm thanh máu, chỉ có a trong sân
		});
		cho(5);
	}

	/** Lì Đòn, che lúc hồi sinh, đánh một mình (phản hồi tối 25/12). */
	private void liDon() {
		double[] goc = new double[3];
		Mob[] linh = new Mob[1];
		lam(() -> {
			DqBoss.LOG.info("[Thu] ===== lidon");
			List.copyOf(SoTran.dang.values()).forEach(Tran::ketThuc);
			var s = CauHinh.liDon; // số thật trong cấu hình, chỉ rút ngắn thời gian đợi để tính là một mình
			CauHinh.liDon = new SucBen.So(s.tuLan(), s.moiLan(), s.tran(), s.motMinh(), 40, s.che());
			moiNguoi(a, b);
			goiMoi(LoaiBoss.MOC_TINH);
		});
		cho(12);
		lam(() -> {
			danh(b, t.boss, 30);
			goc[0] = mat(a);
			goc[1] = mat(b);
			kiem("li don: hai nguoi thi don nguyen ven", goc[0] > 0.5 && t.suc.he(a) == 1 && t.suc.he(b) == 1, f(goc[0]) + " " + f(goc[1]));
			t.muc = a;
			t.nguoiChet(a); // chưa ai trở lại: a vẫn đứng đó nên tick sau coi như vừa hồi sinh trong sân
		});
		cho(2);
		lam(() -> {
			kiem("hoi sinh: boss quay sang nguoi khac, chieu khong tinh nguoi vua ve", t.gan.equals(List.of(b)) && t.muc != a && !t.trong(a.position(), 3).contains(a) && !t.danh(a, 5, true), t.gan.size() + " nguoi, nham " + t.muc);
			kiem("hoi sinh: don truc tiep cua boss khong lam dau, nguoi khac van dau", matThang(a) == 0 && matThang(b) > 0, "");
			linh[0] = t.goi(EntityTypes.ZOMBIE, "Lính thử", san().add(3, 0, 3), 20, 5, 400, false, m -> m.setNoAi(true), null);
			linh[0].setTarget(a);
			kiem("hoi sinh: linh cua boss cung chua ra", linh[0].getTarget() != a && !linh[0].canAttack(a) && linh[0].canAttack(b) && SucBen.heSo(b, w.damageSources().mobAttack(linh[0])) == 1, linh[0].getTarget());
		});
		cho(20);
		lam(() -> {
			kiem("hoi sinh: thanh mau van con", t.soThanh() == 2 && !t.xong, t.soThanh());
			kiem("li don: chet lan dau chua bot, chua bao", t.suc.he(a) == 1 && !a.chu().contains("Lì Đòn"), a.chu());
			danh(a, t.boss, 30);
			kiem("hoi sinh: danh trung boss la het che", mat(a) > 0, f(a.tong));
			t.nguoiChet(a);
		});
		cho(2);
		lam(() -> {
			boolean che = matThang(a) == 0;
			danh(a, linh[0], 2);
			kiem("hoi sinh: danh trung linh cung het che", che && matThang(a) > 0, "che " + che);
			kiem("li don: chet lan 2 nhe hon 8 %, bao mot dong, nguoi kia nhu cu", Math.abs(mat(a) / goc[0] - 0.92) < 0.01 && Math.abs(mat(b) / goc[1] - 1) < 0.01 && a.chu().split("Lì Đòn", -1).length == 2 && !b.chu().contains("Lì Đòn"),
				"x" + f(mat(a) / goc[0]) + " x" + f(mat(b) / goc[1]) + ", " + a.chu());
			t.nguoiChet(a);
			goc[2] = w.getServer().getTickCount();
		});
		cho(2);
		viec.add(i -> matThang(a) > 0 || i > 200);
		lam(() -> {
			double lau = w.getServer().getTickCount() - goc[2];
			kiem("hoi sinh: khong danh thi het 5 giay moi an don", lau >= 100 && lau <= 104, lau + " tick");
		});
		for (int k = 0; k < 9; k++) {
			lam(() -> t.nguoiChet(a));
			cho(2);
		}
		lam(() -> {
			kiem("li don: tran 50 %, toi tran thi thoi bao", Math.abs(t.suc.he(a) - 0.5) < 1e-6 && a.chu().split("Lì Đòn", -1).length == 8, "x" + t.suc.he(a) + ", " + (a.chu().split("Lì Đòn", -1).length - 1) + " dong");
			t.nguoiChet(b);
			b.setPos(san().add(300, 0, 0));
			t.nguoiChet(b);
			kiem("li don: chet ngoai san khong tinh", t.suc.lan(b.getUUID()) == 1, t.suc.lan(b.getUUID()));
			SoTran.luu();
			var so = dia().getAsJsonArray("tran").get(0).getAsJsonObject().getAsJsonObject("chet");
			kiem("li don: so tran ghi so lan chet", so.get(a.getStringUUID()).getAsInt() == 12, so);
		});
		cho(70);
		lam(() -> {
			kiem("mot minh: nguoi kia di du lau thi nhan them 0,8", Math.abs(t.suc.he(a) - 0.4) < 1e-6, "x" + t.suc.he(a));
			t.ketThuc();
			kiem("li don: het tran thi het", SucBen.heSo(a, w.damageSources().mobAttack(t.boss)) == 1, "");
			moiNguoi(a);
			goiMoi(LoaiBoss.MOC_TINH);
		});
		cho(12);
		lam(() -> {
			SucBen that = t.suc;
			t.suc = new SucBen(new SucBen.So(2, 0, 0, 1, 1200, 0)); // đòn nguyên vẹn của chính con này: mỗi con boss mạnh lệch nhau 1-2 %, không so với con trước được
			double nguyen = mat(a);
			t.suc = that;
			double nay = mat(a);
			kiem("li don: tran moi thi tu dau, mot minh x0,8", nguyen > 0 && Math.abs(t.suc.he(a) - 0.8) < 1e-6 && Math.abs(nay / nguyen - 0.8) < 0.01, "x" + f(nay / nguyen) + ", don nguyen " + f(nguyen));
			float mau = t.boss.getHealth();
			t.nguoiChet(a);
			tam = mau;
		});
		cho(60);
		lam(() -> {
			kiem("hoi sinh mot minh: boss dung yen cho, khong bo di, khong hoi mau, thanh con", !t.xong && t.gan.isEmpty() && t.soThanh() == 1 && Math.abs(t.boss.getHealth() - tam) < 0.01, "thanh " + t.soThanh() + ", mau " + f(tam) + " -> " + f(t.boss.getHealth()));
			t.ketThuc();
			CauHinh.doc();
			// boss của raid dùng chung sổ của phiên
			SucBen chung = new SucBen(CauHinh.liDon);
			chung.datLan(a.getUUID(), 3);
			t = SoTran.cua(RaidApi.goi("moc_tinh", w, san(), 1, 1, 1, "thu", chung).than().getUUID());
			t.thu = true;
			t.khongChem = true;
			t.nguoiChet(a);
			kiem("li don: boss trong raid dung so cua raid, khong tu ghi", t.suc == chung && chung.lan(a.getUUID()) == 3 && Math.abs(SucBen.heSo(a, w.damageSources().mobAttack(t.boss)) - 0.84) < 1e-6, SucBen.heSo(a, w.damageSources().mobAttack(t.boss)));
			t.ketThuc();
			ra(b);
		});
		cho(5);
	}

	/** Máu mất vì một chiêu của boss; matThang bỏ qua mọi điều kiện của trận, đánh thẳng vào người. */
	private double mat(Nguoi n) {
		n.quen();
		t.danh(n, 6, true);
		return n.tong;
	}

	private double matThang(Nguoi n) {
		n.quen();
		n.hurtServer(w, w.damageSources().indirectMagic(t.boss, t.boss), 6);
		return n.tong;
	}

	private void g10() {
		lam(() -> {
			DqBoss.LOG.info("[Thu] ===== g10");
			List.copyOf(SoTran.dang.values()).forEach(Tran::ketThuc);
			d = new Nguoi(w, "ThuE");
			e = new Nguoi(w, "ThuF");
			moiNguoi(a, b, c, d, e);
		});
		mauDoi();
		duCong();
		quaDu();
		chonSach();
		leVat();
		nhatCuoi();
		sapTui();
		soCu();
	}

	private void mauDoi() {
		lam(() -> {
			kiem("g10 he mau: 5 moi 2,8", gan(Tran.heDoi(5, 5), 2.8), Tran.heDoi(5, 5));
			kiem("g10 he mau: 1 cu 4 moi 1,6", gan(Tran.heDoi(5, 4), 1.6), Tran.heDoi(5, 4));
			kiem("g10 he mau: 2 cu 3 moi 1,9", gan(Tran.heDoi(5, 3), 1.9), Tran.heDoi(5, 3));
			kiem("g10 he mau: mot minh 1, ba nguoi cu 1,9, chin moi chan o 6 nguoi", gan(Tran.heDoi(1, 0), 1) && gan(Tran.heDoi(1, 1), 1) && gan(Tran.heDoi(3, 0), 1.9) && gan(Tran.heDoi(9, 9), 3.25), Tran.heDoi(9, 9));
			goiMoi(LoaiBoss.MOC_TINH);
		});
		cho(12);
		double goc = 300;
		lam(() -> {
			for (Nguoi n : List.of(a, b, c, d, e)) danh(n, t.boss, 6);
			kiem("g10 doi 5 nguoi toan moi: mau gap 2,8", Math.abs(t.boss.getMaxHealth() - goc * 2.8) < 1, f(t.boss.getMaxHealth()));
			t.ketThuc();
			SoTran.lanDau(LoaiBoss.MOC_TINH, a.getUUID());
			goiMoi(LoaiBoss.MOC_TINH);
		});
		cho(12);
		lam(() -> {
			for (Nguoi n : List.of(b, c, d, e)) danh(n, t.boss, 30);
			double truoc = t.tyLeMau();
			double mau = t.boss.getMaxHealth();
			danh(a, t.boss, 6);
			kiem("g10 nguoi cu vao sau: mau tu 2,35 xuong 1,6, giu ty le", gan(mau / goc, 2.35) && Math.abs(t.boss.getMaxHealth() - goc * 1.6) < 1 && t.tyLeMau() <= truoc && t.tyLeMau() > truoc - 0.02,
				f(mau) + " -> " + f(t.boss.getMaxHealth()) + ", ty le " + f(100 * truoc) + " -> " + f(100 * t.tyLeMau()));
			t.ketThuc();
			CongTac.dat("g10", false);
			goiMoi(LoaiBoss.MOC_TINH);
		});
		cho(12);
		lam(() -> {
			kiem("g10 tat: mau theo so nguoi dung quanh nhu cu", Math.abs(t.boss.getMaxHealth() - goc * 2.8) < 1, f(t.boss.getMaxHealth()));
			t.ketThuc();
			CongTac.dat("g10", true);
			RaidApi.Boss r = RaidApi.goi("moc_tinh", w, san(), 1, 1, 1, "thu");
			t = SoTran.cua(r.than().getUUID());
			t.thu = true;
			t.khongChem = true;
		});
		cho(12);
		lam(() -> {
			kiem("g10 boss trong raid giu cong thuc cu", Math.abs(t.boss.getMaxHealth() - goc * 2.8) < 1, f(t.boss.getMaxHealth()));
			kiem("g10 coTranGan thay tran dang danh", RaidApi.coTranGan(w, san()) && !RaidApi.coTranGan(w, san().add(200, 0, 0)), "");
			t.ketThuc();
			kiem("g10 coTranGan het tran thi het", !RaidApi.coTranGan(w, san()), SoTran.dang.size());
			ra(e);
		});
	}

	private void duCong() {
		lam(() -> {
			moiNguoi(a, b, c, d);
			vao(b, new Vec3(0, 0, 20));
			c.setPos(san().add(100, 0, 0));
			vao(d, new Vec3(0, 0, -20));
			TreoMay.ep(d.getUUID(), true);
			goiMoi(LoaiBoss.MOC_TINH);
		});
		cho(1230);
		lam(() -> kiem("g10 dem co mat: o gan duoc tinh, o xa va treo may thi khong", t.coMat.getOrDefault(b.getUUID(), 0) >= 120 && !t.coMat.containsKey(c.getUUID()) && !t.coMat.containsKey(d.getUUID()),
			"b " + t.coMat.get(b.getUUID()) + ", c " + t.coMat.get(c.getUUID()) + ", d " + t.coMat.get(d.getUUID())));
		ketLieu(() -> a);
		lam(() -> {
			kiem("g10 co mat 60 giay khong danh van co qua", luot(b) == 1 && SoTran.daHa(LoaiBoss.MOC_TINH, b.getUUID()), "b " + luot(b) + " luot, " + b.chu());
			kiem("g10 o xa, treo may thi khong co qua", luot(c) == 0 && luot(d) == 0 && c.getInventory().isEmpty() && d.getInventory().isEmpty(), "c " + luot(c) + ", d " + luot(d));
		});
	}

	private void quaDu() {
		lam(() -> {
			moiNguoi(a, b, c, d);
			ra(c);
			ra(d);
			SoTran.lanDau(LoaiBoss.MOC_TINH, a.getUUID());
			SoTran.lanDau(LoaiBoss.MOC_TINH, b.getUUID());
		});
		for (int i = 0; i < 3; i++) giet(LoaiBoss.MOC_TINH, () -> List.of(a));
		lam(() -> {
			kiem("g10 mot nguoi cu giet 3 lan: dung 1 luot sach", luot(a) == 1, luot(a));
			kiem("g10 nua kinh nghiem khong kem Sach Cuong Hoa: ba lan van 3 cuon", cuongHoa(a) == 3, cuongHoa(a));
			kiem("g10 nua kinh nghiem khong kem da rune: ba lan van 2, 1, 0", daRune(a).equals(List.of(2, 1, 0)), daRune(a));
			kiem("g10 lan sau chi nua kinh nghiem: 800 + 400 + 400", a.totalExperience == 1600, a.totalExperience);
			kiem("g10 bao con 10 ngay", SoTran.conNgay(LoaiBoss.MOC_TINH, a.getUUID(), homNay()) == 10 && BossApi.conNgayQuaDu("moc_tinh", a.getUUID(), w.getServer()) == 10, a.chu());
		});
		for (int i = 0; i < 3; i++) giet(LoaiBoss.MOC_TINH, () -> List.of(a, b));
		lam(() -> {
			kiem("g10 hai nguoi cu danh lien tuc: moi nguoi 1 sach", luot(a) == 1 && luot(b) == 1, luot(a) + " va " + luot(b));
			SoTran.ghiQua(LoaiBoss.MOC_TINH, a.getUUID(), homNay() - 9);
			kiem("g10 9 ngay thi con thieu 1", SoTran.conNgay(LoaiBoss.MOC_TINH, a.getUUID(), homNay()) == 1, "");
			SoTran.ghiQua(LoaiBoss.MOC_TINH, a.getUUID(), homNay() - 10);
		});
		giet(LoaiBoss.MOC_TINH, () -> List.of(a));
		lam(() -> {
			kiem("g10 du 10 ngay game thi lai co qua du", luot(a) == 2, luot(a));
			moiNguoi(c);
			gioChoi(c, 72000);
		});
		giet(LoaiBoss.MOC_TINH, () -> List.of(a, c));
		lam(() -> {
			kiem("g10 diu ban moi (choi du 1 gio): nguoi cu duoc qua du", luot(a) == 3 && luot(c) == 1, "a " + luot(a) + ", c " + luot(c));
			ra(c);
			moiNguoi(d);
			gioChoi(d, 71999);
			a.totalExperience = 0;
		});
		giet(LoaiBoss.MOC_TINH, () -> List.of(a, d));
		lam(() -> {
			kiem("g10 ban moi choi chua du 1 gio: nguoi cu chi nua kinh nghiem, ban moi van co qua", luot(a) == 3 && a.totalExperience == 400 && luot(d) == 1, "a " + luot(a) + " xp " + a.totalExperience + ", d " + luot(d));
			kiem("g10 su kien bossHa dung", suKien.equals("moc_tinh false") && suKienCong.equals(Set.of(a.getUUID(), d.getUUID())) && suKienLan.equals(Set.of(d.getUUID())), suKien + " cong " + suKienCong.size() + " lan dau " + suKienLan.size());
			ra(d);
			// boss trong raid: chia như cũ, dù hôm nay đã nhận quà đủ
			a.getInventory().clearContent();
			RaidApi.Boss r = RaidApi.goi("moc_tinh", w, san(), 1, 1, 1, "thu");
			t = SoTran.cua(r.than().getUUID());
			t.thu = true;
			t.khongChem = true;
		});
		cho(12);
		ketLieu(() -> a);
		lam(() -> {
			kiem("g10 boss trong raid giu cach chia cu: sach vao tui", dem(a, Items.ENCHANTED_BOOK) == 1 && luot(a) == 3 && suKien.equals("moc_tinh true"), "sach " + dem(a, Items.ENCHANTED_BOOK) + ", luot " + luot(a) + ", " + suKien);
			kiem("g10 boss trong raid khong cho Sach Cuong Hoa", cuongHoa(a) == 0, cuongHoa(a));
			kiem("g10 boss trong raid khong cho da rune", daRune(a).equals(List.of(0, 0, 0)), daRune(a));
			a.getInventory().clearContent();
			CongTac.dat("g10", false);
		});
		giet(LoaiBoss.MOC_TINH, () -> List.of(a));
		lam(() -> {
			kiem("g10 tat: sach vao tui, khong hoi chon", dem(a, Items.ENCHANTED_BOOK) == 1 && luot(a) == 3 && BossApi.conNgayQuaDu("moc_tinh", a.getUUID(), w.getServer()) == 0, "sach " + dem(a, Items.ENCHANTED_BOOK) + ", luot " + luot(a));
			CongTac.dat("g10", true);
			// thoát game giữa trận: phần thưởng và ba cuốn đã bốc nằm trong sổ
			moiNguoi(a, b);
			goiMoi(LoaiBoss.MOC_TINH);
		});
		cho(12);
		lam(() -> {
			danh(b, t.boss, 100);
			ra(b);
		});
		ketLieu(() -> a);
		lam(() -> {
			var no = SoTran.no.get(b.getUUID());
			kiem("g10 nguoi vang: no ghi muc DU va 3 cuon", no != null && no.size() == 1 && no.getFirst().muc() == PhanThuong.Muc.DU && no.getFirst().sach().size() == 3 && luot(b) == 0, no);
			String truoc = no == null ? "" : no.getFirst().sach().toString();
			SoTran.chotHet(); // tắt đúng cách: game ghi túi mọi người trước
			Path goc = SoTran.doiSo(SoTran.tamThu());
			SoTran.doiSo(goc);
			vao(b, new Vec3(0, 0, 6));
			PhanThuong.traNo(b);
			kiem("g10 doc lai so roi vao lai: dung ba cuon cu", luot(b) == 1 && SoTran.chonCua(b.getUUID()).getFirst().sach().toString().equals(truoc) && !SoTran.no.containsKey(b.getUUID()), b.chu());
			kiem("g10 tra no qua du: 3 Sach Cuong Hoa", cuongHoa(b) == 3, cuongHoa(b));
			kiem("g10 tra no qua du: da 2, 1, 0", daRune(b).equals(List.of(2, 1, 0)), daRune(b));
			b.getInventory().clearContent();
			SoTran.ghiNo(b.getUUID(), new SoTran.No(LoaiBoss.HU_KHONG, false, PhanThuong.Muc.DU, List.of()));
			PhanThuong.traNo(b);
			kiem("g10 tra no qua du boss hang cuoi: 6 Sach Cuong Hoa", cuongHoa(b) == 6, cuongHoa(b));
			kiem("g10 tra no qua du boss hang cuoi: da 2, 1, 1", daRune(b).equals(List.of(2, 1, 1)), daRune(b));
			b.getInventory().clearContent();
			SoTran.quen(b.getUUID());
			ra(b);
		});
	}

	private void chonSach() {
		lam(() -> moiNguoi(a, b));
		giet(LoaiBoss.MOC_TINH, () -> List.of(a));
		lam(() -> {
			var chon = SoTran.chonCua(a.getUUID()).getFirst();
			List<ItemStack> ba = chon.sach().stream().map(SoTran::docMon).toList();
			long khac = ba.stream().map(x -> net.minecraft.world.item.enchantment.EnchantmentHelper.getEnchantmentsForCrafting(x).keySet()).distinct().count();
			kiem("g10 ba cuon khac nhau", ba.size() == 3 && khac == 3 && ba.stream().allMatch(x -> x.is(Items.ENCHANTED_BOOK)), ba.stream().map(ChonSach::ten).toList());
			kiem("g10 dong chat moi chon, khong tu mo man", a.chu().contains("[Chọn sách]") && !a.chu().contains("[Lấy]"), a.chu());
			a.tin.clear();
			LenhChoi.chay(a, "dq sach");
			int lay = a.chu().split("\\[Lấy]", -1).length - 1;
			kiem("g10 /dq sach hien ba nut tren chat", a.chu().contains("Chọn 1 trong 3 sách") && lay == 3, a.chu());
			DqBoss.LOG.info("[Thu] man sach: {}", ChonSach.man(a).json());
			String truoc = chon.sach().toString();
			SoTran.chotHet();
			Path goc = SoTran.doiSo(SoTran.tamThu());
			SoTran.doiSo(goc);
			var lai = SoTran.chonCua(a.getUUID());
			kiem("g10 mo bang, doc lai so: van ba cuon cu", lai.size() == 1 && lai.getFirst().id() == chon.id() && lai.getFirst().sach().toString().equals(truoc), lai.size());
			LenhChoi.chay(b, "dq bam sach c" + chon.id() + ".1");
			LenhChoi.chay(b, "dq sach");
			LenhChoi.chay(b, "dq bam sach c" + chon.id() + ".1");
			kiem("g10 nguoi khac khong lay duoc luot cua minh", dem(b, Items.ENCHANTED_BOOK) == 0 && luot(a) == 1, dem(b, Items.ENCHANTED_BOOK));
			a.getInventory().clearContent();
			LenhChoi.chay(a, "dq sach");
			LenhChoi.chay(a, "dq bam sach c" + chon.id() + ".1");
			ItemStack duoc = ItemStack.EMPTY;
			for (int k = 0; k < a.getInventory().getContainerSize(); k++) if (a.getInventory().getItem(k).is(Items.ENCHANTED_BOOK)) duoc = a.getInventory().getItem(k);
			kiem("g10 bam nut thi nhan dung cuon do, luot bien mat", ItemStack.matches(duoc, ba.get(1)) && luot(a) == 0, ChonSach.ten(duoc) + " / can " + ChonSach.ten(ba.get(1)));
			LenhChoi.chay(a, "dq bam sach c" + chon.id() + ".2");
			kiem("g10 bam lai khong duoc them", dem(a, Items.ENCHANTED_BOOK) == 1, dem(a, Items.ENCHANTED_BOOK));
		});
	}

	private BlockPos ban() {
		return GIUA.offset(-30, 0, -20);
	}

	/** a gọi (bánh 1, sắt 5), b ngồi gần (đèn 1, sắt 10), c đứng gần, d ngồi xa. */
	private void sapBan() {
		lam(() -> lenhMc("time set midnight"));
		cho(5);
		lam(() -> {
			moiNguoi(a, b, c, d);
			BlockPos o = ban();
			w.setBlock(o, Blocks.CRYING_OBSIDIAN.defaultBlockState(), 2);
			a.setPos(Vec3.atBottomCenterOf(o).add(-2, 0, 0));
			b.setPos(Vec3.atBottomCenterOf(o).add(0, 0, 5));
			c.setPos(Vec3.atBottomCenterOf(o).add(3, 0, 0));
			d.setPos(Vec3.atBottomCenterOf(o).add(0, 0, -12));
			a.setShiftKeyDown(true);
			b.setShiftKeyDown(true);
			d.setShiftKeyDown(true);
			a.getInventory().setSelectedSlot(0);
			a.getInventory().setItem(0, new ItemStack(Items.PUMPKIN_PIE, 1));
			a.getInventory().setItem(1, new ItemStack(Items.IRON_INGOT, 5));
			b.getInventory().setItem(3, new ItemStack(Items.JACK_O_LANTERN, 1));
			b.getInventory().setItem(4, new ItemStack(Items.IRON_INGOT, 10));
			c.getInventory().setItem(0, new ItemStack(Items.IRON_INGOT, 64));
			d.getInventory().setItem(0, new ItemStack(Items.IRON_INGOT, 64));
		});
	}

	private void goiBan() {
		lam(() -> {
			kiem("g10 chua co tran cu nao truoc nghi thuc", SoTran.dang.isEmpty(), SoTran.dang.size() + " tran, trong san " + w.players().size() + " nguoi");
			bam(a, ban());
			bam(a, ban());
		});
		cho(105);
		lam(() -> {
			t = SoTran.dang.values().stream().filter(x -> x.loai == LoaiBoss.TUONG_QUAN).findFirst().orElse(null);
			kiem("g10 nghi thuc goi duoc boss", t != null, a.chu());
			t.thu = true;
			t.khongChem = true;
		});
	}

	private boolean aDu() {
		return dem(a, Items.PUMPKIN_PIE) == 1 && dem(a, Items.IRON_INGOT) == 5 && dem(a, Items.JACK_O_LANTERN) == 0;
	}

	private boolean bDu() {
		return dem(b, Items.JACK_O_LANTERN) == 1 && dem(b, Items.IRON_INGOT) == 10;
	}

	private String tui() {
		StringBuilder s = new StringBuilder();
		for (Nguoi n : List.of(a, b, c, d)) s.append(dem(n, Items.PUMPKIN_PIE)).append(" banh ").append(dem(n, Items.JACK_O_LANTERN)).append(" den ").append(dem(n, Items.IRON_INGOT)).append(" sat; ");
		return s.toString();
	}

	private void leVat() {
		sapBan();
		lam(() -> {
			kiem("g10 gop chung: ca nhom du thi goi duoc", NghiThuc.kiem(a, w, ban(), LoaiBoss.TUONG_QUAN) == null, NghiThuc.kiem(a, w, ban(), LoaiBoss.TUONG_QUAN));
			CongTac.dat("g10.gopchung", false);
			kiem("g10 tat gop chung: chi tinh tui nguoi goi", String.valueOf(NghiThuc.kiem(a, w, ban(), LoaiBoss.TUONG_QUAN)).contains("thiếu"), NghiThuc.kiem(a, w, ban(), LoaiBoss.TUONG_QUAN));
			CongTac.dat("g10.gopchung", true);
		});
		goiBan();
		lam(() -> {
			kiem("g10 tru nguoi goi truoc, ban ngoi gan bu phan thieu", dem(a, Items.PUMPKIN_PIE) == 0 && dem(a, Items.IRON_INGOT) == 0 && dem(b, Items.JACK_O_LANTERN) == 0 && dem(b, Items.IRON_INGOT) == 7 && dem(c, Items.IRON_INGOT) == 64 && dem(d, Items.IRON_INGOT) == 64, tui());
			kiem("g10 ghi so ai gop gi, bao cho ban gop", t.leVat.size() == 2 && b.chu().contains("Bạn đã góp") && a.chu().contains("góp chung"), t.leVat + " | " + b.chu());
			SoTran.chotHet();
			Path goc = SoTran.doiSo(SoTran.tamThu());
			SoTran.doiSo(goc);
			t.boss.discard();
		});
		cho(2);
		lam(() -> {
			kiem("g10 boss tan: le vat vao so tra lai", t.xong && SoTran.hoan.size() == 2 && t.leVat.isEmpty(), SoTran.hoan);
			PhanThuong.traHoan(a);
			PhanThuong.traHoan(a);
			SoTran.chotHet();
			Path goc = SoTran.doiSo(SoTran.tamThu());
			SoTran.doiSo(goc);
			kiem("g10 ban vang mat: phan cua ban con trong so sau khi doc lai", aDu() && SoTran.hoan.size() == 1 && SoTran.hoan.containsKey(b.getUUID()), tui());
			PhanThuong.traHoan(b);
			PhanThuong.traHoan(b);
			kiem("g10 ai gop gi nhan lai nay, khong nhan doi", aDu() && bDu() && SoTran.hoan.isEmpty(), tui() + b.chu());
		});

		// cả nhóm bỏ đi
		sapBan();
		goiBan();
		lam(() -> {
			for (Nguoi n : List.of(a, b, c, d)) ra(n);
			CauHinh.bienMatSauGiay = 2;
		});
		doi("g10 boss bo di", 600, () -> t.xong);
		lam(() -> {
			CauHinh.doc();
			PhanThuong.traHoan(a);
			PhanThuong.traHoan(b);
			kiem("g10 thua, vang qua lau: le vat ve du", t.xong && aDu() && bDu() && SoTran.hoan.isEmpty(), tui());
		});

		// chunk gỡ nạp
		sapBan();
		goiBan();
		lam(() -> {
			for (Nguoi n : List.of(a, b, c, d)) ra(n);
			napSan(false);
		});
		doi("g10 go nap", 1200, () -> t.boss == null);
		lam(() -> {
			kiem("g10 chunk go nap: tran cho, chua tra le vat", !t.xong && SoTran.hoan.isEmpty() && t.leVat.size() == 2, t.leVat.size());
			CauHinh.bienMatSauGiay = 2;
		});
		doi("g10 go nap lau", 600, () -> t.xong);
		lam(() -> {
			CauHinh.doc();
			napSan(true);
			PhanThuong.traHoan(a);
			PhanThuong.traHoan(b);
			kiem("g10 chunk go nap qua lau: le vat ve du", aDu() && bDu() && SoTran.hoan.isEmpty(), tui());
		});
		cho(40);

		// hạ được thì không hoàn
		sapBan();
		goiBan();
		lam(() -> {
			a.getInventory().clearContent();
			t.batTu = 0;
			danh(a, t.boss, 6);
		});
		ketLieu(() -> a);
		lam(() -> kiem("g10 ha duoc thi khong hoan le vat", t.xong && SoTran.hoan.isEmpty() && dem(a, Items.PUMPKIN_PIE) == 0 && dem(b, Items.JACK_O_LANTERN) == 0, SoTran.hoan));

		// công tắc tắt: như cũ, không hoàn
		sapBan();
		lam(() -> {
			a.getInventory().setItem(2, new ItemStack(Items.JACK_O_LANTERN, 1));
			a.getInventory().setItem(1, new ItemStack(Items.IRON_INGOT, 8));
			CongTac.dat("g10", false);
		});
		goiBan();
		lam(() -> t.boss.discard());
		cho(2);
		lam(() -> {
			kiem("g10 tat: nguoi goi tra du, boss tan khong hoan", SoTran.hoan.isEmpty() && dem(a, Items.PUMPKIN_PIE) == 0 && dem(b, Items.IRON_INGOT) == 10, tui());
			CongTac.dat("g10", true);
			w.setBlock(ban(), Blocks.AIR.defaultBlockState(), 2);
			for (Nguoi n : List.of(b, c, d)) ra(n);
		});
		cho(3);
	}

	/** Người mới chỉ chém nhát cuối: có quà, nhưng không vào sự kiện nên không thành "dìu bạn". */
	private void nhatCuoi() {
		lam(() -> {
			moiNguoi(a, b);
			SoTran.lanDau(LoaiBoss.MOC_TINH, a.getUUID());
			goiMoi(LoaiBoss.MOC_TINH);
		});
		cho(12);
		lam(() -> {
			danh(a, t.boss, 30);
			t.gd = t.loai.soGd;
			t.boss.setHealth(2); // dưới 3 % máu
			danh(b, t.boss, 100);
			kiem("g10 nhat cuoi duoi 3 %: khong tinh du cong, khong tinh ban moi", t.xong && suKienCong.equals(Set.of(a.getUUID())) && suKienLan.isEmpty(), "xong " + t.xong + ", cong " + suKienCong.size() + ", lan dau " + suKienLan.size());
			kiem("g10 nhat cuoi van co qua va duoc ghi la da ha", luot(b) == 1 && BossApi.daHa("moc_tinh", b.getUUID()), "b " + luot(b) + " luot");
		});
		cho(5);
	}

	// ---------- Không quà ----------
	/** Đối chứng goi (có quà) trước, rồi goiKhongQua: mỗi lượt một người mới tinh nên lần hạ nào cũng là lần đầu. */
	private void khongQua() {
		lam(() -> {
			DqBoss.LOG.info("[Thu] ===== khongqua");
			List.copyOf(SoTran.dang.values()).forEach(Tran::ketThuc);
		});
		haGoi(false);
		haGoi(true);
	}

	private void haGoi(boolean khong) {
		Nguoi[] n = new Nguoi[1];
		RaidApi.Boss[] boss = new RaidApi.Boss[1];
		lam(() -> {
			n[0] = new Nguoi(w, khong ? "ThuKhongQua" : "ThuCoQua");
			moiNguoi(n[0]);
			suKien = "";
			RaidApi.Boss r = boss[0] = khong ? RaidApi.goiKhongQua("moc_tinh", w, san(), 1, 1, 1, "thu") : RaidApi.goi("moc_tinh", w, san(), 1, 1, 1, "thu");
			t = SoTran.cua(r.than().getUUID());
			t.thu = true;
			t.khongChem = true;
		});
		cho(12);
		ketLieu(() -> n[0]);
		lam(() -> {
			Nguoi p = n[0];
			UUID u = p.getUUID();
			Path tep = SoTran.tamThu().resolveSibling("timboss.json");
			boolean soTim = Files.exists(tep) && Files.readString(tep).contains(u.toString());
			boolean tim = p.getAttribute(Attributes.MAX_HEALTH).getModifier(Identifier.fromNamespaceAndPath("quantri", "boss/tim")) != null;
			boolean tuiTrong = p.getInventory().isEmpty();
			if (khong) {
				kiem("khongqua: ha duoc boss", boss[0].biHa(), "bi ha " + boss[0].biHa());
				kiem("khongqua: khong mon nao, khong kinh nghiem, khong luot chon, khong no", tuiTrong && p.totalExperience == 0 && luot(p) == 0 && !SoTran.no.containsKey(u), "tui trong " + tuiTrong + ", xp " + p.totalExperience + ", luot " + luot(p));
				kiem("khongqua: tim khong doi, so tim khong ghi", !tim && !soTim, "tim " + tim + ", so " + soTim);
				kiem("khongqua: so lan ha dau khong doi, khong phat su kien chien tich", !SoTran.daHa(LoaiBoss.MOC_TINH, u) && suKien.isEmpty(), "da ha " + SoTran.daHa(LoaiBoss.MOC_TINH, u) + ", su kien " + suKien);
			} else {
				kiem("khongqua doi chung: co qua nhu cu", boss[0].biHa() && !tuiTrong && p.totalExperience == 800, "tui trong " + tuiTrong + ", xp " + p.totalExperience);
				kiem("khongqua doi chung: cong tim va ghi so tim", tim && soTim, "tim " + tim + ", so " + soTim);
				kiem("khongqua doi chung: ghi lan ha dau va phat su kien", SoTran.daHa(LoaiBoss.MOC_TINH, u) && suKien.equals("moc_tinh true"), suKien);
			}
			p.getInventory().clearContent();
			ra(p);
		});
		cho(3);
	}

	// ---------- Luật vắng người (boss15.vang) ----------
	/** Chỗ đứng ngoài sân, xa hơn tầm tính là còn ở sân. */
	private Vec3 ngoaiSan() {
		return san().add(0, 0, CauHinh.banKinhSan + 40);
	}

	/** Nền đá quanh chỗ bệ đầu tiên được thử (cách mép sân 32 khối về phía +X): sân thử lơ lửng nên ngoài nó không có đất. */
	private void nenBe(boolean dung) {
		BlockPos tam = GIUA.offset(CauHinh.banKinhSan + 32, 0, 0);
		for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) {
			BlockPos o = tam.offset(x, -1, z);
			w.setChunkForced(o.getX() >> 4, o.getZ() >> 4, dung);
			w.setBlock(o, dung ? Blocks.SMOOTH_STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), 2 | 16);
			if (dung) for (int y = 1; y <= 4; y++) w.setBlock(o.above(y), Blocks.AIR.defaultBlockState(), 2 | 16);
		}
	}

	private boolean trongBe(Vec3 p) {
		double xa = Math.hypot(p.x - san().x, p.z - san().z) - CauHinh.banKinhSan;
		return xa >= 24 && xa <= 40;
	}

	private void danSan() {
		for (ServerPlayer p : List.copyOf(w.players())) if (p instanceof Nguoi n) ra(n);
	}

	/** Trận mới với a trong sân; boss đứng yên, không chém. */
	private void tranVang() {
		lam(() -> {
			List.copyOf(SoTran.dang.values()).forEach(Tran::ketThuc);
			danSan();
			moiNguoi(a);
			goiMoi(LoaiBoss.MOC_TINH);
		});
		cho(30);
	}

	private boolean dayDu() {
		return t.boss.getHealth() >= t.boss.getMaxHealth();
	}

	private void luatVang() {
		int[] so = new int[3];
		boolean[] congDon = new boolean[1];
		float[] mau = new float[1];
		String ten = LoaiBoss.MOC_TINH.ten;
		ServerPlayer.RespawnConfig giuong = new ServerPlayer.RespawnConfig(net.minecraft.world.level.storage.LevelData.RespawnData.of(net.minecraft.world.level.Level.OVERWORLD, GIUA.offset(-20, 0, -20), 0, 0), true);
		lam(() -> {
			DqBoss.LOG.info("[Thu] ===== vang");
			kiem("vang: cau hinh mac dinh cong don, han 300 giay", CauHinh.vangCongDon && CauHinh.datLaiSauGiay == 300, CauHinh.vangCongDon + " " + CauHinh.datLaiSauGiay);
			so[0] = CauHinh.datLaiSauGiay;
			so[1] = CauHinh.bienMatSauGiay;
			so[2] = CauHinh.hoiMauSauGiay;
			congDon[0] = CauHinh.vangCongDon;
			CauHinh.datLaiSauGiay = 30; // thay cho ngồi đợi 5 phút
			CauHinh.hoiMauSauGiay = 10;
			CauHinh.vangCongDon = true;
			nenBe(true);
			BeBoss.goCot(w, san(), ten);
			CongTac.dat("boss15", true);
			CongTac.dat("boss15.vang", true);
		});
		tranVang();
		lam(() -> {
			kiem("vang: tim duoc be cach mep san 24-40 khoi", t.be != null && trongBe(t.be), t.be);
			if (BeBoss.CO_COT) kiem("vang: cot moc mot lan, mang ten boss", BeBoss.tenCot(w, san(), ten).size() == 1 && BeBoss.tenCot(w, san(), ten).getFirst().startsWith(ten), BeBoss.tenCot(w, san(), ten));
			else kiem("vang: bo qua cot, may thu vang waystones", true, "");
			kiem("vang: nguoi ngoai tran khong doi cho hoi sinh", DqBoss.hoiSinh(b, net.minecraft.world.level.portal.TeleportTransition.DO_NOTHING) == null, "");

			// người vào trận chết: đi đúng đường PlayerList.respawn của người chết thật
			Nguoi r = new Nguoi(w, "ThuHoiSinh");
			vao(r, new Vec3(-6, 0, 0));
			t.vaoTran.put(r.getUUID(), w.getServer().getTickCount());
			r.setRespawnPosition(giuong, false);
			r.setHealth(0);
			ServerPlayer moi = w.getServer().getPlayerList().respawn(r, false, Entity.RemovalReason.KILLED);
			ra(r);
			kiem("vang: hoi sinh o be canh san, khong o diem hoi sinh that", trongBe(moi.position()) && moi.position().distanceTo(t.be) < 2, moi.position());
			kiem("vang: diem hoi sinh that khong doi", giuong.equals(moi.getRespawnConfig()) && giuong.equals(r.getRespawnConfig()), moi.getRespawnConfig());
			kiem("vang: vua hoi sinh thi duoc che", t.suc.dangChe(moi), "");
			w.getServer().getPlayerList().remove(moi);

			// đòn của boss trong và sau 3 giây, trên người giả ăn đòn được
			DqBoss.hoiSinh(a, net.minecraft.world.level.portal.TeleportTransition.DO_NOTHING);
			a.quen();
			a.hurtServer(w, w.damageSources().mobAttack(t.boss), 5);
			kiem("vang: trong 3 giay quai cua tran khong lam dau duoc", a.trung == 0, a.trung);
		});
		cho(65);
		lam(() -> {
			a.quen();
			a.hurtServer(w, w.damageSources().mobAttack(t.boss), 5);
			kiem("vang: qua 3 giay thi an don lai", a.trung == 1, a.trung);
			danh(a, t.boss, 60);
			t.gd = 2;
			t.goi(EntityTypes.ZOMBIE, "ThuLinh", san().add(3, 0, 3), 20, 1, 100000, false, m -> m.setNoAi(true), null);
			mau[0] = t.boss.getHealth();
			kiem("vang: dung tran thu: boss bi thuong, co linh", !dayDu() && !t.linh.isEmpty(), mau[0] + ", linh " + t.linh.size());
			a.setPos(ngoaiSan()); // cả nhóm rời sân lần 1
		});
		cho(320);
		lam(() -> {
			kiem("vang: vang chua du han thi mau va giai doan giu nguyen", t.boss.getHealth() == mau[0] && t.gd == 2, t.boss.getHealth() + " / " + mau[0] + ", gd " + t.gd);
			a.setPos(san().add(6, 0, 0));
		});
		cho(30);
		lam(() -> {
			kiem("vang: ve trong han thi danh tiep", t.boss.getHealth() == mau[0] && t.gd == 2, t.boss.getHealth());
			a.tin.clear();
			t.cauVua = null;
			a.setPos(ngoaiSan()); // lần 2: hai lần cộng lại mới đủ 30 giây
		});
		cho(320);
		lam(() -> {
			kiem("vang: hai lan vang cong lai du han thi day mau, ve giai doan 1", dayDu() && t.gd == 1, t.boss.getHealth() + "/" + t.boss.getMaxHealth() + ", gd " + t.gd);
			kiem("vang: dat lai thi linh bien mat", t.linh.isEmpty(), t.linh.size());
			kiem("vang: dat lai noi mot cau khinh ke bo chay, nguoi da di xa van nghe", t.cauVua != null && LoiBoss.boChay("moc_tinh").contains(t.cauVua) && !a.tin.isEmpty(), a.chu());
			kiem("vang: dat lai thi hoi sinh tro ve nhu cu", DqBoss.hoiSinh(a, net.minecraft.world.level.portal.TeleportTransition.DO_NOTHING) == null, "");
			t.leVat.put(a.getUUID(), List.of(SoTran.ghiMon(new ItemStack(Items.PUMPKIN_PIE))));
			CauHinh.bienMatSauGiay = 5;
		});
		cho(140);
		lam(() -> {
			kiem("vang: dat lai roi van vang thi boss bo di va tra le vat", t.xong && SoTran.hoan.containsKey(a.getUUID()), "xong " + t.xong);
			SoTran.quen(a.getUUID());
			CauHinh.bienMatSauGiay = so[1];
			CauHinh.vangCongDon = false;
		});
		// tính từng lần rời
		tranVang();
		lam(() -> {
			if (BeBoss.CO_COT) kiem("vang: tran thu hai cung cho khong moc them cot", BeBoss.tenCot(w, san(), ten).size() == 1, BeBoss.tenCot(w, san(), ten));
			danh(a, t.boss, 60);
			mau[0] = t.boss.getHealth();
			a.setPos(ngoaiSan());
		});
		cho(320);
		lam(() -> a.setPos(san().add(6, 0, 0)));
		cho(30);
		lam(() -> a.setPos(ngoaiSan()));
		cho(320);
		lam(() -> kiem("vang: vangCongDon=false thi hai lan ngan khong cong lai", t.boss.getHealth() == mau[0] && !dayDu(), t.boss.getHealth() + " / " + mau[0]));
		cho(320);
		lam(() -> {
			kiem("vang: vangCongDon=false, mot lan du han thi dat lai", dayDu(), t.boss.getHealth() + "/" + t.boss.getMaxHealth());
			t.ketThuc();
			kiem("vang: het tran thi hoi sinh tro ve nhu cu", DqBoss.hoiSinh(a, net.minecraft.world.level.portal.TeleportTransition.DO_NOTHING) == null, "");
			CauHinh.vangCongDon = true;
		});
		// boss qua RaidApi không chịu luật này
		RaidApi.Boss[] raid = new RaidApi.Boss[1];
		lam(() -> {
			danSan();
			moiNguoi(a);
			raid[0] = RaidApi.goi("moc_tinh", w, san(), 1, 1, 1, "thu");
			t = SoTran.cua(raid[0].than().getUUID());
			t.thu = true;
			t.khongChem = true;
		});
		cho(30);
		lam(() -> {
			kiem("vang: boss raid khong ghi nguoi vao tran, khong be, khong doi hoi sinh", t.vaoTran.isEmpty() && t.be == null && DqBoss.hoiSinh(a, net.minecraft.world.level.portal.TeleportTransition.DO_NOTHING) == null, t.vaoTran.size() + " " + t.be);
			t.boss.setHealth(t.boss.getMaxHealth() / 2);
			a.setPos(ngoaiSan());
		});
		cho(260);
		lam(() -> {
			kiem("vang: boss raid van hoi mau sau hoiMauSauGiay", t.boss.getHealth() > t.boss.getMaxHealth() / 2, t.boss.getHealth());
			raid[0].tan();
			CongTac.dat("boss15.vang", false);
			BeBoss.goCot(w, san(), ten);
		});
		// công tắc tắt: như cũ
		tranVang();
		lam(() -> {
			kiem("vang tat: khong ghi nguoi, khong be, khong cot, khong doi hoi sinh", t.vaoTran.isEmpty() && t.be == null && BeBoss.tenCot(w, san(), ten).isEmpty() && DqBoss.hoiSinh(a, net.minecraft.world.level.portal.TeleportTransition.DO_NOTHING) == null, t.be);
			danh(a, t.boss, 60);
			mau[0] = t.boss.getHealth();
			a.setPos(ngoaiSan());
		});
		cho(260);
		lam(() -> {
			kiem("vang tat: hoi mau sau hoiMauSauGiay nhu cu", t.boss.getHealth() > mau[0], t.boss.getHealth() + " > " + mau[0]);
			t.ketThuc();
			SoTran.quen(a.getUUID());
			CauHinh.datLaiSauGiay = so[0];
			CauHinh.hoiMauSauGiay = so[2];
			CauHinh.vangCongDon = congDon[0];
			CongTac.dat("boss15", false);
			nenBe(false);
			danSan();
			moiNguoi(a);
		});
		cho(5);
	}

	// ---------- Khung boss 1.5 ----------
	/** Trận mới với a (và b nếu có) trong sân. */
	private void tranKhung() {
		lam(() -> {
			List.copyOf(SoTran.dang.values()).forEach(Tran::ketThuc);
			danSan();
			moiNguoi(a);
			goiMoi(LoaiBoss.MOC_TINH);
		});
		cho(12);
	}

	/** a đứng cách boss xa khối, boss tung chiêu x; đòn đầu phải trúng đúng sau muon tick báo. */
	private void doBao(String ten, Chieu x, double xa, int muon) {
		lam(() -> {
			a.quen();
			a.setPos(t.boss.position().add(xa, 0, 0));
			t.muc = a;
			t.raChieu(x);
		});
		cho(50);
		lam(() -> kiem(ten, t.tTrung - 1 == muon, "bao truoc " + (t.tTrung - 1) + " tick"));
		doi(ten + ": het chieu", 200, () -> t.ranh() && t.soBao() == 0);
	}

	/** Máu a mất khi ăn một đòn loại phép st sát thương gốc, lúc trần và lúc mặc giáp. */
	private double[] doPhep(double st) {
		var giap = a.getAttribute(Attributes.ARMOR);
		var ben = a.getAttribute(Attributes.ARMOR_TOUGHNESS);
		var toiDa = a.getAttribute(Attributes.MAX_HEALTH);
		double g = giap.getBaseValue(), n = ben.getBaseValue(), m = toiDa.getBaseValue();
		toiDa.setBaseValue(200); // để máu mất không bị chặn ở thanh máu
		giap.setBaseValue(0);
		ben.setBaseValue(0);
		a.quen();
		t.danh(a, st, true);
		double tran = a.tong;
		giap.setBaseValue(20);
		ben.setBaseValue(8);
		a.quen();
		t.danh(a, st, true);
		double mac = a.tong;
		giap.setBaseValue(g);
		ben.setBaseValue(n);
		toiDa.setBaseValue(m);
		a.setHealth(a.getMaxHealth());
		return new double[] {tran, mac};
	}

	private void khung() {
		boolean[] cu = new boolean[2];
		int[] so = new int[1];
		lam(() -> {
			DqBoss.LOG.info("[Thu] ===== khung");
			cu[0] = CongTac.bat("boss15");
			cu[1] = CongTac.bat("boss15.khung");
			CongTac.dat("boss15", true);
			CongTac.dat("boss15.khung", false);
			CauHinh.doc();
			StringBuilder nguong = new StringBuilder();
			StringBuilder san = new StringBuilder();
			for (LoaiBoss l : LoaiBoss.values()) {
				for (int g = 1; g <= l.soGd; g++) if (l.nguong(g) != 1 - (float) g / l.soGd) nguong.append(l.ma).append(' ').append(g).append(' ').append(l.nguong(g)).append("; ");
				if (CauHinh.cua(l).banKinhSan() != 48) san.append(l.ma).append(' ').append(CauHinh.cua(l).banKinhSan()).append("; ");
			}
			kiem("khung: mac dinh ca 12 boss dung nguong chia deu", nguong.isEmpty() && LoaiBoss.values().length == 12, nguong);
			kiem("khung: mac dinh ca 12 boss san ban kinh 48", san.isEmpty(), san);
			CauHinh.dat(LoaiBoss.BANG_VUONG, JsonParser.parseString("{\"nguongGiaiDoan\":[0.7,0.2]}").getAsJsonObject());
			kiem("khung: doc nguong rieng tu cau hinh", LoaiBoss.BANG_VUONG.nguong(1) == 0.7f && LoaiBoss.BANG_VUONG.nguong(2) == 0.2f && LoaiBoss.BANG_VUONG.nguong(3) == 0, LoaiBoss.BANG_VUONG.nguong(1) + " " + LoaiBoss.BANG_VUONG.nguong(2));
			CauHinh.dat(LoaiBoss.BANG_VUONG, JsonParser.parseString("{\"nguongGiaiDoan\":[0.3,0.5]}").getAsJsonObject());
			kiem("khung: nguong khong giam dan thi dung mac dinh", LoaiBoss.BANG_VUONG.nguong(1) == 1 - 1f / 3, LoaiBoss.BANG_VUONG.nguong(1));
			CauHinh.dat(LoaiBoss.MOC_TINH, JsonParser.parseString("{\"nguongGiaiDoan\":[0.8]}").getAsJsonObject());
		});

		// ngưỡng riêng: đổi giai đoạn đúng ở 80 %
		tranKhung();
		viec.add(i -> {
			if (t.gd > 1 || i > 100) return true;
			if (t.batTu == 0) danh(a, t.boss, 100000);
			return false;
		});
		lam(() -> {
			kiem("khung: nguong rieng 0.8 thi sang giai doan 2 o 80 %", t.gd == 2 && Math.abs(t.tyLeMau() - 0.8f) < 0.01, "gd " + t.gd + ", con " + f(100 * t.tyLeMau()) + " %");
			CauHinh.doc();
		});

		// vệt báo không chung trần với đồ trang trí
		tranKhung();
		lam(() -> {
			for (int i = 0; i < 120; i++) t.vat(Ve.khoi(w, "stone", san().add(0, 10, 0), 0.5), 400);
			kiem("khung: trang tri dung o tran cua no", t.soVat() == Tran.TRAN_TRANG_TRI && t.soBao() == 0, t.soVat() + " vat, " + t.soBao() + " bao");
			a.setPos(t.boss.position().add(5, 0, 0));
			t.muc = a;
			t.raChieu(LoaiBoss.MOC_TINH.chieu.getFirst());
		});
		cho(3);
		lam(() -> {
			kiem("khung: trang tri day, tran phap van ve du", t.soBao() == 4, t.soBao());
			t.cat();
			so[0] = t.soBao();
			t.raChieu(LoaiBoss.HEO_VUONG.chieu.getFirst());
		});
		cho(3);
		lam(() -> {
			kiem("khung: trang tri day, dai bao duong lao van ve", t.soBao() == so[0] + 1, so[0] + " -> " + t.soBao());
			t.cat();
		});
		doi("khung: vet cu het han", 200, () -> t.soBao() == 0);
		lam(() -> {
			a.setPos(t.boss.position().add(20, 0, 0));
			t.muc = a;
			t.raChieu(LoaiBoss.MOC_TINH.chieu.get(1));
		});
		cho(20);
		lam(() -> kiem("khung: trang tri day, dan van hien", t.soBao() == 5, t.soBao()));

		// báo trước tối thiểu: một đòn theo khuôn (Rễ Trói) và một đòn viết tay (Phong Ba Trảm)
		tranKhung();
		doBao("khung tat: Re Troi giu 22 tick", LoaiBoss.MOC_TINH.chieu.getFirst(), 5, 22);
		doBao("khung tat: Phong Ba Tram giu 20 tick", LoaiBoss.TUONG_QUAN.chieu.get(2), 3, 20);
		lam(() -> CongTac.dat("boss15.khung", true));
		doBao("khung bat: Re Troi bao du 24 tick", LoaiBoss.MOC_TINH.chieu.getFirst(), 5, 24);
		doBao("khung bat: Phong Ba Tram bao du 24 tick", LoaiBoss.TUONG_QUAN.chieu.get(2), 3, 24);

		// đòn mạnh loại phép
		lam(() -> {
			CongTac.dat("boss15.khung", false);
			double[] x = doPhep(18);
			kiem("khung tat: don phep manh van xuyen giap", x[0] > 1 && Math.abs(x[0] - x[1]) < 0.01, "tran " + f(x[0]) + ", giap " + f(x[1]));
			CongTac.dat("boss15.khung", true);
			x = doPhep(18);
			kiem("khung bat: don phep tu 18 bi giap giam", x[1] > 0 && x[1] < x[0] * 0.9, "tran " + f(x[0]) + ", giap " + f(x[1]));
			x = doPhep(17);
			kiem("khung bat: don phep duoi 18 van xuyen giap", x[0] > 1 && Math.abs(x[0] - x[1]) < 0.01, "tran " + f(x[0]) + ", giap " + f(x[1]));
		});

		// bán kính sân riêng
		for (int r : new int[] {48, 24, 96}) {
			lam(() -> {
				List.copyOf(SoTran.dang.values()).forEach(Tran::ketThuc);
				danSan();
				moiNguoi(a, b);
				b.setPos(san().add(30, 0, 0));
				CauHinh.dat(LoaiBoss.MOC_TINH, JsonParser.parseString("{\"banKinhSan\":" + r + "}").getAsJsonObject());
				goiMoi(LoaiBoss.MOC_TINH);
				kiem("khung: san " + r + ", dem nguoi luc goi", t.nguoi == (r < 30 ? 1 : 2), t.nguoi + " nguoi");
			});
			cho(12);
			lam(() -> {
				kiem("khung: san " + r + ", nguoi o gan van trong san", t.trongSan(a), t.boss.position());
				b.setPos(san().add(55, 0, 0));
				kiem("khung: san " + r + ", nguoi cach 55", t.trongSan(b) == r >= 48, t.trongSan(b));
				b.setPos(san().add(100, 0, 0));
				kiem("khung: san " + r + ", nguoi cach 100", t.trongSan(b) == (r == 96), t.trongSan(b));
				t.boss.teleportTo(san().x + 35, san().y, san().z);
			});
			cho(12);
			lam(() -> kiem("khung: san " + r + ", boss ra cach 35 thi " + (r < 30 ? "bi keo ve" : "de yen"), t.boss.position().distanceTo(t.nha) < 15 == r < 30, f(t.boss.position().distanceTo(t.nha))));
		}

		lam(() -> {
			t.ketThuc();
			CauHinh.doc();
			CongTac.dat("boss15.khung", cu[1]);
			CongTac.dat("boss15", cu[0]);
			danSan();
			moiNguoi(a);
		});
		cho(5);
	}

	// ---------- Sao chép đồ huyền thoại ----------
	private void saoChep() {
		lam(() -> {
			DqBoss.LOG.info("[Thu] ===== saochep");
			var vien = BuiltInRegistries.ITEM.getOptional(Identifier.fromNamespaceAndPath("mcendgame", "imitation_crystal"));
			if (vien.isEmpty()) {
				kiem("saochep: may thu co mod MCEndgame", false, "khong co mcendgame:imitation_crystal");
				return;
			}
			ItemStack co = PhanThuong.huyenThoai(LoaiBoss.MOC_TINH, w.registryAccess());
			ItemStack khong = co.copy();
			khong.remove(DataComponents.CUSTOM_DATA);
			for (boolean dau : new boolean[] {true, false}) {
				Nguoi n = new Nguoi(w, "ThuSaoChep");
				n.setPos(san());
				ItemStack mon = (dau ? co : khong).copy();
				Class<?> lop = Class.forName("de.fuballer.mcendgame.main.component.block.blocks.crystalforge.CrystalForgeScreenHandler");
				var lo = (net.minecraft.world.inventory.AbstractContainerMenu) lop.getConstructor(int.class, net.minecraft.world.entity.player.Inventory.class).newInstance(1, n.getInventory());
				lo.getSlot(0).set(mon.copy());
				lo.getSlot(1).set(new ItemStack(vien.get()));
				lop.getMethod("forge").invoke(lo);
				ItemStack goc = lo.getSlot(0).getItem();
				int pha = lo.getSlot(1).getItem().getCount();
				ItemStack ban = lo.getSlot(2).getItem();
				String thay = "goc " + goc + ", pha le " + pha + ", ban sao " + ban + ", " + n.chu();
				if (dau) kiem("saochep: mon co dau dq_boss bi tu choi, con mon goc va pha le", ItemStack.matches(goc, mon) && pha == 1 && ban.isEmpty() && n.chu().contains("không thể sao chép"), thay);
				else kiem("saochep doi chung: mon khong dau van sao chep duoc", ItemStack.matches(goc, mon) && pha == 0 && ItemStack.matches(ban, mon), thay);
			}
		});
		cho(3);
	}

	// ---------- Sập giữa chừng ----------
	/** Đúng những gì còn lại nếu game sập lúc này: tệp trên đĩa (đọc thẳng, không đụng bộ nhớ). */
	private JsonObject dia() throws Exception {
		return JsonParser.parseString(Files.readString(SoTran.tamThu().resolveSibling("dqboss.json"))).getAsJsonObject();
	}

	/** Nạp lại sổ từ đĩa như sau khi sập (bộ nhớ mất, túi phải tự đặt về lúc game ghi lần cuối). */
	private static void sapGia() {
		Path goc = SoTran.doiSo(SoTran.tamThu());
		SoTran.doiSo(goc);
	}

	private static int muc(JsonObject o, String ten, Nguoi n) {
		var x = o.getAsJsonObject(ten).get(n.getUUID().toString());
		return x == null ? 0 : x.getAsJsonArray().size();
	}

	private static int leVatDia(JsonObject o, Nguoi n) {
		int so = 0;
		for (var x : o.getAsJsonArray("tran")) so += muc(x.getAsJsonObject(), "leVat", n);
		return so;
	}

	private void sapTui() {
		lam(() -> Files.deleteIfExists(SoTran.tamThu()));
		// lễ vật: vừa trừ khỏi túi mà túi chưa được ghi
		sapBan();
		goiBan();
		lam(() -> {
			JsonObject o = dia();
			kiem("sap: vua goi xong, tui chua ghi: tep chua co le vat", t.leVat.size() == 2 && leVatDia(o, a) == 0 && leVatDia(o, b) == 0, o);
			t.boss.discard();
		});
		cho(2);
		lam(() -> {
			JsonObject o = dia();
			kiem("sap: boss tan truoc khi ghi tui: tep khong no le vat", SoTran.hoan.size() == 2 && muc(o, "hoan", a) == 0 && muc(o, "hoan", b) == 0, o);
			SoTran.chot(a.getUUID()); // túi của a được ghi (lúc này lễ vật chưa trả lại)
			o = dia();
			kiem("sap: ghi tui ai thi so cua nguoi do moi vao tep", muc(o, "hoan", a) > 0 && muc(o, "hoan", b) == 0, o);
			PhanThuong.traHoan(a);
			SoTran.luu(); // sổ còn được ghi vì việc khác (trận khác, người khác) trước khi túi được ghi
			o = dia();
			kiem("sap: vua tra le vat, tui chua ghi: tep van ghi la con no", aDu() && !SoTran.hoan.containsKey(a.getUUID()) && muc(o, "hoan", a) > 0, o);
			a.getInventory().clearContent(); // sập: túi về lần ghi trước
			sapGia();
			PhanThuong.traHoan(a);
			PhanThuong.traHoan(b);
			kiem("sap: bat lai thi a nhan du mot lan, b khong duoc them gi", aDu() && dem(b, Items.IRON_INGOT) == 7 && SoTran.hoan.isEmpty(), tui());
			SoTran.chotHet();
			kiem("sap: tui ghi roi thi tep het no", muc(dia(), "hoan", a) == 0, "");
			w.setBlock(ban(), Blocks.AIR.defaultBlockState(), 2);
			for (Nguoi n : List.of(b, c, d)) ra(n);
		});
		// phần thưởng và lượt chọn sách
		lam(() -> moiNguoi(a));
		giet(LoaiBoss.MOC_TINH, () -> List.of(a));
		lam(() -> {
			JsonObject o = dia();
			kiem("sap: vua nhan qua, tui chua ghi: tep van ghi no qua, chua co luot chon", luot(a) == 1 && muc(o, "no", a) == 1 && muc(o, "chon", a) == 0, o);
			a.getInventory().clearContent();
			a.totalExperience = 0;
			sapGia();
			PhanThuong.traNo(a);
			kiem("sap: bat lai thi nhan qua dung mot lan", luot(a) == 1 && dem(a, Items.NETHERITE_AXE) == 1 && a.totalExperience == 800, luot(a) + " luot, riu " + dem(a, Items.NETHERITE_AXE) + ", xp " + a.totalExperience);
			SoTran.chot(a.getUUID());
			var c0 = SoTran.chonCua(a.getUUID()).getFirst();
			String ba = c0.sach().toString();
			LenhChoi.chay(a, "dq sach");
			LenhChoi.chay(a, "dq bam sach c" + c0.id() + ".0");
			kiem("sap: bam lay sach thi bo nho mat luot ngay", dem(a, Items.ENCHANTED_BOOK) == 1 && luot(a) == 0, luot(a));
			SoTran.luu(); // sổ còn được ghi vì việc khác (trận khác, người khác) trước khi túi được ghi
			a.getInventory().clearContent();
			sapGia();
			kiem("sap: tui chua ghi: bat lai van con dung ba cuon do", luot(a) == 1 && SoTran.chonCua(a.getUUID()).getFirst().sach().toString().equals(ba) && !SoTran.no.containsKey(a.getUUID()), luot(a));
			LenhChoi.chay(a, "dq sach");
			LenhChoi.chay(a, "dq bam sach c" + SoTran.chonCua(a.getUUID()).getFirst().id() + ".0");
			SoTran.chot(a.getUUID());
			sapGia();
			kiem("sap: tui ghi roi thi luot khong quay lai", luot(a) == 0 && !SoTran.no.containsKey(a.getUUID()), luot(a));
		});
		lam(() -> Files.deleteIfExists(SoTran.tamThu()));
		cho(3);
	}

	// ---------- kill -9 thật: cần người chơi "An" đang online, xem hướng dẫn ở sap() ----------
	private static final String TEN_SAP = "An";

	private static int dem(ServerPlayer p, net.minecraft.world.item.Item i) {
		int n = 0;
		for (int k = 0; k < p.getInventory().getContainerSize(); k++) if (p.getInventory().getItem(k).is(i) && !laCuongHoa(p.getInventory().getItem(k))) n += p.getInventory().getItem(k).getCount();
		return n;
	}

	private static String tuiSap(ServerPlayer p) {
		return dem(p, Items.PUMPKIN_PIE) + " banh, " + dem(p, Items.JACK_O_LANTERN) + " den, " + dem(p, Items.IRON_INGOT) + " sat, " + dem(p, Items.NETHERITE_AXE) + " riu, "
			+ dem(p, Items.ENCHANTED_BOOK) + " sach phep, " + dem(p, Items.WRITTEN_BOOK) + " so tay, " + p.totalExperience + " xp, " + SoTran.chonCua(p.getUUID()).size() + " luot";
	}

	private void luuThat() {
		w.getServer().saveEverything(true, true, false); // như /save-all flush
	}

	private static void veKhong(ServerPlayer p) {
		p.getInventory().clearContent();
		p.setExperienceLevels(0);
		p.setExperiencePoints(0);
		p.totalExperience = 0;
	}

	/**
	 * Thứ tự: sap1, kill -9; sap2, kill -9; sap3, cho An thoát (player An kill), kill -9; sap4, kill -9; sap5.
	 * Sau mỗi lần server tự bật lại thì cho An vào lại (player An spawn) rồi mới gọi bước kế.
	 */
	private void sap(int buoc) {
		ServerPlayer p = w.getServer().getPlayerList().getPlayerByName(TEN_SAP);
		if (p == null) {
			kiem("sap: co nguoi choi " + TEN_SAP, false, "khong online");
			return;
		}
		UUID u = p.getUUID();
		Path nho = w.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("quantri/dqboss-sap.txt");
		BlockPos o = ban();
		switch (buoc) {
			case 1 -> {
				lam(this::dungSan);
				cho(40);
				lam(() -> {
					ra(a);
					lenhMc("gamemode survival " + TEN_SAP); // chế độ sáng tạo không bị trừ lễ vật
					lenhMc("effect give " + TEN_SAP + " minecraft:resistance infinite 4 true");
					w.setBlock(o, Blocks.CRYING_OBSIDIAN.defaultBlockState(), 2);
					p.teleportTo(o.getX() - 1.5, o.getY(), o.getZ() + 0.5);
					List.copyOf(SoTran.dang.values()).forEach(Tran::ketThuc);
					SoTran.quen(u);
					veKhong(p);
					p.getInventory().setSelectedSlot(0);
					p.getInventory().setItem(0, new ItemStack(Items.PUMPKIN_PIE, 1));
					p.getInventory().setItem(1, new ItemStack(Items.IRON_INGOT, 8));
					p.getInventory().setItem(2, new ItemStack(Items.JACK_O_LANTERN, 1));
					SoTran.phatSach.add(u);
				});
				cho(20);
				lam(() -> {
					luuThat();
					p.setShiftKeyDown(true);
					NghiThuc.chamKhoi(p, w, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(o), Direction.UP, o, false));
					NghiThuc.chamKhoi(p, w, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(o), Direction.UP, o, false));
				});
				cho(105);
				lam(() -> {
					t = SoTran.dang.values().stream().filter(x -> x.leVat.containsKey(u)).findFirst().orElse(null);
					if (t != null) {
						t.thu = true;
						t.khongChem = true;
					}
					kiem("sap1: nghi thuc da tru le vat", t != null && dem(p, Items.PUMPKIN_PIE) == 0 && dem(p, Items.IRON_INGOT) == 0, tuiSap(p));
				});
			}
			case 2 -> {
				lam(() -> {
					kiem("sap2: sap sau nghi thuc: tui con nguyen le vat", dem(p, Items.PUMPKIN_PIE) == 1 && dem(p, Items.IRON_INGOT) == 8 && dem(p, Items.JACK_O_LANTERN) == 1, tuiSap(p));
					List.copyOf(SoTran.dang.values()).forEach(Tran::ketThuc);
					Path goc = SoTran.doiSo(SoTran.tamThu());
					JsonObject so = JsonParser.parseString(Files.readString(goc)).getAsJsonObject();
					for (var x : so.getAsJsonArray("tran")) x.getAsJsonObject().addProperty("luc", System.currentTimeMillis() - 16 * 60_000L); // thay cho ngồi đợi 15 phút
					Files.writeString(goc, so.toString());
					SoTran.doiSo(goc);
					SoTran.hetHan();
					PhanThuong.traHoan(p);
					kiem("sap2: qua han 15 phut cung khong hoan them phan nao", SoTran.hoan.isEmpty() && SoTran.soCho() == 0 && dem(p, Items.PUMPKIN_PIE) == 1 && dem(p, Items.IRON_INGOT) == 8 && dem(p, Items.JACK_O_LANTERN) == 1, tuiSap(p));
					// chiều ngược: nhận quà, ghi túi, rồi lấy sách mà chưa kịp ghi
					SoTran.quen(u);
					SoTran.phatSach.add(u);
					veKhong(p);
					PhanThuong.trao(LoaiBoss.MOC_TINH, w, p.position(), Set.of(u), Set.of(u), false);
				});
				cho(5);
				lam(() -> {
					luuThat();
					var c0 = SoTran.chonCua(u).getFirst();
					Files.writeString(nho, p.totalExperience + "\n" + c0.sach()); // đúng những gì vừa được ghi (thành tích của game cũng cộng xp)
					LenhChoi.chay(p, "dq sach");
					LenhChoi.chay(p, "dq bam sach c" + c0.id() + ".0");
					SoTran.luu(); // sổ còn được ghi vì việc khác (trận khác, người khác) trước khi túi được ghi
					kiem("sap2: da bam lay sach", dem(p, Items.ENCHANTED_BOOK) == 1 && SoTran.chonCua(u).isEmpty(), tuiSap(p));
				});
			}
			case 3 -> lam(() -> {
				var ds = SoTran.chonCua(u);
				String[] da = Files.readString(nho).split("\n", 2);
				kiem("sap3: sap sau khi bam Lay: chua co sach trong tui thi luot van con, dung ba cuon cu", dem(p, Items.ENCHANTED_BOOK) == 0 && dem(p, Items.NETHERITE_AXE) == 1 && p.totalExperience == Integer.parseInt(da[0]) && ds.size() == 1 && ds.getFirst().sach().toString().equals(da[1]), tuiSap(p) + ", da ghi " + da[0] + " xp");
				LenhChoi.chay(p, "dq sach");
				LenhChoi.chay(p, "dq bam sach c" + ds.getFirst().id() + ".0");
				kiem("sap3: lay lai duoc", dem(p, Items.ENCHANTED_BOOK) == 1 && SoTran.chonCua(u).isEmpty(), tuiSap(p));
			});
			case 4 -> {
				lam(() -> {
					kiem("sap4: thoat game roi moi sap: sach o lai, luot khong quay lai", dem(p, Items.ENCHANTED_BOOK) == 1 && SoTran.chonCua(u).isEmpty() && !SoTran.no.containsKey(u) && dem(p, Items.NETHERITE_AXE) == 1, tuiSap(p));
					// quà đưa thẳng lúc boss chết và sổ tay, chưa lần ghi túi nào
					SoTran.quen(u);
					SoTran.phatSach.remove(u);
					veKhong(p);
					SoTran.luu();
				});
				cho(5);
				lam(() -> {
					luuThat();
					SachBoss.phatLanDau(p);
					PhanThuong.trao(LoaiBoss.MOC_TINH, w, p.position(), Set.of(u), Set.of(u), false);
					kiem("sap4: qua va so tay vao tui ngay", dem(p, Items.NETHERITE_AXE) == 1 && dem(p, Items.WRITTEN_BOOK) == 1 && SoTran.chonCua(u).size() == 1, tuiSap(p));
				});
			}
			default -> lam(() -> {
				kiem("sap5: sap ngay sau khi boss chet: vao lai nhan du, khong nhan doi", dem(p, Items.NETHERITE_AXE) == 1 && dem(p, Items.WRITTEN_BOOK) == 1 && p.totalExperience == 800 && SoTran.chonCua(u).size() == 1 && !SoTran.no.containsKey(u), tuiSap(p));
				SoTran.quen(u);
				veKhong(p);
				Files.deleteIfExists(nho);
				w.setBlock(o, Blocks.AIR.defaultBlockState(), 2);
				donSanChung();
				SoTran.luu();
			});
		}
		lam(() -> DqBoss.LOG.info("[Thu] TONG sap{}: {} dat, {} hong", buoc, dat, hong));
	}

	/** Sổ bản v0.13 (chưa có muc, sach, coMat, leVat...) và trận chờ quá hạn. */
	private void soCu() {
		lam(() -> {
			moiNguoi(a);
			String A = a.getUUID().toString();
			String B = b.getUUID().toString();
			Path tam = SoTran.tamThu();
			Files.writeString(tam, "{\"lanTuNhien\":1700000000000,\"tran\":[{\"id\":\"00000000-0000-0000-0000-000000000001\",\"ma\":\"tuong_quan\",\"gd\":2,\"nguoi\":2,\"luc\":" + System.currentTimeMillis()
				+ ",\"gop\":{\"" + A + "\":50.0},\"nha\":[0.0,100.0,0.0]}],\"no\":{\"" + A + "\":[{\"ma\":\"moc_tinh\",\"dau\":true}]},\"daHa\":{\"moc_tinh\":[\"" + A + "\",\"" + B + "\"],\"hu_khong\":[\"" + B + "\"]},\"phatSach\":[\"" + A + "\"]}");
			Path goc = SoTran.doiSo(tam);
			var no = SoTran.no.get(a.getUUID());
			kiem("g10 doc so cu: con no, daHa, phatSach, tran cho", no != null && no.size() == 1 && no.getFirst().muc() == null && no.getFirst().dau() && SoTran.daHa(LoaiBoss.MOC_TINH, a.getUUID()) && SoTran.daHa(LoaiBoss.MOC_TINH, b.getUUID())
				&& SoTran.daHa(LoaiBoss.HU_KHONG, b.getUUID()) && SoTran.phatSach.contains(a.getUUID()) && SoTran.soCho() == 1 && SoTran.chon.isEmpty() && SoTran.hoan.isEmpty(), "no " + no + ", cho " + SoTran.soCho());
			SoTran.luu();
			SoTran.doiSo(goc);
			SoTran.doiSo(tam);
			kiem("g10 so cu ghi lai roi doc lai khong mat gi", SoTran.no.containsKey(a.getUUID()) && SoTran.daHaBoi(LoaiBoss.MOC_TINH).size() == 2 && SoTran.phatSach.contains(a.getUUID()) && SoTran.soCho() == 1, Files.readString(tam));
			PhanThuong.traNo(a);
			kiem("g10 no cu tra theo kieu cu: huyen thoai, sach vao tui, du kinh nghiem", dem(a, Items.NETHERITE_AXE) == 1 && dem(a, Items.ENCHANTED_BOOK) == 1 && a.totalExperience == 800 && SoTran.chon.isEmpty() && SoTran.no.isEmpty(), a.chu());

			// trận chờ quá 15 phút: lễ vật về chủ, đúng một lần
			Files.writeString(tam, "{\"lanTuNhien\":1,\"tran\":[{\"id\":\"00000000-0000-0000-0000-000000000002\",\"ma\":\"tuong_quan\",\"gd\":1,\"nguoi\":1,\"luc\":" + (System.currentTimeMillis() - 16 * 60_000L)
				+ ",\"gop\":{},\"nha\":[0.0,100.0,0.0],\"leVat\":{\"" + A + "\":[" + SoTran.ghiMon(new ItemStack(Items.PUMPKIN_PIE)) + "]}}],\"no\":{},\"daHa\":{}}");
			SoTran.doiSo(tam);
			a.getInventory().clearContent();
			boolean lan1 = SoTran.hetHan();
			SoTran.luu();
			SoTran.doiSo(goc);
			SoTran.doiSo(tam);
			boolean lan2 = SoTran.hetHan();
			PhanThuong.traHoan(a);
			kiem("g10 tran cho qua han: le vat ve dung mot lan", lan1 && !lan2 && SoTran.soCho() == 0 && dem(a, Items.PUMPKIN_PIE) == 1 && SoTran.hoan.isEmpty(), lan1 + " " + lan2 + " " + dem(a, Items.PUMPKIN_PIE));
			SoTran.doiSo(goc);
			Files.deleteIfExists(tam);
			for (Nguoi n : List.of(a, b, c, d, e)) {
				TreoMay.ep(n.getUUID(), null);
				SoTran.quen(n.getUUID());
			}
		});
	}

	// ---------- Tắt server giữa trận: chạy tat1, khởi động lại, chạy tat2 ----------
	private static final UUID NGUOI_TAT = new UUID(10, 10);

	private void tat1() {
		lam(this::dungSan);
		cho(40);
		lam(() -> goiMoi(LoaiBoss.TUONG_QUAN));
		cho(12);
		lam(() -> {
			t.leVat.put(NGUOI_TAT, List.of(SoTran.ghiMon(new ItemStack(Items.IRON_INGOT, 8)), SoTran.ghiMon(new ItemStack(Items.PUMPKIN_PIE))));
			t.coMat.put(NGUOI_TAT, 77);
			t.gop.put(NGUOI_TAT, 40f);
			ra(a);
			SoTran.luu();
			DqBoss.LOG.info("[Thu] TONG tat1: da goi {} co le vat, hay tat server", t.loai.ma);
		});
	}

	private void tat2() {
		lam(() -> napSan(true)); // ngoài đời là lúc có người tới gần: chunk của boss được nạp lại
		cho(200);
		lam(() -> {
			t = SoTran.dang.values().stream().filter(x -> x.leVat.containsKey(NGUOI_TAT)).findFirst().orElse(null);
			kiem("g10 khoi dong lai: noi lai tran, con le vat va so giay co mat", t != null && t.leVat.get(NGUOI_TAT).size() == 2 && t.coMat.getOrDefault(NGUOI_TAT, 0) >= 77 && SoTran.hoan.isEmpty() && SoTran.dang.size() == 1,
				t == null ? "khong thay, cho " + SoTran.soCho() : t.leVat + " " + t.coMat);
			t.boss.discard();
		});
		cho(2);
		lam(() -> {
			Path goc = SoTran.doiSo(SoTran.tamThu());
			SoTran.doiSo(goc);
			List<JsonElement> ds = SoTran.hoan.getOrDefault(NGUOI_TAT, List.of());
			kiem("g10 boss tan sau khoi dong lai: le vat vao so, dung mot lan", ds.size() == 2 && SoTran.dang.isEmpty() && SoTran.soCho() == 0, ds);
			SoTran.quen(NGUOI_TAT);
			SoTran.luu();
		});
		ketBai();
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
