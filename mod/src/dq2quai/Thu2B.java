package dq2quai;

import com.google.gson.JsonObject;
import dq2nen.BaiThu2;
import dq2nen.Bat;
import dq2nen.Goi2;
import dq2nen.Kho2;
import dq2nen.Khoi2;
import dq2nen.Nhip2;
import dq2nen.Noi;
import dq2nen.Vung;
import dq2nen.loi.Json2;
import dqchung.CongTac;
import dqquai.XepHang;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.commands.FillBiomeCommand;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.entity.animal.bee.Bee;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.PatrollingMonster;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.raid.Raid;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.Logger;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Property;
import org.jspecify.annotations.Nullable;

/** Tự kiểm quái 2.0 phần 2, chỉ có trên máy thử: /dq20 thu quai-2. Các dòng 12 tới 21 của bảng 2A trong can-thu-trong-game.md. */
public final class Thu2B implements Goi2 {
	private static final String TEN = "ThuQuai2B";
	/** Số con sinh giả cho mỗi vùng, và mỗi tick. */
	private static final int SO_CON = 2000, MOI_TICK = 125;
	/** Quần xã gốc cho ra từng vùng ở mặt đất, trên cao, chỗ thấy trời. Lòng đất, Nether, The End đo thẳng ở chỗ của chúng; cỗ máy và sân chuông chỉ có trong Miền Thắp Đêm. */
	private static final Map<String, String> QUAN_XA = Map.of("nui_bang", "snowy_plains", "sa_mac", "desert", "bien_sau", "ocean", "bai_trieu", "beach",
		"bau_troi", "windswept_hills", "rung_dam", "swamp", "phe_tich", "savanna", "nghia_dia", "dark_forest");

	@Override
	public void dangKy() {
		BaiThu2.dang("quai-2", b -> new Phien(b).soan());
	}

	// ---------- Phần thuần ----------
	/** Tổng trọng số các loài của một thân trong một vùng, đọc thẳng từ dữ liệu. bangDich: loài đánh người và loài trung lập trên thân quái địch. */
	static int tong(Collection<JsonObject> ds, String vung, String than, boolean bangDich, boolean coNgayDem, boolean dem) {
		int t = 0;
		for (JsonObject o : ds) {
			if (!Json2.chu(o, "vung", "").equals(vung) || !Json2.chu(o, "than", "").equals(than)) continue;
			String loai = Json2.chu(o, "loai", "");
			boolean dich = loai.equals("thu_dich") || loai.equals("tinh_anh") || loai.equals("trung_lap") && SinhQuai.THAN_DICH.contains(than);
			if (dich == bangDich && SinhQuai.hopGio(Json2.chu(o, "gio", "moi"), coNgayDem, dem)) t += SinhQuai.nang(Json2.chu(o, "do_hiem", ""));
		}
		return t;
	}

	/** Tỉ lệ thay da đã khai: quái địch theo tổng trọng số và trần 30 % ở ba chiều gốc, 70 % trong miền; thú 4 %, riêng trong miền thêm 35 % ra loài địch. */
	static double khai(boolean dich, boolean trungTinh, boolean mien, int tongDich, int tongLanh) {
		double lanh = tongLanh > 0 ? 0.04 : 0;
		if (dich) return tongDich > 0 ? mien ? 0.70 : Math.min(tongDich / 100.0, 0.30) : trungTinh ? lanh : 0;
		double a = mien && tongDich > 0 ? 0.35 : 0;
		return a + (1 - a) * lanh;
	}

	/** Số con đổi nhiều nhất còn coi là đúng tỉ lệ: trung bình cộng bốn độ lệch chuẩn. */
	static double tran(double trungBinh, double phuongSai) {
		return trungBinh + 4 * Math.sqrt(phuongSai);
	}

	/** Khoảng cách giữa các lần đau có đều không (lệch nhau không quá cho). */
	static boolean deu(List<Integer> luc, int cho) {
		int it = Integer.MAX_VALUE, nhieu = 0;
		for (int i = 1; i < luc.size(); i++) {
			int k = luc.get(i) - luc.get(i - 1);
			it = Math.min(it, k);
			nhieu = Math.max(nhieu, k);
		}
		return luc.size() >= 2 && nhieu - it <= cho;
	}

	// ---------- Đồ nghề ----------
	/** Một cú trúng người giả: tick, kẻ đánh, thứ chạm vào, máu mất thật. */
	private record Trung(int luc, LivingEntity ke, @Nullable Entity truc, float st) {}

	/** Quần xã cũ của một hộp nhỏ. */
	private record Vet(ServerLevel w, BlockPos a, BlockPos z, Map<BlockPos, Holder<Biome>> cu) {}

	/** Gom các dòng cảnh báo, lỗi của 2.0 trong lúc bài chạy: bộ thay da tự nuốt lỗi nên chỉ còn log để biết. */
	private static final class BatLog extends AbstractAppender {
		final List<String> thay = Collections.synchronizedList(new ArrayList<>());

		BatLog() {
			super("dq2-thu-quai-2", null, null, true, Property.EMPTY_ARRAY);
			start();
		}

		@Override
		public void append(LogEvent e) {
			String m = e.getMessage().getFormattedMessage();
			if (m.startsWith("[2.0]") && e.getLevel().isMoreSpecificThan(org.apache.logging.log4j.Level.WARN)) thay.add(e.getLevel() + " " + m);
		}
	}

	/** Một lượt chạy; mọi trạng thái nằm ở đây nên bỏ bài là hết. */
	private static final class Phien {
		final BaiThu2.Bai b;
		final MinecraftServer s;
		final ServerLevel w;
		/** Giữa mặt sàn. Sàn rộng 41 x 41: nửa z âm để trống nhìn thấy trời, nửa z từ 2 là phòng kín. */
		final BlockPos g;
		final Vec3 troi, phong;
		final Collection<JsonObject> loai = Kho2.tatCa("quai").values();
		final Map<BlockPos, BlockState> cu = new HashMap<>();
		final List<Vet> vet = new ArrayList<>();
		final Map<String, Boolean> khoa = new LinkedHashMap<>();
		final Map<Holder<Attribute>, Double> chiSo = new LinkedHashMap<>();
		final Set<UUID> coSan = new HashSet<>(SoQuai.SO.keySet());
		final List<Trung> trung = new ArrayList<>();
		final Nhip2.Don nghe = (p, ke, nguon, st) -> {
			if (p.getGameProfile().name().equals(TEN)) trung.add(new Trung(Nhip2.tick(), ke, nguon.getDirectEntity(), st));
		};
		final BatLog log = new BatLog();
		final Difficulty kho;
		final int batDau = Nhip2.tick();
		@Nullable ServerLevel mien;
		boolean epNap, xong;
		/** Con đang thử, mốc tick và vài số nhớ giữa các bước. */
		Mob m;
		int moc, dem1;
		double so;
		String chu = "";

		Phien(BaiThu2.Bai b) {
			this.b = b;
			s = b.s;
			w = s.overworld();
			BlockPos sinh = w.getRespawnData().pos();
			g = new BlockPos(sinh.getX() + 6, 200, sinh.getZ() + 6);
			troi = cho(0, -10);
			phong = cho(8, 11);
			kho = w.getDifficulty();
		}

		void soan() {
			henDon();
			b.goiNguoi(TEN);
			b.nghi(80);
			chuanBi();
			dong12();
			dong14();
			dong15();
			dong16();
			dong13();
			dong17();
			dong18();
			b.lam(() -> matLung("q_phe_tich_x_tuong_cut"));
			b.lam(() -> matLung("q_bai_trieu_giap_ha"));
			dong20();
			vung("q_bau_troi_xac_bi_set_danh");
			vung("q_phe_tich_den_ma_troi");
			b.lam(() -> {
				List<String> loi = List.copyOf(log.thay).stream().filter(x -> x.startsWith("ERROR") || x.contains(" net ")).toList();
				b.kiem("khong dong loi nao cua 2.0 trong luc chay", loi.isEmpty(), loi.size() + " dong " + loi.stream().distinct().limit(5).toList());
				b.kiem("ca bai duoi 10 phut", Nhip2.tick() - batDau < 12_000, (Nhip2.tick() - batDau) + " tick");
			});
		}

		/** Mỗi việc dọn một mục riêng: một việc lỗi không chặn các việc sau. Người giả thoát sau cùng. */
		void henDon() {
			b.don(() -> {
				xong = true;
				Nhip2.BI_DANH.remove(nghe);
				((Logger) LogManager.getRootLogger()).removeAppender(log);
				log.stop();
			});
			b.don(() -> s.setDifficulty(kho, true));
			b.don(() -> {
				// gồm cả quái tự nhiên quanh đó đã kịp thay da trong lúc bài bật nd.quai
				for (SoQuai.Song x : List.copyOf(SoQuai.SO.values())) if (!coSan.contains(x.m.getUUID())) bo(x.m);
				for (Entity e : w.getEntities((Entity) null, hop(), e -> e instanceof ItemEntity || e instanceof Projectile || e instanceof ExperienceOrb)) e.discard();
			});
			b.don(() -> {
				List<String> k = new ArrayList<>(khoa.keySet());
				Collections.reverse(k);
				for (String x : k) CongTac.dat(x, khoa.get(x));
			});
			b.don(() -> {
				for (Vet v : vet) {
					if (new HashSet<>(v.cu.values()).size() == 1) FillBiomeCommand.fill(v.w, v.a, v.z, v.cu.values().iterator().next());
					else v.cu.forEach((o, h) -> FillBiomeCommand.fill(v.w, o, o, h));
				}
			});
			b.don(() -> {
				if (epNap && mien != null) mien.setChunkForced(0, 0, false);
			});
			b.don(this::traKhoi);
			b.don(() -> {
				ServerPlayer p = b.nguoi(TEN);
				if (p == null) return;
				p.stopUsingItem();
				p.getInventory().clearContent();
				chiSo.forEach((a, v) -> p.getAttribute(a).setBaseValue(v));
				p.setHealth(p.getMaxHealth());
			});
			b.don(() -> {
				int quai = 0, bioSai = 0;
				for (SoQuai.Song x : SoQuai.SO.values()) if (!coSan.contains(x.m.getUUID())) quai++;
				Map<ServerLevel, Map<BlockPos, Holder<Biome>>> goc = new HashMap<>();
				for (Vet v : vet) goc.computeIfAbsent(v.w, x -> new HashMap<>()).putAll(v.cu); // hộp đổi sớm nhất đứng cuối, giữ quần xã gốc
				for (var x : goc.entrySet()) for (var e : x.getValue().entrySet()) if (!x.getKey().getBiome(e.getKey()).equals(e.getValue())) bioSai++;
				b.kiem("don sach: so quai, khoi, quan xa, do kho", quai == 0 && khoiSai() == 0 && bioSai == 0 && w.getDifficulty() == kho,
					quai + " quai, " + khoiSai() + " khoi, " + bioSai + " o quan xa, " + w.getDifficulty());
			});
		}

		void boQua(String dong, String viSao) {
			Khoi2.LOG.info("[Thu] quai-2: BO QUA {}: {}", dong, viSao);
		}

		void ghiChu(String chu) {
			Khoi2.LOG.info("[Thu] quai-2: ghi chu {}", chu);
		}

		/** Đợi tới khi đúng; hết hạn thì đi tiếp, phép kiểm ở bước sau tự nói. */
		void doi(int han, BooleanSupplier dung) {
			int[] n = {0};
			b.doi("doi mem", han + 5, () -> dung.getAsBoolean() || ++n[0] >= han);
		}

		Vec3 cho(double x, double z) {
			return new Vec3(g.getX() + x + 0.5, g.getY() + 1, g.getZ() + z + 0.5);
		}

		AABB hop() {
			return new AABB(g.getX() - 21, g.getY() - 1, g.getZ() - 21, g.getX() + 22, g.getY() + 9, g.getZ() + 22);
		}

		void bat(String k) {
			if (!khoa.containsKey(k)) khoa.put(k, Bat.co(k));
			CongTac.dat(k, true);
		}

		ServerPlayer nguoi(double x, double z) {
			ServerPlayer p = b.nguoi(TEN);
			Vec3 o = cho(x, z);
			p.teleportTo(o.x, o.y, o.z);
			p.setDeltaMovement(Vec3.ZERO);
			return p;
		}

		Mob goi(String ma, double x, double z) {
			Mob q = Noi.quai.goi(ma, w, cho(x, z), null);
			if (q == null) throw new IllegalStateException("khong goi duoc " + ma);
			return q;
		}

		void dua(Mob q, double x, double z) {
			Vec3 o = cho(x, z);
			q.teleportTo(o.x, o.y, o.z);
		}

		static void bo(@Nullable Mob q) {
			if (q == null) return;
			q.discard();
			SoQuai.bo(q);
		}

		List<Trung> cua(Mob q) {
			return trung.stream().filter(t -> t.ke == q).toList();
		}

		static Net.@Nullable Con con(Mob q, String net) {
			SoQuai.Song x = SoQuai.cua(q);
			if (x != null) for (SoQuai.Gan n : x.net) if (n.ma().equals(net)) return n.con();
			return null;
		}

		// ---------- Dựng chỗ thử ----------
		void dat(BlockPos o, BlockState k) {
			cu.putIfAbsent(o.immutable(), w.getBlockState(o));
			w.setBlock(o, k, 18);
		}

		/** Kính tối màu: chặn ánh sáng, và quái tự nhiên không sinh trên đó. */
		void cot(int x) {
			BlockState kinh = Blocks.TINTED_GLASS.defaultBlockState(), rong = Blocks.AIR.defaultBlockState();
			for (int z = -20; z <= 20; z++) for (int y = 0; y <= 7; y++) {
				boolean tuong = z >= 2 && y <= 6 && (Math.abs(x) == 20 || z == 2 || z == 20 || y == 6);
				BlockPos o = g.offset(x, y, z);
				cu.putIfAbsent(o, w.getBlockState(o)); // nhớ cả ô trống: lúc dọn chỉ đụng những ô đã nhớ
				if (y == 0 || tuong) dat(o, kinh);
				else if (!w.getBlockState(o).isAir()) dat(o, rong);
			}
		}

		int khoiSai() {
			int n = 0;
			for (var e : cu.entrySet()) if (!w.getBlockState(e.getKey()).equals(e.getValue())) n++;
			return n;
		}

		void traKhoi() {
			cu.forEach((o, k) -> {
				if (!w.getBlockState(o).equals(k)) w.setBlock(o, k, 18);
			});
		}

		void chuanBi() {
			b.lam(() -> {
				((Logger) LogManager.getRootLogger()).addAppender(log);
				Khoi2.LOG.warn("[2.0] dong nay do bai thu quai-2 in ra de thu bo bat log");
				b.kiem("bo bat log nghe duoc dong canh bao cua 2.0", log.thay.size() == 1, log.thay.size());
				log.thay.clear();
				Nhip2.BI_DANH.add(nghe);
				bat("nd");
				bat("nd.quai");
				ServerPlayer p = b.nguoi(TEN);
				p.setGameMode(GameType.SURVIVAL);
				p.getInventory().clearContent();
				goc(p, Attributes.MAX_HEALTH, 200);
				goc(p, Attributes.KNOCKBACK_RESISTANCE, 1);
				goc(p, Attributes.ATTACK_DAMAGE, 1);
				// giữ người giả sống suốt bài, và gỡ độc kẻo nó chen vào số đo của mũi tên
				Nhip2.lap(1, 20_000, i -> {
					ServerPlayer q = xong ? null : b.nguoi(TEN);
					if (q != null && q.isAlive()) {
						q.setHealth(q.getMaxHealth());
						q.removeAllEffects();
					}
					return !xong;
				});
				mien = s.getLevel(ResourceKey.create(Registries.DIMENSION, Identifier.parse(SinhQuai.CHIEU_MIEN)));
				if (mien != null) epNap = mien.setChunkForced(0, 0, true);
			});
			for (int x = -20; x <= 20; x += 4) {
				int dau = x;
				b.lam(() -> {
					for (int i = dau; i < dau + 4 && i <= 20; i++) cot(i);
				});
			}
			b.lam(() -> nguoi(-8, 11));
			b.doi("cho thu nap xong, phong kin toi", 400, () -> w.isPositionEntityTicking(g.offset(-20, 1, -20)) && w.isPositionEntityTicking(g.offset(20, 1, 20))
				&& w.canSeeSky(BlockPos.containing(troi)) && !w.canSeeSky(BlockPos.containing(phong)));
		}

		void goc(ServerPlayer p, Holder<Attribute> a, double v) {
			chiSo.putIfAbsent(a, p.getAttribute(a).getBaseValue());
			p.getAttribute(a).setBaseValue(v);
		}

		// ---------- Sinh giả ----------
		/** Một con đi đúng đường của bộ sinh quái (XepHang.sinhTuNhien) nhưng không thả vào thế giới. xem nhận con ấy và mã loài, rỗng khi giữ nguyên. */
		void sinh(ServerLevel l, Vec3 o, EntityType<?> than, @Nullable Consumer<Mob> truoc, BiConsumer<Mob, String> xem) {
			if (!(than.create(l, EntitySpawnReason.NATURAL) instanceof Mob q)) return;
			try {
				q.snapTo(o.x, o.y, o.z, 0, 0);
				if (truoc != null) truoc.accept(q);
				XepHang.sinhTuNhien(q);
				xem.accept(q, SoQuai.the(q));
			} finally {
				bo(q);
			}
		}

		/** Đổi quần xã một hộp nhỏ, nhớ cái cũ để trả. */
		void quanXa(ServerLevel l, Vec3 tam, int rong, String ma) {
			BlockPos t = BlockPos.containing(tam), a = t.offset(-rong, 0, -rong), z = t.offset(rong, 0, rong);
			if (vet.stream().noneMatch(v -> v.w == l && v.a.equals(a) && v.z.equals(z))) {
				Map<BlockPos, Holder<Biome>> m = new HashMap<>();
				for (BlockPos o : BlockPos.betweenClosed(a, z)) m.put(o.immutable(), l.getBiome(o));
				vet.addFirst(new Vet(l, a, z, m)); // trả ngược thứ tự: hộp đổi sau trả trước
			}
			FillBiomeCommand.fill(l, a, z, l.registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(ResourceKey.create(Registries.BIOME, Identifier.parse(ma))));
		}

		/** Giả trời tối hay sáng chỉ trong lúc chạy viec, không đụng đồng hồ của thế giới. */
		static void luc(ServerLevel l, boolean dem, Runnable viec) throws ReflectiveOperationException {
			Field f = Level.class.getDeclaredField("skyDarken");
			f.setAccessible(true);
			int cu = f.getInt(l);
			f.setInt(l, dem ? 11 : 0);
			try {
				viec.run();
			} finally {
				f.setInt(l, cu);
			}
		}

		static EntityType<?> than(String ma) {
			return BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.withDefaultNamespace(ma));
		}

		List<String> cacThan(String vung) {
			Set<String> ra = new TreeSet<>();
			for (JsonObject o : loai) if (Json2.chu(o, "vung", "").equals(vung)) ra.add(Json2.chu(o, "than", ""));
			return List.copyOf(ra);
		}

		// ---------- 12: Yên bình ----------
		void dong12() {
			List<String> ds = List.copyOf(Kho2.tatCa("quai").keySet()), sai = new ArrayList<>();
			int[] n = new int[3];
			for (int i = 0; i < ds.size(); i += 60) {
				List<String> phan = ds.subList(i, Math.min(ds.size(), i + 60));
				b.lam(() -> {
					s.setDifficulty(Difficulty.PEACEFUL, true);
					try {
						for (String ma : phan) {
							SoQuai.Loai l = SoQuai.loai(ma);
							int truoc = SoQuai.SO.size();
							Mob q = Noi.quai.goi(ma, w, troi, null);
							boolean phaiRa = l != null && !l.dich() && l.than().isAllowedInPeaceful();
							if (l == null || (q != null) != phaiRa || q == null && SoQuai.SO.size() != truoc) sai.add(ma);
							if (q == null && l != null && l.dich() && l.than().isAllowedInPeaceful()) n[2]++;
							n[q == null ? 0 : 1]++;
							bo(q);
						}
					} finally {
						s.setDifficulty(kho, true);
					}
				});
			}
			b.lam(() -> {
				b.kiem("2A-12 Yen binh: moi loai dich va loai ma game se xoa thi tra null, khong con nao vao the gioi", sai.isEmpty() && n[0] > 0 && n[1] > 0 && n[2] > 0,
					n[0] + " null, trong do " + n[2] + " loai dich muon than hien, " + n[1] + " ra, sai " + sai);
				s.setDifficulty(Difficulty.PEACEFUL, true);
				m = Noi.quai.goi("q_co_may_phu_khuan", w, troi, null); // loài hiền thân người sắt
			});
			b.nghi(40);
			b.lam(() -> {
				b.kiem("2A-12 con ra duoc luc Yen binh khong bien mat sau 40 tick", m != null && m.isAlive() && !m.isRemoved(), m == null ? "null" : m.getHealth() + " mau");
				bo(m);
				s.setDifficulty(Difficulty.NORMAL, true);
				m = Noi.quai.goi("q_bai_trieu_giap_ha", w, troi, null);
				b.kiem("2A-12 het Yen binh thi goi lai duoc", m != null, w.getDifficulty());
				bo(m);
			});
		}

		// ---------- 13: lính của trận khu ----------
		void dong13() {
			int[] n = new int[4];
			b.lam(() -> {
				quanXa(w, troi, 7, "minecraft:beach");
				if (!s.isDedicatedServer()) boQua("13", "tran khu chi quay hang linh tren server rieng");
				else ghiChu("2A-13: goi thang ham tha linh cua tran khu, khong mo ca tran (mo tran phai trao ca so ban co)");
			});
			for (int i = 0; i < 6; i++) b.lam(() -> {
				if (s.isDedicatedServer()) thaLinh(50, n);
			});
			b.lam(() -> {
				if (!s.isDedicatedServer()) return;
				b.kiem("2A-13 linh khu that su di qua duong thay da", n[0] >= 200 && n[1] == n[0], n[0] + " linh, " + n[1] + " luot hoi");
				b.kiem("2A-13 khong linh khu nao mang the dq2.quai.", n[2] == 0, n[2] + " con");
				b.kiem("2A-13 doi chung: cung than, cung cho, sinh thuong thi co con thay da", n[3] > 0, n[3] + " / " + n[0]);
			});
		}

		/** n: lính ra, lượt hỏi thay da, lính bị thay da, con đối chứng thay da. */
		void thaLinh(int so, int[] n) throws ReflectiveOperationException {
			Class<?> khu = Class.forName("dqkhu.TranKhu"), tran = Class.forName("dqkhu.TranKhu$Tran");
			Object os = moi(Class.forName("dqkhu.BanCo$OSo")), t = moi(tran);
			truong(os.getClass(), "sau").setInt(os, 1);
			truong(tran, "os").set(t, os);
			truong(tran, "tam").set(t, BlockPos.containing(troi));
			Map<?, ?> linh = (Map<?, ?>) truong(tran, "quai").get(t);
			Method tha = khu.getDeclaredMethod("thaLinh", ServerLevel.class, tran);
			tha.setAccessible(true);
			Field vong = truong(Class.forName("dqkhu.CauHinh"), "vong");
			int vongCu = vong.getInt(null);
			Consumer<Mob> hang = XepHang.truocHang;
			List<Mob> ra = new ArrayList<>();
			bat("khu");
			bat("khu.quai");
			try {
				vong.setInt(null, 8); // thả đúng trên vòng 6 khối, nằm gọn trên sàn
				XepHang.truocHang = q -> {
					n[1]++;
					hang.accept(q);
				};
				for (int i = 0; i < so; i++) tha.invoke(null, w, t);
			} finally {
				XepHang.truocHang = hang;
				vong.setInt(null, vongCu);
				CongTac.dat("khu.quai", khoa.get("khu.quai"));
				CongTac.dat("khu", khoa.get("khu"));
				for (Object x : linh.values()) if (x instanceof Mob q) ra.add(q);
				linh.clear();
				ra.forEach(Phien::bo);
			}
			for (Mob q : ra) {
				n[0]++;
				if (!SoQuai.the(q).isEmpty()) n[2]++;
				sinh(w, q.position(), q.getType(), null, (x, ma) -> n[3] += ma.isEmpty() ? 0 : 1);
			}
		}

		static Object moi(Class<?> lop) throws ReflectiveOperationException {
			Constructor<?> c = lop.getDeclaredConstructor();
			c.setAccessible(true);
			return c.newInstance();
		}

		static Field truong(Class<?> lop, String ten) throws ReflectiveOperationException {
			Field f = lop.getDeclaredField(ten);
			f.setAccessible(true);
			return f;
		}

		// ---------- 14: tỉ lệ thay da ----------
		void dong14() {
			for (String v : Vung.TAT) if (QUAN_XA.containsKey(v)) mauVung(() -> w, troi, false, v, "minecraft:" + QUAN_XA.get(v));
			// ba vùng này nhận theo chiều và độ cao, không theo quần xã; con sinh giả không vào thế giới nên chunk chưa nạp cũng đo được
			mauVung(() -> w, new Vec3(troi.x, -20, troi.z), false, "long_dat", null);
			mauVung(() -> s.getLevel(Level.NETHER), new Vec3(8.5, 64, 8.5), false, "nether", null);
			mauVung(() -> s.getLevel(Level.END), new Vec3(8.5, 64, 8.5), false, "the_end", null);
			b.lam(() -> {
				boQua("14 (co_may, san_chuong o ba chieu goc)", "hai vung nay chi co trong mien");
				if (s.getLevel(Level.NETHER) == null || s.getLevel(Level.END) == null) boQua("14 (nether, the_end)", "server tat chieu nay");
			});
			doi(1200, () -> mien == null || mien.isLoaded(BlockPos.containing(giuaMien())));
			b.lam(() -> {
				if (mien != null && mien.isLoaded(BlockPos.containing(giuaMien()))) return;
				boQua("14 (Mien Thap Dem)", mien == null ? "server khong co chieu nay" : "chunk 0,0 khong nap xong sau 1200 tick");
				if (epNap) mien.setChunkForced(0, 0, false);
				mien = null;
			});
			for (String v : Vung.TAT) mauVung(() -> mien, giuaMien(), true, v, "thapdem:" + v);
			soi(false);
			soi(true);
			b.lam(() -> b.kiem("2A-14 log khong co dong loi khi thay da quai", List.copyOf(log.thay).stream().noneMatch(x -> x.contains("loi khi thay da quai")), log.thay.size() + " dong canh bao"));
		}

		static Vec3 giuaMien() {
			return new Vec3(8.5, 300, 8.5);
		}

		/** noi trả null thì bỏ vùng ấy; quanXa null là không cần đổi quần xã. */
		void mauVung(Supplier<@Nullable ServerLevel> noi, Vec3 o, boolean oMien, String vung, @Nullable String quanXa) {
			List<String> than = cacThan(vung);
			Map<String, double[]> tiLe = new HashMap<>();
			List<String> la = new ArrayList<>();
			double[] tk = new double[2]; // trung bình, phương sai
			int[] n = new int[2]; // số con, số đổi
			// nghĩa địa ở mặt đất chỉ có ban đêm
			boolean chiDem = !oMien && vung.equals("nghia_dia");
			b.lam(() -> {
				ServerLevel l = noi.get();
				if (l == null) return;
				if (quanXa != null) quanXa(l, o, 1, quanXa);
				luc(l, true, () -> {
					String thay = Vung.cua(l, BlockPos.containing(o));
					if (!thay.equals(vung)) b.kiem("2A-14 dung duoc vung " + vung, false, thay);
				});
			});
			for (int i = 0; i < SO_CON; i += MOI_TICK) {
				int dau = i;
				boolean dem = chiDem || i < SO_CON / 2;
				b.lam(() -> {
					ServerLevel l = noi.get();
					if (l == null) return;
					boolean ngayDem = !l.dimensionType().hasFixedTime();
					luc(l, dem, () -> {
						for (int k = dau; k < dau + MOI_TICK; k++) {
							String t = than.get(k % than.size());
							sinh(l, o, than(t), null, (q, ma) -> {
								double p = tiLe.computeIfAbsent(t + dem, x -> new double[] {khai(q instanceof Enemy, q instanceof NeutralMob, oMien,
									tong(loai, vung, t, true, ngayDem, dem), tong(loai, vung, t, false, ngayDem, dem))})[0];
								tk[0] += p;
								tk[1] += p * (1 - p);
								n[0]++;
								if (ma.isEmpty()) return;
								n[1]++;
								SoQuai.Loai x = SoQuai.loai(ma);
								if (x == null || !Json2.chu(Kho2.mot("quai", ma), "vung", "").equals(vung) || !oMien && x.dich() && !(q instanceof Enemy)) la.add(ma);
							});
						}
					});
				});
			}
			b.lam(() -> {
				if (noi.get() == null) return;
				double tran = tran(tk[0], tk[1]);
				b.kiem("2A-14 " + vung + (oMien ? " trong mien" : " o chieu goc") + ": thay da khong qua so khai", n[0] == SO_CON && n[1] > 0 && n[1] <= tran,
					String.format(java.util.Locale.ROOT, "%d/%d con, %.1f%%; khai %.1f%%, tran do %.1f%%", n[1], n[0], 100.0 * n[1] / n[0], 100 * tk[0] / n[0], 100 * tran / n[0]));
				if (!la.isEmpty()) b.kiem("2A-14 " + vung + ": khong ra loai khac vung, thu o chieu goc khong thanh loai dich", false, la.stream().distinct().limit(5).toList());
			});
		}

		/** Sói ở vùng núi băng, ban đêm (loài sói địch của vùng này chỉ ra ban đêm). */
		void soi(boolean oMien) {
			int[] n = new int[2];
			Vec3 o = oMien ? giuaMien() : troi;
			b.lam(() -> {
				if (!oMien || mien != null) quanXa(oMien ? mien : w, o, 1, oMien ? "thapdem:nui_bang" : "minecraft:snowy_plains");
			});
			for (int i = 0; i < SO_CON; i += MOI_TICK) b.lam(() -> {
				ServerLevel l = oMien ? mien : w;
				if (l == null) return;
				luc(l, true, () -> {
					for (int k = 0; k < MOI_TICK; k++) sinh(l, o, EntityTypes.WOLF, null, (q, ma) -> {
						n[0]++;
						if (!ma.isEmpty() && SoQuai.loai(ma).dich()) n[1]++;
					});
				});
			});
			b.lam(() -> {
				if (!oMien) b.kiem("2A-14 soi o nui bang mat dat khong thanh loai dich", n[0] == SO_CON && n[1] == 0, n[1] + "/" + n[0]);
				else if (mien != null) b.kiem("2A-14 soi o nui bang trong mien ra duoc loai dich, khong qua 35%", n[1] > 0 && n[1] <= tran(n[0] * 0.35, n[0] * 0.35 * 0.65), n[1] + "/" + n[0]);
			});
		}

		// ---------- 15: phòng kín ----------
		void dong15() {
			int[] n = new int[4]; // đổi, loài to về 1, loài to còn to, máu thấp hơn thân
			List<String> sai = new ArrayList<>();
			for (String v : List.of("bai_trieu", "nui_bang", "phe_tich")) {
				List<String> than = cacThan(v);
				b.lam(() -> quanXa(w, phong, 1, "minecraft:" + QUAN_XA.get(v)));
				for (int i = 0; i < 1000; i += MOI_TICK) {
					int dau = i;
					b.lam(() -> luc(w, true, () -> {
						for (int k = dau; k < dau + MOI_TICK; k++) sinh(w, phong, than(than.get(k % than.size())), null, (q, ma) -> trongHang(q, ma, n, sai));
					}));
				}
			}
			b.lam(() -> {
				ghiChu("2A-15: loai nho hon than goc van giu co nho, ma chi go phan phong to");
				b.kiem("2A-15 cho kin: loai to ve dung co 1, khong con nao to hon than", n[1] > 0 && n[2] == 0, n[0] + " con thay da, " + n[1] + " loai to ve 1, " + n[2] + " con sai " + sai);
				b.kiem("2A-15 cho kin: mau khong thap hon than goc", n[0] > 0 && n[3] == 0, n[3] + " con thap hon");
			});
		}

		@SuppressWarnings("unchecked")
		void trongHang(Mob q, String ma, int[] n, List<String> sai) {
			if (ma.isEmpty()) return;
			n[0]++;
			double co = q.getAttributeValue(Attributes.SCALE), loaiCo = SoQuai.loai(ma).co();
			// hạng quái cũ trong hang chỉ có thể thu nhỏ, và để lại thẻ của nó
			boolean coHang = q.getAttribute(Attributes.SCALE).hasModifier(Identifier.fromNamespaceAndPath("dqquai", "co"));
			if (co > 1 + 1e-6 || loaiCo > 1 && !coHang && Math.abs(co - 1) > 1e-6) {
				n[2]++;
				if (sai.size() < 5) sai.add(ma + "=" + co);
			} else if (loaiCo > 1) n[1]++;
			if (q.getAttributeBaseValue(Attributes.MAX_HEALTH) < DefaultAttributes.getSupplier((EntityType<? extends LivingEntity>) q.getType()).getBaseValue(Attributes.MAX_HEALTH)) n[3]++;
		}

		// ---------- 16: đội trưởng, đinh ba ----------
		void dong16() {
			ItemStack co = Raid.getOminousBannerInstance(w.registryAccess().lookupOrThrow(Registries.BANNER_PATTERN));
			int[] n = new int[6]; // đội trưởng: số con, mất cờ hay thay da; đinh ba: số con, mất; đối chứng: cướp, xác đuối
			b.lam(() -> {
				quanXa(w, troi, 1, "minecraft:savanna");
				ghiChu("2A-16: sinh gia doi truong va xac duoi cam dinh ba qua dung duong sinh tu nhien, khong tim tien don that");
			});
			for (int i = 0; i < 8; i++) b.lam(() -> luc(w, true, () -> {
				for (int k = 0; k < MOI_TICK; k++) {
					sinh(w, troi, EntityTypes.PILLAGER, q -> {
						((PatrollingMonster) q).setPatrolLeader(true);
						q.setItemSlot(EquipmentSlot.HEAD, co.copy());
					}, (q, ma) -> {
						n[0]++;
						if (!ma.isEmpty() || !((PatrollingMonster) q).isPatrolLeader() || !ItemStack.isSameItemSameComponents(q.getItemBySlot(EquipmentSlot.HEAD), co)) n[1]++;
					});
					sinh(w, troi, EntityTypes.DROWNED, q -> q.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.TRIDENT)), (q, ma) -> {
						n[2]++;
						if (!ma.isEmpty() || !q.getMainHandItem().is(Items.TRIDENT)) n[3]++;
					});
					sinh(w, troi, EntityTypes.PILLAGER, null, (q, ma) -> n[4] += ma.isEmpty() ? 0 : 1);
					sinh(w, troi, EntityTypes.DROWNED, null, (q, ma) -> n[5] += ma.isEmpty() ? 0 : 1);
				}
			}));
			b.lam(() -> {
				b.kiem("2A-16 doi truong tuan tra giu co, khong thay da", n[0] > 0 && n[1] == 0 && n[4] > 0, n[1] + "/" + n[0] + " mat; linh thuong thay da " + n[4]);
				b.kiem("2A-16 xac duoi cam dinh ba giu dinh ba", n[2] > 0 && n[3] == 0 && n[5] > 0, n[3] + "/" + n[2] + " mat; con khong cam thay da " + n[5]);
			});
		}

		// ---------- 17: tên bắn ----------
		void dong17() {
			Set<UUID> ban = new HashSet<>();
			b.lam(() -> s.setDifficulty(Difficulty.NORMAL, true));
			for (String ma : List.of("q_nether_cung_xuong_lam", "q_bai_trieu_cung_cho_trieu", "q_co_may_no_thu_go")) {
				b.lam(() -> {
					nguoi(-8, 11);
					trung.clear();
					ban.clear();
					m = goi(ma, 2, 11);
				});
				// thân bogged 90 tick mới bắn một mũi (bộ xương 60), nên phải chờ lâu mới đủ ba mũi trúng
				doi(900, () -> {
					for (AbstractArrow t : w.getEntitiesOfClass(AbstractArrow.class, new AABB(g).inflate(24), x -> x.getOwner() == m)) ban.add(t.getUUID());
					return ten().size() >= 3 || !m.isAlive();
				});
				b.lam(() -> {
					double danh = SoQuai.loai(ma).danh();
					List<Float> st = ten();
					b.kiem("2A-17 ten cua " + ma + " lay dung danh, lech khong qua 1", !st.isEmpty() && st.stream().allMatch(x -> Math.abs(x - danh) <= 1),
						"danh " + danh + ", mau mat " + st + ", da ban " + ban.size() + " mui, giap nguoi " + b.nguoi(TEN).getArmorValue() + ", " + w.getDifficulty());
					bo(m);
				});
			}
		}

		List<Float> ten() {
			return trung.stream().filter(t -> t.ke == m && t.truc instanceof AbstractArrow).map(Trung::st).toList();
		}

		// ---------- 18: thân lạ chạm được người ----------
		void dong18() {
			for (String ma : List.of("q_bau_troi_x_ong_khat_suong", "q_the_end_x_de_tran_da", "q_bau_troi_x_coc_nhay_may", "q_nether_x_so_duoc")) {
				b.lam(() -> {
					nguoi(-8, 11);
					trung.clear();
					m = goi(ma, -2, 11);
					moc = Nhip2.tick();
				});
				doi(400, () -> !cua(m).isEmpty() || !m.isAlive());
				b.lam(() -> {
					List<Trung> t = cua(m);
					b.kiem("2A-18 " + ma + " cham duoc nguoi trong 400 tick", !t.isEmpty(), t.isEmpty() ? "KHONG TOI DUOC, con cach " + Math.round(m.distanceTo(b.nguoi(TEN)) * 10) / 10.0 + " khoi"
						: "tick " + (t.getFirst().luc - moc) + ", mat " + t.getFirst().st + " mau");
				});
				if (ma.contains("ong_khat")) {
					b.nghi(100);
					b.lam(() -> b.kiem("2A-18 ong khong chet, khong rung ngoi sau khi cham", m.isAlive() && m instanceof Bee o && !o.hasStung(), m.getHealth() + " mau, cham " + cua(m).size() + " lan"));
				}
				b.lam(() -> bo(m));
			}
		}

		// ---------- 19: giáp trước, yếu lưng ----------
		/** Mọi nhát trong cùng một tick để lực vung như nhau; nhát cuối lặp lại nhát đầu để chắc phép đo không trôi. */
		void matLung(String ma) {
			ServerPlayer p = nguoi(0, 14);
			m = goi(ma, 0, 11);
			m.setNoAi(true);
			m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
			p.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(20);
			try {
				float truoc = nhat(p, 0, 2.5), lung = nhat(p, 0, -2.5), hong = nhat(p, 2.5, 0), lai = nhat(p, 0, 2.5);
				b.kiem("2A-19 " + ma + ": sau lung mat nhieu hon truoc mat", truoc >= 0 && lung > truoc * 3 && Math.abs(lai - truoc) <= 0.05 * Math.max(1, truoc),
					"truoc " + truoc + ", lung " + lung + ", ngang hong " + hong + ", truoc lan hai " + lai);
				double yeu = con(m, "yeu_lung").p.so("lung"); // sau lưng ăn thêm chừng này lần, ngang hông thì đúng một nhát thường
				b.kiem("2A-19 " + ma + ": ngang hong an du don", hong > 0 && Math.abs(hong - lung / yeu) <= 0.05 * hong, "ngang hong " + hong + ", lung " + lung + " chia " + yeu);
			} finally {
				p.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(1);
				bo(m);
				nguoi(-8, 11);
			}
		}

		float nhat(ServerPlayer p, double dx, double dz) {
			m.setYRot(0);
			m.setYHeadRot(0);
			m.setYBodyRot(0);
			m.setHealth(1000);
			m.damageCooldownTime = 0;
			p.teleportTo(m.getX() + dx, m.getY(), m.getZ() + dz);
			m.hurtServer(w, w.damageSources().playerAttack(p), 20);
			return 1000 - m.getHealth();
		}

		// ---------- 20: canh giữ ----------
		void dong20() {
			b.lam(() -> {
				ghiChu("2A-20: dua con quai ra 13 khoi bang dich chuyen thay cho viec du, de lan nao cung nhu nhau");
				nguoi(4, 17);
				m = goi("q_bai_trieu_nguoi_sat_giu_cau", -14, 9);
			});
			doi(60, () -> daCanh());
			b.lam(() -> {
				chu = the();
				so = m.getMaxHealth() / 2;
				m.setHealth((float) so);
				dua(m, -1, 9);
				moc = Nhip2.tick();
				dem1 = 0;
			});
			doi(400, () -> {
				double xa = m.position().distanceTo(cho(-14, 9));
				if (xa > 4 && m.getHealth() > so + 0.01) dem1++;
				return xa <= 3;
			});
			b.lam(() -> {
				double xa = m.position().distanceTo(cho(-14, 9));
				b.kiem("2A-20 bi dua qua 12 khoi thi quay ve cho canh", !chu.isEmpty() && xa <= 3.5, "con cach " + Math.round(xa * 10) / 10.0 + " khoi sau " + (Nhip2.tick() - moc) + " tick, the " + chu);
			});
			doi(200, () -> m.getHealth() > so + 0.01);
			b.lam(() -> {
				b.kiem("2A-20 ve toi noi moi hoi mau", m.getHealth() > so && dem1 == 0, so + " -> " + m.getHealth() + ", hoi luc con xa " + dem1 + " tick");
				// lấp kín quanh chỗ canh khi nó đang ở xa
				dua(m, -1, 9);
				for (BlockPos o : BlockPos.betweenClosed(g.offset(-16, 1, 7), g.offset(-12, 4, 11))) dat(o, Blocks.TINTED_GLASS.defaultBlockState());
				moc = Nhip2.tick();
				dem1 = 0;
			});
			doi(450, () -> {
				ketKhoi();
				return daCanh() && !the().equals(chu);
			});
			doi(60, () -> {
				ketKhoi();
				return false;
			});
			b.lam(() -> {
				b.kiem("2A-20 cho canh bi xay de: khong bi nhet vao khoi, canh cho moi", dem1 == 0 && daCanh() && !the().equals(chu),
					dem1 + " tick nam trong khoi, the " + chu + " -> " + the() + " sau " + (Nhip2.tick() - moc) + " tick");
				for (BlockPos o : BlockPos.betweenClosed(g.offset(-16, 1, 7), g.offset(-12, 4, 11))) w.setBlock(o, Blocks.AIR.defaultBlockState(), 18);
				bo(m);
				nguoi(-12, 11);
				m = goi("q_bai_trieu_x_la_doi_chu", -14, 11);
			});
			doi(60, () -> daCanh());
			b.lam(() -> {
				chu = the();
				ServerPlayer p = nguoi(6, 11);
				dua(m, 4, 11);
				m.setLeashedTo(p, true);
			});
			b.nghi(30);
			b.lam(() -> {
				b.kiem("2A-20 dang bi dat thi quen cho canh cu", m.isLeashed() && !chu.isEmpty() && the().isEmpty(), "dang dat " + m.isLeashed() + ", the cu " + chu + ", the nay '" + the() + "'");
				m.removeLeash();
			});
			b.nghi(150);
			b.lam(() -> {
				double cu = m.position().distanceTo(cho(-14, 11)), moi = m.position().distanceTo(cho(4, 11));
				b.kiem("2A-20 dat di roi tha thi o lai cho moi", daCanh() && !the().equals(chu) && cu > moi, "cach cho cu " + Math.round(cu) + ", cach cho tha " + Math.round(moi) + " khoi, the " + the());
				bo(m);
			});
		}

		boolean daCanh() {
			Net.Con c = con(m, "canh_giu");
			return c != null && c.nho[3] == 1;
		}

		String the() {
			for (String t : m.entityTags()) if (t.startsWith(NetCanhGiu.THE)) return t;
			return "";
		}

		void ketKhoi() {
			if (!w.noCollision(m, m.getBoundingBox().deflate(0.01))) dem1++;
		}

		// ---------- 21: vũng ----------
		/** Con quái tắt trí để chỉ còn vũng gây đau; rải xong vũng cạnh người thì đưa nó ra xa. */
		void vung(String ma) {
			var khai = SoQuai.loai(ma).net().stream().filter(n -> n.ma().equals("de_vung")).findFirst().orElseThrow().p();
			int het = khai.nguyen("lau");
			double st = khai.so("st");
			b.lam(() -> {
				nguoi(-12, 11);
				m = goi(ma, -10.6, 11);
				m.setNoAi(true);
			});
			raiVung();
			doi(het + 60, () -> false);
			b.lam(() -> {
				List<Integer> luc = cua(m).stream().map(t -> t.luc - moc).toList();
				b.kiem("2A-21 " + ma + ": dung trong vung mat mau deu", luc.size() >= 3 && luc.getFirst() >= NetDeVung.CHO_DAU - 2 && deu(luc, 10) && cua(m).stream().allMatch(t -> Math.abs(t.st - st) <= 0.1),
					"khai " + st + ", tick " + luc + ", mau " + cua(m).stream().map(Trung::st).toList());
				b.kiem("2A-21 " + ma + ": vung het han thi mat", !luc.isEmpty() && luc.getLast() <= het + 2, "khai " + het + " tick, dau lan cuoi " + (luc.isEmpty() ? "khong" : luc.getLast()));
				ServerPlayer p = nguoi(-12, 11);
				p.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
				p.setYRot(-90);
				p.setYHeadRot(-90);
				p.setXRot(0);
				p.startUsingItem(InteractionHand.OFF_HAND);
				goc(p, Attributes.KNOCKBACK_RESISTANCE, 0); // còn kháng hất thì phép "không bị hất" lúc nào cũng đạt
				dua(m, -10.6, 11);
			});
			raiVung();
			b.nghi(10);
			b.lam(() -> dem1 = 0);
			doi(het + 20, () -> {
				if (!b.nguoi(TEN).isBlocking()) dem1++;
				return false;
			});
			b.lam(() -> {
				ServerPlayer p = b.nguoi(TEN);
				double lech = p.position().distanceTo(cho(-12, 11));
				b.kiem("2A-21 " + ma + ": gio khien thi khong dau, khong bi hat", cua(m).stream().noneMatch(t -> t.st > 0) && lech < 0.3 && dem1 == 0,
					cua(m).size() + " cu, lech " + Math.round(lech * 100) / 100.0 + " khoi, " + dem1 + " tick khong gio khien");
				p.stopUsingItem();
				p.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
				goc(p, Attributes.KNOCKBACK_RESISTANCE, 1);
				dua(m, -10.6, 11);
			});
			raiVung();
			b.lam(() -> m.kill(w));
			doi(60, () -> false);
			b.lam(() -> {
				b.kiem("2A-21 " + ma + ": ha con quai thi vung tan", !m.isAlive() && cua(m).isEmpty(), cua(m).size() + " lan dau sau khi no chet");
				bo(m);
			});
		}

		/** Đợi vũng mới ở chỗ con quái đang đứng, ghi mốc, rồi đưa nó sang đầu kia phòng. */
		void raiVung() {
			int[] x = {0};
			doi(80, () -> {
				Net.Con c = con(m, "de_vung");
				x[0] = c != null && c.nho[3] == 1 && c.nho[1] == m.getBlockX() && c.nho[2] == m.getBlockZ() ? 1 : 0;
				return x[0] == 1;
			});
			b.lam(() -> {
				if (x[0] == 0) b.kiem("2A-21 con quai rai duoc vung", false, m.position());
				moc = Nhip2.tick();
				trung.clear();
				dua(m, 10, 11);
			});
		}
	}
}
