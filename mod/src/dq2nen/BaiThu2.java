package dq2nen;

import com.mojang.brigadier.CommandDispatcher;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.Logger;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Property;

/**
 * Bài tự kiểm trong game, chỉ có trên máy thử: /dq20 thu [tên]. Mỗi hệ đăng ký một bài bằng BaiThu2.dang trong dangKy().
 * Log: "[Thu] DAT  tên: ý (thấy)", "[Thu] HONG ...", cuối cùng "[Thu] TONG: N dat, M hong". Bước lỗi thì bỏ phần còn lại của bài, vẫn chạy phần dọn.
 * Mỗi lượt có đúng một dòng TONG, kể cả khi bước ném lỗi, quá hạn hay server dừng giữa bài. Bài im mười giây thì khung in "[Thu] dang chay ...":
 * im lâu hơn thế nghĩa là nhịp server đang đứng, không phải bài đang chờ. /dq20 tinhtrang nói bài đang ở bước nào.
 */
public final class BaiThu2 {
	public static final boolean MAY_THU = "local-test-token-000000".equals(System.getenv("BRIDGE_TOKEN"));
	private static final Map<String, Consumer<Bai>> BAI = new TreeMap<>();
	static final Deque<Bai> HANG = new ArrayDeque<>();
	/** Log im chừng này (nano giây) thì nhắc một dòng. */
	static final long IM = 10_000_000_000L;
	private static int dat;
	private static int hong;
	/** Lúc dòng [Thu] gần nhất ra log, của khung hay của riêng bài. */
	private static volatile long lucIn;
	/** Ba đòn gần nhất của mỗi người trong lượt này, để lúc chết nói được bị gì trước đó. */
	private static final Map<UUID, Deque<String>> DON = new HashMap<>();

	public interface Viec {
		void chay() throws Exception;
	}

	private record Buoc(String ten, int han, BooleanSupplier doi, Viec viec) {}

	/** Một bài đang soạn: các bước chạy lần lượt, mỗi bước một tick. */
	public static final class Bai {
		public final MinecraftServer s;
		private final String ten;
		private final Deque<Buoc> buoc = new ArrayDeque<>();
		private final List<Viec> don = new ArrayList<>();
		private int cho;
		private int daXong;
		private int tick;

		Bai(MinecraftServer s, String ten) {
			this.s = s;
			this.ten = ten;
		}

		public void lam(Viec v) {
			buoc.add(new Buoc("", 0, null, v));
		}

		/** Đợi tới khi đúng, quá han tick thì bài hỏng. */
		public void doi(String y, int han, BooleanSupplier dung) {
			buoc.add(new Buoc(y, han, dung, null));
		}

		public void nghi(int tick) {
			int[] n = {0};
			doi("nghi " + tick, tick + 5, () -> ++n[0] >= tick);
		}

		/** Luôn chạy khi bài xong hoặc hỏng. */
		public void don(Viec v) {
			don.add(v);
		}

		public void kiem(String y, boolean dung, Object thay) {
			if (dung) dat++;
			else hong++;
			if (dung) Khoi2.LOG.info("[Thu] DAT  {}: {} ({})", ten, y, thay);
			else Khoi2.LOG.error("[Thu] HONG {}: {} ({})", ten, y, thay);
		}

		public void lenh(String l) {
			s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(), l);
		}

		/** Gọi một người giả của Carpet; người ấy có mặt sau vài tick, lấy bằng nguoi(ten). Tự thoát khi dọn. */
		public void goiNguoi(String tenNguoi) {
			lam(() -> lenh("player " + tenNguoi + " spawn"));
			doi("nguoi gia " + tenNguoi + " vao", 200, () -> nguoi(tenNguoi) != null);
			don(() -> lenh("player " + tenNguoi + " kill"));
		}

		public ServerPlayer nguoi(String tenNguoi) {
			return s.getPlayerList().getPlayerByName(tenNguoi);
		}

		/** Bài đang đứng ở đâu. Không viết chữ DAT, HONG hay dòng tổng ở đây: bộ chạy máy thử đếm phép kiểm và nhận ra bài xong bằng các chữ ấy. */
		private String cho() {
			Buoc b = buoc.peek();
			return ten + ": buoc " + (daXong + 1) + (b == null || b.doi == null ? "" : " " + b.ten + " (" + cho + "/" + b.han + ")")
				+ ", da " + tick + " tick, " + dat + "/" + hong + " toi gio";
		}

		/** true: bài đã xong. */
		private boolean nhip() {
			tick++;
			try {
				Buoc b = buoc.peek();
				if (b != null) {
					if (b.viec != null) b.viec.chay();
					else if (!b.doi.getAsBoolean()) {
						if (++cho < b.han) return false;
						kiem("qua han " + b.han + " tick: " + b.ten, false, "");
						buoc.clear();
					}
					cho = 0;
					daXong++;
					buoc.poll();
				}
			} catch (Throwable e) { // cả AssertionError, StackOverflowError: lọt ra ngoài thì sập server, mất dòng tổng và phần dọn
				hong++;
				Khoi2.LOG.error("[Thu] HONG {}: nem loi", ten, e);
				buoc.clear();
			}
			if (!buoc.isEmpty()) return false;
			donHet();
			return true;
		}

		private void donHet() {
			for (int i = 0; i < don.size(); i++) { // việc dọn có thể đăng ký thêm việc dọn
				try {
					don.get(i).chay();
				} catch (Throwable e) {
					Khoi2.LOG.error("[Thu] {} don loi", ten, e);
				}
			}
		}
	}

	/**
	 * Ghi lại lúc có dòng [Thu], kể cả dòng bài tự in. Chỉ được gắn vào logger gốc: gắn vào "dq2" thì log4j dựng cho nó một cấu hình riêng
	 * additive=false và mọi dòng của mod không còn ra log server nữa.
	 */
	private static final class NgheThu extends AbstractAppender {
		static final NgheThu MOT = new NgheThu();

		private NgheThu() {
			super("dq2-khung-thu", null, null, true, Property.EMPTY_ARRAY);
			start();
		}

		@Override
		public void append(LogEvent e) {
			if (e.getMessage().getFormattedMessage().startsWith("[Thu]")) lucIn = System.nanoTime();
		}

		static void mac(boolean vao) {
			if (!(LogManager.getRootLogger() instanceof Logger goc)) return;
			goc.removeAppender(MOT);
			if (vao) goc.addAppender(MOT);
		}
	}

	private BaiThu2() {}

	public static void dang(String ten, Consumer<Bai> soan) {
		if (MAY_THU && BAI.putIfAbsent(ten, soan) != null) throw new IllegalStateException("bai thu dang ky hai lan: " + ten);
	}

	/** Xếp hàng một bài (ten) hoặc mọi bài (ten null); bài chạy từ nhịp sau. Đang chạy dở thì không nhận thêm. */
	private static int hen(CommandSourceStack n, String ten) {
		if (!HANG.isEmpty()) {
			Khoi2.LOG.error("[Thu] HONG {}: dang co bai chay do, chua nhan luot moi", ten == null ? "tat ca" : ten);
			return 0;
		}
		moLuot();
		BAI.forEach((t, soan) -> {
			if (ten != null && !t.equals(ten)) return;
			Bai b = new Bai(n.getServer(), t);
			b.lam(() -> soan.accept(b));
			HANG.add(b);
		});
		if (HANG.isEmpty()) {
			hong++;
			Khoi2.LOG.error("[Thu] HONG {}: khong co bai nao ten nay", ten);
			dongLuot();
		}
		Lenh2.tra(n, "da hen " + HANG.size() + " bai, xem log [Thu]");
		return 1;
	}

	static void moLuot() {
		dat = 0;
		hong = 0;
		DON.clear();
		lucIn = System.nanoTime();
		NgheThu.mac(true);
	}

	private static void dongLuot() {
		NgheThu.mac(false);
		Khoi2.LOG.info("[Thu] TONG: {} dat, {} hong", dat, hong);
	}

	/** Cuối mỗi tick. */
	static void nhip(long nay) {
		Bai b = HANG.peek();
		if (b == null) return;
		if (b.nhip()) {
			HANG.poll();
			if (HANG.isEmpty()) dongLuot();
		} else if (nay - lucIn >= IM) {
			lucIn = nay;
			Khoi2.LOG.info("[Thu] dang chay {}", b.cho());
		}
	}

	/** Server dừng (kể cả vì sập) khi lượt chưa xong: không còn tick nào nữa nên dọn và chốt sổ ngay. */
	static void dungGiuaChung() {
		Bai b = HANG.poll();
		if (b == null) return;
		hong++;
		Khoi2.LOG.error("[Thu] HONG {}: server dung giua bai, dang o {}", b.ten, b.cho());
		b.donHet();
		if (!HANG.isEmpty()) Khoi2.LOG.info("[Thu] BO QUA vi server dung: {}", tenHang());
		HANG.clear();
		dongLuot();
	}

	/**
	 * Người chết giữa bài thì in ngay ai, vì đòn gì, ở đâu. Dòng "X died" của game không nói được: Carpet đọc lời báo tử sau khi game đã xoá sổ đòn,
	 * nên chết kiểu gì cũng ra đúng câu ấy.
	 */
	private static void nguoiChet(ServerPlayer p, DamageSource s) {
		baoChet(p.getUUID(), p.getName().getString(), ta(s), "o " + diem(p) + " " + p.level().dimension().identifier() + " (day the gioi " + p.level().getMinY() + "), kieu choi " + p.gameMode().getName()
			+ ", dang bay " + p.getAbilities().flying + ", khong trong luc " + p.isNoGravity() + ", vao game " + p.tickCount + " tick");
	}

	static void baoChet(UUID u, String ten, String don, String canh) {
		Bai b = HANG.peek();
		if (b == null) return;
		Deque<String> truoc = DON.remove(u);
		Khoi2.LOG.info("[Thu] GHI CHU {} chet vi {}, {}; don truoc do: {}; bai {}", ten, don, canh, truoc == null ? "khong co" : String.join(" | ", truoc), b.cho());
	}

	static void nhoDon(UUID u, String don) {
		if (HANG.isEmpty()) return;
		Deque<String> ds = DON.computeIfAbsent(u, x -> new ArrayDeque<>());
		if (ds.size() >= 3) ds.poll();
		ds.add(don);
	}

	private static String ta(DamageSource s) {
		String loai = s.typeHolder().unwrapKey().map(k -> k.identifier().toString()).orElse(s.getMsgId());
		Entity ke = s.getEntity(), vat = s.getDirectEntity();
		return loai + (ke == null ? ", khong co ke danh" : ", ke danh " + ke.getName().getString() + " o " + diem(ke)) + (vat == null || vat == ke ? "" : ", qua " + vat.getName().getString());
	}

	private static String diem(Entity e) {
		return Math.round(e.getX() * 10) / 10.0 + " " + Math.round(e.getY() * 10) / 10.0 + " " + Math.round(e.getZ() * 10) / 10.0;
	}

	private static List<String> tenHang() {
		return HANG.stream().map(x -> x.ten).toList();
	}

	/** Dòng về bài thử trong /dq20 tinhtrang. */
	static String tinhTrang() {
		Bai b = HANG.peek();
		if (b == null) return "Bài thử: không bài nào đang chạy, lượt gần nhất " + dat + " đạt, " + hong + " hỏng.";
		return "Bài thử đang chạy: " + b.cho() + ", log im " + (System.nanoTime() - lucIn) / 1_000_000_000L + " giây. Hàng chờ: " + tenHang().subList(1, HANG.size());
	}

	static void dangKy() {
		if (!MAY_THU) return;
		dang("nen", b -> b.lam(() -> {
			b.kiem("khong he nao hong", Khoi2.HONG.isEmpty(), Khoi2.HONG);
			b.kiem("khoa la thi tat", !Bat.co("khong.co.khoa.nay"), "");
			var w = b.s.overworld();
			var heo = net.minecraft.world.entity.EntityTypes.PIG.create(w, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
			LopDon.mixinDaAp = false;
			heo.hurtServer(w, w.damageSources().generic(), 1);
			b.kiem("don danh nao cung di qua LopDon", LopDon.mixinDaAp, "");
			b.kiem("doc duoc don cuoi trong khung bat tu", heo instanceof dq2nen.mixin.LivingEntity2Accessor x && x.dq2$lastHurt() > 0, heo.damageCooldownTime);
			var o = new net.minecraft.core.BlockPos(8, 250, 8);
			var chu = java.util.UUID.randomUUID();
			w.getChunk(o);
			b.don(() -> KhoiTam.go(chu));
			b.kiem("dat duoc khoi tam", KhoiTam.dat(w, o, net.minecraft.world.level.block.Blocks.GLOWSTONE.defaultBlockState(), 200, chu), w.getBlockState(o));
			b.kiem("pit tong khong day duoc khoi tam", !net.minecraft.world.level.block.piston.PistonBaseBlock.isPushable(w.getBlockState(o), w, o,
				net.minecraft.core.Direction.EAST, true, net.minecraft.core.Direction.EAST), "");
			w.explode(null, 8.5, 251.5, 8.5, 3, net.minecraft.world.level.Level.ExplosionInteraction.BLOCK);
			b.kiem("no khong pha khoi tam", w.getBlockState(o).is(net.minecraft.world.level.block.Blocks.GLOWSTONE), w.getBlockState(o));
			KhoiTam.go(chu);
			b.kiem("tra lai o trong", w.getBlockState(o).isAir(), w.getBlockState(o));
			var kinh = net.minecraft.world.level.block.Blocks.GLOWSTONE.defaultBlockState();
			KhoiTam.dat(w, o, kinh, 200, chu);
			b.kiem("o thuong: bi dao van dung", KhoiTam.dao(w, o) && w.getBlockState(o).equals(kinh), w.getBlockState(o));
			KhoiTam.go(chu);
			KhoiTam.dat(w, o, kinh, 200, chu, true);
			boolean chan = KhoiTam.dao(w, o);
			int roi = w.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(o).inflate(3)).size();
			b.kiem("o cho dao: dao xong ve o cu, khong roi mon", chan && w.getBlockState(o).isAir() && roi == 0, w.getBlockState(o) + ", roi " + roi);
			b.kiem("o khong phai khoi tam thi khong chan dao", !KhoiTam.dao(w, o), "");
			w.setBlock(o, kinh, 2);
			java.util.function.BiPredicate<net.minecraft.server.level.ServerLevel, net.minecraft.core.BlockPos> giu = (l, x) -> l == w && x.equals(o);
			b.don(() -> {
				Noi.CHAN_NO.remove(giu);
				w.setBlock(o, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
			});
			Noi.CHAN_NO.add(giu);
			w.explode(null, 8.5, 251.5, 8.5, 3, net.minecraft.world.level.Level.ExplosionInteraction.BLOCK);
			b.kiem("CHAN_NO giu duoc khoi", w.getBlockState(o).equals(kinh), w.getBlockState(o));
			Noi.CHAN_NO.remove(giu);
			w.explode(null, 8.5, 251.5, 8.5, 3, net.minecraft.world.level.Level.ExplosionInteraction.BLOCK);
			b.kiem("thoi giu thi no pha nhu thuong", !w.getBlockState(o).equals(kinh), w.getBlockState(o));
			// không đặt vào thế giới: chỉ hỏi đường phễu đưa món vào, không để lò chạy
			var rong = net.minecraft.core.BlockPos.ZERO;
			var may = List.of(new net.minecraft.world.level.block.entity.FurnaceBlockEntity(rong, net.minecraft.world.level.block.Blocks.FURNACE.defaultBlockState()),
				new net.minecraft.world.level.block.entity.CrafterBlockEntity(rong, net.minecraft.world.level.block.Blocks.CRAFTER.defaultBlockState()));
			for (net.minecraft.world.Container m : may) {
				var mon = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BLAZE_ROD);
				var dq2 = new net.minecraft.nbt.CompoundTag();
				dq2.putString("m", "bai_thu");
				var goc = new net.minecraft.nbt.CompoundTag();
				goc.put("dq2", dq2);
				mon.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(goc));
				String may1 = m.getClass().getSimpleName();
				b.kiem("pheu khong dua duoc mon 2.0 vao " + may1, net.minecraft.world.level.block.entity.HopperBlockEntity.addItem(null, m, mon, null).getCount() == 1 && m.isEmpty(), m.isEmpty());
				b.kiem("pheu van dua duoc do thuong vao " + may1, net.minecraft.world.level.block.entity.HopperBlockEntity.addItem(null, m,
					new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BLAZE_ROD), null).isEmpty() && !m.isEmpty(), m.isEmpty());
			}
		}));
		dang("nen-don", b -> {
			b.goiNguoi("ThuNenDon");
			b.lam(() -> {
				ServerPlayer p = b.nguoi("ThuNenDon");
				var w = p.level();
				var z = net.minecraft.world.entity.EntityTypes.ZOMBIE.create(w, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
				b.don(z::discard);
				z.setPos(p.position().add(2, 0, 0));
				z.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(200);
				z.setHealth(200);
				w.addFreshEntity(z);
				var dau = z.getDeltaMovement();
				int trung = 0;
				for (int i = 0; i < 3; i++) if (GayDon.don(p, z, 5)) trung++;
				b.kiem("ba nhip deu an", trung == 3 && z.getHealth() < 200, trung + ", con " + z.getHealth() + " mau");
				b.kiem("don chieu khong tu hat muc tieu", z.getDeltaMovement().equals(dau), z.getDeltaMovement());
				int[] ha = {0};
				Nhip2.HaQuai nghe = (q, e, s) -> ha[0]++;
				Nhip2.HA_QUAI.add(nghe);
				b.don(() -> Nhip2.HA_QUAI.remove(nghe));
				// Mod tính lại đòn cận chiến theo sức đánh của người đánh thì con số truyền vào không còn nghĩa: hạ máu trước để nhát này chắc chắn kết liễu.
				z.setHealth(0.01f);
				z.hurtServer(w, w.damageSources().playerAttack(p), 100000);
				b.kiem("ha zombie thi bao HA_QUAI", !z.isAlive() && ha[0] == 1, ha[0] + ", zombie con song " + z.isAlive() + ", mau " + z.getHealth());
				var bo = net.minecraft.world.entity.EntityTypes.COW.create(w, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
				b.don(bo::discard);
				bo.setPos(p.position().add(2, 0, 0));
				w.addFreshEntity(bo);
				bo.setHealth(0.01f);
				bo.hurtServer(w, w.damageSources().playerAttack(p), 100000);
				b.kiem("ha bo thi khong bao HA_QUAI", !bo.isAlive() && ha[0] == 1, ha[0] + ", bo con song " + bo.isAlive() + ", mau " + bo.getHealth());
			});
		});
		Lenh2.dang("thu", (n, a) -> hen(n, a.length > 0 ? a[0] : null));
		// Bộ chạy máy thử gọi mỗi bộ bằng một lệnh liền không dấu cách: dq20-thu (mọi bài) và dq20-thu-<tên bài>.
		CommandRegistrationCallback.EVENT.register((d, r, moi) -> {
			d.register(Commands.literal("dq20-thu").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS)).executes(c -> hen(c.getSource(), null)));
			for (String ten : BAI.keySet()) {
				d.register(Commands.literal("dq20-thu-" + ten).requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS)).executes(c -> hen(c.getSource(), ten)));
			}
			themTinhTrang(d);
		});
		ServerLivingEntityEvents.AFTER_DAMAGE.register((e, s, goc, nhan, chan) -> {
			if (e instanceof ServerPlayer p && !HANG.isEmpty()) nhoDon(p.getUUID(), ta(s) + ", " + nhan + ", con " + p.getHealth() + " mau, luc " + p.tickCount);
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((e, s) -> {
			if (e instanceof ServerPlayer p) nguoiChet(p, s);
		});
		ServerTickEvents.END_SERVER_TICK.register(s -> nhip(System.nanoTime()));
		ServerLifecycleEvents.SERVER_STOPPING.register(s -> dungGiuaChung());
	}

	/**
	 * Nối thêm một dòng về bài thử vào cuối /dq20 tinhtrang. Lệnh ấy của Lenh2 đã dựng trước (Lenh2.dangKy chạy trước dangKy ở đây); brigadier gộp nút
	 * cùng tên và lấy hàm mới, nên hàm mới gọi lại hàm cũ rồi mới in phần của mình.
	 */
	static void themTinhTrang(CommandDispatcher<CommandSourceStack> d) {
		var nut = d.findNode(List.of("dq20", "tinhtrang"));
		if (nut == null || nut.getCommand() == null) {
			Khoi2.LOG.error("[2.0] khong thay lenh dq20 tinhtrang de noi them phan bai thu");
			return;
		}
		var cu = nut.getCommand();
		d.register(Commands.literal("dq20").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS)).then(Commands.literal("tinhtrang").executes(c -> {
			int ra = cu.run(c);
			Lenh2.tra(c.getSource(), tinhTrang());
			return ra;
		})));
	}
}
