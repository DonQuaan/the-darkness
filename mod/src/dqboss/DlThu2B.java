package dqboss;

import com.google.gson.JsonObject;
import dq2nen.BaiThu2;
import dq2nen.Bat;
import dq2nen.Goi2;
import dq2nen.Kho2;
import dq2nen.KhoiTam;
import dq2nen.Khoi2;
import dq2nen.Noi;
import dq2nen.loi.Json2;
import dq2nen.loi.ThamSo;
import dqchung.CongTac;
import dqchung.Guc;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Bài tự kiểm "boss-2": cách phá và luật sân của boss dữ liệu, dòng 15 tới 27 của bảng 1A. Gọi boss thật lên một sân kính trên trời với người giả
 * của Carpet, ép chiêu bằng Tran, đọc trạng thái riêng của cách phá để in con số thật. Trận gọi với một mã raid riêng rồi cho tan, không hạ con nào,
 * nên không có phần thưởng hay hồ sơ nào phải dọn. Mỗi dòng tự khép: dòng này hỏng thì dòng sau vẫn chạy.
 */
final class DlThu2B implements Goi2 {
	private static final String A = "ThuBoss2A", B = "ThuBoss2B";
	private static final BlockPos GIUA = new BlockPos(-72, 200, -632);
	private static final int NUA = 24, NUA_DOC = 18, DAI = 60;
	/** Sân dốc và chỗ đứng ngoài trận, tính từ GIUA. */
	private static final int Z_DOC = -60, Z_XA = 100;
	private static final Identifier MA = Identifier.fromNamespaceAndPath("dq2", "thu2b");
	private static final Identifier TUYET = Identifier.fromNamespaceAndPath("dq2", "ls_tuyet_phu");

	/** Quái không thuộc trận mà đứng trong tầm này quanh tâm sân thì bị ghi tên rồi dọn. */
	private static final int TAM_LA = 32;
	/** Con mang thẻ của mod phải còn đó chừng này tick mới tính là lọt: trận vừa tan dọn quái ở cuối tick. */
	private static final int CHO_LOT = 5;
	/** Vòng chịu chung của Vây Đàn nhận người tới đây: bán kính 2,5 cộng 0,4 khối rộng tay. */
	static final double VONG = 2.9;
	/** Lượt đang chạy, cho tai nghe đòn đánh; null là không có bài nào chạy. */
	private static @Nullable Luot dangChay;
	private static boolean daNghe;

	@Override
	public void dangKy() {
		BaiThu2.dang("boss-2", b -> {
			nghe();
			new Luot(b).soan();
		});
	}

	/** Tai nghe đòn đánh chỉ gắn khi bài chạy lần đầu, nên server thật không có nó. */
	private static void nghe() {
		if (daNghe) return;
		daNghe = true;
		ServerLivingEntityEvents.AFTER_DAMAGE.register((e, nguon, goc, nhan, chan) -> {
			if (dangChay != null && e instanceof ServerPlayer p) dangChay.anDon(p, nguon);
		});
	}

	// ---------- Tính thuần ----------
	/** Độ cao mặt sân dốc ở cột x: cứ ba khối lên một bậc, giữa sân là 0. */
	static int doc(int x) {
		return Math.floorDiv(x, 3);
	}

	/** Phần độ dời d nằm theo hướng h (đã chuẩn hoá). */
	static double theo(Vec3 d, Vec3 h) {
		return d.x * h.x + d.z * h.z;
	}

	/** Độ nâng nòng để mũi tên bay xa khối, mỗi tick toc khối, vẫn tới đúng độ cao ngắm. */
	static double nangNong(double xa, double toc) {
		double n = xa / toc;
		return 0.05 * n * (n + 1) / 2;
	}

	static boolean gan(double x, double y, double lech) {
		return Math.abs(x - y) <= lech;
	}

	/** Khe hẹp nhất giữa hai cột bất kỳ, đo như luật chừa lối của LsCotSup; dưới hai cột thì Integer.MAX_VALUE. */
	static int kheHep(List<BlockPos> chan) {
		int k = Integer.MAX_VALUE;
		for (int i = 0; i < chan.size(); i++) for (int j = 0; j < i; j++) k = Math.min(k, LsCotSup.khe(chan.get(i), chan.get(j)));
		return k;
	}

	/** Khoảng hở ngắn nhất giữa hai hộp; chạm hay lồng vào nhau thì 0. */
	static double cachHop(AABB a, AABB b) {
		double x = Math.max(0, Math.max(a.minX - b.maxX, b.minX - a.maxX));
		double y = Math.max(0, Math.max(a.minY - b.maxY, b.minY - a.maxY));
		double z = Math.max(0, Math.max(a.minZ - b.maxZ, b.minZ - a.maxZ));
		return Math.sqrt(x * x + y * y + z * z);
	}

	/** Thẻ đầu tiên cho thấy con quái là của mod (dqboss*, dq2*); null: không phải. */
	static @Nullable String theMod(Iterable<String> the) {
		for (String x : the) if (x.startsWith("dqboss") || x.startsWith("dq2")) return x;
		return null;
	}

	/** Gió đang thổi và còn thổi thêm ít nhất can tick nữa mới lặng. */
	static boolean conGio(int dem, int nhip, int can) {
		int k = Math.floorMod(dem - LsGioThoi.BAO - LsGioThoi.NGHI_SAU, nhip);
		return LsGioThoi.pha(dem, nhip) == LsGioThoi.Pha.THOI && k + can < nhip - LsGioThoi.BAO;
	}

	/** Sổ đòn của người giả trong một lượt đo: máu mất vì chính boss của trận tách khỏi máu mất vì mọi thứ khác. */
	static final class SoDon {
		double boss, khac;
		/** Số lần có thứ ngoài trận xen vào: đòn lạ, quái lạ, rơi khỏi sân. Khác 0 thì số đo không dùng được. */
		int la;

		void ghi(double mat, boolean cuaBoss, boolean laNgoai) {
			if (cuaBoss) boss += mat;
			else khac += mat;
			if (laNgoai) la++;
		}

		void xoa() {
			boss = khac = 0;
			la = 0;
		}
	}

	private static String f(double v) {
		return String.format(Locale.ROOT, "%.3f", v);
	}

	// ---------- Đọc trạng thái riêng ----------
	private static Object doc(Class<?> lop, @Nullable Object o, String ten) {
		try {
			Field x = lop.getDeclaredField(ten);
			x.setAccessible(true);
			return x.get(o);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(lop.getName() + "." + ten, e);
		}
	}

	private static Object doc(Object o, String ten) {
		return doc(o.getClass(), o, ten);
	}

	private static int so(Object o, String ten) {
		return ((Number) doc(o, ten)).intValue();
	}

	private static List<?> ds(Object o, String ten) {
		return (List<?>) doc(o, ten);
	}

	private static void dat(Object o, String ten, Object v) {
		try {
			Field x = o.getClass().getDeclaredField(ten);
			x.setAccessible(true);
			x.set(o, v);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(o.getClass().getName() + "." + ten, e);
		}
	}

	/** Một lượt chạy bài. */
	private static final class Luot {
		private final BaiThu2.Bai b;
		private final ServerLevel w;
		private final Map<BlockPos, BlockState> cu = new LinkedHashMap<>();
		private final List<int[]> chunk = new ArrayList<>();
		/** Việc dọn riêng của dòng đang chạy. */
		private final List<BaiThu2.Viec> donDong = new ArrayList<>();
		private String dong = "";
		/** Dòng đang chạy đã hỏng: bỏ các bước còn lại của nó. */
		private boolean bo;
		private Vec3 tam = Vec3.atBottomCenterOf(GIUA);
		private @Nullable Tran t;
		private UUID raid = UUID.randomUUID();
		private int soKhiXong;
		/** Chỗ giữ boss lúc nó không ra chiêu; null là để nó tự đi. */
		private @Nullable Vec3 giuO;
		/** Người giả được phép nằm gục. */
		private String choGuc = "";
		/** Chỗ giữ người giả A khi luật sân có gió; null là để yên. */
		private @Nullable Vec3 giuA;
		/** Gỡ mọi khối của luật sân mỗi tick, để đường lao và đường tên chỉ vướng thứ đang thử. */
		private boolean goSan;
		/** Dòng đo thêm: mọi phép kiểm chỉ in thành ghi chú, không tính đạt hỏng. */
		private boolean chiGhi;
		private int nhip;
		/** Đòn người giả A ăn trong lượt đo đang chạy. */
		private final SoDon soDon = new SoDon();
		/** Đang trong một lượt đo: mọi đòn trúng người giả đều được ghi ra log. */
		private boolean trongDo;
		/** Lượt đo lại không cần tới: các bước của nó chỉ giữ sân, không làm gì. */
		private boolean boLuot;
		/** Máu người giả ngay trước đòn kế tiếp. */
		private final Map<String, Float> mauTruoc = new HashMap<>();
		/** Chỗ và lúc người giả còn chạm đất lần cuối, để nói được vì sao rơi. */
		private final Map<String, Vec3> datCuoi = new HashMap<>();
		private final Map<String, Long> datLuc = new HashMap<>();
		/** Quái mang thẻ của mod mà không thuộc trận nào: thấy lần đầu ở tick nào. */
		private final Map<UUID, Long> lot = new HashMap<>();

		Luot(BaiThu2.Bai b) {
			this.b = b;
			w = b.s.overworld();
		}

		// ---------- Khung ----------
		void soan() {
			b.don(this::donCuoi);
			b.lam(() -> dangChay = this);
			batCong();
			dungSan();
			dong("1A-15", this::doKhien);
			dong("1A-16", this::congTacPha);
			dong("1A-17", this::duTuong);
			dong("1A-18", () -> teDan(false));
			dong("1A-19", this::traDan);
			dong("1A-20", this::canDu);
			dong("1A-21", this::bonCachPha);
			dong("1A-22", this::sanThuHep);
			dong("1A-23", this::tuyetPhu);
			dong("1A-24", this::xacLinh);
			dong("1A-25", this::demLuatSan);
			dong("1A-26", this::gioThoi);
			dong("1A-27", this::vayDan);
			// Đo thêm, chỉ ghi: cách phá trên sân còn nguyên khối và trên sân dốc
			doThem("1A-17 giu san son duong", () -> huc("nui_bang_son_duong", "Húc Xuống Bậc", true));
			doThem("1A-17 giu san tuong bazan", () -> huc("nether_tuong_bazan", null, true));
			doThem("1A-18 giu san", () -> teDan(true));
			doThem("1A-25 huc san doc", this::hucDoc);
		}

		private void doThem(String so, Runnable soan) {
			dong(so, () -> {
				b.lam(() -> chiGhi = true);
				soan.run();
			});
		}

		private void dong(String so, Runnable soan) {
			b.lam(() -> {
				dong = so;
				bo = false;
				ghi("bat dau");
			});
			vao(A); // dòng trước làm mất người giả thì gọi lại
			soan.run();
			b.lam(this::khepDong);
		}

		/** Chạy cả khi dòng hỏng giữa chừng. */
		private void khepDong() throws Exception {
			for (BaiThu2.Viec v : List.copyOf(donDong).reversed()) {
				try {
					v.chay();
				} catch (Exception | LinkageError e) {
					Khoi2.LOG.error("[Thu] {} don dong loi", dong, e);
				}
			}
			donDong.clear();
			Noi.boss.tan(raid); // trận đã tan hay chưa gọi được thì lệnh này không làm gì
			t = null;
			giuO = giuA = null;
			goSan = false;
			chiGhi = false;
			trongDo = boLuot = false;
			choGuc = "";
			tam = Vec3.atBottomCenterOf(GIUA);
			for (Entity e : w.getEntitiesOfClass(Entity.class, new AABB(GIUA).inflate(16), x -> x instanceof ItemEntity || x instanceof AbstractArrow)) e.discard();
			ServerPlayer p = b.nguoi(A);
			if (p == null) return;
			b.lenh("player " + A + " stop");
			p.stopUsingItem();
			p.getInventory().clearContent();
			p.removeAllEffects();
		}

		private void ghi(String chu) {
			Khoi2.LOG.info("[Thu] ghi chu {}: {}", dong, chu);
		}

		private void boQua(String lyDo) {
			Khoi2.LOG.info("[Thu] BO QUA {}: {}", dong, lyDo);
		}

		private void kiem(String y, boolean dung, Object thay) {
			if (chiGhi) ghi(y + ": " + (dung ? "co" : "khong") + " (" + thay + ")");
			else b.kiem(dong + " " + y, dung, thay);
		}

		private void hong(Throwable e) {
			bo = true;
			kiem("chay het khong nem loi", false, e);
			if (chiGhi) Khoi2.LOG.warn("[Thu] {} nem loi", dong, e);
			else Khoi2.LOG.error("[Thu] {} nem loi", dong, e);
		}

		private void lam(BaiThu2.Viec v) {
			b.lam(() -> {
				if (bo) return;
				try {
					if (!boLuot) v.chay();
					giu();
				} catch (Exception | LinkageError e) {
					hong(e);
				}
			});
		}

		/** Đợi tới khi đúng; quá hạn thì dòng này hỏng, dòng sau vẫn chạy. */
		private void cho(String y, int han, BooleanSupplier dung) {
			int[] n = {0};
			b.doi(y, han + 20, () -> {
				if (bo) return true;
				try {
					nhip++;
					boolean xong = boLuot || dung.getAsBoolean();
					giu(); // cả tick cuối cũng hồi máu, kẻo bước sau tính lại máu đã đếm
					if (xong) return true;
				} catch (RuntimeException | LinkageError e) {
					hong(e);
					return true;
				}
				if (++n[0] % 300 == 0) ghi("dang doi " + y + ", " + n[0] + " tick");
				if (n[0] < han) return false;
				kiem(y, false, "qua " + han + " tick");
				bo = true;
				return true;
			});
		}

		/** Chạy viec mỗi tick trong tick tick. viec chạy trước giu() nên còn thấy máu vừa mất. */
		private void trong(int tick, Runnable viec) {
			int[] n = {0};
			cho("chay " + tick + " tick", tick + 5, () -> {
				viec.run();
				return ++n[0] >= tick;
			});
		}

		private void nghi(int tick) {
			trong(tick, () -> {});
		}

		// ---------- Kẻ ngoài trận ----------
		/** Đo một việc; có thứ ngoài trận xen vào thì đo lại đúng một lần. doan nhận số thứ tự lượt (1, 2) và chỉ soạn bước. */
		private void doHaiLuot(String ten, IntConsumer doan) {
			b.lam(() -> batDo());
			doan.accept(1);
			b.lam(() -> {
				boLuot = soDon.la == 0;
				if (boLuot) return;
				ghi(ten + ": " + soDon.la + " lan co thu ngoai tran xen vao, do lai mot lan");
				batDo();
			});
			doan.accept(2);
			b.lam(() -> {
				if (!boLuot && soDon.la > 0) ghi(ten + ": lan do lai van bi xen vao " + soDon.la + " lan, so do khong tin duoc");
				trongDo = boLuot = false;
			});
		}

		private void batDo() {
			trongDo = true;
			soDon.xoa();
		}

		/**
		 * Con này là thân boss hay lính của đúng trận đang đo. Không hỏi SoTran.song: con lính bị bỏ quên khi trận tan vẫn nằm trong sổ ấy tới lúc
		 * bị xoá, hỏi ở đó thì chính con lọt cần bắt lại được coi là hợp lệ. Boss của một trận khác lọt vào sân cũng là kẻ lạ.
		 */
		private boolean cuaTran(Entity e) {
			return t != null && (e == t.boss || t.linh.containsKey(e.getUUID()));
		}

		private String ta(Entity e) {
			ServerPlayer p = b.nguoi(A);
			String ra = BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()) + " \"" + e.getName().getString() + "\" the " + e.entityTags() + " o " + f(e.getX()) + " " + f(e.getY()) + " " + f(e.getZ());
			if (e instanceof Mob m) {
				var st = m.getAttribute(Attributes.ATTACK_DAMAGE);
				ra += ", suc danh " + (st == null ? "khong co" : "goc " + f(st.getBaseValue()) + " nay " + f(st.getValue())) + ", cam " + m.getMainHandItem();
			}
			return p == null ? ra : ra + ", cach A " + f(e.position().distanceTo(p.position()));
		}

		/** Người giả vừa ăn một đòn. Máu mất tính bằng hiệu máu thật, vì mod khác có thể đổi số giữa chừng. */
		private void anDon(ServerPlayer p, DamageSource s) {
			String ten = p.getGameProfile().name();
			if (!ten.equals(A) && !ten.equals(B)) return;
			double mat = Math.max(0, mauTruoc.getOrDefault(ten, p.getMaxHealth()) - p.getHealth());
			mauTruoc.put(ten, p.getHealth());
			Entity ke = s.getEntity() != null ? s.getEntity() : s.getDirectEntity();
			boolean cuaBoss = ke != null && t != null && ke == t.boss;
			// đòn của sân (Tran.danhNen) là phép không người đánh; người giả đang gục mất máu dần cũng không có người đánh; ngã sau cú hất là hệ quả của đòn đã ghi
			boolean la = ke == null ? ten.equals(A) && !s.is(DamageTypes.MAGIC) && !s.is(DamageTypes.FALL) : !cuaBoss && !(ke instanceof ServerPlayer) && !cuaTran(ke);
			if (ten.equals(A)) soDon.ghi(mat, cuaBoss, la);
			else if (la) soDon.la++;
			if (trongDo || la && ke != null)
				ghi("don trung " + ten + ": " + s.getMsgId() + ", mat " + f(mat) + " mau, " + (cuaBoss ? "boss cua tran" : la ? "NGOAI TRAN" : "cua tran") + (ke == null ? ", khong co ke danh" : ", ke danh " + ta(ke)));
		}

		/** Quái không thuộc trận nào mà ở gần sân: ghi tên rồi dọn. Con mang thẻ của mod là lỗi sót quái nên bài phải hỏng, kể cả ở dòng chỉ ghi. */
		private void donLa() {
			long nay = w.getGameTime();
			for (Mob m : w.getEntitiesOfClass(Mob.class, new AABB(BlockPos.containing(tam)).inflate(TAM_LA), x -> x.isAlive() && !cuaTran(x))) {
				String the = theMod(m.entityTags());
				if (the != null && nay - lot.computeIfAbsent(m.getUUID(), k -> nay) < CHO_LOT) continue;
				lot.remove(m.getUUID());
				soDon.la++;
				String ai = ta(m);
				if (the != null) b.kiem(dong + " khong co quai cua mod lot vao san", false, ai);
				else ghi("quai la trong san, don di: " + ai);
				m.discard();
			}
		}

		/** Vì sao rơi: chỗ chạm đất cuối, bao lâu rồi, và ô sàn ở đó còn hay mất. */
		private void ghiRoi(String ten, ServerPlayer p) {
			Vec3 c = datCuoi.get(ten);
			String tu = "chua cham dat lan nao";
			if (c != null) {
				BlockPos o = BlockPos.containing(c.x, c.y - 0.5, c.z);
				tu = "cham dat lan cuoi o " + f(c.x - tam.x) + " " + f(c.y - tam.y) + " " + f(c.z - tam.z) + " so voi tam, " + (w.getGameTime() - datLuc.get(ten)) + " tick truoc, o san o do nay la "
					+ BuiltInRegistries.BLOCK.getKey(w.getBlockState(o).getBlock());
			}
			Vec3 d = p.position().subtract(tam);
			ghi(ten + " roi khoi san, dua ve (dang o " + f(d.x) + " " + f(d.y) + " " + f(d.z) + " so voi tam; " + tu + ")");
			soDon.la++;
		}

		/** Mỗi tick: người giả không chết, boss đứng đúng chỗ khi rảnh và không tự ra chiêu ngoài bài, sân không có quái lạ. */
		private void giu() {
			donLa();
			for (String ten : new String[] {A, B}) {
				ServerPlayer p = b.nguoi(ten);
				if (p == null || !p.isAlive()) continue;
				chiSo(p, Attributes.MAX_HEALTH, 400);
				chiSo(p, Attributes.ATTACK_DAMAGE, 60);
				if (ten.equals(choGuc)) continue;
				if (Guc.dangGuc(p)) Guc.ep(p, false);
				p.setHealth(p.getMaxHealth());
				mauTruoc.put(ten, p.getHealth());
				if (p.getY() < tam.y - 9) { // rơi khỏi sân
					ghiRoi(ten, p);
					toi(ten, tam.add(4, 0, 0));
				} else if (p.onGround()) {
					datCuoi.put(ten, p.position());
					datLuc.put(ten, w.getGameTime());
				}
				if (giuA != null && ten.equals(A) && p.position().subtract(giuA).horizontalDistance() > 1) toi(A, giuA);
			}
			if (t == null || t.xong || t.boss == null) return;
			if (goSan) KhoiTam.go(t.id);
			t.nghi = Math.max(t.nghi, 400);
			if (giuO == null || t.dang != null || t.dangChoang()) return;
			t.boss.getNavigation().stop();
			t.boss.setDeltaMovement(Vec3.ZERO);
			t.boss.setPos(giuO.x, giuO.y, giuO.z);
		}

		/** Chỉ số tạm, không lưu theo người. */
		private static void chiSo(ServerPlayer p, Holder<Attribute> a, double them) {
			var i = p.getAttribute(a);
			if (i != null && !i.hasModifier(MA)) i.addTransientModifier(new AttributeModifier(MA, them, AttributeModifier.Operation.ADD_VALUE));
		}

		// ---------- Sân, người, công tắc ----------
		private void batCong() {
			b.lam(() -> {
				boolean nd = Bat.co("nd");
				CongTac.dat("nd", true);
				boolean boss = Bat.co("nd.boss");
				CongTac.dat("nd.boss", true);
				boolean quen = Bat.co("thoiquen"); // người giả không được để lại mẫu thói quen
				CongTac.dat("thoiquen", false);
				b.don(() -> {
					CongTac.dat("thoiquen", quen);
					CongTac.dat("nd.boss", boss);
					CongTac.dat("nd", nd);
				});
			});
		}

		private void khoi(BlockPos o, BlockState moi) {
			BlockState nay = w.getBlockState(o);
			if (nay == moi) return;
			cu.putIfAbsent(o.immutable(), nay);
			w.setBlock(o, moi, 2 | 16);
		}

		/** Dựng rải mỗi tick một chunk hay một hàng. Nền kính để đêm không tự đẻ quái. */
		private void dungSan() {
			napVung(-NUA, DAI, -NUA, NUA);
			napVung(-NUA_DOC, NUA_DOC, Z_DOC - NUA_DOC, Z_DOC + NUA_DOC);
			napVung(-1, 1, Z_XA - 1, Z_XA + 1);
			BlockState kinh = Blocks.GLASS.defaultBlockState(), rong = Blocks.AIR.defaultBlockState();
			for (int x0 = -NUA; x0 <= DAI; x0++) {
				int x = x0, nua = x0 <= NUA ? NUA : 2;
				b.lam(() -> {
					for (int z = -nua; z <= nua; z++) for (int y = -1; y < 12; y++) khoi(GIUA.offset(x, y, z), y < 0 ? kinh : rong);
				});
			}
			for (int x0 = -NUA_DOC; x0 <= NUA_DOC; x0++) {
				int x = x0, cao = doc(x0);
				b.lam(() -> {
					for (int z = -NUA_DOC; z <= NUA_DOC; z++) for (int y = -2; y < 12; y++) khoi(GIUA.offset(x, cao + y, Z_DOC + z), y < 0 ? kinh : rong);
				});
			}
			b.lam(() -> {
				for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) khoi(GIUA.offset(x, -1, Z_XA + z), kinh);
			});
		}

		private void napVung(int x0, int x1, int z0, int z1) {
			for (int x = GIUA.getX() + x0 >> 4; x <= GIUA.getX() + x1 >> 4; x++) for (int z = GIUA.getZ() + z0 >> 4; z <= GIUA.getZ() + z1 >> 4; z++) {
				int cx = x, cz = z;
				b.lam(() -> {
					if (w.setChunkForced(cx, cz, true)) chunk.add(new int[] {cx, cz});
				});
			}
		}

		private void vao(String ten) {
			b.lam(() -> {
				if (b.nguoi(ten) == null) b.lenh("player " + ten + " spawn at " + (tam.x + 4) + " " + tam.y + " " + tam.z + " facing 90 0 in minecraft:overworld in survival");
			});
			b.doi("nguoi gia " + ten + " vao", 200, () -> b.nguoi(ten) != null);
			b.lam(() -> {
				b.nguoi(ten).getInventory().clearContent();
				giu();
			});
		}

		/** Đưa người giả tới chỗ c, đứng yên. */
		private void toi(String ten, Vec3 c) {
			ServerPlayer p = b.nguoi(ten);
			p.teleportTo(c.x, c.y, c.z);
			p.setDeltaMovement(Vec3.ZERO);
			p.resetFallDistance();
		}

		private void nhin(ServerPlayer p, Vec3 c) {
			p.lookAt(EntityAnchorArgument.Anchor.EYES, c);
		}

		private ServerPlayer a() {
			ServerPlayer p = b.nguoi(A);
			if (p == null) throw new IllegalStateException("nguoi gia " + A + " khong con trong server");
			return p;
		}

		private void donCuoi() throws Exception {
			dangChay = null;
			try {
				khepDong();
			} finally { // khép dòng hỏng thì sân và chunk vẫn phải trả
				for (String ten : new String[] {A, B}) if (b.nguoi(ten) != null) b.lenh("player " + ten + " kill");
				cu.forEach((o, k) -> w.setBlock(o, k, 2 | 16));
				for (int[] c : chunk) w.setChunkForced(c[0], c[1], false);
			}
			Khoi2.LOG.info("[Thu] ghi chu: tra {} khoi, tha {} chunk", cu.size(), chunk.size());
		}

		// ---------- Trận ----------
		/** Gọi boss ở giữa sân, người giả đứng lệch lech. Boss chưa đánh được gì cho tới khi bài cho phép. */
		private void goiNgay(String ma, Vec3 lech) {
			lam(() -> {
				toi(A, tam.add(lech));
				raid = UUID.randomUUID();
				soKhiXong = 0;
				t = null;
				giuO = null;
				boolean ok = Noi.boss.goi(ma, w, tam, 1, 1, raid, (ha, cong) -> soKhiXong++);
				for (Tran x : SoTran.dang.values()) if (x.loai.ma.equals(ma) && x.w == w && x.nha.distanceTo(tam) < 1) t = x;
				if (!ok || t == null) throw new IllegalStateException("khong goi duoc " + ma + " (do kho " + w.getDifficulty() + ", " + SoTran.dang.size() + " tran dang chay)");
				t.thu = true;
				t.khongChem = true;
			});
		}

		/** Như goiNgay rồi đợi boss hết bất tử và cách phá, luật sân đã dựng; boss được giữ ở giữa sân. */
		private void goi(String ma, Vec3 lech) {
			goiNgay(ma, lech);
			lam(() -> giuO = tam);
			cho("tran " + ma + " dung xong", 200, () -> t.boss != null && t.batTu == 0 && DlTran.dem(t)[0] >= 0);
		}

		/** Cho tan rồi soát: không cách phá, luật sân nào bị gỡ vì lỗi, báo kết thúc đúng một lần, không sót vật hay khối. */
		private void tan() {
			Tran[] x = {null};
			int[][] dem = {null};
			lam(() -> {
				x[0] = t;
				dem[0] = DlTran.dem(t);
				giuO = null;
				Noi.boss.tan(raid);
				t = null;
			});
			nghi(3);
			lam(() -> {
				int can = Json2.ds(Kho2.mot("boss", x[0].loai.ma), "cach_pha").size();
				List<Entity> sot = w.getEntitiesOfClass(Entity.class, new AABB(BlockPos.containing(tam)).inflate(16),
					e -> e.entityTags().contains(DqBoss.THE) || e.entityTags().contains(DqBoss.LINH) || e.entityTags().contains(DqBoss.VAT));
				int khoi = soKhoiTam();
				kiem(x[0].loai.ma + " chay khong loi, tan thi sach", dem[0][0] == can && dem[0][1] == 1 && x[0].xong && soKhiXong == 1 && sot.isEmpty() && khoi == 0,
					"cach pha " + dem[0][0] + "/" + can + ", luat san " + dem[0][1] + "/1, bao ket thuc " + soKhiXong + " lan, sot " + sot.size() + " vat, " + khoi + " khoi tam");
			});
		}

		/** Khối tạm đang có quanh sân, của bất kỳ chủ nào. */
		private int soKhoiTam() {
			int n = 0;
			for (Object o : ((Map<?, ?>) doc(KhoiTam.class, null, "DANG")).values())
				if (doc(o, "w") == w && Vec3.atCenterOf((BlockPos) doc(o, "o")).distanceTo(tam) < 40) n++;
			return n;
		}

		/** Đối tượng cách phá hay luật sân (lớp dqboss.lop) đang sống trong trận; null khi không có. */
		private @Nullable Object timDang(String lop) {
			Object so = ((Map<?, ?>) doc(DlTran.class, null, "SO")).get(t);
			if (so == null) return null;
			for (String loai : new String[] {"pha", "san"}) for (Object x : ds(doc(so, loai), "ds")) if (x.getClass().getName().startsWith("dqboss." + lop + "$")) return x;
			return null;
		}

		private Object dang(String lop) {
			Object x = timDang(lop);
			if (x == null) throw new IllegalStateException(t.loai.ma + " khong co " + lop + " dang chay");
			return x;
		}

		private Chieu chieu(String ten) {
			return t.loai.chieu.stream().filter(x -> x.ten().equals(ten)).findFirst().orElseThrow(() -> new IllegalStateException(t.loai.ma + " khong co chieu " + ten));
		}

		/** Cho cách phá mở ngay thay vì đợi hết quãng chờ đầu trận: chỉ rút giờ chờ, mọi điều kiện khác giữ nguyên. */
		private void moSom(String lop) {
			Object x = dang(lop);
			CpCanDu.SoPha sp = (CpCanDu.SoPha) doc(x, "sp");
			ghi(lop + " hen mo o tick " + so(sp, "moLai") + ", bai cho mo tu tick " + so(x, "nay"));
			sp.hoan(so(x, "nay"), 0);
		}

		/** Đưa máu tới sát mốc rồi đánh thật một nhát; mỗi giai đoạn boss bất tử một lúc nên phải đợi. */
		private void sangGd(int gd) {
			cho("boss sang giai doan " + gd, 400, () -> {
				if (t.gd >= gd) return t.batTu == 0;
				if (t.batTu == 0 && nhip % 12 == 0) nhatSangGd();
				return false;
			});
		}

		private void nhatSangGd() {
			t.boss.setHealth(t.boss.getMaxHealth() * t.loai.nguong(t.gd) + 0.2f);
			a().attack(t.boss);
		}

		private List<Interaction> khung() {
			return w.getEntitiesOfClass(Interaction.class, new AABB(BlockPos.containing(tam)).inflate(16), e -> e.entityTags().contains(DqBoss.VAT));
		}

		private double matMau(ServerPlayer p) {
			return p.getMaxHealth() - p.getHealth();
		}

		// ---------- 15: Bẻ Thế Đánh ----------
		private void gioKhien() {
			ServerPlayer p = a();
			nhin(p, t.boss.getEyePosition());
			if (!p.isUsingItem()) p.startUsingItem(InteractionHand.OFF_HAND);
		}

		private int demDao() {
			return ((CpDoKhienDung.Dem) doc(dang("CpDoKhienDung"), "d")).dem();
		}

		private void doKhien() {
			int[] truoc = {0};
			goi("nether_thong_linh_cau", new Vec3(2.6, 0, 0));
			lam(() -> a().setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD)));
			cho("cach pha mo", 120, () -> so(dang("CpDoKhienDung"), "nay") >= 85);
			lam(this::gioKhien);
			nghi(12);
			lam(() -> t.chemTrung(a()));
			nghi(3);
			lam(() -> {
				kiem("gio khien do nhat chem thi dem len 1", demDao() == 1, demDao() + "/" + so(dang("CpDoKhienDung"), "so"));
				a().stopUsingItem();
			});
			nghi(25);
			lam(() -> t.chemTrung(a()));
			nghi(3);
			lam(() -> kiem("nhat khong do thi dem ve 0", demDao() == 0, demDao()));
			nghi(25);
			lam(() -> {
				toi(A, tam.add(2.6, 0, 0)); // nhát vừa rồi đã đẩy người ra xa
				t.raChieu(chieu("Chém Bổ"));
			});
			cho("chieu do_khien chem nhat dau", 120, () -> {
				if (t.dang == null) return true;
				if (t.baoDau > 0 && t.tDang >= t.baoDau - 8) gioKhien();
				return demDao() > 0;
			});
			lam(() -> {
				truoc[0] = demDao();
				kiem("do chuan nhip khuon do_khien cung duoc tinh", truoc[0] == 1, "dem " + truoc[0] + ", bao " + t.baoDau + " tick, gio khien truoc 8 tick");
				t.cat();
			});
			cho("do du so nhat lien tiep", 260, () -> {
				gioKhien();
				if (nhip % 25 == 0) t.chemTrung(a());
				return t.dangChoang();
			});
			lam(() -> kiem("du so nhat thi boss choang", t.dangChoang(), "choang con " + t.choang + " tick"));
			tan();
		}

		// ---------- 16: công tắc boss15.pha ----------
		private void congTacPha() {
			lam(() -> {
				boolean cha = Bat.co("boss15");
				CongTac.dat("boss15", true);
				boolean pha = Bat.co("boss15.pha");
				donDong.add(() -> {
					CongTac.dat("boss15.pha", pha);
					CongTac.dat("boss15", cha);
				});
			});
			for (boolean bat : new boolean[] {false, true}) {
				lam(() -> CongTac.dat("boss15.pha", bat));
				goi("bien_sau_ngan_dong", new Vec3(8, 0, 0));
				cho("Tra Le mo", 120, () -> so(dang("CpTraDanDu"), "nay") >= 85);
				lam(() -> {
					for (int i = 0; i < so(dang("CpTraDanDu"), "so"); i++) DlNghe.viec(t, CpTraDanDu.KHUON, a());
				});
				nghi(3);
				lam(() -> kiem("boss15.pha " + (bat ? "bat" : "tat") + ": boss du lieu choang", t.dangChoang(), "cong tac " + Bat.co("boss15.pha") + ", choang con " + t.choang));
				tan();
				lam(() -> phaBossGoc(bat));
			}
		}

		private void phaBossGoc(boolean bat) {
			String ma = RaidApi.ma().stream().filter(x -> LoaiBoss.theoMa(x).kieu == LoaiBoss.Kieu.BO).findFirst().orElseThrow();
			RaidApi.Boss g = RaidApi.goiKhongQua(ma, w, tam, 1, 1, 1, "dq2.thu2b");
			if (g == null || g.than() == null) throw new IllegalStateException("khong goi duoc boss goc " + ma);
			try {
				Tran x = SoTran.cua(g.than().getUUID());
				boolean nhan = x.pha(80, "Bài thử", null);
				kiem("boss15.pha " + (bat ? "bat" : "tat") + ": boss goc " + ma + (bat ? " choang" : " khong choang"), nhan == bat && x.dangChoang() == bat, "nhan " + nhan + ", choang " + x.choang);
			} finally {
				g.tan();
			}
		}

		// ---------- 17: Mời Vào Tường ----------
		private void duTuong() {
			lam(() -> ghi("mang san cua luat Hai Tang bi go trong dong nay de duong lao chi vuong cot"));
			huc("nui_bang_son_duong", "Húc Xuống Bậc", false);
			huc("nether_tuong_bazan", null, false);
			huc("rung_dam_cu_vong_canh", "Bổ Nghiêng", false);
		}

		/** ten null: boss không có chiêu lao, đợi nó tự húc. giuSan: để nguyên khối của luật sân. */
		private void huc(String ma, @Nullable String ten, boolean giuSan) {
			Object[] cot = {null};
			BlockPos[] chan = {null};
			Vec3[] cho = new Vec3[2];
			int[] so = {0, 0};
			goi(ma, new Vec3(3, 0, 0));
			lam(() -> goSan = !giuSan);
			cho("cot cua Moi Vao Tuong moc", 320, () -> {
				Object du = dang("CpDuTuong");
				if (so(du, "nay") < 70) return false;
				if (ds(du, "cot").isEmpty()) return giuSan && so(du, "nay") > 220 && (chan[0] = mepSan()) != null; // lượt dựng bù ở tick 200 cũng không có chỗ
				cot[0] = ds(du, "cot").getFirst();
				chan[0] = (BlockPos) doc(cot[0], "chan");
				return KhoiTam.la(w, chan[0]);
			});
			boolean bay = ma.equals("rung_dam_cu_vong_canh");
			if (giuSan) lam(() -> ghi(ma + " giu san: " + (cot[0] == null ? "san cao bit het cho dung cot, cho no huc vao mep san cao" : ds(dang("CpDuTuong"), "cot").size() + " cot")));
			if (bay) bayVe(ma, ten, cot);
			lam(() -> {
				giuO = tam.add(0, bay ? 8 : 0, 0);
				Vec3 c = Vec3.atBottomCenterOf(chan[0]);
				Vec3 h = c.subtract(tam).horizontal().normalize();
				cho[0] = c.subtract(h.scale(bay ? 1.2 : 1.6)); // cột nằm chéo 45 độ: gần hơn 1,2 là người lún vào cột
				cho[1] = cho[0].add(-h.z * 5, 0, h.x * 5);
				toi(A, cho[0]);
			});
			nghi(12); // đủ một nhịp nửa giây cho trận thấy chỗ đứng mới
			lam(() -> {
				giuO = null; // giữ lại thì lúc vừa húc xong nó bị kéo khỏi cột
				if (ten != null) {
					t.raChieu(chieu(ten));
					return;
				}
				Object du = dang("CpDuTuong");
				ghi(ma + " tu huc o tick " + so(du, "lucHuc") + ", bai cho huc som");
				dat(du, "lucHuc", so(du, "nay") + 5);
				t.thu = false;
			});
			cho(ma + " lao vao cot", 300, () -> {
				if (t.dangChoang()) return true;
				if (t.dang == null) return so[0] > 0 && ++so[1] > 8;
				so[0]++;
				int ne = t.baoDau + (bay ? MdBoNhao.LEN - MdBoNhao.KHOA + 3 : 0);
				if (t.baoDau > 0 && t.tDang == ne) toi(A, cho[1]);
				return false;
			});
			nghi(1);
			lam(() -> {
				boolean vo = cot[0] != null && (Boolean) doc(cot[0], "vo");
				kiem(ma + ": boss choang", t.dangChoang(), "choang con " + t.choang + ", cach cot " + f(t.boss.position().distanceTo(Vec3.atBottomCenterOf(chan[0]))));
				if (cot[0] != null || !giuSan) kiem(ma + ": cot do", vo && !KhoiTam.la(w, chan[0]) && w.getBlockState(chan[0]).isAir(), "vo " + vo + ", o chan cot " + w.getBlockState(chan[0]));
				if (giuSan) {
					Vec3 d = t.boss.position().subtract(tam);
					ghi(ma + " giu san: boss dung cach tam " + f(d.horizontalDistance()) + ", cao hon san " + f(d.y) + ", " + soKhoiTam() + " khoi tam");
				}
			});
			tan();
		}

		/** Ô dưới đất, thẳng dưới khối sàn cao gần tâm nhất của luật sân; null khi sân không có khối nào. */
		private @Nullable BlockPos mepSan() {
			return KhoiTam.cacO(t.id).stream().map(o -> new BlockPos(o.getX(), GIUA.getY(), o.getZ()))
				.min(Comparator.comparingDouble(o -> Vec3.atBottomCenterOf(o).distanceToSqr(tam))).orElse(null);
		}

		/** Boss bay đứng ở chỗ mồi, cách cột chừng 1,2 khối về phía ngoài, rồi bổ: đường bay lên về giữa sân quét sát cột mà không được tính là đâm tường. */
		private void bayVe(String ma, String ten, Object[] cot) {
			AABB[] hop = {null};
			Vec3[] tu = {null};
			double[] sat = {Double.MAX_VALUE}, ve = {Double.MAX_VALUE};
			int[] choang = {0};
			lam(() -> {
				BlockPos chan = (BlockPos) doc(cot[0], "chan");
				hop[0] = new AABB(chan).expandTowards(0, 2, 0);
				Vec3 c = Vec3.atBottomCenterOf(chan), h = c.subtract(tam).horizontal().normalize();
				// thân boss rộng hơn người: đứng gần quá thì lún vào cột, đường bay lên không còn vướng gì
				giuO = c.add(h.scale(Math.max(1.2, (0.5 + t.boss.getBbWidth() / 2 + 0.05) * Math.sqrt(2))));
				toi(A, c.add(h.scale(1.2)));
			});
			nghi(12);
			lam(() -> {
				giuO = null;
				tu[0] = t.boss.position();
				dat(t, "da", Vec3.ZERO); // đà tích lại lúc bị giữ làm đường bay lên lệch khỏi cột
				t.raChieu(chieu(ten));
			});
			cho("bay len tu cho moi ve giua san", 200, () -> {
				if (t.dangChoang()) {
					choang[0]++;
					return true;
				}
				if (t.dang == null) return true;
				// như lượt bổ thứ hai của chiêu: đã qua mấy tick đầu mà cách phá không xét, nên chỉ còn luật «đang bay lên thì chưa phải lao» đỡ cho nó
				if (t.tDang == 1) dat(dang("CpDuTuong"), "tuMo", 100);
				// chỉ đo khi boss đã rời chỗ xuất phát: chỗ ấy vốn đã sát cột
				if (t.boss.position().distanceTo(tu[0]) > 0.3) sat[0] = Math.min(sat[0], cachHop(t.boss.getBoundingBox(), hop[0]));
				ve[0] = t.boss.position().subtract(tam).horizontalDistance();
				if (t.tDang < MdBoNhao.LEN + t.baoDau) return false;
				t.cat(); // cắt trước cú bổ: chỉ xét đoạn bay lên
				return true;
			});
			nghi(3);
			lam(() -> {
				boolean vo = (Boolean) doc(cot[0], "vo");
				kiem(ma + ": bay ve giua san khong bi tinh la dam tuong", choang[0] == 0 && !t.dangChoang() && t.mienChoang == 0 && sat[0] < 0.5 && ve[0] < 5 && !vo,
					"so tick choang " + choang[0] + ", khoang cach gan nhat toi cot " + (sat[0] == Double.MAX_VALUE ? "chua do" : f(sat[0]) + " khoi") + ", cot vo " + vo
						+ ", bay ve con cach tam " + (ve[0] == Double.MAX_VALUE ? "chua do" : f(ve[0])));
			});
		}

		/** Mời Vào Tường trên sân dốc: số cột nó tự dựng và một cú húc ngược dốc. */
		private void hucDoc() {
			Vec3[] tu = {null};
			lam(() -> tam = Vec3.atBottomCenterOf(GIUA.offset(0, 0, Z_DOC)));
			goi("bai_trieu_lau_thuyen", new Vec3(9, doc(9), 0));
			// thân rộng hơn bậc: đứng ở độ cao của bậc cao nhất dưới thân, kẻo lún trong đất và choáng ngay tại chỗ
			lam(() -> giuO = tam.add(0, doc(Mth.floor(0.5 + t.boss.getBbWidth() / 2)), 0));
			nghi(80); // cột và cách phá mở từ tick 60
			lam(() -> {
				Object du = dang("CpDuTuong");
				ghi("cot Moi Vao Tuong " + ds(du, "cot").size() + ", xet tuong san " + so(du, "canCot") + " (1: tu dung cot, -1: san du tuong), " + soKhoiTam() + " khoi tam");
				toi(A, tam.add(10, doc(10), 0));
			});
			nghi(12);
			lam(() -> {
				giuO = null;
				tu[0] = t.boss.position();
				t.raChieu(chieu("Húc Mũi"));
			});
			cho("cu huc nguoc doc", 300, () -> t.dangChoang() || t.dang == null);
			lam(() -> {
				Vec3 d = t.boss.position().subtract(tu[0]);
				long vo = ds(dang("CpDuTuong"), "cot").stream().filter(x -> (Boolean) doc(x, "vo")).count();
				ghi("huc nguoc doc: " + (t.dangChoang() ? "boss choang con " + t.choang : "boss khong choang") + ", di ngang " + f(d.horizontalDistance())
					+ " khoi, len " + f(d.y) + " khoi, cot Moi Vao Tuong do " + vo + ", than rong " + f(t.boss.getBbWidth()) + ", ho toi cot cua san "
					+ f(KhoiTam.cacO(t.id).stream().mapToDouble(o -> cachHop(t.boss.getBoundingBox(), new AABB(o))).min().orElse(-1)) + " (hon 0,4 ma choang la vi bac dat)");
			});
			tan();
		}

		// ---------- 18: Phá Tế Đàn ----------
		/** giuSan: để nguyên mảng sàn cao của luật Hai Tầng. */
		private void teDan(boolean giuSan) {
			Object[] te = {null};
			int[] n = {0, 0};
			goi("bai_trieu_phao_dai", new Vec3(4, 0, 0));
			lam(() -> {
				goSan = !giuSan;
				ghi(giuSan ? "giu nguyen mang san cua luat Hai Tang, " + soKhoiTam() + " khoi tam" : "mang san cua luat Hai Tang bi go trong dong nay de duong ten chi vuong te dan");
			});
			cho("te dan moc", 240, () -> {
				List<?> x = ds(dang("CpPhaVat"), "ds");
				return !x.isEmpty() && x.stream().allMatch(e -> doc(e, "khung") != null);
			});
			lam(() -> {
				te[0] = ds(dang("CpPhaVat"), "ds").getFirst();
				n[1] = ds(dang("CpPhaVat"), "ds").size();
				toi(A, ((Vec3) doc(te[0], "cho")).add(1.8, 0, 0));
			});
			cho("danh vo te dan", 200, () -> {
				if (!ds(dang("CpPhaVat"), "ds").contains(te[0])) return true;
				if (nhip % 20 == 0) {
					a().attack((Entity) doc(te[0], "khung"));
					n[0]++;
				}
				return false;
			});
			lam(() -> {
				int con = ds(dang("CpPhaVat"), "ds").size();
				kiem("te dan vo sau ba nhat day luc", n[0] == 3 && con == n[1] - 1, n[0] + " nhat, con " + con + "/" + n[1] + " te dan");
				te[0] = ds(dang("CpPhaVat"), "ds").getFirst();
				dat(te[0], "con", 1000.0); // đủ dày để đếm hết số tên
			});
			for (int xa : new int[] {5, 10, 20}) {
				int[] trung = {0, 0};
				for (int i = 0; i < 5; i++) {
					// tên bay 3 khối mỗi tick và khung chỉ soát mỗi tick một lần: năm mũi phải xuất phát lệch nhau, kẻo cả năm rơi đúng một nhịp
					double tuXa = xa - 0.6 * i;
					double[] truoc = {0};
					lam(() -> {
						truoc[0] = (Double) doc(te[0], "con");
						ban((Vec3) doc(te[0], "cho"), tuXa);
					});
					nghi(xa / 3 + 10);
					lam(() -> {
						double mat = truoc[0] - (Double) doc(te[0], "con");
						if (mat > 0.5) trung[0]++;
						if (mat > 1.5) trung[1]++;
					});
				}
				lam(() -> kiem("ten ban tu khoang " + xa + " khoi: qua nua duoc tinh, moi mui mot nhat", trung[0] >= 3 && trung[1] == 0, trung[0] + "/5 mui duoc tinh, " + trung[1] + " mui tinh qua mot nhat"));
			}
			tenCamSan();
			tan();
		}

		private Arrow ten(Vec3 tu, Vec3 huong, float toc) {
			Arrow x = new Arrow(w, a(), new ItemStack(Items.ARROW), new ItemStack(Items.BOW));
			x.setPos(tu.x, tu.y, tu.z);
			x.pickup = AbstractArrow.Pickup.DISALLOWED;
			x.shoot(huong.x, huong.y, huong.z, toc, 0);
			w.addFreshEntity(x);
			return x;
		}

		/** Bắn dọc theo tiếp tuyến của vòng tế đàn để boss ở giữa không chắn. */
		private void ban(Vec3 cho, double xa) {
			Vec3 r = cho.subtract(tam).horizontal().normalize(), doc = new Vec3(-r.z, 0, r.x);
			Vec3 tu = cho.add(doc.scale(xa)).add(0, 1.5, 0);
			toi(A, cho.add(doc.scale(xa + 1.2)));
			Vec3 v = cho.add(0, 0.85, 0).subtract(tu);
			ten(tu, v.add(0, nangNong(xa, 3), 0), 3);
		}

		private void tenCamSan() {
			Arrow[] x = {null};
			Vec3[] cho = {null, null};
			int[] n = {0};
			lam(() -> {
				cho[0] = tam.add(3, 0, 3);
				toi(A, tam.add(-5, 0, 0));
				x[0] = ten(cho[0].add(0, 1.5, 0), new Vec3(0, -1, 0), 1.5f);
			});
			nghi(15);
			lam(() -> {
				cho[1] = x[0].position();
				VatCham.dat(t, cho[0], 1.4, 1.7, 60, (p, luc, bam) -> n[0]++);
			});
			nghi(40);
			lam(() -> {
				kiem("ten cam san khong tu tinh nhat", n[0] == 0 && !x[0].isRemoved() && x[0].position().distanceTo(cho[1]) < 0.01, n[0] + " nhat sau 40 tick, ten con " + !x[0].isRemoved());
				x[0].discard();
			});
		}

		// ---------- 19: Trả Lễ ----------
		private void traDan() {
			int[] so = {0, 0, 0};
			goi("phe_tich_muc_tu", new Vec3(8, 0, 0));
			lam(this::choThaCau);
			cho("tha qua cau dau tien", 260, () -> doc(dang("CpTraDanDu"), "qua") != null);
			lam(() -> {
				so[0] = so(dang("CpTraDanDu"), "nay");
				kiem("qua cau dau tha sau 10 giay", so[0] >= CpTraDanDu.THA_DAU && so[0] <= CpTraDanDu.THA_DAU + 40, "tick " + so[0]);
				ghi("cac qua sau hen cach " + CpTraDanDu.CACH_THA + " tick, bai rut con 60");
			});
			cho("danh tra du ba qua", 900, () -> {
				if (t.dangChoang()) return true;
				Object le = dang("CpTraDanDu");
				so[1] = Math.max(so[1], so(le, "daTra"));
				so[2] = so(le, "so");
				int nay = so(le, "nay");
				List<Interaction> k = khung();
				if (nhip % 4 == 0 && !k.isEmpty()) a().attack(k.getFirst());
				if (k.isEmpty() && !((CpTraDanDu.Qua) doc(le, "qua")).dangTu() && so(le, "lucTha") > nay + 60) dat(le, "lucTha", nay + 60);
				return false;
			});
			lam(() -> kiem("danh tra du so qua thi boss choang", t.dangChoang() && so[1] >= so[2] - 1, "dem cao nhat thay duoc " + so[1] + "/" + so[2] + ", choang con " + t.choang));
			tan();

			CpTraDanDu.Qua[] qua = {null};
			int[] thay = {0};
			goi("phe_tich_muc_tu", new Vec3(8, 0, 0));
			lam(() -> {
				choThaCau();
				Object le = dang("CpTraDanDu");
				dat(le, "lucTha", so(le, "nay") + 90);
			});
			cho("cau bat dau tu", 160, () -> (qua[0] = (CpTraDanDu.Qua) doc(dang("CpTraDanDu"), "qua")) != null && qua[0].dangTu());
			nghi(6);
			lam(() -> {
				boolean tu = qua[0].dangTu();
				boolean nhan = t.pha(80, "Bài thử", null);
				if (!tu || !nhan) throw new IllegalStateException("khong dung duoc canh choang giua luc tu: dang tu " + tu + ", nhan choang " + nhan);
			});
			trong(60, () -> thay[0] += khung().size());
			lam(() -> kiem("choang luc cau dang tu thi cau tat", (Boolean) doc(qua[0], "bo") && thay[0] == 0, "da bo " + doc(qua[0], "bo") + ", so lan thay cau bay " + thay[0]));
			tan();
		}

		/** Trả Lễ chỉ thả cầu khi boss được đánh bình thường; giu() vẫn giữ nó không tự ra chiêu. */
		private void choThaCau() {
			t.thu = false;
			t.khongChem = false;
			giuA = tam.add(8, 0, 0); // sân này có gió
		}

		// ---------- 20: Cân Đủ ----------
		private void canDu() {
			Object[] o = {null, null};
			Vec3[] h = {null};
			int[] n = {0};
			goi("phe_tich_do_uy", new Vec3(3, 0, 3));
			cho("hai o can mo", 260, () -> ds(dang("CpCanDu"), "o").size() >= 2);
			lam(() -> {
				o[0] = ds(dang("CpCanDu"), "o").get(0);
				o[1] = ds(dang("CpCanDu"), "o").get(1);
				Vec3 de = (Vec3) doc(o[0], "de");
				h[0] = ((Vec3) doc(o[0], "tam")).subtract(de).horizontal().normalize();
				toi(A, de.subtract(h[0].scale(0.7)));
			});
			nghi(3);
			cho("day de vao o", 120, () -> {
				if ((Boolean) doc(o[0], "khoa")) return true;
				n[0]++;
				a().setPos(a().position().add(h[0].scale(0.11)));
				return false;
			});
			lam(() -> {
				kiem("mot nguoi day duoc de vao o", (Boolean) doc(o[0], "khoa"), n[0] + " tick di bo");
				toi(A, (Vec3) doc(o[1], "tam"));
				n[0] = 0;
			});
			cho("dung o kia thi boss choang", 60, () -> {
				n[0]++;
				return t.dangChoang();
			});
			lam(() -> kiem("choi mot minh van lam boss choang", t.dangChoang() && t.gan.size() == 1, t.gan.size() + " nguoi, dung o " + n[0] + " tick, choang con " + t.choang));
			tan();
		}

		// ---------- 21: Nến, Im Lặng, Lộ Lõi, Nghịch Hệ ----------
		private void bonCachPha() {
			nen();
			imLang("long_dat_phu_gieng", "Im Lang");
			imLang("the_end_thai_hu", "Im Lang boss bay");
			loLoi("long_dat_ngui_quang", "Lo Loi");
			loLoi("sa_mac_hac_nhat", "Lo Loi boss bay");
			nghichHe();
		}

		private void nen() {
			int[] n = {0};
			goi("nether_tu_te_lo_thieng", new Vec3(4, 0, 0));
			lam(() -> moSom("CpNenTat"));
			cho("boss thoi nen", 60, () -> (Boolean) doc(dang("CpNenTat"), "toi"));
			nghi(3);
			cho("thap lai nen", 200, () -> {
				if (t.dangChoang()) return true;
				if (nhip % 5 != 0) return false;
				for (Object e : (Object[]) doc(dang("CpNenTat"), "khung")) if (e != null) {
					a().attack((Entity) e);
					n[0]++;
					break;
				}
				return false;
			});
			lam(() -> kiem("Nen: thap du cay thi boss choang", t.dangChoang() && n[0] == so(dang("CpNenTat"), "so"), n[0] + " nhat cho " + so(dang("CpNenTat"), "so") + " cay, choang con " + t.choang));
			tan();
		}

		/** Bước ngang dài nhất của boss trong một tick kể từ lần hỏi trước; truoc[0] giữ chỗ cũ. */
		private double buoc(Vec3[] truoc) {
			Vec3 nay = t.boss.position();
			double d = truoc[0] == null ? 0 : nay.subtract(truoc[0]).horizontalDistance();
			truoc[0] = nay;
			return d;
		}

		/** tu, het: chỗ boss lúc bắt đầu và lúc hết thế đứng yên. */
		private void khongBiDich(String ten, double dai, Vec3 tu, Vec3 het) {
			double doi = het.subtract(tu).horizontalDistance();
			String thay = "buoc dai nhat trong mot tick " + f(dai) + " khoi, ca luot doi ngang " + f(doi) + " khoi, cach nguoi " + f(a().distanceTo(t.boss));
			kiem(ten + ": boss khong bi dich toi sat nguoi", dai < 1.5, thay);
			kiem(ten + ": boss dung yen suot luot", doi < 0.5, thay);
		}

		private void imLang(String ma, String ten) {
			Vec3[] truoc = {null}, tu = {null}, het = {null};
			double[] dai = {0};
			goi(ma, new Vec3(11, 0, 0));
			nghi(60); // bộ đếm kẹt của trận phải đang chạy thì mới biết nó có dịch boss giữa lúc nghe không
			lam(() -> moSom("CpImLang"));
			cho("boss bat dau nghe", 60, () -> doc(dang("CpImLang"), "luot") != null);
			lam(() -> {
				giuO = null;
				tu[0] = truoc[0] = t.boss.position();
			});
			cho("im du lau", 300, () -> {
				boolean nghe = doc(dang("CpImLang"), "luot") != null;
				if (het[0] == null) {
					dai[0] = Math.max(dai[0], buoc(truoc));
					if (!nghe || t.dangChoang()) het[0] = t.boss.position();
				}
				return t.dangChoang() || !nghe && nhip % 20 == 0;
			});
			lam(() -> {
				kiem(ten + ": ca san nin danh thi boss choang", t.dangChoang(), "choang con " + t.choang);
				khongBiDich(ten, dai[0], tu[0], het[0]);
			});
			tan();
		}

		private void loLoi(String ma, String ten) {
			Vec3[] truoc = {null}, tu = {null}, het = {null};
			double[] dai = {0};
			int[] n = {0};
			goi(ma, new Vec3(11, 0, 0));
			lam(() -> t.khongChem = false); // Lộ Lõi coi khongChem là boss đang nghe nên không chịu mở
			nghi(60); // như Im Lặng: để bộ đếm kẹt của trận chạy sẵn
			lam(() -> moSom("CpLoLoi"));
			cho("loi mo", 60, () -> CpLoLoi.dangMo(t));
			lam(() -> {
				giuO = null;
				tu[0] = truoc[0] = t.boss.position();
			});
			cho("loi khep lai", 200, () -> {
				dai[0] = Math.max(dai[0], buoc(truoc));
				if (CpLoLoi.dangMo(t)) return false;
				het[0] = t.boss.position();
				return true;
			});
			lam(() -> {
				khongBiDich(ten, dai[0], tu[0], het[0]);
				giuO = tam;
				moSom("CpLoLoi");
			});
			cho("loi mo lan hai", 80, () -> CpLoLoi.dangMo(t));
			cho("danh vao loi sau lung", 160, () -> {
				if (t.dangChoang() || !CpLoLoi.dangMo(t) && n[0] > 0 && nhip % 10 == 0) return true;
				if (nhip % 12 != 0) return false;
				double g = Math.toRadians((Float) doc(dang("CpLoLoi"), "huong"));
				toi(A, t.boss.position().add(Math.sin(g) * 3, 0, -Math.cos(g) * 3));
				a().attack(t.boss);
				n[0]++;
				return false;
			});
			lam(() -> kiem(ten + ": danh du sau lung thi boss guc", t.dangChoang(), n[0] + " nhat, choang con " + t.choang));
			tan();
		}

		private void nghichHe() {
			int[] n = {0};
			goi("phe_tich_hoa_hon", new Vec3(4, 0, 0));
			lam(() -> {
				giuO = tam.add(0, 2, 0);
				moSom("CpKhacHe");
			});
			cho("boss khoac ao sang", 60, () -> (Boolean) doc(dang("CpKhacHe"), "mo"));
			cho("nhay chem tay khong", 260, () -> {
				if (t.dangChoang() || n[0] > 0 && !(Boolean) doc(dang("CpKhacHe"), "mo") && nhip % 10 == 0) return true;
				int k = nhip % 16;
				if (k == 0) toi(A, tam.add(2.5, 3, 0));
				if (k == 5) {
					a().attack(t.boss);
					n[0]++;
				}
				return false;
			});
			lam(() -> kiem("Nghich He: don chi mang luc roi lam vo ao, boss choang", t.dangChoang(), n[0] + " nhat, choang con " + t.choang));
			tan();
		}

		// ---------- 22: Sân Thu Hẹp ----------
		private void sanThuHep() {
			double[] mau = {0, 0};
			int[] n = {0, 0};
			Vec3[] cho = {null};
			goi("nether_thong_linh_cau", new Vec3(3, 0, 0));
			cho("Be The Danh mo", 120, () -> so(dang("CpDoKhienDung"), "nay") >= 85);
			lam(() -> DlNghe.viec(t, CpDoKhienDung.DO_NHIP, a()));
			sangGd(2);
			lam(() -> {
				double r = (Double) doc(dang("LsSanThuHep"), "den");
				if (r >= t.banKinh()) throw new IllegalStateException("vanh khong thu: " + r + "/" + t.banKinh());
				toi(A, tam.add(Math.min(t.banKinh() - 2, r + 5), 0, 0));
				ghi("vanh thu con " + f(r) + "/" + t.banKinh() + ", nguoi dung cach tam " + f(a().getX() - tam.x));
			});
			nghi(LsSanThuHep.KHEP + 20);
			lam(() -> {
				cho[0] = a().position();
				n[1] = t.soTrung;
				mau[1] = demDao();
			});
			trong(100, () -> {
				double mat = matMau(a());
				if (mat < 0.01) return;
				mau[0] += mat;
				n[0]++;
			});
			lam(() -> {
				kiem("ngoai vanh mat nua tim moi giay", n[0] >= 4 && n[0] <= 6 && gan(mau[0] / n[0], 1, 0.05), n[0] + " lan trong 5 giay, tong " + f(mau[0]) + " mau");
				kiem("khong bi day", a().position().distanceTo(cho[0]) < 0.2, "xe dich " + f(a().position().distanceTo(cho[0])));
				kiem("khong tinh la don trung cua boss", t.soTrung == n[1] && mau[1] == 1 && demDao() == 1, "so don " + n[1] + " -> " + t.soTrung + ", dem do khien " + (int) mau[1] + " -> " + demDao());
			});
			tan();
		}

		// ---------- 23: Tuyết Phủ ----------
		private @Nullable Double cham(ServerPlayer p) {
			AttributeModifier m = p.getAttribute(Attributes.MOVEMENT_SPEED).getModifier(TUYET);
			return m == null ? null : m.amount();
		}

		private void doiCham(Double[] thay) {
			cho("tuyet bam chan", 200, () -> (thay[0] = cham(a())) != null);
		}

		private void tuyetPhu() {
			Double[] thay = {null};
			ServerPlayer[] p = {null};
			goi("nui_bang_son_mau", new Vec3(5, 0, 0));
			sangGd(2);
			sangGd(3);
			cho("san doi sang Tuyet Phu", 260, () -> timDang("LsTuyetPhu") != null);
			lam(() -> toi(A, tam.add(5, 0, 0)));
			doiCham(thay);
			lam(() -> {
				kiem("trong san, nac 1 la -0,06", gan(thay[0], -0.06, 1e-6), thay[0]);
				toi(A, tam.add(0, 0, Z_XA));
			});
			nghi(15);
			lam(() -> {
				kiem("roi san thi het cham", cham(a()) == null, String.valueOf(cham(a())));
				toi(A, tam.add(5, 0, 0));
			});
			doiCham(thay);
			lam(() -> {
				p[0] = a();
				p[0].setLastDeathLocation(Optional.empty());
				choGuc = A; // mod hồi sức có thể cho gục trước, đừng cứu
			});
			// Lệnh kill chỉ ngắt kết nối người giả của Carpet. Đòn ngoài thế giới mới giết thật, xuyên cả lớp gục; chết xong Carpet cho họ thoát.
			cho("nguoi gia chet han", 100, () -> {
				if (b.nguoi(A) != p[0] || !p[0].isAlive()) return true;
				if (nhip % 10 == 0) {
					p[0].damageCooldownTime = 0;
					b.lenh("damage " + A + " 100000 minecraft:out_of_world");
				}
				return false;
			});
			lam(() -> choGuc = "");
			nghi(15);
			lam(() -> {
				kiem("chet that, game co ghi cho chet", p[0].getLastDeathLocation().isPresent(), p[0].getLastDeathLocation());
				kiem("chet thi het cham", cham(p[0]) == null, "truoc " + thay[0] + ", sau " + cham(p[0]));
				if (b.nguoi(A) != null) b.lenh("player " + A + " kill");
			});
			cho("nguoi gia chet roi thi thoat", 60, () -> b.nguoi(A) == null);
			vao(A);
			lam(() -> toi(A, tam.add(5, 0, 0)));
			nghi(3);
			// đã chết trong trận thì trận che người ấy một lúc khi quay lại, tuyết chưa bám được
			cho("het luc che sau hoi sinh", CauHinh.liDon.che() + 60, () -> !t.suc.dangChe(a()));
			doiCham(thay);
			lam(() -> {
				p[0] = a();
				b.lenh("player " + A + " kill");
			});
			cho("nguoi gia thoat", 60, () -> b.nguoi(A) == null);
			nghi(15);
			lam(() -> kiem("thoat thi het cham", cham(p[0]) == null, "truoc " + thay[0] + ", sau " + cham(p[0])));
			vao(A);
			lam(() -> kiem("vao lai khong mang theo do cham", cham(a()) == null, String.valueOf(cham(a()))));
			tan();
		}

		// ---------- 24: Xác Lính ----------
		private void xacLinh() {
			manh("nether_tu_te_lo_thieng", 1, "Dâng Lính");
			manh("nui_bang_lang_chua", 2, "Đá Hồn Sói");
			lam(() -> boQua("nhanh boss tu roi manh moi 40 giay, khong boss nao dung luat nay ma thieu chieu goi linh"));
		}

		private void manh(String ma, int gd, String ten) {
			int[] so = {0, 0, 0};
			Vec3[] c = {null};
			goi(ma, new Vec3(-7, 0, 0));
			if (gd > 1) sangGd(gd);
			lam(() -> {
				toi(A, tam.add(-7, 0, 0));
				t.raChieu(chieu(ten));
			});
			cho(ma + " goi linh ra", 160, () -> !t.linh.isEmpty());
			nghi(12);
			lam(() -> so[0] = t.linh.size());
			cho(ma + ": ha het linh", 200, () -> {
				if (t.linh.isEmpty()) return true;
				if (nhip % 12 == 0) {
					Tran.Linh l = t.linh.values().iterator().next();
					Vec3 o = l.m.position();
					toi(A, o.add(tam.subtract(o).horizontal().normalize().scale(-3))); // đứng cách ra, kẻo mảnh vừa rơi đã bị nhặt
					l.m.setHealth(1.5f);
					a().attack(l.m);
				}
				return false;
			});
			nghi(LsXacLinh.NHIP_LINH + 1);
			lam(() -> {
				List<?> x = ds(dang("LsXacLinh"), "ds");
				so[1] = x.size();
				so[2] = tui();
				kiem(ma + ": moi con nga roi mot manh", so[1] + so[2] == so[0] && so[0] > 0, so[0] + " con, " + so[1] + " manh duoi dat, " + so[2] + " manh da nhat vi roi sat nguoi");
				if (x.isEmpty()) {
					kiem(ma + ": con manh duoi dat de thu buoc qua", false, so[2] + " manh da vao tui truoc khi buoc toi");
					bo = true;
					return;
				}
				c[0] = (Vec3) doc(x.getFirst(), "c");
				kiem(ma + ": manh nam cho voi toi duoc", CpCanDu.choTot(t, c[0], tam.y), "cach tam " + f(c[0].distanceTo(tam)) + ", lech cao " + f(c[0].y - tam.y));
				toi(A, c[0]);
			});
			nghi(4);
			lam(() -> {
				int con = ds(dang("LsXacLinh"), "ds").size(), giu = tui();
				kiem(ma + ": buoc qua thi nhat", giu > so[2] && con + giu == so[1] + so[2], "con " + con + " manh duoi dat, dang giu " + giu + ", truoc do giu " + so[2]);
			});
			tan();
		}

		private int tui() {
			return ((LsXacLinh.Tui) doc(dang("LsXacLinh"), "tui")).con(a().getUUID());
		}

		// ---------- 25: đếm vật của luật sân ----------
		private void demLuatSan() {
			for (boolean doc : new boolean[] {false, true}) for (String ma : new String[] {"cay_hoi", "cot_sup", "den_giu_sang", "goc_khuat", "hai_tang", "lang_troi", "nuoc_dang", "o_co", "troi_dem"}) {
				String boss = bossCua(ma);
				if (boss == null) {
					lam(() -> kiem("co boss lay " + ma + " lam luat dau", false, ma));
					continue;
				}
				lam(() -> tam = Vec3.atBottomCenterOf(doc ? GIUA.offset(0, 0, Z_DOC) : GIUA));
				goiNgay(boss, new Vec3(0, 0, 3));
				lam(() -> giuO = tam);
				nghi(118); // lượt dựng bù ở tick 100
				lam(() -> demVat(ma, boss, doc));
				tan();
			}
		}

		/** Boss đầu tiên có luật này đứng đầu danh sách, chuộng con đi bộ. */
		private static @Nullable String bossCua(String luat) {
			String khac = null;
			for (Map.Entry<String, JsonObject> e : Kho2.tatCa("boss").entrySet()) {
				List<JsonObject> ds = Json2.ds(e.getValue(), "luat_san");
				if (ds.isEmpty() || !luat.equals(Json2.chu(ds.getFirst(), "ma", ""))) continue;
				if ("BO".equals(Json2.chu(e.getValue(), "kieu", ""))) return e.getKey();
				if (khac == null) khac = e.getKey();
			}
			return khac;
		}

		private void demVat(String ma, String boss, boolean doc) {
			JsonObject muc = Json2.ds(Kho2.mot("boss", boss), "luat_san").getFirst();
			ThamSo p = new ThamSo(Kho2.mot("luatsan", ma), muc.has("so") ? muc.getAsJsonObject("so") : new JsonObject(), 0);
			Object x = dang(Json2.chu(Kho2.mot("luatsan", ma), "lop", "").replace("dqboss.", ""));
			String ten, them = "";
			// hut: được ít hơn số chờ bấy nhiêu; dung: điều kiện riêng của luật ngoài số đếm
			int co, can, be = 0, canBe = 0, hut = 0;
			boolean dung = true;
			switch (ma) {
				case "cay_hoi", "den_giu_sang" -> {
					ten = "cay, den";
					co = ds(x, "ds").size();
					can = p.nguyen("so");
				}
				// Số cột chờ đợi là trần theo bề ngang thân, không phải số khai. Góc từng cột bốc ngẫu nhiên nên lượt chừa lối có thể hụt thêm một cột.
				case "cot_sup" -> {
					double rong = LsCotSup.rongDi(t);
					List<BlockPos> chan = ds(x, "ds").stream().map(k -> (BlockPos) doc(k, "day")).toList();
					int khe = kheHep(chan), loi = LsCotSup.loiDi(rong);
					ten = "cot";
					co = chan.size();
					can = LsCotSup.soCot(rong, p.nguyen("so"));
					hut = 1;
					dung = khe >= loi;
					them = ", khai " + p.nguyen("so") + ", tran " + can + ", khe hep nhat " + khe + " o (than rong " + f(rong) + " can " + loi + ")";
				}
				// Đếm khối đã đứng thật, mỗi tường RONG x CAO khối. Chỉ được ít hơn số khai khi boTri không xếp nổi vì phải chừa lối.
				case "goc_khuat" -> {
					double rong = LsCotSup.rongDi(t), xa = Math.min(LsGocKhuat.XA, t.banKinh() - 4);
					Object da = doc(x, "da");
					int khoi = (int) KhoiTam.cacO(t.id).stream().filter(o -> w.getBlockState(o) == da).count(), motTuong = LsGocKhuat.RONG * LsGocKhuat.CAO;
					long hat = t.id.getMostSignificantBits() ^ t.id.getLeastSignificantBits();
					int khai = p.nguyen("so");
					ten = "tuong";
					co = khoi / motTuong;
					can = LsGocKhuat.boTri(hat, khai, xa, rong).size();
					int boQuaThan = LsGocKhuat.boTri(hat, khai, xa).size(); // cùng hạt giống, không tính bề ngang thân
					dung = khoi % motTuong == 0 && co > 0 && (can == khai || boQuaThan == khai); // boTri tự hỏng thì hai số cùng hụt, không được tính là chừa lối
					them = ", khai " + khai + ", " + khoi + " khoi tuong, bo qua be ngang than thi xep duoc " + boQuaThan;
					if (can < khai) ghi(boss + ": boTri chi xep duoc " + can + "/" + khai + " tuong" + (boQuaThan == khai ? " vi phai chua loi cho than rong " + f(rong) : ", khong phai vi be ngang than"));
				}
				case "hai_tang" -> {
					ten = "mang san cao";
					can = LsHaiTang.SAN;
					co = can - ds(x, "cho").size();
					be = ds(x, "be").size();
					canBe = p.nguyen("be");
				}
				case "lang_troi" -> {
					ten = "phien troi";
					can = p.nguyen("so");
					co = (int) ds(x, "ds").stream().filter(e -> VatCham.con(t, (Entity) e)).count();
				}
				case "nuoc_dang" -> {
					ten = "go da";
					can = LsNuocDang.GO;
					co = ds(x, "cacGo").size();
				}
				case "o_co" -> {
					ten = "o sang";
					can = LsOCo.SO_O;
					co = ds(x, "ds").size();
				}
				default -> {
					ten = "den dem";
					can = LsTroiDem.SO_DEN;
					co = ds(x, "den").size();
				}
			}
			String so = ten + " " + co + "/" + can + (canBe > 0 ? ", be " + be + "/" + canBe : "") + them + ", " + soKhoiTam() + " khoi tam";
			Object du = timDang("CpDuTuong");
			if (du != null) ghi(boss + (doc ? " san doc" : " san phang") + ": cot Moi Vao Tuong tu dung " + ds(du, "cot").size());
			if (doc) kiem(ma + " (" + boss + ") san doc: luat chay khong loi", DlTran.dem(t)[1] == 1, so);
			else kiem(ma + " (" + boss + ") san phang: du so", co <= can && co >= can - hut && dung && be == canBe, so);
		}

		// ---------- 26: Gió Thổi ----------
		private Vec3 gio() {
			double g = (Double) doc(dang("LsGioThoi"), "goc");
			return new Vec3(Math.cos(g), 0, Math.sin(g));
		}

		/** Đợi tới lúc gió còn thổi đủ can tick, để một lượt đo không vắt qua lúc gió lặng. */
		private void doiGio(int can) {
			cho("gio con thoi du " + can + " tick", 500, () -> {
				Object x = dang("LsGioThoi");
				return conGio(so(x, "dem"), so(x, "nhip"), can);
			});
		}

		private void doGio(String ten, String lenh, double[] ra) {
			doHaiLuot(ten, lan -> motGio(ten, lenh, ra));
		}

		/** Đo quãng bị đẩy theo chiều gió trong 35 tick khi đi vuông góc với gió; lenh rỗng là đứng yên. */
		private void motGio(String ten, String lenh, double[] ra) {
			Vec3[] tu = {null};
			doiGio(45);
			lam(() -> {
				Vec3 g = gio(), ngang = new Vec3(-g.z, 0, g.x);
				b.lenh("player " + A + " stop");
				toi(A, tam.add(g.scale(-9)).add(ngang.scale(-4)));
				nhin(a(), a().getEyePosition().add(ngang.scale(5)));
			});
			nghi(3);
			lam(() -> {
				tu[0] = a().position();
				if (lenh.isEmpty()) return;
				b.lenh("player " + A + " move forward");
				if (lenh.equals("sprint")) b.lenh("player " + A + " sprint");
			});
			nghi(35);
			lam(() -> {
				Vec3 d = a().position().subtract(tu[0]);
				ra[0] = theo(d, gio());
				ghi(ten + ": gio day " + f(ra[0]) + " khoi, tu di " + f(theo(d, new Vec3(-gio().z, 0, gio().x))) + " khoi trong 35 tick");
				b.lenh("player " + A + " stop");
			});
		}

		private void gioThoi() {
			Vec3[] tu = {null};
			double[] yen = {0}, di = {0}, chay = {0}, hat = {0};
			int[] han = {0, 0};
			String[] pha = {""};
			goiNgay("phe_tich_muc_tu", new Vec3(7, 0, 0));
			lam(() -> giuO = tam);
			nghi(8);
			lam(() -> tu[0] = a().position());
			nghi(30);
			lam(() -> {
				double d = a().position().distanceTo(tu[0]);
				int dem = so(dang("LsGioThoi"), "dem");
				kiem("chua toi luc thoi thi khong bi day", d < 0.05 && dem < LsGioThoi.BAO + LsGioThoi.NGHI_SAU, "xe dich " + f(d) + ", gio o tick " + dem);
			});
			cho("gio thoi", 120, () -> doc(dang("LsGioThoi"), "truoc") == LsGioThoi.Pha.THOI);
			doGio("dung yen", "", yen);
			doGio("di bo", "move", di);
			doGio("chay", "sprint", chay);
			lam(() -> {
				kiem("dung yen bi gio day", yen[0] > 0.3, f(yen[0]) + " khoi trong 35 tick");
				ghi("nguoi gia khong bao van toc nhu may that, so do luc di va chay chi de tham khao; giu phim nhay va mang tre phai thu tay");
			});
			doiGio(90); // từ đây tới hết phép đo sau cú hất phải nằm gọn trong một cơn gió
			lam(() -> {
				batDo();
				toi(A, tam.add(3, 0, 0));
			});
			nghi(4);
			cho("boss doi giai doan giua con gio", 60, () -> {
				if (t.gd > 1) return true;
				if (t.batTu == 0 && nhip % 12 == 0) {
					tu[0] = a().position();
					han[1] = so(dang("LsGioThoi"), "dem");
					nhatSangGd();
				}
				return false;
			});
			nghi(10);
			lam(() -> {
				hat[0] = a().position().subtract(tu[0]).horizontalDistance();
				Object x = dang("LsGioThoi");
				han[0] = ((Map<?, ?>) doc(x, "nhuong")).get(a().getUUID()) instanceof Integer i ? i : 0;
				if (soDon.la > 0) ghi("co " + soDon.la + " lan thu ngoai tran xen vao cu hat, quang vang duoi day khong tin duoc");
				kiem("cu hat luc doi giai doan van vang nguoi ra", hat[0] > 2, "vang " + f(hat[0]) + " khoi sau 11 tick");
				kiem("gio nhuong cu hat nua giay", han[0] >= han[1] + LsGioThoi.NHUONG, "hat o tick " + han[1] + ", nhuong toi tick " + han[0] + ", dang o tick " + so(x, "dem") + ", pha " + doc(x, "truoc"));
			});
			cho("het luc nhuong va cham dat", 60, () -> so(dang("LsGioThoi"), "dem") >= han[0] && a().onGround());
			nghi(8);
			doHaiLuot("sau cu hat", lan -> {
				if (lan == 2) { // boss chỉ đổi giai đoạn một lần: lượt đo lại đợi cơn gió đủ dài, không hất nữa
					doiGio(45);
					lam(() -> toi(A, tam.add(3, 0, 0)));
					nghi(4);
				}
				lam(() -> tu[0] = a().position());
				nghi(30);
				lam(() -> {
					hat[0] = theo(a().position().subtract(tu[0]), gio());
					pha[0] = String.valueOf(doc(dang("LsGioThoi"), "truoc"));
				});
			});
			lam(() -> kiem("sau cu hat gio day lai", hat[0] > 0.2 && pha[0].equals("THOI"), f(hat[0]) + " khoi trong 30 tick, pha " + pha[0]));
			tan();
		}

		// ---------- 27: Vây Đàn ----------
		private @Nullable Object vong() {
			return t.dang == null ? null : doc(t.dang, "trong");
		}

		/**
		 * Ép một lượt Vây Đàn; vaoVong: A đứng trong vòng. guc: B gục lúc đang báo. mau[0] nhận máu A mất vì chính boss của trận, mau[1] nhận khoảng
		 * cách ngang từ A tới tâm vòng ở tick cuối trước khi nổ; cot[0] là 1 khi có cột đá, cot[1] là 1 khi cột đã có từ lúc báo.
		 */
		private void motLuot(boolean vaoVong, boolean guc, double[] mau, int[] cot) {
			String ten = "Vay Dan, A " + (vaoVong ? "trong" : "ngoai") + " vong" + (guc ? ", B guc" : "");
			double[] tong = {0};
			doHaiLuot(ten, lan -> {
				if (guc && lan == 2) {
					lam(() -> {
						choGuc = "";
						Guc.ep(b.nguoi(B), false);
					});
					cho("tran lai thay hai nguoi", CauHinh.liDon.che() + 60, () -> t.gan.size() == 2);
				}
				lam(() -> {
					soDon.xoa();
					tong[0] = 0;
					mau[1] = -1;
					cot[0] = cot[1] = 0;
					t.raChieu(chieu("Vây Đàn"));
				});
				cho("vong chiu chung hien", 20, () -> vong() != null && t.tDang >= 2);
				lam(() -> {
					Vec3 c = (Vec3) doc(vong(), "c");
					toi(A, vaoVong ? c : tam.subtract(c.subtract(tam)));
					if (!guc) return;
					cot[1] = (Boolean) doc(vong(), "coCot") ? 1 : 0;
					toi(B, tam.subtract(c.subtract(tam)));
					choGuc = B;
					if (Guc.ep(b.nguoi(B), true)) return;
					boQua("khong lam nguoi gia thu hai guc duoc, can may co mod hoi suc hoac hai nguoi that");
					bo = true;
				});
				cho("vong no", 260, () -> {
					Object v = vong();
					if (v != null) {
						if ((Boolean) doc(v, "coCot")) cot[0] = 1;
						mau[1] = a().position().subtract((Vec3) doc(v, "c")).horizontalDistance();
					}
					tong[0] += matMau(a());
					return t.dang == null;
				});
				trong(5, () -> tong[0] += matMau(a()));
				lam(() -> {
					mau[0] = soDon.boss;
					double ho = tong[0] - soDon.boss - soDon.khac;
					ghi(ten + ": mat " + f(soDon.boss) + " mau vi boss, " + f(soDon.khac) + " vi thu khac, " + f(ho) + " khong ro nguon; A cach tam vong " + f(mau[1]) + " luc no");
					if (Math.abs(ho) > 0.5) soDon.la++;
				});
				nghi(20);
			});
		}

		/** A phải còn đứng trong vòng lúc nổ thì tỷ lệ mới có nghĩa. */
		private void kiemNuaDon(String y, double tron, double[] trong, String thay) {
			if (trong[1] > VONG) kiem(y, false, "A bi day khoi vong: cach tam " + f(trong[1]) + ", vong nhan toi " + VONG + "; " + thay);
			else kiem(y, tron > 1 && gan(trong[0] / tron, 0.5, 0.12), thay);
		}

		private void vayDan() {
			double[] tron = {0, 0}, nua = {0, 0}, tron2 = {0, 0}, haiNguoi = {0, 0};
			int[] cot1 = {0, 0}, cot2 = {0, 0}, bo1 = {0, 0}, bo2 = {0, 0};
			goi("nui_bang_lang_chua", new Vec3(4, 0, 0));
			motLuot(false, false, tron, bo1);
			motLuot(true, false, nua, cot1);
			lam(() -> {
				kiem("mot minh thi co cot da dung cung", cot1[0] == 1, "cot " + cot1[0]);
				kiemNuaDon("mot minh trong vong an nua don", tron[0], nua, "ngoai vong mat " + f(tron[0]) + ", trong vong mat " + f(nua[0]));
			});
			lam(() -> donDong.add(() -> { // dòng này hỏng giữa chừng thì B cũng không ở lại làm mồi cho các dòng đo sau
				if (b.nguoi(B) != null) b.lenh("player " + B + " kill");
			}));
			vao(B);
			cho("tran thay hai nguoi", 60, () -> t.gan.size() == 2);
			motLuot(false, false, tron2, bo2); // mốc trọn đòn khi có hai người: không còn hệ số đánh một mình
			motLuot(true, true, haiNguoi, cot2);
			lam(() -> {
				kiem("hai nguoi thi chua co cot, mot nguoi guc thi cot moc len", cot2[1] == 0 && cot2[0] == 1, "luc bao " + cot2[1] + ", sau khi guc " + cot2[0] + ", con " + t.gan.size() + " nguoi dung");
				kiem("tron don khi co hai nguoi bang 1,25 lan luc mot minh", tron[0] > 1 && gan(tron2[0] / tron[0], 1.25, 0.03), "mot minh " + f(tron[0]) + ", hai nguoi " + f(tron2[0]));
				kiemNuaDon("nguoi con lai trong vong an nua don", tron2[0], haiNguoi, "mat " + f(haiNguoi[0]) + " so voi tron don " + f(tron2[0]));
			});
			lam(() -> {
				choGuc = "";
				Guc.ep(b.nguoi(B), false);
				b.lenh("player " + B + " kill");
			});
			tan();
		}
	}
}
