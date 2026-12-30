package dq2quai;

import com.google.gson.JsonObject;
import dq2nen.BaiThu2;
import dq2nen.BaiThu2.Bai;
import dq2nen.Bat;
import dq2nen.Goi2;
import dq2nen.Kho2;
import dq2nen.Khoi2;
import dq2nen.KhoiTam;
import dq2nen.Mon2;
import dq2nen.NguyenLieu;
import dq2nen.Nhip2;
import dq2nen.Noi;
import dq2nen.SoTG;
import dq2nen.SuatQuai;
import dq2nen.loi.Json2;
import dqchung.CongTac;
import dqchung.HoSo;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.cubemob.AbstractCubeMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Property;
import org.jspecify.annotations.Nullable;
import quantri.VungBaoVe;

/**
 * Bài tự kiểm trong game "quai-1": dòng 1 tới 11 của bảng 2A (quái và nết). Chỉ chạy trên máy thử, cần người giả của Carpet.
 * Mọi việc diễn ra trong một phòng kín dựng trên trời; dọn xong thì công tắc, luật chơi, khối, thực thể, hồ sơ người giả về như cũ.
 */
public final class Thu2A implements Goi2 {
	private static final String TEN = "ThuQuai1A";
	private static final int LO = 12, CHAY_LO = 200;
	/** Phòng thử: tường cách tâm R khối, lòng phòng cao CAO khối. */
	private static final int R = 16, CAO = 9;
	private static final int[] DO_CAO = {200, 230, 260, 290};
	/** Thẻ của nết gọi bầy: mẹ đã gọi trong đợt này. */
	private static final String DA_GOI = "dq2.dagoi";
	/** Suất chung của con tách ra, dựng như trong NetPhanThan. */
	private static final UUID SUAT_TACH = UUID.nameUUIDFromBytes("dq2.phan_than".getBytes(StandardCharsets.UTF_8));
	private static @Nullable Phien dang;
	/** Thẻ của con quái dùng cho dòng xác đang ngã; thẻ theo cả vào bản lưu. */
	private static final String THE_XAC = "thu.xac";
	/** Số lần con mang thẻ ấy chết (die chạy xong). */
	private static int lanChet;

	@Override
	public void dangKy() {
		if (!BaiThu2.MAY_THU) return;
		BaiThu2.dang("quai-1", b -> new Phien(b).soan());
		ServerLivingEntityEvents.AFTER_DEATH.register((e, s) -> {
			if (e.entityTags().contains(THE_XAC)) lanChet++;
		});
		// tắt máy giữa bài: trả công tắc và khối trước khi thế giới được lưu
		ServerLifecycleEvents.SERVER_STOPPING.register(s -> {
			if (dang != null) dang.don();
		});
	}

	// ---------- Phần thuần ----------
	static boolean gan(double a, double b, double sai) {
		return Math.abs(a - b) <= sai;
	}

	static <T> List<List<T>> chiaLo(List<T> ds, int moi) {
		List<List<T>> ra = new ArrayList<>();
		for (int i = 0; i < ds.size(); i += moi) ra.add(List.copyOf(ds.subList(i, Math.min(ds.size(), i + moi))));
		return ra;
	}

	/** Khoảng cách nhỏ nhất giữa hai mốc liền nhau; rất lớn khi chưa đủ hai mốc. */
	static int cachItNhat(List<Integer> luc) {
		int it = Integer.MAX_VALUE;
		for (int i = 1; i < luc.size(); i++) it = Math.min(it, luc.get(i) - luc.get(i - 1));
		return it;
	}

	static double trungVi(List<Double> ds) {
		if (ds.isEmpty()) return Double.NaN;
		List<Double> x = ds.stream().sorted().toList();
		return x.get(x.size() / 2);
	}

	/** Phần nguyên liệu rơi có may rủi: số nhận được phải là phần nguyên của muon, hoặc hơn đúng 1. */
	static boolean khopRoi(long nhan, double muon) {
		return nhan == (long) Math.floor(muon) || nhan == (long) Math.ceil(muon);
	}

	/** Lỗi này có dính tới 2.0 không: do 2.0 tự ghi, hoặc vết gọi có lớp dq2. */
	static boolean cuaMinh(String ten, @Nullable Throwable e) {
		if (ten.startsWith("dq2")) return true;
		for (int sau = 0; e != null && sau < 8; e = e.getCause(), sau++) for (StackTraceElement x : e.getStackTrace()) if (x.getClassName().startsWith("dq2")) return true;
		return false;
	}

	/** Mã các loài phóng to nhất trong dữ liệu. */
	static List<String> toNhat(Map<String, JsonObject> quai, int so) {
		return quai.entrySet().stream().sorted(Comparator.comparingDouble(e -> -Json2.so(e.getValue().getAsJsonObject("chi_so"), "co", 1))).limit(so).map(Map.Entry::getKey).toList();
	}

	private static String chu(double v) {
		return String.format(Locale.ROOT, "%.2f", v);
	}

	private static String chu(Vec3 v) {
		return chu(v.x) + " " + chu(v.y) + " " + chu(v.z);
	}

	/** Gom các dòng ERROR của log trong lúc bài chạy; luồng nào cũng có thể ghi vào. */
	private static final class NgheLog extends AbstractAppender {
		final Queue<String> minh = new ConcurrentLinkedQueue<>(), khac = new ConcurrentLinkedQueue<>();

		NgheLog() {
			super("dq2-thu-quai-1", null, null, true, Property.EMPTY_ARRAY);
		}

		@Override
		public void append(LogEvent e) {
			if (!e.getLevel().isMoreSpecificThan(Level.ERROR)) return;
			String chu = e.getMessage().getFormattedMessage(), ten = String.valueOf(e.getLoggerName());
			if (chu.startsWith("[Thu]")) return;
			(cuaMinh(ten, e.getThrown()) ? minh : khac).add(ten + ": " + chu);
		}

		void mac(boolean vao) {
			var goc = (org.apache.logging.log4j.core.Logger) LogManager.getRootLogger();
			if (vao) {
				start();
				goc.addAppender(this);
			} else {
				goc.removeAppender(this);
				stop();
			}
		}
	}

	/** Một lượt chạy. Trạng thái nằm trong đối tượng này nên lượt sau không dính lượt trước. */
	private static final class Phien {
		private final Bai b;
		private final ServerLevel w;
		private final Set<String> dongHong = new HashSet<>();
		private final Set<UUID> coSan = new HashSet<>(SoQuai.SO.keySet());
		private final List<Entity> cua = new ArrayList<>();
		private final Map<String, Boolean> congTac = new HashMap<>();
		private @Nullable NgheLog log;
		private @Nullable Boolean sinhQuai, phaPhach;
		private @Nullable Difficulty doKho;
		private @Nullable UUID id;
		private @Nullable CompoundTag hoSo;
		/** Ai đã có dòng trong bảng tóm tắt hồ sơ trước khi người giả vào; bảng tự thêm người đang chơi mỗi phút nên phải chụp từ đầu. */
		private Set<?> bangCu = Set.of();
		private double mauGoc = 20;
		/** Ô sàn ở tâm phòng; null khi chưa dựng. */
		private @Nullable BlockPos san;
		private @Nullable Vec3 neo;
		private boolean batTu = true, giuCho = true, daDon, bo;
		/** Đã soi thấy vùng này trống. Chưa soi thì lúc dọn không được đụng tới một khối nào. */
		private boolean coPhong;

		Phien(Bai b) {
			this.b = b;
			w = b.s.overworld();
		}

		void soan() {
			dang = this;
			b.don(this::don); // trước goiNguoi: lúc dọn hồ sơ người giả còn phải ở đây
			b.lam(this::moCong);
			b.goiNguoi(TEN);
			b.nghi(80); // hết quãng miễn đòn lúc mới vào
			dungPhong();
			dong2("q_bai_trieu_cam_coc", true);
			dong2("q_bau_troi_tho_kep_may", false);
			dong3(true);
			dong3(false);
			dong4();
			dong5("q_rung_dam_dia_khong_lo");
			dong5("q_the_end_vo_ma_tach");
			dong6();
			dong7();
			dong8();
			dong9();
			dong10();
			dong11();
			dongXac();
			dong1(); // dài nhất nên để cuối: các dòng kia có kết quả sớm
		}

		// ---------- Khung của bài ----------
		/** Bước lỗi chỉ làm hỏng dòng của nó, các dòng sau vẫn chạy. */
		private void lam(String dong, BaiThu2.Viec v) {
			b.lam(() -> {
				if (bo || dongHong.contains(dong)) return;
				try {
					v.chay();
				} catch (Exception | LinkageError e) {
					hongDong(dong, e);
				}
			});
		}

		/** Đợi tới khi đúng hoặc hết han tick rồi đi tiếp; bước sau tự hỏi lại là đã đúng chưa. */
		private void cho(String dong, int han, BooleanSupplier dung) {
			int[] n = {0};
			b.doi(dong, han + 5, () -> {
				if (bo || dongHong.contains(dong)) return true;
				try {
					return dung.getAsBoolean() || ++n[0] >= han;
				} catch (RuntimeException | LinkageError e) {
					hongDong(dong, e);
					return true;
				}
			});
		}

		private void nghi(String dong, int tick) {
			cho(dong, tick, () -> false);
		}

		private void hongDong(String dong, Throwable e) {
			dongHong.add(dong);
			b.kiem(dong + " chay het cac buoc", false, e);
			Khoi2.LOG.error("[Thu] {} dung giua chung", dong, e);
		}

		private void ghiChu(String chu) {
			Khoi2.LOG.info("[Thu] ghi chu {}", chu);
		}

		private void boQua(String chu) {
			Khoi2.LOG.info("[Thu] BO QUA {}", chu);
		}

		private void bat(String khoa) {
			congTac.putIfAbsent(khoa, Bat.co(khoa)); // khoá con chỉ đọc đúng khi khoá cha đã bật
			CongTac.dat(khoa, true);
		}

		private void moCong() throws ReflectiveOperationException {
			bangCu = Set.copyOf(((Map<?, ?>) tinh("BANG")).keySet());
			bat("nd");
			bat("nd.quai");
			var luat = w.getGameRules();
			sinhQuai = luat.get(GameRules.SPAWN_MOBS);
			phaPhach = luat.get(GameRules.MOB_GRIEFING);
			luat.set(GameRules.SPAWN_MOBS, false, b.s);
			luat.set(GameRules.MOB_GRIEFING, false, b.s);
			doKho = w.getDifficulty();
			b.s.setDifficulty(Difficulty.NORMAL, true);
			try {
				NgheLog x = new NgheLog();
				x.mac(true);
				log = x;
			} catch (RuntimeException | LinkageError e) {
				boQua("2A-1 (phan dem ERROR): khong nghe duoc log, phai doc log bang mat: " + e);
			}
			b.kiem("2A cong tac quai da bat", Bat.co("nd.quai"), congTac);
		}

		// ---------- Người giả ----------
		private ServerPlayer p() {
			ServerPlayer p = b.nguoi(TEN);
			if (p == null) throw new IllegalStateException("nguoi gia khong con o day");
			return p;
		}

		/** Mỗi tick: no vừa đủ để không tự hồi máu, bất tử khi cần, bị hất đi thì về chỗ neo. */
		private boolean giu() {
			if (daDon) return false;
			ServerPlayer p = b.nguoi(TEN);
			if (p == null) return true;
			p.getFoodData().setFoodLevel(10);
			p.getFoodData().setSaturation(0);
			if (batTu) {
				p.removeAllEffects();
				p.clearFire();
				p.setHealth(p.getMaxHealth());
			}
			if (giuCho && neo != null && p.position().distanceToSqr(neo) > 1) veNeo(p);
			return true;
		}

		private void veNeo(ServerPlayer p) {
			if (neo == null) return;
			p.setDeltaMovement(Vec3.ZERO);
			p.teleportTo(neo.x, neo.y, neo.z);
		}

		private void dungO(double x, double z) {
			neo = cho(x, z);
			veNeo(p());
		}

		private void mauToiDa(double v) {
			p().getAttribute(Attributes.MAX_HEALTH).setBaseValue(v);
			p().setHealth(p().getMaxHealth());
		}

		private long nl() {
			return NguyenLieu.co(p(), "tro_canh");
		}

		// ---------- Phòng thử ----------
		/** Chỗ đứng trên sàn, lệch (x, z) so với tâm phòng. */
		private Vec3 cho(double x, double z) {
			return new Vec3(san.getX() + 0.5 + x, san.getY() + 1, san.getZ() + 0.5 + z);
		}

		private AABB hop() {
			return new AABB(san.offset(-R, 0, -R)).minmax(new AABB(san.offset(R, CAO + 1, R)));
		}

		private void dungPhong() {
			String d = "2A phong thu";
			lam(d, () -> {
				ServerPlayer p = p();
				id = p.getUUID();
				p.setGameMode(GameType.SURVIVAL);
				mauGoc = p.getAttribute(Attributes.MAX_HEALTH).getBaseValue();
				CompoundTag cu = ((AttachmentTarget) p).getAttached(loaiHoSo());
				hoSo = cu == null ? null : cu.copy();
				((AttachmentTarget) p).removeAttached(loaiHoSo());
				p.getInventory().clearContent();
				BlockPos goc = w.getRespawnData().pos();
				for (int xa : new int[] {48, 112, 176, 240, 400}) {
					BlockPos o = new BlockPos(goc.getX() + xa, DO_CAO[0], goc.getZ());
					if (VungBaoVe.gan(w, o, 2 * R)) continue; // trong vùng bảo vệ thì nết không được dựng tường
					san = o;
					break;
				}
				if (san == null) throw new IllegalStateException("quanh diem sinh toan vung bao ve");
				p.setNoGravity(true);
				neo = cho(0, 0);
				b.lenh("execute in minecraft:overworld run tp " + TEN + " " + chu(neo));
				Nhip2.lap(1, 40_000, i -> giu());
			});
			cho(d, 300, this::daNap);
			lam(d, () -> {
				if (!daNap()) throw new IllegalStateException("vung thu khong nap xong");
				BlockPos goc = san;
				san = null;
				for (int y : DO_CAO) {
					BlockPos o = new BlockPos(goc.getX(), y, goc.getZ());
					if (!trong(o)) continue;
					san = o;
					break;
				}
				if (san == null) throw new IllegalStateException("khong do cao nao trong han quanh " + goc.toShortString());
				coPhong = true;
				neo = cho(0, 0);
				veNeo(p());
			});
			for (int y = 0; y <= CAO + 1; y++) {
				int cao = y;
				lam(d, () -> {
					for (int x = -R; x <= R; x++) for (int z = -R; z <= R; z++)
						if (cao == 0 || cao == CAO + 1 || Math.abs(x) == R || Math.abs(z) == R) dat(x, cao, z, Blocks.OBSIDIAN.defaultBlockState());
				});
			}
			lam(d, () -> {
				p().setNoGravity(false);
				mauToiDa(1024);
				b.kiem(d + " dung xong", w.getBlockState(san).is(Blocks.OBSIDIAN), "tam " + san.toShortString() + ", mau toi da cua nguoi gia " + p().getMaxHealth());
			});
			b.lam(() -> bo = !coPhong || dongHong.contains(d)); // không có phòng thì các dòng sau vô nghĩa
		}

		private boolean daNap() {
			for (int x = -R; x <= R; x += R) for (int z = -R; z <= R; z += R) if (!w.isLoaded(san.offset(x, 0, z))) return false;
			return true;
		}

		private boolean trong(BlockPos o) {
			for (BlockPos x : BlockPos.betweenClosed(o.offset(-R, 0, -R), o.offset(R, CAO + 1, R))) if (!w.getBlockState(x).isAir()) return false;
			return true;
		}

		private void dat(int x, int y, int z, BlockState s) {
			w.setBlock(san.offset(x, y, z), s, 2 | 16);
		}

		private void vach(int x1, int x2, int z1, int z2, int cao, BlockState s) {
			for (int x = x1; x <= x2; x++) for (int z = z1; z <= z2; z++) for (int y = 1; y <= cao; y++) dat(x, y, z, s);
		}

		/** Các ô trong lòng phòng đang có khối. */
		private List<String> khoiLa() {
			List<String> ra = new ArrayList<>();
			for (BlockPos o : BlockPos.betweenClosed(san.offset(1 - R, 1, 1 - R), san.offset(R - 1, CAO, R - 1)))
				if (!w.getBlockState(o).isAir() || KhoiTam.la(w, o)) ra.add(o.toShortString() + " " + w.getBlockState(o));
			return ra;
		}

		// ---------- Quái ----------
		/** Gọi đúng bằng lệnh quản trị, trả các con vừa vào sổ. */
		private List<Mob> goi(String ma, int so, Vec3 o) {
			Set<UUID> truoc = Set.copyOf(SoQuai.SO.keySet());
			b.lenh("execute in minecraft:overworld positioned " + chu(o) + " run dq20 quai " + ma + " " + so);
			List<Mob> ra = SoQuai.SO.values().stream().filter(x -> !truoc.contains(x.m.getUUID())).map(x -> x.m).toList();
			cua.addAll(ra);
			return ra;
		}

		private Mob goiMot(String ma, double x, double z) {
			List<Mob> ds = goi(ma, 1, cho(x, z));
			if (ds.size() != 1) throw new IllegalStateException("goi " + ma + " ra " + ds.size() + " con");
			return ds.getFirst();
		}

		/** Bối cảnh của một nết trên con đang sống. */
		private static Net.Con net(Mob m, String ma) {
			SoQuai.Song s = SoQuai.cua(m);
			if (s != null) for (SoQuai.Gan g : s.net) if (g.ma().equals(ma)) return g.con();
			throw new IllegalStateException("con nay khong con trong so hoac thieu net " + ma);
		}

		private List<Mob> mang(String the) {
			return SoQuai.SO.values().stream().map(x -> x.m).filter(m -> m.isAlive() && !coSan.contains(m.getUUID()) && m.entityTags().contains(the)).toList();
		}

		/** Người giả hạ con này bằng đòn thật; MCEndgame tính từ sức đánh gốc của người nên phải nâng số ấy. */
		private void giet(Mob m) {
			ServerPlayer p = p();
			var a = p.getAttribute(Attributes.ATTACK_DAMAGE);
			double cu = a.getBaseValue();
			a.setBaseValue(10_000);
			try {
				for (int i = 0; i < 3 && m.isAlive(); i++) {
					m.damageCooldownTime = 0;
					m.hurtServer(w, w.damageSources().playerAttack(p), 10_000);
				}
			} finally {
				a.setBaseValue(cu);
			}
			if (m.isAlive()) throw new IllegalStateException("danh mai khong chet, con " + m.getHealth() + " mau");
		}

		/** Đánh thử lên người giả so lần, trả máu mất từng lần. */
		private List<Double> donThu(Mob m, int so) {
			ServerPlayer p = p();
			List<Double> ra = new ArrayList<>();
			for (int i = 0; i < so; i++) {
				p.setHealth(p.getMaxHealth());
				p.damageCooldownTime = 0;
				p.setInvulnerableTime(0);
				double truoc = p.getHealth() + p.getAbsorptionAmount();
				m.doHurtTarget(w, p);
				ra.add(truoc - p.getHealth() - p.getAbsorptionAmount());
			}
			veNeo(p);
			return ra;
		}

		private static double suc(Mob m) {
			var a = m.getAttribute(Attributes.ATTACK_DAMAGE);
			return a == null ? Double.NaN : a.getValue();
		}

		private int demRoi() {
			return w.getEntitiesOfClass(ItemEntity.class, hop()).size();
		}

		/** Tên từng món đang rơi, để dòng hỏng nói luôn là đồ của bên nào. */
		private List<String> tenRoi() {
			return w.getEntitiesOfClass(ItemEntity.class, hop()).stream().map(x -> BuiltInRegistries.ITEM.getKey(x.getItem().getItem()) + " x" + x.getItem().getCount()).toList();
		}

		/** Đá rune rơi theo xác suất vài phần trăm nên giết một con không nói lên gì: hỏi thẳng Runeforged hệ số rơi của con này, nó có là tinh anh không, và tỉ lệ rơi món cầm tay. */
		private void khongDoRune(String d, Mob con) {
			double he;
			boolean tinhAnh;
			try {
				he = (double) Class.forName("com.ultimatearpg.monster.ArpgMonsterDropTuningService").getMethod("arpgDropChanceMultiplier", LivingEntity.class).invoke(null, con);
				tinhAnh = (boolean) Class.forName("com.ultimatearpg.monster.ArpgEliteMonsterService").getMethod("isElite", LivingEntity.class).invoke(null, con); // tinh anh rơi thưởng riêng, không theo hệ số trên
			} catch (ClassNotFoundException e) {
				boQua(d + " (do Runeforged): may nay khong co mod ay");
				return;
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException("Runeforged doi ham hoi he so roi", e);
			}
			float tay = con.getDropChances().byEquipment(EquipmentSlot.MAINHAND);
			b.kiem(d + " con do net sinh ra: Runeforged khong nha da rune, khong nha mon cam tay", he == 0 && !tinhAnh && (con.getMainHandItem().isEmpty() || tay == 0),
				"he so roi " + he + ", tinh anh " + tinhAnh + ", cam " + BuiltInRegistries.ITEM.getKey(con.getMainHandItem().getItem()) + ", ti le roi mon cam tay " + tay);
		}

		private int demNgoc() {
			return w.getEntitiesOfClass(ExperienceOrb.class, hop()).size();
		}

		private void donRoi() {
			for (Entity e : w.getEntitiesOfClass(Entity.class, hop(), x -> x instanceof ItemEntity || x instanceof ExperienceOrb)) e.discard();
		}

		/** Bỏ mọi thực thể bài này sinh ra, kể cả con của chúng và thứ bay xuyên tường ra ngoài một đoạn. Con đang ngã thì để game tự gỡ khi giuXac. */
		private void donQuai(boolean giuXac) {
			for (SoQuai.Song s : List.copyOf(SoQuai.SO.values()))
				if (!coSan.contains(s.m.getUUID()) && (conPhu(s.m) || hop().inflate(8).contains(s.m.position()))) cua.add(s.m);
			cua.addAll(w.getEntitiesOfClass(Entity.class, hop().inflate(8), e -> !(e instanceof Player)));
			for (Entity e : cua) {
				if (e.isRemoved() || giuXac && e instanceof Mob m && !m.isAlive()) continue;
				e.discard();
				KhoiTam.go(e.getUUID());
			}
			cua.clear();
		}

		private static boolean conPhu(Mob m) {
			return DqQuai2.conPhu(m.entityTags());
		}

		/** Bắt đầu một lượt thử: phòng trống, người giả đứng ở tâm, bất tử. */
		private void moLuot() {
			donQuai(false);
			batTu = true;
			giuCho = true;
			dungO(0, 0);
		}

		// ---------- Dòng 1 ----------
		private void dong1() {
			String d = "2A-1";
			List<List<String>> lo = chiaLo(List.copyOf(Kho2.tatCa("quai").keySet()), LO);
			Set<UUID> daChet = new HashSet<>();
			int[] tong = {0, 0};
			for (int i = 0; i < lo.size(); i++) {
				List<String> ds = lo.get(i);
				String ten = d + " lo " + (i + 1) + "/" + lo.size();
				List<Mob> con = new ArrayList<>();
				Map<Mob, String> mat = new LinkedHashMap<>();
				lam(d, () -> {
					if (tong[0] == 0) moLuot();
					List<String> so = new ArrayList<>(), sai = new ArrayList<>();
					for (int k = 0; k < ds.size(); k++) {
						double goc = k * Math.PI * 2 / LO;
						List<Mob> ra = goi(ds.get(k), 1, cho(Math.cos(goc) * 8, Math.sin(goc) * 8));
						if (ra.size() != 1) sai.add(ds.get(k) + " goi ra " + ra.size() + " con");
						for (Mob m : ra) so.add(soSanh(m, ds.get(k), sai));
						con.addAll(ra);
					}
					tong[0] += con.size();
					b.kiem(ten + " du con, chi so dung tep", sai.isEmpty(), sai.isEmpty() ? String.join("; ", so) : "SAI " + sai + " | " + so);
				});
				int[] tick = {0};
				cho(d, CHAY_LO, () -> {
					tick[0]++;
					// hỏi ngay tick nó mất: game chỉ nhớ đòn cuối trong hai giây
					for (Mob m : con) if (!m.isAlive() && !mat.containsKey(m)) mat.put(m, SoQuai.the(m) + " o tick " + tick[0] + ": " + viSaoMat(m));
					return false;
				});
				lam(d, () -> {
					if (!mat.isEmpty()) ghiChu(ten + ": " + mat.size() + " con khong song toi cuoi: " + String.join("; ", mat.values()));
					if (log != null) {
						List<String> loi = lay(log.minh);
						b.kiem(ten + " chay " + CHAY_LO + " tick khong co ERROR", loi.isEmpty(), loi.isEmpty() ? "0 dong" : loi.size() + " dong: " + loi.stream().distinct().limit(6).toList());
					}
					List<Mob> song = con.stream().filter(Mob::isAlive).toList();
					List<String> sot = new ArrayList<>();
					for (UUID x : daChet) if (SoQuai.SO.containsKey(x)) sot.add("xac " + x);
					daChet.clear();
					for (Mob m : con) if (m.isRemoved() && SoQuai.SO.containsKey(m.getUUID())) sot.add("da mat trong luc chay " + SoQuai.the(m));
					for (int k = 0; k < song.size(); k++) {
						Mob m = song.get(k);
						if (k % 2 == 0) {
							m.kill(w);
							daChet.add(m.getUUID());
							if (m.isAlive()) sot.add("giet khong chet " + SoQuai.the(m));
						} else {
							m.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK); // đúng lý do game dùng lúc vùng ngủ
							if (SoQuai.SO.containsKey(m.getUUID())) sot.add("go nap " + SoQuai.the(m));
							tong[1]++;
						}
					}
					b.kiem(ten + " con go nap va xac cua lo truoc khong con trong so", sot.isEmpty(), "song toi cuoi " + song.size() + "/" + con.size() + ", sot " + sot);
					donQuai(true);
				});
			}
			nghi(d, 200); // xác ngã xong, tường tạm của các con bị gỡ nạp hết hạn
			lam(d, () -> {
				List<UUID> sot = daChet.stream().filter(SoQuai.SO::containsKey).toList();
				long con = SoQuai.SO.values().stream().filter(x -> !coSan.contains(x.m.getUUID()) && hop().inflate(8).contains(x.m.position())).count();
				b.kiem(d + " het cac lo thi so quai sach", sot.isEmpty() && con == 0, "da goi " + tong[0] + " con, go nap " + tong[1] + ", con sot " + con);
				List<String> la = khoiLa();
				b.kiem(d + " khong khoi nao con lai trong phong", la.isEmpty(), la.size() + " o " + la.stream().limit(5).toList());
				ghiChu(d + ": go nap duoc gia bang ly do UNLOADED_TO_CHUNK, khong cho vung ngu that");
				if (log != null && !log.khac.isEmpty()) ghiChu(d + ": " + log.khac.size() + " dong ERROR cua mod khac trong luc thu: " + log.khac.stream().distinct().limit(4).toList());
			});
		}

		/** Vì sao một con không còn: chết vì đòn nào, của ai, hay bị gỡ thẳng với lý do gì. */
		private static String viSaoMat(Mob m) {
			var don = m.getLastDamageSource();
			String chet = don == null ? "khong ro don" : don.getMsgId() + (don.getEntity() == null ? "" : " cua " + BuiltInRegistries.ENTITY_TYPE.getKey(don.getEntity().getType()).getPath());
			return (m.isDeadOrDying() ? "chet vi " + chet + ", " : "con " + chu(m.getHealth()) + " mau, ") + "ly do go " + m.getRemovalReason();
		}

		private static List<String> lay(Queue<String> q) {
			List<String> ra = new ArrayList<>();
			for (String x; (x = q.poll()) != null;) ra.add(x);
			return ra;
		}

		/** Bốn số thấy trên con quái, so với đúng tệp của nó chứ không so với bản đã đọc trong bộ nhớ. */
		private static String soSanh(Mob m, String ma, List<String> sai) {
			JsonObject c = Kho2.mot("quai", ma).getAsJsonObject("chi_so");
			double danh = Json2.so(c, "danh", 0);
			boolean giuGoc = SoQuai.giuDanhThan(m.getType(), danh); // ếch hiền giữ sức đánh của thân để còn ăn được nhầy con
			return ma + mot(m, Attributes.MAX_HEALTH, "mau", null, Json2.so(c, "mau", 20), ma, sai) + mot(m, Attributes.ATTACK_DAMAGE, "danh", null, giuGoc ? Double.NaN : danh, ma, sai)
				+ mot(m, Attributes.MOVEMENT_SPEED, "toc", "toc", Json2.so(c, "toc", 1), ma, sai) + mot(m, Attributes.SCALE, "co", "co", Json2.so(c, "co", 1), ma, sai);
		}

		/** heSo null: xem số gốc; khác null: xem hệ số mang mã dq2:heSo. muon là NaN thì chỉ in, không so. */
		private static String mot(Mob m, Holder<Attribute> a, String ten, @Nullable String heSo, double muon, String ma, List<String> sai) {
			var x = m.getAttribute(a);
			if (x == null) return " " + ten + " khong-co";
			var h = heSo == null ? null : x.getModifier(Identifier.fromNamespaceAndPath("dq2", heSo));
			double thay = heSo == null ? x.getBaseValue() : h == null ? Double.NaN : h.amount() + 1;
			if (!Double.isNaN(muon) && !gan(thay, muon, 1e-3)) sai.add(ma + " " + ten + " " + chu(thay) + " thay vi " + chu(muon));
			return " " + ten + " " + chu(thay);
		}

		// ---------- Dòng 2 ----------
		/** dao: đào thử một ô rồi đợi hết giờ; ngược lại thì hạ con dựng tường. */
		private void dong2(String ma, boolean dao) {
			String d = "2A-2 " + ma;
			Map<BlockPos, BlockState> truoc = new HashMap<>();
			List<BlockPos> tuong = new ArrayList<>();
			Mob[] m = new Mob[1];
			int[] luc = {0};
			lam(d, () -> {
				moLuot();
				for (BlockPos o : BlockPos.betweenClosed(san.offset(-7, 1, -7), san.offset(7, 5, 7))) truoc.put(o.immutable(), w.getBlockState(o));
				m[0] = goiMot(ma, -7, 0);
			});
			cho(d, 300, () -> {
				for (BlockPos o : truoc.keySet()) if (KhoiTam.la(w, o)) tuong.add(o);
				luc[0] = Nhip2.tick();
				return !tuong.isEmpty();
			});
			lam(d, () -> {
				b.kiem(d + " moc tuong", !tuong.isEmpty(), tuong.isEmpty() ? "300 tick khong thay, cach nguoi " + chu(m[0].distanceTo(p())) : tuong.size() + " o " + w.getBlockState(tuong.getFirst()));
				if (tuong.isEmpty()) return;
				if (dao) {
					BlockPos o = tuong.getFirst();
					donRoi();
					p().gameMode.destroyBlock(o);
					b.kiem(d + " dao duoc, o ve nhu cu, khong roi mon", w.getBlockState(o).equals(truoc.get(o)) && !KhoiTam.la(w, o) && demRoi() == 0, w.getBlockState(o) + ", roi " + demRoi());
				} else {
					m[0].kill(w);
				}
			});
			if (dao) cho(d, 200, () -> tuong.stream().noneMatch(o -> KhoiTam.la(w, o)));
			lam(d, () -> {
				if (tuong.isEmpty()) return;
				List<String> lech = tuong.stream().filter(o -> KhoiTam.la(w, o) || !w.getBlockState(o).equals(truoc.get(o))).map(o -> o.toShortString() + " " + w.getBlockState(o)).toList();
				b.kiem(d + (dao ? " het gio thi moi o ve nhu cu" : " ha con dung tuong thi tuong do ngay"), lech.isEmpty(), "sau " + (Nhip2.tick() - luc[0]) + " tick, con lech " + lech);
				donQuai(false);
				List<String> la = khoiLa();
				b.kiem(d + " khong khoi nao con lai", la.isEmpty(), la.size() + " o " + la.stream().limit(5).toList());
			});
		}

		// ---------- Dòng 3 ----------
		/** ha: hạ kẻ cắp; ngược lại thì giả cảnh server mở lại lúc nó đang ôm đồ. */
		private void dong3(boolean ha) {
			String d = ha ? "2A-3 ha ke cap" : "2A-3 mo lai server";
			String ma = "q_co_may_x_cao_trom_oc";
			Mob[] m = new Mob[1];
			int[] dem = {0, 0};
			double[] xa = {0, 0};
			lam(d, () -> {
				moLuot();
				HoSo.ghiSo(p(), "nl.tro_canh", 20);
				HoSo.ghiSo(p(), "nl.dong_an", 0);
				m[0] = goiMot(ma, 3, 0);
			});
			cho(d, 500, () -> {
				if (NetCapDo.dangOm(m[0])) return true;
				Net.Con c = net(m[0], "cap_do");
				// quá lâu mà thân cáo chưa tự cắn trúng lúc rình thì cho nó cắn, đòn vẫn đi đúng đường của game
				if (++dem[0] > 250 && NetCapDo.dangRinh(Nhip2.tick(), c.nho[1], c.nho[2])) {
					p().damageCooldownTime = 0;
					m[0].doHurtTarget(w, p());
					dem[1]++;
				}
				return NetCapDo.dangOm(m[0]);
			});
			lam(d, () -> {
				if (!NetCapDo.dangOm(m[0])) throw new IllegalStateException("500 tick khong cap duoc, cach nguoi " + chu(m[0].distanceTo(p())));
				int lay = net(m[0], "cap_do").p.nguyen("so");
				boolean ghi = SoTG.so("capdo").has(m[0].getUUID().toString());
				b.kiem(d + ": cap dung so khai, co ghi so", nl() == 20 - lay && ghi, "20 con " + nl() + ", khai lay " + lay + ", ghi so " + ghi + ", sau " + dem[0] + " tick, can giup " + dem[1] + " lan");
				xa[0] = xa[1] = m[0].distanceTo(p());
			});
			cho(d, 80, () -> {
				xa[1] = Math.max(xa[1], m[0].distanceTo(p()));
				return false;
			});
			lam(d, () -> {
				b.kiem(d + ": cap xong thi chay xa nguoi", xa[1] > xa[0] + 3, "tu " + chu(xa[0]) + " ra " + chu(xa[1]) + " khoi trong 80 tick");
				String khoa = m[0].getUUID().toString();
				long truoc = nl();
				if (ha) {
					double roi = SoQuai.loai(ma).thuong().getOrDefault("tro_canh", 0.0) * NguyenLieu.heSo(p());
					giet(m[0]);
					long them = nl() - truoc - (20 - truoc) * 2;
					b.kiem(d + ": tra gap doi so da cap, so het mon ay", khopRoi(them, roi) && !SoTG.so("capdo").has(khoa), truoc + " thanh " + nl() + ", ngoai phan tra con " + them + " la phan roi thuong (khai " + chu(roi) + ")");
					return;
				}
				// SERVER_STOPPED quên người đang giữ, SERVER_STARTED gọi traMoCoi: làm đúng hai việc ấy
				NetCapDo.DANG.remove(m[0].getUUID());
				NetCapDo.traMoCoi(b.s);
				long mot = nl();
				NetCapDo.traMoCoi(b.s);
				b.kiem(d + ": do ve chu dung mot lan, tong khong doi", mot == 20 && nl() == 20 && !SoTG.so("capdo").has(khoa), truoc + " thanh " + mot + ", goi lan hai van " + nl());
				boQua("2A-3 (tat mo server that): bai khong tu tat may duoc, chi goi lai dung ham luc mo server; phan doc so tu dia phai thu tay");
			});
		}

		// ---------- Dòng 4 ----------
		private void dong4() {
			String d = "2A-4", ma = "q_co_may_nhac_cong";
			Mob[] me = new Mob[1];
			List<Mob> con = new ArrayList<>();
			long[] truoc = new long[3];
			int[] so = {0};
			lam(d, () -> {
				moLuot();
				me[0] = goiMot(ma, 7, 0);
				me[0].setHealth(me[0].getMaxHealth() * 0.4f);
			});
			cho(d, 250, () -> SuatQuai.dangSong(me[0].getUUID()) > 0);
			lam(d, () -> {
				con.addAll(mang(NetGoiBay.THE_DUOC_GOI));
				int khai = net(me[0], "goi_bay").p.nguyen("so");
				b.kiem(d + " goi ra dung so khai, khong qua " + NetGoiBay.TOI_DA_MOI_ME, con.size() == khai && khai <= NetGoiBay.TOI_DA_MOI_ME, con.size() + " con, khai " + khai + ", suat dang giu " + SuatQuai.dangSong(me[0].getUUID()));
				if (con.isEmpty()) throw new IllegalStateException("khong co con nao de thu tiep");
				b.kiem(d + " con goi ra chi co nua mau", gan(con.getFirst().getMaxHealth(), SoQuai.loai(ma).mau() / 2, 0.01), con.getFirst().getMaxHealth() + " so voi me " + me[0].getMaxHealth());
				khongDoRune(d, con.getFirst());
				donRoi();
				truoc[0] = nl();
				truoc[1] = HoSo.docSo(p(), Mon2.khoa("quai." + ma));
				truoc[2] = p().totalExperience;
				giet(con.removeFirst());
				b.kiem(d + " ha con goi ra: khong nguyen lieu, khong mon, khong ngoc", nl() == truoc[0] && HoSo.docSo(p(), Mon2.khoa("quai." + ma)) == truoc[1] && demRoi() == 0 && demNgoc() == 0,
					"Tro Canh " + truoc[0] + " thanh " + nl() + ", so da ha " + truoc[1] + " thanh " + HoSo.docSo(p(), Mon2.khoa("quai." + ma)) + ", mon roi " + demRoi() + " " + tenRoi() + ", ngoc " + demNgoc());
			});
			nghi(d, 25);
			lam(d, () -> {
				b.kiem(d + " ha con goi ra: khong kinh nghiem", p().totalExperience == truoc[2] && demNgoc() == 0, truoc[2] + " thanh " + p().totalExperience);
				// vùng ngủ rồi tỉnh: sổ quên con quái rồi gắn lại nết từ thẻ, trí nhớ của nết về 0
				SoQuai.bo(me[0]);
				SoQuai.nap(me[0]);
				me[0].setHealth(me[0].getMaxHealth() * 0.4f);
				so[0] = SuatQuai.dangSong(me[0].getUUID());
			});
			nghi(d, 80);
			lam(d, () -> {
				int nay = SuatQuai.dangSong(me[0].getUUID());
				b.kiem(d + " nap lai vung thi khong goi them", nay <= so[0] && me[0].entityTags().contains(DA_GOI), so[0] + " con truoc, " + nay + " con sau 80 tick, tri nho net " + net(me[0], "goi_bay").nho[1]);
				ghiChu(d + ": di xa roi quay lai duoc gia bang cach go so roi gan lai net tu the, nhu luc vung nap lai");
				List<Mob> song = con.stream().filter(Mob::isAlive).toList();
				if (song.isEmpty()) throw new IllegalStateException("con goi ra khong con de thu het tuoi");
				for (Mob m : song) {
					m.setLastHurtByMob(null); // game quên kẻ đánh sau 100 tick và ghi lại mốc lúc ấy: quên trước, kẻo tuổi nhảy vọt làm mốc nhảy theo
					m.tickCount = m.getLastHurtByMobTimestamp() + 1801;
				}
			});
			nghi(d, 15);
			lam(d, () -> b.kiem(d + " con goi ra het tuoi thi tu tan", con.stream().allMatch(Entity::isRemoved) && mang(NetGoiBay.THE_DUOC_GOI).isEmpty(), "con lai " + mang(NetGoiBay.THE_DUOC_GOI).size()));
			lam(d, () -> {
				moLuot();
				con.clear();
				me[0] = goiMot(ma, 7, 0);
				me[0].setHealth(me[0].getMaxHealth() * 0.4f);
			});
			cho(d, 250, () -> SuatQuai.dangSong(me[0].getUUID()) > 0);
			lam(d, () -> {
				con.addAll(mang(NetGoiBay.THE_DUOC_GOI));
				if (con.isEmpty()) throw new IllegalStateException("khong co con nao de thu luc chu chet");
				donRoi();
				truoc[2] = p().totalExperience;
				me[0].kill(w);
			});
			nghi(d, 5);
			lam(d, () -> {
				// gỡ thẳng (DISCARDED) nghĩa là không qua cái chết, nên không có đồ hay ngọc nào từ nó
				b.kiem(d + " chu chet thi con goi ra bien mat", con.stream().allMatch(x -> x.getRemovalReason() == Entity.RemovalReason.DISCARDED) && mang(NetGoiBay.THE_DUOC_GOI).isEmpty(),
					con.size() + " con luc chu chet, 5 tick sau con " + mang(NetGoiBay.THE_DUOC_GOI).size() + ", ly do go " + con.stream().map(x -> String.valueOf(x.getRemovalReason())).toList());
				b.kiem(d + " chu chet: bay tan khong ra ngoc, khong kinh nghiem, tra het suat", demNgoc() == 0 && p().totalExperience == truoc[2] && SuatQuai.dangSong(me[0].getUUID()) == 0,
					"ngoc " + demNgoc() + ", kinh nghiem " + truoc[2] + " thanh " + p().totalExperience + ", suat " + SuatQuai.dangSong(me[0].getUUID()));
			});
			lam(d, () -> {
				moLuot();
				me[0] = goiMot(ma, 7, 0);
				me[0].setHealth(me[0].getMaxHealth() * 0.4f);
			});
			cho(d, 250, () -> me[0].entityTags().contains(DA_GOI));
			lam(d, () -> {
				if (!me[0].entityTags().contains(DA_GOI)) throw new IllegalStateException("250 tick khong bat dau goi bay");
				so[0] = SuatQuai.dangSong(me[0].getUUID());
				giet(me[0]);
			});
			nghi(d, 40);
			lam(d, () -> b.kiem(d + " ha luc dang khung thi khong con nao ra", so[0] == 0 && mang(NetGoiBay.THE_DUOC_GOI).isEmpty(), "luc ha " + so[0] + " con, 40 tick sau " + mang(NetGoiBay.THE_DUOC_GOI).size() + " con"));
		}

		// ---------- Dòng 5 ----------
		private void dong5(String ma) {
			String d = "2A-5 " + ma;
			Mob[] me = new Mob[1];
			int[] suat = {0};
			long[] truoc = {0};
			List<Mob> con = new ArrayList<>();
			lam(d, () -> {
				moLuot();
				suat[0] = SuatQuai.dangSong(SUAT_TACH);
				me[0] = goiMot(ma, 5, 0);
			});
			cho(d, 250, () -> {
				// nết hút máu có thể kéo nó lên lại trên nửa máu trước khi tới lượt
				if (net(me[0], "phan_than").nho[0] == 0 && me[0].getHealth() > me[0].getMaxHealth() * 0.4f) me[0].setHealth(me[0].getMaxHealth() * 0.4f);
				return !mang(NetPhanThan.CON).isEmpty();
			});
			lam(d, () -> {
				con.addAll(mang(NetPhanThan.CON));
				var p = net(me[0], "phan_than").p;
				b.kiem(d + " tach dung so khai, con mang the " + NetPhanThan.CON, con.size() == p.nguyen("so"), con.size() + " con, khai " + p.nguyen("so"));
				if (con.isEmpty()) throw new IllegalStateException("khong tach ra con nao");
				Mob c = con.getFirst();
				SoQuai.Loai l = SoQuai.loai(ma);
				double danh = c.getAttribute(Attributes.ATTACK_DAMAGE) == null ? Double.NaN : c.getAttribute(Attributes.ATTACK_DAMAGE).getBaseValue();
				b.kiem(d + " con nho yeu hon me", gan(c.getMaxHealth(), l.mau() * p.so("mau"), 0.05) && (Double.isNaN(danh) || gan(danh, l.danh() * NetPhanThan.PHAN_DANH, 0.01)),
					"mau " + c.getMaxHealth() + "/" + chu(l.mau()) + ", danh " + chu(danh) + "/" + chu(l.danh()));
				khongDoRune(d, c);
				for (Mob x : con) x.setHealth(x.getMaxHealth() * 0.4f);
			});
			nghi(d, 60);
			lam(d, () -> {
				b.kiem(d + " con nho nua mau khong tach tiep", mang(NetPhanThan.CON).size() <= con.size(), con.size() + " thanh " + mang(NetPhanThan.CON).size());
				donRoi();
				truoc[0] = nl();
				for (Mob x : con) if (x.isAlive()) giet(x);
			});
			nghi(d, 30);
			lam(d, () -> {
				List<AbstractCubeMob> nhay = w.getEntitiesOfClass(AbstractCubeMob.class, hop(), x -> x != me[0]);
				b.kiem(d + " ha con nho: khong tach doi, khong roi mon, khong nguyen lieu", nhay.isEmpty() && demRoi() == 0 && nl() == truoc[0], "than nhay la " + nhay.size() + ", mon roi " + demRoi() + " " + tenRoi() + ", Tro Canh " + truoc[0] + " thanh " + nl());
				b.kiem(d + " con nho het thi tra suat", SuatQuai.dangSong(SUAT_TACH) == suat[0], suat[0] + " truoc, nay " + SuatQuai.dangSong(SUAT_TACH));
				me[0].kill(w);
			});
			nghi(d, 30);
			lam(d, () -> {
				List<AbstractCubeMob> nhay = w.getEntitiesOfClass(AbstractCubeMob.class, hop());
				boolean sach = nhay.stream().allMatch(x -> SoQuai.the(x).isEmpty()) && mang(SoQuai.THE + ma).isEmpty() && SoQuai.cua(me[0]) == null;
				b.kiem(d + " me chet thi so va the don het", sach, "than nhay thuong con lai " + nhay.size() + ", quai 2.0 con lai " + mang(SoQuai.THE + ma).size());
				if (!nhay.isEmpty()) ghiChu(d + ": con me tach doi theo luat goc cua game thanh " + nhay.size() + " con nhay thuong, khong mang the loai");
			});
		}

		// ---------- Dòng 6 ----------
		private void dong6() {
			String d = "2A-6", ma = "q_bien_sau_tha_den";
			Mob[] m = new Mob[2]; // [0] bị thương, [1] chữa
			List<Double> tang = new ArrayList<>();
			double[] cu = {0};
			double[] muon = {0};
			lam(d, () -> {
				moLuot();
				List<Mob> ds = goi(ma, 2, cho(6, 0));
				if (ds.size() != 2) throw new IllegalStateException("goi ra " + ds.size() + " con");
				m[0] = ds.get(0);
				m[1] = ds.get(1);
				m[0].setHealth(10);
				cu[0] = 10;
				muon[0] = m[0].getMaxHealth() * net(m[1], "chua_ban").p.so("hoi");
			});
			// phù thuỷ tự uống thuốc hồi 4 máu một lần: chỉ nhận đúng bước tăng của nết
			BooleanSupplier xem = () -> {
				double nay = m[0].getHealth();
				if (nay > cu[0]) tang.add(nay - cu[0]);
				if (nay > 22) m[0].setHealth(10);
				cu[0] = m[0].getHealth();
				return tang.stream().anyMatch(x -> gan(x, muon[0], 0.02));
			};
			cho(d, 300, xem);
			lam(d, () -> {
				b.kiem(d + " con bi thuong duoc hoi dung phan khai", tang.stream().anyMatch(x -> gan(x, muon[0], 0.02)), "cac lan tang mau " + tang.stream().map(Thu2A::chu).toList() + ", khai " + chu(muon[0]));
				m[0].setHealth(10);
				cu[0] = 10;
			});
			// nho[0] vừa được đẩy lên trọn một nhịp là lúc dây hạt mới căng
			cho(d, 300, () -> {
				if (m[0].getHealth() > 22) m[0].setHealth(10);
				return net(m[1], "chua_ban").nho[0] - Nhip2.tick() > 72;
			});
			lam(d, () -> {
				if (net(m[1], "chua_ban").nho[0] - Nhip2.tick() <= 72) throw new IllegalStateException("300 tick khong thay no chua lan nua");
				m[1].damageCooldownTime = 0;
				boolean trung = m[1].hurtServer(w, w.damageSources().playerAttack(p()), 1);
				b.kiem(d + " danh trung ke dang chua", trung && m[1].isAlive() && m[1].getLastHurtByMob() == p(), "mau ke chua " + m[1].getHealth() + "/" + m[1].getMaxHealth());
				tang.clear();
				cu[0] = m[0].getHealth();
			});
			cho(d, 25, xem);
			lam(d, () -> b.kiem(d + " bi danh trung thi khong hoi", tang.stream().noneMatch(x -> gan(x, muon[0], 0.02)), "25 tick sau cac lan tang mau " + tang.stream().map(Thu2A::chu).toList()));
		}

		// ---------- Dòng 7 ----------
		private void dong7() {
			String d = "2A-7";
			List<Mob> ky = new ArrayList<>();
			Mob[] bi = new Mob[1];
			List<Integer> luc = new ArrayList<>();
			List<Double> la = new ArrayList<>();
			double[] cu = {0};
			lam(d, () -> {
				moLuot();
				ky.addAll(goi("q_bien_sau_sua_den", 3, cho(2.5, 0)));
				if (ky.size() != 3) throw new IllegalStateException("goi ra " + ky.size() + " con");
				bi[0] = EntityTypes.ZOMBIE.create(w, EntitySpawnReason.COMMAND);
				cua.add(bi[0]);
				Vec3 o = cho(-3, 0);
				bi[0].snapTo(o.x, o.y, o.z);
				bi[0].setNoAi(true);
				w.addFreshEntity(bi[0]);
				bi[0].setHealth(10); // đặt sau khi vào thế giới: Runeforged gắn cấp lúc ấy và đổ đầy máu
				ky.getFirst().setHealth(5);
				b.kiem(d + " luc bat dau do: hai con dang bi thuong", bi[0].isAlive() && bi[0].getHealth() == 10 && ky.getFirst().getHealth() == 5, "zombie " + bi[0].getHealth() + ", ky nhong " + ky.getFirst().getHealth());
				batTu = false;
				mauToiDa(20);
				p().setHealth(10);
				cu[0] = p().getHealth();
			});
			cho(d, 260, () -> {
				double nay = p().getHealth();
				if (gan(nay - cu[0], NetChuaBan.HOI_NGUOI, 0.01)) luc.add(Nhip2.tick());
				else if (nay != cu[0]) la.add(nay - cu[0]);
				cu[0] = nay;
				// kỳ nhông đi dạo ra ngoài tầm thì đưa về, để cả ba cùng tranh chữa
				for (Mob x : ky) if (x.distanceTo(p()) > 4.5) x.teleportTo(cho(2.5, 0).x, cho(2.5, 0).y, cho(2.5, 0).z);
				return false;
			});
			lam(d, () -> {
				int it = cachItNhat(luc);
				b.kiem(d + " nguoi thieu 10 mau duoc hoi 2 mau moi lan", luc.size() >= 2 && la.isEmpty(), luc.size() + " lan trong 260 tick, mau nay " + p().getHealth() + ", thay doi khac " + la);
				b.kiem(d + " ba con van cach nhau it nhat " + NetChuaBan.CACH_NGUOI + " tick", luc.size() >= 2 && it >= NetChuaBan.CACH_NGUOI, "it nhat " + (luc.size() < 2 ? "chua du hai lan" : it + " tick"));
				b.kiem(d + " khong con quai nao duoc chua", bi[0].getHealth() <= 10 && ky.getFirst().getHealth() <= 5, "zombie " + bi[0].getHealth() + "/10, ky nhong bi thuong " + ky.getFirst().getHealth() + "/5");
			});
			b.lam(() -> {
				batTu = true;
				if (!bo) mauToiDa(1024);
			});
		}

		// ---------- Dòng 8 ----------
		private void dong8() {
			String d = "2A-8 q_bai_trieu_co_thu";
			Mob[] m = new Mob[1];
			double[] le = new double[2];
			lam(d, () -> {
				moLuot();
				m[0] = goiMot("q_bai_trieu_co_thu", 5, 0);
			});
			nghi(d, 60);
			lam(d, () -> {
				List<Double> don = donThu(m[0], 5);
				le[0] = suc(m[0]);
				le[1] = trungVi(don);
				// so gốc phải đúng số khai; máu mất so với số hiện tại, vì Runeforged cộng thêm theo cấp của con quái
				double goc = m[0].getAttributeBaseValue(Attributes.ATTACK_DAMAGE);
				b.kiem(d + " mot minh: danh dung so goc", gan(goc, SoQuai.loai("q_bai_trieu_co_thu").danh(), 0.01) && gan(le[1], le[0], 0.05), "so goc " + chu(goc) + ", chi so " + chu(le[0]) + ", mau mat " + don);
				cua.addAll(goi("q_bai_trieu_co_thu", 5, cho(5, 0)));
			});
			nghi(d, 60);
			lam(d, () -> {
				List<Double> don = donThu(m[0], 5);
				int dan = net(m[0], "theo_dan").nho[1];
				double muon = 1 + net(m[0], "theo_dan").p.so("gay") * dan;
				b.kiem(d + " co dong loai: danh manh hon dung phan khai", dan > 0 && gan(suc(m[0]) / le[0], muon, 0.01) && gan(trungVi(don) / le[1], muon, 0.06),
					dan + " dong loai, chi so " + chu(suc(m[0])) + ", mau mat " + don + ", ti so " + chu(trungVi(don) / le[1]) + ", khai " + chu(muon));
				for (Mob x : mang(SoQuai.THE + "q_bai_trieu_co_thu")) if (x != m[0]) x.discard();
			});
			nghi(d, 60);
			lam(d, () -> b.kiem(d + " le ra thi ve so goc", gan(suc(m[0]), le[0], 0.01), chu(suc(m[0]))));

			String q = "2A-8 q_bau_troi_bay_qua_tin_sam";
			List<Mob> qua = new ArrayList<>();
			List<Double> mat = new ArrayList<>();
			double[] cu = {0};
			lam(q, () -> {
				moLuot();
				qua.addAll(goi("q_bau_troi_bay_qua_tin_sam", 3, cho(6, 0)));
				if (qua.size() != 3) throw new IllegalStateException("goi ra " + qua.size() + " con");
				for (Mob x : qua) x.setNoAi(true); // đứng yên: chỉ một con được đưa tới chạm người
			});
			nghi(q, 60);
			lam(q, () -> {
				batTu = false;
				cu[0] = p().getHealth();
			});
			cho(q, 90, () -> {
				double nay = p().getHealth();
				if (nay < cu[0]) mat.add(cu[0] - nay);
				cu[0] = nay;
				qua.getFirst().snapTo(p().getX() + 0.3, p().getY() + 0.5, p().getZ());
				return false;
			});
			lam(q, () -> {
				int dan = net(qua.getFirst(), "theo_dan").nho[1];
				double goc = SoQuai.loai("q_bau_troi_bay_qua_tin_sam").danh(), muon = goc + NetTheoDan.themDanh(goc, net(qua.getFirst(), "theo_dan").p.so("gay"), dan);
				b.kiem(q + " moi lan cham la mot don cong phan dan", dan > 0 && mat.size() >= 2 && mat.stream().allMatch(x -> gan(x, muon, 0.1)), dan + " dong loai, mau mat tung lan " + mat.stream().map(Thu2A::chu).toList() + ", khai " + chu(muon) + " (hai don du la " + chu(goc + muon) + ")");
			});
			b.lam(() -> batTu = true);
		}

		// ---------- Dòng 9 ----------
		private void dong9() {
			String d = "2A-9 q_bien_sau_x_thoi_oc";
			Mob[] m = new Mob[1];
			double[] xa = {0, 0}, thap = {0, 0};
			lam(d, () -> {
				moLuot();
				m[0] = goiMot("q_bien_sau_x_thoi_oc", 3, 0);
				xa[0] = xa[1] = m[0].distanceTo(p());
			});
			cho(d, 100, () -> {
				xa[1] = Math.max(xa[1], m[0].distanceTo(p()));
				return false;
			});
			lam(d, () -> {
				b.kiem(d + " bi ap sat thi lui ra", xa[1] >= 5.5, "tu " + chu(xa[0]) + " ra " + chu(xa[1]) + " khoi, khai giu tu " + net(m[0], "giu_khoang_cach").p.so("tu"));
				moLuot();
				// khoét sàn thành vực rộng bốn ô, dưới là khoảng trời; con quái đứng quay lưng ra vực
				for (int x = -12; x <= -9; x++) for (int z = 1 - R; z < R; z++) dat(x, 0, z, Blocks.AIR.defaultBlockState());
				dungO(-4, 0);
				m[0] = goiMot("q_bien_sau_x_thoi_oc", -7, 0);
				thap[0] = thap[1] = m[0].getY();
			});
			cho(d, 120, () -> {
				thap[1] = Math.min(thap[1], m[0].getY());
				return thap[1] < thap[0] - 1;
			});
			lam(d, () -> b.kiem(d + " lung la vuc thi khong lui xuong", thap[1] >= thap[0] - 0.6 && m[0].isAlive(), "do cao " + chu(thap[0]) + ", thap nhat " + chu(thap[1]) + ", dang o " + chu(m[0].position())));
			b.lam(() -> {
				if (!bo) for (int x = -12; x <= -9; x++) for (int z = 1 - R; z < R; z++) dat(x, 0, z, Blocks.OBSIDIAN.defaultBlockState());
			});

			String q = "2A-9 q_the_end_vo_ma_tach";
			List<String> loi = new ArrayList<>();
			Vec3[] dau = new Vec3[1];
			lam(q, () -> {
				moLuot();
				if (log != null) loi.addAll(lay(log.minh)); // lỗi của các dòng trước: in ở cuối, không tính cho con này
				m[0] = goiMot("q_the_end_vo_ma_tach", 3, 0);
				dau[0] = m[0].position();
				xa[0] = m[0].distanceTo(p());
			});
			nghi(q, 100);
			lam(q, () -> {
				Net.Con c = net(m[0], "giu_khoang_cach");
				int viec = NetGiuKhoangCach.quyetDinh(xa[0], xa[0], c.p.so("tu"), c.p.so("den"), 32);
				// gọi thẳng nết một nhịp, ngoài khung bắt lỗi: lỗi ném ra đây dù không nghe được log
				SoQuai.net("giu_khoang_cach").nhip(c, Nhip2.tick());
				List<String> moi = log == null ? List.of() : lay(log.minh);
				b.kiem(q + " than khong di duoc van chay net, khong loi", viec == NetGiuKhoangCach.LUI && !NetGiuKhoangCach.boQua(m[0]) && m[0].isAlive() && moi.isEmpty(),
					"cach nguoi " + chu(xa[0]) + ", net chon viec " + viec + " (lui la 1), " + chu(dau[0]) + " sang " + chu(m[0].position()) + ", ERROR " + moi);
				b.kiem("2A-2 toi 2A-9 khong de lai ERROR", loi.isEmpty(), loi.isEmpty() ? "0 dong" : loi.stream().distinct().limit(8).toList());
			});
		}

		// ---------- Dòng 10 ----------
		private void dong10() {
			String d = "2A-10", ma = "q_bai_trieu_x_lao_chai";
			Mob[] m = new Mob[1];
			double[] keo = {0};
			lam(d, () -> {
				moLuot();
				m[0] = goiMot(ma, 8, 0);
				giuCho = false;
			});
			cho(d, 200, () -> {
				keo[0] = Math.max(keo[0], p().getX() - neo.x); // con quái ở phía x dương
				return keo[0] >= 1.5;
			});
			lam(d, () -> {
				b.kiem(d + " bi keo lai gan", keo[0] >= 1.5, "dich ve phia no " + chu(keo[0]) + " khoi, than " + SoQuai.loai(ma).than().toShortString());
				moLuot();
				m[0] = goiMot(ma, 8, 0);
			});
			cho(d, 200, () -> net(m[0], "keo_gan").nho[0] > Nhip2.tick());
			lam(d, () -> {
				if (net(m[0], "keo_gan").nho[0] <= Nhip2.tick()) throw new IllegalStateException("200 tick khong cang day lan nao");
				vach(2, 2, -3, 3, 4, Blocks.OBSIDIAN.defaultBlockState()); // nấp kịp lúc dây đang căng
				veNeo(p());
				giuCho = false;
				keo[0] = 0;
				b.kiem(d + " co tuong che thi no khong thay nguoi", !m[0].hasLineOfSight(p()), "no o " + chu(m[0].position()));
			});
			cho(d, 40, () -> {
				keo[0] = Math.max(keo[0], p().position().distanceTo(neo));
				return false;
			});
			lam(d, () -> b.kiem(d + " nap sau tuong thi khong bi keo", keo[0] < 0.5, "xe dich nhieu nhat " + chu(keo[0]) + " khoi trong 40 tick"));
			b.lam(() -> {
				giuCho = true;
				if (!bo) vach(2, 2, -3, 3, 4, Blocks.AIR.defaultBlockState());
			});
		}

		// ---------- Dòng 11 ----------
		private void dong11() {
			String d = "2A-11";
			List<String> loai = new ArrayList<>(toNhat(Kho2.tatCa("quai"), 8));
			loai.addAll(List.of("q_rung_dam_dia_khong_lo", "q_bai_trieu_x_lao_chai", "q_bien_sau_sua_den", "q_bai_trieu_co_thu", "q_the_end_vo_ma_tach"));
			for (String than : List.of("ghast", "ravager", "elder_guardian"))
				Kho2.tatCa("quai").entrySet().stream().filter(e -> Json2.chu(e.getValue(), "than", "").equals(than)).findFirst().ifPresent(e -> loai.add(e.getKey()));
			lam(d, () -> {
				moLuot();
				bat("mien");
				BlockState da = Blocks.OBSIDIAN.defaultBlockState(), rong = Blocks.AIR.defaultBlockState();
				// phòng thấp: lòng 5 x 5 cao 2 khối; bể nước: lòng 5 x 5 sâu 3
				vach(-12, -6, -12, -6, 3, da);
				vach(-11, -7, -11, -7, 2, rong);
				vach(6, 12, 6, 12, 3, da);
				vach(7, 11, 7, 11, 3, Blocks.WATER.defaultBlockState());
			});
			record Noi1(String ten, double x, double y, double z, boolean nuoc) {}
			for (Noi1 n : List.of(new Noi1("phong cao 2 khoi", -9, 0, -9, false), new Noi1("sat vach", R - 0.55, 0, 0, false), new Noi1("duoi nuoc", 9, 1, 9, true), new Noi1("giua phong", 0, 0, 5, false))) {
				lam(d, () -> {
					int ra = 0, nuoc = 0;
					List<String> ket = new ArrayList<>(), khong = new ArrayList<>();
					for (String ma : loai) {
						Mob m = Noi.quai.goi(ma, w, cho(n.x, n.z).add(0, n.y, 0), null);
						if (m == null) {
							khong.add(ma);
							continue;
						}
						cua.add(m);
						ra++;
						m.refreshDimensions(); // cỡ của loài tới nhịp đầu mới vào hộp va chạm: không làm mới thì chỉ đo được hộp của thân gốc
						if (w.getFluidState(m.blockPosition()).getType() == Fluids.WATER) nuoc++;
						if (!w.noCollision(m, m.getBoundingBox().deflate(1e-3))) ket.add(ma + " o " + chu(m.position()));
						m.discard();
					}
					b.kiem(d + " " + n.ten + ": khong con nao nam trong khoi", ra > 0 && ket.isEmpty() && (!n.nuoc || nuoc > 0), ra + "/" + loai.size() + " con ra, " + nuoc + " con o trong nuoc, tra null " + khong + ", ket " + ket);
				});
			}
			UUID[] tran = {UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID()};
			int[] duoc = new int[3], con = new int[3];
			for (int t = 0; t < 3; t++) {
				int tt = t;
				lam(d, () -> con[tt] = SuatQuai.con(tran[tt]));
				for (int lan = 0; lan < 5; lan++) lam(d, () -> {
					for (int i = 0; i < 7; i++) {
						Mob m = Noi.quai.goi("q_bai_trieu_co_thu", w, cho(0, -8), tran[tt]);
						if (m == null) continue;
						duoc[tt]++;
						m.setNoAi(true);
						cua.add(m);
					}
				});
			}
			lam(d, () -> {
				b.kiem(d + " xin 35 con mot tran: chi ra " + SuatQuai.MOI_TRAN + ", con lai null", con[0] <= SuatQuai.MOI_TRAN && duoc[0] == con[0] && duoc[0] > 0, "con suat " + con[0] + ", ra " + duoc[0]);
				b.kiem(d + " qua " + SuatQuai.TOAN_SERVER + " con toan server thi null", duoc[1] == con[1] && con[2] == 0 && duoc[2] == 0, "tran hai con suat " + con[1] + " ra " + duoc[1] + ", tran ba con suat " + con[2] + " ra " + duoc[2]);
				donQuai(false);
				b.kiem(d + " don xong thi tra het suat", SuatQuai.dangSong(tran[0]) + SuatQuai.dangSong(tran[1]) == 0, SuatQuai.dangSong(tran[0]) + " va " + SuatQuai.dangSong(tran[1]));
				if (log != null) {
					List<String> loi = lay(log.minh);
					b.kiem(d + " (ca dong 10) khong de lai ERROR", loi.isEmpty(), loi.isEmpty() ? "0 dong" : loi.stream().distinct().limit(6).toList());
				}
			});
			b.lam(() -> {
				tra("mien");
				if (!bo) vach(1 - R, R - 1, 1 - R, R - 1, 3, Blocks.AIR.defaultBlockState());
			});
		}

		// ---------- Xác đang ngã lúc lưu ----------
		/** Lưu con quái đúng lúc nó đang ngã rồi nạp lại, như khi người hạ nó thoát và chunk bị dỡ: nó phải ngã nốt, không thành quái sống lần nữa. */
		private void dongXac() {
			String d = "2A-xac";
			Mob[] m = new Mob[1];
			lam(d, () -> {
				moLuot();
				lanChet = 0;
				var con = EntityTypes.HUSK.create(w, EntitySpawnReason.COMMAND);
				m[0] = con;
				con.setNoAi(true);
				con.addTag(THE_XAC);
				con.snapTo(cho(5, 0), 0, 0);
				cua.add(con);
				w.addFreshEntity(con);
			});
			nghi(d, 10);
			lam(d, () -> {
				m[0].damageCooldownTime = 0;
				m[0].hurtServer(w, w.damageSources().generic(), 100_000);
			});
			nghi(d, 5);
			lam(d, () -> {
				TagValueOutput ra = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, w.registryAccess());
				m[0].saveWithoutId(ra);
				CompoundTag luu = ra.buildResult();
				int nga = luu.getShortOr("DeathTime", (short) 0);
				m[0].discard();
				Entity e = EntityType.loadEntityRecursive(EntityTypes.HUSK, luu, w, EntitySpawnReason.LOAD, x -> x);
				if (!(e instanceof Mob xac)) throw new IllegalStateException("khong nap lai duoc con quai da luu");
				e.setUUID(UUID.randomUUID());
				m[0] = xac;
				cua.add(xac);
				boolean vao = w.addFreshEntity(xac);
				b.kiem(d + " quai luu luc dang nga nap lai thi van het mau", nga > 0 && vao && xac.deathTime > 0 && xac.getHealth() <= 0,
					"luu o tick nga " + nga + ", vao " + vao + ", deathTime " + xac.deathTime + ", mau " + xac.getHealth());
				boolean an = xac.hurtServer(w, w.damageSources().playerAttack(p()), 100_000);
				b.kiem(d + " danh vao xac ay khong an", !an, an);
			});
			cho(d, 60, () -> m[0].isRemoved());
			lam(d, () -> {
				b.kiem(d + " xac nga not roi bien, chi chet mot lan", m[0].isRemoved() && lanChet == 1, "bien " + m[0].isRemoved() + ", chet " + lanChet + " lan");
				donRoi();
			});
		}

		// ---------- Dọn ----------
		private void tra(String khoa) {
			Boolean cu = congTac.remove(khoa);
			if (cu != null) CongTac.dat(khoa, cu);
		}

		@SuppressWarnings("unchecked")
		private static AttachmentType<CompoundTag> loaiHoSo() throws ReflectiveOperationException {
			return (AttachmentType<CompoundTag>) tinh("LOAI");
		}

		private static Object tinh(String ten) throws ReflectiveOperationException {
			Field f = HoSo.class.getDeclaredField(ten);
			f.setAccessible(true);
			return f.get(null);
		}

		private void thu(String viec, BaiThu2.Viec v) {
			try {
				v.chay();
			} catch (Exception | LinkageError e) {
				b.kiem("2A don: " + viec, false, e);
			}
		}

		/** Chạy đúng một lần, khi bài xong, hỏng giữa chừng hoặc máy tắt. Việc nào lỗi thì các việc sau vẫn chạy. */
		private void don() {
			if (daDon) return;
			daDon = true;
			dang = null;
			thu("do bi cap", () -> {
				if (id == null) return;
				NetCapDo.DANG.values().removeIf(g -> g.nguoi().equals(id));
				JsonObject so = SoTG.so("capdo");
				for (String k : List.copyOf(so.keySet())) if (so.get(k) instanceof JsonObject x && Json2.chu(x, "nguoi", "").equals(id.toString())) so.remove(k);
				SoTG.ghi("capdo");
				if (SoTG.so("qua").remove(id.toString()) != null) SoTG.ghi("qua");
			});
			if (coPhong) {
				thu("thuc the", () -> donQuai(false));
				thu("khoi", () -> {
					for (BlockPos o : BlockPos.betweenClosed(san.offset(-R, 0, -R), san.offset(R, CAO + 1, R))) {
						if (KhoiTam.la(w, o)) KhoiTam.go(w, o);
						if (!w.getBlockState(o).isAir()) w.setBlock(o, Blocks.AIR.defaultBlockState(), 2 | 16);
					}
				});
			}
			thu("luat choi", () -> {
				var luat = w.getGameRules();
				if (sinhQuai != null) luat.set(GameRules.SPAWN_MOBS, sinhQuai, b.s);
				if (phaPhach != null) luat.set(GameRules.MOB_GRIEFING, phaPhach, b.s);
				if (doKho != null) b.s.setDifficulty(doKho, true);
			});
			thu("nguoi gia", this::donNguoi);
			thu("cong tac", () -> {
				for (String k : List.of("mien", "nd.quai", "nd")) tra(k); // khoá con trước, khoá cha sau cùng
			});
			thu("nghe log", () -> {
				if (log != null) log.mac(false);
			});
			if (coPhong) thu("dem lai", () -> {
				int quai = w.getEntitiesOfClass(Entity.class, hop(), e -> !(e instanceof Player)).size();
				b.kiem("2A don sach phong thu", trong(san) && quai == 0, "thuc the con " + quai + ", phong trong " + trong(san) + ", nd.quai " + Bat.co("nd.quai"));
			});
		}

		private void donNguoi() throws ReflectiveOperationException {
			ServerPlayer p = b.nguoi(TEN);
			if (p == null || id == null) return;
			p.setNoGravity(false);
			p.removeAllEffects();
			p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(mauGoc);
			p.setHealth(p.getMaxHealth());
			p.getFoodData().setFoodLevel(20);
			p.getInventory().clearContent();
			p.setExperienceLevels(0);
			p.setExperiencePoints(0);
			if (hoSo == null) ((AttachmentTarget) p).removeAttached(loaiHoSo());
			else ((AttachmentTarget) p).setAttached(loaiHoSo(), hoSo);
			// lúc thoát hồ sơ ghi tên người này vào bảng tóm tắt: người giả mới thì gỡ ra
			Map<?, ?> bang = (Map<?, ?>) tinh("BANG");
			UUID ai = id;
			if (!bangCu.contains(ai)) Nhip2.sau(40, () -> bang.remove(ai));
		}
	}
}
