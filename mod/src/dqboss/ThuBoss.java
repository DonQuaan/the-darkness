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
import dqchung.ThoiQuen;
import dqchung.TreoMay;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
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
import net.minecraft.util.RandomSource;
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
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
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

		/** Giơ khiên tay trái, coi như đã giơ được tick tick (người giả không tự tick). */
		void gio(int tick) {
			setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
			startUsingItem(InteractionHand.OFF_HAND);
			useItemRemaining = getUseItem().getUseDuration(this) - tick;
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
					noiLoi(e);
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
		lam(() -> {
			// mỗi lệnh thử là một phiên mới với người giả mới: lễ vật chờ hoàn của người giả phiên trước không còn chủ, để lại sẽ làm lệch các câu đếm sổ
			SoTran.hoan.clear();
			SoTran.luu();
			dungSan();
		});
		cho(40);
		lam(() -> kiem("san da nap", w.areEntitiesLoaded(new net.minecraft.world.level.ChunkPos(GIUA.getX() >> 4, GIUA.getZ() >> 4).pack()), "khoi doi so voi luc dau: " + soKhoi()));
		boolean co = false;
		for (LoaiBoss l : LoaiBoss.values()) if (phan.isEmpty() || phan.equals(l.ma)) {
			mot(l);
			if (l == LoaiBoss.MOC_TINH) soan("moc", this::moc15);
			if (l == LoaiBoss.LOI_DIEU) soan("dieu", this::dieu15);
			if (l == LoaiBoss.THO_MO) soan("tho", this::tho15);
			if (l == LoaiBoss.PHARAOH) {
				soan("phr", this::phr15);
				soan("phr", this::phrMien);
			}
			if (l == LoaiBoss.HAI_VUONG) soan("hai", this::hai15);
			if (l == LoaiBoss.TUONG_QUAN) soan("tuong", this::tuong15);
			if (l == LoaiBoss.THACH_VE) soan("thach", this::thach15);
			if (l == LoaiBoss.HEO_VUONG) soan("heo", this::heo15);
			if (l == LoaiBoss.BANG_VUONG) soan("bang15", this::bang15);
			if (l == LoaiBoss.NUOT_SANG) soan("nuot", this::nuot15);
			if (l == LoaiBoss.HU_KHONG) soan("hu15", this::hu15);
			if (l == LoaiBoss.DIEM_VUONG) soan("diem15", this::diem15);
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
		if (phan.isEmpty() || phan.equals("choang")) soan("choang", this::choang15);
		if (phan.isEmpty() || phan.equals("ngaunhien")) soan("ngaunhien", this::ngauNhien15);
		if (phan.isEmpty() || phan.equals("pha")) soan("pha", this::pha15);
		if (phan.isEmpty() || phan.equals("pha")) soan("pha", this::phaKhungLuat);
		if (phan.isEmpty() || phan.equals("pha")) soan("pha", this::ketGiuaTick);
		if (phan.isEmpty() || phan.equals("gia")) soan("gia", this::gia15);
		if (phan.isEmpty() || phan.equals("chem")) soan("chem", this::chem15);
		if (phan.isEmpty() || phan.equals("doan")) soan("doan", this::doan15);
		if (phan.isEmpty() || phan.equals("doan")) soan("doan", this::doanMot15);
		if (phan.isEmpty() || phan.equals("khung")) soan("trung", this::trungThat);
		if (phan.isEmpty() || phan.equals("saochep")) saoChep();
		if (phan.isEmpty() || phan.equals("thoiquen")) soan("thoiquen", this::thoiQuen15);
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
		else if (!co && !phan.equals("loi") && !phan.equals("loi15") && !phan.equals("linh") &&!phan.equals("giap") && !phan.equals("phu") && !phan.equals("sach") && !phan.equals("g10") && !phan.equals("khongqua") && !phan.equals("vang") && !phan.equals("khung") && !phan.equals("saochep") && !phan.equals("guc") && !phan.equals("lidon") && !phan.equals("thong") && !phan.equals("choang") && !phan.equals("ngaunhien") && !phan.equals("thoiquen") && !phan.equals("pha") && !phan.equals("gia") && !phan.equals("chem") && !phan.equals("doan")) lam(() -> kiem("ten phan", false, phan));
		ketBai();
	}

	/** Một dòng INFO để bộ lọc log còn giữ được chỗ ném. */
	private static void noiLoi(Throwable e) {
		String tai = java.util.Arrays.stream(e.getStackTrace()).filter(x -> x.getClassName().startsWith("dqboss.") || x.getClassName().startsWith("dqchung."))
				.findFirst().map(StackTraceElement::toString).orElse("?");
		DqBoss.LOG.info("[Thu] HONG nem loi: {}: {} tai {}", e.getClass().getSimpleName(), e.getMessage(), tai);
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
			for (String the : new String[] {"", "dqboss", "dqboss.moc_tinh", "dqraid", "dqraid.boss", "dq2raid", "dqquai.hang.tinhnhue", "dqquai.hang.hungthan", "dqquai.hang.khoe", "dqmay.sach"}) {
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

	/** Cắt chiêu giữa lúc báo thì trận pháp, dải báo của khuôn dùng chung phải đi theo ngay. */
	private void catVet() {
		var hat = net.minecraft.core.particles.ParticleTypes.CLOUD;
		Map<String, java.util.function.Function<Tran, Chieu.Dien>> khuon = new java.util.LinkedHashMap<>();
		khuon.put("hut", x -> Mau.hut(x, () -> x.boss.position(), 8, 24, 40, 0.1, 3, 0xFFFFFF, hat, c -> {}, p -> {}));
		khuon.put("tia thang", x -> Mau.tiaThang(x, () -> List.<Vec3[]>of(new Vec3[] {x.boss.position(), new Vec3(1, 0, 0)}), 10, 1, 24, 0xFFFFFF, hat, () -> {}, p -> {}));
		khuon.put("an toan", x -> Mau.anToan(x, 2, 2.4, 40, 20, 10, 0xFFFFFF, "Thử", hat, null, p -> {}, p -> {}));
		khuon.put("vong no", x -> Mau.vongNo(x, List.of(x.boss.position()), 2, 24, 0xFFFFFF, c -> {}, p -> {}));
		khuon.forEach((ten, f) -> {
			lam(() -> {
				t.cat();
				t.muc = a;
				t.raChieu(Chieu.dung("Thử cắt", 1, f));
			});
			cho(3);
			lam(() -> {
				int truoc = t.soBao();
				t.cat();
				kiem("khung: cat chieu " + ten + " thi vet bao di theo", truoc > 0 && t.soBao() == 0, truoc + " -> " + t.soBao());
			});
		});
	}

	/** Bắn, ném vào vật đánh được của trận: tên mất và tính một nhát, đinh ba tính một nhát mà vẫn còn, ngọc ender bay qua như không. */
	private void vatCham() {
		record Loai(String ten, net.minecraft.world.entity.EntityType<? extends net.minecraft.world.entity.projectile.Projectile> loai, int nhat, boolean con) {}
		for (Loai l : List.of(new Loai("ten", EntityTypes.ARROW, 1, false), new Loai("dinh ba", EntityTypes.TRIDENT, 1, true), new Loai("ngoc ender", EntityTypes.ENDER_PEARL, 0, true))) {
			int[] nhat = {0};
			Entity[] vat = new Entity[2];
			lam(() -> {
				Vec3 o = san().add(0, 8, 6);
				vat[0] = VatCham.dat(t, o, 3, 3, 60, (p, luc, bam) -> nhat[0]++);
				var x = l.loai.create(w, EntitySpawnReason.COMMAND);
				x.setOwner(a);
				x.setNoGravity(true);
				x.setPos(o.add(0, 1.5, 0));
				x.setDeltaMovement(0.02, 0, 0);
				w.addFreshEntity(x);
				vat[1] = x;
			});
			cho(6);
			lam(() -> {
				kiem("khung: " + l.ten + " vao vat danh duoc", nhat[0] == l.nhat && vat[1].isRemoved() == !l.con, nhat[0] + " nhat, mat " + vat[1].isRemoved());
				vat[1].discard();
				t.boVat(vat[0]);
			});
		}
	}

	/** Thẻ thử cho các đường bắt, nhốt: rỗng và "khoe" là con thường (đối chứng: bắt được), còn lại phải chừa. */
	private static final String[] THE_THU = {"", "dqboss", "dqboss.moc_tinh", "dqraid", "dqraid.boss", "dq2raid", "dqquai.hang.tinhnhue", "dqquai.hang.hungthan", "dqquai.hang.khoe", "dqmay.sach"};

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

	/** Một hốc 1x1x2 giữa khối đá và một bãi phẳng, dựng trong vùng chunk của nền bệ rồi dọn. */
	private void thuLoiDi() {
		BlockPos tam = GIUA.offset(CauHinh.banKinhSan + 32, 12, 0);
		for (BlockPos o : BlockPos.betweenClosed(tam.offset(-3, -2, -3), tam.offset(3, 3, 3))) w.setBlock(o, Blocks.STONE.defaultBlockState(), 2 | 16);
		w.setBlock(tam, Blocks.AIR.defaultBlockState(), 2 | 16);
		w.setBlock(tam.above(), Blocks.AIR.defaultBlockState(), 2 | 16);
		kiem("vang: hoc kin 1x1x2 dung duoc nhung bi tu choi lam be", BeBoss.anToan(w, tam) && !BeBoss.dungBe(w, tam), BeBoss.anToan(w, tam) + " " + BeBoss.dungBe(w, tam));
		for (BlockPos o : BlockPos.betweenClosed(tam.offset(-3, 0, -3), tam.offset(3, 3, 3))) w.setBlock(o, Blocks.AIR.defaultBlockState(), 2 | 16);
		kiem("vang: bai phang duoc nhan lam be", BeBoss.dungBe(w, tam), BeBoss.dungBe(w, tam));
		for (BlockPos o : BlockPos.betweenClosed(tam.offset(-3, -2, -3), tam.offset(3, 3, 3))) w.setBlock(o, Blocks.AIR.defaultBlockState(), 2 | 16);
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
			thuLoiDi();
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

			// chỗ chết: hỏi theo chỗ người đang nằm
			var sau = net.minecraft.world.level.portal.TeleportTransition.DO_NOTHING;
			Vec3 cu = a.position();
			a.setPos(san().add(6, 0, 0));
			kiem("vang: chet trong san thi ve be", DqBoss.hoiSinh(a, sau) != null, a.position());
			a.setPos(san().add(0, 20, CauHinh.banKinhSan + 31));
			kiem("vang: chet cach tam trong ban kinh + 32 (do ngang) thi ve be", DqBoss.hoiSinh(a, sau) != null, a.position());
			a.setPos(san().add(0, 0, CauHinh.banKinhSan + 33));
			kiem("vang: chet xa hon bien cung chieu thi khong ve be", DqBoss.hoiSinh(a, sau) == null, a.position());
			a.setPos(cu);
			Nguoi kia = new Nguoi(w.getServer().getLevel(net.minecraft.world.level.Level.NETHER), "ThuChietNether");
			kia.setPos(san().add(6, 0, 0));
			t.vaoTran.put(kia.getUUID(), w.getServer().getTickCount());
			kiem("vang: chet o chieu khac thi khong ve be", DqBoss.hoiSinh(kia, sau) == null, kia.level().dimension());
			t.vaoTran.remove(kia.getUUID());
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
			a.setPos(san().add(6, 0, 0)); // đứng trong sân để chỗ chết không phải lý do bị từ chối
			kiem("vang: dat lai thi hoi sinh tro ve nhu cu", DqBoss.hoiSinh(a, net.minecraft.world.level.portal.TeleportTransition.DO_NOTHING) == null, "");
			a.setPos(ngoaiSan());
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
		vangGoNap();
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

	/** Boss bị gỡ nạp giữa lúc vắng: đồng hồ vẫn chạy từng tick, đặt lại lúc đó thì nạp lại phải đầy máu. */
	private void vangGoNap() {
		int[] so = new int[2];
		lam(() -> {
			so[1] = CauHinh.bienMatSauGiay;
			CauHinh.bienMatSauGiay = 600;
			CauHinh.datLaiSauGiay = 600; // chưa cho đặt lại trong lúc chờ gỡ nạp
		});
		tranVang();
		lam(() -> {
			danh(a, t.boss, 60);
			kiem("vang go nap: boss bi thuong truoc khi go", !dayDu(), t.boss.getHealth());
			ra(a);
			napSan(false);
		});
		doi("vang go nap: boss duoc go", 1200, () -> t.boss == null);
		lam(() -> so[0] = t.vangTong);
		cho(100);
		lam(() -> {
			int them = t.vangTong - so[0];
			kiem("vang go nap: dong ho vang tang tung tick khi boss khong nap", t.boss == null && !t.xong && them >= 95 && them <= 105, "them " + them);
			CauHinh.datLaiSauGiay = t.vangTong / 20 + 2;
		});
		doi("vang go nap: du han thi dat lai, cho day mau", 200, () -> t.choDayMau);
		lam(() -> {
			kiem("vang go nap: dat lai khi chua nap thi tran con, so vao tran trong", !t.xong && t.boss == null && t.vaoTran.isEmpty() && t.gop.isEmpty(), t.vaoTran.size() + " " + t.gop.size());
			CauHinh.datLaiSauGiay = 600;
			napSan(true);
		});
		doi("vang go nap: nap lai", 600, () -> t.boss != null);
		cho(5);
		lam(() -> {
			kiem("vang go nap: nap lai thi boss day mau", t.boss != null && dayDu() && !t.choDayMau, t.boss == null ? "null" : t.boss.getHealth() + "/" + t.boss.getMaxHealth());
			t.ketThuc();
			CauHinh.bienMatSauGiay = so[1];
			CauHinh.datLaiSauGiay = 30;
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

	/** Ném Đầu, Ném Đá: chiêu kết thúc đúng tick thả đạn, nên tDang - 1 là số tick đã báo. */
	private void doTha(String ten, Chieu x, int muon) {
		lam(() -> {
			a.quen();
			a.setPos(t.boss.position().add(8, 0, 0));
			t.muc = a;
			t.raChieu(x);
		});
		cho(60);
		lam(() -> kiem(ten, t.dang == null && t.tDang - 1 == muon, "tha sau " + (t.tDang - 1) + " tick"));
		doi(ten + ": het chieu", 200, () -> t.ranh() && t.soBao() == 0);
	}

	/** Số tick báo cũ của từng chiêu (công tắc tắt); đòn phụ sinh sau không tính. */
	private static final Map<String, Integer> BAO_CU = Map.ofEntries(
		Map.entry("Rễ Trói", 22), Map.entry("Mưa Gai", 18), Map.entry("Bào Tử Độc", 26), Map.entry("Mầm Sống", 24),
		Map.entry("Ném Thuốc Nổ", 26), Map.entry("Sập Hầm", 24), Map.entry("Đào Ngầm", 18), Map.entry("Tắt Đèn", 22),
		Map.entry("Lốc Cát", 22), Map.entry("Cát Lún", 24), Map.entry("Lời Nguyền Xác Ướp", 18), Map.entry("Vệ Binh Lăng Mộ", 24), Map.entry("Đao Mặt Trời", 24),
		Map.entry("Ném Đầu", 20), Map.entry("Xung Phong", 18), Map.entry("Phong Ba Trảm", 20), Map.entry("Âm Binh", 24), Map.entry("Lệnh Xử Trảm", 30),
		Map.entry("Húc Điên Cuồng", 22), Map.entry("Giậm Đất", 22), Map.entry("Gầm Thét", 26), Map.entry("Dung Nham Tràn", 22), Map.entry("Đại Địa Chấn", 28),
		Map.entry("Bão Tuyết", 60), Map.entry("Cọc Băng", 18), Map.entry("Ném Cầu Băng", 20), Map.entry("Đóng Băng", 22), Map.entry("Quân Tuyết", 24),
		Map.entry("Thiên Lôi", 24), Map.entry("Bổ Nhào", 22), Map.entry("Cuồng Phong", 26), Map.entry("Lưới Điện", 24), Map.entry("Mắt Bão", 56),
		Map.entry("Lao Đinh Ba", 20), Map.entry("Xoáy Nước", 24), Map.entry("Thuỷ Áp", 64), Map.entry("Cận Vệ San Hô", 24), Map.entry("Kình Nộ", 18),
		Map.entry("Chấn Địa", 22), Map.entry("Mưa Tinh Thể", 24), Map.entry("Khiên Phản Chiếu", 20), Map.entry("Quang Trụ", 26), Map.entry("Ném Tháp", 22),
		Map.entry("Sóng Âm Huỷ Diệt", 32), Map.entry("Tiếng Thét Câm", 44), Map.entry("Nuốt Sáng", 20), Map.entry("Xúc Tu Sculk", 20), Map.entry("Vực Thẳm", 26),
		Map.entry("Cột Lửa Địa Ngục", 20), Map.entry("Xích Linh Hồn", 18), Map.entry("Phán Xét", 62), Map.entry("Thiên Thạch", 32), Map.entry("Phán Quan", 26),
		Map.entry("Hố Đen", 26), Map.entry("Xé Không Gian", 22), Map.entry("Đảo Trọng Lực", 26), Map.entry("Phân Thân", 18), Map.entry("Sụp Đổ", 60));

	/** Ra lần lượt mọi chiêu của 12 boss trong một trận, đọc số tick báo mà chiêu dùng. */
	private void baoMoiChieu(boolean bat) {
		String che = bat ? "khung bat" : "khung tat";
		tranKhung();
		lam(() -> CongTac.dat("boss15.khung", bat));
		for (LoaiBoss l : LoaiBoss.values()) for (Chieu x : l.chieu) {
			viec.add(i -> {
				if (i == 0) {
					a.quen();
					a.setPos(t.boss.position().add(5, 0, 0));
					t.muc = a;
					t.raChieu(x);
				}
				if (t.baoDau < 0 && i < 80) return false; // có chiêu chỉ dựng đòn sau vài chục tick
				Integer cu = BAO_CU.get(x.ten());
				boolean dung = cu != null && (bat ? t.baoDau == Math.max(24, cu) && t.baoNgan >= 24 : t.baoDau == cu);
				kiem(che + ": " + x.ten() + " bao " + (bat ? "du 24" : "nhu cu"), dung, "bao " + t.baoDau + ", ngan nhat " + t.baoNgan + ", cu " + cu);
				t.cat();
				return true;
			});
		}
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
			StringBuilder saiKieu = new StringBuilder();
			for (String x : new String[] {"null", "{}", "[]", "\"co\"", "3"}) {
				JsonObject m = JsonParser.parseString("{\"bat\":" + x + "}").getAsJsonObject();
				try {
					CauHinh.dat(LoaiBoss.MOC_TINH, m);
					if (!CauHinh.cua(LoaiBoss.MOC_TINH).bat() || !CauHinh.co(m, "bat", true) || CauHinh.co(m, "bat", false)) saiKieu.append(x).append(" khong ve mac dinh; ");
				} catch (RuntimeException e) {
					saiKieu.append(x).append(" nem ").append(e.getClass().getSimpleName()).append("; ");
				}
			}
			kiem("khung: muc bool sai kieu thi dung mac dinh, khong nem", saiKieu.isEmpty(), saiKieu);
			CauHinh.dat(LoaiBoss.MOC_TINH, JsonParser.parseString("{\"bat\":false}").getAsJsonObject());
			kiem("khung: muc bool dung kieu van doc duoc", !CauHinh.cua(LoaiBoss.MOC_TINH).bat(), CauHinh.cua(LoaiBoss.MOC_TINH).bat());
			JsonObject chuoi = JsonParser.parseString("{\"tat\":\" False \",\"mo\":\"TRUE\"}").getAsJsonObject();
			CauHinh.dat(LoaiBoss.MOC_TINH, JsonParser.parseString("{\"bat\":\"false\"}").getAsJsonObject());
			boolean tat = !CauHinh.cua(LoaiBoss.MOC_TINH).bat() && !CauHinh.co(chuoi, "tat", true);
			CauHinh.dat(LoaiBoss.MOC_TINH, JsonParser.parseString("{\"bat\":\"true\"}").getAsJsonObject());
			boolean mo = CauHinh.cua(LoaiBoss.MOC_TINH).bat() && CauHinh.co(chuoi, "mo", false);
			kiem("khung: chuoi \"false\" van la tat, chuoi \"true\" van la bat", tat && mo, "tat " + tat + ", bat " + mo);
			CauHinh.dat(LoaiBoss.MOC_TINH, new JsonObject());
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
		catVet();
		vatCham();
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
		Chieu nemDau = chieuTen(LoaiBoss.TUONG_QUAN, "Ném Đầu");
		Chieu nemDa = chieuTen(LoaiBoss.THACH_VE, "Ném Tháp");
		doTha("khung tat: Nem Dau tha sau 20 tick", nemDau, 20);
		doTha("khung tat: Nem Da tha sau 22 tick", nemDa, 22);
		lam(() -> CongTac.dat("boss15.khung", true));
		doTha("khung bat: Nem Dau bao du 24 tick", nemDau, 24);
		doTha("khung bat: Nem Da bao du 24 tick", nemDa, 24);
		doBao("khung bat: Re Troi bao du 24 tick", LoaiBoss.MOC_TINH.chieu.getFirst(), 5, 24);
		doBao("khung bat: Phong Ba Tram bao du 24 tick", LoaiBoss.TUONG_QUAN.chieu.get(2), 3, 24);

		baoMoiChieu(false);
		baoMoiChieu(true);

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

	// ---------- Luật choáng (công tắc boss15.choang) ----------
	/** Một đòn lên boss đầy máu, trả số máu mất. */
	private float matMau(float st) {
		t.boss.setHealth(t.boss.getMaxHealth());
		float truoc = t.boss.getHealth();
		danh(a, t.boss, st);
		return truoc - t.boss.getHealth();
	}

	private void choang15() {
		boolean[] cu = new boolean[2];
		float[] goc = new float[1];
		int[] mien = new int[1];
		lam(() -> {
			DqBoss.LOG.info("[Thu] ===== choang");
			cu[0] = CongTac.bat("boss15");
			cu[1] = CongTac.bat("boss15.choang");
			CongTac.dat("boss15", true);
			CongTac.dat("boss15.choang", false);
			CauHinh.doc();
		});
		tranKhung();
		lam(() -> {
			goc[0] = matMau(30);
			t.choang(50, "thu");
			kiem("choang: tat, 50 tick van 50", t.choang == 50, t.choang);
			t.choang(30, "thu");
			kiem("choang: tat, goi lai ngay van choang", t.choang == 30 && t.choangTho == 0, t.choang + ", tho " + t.choangTho);
			float mat = matMau(30);
			kiem("choang: tat, cong 50 % khong tran", Math.abs(mat - 1.5f * goc[0]) < 0.5 && mat - goc[0] > 0.03 * t.boss.getMaxHealth(), f(goc[0]) + " -> " + f(mat));
			t.choang = 0;
			CongTac.dat("boss15.choang", true);
			t.choang(50, "thu");
			kiem("choang: bat, 50 kep len 80", t.choang == 80, t.choang);
			t.xoaChoang();
			t.choang(200, "thu");
			kiem("choang: bat, 200 kep xuong 120", t.choang == 120, t.choang);
			t.choang(80, "thu");
			kiem("choang: bat, dang choang thi goi lai bo qua", t.choang == 120 && t.choangTho == 0, t.choang);
			t.choang = 1;
		});
		cho(3);
		lam(() -> {
			mien[0] = t.mienChoang;
			kiem("choang: bat, het choang thi duoc mien", t.choang == 0 && mien[0] > 890 && mien[0] <= 900, mien[0]);
		});
		cho(20);
		lam(() -> {
			kiem("choang: bo dem mien tu giam theo tick", mien[0] - t.mienChoang >= 18 && mien[0] - t.mienChoang <= 22, mien[0] + " -> " + t.mienChoang);
			t.mienChoang = 500;
			t.choang(90, "thu");
			kiem("choang: dang mien thi chi tho 80 tick", t.choang == 0 && t.choangTho == 80 && t.mienChoang == 500, t.choang + ", tho " + t.choangTho + ", mien " + t.mienChoang);
			float mat = matMau(30);
			// đòn của người giả đi qua mod chỉ số nên lệch vài phần trăm giữa các lần: so với mức cộng 50 %, không so tuyệt đối
			kiem("choang: khoang tho khong cong sat thuong", mat < 1.15f * goc[0], f(goc[0]) + " -> " + f(mat));
			t.choangTho = 40;
			t.choang(90, "thu");
			kiem("choang: dang tho thi goi lai bo qua", t.choang == 0 && t.choangTho == 40, t.choangTho);
			t.thu = false;
			t.nghi = 1;
		});
		cho(5);
		lam(() -> {
			kiem("choang: khoang tho khong ra chieu", t.dang == null && t.nghi == 1 && t.choangTho < 40, "tho " + t.choangTho + ", nghi " + t.nghi);
			t.thu = true;
			t.choangTho = 0;
			t.mienChoang = 2;
		});
		cho(5);
		lam(() -> {
			t.choang(100, "thu");
			kiem("choang: het mien thi choang lai duoc", t.choang == 100, t.choang);
			float tran = 0.03f * t.boss.getMaxHealth();
			float dau = matMau(30) - goc[0];
			float sau = 0;
			for (int i = 0; i < 3; i++) sau = Math.max(sau, matMau(30) - goc[0]);
			// đòn đầu ăn trọn phần cộng (nửa đòn lớn hơn trần), ba đòn sau không còn gì để cộng; sổ cộng dồn dừng đúng ở trần
			kiem("choang: mot lan choang cong them dung o 3 % mau toi da", Math.abs(dau - tran) < 1.5 && sau < 1.5 && Math.abs(t.choangDaCong - tran) < 0.01, "don dau them " + f(dau) + ", cac don sau them nhieu nhat " + f(sau) + ", so cong " + f(t.choangDaCong) + " / tran " + f(tran));
			t.choangTho = 30;
			t.mienChoang = 300;
			t.datLai();
			kiem("choang: dat lai tran xoa sach", t.choang == 0 && t.choangTho == 0 && t.mienChoang == 0, t.choang + " " + t.choangTho + " " + t.mienChoang);
			t.ketThuc();
			CongTac.dat("boss15.choang", cu[1]);
			CongTac.dat("boss15", cu[0]);
			danSan();
			moiNguoi(a);
		});
		cho(5);
	}

	// ---------- Ngẫu nhiên có kiểm soát (công tắc boss15.ngaunhien) ----------
	private void thuTui() {
		List<String> ds = List.of("a", "b", "c", "d");
		for (Map<String, Integer> so : List.of(Map.of("a", 2, "b", 2, "c", 2, "d", 2), Map.of("a", 4, "b", 2, "c", 2, "d", 1))) {
			TuiChieu<String> tui = new TuiChieu<>();
			RandomSource r = RandomSource.create(12345);
			Map<String, Integer> dem = new java.util.HashMap<>();
			Map<String, Integer> cuoi = new java.util.HashMap<>();
			String truoc = "";
			int lien = 0;
			int lienMax = 0;
			int vangMax = 0;
			for (int i = 0; i < 4000; i++) {
				String x = tui.rut(ds, so::get, r);
				lien = x.equals(truoc) ? lien + 1 : 1;
				lienMax = Math.max(lienMax, lien);
				truoc = x;
				dem.merge(x, 1, Integer::sum);
				cuoi.put(x, i);
				for (String y : ds) vangMax = Math.max(vangMax, i - cuoi.getOrDefault(y, -1));
			}
			kiem("ngaunhien: khong chieu nao qua hai lan lien " + so.get("a"), lienMax <= 2, lienMax);
			kiem("ngaunhien: vang khong qua 2 x so chieu + 1 " + so.get("a"), vangMax <= 2 * ds.size() + 1, vangMax);
			double tong = so.values().stream().mapToInt(Integer::intValue).sum();
			boolean dung = ds.stream().allMatch(y -> Math.abs(dem.getOrDefault(y, 0) / 4000.0 - so.get(y) / tong) < 0.03);
			kiem("ngaunhien: tan suat theo trong so, lech duoi 0.03 " + so.get("a"), dung, dem);
		}
		TuiChieu<String> tui = new TuiChieu<>();
		RandomSource r = RandomSource.create(7);
		boolean mot = true;
		for (int i = 0; i < 10; i++) mot &= tui.rut(List.of("a"), x -> 2, r).equals("a");
		kiem("ngaunhien: mot chieu duy nhat van chay", mot, "");
		boolean moi = false;
		for (int i = 0; i < 6; i++) moi |= tui.rut(List.of("a", "b"), x -> 2, r).equals("b");
		kiem("ngaunhien: doi giai doan thi chieu moi vao tui", moi, "");
	}

	private void ngauNhien15() {
		boolean[] cu = new boolean[2];
		int[] goc = new int[1];
		lam(() -> {
			DqBoss.LOG.info("[Thu] ===== ngaunhien");
			thuTui();
			cu[0] = CongTac.bat("boss15");
			cu[1] = CongTac.bat("boss15.ngaunhien");
			CongTac.dat("boss15", true);
			CongTac.dat("boss15.ngaunhien", false);
			CauHinh.doc();
		});
		tranKhung();
		lam(() -> {
			int lech = 0;
			for (int k = 1; k <= 40; k++) {
				List<Chieu> chon = new ArrayList<>();
				for (Chieu x : t.loai.chieu) if (x.gd() <= t.gd && x != t.chieuTruoc) chon.add(x);
				Chieu muon = chon.get(RandomSource.create(k).nextInt(chon.size()));
				t.muc = a;
				t.rnd.setSeed(k);
				t.raChieu(null);
				if (t.chieuDang != muon || t.bienThe(3) != 0) lech++;
				t.cat();
			}
			kiem("ngaunhien: tat, chuoi chieu nhu cach boc cu va bien the 0", lech == 0 && t.tinhKhi() == null, lech + " lech");
			goc[0] = (int) ((t.loai.nghi - 12 * (t.gd - 1)) / t.heToc);
			t.dang = x -> false;
			t.chieuDang = t.loai.chieu.getFirst();
		});
		cho(3);
		lam(() -> {
			kiem("ngaunhien: tat, nghi dung cong thuc cu", t.dang == null && t.nghi == goc[0], t.nghi + ", can " + goc[0]);
			CongTac.dat("boss15.ngaunhien", true);
			t.dang = x -> false;
			t.chieuDang = t.loai.chieu.getFirst();
		});
		cho(3);
		lam(() -> {
			kiem("ngaunhien: bat, nghi sau chieu trong khoang kep", t.dang == null && t.nghi >= Math.round(goc[0] * 0.7) && t.nghi <= Math.round(goc[0] * 1.3), t.nghi + ", goc " + goc[0]);
			java.util.Set<Integer> thay = new java.util.TreeSet<>();
			for (TinhKhi k : TinhKhi.values()) {
				t.tinhKhi = k;
				for (int i = 0; i < 300; i++) thay.add(t.nghiSauChieu());
			}
			kiem("ngaunhien: bat, moi tinh khi deu trong [0.7; 1.3] va co dao dong", thay.size() > 5 && thay.stream().allMatch(n -> n >= Math.round(goc[0] * 0.7) && n <= Math.round(goc[0] * 1.3)), thay);
			boolean onDinh = true;
			java.util.Set<Integer> dang = new java.util.TreeSet<>();
			for (int i = 0; i < 40; i++) {
				t.muc = a;
				t.raChieu(null);
				int x = t.bienThe(3);
				for (int j = 0; j < 10; j++) onDinh &= t.bienThe(3) == x;
				dang.add(x);
				t.cat();
			}
			kiem("ngaunhien: bat, bien the on dinh trong mot chieu va du 3 dang", onDinh && dang.equals(java.util.Set.of(0, 1, 2)), dang);
			t.ketThuc();
			CongTac.dat("boss15.ngaunhien", cu[1]);
			CongTac.dat("boss15", cu[0]);
			danSan();
			moiNguoi(a);
		});
		cho(5);
	}

	// ---------- Khung chung 1.5: khoảng thở, đòn giả, chém có báo, lời ----------
	/** Bật boss15, đặt các mục con như ds; trả việc đặt lại như cũ. */
	private static Runnable datCong(Map<String, Boolean> ds) {
		Map<String, Boolean> cu = new java.util.LinkedHashMap<>();
		cu.put("boss15", CongTac.bat("boss15"));
		CongTac.dat("boss15", true);
		ds.forEach((k, v) -> {
			cu.put(k, dangBat(k));
			CongTac.dat(k, v);
		});
		return () -> cu.forEach(CongTac::dat);
	}

	/** Viết từng khoá ra: bộ soát công tắc của dqchung chỉ đọc được khoá là hằng chuỗi. */
	private static boolean dangBat(String k) {
		return switch (k) {
			case "boss15.vang" -> CongTac.bat("boss15.vang");
			case "boss15.khung" -> CongTac.bat("boss15.khung");
			case "boss15.loi" -> CongTac.bat("boss15.loi");
			case "boss15.choang" -> CongTac.bat("boss15.choang");
			case "boss15.ngaunhien" -> CongTac.bat("boss15.ngaunhien");
			case "boss15.pha" -> CongTac.bat("boss15.pha");
			case "thoiquen" -> CongTac.bat("thoiquen");
			default -> throw new IllegalArgumentException("khoa chua khai cho bai thu: " + k);
		};
	}

	private Chieu chieuTen(String ten) {
		return t.loai.chieu.stream().filter(x -> x.ten().equals(ten)).findFirst().orElseThrow();
	}

	private void donTran() {
		t.ketThuc();
		danSan();
		moiNguoi(a);
	}

	private ThrownTrident nemDinhBa() {
		ThrownTrident m = new ThrownTrident(w, a, new ItemStack(Items.TRIDENT));
		m.setPos(BangVuong.rieng(t).loi.c.add(0, 0, 1));
		m.shoot(0, 0, -1, 0.6f, 0);
		w.addFreshEntity(m);
		return m;
	}

	/** pha() luôn theo luật khung dù boss15.choang tắt; choang() trực tiếp vẫn như cũ. */
	private void phaKhungLuat() {
		Runnable[] tra = new Runnable[1];
		float[] goc = new float[1];
		lam(() -> {
			tra[0] = datCong(Map.of("boss15.pha", true, "boss15.choang", false));
			CauHinh.doc();
		});
		tranKhung();
		lam(() -> {
			goc[0] = matMau(30);
			t.choang(50, "thu");
			kiem("pha: choang tat, choang() truc tiep 50 tick van 50", t.choang == 50, t.choang);
			t.choang = 0;
			boolean duoc = t.pha(200, "thu", null);
			kiem("pha: choang tat, lan mot van kep", duoc && t.choang == CauHinh.choangNhieuNhat, duoc + ", " + t.choang);
			float tran = (float) (t.boss.getMaxHealth() * CauHinh.choangTran);
			for (int i = 0; i < 4; i++) matMau(30);
			kiem("pha: choang tat, cong them bi tran 3 %", t.choangDaCong > 0 && t.choangDaCong <= tran + 0.01, f(t.choangDaCong) + " / " + f(tran) + ", don goc " + f(goc[0]));
			t.choang = 1;
		});
		cho(3);
		lam(() -> {
			kiem("pha: choang tat, het choang thi duoc mien", t.choang == 0 && t.mienChoang > 890, t.mienChoang);
			boolean duoc = t.pha(90, "thu", null);
			kiem("pha: choang tat, lan hai trong luc mien chi tho", duoc && t.choang == 0 && t.choangTho == CauHinh.choangTho, duoc + ", " + t.choang + ", tho " + t.choangTho);
			tra[0].run();
			donTran();
		});
		cho(5);
	}

	/** Số vật trưng bày của mod còn quanh sân. */
	private int soVatMod() {
		return w.getEntitiesOfClass(Entity.class, new AABB(GIUA).inflate(NUA + 24, 40, NUA + 24), x -> !x.isRemoved() && x.entityTags().contains(DqBoss.VAT)).size();
	}

	/** Trận kết thúc ngay trong nhát chém: việc nền của boss không được dựng lại vật trưng bày. */
	private void ketGiuaTick() {
		Runnable[] tra = new Runnable[1];
		lam(() -> {
			tra[0] = datCong(Map.of("boss15.pha", true));
			CauHinh.doc();
		});
		for (LoaiBoss l : new LoaiBoss[] {LoaiBoss.HEO_VUONG, LoaiBoss.PHARAOH}) {
			lam(() -> {
				List.copyOf(SoTran.dang.values()).forEach(Tran::ketThuc);
				danSan();
				moiNguoi(a);
				goiMoi(l);
			});
			cho(20);
			lam(() -> {
				kiem("pha: ket giua tick " + l.ma + ": co vat trung bay", soVatMod() > 0, soVatMod());
				a.setPos(t.boss.position().add(2, 0, 0));
				t.muc = a;
				t.mocChem = t::ketThuc;
			});
			doi("pha: ket giua tick " + l.ma + ": tran ket thuc trong nhat chem", 100, () -> t.xong);
			cho(1);
			lam(() -> kiem("pha: ket giua tick " + l.ma + ": sau tick do khong con vat", soVatMod() == 0, soVatMod()));
			cho(40);
			lam(() -> kiem("pha: ket giua tick " + l.ma + ": sau 40 tick khong con vat", soVatMod() == 0, soVatMod()));
		}
		lam(() -> {
			tra[0].run();
			danSan();
			moiNguoi(a);
		});
		cho(5);
	}

	/** Pharaoh: đang miễn choáng thì không được báo đã xoá tên. */
	private void phrMien() {
		Runnable[] tra = new Runnable[1];
		lam(() -> {
			tra[0] = datCong(Map.of("boss15.pha", true, "boss15.choang", true));
			CauHinh.doc();
		});
		for (boolean mien : new boolean[] {false, true}) {
			phrTran(TinhKhi.THU_THE, false);
			cho(5);
			lam(() -> {
				var r = Pharaoh.rieng(t);
				r.mo = true;
				r.tiep = 0;
				r.han = t.tuoi + 200;
				t.mienChoang = mien ? 500 : 0;
				a.tin.clear();
				for (int i = 0; i < 3; i++) phrCham(r.thuTu[i], false);
				boolean bao = a.chu().contains("Tên vua đã bị xoá");
				kiem("phr: " + (mien ? "pha luc dang mien thi khong bao xoa ten" : "pha duoc thi bao xoa ten"), bao != mien && !r.mo && (t.choang > 0) != mien, bao + ", choang " + t.choang + ", tho " + t.choangTho);
			});
		}
		lam(() -> {
			tra[0].run();
			donTran();
		});
		cho(5);
	}

	/** Một quyết định của chiêu chỉ bốc một lần: năm người cùng đã thuộc vẫn không vượt trần. */
	private void doanMot15() {
		Runnable[] tra = new Runnable[2];
		Nguoi[] nam = new Nguoi[5];
		lam(() -> {
			tra[0] = datCong(Map.of("boss15.ngaunhien", true, "thoiquen", true));
			tra[1] = ThoiQuen.thuBatDau(); // sổ riêng, không đụng dữ liệu thật
			CauHinh.doc();
			nam[0] = a;
			nam[1] = b;
			nam[2] = c;
			nam[3] = new Nguoi(w, "ThuD");
			nam[4] = new Nguoi(w, "ThuE");
			for (Nguoi n : nam) for (int i = 0; i < 60; i++) {
				ThoiQuen.ghi(n.getUUID(), "huong_ne", "trai");
				ThoiQuen.ghi(n.getUUID(), "bong_than", "co");
				ThoiQuen.ghi(n.getUUID(), "moc_thuoc", "t10");
			}
		});
		for (LoaiBoss l : new LoaiBoss[] {LoaiBoss.HU_KHONG, LoaiBoss.BANG_VUONG}) {
			lam(() -> {
				List.copyOf(SoTran.dang.values()).forEach(Tran::ketThuc);
				danSan();
				moiNguoi(nam);
				goiMoi(l);
			});
			cho(12);
			lam(() -> {
				t.epDoan = false;
				t.rnd.setSeed(12345);
				kiem("doan: du nam nguoi trong san " + l.ma, t.gan.size() == 5, t.gan.size());
				int trung = 0;
				if (l == LoaiBoss.HU_KHONG) {
					for (int i = 0; i < 2000; i++) if (t.doanMot("huong_ne", (p, v) -> true).isPresent()) trung++;
					kiem("doan: mot quyet dinh boc mot lan, 2000 luot quanh tran 0,7", Math.abs(trung / 2000.0 - 0.7) <= 0.03, trung + "/2000, tran " + l.tranDoan);
					trung = 0;
					t.epBienThe = 0;
					for (int i = 0; i < 300; i++) {
						List<Vec3> cho = new ArrayList<>();
						for (int k = 1; k <= 100; k++) cho.add(t.nha.add(k, 0, 0));
						if (HuKhong.chonThat(t, cho, t.nha).x > t.nha.x + 99.5) trung++;
					}
					kiem("doan: hu khong, ke that dung cho xa khong qua 73 %", trung > 150 && trung <= 219, trung + "/300");
				} else {
					for (int i = 0; i < 300; i++) {
						for (Nguoi n : nam) n.setHealth(n.getMaxHealth());
						t.epBienThe = 1;
						BangVuong.dongBang(t);
						if (BangVuong.rieng(t).vong.size() == t.gan.size()) trung++; // đổi sang Hẹn Giờ: mỗi người một vòng
					}
					kiem("doan: bang vuong, doi sang Hen Gio khong qua 73 %", trung > 150 && trung <= 219, trung + "/300");
				}
			});
		}
		lam(() -> {
			t.ketThuc();
			ra(nam[3]);
			ra(nam[4]);
			tra[1].run();
			tra[0].run();
			danSan();
			moiNguoi(a);
		});
		cho(5);
	}

	/** Đo thật lúc trúng: người đứng yên cạnh boss, đòn đầu không được tới trước tick 24. */
	private void trungThat() {
		Runnable[] tra = new Runnable[1];
		int[] so = new int[1];
		List<String> khong = new ArrayList<>();
		lam(() -> {
			DqBoss.LOG.info("[Thu] ===== trung that");
			tra[0] = datCong(Map.of("boss15.khung", true, "boss15.ngaunhien", false, "boss15.pha", false, "thoiquen", false)); // datCong tự bật khoá cha boss15
			CauHinh.doc();
		});
		for (LoaiBoss l : LoaiBoss.values()) for (Chieu x : l.chieu) {
			int[] tu = new int[1];
			lam(() -> {
				List.copyOf(SoTran.dang.values()).forEach(Tran::ketThuc);
				danSan();
				moiNguoi(a);
				goiMoi(l);
			});
			cho(12);
			lam(() -> {
				t.gd = x.gd();
				Vec3 o = t.boss.position();
				a.quen();
				a.setPos(o.x + 3, l.kieu == LoaiBoss.Kieu.BAY ? san().y : o.y, o.z);
				t.muc = a;
				tu[0] = t.tuoi;
				t.raChieu(x);
			});
			viec.add(i -> {
				if (t.tTrung < 0 && i < 200 && !t.xong) return false;
				if (t.tTrung < 0) khong.add(l.ma + " " + x.ten());
				else {
					// chiêu đã xong mà đạn còn bay thì tDang đứng yên: lấy tuổi trận
					int luc = t.dang != null ? t.tTrung : Math.max(t.tTrung, t.tuoi - tu[0]);
					so[0]++;
					kiem("trung that: " + l.ma + " " + x.ten() + " khong trung truoc tick 24", luc >= 24, "tick " + luc);
				}
				return true;
			});
		}
		lam(() -> {
			DqBoss.LOG.info("[Thu] trung that: {} chieu trung, {} chieu khong trung nguoi dung yen: {}", so[0], khong.size(), khong);
			tra[0].run();
			donTran();
		});
		cho(5);
	}

	private void pha15() {
		Runnable[] tra = new Runnable[1];
		float[] goc = new float[1];
		List<LoaiBoss.KhoangTho> cuTho = LoaiBoss.MOC_TINH.khoangTho;
		lam(() -> {
			DqBoss.LOG.info("[Thu] ===== pha");
			tra[0] = datCong(Map.of("boss15.pha", false, "boss15.choang", true));
			CauHinh.doc();
		});
		tranKhung();
		lam(() -> {
			goc[0] = matMau(30);
			t.tho(80, null);
			boolean duoc = t.pha(90, "thu", null);
			kiem("pha: tat thi tho va pha khong lam gi", !duoc && t.choang == 0 && t.choangTho == 0, duoc + ", " + t.choang + ", tho " + t.choangTho);
			CongTac.dat("boss15.pha", true);
			t.tho(40, null);
			kiem("pha: tho 40 kep len 60", t.choangTho == 60, t.choangTho);
			t.xoaChoang();
			t.tho(200, null);
			kiem("pha: tho 200 kep xuong 120", t.choangTho == 120, t.choangTho);
			float mat = matMau(30);
			kiem("pha: dang tho khong cong sat thuong", Math.abs(mat - goc[0]) < 0.5, f(goc[0]) + " -> " + f(mat));
			t.thu = false;
			t.nghi = 1;
		});
		cho(5);
		lam(() -> {
			kiem("pha: dang tho khong ra chieu", t.dang == null && t.nghi == 1 && t.choangTho < 120, "tho " + t.choangTho + ", nghi " + t.nghi);
			t.thu = true;
			t.xoaChoang();
			t.loai.khoangTho = List.of(new LoaiBoss.KhoangTho("Mưa Gai", 80, null));
			t.muc = a;
			t.raChieu(chieuTen("Mưa Gai"));
		});
		doi("pha: chieu co khai khoang tho ket thuc", 300, () -> t.dang == null);
		lam(() -> kiem("pha: chieu co khai ket thuc thi tu tho", t.choangTho > 70 && t.choangTho <= 80, t.choangTho));
		cho(100);
		lam(() -> {
			t.muc = a;
			t.raChieu(chieuTen("Mưa Gai"));
			t.cat();
		});
		cho(3);
		lam(() -> {
			kiem("pha: chieu bi cat thi khong tho", t.choangTho == 0, t.choangTho);
			t.muc = a;
			t.raChieu(chieuTen("Mưa Gai"));
			boolean duoc = t.pha(90, "thu", null);
			kiem("pha: pha gay choang va cat chieu dang ra", duoc && t.choang == 90 && t.dang == null, duoc + ", " + t.choang);
			t.xoaChoang();
			t.tho(80, null);
			duoc = t.pha(90, "thu", null);
			kiem("pha: dang tho thuong van pha duoc", duoc && t.choang == 90 && t.choangTho == 0, duoc + ", " + t.choang + ", tho " + t.choangTho);
			t.xoaChoang();
			t.mienChoang = 500;
			duoc = t.pha(90, "thu", null);
			kiem("pha: dang mien thi chi tho", duoc && t.choang == 0 && t.choangTho == CauHinh.choangTho, duoc + ", " + t.choang + ", tho " + t.choangTho);
			t.loai.khoangTho = cuTho;
			tra[0].run();
			donTran();
		});
		cho(5);
	}

	private void gia15() {
		Runnable[] tra = new Runnable[1];
		int[] ve = new int[1];
		LoaiBoss.DonGia cuGia = LoaiBoss.MOC_TINH.donGia;
		lam(() -> {
			DqBoss.LOG.info("[Thu] ===== gia");
			tra[0] = datCong(Map.of("boss15.ngaunhien", true));
			CauHinh.doc();
		});
		tranKhung();
		lam(() -> {
			t.loai.donGia = new LoaiBoss.DonGia("Gia thu", "Rễ Trói", "Mưa Gai", (x, i) -> ve[0]++);
			t.nhuThu = 1;
			List<Integer> gd1 = luotGia(40);
			kiem("gia: giai doan 1 khong bao gio gia", gd1.isEmpty(), gd1);
			t.gd = 2;
			List<Integer> gd2 = luotGia(60);
			boolean cach = true;
			for (int i = 1; i < gd2.size(); i++) cach &= gd2.get(i) - gd2.get(i - 1) >= 4;
			kiem("gia: giai doan 2 co gia va toi da mot lan trong bon chieu", !gd2.isEmpty() && cach, gd2);
			CongTac.dat("boss15.ngaunhien", false);
			List<Integer> tat = luotGia(40);
			kiem("gia: cong tac tat thi khong gia", tat.isEmpty(), tat);
			CongTac.dat("boss15.ngaunhien", true);
		});
		cho(100);
		lam(() -> {
			a.quen();
			ve[0] = 0;
			for (int i = 0; i < 60 && t.giaThat == null; i++) {
				t.cat();
				t.muc = a;
				t.raChieu(null);
			}
			kiem("gia: rut duoc mot don gia", t.giaThat != null && t.chieuDang.ten().equals("Rễ Trói"), t.chieuDang.ten());
		});
		doi("gia: chieu that di sau", 60, () -> t.giaThat == null && t.chieuDang.ten().equals("Mưa Gai"));
		lam(() -> kiem("gia: gia du 16 tick va khong sat thuong", ve[0] == 16 && a.trung == 0, "ve " + ve[0] + ", trung " + a.trung));
		doi("gia: chieu that co bao truoc", 60, () -> t.baoDau >= 0);
		lam(() -> {
			kiem("gia: chieu that bao du", t.baoNgan >= t.baoItNhat(), t.baoDau + " / " + t.baoNgan);
			t.loai.donGia = cuGia;
			tra[0].run();
			donTran();
		});
		cho(5);
	}

	/** Rút n chiêu, trả số thứ tự các lượt ra đòn giả. */
	private List<Integer> luotGia(int n) {
		List<Integer> ra = new ArrayList<>();
		for (int i = 0; i < n; i++) {
			t.muc = a;
			t.raChieu(null);
			if (t.giaThat != null) ra.add(i);
			t.cat();
		}
		return ra;
	}

	private void chem15() {
		Runnable[] tra = new Runnable[1];
		int[] so = new int[2];
		lam(() -> {
			DqBoss.LOG.info("[Thu] ===== chem");
			tra[0] = datCong(Map.of("boss15.khung", false));
			CauHinh.doc();
		});
		tranKhung();
		lam(() -> sapChem());
		cho(2);
		lam(() -> {
			kiem("chem: tat thi chem ngay", a.trung == 1, a.trung);
			t.khongChem = true;
			CongTac.dat("boss15.khung", true);
		});
		cho(30);
		lam(() -> sapChem());
		doi("chem: bat dau vung", 20, () -> t.lucVung >= 0);
		cho(12);
		lam(() -> kiem("chem: dang vung thi chua trung", a.trung == 0, a.trung));
		doi("chem: nhat chem ha xuong", 30, () -> t.lucChem >= 0);
		lam(() -> {
			kiem("chem: bat thi trung sau dung 24 tick", t.lucChem - t.lucVung == 24 && a.trung == 1, (t.lucChem - t.lucVung) + " tick, trung " + a.trung);
			t.khongChem = true;
		});
		cho(30);
		lam(() -> sapChem());
		doi("chem: vung lan nua", 20, () -> t.lucVung >= 0);
		lam(() -> a.setPos(t.boss.position().add(14, 0, 0)));
		doi("chem: nhat chem hut ha xuong", 40, () -> t.lucChem >= 0);
		lam(() -> {
			kiem("chem: buoc ra khoi tam thi hut", a.trung == 0, a.trung);
			t.khongChem = true;
			CongTac.dat("boss15.khung", false);
		});
		cho(30);
		lam(() -> sapChem());
		cho(400);
		lam(() -> {
			so[0] = a.trung;
			t.khongChem = true;
			CongTac.dat("boss15.khung", true);
		});
		cho(30);
		lam(() -> sapChem());
		cho(400);
		lam(() -> {
			so[1] = a.trung;
			kiem("chem: so nhat trong 400 tick khong nhieu hon luc tat", so[1] > 0 && so[1] <= so[0], "tat " + so[0] + ", bat " + so[1]);
			tra[0].run();
			donTran();
		});
		cho(5);
	}

	/** a đứng sát boss, mở lại đòn chém. */
	private void sapChem() {
		a.quen();
		a.setPos(t.boss.position().add(2, 0, 0));
		t.muc = a;
		t.lucVung = t.lucChem = -1;
		t.khongChem = false;
	}

	/** Xếp một câu ở một tick riêng, quá nhịp 8 giây của câu trước. */
	private void thuCau(Runnable r) {
		lam(() -> {
			t.xep.gioThu += 1000;
			t.cauVua = null;
			t.loiVua = null;
			r.run();
		});
		cho(2);
	}

	private void doan15() {
		Runnable[] tra = new Runnable[2];
		LoiMoi.Phu[] cu = new LoiMoi.Phu[1];
		String ma = LoaiBoss.MOC_TINH.ma;
		lam(() -> {
			DqBoss.LOG.info("[Thu] ===== doan");
			tra[0] = datCong(Map.of("boss15.loi", true, "boss15.ngaunhien", true, "thoiquen", false));
			tra[1] = ThoiQuen.thuBatDau(); // sổ riêng, không đụng dữ liệu thật
			cu[0] = LoiMoi.PHU.put(ma, new LoiMoi.Phu(
					Map.of(TinhKhi.MUU_MO, List.of(LoiBoss.c("Cau ra mat muu mo."))),
					List.of(new LoiMoi.Doan("huong_ne", "trai", LoiBoss.c("Trai {ten} {so}")),
							new LoiMoi.Doan("huong_ne", "phai", LoiBoss.c("Phai {ten}")),
							new LoiMoi.Doan("huong_ne", null, LoiBoss.nhom("Ca nhom {ten}"))),
					List.of(), List.of(), List.of(), List.of(), List.of()));
			CauHinh.doc();
		});
		tranKhung();
		lam(() -> t.xep.gioThu = 100000);
		thuCau(() -> t.noiDoan(a, "huong_ne", "trai", 7));
		lam(() -> {
			String thay = t.loiVua == null ? "im" : t.loiVua.getString();
			kiem("doan: dung cau theo khoa, gia tri, so nguoi va dien ten, so", thay.endsWith("Trai " + a.getGameProfile().name() + " 7"), thay);
		});
		thuCau(() -> t.noiDoan(a, "huong_ne", "lui", 7));
		lam(() -> kiem("doan: chi con cau can hai nguoi thi im", t.loiVua == null, t.cauVua));
		thuCau(() -> t.noiDoan(a, "khoang_cach", "xa", 7));
		lam(() -> kiem("doan: khoa khong co cau thi im", t.loiVua == null, t.cauVua));
		thuCau(() -> {
			t.tinhKhi = TinhKhi.MUU_MO;
			t.noiLuc(0);
		});
		lam(() -> kiem("doan: cau ra mat khop tinh khi co khai", t.cauVua != null && t.cauVua.chu().equals("Cau ra mat muu mo."), t.cauVua));
		thuCau(() -> {
			t.tinhKhi = TinhKhi.THU_THE;
			t.noiLuc(0);
		});
		lam(() -> {
			kiem("doan: tinh khi khong khai thi cau ra mat nhu cu", t.cauVua != null && t.loai.loi.getFirst().contains(t.cauVua), t.cauVua);
			CongTac.dat("thoiquen", true);
			for (int i = 0; i < 20; i++) ThoiQuen.ghi(a.getUUID(), "huong_ne", "trai");
			int trung = 0;
			for (int i = 0; i < 200; i++) if (t.doan(a, "huong_ne").equals(java.util.Optional.of("trai"))) trung++;
			kiem("doan: bat thoiquen thi doan theo tran", trung > 0 && trung < 200, trung + "/200");
			CongTac.dat("thoiquen", false);
			int rong = 0;
			for (int i = 0; i < 50; i++) if (t.doan(a, "huong_ne").isEmpty()) rong++;
			kiem("doan: thoiquen tat thi tra rong", rong == 50, rong + "/50");
			if (cu[0] == null) LoiMoi.PHU.remove(ma);
			else LoiMoi.PHU.put(ma, cu[0]);
			tra[1].run();
			tra[0].run();
			donTran();
		});
		cho(5);
	}

	// ---------- Hải Vương bản 1.5 ----------
	private Vec3 haiGoc = Vec3.ZERO;

	/** Trận mới dưới bể, tính khí cố định. */
	private void haiTran(TinhKhi khi) {
		lam(() -> {
			List.copyOf(SoTran.dang.values()).forEach(Tran::ketThuc);
			danSan();
			moiNguoi(a);
			goiMoi(LoaiBoss.HAI_VUONG);
			a.setPos(be().add(8, 0, 0));
		});
		cho(12);
		lam(() -> {
			t.tinhKhi = khi;
			t.xep.gioThu = 100000;
		});
	}

	/** Boss ở giữa bể (dời ngang bx), a cách 8 khối, boss ra chiêu đã ép dạng. */
	private void haiRa(String chieu, int dang, double bx) {
		a.quen();
		t.cat();
		t.xoaChoang();
		t.boss.setPos(t.nha.x + bx, t.nha.y, t.nha.z);
		a.setPos(t.nha.add(bx + 8, 0, 0));
		a.setDeltaMovement(Vec3.ZERO);
		a.setKnownMovement(Vec3.ZERO);
		haiGoc = a.position();
		t.muc = a;
		t.epBienThe = dang;
		t.raChieu(chieuTen(chieu));
	}

	/** Chiêu khoá chỗ (khoa tick) rồi dời a tới dung; muon là số đòn (-1: từ 1 tới toiDa của bản gốc). */
	private void haiDang(String ten, String chieu, int dang, int khoa, java.util.function.Supplier<Vec3> dung, int doiTick, int muon, double[] chuan) {
		lam(() -> haiRa(chieu, dang, 0));
		cho(khoa);
		lam(() -> a.setPos(dung.get()));
		cho(doiTick);
		lam(() -> {
			if (chuan[0] == 0) chuan[0] = a.nangNhat;
			boolean st = muon == 0 || Math.abs(a.nangNhat - chuan[0]) <= chuan[0] * 0.1;
			kiem("hai: " + ten, t.soTrung == muon && st && t.baoNgan >= 24, "trung " + t.soTrung + ", st " + f(a.nangNhat) + " / " + f(chuan[0]) + ", bao " + t.baoNgan);
		});
		doi("hai: " + ten + ": het chieu", 300, () -> t.ranh());
	}

	private void haiDonLinh() {
		for (Mob m : t.linh.values().stream().map(x -> x.m).toList()) {
			t.linhChet(m);
			m.discard();
		}
	}

	/** Giữ boss ở độ cao dy so với chỗ ra mắt trong n tick, người thử đứng ngang tầm. */
	private void haiGiu(double dy, int n) {
		viec.add(i -> {
			t.boss.setPos(t.nha.x, t.nha.y + dy, t.nha.z);
			a.setPos(t.nha.add(3, dy, 0));
			t.muc = a;
			return i >= n;
		});
	}

	/** Dời a ra cách đường vừa khoá 5 khối (vùng trúng 2,3), về phía giữa bể. Boss quay mặt theo đúng hướng đã khoá. */
	private void haiNe() {
		Vec3 b = t.boss.position();
		Vec3 h = Vec3.directionFromRotation(0, t.boss.getYRot());
		Vec3 ngang = new Vec3(-h.z, 0, h.x);
		if (ngang.dot(t.nha.subtract(b)) < 0) ngang = ngang.scale(-1);
		double doc = Math.clamp(a.position().subtract(b).dot(h), 0, 10);
		Vec3 q = b.add(h.scale(doc)).add(ngang.scale(5));
		a.setPos(q.x, t.nha.y, q.z);
	}

	private String haiChu() {
		return t.cauVua == null ? "im" : t.cauVua.chu();
	}

	private void hai15() {
		Runnable[] tra = new Runnable[2];
		int[] khoi = new int[1];
		lam(() -> {
			DqBoss.LOG.info("[Thu] ===== hai");
			tra[0] = datCong(Map.of("boss15.khung", false, "boss15.ngaunhien", false, "boss15.pha", false, "boss15.choang", true, "boss15.loi", true, "thoiquen", false));
			tra[1] = ThoiQuen.thuBatDau(); // sổ riêng, không đụng dữ liệu thật
			CauHinh.doc();
			khoi[0] = soKhoi();
		});

		// công tắc tắt: báo và kết quả như bản gốc
		haiTran(TinhKhi.THU_THE);
		lam(() -> t.gd = 3);
		Object[][] cu = {{"Lao Đinh Ba", 20}, {"Xoáy Nước", 24}, {"Thuỷ Áp", 64}, {"Cận Vệ San Hô", 24}, {"Kình Nộ", 18}};
		for (Object[] x : cu) {
			String chieu = (String) x[0];
			lam(() -> {
				haiRa(chieu, 2, -6);
				if (chieu.equals("Xoáy Nước")) a.setPos(t.boss.position().add(3, 0, 0));
			});
			cho(3);
			lam(() -> kiem("hai: tat, " + chieu + " bao nhu cu", t.baoDau == (int) x[1], "bao " + t.baoDau));
			if (chieu.equals("Cận Vệ San Hô")) {
				cho(30);
				lam(() -> {
					kiem("hai: tat, goi 2 can ve", t.linh.size() == 2, t.linh.size());
					haiDonLinh();
				});
			}
			doi("hai: tat, " + chieu + " het", 300, () -> t.dang == null);
			cho(20);
			if (!chieu.equals("Cận Vệ San Hô")) lam(() -> kiem("hai: tat, " + chieu + " trung nhu goc", t.soTrung >= 1 && t.soTrung <= (chieu.equals("Kình Nộ") ? 4 : chieu.equals("Lao Đinh Ba") ? 2 : 1), t.soTrung));
		}

		// từng dạng
		lam(() -> {
			CongTac.dat("boss15.khung", true);
			CongTac.dat("boss15.ngaunhien", true);
		});
		haiTran(TinhKhi.THU_THE);
		double[] lao = new double[1];
		haiDang("Thang Mat dung yen trung", "Lao Đinh Ba", 0, 2, () -> haiGoc, 45, 1, lao);
		haiDang("Thang Mat buoc ngang thi thoat", "Lao Đinh Ba", 0, 2, () -> haiGoc.add(0, 0, 4), 45, 0, lao);
		lam(() -> {
			haiRa("Lao Đinh Ba", 1, 0);
			t.cat();
			a.setKnownMovement(new Vec3(0, 0, 0.2));
			t.raChieu(chieuTen("Lao Đinh Ba"));
		});
		cho(45);
		lam(() -> kiem("hai: Don Dau dung boi thi truot", t.soTrung == 0 && t.baoNgan >= 24, t.soTrung));
		lam(() -> {
			haiRa("Lao Đinh Ba", 1, 0);
			t.cat();
			a.setKnownMovement(new Vec3(0, 0, 0.2));
			t.raChieu(chieuTen("Lao Đinh Ba"));
		});
		cho(2);
		lam(() -> a.setPos(haiGoc.add(0, 0, 3)));
		cho(43);
		lam(() -> kiem("hai: Don Dau boi tiep thi trung mot lan", t.soTrung == 1, t.soTrung));
		lam(() -> t.gd = 2);
		haiDang("Hai Loat dung yen trung mot lan", "Lao Đinh Ba", 2, 2, () -> haiGoc, 60, 1, lao);
		haiDang("Hai Loat ra xa thi thoat", "Lao Đinh Ba", 2, 2, () -> haiGoc.add(0, 0, 7), 60, 0, lao);

		double[] xoay = new double[1];
		for (int dang = 0; dang < 3; dang++) {
			haiDang("Xoay " + dang + " o ngoai thi thoat", "Xoáy Nước", dang, 2, () -> haiGoc, 100, 0, xoay);
			haiDang("Xoay " + dang + " o trong trung mot lan", "Xoáy Nước", dang, 2, () -> t.boss.position().add(3, 0, 0), 100, 1, xoay);
		}
		lam(() -> haiRa("Xoáy Nước", 1, 0));
		cho(55);
		lam(() -> a.setDeltaMovement(Vec3.ZERO));
		cho(6);
		lam(() -> kiem("hai: Doi Dong ngung hut giua chung", a.getDeltaMovement().lengthSqr() == 0, a.getDeltaMovement()));
		cho(14);
		lam(() -> kiem("hai: Doi Dong hut lai, chua no o tick goc", a.getDeltaMovement().x < 0 && t.soTrung == 0, a.getDeltaMovement()));
		doi("hai: Doi Dong het", 200, () -> t.ranh());
		lam(() -> haiRa("Xoáy Nước", 2, 0));
		cho(40);
		lam(() -> kiem("hai: Xoay Xien co luc troi vong", Math.abs(a.getDeltaMovement().z) > 0.05, a.getDeltaMovement()));
		doi("hai: Xoay Xien het", 200, () -> t.ranh());

		double[] ap = new double[1];
		lam(() -> moiNguoi(a));
		haiDang("Bong Thuong ngoai bong trung", "Thuỷ Áp", 0, 3, () -> haiGoc, 70, 1, ap);
		haiDang("Bong Thuong trong bong thi thoat", "Thuỷ Áp", 0, 3, () -> HaiVuong.rieng(t).vong.get(0), 70, 0, ap);
		haiDang("Bong Noi trong bong thi thoat", "Thuỷ Áp", 1, 3, () -> HaiVuong.rieng(t).vong.get(1), 70, 0, ap);
		lam(() -> {
			List<Vec3> v = HaiVuong.rieng(t).vong;
			kiem("hai: Bong Noi khac do cao", Math.abs(v.get(0).y - v.get(1).y) > 2, v);
		});
		haiDang("Bong Noi ngoai bong trung", "Thuỷ Áp", 1, 3, () -> haiGoc, 70, 1, ap);
		haiDang("Bong rong trung mot lan", "Thuỷ Áp", 2, 3, () -> HaiVuong.rieng(t).rong, 70, 1, ap);
		haiDang("Bong that trong dang Gia thi thoat", "Thuỷ Áp", 2, 3, () -> HaiVuong.rieng(t).vong.get(0), 70, 0, ap);
		lam(() -> t.gd = 1);
		lam(() -> haiRa("Thuỷ Áp", 2, 0));
		cho(3);
		lam(() -> kiem("hai: giai doan 1 khong co bong rong", HaiVuong.rieng(t).rong == null, String.valueOf(HaiVuong.rieng(t).rong)));
		doi("hai: Thuy Ap gd1 het", 200, () -> t.ranh());

		for (int dang = 0; dang < 3; dang++) {
			int d0 = dang;
			lam(() -> {
				haiRa("Cận Vệ San Hô", d0, 0);
				a.setPos(t.boss.position().add(4, 0, 0));
				a.setYRot(90);
			});
			cho(26);
			lam(() -> {
				List<Mob> m = t.linh.values().stream().map(x -> x.m).toList();
				boolean dung = m.size() == 2 && t.baoNgan >= 24 && t.soTrung == 0;
				if (dung && d0 == 1) dung = (m.get(0).getZ() - t.boss.getZ()) * (m.get(1).getZ() - t.boss.getZ()) < 0;
				if (dung && d0 == 2) dung = m.stream().allMatch(x -> x.position().distanceTo(a.position()) > 4.5 && x.getX() > a.getX() + 4);
				kiem("hai: Can Ve dang " + d0, dung, m.size() + " " + m.stream().map(x -> x.position().subtract(t.nha).toString()).toList());
				haiDonLinh();
			});
			doi("hai: Can Ve het " + d0, 100, () -> t.ranh());
		}

		// Kình Nộ: báo 24, mỗi lượt 45 tick
		lam(() -> t.gd = 3);
		for (int dang = 0; dang < 3; dang++) {
			int d0 = dang;
			lam(() -> haiRa("Kình Nộ", d0, -6));
			cho(200);
			lam(() -> kiem("hai: Kinh No dang " + d0 + " dung tren duong trung khong qua 4", t.soTrung >= 1 && t.soTrung <= 4 && t.baoNgan >= 24, t.soTrung + ", bao " + t.baoNgan));
			doi("hai: Kinh No het " + d0, 100, () -> t.ranh());
			lam(() -> haiRa("Kình Nộ", d0, -6));
			for (int luot = 0; luot < 4; luot++) {
				cho(luot == 0 ? 4 : 45);
				// Con Thoi: lượt chẵn đi lại đúng đường lượt lẻ, người đã né thì đứng yên, không bơi về đường cũ
				if (d0 != 1 || luot % 2 == 0) lam(this::haiNe);
			}
			cho(60);
			lam(() -> kiem("hai: Kinh No dang " + d0 + (d0 == 1 ? " ne luot le roi khong boi lai duong cu thi thoat" : " ne sau khi khoa thi thoat"), t.soTrung == 0, t.soTrung));
			doi("hai: Kinh No ne het " + d0, 100, () -> t.ranh());
		}
		Vec3[] p = new Vec3[3];
		lam(() -> {
			haiRa("Kình Nộ", 1, -10);
			p[0] = t.boss.position();
		});
		cho(44);
		lam(() -> p[1] = t.boss.position());
		cho(45);
		lam(() -> {
			p[2] = t.boss.position();
			kiem("hai: Con Thoi luot chan di nguoc", p[2].subtract(p[1]).dot(p[1].subtract(p[0])) < 0, p[0] + " " + p[1] + " " + p[2]);
		});
		doi("hai: Con Thoi het", 200, () -> t.ranh());
		lam(() -> {
			moiNguoi(a, b);
			b.setPos(t.nha.add(0, 0, 8));
		});
		cho(12);
		ServerPlayer[] dau = new ServerPlayer[1];
		lam(() -> {
			haiRa("Kình Nộ", 2, -6);
			b.setPos(t.nha.add(-6, 0, 8));
		});
		cho(10);
		lam(() -> dau[0] = t.muc);
		cho(45);
		lam(() -> kiem("hai: Doi Nguoi moi luot nham nguoi khac", dau[0] != null && t.muc != null && t.muc != dau[0], t.muc == a));
		doi("hai: Doi Nguoi het", 200, () -> t.ranh());

		// đòn giả hai chiều
		for (String[] x : new String[][] {{"Lao Đinh Ba", "Xoáy Nước"}, {"Xoáy Nước", "Lao Đinh Ba"}}) {
			haiTran(TinhKhi.MUU_MO);
			lam(() -> {
				t.gd = 2;
				t.nhuThu = 1;
				a.quen();
				t.epBienThe = 0;
				for (int i = 0; i < 200 && (t.giaThat == null || !t.chieuDang.ten().equals(x[0])); i++) {
					t.cat();
					t.muc = a;
					t.raChieu(null);
				}
				kiem("hai: rut duoc don gia " + x[0], t.giaThat != null && t.chieuDang.ten().equals(x[0]), t.chieuDang.ten());
				t.nhuThu = 0;
			});
			cho(14);
			lam(() -> kiem("hai: don gia " + x[0] + " khong ai mat mau", a.trung == 0 && t.soTrung == 0, a.trung));
			doi("hai: sau don gia la " + x[1], 40, () -> t.giaThat == null && t.chieuDang.ten().equals(x[1]));
			cho(3);
			lam(() -> kiem("hai: chieu that sau " + x[0] + " gia bao du", t.baoNgan >= 24, t.baoNgan));
			doi("hai: don that het", 200, () -> t.ranh());
		}

		// khoảng thở
		lam(() -> CongTac.dat("boss15.pha", true));
		haiTran(TinhKhi.HUNG_HANG);
		lam(() -> t.gd = 3);
		Object[][] tho = {{"Xoáy Nước", 80}, {"Thuỷ Áp", 60}, {"Kình Nộ", 120}, {"Lao Đinh Ba", 0}};
		for (Object[] x : tho) {
			lam(() -> haiRa((String) x[0], 0, 0));
			doi("hai: tho: chieu xong " + x[0], 300, () -> t.dang == null);
			lam(() -> kiem("hai: tho sau " + x[0], t.choangTho == (int) x[1], t.choangTho));
			doi("hai: tho: het", 300, () -> t.ranh() && t.choangTho == 0);
		}
		lam(() -> {
			t.tinhKhi = TinhKhi.THU_THE;
			haiRa("Xoáy Nước", 0, 0);
		});
		doi("hai: tho Day Lang: chieu xong", 300, () -> t.dang == null);
		lam(() -> kiem("hai: Day Lang tho dai them 1 giay", t.choangTho == 100, t.choangTho));

		// cách phá: kéo vua lên nước nông
		haiTran(TinhKhi.THU_THE);
		lam(() -> CongTac.dat("boss15.pha", false));
		haiGiu(8, 340);
		lam(() -> {
			kiem("hai: pha: cong tac tat thi ngoc khong tat", HaiVuong.rieng(t).tat == 0, HaiVuong.rieng(t).tat);
			HaiVuong.rieng(t).tat = 4;
			t.muc = a;
			t.epBienThe = 0;
			t.raChieu(chieuTen("Thuỷ Áp"));
		});
		haiGiu(8, 75);
		lam(() -> {
			kiem("hai: pha: cong tac tat thi Thuy Ap khong bi huy", t.choang == 0, t.choang);
			HaiVuong.rieng(t).tat = 0;
			CongTac.dat("boss15.pha", true);
		});
		haiGiu(8, 90);
		lam(() -> kiem("hai: pha: 4 giay o nuoc nong tat mot vien", HaiVuong.rieng(t).tat == 1, HaiVuong.rieng(t).tat));
		haiGiu(0, 95);
		lam(() -> {
			kiem("hai: pha: chim lai thi vien sang lai", HaiVuong.rieng(t).tat == 0, HaiVuong.rieng(t).tat);
			t.xep.gioThu += 1000;
			t.cauVua = null;
		});
		haiGiu(8, 175);
		lam(() -> kiem("hai: pha: vien thu hai tat thi nham va noi", HaiVuong.rieng(t).tat == 2 && haiChu().startsWith("{ten} cứ dụ"), HaiVuong.rieng(t).tat + " " + haiChu()));
		// thiếu viên: không choáng
		lam(() -> {
			HaiVuong.rieng(t).tat = 3;
			HaiVuong.rieng(t).len = 0;
			t.muc = a;
			t.raChieu(chieuTen("Thuỷ Áp"));
		});
		haiGiu(8, 70);
		lam(() -> {
			kiem("hai: pha: thieu vien thi khong choang", t.choang == 0 && t.dang == null, t.choang + ", chieu xong " + (t.dang == null));
			t.xoaChoang(); // khoảng thở sau Thuỷ Áp còn đang chạy thì chiêu kế không tick
			HaiVuong.rieng(t).tat = 4;
			t.cat();
			t.muc = a;
			t.raChieu(chieuTen("Thuỷ Áp"));
		});
		haiGiu(0, 70);
		lam(() -> {
			kiem("hai: pha: Thuy Ap duoi lop bot la Thuy Ap thuong", t.choang == 0 && t.dang == null, t.choang + ", chieu xong " + (t.dang == null));
			t.xoaChoang();
		});
		haiGiu(8, 340);
		lam(() -> {
			kiem("hai: pha: ngoc tat het", HaiVuong.rieng(t).tat == 4, HaiVuong.rieng(t).tat);
			t.cat();
			t.xoaChoang();
			a.quen();
			t.xep.gioThu += 1000;
			t.cauVua = null;
			t.muc = a;
			t.raChieu(null);
			kiem("hai: pha: chieu ke la Thuy Ap", t.chieuDang.ten().equals("Thuỷ Áp"), t.chieuDang.ten());
		});
		haiGiu(8, 66);
		lam(() -> {
			kiem("hai: pha: choang 6 giay, khong ai trung", t.choang > 100 && t.choang <= 120 && t.soTrung == 0, t.choang + ", trung " + t.soTrung);
			kiem("hai: pha: loi luc bi pha", haiChu().startsWith("Nước ở đây"), haiChu());
		});
		lam(() -> a.setPos(t.nha.add(3, 0, 0)));
		doi("hai: pha: het choang", 200, () -> t.choang == 0);
		cho(30);
		lam(() -> kiem("hai: pha: chim ve day, ngoc sang lai", HaiVuong.rieng(t).tat == 0 && t.boss.getY() < t.nha.y + 3, HaiVuong.rieng(t).tat + ", " + f(t.boss.getY() - t.nha.y)));
		lam(() -> {
			t.xoaChoang();
			t.cat();
			HaiVuong.rieng(t).tat = 4;
			HaiVuong.rieng(t).sauPha = false;
			HaiVuong.rieng(t).chim = 0;
			t.xep.gioThu += 1000;
			t.cauVua = null;
			t.muc = a;
			t.raChieu(chieuTen("Thuỷ Áp"));
		});
		haiGiu(8, 66);
		lam(() -> {
			kiem("hai: pha: lan hai noi cau khac", t.choang > 0 && haiChu().startsWith("Lại lên chỗ nông"), haiChu());
			kiem("hai: pha: khong khoi nao cua san bi doi", soKhoi() == khoi[0], soKhoi() + " / " + khoi[0]);
		});

		// Lời Đoán và thói quen
		haiTran(TinhKhi.THU_THE);
		lam(() -> {
			CongTac.dat("boss15.pha", false);
			CongTac.dat("thoiquen", true);
			for (int i = 0; i < 20; i++) ThoiQuen.ghi(a.getUUID(), "huong_ne", "trai");
			t.epDoan = true;
			t.xep.gioThu += 1000;
			t.loiVua = null;
			haiRa("Lao Đinh Ba", 0, 0);
		});
		cho(2);
		lam(() -> {
			String thay = t.loiVua == null ? "im" : t.loiVua.getString();
			kiem("hai: cau 7 dung ten", thay.contains(a.getGameProfile().name() + " sẽ bơi sang"), thay);
			a.setPos(haiGoc.add(0, 0, 3)); // quay mặt về -x thì bên trái là +z
		});
		cho(45);
		lam(() -> {
			kiem("hai: Don Dau ve ben trai trung nguoi ne trai", t.soTrung == 1, t.soTrung);
			t.xep.gioThu += 1000;
			t.cauVua = null;
			haiRa("Lao Đinh Ba", 0, 0);
		});
		cho(2);
		lam(() -> {
			t.xep.gioThu += 1000;
			a.setPos(haiGoc.add(0, 0, -3));
		});
		doi("hai: doan sai: chieu xong", 200, () -> t.dang == null);
		cho(2);
		lam(() -> kiem("hai: ne huong khac thi nhan doan sai", haiChu().startsWith("Ngươi rẽ ngược dòng"), haiChu()));
		lam(() -> haiRa("Cận Vệ San Hô", 0, 0));
		cho(26);
		lam(() -> {
			kiem("hai: Can Ve hien phia hay ne", t.linh.values().stream().allMatch(x -> x.m.getZ() > haiGoc.z + 2) && t.linh.size() == 2, t.linh.values().stream().map(x -> x.m.position().subtract(haiGoc).toString()).toList());
			haiDonLinh();
			for (int i = 0; i < 20; i++) ThoiQuen.ghi(a.getUUID(), "moc_thuoc", "t4");
			a.setHealth(8);
			t.chieuTruoc = null;
			HaiVuong.rieng(t).choDoi = 0;
			Chieu goc = chieuTen("Lao Đinh Ba");
			List<String> ra = new ArrayList<>();
			for (int i = 0; i < 5; i++) ra.add(HaiVuong.doiChieu(t, goc).ten());
			kiem("hai: Xoay Nuoc khi sap cham moc, toi da 1 trong 4 chieu", ra.equals(List.of("Xoáy Nước", "Lao Đinh Ba", "Lao Đinh Ba", "Lao Đinh Ba", "Xoáy Nước")), ra);
			a.setHealth(a.getMaxHealth());
		});
		cho(2);
		thuCau(() -> t.noiDoan(a, "guc_dau", "co", 3));
		lam(() -> kiem("hai: mot nguoi khong dung cau can hai nguoi", t.loiVua == null, haiChu()));
		// bong bóng gần nhất: ghi mẫu rồi dùng
		lam(() -> {
			t.gd = 1;
			haiRa("Thuỷ Áp", 0, 0);
		});
		cho(3);
		lam(() -> {
			Vec3 gan = HaiVuong.rieng(t).vong.stream().min(java.util.Comparator.comparingDouble(v -> v.distanceTo(haiGoc))).orElseThrow();
			a.setPos(gan);
		});
		doi("hai: ghi mau: chieu xong", 200, () -> t.dang == null);
		lam(() -> {
			kiem("hai: chui bong gan nhat thi ghi mau", ThoiQuen.soMau(a.getUUID(), "bong_gan", "co") == 1, ThoiQuen.soMau(a.getUUID(), "bong_gan", "co") + " co, " + ThoiQuen.soMau(a.getUUID(), "bong_gan", "khong") + " khong");
			for (int i = 0; i < 19; i++) ThoiQuen.ghi(a.getUUID(), "bong_gan", "co");
			t.gd = 2;
			t.xep.gioThu += 1000;
			t.loiVua = null;
			haiRa("Thuỷ Áp", 0, 0);
		});
		cho(3);
		lam(() -> {
			Vec3 rong = HaiVuong.rieng(t).rong;
			String thay = t.loiVua == null ? "im" : t.loiVua.getString();
			kiem("hai: bong rong dat gan nguoi hay chon gan nhat", rong != null && HaiVuong.rieng(t).vong.stream().allMatch(v -> v.distanceTo(haiGoc) > rong.distanceTo(haiGoc)), String.valueOf(rong));
			kiem("hai: cau 14 dung so", thay.contains("bong bóng gần nhất 20 lần"), thay);
			CongTac.dat("thoiquen", false);
		});

		// câu ra mắt theo tính khí
		haiTran(TinhKhi.THU_THE);
		Object[][] raMat = {{TinhKhi.HUNG_HANG, "Nước đã quá", "Đáy đã gần"}, {TinhKhi.MUU_MO, "Kẻ thông minh", "Cứ nhìn mặt nước"}, {TinhKhi.THU_THE, "Đại dương", "Cứ đánh"}};
		for (Object[] x : raMat) {
			thuCau(() -> {
				t.tinhKhi = (TinhKhi) x[0];
				t.noiLuc(0);
			});
			lam(() -> {
				String chu = haiChu().replaceFirst("^\\[tiêu-đề]", "");
				kiem("hai: cau ra mat khop " + x[0], chu.startsWith((String) x[1]) || chu.startsWith((String) x[2]), chu);
			});
		}
		lam(() -> {
			tra[1].run();
			tra[0].run();
			donTran();
		});
		cho(5);
	}

	// ---------- Pharaoh bản 1.5 ----------
	private Vec3 phrGoc = Vec3.ZERO;

	/** Trận mới, giai đoạn 2, tính khí cố định, boss đứng yên; hai = có thêm b. */
	private void phrTran(TinhKhi khi, boolean hai) {
		lam(() -> {
			List.copyOf(SoTran.dang.values()).forEach(Tran::ketThuc);
			danSan();
			if (hai) moiNguoi(a, b);
			else moiNguoi(a);
			goiMoi(LoaiBoss.PHARAOH);
		});
		cho(12);
		lam(() -> {
			t.tinhKhi = khi;
			t.gd = 2;
			t.boss.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
			t.xep.gioThu = 100000;
			Pharaoh.rieng(t).ngoai = null;
		});
	}

	/** a đứng cách boss 8 khối, boss ra chiêu đã ép dạng. */
	private void phrRa(String chieu, int dang) {
		a.quen();
		b.quen();
		t.cat();
		t.boss.setPos(t.nha.x, t.nha.y, t.nha.z);
		a.setPos(t.boss.position().add(8, 0, 0));
		phrGoc = a.position();
		t.xoaChoang();
		t.muc = a;
		t.epBienThe = dang;
		t.raChieu(chieuTen(chieu));
	}

	/** Sau khoa tick thì dời a tới dung; muon là số đòn. chuan giữ sát thương của bản gốc. */
	private void phrDang(String ten, String chieu, int dang, int khoa, java.util.function.Supplier<Vec3> dung, int doiTick, int muon, double[] chuan) {
		lam(() -> phrRa(chieu, dang));
		cho(khoa);
		lam(() -> a.setPos(dung.get()));
		cho(doiTick);
		lam(() -> {
			if (chuan[0] == 0) chuan[0] = a.nangNhat;
			boolean st = muon == 0 || Math.abs(a.nangNhat - chuan[0]) <= chuan[0] * 0.1;
			kiem("phr: " + ten, t.soTrung == muon && st && t.baoNgan >= 24, "trung " + t.soTrung + ", st " + f(a.nangNhat) + " / " + f(chuan[0]) + ", bao " + t.baoNgan);
		});
		doi("phr: " + ten + ": het chieu", 400, () -> t.ranh());
		cho(5);
	}

	private net.minecraft.world.InteractionResult phrCham(int phien, boolean chuotPhai) {
		Entity x = Pharaoh.rieng(t).phien.get(phien).cham;
		return chuotPhai ? UseEntityCallback.EVENT.invoker().interact(a, w, InteractionHand.MAIN_HAND, x, new EntityHitResult(x))
			: net.fabricmc.fabric.api.event.player.AttackEntityCallback.EVENT.invoker().interact(a, w, InteractionHand.MAIN_HAND, x, null);
	}

	private String phrLoi() {
		return t.loiVua == null ? "im" : t.loiVua.getString();
	}

	private void phrXoaLoi() {
		t.xep.gioThu += 1000;
		t.cauVua = null;
		t.loiVua = null;
	}

	private void phr15() {
		Runnable[] tra = new Runnable[2];
		lam(() -> {
			DqBoss.LOG.info("[Thu] ===== phr");
			tra[0] = datCong(Map.of("boss15.khung", false, "boss15.ngaunhien", false, "boss15.pha", false, "boss15.choang", true, "boss15.loi", true, "thoiquen", false));
			tra[1] = ThoiQuen.thuBatDau(); // sổ riêng, không đụng dữ liệu thật
			CauHinh.doc();
		});

		// công tắc tắt: chiêu gốc, số tick báo cũ
		phrTran(TinhKhi.THU_THE, false);
		for (String chieu : new String[] {"Lốc Cát", "Cát Lún", "Lời Nguyền Xác Ướp", "Vệ Binh Lăng Mộ", "Đao Mặt Trời"}) {
			lam(() -> phrRa(chieu, 2));
			cho(60);
			lam(() -> kiem("phr: tat, " + chieu + " bao nhu cu", t.bienThe(3) == 0 && t.baoDau == BAO_CU.get(chieu), "bao " + t.baoDau));
			doi("phr: tat, " + chieu + " het", 400, () -> t.ranh());
			lam(() -> {
				if (chieu.equals("Cát Lún")) kiem("phr: tat, Cat Lun trung mot lan", t.soTrung == 1, t.soTrung);
				if (chieu.equals("Lời Nguyền Xác Ướp")) kiem("phr: tat, Loi Nguyen trung mot lan", t.soTrung == 1, t.soTrung);
				if (chieu.equals("Vệ Binh Lăng Mộ")) kiem("phr: tat, ba ve binh", t.linh.size() == 3, t.linh.size());
				thoDonMa();
				kiem("phr: tat, " + chieu + " khong tho, khong phien", t.choangTho == 0 && Pharaoh.rieng(t).phien == null, t.choangTho);
			});
		}

		// từng dạng
		lam(() -> {
			CongTac.dat("boss15.khung", true);
			CongTac.dat("boss15.ngaunhien", true);
		});
		double[] lun = new double[1];
		phrTran(TinhKhi.THU_THE, false);
		phrDang("Lun Mot Ho dung yen trung mot lan", "Cát Lún", 0, 2, () -> phrGoc, 90, 1, lun);
		phrDang("Lun Mot Ho chay ra ngoai thi thoat", "Cát Lún", 0, 2, () -> phrGoc.add(0, 0, 6), 90, 0, lun);
		phrDang("Lun Hai Ho dung khe giua thi thoat", "Cát Lún", 1, 2, () -> phrGoc, 90, 0, lun);
		phrDang("Lun Hai Ho dung trong ho trung mot lan", "Cát Lún", 1, 2, () -> phrGoc.add(0, 0, 3), 90, 1, lun);
		phrDang("Lun Muon trung mot lan", "Cát Lún", 2, 2, () -> phrGoc, 110, 1, lun);
		lam(() -> kiem("phr: Lun Muon bao 44", t.baoNgan == 44, t.baoNgan));
		double[] loc = new double[1];
		int[] so = new int[1];
		lam(() -> phrRa("Lốc Cát", 1));
		cho(2);
		lam(() -> a.setPos(t.nha));
		cho(160);
		lam(() -> kiem("phr: Loc Tuan dung sat boss thi thoat", t.soTrung == 0 && t.baoNgan >= 24, t.soTrung + ", bao " + t.baoNgan));
		lam(() -> phrRa("Lốc Cát", 1));
		cho(2);
		lam(() -> a.setPos(t.nha.add(5, 0, 0)));
		cho(160);
		lam(() -> {
			so[0] = t.soTrung;
			kiem("phr: Loc Tuan dung tren duong vong thi trung", so[0] >= 1 && so[0] <= 4, so[0]);
		});
		phrDang("Loc Tuan dung xa thi thoat", "Lốc Cát", 1, 2, () -> phrGoc.add(6, 0, 0), 160, 0, loc);
		lam(() -> phrRa("Lốc Cát", 0));
		cho(160);
		lam(() -> kiem("phr: Loc Duoi trung nguoi dung yen", t.soTrung >= 1 && t.soTrung <= 6 && t.baoNgan >= 24, t.soTrung));

		double[] nguyen = new double[1];
		phrTran(TinhKhi.THU_THE, false);
		phrDang("Deo Nguyen dung yen trung mot lan", "Lời Nguyền Xác Ướp", 0, 2, () -> phrGoc, 100, 1, nguyen);
		phrDang("Deo Nguyen khoa xong ne ra thi thoat", "Lời Nguyền Xác Ướp", 0, 56, () -> phrGoc.add(0, 0, 8), 50, 0, nguyen);
		lam(() -> {
			phrRa("Lời Nguyền Xác Ướp", 1);
			kiem("phr: mot minh khong co Truyen Tay", Pharaoh.rieng(t).dang == 0, Pharaoh.rieng(t).dang);
			phrRa("Lời Nguyền Xác Ướp", 2);
			kiem("phr: mot minh khong co Day Nguyen", Pharaoh.rieng(t).dang == 0, Pharaoh.rieng(t).dang);
		});
		phrTran(TinhKhi.THU_THE, true);
		lam(() -> {
			phrRa("Lời Nguyền Xác Ướp", 1);
			b.setPos(phrGoc.add(0, 0, 2));
		});
		cho(2);
		lam(() -> {
			Pharaoh.rieng(t).mang.clear();
			Pharaoh.rieng(t).mang.add(a);
		});
		cho(30);
		lam(() -> {
			kiem("phr: Truyen Tay nhay sang nguoi gan", Pharaoh.rieng(t).mang.equals(List.of(b)), Pharaoh.rieng(t).mang.size());
			a.setPos(phrGoc.add(0, 0, -12));
		});
		cho(70);
		lam(() -> kiem("phr: Truyen Tay chi nguoi nhan an don, mot lan", a.trung == 0 && b.trung == 1 && t.baoNgan >= 24, a.trung + "/" + b.trung));
		lam(() -> {
			phrRa("Lời Nguyền Xác Ướp", 2);
			b.setPos(phrGoc.add(0, 0, 10));
		});
		cho(100);
		lam(() -> kiem("phr: Day Nguyen xa tren 7 khoi thi thoat ca hai", a.trung == 0 && b.trung == 0 && t.ranh(), a.trung + "/" + b.trung));
		lam(() -> {
			phrRa("Lời Nguyền Xác Ướp", 2);
			b.setPos(phrGoc.add(0, 0, 2));
		});
		cho(100);
		lam(() -> kiem("phr: Day Nguyen dung gan thi moi nguoi mot lan", a.trung == 1 && b.trung == 1 && t.baoNgan >= 24, a.trung + "/" + b.trung + ", bao " + t.baoNgan));

		// Vệ Binh hai dạng, vệ binh cuối ngã thì thở
		lam(() -> CongTac.dat("boss15.pha", true));
		for (int dang = 0; dang < 2; dang++) {
			int d0 = dang;
			phrTran(TinhKhi.THU_THE, false);
			lam(() -> phrRa("Vệ Binh Lăng Mộ", d0));
			cho(26); // kiểm ngay lúc mọc, trước khi vệ binh đi xa
			lam(() -> {
				List<Mob> ds = t.linh.values().stream().map(x -> x.m).toList();
				boolean dung = ds.size() == 3 && t.baoNgan >= 24;
				if (d0 == 0) dung &= ds.stream().allMatch(m -> Math.abs(m.position().subtract(phrGoc).horizontalDistance() - 4) < 1.5);
				else dung &= ds.stream().allMatch(m -> Math.abs(m.getX() - t.boss.getX() - 3) < 1);
				kiem("phr: Ve Binh dang " + d0, dung, ds.stream().map(m -> f(m.getX() - t.boss.getX()) + "," + f(m.getZ() - t.boss.getZ())).toList());
				phrXoaLoi();
				thoDonMa();
				kiem("phr: ve binh cuoi nga thi tho 80, dang " + d0, t.choangTho == 80, t.choangTho);
			});
			cho(2);
			lam(() -> kiem("phr: loi tho Ve Binh", phrLoi().contains("Vệ binh thì trẫm còn nhiều"), phrLoi()));
		}

		double[] dao = new double[1];
		phrTran(TinhKhi.THU_THE, false);
		for (int dang = 1; dang <= 2; dang++) {
			int d0 = dang;
			lam(() -> phrRa("Đao Mặt Trời", d0));
			cho(2);
			lam(() -> a.setPos(t.boss.position().add(5, 0, 0)));
			cho(160);
			lam(() -> kiem("phr: Dao dang " + d0 + " trong tam trung khong qua hai lan", t.soTrung >= 1 && t.soTrung <= 2 && t.baoNgan >= 24, t.soTrung + ", bao " + t.baoNgan));
			phrDang("Dao dang " + d0 + " ngoai tam thi thoat", "Đao Mặt Trời", d0, 2, () -> phrGoc.add(6, 0, 0), 160, 0, dao);
		}

		// khoảng thở theo chiêu và tính khí
		Object[][] tho = {{TinhKhi.THU_THE, "Đao Mặt Trời", 100}, {TinhKhi.THU_THE, "Cát Lún", 60}, {TinhKhi.THU_THE, "Lốc Cát", 0}, {TinhKhi.HUNG_HANG, "Cát Lún", 80}};
		for (Object[] x : tho) {
			phrTran((TinhKhi) x[0], false);
			lam(() -> {
				phrXoaLoi();
				phrRa((String) x[1], 0);
				// xa quá tầm Đao: không có câu dính đòn chen trước câu thở
				if (x[1].equals("Đao Mặt Trời")) a.setPos(phrGoc.add(6, 0, 0));
			});
			doi("phr: tho: chieu xong", 300, () -> t.dang == null);
			lam(() -> kiem("phr: tho sau " + x[1] + " " + x[0], t.choangTho == (int) x[2], t.choangTho));
			if (x[1].equals("Đao Mặt Trời")) lam(() -> kiem("phr: loi tho Dao", phrLoi().contains("mặt trời cũng phải nghỉ"), phrLoi()));
		}

		// đòn giả Thánh Chỉ Suông
		phrTran(TinhKhi.MUU_MO, false);
		lam(() -> {
			t.nhuThu = 1;
			a.quen();
			t.epBienThe = 0;
			for (int i = 0; i < 60 && t.giaThat == null; i++) {
				t.cat();
				t.muc = a;
				t.raChieu(null);
			}
			kiem("phr: rut duoc Thanh Chi Suong", t.giaThat != null && t.chieuDang.ten().equals("Cát Lún"), t.chieuDang.ten());
			t.nhuThu = 0;
		});
		cho(14);
		lam(() -> kiem("phr: dang gia khong ai mat mau", a.trung == 0 && t.soTrung == 0, a.trung));
		doi("phr: sau don gia la Loi Nguyen", 40, () -> t.giaThat == null && t.chieuDang.ten().equals("Lời Nguyền Xác Ướp"));
		cho(60);
		lam(() -> kiem("phr: chieu that bao du", t.baoNgan >= 24, t.baoNgan));

		// Xoá tên vua
		String[] khoi = new String[1];
		phrTran(TinhKhi.HUNG_HANG, false);
		lam(() -> {
			khoi[0] = String.valueOf(soKhoi());
			var r = Pharaoh.rieng(t);
			kiem("phr: ba phien cach giua 8 den 10 khoi", r.phien != null && r.phien.stream().allMatch(x -> x.c.subtract(t.nha).horizontalDistance() > 7.9 && x.c.subtract(t.nha).horizontalDistance() < 10.1), r.phien == null ? "khong" : r.phien.size());
			kiem("phr: chua xung danh thi bam nhu thuong", phrCham(0, false) == net.minecraft.world.InteractionResult.PASS, r.mo);
			t.muc = a;
			t.raChieu(Pharaoh.XUNG);
		});
		cho(2);
		lam(() -> kiem("phr: xung du ba danh du vua co cau khac", phrLoi().contains("Mặt Trời") && phrLoi().contains("Sóng Cát") && phrLoi().contains("Con Mắt") && phrLoi().contains("Nhớ lấy tên trẫm"), phrLoi()));
		doi("phr: mo luot cham", 80, () -> Pharaoh.rieng(t).mo);
		lam(() -> {
			phrXoaLoi();
			var r = Pharaoh.rieng(t);
			phrCham(r.thuTu[1], false);
			kiem("phr: cham sai thi tat, khong choang", r.mo && r.tiep == 0 && r.sai == 1 && t.choang == 0 && a.trung == 0, r.tiep + "/" + r.sai);
		});
		cho(2);
		lam(() -> kiem("phr: loi cham sai", phrLoi().contains("Đọc sai tên vua"), phrLoi()));
		cho(12);
		lam(() -> phrCham(Pharaoh.rieng(t).thuTu[0], false));
		cho(12);
		lam(() -> {
			phrXoaLoi();
			phrCham(Pharaoh.rieng(t).thuTu[1], true);
		});
		cho(2);
		lam(() -> kiem("phr: loi phien thu hai", phrLoi().contains("Ai dạy ngươi"), phrLoi()));
		cho(12);
		lam(() -> {
			phrXoaLoi();
			var r = Pharaoh.rieng(t);
			phrCham(r.thuTu[2], false);
			kiem("phr: dung thu tu thi choang 80", t.choang == 80 && !r.mo, t.choang);
		});
		cho(2);
		lam(() -> {
			kiem("phr: loi bi xoa ten", phrLoi().contains("trả lại đây"), phrLoi());
			kiem("phr: khong khoi nao cua san bi doi", khoi[0].equals(String.valueOf(soKhoi())), soKhoi());
		});
		doi("phr: het choang", 120, () -> t.choang == 0);
		lam(() -> {
			t.muc = a;
			t.raChieu(Pharaoh.XUNG);
		});
		doi("phr: mo luot cham lan nua", 80, () -> Pharaoh.rieng(t).mo);
		lam(() -> phrCham(Pharaoh.rieng(t).thuTu[1], false));
		cho(12);
		lam(() -> {
			phrCham(Pharaoh.rieng(t).thuTu[2], false);
			kiem("phr: sai lan hai thi dong luot", !Pharaoh.rieng(t).mo && t.choang == 0, Pharaoh.rieng(t).sai);
		});
		cho(30);
		lam(() -> {
			t.demChieu = Pharaoh.rieng(t).moc + 5;
			t.nghi = 1000;
			t.thu = false;
		});
		doi("phr: du 5 chieu thi tu xung danh", 40, () -> t.chieuDang != null && t.chieuDang.ten().equals("Xưng Danh") && t.dang != null);
		lam(() -> {
			t.thu = true;
			t.cat();
			CongTac.dat("boss15.pha", false);
		});
		cho(5);
		lam(() -> kiem("phr: pha tat thi khong con phien", Pharaoh.rieng(t).phien == null && !Pharaoh.rieng(t).mo, Pharaoh.rieng(t).mo));

		// tính khí và câu ra mắt
		phrTran(TinhKhi.THU_THE, true);
		Object[][] raMat = {{TinhKhi.HUNG_HANG, "Quỳ xuống", "Cát đã nhận"}, {TinhKhi.MUU_MO, "Trẫm cấm các ngươi", "đứng ngoài phán quyết"}, {TinhKhi.THU_THE, "Trẫm không đứng", "Cứ dâng lễ"}};
		for (Object[] x : raMat) {
			thuCau(() -> {
				t.tinhKhi = (TinhKhi) x[0];
				t.noiLuc(0);
			});
			lam(() -> kiem("phr: cau ra mat khop " + x[0], t.cauVua != null && (t.cauVua.chu().contains((String) x[1]) || t.cauVua.chu().contains((String) x[2])), t.cauVua));
		}
		lam(() -> {
			t.tinhKhi = TinhKhi.MUU_MO;
			Pharaoh.rieng(t).ngoai = a.getUUID();
			phrRa("Lời Nguyền Xác Ướp", 0);
			kiem("phr: Cam Chi khong nham nguoi dung ngoai", Pharaoh.rieng(t).mang.equals(List.of(b)) && Pharaoh.mucRieng(t) == b, Pharaoh.rieng(t).mang.size());
			t.tinhKhi = TinhKhi.HUNG_HANG;
			t.gop.clear();
			t.gop.put(b.getUUID(), 1f);
			Pharaoh.rieng(t).dauTien = null;
			Pharaoh.nhip(t);
			kiem("phr: Than Chinh duoi nguoi ra don dau", t.muc == b && Pharaoh.mucRieng(t) == b, t.muc == b);
			t.gop.clear();
		});

		// Lời Đoán và thói quen
		phrTran(TinhKhi.THU_THE, false);
		lam(() -> {
			CongTac.dat("thoiquen", true);
			for (int i = 0; i < 20; i++) ThoiQuen.ghi(a.getUUID(), "moc_thuoc", "t4");
			t.epDoan = true;
			phrXoaLoi();
			t.cat();
			a.quen();
			a.setHealth(8);
			t.muc = a;
			t.epBienThe = 0;
			t.raChieu(chieuTen("Lốc Cát"));
			kiem("phr: gan moc uong thuoc thi Loc Doi Chu", Pharaoh.rieng(t).dang == 2, Pharaoh.rieng(t).dang);
		});
		cho(2);
		lam(() -> {
			kiem("phr: cau uong thuoc dung ten va so", phrLoi().contains(a.getGameProfile().name() + " ngửa cổ uống ở tim thứ 4"), phrLoi());
			t.cat();
			phrXoaLoi();
			t.noiDoan(a, "doi_hinh", "chum", 20);
		});
		cho(2);
		lam(() -> kiem("phr: mot nguoi khong dung cau can hai nguoi", t.loiVua == null, phrLoi()));
		phrTran(TinhKhi.THU_THE, true);
		lam(() -> {
			for (int i = 0; i < 30; i++) ThoiQuen.ghiNhom(ThoiQuen.DOI_HINH, "chum");
			t.epDoan = true;
			phrXoaLoi();
			phrRa("Lời Nguyền Xác Ướp", 0);
			b.setPos(phrGoc.add(0, 0, 12));
			kiem("phr: nhom hay chum thi Truyen Tay", Pharaoh.rieng(t).dang == 1, Pharaoh.rieng(t).dang);
		});
		cho(2);
		lam(() -> {
			kiem("phr: cau tum tum", phrLoi().contains("túm tụm trước ngai"), phrLoi());
			phrXoaLoi();
		});
		cho(30);
		lam(() -> kiem("phr: tan ra thi nhan doan sai", phrLoi().contains("làm khác lời trẫm"), phrLoi()));
		lam(() -> {
			t.cat();
			for (int i = 0; i < 100; i++) ThoiQuen.ghiNhom(ThoiQuen.DOI_HINH, "tan");
			b.setPos(t.nha.add(0, 0, 14)); // chỗ đứng phải có trước khi boss chọn người xa nhất
			phrRa("Cát Lún", 2);
		});
		cho(100);
		lam(() -> kiem("phr: nhom hay tan thi Lun Mot Ho duoi nguoi xa nhat", Pharaoh.rieng(t).dang == 0 && a.trung == 0 && b.trung == 1, Pharaoh.rieng(t).dang + ", " + a.trung + "/" + b.trung));
		lam(() -> {
			for (int i = 0; i < 3; i++) ThoiQuen.ghiTran(List.of(a.getUUID()), null, a.getUUID());
			phrXoaLoi();
			phrRa("Lời Nguyền Xác Ướp", 0);
			kiem("phr: nguoi hay mo don nhan Loi Nguyen truoc", !Pharaoh.rieng(t).mang.isEmpty() && Pharaoh.rieng(t).mang.getFirst() == a, Pharaoh.rieng(t).mang.size());
		});
		cho(2);
		lam(() -> {
			kiem("phr: cau mo don dau dung ten va so", phrLoi().contains("3 trận, " + a.getGameProfile().name() + " mở đòn"), phrLoi());
			tra[1].run();
			tra[0].run();
			donTran();
		});
		cho(5);
	}

	// ---------- Thạch Vệ bản 1.5 ----------
	private Vec3 thachGoc = Vec3.ZERO;
	private final List<Integer> thachDon = new ArrayList<>();

	/** Trận mới, tính khí cố định, boss không tự đi. */
	private void thachTran(TinhKhi khi) {
		lam(() -> {
			List.copyOf(SoTran.dang.values()).forEach(Tran::ketThuc);
			danSan();
			moiNguoi(a);
			goiMoi(LoaiBoss.THACH_VE);
		});
		cho(12);
		lam(() -> {
			t.tinhKhi = khi;
			t.boss.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
			t.xep.gioThu = 100000;
		});
	}

	/** a đứng cách boss xa khối, boss ra chiêu đã ép dạng. */
	private void thachRa(String chieu, int dang, double xa) {
		a.quen();
		t.cat();
		t.xoaChoang();
		t.boss.setPos(t.nha.x, t.nha.y, t.nha.z);
		a.setPos(t.boss.position().add(xa, 0, 0));
		thachGoc = a.position();
		t.muc = a;
		t.epBienThe = dang;
		t.raChieu(chieuTen(chieu));
	}

	/** Chạy tới hết chiêu, ghi lại tick của từng đòn trúng; mỗi tick gọi giu (nếu có). */
	private void thachTheo(String ten, Runnable giu) {
		int[] cu = new int[1];
		lam(() -> {
			thachDon.clear();
			cu[0] = 0;
		});
		viec.add(i -> {
			if (t.soTrung > cu[0]) thachDon.add(t.tDang - 1);
			cu[0] = t.soTrung;
			if (giu != null) giu.run();
			if (t.dang == null && t.ranh()) return true;
			if (i < 300) return false;
			kiem("thach: " + ten + ": het chieu", false, "qua 300 tick");
			return true;
		});
		cho(3);
	}

	private void thachDang(String ten, String chieu, int dang, double xa, java.util.function.Supplier<Vec3> dung, int it, int nhieu) {
		lam(() -> thachRa(chieu, dang, xa));
		cho(2);
		lam(() -> {
			if (dung != null) a.setPos(dung.get());
		});
		thachTheo(ten, null);
		lam(() -> kiem("thach: " + ten, t.soTrung >= it && t.soTrung <= nhieu && t.baoNgan >= 24, "trung " + t.soTrung + ", bao " + t.baoNgan));
	}

	/** Đứng ở góc lệch so với tia đầu, cách boss 6 khối. */
	private void thachTheoTia(double lech) {
		if (t.dang != null) a.setPos(t.boss.position().add(Vec3.directionFromRotation(0, (float) (ThachVe.rieng(t).goc + lech)).scale(6)));
	}

	private boolean thachDanhDuoc() {
		return t.choDanh(w.damageSources().playerAttack(a), 2);
	}

	private net.minecraft.world.InteractionResult thachGo() {
		return net.fabricmc.fabric.api.event.player.AttackEntityCallback.EVENT.invoker().interact(a, w, InteractionHand.MAIN_HAND, t.boss, null);
	}

	/** Chờ tới đúng nhịp của khiên rồi gõ cuốc. */
	private void thachNhip(String ten, int tick, int vet) {
		doi("thach: " + ten + ": toi nhip " + tick, 200, () -> ThachVe.rieng(t).khienI == tick);
		lam(() -> {
			var ra = thachGo();
			kiem("thach: " + ten, ra == net.minecraft.world.InteractionResult.FAIL && ThachVe.rieng(t).vet == vet && a.trung == 0, ra + ", vet " + ThachVe.rieng(t).vet + ", trung " + a.trung);
		});
		cho(2);
	}

	private void thachCuoc() {
		lam(() -> {
			thachRa("Khiên Phản Chiếu", 0, 2);
			a.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WOODEN_PICKAXE));
		});
	}

	private void thach15() {
		Runnable[] tra = new Runnable[2];
		int[] khoi = new int[1];
		lam(() -> {
			DqBoss.LOG.info("[Thu] ===== thach");
			tra[0] = datCong(Map.of("boss15.khung", false, "boss15.ngaunhien", false, "boss15.pha", false, "boss15.choang", true, "boss15.loi", true, "thoiquen", false));
			tra[1] = ThoiQuen.thuBatDau(); // sổ riêng, không đụng dữ liệu thật
			CauHinh.doc();
		});

		// công tắc tắt: số tick báo và số đòn của bản gốc (hai sóng; mỗi chiêu khác một đòn, tia tối đa ba lượt)
		thachTran(TinhKhi.THU_THE);
		lam(() -> khoi[0] = soKhoi());
		Object[][] tat = {{"Chấn Địa", 2, 2}, {"Mưa Tinh Thể", 1, 1}, {"Quang Trụ", 1, 3}, {"Ném Tháp", 1, 1}};
		for (Object[] x : tat) {
			lam(() -> thachRa((String) x[0], 2, 8));
			thachTheo("tat " + x[0], null);
			lam(() -> kiem("thach: tat, " + x[0] + " nhu cu", t.baoDau == BAO_CU.get((String) x[0]) && t.soTrung >= (int) x[1] && t.soTrung <= (int) x[2], "bao " + t.baoDau + ", trung " + t.soTrung));
		}
		lam(() -> thachRa("Khiên Phản Chiếu", 2, 2));
		doi("thach: tat, khien: het bao", 100, () -> t.tDang >= 26);
		lam(() -> kiem("thach: tat, khien phan don nhu cu", t.baoDau == 20 && !thachDanhDuoc(), "bao " + t.baoDau));
		lam(() -> {
			a.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WOODEN_PICKAXE));
			var ra = thachGo();
			kiem("thach: pha tat thi cuoc khong lam gi", ra == net.minecraft.world.InteractionResult.PASS && t.choang == 0, ra);
		});
		thachTheo("tat khien", null);

		// từng dạng
		lam(() -> {
			CongTac.dat("boss15.khung", true);
			CongTac.dat("boss15.ngaunhien", true);
		});
		thachTran(TinhKhi.THU_THE);
		int[][] cach = {{18, 18}, {18, 14}, {18, 30}};
		for (int d = 0; d < 3; d++) {
			int d0 = d;
			lam(() -> {
				t.gd = 2;
				thachRa("Chấn Địa", d0, 8);
			});
			thachTheo("song dang " + d, null);
			lam(() -> {
				boolean dung = thachDon.size() == 3 && thachDon.get(1) - thachDon.get(0) == cach[d0][0] && thachDon.get(2) - thachDon.get(1) == cach[d0][1];
				kiem("thach: song dang " + d0 + " trung ba lan dung nhip", dung && t.baoNgan >= 24, thachDon + ", bao " + t.baoNgan);
				t.gd = 1;
			});
			thachDang("song dang " + d + " dung ngoai tam thi thoat", "Chấn Địa", d, 15, null, 0, 0);
		}
		java.util.function.Supplier<Vec3> xaRa = () -> thachGoc.add(0, 0, 14);
		thachDang("Mua Rai dung yen trung mot lan", "Mưa Tinh Thể", 0, 8, null, 1, 1);
		thachDang("Mua Rai ra xa thi thoat", "Mưa Tinh Thể", 0, 8, xaRa, 0, 0);
		thachDang("Mua Rao dung yen thi thoat", "Mưa Tinh Thể", 1, 8, null, 0, 0);
		thachDang("Mua Rao tien vao hang trung mot lan", "Mưa Tinh Thể", 1, 8, () -> thachGoc.add(-2.6, 0, 1.5), 1, 1);
		thachDang("Mua Rao lui thi thoat", "Mưa Tinh Thể", 1, 8, () -> thachGoc.add(3, 0, 0), 0, 0);
		thachDang("Mua Lan Luot dung yen trung mot lan", "Mưa Tinh Thể", 2, 8, null, 1, 1);
		lam(() -> kiem("thach: Mua Lan Luot cho duoi chan roi cuoi", thachDon.size() == 1 && thachDon.getFirst() >= 42, thachDon));
		thachDang("Mua Lan Luot ra xa thi thoat", "Mưa Tinh Thể", 2, 8, xaRa, 0, 0);

		// Khiên: ba dạng
		for (int d = 0; d < 3; d++) {
			int d0 = d;
			lam(() -> thachRa("Khiên Phản Chiếu", d0, 2));
			cho(5);
			lam(() -> kiem("thach: khien dang " + d0 + " luc bao danh duoc", thachDanhDuoc(), t.tDang));
			doi("thach: khien: len", 100, () -> t.tDang >= 36);
			lam(() -> {
				t.nhinVe(a.position());
				a.quen();
				kiem("thach: khien dang " + d0 + " bat thi phan don truoc mat", !thachDanhDuoc() && a.trung == 1 && t.baoNgan >= 24, a.trung + ", bao " + t.baoNgan);
				t.nhinVe(t.boss.position().scale(2).subtract(a.position()));
				kiem("thach: khien dang " + d0 + " sau lung", thachDanhDuoc() == (d0 == 2), d0);
			});
			doi("thach: khien: giua", 100, () -> t.tDang >= 67);
			lam(() -> {
				t.nhinVe(a.position());
				kiem("thach: khien dang " + d0 + " quang giua", thachDanhDuoc() == (d0 == 1), t.tDang);
			});
			thachTheo("khien dang " + d, null);
			lam(() -> kiem("thach: khien dang " + d0 + " het thi danh duoc", thachDanhDuoc(), t.tDang));
		}

		// Quang Trụ
		for (int d = 0; d < 3; d++) {
			int d0 = d;
			thachDang("tru dang " + d + " dung yen trung khong qua 3", "Quang Trụ", d, 6, null, 1, 3);
			lam(() -> thachRa("Quang Trụ", d0, 6));
			cho(2);
			thachTheo("tru khe " + d, () -> thachTheoTia(d0 == 2 ? 285 : 45));
			lam(() -> kiem("thach: tru dang " + d0 + " di theo khe thi thoat", t.soTrung == 0 && ThachVe.rieng(t).lech == (d0 == 2 ? 70 : 90), t.soTrung + ", lech " + ThachVe.rieng(t).lech));
		}
		double[] g = new double[3];
		lam(() -> thachRa("Quang Trụ", 1, 20));
		doi("thach: tru doi chieu: truoc dung", 100, () -> t.tDang >= 26 + 30);
		lam(() -> g[0] = ThachVe.rieng(t).goc);
		doi("thach: tru doi chieu: dang dung", 100, () -> t.tDang >= 26 + 40);
		lam(() -> g[1] = ThachVe.rieng(t).goc);
		cho(8);
		lam(() -> kiem("thach: tru Doi Chieu dung giua chung", g[1] == ThachVe.rieng(t).goc && g[0] != g[1], f(g[0]) + " " + f(g[1])));
		doi("thach: tru doi chieu: quay nguoc", 100, () -> t.tDang >= 26 + 70);
		lam(() -> kiem("thach: tru Doi Chieu quay nguoc", (ThachVe.rieng(t).goc - g[1]) * ThachVe.rieng(t).chieuTia < -10, f(ThachVe.rieng(t).goc - g[1])));
		thachTheo("tru doi chieu", null);

		// Ném Tháp
		java.util.function.Supplier<Vec3> troi = () -> thachGoc.add(-44, 0, 0);
		for (int d = 0; d < 3; d++) thachDang("thap dang " + d + " dung yen trung mot lan", "Ném Tháp", d, 8, null, 1, 1);
		lam(() -> thachRa("Ném Tháp", 0, 8));
		// chiêu xong ngay tick thả trụ nên tDang không tăng tiếp: chờ theo sổ tick thả
		doi("thach: thap duoi: tha", 100, () -> !ThachVe.rieng(t).tha.isEmpty());
		lam(() -> a.setPos(troi.get()));
		thachTheo("thap duoi ne", null);
		lam(() -> kiem("thach: thap Duoi chay xa thi thoat", t.soTrung == 0, t.soTrung));
		lam(() -> thachRa("Ném Tháp", 1, 8));
		doi("thach: thap vong: tha", 100, () -> !ThachVe.rieng(t).tha.isEmpty());
		cho(24); // việc nền chạy từ tick sau, khoá chỗ ở nhịp 20 của nó, rơi 24 tick
		lam(() -> a.setPos(thachGoc.add(0, 0, 6)));
		thachTheo("thap vong ne", null);
		lam(() -> kiem("thach: thap Vong roi vong thi thoat", t.soTrung == 0 && t.baoNgan >= 24, t.soTrung));
		lam(() -> {
			moiNguoi(a, b);
			b.setPos(t.boss.position().add(-8, 0, 0));
		});
		cho(12);
		lam(() -> thachRa("Ném Tháp", 2, 8));
		thachTheo("thap tung cai", null);
		lam(() -> {
			List<Integer> ds = ThachVe.rieng(t).tha;
			kiem("thach: thap Tung Cai cach nhau 16 tick", ds.size() == 2 && ds.get(1) - ds.get(0) == 16, ds);
		});

		// khoảng thở
		lam(() -> CongTac.dat("boss15.pha", true));
		thachTran(TinhKhi.THU_THE);
		// Ném Tháp gọi tho(80) từ việc nền, việc nền chạy trước bước đếm choangTho cùng tick: đọc cuối tick đó còn 79
		Object[][] tho = {{"Chấn Địa", 60}, {"Quang Trụ", 100}, {"Ném Tháp", 79}, {"Mưa Tinh Thể", 0}};
		for (Object[] x : tho) {
			lam(() -> thachRa((String) x[0], 0, 8));
			// Ném Tháp thở lúc trụ cuối nổ, sau khi chiêu đã thả xong
			doi("thach: tho: chieu xong", 300, () -> t.dang == null && (!x[0].equals("Ném Tháp") || ThachVe.rieng(t).dangBay == 0));
			lam(() -> kiem("thach: tho sau " + x[0], t.choangTho == (int) x[1], t.choangTho));
			doi("thach: tho: het", 300, () -> t.ranh() && t.choangTho == 0);
		}

		// đòn giả
		thachTran(TinhKhi.MUU_MO);
		String[][] gia = {{"Chấn Địa", "Mưa Tinh Thể"}, {"Khiên Phản Chiếu", "Quang Trụ"}};
		for (String[] x : gia) {
			lam(() -> {
				t.gd = 2;
				t.nhuThu = 1;
				t.cat();
				t.xoaChoang();
				a.quen();
				t.epBienThe = 0;
				for (int i = 0; i < 80 && !(t.giaThat != null && t.chieuDang.ten().equals(x[0])); i++) {
					t.cat();
					t.muc = a;
					t.raChieu(null);
				}
				kiem("thach: rut duoc don gia " + x[0], t.giaThat != null && t.chieuDang.ten().equals(x[0]), t.chieuDang.ten());
				t.nhuThu = 0;
			});
			cho(14);
			lam(() -> kiem("thach: don gia " + x[0] + " khong ai mat mau", a.trung == 0 && t.soTrung == 0, a.trung));
			doi("thach: sau don gia " + x[0] + " la " + x[1], 40, () -> t.giaThat == null && t.chieuDang.ten().equals(x[1]));
			cho(3);
			lam(() -> {
				kiem("thach: chieu that sau " + x[0] + " bao du", t.baoNgan >= 24, t.baoNgan);
				t.cat();
			});
			doi("thach: don gia: don", 300, () -> t.ranh());
		}

		// cách phá: cuốc gõ đúng chuông
		lam(() -> CongTac.dat("boss15.ngaunhien", false));
		thachTran(TinhKhi.THU_THE);
		thachCuoc();
		doi("thach: pha: khien len", 100, () -> ThachVe.rieng(t).khienI == 0);
		lam(() -> {
			a.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
			var ra = thachGo();
			kiem("thach: pha: kiem van bi phan", ra == net.minecraft.world.InteractionResult.PASS && !thachDanhDuoc(), ra);
			a.quen();
			a.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WOODEN_PICKAXE));
		});
		thachNhip("pha: go lech nhip khong nut, khong phan", 16, 0);
		thachNhip("pha: go dung nhip 1 nut mot vet", 24, 1);
		thachNhip("pha: go lai cung nhip khong them vet", 26, 1);
		// đòn phản ở bước kiếm đã nói một câu: qua nhịp 8 giây thì câu gọi tên mới được nói
		lam(() -> {
			t.xep.gioThu += 1000;
			t.cauVua = null;
		});
		thachNhip("pha: go dung nhip 2 nut vet hai", 40, 2);
		lam(() -> kiem("thach: pha: hai nhip thi Thap quay sang", t.muc == a && t.cauVua != null && t.cauVua.chu().startsWith("{ten} cầm cuốc") && t.choang == 0, t.cauVua));
		thachTheo("pha: khien dau", null);
		lam(() -> {
			kiem("thach: pha: thieu vet thi khong choang", t.choang == 0 && ThachVe.rieng(t).vet == 2, t.choang + ", vet " + ThachVe.rieng(t).vet);
			t.xep.gioThu += 1000;
		});
		thachCuoc();
		doi("thach: pha: nhip khien sau", 100, () -> ThachVe.rieng(t).khienI == 8);
		lam(() -> {
			thachGo();
			kiem("thach: pha: du ba vet thi choang 100", t.choang == 100 && t.dang == null && thachDanhDuoc(), t.choang);
		});
		cho(2);
		lam(() -> kiem("thach: pha: loi luc bi pha", t.cauVua != null && t.cauVua.chu().startsWith("Cuốc."), t.cauVua));
		lam(() -> t.xep.gioThu += 1000);
		thachCuoc();
		thachNhip("pha: lan hai nhip 1", 8, 1);
		thachNhip("pha: lan hai nhip 2", 24, 2);
		lam(() -> t.xep.gioThu += 1000);
		doi("thach: pha: lan hai nhip 3", 100, () -> ThachVe.rieng(t).khienI == 40);
		lam(() -> thachGo());
		cho(2);
		lam(() -> kiem("thach: pha: lan hai noi Vo roi", t.choang > 0 && t.cauVua != null && t.cauVua.chu().startsWith("Vỡ rồi"), t.choang + ", " + t.cauVua));
		lam(() -> kiem("thach: pha: khong khoi nao cua san bi doi", soKhoi() == khoi[0], soKhoi() + " / " + khoi[0]));

		// Lời Đoán và thói quen
		lam(() -> CongTac.dat("boss15.ngaunhien", true));
		thachTran(TinhKhi.THU_THE);
		lam(() -> {
			CongTac.dat("thoiquen", true);
			for (int i = 0; i < 20; i++) ThoiQuen.ghi(a.getUUID(), "khoang_cach", "gan");
			t.epDoan = true;
			t.chieuTruoc = null;
		});
		thuCau(() -> {
			String ra = ThachVe.doiChieu(t, chieuTen("Mưa Tinh Thể")).ten();
			kiem("thach: hay ap sat thi Chan Dia", ra.equals("Chấn Địa"), ra);
		});
		lam(() -> {
			String thay = t.loiVua == null ? "im" : t.loiVua.getString();
			kiem("thach: cau ap sat dung ten va so", thay.contains(a.getGameProfile().name() + " áp sát. 10 trên mười"), thay);
			kiem("thach: toi da 1 trong 4 chieu", ThachVe.doiChieu(t, chieuTen("Mưa Tinh Thể")).ten().equals("Mưa Tinh Thể"), ThachVe.rieng(t).choDoi);
		});
		thachTran(TinhKhi.THU_THE);
		lam(() -> {
			for (int i = 0; i < 60; i++) ThoiQuen.ghi(a.getUUID(), "khoang_cach", "xa");
			t.epDoan = true;
			t.chieuTruoc = null;
			String ra = ThachVe.doiChieu(t, chieuTen("Chấn Địa")).ten();
			kiem("thach: hay dung xa thi Mua dang Rao", ra.equals("Mưa Tinh Thể") && ThachVe.rieng(t).rao, ra);
			ThachVe.rieng(t).choDoi = 0;
			t.gd = 3;
		});
		thuCau(() -> {
			String ra = ThachVe.doiChieu(t, chieuTen("Chấn Địa")).ten();
			kiem("thach: giai doan 3 dung xa thi Nem hoac Mua", ra.equals("Ném Tháp") || ra.equals("Mưa Tinh Thể"), ra);
		});
		lam(() -> {
			String thay = t.loiVua == null ? "im" : t.loiVua.getString();
			kiem("thach: cau dung xa dung ten", thay.contains(a.getGameProfile().name() + " đứng xa"), thay);
			t.xep.gioThu += 1000;
			t.cauVua = null;
			t.muc = a;
			a.setPos(t.boss.position().add(2, 0, 0));
			t.raChieu(chieuTen("Mưa Tinh Thể"));
		});
		doi("thach: doan sai: chieu xong", 200, () -> t.dang == null);
		cho(2);
		lam(() -> kiem("thach: dung nguoc loi doan thi nhan sai", t.cauVua != null && t.cauVua.chu().startsWith("Sai số"), t.cauVua));
		thuCau(() -> t.noiDoan(a, "doi_hinh", "chum", 1));
		lam(() -> {
			kiem("thach: mot nguoi khong dung cau can hai nguoi", t.loiVua == null, t.cauVua);
			CongTac.dat("thoiquen", false);
		});

		// câu ra mắt theo tính khí
		thachTran(TinhKhi.THU_THE);
		Object[][] raMat = {{TinhKhi.HUNG_HANG, "Vật lạ", "[tiêu-đề]Tháp không"}, {TinhKhi.MUU_MO, "Tháp đứng yên", "Đo xong"}, {TinhKhi.THU_THE, "[tiêu-đề]Cửa đã", "[tiêu-đề]Đá không"}};
		for (Object[] x : raMat) {
			thuCau(() -> {
				t.tinhKhi = (TinhKhi) x[0];
				t.noiLuc(0);
			});
			lam(() -> {
				String chu = t.cauVua == null ? "im" : t.cauVua.chu();
				kiem("thach: cau ra mat khop " + x[0], chu.startsWith((String) x[1]) || chu.startsWith((String) x[2]), chu);
			});
		}
		lam(() -> {
			tra[1].run();
			tra[0].run();
			donTran();
		});
		cho(5);
	}

	// ---------- Kẻ Nuốt Ánh Sáng bản 1.5 ----------
	private Vec3 nuotGoc = Vec3.ZERO;
	/** tDang lúc có đòn trúng đầu tiên, tDang cuối và số tick choáng lớn nhất thấy được trong chiêu vừa theo. */
	private int nuotLuc, nuotHet, nuotChoang;

	private void nuotTran(TinhKhi khi, boolean haiNguoi) {
		lam(() -> {
			List.copyOf(SoTran.dang.values()).forEach(Tran::ketThuc);
			danSan();
			if (haiNguoi) moiNguoi(a, b);
			else moiNguoi(a);
			goiMoi(LoaiBoss.NUOT_SANG);
		});
		cho(12);
		lam(() -> {
			t.tinhKhi = khi;
			t.boss.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
			t.xep.gioThu = 100000;
		});
	}

	/** a đứng cách boss xa khối theo trục x, boss ra chiêu đã ép dạng. */
	private void nuotRa(String chieu, int dang, double xa) {
		a.quen();
		t.cat();
		t.xoaChoang();
		t.boss.setPos(t.nha.x, t.nha.y, t.nha.z);
		a.setPos(t.boss.position().add(xa, 0, 0));
		a.setYRot(0);
		nuotGoc = a.position();
		t.muc = a;
		t.epBienThe = dang;
		t.raChieu(chieuTen(chieu));
	}

	/** Chỗ đứng cách boss xa khối, lệch goc độ khỏi hướng ngắm lúc ra chiêu. */
	private Vec3 nuotCho(double xa, double goc) {
		return t.boss.position().add(Mau.xoayNgang(new Vec3(xa, 0, 0), goc));
	}

	private void nuotTheo(Runnable giu) {
		lam(() -> {
			nuotLuc = -1;
			nuotHet = nuotChoang = 0;
		});
		viec.add(i -> {
			if (nuotLuc < 0 && t.soTrung > 0) nuotLuc = t.tDang - 1;
			nuotChoang = Math.max(nuotChoang, t.choang);
			if (t.dang != null) nuotHet = t.tDang;
			if (giu != null) giu.run();
			if (t.dang == null && t.ranh()) return true;
			if (i < 400) return false;
			kiem("nuot: chieu khong het", false, t.tDang);
			return true;
		});
	}

	/** Ra chiêu, sau 2 tick dời a tới dung (null là đứng yên); số đòn phải trong [it, nhieu]. */
	private void nuotDang(String ten, String chieu, int dang, double xa, java.util.function.Supplier<Vec3> dung, int it, int nhieu) {
		lam(() -> nuotRa(chieu, dang, xa));
		cho(2);
		lam(() -> {
			if (dung != null) a.setPos(dung.get());
		});
		nuotTheo(null);
		lam(() -> kiem("nuot: " + ten, t.soTrung >= it && t.soTrung <= nhieu && t.baoNgan >= 24, "trung " + t.soTrung + ", luc " + nuotLuc + ", bao " + t.baoNgan));
	}

	/** Tới tick nào thì người a bước sang 2 khối. */
	private Runnable nuotBuoc(int... luc) {
		java.util.Set<Integer> da = new java.util.HashSet<>();
		return () -> {
			for (int x : luc) if (t.dang != null && t.tDang >= x && da.add(x)) a.setPos(a.position().add(0, 0, 2));
		};
	}

	private void nuotDen(BlockPos g, int n, net.minecraft.world.level.block.Block cuoi) {
		int[][] lech = {{0, 0}, {1, 0}, {-1, 0}};
		for (int k = 0; k < n; k++) w.setBlockAndUpdate(g.offset(lech[k][0], 0, lech[k][1]), (k == 2 ? cuoi : Blocks.TORCH).defaultBlockState());
	}

	/** Chỗ trồi khi a đứng cách boss 8 khối, quay mặt theo yaw 0. */
	private BlockPos nuotSauLung() {
		return BlockPos.containing(t.nha.add(8, 0.1, -3.2));
	}

	private int nuotSoDen() {
		int n = 0;
		for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(t.nha).offset(-2, 0, -12), BlockPos.containing(t.nha).offset(20, 2, 12)))
			if (w.getBlockState(p).is(Blocks.TORCH) || w.getBlockState(p).is(Blocks.LANTERN)) n++;
		return n;
	}

	private void nuotDonDen() {
		for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(t.nha).offset(-2, 0, -12), BlockPos.containing(t.nha).offset(20, 2, 12)))
			if (w.getBlockState(p).is(Blocks.TORCH) || w.getBlockState(p).is(Blocks.LANTERN)) w.setBlockAndUpdate(p, Blocks.AIR.defaultBlockState());
		for (ItemEntity e : w.getEntitiesOfClass(ItemEntity.class, new AABB(GIUA).inflate(NUA + 20))) e.discard();
	}

	/** Đặt n nguồn sáng sau lưng a rồi cho boss nuốt; yaw là hướng a nhìn. */
	private void nuotPha(int n, float yaw) {
		lam(() -> {
			nuotDonDen();
			t.xep.gioThu += 1000;
			t.cauVua = null;
			nuotRa("Nuốt Sáng", 0, 8);
			a.setYRot(yaw);
			nuotDen(nuotSauLung(), n, Blocks.LANTERN);
		});
		nuotTheo(null);
	}

	private void nuot15() {
		Runnable[] tra = new Runnable[2];
		int[] khoi = new int[1];
		lam(() -> {
			DqBoss.LOG.info("[Thu] ===== nuot");
			tra[0] = datCong(Map.of("boss15.khung", false, "boss15.ngaunhien", false, "boss15.pha", false, "boss15.choang", true, "boss15.loi", true, "thoiquen", false));
			tra[1] = ThoiQuen.thuBatDau(); // sổ riêng, không đụng dữ liệu thật
			CauHinh.doc();
		});

		// công tắc tắt: số tick báo và số đòn của bản gốc (Xúc Tu: hai vòng kề nhau cùng phủ chỗ cách 8 khối)
		nuotTran(TinhKhi.THU_THE, false);
		lam(() -> khoi[0] = soKhoi());
		Object[][] tat = {{"Sóng Âm Huỷ Diệt", 8.0, 1, 1}, {"Tiếng Thét Câm", 8.0, 0, 0}, {"Nuốt Sáng", 8.0, 1, 1}, {"Xúc Tu Sculk", 8.0, 1, 2}, {"Vực Thẳm", 3.0, 1, 1}};
		for (Object[] x : tat) {
			lam(() -> nuotRa((String) x[0], 2, (double) x[1]));
			nuotTheo(null);
			lam(() -> kiem("nuot: tat, " + x[0] + " nhu cu", t.baoDau == BAO_CU.get((String) x[0]) && t.soTrung >= (int) x[2] && t.soTrung <= (int) x[3], "bao " + t.baoDau + ", trung " + t.soTrung));
		}
		lam(() -> nuotRa("Tiếng Thét Câm", 0, 8));
		nuotTheo(nuotBuoc(55));
		lam(() -> kiem("nuot: tat, nhuc nhich luc nghe trung mot lan", t.soTrung == 1, t.soTrung));
		nuotPha(3, 0);
		lam(() -> kiem("nuot: pha tat thi den khong lam gi", nuotChoang == 0 && t.soTrung == 1 && nuotSoDen() == 3, nuotChoang + ", trung " + t.soTrung + ", den " + nuotSoDen()));
		lam(() -> {
			nuotDonDen();
			CongTac.dat("boss15.khung", true);
			CongTac.dat("boss15.ngaunhien", true);
		});

		// Sóng Âm: ba dạng
		nuotTran(TinhKhi.THU_THE, false);
		nuotDang("song Thang dung yen trung", "Sóng Âm Huỷ Diệt", 0, 8, null, 1, 1);
		nuotDang("song Thang buoc ngang thi thoat", "Sóng Âm Huỷ Diệt", 0, 8, () -> nuotCho(8, 45), 0, 0);
		nuotDang("song Xoay dung yen trung", "Sóng Âm Huỷ Diệt", 1, 8, null, 1, 1);
		nuotDang("song Xoay buoc ngang thi thoat", "Sóng Âm Huỷ Diệt", 1, 8, () -> nuotCho(8, 60), 0, 0);
		lam(() -> t.gd = 2);
		nuotDang("song Kep dung giua trung mot lan", "Sóng Âm Huỷ Diệt", 2, 8, null, 1, 1);
		lam(() -> kiem("nuot: song Kep tia giua sau 14 tick", nuotLuc == 46, nuotLuc));
		nuotDang("song Kep tia ngoai ban truoc", "Sóng Âm Huỷ Diệt", 2, 8, () -> nuotCho(8, 28), 1, 1);
		lam(() -> kiem("nuot: song Kep tia ngoai dung luc", nuotLuc == 32, nuotLuc));
		nuotDang("song Kep dung giua hai tia thi thoat", "Sóng Âm Huỷ Diệt", 2, 8, () -> nuotCho(8, 14), 0, 0);
		lam(() -> t.gd = 1);

		// Tiếng Thét Câm: ba dạng
		int[] nghe = {55, 52, 45};
		for (int d = 0; d < 3; d++) {
			int d0 = d;
			nuotDang("thet dang " + d + " dung yen thi thoat", "Tiếng Thét Câm", d, 8, null, 0, 0);
			lam(() -> nuotRa("Tiếng Thét Câm", d0, 8));
			nuotTheo(nuotBuoc(nghe[d]));
			lam(() -> kiem("nuot: thet dang " + d0 + " nhuc nhich trung mot lan", t.soTrung == 1 && t.baoNgan >= 24, t.soTrung + ", bao " + t.baoNgan));
		}
		lam(() -> nuotRa("Tiếng Thét Câm", 1, 8));
		nuotTheo(nuotBuoc(64));
		lam(() -> kiem("nuot: thet Hai Luot di trong quang tha thi thoat", t.soTrung == 0, t.soTrung));
		lam(() -> nuotRa("Tiếng Thét Câm", 1, 8));
		nuotTheo(nuotBuoc(92));
		lam(() -> kiem("nuot: thet Hai Luot luot hai van bat", t.soTrung == 1, t.soTrung));
		lam(() -> nuotRa("Tiếng Thét Câm", 1, 8));
		nuotTheo(nuotBuoc(52, 92));
		lam(() -> kiem("nuot: thet Hai Luot dong ca hai chi trung mot lan", t.soTrung == 1, t.soTrung));

		// Nuốt Sáng: ba dạng
		nuotDang("nuot Sau Lung dung yen trung", "Nuốt Sáng", 0, 8, null, 1, 1);
		lam(() -> kiem("nuot: Sau Lung chem o tick 60", nuotLuc == 60, nuotLuc));
		lam(() -> nuotRa("Nuốt Sáng", 0, 8));
		doi("nuot: Sau Lung troi", 100, () -> t.tDang >= 36);
		lam(() -> a.setPos(t.boss.position().add(0, 0, 14)));
		nuotTheo(null);
		lam(() -> kiem("nuot: Sau Lung chay khoi vet chem thi thoat", t.soTrung == 0, t.soTrung));
		lam(() -> nuotRa("Nuốt Sáng", 1, 8));
		doi("nuot: Buoc Hai giua chung", 100, () -> t.tDang >= 42);
		lam(() -> kiem("nuot: Buoc Hai tick 42 van lan", t.dangAn(), t.tDang));
		nuotTheo(null);
		lam(() -> kiem("nuot: Buoc Hai trung mot lan, muon 12 tick", t.soTrung == 1 && nuotLuc == 72, t.soTrung + ", luc " + nuotLuc));
		nuotDang("nuot Doi Nguoi mot minh nhu Sau Lung", "Nuốt Sáng", 2, 8, null, 1, 1);
		nuotTran(TinhKhi.THU_THE, true);
		lam(() -> {
			b.setPos(t.boss.position().add(-9, 0, 0));
			nuotRa("Nuốt Sáng", 2, 9);
			b.quen();
		});
		doi("nuot: Doi Nguoi giua chung", 100, () -> t.tDang >= 20);
		lam(() -> kiem("nuot: Doi Nguoi chuyen sang nguoi khac", t.muc == b, t.muc == a));
		nuotTheo(null);
		lam(() -> kiem("nuot: Doi Nguoi chem nguoi moi, nguoi cu thoat", b.trung == 1 && a.trung == 0, a.trung + "/" + b.trung));

		// Xúc Tu: ba dạng
		nuotTran(TinhKhi.THU_THE, false);
		nuotDang("tua Toa khe giua hai hang thi thoat", "Xúc Tu Sculk", 0, 8, () -> nuotCho(8, 30), 0, 0);
		nuotDang("tua Toa dung yen nhu goc", "Xúc Tu Sculk", 0, 8, null, 1, 2);
		nuotDang("tua Khep dung yen trung mot lan", "Xúc Tu Sculk", 1, 8, null, 1, 1);
		nuotDang("tua Khep khe giua hai hang thi thoat", "Xúc Tu Sculk", 1, 8, () -> nuotCho(8, 30), 0, 0);
		int[] luc = new int[1];
		nuotDang("tua Khep vong ngoai", "Xúc Tu Sculk", 1, 13.2, null, 1, 1);
		lam(() -> luc[0] = nuotLuc);
		nuotDang("tua Khep vong trong", "Xúc Tu Sculk", 1, 2.2, null, 1, 1);
		lam(() -> kiem("nuot: tua Khep no tu ngoai vao", nuotLuc - luc[0] == 30, luc[0] + " roi " + nuotLuc));
		nuotDang("tua So Le hang truoc trung mot lan", "Xúc Tu Sculk", 2, 8.8, null, 1, 1);
		lam(() -> luc[0] = nuotLuc);
		nuotDang("tua So Le hang sau trung mot lan", "Xúc Tu Sculk", 2, 8.8, () -> nuotCho(8.8, 60), 1, 1);
		lam(() -> kiem("nuot: tua So Le hang sau tre 16 tick", nuotLuc - luc[0] == 16, luc[0] + " roi " + nuotLuc));
		nuotDang("tua So Le khe giua hai hang thi thoat", "Xúc Tu Sculk", 2, 8.8, () -> nuotCho(8.8, 30), 0, 0);

		// Vực Thẳm: ba dạng
		nuotDang("vuc Hut Deu gan tam trung", "Vực Thẳm", 0, 3, null, 1, 1);
		nuotDang("vuc Hut Deu ngoai vong no thi thoat", "Vực Thẳm", 0, 8, null, 0, 0);
		nuotDang("vuc Ba Hoi gan tam trung", "Vực Thẳm", 1, 3, null, 1, 1);
		lam(() -> kiem("nuot: vuc Ba Hoi no muon 20 tick", nuotLuc == 101, nuotLuc));
		nuotDang("vuc Ba Hoi ngoai vong no thi thoat", "Vực Thẳm", 1, 8, null, 0, 0);
		nuotDang("vuc Lech Tam dung o tam trung", "Vực Thẳm", 2, 8, () -> NuotSang.rieng(t).tam, 1, 1);
		nuotDang("vuc Lech Tam dung sat boss phia doi dien thi thoat", "Vực Thẳm", 2, 8, () -> t.boss.position().add(t.boss.position().subtract(NuotSang.rieng(t).tam).normalize().scale(1.2)), 0, 0);

		// đòn giả
		nuotTran(TinhKhi.MUU_MO, false);
		String[][] gia = {{"Tiếng Thét Câm", "Xúc Tu Sculk"}, {"Nuốt Sáng", "Sóng Âm Huỷ Diệt"}};
		for (String[] x : gia) {
			lam(() -> {
				t.gd = 2;
				t.nhuThu = 1;
				t.cat();
				t.xoaChoang();
				a.quen();
				a.setPos(t.boss.position().add(8, 0, 0));
				t.epBienThe = 0;
				for (int i = 0; i < 80 && !(t.giaThat != null && t.chieuDang.ten().equals(x[0])); i++) {
					t.cat();
					t.muc = a;
					t.raChieu(null);
				}
				kiem("nuot: rut duoc don gia " + x[0], t.giaThat != null && t.chieuDang.ten().equals(x[0]), t.chieuDang.ten());
				t.nhuThu = 0;
			});
			cho(14);
			lam(() -> kiem("nuot: don gia " + x[0] + " khong ai mat mau", a.trung == 0 && t.soTrung == 0, a.trung));
			doi("nuot: sau don gia " + x[0] + " la " + x[1], 60, () -> t.giaThat == null && t.chieuDang.ten().equals(x[1]));
			cho(3);
			lam(() -> {
				kiem("nuot: chieu that sau " + x[0] + " bao du", t.baoNgan >= 24, t.baoNgan);
				t.cat();
			});
			doi("nuot: don gia: don", 300, () -> t.ranh());
		}

		// khoảng thở
		lam(() -> {
			CongTac.dat("boss15.ngaunhien", false);
			CongTac.dat("boss15.pha", true);
		});
		nuotTran(TinhKhi.THU_THE, false);
		Object[][] tho = {{"Vực Thẳm", 100}, {"Xúc Tu Sculk", 60}, {"Sóng Âm Huỷ Diệt", 0}, {"Nuốt Sáng", 0}};
		for (Object[] x : tho) {
			lam(() -> nuotRa((String) x[0], 0, 8));
			doi("nuot: tho: chieu xong", 300, () -> t.dang == null);
			lam(() -> kiem("nuot: tho sau " + x[0] + " (trung thi khong tho sau Nuot)", t.choangTho == (int) x[1], t.choangTho));
			doi("nuot: tho: het", 300, () -> t.ranh() && t.choangTho == 0);
		}
		lam(() -> {
			t.xep.gioThu += 1000;
			t.cauVua = null;
			nuotRa("Nuốt Sáng", 0, 8);
		});
		doi("nuot: tho: troi", 100, () -> t.tDang >= 36);
		lam(() -> a.setPos(t.boss.position().add(0, 0, 14)));
		doi("nuot: tho: chem hut", 200, () -> t.dang == null);
		lam(() -> kiem("nuot: tho sau Nuot chem hut", t.choangTho == 60, t.choangTho));
		cho(2);
		lam(() -> kiem("nuot: loi tho sau chem hut", t.cauVua != null && t.cauVua.chu().startsWith("Chỗ này còn hơi người"), t.cauVua));
		doi("nuot: tho: het", 300, () -> t.ranh() && t.choangTho == 0);

		// cách phá: quay lưng về phía đèn
		nuotTran(TinhKhi.THU_THE, false);
		nuotPha(2, 0);
		lam(() -> kiem("nuot: pha: hai nguon sang thi khong choang", nuotChoang == 0 && t.soTrung == 1 && nuotSoDen() == 2, nuotChoang + ", den " + nuotSoDen()));
		nuotPha(3, 180);
		lam(() -> kiem("nuot: pha: quay mat ve den thi khong choang", nuotChoang == 0 && t.soTrung == 1 && nuotSoDen() == 3, nuotChoang + ", den " + nuotSoDen()));
		lam(() -> {
			nuotDonDen();
			t.xep.gioThu += 1000;
			nuotRa("Nuốt Sáng", 0, 8);
			nuotDen(nuotSauLung(), 3, Blocks.REDSTONE_TORCH);
		});
		nuotTheo(null);
		lam(() -> {
			BlockPos do_ = nuotSauLung().offset(-1, 0, 0);
			kiem("nuot: pha: duoc da do khong duoc dem, khong bi pha", nuotChoang == 0 && w.getBlockState(do_).is(Blocks.REDSTONE_TORCH) && nuotSoDen() == 2, nuotChoang + ", " + w.getBlockState(do_));
			w.setBlockAndUpdate(do_, Blocks.AIR.defaultBlockState());
			nuotDonDen();
			CauHinh.dat(LoaiBoss.NUOT_SANG, JsonParser.parseString("{\"banKinhSan\":24}").getAsJsonObject());
			BlockPos trong = BlockPos.containing(t.nha.add(22, 0.1, 0));
			BlockPos ngoai = BlockPos.containing(t.nha.add(26, 0.1, 0));
			for (BlockPos p : List.of(trong, ngoai)) {
				w.setBlockAndUpdate(p.below(), Blocks.SMOOTH_STONE.defaultBlockState());
				w.setBlockAndUpdate(p, Blocks.TORCH.defaultBlockState());
			}
			List<BlockPos> thay = NuotSang.den(t, t.nha.add(24, 0, 0), 4, -1, 2);
			kiem("nuot: pha: duoc ngoai ban kinh san khong duoc tinh", thay.equals(List.of(trong)), thay);
			for (BlockPos p : List.of(trong, ngoai)) w.setBlockAndUpdate(p, Blocks.AIR.defaultBlockState());
			CauHinh.doc();
		});
		float[] mau = new float[1];
		lam(() -> mau[0] = t.boss.getHealth());
		nuotPha(3, 0);
		lam(() -> {
			kiem("nuot: pha: quay lung ve cum den thi choang 80, khong chem", nuotChoang == 80 && t.soTrung == 0 && a.trung == 0, nuotChoang + ", trung " + t.soTrung);
			kiem("nuot: pha: troi giua cum den", t.boss.position().distanceTo(t.nha.add(8, 0, -3.2)) < 0.6 && !t.dangAn(), t.boss.position());
			kiem("nuot: pha: den bung thanh vat pham", nuotSoDen() == 0 && !w.getEntitiesOfClass(ItemEntity.class, new AABB(GIUA).inflate(NUA)).isEmpty(), nuotSoDen());
			kiem("nuot: pha: hieu ung toi tat, mau boss giu nguyen", !a.hasEffect(net.minecraft.world.effect.MobEffects.DARKNESS) && t.boss.getHealth() == mau[0], t.boss.getHealth() + " / " + mau[0]);
		});
		cho(2);
		lam(() -> kiem("nuot: pha: loi lan dau", t.cauVua != null && t.cauVua.chu().startsWith("Ngươi giấu sáng"), t.cauVua));
		lam(() -> {
			t.xoaChoang();
			moiNguoi(a, b);
			b.setPos(t.boss.position().add(-9, 0, 0));
		});
		cho(12);
		nuotPha(3, 0);
		cho(2);
		lam(() -> kiem("nuot: pha: lan hai goi ten nguoi lan dau", t.cauVua != null && t.cauVua.chu().startsWith("Lại đèn sau lưng. " + a.getGameProfile().name()), t.cauVua));
		nuotTran(TinhKhi.THU_THE, false);
		lam(() -> {
			nuotDonDen();
			t.xep.gioThu += 1000;
			t.cauVua = null;
			nuotRa("Nuốt Sáng", 0, 8);
			nuotDen(nuotSauLung(), 3, Blocks.TORCH);
			nuotDen(BlockPos.containing(t.nha.add(14, 0.1, 6)), 3, Blocks.TORCH);
		});
		nuotTheo(null);
		cho(2);
		lam(() -> {
			kiem("nuot: pha: hai cum den thi hoi giau gi", t.cauVua != null && t.cauVua.chu().startsWith("Nhiều đèn thế kia"), t.cauVua);
			nuotDonDen();
			kiem("nuot: pha: khong khoi nao cua san bi doi", soKhoi() == khoi[0], soKhoi() + " / " + khoi[0]);
		});

		// thói quen và Lời Đoán
		lam(() -> {
			CongTac.dat("boss15.pha", false);
			CongTac.dat("boss15.ngaunhien", true);
			CongTac.dat("thoiquen", true);
		});
		nuotTran(TinhKhi.THU_THE, false);
		double[] so = new double[1];
		lam(() -> {
			so[0] = ThoiQuen.soMau(a.getUUID(), "xoay_lan", "co");
			nuotRa("Nuốt Sáng", 0, 8);
		});
		nuotTheo(() -> {
			if (t.dang != null && t.tDang < 34) a.setYRot(a.getYRot() + 30);
		});
		lam(() -> {
			kiem("nuot: ghi thoi quen quay dau luc boss lan", ThoiQuen.soMau(a.getUUID(), "xoay_lan", "co") == so[0] + 1, ThoiQuen.soMau(a.getUUID(), "xoay_lan"));
			so[0] = ThoiQuen.soMau(a.getUUID(), "dung_yen", "yen");
			nuotRa("Tiếng Thét Câm", 0, 8);
		});
		nuotTheo(null);
		lam(() -> {
			kiem("nuot: ghi thoi quen dung yen", ThoiQuen.soMau(a.getUUID(), "dung_yen", "yen") == so[0] + 1, ThoiQuen.soMau(a.getUUID(), "dung_yen"));
			for (int i = 0; i < 30; i++) ThoiQuen.ghi(a.getUUID(), "dung_yen", "nhuc");
			t.epDoan = true;
		});
		thuCau(() -> nuotRa("Tiếng Thét Câm", -1, 8));
		lam(() -> kiem("nuot: cau dong day dung ten va so", t.loiVua != null && t.loiVua.getString().contains(a.getGameProfile().name() + " động đậy 30 lần"), t.cauVua));
		nuotTheo(null);
		lam(() -> kiem("nuot: hay nhuc nhich thi gap Hai Luot", nuotHet >= 99, nuotHet));
		lam(() -> {
			for (int i = 0; i < 30; i++) ThoiQuen.ghi(a.getUUID(), "xoay_lan", "co");
		});
		thuCau(() -> nuotRa("Nuốt Sáng", -1, 8));
		lam(() -> kiem("nuot: cau quay dau dung ten", t.loiVua != null && t.loiVua.getString().contains(a.getGameProfile().name() + " cứ quay đầu"), t.cauVua));
		doi("nuot: hay xoay: giua", 100, () -> t.tDang >= 42);
		lam(() -> kiem("nuot: hay xoay thi gap Buoc Hai", t.dangAn(), t.tDang));
		nuotTheo(null);
		thuCau(() -> t.noiDoan(a, "cuu_ngay", "co", 3));
		lam(() -> kiem("nuot: mot nguoi khong noi cau can hai nguoi", t.loiVua == null, t.cauVua));
		nuotTran(TinhKhi.THU_THE, true);
		lam(() -> {
			for (int i = 0; i < 30; i++) ThoiQuen.ghi(a.getUUID(), "dung_yen", "yen");
			for (int i = 0; i < 90; i++) ThoiQuen.ghi(a.getUUID(), "dung_yen", "yen");
			for (int i = 0; i < 30; i++) ThoiQuen.ghi(b.getUUID(), "dung_yen", "yen");
			for (int i = 0; i < 30; i++) ThoiQuen.ghi(b.getUUID(), "cuu_ngay", "co");
			t.epDoan = true;
			double duoc = NuotSang.nhuThem(t, chieuTen("Tiếng Thét Câm"));
			for (int i = 0; i < 200; i++) ThoiQuen.ghi(b.getUUID(), "dung_yen", "nhuc");
			double khong = NuotSang.nhuThem(t, chieuTen("Tiếng Thét Câm"));
			kiem("nuot: ca nhom dung yen gioi thi nhu them, co nguoi hay nhuc thi khong", duoc == 0.3 && khong == 0, duoc + " / " + khong);
		});
		thuCau(() -> nuotRa("Nuốt Sáng", -1, 8));
		lam(() -> kiem("nuot: nham nguoi hay toi cuu, cau dung ten va so", t.muc == b && t.loiVua != null && t.loiVua.getString().contains(b.getGameProfile().name() + " sẽ chạy tới cứu bạn, như 30 lần"), t.cauVua));
		nuotTheo(null);
		lam(() -> CongTac.dat("thoiquen", false));

		// câu ra mắt theo tính khí
		nuotTran(TinhKhi.THU_THE, false);
		Object[][] raMat = {{TinhKhi.HUNG_HANG, "Ta đợi đủ lâu", "Ngươi mang sáng"}, {TinhKhi.MUU_MO, "Tắt đèn rồi", "Ta sẽ nhắm mắt"}, {TinhKhi.THU_THE, "[tiêu-đề]Ai động đậy", "[tiêu-đề]Đừng nhúc nhích"}};
		for (Object[] x : raMat) {
			thuCau(() -> {
				t.tinhKhi = (TinhKhi) x[0];
				t.noiLuc(0);
			});
			lam(() -> {
				String chu = t.cauVua == null ? "im" : t.cauVua.chu();
				kiem("nuot: cau ra mat khop " + x[0], chu.startsWith((String) x[1]) || chu.startsWith((String) x[2]), chu);
			});
		}
		lam(() -> {
			nuotDonDen();
			tra[1].run();
			tra[0].run();
			donTran();
		});
		cho(5);
	}

	// ---------- Diêm Vương bản 1.5 ----------
	/** Trận mới, tính khí cố định, boss không tự đi. */
	private void diemTran(TinhKhi khi, boolean haiNguoi) {
		lam(() -> {
			List.copyOf(SoTran.dang.values()).forEach(Tran::ketThuc);
			danSan();
			if (haiNguoi) moiNguoi(a, b);
			else moiNguoi(a);
			goiMoi(LoaiBoss.DIEM_VUONG);
		});
		cho(12);
		lam(() -> {
			t.tinhKhi = khi;
			t.boss.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
			t.xep.gioThu = 100000;
		});
	}

	/** Boss ở giữa, a cách 8 khối về phía +x, boss ra chiêu đã ép dạng. */
	private void diemRa(String chieu, int dang) {
		a.quen();
		a.setShiftKeyDown(false);
		a.setYRot(0);
		t.cat();
		t.xoaChoang();
		t.boss.setPos(t.nha.x, t.nha.y, t.nha.z);
		a.setPos(t.nha.add(8, 0, 0));
		t.muc = a;
		t.epBienThe = dang;
		t.raChieu(chieuTen(chieu));
	}

	/** Chờ chiêu và phần chạy nền của nó xong. */
	private void diemHet(String ten) {
		doi("diem: " + ten + ": het chieu", 300, () -> t.ranh());
	}

	/** a chạy vòng quanh boss 0,5 khối mỗi tick tới khi chiêu xong. */
	private void diemChay() {
		viec.add(i -> {
			double g = i / 16.0;
			a.setPos(t.nha.add(Math.cos(g) * 8, 0, Math.sin(g) * 8));
			if (i > 3 && t.dang == null) return true;
			if (i < 300) return false;
			kiem("diem: chay vong: chieu xong", false, "qua 300 tick");
			return true;
		});
	}

	private List<Mob> diemQuan() {
		return t.linh.values().stream().map(x -> x.m).filter(Tran::conSong).toList();
	}

	private boolean diemNoi(String chu) {
		return t.loiVua != null && t.loiVua.getString().contains(chu);
	}

	/** Mở sổ ở lần Phán Xét chẵn mà không phải chạy cả chiêu. */
	private void diemSo(int epAn) {
		t.cat();
		t.xoaChoang();
		a.setShiftKeyDown(false);
		b.setShiftKeyDown(false);
		DiemVuong.Rieng r = DiemVuong.rieng(t);
		r.epAn = epAn;
		r.soXet = 1;
		t.loiVua = null;
		t.tho(80, null);
		DiemVuong.sauXet(t);
	}

	private net.minecraft.world.InteractionResult diemDanh(Nguoi ai) {
		return net.fabricmc.fabric.api.event.player.AttackEntityCallback.EVENT.invoker().interact(ai, w, InteractionHand.MAIN_HAND, DiemVuong.rieng(t).cham, null);
	}

	/** Người bị nêu tên. */
	private Nguoi diemTen() {
		return b.getUUID().equals(DiemVuong.rieng(t).nguoi) ? b : a;
	}

	private void diem15() {
		Runnable[] tra = new Runnable[2];
		int[] khoi = new int[1];
		lam(() -> {
			DqBoss.LOG.info("[Thu] ===== diem15");
			tra[0] = datCong(Map.of("boss15.khung", false, "boss15.ngaunhien", false, "boss15.pha", false, "boss15.choang", true, "boss15.loi", true, "thoiquen", false));
			tra[1] = ThoiQuen.thuBatDau();
			CauHinh.doc();
			khoi[0] = soKhoi();
		});

		// công tắc tắt: số tick báo và kết quả như bản gốc
		diemTran(TinhKhi.THU_THE, false);
		lam(() -> diemRa("Cột Lửa Địa Ngục", 2));
		cho(80);
		lam(() -> kiem("diem: tat, Cot Lua bao 20, dung yen an 5 cot", t.baoDau == 20 && a.trung == 5, "bao " + t.baoDau + ", trung " + a.trung));
		diemHet("tat Cot Lua");
		lam(() -> diemRa("Xích Linh Hồn", 2));
		cho(70);
		lam(() -> kiem("diem: tat, Xich bao 18, keo trung 1, chem hut thi khong tho", t.baoDau == 18 && a.trung == 1 && t.tTrung - 1 == 24 && t.choangTho == 0, "bao " + t.baoDau + ", trung " + a.trung + ", luc " + t.tTrung));
		diemHet("tat Xich");
		lam(() -> diemRa("Phán Xét", 2));
		cho(70);
		lam(() -> kiem("diem: tat, Phan Xet bao 62, ngoai vong trung 1, khong so", t.baoDau == 62 && a.trung == 1 && t.choangTho == 0 && !(t.rieng instanceof DiemVuong.Rieng r && r.so != null), "bao " + t.baoDau + ", trung " + a.trung));
		diemHet("tat Phan Xet");
		lam(() -> diemRa("Thiên Thạch", 2));
		cho(40);
		lam(() -> kiem("diem: tat, Thien Thach bao 32", t.baoDau == 32 && a.trung >= 1, "bao " + t.baoDau + ", trung " + a.trung));
		diemHet("tat Thien Thach");
		lam(() -> diemRa("Phán Quan", 2));
		cho(30);
		lam(() -> {
			kiem("diem: tat, Phan Quan bao 26, hai ho ve canh boss", t.baoDau == 26 && diemQuan().size() == 2 && diemQuan().stream().allMatch(m -> m.position().distanceTo(t.nha) < 7), "bao " + t.baoDau + ", " + diemQuan().size());
			kiem("diem: cau C1 thay cau cu", diemNoi("Trái ghi tội"), t.loiVua == null ? "im" : t.loiVua.getString());
			for (Mob m : diemQuan()) {
				t.linhChet(m);
				m.discard();
			}
			kiem("diem: pha tat thi ha hai Phan Quan khong tho", t.choangTho == 0, t.choangTho);
			t.tho(80, null);
			kiem("diem: pha tat thi khong tho", t.choangTho == 0, t.choangTho);
		});

		// từng dạng
		lam(() -> {
			CongTac.dat("boss15.khung", true);
			CongTac.dat("boss15.ngaunhien", true);
		});
		diemTran(TinhKhi.THU_THE, false);
		for (int dang = 0; dang < 3; dang++) {
			int d0 = dang;
			lam(() -> diemRa("Cột Lửa Địa Ngục", d0));
			cho(45);
			lam(() -> kiem("diem: Cot Lua dang " + d0 + ": lua quanh than tat luc nghi", d0 != 2 || DiemVuong.rieng(t).tatLua > t.tuoi, DiemVuong.rieng(t).tatLua + " / " + t.tuoi));
			cho(60);
			lam(() -> {
				List<DiemVuong.Cot> c = DiemVuong.rieng(t).cot;
				boolean cho = c.size() == 5;
				for (DiemVuong.Cot x : c) cho &= Math.abs(x.c().distanceTo(a.position()) - (d0 == 1 && x.dot() % 2 == 1 ? 3 : 0)) < 0.2;
				if (cho) cho = c.get(1).luc() - c.get(0).luc() == 12 && c.get(3).luc() - c.get(2).luc() == (d0 == 2 ? 32 : 12);
				kiem("diem: Cot Lua dang " + d0 + ": cho dat va nhip", cho, c);
				kiem("diem: Cot Lua dang " + d0 + ": dung yen trung khong qua 5", a.trung == (d0 == 1 ? 3 : 5) && t.baoNgan >= 24, "trung " + a.trung + ", bao " + t.baoNgan);
			});
			diemHet("Cot Lua " + d0);
			lam(() -> diemRa("Cột Lửa Địa Ngục", d0));
			diemChay();
			lam(() -> kiem("diem: Cot Lua dang " + d0 + ": chay deu thi thoat", a.trung == 0, a.trung));
			diemHet("Cot Lua chay " + d0);
		}

		// Xích: a là người duy nhất
		for (int dang = 0; dang < 3; dang++) {
			int d0 = dang;
			int chem = d0 == 2 ? 76 : 64;
			lam(() -> diemRa("Xích Linh Hồn", d0));
			cho(chem + 6);
			lam(() -> kiem("diem: Xich dang " + d0 + ": o xa thi chi an nhip keo", a.trung == 1 && t.tTrung - 1 == 24 && t.baoNgan >= 24, "trung " + a.trung + ", luc " + t.tTrung + ", bao " + t.baoNgan));
			diemHet("Xich " + d0);
			lam(() -> diemRa("Xích Linh Hồn", d0));
			cho(30);
			lam(() -> a.setPos(t.nha.add(3, 0, 0)));
			cho(chem - 34);
			lam(() -> kiem("diem: Xich dang " + d0 + ": truoc luc chem moi an 1", a.trung == 1, a.trung));
			cho(10);
			lam(() -> kiem("diem: Xich dang " + d0 + ": dung sat thi an them dung mot nhat chem", a.trung == 2, a.trung));
			diemHet("Xich sat " + d0);
		}
		diemTran(TinhKhi.THU_THE, true);
		lam(() -> {
			b.quen();
			diemRa("Xích Linh Hồn", 1);
			t.cat();
			b.setPos(t.nha.add(-12, 0, 0));
			t.raChieu(chieuTen("Xích Linh Hồn"));
		});
		cho(60);
		lam(() -> kiem("diem: Xich Doi Nguoi: nhay sang nguoi xa thu nhi, con 24 tick", a.trung == 1 && b.trung == 0 && t.tTrung - 1 == 36, "a " + a.trung + ", b " + b.trung + ", luc " + t.tTrung));
		diemHet("Xich Doi Nguoi");

		// Phán Xét
		diemTran(TinhKhi.THU_THE, false);
		Vec3[] tam = new Vec3[1];
		lam(() -> diemRa("Phán Xét", 0));
		cho(3);
		lam(() -> {
			var vet = w.getEntities(net.minecraft.world.entity.EntityTypes.TEXT_DISPLAY, x -> x.position().distanceTo(t.nha) < 20);
			tam[0] = vet.isEmpty() ? null : vet.getFirst().position().add(0, -0.08, 0);
			kiem("diem: Phan Xet dung: co vong", tam[0] != null, vet.size());
			if (tam[0] != null) a.setPos(tam[0]);
		});
		cho(70);
		lam(() -> kiem("diem: Phan Xet dung: trong vong thi thoat", a.trung == 0 && t.baoNgan >= 24, "trung " + a.trung + ", bao " + t.baoNgan));
		diemHet("Phan Xet 0");
		for (int dang = 1; dang < 3; dang++) {
			int d0 = dang;
			lam(() -> diemRa("Phán Xét", d0));
			cho(40);
			lam(() -> {
				DiemVuong.Rieng r = DiemVuong.rieng(t);
				double doi = r.vong.getFirst().subtract(r.vongCu.getFirst()).horizontalDistance();
				kiem("diem: Phan Xet dang " + d0 + ": hinh vong", d0 == 1 ? Math.abs(doi - 3) < 0.1 && r.banKinh == 2.4 : doi < 0.1 && Math.abs(r.banKinh - 1.6) < 0.01, f(doi) + ", r " + f(r.banKinh));
				a.setPos(r.vong.getFirst());
			});
			cho(40);
			lam(() -> kiem("diem: Phan Xet dang " + d0 + ": trong vong cuoi thi thoat", a.trung == 0 && t.baoNgan >= 24, "trung " + a.trung + ", bao " + t.baoNgan));
			diemHet("Phan Xet " + d0);
			lam(() -> diemRa("Phán Xét", d0));
			cho(40);
			lam(() -> {
				DiemVuong.Rieng r = DiemVuong.rieng(t);
				// chỗ từng an toàn (tâm cũ lùi ra, hoặc mép vòng cũ) mà giờ ngoài mọi vòng cuối
				Vec3 goc = r.vongCu.getFirst();
				Vec3 lui = d0 == 1 ? goc.add(Mau.huong(r.vong.getFirst(), goc).scale(0.9)) : goc.add(2.1, 0, 0);
				for (int k = 0; k < 16 && diemTrongVong(lui); k++) lui = goc.add(Mau.xoayNgang(new Vec3(2.1, 0, 0), k * 22.5));
				a.setPos(lui);
			});
			cho(40);
			lam(() -> kiem("diem: Phan Xet dang " + d0 + ": ngoai vong cuoi trung dung mot lan", a.trung == 1, a.trung));
			diemHet("Phan Xet ngoai " + d0);
		}

		// Thiên Thạch, tính từ bản gốc: 1 nổ (sổ đã trúng chung) + vũng lửa nhịp 14, sống 70 tick, tính cả hai đầu (0, 14 ... 70) = 6; viên kia cách từ 2,5 > tầm vũng 2,45
		for (int dang = 0; dang < 3; dang++) {
			int d0 = dang;
			diemTran(TinhKhi.THU_THE, false);
			lam(() -> diemRa("Thiên Thạch", d0));
			cho(3);
			lam(() -> {
				if (d0 == 1) {
					List<Vec3> c = DiemVuong.rieng(t).tang;
					kiem("diem: Roi Noi: tu xa toi gan boss", c.size() == 2 && c.get(0).distanceTo(t.nha) >= c.get(1).distanceTo(t.nha), c);
				}
				if (d0 == 2) kiem("diem: Vanh Dai: giua trong", DiemVuong.rieng(t).tang.stream().allMatch(x -> Math.abs(x.subtract(a.position()).horizontalDistance() - 6) < 0.1), DiemVuong.rieng(t).tang);
			});
			// đếm sau khi mọi vũng tắt: Rơi Nối mà viên dưới chân rơi sau (tick 42) thì nhịp lửa cuối rơi vào khoảng tick 137, không chờ số tick cố định
			diemHet("Thien Thach " + d0);
			lam(() -> {
				int muon = d0 == 2 ? 0 : 7;
				kiem("diem: Thien Thach dang " + d0 + ": dung tai cho", a.trung == muon && t.baoNgan >= 24, "trung " + a.trung + " / " + muon + " (1 no + 6 nhip lua), bao " + t.baoNgan);
			});
			lam(() -> diemRa("Thiên Thạch", d0));
			cho(3);
			lam(() -> a.setPos(d0 == 2 ? DiemVuong.rieng(t).tang.getFirst() : t.nha.add(-9, 0, 0)));
			diemHet("Thien Thach doi " + d0);
			lam(() -> kiem("diem: Thien Thach dang " + d0 + (d0 == 2 ? ": tren vanh thi trung, khong qua ban goc" : ": roi xa thi thoat"), d0 == 2 ? a.trung == 7 : a.trung == 0, "trung " + a.trung + (d0 == 2 ? " / 7 (1 no + 6 nhip lua)" : " / 0")));
		}

		// Phán Quan: ba cách ra, hạ cả hai thì thở 6 giây
		lam(() -> CongTac.dat("boss15.pha", true));
		for (int dang = 0; dang < 3; dang++) {
			int d0 = dang;
			diemTran(TinhKhi.THU_THE, false);
			lam(() -> diemRa("Phán Quan", d0));
			cho(35);
			lam(() -> {
				List<Mob> q = diemQuan();
				boolean dung = t.baoNgan >= 24 && q.size() == (d0 == 2 ? 1 : 2);
				if (dung && d0 == 0) dung = q.stream().allMatch(m -> m.position().distanceTo(t.nha) < 7);
				if (dung && d0 == 1) dung = q.get(0).distanceTo(q.get(1)) >= 10;
				kiem("diem: Phan Quan dang " + d0, dung, q.size() + ", bao " + t.baoNgan);
			});
			cho(60);
			lam(() -> {
				List<Mob> q = diemQuan();
				kiem("diem: Phan Quan dang " + d0 + ": du hai", q.size() == 2, q.size());
				for (Mob m : q) {
					t.linhChet(m);
					m.discard();
				}
				kiem("diem: ha hai Phan Quan thi tho 120, dang " + d0, t.choangTho == 120, t.choangTho);
				t.xoaChoang();
			});
		}

		// hai khoảng thở còn lại, và sổ ở lần Phán Xét thứ hai
		diemTran(TinhKhi.THU_THE, false);
		lam(() -> diemRa("Xích Linh Hồn", 0));
		doi("diem: tho: chem hut", 120, () -> t.dang == null);
		lam(() -> kiem("diem: xich chem hut thi tho 60", t.choangTho == 60, t.choangTho));
		lam(() -> {
			DiemVuong.rieng(t).epAn = 1;
			diemRa("Phán Xét", 0);
		});
		doi("diem: tho: Phan Xet 1", 120, () -> t.dang == null);
		lam(() -> kiem("diem: Phan Xet le thi tho 80, chua co so", t.choangTho == 80 && DiemVuong.rieng(t).so == null, t.choangTho));
		lam(() -> diemRa("Phán Xét", 0));
		doi("diem: tho: Phan Xet 2", 120, () -> t.dang == null);
		lam(() -> {
			DiemVuong.Rieng r = DiemVuong.rieng(t);
			kiem("diem: Phan Xet chan thi tuyen an, so con do", t.choangTho >= 99 && r.so != null && !r.so.isRemoved() && !r.cham.isRemoved() && diemNoi(a.getGameProfile().name()), t.choangTho + ", " + r.cau);
		});

		// Cãi Án Oan
		diemTran(TinhKhi.THU_THE, true);
		lam(() -> {
			diemSo(0);
			Nguoi ten = diemTen();
			var ra = diemDanh(ten == a ? b : a);
			kiem("diem: an: nguoi khac danh thi khong tinh", ra == net.minecraft.world.InteractionResult.PASS && DiemVuong.rieng(t).so != null && t.choang == 0, ra);
			ten.setShiftKeyDown(true);
		});
		cho(25);
		lam(() -> kiem("diem: an oan ma nhan thi khong choang, so khep", t.choang == 0 && DiemVuong.rieng(t).so == null && t.choangTho > 0 && diemNoi("Hết hạn trả lời"), t.choang + ", tho " + t.choangTho));
		lam(() -> {
			diemSo(0);
			var ra = diemDanh(diemTen());
			kiem("diem: an oan cai dung thi choang 100", ra == net.minecraft.world.InteractionResult.FAIL && t.choang == 100 && DiemVuong.rieng(t).so == null && diemNoi("Chấp nhận kháng nghị"), ra + ", " + t.choang);
			diemSo(1);
			diemTen().setShiftKeyDown(true);
		});
		cho(10);
		lam(() -> kiem("diem: an that: giu Shift chua du 1 giay thi chua tinh", t.choang == 0 && DiemVuong.rieng(t).so != null, t.choang));
		cho(15);
		lam(() -> kiem("diem: an that nhan dung thi choang", t.choang > 90 && diemNoi("Nhận tội nhanh thế"), t.choang));
		lam(() -> {
			diemSo(1);
			diemDanh(diemTen());
			kiem("diem: an that ma cai thi khong choang", t.choang == 0 && DiemVuong.rieng(t).so == null && diemNoi("Hết hạn trả lời"), t.choang);
			diemSo(1);
		});
		cho(105);
		lam(() -> kiem("diem: khong tra loi thi so khep, co loi", t.choang == 0 && DiemVuong.rieng(t).so == null && diemNoi("Hết hạn trả lời"), t.choang));
		lam(() -> {
			CongTac.dat("boss15.pha", false);
			diemSo(1);
			kiem("diem: pha tat thi khong co so", DiemVuong.rieng(t).so == null && t.choangTho == 0, t.choangTho);
			CongTac.dat("boss15.pha", true);
			kiem("diem: khong khoi nao cua san bi doi", soKhoi() == khoi[0], soKhoi() + " / " + khoi[0]);
		});

		// việc đếm được, và mỗi bản án đúng sự thật hoặc sai rõ ràng
		diemTran(TinhKhi.THU_THE, true);
		lam(() -> {
			b.setPos(a.position().add(1, 0, 0));
			DqBoss.uongXong(a, new ItemStack(Items.POTION), 20);
			danh(a, t.boss, 30);
			Guc.ep(b, true);
		});
		cho(3);
		lam(() -> Guc.ep(b, false));
		cho(3);
		lam(() -> {
			DiemVuong.Rieng r = DiemVuong.rieng(t);
			kiem("diem: dem uong, danh trung, guc, do ban", r.uong.getOrDefault(a.getUUID(), 0) == 1 && r.trung.getOrDefault(a.getUUID(), 0) == 1 && r.guc.getOrDefault(b.getUUID(), 0) == 1 && r.daDo.contains(a.getUUID()), r.uong + " " + r.trung + " " + r.guc + " " + r.daDo.size());
			List<String> sai = new ArrayList<>();
			for (int i = 0; i < 60; i++) {
				diemSo(i % 2);
				if (!diemAnKhop(r, i % 2 == 1)) sai.add((i % 2 == 1 ? "that: " : "oan: ") + r.cau);
			}
			kiem("diem: 60 ban an deu khop su that", sai.isEmpty(), sai);
		});

		// đòn giả
		for (String[] x : new String[][] {{"Phán Xét", "Thiên Thạch"}, {"Xích Linh Hồn", "Cột Lửa Địa Ngục"}}) {
			diemTran(TinhKhi.MUU_MO, false);
			lam(() -> {
				t.gd = 2;
				t.nhuThu = 1;
				a.quen();
				for (int i = 0; i < 80 && (t.giaThat == null || !t.chieuDang.ten().equals(x[0])); i++) {
					t.cat();
					t.muc = a;
					t.epBienThe = 0;
					t.raChieu(null);
				}
				kiem("diem: rut duoc " + x[0] + " gia", t.giaThat != null && t.chieuDang.ten().equals(x[0]), t.chieuDang.ten());
				t.nhuThu = 0;
			});
			cho(20);
			lam(() -> kiem("diem: " + x[0] + " gia khong ai mat mau", a.trung == 0 && t.soTrung == 0, a.trung));
			doi("diem: sau " + x[0] + " gia la " + x[1], 60, () -> t.giaThat == null && t.chieuDang.ten().equals(x[1]));
			cho(3);
			lam(() -> kiem("diem: chieu that sau " + x[0] + " bao du", t.baoNgan >= 24, t.baoNgan));
		}

		// Lời Đoán và thói quen
		String[][] ne = {{"trai", "lần trên mười", "1"}, {"phai", "bên phải", "-1"}, {"lui", "chạy lùi", "0"}};
		Runnable[] so = new Runnable[1];
		for (String[] x : ne) {
			// mỗi hướng một trận: một trận không nói lại câu đã nói, câu đoán sai chỉ có một
			diemTran(TinhKhi.THU_THE, false);
			lam(() -> {
				so[0] = ThoiQuen.thuBatDau();
				CongTac.dat("thoiquen", true);
				for (int i = 0; i < 20; i++) ThoiQuen.ghi(a.getUUID(), "huong_ne", x[0]);
				t.epDoan = true;
				t.xep.gioThu += 1000;
				t.loiVua = null;
				diemRa("Cột Lửa Địa Ngục", 0);
			});
			cho(2);
			lam(() -> kiem("diem: loi doan " + x[0], diemNoi(a.getGameProfile().name()) && diemNoi(x[1]) && (!x[0].equals("trai") || diemNoi("10 lần")), t.loiVua == null ? "im" : t.loiVua.getString()));
			cho(55);
			lam(() -> {
				List<DiemVuong.Cot> c = DiemVuong.rieng(t).cot;
				Vec3 h = c.get(1).c().subtract(a.position());
				// a quay mặt về boss là quay về -x nên bên trái là +z
				int z = Integer.parseInt(x[2]);
				kiem("diem: Don Duong ve phia " + x[0], z == 0 ? h.x > 2.5 && Math.abs(h.z) < 0.5 : h.z * z > 2.5 && Math.abs(h.x) < 0.5, h);
				t.xep.gioThu += 1000; // qua nhịp 8 giây kể từ câu Lời Đoán
				t.loiVua = null;
				a.setPos(a.position().add(x[0].equals("lui") ? new Vec3(0, 0, 3) : new Vec3(-3, 0, 0)));
			});
			doi("diem: doan sai " + x[0] + ": chieu xong", 200, () -> t.dang == null);
			cho(2);
			lam(() -> {
				kiem("diem: ne huong khac thi nhan doan sai " + x[0], diemNoi("Lời khai mới"), t.loiVua == null ? "im" : t.loiVua.getString());
				CongTac.dat("thoiquen", false);
				so[0].run();
			});
			diemHet("doan " + x[0]);
		}
		diemTran(TinhKhi.THU_THE, true);
		lam(() -> {
			so[0] = ThoiQuen.thuBatDau();
			CongTac.dat("thoiquen", true);
			for (int i = 0; i < 20; i++) ThoiQuen.ghi(a.getUUID(), "khoang_cach", "xa");
			t.epDoan = true;
			b.setPos(t.nha.add(-4, 0, 0));
			t.loiVua = null;
			diemRa("Xích Linh Hồn", 0);
		});
		cho(2);
		lam(() -> kiem("diem: loi doan dung xa", diemNoi(a.getGameProfile().name() + " đứng xa nhất 2"), t.loiVua == null ? "im" : t.loiVua.getString()));
		cho(30);
		lam(() -> a.setPos(t.nha.add(3, 0, 0)));
		cho(38);
		lam(() -> kiem("diem: doi dung xa gap Keo Hai Nhip (chua chem o tick 70)", a.trung == 1, a.trung));
		cho(10);
		lam(() -> {
			kiem("diem: Keo Hai Nhip chem sau", a.trung == 2, a.trung);
			CongTac.dat("thoiquen", false);
			so[0].run();
		});
		diemHet("doan xa");
		diemTran(TinhKhi.THU_THE, false);
		thuCau(() -> t.noiDoan(a, "khoang_cach", "xa", 5));
		lam(() -> kiem("diem: mot nguoi khong dung cau can hai nguoi", t.loiVua == null, t.cauVua));

		// câu ra mắt theo tính khí
		Object[][] raMat = {{TinhKhi.HUNG_HANG, "Miễn tranh", "Án đã"}, {TinhKhi.MUU_MO, "Bị cáo cứ", "Bản toà để"}, {TinhKhi.THU_THE, "Phiên này sẽ", "Mời bị cáo"}};
		for (Object[] x : raMat) {
			thuCau(() -> {
				t.tinhKhi = (TinhKhi) x[0];
				t.noiLuc(0);
			});
			lam(() -> {
				String chu = t.cauVua == null ? "im" : t.cauVua.chu().replaceFirst("^\\[tiêu-đề]", "");
				kiem("diem: cau ra mat khop " + x[0], chu.startsWith((String) x[1]) || chu.startsWith((String) x[2]), chu);
			});
		}
		lam(() -> {
			tra[1].run();
			tra[0].run();
			donTran();
		});
		cho(5);
	}

	private boolean diemTrongVong(Vec3 c) {
		DiemVuong.Rieng r = DiemVuong.rieng(t);
		return r.vong.stream().anyMatch(v -> v.subtract(c).horizontalDistance() < r.banKinh + 0.3);
	}

	/** Câu án đang mở có đúng sổ đếm (that) hoặc sai rõ ràng (oan). */
	private boolean diemAnKhop(DiemVuong.Rieng r, boolean that) {
		java.util.UUID u = r.nguoi;
		String s = r.cau.replace(diemTen().getGameProfile().name(), "X");
		var m = java.util.regex.Pattern.compile("\\d+").matcher(s);
		int n = m.find() ? Integer.parseInt(m.group()) : -1;
		int thuc = s.contains("đã gục") ? r.guc.getOrDefault(u, 0) : s.contains("đã uống") ? r.uong.getOrDefault(u, 0) : s.contains("đánh trúng") ? r.trung.getOrDefault(u, 0) : -1;
		if (thuc >= 0) return that ? n == thuc : n - thuc >= 3 && (!s.contains("đánh trúng") || n >= 2 * thuc);
		boolean dung = s.contains("đứng ngoài") ? r.ngoai.contains(u) : s.contains("chưa từng đỡ") ? !r.daDo.contains(u) && !r.nghiDo.contains(u) : r.daKeo.contains(u);
		return dung == that;
	}

	// ---------- Mộc Tinh bản 1.5 ----------
	private Vec3 mocGoc = Vec3.ZERO;
	private Vec3 mocBoss = Vec3.ZERO;

	/** Trận mới, tính khí cố định để bài không phụ thuộc lúc bốc. */
	private void mocTran(TinhKhi khi) {
		tranKhung();
		lam(() -> t.tinhKhi = khi);
	}

	/** a đứng cách boss 8 khối, boss ra chiêu đã ép dạng. */
	private void mocRa(String chieu, int dang) {
		a.quen();
		a.setPos(t.boss.position().add(8, 0, 0));
		mocGoc = a.position();
		mocBoss = t.boss.position();
		t.cat();
		t.xoaChoang();
		t.muc = a;
		t.epBienThe = dang;
		t.raChieu(chieuTen(chieu));
	}

	/** Sau khi chiêu khoá chỗ thì dời a tới dung; muon là số đòn (-1: từ 1 trở lên). chuan giữ sát thương của bản gốc. */
	private void mocDang(String ten, String chieu, int dang, java.util.function.Supplier<Vec3> dung, int doiTick, int muon, double[] chuan) {
		lam(() -> mocRa(chieu, dang));
		cho(2);
		lam(() -> a.setPos(dung.get()));
		cho(doiTick);
		lam(() -> {
			if (chuan[0] == 0) chuan[0] = a.nangNhat;
			boolean so = muon < 0 ? t.soTrung >= 1 : t.soTrung == muon;
			boolean st = muon == 0 || Math.abs(a.nangNhat - chuan[0]) < 0.01;
			kiem("moc: " + ten, so && st && t.baoNgan >= 24, "trung " + t.soTrung + ", st " + f(a.nangNhat) + " / " + f(chuan[0]) + ", bao " + t.baoNgan);
		});
		doi("moc: " + ten + ": het chieu", 300, () -> t.ranh());
	}

	private Vec3 mocVong(int i) {
		return MocTinh.rieng(t).vong.get(i);
	}

	/** Hướng khe của Rễ Khép: năm vòng cộng lại lệch về phía đối diện khe. */
	private Vec3 mocKhe() {
		Vec3 tong = Vec3.ZERO;
		for (Vec3 v : MocTinh.rieng(t).vong) tong = tong.add(v.subtract(mocGoc));
		return tong.horizontal().normalize().scale(-1);
	}

	private net.minecraft.world.InteractionResult mocCham(Vec3 cho) {
		var hit = new net.minecraft.world.phys.BlockHitResult(cho, net.minecraft.core.Direction.UP, BlockPos.containing(cho).below(), false);
		return net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.invoker().interact(a, w, InteractionHand.MAIN_HAND, hit);
	}

	/** Số khối lửa hoặc đuốc quanh c. */
	private int mocLua(Vec3 c) {
		int n = 0;
		for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(c).offset(-6, -1, -6), BlockPos.containing(c).offset(6, 2, 6)))
			if (w.getBlockState(p).is(Blocks.FIRE) || w.getBlockState(p).is(Blocks.TORCH)) n++;
		return n;
	}

	/** Giữ lại đúng đám mây dưới chân a. */
	private MocTinh.May mocMay() {
		var ds = MocTinh.rieng(t).may;
		MocTinh.May gan = ds.stream().filter(m -> !m.tat).min(java.util.Comparator.comparingDouble(m -> m.c.distanceToSqr(mocGoc))).orElseThrow();
		for (MocTinh.May m : ds) if (m != gan) m.tat = true;
		return gan;
	}

	private List<Mob> mocMam(boolean lep) {
		return t.linh.values().stream().map(x -> x.m).filter(m -> Tran.conSong(m) && m.entityTags().contains(MocTinh.MAM_LEP) == lep).toList();
	}

	private void moc15() {
		Runnable[] tra = new Runnable[2];
		lam(() -> {
			DqBoss.LOG.info("[Thu] ===== moc");
			tra[0] = datCong(Map.of("boss15.khung", false, "boss15.ngaunhien", false, "boss15.pha", false, "boss15.choang", true, "boss15.loi", true, "thoiquen", false));
			tra[1] = ThoiQuen.thuBatDau(); // sổ riêng, không đụng dữ liệu thật
			CauHinh.doc();
		});

		// công tắc tắt: dạng gốc, số tick báo cũ
		mocTran(TinhKhi.THU_THE);
		for (String chieu : new String[] {"Rễ Trói", "Mưa Gai", "Bào Tử Độc", "Mầm Sống"}) {
			lam(() -> mocRa(chieu, 2));
			cho(3);
			lam(() -> kiem("moc: tat, " + chieu + " bao nhu cu", t.bienThe(3) == 0 && t.baoDau == BAO_CU.get(chieu), "bao " + t.baoDau));
			if (chieu.equals("Mầm Sống")) {
				// bản gốc: không ai chặt thì mầm sống 300 tick kể từ lúc mọc, chiêu còn chạy nền tới lúc đó
				cho(280);
				lam(() -> kiem("moc: tat, mam con song o tick 280", mocMam(false).size() == 3 && !t.ranh(), mocMam(false).size()));
			}
			doi("moc: tat, " + chieu + " het", 300, () -> t.ranh());
		}

		// từng dạng
		lam(() -> {
			CongTac.dat("boss15.khung", true);
			CongTac.dat("boss15.ngaunhien", true);
		});
		mocTran(TinhKhi.THU_THE);
		double[] re = new double[1];
		mocDang("Re Don trung mot lan", "Rễ Trói", 0, () -> mocGoc, 40, -1, re);
		mocDang("Re Khep dung giua thi thoat", "Rễ Trói", 1, () -> mocGoc, 40, 0, re);
		mocDang("Re Khep lot qua khe thi thoat", "Rễ Trói", 1, () -> mocGoc.add(mocKhe().scale(3)), 40, 0, re);
		mocDang("Re Khep cho hai vong chong nhau trung mot lan", "Rễ Trói", 1, () -> mocVong(0).lerp(mocVong(1), 0.5), 40, 1, re);
		mocDang("Re Duoi dung lech sang ben thi thoat", "Rễ Trói", 2, () -> mocGoc.add(0, 0, 3), 55, 0, re);
		mocDang("Re Duoi giua hai vong trung mot lan", "Rễ Trói", 2, () -> mocVong(0).lerp(mocVong(1), 0.5), 55, 1, re);
		double[] gai = new double[1];
		java.util.function.Supplier<Vec3> lech = () -> mocBoss.add(Mau.xoayNgang(mocGoc.subtract(mocBoss), 13));
		mocDang("Quat Deu trung mot lan", "Mưa Gai", 0, () -> mocGoc, 50, 1, gai);
		mocDang("Quat Ho Giua dung yen thi thoat", "Mưa Gai", 1, () -> mocGoc, 50, 0, gai);
		mocDang("Quat Ho Giua lech 13 do trung mot lan", "Mưa Gai", 1, lech, 50, 1, gai);
		mocDang("Hai Nhip dung giua trung mot lan", "Mưa Gai", 2, () -> mocGoc, 55, 1, gai);
		mocDang("Hai Nhip lech 13 do trung mot lan", "Mưa Gai", 2, lech, 55, 1, gai);
		lam(() -> mocRa("Mưa Gai", 2));
		cho(35);
		lam(() -> a.setPos(mocBoss.add(Mau.xoayNgang(mocGoc.subtract(mocBoss), 13))));
		cho(20);
		lam(() -> kiem("moc: Hai Nhip an nhip dau roi buoc sang nhip sau van mot lan", t.soTrung == 1, t.soTrung));
		double[] doc = new double[1];
		mocDang("Dam Dung trung", "Bào Tử Độc", 0, () -> mocGoc, 34, -1, doc);
		mocDang("Dam Troi trung mot lan moi nhip", "Bào Tử Độc", 1, () -> mocGoc, 34, 1, doc);
		mocDang("Vanh Khan trong long thi thoat", "Bào Tử Độc", 2, () -> mocBoss.add(1, 0, 0), 34, 0, doc);
		mocDang("Vanh Khan tren vanh trung mot lan", "Bào Tử Độc", 2, () -> mocBoss.add(4, 0, 0), 34, 1, doc);

		// Mầm Sống: ba cách mọc, mầm lép không hồi máu, chặt hết mầm thật thì thở
		lam(() -> CongTac.dat("boss15.pha", true));
		for (int dang = 0; dang < 3; dang++) {
			int d0 = dang;
			mocTran(TinhKhi.THU_THE);
			lam(() -> mocRa("Mầm Sống", d0));
			cho(30);
			lam(() -> {
				List<Mob> that = mocMam(false);
				int lep = mocMam(true).size();
				boolean dung = that.size() == 3 && lep == (d0 == 2 ? 1 : 0) && t.baoNgan >= 24;
				if (d0 == 0) dung &= that.get(0).distanceTo(that.get(1)) > 6 && that.get(1).distanceTo(that.get(2)) > 6;
				if (d0 == 1) dung &= that.stream().allMatch(m -> m.distanceTo(that.get(0)) < 4 && m.position().distanceTo(mocBoss) > 6);
				kiem("moc: Mam Song dang " + d0, dung, that.size() + " that, " + lep + " lep");
				for (Mob m : that) {
					t.linhChet(m);
					m.discard();
				}
				kiem("moc: chat mam cuoi thi tho 100 tick, dang " + d0, t.choangTho == 100, t.choangTho);
				t.boss.setHealth(t.boss.getMaxHealth() - 40);
			});
			cho(45);
			lam(() -> kiem("moc: het mam that thi boss khong hoi mau, dang " + d0, Math.abs(t.boss.getMaxHealth() - 40 - t.boss.getHealth()) < 0.01 && mocMam(true).size() == (d0 == 2 ? 1 : 0), f(t.boss.getHealth())));
		}

		// hai khoảng thở còn lại
		mocTran(TinhKhi.THU_THE);
		Object[][] tho = {{"Rễ Trói", 2, 80}, {"Rễ Trói", 0, 0}, {"Mưa Gai", 2, 60}, {"Mưa Gai", 0, 0}};
		for (Object[] x : tho) {
			lam(() -> mocRa((String) x[0], (int) x[1]));
			doi("moc: tho: chieu xong", 200, () -> t.dang == null);
			lam(() -> kiem("moc: tho sau " + x[0] + " dang " + x[1], t.choangTho == (int) x[2], t.choangTho));
			doi("moc: tho: het", 200, () -> t.ranh() && t.choangTho == 0);
		}
		lam(() -> {
			t.tinhKhi = TinhKhi.HUNG_HANG;
			mocRa("Mưa Gai", 2);
		});
		doi("moc: tho Tia Canh: chieu xong", 200, () -> t.dang == null);
		lam(() -> kiem("moc: Tia Canh tho dai them 1 giay", t.choangTho == 80, t.choangTho));

		// đòn giả Rễ Khô
		mocTran(TinhKhi.MUU_MO);
		lam(() -> {
			t.gd = 2;
			t.nhuThu = 1;
			a.quen();
			t.epBienThe = 0;
			for (int i = 0; i < 60 && t.giaThat == null; i++) {
				t.cat();
				t.muc = a;
				t.raChieu(null);
			}
			kiem("moc: rut duoc Re Kho", t.giaThat != null, t.chieuDang.ten());
			t.nhuThu = 0;
		});
		cho(14);
		lam(() -> kiem("moc: Re Kho khong ai mat mau", a.trung == 0 && t.soTrung == 0, a.trung));
		doi("moc: sau Re Kho la Mua Gai", 40, () -> t.giaThat == null && t.chieuDang.ten().equals("Mưa Gai"));
		cho(3);
		lam(() -> kiem("moc: chieu that bao du", t.baoNgan >= 24, t.baoNgan));

		// đốt mây bào tử
		MocTinh.May[] may = new MocTinh.May[1];
		int[] so = new int[1];
		mocTran(TinhKhi.THU_THE);
		lam(() -> {
			moiNguoi(a, b);
			t.boss.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
			// đồng hồ thử của bộ xếp lời: để -1 thì "+= 1000" ra số nhỏ hơn giờ server của câu ra mắt, mọi lời phụ bị nhịp 8 giây bỏ
			t.xep.gioThu = 100000;
		});
		cho(12);
		lam(() -> {
			mocRa("Bào Tử Độc", 0);
			a.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.TORCH));
		});
		cho(34);
		lam(() -> {
			may[0] = mocMay();
			t.boss.setPos(may[0].c.add(-12, 0, 0));
		});
		cho(2);
		thuCau(() -> {
			var ra = mocCham(may[0].c);
			kiem("moc: cham khi may chua vang thi khong choang, khong dat duoc", may[0].song && !may[0].vang && ra == net.minecraft.world.InteractionResult.FAIL && t.choang == 0 && mocLua(may[0].c) == 0, ra + ", " + t.choang);
		});
		lam(() -> {
			kiem("moc: cham hut co loi", t.cauVua != null && t.cauVua.chu().startsWith("Ngươi đốt cỏ"), t.cauVua);
			t.boss.setPos(may[0].c);
		});
		cho(3);
		thuCau(() -> {
			kiem("moc: boss buoc vao thi may vang", may[0].vang, may[0].vang);
			var ra = mocCham(may[0].c);
			so[0] = t.soTrung;
			kiem("moc: cham luc vang thi choang 80", ra == net.minecraft.world.InteractionResult.FAIL && t.choang == 80 && may[0].tat, ra + ", " + t.choang);
			kiem("moc: khong lua, duoc van tren tay", mocLua(may[0].c) == 0 && a.getMainHandItem().is(Items.TORCH) && a.getMainHandItem().getCount() == 1, mocLua(may[0].c));
		});
		lam(() -> kiem("moc: loi luc bi dot", t.cauVua != null && t.cauVua.chu().startsWith("Lửa à"), t.cauVua));
		cho(40);
		lam(() -> {
			kiem("moc: may da dot thi het doc", t.soTrung == so[0], t.soTrung + " / " + so[0]);
			t.xep.gioThu += 1000;
			t.cauVua = null;
		});
		doi("moc: het choang", 120, () -> t.choang == 0);
		cho(2);
		lam(() -> {
			kiem("moc: loi het choang", t.cauVua != null && t.cauVua.chu().startsWith("Ta sẽ nhớ"), t.cauVua);
			t.muc = b;
			t.raChieu(chieuTen("Mưa Gai"));
			kiem("moc: nham nguoi cam duoc", t.muc == a && t.uuTienChieu == 1, t.uuTienChieu);
			t.cat();
			CongTac.dat("boss15.pha", false);
		});
		doi("moc: don may cu", 200, () -> t.ranh());
		lam(() -> mocRa("Bào Tử Độc", 1));
		cho(34);
		lam(() -> {
			may[0] = mocMay();
			t.boss.setPos(may[0].c);
		});
		cho(3);
		lam(() -> {
			var ra = mocCham(may[0].c);
			kiem("moc: pha tat thi may khong vang, bam duoc nhu thuong", !may[0].vang && ra == net.minecraft.world.InteractionResult.PASS && t.choang == 0, ra);
		});

		// Lời Đoán và thói quen
		mocTran(TinhKhi.THU_THE);
		lam(() -> {
			CongTac.dat("thoiquen", true);
			for (int i = 0; i < 20; i++) ThoiQuen.ghi(a.getUUID(), "huong_ne", "trai");
			t.epDoan = true;
			t.xep.gioThu = 100000;
			mocRa("Rễ Trói", 2);
		});
		cho(2);
		lam(() -> {
			Vec3 h = mocVong(1).subtract(mocVong(0));
			// a quay mặt về boss là quay về -x nên bên trái là +z
			kiem("moc: Re Duoi chay ve ben trai", h.z > 2 && Math.abs(h.x) < 1, h);
			String thay = t.loiVua == null ? "im" : t.loiVua.getString();
			kiem("moc: cau 7 dung ten va so", thay.contains(a.getGameProfile().name() + ", mầm nghiêng") && thay.contains("20 lần"), thay);
			t.xep.gioThu += 1000;
			a.setPos(mocGoc.add(0, 0, -3));
		});
		doi("moc: doan sai: chieu xong", 200, () -> t.dang == null);
		cho(2);
		lam(() -> kiem("moc: ne huong khac thi nhan doan sai", t.cauVua != null && t.cauVua.chu().startsWith("Mầm này"), t.cauVua));
		thuCau(() -> t.noiDoan(a, "khoang_cach", "xa", 1));
		lam(() -> {
			kiem("moc: mot nguoi khong dung cau can hai nguoi", t.loiVua == null, t.cauVua);
			for (int i = 0; i < 20; i++) ThoiQuen.ghi(a.getUUID(), "moc_thuoc", "t4");
			a.setHealth(8);
			t.chieuTruoc = null;
			MocTinh.rieng(t).choDoi = 0;
			Chieu goc = chieuTen("Rễ Trói");
			List<String> ra = new ArrayList<>();
			for (int i = 0; i < 5; i++) ra.add(MocTinh.doiChieu(t, goc).ten());
			kiem("moc: de danh Mua Gai, toi da 1 trong 4 chieu", ra.equals(List.of("Mưa Gai", "Rễ Trói", "Rễ Trói", "Rễ Trói", "Mưa Gai")), ra);
			a.setHealth(a.getMaxHealth());
			moiNguoi(a, b);
			for (int i = 0; i < 20; i++) ThoiQuen.ghi(a.getUUID(), "cuu_ngay", "co");
		});
		cho(12);
		lam(() -> {
			Guc.ep(b, true);
			List<Vec3> ra = MocTinh.choDat(t, new ArrayList<>(List.of(a.position(), a.position())));
			kiem("moc: may dat canh nguoi guc, ve phia nguoi cuu", Guc.dangGuc(b) && Math.abs(ra.get(1).subtract(b.position()).horizontalDistance() - 3.2) < 0.1, ra.get(1));
			Guc.ep(b, false);
			CongTac.dat("thoiquen", false);
		});

		// câu ra mắt theo tính khí
		mocTran(TinhKhi.THU_THE);
		lam(() -> t.xep.gioThu = 100000);
		Object[][] raMat = {{TinhKhi.HUNG_HANG, "Đến mùa", "Luống này"}, {TinhKhi.MUU_MO, "Vào đi", "Đông đủ"}, {TinhKhi.THU_THE, "Ta có cả", "Cứ đánh"}};
		for (Object[] x : raMat) {
			thuCau(() -> {
				t.tinhKhi = (TinhKhi) x[0];
				t.noiLuc(0);
			});
			lam(() -> {
				String chu = t.cauVua == null ? "im" : t.cauVua.chu().replaceFirst("^\\[tiêu-đề]", "");
				kiem("moc: cau ra mat khop " + x[0], chu.startsWith((String) x[1]) || chu.startsWith((String) x[2]), chu);
			});
		}
		lam(() -> {
			tra[1].run();
			tra[0].run();
			donTran();
		});
		cho(5);
	}

	// ---------- Băng Vương bản 1.5 ----------
	/** Trận mới, tính khí cố định, boss không tự đi, không tự ra chiêu, không chém. */
	private void bangTran(TinhKhi khi) {
		lam(() -> {
			List.copyOf(SoTran.dang.values()).forEach(Tran::ketThuc);
			danSan();
			moiNguoi(a);
			goiMoi(LoaiBoss.BANG_VUONG);
		});
		cho(12);
		lam(() -> {
			t.tinhKhi = khi;
			t.thu = true;
			t.khongChem = true;
			t.boss.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
			t.xep.gioThu = 100000;
		});
	}

	/** Boss ở giữa, a cách 8 khối về phía +x, boss ra chiêu đã ép dạng. */
	private void bangRa(String chieu, int dang) {
		a.quen();
		t.cat();
		t.xoaChoang();
		t.boss.setPos(t.nha.x, t.nha.y, t.nha.z);
		a.setPos(t.nha.add(8, 0, 0));
		mocGoc = a.position();
		mocBoss = t.boss.position();
		t.muc = a;
		t.epBienThe = dang;
		t.raChieu(chieuTen(chieu));
	}

	private void bangXong(String ten) {
		doi("bang: " + ten + ": het chieu", 600, () -> t.ranh());
	}

	/** Sau tick 2 dời a tới dung, chờ doiTick rồi đếm đúng muon đòn. */
	private void bangDang(String ten, String chieu, int dang, Supplier<Vec3> dung, int doiTick, int muon) {
		lam(() -> bangRa(chieu, dang));
		cho(2);
		lam(() -> a.setPos(dung.get()));
		cho(doiTick);
		lam(() -> kiem("bang: " + ten, t.soTrung == muon && t.baoNgan >= 24, "trung " + t.soTrung + ", bao " + t.baoNgan));
		bangXong(ten);
	}

	/** Chỗ cách tâm một vòng từ tu tới den khối mà không lọt vòng nào khác trong danh sách tính. */
	private Vec3 bangCho(Vec3 tam, double tu, double den, List<Vec3> tinh, double r) {
		for (double d = tu; d <= den; d += 0.25) for (int g = 0; g < 360; g += 10) {
			Vec3 x = tam.add(Mau.xoayNgang(new Vec3(d, 0, 0), g));
			if (tinh.stream().allMatch(v -> Math.hypot(v.x - x.x, v.z - x.z) > r + 0.4)) return x;
		}
		return tam;
	}

	private List<Vec3> bangVongSong() {
		var r = BangVuong.rieng(t);
		List<Vec3> ra = new ArrayList<>();
		for (int i = 0; i < r.vong.size(); i++) if (i != r.tatVong) ra.add(r.vong.get(i));
		return ra;
	}

	/** Chỗ của a quay quanh boss đi do độ. */
	private Vec3 bangXoay(double doGoc) {
		return mocBoss.add(Mau.xoayNgang(mocGoc.subtract(mocBoss), doGoc));
	}

	private List<Mob> bangLinh() {
		return t.linh.values().stream().map(x -> x.m).filter(Tran::conSong).toList();
	}

	private void bangVoLinh() {
		for (Mob m : bangLinh()) {
			t.linhChet(m);
			m.discard();
		}
	}

	private net.minecraft.world.InteractionResult bangChem() {
		return net.fabricmc.fabric.api.event.player.AttackEntityCallback.EVENT.invoker().interact(a, w, InteractionHand.MAIN_HAND, BangVuong.rieng(t).loi.cham, null);
	}

	/** Ra Ném Cầu Băng rồi chờ cầu lõi vào khoảng bấm. */
	private void bangCauToi() {
		lam(() -> {
			BangVuong.rieng(t).loi = null;
			bangRa("Ném Cầu Băng", 0);
			t.xep.gioThu += 1000;
			t.cauVua = null;
		});
		doi("bang: cau loi vao khoang bam", 100, () -> BangVuong.rieng(t).loi != null && BangVuong.rieng(t).loi.con() <= 3.6);
	}

	private String bangLoi() {
		return t.cauVua == null ? "im" : t.cauVua.chu();
	}

	private void bang15() {
		Runnable[] tra = new Runnable[2];
		lam(() -> {
			DqBoss.LOG.info("[Thu] ===== bang15");
			tra[0] = datCong(Map.of("boss15.khung", false, "boss15.ngaunhien", false, "boss15.pha", false, "boss15.choang", true, "boss15.loi", true, "thoiquen", false));
			tra[1] = ThoiQuen.thuBatDau(); // sổ riêng, không đụng dữ liệu thật
			CauHinh.doc();
		});

		// công tắc tắt: dạng gốc, số tick báo cũ, số đòn như mã gốc
		bangTran(TinhKhi.THU_THE);
		// chiêu, tick chờ, số đòn lên người đứng yên cách 8 khối (Cọc Băng: hai vòng liền nhau cùng phủ chỗ đó)
		Object[][] goc = {{"Bão Tuyết", 70, 1}, {"Cọc Băng", 35, 2}, {"Ném Cầu Băng", 70, 1}, {"Đóng Băng", 30, 1}, {"Quân Tuyết", 27, 0}};
		for (Object[] x : goc) {
			String chieu = (String) x[0];
			lam(() -> bangRa(chieu, 2));
			cho((int) x[1]);
			lam(() -> kiem("bang: tat, " + chieu + " nhu cu", t.bienThe(3) == 0 && t.baoDau == BAO_CU.get(chieu) && t.soTrung == (int) x[2] && BangVuong.rieng(t).tuong.isEmpty(), "bao " + t.baoDau + ", trung " + t.soTrung));
			if (chieu.equals("Quân Tuyết")) lam(() -> {
				int n = bangLinh().size();
				bangVoLinh();
				kiem("bang: tat, ba linh, vo het khong tho", n == 3 && t.choangTho == 0, n + " linh, tho " + t.choangTho);
			});
			bangXong("tat " + chieu);
		}

		// từng dạng
		lam(() -> {
			CongTac.dat("boss15.khung", true);
			CongTac.dat("boss15.ngaunhien", true);
		});
		bangTran(TinhKhi.THU_THE);
		var vong = (java.util.function.IntFunction<Vec3>) i -> BangVuong.rieng(t).vong.get(i);
		bangDang("Vong Dung trong vong thi thoat", "Bão Tuyết", 0, () -> vong.apply(0), 70, 0);
		bangDang("Vong Dung ngoai vong trung mot lan", "Bão Tuyết", 0, () -> mocGoc, 70, 1);
		bangDang("Vong Tan trong vong con chay thi thoat", "Bão Tuyết", 1, () -> vong.apply((BangVuong.rieng(t).tatVong + 1) % 3), 70, 0);
		bangDang("Vong Tan trong vong da tat thi trung", "Bão Tuyết", 1, () -> bangCho(vong.apply(BangVuong.rieng(t).tatVong), 0, 2.6, bangVongSong(), 2.6), 70, 1);
		lam(() -> kiem("bang: Vong Tan co them mot vong va mot vong tat", BangVuong.rieng(t).vong.size() == 3 && BangVuong.rieng(t).tatVong >= 0, BangVuong.rieng(t).vong.size() + " / " + BangVuong.rieng(t).tatVong));
		bangDang("Vong Co trong vien dam thi thoat", "Bão Tuyết", 2, () -> vong.apply(0), 70, 0);
		bangDang("Vong Co ngoai vien dam trung", "Bão Tuyết", 2, () -> bangCho(vong.apply(0), 3.3, 4.4, BangVuong.rieng(t).vong, 2.6), 70, 1);

		bangDang("Hang Thang dung trong hang nhu goc", "Cọc Băng", 0, () -> mocGoc, 40, 2);
		bangDang("Hang Thang buoc ngang thi thoat", "Cọc Băng", 0, () -> mocGoc.add(0, 0, 4), 40, 0);
		bangDang("Hang Cong dung cho thang thi thoat", "Cọc Băng", 1, () -> mocGoc, 40, 0);
		bangDang("Hang Cong dung tren duong cong trung mot lan", "Cọc Băng", 1, () -> BangVuong.rieng(t).hang.getFirst().get(3), 40, 1);
		lam(() -> kiem("bang: Hang Cong vong dau da lech", Math.abs(BangVuong.rieng(t).hang.getFirst().getFirst().z - mocBoss.z) > 0.2, BangVuong.rieng(t).hang.getFirst().getFirst()));
		bangDang("Hang Doi trung luot di thi luot ve khong tinh", "Cọc Băng", 2, () -> mocGoc, 75, 1);
		bangDang("Hang Doi buoc ngang thi thoat", "Cọc Băng", 2, () -> mocGoc.add(0, 0, 4), 75, 0);
		lam(() -> bangRa("Cọc Băng", 2));
		cho(2);
		lam(() -> a.setPos(mocGoc.add(0, 0, 4)));
		cho(36);
		lam(() -> a.setPos(mocGoc));
		cho(36);
		lam(() -> kiem("bang: Hang Doi quay lai som thi luot ve trung mot lan", t.soTrung == 1, t.soTrung));
		bangXong("Hang Doi luot ve");

		bangDang("Quat Deu trung mot lan", "Ném Cầu Băng", 0, () -> mocGoc, 70, 1);
		bangDang("Quat Deu ra ngoai quat thi thoat", "Ném Cầu Băng", 0, () -> bangXoay(60), 70, 0);
		bangDang("Quat Khuyet dung o khe thi thoat", "Ném Cầu Băng", 1, () -> bangXoay((BangVuong.rieng(t).khuyet.iterator().next() - 3) * 11), 70, 0);
		bangDang("Quat Khuyet dung tren vet trung mot lan", "Ném Cầu Băng", 1, () -> {
			var bo = BangVuong.rieng(t).khuyet;
			int k = 0;
			while (bo.contains(k)) k++;
			return bangXoay((k - 3) * 11);
		}, 70, 1);
		lam(() -> kiem("bang: Quat Khuyet bo hai qua khong ke nhau", BangVuong.rieng(t).khuyet.size() == 2, BangVuong.rieng(t).khuyet));
		bangDang("Hai Nhip nhip sau trung mot lan", "Ném Cầu Băng", 2, () -> mocGoc, 75, 1);
		bangDang("Hai Nhip nhip dau trung mot lan", "Ném Cầu Băng", 2, () -> bangXoay(-33), 75, 1);
		bangDang("Hai Nhip ra ngoai quat thi thoat", "Ném Cầu Băng", 2, () -> bangXoay(60), 75, 0);
		lam(() -> bangRa("Ném Cầu Băng", 2));
		cho(2);
		lam(() -> a.setPos(bangXoay(-33)));
		cho(33);
		lam(() -> a.setPos(mocGoc));
		cho(40);
		lam(() -> kiem("bang: Hai Nhip an nhip dau roi sang nhip sau van mot lan", t.soTrung == 1, t.soTrung));
		bangXong("Hai Nhip hai nhip");

		bangDang("Khoa Chan dung yen trung", "Đóng Băng", 0, () -> mocGoc, 40, 1);
		bangDang("Khoa Chan buoc ra thi thoat", "Đóng Băng", 0, () -> mocGoc.add(5, 0, 0), 40, 0);
		bangDang("O Trong dung yen thi thoat", "Đóng Băng", 1, () -> mocGoc, 40, 0);
		bangDang("O Trong chay vao vong trung mot lan", "Đóng Băng", 1, () -> vong.apply(0), 40, 1);
		lam(() -> bangRa("Đóng Băng", 2));
		cho(32);
		lam(() -> kiem("bang: Hen Gio chua dong o tick 32", t.soTrung == 0 && !t.ranh(), t.soTrung));
		cho(14);
		lam(() -> kiem("bang: Hen Gio o lai thi dinh", t.soTrung == 1 && t.baoNgan >= 40, "trung " + t.soTrung + ", bao " + t.baoNgan));
		bangXong("Hen Gio");
		bangDang("Hen Gio ra roi khong quay lai thi thoat", "Đóng Băng", 2, () -> mocGoc.add(5, 0, 0), 50, 0);

		for (int dang = 0; dang < 2; dang++) {
			int d0 = dang;
			bangTran(TinhKhi.THU_THE);
			lam(() -> bangRa("Quân Tuyết", d0));
			cho(26);
			lam(() -> {
				var r = BangVuong.rieng(t);
				List<Mob> linh = bangLinh();
				boolean cho = d0 == 0 ? linh.stream().allMatch(m -> m.position().distanceTo(mocGoc) < 6)
					: linh.stream().allMatch(m -> r.choTuong.stream().anyMatch(v -> Math.hypot(v.x - m.getX(), v.z - m.getZ()) < 1.5));
				kiem("bang: Quan Tuyet dang " + d0 + " dung cho, tuong dung san", linh.size() == 3 && cho && r.tuong.size() == 6 && !r.tuong.getFirst().isRemoved() && t.baoNgan >= 24, linh.size() + " linh, " + r.tuong.size() + " khoi tuong");
				bangVoLinh();
			});
		}

		// đòn giả Mẫu Đối Chứng
		bangTran(TinhKhi.MUU_MO);
		lam(() -> {
			t.gd = 2;
			t.nhuThu = 1;
			a.quen();
			t.epBienThe = 0;
			for (int i = 0; i < 80 && t.giaThat == null; i++) {
				t.cat();
				t.muc = a;
				t.raChieu(null);
			}
			kiem("bang: rut duoc Mau Doi Chung", t.giaThat != null && t.chieuDang.ten().equals("Đóng Băng"), t.chieuDang.ten());
			t.nhuThu = 0;
		});
		cho(14);
		lam(() -> kiem("bang: Mau Doi Chung khong ai mat mau", a.trung == 0 && t.soTrung == 0, a.trung));
		doi("bang: sau don gia la Coc Bang", 40, () -> t.giaThat == null && t.chieuDang.ten().equals("Cọc Băng"));
		cho(3);
		lam(() -> kiem("bang: chieu that bao du", t.baoNgan >= 24, t.baoNgan));
		bangXong("chieu that");

		// khoảng thở
		lam(() -> CongTac.dat("boss15.pha", true));
		bangTran(TinhKhi.THU_THE);
		Object[][] tho = {{"Bão Tuyết", 0, BangVuong.THO_BAO}, {"Cọc Băng", 2, BangVuong.THO_DOI}, {"Cọc Băng", 0, 0}, {"Ném Cầu Băng", 0, 0}};
		for (Object[] x : tho) {
			lam(() -> bangRa((String) x[0], (int) x[1]));
			doi("bang: tho: chieu xong " + x[0], 300, () -> t.dang == null);
			lam(() -> kiem("bang: tho sau " + x[0] + " dang " + x[1], t.choangTho == (int) x[2] && BangVuong.dungTrang(t) == x[0].equals("Bão Tuyết"), t.choangTho));
			doi("bang: tho: het " + x[0], 300, () -> t.ranh() && t.choangTho == 0);
		}
		lam(() -> bangRa("Quân Tuyết", 0));
		cho(27);
		lam(() -> {
			kiem("bang: con linh thi chua tho", t.choangTho == 0, t.choangTho);
			bangVoLinh();
			kiem("bang: linh cuoi vo thi tho 80", t.choangTho == 80, t.choangTho);
		});
		lam(() -> {
			t.xoaChoang();
			t.tinhKhi = TinhKhi.HUNG_HANG;
			bangRa("Bão Tuyết", 0);
		});
		doi("bang: tho Thuc Nghiem: chieu xong", 200, () -> t.dang == null);
		lam(() -> kiem("bang: Thuc Nghiem tho dai them 1 giay", t.choangTho == 120, t.choangTho));

		// cầu lõi
		lam(() -> CongTac.dat("boss15.ngaunhien", false));
		bangTran(TinhKhi.THU_THE);
		int[] khoi = new int[1];
		float[] mau = new float[1];
		double[] da = new double[1];
		lam(() -> {
			khoi[0] = soKhoi();
			mau[0] = t.boss.getHealth();
			BangVuong.rieng(t).loi = null;
			bangRa("Ném Cầu Băng", 0);
		});
		cho(26);
		lam(() -> {
			var x = BangVuong.rieng(t).loi;
			kiem("bang: trong loat co cau loi", x != null && !x.xong, x);
			t.xep.gioThu += 1000;
			t.cauVua = null;
			var ra = bangChem();
			kiem("bang: chem som thi hut", ra == net.minecraft.world.InteractionResult.FAIL && x.tra == null && t.choang == 0, x.con());
		});
		cho(2);
		lam(() -> kiem("bang: loi danh hut", bangLoi().startsWith("Vung đúng ý"), bangLoi()));
		doi("bang: cau loi hut van bay toi", 100, () -> BangVuong.rieng(t).loi.xong);
		lam(() -> {
			da[0] = a.nangNhat;
			kiem("bang: cau loi gay dau nhu qua thuong, mot lan", t.soTrung == 1 && Math.abs(da[0] - 8 * t.heSt * CauHinh.heSoSatThuong * CauHinh.cua(t.loai).satThuong()) < 0.05 && BangVuong.rieng(t).nut == 0, t.soTrung + " / " + f(da[0]));
		});
		bangXong("cau loi hut");

		// đinh ba: không bao giờ bị xoá, sai lúc lẫn đúng lúc
		ThrownTrident[] dinhBa = new ThrownTrident[1];
		lam(() -> {
			BangVuong.rieng(t).loi = null;
			bangRa("Ném Cầu Băng", 0);
		});
		cho(26);
		lam(() -> dinhBa[0] = nemDinhBa());
		cho(3);
		lam(() -> {
			var x = BangVuong.rieng(t).loi;
			kiem("bang: dinh ba sai luc van con", dinhBa[0].isAlive() && x.tra == null, dinhBa[0].isAlive() + ", " + x.con());
			dinhBa[0].discard();
		});
		bangXong("dinh ba sai luc");
		bangCauToi();
		lam(() -> dinhBa[0] = nemDinhBa());
		cho(3);
		lam(() -> {
			kiem("bang: dinh ba dung luc van con, cau khong bat", dinhBa[0].isAlive() && BangVuong.rieng(t).loi.tra == null, dinhBa[0].isAlive());
			dinhBa[0].discard();
		});
		bangXong("dinh ba dung luc");

		bangCauToi();
		lam(() -> {
			var x = BangVuong.rieng(t).loi;
			bangChem();
			kiem("bang: chem dung luc thi cau bat lai", x.tra == a, x.con());
		});
		doi("bang: cau ve toi boss", 60, () -> BangVuong.rieng(t).loi.xong);
		cho(2);
		lam(() -> kiem("bang: lan mot nut giap, khong choang", BangVuong.rieng(t).nut == 1 && t.choang == 0 && t.soTrung == 0 && bangLoi().startsWith("Ngươi [nghiêng]trả lại"), BangVuong.rieng(t).nut + " / " + bangLoi()));

		bangCauToi();
		lam(() -> {
			Arrow m = new Arrow(w, a, new ItemStack(Items.ARROW), new ItemStack(Items.BOW));
			m.setPos(BangVuong.rieng(t).loi.c.add(0, 0, 1));
			m.shoot(0, 0, -1, 0.6f, 0);
			w.addFreshEntity(m);
		});
		doi("bang: ten lam cau bat lai", 5, () -> BangVuong.rieng(t).loi.tra == a);
		doi("bang: lan hai vo giap thi choang", 80, () -> t.choang > 0);
		cho(2);
		lam(() -> {
			var r = BangVuong.rieng(t);
			kiem("bang: choang 80, giap dem lai tu dau", t.choang >= 76 && t.choang <= 80 && r.nut == 0 && r.seo, t.choang + " / " + r.nut);
			kiem("bang: loi vo giap", bangLoi().startsWith("Dừng ghi"), bangLoi());
			t.xep.gioThu += 1000;
			t.cauVua = null;
		});
		doi("bang: het choang", 120, () -> t.choang == 0);
		cho(2);
		lam(() -> {
			kiem("bang: loi het choang", bangLoi().startsWith("Ta sẽ gọi"), bangLoi());
			kiem("bang: cach pha khong tru mau, khong doi khoi", t.boss.getHealth() == mau[0] && soKhoi() == khoi[0], f(t.boss.getHealth()) + " / " + soKhoi());
			CongTac.dat("boss15.pha", false);
			BangVuong.rieng(t).loi = null;
			t.xoaChoang();
			bangRa("Ném Cầu Băng", 0);
		});
		cho(70);
		lam(() -> kiem("bang: pha tat thi khong co cau loi", BangVuong.rieng(t).loi == null && t.soTrung == 1, t.soTrung));

		// Lời Đoán và thói quen
		lam(() -> CongTac.dat("boss15.ngaunhien", true));
		bangTran(TinhKhi.THU_THE);
		lam(() -> {
			moiNguoi(a, b);
			b.setPos(t.nha.add(0, 0, 12));
			CongTac.dat("thoiquen", true);
			for (int i = 0; i < 20; i++) ThoiQuen.ghi(a.getUUID(), "huong_ne", "trai");
			for (int i = 0; i < 20; i++) ThoiQuen.ghi(b.getUUID(), "huong_ne", "lui");
			t.epDoan = true;
			t.xep.gioThu += 1000;
			t.loiVua = null;
			bangRa("Cọc Băng", 0);
		});
		cho(2);
		lam(() -> {
			// a quay mặt về boss là quay về -x nên bên trái là +z
			Vec3 x = BangVuong.rieng(t).hang.getFirst().get(4);
			kiem("bang: Hang Cong uon ve ben trai", x.z - mocBoss.z > 2, x);
			String thay = t.loiVua == null ? "im" : t.loiVua.getString();
			kiem("bang: cau 7 dung ten va so", thay.contains(a.getGameProfile().name() + " né trái 100 phần trăm"), thay);
			t.xep.gioThu += 1000;
			t.cauVua = null;
			a.setPos(mocGoc.add(0, 0, -3));
		});
		doi("bang: doan sai: chieu xong", 200, () -> t.dang == null);
		cho(2);
		lam(() -> kiem("bang: ne huong khac thi nhan doan sai", bangLoi().startsWith("Ngoại lệ"), bangLoi()));
		bangXong("doan sai");
		lam(() -> {
			t.cat();
			b.setPos(t.nha.add(-8, 0, 0));
			t.muc = b;
			t.xep.gioThu += 1000;
			t.loiVua = null;
			t.raChieu(chieuTen("Cọc Băng"));
		});
		cho(2);
		lam(() -> {
			String thay = t.loiVua == null ? "im" : t.loiVua.getString();
			kiem("bang: nguoi hay lui gap Hang Doi", thay.contains(b.getGameProfile().name() + " lùi khi cọc băng"), thay);
		});
		cho(50);
		lam(() -> kiem("bang: hang van dang moc nguoc ve", t.dang != null, t.tDang));
		bangXong("Hang Doi theo thoi quen");

		lam(() -> ra(b));
		cho(12);
		lam(() -> {
			for (int i = 0; i < 20; i++) ThoiQuen.ghiNhom("doi_hinh", "tan");
			bangRa("Bão Tuyết", 0);
		});
		cho(2);
		lam(() -> {
			var v = BangVuong.rieng(t).vong;
			kiem("bang: nhom hay tan thi vong lua xa nhau", v.size() == 2 && v.get(0).distanceTo(v.get(1)) > 6 && v.get(0).distanceTo(mocGoc) < 8.2, v);
		});
		bangXong("vong xa");
		lam(() -> {
			moiNguoi(a, b);
			b.setPos(t.nha.add(0, 0, 12));
		});
		cho(12);

		lam(() -> {
			for (int i = 0; i < 20; i++) ThoiQuen.ghi(a.getUUID(), "moc_thuoc", "t4");
			bangRa("Đóng Băng", 0);
			t.cat();
			a.setHealth(8);
			t.xep.gioThu += 1000;
			t.loiVua = null;
			t.raChieu(chieuTen("Đóng Băng"));
		});
		cho(32);
		lam(() -> {
			String thay = t.loiVua == null ? "im" : t.loiVua.getString();
			kiem("bang: nguoi sap uong thuoc gap Hen Gio", t.soTrung == 0 && thay.contains("mốc 4 tim"), t.soTrung + " / " + thay);
			a.setHealth(a.getMaxHealth());
		});
		bangXong("Hen Gio theo thoi quen");

		lam(() -> {
			a.quen();
			for (int i = 0; i < 200; i++) ThoiQuen.ghiNhom("doi_hinh", "chum");
			t.xep.gioThu += 1000;
			t.loiVua = null;
			bangRa("Đóng Băng", 2);
		});
		cho(30);
		lam(() -> {
			String thay = t.loiVua == null ? "im" : t.loiVua.getString();
			kiem("bang: nhom hay chum gap Khoa Chan cung luc", t.soTrung >= 1 && thay.contains("đứng chụm"), t.soTrung + " / " + thay);
		});
		bangXong("Khoa Chan theo thoi quen");
		lam(() -> {
			ra(b);
			CongTac.dat("thoiquen", false);
		});
		cho(12);
		thuCau(() -> t.noiDoan(a, "doi_hinh", "chum", 1));
		lam(() -> kiem("bang: mot nguoi khong dung cau can hai nguoi", t.loiVua == null, t.cauVua));

		// câu ra mắt theo tính khí
		bangTran(TinhKhi.THU_THE);
		lam(() -> moiNguoi(a, b));
		cho(12);
		Object[][] raMat = {{TinhKhi.HUNG_HANG, "Mời quý vị", "Thí nghiệm"}, {TinhKhi.MUU_MO, "Ta đã viết", "Một người"}, {TinhKhi.THU_THE, "Cái lạnh", "Ta có thời"}};
		for (Object[] x : raMat) {
			thuCau(() -> {
				t.tinhKhi = (TinhKhi) x[0];
				t.noiLuc(0);
			});
			lam(() -> {
				String chu = bangLoi().replaceFirst("^\\[tiêu-đề]", "");
				kiem("bang: cau ra mat khop " + x[0], chu.startsWith((String) x[1]) || chu.startsWith((String) x[2]), chu);
			});
		}
		lam(() -> {
			bangVoLinh();
			ra(b);
			tra[1].run();
			tra[0].run();
			donTran();
		});
		cho(5);
	}

	// ---------- Chúa Tể Hư Không bản 1.5 ----------
	/** Trận mới, tính khí cố định, boss không tự đi, không tự ra chiêu, không chém. */
	private void huTran(TinhKhi khi) {
		lam(() -> {
			List.copyOf(SoTran.dang.values()).forEach(Tran::ketThuc);
			danSan();
			moiNguoi(a);
			// trận trước của bài này để lại sổ thua: tick 200 boss chào "quay lại", chiếm nhịp 8 giây và đè câu đang kiểm
			Tran.THUA.remove(LoaiBoss.HU_KHONG.ma);
			goiMoi(LoaiBoss.HU_KHONG);
		});
		cho(12);
		lam(() -> {
			t.tinhKhi = khi;
			t.boss.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
			t.thu = true;
			t.khongChem = true;
			t.xep.gioThu = 100000;
		});
	}

	/** Boss ở giữa, a cách xa khối về phía +x, boss ra chiêu đã ép dạng. Không xoá choáng. */
	private void huChieu(String chieu, int dang, double xa) {
		a.quen();
		t.cat();
		t.boss.setPos(t.nha.x, t.nha.y, t.nha.z);
		a.setPos(t.nha.add(xa, 0, 0));
		t.muc = a;
		t.epBienThe = dang;
		t.raChieu(chieuTen(chieu));
	}

	private void huRa(String chieu, int dang, double xa) {
		t.xoaChoang();
		huChieu(chieu, dang, xa);
	}

	/** Ra chiêu, sau khoa tick dời a tới dung, chiêu xong thì số đòn đúng bằng muon. */
	private void huDang(String ten, String chieu, int dang, int khoa, java.util.function.Supplier<Vec3> dung, int muon) {
		lam(() -> huRa(chieu, dang, 8));
		cho(khoa);
		lam(() -> a.setPos(dung.get()));
		doi("hu: " + ten + ": het chieu", 300, () -> t.ranh());
		lam(() -> kiem("hu: " + ten, t.soTrung == muon && t.baoNgan >= 24, "trung " + t.soTrung + ", bao " + t.baoNgan));
	}

	/** Đòn thật của a vào boss. */
	private void huDanh() {
		a.setPos(t.boss.position().add(1.5, 0, 0));
		a.san(40);
		t.xep.gioThu += 1000;
		t.cauVua = null;
		t.boss.hurtServer(w, w.damageSources().playerAttack(a), 40);
	}

	private String huChu() {
		return t.cauVua == null ? "im" : t.cauVua.chu().replaceFirst("^\\[tiêu-đề]", "");
	}

	private String huLoi() {
		return t.loiVua == null ? "im" : t.loiVua.getString();
	}

	private List<Mob> huBong() {
		return t.linh.values().stream().map(x -> x.m).filter(Tran::conSong).toList();
	}

	private static double huNgang(Vec3 x, Vec3 y) {
		return x.subtract(y).horizontalDistance();
	}

	/** Đảo Trọng Lực dạng 0 với a đứng cách boss xa khối; sau 2 tick a sang -2, boss đặt ở bossDoi (so với giữa sân). */
	private void huDao(boolean xoa, double xa, double aDoi, Vec3 bossDoi) {
		lam(() -> {
			if (xoa) t.xoaChoang();
			t.xep.gioThu += 1000;
			t.cauVua = null;
			huChieu("Đảo Trọng Lực", 0, xa);
		});
		cho(2);
		lam(() -> {
			a.setPos(t.nha.add(aDoi, 0, 0));
			t.boss.setPos(t.nha.add(bossDoi));
		});
	}

	private void hu15() {
		Runnable[] tra = new Runnable[2];
		Vec3[] cho = new Vec3[2];
		int[] so = new int[1];
		lam(() -> {
			DqBoss.LOG.info("[Thu] ===== hu15");
			tra[0] = datCong(Map.of("boss15.khung", false, "boss15.ngaunhien", false, "boss15.pha", false, "boss15.choang", false, "boss15.loi", true, "thoiquen", false));
			tra[1] = ThoiQuen.thuBatDau();
			CauHinh.doc();
		});

		// công tắc tắt: như bản gốc
		huTran(TinhKhi.THU_THE);
		lam(() -> huRa("Hố Đen", -1, 8));
		cho(2);
		lam(() -> a.setPos(HuKhong.rieng(t).den));
		doi("hu: tat, Ho Den het", 300, () -> t.ranh());
		lam(() -> kiem("hu: tat, Ho Den nhu cu", t.baoDau == BAO_CU.get("Hố Đen") && t.soTrung == 1 && t.choangTho == 0, "bao " + t.baoDau + ", trung " + t.soTrung));
		Object[][] cu = {{"Xé Không Gian", 2}, {"Đảo Trọng Lực", 1}, {"Phân Thân", 0}};
		for (Object[] x : cu) {
			lam(() -> huRa((String) x[0], -1, 8));
			doi("hu: tat, " + x[0] + " het", 300, () -> t.ranh());
			lam(() -> kiem("hu: tat, " + x[0] + " nhu cu", t.baoDau == BAO_CU.get((String) x[0]) && t.soTrung == (int) x[1] && t.choangTho == 0, "bao " + t.baoDau + ", trung " + t.soTrung));
		}
		lam(() -> huRa("Sụp Đổ", -1, 8));
		cho(2);
		lam(() -> a.setPos(t.nha.add(-20, 0, -20)));
		doi("hu: tat, Sup Do het", 300, () -> t.ranh());
		lam(() -> kiem("hu: tat, Sup Do nhu cu", t.baoDau == BAO_CU.get("Sụp Đổ") && t.soTrung == 7, "bao " + t.baoDau + ", trung " + t.soTrung));
		lam(() -> huRa("Phân Thân", -1, 8));
		cho(30);
		lam(this::huDanh);
		cho(2);
		lam(() -> kiem("hu: tat, tim ra ke that thi choang nhu cu", t.choang > 40 && t.choang <= 50 && t.choangTho == 0, t.choang));

		// từng dạng
		lam(() -> {
			CongTac.dat("boss15.khung", true);
			CongTac.dat("boss15.ngaunhien", true);
		});
		huTran(TinhKhi.THU_THE);
		for (int dang : new int[] {0, 2}) {
			huDang("Ho Den dang " + dang + " o tam thi trung", "Hố Đen", dang, 2, () -> HuKhong.rieng(t).den, 1);
			huDang("Ho Den dang " + dang + " ra ngoai thi thoat", "Hố Đen", dang, 2, () -> HuKhong.rieng(t).den.add(7, 0, 0), 0);
		}
		for (int lan = 0; lan < 2; lan++) {
			int muon = lan == 0 ? 1 : 0;
			lam(() -> huRa("Hố Đen", 1, 8));
			cho(2);
			lam(() -> cho[0] = HuKhong.rieng(t).den);
			cho(62);
			lam(() -> {
				Vec3 c = HuKhong.rieng(t).den;
				double di = huNgang(c, cho[0]);
				kiem("hu: Ho Den Lan troi toi da 4 khoi", di > 0.5 && di <= 4.01, f(di));
				a.setPos(muon == 1 ? c : c.add(7, 0, 0));
			});
			doi("hu: Ho Den Lan het", 300, () -> t.ranh());
			lam(() -> kiem("hu: Ho Den Lan theo vong troi " + muon, t.soTrung == muon && t.baoNgan >= 24, "trung " + t.soTrung));
		}
		huDang("Dao Duoi Chan dung yen thi trung", "Đảo Trọng Lực", 0, 2, () -> a.position(), 1);
		huDang("Dao Duoi Chan ra xa thi thoat", "Đảo Trọng Lực", 0, 2, () -> t.nha.add(-15, 0, 0), 0);
		huDang("Dao Cap Doi dung yen thi trung", "Đảo Trọng Lực", 1, 2, () -> a.position(), 1);
		huDang("Dao Cap Doi buoc doc sang vong kia van trung mot lan", "Đảo Trọng Lực", 1, 2, () -> HuKhong.rieng(t).daoThem.getFirst(), 1);
		huDang("Dao Cap Doi buoc ngang thi thoat", "Đảo Trọng Lực", 1, 2, () -> {
			Vec3 h = HuKhong.rieng(t).daoThem.getFirst().subtract(HuKhong.rieng(t).dao.getFirst()).horizontal().normalize();
			return a.position().add(-h.z * 4, 0, h.x * 4);
		}, 0);
		lam(() -> kiem("hu: Cap Doi hai vong cham nhau", Math.abs(huNgang(HuKhong.rieng(t).dao.getFirst(), HuKhong.rieng(t).daoThem.getFirst()) - 5.6) < 0.05, HuKhong.rieng(t).daoThem));
		huDang("Dao Tre dung yen trung mot lan", "Đảo Trọng Lực", 2, 2, () -> a.position(), 1);
		huDang("Dao Tre o vong sau thi trung", "Đảo Trọng Lực", 2, 2, () -> HuKhong.rieng(t).daoThem.getFirst(), 1);
		huDang("Dao Tre ra xa thi thoat", "Đảo Trọng Lực", 2, 2, () -> t.nha.add(-15, 0, 0), 0);

		for (int dang = 1; dang <= 2; dang++) {
			int d0 = dang;
			lam(() -> huRa("Xé Không Gian", d0, 8));
			doi("hu: Xe dung yen het " + dang, 300, () -> t.ranh());
			lam(() -> kiem("hu: Xe dang " + d0 + " dung yen trung moi dot mot lan", t.soTrung == 2 && t.baoNgan >= 24, "trung " + t.soTrung));
		}
		lam(() -> huRa("Xé Không Gian", 1, 8));
		for (int cach : new int[] {2, 24}) {
			cho(cach);
			lam(() -> {
				double g = HuKhong.rieng(t).goc;
				a.setPos(a.position().add(Vec3.directionFromRotation(0, (float) g).add(Vec3.directionFromRotation(0, (float) g + 90)).scale(3)));
			});
		}
		doi("hu: Xe Ke O het", 300, () -> t.ranh());
		lam(() -> kiem("hu: Xe Ke O dung vao o thi thoat", t.soTrung == 0, t.soTrung));
		huDang("Xe Lat Trang lech nua goc thi thoat", "Xé Không Gian", 2, 2, () -> a.position().add(Vec3.directionFromRotation(0, (float) (HuKhong.rieng(t).goc + 22.5)).scale(5)), 0);

		for (int dang = 0; dang < 2; dang++) {
			int d0 = dang;
			lam(() -> huRa("Phân Thân", d0, 8));
			cho(26);
			lam(() -> {
				List<Mob> bong = huBong();
				boolean dung = bong.size() == 3 && a.trung == 0;
				if (d0 == 1 && dung) {
					Vec3 goc = t.boss.position();
					Vec3 h = bong.getFirst().position().subtract(goc).horizontal().normalize();
					dung = bong.stream().allMatch(m -> Math.abs((m.getX() - goc.x) * h.z - (m.getZ() - goc.z) * h.x) < 1);
				}
				kiem("hu: Phan Than dang " + d0, dung && t.baoDau >= 24, bong.size() + " bong, bao " + t.baoDau);
			});
		}
		// Đổi Chỗ: bóng vẫn đi bộ về phía a, nên soi từng tick; cú đổi là boss nhảy xa và hai bên hoán chỗ cho nhau
		int[] doiCho = new int[2];
		lam(() -> huRa("Phân Thân", 2, 8));
		cho(30);
		lam(() -> {
			Map<Mob, Vec3> truoc = new java.util.HashMap<>();
			Vec3[] boss = {t.boss.position()};
			huBong().forEach(m -> truoc.put(m, m.position()));
			t.nen(i -> {
				Vec3 moi = t.boss.position();
				if (huNgang(moi, boss[0]) > 1) {
					doiCho[0]++;
					if (truoc.entrySet().stream().anyMatch(e -> huNgang(e.getKey().position(), boss[0]) < 1 && huNgang(moi, e.getValue()) < 1)) doiCho[1]++;
				}
				boss[0] = moi;
				truoc.replaceAll((m, v) -> m.position());
				return i < 100;
			});
		});
		cho(102);
		lam(() -> kiem("hu: Phan Than Doi Cho doi mot lan", doiCho[0] == 1 && doiCho[1] == 1 && t.soTrung == 0, "boss nhay " + doiCho[0] + ", hoan cho " + doiCho[1] + ", trung " + t.soTrung));

		for (int dang = 0; dang < 3; dang++) {
			int d0 = dang;
			lam(() -> huRa("Sụp Đổ", d0, 8));
			cho(2);
			lam(() -> a.setPos(t.nha.add(-20, 0, -20)));
			doi("hu: Sup Do ngoai vong het " + dang, 300, () -> t.ranh());
			lam(() -> kiem("hu: Sup Do dang " + d0 + " ngoai vong trung nhu goc", t.soTrung == 7 && t.baoNgan >= 24, "trung " + t.soTrung));
			lam(() -> huRa("Sụp Đổ", d0, 8));
			cho(2);
			for (int k = 0; k < 40; k++) {
				lam(() -> {
					var v = HuKhong.rieng(t).vong;
					if (!v.isEmpty()) a.setPos(v.getLast());
				});
				cho(5);
			}
			doi("hu: Sup Do trong vong het " + dang, 300, () -> t.ranh());
			lam(() -> kiem("hu: Sup Do dang " + d0 + " bam vong thi thoat", t.soTrung == 0, t.soTrung));
		}
		lam(() -> huRa("Sụp Đổ", 1, 8));
		cho(63);
		lam(() -> cho[0] = HuKhong.rieng(t).vong.getFirst());
		cho(14);
		lam(() -> kiem("hu: Troi Giat luc dung", HuKhong.rieng(t).vong.getFirst().equals(cho[0]), cho[0]));
		cho(22);
		lam(() -> kiem("hu: Troi Giat luc troi", !HuKhong.rieng(t).vong.getFirst().equals(cho[0]), cho[0]));
		lam(() -> huRa("Sụp Đổ", 2, 8));
		cho(100);
		lam(() -> {
			var v = HuKhong.rieng(t).vong;
			kiem("hu: Doi Vong co vong moi khong qua 6 khoi", v.size() == 2 && huNgang(v.get(0), v.get(1)) <= 6.5, v);
		});
		cho(60);
		lam(() -> {
			kiem("hu: Doi Vong vong cu tat", HuKhong.rieng(t).vong.size() == 1, HuKhong.rieng(t).vong);
			t.cat();
		});

		// đòn giả
		for (String[] g : new String[][] {{"Hố Đen", "Xé Không Gian"}, {"Đảo Trọng Lực", "Hố Đen"}}) {
			huTran(TinhKhi.MUU_MO);
			lam(() -> {
				t.gd = 2;
				t.nhuThu = 1;
				t.epBienThe = -1;
				a.quen();
				for (int i = 0; i < 80 && (t.giaThat == null || !t.chieuDang.ten().equals(g[0])); i++) {
					t.cat();
					t.muc = a;
					t.raChieu(null);
				}
				kiem("hu: rut duoc " + g[0] + " gia", t.giaThat != null && t.chieuDang.ten().equals(g[0]), t.chieuDang.ten());
				t.nhuThu = 0;
			});
			cho(12);
			lam(() -> kiem("hu: " + g[0] + " gia khong ai mat mau", a.trung == 0 && t.soTrung == 0, a.trung));
			doi("hu: sau " + g[0] + " gia la " + g[1], 60, () -> t.giaThat == null && t.chieuDang.ten().equals(g[1]));
			cho(3);
			lam(() -> {
				kiem("hu: chieu that sau " + g[0] + " gia bao du", t.baoNgan >= 24, t.baoNgan);
				t.cat();
			});
		}

		// khoảng thở
		lam(() -> {
			CongTac.dat("boss15.pha", true);
			CongTac.dat("boss15.choang", true);
		});
		huTran(TinhKhi.THU_THE);
		Object[][] tho = {{"Hố Đen", 60, "Đoạn này"}, {"Sụp Đổ", 120, "Trời đã sập"}, {"Đảo Trọng Lực", 0, null}};
		for (Object[] x : tho) {
			lam(() -> {
				huRa((String) x[0], 0, 8);
				t.xep.gioThu += 1000;
			});
			cho(2);
			lam(() -> a.setPos(t.nha.add(-15, 0, 0)));
			// đòn trong lúc chiêu chạy cũng gọi lời: đẩy đồng hồ lời mỗi tick để câu thở không bị nhịp 8 giây bỏ
			doi("hu: tho: " + x[0] + " xong", 300, () -> {
				t.xep.gioThu += 1000;
				return t.dang == null;
			});
			lam(() -> kiem("hu: tho sau " + x[0], t.choangTho >= (int) x[1] - 1 && t.choangTho <= (int) x[1] && t.choang == 0, t.choangTho));
			cho(1);
			lam(() -> kiem("hu: loi tho sau " + x[0], x[2] == null || huChu().startsWith((String) x[2]), huChu()));
			doi("hu: tho: het", 300, () -> t.ranh() && t.choangTho == 0);
		}
		lam(() -> huRa("Phân Thân", 0, 8));
		cho(30);
		lam(this::huDanh);
		cho(2);
		lam(() -> kiem("hu: tim ra ke that khi pha bat chi tho 4 giay", t.choang == 0 && t.choangTho >= 77 && t.choangTho <= 80 && huChu().startsWith("Ngươi chọn đúng"), t.choang + " " + t.choangTho + " " + huChu()));

		// dẫn vào vòng của chính nó
		huTran(TinhKhi.THU_THE);
		lam(() -> so[0] = soKhoi());
		huDao(true, 2, 2, Vec3.ZERO);
		doi("hu: pha: o yen xong", 300, () -> t.ranh());
		lam(() -> kiem("hu: khong ra khoi vong thi khong choang", t.choang == 0 && t.soTrung == 1, t.choang));
		huDao(true, 3.5, -2, new Vec3(3.5, 0, 0));
		doi("hu: pha: khong sat xong", 300, () -> t.ranh());
		lam(() -> kiem("hu: luc khoa khong dung sat thi khong choang", t.choang == 0, t.choang));
		huDao(true, 2, -2, new Vec3(0, 0, 8));
		cho(26);
		// cauVua là câu mẫu còn {ten}; chữ người chơi thấy là loiVua
		lam(() -> kiem("hu: boss ngoai vong: khong choang, co loi pha hut", t.choang == 0 && t.choangTho == 0 && huLoi().contains(a.getGameProfile().name() + " đi vòng ra sau ta"), huLoi()));
		doi("hu: pha: hut xong", 300, () -> t.ranh());
		huDao(true, 2, -2, Vec3.ZERO);
		cho(32);
		lam(() -> kiem("hu: dung buoc thi boss bi nhac, chua choang", t.boss.getY() > t.nha.y + 1 && t.choang == 0 && t.choangTho > 0, f(t.boss.getY() - t.nha.y)));
		cho(30);
		lam(() -> kiem("hu: cham dat thi choang 5 giay co loi", t.choang > 85 && t.choang <= 100 && Math.abs(t.boss.getY() - t.nha.y) < 0.6 && huChu().startsWith("Ta... đang"), t.choang + " " + huChu()));
		doi("hu: pha: het choang", 300, () -> t.choang == 0 && t.ranh());
		huDao(false, 2, -2, Vec3.ZERO);
		cho(62);
		lam(() -> kiem("hu: dang mien thi chi tho, co loi lan hai", t.choang == 0 && t.choangTho > 0 && huChu().startsWith("Lại rơi"), t.choang + " " + huChu()));
		doi("hu: pha: het tho", 300, () -> t.choangTho == 0 && t.ranh());
		lam(() -> {
			kiem("hu: pha khong doi khoi nao", soKhoi() == so[0], soKhoi() + " / " + so[0]);
			CongTac.dat("boss15.pha", false);
		});
		huDao(true, 2, -2, Vec3.ZERO);
		cho(32);
		lam(() -> kiem("hu: pha tat thi khong gi xay ra", t.choang == 0 && t.choangTho == 0 && Math.abs(t.boss.getY() - t.nha.y) < 0.6, t.choang));
		doi("hu: pha tat xong", 300, () -> t.ranh());

		lam(() -> kiem("hu: pha: khong cau nao ra man hinh con dau {", a.tin.stream().noneMatch(m -> m.getString().contains("{")), a.chu()));

		// Lời Đoán và thói quen
		huTran(TinhKhi.THU_THE);
		lam(() -> {
			CongTac.dat("thoiquen", true);
			for (int i = 0; i < 20; i++) ThoiQuen.ghi(a.getUUID(), "huong_ne", "trai");
			t.epDoan = true;
			t.xep.gioThu += 1000;
			huRa("Đảo Trọng Lực", 0, 8);
		});
		cho(2);
		lam(() -> {
			Vec3 h = HuKhong.rieng(t).daoThem.getFirst().subtract(a.position());
			kiem("hu: vong thu hai dat ben trai", Math.abs(h.z - 4) < 0.1 && Math.abs(h.x) < 0.1, h);
			kiem("hu: cau 7 dung ten", huLoi().contains(a.getGameProfile().name() + " đã né sang"), huLoi());
			t.xep.gioThu += 1000;
			t.cauVua = null;
			a.setPos(a.position().add(0, 0, -3));
		});
		doi("hu: doan sai: chieu xong", 200, () -> t.dang == null);
		cho(2);
		lam(() -> kiem("hu: ne huong khac thi nhan doan sai", huChu().startsWith("Ta đã đọc"), huChu()));
		doi("hu: doan sai: don xong", 200, () -> t.ranh());
		lam(() -> huRa("Hố Đen", 1, 8));
		cho(2);
		lam(() -> cho[0] = HuKhong.rieng(t).den);
		cho(62);
		lam(() -> {
			Vec3 h = HuKhong.rieng(t).den.subtract(cho[0]);
			kiem("hu: Ho Den lan ve ben trai", Math.abs(h.z - 4) < 0.2 && Math.abs(h.x) < 0.2, h);
			t.cat();
			for (int i = 0; i < 40; i++) ThoiQuen.ghi(a.getUUID(), "lam_trai", "co");
			t.xep.gioThu += 1000;
			t.loiVua = null;
			huRa("Đảo Trọng Lực", 0, 8);
		});
		cho(2);
		lam(() -> {
			Vec3 h = HuKhong.rieng(t).daoThem.getFirst().subtract(a.position());
			kiem("hu: nguoi hay lam trai thi bi doan nguoc", Math.abs(h.z + 4) < 0.1 && huLoi().contains("đã định làm ngược"), h + " " + huLoi());
		});
		doi("hu: doan nguoc xong", 200, () -> t.ranh());
		lam(() -> {
			for (int i = 0; i < 20; i++) ThoiQuen.ghi(a.getUUID(), "bong_than", "co");
			t.xep.gioThu += 1000;
			t.loiVua = null;
			huRa("Phân Thân", 0, 8);
		});
		cho(26);
		lam(() -> {
			double that = huNgang(t.boss.position(), a.position());
			kiem("hu: ke that dat xa nguoi hay chon bong gan", huBong().stream().allMatch(m -> huNgang(m.position(), a.position()) <= that + 1), f(that));
			kiem("hu: cau 13 dung ten", huLoi().contains(a.getGameProfile().name() + " chọn bản sao"), huLoi());
			huDanh();
		});
		cho(2);
		lam(() -> kiem("hu: danh vao mot ke thi ghi mot lan chon", ThoiQuen.soMau(a.getUUID(), "bong_than") == 21, ThoiQuen.soMau(a.getUUID(), "bong_than")));
		thuCau(() -> t.noiDoan(a, "guc_dau", "co", 3));
		lam(() -> {
			kiem("hu: mot nguoi khong dung cau can hai nguoi", t.loiVua == null, huLoi());
			CongTac.dat("thoiquen", false);
			t.cat();
			t.xoaChoang();
		});

		// câu ra mắt theo tính khí
		Object[][] raMat = {{TinhKhi.HUNG_HANG, "Ngươi đã thua", "Kết cục đến"}, {TinhKhi.MUU_MO, "Có bốn", "Ngươi đã tin"}, {TinhKhi.THU_THE, "Ta đã xem", "Đánh đi"}};
		for (Object[] x : raMat) {
			thuCau(() -> {
				t.tinhKhi = (TinhKhi) x[0];
				t.noiLuc(0);
			});
			lam(() -> kiem("hu: cau ra mat khop " + x[0], huChu().startsWith((String) x[1]) || huChu().startsWith((String) x[2]), huChu()));
		}
		lam(() -> {
			kiem("hu: doan: khong cau nao ra man hinh con dau {", a.tin.stream().noneMatch(m -> m.getString().contains("{")), a.chu());
			tra[1].run();
			tra[0].run();
			donTran();
			Tran.THUA.remove(LoaiBoss.HU_KHONG.ma); // sau donTran: kết thúc trận mới ghi sổ thua
		});
		cho(5);
	}

	// ---------- Heo Vương bản 1.5 ----------
	/** Trận mới, tính khí cố định, boss không tự đi. */
	private void heoTran(TinhKhi khi) {
		lam(() -> {
			List.copyOf(SoTran.dang.values()).forEach(Tran::ketThuc);
			danSan();
			moiNguoi(a);
			goiMoi(LoaiBoss.HEO_VUONG);
		});
		cho(12);
		lam(() -> {
			t.tinhKhi = khi;
			t.boss.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
			t.xep.gioThu = 100000;
		});
	}

	/** Boss ở giữa, a cách 8 khối về phía +x, boss ra chiêu đã ép dạng. */
	private void heoRa(String chieu, int dang) {
		a.quen();
		t.cat();
		t.xoaChoang();
		t.boss.setPos(t.nha.x, t.nha.y, t.nha.z);
		a.setPos(t.nha.add(8, 0, 0));
		t.muc = a;
		t.epBienThe = dang;
		t.raChieu(chieuTen(chieu));
	}

	/** Bước ngang 5 khối khỏi đường húc đang kẻ. */
	private void heoNe() {
		Vec3 h = Mau.huong(t.boss.position(), a.position());
		a.setPos(a.position().add(-h.z * 5, 0, h.x * 5));
	}

	/** Ra chiêu, sau khoa tick dời a tới dung, chiêu xong thì đếm đòn trong [tu, den]. */
	private void heoDang(String ten, String chieu, int dang, int khoa, java.util.function.Supplier<Vec3> dung, int tu, int den) {
		lam(() -> heoRa(chieu, dang));
		cho(khoa);
		lam(() -> a.setPos(dung.get()));
		doi("heo: " + ten + ": het chieu", 400, () -> t.ranh());
		lam(() -> kiem("heo: " + ten, t.soTrung >= tu && t.soTrung <= den && t.baoNgan >= 24, "trung " + t.soTrung + ", bao " + t.baoNgan));
	}

	/** Dời cả ba cột ra sau lưng boss để không chen vào đường húc. */
	private void heoCotXa() {
		for (int i = 0; i < HeoVuong.rieng(t).cot.size(); i++) HeoVuong.datCot(t, i, BlockPos.containing(t.nha.add(-14, 0, -14 + 14 * i)));
	}

	private void heoVach(net.minecraft.world.level.block.state.BlockState k) {
		for (int z = -1; z <= 1; z++) for (int y = 0; y < 4; y++) w.setBlock(BlockPos.containing(t.nha.add(13, y, z)), k, 2 | 16);
	}

	/** Sau cú húc đầu boss đứng 18 khối về +x: giờ nó ở bên nào của người đứng tại p quay mặt ra đó (1 phải, -1 trái). */
	private int heoBen(Vec3 p) {
		Vec3 truoc = Mau.huong(p, t.nha.add(18, 0, 0));
		return (int) Math.signum(t.boss.position().subtract(p).dot(new Vec3(-truoc.z, 0, truoc.x)));
	}

	private String heoChu() {
		return t.cauVua == null ? "im" : t.cauVua.chu().replaceFirst("^\\[tiêu-đề]", "");
	}

	private String heoLoi() {
		return t.loiVua == null ? "im" : t.loiVua.getString();
	}

	private List<Mob> heoVe() {
		return t.linh.values().stream().map(x -> x.m).toList();
	}

	private void heo15() {
		Runnable[] tra = new Runnable[2];
		int[] khoi = new int[1];
		lam(() -> {
			DqBoss.LOG.info("[Thu] ===== heo");
			tra[0] = datCong(Map.of("boss15.khung", false, "boss15.ngaunhien", false, "boss15.pha", false, "boss15.choang", true, "boss15.loi", true, "thoiquen", false));
			tra[1] = ThoiQuen.thuBatDau(); // sổ riêng, không đụng dữ liệu thật
			CauHinh.doc();
			khoi[0] = soKhoi();
		});
		java.util.function.Supplier<Vec3> yen = () -> t.nha.add(8, 0, 0);
		java.util.function.Supplier<Vec3> nhay = () -> t.nha.add(8, 2, 0);

		// công tắc tắt: từng chiêu như cũ
		heoTran(TinhKhi.THU_THE);
		Object[][] goc = {{"Húc Điên Cuồng", 1, 2}, {"Giậm Đất", 1, 1}, {"Dung Nham Tràn", 1, 14}, {"Đại Địa Chấn", 1, 1}, {"Gầm Thét", 0, 0}};
		for (Object[] x : goc) {
			lam(() -> heoRa((String) x[0], 2));
			if (x[0].equals("Gầm Thét")) {
				cho(32);
				lam(() -> {
					kiem("heo: tat, Gam Thet goi 2 ve", heoVe().size() == 2 && t.baoDau == BAO_CU.get("Gầm Thét"), heoVe().size() + ", bao " + t.baoDau);
					heoVe().forEach(SoTran::xoa);
					t.linh.clear();
				});
			}
			doi("heo: tat, " + x[0] + " het", 400, () -> t.ranh());
			if (!x[0].equals("Gầm Thét")) lam(() -> kiem("heo: tat, " + x[0] + " nhu cu", t.baoDau == BAO_CU.get((String) x[0]) && t.soTrung >= (int) x[1] && t.soTrung <= (int) x[2] && t.choang == 0 && t.choangTho == 0, "bao " + t.baoDau + ", trung " + t.soTrung));
		}

		// từng dạng
		lam(() -> {
			CongTac.dat("boss15.khung", true);
			CongTac.dat("boss15.ngaunhien", true);
		});
		heoTran(TinhKhi.THU_THE);
		for (int d = 0; d < 3; d++) {
			int d0 = d;
			int khoa = d == 1 ? 68 : 52;
			lam(() -> heoRa("Húc Điên Cuồng", d0));
			cho(2);
			lam(this::heoNe);
			doi("heo: huc dang " + d + ": duong thu hai", 120, () -> t.tDang >= khoa);
			Vec3[] dung = new Vec3[1];
			lam(() -> {
				heoNe();
				dung[0] = t.boss.position();
				if (d0 == 1) kiem("heo: Huc Vong chay sang dung ben", heoBen(a.position()) == HeoVuong.rieng(t).ben, t.boss.position() + ", ben " + HeoVuong.rieng(t).ben);
			});
			if (d == 2) {
				doi("heo: Huc Nan: cho them", 60, () -> t.tDang >= 79);
				lam(() -> kiem("heo: Huc Nan giu them truoc cu cuoi", t.boss.position().distanceTo(dung[0]) < 0.3, t.boss.position().distanceTo(dung[0])));
			}
			doi("heo: huc dang " + d + ": het", 300, () -> t.ranh());
			lam(() -> kiem("heo: huc dang " + d0 + " ne ca hai duong thi thoat", t.soTrung == 0 && t.baoNgan >= 24 && HeoVuong.rieng(t).cao == (d0 == 2 ? 7 : 6), "trung " + t.soTrung + ", bao " + t.baoNgan + ", cao " + HeoVuong.rieng(t).cao));
			lam(() -> heoRa("Húc Điên Cuồng", d0));
			doi("heo: huc dang " + d + " dung yen: het", 300, () -> t.ranh());
			lam(() -> kiem("heo: huc dang " + d0 + " dung yen trung khong qua 2", t.soTrung >= 1 && t.soTrung <= 2, t.soTrung));
		}
		heoDang("Song Ra dung yen trung mot lan", "Giậm Đất", 0, 2, yen, 1, 1);
		heoDang("Song Ra nhay thi thoat", "Giậm Đất", 0, 2, nhay, 0, 0);
		heoDang("Song Vao dung yen trung mot lan", "Giậm Đất", 1, 2, yen, 1, 1);
		heoDang("Song Vao nhay thi thoat", "Giậm Đất", 1, 2, nhay, 0, 0);
		heoDang("Song Vao dung ngoai ria thi thoat", "Giậm Đất", 1, 2, () -> t.nha.add(14, 0, 0), 0, 0);
		heoDang("Song Doi dinh mot vong thi vong kia khong tinh", "Giậm Đất", 2, 2, yen, 1, 1);
		heoDang("Song Doi nhay ca hai thi thoat", "Giậm Đất", 2, 2, nhay, 0, 0);
		lam(() -> heoRa("Giậm Đất", 2));
		cho(2);
		lam(() -> a.setPos(nhay.get()));
		cho(43);
		lam(() -> a.setPos(yen.get()));
		doi("heo: Song Doi vong hai: het", 200, () -> t.ranh());
		lam(() -> kiem("heo: Song Doi nhay vong dau van dinh vong sau", t.soTrung == 1, t.soTrung));

		for (int d = 0; d < 3; d++) {
			int d0 = d;
			lam(() -> heoRa("Gầm Thét", d0));
			cho(30);
			lam(() -> {
				List<Mob> ve = heoVe();
				boolean dung = ve.size() == 2 && t.baoNgan >= 24;
				if (dung && d0 == 1) dung = (ve.get(0).getZ() - t.nha.z) * (ve.get(1).getZ() - t.nha.z) < -4;
				if (dung && d0 == 2) dung = ve.stream().allMatch(m -> m.getX() > a.getX() + 1);
				kiem("heo: Gam Thet dang " + d0, dung, ve.stream().map(m -> m.position().subtract(t.nha).toString()).toList());
				heoVe().forEach(SoTran::xoa);
				t.linh.clear();
			});
			doi("heo: Gam dang " + d + ": het", 200, () -> t.ranh());
		}

		int[] quat = new int[1];
		heoDang("Nan Quat ne ngang thi thoat", "Dung Nham Tràn", 0, 2, () -> t.nha.add(8, 0, 5), 0, 0);
		lam(() -> heoRa("Dung Nham Tràn", 0));
		doi("heo: Nan Quat: het", 300, () -> t.ranh());
		lam(() -> {
			quat[0] = t.soTrung;
			kiem("heo: Nan Quat dung tren vet thi trung", quat[0] >= 1, quat[0]);
		});
		heoDang("So Le o doi dien thi thoat", "Dung Nham Tràn", 1, 2, () -> t.nha.add(7.2, 0, 0).scale(2).subtract(HeoVuong.rieng(t).o.get(2)), 0, 0);
		heoDang("So Le giua o thi trung", "Dung Nham Tràn", 1, 2, () -> HeoVuong.rieng(t).o.get(2), 1, 7);
		heoDang("Mong Ngua dung giua thi thoat", "Dung Nham Tràn", 2, 2, yen, 0, 0);
		heoDang("Mong Ngua tren vanh thi trung", "Dung Nham Tràn", 2, 2, () -> HeoVuong.rieng(t).o.getFirst(), 1, 7);

		heoDang("Giang Dung dung yen trung mot lan", "Đại Địa Chấn", 0, 12, yen, 1, 1);
		heoDang("Giang Dung roi vong thi thoat", "Đại Địa Chấn", 0, 12, () -> t.nha.add(8, 0, 10), 0, 0);
		heoDang("Giang Truot di trong luc truot van trung", "Đại Địa Chấn", 1, 12, () -> t.nha.add(8, 0, 10), 1, 1);
		heoDang("Giang Truot roi sau khi khoa thi thoat", "Đại Địa Chấn", 1, 23, () -> t.nha.add(8, 0, 10), 0, 0);
		heoDang("Giang Vanh dung dung tam thi thoat", "Đại Địa Chấn", 2, 12, yen, 0, 0);
		heoDang("Giang Vanh tren vanh trung mot lan", "Đại Địa Chấn", 2, 12, () -> t.nha.add(8, 0, 3.5), 1, 1);

		// đòn giả Cào Hờ
		heoTran(TinhKhi.MUU_MO);
		lam(() -> {
			t.gd = 2;
			t.nhuThu = 1;
			a.quen();
			t.epBienThe = 0;
			for (int i = 0; i < 80 && t.giaThat == null; i++) {
				t.cat();
				t.muc = a;
				t.raChieu(null);
			}
			kiem("heo: rut duoc Cao Ho", t.giaThat != null && t.giaThat.ten().equals("Giậm Đất"), t.chieuDang.ten());
			t.nhuThu = 0;
		});
		cho(14);
		lam(() -> kiem("heo: Cao Ho khong ai mat mau", a.trung == 0 && t.soTrung == 0, a.trung));
		doi("heo: sau Cao Ho la Giam Dat", 40, () -> t.giaThat == null && t.chieuDang.ten().equals("Giậm Đất"));
		cho(3);
		lam(() -> kiem("heo: chieu that bao du", t.baoNgan >= 24, t.baoNgan));

		// khoảng thở
		lam(() -> CongTac.dat("boss15.pha", true));
		heoTran(TinhKhi.THU_THE);
		Object[][] tho = {{"Đại Địa Chấn", 100}, {"Húc Điên Cuồng", 60}, {"Dung Nham Tràn", 80}, {"Giậm Đất", 0}};
		for (Object[] x : tho) {
			lam(() -> {
				heoCotXa();
				heoRa((String) x[0], 0);
			});
			doi("heo: tho: chieu xong", 300, () -> t.dang == null);
			lam(() -> kiem("heo: tho sau " + x[0], t.choangTho == (int) x[1] && t.choang == 0, t.choangTho));
			doi("heo: tho: het", 300, () -> t.ranh() && t.choangTho == 0);
		}
		lam(() -> {
			t.tinhKhi = TinhKhi.HUNG_HANG;
			heoCotXa();
			heoRa("Húc Điên Cuồng", 0);
			kiem("heo: Duoi Riet bam them mot chieu", t.uuTien == a && t.uuTienChieu == 1, t.uuTienChieu);
		});
		doi("heo: tho Duoi Riet: chieu xong", 300, () -> t.dang == null);
		lam(() -> kiem("heo: Duoi Riet tho dai them 1 giay", t.choangTho == 80, t.choangTho));

		// cách phá: cột đá
		lam(() -> CongTac.dat("boss15.ngaunhien", false));
		heoTran(TinhKhi.THU_THE);
		BlockPos[] cu = new BlockPos[1];
		lam(() -> {
			List<HeoVuong.Cot> ds = HeoVuong.rieng(t).cot;
			kiem("heo: ba cot, moi cot cao 4, khong dat khoi", ds.size() == 3 && ds.stream().allMatch(c -> c.khoi.size() == 4 && w.getBlockState(c.o).isAir()), ds.size());
			heoCotXa();
			cu[0] = BlockPos.containing(t.nha.add(13, 0, 0));
			HeoVuong.datCot(t, 0, cu[0]);
			t.cauVua = null;
			heoRa("Húc Điên Cuồng", 0);
		});
		cho(2);
		lam(() -> a.setPos(t.nha.add(8, 0, 5)));
		doi("heo: pha: boss dam vao cot", 120, () -> t.choang > 0);
		lam(() -> {
			HeoVuong.Cot c = HeoVuong.rieng(t).cot.getFirst();
			kiem("heo: dam cot thi choang 90", t.choang >= 87 && t.choang <= 90 && a.trung == 0, t.choang);
			kiem("heo: cot bi dam thi vo", c.vo && c.khoi.isEmpty(), c.vo);
			kiem("heo: loi luc dam vao da", heoChu().startsWith("Hòn đá ấy"), heoChu());
			t.xep.gioThu += 1000;
			t.cauVua = null;
		});
		doi("heo: het choang", 150, () -> t.choang == 0);
		cho(2);
		lam(() -> {
			kiem("heo: loi het choang va duoc mien", heoChu().startsWith("Con mồi biết đặt bẫy") && t.mienChoang > 0, heoChu());
			HeoVuong.Cot c = HeoVuong.rieng(t).cot.getFirst();
			c.moc = t.tuoi;
		});
		cho(3);
		lam(() -> {
			HeoVuong.Cot c = HeoVuong.rieng(t).cot.getFirst();
			kiem("heo: cot moc lai cho khac", !c.vo && !c.o.equals(cu[0]) && c.khoi.size() == 4, c.o);
			// đang miễn: phá được nữa nhưng chỉ cho khoảng thở
			heoCotXa();
			HeoVuong.datCot(t, 0, cu[0]);
			heoRa("Húc Điên Cuồng", 0);
			t.mienChoang = 600;
		});
		cho(2);
		lam(() -> a.setPos(t.nha.add(8, 0, 5)));
		doi("heo: pha luc mien: chieu xong", 120, () -> t.dang == null);
		lam(() -> {
			kiem("heo: dang mien thi chi duoc tho", t.choang == 0 && t.choangTho > 0, t.choang + ", " + t.choangTho);
			t.xoaChoang();
			t.cat();
		});
		doi("heo: pha: don", 200, () -> t.ranh());
		// bước ngang quá sớm
		lam(() -> {
			heoCotXa();
			HeoVuong.datCot(t, 0, cu[0]);
			t.boss.setPos(t.nha.x, t.nha.y, t.nha.z);
			a.setPos(t.nha.add(8, 0, 0));
			t.muc = a;
		});
		cho(25);
		lam(() -> {
			a.quen();
			a.setPos(t.nha.add(8, 0, 6));
			t.xep.gioThu += 1000;
			t.cauVua = null;
			t.muc = a;
			t.raChieu(chieuTen("Húc Điên Cuồng"));
		});
		cho(4);
		lam(() -> kiem("heo: buoc ngang qua som thi co loi pha hut", heoChu().startsWith("Vội thế"), heoChu()));
		doi("heo: buoc som: het", 300, () -> t.ranh());
		lam(() -> kiem("heo: buoc ngang qua som thi khong choang", t.choang == 0 && !HeoVuong.rieng(t).cot.getFirst().vo, t.choang));

		// vách đá thật: công tắc pha bật và tắt
		for (boolean pha : new boolean[] {true, false}) {
			lam(() -> CongTac.dat("boss15.pha", pha));
			heoTran(TinhKhi.THU_THE);
			lam(() -> {
				if (pha) heoCotXa();
				heoVach(Blocks.STONE.defaultBlockState());
				t.cauVua = null;
				heoRa("Húc Điên Cuồng", 0);
			});
			cho(2);
			lam(() -> a.setPos(t.nha.add(8, 0, 5)));
			doi("heo: vach: choang (pha " + pha + ")", 120, () -> t.choang > 0);
			lam(() -> {
				kiem("heo: vach that van choang, pha " + pha, t.choang >= 87 && heoChu().startsWith("Hòn đá ấy") == pha && HeoVuong.rieng(t).cot.isEmpty() != pha, t.choang + ", " + heoChu());
				heoVach(Blocks.AIR.defaultBlockState());
			});
		}

		// Lời Đoán và thói quen
		lam(() -> {
			CongTac.dat("boss15.ngaunhien", true);
			CongTac.dat("thoiquen", true);
		});
		heoTran(TinhKhi.THU_THE);
		lam(() -> {
			for (int i = 0; i < 20; i++) ThoiQuen.ghi(a.getUUID(), "huong_ne", "trai");
			t.epDoan = true;
			heoRa("Húc Điên Cuồng", 0);
		});
		cho(2);
		lam(() -> {
			kiem("heo: cau 8 dung ten va so", heoLoi().contains(a.getGameProfile().name() + " bẻ sang trái 20 lần"), heoLoi());
			kiem("heo: Huc Vong ve ben trai", HeoVuong.rieng(t).ben == -1, HeoVuong.rieng(t).ben);
			t.xep.gioThu += 1000;
			t.cauVua = null;
			a.setPos(t.nha.add(8, 0, -3));
		});
		doi("heo: vong xong", 120, () -> t.tDang >= 66);
		lam(() -> {
			kiem("heo: boss chay vong sang trai cua nguoi", heoBen(a.position()) == -1, t.boss.position());
			// né luôn cú hai (lên cao, chỗ đứng ngang không đổi): dính đòn thì câu dính đòn chiếm lượt 8 giây của câu đoán sai
			a.setPos(a.position().add(0, 10, 0));
		});
		doi("heo: doan sai: chieu xong", 300, () -> t.dang == null);
		cho(2);
		lam(() -> {
			kiem("heo: ne huong khac thi nhan doan sai", heoChu().startsWith("Mùi này lừa ta"), heoChu());
			t.cat();
		});
		doi("heo: doan: don", 300, () -> t.ranh());
		lam(() -> {
			for (int i = 0; i < 100; i++) ThoiQuen.ghi(a.getUUID(), "huong_ne", "lui");
			t.xep.gioThu += 1000;
			t.loiVua = null;
			heoRa("Dung Nham Tràn", 0);
			// a quay mặt về boss là quay về -x nên phía sau là +x
			kiem("heo: hay lui thi Mong Ngua bit phia sau", HeoVuong.rieng(t).o.size() == 9 && HeoVuong.rieng(t).ho.x < 0.5, HeoVuong.rieng(t).ho);
		});
		cho(2);
		lam(() -> {
			kiem("heo: cau 10", heoLoi().contains("lùi thẳng lưng"), heoLoi());
			t.cat();
			t.epDoan = false;
			int[] so = new int[2];
			for (int g = 1; g <= 2; g++) {
				t.gd = g;
				for (int i = 0; i < 2000; i++) if (t.doan(a, "huong_ne").isPresent()) so[g - 1]++;
			}
			t.gd = 1;
			t.epDoan = true;
			kiem("heo: giai doan 2 doan kem di, tran 45 %", so[1] < so[0] && so[1] < 1000, so[0] + " -> " + so[1]);
			t.xep.gioThu += 1000;
			t.loiVua = null;
			t.noiDoan(a, "khoang_cach", "xa", 1);
		});
		lam(() -> {
			kiem("heo: mot nguoi khong dung cau can hai nguoi", t.loiVua == null, heoLoi());
			moiNguoi(a, b);
			for (int i = 0; i < 30; i++) ThoiQuen.ghiNhom(ThoiQuen.DOI_HINH, "chum");
		});
		cho(12);
		lam(() -> {
			heoRa("Đại Địa Chấn", 0);
			kiem("heo: nhom chum gap Giang Truot", HeoVuong.rieng(t).truot, HeoVuong.rieng(t).truot);
			t.cat();
			for (int i = 0; i < 200; i++) ThoiQuen.ghiNhom(ThoiQuen.DOI_HINH, "tan");
			// thói quen lùi thắng thói quen tản: cho a hết là người hay lùi
			for (int i = 0; i < 300; i++) ThoiQuen.ghi(a.getUUID(), "huong_ne", "trai");
			HeoVuong.rieng(t).o = List.of();
			t.xep.gioThu += 1000;
			t.loiVua = null;
			heoRa("Dung Nham Tràn", 2);
		});
		cho(2);
		lam(() -> {
			kiem("heo: nhom tan gap Nan Quat va noi cau 15", heoLoi().contains("giậm chân"), heoLoi());
			t.cat();
			for (int i = 0; i < 20; i++) ThoiQuen.ghi(a.getUUID(), "khoang_cach", "xa");
			t.xep.gioThu += 1000;
			t.loiVua = null;
			kiem("heo: nguoi hay dung xa bi nham truoc", HeoVuong.mucXa(t) == a, HeoVuong.mucXa(t));
		});
		cho(2);
		lam(() -> {
			kiem("heo: cau 13", heoLoi().contains("đứng xa bầy nhất"), heoLoi());
			t.muc = b;
			kiem("heo: Chan Duong Lui moc sau nguoi hay dung xa", HeoVuong.dangGam(t) == 2 && HeoVuong.rieng(t).chan == a, HeoVuong.rieng(t).chan);
			moiNguoi(a);
			CongTac.dat("thoiquen", false);
		});

		// Canh Hang tránh vách
		heoTran(TinhKhi.THU_THE);
		lam(() -> {
			a.setPos(t.nha.add(8, 0, 0));
			t.muc = a;
			Chieu huc = chieuTen("Húc Điên Cuồng");
			String trong = HeoVuong.doiChieu(t, huc).ten();
			heoVach(Blocks.STONE.defaultBlockState());
			String co = HeoVuong.doiChieu(t, huc).ten();
			heoVach(Blocks.AIR.defaultBlockState());
			kiem("heo: Canh Hang khong huc ve phia vach", trong.equals("Húc Điên Cuồng") && co.equals("Giậm Đất"), trong + " / " + co);
		});

		// câu ra mắt theo tính khí
		Object[][] raMat = {{TinhKhi.HUNG_HANG, "Chạy đi", "Chạy đi"}, {TinhKhi.MUU_MO, "Con mồi đi lẻ", "Con mồi đi lẻ"}, {TinhKhi.THU_THE, "Đã vào hang", "Ta không đói"}};
		for (Object[] x : raMat) {
			thuCau(() -> {
				t.tinhKhi = (TinhKhi) x[0];
				t.noiLuc(0);
			});
			lam(() -> kiem("heo: cau ra mat khop " + x[0], heoChu().startsWith((String) x[1]) || heoChu().startsWith((String) x[2]), heoChu()));
		}
		lam(() -> {
			donTran();
			kiem("heo: san khong bi doi khoi", soKhoi() == khoi[0], khoi[0] + " -> " + soKhoi());
			tra[1].run();
			tra[0].run();
		});
		cho(5);
	}

	// ---------- Tướng Quân bản 1.5 ----------
	/** Trận mới, tính khí cố định, boss không tự đi. */
	private void tuongTran(TinhKhi khi) {
		lam(() -> {
			List.copyOf(SoTran.dang.values()).forEach(Tran::ketThuc);
			danSan();
			moiNguoi(a);
			goiMoi(LoaiBoss.TUONG_QUAN);
		});
		cho(12);
		lam(() -> {
			t.tinhKhi = khi;
			t.boss.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
			t.xep.gioThu = 100000;
		});
	}

	/** Boss ở giữa, a cách 8 khối về phía +x, boss ra chiêu đã ép dạng. */
	private void tuongRa(String chieu, int dang) {
		a.quen();
		a.stopUsingItem();
		a.setShiftKeyDown(false);
		a.setKnownMovement(Vec3.ZERO);
		t.cat();
		t.xoaChoang();
		t.boss.setPos(t.nha.x, t.nha.y, t.nha.z);
		a.setPos(t.nha.add(8, 0, 0));
		t.muc = a;
		t.epBienThe = dang;
		t.raChieu(chieuTen(chieu));
	}

	/** Ra chiêu, sau khoa tick dời a tới dung, chiêu xong thì đếm đòn. */
	private void tuongDang(String ten, String chieu, int dang, int khoa, java.util.function.Supplier<Vec3> dung, int muon) {
		lam(() -> tuongRa(chieu, dang));
		cho(khoa);
		lam(() -> a.setPos(dung.get()));
		doi("tuong: " + ten + ": het chieu", 400, () -> t.ranh());
		lam(() -> kiem("tuong: " + ten, t.soTrung == muon && t.baoNgan >= 24, "trung " + t.soTrung + ", bao " + t.baoNgan));
	}

	private Vec3 tuongBen(double xa) {
		Vec3 b = TuongQuan.rieng(t).vong.get(1).subtract(TuongQuan.rieng(t).vong.get(0)).horizontal().normalize();
		return t.nha.add(8, 0, 0).add(b.scale(xa));
	}

	private String tuongChu() {
		return t.cauVua == null ? "im" : t.cauVua.chu();
	}

	private void tuong15() {
		Runnable[] tra = new Runnable[2];
		int[] khoi = new int[1];
		int[] dem = new int[1];
		Vec3[] cu = new Vec3[1];
		lam(() -> {
			DqBoss.LOG.info("[Thu] ===== tuong");
			tra[0] = datCong(Map.of("boss15.khung", false, "boss15.ngaunhien", false, "boss15.pha", false, "boss15.choang", true, "boss15.loi", true, "thoiquen", false));
			tra[1] = ThoiQuen.thuBatDau(); // sổ riêng, không đụng dữ liệu thật
			CauHinh.doc();
			khoi[0] = soKhoi();
		});

		// công tắc tắt: báo và kết quả như bản gốc
		tuongTran(TinhKhi.THU_THE);
		for (String chieu : new String[] {"Ném Đầu", "Xung Phong", "Phong Ba Trảm", "Âm Binh", "Lệnh Xử Trảm"}) {
			lam(() -> {
				t.gd = 3;
				tuongRa(chieu, 2);
				if (chieu.equals("Phong Ba Trảm")) a.setPos(t.boss.position().add(3, 0, 0));
			});
			cho(3);
			lam(() -> kiem("tuong: tat, " + chieu + " bao nhu cu", t.baoDau == BAO_CU.get(chieu), "bao " + t.baoDau));
			if (chieu.equals("Âm Binh")) {
				cho(30);
				lam(() -> {
					kiem("tuong: tat, goi 3 am binh", t.linh.size() == 3, t.linh.size());
					thoDonMa();
				});
			}
			doi("tuong: tat, " + chieu + " het", 400, () -> t.ranh());
			if (!chieu.equals("Âm Binh")) lam(() -> kiem("tuong: tat, " + chieu + " trung nhu goc",
					chieu.equals("Phong Ba Trảm") ? t.soTrung == 5 : chieu.equals("Xung Phong") ? t.soTrung >= 1 && t.soTrung <= 4 : t.soTrung == 1, t.soTrung));
		}

		// từng dạng
		lam(() -> {
			CongTac.dat("boss15.khung", true);
			CongTac.dat("boss15.ngaunhien", true);
		});
		tuongTran(TinhKhi.THU_THE);
		java.util.function.Supplier<Vec3> yen = () -> t.nha.add(8, 0, 0);
		tuongDang("Duoi Thang dung yen trung mot lan", "Ném Đầu", 0, 2, yen, 1);
		tuongDang("Vong Cung dung yen trung mot lan", "Ném Đầu", 1, 2, yen, 1);
		lam(() -> tuongRa("Ném Đầu", 1));
		cho(36);
		lam(() -> kiem("tuong: Vong Cung bay vong sang ben", Math.abs(TuongQuan.rieng(t).dau.getFirst().p.z - t.nha.z) > 1.5, TuongQuan.rieng(t).dau.getFirst().p));
		doi("tuong: Vong Cung het", 400, () -> t.ranh());
		tuongDang("Theo Tieng Chan dung trung mot lan", "Ném Đầu", 2, 2, yen, 1);
		lam(() -> {
			tuongRa("Ném Đầu", 2);
			a.setShiftKeyDown(true);
		});
		doi("tuong: ngoi thup: het", 400, () -> t.ranh());
		lam(() -> {
			kiem("tuong: ngoi thup mot giay thi dau bo, khong trung", t.soTrung == 0 && t.baoNgan >= 24, t.soTrung);
			a.setShiftKeyDown(false);
		});

		for (int d = 0; d < 3; d++) {
			int dang = d;
			lam(() -> tuongRa("Xung Phong", dang));
			cho(3);
			lam(() -> a.setPos(t.nha.add(8, 0, 4)));
			cho(40);
			lam(() -> {
				kiem("tuong: Xung Phong " + dang + " buoc ngang khoi duong ke thi thoat", t.soTrung == 0 && t.baoNgan >= 24, t.soTrung);
				cu[0] = t.boss.position();
			});
			cho(6);
			lam(() -> {
				double xa = t.boss.position().subtract(cu[0]).horizontalDistance();
				kiem("tuong: Xung Phong " + dang + (dang == 1 ? " buoc ngang 2 khoi" : " khong buoc ngang"), dang == 1 ? xa > 1.5 : xa < 0.3, f(xa));
				t.cat();
			});
			lam(() -> tuongRa("Xung Phong", dang));
			doi("tuong: Xung Phong " + dang + " het", 400, () -> t.ranh());
			lam(() -> kiem("tuong: Xung Phong " + dang + " dung yen trung khong qua 3", t.soTrung >= 1 && t.soTrung <= 3, t.soTrung));
			// vòng đầu dài 46 tick khi khung bật; nhát cuối bắt đầu ở tick 92, gốc lao từ 116
			lam(() -> tuongRa("Xung Phong", dang));
			cho(96);
			lam(() -> cu[0] = t.boss.position());
			cho(30);
			lam(() -> {
				double xa = t.boss.position().distanceTo(cu[0]);
				kiem("tuong: Xung Phong " + dang + " nhat cuoi " + (dang == 2 ? "con giu" : "da lao"), dang == 2 ? xa < 0.3 : xa > 1, f(xa));
			});
			doi("tuong: Xung Phong " + dang + " het han", 400, () -> t.ranh());
		}

		for (int d = 0; d < 3; d++) {
			tuongDang("Phong Ba " + d + " trong vanh trung 5", "Phong Ba Trảm", d, 2, () -> t.boss.position().add(3.5, 0, 0), 5);
			tuongDang("Phong Ba " + d + " ra xa thi thoat", "Phong Ba Trảm", d, 2, () -> t.boss.position().add(6, 0, 0), 0);
		}
		tuongDang("Tram Vanh ap sat than thi thoat", "Phong Ba Trảm", 1, 2, () -> t.boss.position().add(1.5, 0, 0), 0);
		lam(() -> {
			tuongRa("Phong Ba Trảm", 2);
			a.setPos(t.boss.position().add(3.5, 0, 0));
		});
		cho(55);
		lam(() -> dem[0] = t.soTrung);
		cho(24);
		lam(() -> kiem("tuong: Tram Ngat ngung giua chung", dem[0] == 3 && t.soTrung == 3, dem[0] + " / " + t.soTrung));
		doi("tuong: Tram Ngat het", 400, () -> t.ranh());

		for (int d = 0; d < 3; d++) {
			int dang = d;
			lam(() -> tuongRa("Âm Binh", dang));
			cho(30);
			lam(() -> {
				List<Mob> m = t.linh.values().stream().map(x -> x.m).toList();
				double rong = 0;
				for (Mob x : m) for (Mob y : m) rong = Math.max(rong, x.position().distanceTo(y.position()));
				kiem("tuong: Am Binh " + dang + " o tick 30", m.size() == (dang == 2 ? 2 : 3) && (dang != 1 || rong > 8) && t.baoNgan >= 24, m.size() + " con, rong " + f(rong));
			});
			cho(40);
			lam(() -> {
				kiem("tuong: Am Binh " + dang + " du 3", t.linh.size() == 3, t.linh.size());
				thoDonMa();
			});
			doi("tuong: Am Binh " + dang + " het", 400, () -> t.ranh());
		}

		tuongDang("Tram Tai Cho dung yen trung", "Lệnh Xử Trảm", 0, 3, yen, 1);
		tuongDang("Tram Tai Cho ra khoi vong", "Lệnh Xử Trảm", 0, 3, () -> t.nha.add(8, 0, 5), 0);
		lam(() -> {
			tuongRa("Lệnh Xử Trảm", 1);
			t.cat();
			a.setKnownMovement(new Vec3(0, 0, 0.2));
			t.raChieu(chieuTen("Lệnh Xử Trảm"));
		});
		doi("tuong: Don Dau dung: het", 400, () -> t.ranh());
		lam(() -> {
			kiem("tuong: Don Dau duoi chan trong", t.soTrung == 0 && t.baoNgan >= 24, t.soTrung);
			tuongRa("Lệnh Xử Trảm", 1);
			t.cat();
			a.setKnownMovement(new Vec3(0, 0, 0.2));
			t.raChieu(chieuTen("Lệnh Xử Trảm"));
		});
		cho(3);
		lam(() -> a.setPos(t.nha.add(8, 0, 3)));
		doi("tuong: Don Dau chay tiep: het", 400, () -> t.ranh());
		lam(() -> kiem("tuong: Don Dau chay tiep thi trung mot lan", t.soTrung == 1, t.soTrung));
		tuongDang("Tram Song dung yen trung mot lan", "Lệnh Xử Trảm", 2, 3, yen, 1);
		tuongDang("Tram Song ne ben kia thi thoat", "Lệnh Xử Trảm", 2, 3, () -> tuongBen(-3.6), 0);
		tuongDang("Tram Song ne cung ben thi trung mot lan", "Lệnh Xử Trảm", 2, 3, () -> tuongBen(3.6), 1);

		// đòn giả Hư Trống
		tuongTran(TinhKhi.MUU_MO);
		lam(() -> {
			t.gd = 2;
			t.nhuThu = 1;
			a.quen();
			t.epBienThe = 0;
			for (int i = 0; i < 60 && t.giaThat == null; i++) {
				t.cat();
				t.muc = a;
				t.raChieu(null);
			}
			kiem("tuong: rut duoc Hu Trong", t.giaThat != null && t.chieuDang.ten().equals("Xung Phong"), t.chieuDang.ten());
			t.nhuThu = 0;
		});
		cho(14);
		lam(() -> kiem("tuong: Hu Trong khong ai mat mau", a.trung == 0 && t.soTrung == 0, a.trung));
		doi("tuong: sau Hu Trong la chieu that", 40, () -> t.giaThat == null && !t.chieuDang.ten().equals("Xung Phong"));
		cho(3);
		lam(() -> kiem("tuong: chieu that bao du", (t.chieuDang.ten().equals("Phong Ba Trảm") || t.chieuDang.ten().equals("Ném Đầu")) && t.baoNgan >= 24, t.chieuDang.ten() + " " + t.baoNgan));

		// khoảng thở
		tuongTran(TinhKhi.THU_THE);
		lam(() -> {
			tuongRa("Xung Phong", 0);
		});
		doi("tuong: tho tat: chieu xong", 400, () -> t.dang == null);
		lam(() -> {
			kiem("tuong: pha tat thi khong tho", t.choangTho == 0, t.choangTho);
			CongTac.dat("boss15.pha", true);
		});
		for (Object[] x : new Object[][] {{"Xung Phong", 80}, {"Lệnh Xử Trảm", 100}, {"Phong Ba Trảm", 0}}) {
			lam(() -> tuongRa((String) x[0], 0));
			doi("tuong: tho: chieu xong", 400, () -> t.dang == null);
			lam(() -> kiem("tuong: tho sau " + x[0], t.choangTho == (int) x[1], t.choangTho));
			doi("tuong: tho: het", 400, () -> t.ranh() && t.choangTho == 0);
		}
		lam(() -> tuongRa("Ném Đầu", 0));
		doi("tuong: tho Nem Dau: dau tan", 400, () -> t.choangTho > 0);
		lam(() -> kiem("tuong: tho sau Nem Dau khi dau da tan", t.choangTho >= 58 && t.choangTho <= 60 && t.soTrung == 1, t.choangTho));
		doi("tuong: tho Nem Dau: het", 400, () -> t.ranh() && t.choangTho == 0);
		lam(() -> {
			t.tinhKhi = TinhKhi.HUNG_HANG;
			tuongRa("Lệnh Xử Trảm", 0);
		});
		doi("tuong: tho Don Buoc: chieu xong", 400, () -> t.dang == null);
		lam(() -> kiem("tuong: Don Buoc tho dai them 1 giay", t.choangTho == 120, t.choangTho));

		// phá thế: đỡ khiên đúng lúc ở nhát cuối (khung tắt: nhát cuối bắt đầu ở tick 80)
		lam(() -> {
			CongTac.dat("boss15.khung", false);
			CongTac.dat("boss15.ngaunhien", false);
		});
		Object[][] pha = {{"dung luc", 8, 84, true}, {"gio som", 30, 84, true}, {"nhat dau", 8, 2, true}, {"pha tat", 8, 84, false}};
		for (Object[] x : pha) {
			tuongTran(TinhKhi.THU_THE);
			lam(() -> {
				CongTac.dat("boss15.pha", (boolean) x[3]);
				tuongRa("Xung Phong", 0);
			});
			cho((int) x[2]);
			lam(() -> {
				a.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, t.boss.position().add(0, a.getEyeHeight(), 0));
				a.gio((int) x[1]);
				dem[0] = a.trung;
				t.xep.gioThu += 1000;
				t.cauVua = null;
			});
			if (x[0].equals("nhat dau")) {
				cho(34);
				lam(() -> {
					kiem("tuong: nhat khong phai cuoi thi khong pha", t.choang == 0, t.choang);
					t.cat();
				});
				continue;
			}
			doi("tuong: pha " + x[0] + ": nhat cuoi xong", 200, () -> t.dang == null || t.choang > 0);
			if (x[0].equals("dung luc")) {
				lam(() -> kiem("tuong: do dung luc thi choang 80, khien nguyen", t.choang >= 78 && t.choang <= 80 && a.trung == dem[0] && a.getOffhandItem().getDamageValue() == 0, t.choang + ", trung " + (a.trung - dem[0]) + ", mon " + a.getOffhandItem().getDamageValue()));
				cho(2);
				lam(() -> {
					kiem("tuong: loi luc bi pha the", tuongChu().startsWith("Tấm khiên ấy"), tuongChu());
					t.xep.gioThu += 1000;
					t.cauVua = null;
				});
				doi("tuong: het choang", 120, () -> t.choang == 0);
				cho(2);
				lam(() -> kiem("tuong: loi het choang", tuongChu().startsWith("Ngươi giơ khiên"), tuongChu()));
			} else {
				cho(2);
				lam(() -> kiem("tuong: pha " + x[0] + " thi khong choang", t.choang == 0 && (!x[0].equals("gio som") || tuongChu().startsWith("Sớm")), t.choang + ", " + tuongChu()));
			}
			lam(() -> a.stopUsingItem());
		}

		// Lời Đoán, thói quen, tính khí
		lam(() -> {
			CongTac.dat("boss15.ngaunhien", true);
			CongTac.dat("boss15.khung", true);
			CongTac.dat("boss15.pha", false);
		});
		tuongTran(TinhKhi.HUNG_HANG);
		lam(() -> {
			CongTac.dat("thoiquen", true);
			for (int i = 0; i < 20; i++) ThoiQuen.ghi(a.getUUID(), "do_ne", "khien_som");
			t.epDoan = true;
			t.xep.gioThu += 1000;
			tuongRa("Xung Phong", 0);
		});
		cho(2);
		lam(() -> {
			String thay = t.loiVua == null ? "im" : t.loiVua.getString();
			kiem("tuong: cau 12 dung ten va so", thay.contains("Khiên của " + a.getGameProfile().name()) && thay.contains("20 lần"), thay);
		});
		cho(94);
		lam(() -> cu[0] = t.boss.position());
		cho(30);
		lam(() -> {
			kiem("tuong: nghe khien som thi ra Lao Nen", t.boss.position().distanceTo(cu[0]) < 0.3, f(t.boss.position().distanceTo(cu[0])));
			t.cat();
			for (int i = 0; i < 20; i++) ThoiQuen.ghi(a.getUUID(), "huong_ne", "phai");
			t.xep.gioThu += 1000;
			tuongRa("Lệnh Xử Trảm", 2);
		});
		cho(2);
		lam(() -> {
			Vec3 h = TuongQuan.rieng(t).vong.get(1).subtract(TuongQuan.rieng(t).vong.get(0));
			// a quay mặt về boss là quay về -x nên bên phải là -z
			kiem("tuong: Tram Song dat vong hai ben phai", h.z < -3, h);
			kiem("tuong: cau 8 khi ne phai", t.loiVua != null && t.loiVua.getString().contains("Bên phải của"), t.loiVua);
			t.xep.gioThu += 1000;
			a.setPos(t.nha.add(8, 0, 3.6));
		});
		doi("tuong: doan sai: chieu xong", 400, () -> t.ranh());
		cho(2);
		lam(() -> {
			kiem("tuong: ne huong khac thi nhan doan sai", tuongChu().startsWith("Chân ngươi vừa"), tuongChu());
			t.xep.gioThu += 1000;
			tuongRa("Ném Đầu", 1);
		});
		cho(36);
		lam(() -> kiem("tuong: Vong Cung bay vao tu ben phai", TuongQuan.rieng(t).dau.getFirst().p.z < t.nha.z - 1.5, TuongQuan.rieng(t).dau.getFirst().p));
		doi("tuong: Vong Cung thoi quen: het", 400, () -> t.ranh());
		thuCau(() -> t.noiDoan(a, "khoang_cach", "xa", 1));
		lam(() -> {
			kiem("tuong: mot nguoi khong dung cau can hai nguoi", t.loiVua == null, t.cauVua);
			moiNguoi(a, b);
			for (int i = 0; i < 20; i++) ThoiQuen.ghi(a.getUUID(), "cuu_ngay", "co");
		});
		cho(12);
		lam(() -> {
			t.xep.gioThu += 1000;
			t.loiVua = null;
			t.cat();
			t.muc = b;
			t.raChieu(chieuTen("Ném Đầu"));
			kiem("tuong: Nem Dau bam nguoi hay cuu", t.muc == a, t.muc == null ? "khong" : t.muc.getGameProfile().name());
		});
		cho(2);
		lam(() -> {
			kiem("tuong: cau 14", t.loiVua != null && t.loiVua.getString().contains("Sau tiếng ngã"), t.loiVua);
			CongTac.dat("thoiquen", false);
			t.epDoan = false;
		});
		doi("tuong: Nem Dau cuu: het", 400, () -> t.ranh());

		tuongTran(TinhKhi.THU_THE);
		lam(() -> {
			t.gd = 2;
			t.cat();
			String dau = TuongQuan.doiChieu(t, chieuTen("Ném Đầu")).ten();
			String sau = TuongQuan.doiChieu(t, chieuTen("Ném Đầu")).ten();
			kiem("tuong: Lang Tai goi Am Binh som mot lan va giu cho", dau.equals("Âm Binh") && sau.equals("Ném Đầu") && TuongQuan.giuCho(t), dau + ", " + sau);
			t.gd = 1;
		});

		// câu ra mắt theo tính khí
		Object[][] raMat = {{TinhKhi.HUNG_HANG, "Mỗ nghe đủ", "Khiên nào"}, {TinhKhi.MUU_MO, "Có kẻ", "Mỗ sẽ gõ"}, {TinhKhi.THU_THE, "Mỗ không cần", "Đêm này"}};
		for (Object[] x : raMat) {
			thuCau(() -> {
				t.tinhKhi = (TinhKhi) x[0];
				t.noiLuc(0);
			});
			lam(() -> {
				String chu = tuongChu().replaceFirst("^\\[tiêu-đề]", "");
				kiem("tuong: cau ra mat khop " + x[0], chu.startsWith((String) x[1]) || chu.startsWith((String) x[2]), chu);
			});
		}
		lam(() -> {
			kiem("tuong: khong khoi nao bi doi", soKhoi() == khoi[0], soKhoi() + " / " + khoi[0]);
			tra[1].run();
			tra[0].run();
			donTran();
		});
		cho(5);
	}

	// ---------- Thợ Mỏ bản 1.5 ----------
	private Vec3 thoGoc = Vec3.ZERO;

	/** Trận mới, tính khí cố định, boss không tự đi. */
	private void thoTran(TinhKhi khi) {
		lam(() -> {
			List.copyOf(SoTran.dang.values()).forEach(Tran::ketThuc);
			danSan();
			moiNguoi(a);
			goiMoi(LoaiBoss.THO_MO);
		});
		cho(12);
		lam(() -> {
			t.tinhKhi = khi;
			t.boss.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
			t.xep.gioThu = 100000;
		});
	}

	/** a đứng cách boss 8 khối, boss ra chiêu đã ép dạng. */
	private void thoRa(String chieu, int dang) {
		a.quen();
		t.cat();
		t.boss.setPos(t.nha.x, t.nha.y, t.nha.z); // các lượt Đào Ngầm trước dời boss đi dần
		a.setPos(t.boss.position().add(8, 0, 0));
		thoGoc = a.position();
		t.cat();
		t.xoaChoang();
		t.muc = a;
		t.epBienThe = dang;
		t.raChieu(chieuTen(chieu));
	}

	private Vec3 thoVong(int i) {
		return ThoMo.rieng(t).vong.get(i);
	}

	private void thoDonMa() {
		for (Mob m : t.linh.values().stream().map(x -> x.m).toList()) {
			t.linhChet(m);
			m.discard();
		}
	}

	/** Chiêu khoá chỗ (khoa tick) thì dời a tới dung; muon là số đòn. chuan giữ sát thương của bản gốc. */
	private void thoDang(String ten, String chieu, int dang, int khoa, java.util.function.Supplier<Vec3> dung, int doiTick, int muon, double[] chuan) {
		lam(() -> thoRa(chieu, dang));
		cho(khoa);
		lam(() -> a.setPos(dung.get()));
		cho(doiTick);
		lam(() -> {
			if (chuan[0] == 0) chuan[0] = a.nangNhat;
			boolean st = muon == 0 || Math.abs(a.nangNhat - chuan[0]) <= chuan[0] * 0.1;
			kiem("tho: " + ten, t.soTrung == muon && st && t.baoNgan >= 24, "trung " + t.soTrung + ", st " + f(a.nangNhat) + " / " + f(chuan[0]) + ", bao " + t.baoNgan);
		});
		doi("tho: " + ten + ": het chieu", 300, () -> t.dang == null);
		cho(5);
	}

	private net.minecraft.world.InteractionResult thoGo(ThoMo.Tang x) {
		return net.fabricmc.fabric.api.event.player.AttackEntityCallback.EVENT.invoker().interact(a, w, InteractionHand.MAIN_HAND, x.cham, null);
	}

	/** Một lượt Sập Hầm rồi đưa a ra xa; còn lại một tảng đá kẹt. */
	private void thoCoDa() {
		lam(() -> thoRa("Sập Hầm", 0));
		doi("tho: sap xong", 200, () -> t.dang == null);
		cho(3);
	}

	private String thoChu() {
		return t.cauVua == null ? "im" : t.cauVua.chu();
	}

	private void tho15() {
		Runnable[] tra = new Runnable[2];
		int[] khoi = new int[1];
		lam(() -> {
			DqBoss.LOG.info("[Thu] ===== tho");
			tra[0] = datCong(Map.of("boss15.khung", false, "boss15.ngaunhien", false, "boss15.pha", false, "boss15.choang", true, "boss15.loi", true, "thoiquen", false));
			tra[1] = ThoiQuen.thuBatDau(); // sổ riêng, không đụng dữ liệu thật
			CauHinh.doc();
		});

		// công tắc tắt: dạng gốc, số tick báo cũ, không đá kẹt, không khoảng thở
		thoTran(TinhKhi.THU_THE);
		Object[][] goc = {{"Ném Thuốc Nổ", 26, 40}, {"Sập Hầm", 24, 40}, {"Đào Ngầm", 18, 75}, {"Tắt Đèn", 22, 30}};
		for (Object[] x : goc) {
			lam(() -> thoRa((String) x[0], 2));
			cho((int) x[2]);
			lam(() -> {
				boolean dung = t.bienThe(3) == 0 && t.baoDau == (int) x[1] && t.choangTho == 0 && ThoMo.rieng(t).da.isEmpty();
				dung &= x[0].equals("Tắt Đèn") ? t.linh.size() == 2 && a.hasEffect(net.minecraft.world.effect.MobEffects.DARKNESS) : t.soTrung == 1;
				kiem("tho: tat, " + x[0] + " nhu cu", dung, "bao " + t.baoDau + ", trung " + t.soTrung + ", ma " + t.linh.size());
				thoDonMa();
			});
			doi("tho: tat, " + x[0] + " het", 200, () -> t.dang == null);
			cho(5);
		}

		// từng dạng
		lam(() -> {
			CongTac.dat("boss15.khung", true);
			CongTac.dat("boss15.ngaunhien", true);
		});
		thoTran(TinhKhi.THU_THE);
		double[] no = new double[1];
		java.util.function.Supplier<Vec3> dungYen = () -> thoGoc;
		java.util.function.Supplier<Vec3> xa = () -> thoGoc.add(0, 0, 14);
		thoDang("Nem Chan dung yen trung mot lan", "Ném Thuốc Nổ", 0, 2, dungYen, 40, 1, no);
		thoDang("Nem Chan chay xa thi thoat", "Ném Thuốc Nổ", 0, 2, xa, 40, 0, no);
		thoDang("Nem Rao dung giua thi thoat", "Ném Thuốc Nổ", 1, 2, dungYen, 40, 0, no);
		lam(() -> kiem("tho: Nem Rao bon qua quanh nguoi", ThoMo.rieng(t).vong.size() == 4 && ThoMo.rieng(t).vong.stream().allMatch(v -> v.distanceTo(thoGoc) > 3), ThoMo.rieng(t).vong));
		thoDang("Nem Rao buoc vao goc trung mot lan", "Ném Thuốc Nổ", 1, 2, () -> thoVong(0), 40, 1, no);
		lam(() -> thoRa("Ném Thuốc Nổ", 2));
		cho(36);
		lam(() -> kiem("tho: Ngoi Dai chua no o tick 36", t.soTrung == 0 && t.baoNgan == 44, t.soTrung + ", bao " + t.baoNgan));
		doi("tho: Ngoi Dai: no", 40, () -> t.dang == null);
		lam(() -> kiem("tho: Ngoi Dai quay lai som thi dinh mot lan", t.soTrung == 1, t.soTrung));
		thoDang("Ngoi Dai chay xa thi thoat", "Ném Thuốc Nổ", 2, 2, xa, 55, 0, no);

		double[] sap = new double[1];
		thoDang("Roi Rai dung yen trung mot lan", "Sập Hầm", 0, 2, dungYen, 40, 1, sap);
		thoDang("Roi Rai chay xa thi thoat", "Sập Hầm", 0, 2, xa, 40, 0, sap);
		thoDang("Roi Dai dung yen thi thoat", "Sập Hầm", 1, 2, dungYen, 40, 0, sap);
		lam(() -> kiem("tho: Roi Dai sau tang", ThoMo.rieng(t).vong.size() == 6, ThoMo.rieng(t).vong.size()));
		thoDang("Roi Dai ne vao dai trung mot lan", "Sập Hầm", 1, 2, () -> thoVong(2).lerp(thoVong(3), 0.5), 40, 1, sap);
		thoDang("Hai Lop dung trong roi buoc ra thi thoat", "Sập Hầm", 2, 32, () -> thoVong(0), 30, 0, sap);
		thoDang("Hai Lop dung yen trong long trung mot lan", "Sập Hầm", 2, 2, dungYen, 60, 1, sap);
		lam(() -> thoRa("Sập Hầm", 2));
		cho(2);
		lam(() -> a.setPos(thoVong(0)));
		cho(30);
		lam(() -> a.setPos(thoGoc));
		cho(30);
		lam(() -> kiem("tho: Hai Lop an vong ngoai roi vao trong van mot lan", t.soTrung == 1, t.soTrung));

		double[] dao = new double[1];
		thoDang("Troi Thang dung yen trung mot lan", "Đào Ngầm", 0, 2, dungYen, 75, 1, dao);
		thoDang("Troi Thang ne khoi mieng ho thi thoat", "Đào Ngầm", 0, 42, () -> thoGoc.add(0, 0, 8), 45, 0, dao);
		thoDang("Dao Vong dung tren mieng ho trung mot lan", "Đào Ngầm", 1, 42, () -> thoVong(0), 45, 1, dao);
		thoDang("Dao Vong buoc ngang thi thoat", "Đào Ngầm", 1, 42, () -> thoGoc.add(0, 0, 5), 45, 0, dao);
		Vec3[] dau = new Vec3[1];
		lam(() -> {
			thoRa("Đào Ngầm", 1);
			dau[0] = t.boss.position();
		});
		cho(14);
		lam(() -> kiem("tho: Dao Vong vet cong som", Math.abs(t.boss.getZ() - dau[0].z) > 1, t.boss.getZ() - dau[0].z));
		doi("tho: Dao Vong cong: het", 200, () -> t.dang == null);
		thoDang("Troi Hai Lan dung mieng ho gia thi thoat", "Đào Ngầm", 2, 42, () -> thoVong(0), 70, 0, dao);
		lam(() -> kiem("tho: Troi Hai Lan hai mieng cach 5 khoi", Math.abs(thoVong(0).distanceTo(thoVong(1)) - 5) < 0.5, thoVong(0).distanceTo(thoVong(1))));
		thoDang("Troi Hai Lan dung mieng thu hai trung mot lan", "Đào Ngầm", 2, 42, () -> thoVong(1), 70, 1, dao);

		for (int dang = 0; dang < 3; dang++) {
			int d0 = dang;
			thoTran(TinhKhi.THU_THE);
			lam(() -> thoRa("Tắt Đèn", d0));
			cho(28);
			lam(() -> {
				if (d0 == 2) kiem("tho: Tat Tung Ngon toi cham hon", !a.hasEffect(net.minecraft.world.effect.MobEffects.DARKNESS), "");
			});
			cho(10);
			lam(() -> {
				var ma = t.linh.values().stream().map(x -> x.m.position()).toList();
				boolean dung = ma.size() == 2 && a.hasEffect(net.minecraft.world.effect.MobEffects.DARKNESS) && t.baoNgan >= 24;
				// bóng ma đi thẳng về phía a nên hai hướng nhìn từ a vẫn đối nhau
				if (d0 == 1) dung &= ma.size() == 2 && ma.get(0).subtract(thoGoc).normalize().dot(ma.get(1).subtract(thoGoc).normalize()) < -0.8;
				kiem("tho: Tat Den dang " + d0, dung, ma.size() + " ma, bao " + t.baoNgan);
				thoDonMa();
			});
			cho(5);
		}

		// đòn giả Ngòi Câm
		thoTran(TinhKhi.MUU_MO);
		lam(() -> {
			t.gd = 2;
			t.nhuThu = 1;
			a.quen();
			a.setPos(t.boss.position().add(8, 0, 0));
			t.epBienThe = 0;
			for (int i = 0; i < 60 && t.giaThat == null; i++) {
				t.cat();
				t.muc = a;
				t.raChieu(null);
			}
			kiem("tho: rut duoc Ngoi Cam", t.giaThat != null, t.chieuDang.ten());
			t.nhuThu = 0;
		});
		cho(14);
		lam(() -> kiem("tho: Ngoi Cam khong ai mat mau", a.trung == 0 && t.soTrung == 0, a.trung));
		doi("tho: sau Ngoi Cam la Dao Ngam", 40, () -> t.giaThat == null && t.chieuDang.ten().equals("Đào Ngầm"));
		cho(3);
		lam(() -> kiem("tho: Ngoi Cam chieu that bao du", t.baoNgan >= 24, t.baoNgan));
		doi("tho: Ngoi Cam: het", 200, () -> t.dang == null);

		// khoảng thở
		lam(() -> CongTac.dat("boss15.pha", true));
		Object[][] tho = {{"Đào Ngầm", 0, 80, TinhKhi.THU_THE}, {"Đào Ngầm", 0, 100, TinhKhi.HUNG_HANG}, {"Sập Hầm", 2, 60, TinhKhi.THU_THE}, {"Sập Hầm", 0, 0, TinhKhi.THU_THE}};
		for (Object[] x : tho) {
			thoTran((TinhKhi) x[3]);
			lam(() -> thoRa((String) x[0], (int) x[1]));
			doi("tho: tho: chieu xong", 300, () -> t.dang == null);
			lam(() -> kiem("tho: tho sau " + x[0] + " dang " + x[1] + " " + x[3], t.choangTho == (int) x[2], t.choangTho));
		}
		for (boolean chat : new boolean[] {true, false}) {
			thoTran(TinhKhi.THU_THE);
			lam(() -> thoRa("Tắt Đèn", 0));
			doi("tho: Tat Den: goi xong", 100, () -> t.dang == null);
			cho(20);
			lam(() -> {
				kiem("tho: con bong ma thi chua tho", t.choangTho == 0, t.choangTho);
				t.cauVua = null;
				t.xep.gioThu += 1000;
				if (chat) thoDonMa();
			});
			doi("tho: Tat Den: tho " + (chat ? "khi ma tan" : "khi het toi"), chat ? 10 : 140, () -> t.choangTho > 0);
			cho(3);
			lam(() -> {
				kiem("tho: tho Tat Den 100 tick va loi", t.choangTho > 90 && t.choangTho <= 100 && thoChu().startsWith("Mồi đèn"), t.choangTho + " " + thoChu());
				thoDonMa();
			});
		}

		// thẻ tên trong đá
		ThoMo.Tang[] da = new ThoMo.Tang[1];
		thoTran(TinhKhi.THU_THE);
		lam(() -> khoi[0] = soKhoi());
		thoCoDa();
		lam(() -> {
			kiem("tho: pha: sap xong con mot tang da", ThoMo.rieng(t).da.size() == 1, ThoMo.rieng(t).da.size());
			da[0] = ThoMo.rieng(t).da.getFirst();
			a.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
			thoGo(da[0]);
			thoGo(da[0]);
			kiem("tho: pha: hai nhat lien chi tinh mot", da[0].diem == 2 && !da[0].vo, da[0].diem);
			t.boss.setNoAi(true);
			a.setPos(t.boss.position().add(4, 0, 0));
			t.nhinVe(a.position());
			a.setShiftKeyDown(true);
		});
		cho(20);
		lam(() -> {
			kiem("tho: pha: chua vo da ma ngoi thi khong choang", t.choang == 0, t.choang);
			a.setShiftKeyDown(false);
			thoGo(da[0]);
			t.cauVua = null;
			t.xep.gioThu += 1000;
		});
		cho(12);
		lam(() -> thoGo(da[0]));
		cho(3);
		lam(() -> {
			kiem("tho: pha: ba nhat cuoc thi vo, co loi", da[0].vo && ThoMo.rieng(t).da.isEmpty() && thoChu().startsWith("Bỏ xuống"), da[0].diem + " " + thoChu());
			a.setPos(t.boss.position().add(12, 0, 0));
			t.nhinVe(a.position());
			a.setShiftKeyDown(true);
		});
		cho(15);
		lam(() -> {
			kiem("tho: pha: qua 8 khoi thi khong choang", t.choang == 0, t.choang);
			a.setPos(t.boss.position().add(4, 0, 0));
			t.nhinVe(t.boss.position().add(-4, 0, 0));
		});
		cho(15);
		lam(() -> {
			kiem("tho: pha: sau lung boss thi khong choang", t.choang == 0, t.choang);
			t.cauVua = null;
			t.xep.gioThu += 1000;
			t.nhinVe(a.position());
		});
		cho(13);
		lam(() -> {
			kiem("tho: pha: giơ the truoc mat thi choang 80", t.choang > 70 && t.choang <= 80, t.choang);
			a.setShiftKeyDown(false);
		});
		cho(2);
		lam(() -> {
			kiem("tho: pha: loi luc thay the", thoChu().startsWith("Cái tên đó"), thoChu());
			t.cauVua = null;
			t.xep.gioThu += 1000;
		});
		doi("tho: pha: het choang", 120, () -> t.choang == 0);
		cho(2);
		lam(() -> {
			kiem("tho: pha: loi het choang", thoChu().startsWith("Ngươi đọc sai"), thoChu());
			moiNguoi(a, b);
			t.muc = b;
			t.raChieu(chieuTen("Ném Thuốc Nổ"));
			kiem("tho: pha: nham nguoi gio the", t.muc == a && t.uuTienChieu == 1, t.uuTienChieu);
			t.cat();
			moiNguoi(a);
		});

		thoTran(TinhKhi.THU_THE);
		thoCoDa();
		lam(() -> {
			da[0] = ThoMo.rieng(t).da.getFirst();
			a.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
			thoGo(da[0]);
		});
		for (int i = 0; i < 4; i++) {
			cho(12);
			lam(() -> thoGo(da[0]));
		}
		lam(() -> kiem("tho: pha: tay khong nam nhat chua vo", da[0].diem == 5 && !da[0].vo, da[0].diem));
		cho(12);
		lam(() -> {
			thoGo(da[0]);
			kiem("tho: pha: tay khong sau nhat thi vo", da[0].vo, da[0].diem);
		});
		thoTran(TinhKhi.THU_THE);
		thoCoDa();
		lam(() -> {
			da[0] = ThoMo.rieng(t).da.getFirst();
			t.cauVua = null;
			t.xep.gioThu += 1000;
		});
		doi("tho: pha: da tu vun", ThoMo.DA_NAM + 20, () -> da[0].vo);
		cho(3);
		lam(() -> {
			kiem("tho: pha: de da tu vun co loi, khong choang", thoChu().startsWith("Đúng. Cứ để đó") && t.choang == 0 && da[0].cham.isRemoved(), thoChu());
			kiem("tho: pha: khong khoi nao cua san bi doi", soKhoi() == khoi[0], soKhoi() + " / " + khoi[0]);
			CongTac.dat("boss15.pha", false);
		});
		thoTran(TinhKhi.THU_THE);
		thoCoDa();
		lam(() -> kiem("tho: pha tat thi khong co da ket", ThoMo.rieng(t).da.isEmpty(), ThoMo.rieng(t).da.size()));

		// Lời Đoán và thói quen
		thoTran(TinhKhi.THU_THE);
		lam(() -> {
			CongTac.dat("thoiquen", true);
			ThoiQuen.xoa(a.getUUID());
			for (int i = 0; i < 20; i++) ThoiQuen.ghi(a.getUUID(), "huong_ne", "trai");
			t.epDoan = true;
			thoRa("Sập Hầm", 0);
		});
		cho(3);
		lam(() -> {
			// a quay mặt về boss là quay về -x nên bên trái là +z
			String thay = t.loiVua == null ? "im" : t.loiVua.getString();
			kiem("tho: quen ne trai thi Roi Dai ben trai", ThoMo.rieng(t).vong.size() == 6 && ThoMo.rieng(t).vong.stream().allMatch(v -> v.z > thoGoc.z + 2), ThoMo.rieng(t).vong);
			kiem("tho: cau 7 dung ten", thay.contains(a.getGameProfile().name() + ". Trái"), thay);
			t.xep.gioThu += 1000;
			t.cauVua = null;
			a.setPos(thoGoc.add(0, 0, -3));
		});
		doi("tho: doan sai: chieu xong", 200, () -> t.dang == null);
		cho(2);
		lam(() -> {
			kiem("tho: ne huong khac thi nhan doan sai", thoChu().startsWith("Khắc nhầm"), thoChu());
			ThoiQuen.xoa(a.getUUID());
			for (int i = 0; i < 20; i++) ThoiQuen.ghi(a.getUUID(), "huong_ne", "lui");
			t.xep.gioThu += 1000;
			t.loiVua = null;
			thoRa("Đào Ngầm", 0);
		});
		cho(43);
		lam(() -> {
			String thay = t.loiVua == null ? "im" : t.loiVua.getString();
			kiem("tho: quen lui thi Dao Vong troi phia sau", thoVong(0).x > thoGoc.x + 2.5, thoVong(0).subtract(thoGoc));
			kiem("tho: cau 9 dung so", thay.contains("lùi 10"), thay);
		});
		doi("tho: quen lui: het", 200, () -> t.dang == null);
		lam(() -> {
			ThoiQuen.xoa(a.getUUID());
			for (int i = 0; i < 20; i++) ThoiQuen.ghi(a.getUUID(), "khoang_cach", "gan");
			t.xep.gioThu += 1000;
			t.loiVua = null;
			thoRa("Ném Thuốc Nổ", 0);
		});
		cho(3);
		lam(() -> {
			String thay = t.loiVua == null ? "im" : t.loiVua.getString();
			kiem("tho: quen dung gan thi Nem Rao, cau 12", ThoMo.rieng(t).vong.size() == 4 && thay.contains("đứng sát"), thay);
		});
		doi("tho: quen gan: het", 200, () -> t.dang == null);
		thuCau(() -> {
			t.loiVua = null;
			t.noiDoan(a, "khoang_cach", "xa", 1);
		});
		lam(() -> {
			kiem("tho: mot nguoi khong dung cau can hai nguoi", t.loiVua == null, thoChu());
			moiNguoi(a, b);
			ThoiQuen.xoa(a.getUUID());
			for (int i = 0; i < 20; i++) ThoiQuen.ghi(a.getUUID(), "khoang_cach", "xa");
		});
		cho(12);
		lam(() -> {
			t.xep.gioThu += 1000;
			t.loiVua = null;
			t.cat();
			t.muc = b;
			t.epBienThe = 0;
			t.raChieu(chieuTen("Đào Ngầm"));
		});
		cho(3);
		lam(() -> {
			String thay = t.loiVua == null ? "im" : t.loiVua.getString();
			kiem("tho: quen dung xa bi Dao Ngam nham truoc, cau 11", t.muc == a && thay.contains("đứng xa nhất"), thay);
			t.cat();
			ThoiQuen.xoa(a.getUUID());
			for (int i = 0; i < 20; i++) ThoiQuen.ghi(a.getUUID(), "cuu_ngay", "co");
			t.xep.gioThu += 1000;
			t.loiVua = null;
			Guc.ep(b, true);
			t.muc = a;
			t.raChieu(chieuTen("Đào Ngầm"));
		});
		cho(43);
		lam(() -> {
			String thay = t.loiVua == null ? "im" : t.loiVua.getString();
			kiem("tho: mieng ho canh nguoi guc, bao 3 giay", Guc.dangGuc(b) && t.baoDau == 60 && thoVong(0).distanceTo(b.position()) < 2.5 && thay.contains("đào sẵn lối"), t.baoDau + " " + thay);
			t.cat();
			Guc.ep(b, false);
			CongTac.dat("thoiquen", false);
			moiNguoi(a);
		});

		// tính khí
		thoTran(TinhKhi.HUNG_HANG);
		lam(() -> {
			t.muc = a;
			ThoMo.doiChieu(t, chieuTen("Đào Ngầm"));
			kiem("tho: Dao Don bam mot nguoi hai chieu", t.uuTienChieu == 2, t.uuTienChieu);
		});
		Object[][] raMat = {{TinhKhi.HUNG_HANG, "Vào ca", "Đủ "}, {TinhKhi.MUU_MO, "Bước khẽ", "Đường ra"}, {TinhKhi.THU_THE, "Cửa hầm", "Ta không vội"}};
		for (Object[] x : raMat) {
			thuCau(() -> {
				t.tinhKhi = (TinhKhi) x[0];
				t.noiLuc(0);
			});
			lam(() -> {
				String chu = thoChu().replaceFirst("^\\[tiêu-đề]", "");
				kiem("tho: cau ra mat khop " + x[0], chu.startsWith((String) x[1]) || chu.startsWith((String) x[2]), chu);
			});
		}
		lam(() -> {
			tra[1].run();
			tra[0].run();
			donTran();
		});
		cho(5);
	}

	// ---------- Lôi Vũ Thiên Điểu bản 1.5 ----------
	private Vec3 dieuGoc = Vec3.ZERO;

	private void dieuTran(TinhKhi khi) {
		lam(() -> {
			List.copyOf(SoTran.dang.values()).forEach(Tran::ketThuc);
			danSan();
			moiNguoi(a);
			goiMoi(LoaiBoss.LOI_DIEU);
		});
		cho(12);
		lam(() -> t.tinhKhi = khi);
	}

	/** Boss ở trên cao phía tây, a cách 12 khối theo mặt đất; boss ra chiêu đã ép dạng. */
	private void dieuRa(String chieu, int dang) {
		t.cat();
		t.xoaChoang();
		t.choang = 0;
		t.boss.setPos(san().add(-4, 5, 0));
		a.quen();
		a.setShiftKeyDown(false);
		a.setDeltaMovement(Vec3.ZERO);
		a.setPos(san().add(8, 0, 0));
		dieuGoc = a.position();
		t.muc = a;
		t.epBienThe = dang;
		t.raChieu(chieuTen(chieu));
	}

	/** Khoá chỗ xong thì dời a tới dung; hết cho tick thì đòi đúng muon đòn. chuan giữ sát thương bản gốc. */
	private void dieuDang(String ten, String chieu, int dang, java.util.function.Supplier<Vec3> dung, int doiTick, int muon, double[] chuan) {
		lam(() -> dieuRa(chieu, dang));
		cho(2);
		lam(() -> a.setPos(dung.get()));
		cho(doiTick);
		lam(() -> {
			if (chuan[0] == 0) chuan[0] = a.nangNhat;
			boolean st = muon == 0 || Math.abs(a.nangNhat - chuan[0]) < 0.05 * chuan[0];
			kiem("dieu: " + ten, t.soTrung == muon && st && t.baoNgan >= 24, "trung " + t.soTrung + ", st " + f(a.nangNhat) + " / " + f(chuan[0]) + ", bao " + t.baoNgan);
		});
		doi("dieu: " + ten + ": het chieu", 400, () -> t.ranh());
	}

	private Vec3 dieuVet(int i, double xa) {
		Vec3[] v = LoiDieu.rieng(t).vet.get(i);
		return v[0].add(v[1].scale(xa));
	}

	/** a đi theo mắt bão (lech = 0) hoặc đứng cách nó lech khối; ghi chỗ mắt từng tick. */
	private void dieuMat(String ten, int dang, double lech, List<Vec3> vet) {
		lam(() -> {
			vet.clear();
			LoiDieu.rieng(t).vong = List.of();
			dieuRa("Mắt Bão", dang);
		});
		viec.add(i -> {
			var vong = LoiDieu.rieng(t).vong;
			if (!vong.isEmpty()) {
				vet.add(vong.getFirst());
				a.setPos(vong.getFirst().add(0, 0, lech));
			}
			return i > 2 && t.dang == null || i > 300;
		});
		lam(() -> {
			// bản gốc: đòn ở tick 0, 20 ... 100 sau khi hết báo (tính cả hai đầu) = 100 / 20 + 1 = 6 đòn
			int goc = 100 / 20 + 1;
			boolean dung = t.soTrung == (lech == 0 ? 0 : goc);
			kiem("dieu: " + ten, dung && t.baoNgan >= 24, "trung " + t.soTrung + " (ban goc dung ngoai: 100/20+1 = " + goc + "), bao " + t.baoNgan);
		});
	}

	/** Thay cột ngẫu nhiên của trận bằng một cặp ở chỗ biết trước: cột A sát chỗ a đứng, cột B cách 4 khối. */
	private BlockPos[] dieuCot() {
		var r = LoiDieu.rieng(t);
		r.cot.values().forEach(e -> {
			if (e != null) t.boVat(e);
		});
		r.cot.clear();
		r.doi.clear();
		r.sac.clear();
		r.nguoi.clear();
		BlockPos pa = BlockPos.containing(san().add(8, 0.01, 1));
		BlockPos pb = pa.offset(0, 0, 4);
		r.cot.put(pa, null);
		r.cot.put(pb, null);
		r.doi.put(pa, pb);
		r.doi.put(pb, pa);
		return new BlockPos[] {pa, pb};
	}

	/** Bổ Nhào sượt cột A: a đứng sau cột rồi né sang bên; xong khi boss choáng hoặc hết chiêu. */
	private void dieuNhao() {
		lam(() -> {
			t.xep.gioThu += 1000;
			t.cauVua = null;
			dieuRa("Bổ Nhào", 0);
			a.setPos(san().add(13, 0, 1));
		});
		cho(2);
		lam(() -> a.setPos(san().add(13, 0, 9)));
		doi("dieu: bo nhao qua cot: het chieu", 200, () -> t.dang == null);
	}

	private void dieu15() {
		Runnable[] tra = new Runnable[2];
		int[] khoi = new int[1];
		lam(() -> {
			DqBoss.LOG.info("[Thu] ===== dieu");
			tra[0] = datCong(Map.of("boss15.khung", false, "boss15.ngaunhien", false, "boss15.pha", false, "boss15.choang", true, "boss15.loi", true, "thoiquen", false));
			tra[1] = ThoiQuen.thuBatDau(); // sổ riêng, không đụng dữ liệu thật
			CauHinh.doc();
		});

		// công tắc tắt: số tick báo cũ, không cột, Bổ Nhào vẫn choáng 110
		dieuTran(TinhKhi.THU_THE);
		lam(() -> khoi[0] = soKhoi());
		for (String chieu : new String[] {"Thiên Lôi", "Cuồng Phong", "Lưới Điện", "Mắt Bão", "Bổ Nhào"}) {
			lam(() -> dieuRa(chieu, 2));
			cho(3);
			lam(() -> kiem("dieu: tat, " + chieu + " bao nhu cu", t.bienThe(3) == 0 && t.baoDau == BAO_CU.get(chieu), "bao " + t.baoDau));
			doi("dieu: tat, " + chieu + " het", 300, () -> t.dang == null);
			if (chieu.equals("Bổ Nhào")) lam(() -> kiem("dieu: tat, Bo Nhao trung van choang 110, khong cot", t.choang == 110 && t.choangTho == 0 && LoiDieu.rieng(t).cot.isEmpty(), t.choang + ", tho " + t.choangTho));
			doi("dieu: tat, " + chieu + " don", 300, () -> t.ranh());
		}

		// từng dạng
		lam(() -> {
			CongTac.dat("boss15.khung", true);
			CongTac.dat("boss15.ngaunhien", true);
		});
		dieuTran(TinhKhi.THU_THE);
		double[] set = new double[1];
		dieuDang("Set Rai dung yen trung mot lan", "Thiên Lôi", 0, () -> dieuGoc, 50, 1, set);
		dieuDang("Set Rai chay xa thi thoat", "Thiên Lôi", 0, () -> dieuGoc.add(0, 0, 15), 50, 0, set);
		dieuDang("Bac Thang dung yen trung mot lan", "Thiên Lôi", 1, () -> dieuGoc, 50, 1, set);
		dieuDang("Bac Thang ne ngang thi thoat", "Thiên Lôi", 1, () -> dieuGoc.add(0, 0, 3), 50, 0, set);
		dieuDang("Bac Thang giua hai vong trung mot lan", "Thiên Lôi", 1, () -> dieuGoc.add(1.5, 0, 0), 50, 1, set);
		dieuDang("Vanh Khuyen dung yen thi thoat", "Thiên Lôi", 2, () -> dieuGoc, 40, 0, set);
		dieuDang("Vanh Khuyen vao vong trung mot lan", "Thiên Lôi", 2, () -> LoiDieu.rieng(t).vong.getFirst(), 40, 1, set);
		double[] nhao = new double[1];
		dieuDang("Nhao Thang dung yen trung", "Bổ Nhào", 0, () -> dieuGoc, 70, 1, nhao);
		dieuDang("Nhao Thang ne ngang thoat", "Bổ Nhào", 0, () -> dieuGoc.add(0, 0, 7), 70, 0, nhao);
		dieuDang("Nhao Tre dung yen trung", "Bổ Nhào", 1, () -> dieuGoc, 80, 1, nhao);
		lam(() -> kiem("dieu: Nhao Tre giu duong them 12 tick", t.baoDau == 38, t.baoDau));
		dieuDang("Nhao Tre ne ngang thoat", "Bổ Nhào", 1, () -> dieuGoc.add(0, 0, 7), 80, 0, nhao);
		dieuDang("Cat Cheo dung yen thoat", "Bổ Nhào", 2, () -> dieuGoc, 70, 0, nhao);
		dieuDang("Cat Cheo ne nham ben trung mot lan", "Bổ Nhào", 2, () -> {
			Vec3 h = LoiDieu.rieng(t).lao.horizontal().normalize().scale(12);
			return new Vec3(t.boss.getX() + h.x, dieuGoc.y, t.boss.getZ() + h.z);
		}, 70, 1, nhao);
		double[] phong = new double[1];
		for (int dang = 0; dang < 3; dang++) {
			int d0 = dang;
			dieuDang("Phong dang " + d0 + " dung thang trung mot lan", "Cuồng Phong", d0, () -> dieuGoc, 60, 1, phong);
			lam(() -> kiem("dieu: Phong dang " + d0 + " day dung phia", d0 == 1 ? a.getDeltaMovement().x < 0 : a.getDeltaMovement().x > 0, a.getDeltaMovement()));
			lam(() -> {
				dieuRa("Cuồng Phong", d0);
				a.setShiftKeyDown(true);
			});
			cho(60);
			lam(() -> kiem("dieu: Phong dang " + d0 + " ngoi thi thoat", t.soTrung == 0, t.soTrung));
		}
		lam(() -> {
			dieuRa("Cuồng Phong", 2);
			a.setShiftKeyDown(true);
		});
		cho(36);
		lam(() -> a.setShiftKeyDown(false));
		cho(30);
		lam(() -> kiem("dieu: Hai Hoi dung day sau hoi dau thi trung mot lan", t.soTrung == 1, t.soTrung));
		double[] luoi = new double[1];
		dieuDang("Chu Thap dung yen trung mot lan", "Lưới Điện", 0, () -> dieuGoc, 40, 1, luoi);
		dieuDang("Chu Thap ra xa thoat", "Lưới Điện", 0, () -> dieuGoc.add(0, 0, 14), 40, 0, luoi);
		dieuDang("Song Song dung trong khe thoat", "Lưới Điện", 1, () -> dieuGoc, 40, 0, luoi);
		dieuDang("Song Song tren vet trung mot lan", "Lưới Điện", 1, () -> dieuVet(0, 9), 40, 1, luoi);
		dieuDang("Lech Nhip dung giao diem trung mot lan", "Lưới Điện", 2, () -> dieuGoc, 55, 1, luoi);
		lam(() -> dieuRa("Lưới Điện", 2));
		cho(2);
		lam(() -> a.setPos(dieuVet(1, 13))); // đứng trên vệt mờ, tránh vệt rực
		cho(27);
		lam(() -> a.setPos(dieuVet(0, 13))); // bước vào chỗ vệt rực vừa nổ
		cho(20);
		lam(() -> kiem("dieu: Lech Nhip ne vet ruc roi buoc vao cho no thi thoat", t.soTrung == 0, t.soTrung));
		List<Vec3> mat = new ArrayList<>();
		for (int dang = 0; dang < 3; dang++) {
			int d0 = dang;
			dieuMat("Mat Bao dang " + d0 + " di theo thi thoat", d0, 0, mat);
			lam(() -> {
				// mat[k] ứng với tick k của chiêu; hết báo ở tick 56
				if (mat.size() < 140) {
					kiem("dieu: Mat Bao dang " + d0 + " du mau", false, mat.size());
					return;
				}
				Vec3 p = mat.get(58), q = mat.get(84), s = mat.get(110);
				double goc = Math.toDegrees(Math.acos(Math.clamp(q.subtract(p).horizontal().normalize().dot(s.subtract(q).horizontal().normalize()), -1, 1)));
				if (d0 == 0) kiem("dieu: Mat Bao troi thang", goc < 5 && p.distanceTo(q) > 1.5, f(goc));
				if (d0 == 1) kiem("dieu: Mat Bao troi cong", goc > 15, f(goc));
				if (d0 == 2) kiem("dieu: Mat Bao dung roi di", p.distanceTo(q) < 0.2 && q.distanceTo(s) > 1, f(p.distanceTo(q)) + ", " + f(q.distanceTo(s)));
			});
			dieuMat("Mat Bao dang " + d0 + " dung ngoai thi trung khong qua ban goc", d0, 12, mat);
		}

		// đòn giả
		dieuTran(TinhKhi.MUU_MO);
		lam(() -> {
			t.gd = 2;
			t.nhuThu = 1;
			t.epBienThe = -1;
			t.demChieu = 1;
			a.quen();
			t.muc = a;
			t.raChieu(null);
			kiem("dieu: Bo Nhao gia o luot sa xuong", t.giaThat != null && t.chieuDang.ten().equals("Bổ Nhào") && t.demChieu == 1, t.chieuDang.ten() + ", " + t.demChieu);
			t.nhuThu = 0;
		});
		cho(14);
		lam(() -> kiem("dieu: gia khong ai mat mau", a.trung == 0 && t.soTrung == 0, a.trung));
		doi("dieu: sau Bo Nhao gia la Thien Loi", 40, () -> t.giaThat == null && t.chieuDang.ten().equals("Thiên Lôi"));
		cho(3);
		lam(() -> kiem("dieu: Thien Loi that dang Rai, bao du", t.bienThe(3) == 0 && t.baoNgan >= 24, t.bienThe(3) + ", " + t.baoNgan));
		doi("dieu: don gia: het", 400, () -> t.ranh());
		lam(() -> {
			t.muc = a;
			t.raChieu(null);
			kiem("dieu: luot ke van sa xuong that", t.giaThat == null && t.chieuDang.ten().equals("Bổ Nhào"), t.chieuDang.ten());
			t.cat();
			t.nhuThu = 1;
			for (int i = 0; i < 60 && (t.giaThat == null || !t.chieuDang.ten().equals("Cuồng Phong")); i++) {
				t.cat();
				t.demChieu = 0;
				t.muc = a;
				t.raChieu(null);
			}
			kiem("dieu: rut duoc Cuong Phong gia", t.giaThat != null && t.chieuDang.ten().equals("Cuồng Phong"), t.chieuDang.ten());
			t.nhuThu = 0;
			a.quen();
		});
		cho(14);
		lam(() -> kiem("dieu: Cuong Phong gia khong ai mat mau", a.trung == 0 && t.soTrung == 0, a.trung));
		doi("dieu: sau Cuong Phong gia la Luoi Dien", 40, () -> t.giaThat == null && t.chieuDang.ten().equals("Lưới Điện"));
		cho(3);
		lam(() -> kiem("dieu: Luoi Dien that dang Chu Thap, bao du", t.bienThe(3) == 0 && t.baoNgan >= 24, t.bienThe(3) + ", " + t.baoNgan));

		// khoảng thở
		lam(() -> CongTac.dat("boss15.pha", true));
		dieuTran(TinhKhi.THU_THE);
		Object[][] tho = {{"Bổ Nhào", 0.0, 60}, {"Bổ Nhào", 7.0, 110}, {"Mắt Bão", 0.0, 80}, {"Lưới Điện", 0.0, 0}};
		for (Object[] x : tho) {
			lam(() -> {
				dieuCot();
				LoiDieu.rieng(t).cot.clear();
				dieuRa((String) x[0], 0);
			});
			cho(2);
			lam(() -> a.setPos(dieuGoc.add(0, 0, (double) x[1])));
			doi("dieu: tho: chieu xong", 300, () -> t.dang == null);
			lam(() -> kiem("dieu: tho sau " + x[0] + " (lech " + x[1] + ")", t.choangTho == (int) x[2] && t.choang == 0, "tho " + t.choangTho + ", choang " + t.choang));
			doi("dieu: tho: het", 300, () -> t.ranh() && t.choangTho == 0);
		}

		// Trả Sét Về Trời
		BlockPos[] cot = new BlockPos[2];
		dieuTran(TinhKhi.THU_THE);
		lam(() -> {
			t.xep.gioThu = 100000;
			var r = LoiDieu.rieng(t);
			var ds = List.copyOf(r.cot.keySet());
			boolean dung = ds.size() == 4 && ds.stream().allMatch(p -> r.doi.get(p) != null && Math.abs(Math.sqrt(p.distSqr(r.doi.get(p))) - 4) < 1.1);
			kiem("dieu: moc hai cap cot cach nhau 4 khoi, chi la vat trung bay", dung && soKhoi() == khoi[0], ds + ", khoi " + soKhoi() + "/" + khoi[0]);
			BlockPos[] x = dieuCot();
			cot[0] = x[0];
			cot[1] = x[1];
		});
		// thiếu bước: không ai đứng cạnh cột lúc khoá vòng
		lam(() -> {
			dieuRa("Thiên Lôi", 0);
			t.cat();
			a.setPos(san().add(8, 0, -8));
			t.muc = a;
			t.epBienThe = 0;
			t.raChieu(chieuTen("Thiên Lôi"));
		});
		doi("dieu: pha: set 1", 300, () -> t.ranh());
		lam(() -> kiem("dieu: khong dung canh cot thi cot khong giu set", LoiDieu.rieng(t).sac.isEmpty(), LoiDieu.rieng(t).sac.keySet()));
		dieuNhao();
		lam(() -> kiem("dieu: sa qua cot khong set thi khong choang, chi tho", t.choang == 0 && t.choangTho == 110, t.choang + ", " + t.choangTho));
		// đủ bước, dạng Rải
		lam(() -> dieuRa("Thiên Lôi", 0));
		cho(2);
		lam(() -> a.setPos(san().add(8, 0, -8)));
		doi("dieu: pha: set 2", 300, () -> t.ranh());
		lam(() -> kiem("dieu: buoc ra thi set vao cot ben canh", LoiDieu.rieng(t).sac.containsKey(cot[0]), LoiDieu.rieng(t).sac.keySet()));
		dieuNhao();
		lam(() -> {
			kiem("dieu: du boss lao qua cot thi choang 120", t.choang == 120 && t.choangTho == 0 && !LoiDieu.rieng(t).sac.containsKey(cot[0]), t.choang + ", tho " + t.choangTho);
			kiem("dieu: loi pha lan mot", t.cauVua != null && t.cauVua.chu().startsWith("Sét của ta"), t.cauVua);
			kiem("dieu: cot vua phong thi nguoi", LoiDieu.rieng(t).nguoi.getOrDefault(cot[0], 0) > w.getServer().getTickCount(), "");
		});
		lam(() -> dieuRa("Thiên Lôi", 0));
		doi("dieu: pha: set 3", 300, () -> t.ranh());
		lam(() -> kiem("dieu: cot dang nguoi khong nhan set", !LoiDieu.rieng(t).sac.containsKey(cot[0]), LoiDieu.rieng(t).sac.keySet()));
		// dạng Vành Khuyên: đứng yên, set xuống cột cùng cặp
		lam(() -> {
			dieuCot();
			dieuRa("Thiên Lôi", 2);
		});
		doi("dieu: pha: set 4", 300, () -> t.ranh());
		lam(() -> kiem("dieu: Vanh Khuyen dung yen, cot cung cap nhan set", t.soTrung == 0 && LoiDieu.rieng(t).sac.containsKey(cot[1]), t.soTrung + ", " + LoiDieu.rieng(t).sac.keySet()));
		// hết 25 giây thì cột hết sét
		lam(() -> {
			dieuRa("Cuồng Phong", 0);
			t.cat();
			LoiDieu.rieng(t).sac.put(cot[0], new LoiDieu.Sac(w.getServer().getTickCount() - 1, a.getUUID()));
		});
		cho(3);
		lam(() -> kiem("dieu: cot qua han thi het set", !LoiDieu.rieng(t).sac.containsKey(cot[0]), ""));
		// lần hai và lần ba
		for (int lan = 2; lan <= 3; lan++) {
			int l0 = lan;
			lam(() -> {
				dieuCot();
				LoiDieu.rieng(t).sac.put(cot[0], new LoiDieu.Sac(w.getServer().getTickCount() + LoiDieu.GIU_SET, a.getUUID()));
			});
			dieuNhao();
			lam(() -> {
				String chu = t.loiVua == null ? "im" : t.loiVua.getString();
				boolean dung = l0 == 2 ? chu.contains("Ngươi học được một trò") : chu.contains(a.getGameProfile().name() + " cứ nép") && LoiDieu.rieng(t).cheoKe;
				kiem("dieu: loi pha lan " + l0, t.choang == 120 && dung, t.choang + ", " + chu);
			});
		}
		lam(() -> dieuRa("Bổ Nhào", 0));
		cho(3);
		lam(() -> {
			Vec3 h = LoiDieu.rieng(t).lao.horizontal().normalize();
			double lech = Math.toDegrees(Math.acos(Math.clamp(h.dot(Mau.huong(t.boss.position(), dieuGoc)), -1, 1)));
			kiem("dieu: sau P3 thi Bo Nhao la Cat Cheo", Math.abs(lech - 25) < 2 && !LoiDieu.rieng(t).cheoKe, f(lech));
		});
		// cột người chơi cắm cũng tính; công tắc tắt thì không gì xảy ra
		BlockPos cam = BlockPos.containing(san().add(-10, 0.01, -10));
		lam(() -> {
			t.cat();
			w.setBlock(cam, Blocks.LIGHTNING_ROD.weathering().unaffected().defaultBlockState(), 3);
			kiem("dieu: cot nguoi choi cam duoc tinh", LoiDieu.cotQuanh(t, Vec3.atBottomCenterOf(cam), 1.5).contains(cam), "");
			w.setBlock(cam, Blocks.AIR.defaultBlockState(), 3);
			dieuCot();
			LoiDieu.rieng(t).sac.put(cot[0], new LoiDieu.Sac(w.getServer().getTickCount() + LoiDieu.GIU_SET, a.getUUID()));
			CongTac.dat("boss15.pha", false);
		});
		dieuNhao();
		lam(() -> kiem("dieu: pha tat thi cot khong lam gi, Bo Nhao nhu cu", t.choang == 110 && t.choangTho == 0, t.choang + ", " + t.choangTho));
		cho(3);
		lam(() -> kiem("dieu: san khong doi khoi nao", soKhoi() == khoi[0], soKhoi() + "/" + khoi[0]));

		// Lời Đoán và thói quen
		dieuTran(TinhKhi.THU_THE);
		lam(() -> {
			CongTac.dat("thoiquen", true);
			ThoiQuen.xoa(a.getUUID());
			for (int i = 0; i < 20; i++) ThoiQuen.ghi(a.getUUID(), "huong_ne", "trai");
			t.epDoan = true;
			t.xep.gioThu = 100000;
			dieuRa("Bổ Nhào", 0);
		});
		cho(3);
		lam(() -> {
			// a quay mặt về boss là quay về -x nên bên trái là +z
			kiem("dieu: hay ne trai thi Cat Cheo ve ben trai", LoiDieu.rieng(t).lao.z > 0.2, LoiDieu.rieng(t).lao);
			String chu = t.loiVua == null ? "im" : t.loiVua.getString();
			kiem("dieu: cau 7", chu.contains(a.getGameProfile().name() + " lại sắp né sang"), chu);
			t.xep.gioThu += 1000;
			a.setPos(dieuGoc.add(0, 0, -3));
		});
		doi("dieu: doan sai: chieu xong", 200, () -> t.dang == null);
		cho(2);
		lam(() -> kiem("dieu: ne huong khac thi nhan doan sai", t.cauVua != null && t.cauVua.chu().startsWith("Ngươi rẽ ngược gió"), t.cauVua));
		doi("dieu: doan: don", 200, () -> t.ranh());
		lam(() -> {
			t.xep.gioThu += 1000;
			dieuRa("Thiên Lôi", 1);
		});
		cho(2);
		lam(() -> {
			Vec3 h = LoiDieu.rieng(t).vong.get(1).subtract(LoiDieu.rieng(t).vong.getFirst());
			kiem("dieu: Bac Thang xep ve ben trai", h.z > 2 && Math.abs(h.x) < 1, h);
			t.cat();
			ThoiQuen.xoa(a.getUUID());
			for (int i = 0; i < 20; i++) ThoiQuen.ghi(a.getUUID(), "huong_ne", "lui");
			t.xep.gioThu += 1000;
			t.loiVua = null;
			dieuRa("Thiên Lôi", 1);
		});
		cho(2);
		lam(() -> {
			String chu = t.loiVua == null ? "im" : t.loiVua.getString();
			kiem("dieu: cau 9 dem tren muoi", chu.contains("10 nhát ngươi lùi"), chu);
			t.cat();
			t.xep.gioThu += 1000;
			t.loiVua = null;
			t.noiDoan(a, "guc_dau", "x", 3);
		});
		cho(2);
		lam(() -> {
			kiem("dieu: mot nguoi khong dung cau can hai nguoi", t.loiVua == null, t.cauVua);
			ThoiQuen.xoa(a.getUUID());
			moiNguoi(a, b);
			for (int i = 0; i < 20; i++) ThoiQuen.ghi(a.getUUID(), "khoang_cach", "xa");
		});
		cho(12);
		lam(() -> {
			t.cat();
			t.muc = b;
			t.raChieu(chieuTen("Bổ Nhào"));
			kiem("dieu: nguoi quen dung xa bi chon lam dich", t.muc == a, t.muc == b ? "b" : "a");
			t.cat();
			CongTac.dat("thoiquen", false);
			ThoiQuen.xoa(a.getUUID());
		});

		// tính khí: câu ra mắt, lượn rộng, dấu miễn
		dieuTran(TinhKhi.THU_THE);
		lam(() -> {
			Vec3 o = a.position();
			t.muc = a;
			Vec3 d = LoiDieu.doiLuon(t, o.add(8, 6.5, 0));
			LoiDieu.rieng(t).thapDen = w.getServer().getTickCount() + 100;
			Vec3 thap = LoiDieu.doiLuon(t, o.add(8, 6.5, 0));
			kiem("dieu: Troi Xa luon rong 11, sau choang thap 2 khoi", Math.abs(d.x - o.x - 11) < 0.01 && Math.abs(thap.y - d.y + 2) < 0.01, f(d.x - o.x) + ", " + f(d.y - thap.y));
			t.xep.gioThu = 100000;
			double san = Mau.nen(t, san()).y;
			Vec3 cao = san().add(0, 11, 0);
			kiem("dieu: do sau thi tu 11 khoi van thay san", Math.abs(Mau.nenSau(w, cao).y - san) < 0.01, f(Mau.nenSau(w, cao).y) + ", san " + f(san));
			kiem("dieu: boss goc giu tam do cu", Math.abs(Mau.nen(t, cao).y - cao.y) < 0.01, f(Mau.nen(t, cao).y));
		});
		Object[][] raMat = {{TinhKhi.HUNG_HANG, "Hôm nay", "[tiêu-đề]Bầu trời"}, {TinhKhi.MUU_MO, "[tiêu-đề]Cứ chạy", "Bóng ta"}, {TinhKhi.THU_THE, "Muốn chạm", "Trời còn cao"}};
		for (Object[] x : raMat) {
			thuCau(() -> {
				t.tinhKhi = (TinhKhi) x[0];
				t.noiLuc(0);
			});
			lam(() -> {
				String chu = t.cauVua == null ? "im" : t.cauVua.chu();
				kiem("dieu: cau ra mat khop " + x[0], chu.startsWith((String) x[1]) || chu.startsWith((String) x[2]), chu);
			});
		}
		lam(() -> {
			tra[1].run();
			tra[0].run();
			donTran();
		});
		cho(5);
	}

	// ---------- Bộ nhớ thói quen (công tắc thoiquen) ----------
	private void thoiQuen15() {
		boolean[] cu = new boolean[1];
		Runnable[] traLai = new Runnable[1];
		lam(() -> {
			DqBoss.LOG.info("[Thu] ===== thoiquen");
			cu[0] = CongTac.bat("thoiquen");
			traLai[0] = ThoiQuen.thuBatDau(); // sổ riêng, không đụng dữ liệu thật
			CongTac.dat("thoiquen", true);
		});
		tranKhung();
		lam(() -> {
			t.muc = a;
			t.raChieu(null);
		});
		doi("thoiquen: chieu chay het", 600, () -> t.tqChieu == null);
		lam(() -> {
			UUID u = a.getUUID();
			kiem("thoiquen: mot chieu thi khoang_cach tang dung mot mau", ThoiQuen.soMau(u, "khoang_cach") == 1, ThoiQuen.soMau(u, "khoang_cach"));
			t.ketThuc();
			t.ketThuc();
			kiem("thoiquen: ket tran thi so tran tang dung 1", ThoiQuen.soMau(u, ThoiQuen.GUC_DAU) == 1, ThoiQuen.soMau(u, ThoiQuen.GUC_DAU));
		});
		tranKhung();
		lam(() -> {
			t.muc = a;
			t.raChieu(null);
			t.datLai();
			kiem("thoiquen: dat lai vi vang khong tang so tran", ThoiQuen.soMau(a.getUUID(), ThoiQuen.GUC_DAU) == 1, ThoiQuen.soMau(a.getUUID(), ThoiQuen.GUC_DAU));
			t.ketThuc();
			ThoiQuen.xoa(a.getUUID());
			CongTac.dat("thoiquen", false);
		});
		tranKhung();
		lam(() -> {
			t.muc = a;
			t.raChieu(null);
			t.ketThuc();
			CongTac.dat("thoiquen", true); // bật lại để đọc: nếu lúc tắt có ghi thì sẽ thấy
			UUID u = a.getUUID();
			kiem("thoiquen: cong tac tat thi khong mau nao", ThoiQuen.soMau(u, "khoang_cach") == 0 && ThoiQuen.soMau(u, "do_ne") == 0 && ThoiQuen.soMau(u, ThoiQuen.GUC_DAU) == 0, ThoiQuen.soMau(u, "khoang_cach"));
			ThoiQuen.xoa(u);
		});
		doNe();
		mocThuoc();
		cuuNgay();
		lam(() -> {
			ThoiQuen.xoa(a.getUUID());
			ThoiQuen.xoa(b.getUUID());
			traLai[0].run();
			CongTac.dat("thoiquen", cu[0]);
			danSan();
			moiNguoi(a);
		});
		cho(5);
	}

	private void doNe() {
		lam(() -> {
			kiem("thoiquen: do_ne gio khien 20 tick la khien_som, 15 cung vay", "khien_som".equals(Tran.tqPhanLoai(true, true, 20, true, 0)) && "khien_som".equals(Tran.tqPhanLoai(true, true, 15, true, 0)), Tran.tqPhanLoai(true, true, 20, true, 0));
			kiem("thoiquen: do_ne gio khien 5 tick la khien_muon, 14 cung vay", "khien_muon".equals(Tran.tqPhanLoai(true, true, 5, true, 0)) && "khien_muon".equals(Tran.tqPhanLoai(true, true, 14, true, 0)), Tran.tqPhanLoai(true, true, 5, true, 0));
			kiem("thoiquen: do_ne dinh don khong khien, dung yen, khong sat thuong deu khong ghi", Tran.tqPhanLoai(true, false, 0, true, 3) == null && Tran.tqPhanLoai(false, false, 0, true, 1.4) == null && Tran.tqPhanLoai(false, false, 0, false, 3) == null, "");
			kiem("thoiquen: do_ne doi du xa khoi vung la ne", "ne".equals(Tran.tqPhanLoai(false, false, 0, true, 1.5)), Tran.tqPhanLoai(false, false, 0, true, 1.5));
		});
		chieuThu("doi 3 khoi khoi vung thi ne +1", true, false, 3, 1);
		chieuThu("dung yen dinh don khong khien thi khong mau", false, true, 0, 0);
		chieuThu("chieu khong sat thuong thi khong ne", false, false, 3, 0);
	}

	/** Chiêu thử: tick thứ 5 quét vùng quanh chỗ a đứng lúc ra chiêu, hoặc đánh thẳng a. */
	private void chieuThu(String ten, boolean vung, boolean danhA, double doi, int mong) {
		tranKhung();
		lam(() -> {
			t.cat();
			ThoiQuen.xoa(a.getUUID());
			a.quen();
			t.raChieu(Chieu.dung("Chiêu Thử", 1, tr -> {
				Vec3 dau = a.position();
				return k -> {
					if (k == 5 && vung) tr.trong(dau, 1);
					if (k == 5 && danhA) tr.danh(a, 1, true);
					return k < 5;
				};
			}));
			a.setPos(a.position().add(doi, 0, 0));
		});
		doi("thoiquen: " + ten + " (het chieu)", 200, () -> t.tqChieu == null);
		lam(() -> {
			double tong = ThoiQuen.soMau(a.getUUID(), "do_ne"), ne = ThoiQuen.soMau(a.getUUID(), "do_ne", "ne");
			kiem("thoiquen: " + ten, tong == mong && ne == mong, ne + "/" + tong);
		});
	}

	private void mocThuoc() {
		tranKhung();
		lam(() -> {
			UUID u = a.getUUID();
			ThoiQuen.xoa(u);
			DqBoss.uongXong(a, new ItemStack(Items.GOLDEN_APPLE), 14);
			kiem("thoiquen: moc_thuoc an tao vang o 7 tim ghi t6", ThoiQuen.soMau(u, "moc_thuoc", "t6") == 1, ThoiQuen.soMau(u, "moc_thuoc"));
			DqBoss.uongXong(a, net.minecraft.world.item.alchemy.PotionContents.createItemStack(Items.POTION, net.minecraft.world.item.alchemy.Potions.HEALING), 14);
			kiem("thoiquen: moc_thuoc uong thuoc cung ghi", ThoiQuen.soMau(u, "moc_thuoc", "t6") == 2, ThoiQuen.soMau(u, "moc_thuoc"));
			DqBoss.uongXong(a, new ItemStack(Items.BREAD), 14);
			DqBoss.uongXong(a, net.minecraft.world.item.alchemy.PotionContents.createItemStack(Items.POTION, net.minecraft.world.item.alchemy.Potions.WATER), 14);
			kiem("thoiquen: moc_thuoc banh mi va chai nuoc khong ghi", ThoiQuen.soMau(u, "moc_thuoc") == 2, ThoiQuen.soMau(u, "moc_thuoc"));
			CongTac.dat("thoiquen", false);
			DqBoss.uongXong(a, new ItemStack(Items.GOLDEN_APPLE), 14);
			CongTac.dat("thoiquen", true);
			kiem("thoiquen: moc_thuoc cong tac tat khong ghi", ThoiQuen.soMau(u, "moc_thuoc") == 2, ThoiQuen.soMau(u, "moc_thuoc"));
			t.ketThuc();
			double truoc = ThoiQuen.soMau(u, "moc_thuoc");
			DqBoss.uongXong(a, new ItemStack(Items.GOLDEN_APPLE), 14);
			kiem("thoiquen: moc_thuoc ngoai tran khong ghi", ThoiQuen.soMau(u, "moc_thuoc") == truoc, ThoiQuen.soMau(u, "moc_thuoc"));
		});
	}

	private void cuuNgay() {
		lam(() -> {
			List.copyOf(SoTran.dang.values()).forEach(Tran::ketThuc);
			danSan();
			moiNguoi(a, b);
			goiMoi(LoaiBoss.MOC_TINH);
		});
		cho(12);
		cuuThu("co", 5);
		cho(12); // một nhịp để trận thấy b đã dậy
		cuuThu("khong", 10);
		lam(() -> {
			t.ketThuc();
			ra(b);
		});
		tranKhung();
		lam(() -> {
			ThoiQuen.xoa(a.getUUID());
			kiem("thoiquen: cuu_ngay may thu danh guc duoc", Guc.ep(a, true), "");
			t.tqNga(a);
		});
		cho(110);
		lam(() -> {
			kiem("thoiquen: cuu_ngay tran mot nguoi khong ghi", ThoiQuen.soMau(a.getUUID(), "cuu_ngay") == 0, ThoiQuen.soMau(a.getUUID(), "cuu_ngay"));
			Guc.ep(a, false);
			t.ketThuc();
		});
	}

	/** b gục; a đang cách 10 khối, sau đó đứng cách b sauCach khối. */
	private void cuuThu(String mong, double sauCach) {
		lam(() -> {
			ThoiQuen.xoa(a.getUUID());
			a.setPos(b.position().add(10, 0, 0));
			kiem("thoiquen: cuu_ngay may thu danh guc duoc", Guc.ep(b, true), "");
			t.tqNga(b);
			a.setPos(b.position().add(sauCach, 0, 0));
		});
		doi("thoiquen: cuu_ngay " + mong + " (het han)", 160, () -> ThoiQuen.soMau(a.getUUID(), "cuu_ngay") > 0);
		lam(() -> {
			kiem("thoiquen: cuu_ngay cach nguoi guc " + (int) sauCach + " khoi thi " + mong, ThoiQuen.soMau(a.getUUID(), "cuu_ngay", mong) == 1, ThoiQuen.soMau(a.getUUID(), "cuu_ngay", mong));
			Guc.ep(b, false);
		});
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
