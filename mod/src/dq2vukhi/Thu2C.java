package dq2vukhi;

import com.google.gson.JsonObject;
import dq2nen.BaiThu2;
import dq2nen.Bat;
import dq2nen.Goi2;
import dq2nen.Kho2;
import dq2nen.Khoi2;
import dq2nen.KhoiTam;
import dq2nen.Mon2;
import dq2nen.Nhip2;
import dq2nen.Noi;
import dq2nen.loi.Json2;
import dq2vai.BuocDau;
import dq2vai.ChieuVai;
import dq2vai.DqVai;
import dq2vai.SoVai;
import dq2vai.VaiTienThu;
import dqchung.CongTac;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.Man;
import dqchung.TreoMay;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.hoglin.Hoglin;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.Logger;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Property;
import org.jspecify.annotations.Nullable;

/**
 * Bài thử "mon-3" (/dq20 thu mon-3, chỉ trên máy thử): chiêu của các vai và trang bước đầu, dòng 28 tới 40 của bảng 3A.
 * Mọi việc diễn ra trong một phòng kín sáng đèn dựng tạm giữa trời; một dòng hỏng thì bỏ phần còn lại của dòng ấy, dòng sau vẫn chạy.
 */
public final class Thu2C implements Goi2 {
	private static final String A = "ThuMon3A", B = "ThuMon3B";
	/** Phòng thử: nửa dài, nửa rộng, số lớp trống bên trong. Nền dày hai lớp. */
	private static final int DAI = 21, RONG = 11, CAO = 14;
	private static final String DAT_NGUOI = "minecraft:mob_attack", CHUNG = "minecraft:generic", NGUOI_DANH = "minecraft:player_attack";
	private static final String BOSS_NGAT = "bai_trieu_trong_thu";
	private static final Identifier TOC_TRONG = Identifier.fromNamespaceAndPath("thapdem", "vai_trong_tran_toc");

	@Override
	public void dangKy() {
		BaiThu2.dang("mon-3", b -> new Luot(b).soan());
	}

	// ---- phần tính, không đụng game ----

	static double trungVi(double... so) {
		double[] a = so.clone();
		Arrays.sort(a);
		int n = a.length;
		return n == 0 ? Double.NaN : n % 2 == 1 ? a[n / 2] : (a[n / 2 - 1] + a[n / 2]) / 2;
	}

	/** Sai lệch không quá sai; NaN là không đạt. */
	static boolean gan(double a, double b, double sai) {
		return Math.abs(a - b) <= sai;
	}

	static boolean trong(double v, double tu, double den) {
		return v >= tu && v <= den;
	}

	static int demChu(String chu, String con) {
		return con.isEmpty() ? 0 : (chu.length() - chu.replace(con, "").length()) / con.length();
	}

	static String so(double v) {
		return String.format(Locale.ROOT, "%.3f", v);
	}

	// ---- đọc trạng thái không công khai của các hệ ----

	private static Field truong(Class<?> lop, String ten) throws NoSuchFieldException {
		for (Class<?> c = lop; c != null; c = c.getSuperclass()) {
			for (Field f : c.getDeclaredFields()) if (f.getName().equals(ten)) {
				f.setAccessible(true);
				return f;
			}
		}
		throw new NoSuchFieldException(lop.getName() + "." + ten);
	}

	private static Object tinh(Class<?> lop, String ten) throws ReflectiveOperationException {
		return truong(lop, ten).get(null);
	}

	private static Object cua(Object o, String ten) throws ReflectiveOperationException {
		return truong(o.getClass(), ten).get(o);
	}

	/** Gọi một hàm theo tên và số tham số; hàm ném lỗi thì ném ra lỗi gốc. */
	private static Object goi(Class<?> lop, @Nullable Object o, String ten, Object... thamSo) throws Exception {
		for (Method m : lop.getDeclaredMethods()) {
			if (!m.getName().equals(ten) || m.getParameterCount() != thamSo.length || m.isSynthetic()) continue;
			m.setAccessible(true);
			try {
				return m.invoke(o, thamSo);
			} catch (InvocationTargetException e) {
				throw e.getCause() instanceof Exception x ? x : e;
			}
		}
		throw new NoSuchMethodException(lop.getName() + "." + ten);
	}

	/**
	 * Gom các dòng ERROR của mod 2.0 ghi trong lúc bài chạy. Phải gắn vào logger gốc: gắn thẳng vào "dq2" thì log4j dựng cho nó một cấu hình riêng
	 * thừa hưởng additive=false của gốc, từ đó mọi dòng của mod chỉ còn chảy vào đây, log server câm cho tới lần mở sau.
	 */
	static final class NgheLog extends AbstractAppender {
		final Queue<String> loi = new ConcurrentLinkedQueue<>();

		NgheLog() {
			super("dq2-thu-mon-3", null, null, true, Property.EMPTY_ARRAY);
		}

		@Override
		public void append(LogEvent e) {
			String chu = e.getMessage().getFormattedMessage();
			if (e.getLevel() == Level.ERROR && "dq2".equals(e.getLoggerName()) && chu.startsWith("[Vai]")) loi.add(chu);
		}

		void gan() {
			start();
			((Logger) LogManager.getRootLogger()).addAppender(this);
		}

		void go() {
			((Logger) LogManager.getRootLogger()).removeAppender(this);
			stop();
		}
	}

	private interface Dung {
		boolean dung() throws Exception;
	}

	/** Một lượt chạy bài. Mọi trạng thái nằm ở đây, không có biến tĩnh nào phải dọn. */
	private static final class Luot {
		private final BaiThu2.Bai b;
		private final ServerLevel w;
		private final List<Entity> vat = new ArrayList<>();
		private final Map<String, Boolean> congTac = new LinkedHashMap<>();
		private final Set<UUID> nguoiGia = new HashSet<>();
		private final List<String> daRa = new ArrayList<>();
		private final ChieuVai.DaDung ngheChieu = (p, vai, chieu) -> daRa.add(chieu);
		private final NgheLog log = new NgheLog();
		private final NhacCho nhac = new NhacCho();
		/** Mã trận của con boss gọi để thử ngắt chiêu. */
		private final UUID maTran = UUID.randomUUID();
		private String dong = "3A";
		private boolean bo, daXay;
		/** Phần cộng tốc của Trống Trận đo ngay tick đầu người giả có mặt lại. */
		private double tocLucVao;
		/** Tâm phòng: ô người đứng (ngay trên mặt nền). */
		private BlockPos tam;

		Luot(BaiThu2.Bai b) {
			this.b = b;
			w = b.s.overworld();
			BlockPos sinh = w.getRespawnData().pos();
			tam = new BlockPos(sinh.getX() + 40, 240, sinh.getZ() + 40);
		}

		// ---- khung chạy: lỗi ở một dòng không kéo theo dòng khác ----

		private void hong(Throwable e) {
			bo = true;
			kiem("nem loi, bo phan con lai cua dong", false, e);
			Khoi2.LOG.error("[Thu] chi tiet loi o dong {}", dong, e);
		}

		private void lam(BaiThu2.Viec v) {
			b.lam(() -> {
				if (bo) return;
				try {
					v.chay();
				} catch (Exception | LinkageError e) {
					hong(e);
				}
			});
		}

		private void cho(String y, int han, Dung d) {
			int[] n = {0};
			b.doi(y, han + 20, () -> {
				if (bo) return true;
				try {
					if (d.dung()) return true;
				} catch (Exception | LinkageError e) {
					hong(e);
					return true;
				}
				nhac.cho(dong + " " + y, n[0], han);
				if (++n[0] < han) return false;
				kiem("qua " + han + " tick: " + y, false, "");
				return bo = true;
			});
		}

		private void nghi(int tick) {
			theo(tick, () -> {});
		}

		/** Chạy v mỗi tick, trong tick tick. */
		private void theo(int tick, BaiThu2.Viec v) {
			int[] n = {0};
			cho("theo doi", tick + 5, () -> {
				v.chay();
				return ++n[0] >= tick;
			});
		}

		private void kiem(String y, boolean dung, Object thay) {
			b.kiem(dong + " " + y, dung, thay);
		}

		private void ghi(String chu) {
			Khoi2.LOG.info("[Thu] GHI {}: {}", dong, chu);
		}

		private void boQua(String lyDo) {
			Khoi2.LOG.info("[Thu] BO QUA {}: {}", dong, lyDo);
		}

		private void moDong(String so) {
			b.lam(() -> {
				dong = so;
				bo = false;
			});
			int[] che = {0};
			for (String t : List.of(A, B)) {
				lam(() -> {
					if (b.nguoi(t) != null) return;
					b.lenh("player " + t + " spawn");
					che[0] = 65; // người vừa vào chưa ăn đòn trong ba giây đầu
				});
				cho(t + " co mat", 200, () -> b.nguoi(t) != null);
			}
			cho("nguoi vua vao het duoc che", 80, () -> che[0]-- <= 0);
			lam(() -> {
				donPhong();
				goi(ChieuVai.class, null, "xoa");
				for (String t : List.of(A, B)) {
					ServerPlayer p = dung(t, t.equals(A) ? 0 : -10, t.equals(A) ? 0 : 6, -90, t.equals(A) ? 20 : 1000);
					nguoiGia.add(p.getUUID());
					TreoMay.ep(p.getUUID(), false);
					vai(p, "", 0);
				}
			});
			nghi(5);
		}

		// ---- người giả ----

		private ServerPlayer nguoi(String ten) {
			ServerPlayer p = b.nguoi(ten);
			if (p == null) throw new IllegalStateException(ten + " khong con trong server");
			return p;
		}

		private static String ten(ServerPlayer p) {
			return p.getGameProfile().name();
		}

		/** Đưa người giả tới chỗ (x, z) so với tâm phòng, khoẻ, no, không hiệu ứng; máu tối đa mau. Không bị đẩy lùi. */
		private ServerPlayer dung(String ten, double x, double z, float yaw, double mau) {
			ServerPlayer p = nguoi(ten);
			if (Guc.dangGuc(p)) Guc.ep(p, false);
			p.setGameMode(GameType.SURVIVAL);
			p.stopRiding();
			p.stopUsingItem();
			p.removeAllEffects();
			p.clearFire();
			p.teleportTo(w, cho(x, z).x, cho(x, z).y, cho(x, z).z, Set.of(), yaw, 0, true);
			p.setDeltaMovement(Vec3.ZERO);
			p.resetFallDistance();
			p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(mau);
			p.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
			p.setAbsorptionAmount(0);
			p.setHealth(p.getMaxHealth());
			p.getFoodData().setFoodLevel(20);
			p.getFoodData().setSaturation(5);
			p.damageCooldownTime = 0;
			return p;
		}

		private void raVao(String ten) {
			lam(() -> b.lenh("player " + ten + " kill"));
			cho(ten + " da thoat", 100, () -> b.nguoi(ten) == null);
			lam(() -> b.lenh("player " + ten + " spawn"));
			cho(ten + " vao lai", 200, () -> {
				ServerPlayer p = b.nguoi(ten);
				if (p == null) return false;
				tocLucVao = toc(p);
				return true;
			});
			lam(() -> dung(ten, ten.equals(A) ? 0 : -10, ten.equals(A) ? 0 : 6, -90, 1000)); // không để đứng ngoài trời cho quái cắn
			nghi(65); // người vừa vào chưa ăn đòn trong ba giây đầu
		}

		/** Nhận vai qua đúng cửa của game (bỏ qua ba mươi giây chờ đổi vai) rồi cầm món cây bậc ấy; bậc 0 là tay không. */
		private void vai(ServerPlayer p, String vai, int bac) throws Exception {
			((Map<?, ?>) tinh(Nhip2.class, "DANH_LUC")).remove(p.getUUID());
			if (!vai.isEmpty()) dat("vai." + vai, true);
			if (!DqVai.nhan(p, vai)) throw new IllegalStateException("khong nhan duoc vai " + vai);
			p.getInventory().clearContent();
			for (EquipmentSlot o : EquipmentSlot.values()) if (o != EquipmentSlot.BODY && o != EquipmentSlot.SADDLE) p.setItemSlot(o, ItemStack.EMPTY);
			if (bac > 0) cam(p, String.format(Locale.ROOT, "cay_%s_%02d", vai, bac));
		}

		private void cam(ServerPlayer p, String ma) {
			ItemStack s = Noi.mon.tao(ma, 0, p.registryAccess());
			if (s.isEmpty()) throw new IllegalStateException("khong dung duoc mon " + ma);
			p.setItemInHand(InteractionHand.MAIN_HAND, s);
		}

		/** Gõ /vai chieu như người chơi, bỏ hồi chiêu cũ; true khi chiêu ra được. */
		private boolean bam(ServerPlayer p, String nut) throws Exception {
			goi(ChieuVai.class, null, "xoa");
			if (nut.equals("cuoi")) goi(SoVai.class, null, "datVach", p, 100.0);
			int truoc = daRa.size();
			b.lenh("execute as " + ten(p) + " at " + ten(p) + " run vai chieu " + nut);
			return daRa.size() > truoc;
		}

		private void xoaHoSo(ServerPlayer p) throws ReflectiveOperationException {
			((AttachmentTarget) p).removeAttached((AttachmentType<?>) tinh(HoSo.class, "LOAI"));
		}

		private static void nham(ServerPlayer p, Entity e) {
			p.lookAt(EntityAnchorArgument.Anchor.EYES, e.getBoundingBox().getCenter());
		}

		private static float mau(LivingEntity e) {
			return e.getHealth() + e.getAbsorptionAmount();
		}

		/** Một đòn bằng lệnh /damage; trả máu mất thật. */
		private double don(LivingEntity nan, double st, String loai, @Nullable Entity ke) {
			nan.damageCooldownTime = 0;
			float truoc = mau(nan);
			b.lenh("damage " + nan.getUUID() + " " + st + " " + loai + (ke == null ? "" : " by " + ke.getUUID()));
			return truoc - mau(nan);
		}

		// ---- phòng thử, quái ----

		private Vec3 cho(double x, double z) {
			return new Vec3(tam.getX() + 0.5 + x, tam.getY(), tam.getZ() + 0.5 + z);
		}

		/** Đặt cả hộp khối, toạ độ so với tâm phòng; y 0 là chỗ chân người, -1 là mặt nền. */
		private void khoi(String khoi, int x1, int y1, int z1, int x2, int y2, int z2) {
			BlockPos p = tam.offset(x1, y1, z1), q = tam.offset(x2, y2, z2);
			b.lenh("fill " + p.getX() + " " + p.getY() + " " + p.getZ() + " " + q.getX() + " " + q.getY() + " " + q.getZ() + " minecraft:" + khoi);
		}

		private void donPhong() {
			vat.forEach(Entity::discard);
			vat.clear();
			AABB hop = new AABB(tam).inflate(DAI + 2, CAO + 2, RONG + 2);
			for (Entity e : w.getEntitiesOfClass(Entity.class, hop, e -> !(e instanceof Player))) e.discard();
			khoi("glowstone", -DAI, -2, -RONG, DAI, -2, RONG);
			khoi("glowstone hollow", -DAI, -1, -RONG, DAI, CAO, RONG);
			daXay = true;
		}

		/** Số ô mặt nền không còn nguyên. */
		private int nenHong() {
			int n = 0;
			for (BlockPos o : BlockPos.betweenClosed(tam.offset(-DAI, -1, -RONG), tam.offset(DAI, -1, RONG))) if (!w.getBlockState(o).is(Blocks.GLOWSTONE)) n++;
			return n;
		}

		private <T extends Mob> T quai(EntityType<T> loai, double x, double y, double z, float yaw, double mau, boolean ai) {
			T m = loai.create(w, EntitySpawnReason.COMMAND);
			if (m == null) throw new IllegalStateException("khong tao duoc " + loai);
			Vec3 c = cho(x, z);
			m.snapTo(c.x, c.y + y, c.z, yaw, 0);
			m.setYBodyRot(yaw);
			m.setYHeadRot(yaw);
			m.setNoAi(!ai);
			m.setPersistenceRequired();
			m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(mau);
			vat.add(m);
			w.addFreshEntity(m);
			m.setHealth(m.getMaxHealth());
			return m;
		}

		/** Bia thử: xác khô đứng yên, quay mặt về phía tây, 1000 máu. */
		private Mob bia(double x, double z) {
			return quai(EntityTypes.HUSK, x, 0, z, 90, 1000, false);
		}

		// ---- công tắc ----

		/** Nhớ trạng thái cũ ở lần đụng đầu. Bật khoá cha trước rồi mới đụng khoá con, không thì khoá con luôn đọc ra tắt. */
		private void dat(String khoa, boolean bat) {
			if (!CongTac.coKhoa(khoa)) throw new IllegalStateException("cong tac chua khai: " + khoa);
			congTac.computeIfAbsent(khoa, Bat::co);
			if (Bat.co(khoa) != bat) CongTac.dat(khoa, bat);
		}

		// ---- mở đầu, dọn ----

		void soan() {
			b.don(() -> Noi.boss.tan(maTran));
			b.don(() -> {
				vat.forEach(Entity::discard);
				vat.clear();
			});
			b.don(() -> {
				ChieuVai.DA_DUNG.remove(ngheChieu);
				log.go();
			});
			for (String t : List.of(A, B)) b.don(() -> {
				if (b.nguoi(t) instanceof ServerPlayer p) traNguoi(p);
			});
			b.don(() -> {
				if (daXay) {
					donPhong();
					khoi("air", -DAI, -2, -RONG, DAI, CAO, RONG);
				}
				b.lenh("forceload remove " + goc(-1) + " " + goc(1));
			});
			b.don(() -> {
				List<String> ds = new ArrayList<>(congTac.keySet());
				for (String k : ds.reversed()) CongTac.dat(k, congTac.get(k));
			});
			ghi("mo bai: goi " + A + ", " + B + ", dung phong o " + tam.toShortString());
			for (String t : List.of(A, B)) {
				lam(() -> b.lenh("player " + t + " spawn"));
				cho(t + " vao server", 200, () -> b.nguoi(t) != null);
				b.don(() -> b.lenh("player " + t + " kill"));
			}
			// người giả thoát rồi mới xoá được dòng của họ trong bảng tóm tắt và bản sao hồ sơ ghi lúc họ thoát
			b.don(() -> Nhip2.sau(60, () -> {
				try {
					((Map<?, ?>) tinh(HoSo.class, "BANG")).keySet().removeAll(nguoiGia);
					for (UUID u : nguoiGia) for (String tep : List.of("tepBanSao", "tepGiu")) {
						Files.deleteIfExists((Path) goi(HoSo.class, null, tep, u)); // CHO-PHEP: bản sao hồ sơ người giả do chính bài này sinh ra, chỉ có trên máy thử
					}
				} catch (Exception e) {
					Khoi2.LOG.warn("[Thu] khong don het ho so cua nguoi gia", e);
				}
			}));
			lam(() -> {
				log.gan();
				ChieuVai.DA_DUNG.add(ngheChieu);
				for (String k : List.of("nd", "nd.vukhi", "nd.congcu", "bac", "so2", "vai")) dat(k, true);
				// hai hệ này đổi số sát thương theo người đánh và theo tình huống, làm lệch các phép so
				dat("uyhiep", false);
				dat("cc", false);
				b.lenh("forceload add " + goc(-1) + " " + goc(1));
			});
			cho("nap dat quanh phong thu", 400, () -> w.isLoaded(tam.offset(-DAI, 0, -RONG)) && w.isLoaded(tam.offset(DAI, 0, RONG))
				&& w.isLoaded(tam.offset(-DAI, 0, RONG)) && w.isLoaded(tam.offset(DAI, 0, -RONG)));
			b.lam(() -> {
				if (bo) throw new IllegalStateException("canh thu khong dung duoc (xem dong HONG ngay tren), dung bai");
				for (BlockPos o : BlockPos.betweenClosed(tam.offset(-DAI, -2, -RONG), tam.offset(DAI, CAO, RONG))) {
					if (!w.getBlockState(o).isAir()) throw new IllegalStateException("cho dung phong khong trong: " + o.toShortString());
				}
				donPhong();
				dung(A, 0, 0, -90, 20);
				dung(B, -10, 6, -90, 20);
			});
			nghi(65);
			dong28();
			dong29();
			dong30();
			dong31();
			dong32();
			dong33();
			dong34();
			dong35();
			dong36();
			dong37();
			dong38();
			dong39();
			dong40();
			b.lam(() -> {
				dong = "3A-35";
				kiem("suot bai khong co dong ERROR nao mang [Vai]", log.loi.isEmpty(), log.loi.size() + " dong " + log.loi.stream().limit(3).toList());
			});
		}

		private String goc(int ben) {
			return (tam.getX() + ben * DAI) + " " + (tam.getZ() + ben * RONG);
		}

		private void traNguoi(ServerPlayer p) throws ReflectiveOperationException {
			if (Guc.dangGuc(p)) Guc.ep(p, false);
			KhoiTam.go(p.getUUID());
			TreoMay.ep(p.getUUID(), null);
			p.stopRiding();
			p.stopUsingItem();
			p.getInventory().clearContent();
			p.removeAllEffects();
			p.setAbsorptionAmount(0);
			p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(20);
			p.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0);
			p.setHealth(p.getMaxHealth());
			xoaHoSo(p);
		}

		// ---- 28: Thiết Vệ khiêu khích ----

		private void dong28() {
			moDong("3A-28");
			Map<Mob, Integer> nhamA = new LinkedHashMap<>();
			lam(() -> {
				vai(dung(A, 0, 0, -90, 1000), "thiet_ve", 12);
				dung(B, 8, 0, 90, 1000);
			});
			nghi(12);
			lam(() -> {
				ServerPlayer a = nguoi(A), c = nguoi(B);
				Hoglin h = quai(EntityTypes.HOGLIN, 3, 0, -2, 0, 1000, true);
				h.setImmuneToZombification(true);
				AbstractPiglin br = quai(EntityTypes.PIGLIN_BRUTE, 3, 0, 2, 0, 1000, true);
				br.setImmuneToZombification(true);
				for (Mob m : List.of(h, quai(EntityTypes.BREEZE, 4, 0, -1, 0, 1000, true), br, quai(EntityTypes.ZOMBIE, 4, 0, 1, 0, 1000, true))) {
					don(m, 1, NGUOI_DANH, c);
					m.setTarget(c);
					m.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, c);
					nhamA.put(m, 0);
				}
				kiem("truoc chieu ca bon nham ThuB", nhamA.keySet().stream().allMatch(m -> m.getTarget() == c), mucTieu(nhamA));
				boolean ra = bam(a, "1");
				kiem("Tran Dia: ca bon quay sang ThuA ngay", ra && nhamA.keySet().stream().allMatch(m -> m.getTarget() == a), ra + " " + mucTieu(nhamA));
			});
			theo(60, () -> nhamA.replaceAll((m, n) -> n + (m.getTarget() == b.nguoi(A) ? 1 : 0)));
			lam(() -> {
				StringBuilder s = new StringBuilder();
				nhamA.forEach((m, n) -> s.append(loai(m)).append(' ').append(n).append("/60 "));
				kiem("ba giay sau van nham ThuA phan lon thoi gian", nhamA.values().stream().allMatch(n -> n >= 40), s.toString().strip());
				donPhong();
				dung(A, 0, 0, -90, 1000);
				dung(B, 8, 0, 90, 1000);
				Mob r = quai(EntityTypes.WARDEN, 4, 0, 0, 0, 1000, true);
				r.setTarget(nguoi(B));
				nhamA.clear();
				nhamA.put(r, 0);
				boolean ra = bam(nguoi(A), "1");
				ghi("warden ngay sau Tran Dia: ra chieu " + ra + ", " + mucTieu(nhamA));
			});
			theo(20, () -> nhamA.replaceAll((m, n) -> n + (m.getTarget() == b.nguoi(A) ? 1 : 0)));
			lam(() -> ghi("warden nham ThuA " + nhamA.values() + " tren 20 tick dau (boss chi bi ep 1 giay)"));
		}

		private static String loai(Entity e) {
			return BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath();
		}

		private static String mucTieu(Map<Mob, Integer> ds) {
			List<String> ra = new ArrayList<>();
			for (Mob m : ds.keySet()) ra.add(loai(m) + "->" + (m.getTarget() == null ? "khong ai" : m.getTarget().getName().getString()));
			return String.join(", ", ra);
		}

		// ---- 29: Hiệp Sĩ ----

		private void dong29() {
			moDong("3A-29");
			Mob[] z = new Mob[1];
			double[] so = new double[2];
			lam(() -> {
				vai(dung(A, 0, 0, -90, 20), "hiep_si", 12);
				dung(B, 5, 0, 90, 20);
				z[0] = bia(8, 3);
			});
			nghi(25);
			lam(() -> {
				ServerPlayer a = nguoi(A), c = nguoi(B);
				boolean ra = bam(a, "cuoi");
				don(a, 1000, CHUNG, null);
				kiem("Thanh Luy: ThuA an 1000 con dung 1 mau, khong guc", ra && a.isAlive() && a.getHealth() == 1 && !Guc.dangGuc(a), ra + ", mau " + a.getHealth() + ", guc " + Guc.dangGuc(a));
				don(c, 1000, CHUNG, null);
				kiem("ThuB dung canh cung duoc giu lai", c.isAlive() && c.getHealth() == 1 && !Guc.dangGuc(c), "mau " + c.getHealth() + ", guc " + Guc.dangGuc(c));
			});
			lam(() -> {
				dung(A, 0, 0, -90, 200);
				dung(B, 5, 0, 90, 200);
			});
			nghi(25);
			lam(() -> {
				ServerPlayer a = nguoi(A), c = nguoi(B);
				so[0] = don(c, 10, DAT_NGUOI, z[0]);
				nham(a, c);
				boolean ra = bam(a, "1");
				float truoc = mau(a);
				so[1] = don(c, 10, DAT_NGUOI, z[0]);
				double tra = truoc - mau(a), chiu = Json2.so(Kho2.mot("vai", "hiep_si"), "chiu", 1), dung = so[1] * 0.35 / 0.65 * chiu;
				kiem("Ganh The: ThuB mat it hon 35 %", ra && so[0] > 0 && gan(so[1] / so[0], 0.65, 0.02), so(so[0]) + " con " + so(so[1]));
				kiem("ThuA mat dung phan ganh (nhan he so chiu cua vai)", dung > 0 && gan(tra, dung, 0.05), so(tra) + ", dung ra " + so(dung));
			});
			lam(() -> {
				dung(A, -17, 0, -90, 200);
				dung(B, 17, 0, 90, 200);
			});
			nghi(12);
			lam(() -> {
				ServerPlayer a = nguoi(A);
				b.lenh("effect give " + A + " minecraft:absorption 60 0 true");
				so[0] = a.getAbsorptionAmount();
				boolean ra = bam(a, "1");
				so[1] = a.getAbsorptionAmount();
				kiem("khong co ban trong 12 khoi: dung khien 12 % mau", ra && so[0] > 0 && gan(so[1] - so[0], 0.12 * a.getMaxHealth(), 0.1), "tao vang " + so[0] + ", them khien thanh " + so[1]);
			});
			nghi(110);
			lam(() -> kiem("gan 6 giay khien van con", nguoi(A).getAbsorptionAmount() == so[1], nguoi(A).getAbsorptionAmount()));
			nghi(16);
			lam(() -> kiem("sau 6 giay het khien, phan tao vang con nguyen", nguoi(A).getAbsorptionAmount() == so[0], nguoi(A).getAbsorptionAmount()));
		}

		// ---- 30: Cuồng Chiến ----

		private void dong30() {
			moDong("3A-30");
			float[] so = new float[2];
			lam(() -> vai(dung(A, 0, 0, -90, 200), "cuong_chien", 5));
			nghi(12);
			lam(() -> {
				ServerPlayer a = nguoi(A);
				boolean ra = bam(a, "1");
				float sau = a.getHealth();
				Mob m = quai(EntityTypes.HUSK, 2, 0, 0, 90, 1, false);
				don(m, 50, NGUOI_DANH, a);
				double hoi = a.getHealth() - sau;
				kiem("Doi Mau tra 12 % mau", ra && gan(sau, 0.88 * a.getMaxHealth(), 0.1), sau + " tren " + a.getMaxHealth());
				// bậc V chưa chọn nhánh nên chiêu chỉ chạy 70 %: hút 2 % x 0,7 máu tối đa
				kiem("ha quai 1 mau: hoi dung mot lan", !m.isAlive() && gan(hoi, 0.014 * a.getMaxHealth(), 0.1), "hoi " + so(hoi) + ", dung ra " + so(0.014 * a.getMaxHealth()));
			});
			lam(() -> dung(A, 0, 0, -90, 200));
			lam(() -> {
				ServerPlayer a = nguoi(A);
				boolean ra = bam(a, "cuoi");
				for (int i = 0; i < 2; i++) don(quai(EntityTypes.HUSK, 2, 0, i, 90, 1, false), 50, NGUOI_DANH, a);
				if (!ra) throw new IllegalStateException("khong ra duoc Bua Tiec Tro");
				if (!Guc.ep(a, true)) {
					boQua("khong lam guc duoc nguoi gia (thieu mod Hardcore Revival), chua thu Bua Tiec luc guc");
					bo = true;
				}
			});
			nghi(10);
			lam(() -> {
				ServerPlayer a = nguoi(A);
				kiem("do day duoc", Guc.ep(a, false), a.getHealth());
				a.setHealth(100);
				a.heal(20);
			});
			nghi(5);
			lam(() -> {
				so[0] = nguoi(A).getHealth();
				kiem("do day xong hoi mau khong bi chan", so[0] >= 119, so[0]);
			});
			theo(130, () -> { // Bữa Tiệc bậc V dài 120 tick: theo quá lúc tàn
				float nay = nguoi(A).getHealth();
				so[1] = Math.max(so[1], nay - so[0]);
				so[0] = nay;
			});
			lam(() -> kiem("tiec tan khong tra 8 % mau cua hai con da ha", so[1] < 6, "lan hoi lon nhat trong mot tick " + so[1]));
		}

		// ---- 31: Thương Kỵ ----

		private void dong31() {
			moDong("3A-31");
			Vec3[] dau = new Vec3[1];
			double[] do_ = new double[2];
			lam(() -> vai(dung(A, -18, 0, -90, 200), "thuong_ky", 12));
			nghi(12);
			lam(() -> {
				dau[0] = nguoi(A).position();
				if (!bam(nguoi(A), "1")) throw new IllegalStateException("khong ra duoc Dam Lao");
			});
			nghi(25);
			lam(() -> {
				double xa = nguoi(A).position().subtract(dau[0]).horizontalDistance();
				kiem("Dam Lao di bo lao khoang 8 khoi", trong(xa, 7.5, 9.5), so(xa));
			});
			lam(() -> {
				ServerPlayer a = dung(A, -18, 0, -90, 200);
				AbstractHorse n = quai(EntityTypes.HORSE, -18, 0, 0, -90, 100, true);
				n.setTamed(true);
				n.setItemSlot(EquipmentSlot.SADDLE, new ItemStack(Items.SADDLE));
				if (!a.startRiding(n, true, true)) throw new IllegalStateException("khong len ngua duoc");
			});
			nghi(5);
			lam(() -> {
				ServerPlayer a = nguoi(A);
				a.setYRot(-90);
				a.setXRot(0);
				dau[0] = a.getRootVehicle().position();
				if (a.getRootVehicle() == a || !bam(a, "1")) throw new IllegalStateException("khong ra duoc Dam Lao tren ngua");
				// mỗi tick đi tối đa 1,5 khối nên 14 khối chia làm 10 tick: đo được cả khi ngựa không chạy dưới người giả
				double v = a.getRootVehicle().getDeltaMovement().horizontalDistance();
				kiem("Dam Lao cuoi ngua: ngua duoc day du van toc cho 14 khoi", gan(v * 10, 14, 0.05), so(v) + " khoi moi tick trong 10 tick");
			});
			nghi(30);
			lam(() -> {
				double xa = nguoi(A).getRootVehicle().position().subtract(dau[0]).horizontalDistance();
				if (xa < 0.5) boQua("ngua khong tu di khi nguoi gia cam cuong (may nguoi choi moi dieu khien ngua), quang cuoi 14 khoi phai do bang nguoi that");
				else kiem("Dam Lao cuoi ngua lao khoang 14 khoi", trong(xa, 13, 16), so(xa));
			});
			cotSang("cho thoang", () -> {}, 8.5, 11.5);
			lam(() -> {
				ServerPlayer a = dung(A, 0, 0, -90, 200);
				khoi("stone", -2, 3, -2, 2, 3, 2);
				boolean ra = bam(a, "cuoi");
				kiem("tran cach dau hon mot khoi: tu choi, vach con nguyen", !ra && SoVai.vach(a) == 100, ra + ", vach " + SoVai.vach(a));
				khoi("air", -2, 3, -2, 2, 3, 2);
			});
			cotSang("duoi tran thap", () -> khoi("stone", -2, 6, -2, 2, 6, 2), 2.5, 4.25);
			cotSang("trong nuoc", () -> {
				khoi("glass", -3, 0, -3, 3, 2, 3);
				khoi("water", -2, 0, -2, 2, 2, 2);
			}, 0.5, 11.5);
			ngatBoss();
		}

		/** Dựng Cột Sáng ở giữa phòng: cao nhất tới đâu, có mất máu, kẹt khối không, và có đánh trúng con đứng cạnh không. */
		private void cotSang(String o, BaiThu2.Viec canh, double tu, double den) {
			double[] cao = {0};
			boolean[] ket = {false};
			Mob[] m = new Mob[1];
			lam(() -> {
				donPhong();
				canh.chay();
				dung(A, 0, 0, -90, 200);
				m[0] = bia(1.6, 0);
			});
			nghi(5);
			lam(() -> {
				if (!bam(nguoi(A), "cuoi")) throw new IllegalStateException("khong ra duoc Cot Sang " + o);
			});
			theo(90, () -> {
				ServerPlayer a = nguoi(A);
				cao[0] = Math.max(cao[0], a.getY() - tam.getY());
				ket[0] |= !w.noCollision(a, a.getBoundingBox().deflate(0.05));
			});
			lam(() -> {
				ServerPlayer a = nguoi(A);
				kiem("Cot Sang " + o + ": len dung do cao", trong(cao[0], tu, den), so(cao[0]) + ", dung ra " + tu + " toi " + den);
				kiem("Cot Sang " + o + ": khong mat mau, khong ket khoi, cam xuong trung", a.getHealth() == a.getMaxHealth() && !ket[0] && mau(m[0]) < m[0].getMaxHealth(),
					"mau " + a.getHealth() + ", ket " + ket[0] + ", bia con " + mau(m[0]));
			});
		}

		/** Ngắt chiêu của một con boss thật: được một lần, lần hai trong 160 tick thì không, qua 160 tick lại được. */
		private void ngatBoss() {
			Object[] t = new Object[2];
			lam(() -> {
				donPhong();
				vai(dung(A, -4, 0, -90, 1000), "thuong_ky", 12);
				dat("nd.boss", true);
				if (!Noi.boss.goi(BOSS_NGAT, w, cho(4, 0), 1, 0.05, maTran, (ha, cong) -> {})) throw new IllegalStateException("khong goi duoc boss " + BOSS_NGAT);
				for (Object x : ((Map<?, ?>) tinh(Class.forName("dqboss.SoTran"), "dang")).values()) {
					if (cua(x, "boss") instanceof Mob m && m.level() == w && m.position().distanceTo(cho(4, 0)) < 16) t[0] = x;
				}
				if (t[0] == null) throw new IllegalStateException("khong thay tran cua boss vua goi");
				for (Object c : (List<?>) cua(cua(t[0], "loai"), "chieu")) {
					if (t[1] == null && (int) goi(c.getClass(), c, "ngat") > 0 && (int) goi(c.getClass(), c, "gd") <= 1) t[1] = c;
				}
				if (t[1] == null) throw new IllegalStateException("boss nay khong con chieu nao ngat duoc");
			});
			cho("boss vao tran", 200, () -> (int) cua(t[0], "tuoi") > 30 && !((List<?>) cua(t[0], "gan")).isEmpty());
			for (int lan = 1; lan <= 3; lan++) {
				int l = lan, luc[] = new int[1];
				if (lan == 3) cho("qua 160 tick tu lan ngat truoc", 200, () -> {
					nguoi(A).setHealth(1000);
					return (int) cua(t[0], "tuoi") - (int) cua(t[0], "lucNgat") >= 160;
				});
				lam(() -> {
					Mob m = (Mob) cua(t[0], "boss");
					if (m == null) throw new IllegalStateException("boss da bien mat");
					double x = Math.clamp(m.getX() - tam.getX() - 0.5 - 4, -19, 12), z = Math.clamp(m.getZ() - tam.getZ() - 0.5, -9, 9);
					ServerPlayer a = dung(A, x, z, -90, 1000);
					nham(a, m);
					if (cua(t[0], "dang") != null) goi(t[0].getClass(), t[0], "cat");
					goi(t[0].getClass(), t[0], "raChieu", t[1]);
					if (cua(t[0], "dang") == null) throw new IllegalStateException("boss khong ra duoc chieu");
					luc[0] = (int) cua(t[0], "lucNgat");
					if (!bam(a, "1")) throw new IllegalStateException("khong ra duoc Dam Lao vao boss");
				});
				nghi(12);
				lam(() -> {
					boolean ngat = (int) cua(t[0], "lucNgat") != luc[0];
					String y = l == 1 ? "Dam Lao ngat duoc chieu co co ngat" : l == 2 ? "ngat lien lan hai trong 160 tick: khong duoc" : "qua 160 tick lai ngat duoc";
					kiem(y, ngat == (l != 2), "ngat " + ngat + ", tick " + cua(t[0], "tuoi") + ", lan ngat gan nhat o " + cua(t[0], "lucNgat"));
				});
			}
			b.lam(() -> Noi.boss.tan(maTran));
			nghi(5);
		}

		// ---- 32: Ảnh Sát ----

		private void dong32() {
			moDong("3A-32");
			List<Mob> m = new ArrayList<>();
			boolean[] loi = new boolean[3];
			double[] ganTran = {99};
			lam(() -> {
				vai(dung(A, -4, 0, -90, 200), "anh_sat", 12);
				khoi("air", 3, -2, -10, 9, -1, -3); // hố thông xuống trời ngay sau lưng con thứ nhất
				m.add(bia(2, -6));
				khoi("stone", -1, 2, 5, 3, 2, 7); // trần sát đầu
				m.add(bia(0, 6));
				khoi("lava", 9, -1, 5, 11, -1, 7);
				m.add(bia(8, 6));
				khoi("stone", -1, 0, -9, 0, 3, -7); // tường sát lưng
				m.add(bia(-2, -8));
			});
			nghi(12);
			lam(() -> {
				if (!bam(nguoi(A), "cuoi")) throw new IllegalStateException("khong ra duoc Bay Buoc");
			});
			theo(30, () -> {
				ServerPlayer a = nguoi(A);
				loi[0] |= a.getY() < tam.getY() - 0.2;
				loi[1] |= !w.noCollision(a, a.getBoundingBox().deflate(0.05));
				loi[2] |= a.isInLava() || a.isOnFire();
				ganTran[0] = Math.min(ganTran[0], a.distanceTo(m.get(1)));
			});
			lam(() -> {
				ServerPlayer a = nguoi(A);
				kiem("Bay Buoc chem du bon con", m.stream().allMatch(e -> mau(e) < e.getMaxHealth()), m.stream().map(Luot::mau).toList());
				kiem("co that su nhay toi con duoi tran thap", ganTran[0] < 2, "gan nhat " + so(ganTran[0]) + " khoi");
				kiem("mep vuc: khong roi", !loi[0], "y " + so(a.getY() - tam.getY()));
				kiem("tran thap, tuong sat lung: khong ket khoi", !loi[1], loi[1]);
				kiem("canh dung nham: khong dinh lua, khong mat mau", !loi[2] && a.getHealth() == a.getMaxHealth(), loi[2] + ", mau " + a.getHealth());
			});
		}

		// ---- 33: Phong Ấn Sư ----

		private void dong33() {
			moDong("3A-33");
			lam(() -> vai(dung(A, -4, 0, -90, 1000), "phong_an_su", 12));
			nghi(12);
			for (EntityType<? extends Mob> k : List.of(EntityTypes.ZOMBIE, EntityTypes.SPIDER, EntityTypes.PHANTOM, EntityTypes.ENDERMAN)) {
				Mob[] m = new Mob[1];
				Vec3[] dau = new Vec3[1];
				double[] do_ = {99, 0, 0}; // gần nhất, trôi xa nhất sau khi tới nơi, tick tới nơi
				int[] n = {0};
				lam(() -> {
					donPhong();
					ServerPlayer a = dung(A, -4, 0, -90, 1000);
					m[0] = quai(k, 5, k == EntityTypes.PHANTOM ? 1.5 : 0, 0, 90, 1000, true);
					nham(a, m[0]);
					if (!bam(a, "1")) throw new IllegalStateException("Xich Troi khong bat duoc " + loai(m[0]));
				});
				theo(60, () -> {
					n[0]++;
					double xa = m[0].distanceTo(nguoi(A));
					do_[0] = Math.min(do_[0], xa);
					if (dau[0] == null && xa <= 3.6) {
						dau[0] = m[0].position();
						do_[2] = n[0];
					}
					if (dau[0] != null) do_[1] = Math.max(do_[1], m[0].position().distanceTo(dau[0]));
				});
				lam(() -> {
					double xa = m[0].distanceTo(nguoi(A));
					kiem("Xich Troi keo " + loai(m[0]) + " tu 9 khoi ve khoang 3 khoi", dau[0] != null && do_[0] >= 1.5, "gan nhat " + so(do_[0]) + ", toi noi o tick " + (int) do_[2]);
					kiem(loai(m[0]) + " dung yen toi het 3 giay", dau[0] != null && do_[1] <= 1.2 && trong(xa, 1.5, 4.5), "troi " + so(do_[1]) + ", cach " + so(xa));
				});
			}
			creeperDangPhong("Tuyet ky Phong An Su", "cuoi", 40);
		}

		/** Creeper đang phồng thì bị chiêu nut khoá: phải xẹp, còn sống và không ô nền nào vỡ. */
		private void creeperDangPhong(String y, String nut, int theoDoi) {
			Creeper[] c = new Creeper[1];
			float[] phong = new float[1];
			lam(() -> {
				donPhong();
				ServerPlayer a = dung(A, 0, 0, -90, 1000);
				c[0] = quai(EntityTypes.CREEPER, 2.2, 0, 0, 90, 1000, true);
				c[0].setTarget(a);
			});
			cho("creeper bat dau phong", 80, () -> {
				if (c[0].getTarget() == null) c[0].setTarget(nguoi(A));
				return c[0].getSwelling(1) > 0.3;
			});
			lam(() -> {
				phong[0] = c[0].getSwelling(1);
				if (!bam(nguoi(A), nut)) throw new IllegalStateException("khong ra duoc chieu " + nut);
			});
			nghi(theoDoi);
			lam(() -> {
				kiem(y + ": creeper dang phong thi xep, khong no", c[0].isAlive() && !c[0].isRemoved() && c[0].getSwelling(1) < Math.min(0.1, phong[0]), so(phong[0]) + " con " + so(c[0].getSwelling(1)));
				kiem(y + ": khong vo khoi nao", nenHong() == 0, nenHong() + " o hong");
				donPhong();
			});
		}

		// ---- 34: Chú Sư, Hoả Khí Sư ----

		private void dong34() {
			moDong("3A-34");
			lam(() -> vai(nguoi(A), "chu_su", 12));
			nghi(12);
			creeperDangPhong("Suong Cam", "2", 14);
			Mob[] z = new Mob[1];
			double[] giap = new double[1];
			lam(() -> {
				vai(dung(A, 0, 0, -90, 200), "hoa_khi_su", 12);
				z[0] = quai(EntityTypes.ZOMBIE, 6, 0, 0, 90, 1000, false);
				z[0].getAttribute(Attributes.ARMOR).setBaseValue(10);
			});
			nghi(12);
			lam(() -> {
				ServerPlayer a = nguoi(A);
				nham(a, z[0]);
				giap[0] = z[0].getAttributeValue(Attributes.ARMOR);
				boolean ra = bam(a, "2");
				double sau = z[0].getAttributeValue(Attributes.ARMOR);
				kiem("Dan Xuyen Giap khoet 40 % giap", ra && gan(sau / giap[0], 0.6, 0.01), so(giap[0]) + " con " + so(sau));
			});
			nghi(100);
			lam(() -> kiem("5 giay sau van con khoet", z[0].getAttributeValue(Attributes.ARMOR) < giap[0], so(z[0].getAttributeValue(Attributes.ARMOR))));
			nghi(25);
			lam(() -> kiem("sau 6 giay giap tra ve", z[0].getAttributeValue(Attributes.ARMOR) == giap[0], so(z[0].getAttributeValue(Attributes.ARMOR))));
			phao(5, 120, 145, false);
			phao(12, 200, 225, false);
			phao(12, 0, 15, true);
		}

		/** Khẩu pháo dựng ở món bậc này còn đứng bao lâu; guc: chủ gục ở tick 20 thì đếm từ lúc gục. */
		private void phao(int bac, int tu, int den, boolean guc) {
			BlockPos[] o = new BlockPos[1];
			int[] n = {0};
			lam(() -> {
				donPhong();
				vai(dung(A, 0, 0, -90, 200), "hoa_khi_su", bac);
				bia(10, 0);
			});
			nghi(12);
			lam(() -> {
				boolean ra = bam(nguoi(A), "cuoi");
				for (BlockPos x : BlockPos.betweenClosed(tam.offset(-4, -1, -4), tam.offset(4, 2, 4))) if (w.getBlockState(x).is(Blocks.POLISHED_BASALT) && KhoiTam.la(w, x)) o[0] = x.immutable();
				kiem("bac " + bac + ": dung duoc khau phao" + (guc ? " (roi cho chu guc)" : ""), ra && o[0] != null, o[0] == null ? "khong thay khoi" : o[0].subtract(tam).toShortString());
				if (o[0] == null) bo = true;
			});
			if (guc) {
				nghi(20);
				lam(() -> {
					if (Guc.ep(nguoi(A), true)) return;
					boQua("khong lam guc duoc nguoi gia (thieu mod Hardcore Revival), chua thu phao tat khi chu guc");
					bo = true;
				});
			}
			cho("khoi phao bien mat", 300, () -> {
				n[0]++;
				return !KhoiTam.la(w, o[0]) && w.getBlockState(o[0]).isAir();
			});
			lam(() -> {
				kiem(guc ? "chu guc thi phao tat ngay" : "phao bac " + bac + " mat dung gio", trong(n[0], tu, den), n[0] + " tick, dung ra " + tu + " toi " + den);
				if (guc) Guc.ep(nguoi(A), false);
			});
		}

		// ---- 35: Trống Trận ----

		private static double toc(ServerPlayer p) {
			AttributeModifier m = p.getAttribute(Attributes.MOVEMENT_SPEED).getModifier(TOC_TRONG);
			return m == null ? 0 : m.amount();
		}

		private void danhTrong() {
			lam(() -> {
				ServerPlayer a = dung(A, -4, 0, -90, 200);
				vai(a, "", 0); // thôi vai cho khúc cũ tắt hẳn: bấm nối vào khúc cũ mà lệch nhịp thì chỉ còn 60 % sức
				vai(a, "trong_tran", 12);
				dung(B, 0, 0, 90, 200);
			});
			nghi(25);
			lam(() -> {
				if (!bam(nguoi(A), "1")) throw new IllegalStateException("khong ra duoc Khai Hoan");
			});
			nghi(8);
			kiemToc("dung trong 14 khoi: duoc cong toc 5 %", 0.05);
		}

		private void kiemToc(String y, double dung) {
			lam(() -> kiem(y, gan(toc(nguoi(B)), dung, 1e-6), "phan cong toc cua ThuB " + toc(nguoi(B))));
		}

		private void dong35() {
			moDong("3A-35");
			danhTrong();
			lam(() -> dung(B, 18, 0, 90, 200));
			nghi(8);
			kiemToc("ra khoi vung: mat phan cong", 0);
			lam(() -> dung(B, 0, 0, 90, 200));
			nghi(8);
			kiemToc("vao lai vung: co lai", 0.05);
			lam(() -> vai(nguoi(A), "hiep_si", 12));
			nghi(8);
			kiemToc("nguoi danh trong doi vai: mat phan cong", 0);
			danhTrong();
			raVao(B);
			lam(() -> kiem("ThuB thoat ra vao lai: khong con ngay tu tick dau", tocLucVao == 0, "phan cong toc luc vua vao " + tocLucVao));
			danhTrong();
			// Lệnh kill lên người giả chỉ ngắt kết nối chứ không đi qua cái chết; đòn out_of_world giết được cả người đang gục lẫn chưa gục.
			lam(() -> b.lenh("damage " + B + " 100000 minecraft:out_of_world"));
			cho("ThuB chet hoac guc", 60, () -> b.nguoi(B) == null || !b.nguoi(B).isAlive() || Guc.dangGuc(b.nguoi(B)));
			lam(() -> {
				if (b.nguoi(B) != null && Guc.dangGuc(b.nguoi(B))) ghi("don out_of_world chi lam ThuB guc, chua chet han");
			});
			raVao(B);
			lam(() -> kiem("ThuB chet roi vao lai: khong con ngay tu tick dau", tocLucVao == 0, "phan cong toc luc vua vao " + tocLucVao));
		}

		// ---- 36: Tiễn Thủ ----

		private static int nhipTho(ServerPlayer p) throws Exception {
			Object c = ((Map<?, ?>) tinh(VaiTienThu.class, "CUNG")).get(p.getUUID());
			Object ten = c == null ? null : cua(c, "ten");
			return ten == null ? 0 : (int) goi(ten.getClass(), ten, "chuoi");
		}

		/** Giương hết cỡ rồi thả, như người chơi giữ chuột phải; nỏ thì nạp xong bấm thêm một lần. */
		private void ban(boolean xuongDat) {
			lam(() -> nguoi(A).startUsingItem(InteractionHand.MAIN_HAND));
			nghi(30);
			lam(() -> {
				ServerPlayer a = nguoi(A);
				if (xuongDat) a.setXRot(90);
				a.releaseUsingItem();
				ItemStack s = a.getMainHandItem();
				if (s.getItem() instanceof CrossbowItem) {
					if (!CrossbowItem.isCharged(s)) throw new IllegalStateException("no chua nap duoc ten");
					a.gameMode.useItem(a, w, s, InteractionHand.MAIN_HAND);
				}
			});
			nghi(15);
		}

		private void dong36() {
			moDong("3A-36");
			lam(() -> {
				ServerPlayer a = dung(A, -4, 0, -90, 200);
				vai(a, "tien_thu", 4);
				a.getInventory().setItem(9, new ItemStack(Items.ARROW, 64));
				bia(4, 0);
			});
			nghi(12);
			for (int i = 1; i <= 5; i++) {
				int l = i;
				banBia();
				lam(() -> {
					int c = nhipTho(nguoi(A));
					kiem("cung 2.0, mui thu " + l + " trung: Nhip Tho len " + l, c == l, c);
					((Mob) vat.getFirst()).setHealth(1000);
				});
			}
			ban(true);
			lam(() -> kiem("ban xuong dat: mat Nhip Tho", nhipTho(nguoi(A)) == 0, nhipTho(nguoi(A))));
			lam(() -> {
				ServerPlayer a = dung(A, -4, 0, -90, 200);
				cam(a, "cay_tien_thu_07_b");
			});
			nghi(12);
			banBia();
			lam(() -> kiem("no 2.0 cung tinh Nhip Tho", nhipTho(nguoi(A)) == 1, nhipTho(nguoi(A)) + ", " + Mon2.ma(nguoi(A).getMainHandItem())));
			lam(() -> {
				ServerPlayer a = nguoi(A);
				List<String> khong = new ArrayList<>(), co = new ArrayList<>();
				for (Item x : BuiltInRegistries.ITEM) {
					if (!(x instanceof ProjectileWeaponItem)) continue;
					a.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(x));
					(DqVai.dangCam(a) ? co : khong).add(BuiltInRegistries.ITEM.getKey(x).toString());
				}
				ghi("cung no khong mang dau mon 2.0 nen khong duoc tinh Nhip Tho: " + khong);
				kiem("chi cung no 2.0 cua vai moi duoc tinh", co.isEmpty() && !khong.isEmpty(), khong.size() + " loai khong tinh, " + co.size() + " loai tinh nham");
			});
		}

		private void banBia() {
			lam(() -> nham(nguoi(A), vat.getFirst()));
			ban(false);
		}

		// ---- 37: hệ số vai trên đòn thật ----

		private void dong37() {
			moDong("3A-37");
			Mob[] z = new Mob[1];
			Map<String, double[]> kq = new LinkedHashMap<>();
			lam(() -> {
				vai(dung(A, 0, 0, -90, 200), "hiep_si", 4);
				dung(B, -8, 0, -90, 200);
				z[0] = bia(1.8, 0);
				// Runeforged: mỗi nhát trúng con có giáp làm giáp ấy mỏng thêm, dồn tới một nửa và chỉ hết sau 80 tick không trúng, nên thế đo sau
				// luôn đau hơn thế đo trước. Con không giáp thì không có gì để làm mỏng.
				var giap = z[0].getAttribute(Attributes.ARMOR);
				giap.removeModifiers();
				giap.setBaseValue(0);
				ghi("giap cua bia " + so(z[0].getAttributeValue(Attributes.ARMOR)));
			});
			doHeSo(kq, z, "bat", () -> {});
			doHeSo(kq, z, "tat", () -> dat("vai.hiep_si", false));
			for (String v : List.of("phong_an_su", "trong_tran", "thiet_ve")) doHeSo(kq, z, v, () -> {
				dat("vai.hiep_si", true);
				vai(nguoi(B), v, 4);
			});
			lam(() -> {
				double[] bat = kq.get("bat"), tat = kq.get("tat"), tv = kq.get("thiet_ve");
				JsonObject hs = Kho2.mot("vai", "hiep_si"), dt = Kho2.mot("vai", "thiet_ve");
				double gay = Json2.so(hs, "gay", 1), chiu = Json2.so(hs, "chiu", 1);
				boolean mce = FabricLoader.getInstance().isModLoaded("mcendgame");
				ghi((mce ? "co" : "khong co") + " MCEndgame: ThuA danh ra " + so(tat[0]) + " khi tat vai, " + so(bat[0]) + " khi bat; chiu " + so(tat[1]) + " khi tat, " + so(bat[1]) + " khi bat");
				boQua("nua " + (mce ? "khong co" : "co") + " MCEndgame, vi may dang chay chi co mot bo mod; chay lai bai tren may kia roi so hai dong GHI");
				kiem("bat vai: don danh ra nhan dung he so cua vai", gan(bat[0] / tat[0], gay, 0.01), so(bat[0] / tat[0]) + ", dung ra " + gay);
				kiem("bat vai: don chiu nhan dung he so cua vai", gan(bat[1] / tat[1], chiu, 0.01), so(bat[1] / tat[1]) + ", dung ra " + chiu);
				for (String v : List.of("phong_an_su", "trong_tran")) {
					double[] x = kq.get(v);
					kiem(v + " dung canh khong cho phan nen", gan(x[0] / bat[0], 1, 0.005) && gan(x[1] / bat[1], 1, 0.005), so(x[0] / bat[0]) + " va " + so(x[1] / bat[1]));
				}
				double cong = 1 + Json2.so(dt, "ban_cong", 0), song = 1 / (1 + Json2.so(dt, "ban_song", 0));
				kiem("doi chung: thiet_ve dung canh thi co cho", gan(tv[0] / bat[0], cong, 0.01) && gan(tv[1] / bat[1], song, 0.01),
					so(tv[0] / bat[0]) + " va " + so(tv[1] / bat[1]) + ", dung ra " + so(cong) + " va " + so(song));
			});
		}

		/** Đo ba nhát đầy lực và ba đòn chịu ở một thế, lấy số giữa. */
		private void doHeSo(Map<String, double[]> kq, Mob[] z, String ten, BaiThu2.Viec the) {
			double[][] so = new double[2][3];
			lam(the);
			nghi(25); // phần của bạn đứng cạnh được nhớ một giây
			for (int i = 0; i < 3; i++) {
				int l = i;
				lam(() -> {
					ServerPlayer a = nguoi(A);
					z[0].setHealth(z[0].getMaxHealth());
					z[0].damageCooldownTime = 0;
					float truoc = mau(z[0]);
					a.attack(z[0]);
					so[0][l] = truoc - mau(z[0]);
					a.setHealth(a.getMaxHealth());
					so[1][l] = don(a, 10, DAT_NGUOI, z[0]);
				});
				nghi(18);
			}
			lam(() -> {
				kq.put(ten, new double[] {trungVi(so[0]), trungVi(so[1])});
				ghi("the " + ten + ": danh ra " + Arrays.toString(so[0]) + ", chiu " + Arrays.toString(so[1]));
				if (!(kq.get(ten)[0] > 0 && kq.get(ten)[1] > 0)) throw new IllegalStateException("don khong an o the " + ten);
			});
		}

		// ---- 38: đỡ trọn đòn bằng khiên ----

		private void dong38() {
			moDong("3A-38");
			Mob[] z = new Mob[1];
			double[] so = new double[1];
			lam(() -> {
				ServerPlayer a = dung(A, 0, 0, -90, 200);
				vai(a, "hiep_si", 5);
				a.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
				z[0] = quai(EntityTypes.ZOMBIE, 2, 0, 0, 90, 1000, false);
			});
			nghi(12);
			lam(() -> {
				goi(SoVai.class, null, "datVach", nguoi(A), 0.0);
				nguoi(A).startUsingItem(InteractionHand.OFF_HAND);
			});
			nghi(20); // giơ lâu rồi thì không phải đỡ đúng nhịp, vạch chỉ có phần "bi_danh"
			lam(() -> {
				ServerPlayer a = nguoi(A);
				boolean gio = a.isUsingItem();
				double mat = don(a, 4, DAT_NGUOI, z[0]), diem = Json2.so(Kho2.mot("vai", "hiep_si").getAsJsonObject("vach"), "bi_danh", 0);
				kiem("khien do tron don zombie", gio && mat == 0, "dang gio " + gio + ", mat " + so(mat));
				kiem("do tron van tang vach theo bi_danh", diem > 0 && gan(SoVai.vach(a), diem, 0.01), SoVai.vach(a) + ", dung ra " + diem);
				a.stopUsingItem();
			});
			nghi(15);
			lam(() -> {
				so[0] = don(nguoi(A), 4, DAT_NGUOI, z[0]);
				dat("vai", false);
			});
			nghi(25);
			lam(() -> {
				ServerPlayer a = nguoi(A);
				a.setHealth(a.getMaxHealth());
				double cu = don(a, 4, DAT_NGUOI, z[0]), chiu = Json2.so(Kho2.mot("vai", "hiep_si"), "chiu", 1);
				kiem("don sau khien chi khac luc tat vai dung bang he so chiu", cu > 0 && gan(so[0] / cu, chiu, 0.01), so(so[0]) + " tren " + so(cu) + ", dung ra " + chiu);
				boQua("so voi so cua ban cu: may thu khong chay hai ban mod cung luc, chi so voi luc tat vai (" + (FabricLoader.getInstance().isModLoaded("mcendgame") ? "co" : "khong co") + " MCEndgame)");
			});
			b.lam(() -> dat("vai", true));
		}

		// ---- 39: trang Bước đầu ----

		private void dong39() {
			moDong("3A-39");
			Mob[] q = new Mob[1];
			lam(() -> {
				dat("hd", true);
				dat("vai.hiep_si", true);
				for (String t : List.of(A, B)) xoaHoSo(nguoi(t));
				b.lenh("execute as " + A + " run so hd.buocdau");
				kiem("mo trang thi bat dau theo doi, chua viec nao xong", viec(A, "hd.bd") == 1 && viec(A, "hd.viec") == 0, viec(A, "hd.bd") + " " + viec(A, "hd.viec"));
				b.lenh("execute as " + A + " run vai Hiệp Sĩ");
			});
			cho("viec 1 tu danh dau", 160, () -> (viec(A, "hd.viec") & 1) != 0);
			nghi(110);
			lam(() -> kiem("nhan vai: viec 1 xong, qua 10 Tro Canh trao mot lan", viec(A, "hd.viec") == 1 && viec(A, "nl.tro_canh") == 10, viec(A, "hd.viec") + ", tro canh " + viec(A, "nl.tro_canh")));
			raVao(A);
			nghi(110);
			lam(() -> kiem("thoat vao lai: khong trao lan nua", viec(A, "hd.viec") == 1 && viec(A, "nl.tro_canh") == 10 && Noi.vai.vai(nguoi(A)).equals("hiep_si"),
				viec(A, "hd.viec") + ", tro canh " + viec(A, "nl.tro_canh") + ", vai " + Noi.vai.vai(nguoi(A))));
			lam(() -> {
				dat("nd.quai", true);
				dung(A, 0, 0, -90, 1000);
				for (var e : Kho2.tatCa("quai").entrySet()) {
					if (!Json2.chu(e.getValue(), "loai", "").equals("thu_dich") || Json2.co(e.getValue(), "nhap", false)) continue;
					q[0] = Noi.quai.goi(e.getKey(), w, cho(3, 0), null);
					if (q[0] != null) break;
				}
				if (q[0] == null) throw new IllegalStateException("khong goi duoc con quai 2.0 nao");
				vat.add(q[0]);
				ghi("con quai thu: " + Noi.quai.ma(q[0]));
			});
			// Có MCEndgame thì số của lệnh bị bỏ qua: tay không là 1, người vừa vào lại chưa vung nhát nào nên lực vung là 0 và chỉ còn một phần năm.
			// Vì vậy chỉ hạ máu xuống 1 một lần rồi đánh tới khi ngã: đặt lại 1 máu trước mỗi nhát thì con quái không bao giờ chết.
			lam(() -> {
				q[0].setHealth(1);
				double mat = don(q[0], 100000, NGUOI_DANH, nguoi(A));
				ghi("nhat dau lay " + so(mat) + " mau, con " + so(mau(q[0])) + ", giap " + so(q[0].getAttributeValue(Attributes.ARMOR)));
			});
			cho("ha con quai 2.0", 100, () -> {
				if (q[0].isAlive()) don(q[0], 100000, NGUOI_DANH, nguoi(A));
				return !q[0].isAlive();
			});
			nghi(2);
			lam(() -> {
				kiem("ha quai: viec 3 tu danh dau", (viec(A, "hd.viec") & 4) != 0, viec(A, "hd.viec"));
				HoSo.ghiSo(nguoi(A), Mon2.khoa("boss2." + BOSS_NGAT), 1);
				boQua("ha boss hang B that: ghi thang so lan ha vao ho so ThuA thay cho tran danh, con tran that thuoc bai thu-boss");
			});
			nghi(110);
			lam(() -> kiem("co so ha boss: viec 6 tu danh dau", (viec(A, "hd.viec") & 32) != 0, viec(A, "hd.viec")));
			lam(() -> {
				ServerPlayer c = nguoi(B);
				c.getInventory().setItem(9, new ItemStack(Items.NETHERITE_HELMET));
				// việc 6 cần cả lối vào Miền, mà lối ấy cần hệ công trình: phải thấy nó mở khi bật nd.boss thì dòng "chưa mở" lúc tắt mới có nghĩa.
				// Bật rồi trả lại ngay trong tick này để hai hệ ấy không kịp chạy nhịp nào.
				dat("nd.congtrinh", true);
				dat("mien", true);
				dat("nd.boss", true);
				b.lenh("execute as " + B + " run so hd.buocdau");
				String mo = trangBuocDau(c);
				dat("nd.boss", false);
				String chu = trangBuocDau(c);
				dat("mien", congTac.get("mien"));
				dat("nd.congtrinh", congTac.get("nd.congtrinh"));
				int bo3 = demChu(chu, "(bỏ qua vì bạn đã có đồ netherite)");
				kiem("co do netherite: ba viec dau ghi bo qua", viec(B, "hd.bd") == 2 && bo3 == 3, "hd.bd " + viec(B, "hd.bd") + ", " + bo3 + " viec bo qua");
				kiem("bat nd.boss: viec 6 khong ghi chua mo", mo.contains("6. Hạ một boss hạng B") && !mo.contains("6. Hạ một boss hạng B (chưa mở)"), mo.contains("6. Hạ một boss hạng B"));
				kiem("tat nd.boss: viec 6 ghi chua mo", chu.contains("6. Hạ một boss hạng B (chưa mở)"), chu.contains("6. Hạ một boss hạng B"));
			});
		}

		private static String trangBuocDau(ServerPlayer p) throws Exception {
			Man m = new Man("thu", "thu");
			goi(BuocDau.class, null, "ve", p, m);
			return m.json();
		}

		private long viec(String ten, String khoa) {
			return HoSo.docSo(nguoi(ten), khoa);
		}

		// ---- 40: quyển cẩm nang cũ ----

		private void dong40() {
			moDong("3A-40");
			lam(() -> {
				ServerPlayer a = nguoi(A);
				JsonObject cap = Kho2.mot("bang", "ten").getAsJsonObject("muc").getAsJsonObject("cam_nang");
				String cu = Json2.chu(cap, "cu", ""), moi = Json2.chu(cap, "moi", "");
				for (InteractionHand tay : InteractionHand.values()) {
					String o = tay == InteractionHand.MAIN_HAND ? "tay chinh" : "tay phu";
					ItemStack s = new ItemStack(Items.WRITTEN_BOOK);
					s.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough(cu), "Thu", 0, List.of(Filterable.passThrough(Component.literal("Mở " + cu + " ra đọc"))), true));
					CompoundTag dau = new CompoundTag();
					dau.putBoolean("dq_cam_nang", true);
					s.set(DataComponents.CUSTOM_DATA, CustomData.of(dau));
					a.setItemInHand(tay, s);
					dat("ten2", false);
					a.gameMode.useItem(a, w, a.getItemInHand(tay), tay);
					kiem(o + ", tat ten2: sach giu chu cu", tua(a, tay).equals(cu), tua(a, tay));
					dat("ten2", true);
					a.gameMode.useItem(a, w, a.getItemInHand(tay), tay);
					ItemStack sau = a.getItemInHand(tay);
					WrittenBookContent n = sau.get(DataComponents.WRITTEN_BOOK_CONTENT);
					String trang = n == null || n.pages().isEmpty() ? "" : n.pages().getFirst().raw().getString();
					kiem(o + ": ten va chu doi ngay lan mo dau, sach con nguyen mot quyen", tua(a, tay).equals(moi) && trang.contains(moi) && !trang.contains(cu) && sau.getCount() == 1,
						tua(a, tay) + " | " + trang + " | " + sau.getCount());
					a.setItemInHand(tay, ItemStack.EMPTY);
				}
			});
		}

		private static String tua(ServerPlayer p, InteractionHand tay) {
			WrittenBookContent n = p.getItemInHand(tay).get(DataComponents.WRITTEN_BOOK_CONTENT);
			return n == null ? "(khong con sach)" : n.title().raw();
		}
	}
}
