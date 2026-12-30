package dq2quai;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import dq2nen.BaiThu2;
import dq2nen.Bat;
import dq2nen.Goi2;
import dq2nen.He;
import dq2nen.Khoi2;
import dq2nen.Kho2;
import dq2nen.Mon2;
import dq2nen.NguyenLieu;
import dq2nen.Nhip2;
import dq2nen.Noi;
import dq2nen.SoTG;
import dq2nen.loi.Json2;
import dqchung.CongTac;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.LenhChoi;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityProcessor;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Bài tự kiểm quái 2.0, phần 3 (dòng 22 tới 31 của bảng 2A), chỉ có trên máy thử: /dq20-thu-quai-3. Mỗi nết được thử riêng: con quái bị bỏ trí khôn của
 * thân, đứng tại chỗ và chỉ giữ nết đang thử, nên máu mất là do đúng nết ấy. Người giả không nằm trong danh sách người của server nên không để lại hồ sơ.
 */
final class Thu2C implements Goi2 {
	/** Lúc tick đang chạy bắt đầu. */
	private static long dauTick;

	@Override
	public void dangKy() {
		if (BaiThu2.MAY_THU) ServerTickEvents.START_SERVER_TICK.register(s -> dauTick = System.nanoTime());
		BaiThu2.dang("quai-3", b -> new Bo(b).soan());
	}

	// ---------- Phần thuần ----------
	static double trungVi(List<Double> ds) {
		if (ds.isEmpty()) return 0;
		List<Double> x = ds.stream().sorted().toList();
		return x.get(x.size() / 2);
	}

	/** Khoảng số lần trúng chấp nhận được khi thử n lần với tỉ lệ p: trung bình cộng trừ 3,5 độ lệch chuẩn. */
	static double[] khoang(int n, double p) {
		double tb = n * p, lech = 3.5 * Math.sqrt(n * p * (1 - p));
		return new double[] {Math.max(0, tb - lech), tb + lech};
	}

	/** Quãng đã đi dọc theo hướng (hx, hz) và quãng lệch ngang khỏi đường thẳng ấy. */
	static double[] docNgang(double dx, double dz, double hx, double hz) {
		return new double[] {dx * hx + dz * hz, Math.abs(dx * hz - dz * hx)};
	}

	private static String f(double v) {
		return String.format(Locale.ROOT, "%.2f", v);
	}

	private static String f(Vec3 v) {
		return f(v.x) + " " + f(v.y) + " " + f(v.z);
	}

	// ---------- Người giả ----------
	/** Đứng yên một chỗ, ăn đòn thật (giữ cả nửa giây miễn đòn), không bao giờ chết, nhớ mọi dòng chữ nhận được. */
	private static final class Nguoi extends FakePlayer {
		private static final double MAU = 200;

		/** Một lần mất máu: tick và số máu mất thật. */
		record Don(int luc, double mat) {}

		final List<Don> don = new ArrayList<>();
		final List<String> tin = new ArrayList<>();

		Nguoi(ServerLevel w, String ten) {
			super(w, new GameProfile(UUID.randomUUID(), ten));
			getAttribute(Attributes.MAX_HEALTH).setBaseValue(MAU);
			setHealth(getMaxHealth());
		}

		@Override
		public void sendSystemMessage(Component m, boolean tren) {
			tin.add(m.getString());
		}

		@Override
		public boolean isInvulnerableTo(ServerLevel w, DamageSource s) {
			return false;
		}

		@Override
		public boolean hurtServer(ServerLevel w, DamageSource s, float st) {
			float truoc = getHealth();
			boolean trung = super.hurtServer(w, s, st);
			double mat = truoc - getHealth();
			if (mat > 0.01) don.add(new Don(Nhip2.tick(), mat));
			if (Guc.dangGuc(this)) Guc.ep(this, false);
			setHealth(getMaxHealth());
			return trung;
		}

		@Override
		public void die(DamageSource s) {
			// máu được trả đầy ngay trong hurtServer
		}

		/** Người giả không tự tick, nên khoảng miễn đòn phải đếm hộ. */
		void nhip() {
			if (damageCooldownTime > 0) damageCooldownTime--;
		}

		void quen() {
			don.clear();
			tin.clear();
			removeAllEffects();
			setHealth(getMaxHealth());
			damageCooldownTime = 0;
		}

		/** MCEndgame lấy sức đánh từ chỉ số của người, không từ con số truyền vào. */
		void sucDanh(double st) {
			getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(st);
			attackStrengthTicker = 1000;
		}

		boolean thay(String chu) {
			return tin.stream().anyMatch(t -> t.contains(chu));
		}

		double tong() {
			return don.stream().mapToDouble(Don::mat).sum();
		}

		String dsDon() {
			return don.isEmpty() ? "khong mat mau" : String.join(", ", don.stream().map(d -> f(d.mat) + " o tick " + d.luc).toList());
		}
	}

	/** Vùng khối của sân thử: nhớ khối cũ lúc bắt đầu, xong thì trả lại đúng như thế. */
	private static final class Vung3 {
		final ServerLevel w;
		private final BlockPos a, b;
		private final Map<BlockPos, BlockState> cu = new HashMap<>();
		private final List<int[]> ep = new ArrayList<>();

		Vung3(ServerLevel w, BlockPos a, BlockPos b) {
			this.w = w;
			this.a = a;
			this.b = b;
		}

		/** Các chunk phủ vùng này. */
		List<int[]> chunk() {
			List<int[]> ra = new ArrayList<>();
			for (int x = a.getX() >> 4; x <= b.getX() >> 4; x++) for (int z = a.getZ() >> 4; z <= b.getZ() >> 4; z++) ra.add(new int[] {x, z});
			return ra;
		}

		void giu(int[] c) {
			if (w.setChunkForced(c[0], c[1], true)) ep.add(c);
		}

		void tha() {
			for (int[] c : ep) w.setChunkForced(c[0], c[1], false);
			ep.clear();
		}

		boolean daNap() {
			for (int[] c : chunk()) if (!w.isPositionEntityTicking(new BlockPos(c[0] << 4, a.getY(), c[1] << 4))) return false;
			return true;
		}

		void nho() {
			for (BlockPos o : BlockPos.betweenClosed(a, b)) if (!w.getBlockState(o).isAir()) cu.put(o.immutable(), w.getBlockState(o));
		}

		static void dat(ServerLevel w, BlockPos o, BlockState k) {
			if (!w.getBlockState(o).equals(k)) w.setBlock(o.immutable(), k, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
		}

		/** Mặt sàn đá ở tầng y, mọi ô khác để trống. */
		void trai(int y) {
			for (BlockPos o : BlockPos.betweenClosed(a, b)) dat(w, o, (o.getY() == y ? Blocks.STONE : Blocks.AIR).defaultBlockState());
		}

		void tra() {
			for (BlockPos o : BlockPos.betweenClosed(a, b)) dat(w, o, cu.getOrDefault(o, Blocks.AIR.defaultBlockState()));
		}

		void donThucThe() {
			w.getEntities((Entity) null, AABB.encapsulatingFullBlocks(a, b).inflate(12), e -> !(e instanceof Player)).forEach(Entity::discard);
		}
	}

	// ---------- Bài ----------
	/** Một lượt chạy. Các bước được soạn sẵn hết từ đầu; trạng thái giữa các bước nằm ở các trường dưới đây. */
	private static final class Bo {
		private static final int NUA = 20, CAO = 250;
		private static final long NGAY = 6000, DEM = 18000;
		private static final List<String> KHOA = List.of("nd", "nd.quai", "nd.vukhi", "so2");
		private static final String THE_THU = "thu.quai3", CAT = "q_sa_mac_nguoi_nam_cat";
		/** Đặt vào chamLuc thì khung không gây đòn chạm nữa. */
		private static final int TAT_CHAM = Integer.MAX_VALUE / 2;

		private final BaiThu2.Bai b;
		private final MinecraftServer s;
		private final ServerLevel w;
		private final BlockPos giua;
		private final Vec3 goc;
		private final Vung3 san;
		private final List<UUID> tungCo = new ArrayList<>();
		private Nguoi p;
		private Mob m;
		private boolean sanXong;
		/** Dòng vừa ném lỗi: các bước còn lại của nó được bỏ qua. */
		private int hong = -1;
		private int luc, ke;
		private Vec3 dau = Vec3.ZERO, huong = Vec3.ZERO;
		private double cao, xaKhung, toi, lech;
		private boolean danh;

		Bo(BaiThu2.Bai b) {
			this.b = b;
			s = b.s;
			w = s.overworld();
			giua = chonCho();
			goc = Vec3.atBottomCenterOf(giua);
			san = new Vung3(w, giua.offset(-NUA, -6, -NUA), giua.offset(NUA, 10, NUA));
		}

		/** Chỗ cao giữa trời ở quần xã có mưa (dòng 30 cần mưa); hỏi thẳng bộ sinh nên không phải nạp chunk. */
		private BlockPos chonCho() {
			for (int i = 0; i < 24; i++) {
				BlockPos o = new BlockPos(1608 + i * 256, CAO, 2408);
				if (!w.getWorldBorder().isWithinBounds(o)) break;
				Biome x = w.getUncachedBiome(o.getX(), CAO, o.getZ()).value();
				if (x.hasPrecipitation() && x.getBaseTemperature() >= 0.6f) return o;
			}
			return new BlockPos(1608, CAO, 2408);
		}

		void soan() {
			Map<String, Boolean> cu = new LinkedHashMap<>();
			long gioCu = w.getDefaultClockTime();
			var tt = s.getWeatherData();
			int quang = tt.getClearWeatherTime(), mua = tt.getRainTime();
			boolean dangMua = tt.isRaining(), dangDong = tt.isThundering();
			Difficulty kho = w.getDifficulty();
			b.don(() -> {
				if (!sanXong) return;
				san.donThucThe();
				san.tra();
			});
			b.don(san::tha);
			b.don(() -> doiNguoi(null));
			b.don(this::xoaNo);
			b.don(() -> {
				s.setWeatherParameters(quang, mua, dangMua, dangDong);
				w.setRainLevel(dangMua ? 1 : 0);
			});
			b.don(() -> w.dimensionType().defaultClock().ifPresent(d -> s.clockManager().setTotalTicks(d, gioCu)));
			b.don(() -> s.setDifficulty(kho, true));
			b.don(() -> { // khoá con trước, khoá cha sau
				for (String k : List.copyOf(cu.keySet()).reversed()) CongTac.dat(k, cu.get(k));
			});
			for (String k : KHOA) { // cha tắt thì con đọc ra tắt, nên bật cha rồi mới nhớ trạng thái của con
				cu.put(k, Bat.co(k));
				CongTac.dat(k, true);
			}
			s.setDifficulty(Difficulty.NORMAL, true);
			troiQuang();
			gio(DEM);
			for (int[] c : san.chunk()) b.lam(() -> san.giu(c));
			b.doi("san thu nap xong", 600, san::daNap);
			b.lam(() -> {
				san.nho();
				sanXong = true;
				san.trai(giua.getY() - 1);
				doiNguoi("ThuQuai3A");
				b.kiem("2A-22 san thu va nguoi gia san sang", NetNhayCao.duocDanh(p) && w.getDifficulty() == Difficulty.NORMAL, giua.toShortString() + ", khoi cu " + san.cu.size());
			});
			for (String ma : List.of("q_long_dat_x_trau_ui", "q_san_chuong_x_dao_ham", "q_co_may_khoan_ngam", "q_bai_trieu_x_thoi_loi")) {
				donTho(ma, false);
				donTho(ma, true);
			}
			nhayCao("dung yen", 6, false, false);
			nhayCao("buoc ra", 6, true, false);
			nhayCao("tran cao 2 khoi", 9, false, true);
			for (String ma : List.of("q_nether_thu_san_tan_do", "q_san_chuong_vong_chuyen_than")) {
				rinhSau(ma, false);
				rinhSau(ma, true);
			}
			noKhiChet("dung sat", 1.5, false, false);
			noKhiChet("lui ra", 1.5, true, false);
			noKhiChet("nap sau tuong", 2.5, false, true);
			manhDem();
			for (String ma : List.of("q_bien_sau_hai_au_bao", "q_nether_lon_an_nam", "q_co_may_lo_hoi_nut")) {
				laoToi(ma, false);
				laoToi(ma, true);
			}
			quaVung(1);
			quaVung(2);
			khang();
			dotBien();
			nap200();
		}

		// ---------- Khung nhỏ ----------
		private void loi(int so, Throwable e) {
			hong = so;
			b.kiem("2A-" + so + " khong nem loi", false, e);
			Khoi2.LOG.error("[2.0] bai thu quai-3, dong {}", so, e);
		}

		/** Một bước của dòng so; lỗi chỉ bỏ phần còn lại của dòng ấy, các dòng sau vẫn chạy. */
		private void lam(int so, BaiThu2.Viec v) {
			b.lam(() -> {
				p.nhip();
				if (hong == so) return;
				try {
					v.chay();
				} catch (Exception | LinkageError e) {
					loi(so, e);
				}
			});
		}

		/** Chờ tới khi xong, nhưng quá han tick thì đi tiếp: bước kiểm ngay sau sẽ nói thiếu gì. */
		private void cho(int so, int han, BooleanSupplier xong) {
			int[] n = {0};
			b.doi("2A-" + so, han + 40, () -> {
				p.nhip();
				if (hong == so) return true;
				try {
					if (xong.getAsBoolean() || ++n[0] >= han) return true;
					if (n[0] % 200 == 0) Khoi2.LOG.info("[Thu] ghi chu {}: van dang chay, {}/{} tick", so, n[0], han); // bộ chạy coi im lâu là đã hết bài
					return false;
				} catch (RuntimeException | LinkageError e) {
					loi(so, e);
					return true;
				}
			});
		}

		private void cho(int so, int tick) {
			cho(so, tick, () -> false);
		}

		private void kiem(int so, String y, boolean dung, Object thay) {
			b.kiem("2A-" + so + " " + y, dung, thay);
		}

		private static void boQua(int so, String lyDo) {
			Khoi2.LOG.info("[Thu] BO QUA {}: {}", so, lyDo);
		}

		private void gio(long trongNgay) {
			long nay = w.getDefaultClockTime();
			w.dimensionType().defaultClock().ifPresent(d -> s.clockManager().setTotalTicks(d, nay - Math.floorMod(nay, 24000L) + trongNgay));
		}

		private void troiQuang() {
			s.setWeatherParameters(24000, 0, false, false);
			w.setRainLevel(0);
			w.setThunderLevel(0);
		}

		/** Thay người giả đang đứng trong sân (hồ sơ trắng); null là cho ra hẳn. */
		private void doiNguoi(@Nullable String ten) {
			if (p != null) w.players().remove(p);
			if (ten == null) return;
			p = new Nguoi(w, ten);
			tungCo.add(p.getUUID());
			p.snapTo(goc);
			w.players().add(p);
		}

		/** Người giả không có trong danh sách của server nên quà của họ thành nợ trong sổ: xoá đi. */
		private void xoaNo() {
			JsonObject so = SoTG.so("qua");
			for (UUID u : tungCo) if (so.remove(u.toString()) != null) SoTG.ghi("qua");
		}

		/** Dọn quái, đồ rơi, khối của lượt trước; người giả quên hết đòn và chữ. */
		private void moi() {
			san.donThucThe();
			san.trai(giua.getY() - 1);
			p.quen();
			m = null;
			luc = 0;
			cao = xaKhung = toi = lech = 0;
			danh = false;
		}

		private void khoi(int x, int y, int z, Block k) {
			w.setBlock(giua.offset(x, y, z), k.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
		}

		private void dung(double x, double z, float yaw) {
			p.snapTo(goc.x + x, goc.y, goc.z + z, yaw, 0);
			p.setYHeadRot(yaw);
		}

		private Mob quai(String ma, double x, double z) {
			Mob q = Noi.quai.goi(ma, w, goc.add(x, 0, z), null);
			if (q == null) throw new IllegalStateException("khong goi duoc " + ma);
			q.setPersistenceRequired();
			return q;
		}

		/** Con quái chỉ còn đúng một nết: bỏ trí khôn của thân, đòn chạm, chân đi. Cú bật, cú lao, cú trồi của nết không cần tốc độ đi nên vẫn đủ sức. */
		private Mob mot(String ma, double x, double z, String net) {
			Mob q = quai(ma, x, z);
			SoQuai.Song g = SoQuai.cua(q);
			g.net.removeIf(n -> !n.ma().equals(net));
			if (g.net.size() != 1) throw new IllegalStateException(ma + " khong mang net " + net);
			g.chamLuc = TAT_CHAM;
			boTri(q);
			chonChan(q);
			return q;
		}

		private static void boTri(Mob q) {
			q.removeFreeWill();
			try {
				if (SoQuai.CHON_MUC != null) ((GoalSelector) SoQuai.CHON_MUC.get(q)).removeAllGoals(n -> true);
			} catch (IllegalAccessException e) {
				throw new IllegalStateException(e);
			}
		}

		private static void chonChan(Mob q) {
			for (var a : List.of(Attributes.MOVEMENT_SPEED, Attributes.FLYING_SPEED)) if (q.getAttribute(a) != null) q.getAttribute(a).setBaseValue(0);
		}

		private static int[] nho(Mob q) {
			return SoQuai.cua(q).net.getFirst().con().nho;
		}

		/** Một nhát của người giả, trả số máu mất thật. */
		private double chem(Mob q, double st) {
			p.sucDanh(st);
			q.damageCooldownTime = 0;
			float truoc = q.getHealth();
			q.hurtServer(w, w.damageSources().playerAttack(p), (float) st);
			return truoc - q.getHealth();
		}

		private void ha(Mob q) {
			for (int i = 0; i < 20 && q.isAlive(); i++) chem(q, 2000);
			if (q.isAlive()) throw new IllegalStateException("khong ha duoc " + q);
		}

		private Vec3 vi(Mob q) {
			return q.position().subtract(goc);
		}

		// ---------- 22: độn thổ ----------
		/** Hang trong lòng đá: dài 17, rộng 5, cao 3. chan: có vách ngay sau lưng người nên chỗ trồi quen thuộc bị bịt. */
		private void donTho(String ma, boolean chan) {
			String ten = ma + (chan ? ", vach sau lung" : ", hang hep");
			lam(22, () -> {
				moi();
				for (int x = -11; x <= 11; x++) for (int z = -5; z <= 5; z++) for (int y = 0; y <= 5; y++) {
					boolean rong = Math.abs(x) <= 8 && Math.abs(z) <= 2 && y <= 2 && !(chan && x >= 4);
					if (!rong) khoi(x, y, z, Blocks.STONE);
				}
				dung(2, 0, 90);
				m = mot(ma, -4, 0, "don_tho");
				dau = m.position();
			});
			cho(22, 200, () -> {
				danh |= m.hasEffect(MobEffects.INVISIBILITY);
				return m.position().distanceTo(dau) > 1;
			});
			cho(22, 14);
			lam(22, () -> {
				Vec3 o = vi(m);
				AABB hop = m.getBoundingBox();
				kiem(22, ten + ": lan roi troi len", danh && m.position().distanceTo(dau) > 1, "lan " + danh + ", troi o " + f(o));
				kiem(22, ten + ": cho troi dung duoc, khong ket trong da", w.noCollision(m, hop.deflate(1.0e-3)) && !m.isInWall() && !w.noCollision(m, hop.move(0, -0.2, 0))
					&& Math.abs(o.x) < 8.5 && Math.abs(o.z) < 2.5 && o.y > -0.1 && o.y < 1.1, "rong " + f(hop.getXsize()) + " cao " + f(hop.getYsize()));
				kiem(22, ten + ": hien lai du, khong mat mau", !m.hasEffect(MobEffects.INVISIBILITY) && !m.isInvisible() && m.getHealth() >= m.getMaxHealth(), m.getHealth() + "/" + m.getMaxHealth());
				// thân nào khác lọt vào hang cũng xô con quái đi trước khi nó chui; riêng ravager thì gói redstone-golem thả golem đúng chỗ nó đứng
				List<String> la = w.getEntitiesOfClass(LivingEntity.class, new AABB(goc.add(-9, -0.5, -3), goc.add(9, 3, 3)), e -> e != m && !(e instanceof Player)).stream().map(e -> BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()) + " " + e.entityTags()).toList();
				boolean the = m.entityTags().contains(SoQuai.THE_KHONG_GOLEM);
				kiem(22, ten + ": khong than la nao chen vao hang", la.isEmpty() && (the || !(m instanceof Ravager)), "than la " + la + (m instanceof Ravager ? ", the chan golem " + the : ""));
			});
		}

		// ---------- 23: nhảy cao ----------
		private void nhayCao(String ten, double xa, boolean buoc, boolean tran) {
			double[] roi = {Double.NaN};
			lam(23, () -> {
				moi();
				if (tran) for (int x = -3; x <= 13; x++) for (int z = -4; z <= 4; z++) khoi(x, 2, z, Blocks.STONE);
				dung(xa, 0, 90);
				dau = p.position();
				m = mot("q_bau_troi_x_coc_nhay_may", 0, 0, "nhay_cao");
			});
			cho(23, 120, () -> {
				if (luc == 0 && p.thay("giậm xuống")) {
					luc = Nhip2.tick();
					if (buoc) dung(xa, 5, 90);
				}
				if (luc != 0) cao = Math.max(cao, vi(m).y);
				if (cao <= 0.3 || !m.onGround()) return false;
				roi[0] = Math.hypot(m.getX() - dau.x, m.getZ() - dau.z); // đúng tick chạm đất, là lúc nết xét trúng trượt; sau đó nó còn trượt đi
				return true;
			});
			cho(23, 4);
			lam(23, () -> {
				double r = SoQuai.cua(m).net.getFirst().con().p.so("ban_kinh");
				String so = "nhay cao " + f(cao) + ", luc cham dat cach tam vong " + f(roi[0]) + ", ban kinh " + f(r) + ", " + p.dsDon();
				if (!buoc && !tran) kiem(23, ten + ": trung mot don", luc != 0 && cao > 2 && p.don.size() == 1, so);
				else kiem(23, ten + ": khong mat mau", luc != 0 && cao > 0.3 && p.don.isEmpty() && (!tran || roi[0] > r), so);
				kiem(23, ten + ": quai khong tu dau", m.getHealth() >= m.getMaxHealth(), m.getHealth() + "/" + m.getMaxHealth());
				if (tran) Khoi2.LOG.info("[Thu] ghi chu 23: tran thap lam hut don vi con quai roi som, ngoai vong do; dung gan hon chung 7 khoi thi no van co the roi trong vong va trung");
			});
		}

		// ---------- 24: rình sau ----------
		private void rinhSau(String ma, boolean quay) {
			boolean[] thay = {false};
			lam(24, () -> {
				moi();
				dung(0, 0, -90);
				m = mot(ma, -2.4, 0, "rinh_sau");
				// vex chỉ tự tắt trọng lực từ cuối tick đầu, mà bài đã bỏ trí khôn nên không gì kéo nó lên lại: để vậy thì nó chìm xuyên sàn
				if (m instanceof Vex) m.setNoGravity(true);
			});
			cho(24, 80, () -> {
				if (luc == 0 && p.thay("ngay sau lưng")) luc = Nhip2.tick();
				if (quay && luc != 0 && Nhip2.tick() == luc + 6) dung(0, 0, 90);
				if (luc != 0 && Nhip2.tick() <= luc + NetRinhSau.KHUNG) { // giữ số của tick vồ
					cao = vi(m).y;
					thay[0] = m.hasLineOfSight(p);
				}
				return luc != 0 && Nhip2.tick() >= luc + NetRinhSau.KHUNG + 4;
			});
			lam(24, () -> {
				int them = nho(m)[1] - luc - NetRinhSau.KHUNG;
				String so = p.dsDon() + ", khung them " + them + " tick, luc vo o cao " + f(cao) + ", nhin thay nguoi " + thay[0];
				if (quay) kiem(24, ma + ": quay lai sau 6 tick thi vo hut va khung lau", luc != 0 && p.don.isEmpty() && them >= NetRinhSau.HUT - 2, so);
				else kiem(24, ma + ": khong quay lai thi an don sau lung", luc != 0 && p.don.size() == 1 && p.tong() >= SoQuai.loai(ma).danh() * 1.5, so + ", don thuong " + SoQuai.loai(ma).danh());
			});
		}

		// ---------- 25: nổ khi chết ----------
		private void noKhiChet(String ten, double xa, boolean lui, boolean tuong) {
			Map<BlockPos, BlockState> anh = new HashMap<>();
			double[] muon = {0};
			lam(25, () -> {
				moi();
				for (int i = -1; i <= 1; i++) for (int y = 0; y <= 2; y++) {
					khoi(-2, y, i, i == 0 ? Blocks.GLASS : Blocks.DIRT); // khối mềm quanh xác: có phá khối thì thấy ngay
					if (tuong) khoi(1, y, i, Blocks.DIRT);
				}
				dung(xa, 0, 90);
				m = mot("q_rung_dam_x_coc_bung_hoi", 0, 0, "no_khi_chet");
				for (BlockPos o : BlockPos.betweenClosed(giua.offset(-6, -1, -6), giua.offset(6, 5, 6))) anh.put(o.immutable(), w.getBlockState(o));
				var khai = SoQuai.cua(m).net.getFirst().con().p;
				muon[0] = khai.so("st") * (1 - 0.5 * p.position().distanceTo(m.position()) / khai.so("ban_kinh")); // đủ ở giữa, còn một nửa ở mép
				ha(m);
				luc = Nhip2.tick();
			});
			cho(25, 8);
			lam(25, () -> {
				danh = p.thay("sắp nổ");
				if (lui) dung(4.5, 0, 90);
			});
			cho(25, 34);
			lam(25, () -> {
				long doi = anh.entrySet().stream().filter(e -> !w.getBlockState(e.getKey()).equals(e.getValue())).count();
				String so = "bao truoc " + danh + ", chet o tick " + luc + ", " + p.dsDon();
				if (!lui && !tuong) kiem(25, ten + ": co bao va trung mot don", danh && p.don.size() == 1 && Math.abs(p.tong() - muon[0]) <= 0.05, so + ", theo cong thuc " + f(muon[0]));
				else kiem(25, ten + ": khong mat mau", danh && p.don.isEmpty(), so);
				kiem(25, ten + ": vu no khong pha khoi", doi == 0, doi + " khoi doi");
			});
		}

		// ---------- 26: mạnh ban đêm ----------
		private void manhDem() {
			double[][] so = new double[2][4]; // [đêm]: một lần chạm, đứng sát 100 tick, đòn tay của bộ xương, chỉ số đánh
			for (boolean dem : new boolean[] {false, true}) {
				double[] o = so[dem ? 1 : 0];
				String luot = dem ? "dem" : "ngay";
				lam(26, () -> {
					moi();
					gio(dem ? DEM : NGAY);
				});
				cho(26, 40, () -> w.isDarkOutside() == dem);
				lam(26, () -> {
					kiem(26, "troi dung la " + luot, w.isDarkOutside() == dem, w.getDefaultClockTime());
					dung(0, 0, 0);
					m = mot("q_san_chuong_meo_khe_nut", 0.3, 0, "manh_dem");
					m.setTarget(p); // loài trung lập: chỉ chạm đau với người đã gây với nó
				});
				cho(26, 12);
				lam(26, () -> SoQuai.cua(m).chamLuc = Nhip2.tick() - 100);
				cho(26, 14, () -> !p.don.isEmpty());
				lam(26, () -> SoQuai.cua(m).chamLuc = TAT_CHAM);
				cho(26, 16);
				lam(26, () -> {
					o[0] = p.tong();
					int cach = p.don.size() == 2 ? p.don.get(1).luc() - p.don.get(0).luc() : -1;
					if (dem) kiem(26, "meo, dem: nhat boi toi sau khoang nua giay", cach >= 10 && cach <= 14, p.dsDon());
					else kiem(26, "meo, ngay: mot lan cham mot lan mat mau", p.don.size() == 1, p.dsDon());
					p.quen();
					SoQuai.cua(m).chamLuc = Nhip2.tick() - 100;
				});
				cho(26, 100);
				lam(26, () -> {
					o[1] = p.tong();
					moi();
					m = mot("q_the_end_tu_nhan_tru_sang", 1.2, 0, "manh_dem");
				});
				cho(26, 12);
				lam(26, () -> {
					o[3] = m.getAttributeValue(Attributes.ATTACK_DAMAGE);
					m.doHurtTarget(w, p);
				});
				cho(26, 16);
				lam(26, () -> {
					o[2] = p.tong();
					kiem(26, "bo xuong, " + luot + ": don tay da gom phan dem, khong boi them", p.don.size() == 1, p.dsDon());
				});
			}
			lam(26, () -> {
				kiem(26, "meo: mot lan cham, dem manh hon ngay", so[1][0] > so[0][0] * 1.2, "ngay " + f(so[0][0]) + ", dem " + f(so[1][0]) + ", ti so " + f(so[1][0] / so[0][0]));
				kiem(26, "meo: dung sat 100 tick, dem mat nhieu mau hon ngay", so[1][1] > so[0][1] * 1.1, "ngay " + f(so[0][1]) + ", dem " + f(so[1][1]) + ", ti so " + f(so[1][1] / so[0][1]));
				kiem(26, "bo xuong: dem manh hon ngay", so[1][2] > so[0][2] * 1.2, "ngay " + f(so[0][2]) + ", dem " + f(so[1][2]) + ", ti so " + f(so[1][2] / so[0][2])
					+ ", chi so " + f(so[0][3]) + " va " + f(so[1][3]));
				boQua(26, "so luot co voi luot khong co MCEndgame phai chay hai may, luot nay MCEndgame " + (FabricLoader.getInstance().isModLoaded("mcendgame") ? "co" : "khong") + " mat");
			});
		}

		// ---------- 27: lao tới ----------
		private void laoToi(String ma, boolean ne) {
			Vec3[] choNghi = {null};
			double[] rieng = {0, 0}; // lệch vạch trong lúc lao, trôi khỏi chỗ dừng trong lúc nghỉ
			lam(27, () -> {
				moi();
				dung(3, 0, 90);
				m = mot(ma, -4, 0, "lao_toi");
				if (ma.equals("q_bien_sau_hai_au_bao")) m.setPos(m.position().add(0, 0.6, 0));
			});
			cho(27, 160, () -> {
				int nay = Nhip2.tick();
				if (luc == 0) {
					if (nho(m)[1] == 0) return false;
					luc = nay;
					dau = m.position();
					huong = new Vec3(p.getX() - dau.x, 0, p.getZ() - dau.z).normalize();
					return false;
				}
				if (ne && nay == luc + 4) dung(3, 5, 90);
				double[] di = docNgang(m.getX() - dau.x, m.getZ() - dau.z, huong.x, huong.z);
				if (nay <= luc + NetLaoToi.KHUNG - 2) xaKhung = Math.max(xaKhung, Math.hypot(di[0], di[1]));
				toi = Math.max(toi, di[0]);
				lech = Math.max(lech, di[1]);
				// hết lao là vận tốc ngang về 0; từ đó con quái phải đứng trơ tại chỗ
				if (choNghi[0] == null && nay > luc + NetLaoToi.KHUNG + 1 && m.getDeltaMovement().horizontalDistance() < 0.05) choNghi[0] = m.position();
				if (choNghi[0] == null) rieng[0] = lech;
				else rieng[1] = Math.max(rieng[1], m.position().distanceTo(choNghi[0]));
				return nho(m)[1] == 0;
			});
			lam(27, () -> {
				String so = "luc khung xe dich " + f(xaKhung) + ", lao " + f(toi) + ", lech vach luc lao " + f(rieng[0]) + ", ca luot " + f(lech) + ", luc nghi troi " + f(rieng[1]) + ", " + p.dsDon();
				kiem(27, ma + (ne ? ", ne ngang" : ", dung yen") + ": khung roi lao thang theo vach", luc != 0 && xaKhung < 0.8 && toi > 4 && lech < 1.2, so);
				kiem(27, ma + (ne ? ", ne ngang" : ", dung yen") + ": lao xong dung tro mot cho", choNghi[0] != null && rieng[1] < 0.5, so);
				kiem(27, ma + (ne ? ": ne ngang thi truot" : ": dung yen thi trung mot don"), ne ? p.don.isEmpty() : p.don.size() == 1, p.dsDon());
			});
			if (!ma.equals("q_co_may_lo_hoi_nut") || ne) return;
			lam(27, () -> {
				kiem(27, "creeper lao xong khong mang hieu ung nao", m.getActiveEffects().isEmpty(), m.getActiveEffects());
				((Creeper) m).ignite();
			});
			cho(27, 60, () -> m.isRemoved());
			cho(27, 3);
			lam(27, () -> {
				int may = w.getEntitiesOfClass(AreaEffectCloud.class, new AABB(giua).inflate(12)).size();
				kiem(27, "creeper no xong khong de lai dam may hieu ung", m.isRemoved() && may == 0, "da no " + m.isRemoved() + ", " + may + " dam may");
			});
		}

		// ---------- 28: quà vùng ----------
		/** Người mới tinh đã ghi tên mọi loài khác của Sa Mạc; hạ soCon con cùng một tick. */
		private void quaVung(int soCon) {
			lam(28, () -> {
				moi();
				doiNguoi("ThuQuai3B" + soCon);
				for (String ma : SoSan.canSan(Kho2.tatCa("quai"), "sa_mac")) if (!ma.equals(CAT)) HoSo.ghiSo(p, Mon2.khoa("quai." + ma), 1);
				dung(6, 0, 90);
				List<Mob> ds = new ArrayList<>();
				for (int i = 0; i < soCon; i++) ds.add(quai(CAT, i * 2, 0));
				ds.forEach(this::ha);
			});
			cho(28, 5);
			lam(28, () -> {
				String ten = SoQuai.loai(CAT).ten(), moc = SoSan.baoMoc(ten, SoSan.cacNac().getFirst().moc());
				long dong = p.tin.stream().filter(moc::equals).count();
				kiem(28, "ha " + soCon + " con: dung mot dong bao moc", dong == 1 && SoSan.daHa(p, CAT) == soCon, dong + " dong, so da ghi " + SoSan.daHa(p, CAT));
				SoSan.Nac nac = SoSan.cacNac().getFirst();
				int lan = 0, duoc = 0;
				if (SoTG.so("qua").get(p.getUUID().toString()) instanceof JsonArray no) for (JsonElement e : no) if (Json2.chu(e.getAsJsonObject(), "ma", "").equals(nac.qua())) {
					lan++;
					duoc += Json2.nguyen(e.getAsJsonObject(), "so", 0);
				}
				kiem(28, "ha " + soCon + " con: qua vung trao dung mot lan", lan == 1 && duoc == nac.so(), lan + " lan, " + duoc + " " + nac.qua());
				int trang = SoSan.cuaVung(Kho2.tatCa("quai"), "sa_mac").indexOf(CAT) / SoSan.MOI_TRANG;
				p.tin.clear();
				boolean mo = LenhChoi.chay(p, "so sosan");
				int dongDau = p.tin.size();
				// mỗi trang chỉ có nút sang trang kế, nút không có trên màn đang mở thì bị từ chối: lật lần lượt như người bấm (sổ nhận 5 lần bấm mỗi giây)
				for (int t = 0; t <= trang; t++) LenhChoi.chay(p, "dq bam so2.sosan v:sa_mac:" + t);
				String muon = ten + " (đã hạ " + soCon + ")";
				kiem(28, "/so sosan co ten loai", mo && dongDau > 0 && p.thay(muon), dongDau + " dong muc luc, tim \"" + muon + "\" o trang " + (trang + 1));
				LenhChoi.chay(p, "dq bam so2.sosan goc"); // để sổ quên trang người giả đang xem
				xoaNo();
			});
		}

		// ---------- 29: kháng ----------
		private void khang() {
			ItemStack[] mon = new ItemStack[2];
			He[] he = new He[2];
			List<Double> st = new ArrayList<>();
			int[] quen = {0, 0};
			lam(29, () -> {
				moi();
				doiNguoi("ThuQuai3C");
				String dich = SoQuai.loai(CAT).he().ma();
				for (JsonObject o : new TreeMap<>(Kho2.tatCa("vukhi")).values()) {
					He x = He.cua(Json2.chu(o, "he", ""));
					boolean cung = Set.of("bow", "crossbow").contains(Json2.chu(o, "nen", ""));
					int i = cung ? 1 : 0;
					if (mon[i] != null || x.ma().isEmpty() || x.nhan(dich) != (cung ? 1.25 : 1)) continue; // món chém không khắc không bị khắc, cung thì khắc loài này
					ItemStack t = Noi.mon.tao(Json2.chu(o, "ma", ""), 0, w.registryAccess());
					if (t.isEmpty()) continue;
					mon[i] = t;
					he[i] = x;
				}
				if (mon[0] == null || mon[1] == null) throw new IllegalStateException("khong tim duoc mon hop he");
				dung(3, 0, 90);
				m = quai(CAT, 0, 0);
				boTri(m);
				chonChan(m);
				SoQuai.cua(m).net.clear();
				m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
				if (m.getAttribute(Attributes.KNOCKBACK_RESISTANCE) != null) m.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
				p.setItemInHand(InteractionHand.MAIN_HAND, mon[0]);
				luc = ke = Nhip2.tick();
			});
			cho(29, 500, () -> {
				int nay = Nhip2.tick();
				if (nay < ke) return false;
				ke = nay + 12;
				m.setHealth(m.getMaxHealth());
				NetLaoToi.quay(m, new Vec3(1, 0, 0)); // luôn quay mặt về người đánh: món chém có dòng ăn thêm khi đánh sau lưng
				st.add(chem(m, 8));
				if (quen[0] == 0 && p.thay("đang quen đòn hệ " + he[0].ten())) quen[0] = nay - luc + 1;
				if (quen[1] == 0 && p.thay("đã chai với hệ " + he[0].ten())) quen[1] = nay - luc + 1;
				return false;
			});
			lam(29, () -> {
				Khang.So so = Khang.So.doc(SoSan.so("khang_va_thich_nghi"));
				double dauDon = trungVi(st.subList(0, 5)), cuoiDon = trungVi(st.subList(st.size() - 5, st.size()));
				kiem(29, "danh lien 25 giay: bao dang quen roi bao da chai", quen[0] > 0 && quen[1] > quen[0], "dang quen o tick " + quen[0] + ", da chai o tick " + quen[1] + ", " + st.size() + " nhat, he " + he[0].ten());
				kiem(29, "da chai thi don con dung phan khai", Math.abs(cuoiDon / dauDon - (1 - so.toiDa())) < 0.03, f(dauDon) + " con " + f(cuoiDon) + ", ti so " + f(cuoiDon / dauDon) + ", khai " + f(1 - so.toiDa()));
				// tên của cây cung bay ra rồi mới đổi sang món kia
				p.tin.clear();
				p.setItemInHand(InteractionHand.MAIN_HAND, mon[1]);
				Arrow ten = new Arrow(w, p, new ItemStack(Items.ARROW), mon[1]);
				ten.setPos(m.getX() + 2.5, m.getY() + 1, m.getZ());
				ten.setDeltaMovement(-1.5, 0, 0);
				m.setHealth(m.getMaxHealth());
				m.damageCooldownTime = 0;
				w.addFreshEntity(ten);
				p.setItemInHand(InteractionHand.MAIN_HAND, mon[0]);
			});
			cho(29, 20, () -> m.getHealth() < m.getMaxHealth());
			lam(29, () -> {
				kiem(29, "ten trung sau khi doi mon: he tinh theo cay cung da ban", m.getHealth() < m.getMaxHealth() && p.thay("Món hệ " + he[1].ten() + " khắc loài này"),
					"mat " + f(m.getMaxHealth() - m.getHealth()) + " mau, ban he " + he[1].ten() + ", dang cam he " + he[0].ten() + ", chu: " + p.tin);
				p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
			});
		}

		// ---------- 30: đột biến ----------
		private void dotBien() {
			int luot = 20, moiLuot = 20;
			int[] dem = {0, 0};
			Map<String, Integer> loai = new TreeMap<>();
			List<Mob> dang = new ArrayList<>();
			Mob[] giu = {null};
			String[] cu = {"", ""};
			lam(30, () -> {
				moi();
				doiNguoi("ThuQuai3D");
				gio(DEM); // khỏi cháy nắng trước khi mưa tới
				s.setWeatherParameters(0, 24000, true, false);
				w.setRainLevel(1);
				dung(15, 15, 0);
			});
			cho(30, 60, () -> w.isRaining() && w.isDarkOutside());
			lam(30, () -> {
				danh = w.precipitationAt(giua) != Biome.Precipitation.NONE;
				if (!danh) boQua(30, "cho dung san khong co mua: " + w.getBiome(giua).unwrapKey().orElse(null));
			});
			for (int i = 0; i < luot; i++) {
				lam(30, () -> {
					if (danh) for (int j = 0; j < moiLuot; j++) dang.add(quai(CAT, (j % 5 - 2) * 3, (j / 5 - 1.5) * 3));
				});
				cho(30, 3);
				lam(30, () -> {
					for (Mob x : dang) {
						dem[0]++;
						DotBien.Canh c = DotBien.canhCua(x.entityTags());
						if (c != null) {
							dem[1]++;
							loai.merge(c.tienTo, 1, Integer::sum);
						}
						if (c != null && giu[0] == null) giu[0] = x;
						else x.discard();
					}
					dang.clear();
				});
			}
			lam(30, () -> {
				if (!danh) return;
				double[] k = khoang(dem[0], DotBien.tiLe());
				kiem(30, "ti le dot bien duoi mua", dem[1] >= k[0] && dem[1] <= k[1], dem[1] + "/" + dem[0] + " con, khai " + DotBien.tiLe() + ", nhan tu " + f(k[0]) + " toi " + f(k[1]) + ", " + loai);
				if (giu[0] == null) throw new IllegalStateException("khong co con dot bien nao de thu luu, nap");
				cu[0] = giu[0].getCustomName().getString();
				for (String t : giu[0].entityTags()) if (t.startsWith(SoQuai.THE_NET)) cu[1] = t.substring(SoQuai.THE_NET.length());
				// lưu, gỡ rồi dựng lại từ bản lưu: cùng đường với gỡ và nạp vùng
				var ra = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, w.registryAccess());
				if (!giu[0].save(ra)) throw new IllegalStateException("khong luu duoc con quai");
				giu[0].discard();
				Entity e = EntityType.loadEntityRecursive(TagValueInput.create(ProblemReporter.DISCARDING, w.registryAccess(), ra.buildResult()), w, EntitySpawnReason.LOAD, EntityProcessor.NOP);
				if (!(e instanceof Mob x) || !w.addFreshEntity(x)) throw new IllegalStateException("khong nap lai duoc con quai");
				m = x;
			});
			cho(30, 4);
			lam(30, () -> {
				if (!danh) return;
				DotBien.Canh c = DotBien.canhCua(m.entityTags());
				kiem(30, "nap lai: ten va net them con nguyen", c != null && m.getCustomName() != null && m.getCustomName().getString().equals(cu[0]) && cu[0].startsWith(c.tienTo + " ") && !cu[1].isEmpty()
					&& SoQuai.coNet(m, cu[1]), "truoc \"" + cu[0] + "\" net " + cu[1] + ", sau \"" + (m.getCustomName() == null ? "" : m.getCustomName().getString()) + "\" co net " + SoQuai.coNet(m, cu[1]));
				long truoc = NguyenLieu.co(p, "dong_an");
				ha(m);
				kiem(30, "ha con dot bien thi duoc Dong An Cu", NguyenLieu.co(p, "dong_an") > truoc && p.thay("Quái đột biến để lại"), truoc + " thanh " + NguyenLieu.co(p, "dong_an"));
				boQua(30, "phan tat mo server that phai thu tay; o day chi luu, go va dung lai con quai tu ban luu");
			});
			lam(30, () -> {
				xoaNo();
				troiQuang();
				moi();
			});
		}

		// ---------- 31: nạp 200 con ở Hoả Ngục ----------
		/**
		 * Số mili giây từ đầu tick này tới giờ. Bài chạy sau mọi việc của Nhip2 nên gồm cả nhịp của nết; mảng thời gian của game thì chốt trước đó
		 * nên thiếu đúng phần cần đo.
		 */
		private static double ms() {
			return (System.nanoTime() - dauTick) / 1.0e6;
		}

		private static String gon(List<Double> ds) {
			return "tb " + f(ds.stream().mapToDouble(x -> x).average().orElse(0)) + " ms, cao nhat " + f(ds.stream().mapToDouble(x -> x).max().orElse(0)) + " ms";
		}

		private static List<Mob> conThu() {
			return SoQuai.SO.values().stream().map(x -> x.m).filter(x -> x.entityTags().contains(THE_THU)).toList();
		}

		/** Gỡ vùng cho cả 200 con xuống đĩa thật, rồi giữ lại vùng để chúng cùng lên một lượt, y như lúc có người bước vào. */
		private void nap200() {
			ServerLevel ne = s.getLevel(Level.NETHER);
			if (ne == null) {
				lam(31, () -> boQua(31, "may thu khong co Hoa Nguc"));
				return;
			}
			int nen = 200;
			Vung3 v = new Vung3(ne, new BlockPos(1600, nen - 1, 2400), new BlockPos(1631, nen + 4, 2431));
			boolean[] daNho = {false};
			int[] goi = {0};
			long[] epMs = {0};
			List<String> loai = new ArrayList<>();
			List<Double> truoc = new ArrayList<>(), nap = new ArrayList<>(), sau = new ArrayList<>();
			b.don(() -> {
				conThu().forEach(Entity::discard);
				if (daNho[0]) {
					v.donThucThe();
					v.tra();
				}
				v.tha();
			});
			for (int[] c : v.chunk()) lam(31, () -> v.giu(c));
			cho(31, 400, v::daNap);
			lam(31, () -> {
				moi();
				v.nho();
				daNho[0] = true;
				v.trai(nen - 1);
				for (int i = 0; i < 32; i++) for (int y = nen; y < nen + 3; y++) for (int[] o : new int[][] {{i, 0}, {i, 31}, {0, i}, {31, i}})
					Vung3.dat(ne, new BlockPos(1600 + o[0], y, 2400 + o[1]), Blocks.STONE.defaultBlockState());
				// thân bay và enderman tự đi mất khỏi sân
				Set<String> bo = Set.of("ghast", "blaze", "vex", "phantom", "enderman");
				Kho2.tatCa("quai").forEach((ma, o) -> {
					if (Json2.chu(o, "vung", "").equals("nether") && !bo.contains(Json2.chu(o, "than", "")) && SoQuai.loai(ma) != null && SoQuai.loai(ma).dich()) loai.add(ma);
				});
			});
			cho(31, 60, () -> {
				truoc.add(ms());
				return false;
			});
			for (int i = 0; i < 10; i++) {
				int hang = i;
				lam(31, () -> {
					for (int j = 0; j < 20; j++) {
						int so = hang * 20 + j;
						Mob x = Noi.quai.goi(loai.get(so % loai.size()), ne, new Vec3(1602.5 + so % 14 * 2, nen, 2402 + so / 14 * 1.9), null);
						if (x == null) continue;
						x.addTag(THE_THU);
						x.setPersistenceRequired();
						boTri(x);
						goi[0]++;
					}
				});
			}
			lam(31, v::tha);
			cho(31, 600, () -> conThu().isEmpty());
			lam(31, () -> {
				kiem(31, "go vung: so quai khong con dau cua con nao", conThu().isEmpty() && goi[0] >= 190, "da goi " + goi[0] + " con thuoc " + loai.size() + " loai, con " + conThu().size());
				long t = System.nanoTime();
				v.chunk().forEach(v::giu);
				epMs[0] = System.nanoTime() - t;
			});
			cho(31, 600, () -> {
				nap.add(ms());
				return conThu().size() >= goi[0];
			});
			lam(31, () -> {
				int co = conThu().size();
				kiem(31, "nap lai du so con, con nao cung vao so", goi[0] > 0 && co >= goi[0] * 0.95, co + "/" + goi[0] + " con sau " + nap.size() + " tick");
			});
			cho(31, 60, () -> {
				sau.add(ms());
				return false;
			});
			lam(31, () -> {
				kiem(31, "do duoc mili giay moi tick", trungVi(truoc) > 0 && trungVi(nap) > 0 && trungVi(sau) > 0, "truoc khi co quai: " + gon(truoc) + "; luc nap: " + gon(nap) + ", rieng viec mo chunk " + f(epMs[0] / 1.0e6)
					+ " ms; 3 giay sau khi nap: " + gon(sau) + "; loai " + loai.stream().map(x -> BuiltInRegistries.ENTITY_TYPE.getKey(SoQuai.loai(x).than()).getPath()).distinct().toList());
				conThu().forEach(Entity::discard);
			});
		}
	}
}
