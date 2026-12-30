package dq2vukhi;

import com.google.gson.JsonObject;
import dq2nen.BaiThu2;
import dq2nen.Bat;
import dq2nen.GayDon;
import dq2nen.Goi2;
import dq2nen.Kho2;
import dq2nen.Khoi2;
import dq2nen.Mon2;
import dq2nen.NguyenLieu;
import dq2nen.Nhip2;
import dq2nen.Noi;
import dq2nen.Qua2;
import dq2nen.So2;
import dq2nen.SoTG;
import dq2nen.loi.Json2;
import dqboss.RaidApi;
import dqchung.CongTac;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.LenhChoi;
import io.netty.channel.ChannelFutureListener;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.Container;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Property;
import org.jspecify.annotations.Nullable;

/**
 * Bài tự kiểm trong game "mon-1" (máy thử: dq20-thu-mon-1): dòng 1 tới 14 của bảng 3A trong can-thu-trong-game.md.
 * Mỗi dòng tự đứng: dòng này lỗi hay quá hạn thì bỏ phần còn lại của nó, dòng sau vẫn chạy. Sàn thử là một tấm kính trên cao, xong thì trả lại.
 */
public final class Thu2A implements Goi2 {
	private static final String A = "ThuMon1A", B = "ThuMon1B";
	/** Khoá cha đứng trước khoá con: cha tắt thì con luôn đọc ra tắt. */
	private static final List<String> CAN_BAT = List.of("nd", "nd.vukhi", "nd.congcu", "nd.boss", "bac", "bac.khac", "so2");
	/** Hệ khác nhân thêm vào sát thương: tắt trong lúc đo. */
	private static final List<String> CAN_TAT = List.of("uyhiep", "vai", "cc");
	private static final int SAN = 24, CAO = 200, HAN_BOSS = 2400;

	@Override
	public void dangKy() {
		BaiThu2.dang("mon-1", b -> new Luot(b).soan());
	}

	// ---------- phần tính ----------

	/** Số sau luôn lớn hơn số trước, và mọi số đều dương. */
	static boolean tangDeu(double[] ds) {
		for (int i = 0; i < ds.length; i++) if (!(ds[i] > 0) || i > 0 && !(ds[i] > ds[i - 1])) return false;
		return ds.length > 0;
	}

	static boolean gan(double a, double b, double lech) {
		return Math.abs(a - b) <= Math.abs(b) * lech;
	}

	/** Số đầu tiên bắt được trong câu gần nhất khớp mẫu, -1 khi không có. */
	static int soTrong(Iterable<String> ds, Pattern mau) {
		int ra = -1;
		for (String c : ds) {
			Matcher m = mau.matcher(c);
			if (m.find()) ra = Integer.parseInt(m.group(1));
		}
		return ra;
	}

	static String so(double v) {
		return String.format(Locale.ROOT, "%.2f", v);
	}

	static String so(double[] ds) {
		return String.join(" ", Arrays.stream(ds).mapToObj(Thu2A::so).toList());
	}

	// ---------- nghe chữ và nghe log ----------

	/** Thay đường gửi gói của người giả để đọc được chữ gửi cho họ; người giả không có máy nào ở đầu kia nên bỏ gói là vô hại. */
	private static final class Kenh extends ServerGamePacketListenerImpl {
		private final List<String> chu = new ArrayList<>();
		private final ServerGamePacketListenerImpl cu;

		private Kenh(ServerPlayer p, ServerGamePacketListenerImpl cu) {
			super(p.level().getServer(), new Connection(PacketFlow.SERVERBOUND), p, CommonListenerCookie.createInitial(p.getGameProfile(), false));
			this.cu = cu;
		}

		static @Nullable Kenh gan(ServerPlayer p) {
			ServerGamePacketListenerImpl cu = p.connection;
			try {
				return new Kenh(p, cu);
			} catch (RuntimeException | LinkageError e) {
				p.connection = cu;
				Khoi2.LOG.warn("[Thu] khong nghe duoc chu gui nguoi gia", e);
				return null;
			}
		}

		void tra() {
			if (player.connection == this) player.connection = cu;
		}

		@Override
		public void send(Packet<?> g) {
			// hàm tạo của lớp cha có thể gửi gói trước khi chu được dựng
			if (chu != null && g instanceof ClientboundSystemChatPacket c) chu.add(c.content().getString());
		}

		@Override
		public void send(Packet<?> g, @Nullable ChannelFutureListener xong) {
			send(g);
		}
	}

	/** Giữ các dòng WARN, ERROR của 2.0; được gọi từ nhiều luồng. */
	private static final class NgheLog extends AbstractAppender {
		private final Queue<String> ds = new ConcurrentLinkedQueue<>();

		NgheLog() {
			super("thu-mon-1", null, null, true, Property.EMPTY_ARRAY);
		}

		@Override
		public void append(LogEvent e) {
			if (!e.getLevel().isMoreSpecificThan(Level.WARN) || ds.size() > 400) return;
			String chu = e.getMessage().getFormattedMessage();
			if (chu.contains("[Thu]")) return;
			boolean cua = "dq2".equals(e.getLoggerName());
			Throwable t = e.getThrown();
			if (t != null) for (StackTraceElement x : t.getStackTrace()) cua |= x.getClassName().startsWith("dq2");
			if (cua) ds.add(e.getLevel() + " " + chu + (t == null ? "" : " | " + t));
		}
	}

	// ---------- một lượt chạy ----------

	private static final class Luot {
		private final BaiThu2.Bai b;
		private final ServerLevel w;
		private final Map<BlockPos, BlockState> khoiCu = new LinkedHashMap<>();
		private final Map<String, Boolean> khoaCu = new LinkedHashMap<>();
		private final List<Entity> con = new ArrayList<>();
		/** Các dòng đã hỏng: bước còn lại của dòng ấy bị bỏ qua. */
		private final Set<String> hong = new HashSet<>();
		private final NgheLog log = new NgheLog();
		private final NhacCho nhac = new NhacCho();
		private @Nullable Kenh kenh;
		private @Nullable Vec3 tam;
		private Difficulty kho;
		// chỗ nhớ giữa các bước của một dòng
		private ItemStack mon = ItemStack.EMPTY;
		private LivingEntity bia, bia2, bia3;
		private long seri;
		private final double[] s = new double[12];

		Luot(BaiThu2.Bai b) {
			this.b = b;
			w = b.s.overworld();
			kho = w.getDifficulty();
		}

		void soan() {
			b.don(() -> {
				if (LogManager.getRootLogger() instanceof org.apache.logging.log4j.core.Logger g) g.removeAppender(log);
				log.stop();
			});
			b.don(this::thoiNghe);
			b.don(() -> donNguoi(b.nguoi(A)));
			b.don(() -> donNguoi(b.nguoi(B)));
			b.don(this::donVat);
			b.don(this::donKhoi);
			b.don(() -> {
				List<String> k = new ArrayList<>(khoaCu.keySet());
				for (String x : k.reversed()) CongTac.dat(x, khoaCu.get(x));
			});
			b.don(() -> b.s.setDifficulty(kho, true));
			b.don(() -> b.lenh("player " + A + " kill"));
			b.don(() -> b.lenh("player " + B + " kill"));
			for (String k : CAN_TAT) {
				khoaCu.put(k, Bat.co(k));
				CongTac.dat(k, false);
			}
			for (String k : CAN_BAT) {
				khoaCu.put(k, Bat.co(k));
				CongTac.dat(k, true);
			}
			if (kho == Difficulty.PEACEFUL) b.s.setDifficulty(Difficulty.NORMAL, true);
			if (LogManager.getRootLogger() instanceof org.apache.logging.log4j.core.Logger g) {
				log.start();
				g.addAppender(log);
			}
			soanDong("3A-1", this::moiMon);
			soanDong("3A-2", this::trungSeri);
			soanDong("3A-3", this::tram);
			soanDong("3A-4", this::lenBac);
			soanDong("3A-5", this::tuiDay);
			soanDong("3A-6", this::phanGiai);
			soanDong("3A-7", this::soLo);
			soanDong("3A-8", this::monDaPhong);
			soanDong("3A-9", this::banCung);
			soanDong("3A-11", this::chiuDon);
			soanDong("3A-12", this::vongHoi);
			soanDong("3A-13", this::dongDau);
			soanDong("3A-14", this::noVaChia);
			soanDong("3A-10", this::thuLua); // dòng 10 để cuối: trận boss dài nhất và xáo sàn nhiều nhất
		}

		// ---- khung bước ----

		/** Soạn các bước của một dòng. Dữ liệu thiếu làm hỏng lúc soạn thì chỉ dòng ấy hỏng. */
		private void soanDong(String ma, Runnable viec) {
			try {
				viec.run();
			} catch (RuntimeException | LinkageError e) {
				nem(ma, e);
			}
		}

		private void lam(String ma, BaiThu2.Viec v) {
			b.lam(() -> {
				if (hong.contains(ma)) return;
				try {
					v.chay();
				} catch (Exception | LinkageError e) {
					nem(ma, e);
				}
			});
		}

		private void nem(String ma, Throwable e) {
			hong.add(ma);
			b.kiem(ma + " chay khong loi", false, e);
			Khoi2.LOG.error("[Thu] {} nem loi", ma, e);
		}

		/** Đợi tới khi đúng; quá hạn thì dòng này hỏng, dòng sau vẫn chạy. */
		private void doi(String ma, String y, int han, BooleanSupplier dung) {
			int[] n = {0};
			b.doi(ma + " " + y, han + 5, () -> {
				if (hong.contains(ma)) return true;
				try {
					if (dung.getAsBoolean()) return true;
				} catch (RuntimeException | LinkageError e) {
					nem(ma, e);
					return true;
				}
				nhac.cho(ma + " " + y, n[0], han);
				if (++n[0] < han) return false;
				hong.add(ma);
				b.kiem(ma + " " + y + " trong han", false, han + " tick");
				return true;
			});
		}

		private void nghi(String ma, int tick) {
			int[] n = {0};
			doi(ma, "nghi", tick + 5, () -> ++n[0] >= tick);
		}

		/** Nghỉ đủ 25 tick và hơn một giây thật: hạn 5 lần bấm mỗi giây tính theo đồng hồ thật, mà máy đang chạy bù thì 25 tick ngắn hơn một giây. */
		private void nghiBam(String ma) {
			int[] n = {0};
			long[] tu = {0};
			doi(ma, "nghi giua hai dot bam", 600, () -> {
				if (n[0]++ == 0) tu[0] = System.nanoTime();
				return n[0] > 25 && System.nanoTime() - tu[0] > 1_100_000_000L;
			});
		}

		private void ghi(String ma, String chu) {
			Khoi2.LOG.info("[Thu] GHI CHU {}: {}", ma, chu);
		}

		private void boQua(String ma, String vi) {
			Khoi2.LOG.info("[Thu] BO QUA {}: {}", ma, vi);
		}

		private ServerPlayer p() {
			return b.nguoi(A);
		}

		/** Gọi người giả vào (nếu chưa có) và đợi họ có mặt. */
		private void vao(String ma, String ten) {
			lam(ma, () -> {
				if (b.nguoi(ten) == null) b.lenh("player " + ten + " spawn");
			});
			doi(ma, "nguoi gia " + ten + " vao", 200, () -> b.nguoi(ten) != null);
			nghi(ma, 5);
			// người vừa vào không ăn đòn nào cho tới khi game coi máy của họ đã tải xong (chừng 3 giây)
			int[] n = {0};
			doi(ma, "nguoi gia " + ten + " tai xong", 150, () -> b.nguoi(ten).connection.hasClientLoaded() || ++n[0] > 120);
			lam(ma, () -> dungNguoi(b.nguoi(ten)));
			nghi(ma, 2);
		}

		/** Mở đầu một dòng: người giả có mặt ở giữa sàn, túi trống, không còn gì của dòng trước. */
		private void dau(String ma) {
			lam(ma, () -> {
				thoiNghe();
				donVat();
			});
			vao(ma, A);
			lam(ma, () -> {
				donQuai(); // con được nạp lại cùng chunk lúc người vừa vào thì donVat ở trên chưa thấy
				p().getInventory().clearContent();
				p().getInventory().setSelectedSlot(0);
			});
		}

		private void dungNguoi(ServerPlayer p) {
			if (tam == null) {
				BlockPos o = p.blockPosition();
				tam = new Vec3(o.getX() + 0.5, CAO + 1, o.getZ() + 0.5);
				BlockState kinh = Blocks.GLASS.defaultBlockState();
				for (int x = -SAN; x <= SAN; x++) for (int z = -SAN; z <= SAN; z++) dat(BlockPos.containing(tam).offset(x, -1, z), kinh);
			}
			p.closeContainer();
			p.setGameMode(GameType.SURVIVAL);
			p.teleportTo(w, tam.x, tam.y, tam.z, Set.of(), 0, 0, false);
			p.setDeltaMovement(Vec3.ZERO);
			p.resetFallDistance();
			p.setShiftKeyDown(false);
			p.setPermanentlyInvulnerable(false);
			p.removeAllEffects();
			p.setHealth(p.getMaxHealth());
			p.getFoodData().setFoodLevel(20);
			// lực vung luôn đầy, khỏi đợi giữa hai nhát
			p.getAttribute(Attributes.ATTACK_SPEED).setBaseValue(1000);
			p.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(1);
			ChayDong.xoaHet();
		}

		private void ve(ServerPlayer p) {
			p.snapTo(tam.x, tam.y, tam.z, 0, 0);
			p.setDeltaMovement(Vec3.ZERO);
			p.resetFallDistance();
		}

		// ---- dọn ----

		private void donNguoi(@Nullable ServerPlayer p) {
			if (p == null) return;
			p.closeContainer();
			p.getInventory().clearContent();
			p.setPermanentlyInvulnerable(false);
			p.getAttribute(Attributes.ATTACK_SPEED).setBaseValue(Attributes.ATTACK_SPEED.value().getDefaultValue());
			p.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(1);
			p.setExperienceLevels(0);
			p.setExperiencePoints(0);
			List<String> khoa = new ArrayList<>(List.of("boss2.hang.b", "boss2.hang.a", "boss2.hang.s"));
			if (Kho2.mot("bang", "nguyenlieu") instanceof JsonObject o && o.get("muc") instanceof JsonObject m) m.keySet().forEach(k -> khoa.add("nl." + k));
			for (String v : Kho2.tatCa("vai").keySet()) for (String k : List.of("bac.phat.", "bac.thulua.", "bac.thulua_cho.")) khoa.add(k + v);
			for (String m : Kho2.tatCa("boss").keySet()) khoa.add(Mon2.khoa("boss2." + m));
			for (String k : khoa) if (HoSo.docSo(p, k) != 0) HoSo.ghiSo(p, k, 0);
			CompoundTag daTra = HoSo.nhanh(p, "qua2"); // dấu các món nợ đã trao ở dòng 5
			for (String k : List.copyOf(daTra.keySet())) daTra.remove(k);
			for (String so : List.of("qua", "boss_goi")) if (SoTG.so(so).remove(p.getUUID().toString()) != null) SoTG.ghi(so);
		}

		/** Bia, đồ rơi, tên, kinh nghiệm quanh sàn. */
		private void donVat() {
			con.forEach(Entity::discard);
			con.clear();
			if (tam == null) return;
			AABB hop = AABB.ofSize(tam, 32, 24, 32);
			w.getEntitiesOfClass(ItemEntity.class, hop).forEach(Entity::discard);
			w.getEntitiesOfClass(ExperienceOrb.class, hop).forEach(Entity::discard);
			w.getEntitiesOfClass(AbstractArrow.class, hop).forEach(Entity::discard);
		}

		/**
		 * Mọi con quái quanh sàn. Danh sách con không đủ: con đã lưu theo chunk rồi nạp lại là một đối tượng khác. Runeforged còn dựng dậy cả con đã chết
		 * mà chưa kịp biến mất: nó lưu tỉ lệ máu 0 rồi đặt lại ít nhất 0,001 máu lúc nạp.
		 */
		private void donQuai() {
			quaiQuanhSan().forEach(Entity::discard);
		}

		private List<Mob> quaiQuanhSan() {
			return w.getEntitiesOfClass(Mob.class, AABB.ofSize(tam, 2 * SAN, 24, 2 * SAN));
		}

		private void dat(BlockPos o, BlockState k) {
			khoiCu.putIfAbsent(o.immutable(), w.getBlockState(o));
			w.setBlock(o, k, 2);
		}

		/** Trả một ô về như trước bài; rương, lò thì đổ rỗng trước để không rơi đồ. */
		private void go(BlockPos o) {
			if (w.getBlockEntity(o) instanceof Container c) c.clearContent();
			BlockState k = khoiCu.remove(o);
			if (k != null) w.setBlock(o, k, 2);
		}

		private void donKhoi() {
			for (BlockPos o : List.copyOf(khoiCu.keySet())) go(o);
		}

		// ---- việc hay dùng ----

		private void nghe() {
			thoiNghe();
			kenh = Kenh.gan(p());
		}

		private void thoiNghe() {
			if (kenh != null) kenh.tra();
			kenh = null;
		}

		/** Người giả có nhận được câu chứa phan không. */
		private void kiemChu(String ma, String y, String phan) {
			if (kenh == null) boQua(ma, "khong nghe duoc chu gui nguoi gia nen chua so cau \"" + phan + "\"");
			else b.kiem(ma + " " + y, kenh.chu.stream().anyMatch(c -> c.contains(phan)), kenh.chu.isEmpty() ? "khong co cau nao" : kenh.chu.getLast());
		}

		private ItemStack tao(String ma) {
			ItemStack m = Noi.mon.tao(ma, 0, w.registryAccess());
			if (m.isEmpty()) throw new IllegalStateException("khong dung duoc mon " + ma);
			return m;
		}

		private void cam(ItemStack m) {
			p().setItemInHand(InteractionHand.MAIN_HAND, m);
		}

		/** Một con bia đứng im trên sàn, cách người thử xa khối về phía trước và lệch ngang khối. */
		private Mob bia(double ngang, double xa, double mau) {
			return tha(EntityTypes.HUSK, ngang, xa, mau);
		}

		private Mob tha(EntityType<? extends Mob> loai, double ngang, double xa, double mau) {
			Mob m = loai.create(w, EntitySpawnReason.COMMAND);
			m.setNoAi(true);
			m.setSilent(true);
			m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(Math.max(20, mau));
			m.getAttribute(Attributes.ARMOR).setBaseValue(0);
			m.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
			m.snapTo(tam.x + ngang, tam.y, tam.z + xa, 180, 0);
			m.setYHeadRot(180);
			m.setYBodyRot(180);
			con.add(m);
			w.addFreshEntity(m);
			// Runeforged đặt máu về đầy cho mọi quái mới ngay lúc nó vào thế giới, nên số máu muốn có phải đặt sau đó
			m.setHealth((float) mau);
			return m;
		}

		/** Đánh một nhát thật bằng món đang cầm, trả máu mất. giuKhung: không xoá khung bất tử, để thấy nhát bị nuốt. */
		private double danh(ServerPlayer p, LivingEntity e, boolean giuKhung) {
			if (!giuKhung) e.damageCooldownTime = 0;
			double truoc = e.getHealth();
			p.lookAt(EntityAnchorArgument.Anchor.EYES, e.getBoundingBox().getCenter());
			var dam = p.getMainHandItem().get(DataComponents.PIERCING_WEAPON);
			if (dam != null) dam.attack(p, EquipmentSlot.MAINHAND); // giáo không đi qua Player.attack
			else p.attack(e);
			return truoc - Math.max(0, e.getHealth());
		}

		private void bam(ServerPlayer p) {
			p.gameMode.useItem(p, w, p.getMainHandItem(), InteractionHand.MAIN_HAND);
		}

		/** Bấm nút trên màn như người chơi; nút không có ở màn gửi gần nhất thì game bỏ qua. Mỗi giây chỉ nhận 5 lần bấm. */
		private void nut(String man, String nut) {
			LenhChoi.chay(p(), "dq bam " + man + " " + nut);
		}

		private void moTrang(String ma) {
			if (!So2.moTrang(p(), ma)) throw new IllegalStateException("khong mo duoc trang " + ma);
		}

		/** Tham số thật của một dòng trên một món, sau khi ghép tệp món với khuôn. */
		private static double thamSo(String mon, String dong, String ten) {
			for (ChayDong.DongCam c : ChayDong.mon(mon).dong()) if (c.ma.equals(dong)) return c.p.so(ten);
			throw new IllegalStateException(mon + " khong co dong " + dong);
		}

		private static long seri(ItemStack s) {
			var d = Mon2.dau(s);
			return d == null ? 0 : d.getLongOr("sr", 0);
		}

		private static long quai(@Nullable ItemStack s) {
			var d = s == null ? null : Mon2.dau(s);
			return d == null ? -1 : LoPhu.doc(d).quai();
		}

		private int demTui(Predicate<ItemStack> f) {
			int n = 0;
			Inventory t = p().getInventory();
			for (int i = 0; i < t.getContainerSize(); i++) if (!t.getItem(i).isEmpty() && f.test(t.getItem(i))) n += t.getItem(i).getCount();
			return n;
		}

		/** Món mang seri này trong túi, trong bàn đang mở, hoặc dưới đất quanh sàn. */
		private @Nullable ItemStack tim(ServerPlayer p, long sr) {
			for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (seri(p.getInventory().getItem(i)) == sr) return p.getInventory().getItem(i);
			for (var o : p.containerMenu.slots) if (seri(o.getItem()) == sr) return o.getItem();
			for (ItemEntity e : w.getEntitiesOfClass(ItemEntity.class, AABB.ofSize(tam, 24, 16, 24))) if (seri(e.getItem()) == sr) return e.getItem();
			return null;
		}

		private AbstractContainerMenu mo(BlockPos o) {
			ServerPlayer p = p();
			p.gameMode.useItemOn(p, w, p.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(o), Direction.UP, o, false));
			if (p.containerMenu == p.inventoryMenu) throw new IllegalStateException("khong mo duoc " + w.getBlockState(o));
			return p.containerMenu;
		}

		private static int oTui(AbstractContainerMenu m, Predicate<ItemStack> f) {
			for (int i = 0; i < m.slots.size(); i++) if (m.getSlot(i).container instanceof Inventory && f.test(m.getSlot(i).getItem())) return i;
			throw new IllegalStateException("khong thay mon trong tui");
		}

		/** Bấm một ô rồi báo thay đổi, đúng thứ tự game làm khi nhận gói bấm ô. */
		private void bamO(AbstractContainerMenu m, int o, ContainerInput kieu) {
			m.clicked(o, 0, kieu, p());
			m.broadcastChanges();
		}

		private Predicate<ItemStack> la(String ma) {
			return x -> Mon2.ma(x).equals(ma);
		}

		// ---------- 3A-1 ----------
		private void moiMon() {
			String ma = "3A-1";
			dau(ma);
			List<String> ds = new ArrayList<>(Kho2.tatCa("vukhi").keySet());
			ds.addAll(Kho2.tatCa("congcu").keySet());
			Map<Integer, double[]> cay = new TreeMap<>(), het = new TreeMap<>();
			List<String> mat = new ArrayList<>(), khong = new ArrayList<>();
			int[] i = {0, 0};
			lam(ma, () -> {
				log.ds.clear();
				bia = bia(0, 3, 1000);
			});
			doi(ma, "thu het " + ds.size() + " mon", ds.size() * 4 + 50, () -> {
				if (i[0] >= ds.size()) return true;
				ServerPlayer p = p();
				String m = ds.get(i[0]);
				switch (i[1]++) {
					case 0 -> {
						ChayDong.xoaHet();
						ve(p);
						ItemStack x = Noi.mon.tao(m, 0, w.registryAccess());
						if (x.isEmpty()) khong.add(m + " khong dung duoc");
						cam(x);
					}
					case 1 -> bam(p);
					case 2 -> {
						p.stopUsingItem();
						p.setShiftKeyDown(true);
						bam(p);
					}
					default -> {
						p.stopUsingItem();
						p.setShiftKeyDown(false);
						if (p.fishing != null) p.fishing.discard();
						ItemStack x = p.getMainHandItem();
						if (!Mon2.ma(x).equals(m) || x.getCount() != 1) mat.add(m + " con " + x);
						// chiêu vừa thử không được dồn vào số đo
						ChayDong.xoaHet();
						ve(p);
						p.setHealth(p.getMaxHealth());
						bia.removeAllEffects();
						bia.snapTo(tam.x, tam.y, tam.z + 3, 180, 0);
						bia.setHealth(1000);
						double dame = danh(p, bia, false);
						JsonObject o = Mon2.duLieu(m);
						if (!(dame > 0)) khong.add(m);
						else if (Kho2.mot("vukhi", m) != null) {
							double moiGiay = dame * Json2.so(o, "toc", 0);
							for (var bang : LoRen.bacCay(m) > 0 ? List.of(cay, het) : List.of(het)) {
								double[] g = bang.computeIfAbsent(Json2.nguyen(o, "bac", 0), k -> new double[2]);
								g[0] += moiGiay;
								g[1]++;
							}
						}
						i[1] = 0;
						if (++i[0] % 60 == 0) ghi(ma, "da thu " + i[0] + "/" + ds.size() + " mon");
					}
				}
				return false;
			});
			lam(ma, () -> {
				List<String> loi = List.copyOf(log.ds);
				b.kiem(ma + " " + ds.size() + " mon bam dung, bam ngoi, danh: khong co dong loi", loi.isEmpty(), loi.size() + " dong " + loi.stream().limit(4).toList());
				b.kiem(ma + " mon con nguyen sau khi dung", mat.isEmpty(), mat.size() + " mon mat " + mat.stream().limit(8).toList());
				b.kiem(ma + " mon nao danh cung an", khong.isEmpty(), khong.size() + " mon khong gay don " + khong.stream().limit(12).toList());
				double[] c = cay.values().stream().mapToDouble(g -> g[0] / g[1]).toArray(), t = het.values().stream().mapToDouble(g -> g[0] / g[1]).toArray();
				b.kiem(ma + " mon cay: sat thuong moi giay tang deu theo 12 bac", c.length == 12 && tangDeu(c), so(c));
				b.kiem(ma + " moi vu khi: sat thuong moi giay tang deu theo 12 bac", t.length == 12 && tangDeu(t), so(t));
			});
		}

		// ---------- 3A-2 ----------
		private void trungSeri() {
			String ma = "3A-2", m = "cay_hiep_si_04";
			dau(ma);
			lam(ma, () -> {
				log.ds.clear();
				Inventory t = p().getInventory();
				t.setItem(0, mon = tao(m));
				t.setItem(5, mon.copy());
				t.setItem(7, tao(m)); // cùng mã nhưng seri khác: phải còn
			});
			nghi(ma, 25);
			lam(ma, () -> {
				long sr = seri(mon);
				b.kiem(ma + " mon chep y nguyen chi con mot", demTui(x -> seri(x) == sr) == 1, demTui(x -> seri(x) == sr) + " mon seri " + sr);
				b.kiem(ma + " mon cung ma khac seri van con", demTui(la(m)) == 2, demTui(la(m)) + " mon " + m);
				b.kiem(ma + " log co dong bo mon trung seri", log.ds.stream().anyMatch(x -> x.contains("bo mon trung seri")), List.copyOf(log.ds));
			});
		}

		// ---------- 3A-3 ----------
		private void tram() {
			String ma = "3A-3";
			List<String> ds = List.of("riu_sat_kho", "cay_tien_thu_01", "cay_hiep_si_02", "doc_nether_nham_thai");
			BlockPos[] o = new BlockPos[1];
			dau(ma);
			lam(ma, () -> {
				p().getInventory().setSelectedSlot(8); // tay trống để bấm vào bàn
				nghe();
				dat(o[0] = BlockPos.containing(tam).offset(2, 0, 0), Blocks.FURNACE.defaultBlockState());
				mo(o[0]);
			});
			nghi(ma, 3);
			lam(ma, () -> {
				ServerPlayer p = p();
				AbstractContainerMenu m = p.containerMenu;
				p.getInventory().setItem(1, new ItemStack(Items.IRON_AXE));
				bamO(m, oTui(m, x -> x.is(Items.IRON_AXE)), ContainerInput.QUICK_MOVE);
				b.kiem(ma + " doi chung: riu sat thuong van vao lo", m.getSlot(0).getItem().is(Items.IRON_AXE), m.getSlot(0).getItem());
				m.getSlot(0).set(ItemStack.EMPTY);
				for (String x : ds) {
					p.getInventory().clearContent();
					p.getInventory().setItem(1, mon = tao(x));
					long sr = seri(mon);
					bamO(m, oTui(m, y -> seri(y) == sr), ContainerInput.QUICK_MOVE);
					boolean sach = m.getSlot(0).getItem().isEmpty() && m.getSlot(1).getItem().isEmpty();
					b.kiem(ma + " shift bam vao lo nung, mon ve tui: " + x, sach && demTui(y -> seri(y) == sr) == 1, "lo trong " + sach + ", trong tui " + demTui(y -> seri(y) == sr));
				}
				p.getInventory().clearContent();
				ItemStack cung = tao("cay_tien_thu_01");
				long sr = seri(cung);
				m.setCarried(cung);
				bamO(m, 1, ContainerInput.PICKUP);
				b.kiem(ma + " dat tay cung vao o nhien lieu thi ve tui", m.getSlot(1).getItem().isEmpty() && m.getCarried().isEmpty() && demTui(y -> seri(y) == sr) == 1, "o nhien lieu " + m.getSlot(1).getItem() + ", trong tui " + demTui(y -> seri(y) == sr));
				kiemChu(ma, "co cau bao mon ve tui", "món đã về lại túi");
				p.closeContainer();
				go(o[0]);
				p.getInventory().clearContent();
				dat(o[0], Blocks.SMITHING_TABLE.defaultBlockState());
				mo(o[0]);
			});
			nghi(ma, 3);
			lam(ma, () -> {
				ServerPlayer p = p();
				AbstractContainerMenu m = p.containerMenu;
				m.getSlot(0).set(new ItemStack(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE));
				m.getSlot(2).set(new ItemStack(Items.NETHERITE_INGOT));
				m.getSlot(1).set(new ItemStack(Items.DIAMOND_SWORD));
				m.broadcastChanges();
				b.kiem(ma + " doi chung: ban ren van nang kiem kim cuong thuong", m.getSlot(3).getItem().is(Items.NETHERITE_SWORD), m.getSlot(3).getItem());
				mon = tao("cay_hiep_si_04");
				m.getSlot(1).set(mon);
				m.broadcastChanges();
				b.kiem(ma + " ban ren khong ra ket qua voi mon 2.0", m.getSlot(3).getItem().isEmpty() && Mon2.ma(m.getSlot(1).getItem()).equals("cay_hiep_si_04"), "ket qua " + m.getSlot(3).getItem());
				p.closeContainer();
				b.kiem(ma + " dong ban ren thi mon ve tui", demTui(la("cay_hiep_si_04")) == 1, demTui(la("cay_hiep_si_04")));
				go(o[0]);
				p.getInventory().clearContent();
				var lo = BuiltInRegistries.BLOCK.getOptional(Identifier.fromNamespaceAndPath("mcendgame", "crystal_forge"));
				if (lo.isEmpty()) return;
				dat(o[0], lo.get().defaultBlockState());
				riengPhaLe(ma, () -> mo(o[0]));
			});
			nghi(ma, 3);
			lam(ma, () -> riengPhaLe(ma, () -> {
				ServerPlayer p = p();
				AbstractContainerMenu m = p.containerMenu;
				var vien = BuiltInRegistries.ITEM.getOptional(Identifier.fromNamespaceAndPath("mcendgame", "imitation_crystal"));
				if (m == p.inventoryMenu || vien.isEmpty()) {
					boQua(ma + " lo pha le", "may nay khong co lo pha le hay pha le sao chep cua MCEndgame");
					return;
				}
				m.getSlot(0).set(new ItemStack(Items.DIAMOND_SWORD));
				m.getSlot(1).set(new ItemStack(vien.get()));
				m.broadcastChanges();
				b.kiem(ma + " doi chung: pha le nam yen canh kiem thuong", m.getSlot(1).getItem().is(vien.get()), m.getSlot(1).getItem());
				m.getSlot(1).set(ItemStack.EMPTY);
				m.getSlot(0).set(tao("cay_hiep_si_04"));
				m.broadcastChanges();
				m.getSlot(1).set(new ItemStack(vien.get()));
				m.broadcastChanges();
				b.kiem(ma + " pha le sao chep gap mon 2.0 thi ve tui", m.getSlot(1).getItem().isEmpty() && demTui(x -> x.is(vien.get())) == 1, "o pha le " + m.getSlot(1).getItem() + ", trong tui " + demTui(x -> x.is(vien.get())));
				b.kiem(ma + " mon van nam trong lo pha le", Mon2.ma(m.getSlot(0).getItem()).equals("cay_hiep_si_04"), m.getSlot(0).getItem());
			}));
			lam(ma, () -> {
				ServerPlayer p = p();
				p.closeContainer();
				go(o[0]);
				p.getInventory().clearContent();
				p.getInventory().setSelectedSlot(0);
				Mob bo = tha(EntityTypes.COW, 1, 2, 20);
				cam(tao("doc_nether_nham_thai"));
				chamVao(p, bo);
				b.kiem(ma + " day dat 2.0 khong mat, bo khong bi buoc", Mon2.ma(p.getMainHandItem()).equals("doc_nether_nham_thai") && !bo.isLeashed(), p.getMainHandItem() + ", buoc " + bo.isLeashed());
				cam(new ItemStack(Items.LEAD));
				chamVao(p, bo);
				b.kiem(ma + " day dat thuong van buoc duoc bo", bo.isLeashed() && p.getMainHandItem().isEmpty(), "buoc " + bo.isLeashed() + ", tay " + p.getMainHandItem());
				bo.removeLeash();
			});
		}

		/** Lò pha lê là của mod khác: nó hỏng thì báo hỏng riêng phần này, phần dây dắt sau đó vẫn chạy. */
		private void riengPhaLe(String ma, Runnable viec) {
			try {
				viec.run();
			} catch (RuntimeException | LinkageError e) {
				b.kiem(ma + " lo pha le dung duoc", false, e);
			}
		}

		/** Chuột phải vào một con, đúng thứ tự game làm khi nhận gói: hỏi các bên nghe trước, không ai chặn mới tới việc của món. */
		private void chamVao(ServerPlayer p, Entity e) {
			var hit = new EntityHitResult(e);
			if (UseEntityCallback.EVENT.invoker().interact(p, w, InteractionHand.MAIN_HAND, e, hit) == InteractionResult.PASS) p.interactOn(e, InteractionHand.MAIN_HAND, hit.getLocation());
		}

		// ---------- 3A-4 ----------
		private void lenBac() {
			String ma = "3A-4", den = "cay_hiep_si_05";
			Map<String, Long> gia = LoRen.gia(LoRen.bac(5), 1);
			String[] nut = {""};
			dau(ma);
			lam(ma, () -> {
				ServerPlayer p = p();
				mon = tao("cay_hiep_si_04");
				seri = seri(mon);
				mon.set(DataComponents.CUSTOM_NAME, Component.literal("Kiếm Thử Đe"));
				mon.enchant(w.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS), 3);
				CustomData.update(DataComponents.CUSTOM_DATA, mon, t -> {
					t.putInt("giap_vk", 5); // cấp Cường Hoá
					t.putString("dq2an", "nay"); // ấn khảm
				});
				cam(mon);
				nut[0] = "nang:" + den + ":" + TrangLo.dauTay(mon);
				moTrang(TrangLo.MA);
				nut("so2." + TrangLo.MA, nut[0]);
				b.kiem(ma + " thieu nguyen lieu thi khong len", Mon2.bac(p.getMainHandItem()) == 4, "bac " + Mon2.bac(p.getMainHandItem()));
				gia.forEach((k, n) -> NguyenLieu.cong(p, k, 2 * n - NguyenLieu.co(p, k))); // đủ hai lần, trừ hai lần là thấy ngay
				HoSo.ghiSo(p, "nl.vat_chung", 2);
				HoSo.ghiSo(p, "boss2.hang.b", 1);
				moTrang(TrangLo.MA);
				nut("so2." + TrangLo.MA, nut[0]);
				nut("so2." + TrangLo.MA, nut[0]);
				b.kiem(ma + " bam hai lan lien chi len mot bac", Mon2.ma(p.getMainHandItem()).equals(den) && Mon2.bac(p.getMainHandItem()) == 5, Mon2.ma(p.getMainHandItem()) + " bac " + Mon2.bac(p.getMainHandItem()));
				Map<String, Long> conLai = new TreeMap<>();
				gia.keySet().forEach(k -> conLai.put(k, NguyenLieu.co(p, k)));
				b.kiem(ma + " chi tru mot lan", !gia.isEmpty() && conLai.equals(new TreeMap<>(gia)) && NguyenLieu.co(p, "vat_chung") == 2, "gia " + gia + ", con " + conLai + ", vat chung " + NguyenLieu.co(p, "vat_chung"));
				giuDu(ma, "sau khi len bac");
			});
			roiVao(ma);
			lam(ma, () -> giuDu(ma, "sau khi thoat vao lai"));
		}

		/** Tên đe, phép, ấn, Cường Hoá, seri của món thử còn đủ ở tay chính. */
		private void giuDu(String ma, String luc) {
			ItemStack x = p().getMainHandItem();
			var t = x.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
			int sac = EnchantmentHelper.getItemEnchantmentLevel(w.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS), x);
			String ten = x.has(DataComponents.CUSTOM_NAME) ? x.get(DataComponents.CUSTOM_NAME).getString() : "";
			b.kiem(ma + " ten, phep, an, cuong hoa, seri con du " + luc, Mon2.bac(x) == 5 && ten.equals("Kiếm Thử Đe") && sac == 3 && t.getIntOr("giap_vk", 0) == 5 && t.getStringOr("dq2an", "").equals("nay") && seri(x) == seri,
				"bac " + Mon2.bac(x) + ", ten " + ten + ", sac ben " + sac + ", cuong hoa " + t.getIntOr("giap_vk", 0) + ", an " + t.getStringOr("dq2an", "") + ", seri dung " + (seri(x) == seri));
		}

		/** Thoát rồi vào lại. */
		private void roiVao(String ma) {
			lam(ma, () -> {
				thoiNghe();
				donQuai(); // không để con nào được lưu theo chunk rồi sống lại lúc người vào
				b.lenh("player " + A + " kill");
			});
			doi(ma, "nguoi gia thoat", 100, () -> p() == null);
			nghi(ma, 5);
			vao(ma, A);
		}

		// ---------- 3A-5 ----------
		private void tuiDay() {
			String ma = "3A-5", man = "so2." + TrangLo.MA, cay = "cay_hiep_si_01";
			String[] do_ = {""};
			dau(ma);
			nghiBam(ma);
			lam(ma, () -> {
				ServerPlayer p = p();
				nghe();
				do_[0] = LoRen.doNghe().stream().filter(x -> LoRen.bacCua(x) == 1).findFirst().orElseThrow();
				HoSo.ghiSo(p, "bac.phat.hiep_si", 0);
				HoSo.ghiSo(p, "nl.tro_canh", 100);
				for (int i = 0; i < 36; i++) p.getInventory().setItem(i, new ItemStack(Items.COBBLESTONE, 64));
				moTrang(TrangLo.MA);
				nut(man, "muc:nhan");
				nut(man, "nhan:hiep_si:dau");
				nut(man, "nhan:hiep_si:dau");
				b.kiem(ma + " tui day: mon bac I thanh no, bam dup chi mot", Qua2.soNo(p.getUUID()) == 1 && demTui(la(cay)) == 0, "no " + Qua2.soNo(p.getUUID()));
				kiemChu(ma, "co cau bao giu qua", "Túi đầy nên quà");
			});
			nghiBam(ma);
			lam(ma, () -> {
				ServerPlayer p = p();
				nut(man, "muc:do:0");
				nut(man, "ren:" + do_[0] + ":100");
				nut(man, "ren:" + do_[0] + ":100");
				long can = LoRen.giaDoNghe(1).getOrDefault("tro_canh", 0L);
				b.kiem(ma + " ren do nghe luc tui day: them mot no, tru mot lan", Qua2.soNo(p.getUUID()) == 2 && NguyenLieu.co(p, "tro_canh") == 100 - can, do_[0] + ", no " + Qua2.soNo(p.getUUID()) + ", Tro Canh 100 con " + NguyenLieu.co(p, "tro_canh"));
				p.getInventory().setItem(10, ItemStack.EMPTY);
			});
			Predicate<ItemStack> haiMon = x -> la(cay).test(x) || la(do_[0]).test(x);
			doi(ma, "don mot o thi nhan mot mon", 140, () -> demTui(haiMon) >= 1);
			lam(ma, () -> {
				b.kiem(ma + " mot o trong chi nhan mot mon", demTui(haiMon) == 1 && Qua2.soNo(p().getUUID()) == 1, demTui(haiMon) + " mon, no " + Qua2.soNo(p().getUUID()));
				p().getInventory().setItem(11, ItemStack.EMPTY);
				p().getInventory().setItem(12, ItemStack.EMPTY);
				p().getInventory().setItem(13, ItemStack.EMPTY);
			});
			nghi(ma, 215); // đủ hai lượt trả nợ
			lam(ma, () -> b.kiem(ma + " nhan dung mot mon moi loai, het no", demTui(la(cay)) == 1 && demTui(la(do_[0])) == 1 && Qua2.soNo(p().getUUID()) == 0,
				cay + " " + demTui(la(cay)) + ", " + do_[0] + " " + demTui(la(do_[0])) + ", no " + Qua2.soNo(p().getUUID())));
		}

		// ---------- 3A-6 ----------
		private void phanGiai() {
			String ma = "3A-6", m = "cay_hiep_si_04", man = "so2.phan_giai", lo = "so2." + TrangLo.MA;
			Map<String, Long> hoan = LoPhu.hoan(LoPhu.loai(Mon2.duLieu(m)), 4, LoPhu::gia);
			Set<String> nl = new HashSet<>(LoPhu.gia(4).keySet());
			nl.addAll(hoan.keySet());
			// giá nhận lại món bậc I: 0,6 giá lên bậc II trong dữ liệu, làm tròn lên
			long giaNhan = (long) Math.ceil(Json2.so(Kho2.mot("bac", "b02").getAsJsonObject("gia"), "tro_canh", 0) * 0.6 - 1e-9);
			dau(ma);
			lam(ma, () -> {
				nghe();
				nl.forEach(k -> HoSo.ghiSo(p(), "nl." + k, 0));
				HoSo.ghiSo(p(), "bac.phat.hiep_si", 1);
				cam(tao(m));
				moTrang("phan_giai");
				nut(man, "hoi");
				kiemChu(ma, "trang ghi dong Thu lai", "Thu lại: ");
			});
			nghi(ma, LoPhu.HAN_BAM + 5);
			lam(ma, () -> {
				nut(man, "chot");
				b.kiem(ma + " bam lai sau hon 10 giay thi chua mat mon", Mon2.ma(p().getMainHandItem()).equals(m) && nl.stream().allMatch(k -> NguyenLieu.co(p(), k) == 0), p().getMainHandItem());
			});
			nghiBam(ma);
			lam(ma, () -> {
				ServerPlayer p = p();
				moTrang("phan_giai");
				nut(man, "hoi");
				nut(man, "chot");
				nut(man, "chot");
				Map<String, Long> duoc = new TreeMap<>();
				for (String k : nl) if (NguyenLieu.co(p, k) > 0) duoc.put(k, NguyenLieu.co(p, k));
				b.kiem(ma + " bam hai lan lien: mat mon, cong dung so Thu lai mot lan", p.getMainHandItem().isEmpty() && !hoan.isEmpty() && duoc.equals(new TreeMap<>(hoan)), "tinh " + hoan + ", nhan " + duoc);
				ghi(ma, "bang ghi nhan lai mon bac I ton " + giaNhan + " Tro Canh; ma mo lai luot khong lay gi sau khi PHAN GIAI mon cay, chi lam MAT mon moi phai tra");
				b.kiem(ma + " phan giai mon cay thi mo lai luot nhan bac I", HoSo.docSo(p, "bac.phat.hiep_si") == 0, HoSo.docSo(p, "bac.phat.hiep_si"));
				HoSo.ghiSo(p, "nl.tro_canh", 100);
				moTrang(TrangLo.MA);
			});
			nghiBam(ma);
			lam(ma, () -> {
				nut(lo, "muc:nhan");
				nut(lo, "nhan:hiep_si:dau");
				b.kiem(ma + " nhan bac I sau phan giai khong lay gi", demTui(la("cay_hiep_si_01")) == 1 && NguyenLieu.co(p(), "tro_canh") == 100, demTui(la("cay_hiep_si_01")) + " mon, Tro Canh " + NguyenLieu.co(p(), "tro_canh"));
				p().getInventory().clearContent(); // coi như làm mất
				nut(lo, "nhan:hiep_si:100");
				nut(lo, "nhan:hiep_si:100");
				b.kiem(ma + " lam mat roi nhan lai ton " + giaNhan + " Tro Canh, bam dup chi mot", demTui(la("cay_hiep_si_01")) == 1 && NguyenLieu.co(p(), "tro_canh") == 100 - giaNhan, demTui(la("cay_hiep_si_01")) + " mon, Tro Canh 100 con " + NguyenLieu.co(p(), "tro_canh"));
			});
		}

		// ---------- 3A-7 ----------
		private void haHai() {
			for (int i = 0; i < 2; i++) {
				Mob q = bia(0, 2, 1);
				danh(p(), q, false);
				if (q.isAlive()) throw new IllegalStateException("bia mot mau khong nga, con " + q.getHealth());
				q.discard(); // xác còn đó mà người thoát thì Runeforged dựng nó dậy lúc nạp lại, nhát quét sau hạ thêm một con ngoài sổ
			}
		}

		private void kiemQuai(String ma, String cach, long can, @Nullable ItemStack x) {
			b.kiem(ma + " " + cach + ": so quai trong mon", quai(x) == can, "can " + can + ", thay " + quai(x));
		}

		private void soLo() {
			String ma = "3A-7";
			BlockPos[] o = new BlockPos[1];
			ServerPlayer[] cu = new ServerPlayer[1];
			dau(ma);
			lam(ma, () -> {
				p().getInventory().setItem(0, mon = tao("cay_hiep_si_04"));
				seri = seri(mon);
			});
			nghi(ma, 3);
			lam(ma, () -> {
				haHai();
				p().getInventory().setSelectedSlot(3);
			});
			nghi(ma, 3);
			lam(ma, () -> {
				kiemQuai(ma, "doi o", 2, tim(p(), seri));
				p().getInventory().setSelectedSlot(0);
				dat(o[0] = BlockPos.containing(tam).offset(-2, 0, 0), Blocks.CHEST.defaultBlockState());
			});
			nghi(ma, 3);
			lam(ma, () -> {
				haHai();
				AbstractContainerMenu m = mo(o[0]);
				bamO(m, oTui(m, x -> seri(x) == seri), ContainerInput.QUICK_MOVE);
			});
			nghi(ma, 3);
			lam(ma, () -> {
				ServerPlayer p = p();
				AbstractContainerMenu m = p.containerMenu;
				ItemStack x = m.getSlot(0).getItem();
				kiemQuai(ma, "cat ruong", 4, seri(x) == seri ? x : null);
				p.getInventory().setItem(0, x.copy());
				m.getSlot(0).set(ItemStack.EMPTY);
				p.closeContainer();
				go(o[0]);
			});
			nghi(ma, 3);
			lam(ma, () -> {
				haHai();
				p().drop(false);
			});
			nghi(ma, 3);
			lam(ma, () -> {
				ItemStack x = tim(p(), seri);
				b.kiem(ma + " vut bang Q: mon roi xuong dat", x != null && demTui(y -> seri(y) == seri) == 0, x);
				kiemQuai(ma, "vut bang Q", 6, x);
				ItemStack lai = x == null ? tao("cay_hiep_si_04") : x.copy();
				donVat();
				p().getInventory().setItem(0, lai);
				seri = seri(lai);
				s[0] = quai(lai);
			});
			nghi(ma, 3);
			lam(ma, this::haHai);
			roiVao(ma);
			lam(ma, () -> {
				kiemQuai(ma, "thoat game", (long) s[0] + 2, tim(p(), seri));
				p().getInventory().setSelectedSlot(0);
				s[0] = quai(tim(p(), seri));
			});
			nghi(ma, 3);
			lam(ma, () -> {
				haHai();
				cu[0] = p();
				// rơi khỏi thế giới là nguồn mà mod đỡ dậy để cho chết hẳn; nguồn khác thì người chỉ gục, chưa phải chết
				int[] chet = {0};
				Nhip2.Nguoi nghe = x -> {
					if (x == cu[0]) chet[0]++;
				};
				Nhip2.CHET.add(nghe);
				try {
					b.lenh("damage " + A + " 100000 minecraft:out_of_world");
				} finally {
					Nhip2.CHET.remove(nghe);
				}
				if (Guc.dangGuc(cu[0])) {
					boQua(ma + " chet", "mod do day chan cai chet nen chua soi duoc so quai luc chet han");
					Guc.ep(cu[0], false);
					return;
				}
				// không hỏi máu: người giả của Carpet chết xong trong die() là đặt lại 20 máu ngay rồi mới hẹn ngắt kết nối
				b.kiem(ma + " nguoi gia chet that", chet[0] == 1, "moc chet chay " + chet[0] + " lan, mau " + cu[0].getHealth());
				kiemQuai(ma, "chet", (long) s[0] + 2, tim(cu[0], seri));
			});
			nghi(ma, 20);
			b.lam(() -> boQua(ma + " tat server", "bai chay trong chinh server nen khong tat duoc; tat may that roi xem lai so quai trong muc lo cua mon"));
		}

		// ---------- 3A-8 ----------
		/** Buông dây (hoặc ném) như đã kéo đủ; chiMang false thì bỏ phần chí mạng ngẫu nhiên của tên. */
		private void phong(ServerPlayer p, LivingEntity e, boolean chiMang) {
			ItemStack x = p.getMainHandItem();
			p.lookAt(EntityAnchorArgument.Anchor.EYES, e.getBoundingBox().getCenter());
			x.releaseUsing(w, p, x.getUseDuration(p) - 25);
			if (!chiMang) for (AbstractArrow a : w.getEntitiesOfClass(AbstractArrow.class, p.getBoundingBox().inflate(4), a -> a.getOwner() == p)) a.setCritArrow(false);
		}

		/** Bắn lan phát vào bia ở mức máu cho trước, trả trung bình máu mất của các phát trúng. thay: món đổi sang ngay sau khi tên rời dây. */
		private void banLoat(String ma, String y, ItemStack[] cung, int lan, double mau, boolean chiMang, ItemStack[] thay, BiConsumer<Double, Integer> xong) {
			int[] t = {0};
			double[] g = {0, 0};
			doi(ma, y, lan * 8 + 20, () -> {
				ServerPlayer p = p();
				int k = t[0]++ % 8;
				if (k == 0 && t[0] > lan * 8) {
					xong.accept(g[1] == 0 ? 0 : g[0] / g[1], (int) g[1]);
					return true;
				}
				if (k == 0) {
					ve(p);
					w.getEntitiesOfClass(AbstractArrow.class, AABB.ofSize(tam, 32, 16, 32)).forEach(Entity::discard);
					p.getInventory().setItem(20, new ItemStack(Items.ARROW, 64));
					cam(cung[0]);
					bia.setHealth((float) mau);
					bia.damageCooldownTime = 0;
					phong(p, bia, chiMang);
					if (thay != null) cam(thay[0]);
				} else if (k == 7 && bia.getHealth() < mau - 0.01) {
					g[0] += mau - bia.getHealth();
					g[1]++;
				}
				return false;
			});
		}

		private void monDaPhong() {
			String ma = "3A-8";
			for (String m : List.of("cay_tien_thu_01", "doc_sa_mac_chu_suoi")) {
				boolean dinhBa = m.startsWith("doc_");
				String ten = dinhBa ? "nem dinh ba" : "ban cung";
				dau(ma);
				lam(ma, () -> {
					Inventory t = p().getInventory();
					t.setItem(0, mon = tao(m));
					t.setItem(1, tao("cay_hiep_si_04"));
					t.setItem(20, new ItemStack(Items.ARROW, 64));
					seri = seri(mon);
					bia = bia(0, 8, 1);
				});
				nghi(ma, 3);
				lam(ma, () -> {
					List<Mob> quanh = quaiQuanhSan();
					b.kiem(ma + " " + ten + ": tren san chi co con bia", quanh.size() == 1 && quanh.getFirst() == bia, quanh.size() + " con");
					phong(p(), bia, true);
					p().getInventory().setSelectedSlot(1);
					b.kiem(ma + " " + ten + ": doi mon truoc khi trung", bia.isAlive(), "bia con " + bia.getHealth() + " mau");
				});
				doi(ma, ten + ": bia nga", 60, () -> !bia.isAlive());
				if (dinhBa) doi(ma, "nhat lai dinh ba", 200, () -> {
					w.getEntitiesOfClass(ThrownTrident.class, AABB.ofSize(tam, 32, 16, 32)).forEach(x -> x.playerTouch(p()));
					return demTui(x -> seri(x) == seri) == 1;
				});
				// sổ ghi vào món khi cất nó đi, nên cầm lại rồi cất
				lam(ma, () -> {
					Inventory t = p().getInventory();
					for (int i = 0; i < 36; i++) if (i != 0 && seri(t.getItem(i)) == seri) {
						t.setItem(0, t.getItem(i));
						t.setItem(i, ItemStack.EMPTY);
					}
					t.setSelectedSlot(0);
				});
				nghi(ma, 3);
				lam(ma, () -> p().getInventory().setSelectedSlot(1));
				nghi(ma, 3);
				lam(ma, () -> {
					kiemQuai(ma, ten + " roi doi mon, mon da phong", 1, tim(p(), seri));
					kiemQuai(ma, ten + " roi doi mon, mon dang cam", 0, p().getInventory().getItem(1));
				});
			}
			ItemStack[] cung = new ItemStack[1], kiem = new ItemStack[1];
			dau(ma);
			lam(ma, () -> {
				cung[0] = tao("cay_tien_thu_01");
				kiem[0] = tao("doc_nether_co_nguc_vuong");
				bia = bia(0, 3, 1000);
				cam(kiem[0]);
			});
			nghi(ma, 3);
			lam(ma, () -> {
				double day = danh(p(), bia, false);
				bia.setHealth(150);
				double it = danh(p(), bia, false);
				b.kiem(ma + " doi chung: Ket Lieu an khi chem con con 15 % mau", it > day * 1.15, so(day) + " len " + so(it));
				bia.discard();
				bia = bia(0, 6, 1000);
			});
			banLoat(ma, "ban giu cung", cung, 6, 150, false, null, (tb, n) -> {
				s[1] = tb;
				s[2] = n;
			});
			banLoat(ma, "ban roi doi sang mon Ket Lieu", cung, 6, 150, false, kiem, (tb, n) ->
				b.kiem(ma + " Ket Lieu cua mon dang cam khong cong cho mui ten cu", n > 0 && s[2] > 0 && gan(tb, s[1], 0.1), "giu cung " + so(s[1]) + " (" + (int) s[2] + " phat), doi mon " + so(tb) + " (" + n + " phat)"));
		}

		// ---------- 3A-9 ----------
		private void banCung() {
			String ma = "3A-9";
			for (String m : List.of("cay_tien_thu_01", "cay_tien_thu_12", "")) {
				ItemStack[] cung = new ItemStack[1];
				dau(ma);
				lam(ma, () -> {
					cung[0] = m.isEmpty() ? new ItemStack(Items.BOW) : tao(m);
					bia = bia(0, 6, 1000);
				});
				banLoat(ma, "ban 20 phat " + (m.isEmpty() ? "cung thuong" : m), cung, 20, 1000, true, null, (tb, n) -> {
					if (m.isEmpty()) b.kiem(ma + " cung thuong khong doi (6 toi 11)", n >= 15 && tb >= 6 && tb <= 11, "trung binh " + so(tb) + ", trung " + n + "/20");
					else {
						double danh = Json2.so(Mon2.duLieu(m), "danh", 0);
						b.kiem(ma + " " + m + " trung binh gan danh", n >= 15 && gan(tb, danh, 0.2), "danh " + danh + ", trung binh " + so(tb) + ", trung " + n + "/20");
					}
				});
			}
		}

		// ---------- 3A-10 ----------
		private static final Pattern PHAN = Pattern.compile("tự gây (\\d+) %"), SO = Pattern.compile("\\d+");
		/** Câu báo nguyên liệu rơi từ bộ phận boss bị phá. Trận thử lửa không được có câu này: mảnh vỡ ở đó không rơi nguyên liệu (cờ Tran.khongRoi). */
		private static final String MANH = "Bạn nhặt được từ mảnh vỡ: ";
		/** Đoạn có trong câu báo mỗi mảnh vỡ: không vỡ mảnh nào thì phép kiểm trên chưa thử được gì. */
		private static final String VO = " vỡ tung!";

		private void thuLua() {
			String ma = "3A-10";
			String[] m = {"", ""};
			long[] truoc = new long[3];
			dau(ma);
			lam(ma, () -> {
				for (String x : Kho2.tatCa("vukhi").keySet()) {
					if (LoRen.bacCay(x) == 11 && !ThuLua.chonBoss(Kho2.tatCa("boss"), Json2.chu(Mon2.duLieu(x), "he", "")).isEmpty()) m[0] = x;
				}
				m[1] = LoRen.vaiCay(m[0]);
				nghe();
				cam(tao(m[0]));
				// hầm 1x2 dài theo hướng nhìn: phía trước cũng không có chỗ trống
				BlockPos g = BlockPos.containing(tam);
				for (int z = -2; z <= 11; z++) for (int y = 0; y <= 2; y++) for (int x = -1; x <= 1; x++) if (x != 0 || y == 2 || z == -2 || z == 11) dat(g.offset(x, y, z), Blocks.STONE.defaultBlockState());
				moTrang("thulua");
				nut("so2.thulua", "thu.bat_dau");
				b.kiem(ma + " trong ham 1x2 thi bi tu choi", !RaidApi.coTranGan(w, tam), m[0] + ", co tran " + RaidApi.coTranGan(w, tam));
				kiemChu(ma, "co cau bao cho chat", "Chỗ này chật quá");
				for (BlockPos o : List.copyOf(khoiCu.keySet())) if (o.getY() > CAO) go(o);
				// dốc: từ khối thứ ba trở đi mỗi khối cao thêm một bậc
				for (int z = 3; z <= 12; z++) for (int x = -2; x <= 2; x++) for (int y = 0; y <= z - 3; y++) dat(g.offset(x, y, z), Blocks.STONE.defaultBlockState());
			});
			nghiBam(ma);
			lam(ma, () -> {
				ServerPlayer p = p();
				truoc[0] = NguyenLieu.co(p, "vat_chung");
				truoc[1] = tongNguyenLieu(p);
				truoc[2] = demTui(x -> Mon2.dau(x) != null);
				goi(m, "tren doc");
				for (BlockPos o : List.copyOf(khoiCu.keySet())) if (o.getY() > CAO) go(o);
			});
			danhBoss(ma, m, false);
			lam(ma, () -> {
				ServerPlayer p = p();
				int phan = kenh == null ? -1 : soTrong(kenh.chu, PHAN);
				b.kiem(ma + " ha mot minh thi qua thu lua", HoSo.docSo(p, "bac.thulua." + m[1]) == 1, "khoa " + HoSo.docSo(p, "bac.thulua." + m[1]));
				if (phan < 0) boQua(ma + " phan mau", "khong doc duoc cau bao phan mau boss");
				else b.kiem(ma + " ha mot minh bao gan 100 %", phan >= 95, phan + " %");
			});
			nghi(ma, 30); // Vật Chứng và quà tới sau lúc boss ngã
			lam(ma, () -> {
				ServerPlayer p = p();
				long vat = NguyenLieu.co(p, "vat_chung") - truoc[0], khac = tongNguyenLieu(p) - truoc[1] - vat;
				int mon2 = demTui(x -> Mon2.dau(x) != null);
				long manh = kenh == null ? -1 : tuManh(kenh.chu);
				b.kiem(ma + " chi co mot Vat Chung lan dau, khong do boss", vat == 1 && mon2 == truoc[2], "Vat Chung +" + vat + ", mon 2.0 trong tui " + truoc[2] + " thanh " + mon2 + ", mon thuong " + demTui(x -> Mon2.dau(x) == null));
				long vo = kenh == null ? 0 : kenh.chu.stream().filter(c -> c.contains(VO)).count();
				if (manh < 0) boQua(ma + " manh vo", "khong doc duoc cau bao manh vo");
				else if (vo == 0 && manh == 0) boQua(ma + " manh vo", "khong manh nao cua boss bi danh vo nen chua thu duoc");
				else b.kiem(ma + " manh vo trong tran thu khong roi nguyen lieu", manh == 0, vo + " manh vo, roi " + manh);
				b.kiem(ma + " khong nguyen lieu nao khac Vat Chung", khac == 0, "nguyen lieu khac +" + khac);
				HoSo.ghiSo(p, "bac.thulua." + m[1], 0);
				HoSo.ghiSo(p, "bac.thulua_cho." + m[1], 0);
			});
			doi(ma, "san het tran", 200, () -> !RaidApi.coTranGan(w, tam));
			vao(ma, B);
			lam(ma, () -> {
				dungNguoi(p());
				nghe();
				p().getInventory().clearContent();
				cam(tao(m[0]));
				b.nguoi(B).snapTo(tam.x + 2, tam.y, tam.z, 0, 0);
				b.nguoi(B).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.NETHERITE_SWORD));
				goi(m, "cho rong");
			});
			danhBoss(ma, m, true);
			lam(ma, () -> {
				int phan = kenh == null ? -1 : soTrong(kenh.chu, PHAN);
				b.kiem(ma + " co ban cung danh: nguoi goi qua, ban thi khong", HoSo.docSo(p(), "bac.thulua." + m[1]) == 1 && HoSo.docSo(b.nguoi(B), "bac.thulua." + m[1]) == 0, "nguoi goi " + HoSo.docSo(p(), "bac.thulua." + m[1]) + ", ban " + HoSo.docSo(b.nguoi(B), "bac.thulua." + m[1]));
				if (phan >= 0) b.kiem(ma + " hai nguoi chia nhau phan mau", phan >= 25 && phan <= 80, "nguoi goi " + phan + " %");
			});
		}

		private long tongNguyenLieu(ServerPlayer p) {
			long n = 0;
			for (String k : Kho2.mot("bang", "nguyenlieu").getAsJsonObject("muc").keySet()) n += NguyenLieu.co(p, k);
			return n;
		}

		/** Tổng nguyên liệu mà các câu báo mảnh vỡ đã kể. */
		private static long tuManh(List<String> chu) {
			long n = 0;
			for (String c : chu) if (c.startsWith(MANH)) for (Matcher x = SO.matcher(c); x.find();) n += Long.parseLong(x.group());
			return n;
		}

		private void goi(String[] m, String cho) {
			moTrang("thulua");
			nut("so2.thulua", "thu.bat_dau");
			boolean co = RaidApi.coTranGan(w, tam);
			b.kiem("3A-10 goi duoc boss " + cho, co, kenh == null || kenh.chu.isEmpty() ? m[0] : kenh.chu.stream().filter(c -> c.startsWith("Thử lửa") || c.startsWith("Ch")).reduce((x, y) -> y).orElse(m[0]));
			if (!co) throw new IllegalStateException("khong co tran boss de thu tiep");
			bia = null;
		}

		/** Đánh boss bằng đòn thật tới khi trận khép. Đòn rất nặng nên mỗi nhát chạm trần của boss; người đánh bất tử để bài không phụ thuộc né chiêu. */
		private void danhBoss(String ma, String[] m, boolean hai) {
			int[] t = {0};
			lam(ma, () -> {
				for (ServerPlayer p : hai ? List.of(p(), b.nguoi(B)) : List.of(p())) {
					p.setPermanentlyInvulnerable(true);
					p.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(1500);
				}
			});
			doi(ma, "boss nga", HAN_BOSS + 60, () -> {
				if (HoSo.docSo(p(), "bac.thulua." + m[1]) > 0 || !RaidApi.coTranGan(w, tam)) return true;
				if (++t[0] == HAN_BOSS) {
					b.kiem(ma + " ha duoc boss trong " + HAN_BOSS + " tick", false, bia == null ? "khong thay than boss" : "boss con " + so(100 * bia.getHealth() / bia.getMaxHealth()) + " % mau");
					CongTac.dat("nd.boss", false); // khung boss tự khép trận khi công tắc tắt
				}
				if (t[0] >= HAN_BOSS || t[0] % 3 != 0) return false;
				if (t[0] % 300 == 0) ghi(ma, (bia == null ? "chua thay than boss" : "boss con " + so(100 * bia.getHealth() / bia.getMaxHealth()) + " % mau") + " sau " + t[0] + " tick");
				ServerPlayer p = hai && t[0] % 6 == 0 ? b.nguoi(B) : p();
				if (bia == null || bia.isRemoved()) bia = trum(p);
				if (bia == null) {
					ve(p);
					return false;
				}
				p.snapTo(bia.getX() + 1.5, bia.getY() + 0.1, bia.getZ(), 90, 0);
				p.resetFallDistance();
				danh(p, bia, false);
				// còn hộ vệ thì boss không ăn đòn
				w.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(16), e -> e.isAlive() && e.entityTags().contains("dqboss.linh")).stream().findFirst().ifPresent(e -> danh(p, e, false));
				ve(p); // về giữa sàn: đứng mãi cạnh boss thì boss bay lùi lên cao, boss đi bộ dắt nhau ra khỏi mép kính
				return false;
			});
			// trận đóng ngay lúc boss ngã, còn khoá qua thử và câu báo tới sau vài tick
			int[] cho = {0};
			doi(ma, "doi ket qua tran", 40, () -> HoSo.docSo(p(), "bac.thulua." + m[1]) > 0 || ++cho[0] > 20);
			lam(ma, () -> {
				CongTac.dat("nd.boss", true);
				for (ServerPlayer p : hai ? List.of(p(), b.nguoi(B)) : List.of(p())) {
					p.setPermanentlyInvulnerable(false);
					p.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(1);
					ve(p);
				}
			});
		}

		private @Nullable LivingEntity trum(ServerPlayer p) {
			for (LivingEntity e : w.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(16), LivingEntity::isAlive))
				for (String t : e.entityTags()) if (t.startsWith("dqboss.") && Kho2.mot("boss", t.substring(7)) != null) return e;
			return null;
		}

		// ---------- 3A-11 ----------
		private double chiu() {
			ServerPlayer p = p();
			p.setHealth(p.getMaxHealth());
			p.damageCooldownTime = 0;
			double truoc = p.getHealth();
			b.lenh("damage " + A + " 8 minecraft:mob_attack by " + bia.getStringUUID());
			double mat = truoc - p.getHealth();
			p.setHealth(p.getMaxHealth());
			return mat;
		}

		private void chiuDon() {
			String ma = "3A-11";
			dau(ma);
			lam(ma, () -> bia = bia(0, 2, 20));
			nghi(ma, 12);
			lam(ma, () -> {
				s[0] = chiu();
				String m = Kho2.tatCa("vukhi").keySet().stream().filter(x -> LoRen.bacCay(x) == 12 && Json2.so(Mon2.duLieu(x), "giap", 0) == 0).findFirst().orElseThrow();
				cam(tao(m));
			});
			nghi(ma, 12);
			lam(ma, () -> {
				double mat = chiu(), can = LoRen.chiu(LoRen.bac(12));
				b.kiem(ma + " cam mon bac XII chiu khoang mot nua", s[0] > 0 && gan(mat / s[0], can, 0.06), "tay khong " + so(s[0]) + ", cam mon " + so(mat) + ", ti le " + so(mat / s[0]) + ", can " + so(can));
				CongTac.dat("nd.vukhi", false);
			});
			nghi(ma, 11);
			lam(ma, () -> {
				double mat = chiu();
				b.kiem(ma + " tat nd.vukhi thi chiu nhu thuong trong 10 tick", gan(mat, s[0], 0.03), "tay khong " + so(s[0]) + ", tat cong tac " + so(mat));
			});
			b.lam(() -> CongTac.dat("nd.vukhi", true)); // luôn chạy, kể cả khi dòng này đã hỏng
		}

		// ---------- 3A-12 ----------
		private void vongHoi() {
			String ma = "3A-12", m = "doc_bai_trieu_mo_neo";
			dau(ma);
			lam(ma, () -> {
				nghe();
				cam(tao(m));
				bia = bia(0, 7, 1000);
			});
			nghi(ma, 22);
			lam(ma, () -> {
				ServerPlayer p = p();
				p.lookAt(EntityAnchorArgument.Anchor.EYES, bia.getBoundingBox().getCenter());
				bam(p);
				s[0] = ChayDong.HOI.con(ChayDong.khoaHoi(p.getUUID(), "moc_keo"), Nhip2.tick());
				s[1] = bia.getHealth();
				b.kiem(ma + " lan dau ra chieu va vao hoi", s[1] < 1000 && s[0] > 0 && p.getCooldowns().isOnCooldown(p.getMainHandItem()), "bia mat " + so(1000 - s[1]) + ", hoi " + (int) s[0] + " tick, co vong tren mon " + p.getCooldowns().isOnCooldown(p.getMainHandItem()));
			});
			nghi(ma, 10);
			lam(ma, () -> {
				ServerPlayer p = p();
				p.lookAt(EntityAnchorArgument.Anchor.EYES, bia.getBoundingBox().getCenter());
				bam(p);
				int con = ChayDong.HOI.con(ChayDong.khoaHoi(p.getUUID(), "moc_keo"), Nhip2.tick());
				b.kiem(ma + " lan hai khong ra chieu, hoi chay tiep", bia.getHealth() == s[1] && con > 0 && con < s[0], "bia " + so(bia.getHealth()) + ", hoi con " + con + " tick");
				kiemChu(ma, "hien cau doi", "đợi " + ChayDong.giay(con) + " giây nữa");
			});
		}

		// ---------- 3A-13 ----------
		private void dongDau() {
			String ma = "3A-13", vung = "cay_chu_su_04", no = "cay_phong_an_su_07_a", an = "cay_hiep_si_07_b";
			List<Double> nhat = new ArrayList<>();
			int[] t = {0};
			dau(ma);
			lam(ma, () -> {
				cam(tao(vung));
				bia = bia(0, 1.8, 1000);
			});
			nghi(ma, 3); // chỉ số của món vừa cầm vào người ở tick sau
			lam(ma, () -> s[0] = danh(p(), bia, false));
			nghi(ma, 25);
			lam(ma, () -> {
				s[1] = bia.getHealth();
				bam(p());
			});
			doi(ma, "chem trong vung", 90, () -> {
				if (++t[0] % 12 == 0) nhat.add(danh(p(), bia, true)); // giữ khung bất tử: nhịp của vùng không được nuốt nhát chém
				return nhat.size() >= 4;
			});
			lam(ma, () -> {
				double tong = nhat.stream().mapToDouble(x -> x).sum(), cuaVung = s[1] - bia.getHealth() - tong;
				b.kiem(ma + " Vung He: nhat chem trong vung tru du nhu ngoai vung", s[0] > 0 && nhat.stream().allMatch(x -> gan(x, s[0], 0.03)), "ngoai vung " + so(s[0]) + ", trong vung " + nhat.stream().map(Thu2A::so).toList());
				b.kiem(ma + " Vung He: vung tu gay don", cuaVung > 0, "vung lay " + so(cuaVung) + " mau, moi nhip can " + so(GayDon.goc(p()) * thamSo(vung, "vung_he", "he")));
			});
			dau(ma);
			lam(ma, () -> {
				nghe();
				cam(tao(no));
				bia = bia(0, 2, 1000);
			});
			nghi(ma, 3);
			lam(ma, () -> {
				bam(p());
				s[2] = Nhip2.tick();
				s[3] = danh(p(), bia, false);
			});
			nghi(ma, 12);
			lam(ma, () -> {
				s[3] += danh(p(), bia, false);
				s[4] = bia.getHealth();
			});
			doi(ma, "Ghi No het gio", 200, () -> Nhip2.tick() > s[2] + thamSo(no, "ghi_no", "lau") + 3);
			lam(ma, () -> {
				double doi = s[4] - bia.getHealth(), can = DongGhiNo.tien(s[3], thamSo(no, "ghi_no", "phan"), GayDon.goc(p()));
				b.kiem(ma + " Ghi No: doi dung mot phan so da danh, khong nhan hai lan", can > 0 && gan(doi, can, 0.1), "hai nhat " + so(s[3]) + ", can doi " + so(can) + ", mat that " + so(doi));
				int bao = kenh == null ? -1 : soTrong(kenh.chu, Pattern.compile("đòi thêm (\\d+) sát thương"));
				if (bao < 0) boQua(ma + " Ghi No", "khong doc duoc cau doi them");
				else b.kiem(ma + " Ghi No: so bao bang mau that mat", Math.abs(bao - doi) <= Math.max(1, doi * 0.05), "bao " + bao + ", mat " + so(doi));
			});
			nhat13An(ma, an);
		}

		private void nhat13An(String ma, String an) {
			List<Double> nhat = new ArrayList<>();
			int[] t = {0};
			dau(ma);
			lam(ma, () -> {
				cam(tao(an));
				bia = bia(0, 2, 1000);
				s[5] = thamSo(an, "dau_an", "chong");
				s[6] = 0;
				s[8] = 0;
			});
			doi(ma, "danh du dau", 200, () -> {
				if (++t[0] % 12 == 0) {
					nhat.add(danh(p(), bia, true));
					s[7] = bia.getHealth();
				} else if (!nhat.isEmpty() && s[7] - bia.getHealth() > 0.01) {
					s[6] += s[7] - bia.getHealth(); // máu mất giữa hai nhát là của dấu bùng
					s[8] = nhat.size();
					s[7] = bia.getHealth();
				}
				return nhat.size() > s[5] && t[0] % 12 == 6;
			});
			lam(ma, () -> {
				double can = GayDon.goc(p()) * thamSo(an, "dau_an", "he");
				b.kiem(ma + " Dau An: bung dung sau nhat thu " + (int) s[5], s[8] == s[5] && gan(s[6], can, 0.1), "bung sau nhat " + (int) s[8] + ", can " + so(can) + ", mat " + so(s[6]));
				b.kiem(ma + " Dau An: moi nhat tru deu, nhat sau cu bung khong bi nuot", nhat.getFirst() > 0 && nhat.stream().allMatch(x -> gan(x, nhat.getFirst(), 0.03)), nhat.stream().map(Thu2A::so).toList());
			});
		}

		// ---------- 3A-14 ----------
		private void noVaChia() {
			String ma = "3A-14", no = "cay_hoa_khi_su_01", chia = "cay_tien_thu_04";
			int moi = (int) thamSo(no, "no_lan", "moi");
			int[] t = {0};
			dau(ma);
			lam(ma, () -> {
				cam(tao(no));
				bia = bia(0, 2, 1000);
				bia2 = bia(1.2, 2.6, 1000);
				bia3 = bia(-1.2, 2.6, 1000);
			});
			doi(ma, "don " + (moi - 1) + " nhat", moi * 2 + 10, () -> {
				if (++t[0] % 2 == 0) danh(p(), bia, false);
				return t[0] >= (moi - 1) * 2;
			});
			nghi(ma, 3);
			lam(ma, () -> {
				b.kiem(ma + " No Lan: " + (moi - 1) + " nhat thi chua no", bia2.getHealth() == 1000 && bia3.getHealth() == 1000, so(bia2.getHealth()) + " va " + so(bia3.getHealth()));
				bia.setHealth(1);
				danh(p(), bia, false);
				b.kiem(ma + " No Lan: nhat thu " + moi + " la don ket lieu", !bia.isAlive(), "bia con " + bia.getHealth());
			});
			nghi(ma, 3);
			lam(ma, () -> {
				double can = GayDon.goc(p()) * thamSo(no, "no_lan", "he"), x = 1000 - bia2.getHealth(), y = 1000 - bia3.getHealth();
				b.kiem(ma + " No Lan: don ket lieu tinh mot nhat, hai con ben canh mat mau", gan(x, can, 0.1) && gan(y, can, 0.1), "can " + so(can) + ", mat " + so(x) + " va " + so(y));
			});
			dau(ma);
			lam(ma, () -> {
				cam(tao(chia));
				bia = bia(0, 2, 1);
				bia2 = bia(1.2, 2, 1000);
				bia3 = bia(-2, 2.8, 1000);
			});
			nghi(ma, 3);
			lam(ma, () -> {
				danh(p(), bia, false);
				b.kiem(ma + " Phan Doi: con mot mau nga", !bia.isAlive(), "bia con " + bia.getHealth());
			});
			nghi(ma, 3);
			lam(ma, () -> {
				double can = GayDon.goc(p()) * thamSo(chia, "phan_doi", "he"), x = 1000 - bia2.getHealth(), y = 1000 - bia3.getHealth();
				b.kiem(ma + " Phan Doi: con gan nhat an mot phan don, con xa hon thi khong", gan(x, can, 0.1) && y == 0, "can " + so(can) + ", con gan mat " + so(x) + ", con xa mat " + so(y));
			});
		}
	}
}
