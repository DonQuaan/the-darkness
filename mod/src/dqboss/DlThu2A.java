package dqboss;

import com.google.gson.JsonObject;
import dq2nen.BaiThu2;
import dq2nen.Bat;
import dq2nen.GayDon;
import dq2nen.Goi2;
import dq2nen.Kho2;
import dq2nen.Khoi2;
import dq2nen.KhoiTam;
import dq2nen.Mon2;
import dq2nen.NguyenLieu;
import dq2nen.Nhip2;
import dq2nen.Noi;
import dq2nen.SoTG;
import dq2nen.loi.Json2;
import dqchung.CongTac;
import dqchung.HoSo;
import dqchung.SuatTai;
import dqchung.TreoMay;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueOutput;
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
 * Tự kiểm boss dữ liệu và khuôn chiêu, dòng 1 tới 14 của bảng 1A; chỉ có trên máy thử. Mười sân đánh cùng lúc cho kịp giờ, mỗi sân một Ca.
 * Bài "boss-1" chạy mọi dòng cùng lô boss đầu tiên; các lô mười con còn lại của dòng 2 nằm ở "boss-1-lo-02" trở đi.
 */
final class DlThu2A implements Goi2 {
	private static final int LO = 10;

	@Override
	public void dangKy() {
		if (!BaiThu2.MAY_THU) return;
		BaiThu2.dang("boss-1", b -> new Khung(b).tronBai());
		int soLo = soLo(Kho2.tatCa("boss").size(), LO);
		for (int i = 2; i <= soLo; i++) {
			int lo = i;
			BaiThu2.dang(String.format(Locale.ROOT, "boss-1-lo-%02d", i), b -> new Khung(b).motLo(lo));
		}
	}

	// ---------- Phần tính thuần ----------
	static int soLo(int tong, int moi) {
		return (tong + moi - 1) / moi;
	}

	/** Lô thứ lo, đếm từ 1. */
	static <T> List<T> lo(List<T> ds, int lo, int moi) {
		int tu = Math.min(ds.size(), (lo - 1) * moi);
		return ds.subList(tu, Math.min(ds.size(), tu + moi));
	}

	/** Máu một người không giáp phải mất khi ăn đòn gốc st của quái ở độ khó này, không quá máu đang có. */
	static double mauMong(double st, Difficulty kho, double mau) {
		double v = switch (kho) {
			case PEACEFUL -> 0;
			case EASY -> Math.min(st / 2 + 1, st);
			case NORMAL -> st;
			case HARD -> st * 1.5;
		};
		return Math.min(v, mau);
	}

	static boolean gan(double thay, double mong, double lech) {
		return Math.abs(thay - mong) <= mong * lech;
	}

	/**
	 * Máu người đứng một mình phải mất khi boss chém số gốc goc: độ khó của game, rồi liDon.motMinh (SucBen), rồi heBac là bậc khó theo ngày
	 * của chính người ấy khi thân là Enemy (quantri.SatThuong). Không quá máu đang có.
	 */
	static double chemMong(double goc, Difficulty kho, double motMinh, double heBac, double mau) {
		return Math.min(mauMong(goc, kho, Double.MAX_VALUE) * motMinh * heBac, mau);
	}

	/** Phần cộng chỉ số của chính game (đồ đang cầm) hay của mod này; cấp quái của Runeforged mang tên "runeforged:...". */
	static boolean cuaGameHayMod(String ten) {
		return ten.startsWith("minecraft:") || ten.startsWith("dq2:") || ten.startsWith("dqboss:");
	}

	/** Khuôn này đem thử bằng chiêu nào của boss nào; lech: khuôn chạy sau bấy nhiêu tick khi nó là nửa sau của chiêu ghép. */
	record ChonKhuon(String boss, JsonObject chieu, int lech) {}

	/** Ưu tiên chiêu chỉ có một khuôn và boss đi bộ, để lần cắt không dính khuôn khác hay chỗ đứng. */
	static @Nullable ChonKhuon chonKhuon(String khuon, Map<String, JsonObject> boss) {
		ChonKhuon ra = null;
		int diem = -1;
		for (var e : boss.entrySet()) for (JsonObject c : Json2.ds(e.getValue(), "chieu")) {
			boolean ghep = c.has("ghep");
			int cho = ghep ? Json2.dsChu(c, "ghep").indexOf(khuon) : khuon.equals(Json2.chu(c, "modun", "")) ? 0 : -1;
			if (cho < 0) continue;
			int d = (ghep ? 2 - 2 * cho : 4) + ("BO".equals(Json2.chu(e.getValue(), "kieu", "BO")) ? 1 : 0);
			if (d <= diem) continue;
			diem = d;
			ra = new ChonKhuon(e.getKey(), c, cho == 0 ? 0 : Math.clamp(Json2.nguyen(c, "cach_tick", 30), 1, 200));
		}
		return ra;
	}

	private static String so(double v) {
		return String.format(Locale.ROOT, "%.1f", v);
	}

	// ---------- Nghe nhật ký ----------
	/** Giữ lại mọi dòng lỗi của hệ boss trong lúc bài chạy; dòng của chính bài thử thì bỏ qua. */
	private static final class NgheLog extends AbstractAppender {
		final Queue<String> loi = new ConcurrentLinkedQueue<>();

		NgheLog() {
			super("dq2-thu-boss-1", null, null, true, Property.EMPTY_ARRAY);
		}

		@Override
		public void append(LogEvent e) {
			if (!e.getLevel().isMoreSpecificThan(Level.WARN) || !(e.getLoggerName().equals("dq2") || e.getLoggerName().equals("dqboss"))) return;
			String c = e.getMessage().getFormattedMessage();
			if (c.contains("[Thu]")) return;
			if (e.getLevel().isMoreSpecificThan(Level.ERROR) || c.contains("khuon") || c.contains("tran boss bo qua")) loi.add(c + (e.getThrown() == null ? "" : " <- " + e.getThrown()));
		}
	}

	// ---------- Sân ----------
	/** Một sân phẳng lơ lửng, có người giả riêng. Ô nào không trống lúc dựng thì nhớ lại để trả. */
	private static final class San {
		static final int R = 26;
		static final int CAO = 12;
		static final int BE = 10;
		static final int SAU = 8;
		final ServerLevel w;
		final BlockPos goc;
		final Vec3 giua;
		final ThuBoss.Nguoi a;
		final Map<BlockPos, BlockState> cu = new HashMap<>();
		boolean daDung;
		boolean nuoc;
		@Nullable Ca ca;

		/** Các sân cách nhau bảy chunk: hơn 96 khối nên gọi boss cùng lúc được, mà chunk vẫn liền một vùng. */
		San(ServerLevel w, int i) {
			this.w = w;
			goc = new BlockPos(4104 + i % 5 * 112, 240, 4104 + i / 5 * 112);
			giua = Vec3.atBottomCenterOf(goc);
			a = new ThuBoss.Nguoi(w, "ThuBoss1San" + i);
		}

		void nap(boolean nap) {
			for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) w.setChunkForced((goc.getX() >> 4) + x, (goc.getZ() >> 4) + z, nap);
		}

		boolean daNap() {
			for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) if (!w.areEntitiesLoaded(new ChunkPos((goc.getX() >> 4) + x, (goc.getZ() >> 4) + z).pack())) return false;
			return true;
		}

		boolean tamNap() {
			return w.areEntitiesLoaded(new ChunkPos(goc.getX() >> 4, goc.getZ() >> 4).pack());
		}

		private BlockState mong(int x, int y, int z) {
			if (y < 0) return Blocks.GLASS.defaultBlockState(); // sàn kính: quái tự nhiên không mọc lên được
			int xa = Math.max(Math.abs(x), Math.abs(z));
			if (!nuoc || xa > BE || y >= SAU) return Blocks.AIR.defaultBlockState();
			return (xa == BE ? Blocks.GLASS : Blocks.WATER).defaultBlockState();
		}

		private interface MoiO {
			void o(BlockPos o, BlockState mong);
		}

		private void duyet(MoiO v) {
			for (int y = -1; y < CAO; y++) for (int x = -R; x <= R; x++) for (int z = -R; z <= R; z++) v.o(goc.offset(x, y, z), mong(x, y, z));
		}

		void dung() {
			daDung = true;
			duyet((o, m) -> {
				BlockState c = w.getBlockState(o);
				if (!c.isAir()) cu.put(o, c);
				if (c != m) w.setBlock(o, m, 2 | 16);
			});
		}

		/** {số ô khác lúc dựng, trong đó còn bao nhiêu khối tạm}; sua: đưa về như lúc dựng. */
		int[] soat(boolean sua) {
			int[] n = new int[2];
			duyet((o, m) -> {
				if (w.getBlockState(o) == m) return;
				n[0]++;
				if (KhoiTam.la(w, o)) n[1]++;
				else if (sua) w.setBlock(o, m, 2 | 16);
			});
			return n;
		}

		/** Các ô khác lúc dựng đang là khối gì: khối tạm kẹt lại, hay thứ khác như tuyết do người tuyết rải. */
		Map<String, Integer> khac() {
			Map<String, Integer> ra = new LinkedHashMap<>();
			duyet((o, m) -> {
				BlockState c = w.getBlockState(o);
				if (c != m) ra.merge(BuiltInRegistries.BLOCK.getKey(c.getBlock()).getPath(), 1, Integer::sum);
			});
			return ra;
		}

		/** Khối tạm ngang tầm thân gần hộp h nhất theo phương ngang, kèm số khối tạm cả sân. */
		String khoiTamGan(AABB h) {
			double[] gan = {Double.MAX_VALUE};
			int[] dem = {0};
			BlockPos[] o = {null};
			duyet((p, m) -> {
				if (!KhoiTam.la(w, p)) return;
				dem[0]++;
				if (p.getY() + 1 <= h.minY || p.getY() >= h.maxY) return;
				double d = Math.hypot(Math.max(0, Math.max(p.getX() - h.maxX, h.minX - p.getX() - 1)), Math.max(0, Math.max(p.getZ() - h.maxZ, h.minZ - p.getZ() - 1)));
				if (d >= gan[0]) return;
				gan[0] = d;
				o[0] = p;
			});
			if (o[0] == null) return dem[0] + " khoi tam tren san, khong khoi nao ngang tam than";
			return "khoi tam ngang tam than gan nhat ho " + so(gan[0]) + " khoi (" + BuiltInRegistries.BLOCK.getKey(w.getBlockState(o[0]).getBlock()).getPath() + " o " + (o[0].getX() - goc.getX()) + " " + (o[0].getY() - goc.getY()) + " " + (o[0].getZ() - goc.getZ())
				+ " tinh tu giua san), ca san " + dem[0] + " khoi tam";
		}

		void traLai() {
			w.players().remove(a);
			TreoMay.ep(a.getUUID(), null);
			if (daDung) duyet((o, m) -> {
				BlockState ve = cu.getOrDefault(o, Blocks.AIR.defaultBlockState());
				if (w.getBlockState(o) != ve) w.setBlock(o, ve, 2 | 16);
			});
			daDung = false;
			nap(false);
		}

		AABB hop() {
			return new AABB(goc).inflate(48);
		}
	}

	// ---------- Ca ----------
	private record Buoc(String ten, int han, boolean batBuoc, BooleanSupplier xong) {}

	/** Một việc trên một sân: các bước nối nhau, bước không phải chờ thì đi luôn trong tick. Hỏng giữa chừng vẫn dọn sân rồi nhường chỗ. */
	private static final class Ca {
		final String ten;
		final Khung k;
		private final Consumer<Ca> soan;
		private final Deque<Buoc> buoc = new ArrayDeque<>();
		/** Bước được thêm trong lúc một bước đang chạy: chen ngay sau bước ấy. */
		private final List<Buoc> moi = new ArrayList<>();
		/** Cần hai người giả của Carpet: mỗi lúc chỉ một ca như vậy được chạy. */
		boolean canNguoi;
		boolean canNuoc;
		San o;
		ServerLevel w;
		ThuBoss.Nguoi a;
		@Nullable Tran t;
		private final List<Runnable> don = new ArrayList<>();
		private int cho;
		int tuoi;
		int lan;
		boolean ha;
		Set<UUID> cong = Set.of();
		int soChieu;
		/** Số chiêu có đánh trúng người, và số chiêu không đo được vì việc nền của chiêu trước còn gây sát thương được. */
		int coTrung;
		int khongDo;
		/** Lúc ép chiêu thì sân không còn việc nền nào: đòn đầu tiên chắc chắn là của chiêu ấy. */
		private boolean sach;
		int vatNhieu;
		int linhNhieu;
		final List<String> keoDai = new ArrayList<>();
		final List<String> som = new ArrayList<>();

		Ca(Khung k, String ten, Consumer<Ca> soan) {
			this.k = k;
			this.ten = ten;
			this.soan = soan;
		}

		Ca nguoi() {
			canNguoi = true;
			return this;
		}

		Ca nuoc(boolean co) {
			canNuoc = co;
			return this;
		}

		void nhanSan(San s) {
			o = s;
			w = s.w;
			a = s.a;
			if (canNuoc) {
				o.nuoc = true;
				o.soat(true);
			}
			lam(() -> soan.accept(this));
			buoc.addAll(moi);
			moi.clear();
		}

		// ----- soạn bước -----
		void lam(BaiThu2.Viec v) {
			doi("", 1, () -> {
				try {
					v.chay();
				} catch (RuntimeException e) {
					throw e;
				} catch (Exception e) {
					throw new IllegalStateException(e);
				}
				return true;
			});
		}

		void nghi(int tick) {
			int[] i = {0};
			doi("nghi", tick + 2, () -> i[0]++ >= tick);
		}

		/** Quá han tick thì ca hỏng. */
		void doi(String y, int han, BooleanSupplier xong) {
			moi.add(new Buoc(y, han, true, xong));
		}

		/** Quá han tick thì thôi, đi tiếp. */
		void thu(int han, BooleanSupplier xong) {
			moi.add(new Buoc("", han, false, xong));
		}

		void sauCung(Runnable r) {
			don.add(r);
		}

		void kiem(String y, boolean dung, Object thay) {
			k.b.kiem(ten + ": " + y, dung, thay);
		}

		/** true: ca đã xong và sân đã dọn. */
		boolean nhip() {
			tuoi++;
			try {
				for (int i = 0; i < 40 && !buoc.isEmpty(); i++) {
					Buoc x = buoc.peek();
					if (!x.xong.getAsBoolean()) {
						if (++cho < x.han) return false;
						if (x.batBuoc) {
							kiem("qua han " + x.han + " tick: " + x.ten, false, taTran());
							buoc.clear();
							break;
						}
					}
					cho = 0;
					buoc.poll();
					for (int m = moi.size() - 1; m >= 0; m--) buoc.addFirst(moi.get(m));
					moi.clear();
				}
				if (!buoc.isEmpty()) return false;
			} catch (RuntimeException | LinkageError e) {
				kiem("nem loi", false, e);
				Khoi2.LOG.error("[Thu] ca {} dung giua chung", ten, e);
			}
			donDep();
			return true;
		}

		void donDep() {
			buoc.clear();
			moi.clear();
			for (Runnable r : don) {
				try {
					r.run();
				} catch (RuntimeException | LinkageError e) {
					Khoi2.LOG.error("[Thu] ca {} don loi", ten, e);
				}
			}
			don.clear();
			if (t != null && !t.xong) t.ketThuc();
			ra(a);
			a.tin.clear();
			quenNo(a.getUUID());
			o.nuoc = false;
			if (o.tamNap()) {
				for (Entity e : w.getEntitiesOfClass(Entity.class, o.hop(), x -> !(x instanceof Player))) e.discard();
				o.soat(true);
			}
		}

		private String taTran() {
			return t == null ? "chua co tran" : t.loai.ma + " gd " + t.gd + "/" + t.loai.soGd + ", xong " + t.xong + ", mau " + so(t.tyLeMau() * 100) + " %, chieu "
				+ (t.chieuDang == null ? "khong" : t.chieuDang.ten() + " tick " + t.tDang) + ", an " + t.dangAn() + ", choang " + t.choang + ", tho " + t.choangTho + ", gan " + t.gan.size();
		}

		// ----- người và boss -----
		void vao(ThuBoss.Nguoi n, Vec3 cho) {
			n.setPos(cho);
			n.setDeltaMovement(Vec3.ZERO);
			n.quen();
			TreoMay.ep(n.getUUID(), false);
			if (!w.players().contains(n)) w.players().add(n);
		}

		/** Ra khỏi trận như người vừa thoát: không còn trong danh sách của thế giới và ở rất xa. */
		void ra(ThuBoss.Nguoi n) {
			w.players().remove(n);
			n.setPos(o.giua.add(0, 0, -2000));
		}

		Vec3 nha(LoaiBoss l) {
			return l.kieu == LoaiBoss.Kieu.BOI ? o.giua.add(0, 4, 0) : o.giua;
		}

		/** Gọi qua Noi.boss như lệnh, cơ chế và raid gọi. */
		void goi(String ma, @Nullable UUID raid) {
			Vec3 cho = nha(LoaiBoss.theoMa(ma));
			lan = 0;
			ha = false;
			cong = Set.of();
			boolean duoc = Noi.boss.goi(ma, w, cho, 1, 1, raid, (h, c) -> {
				lan++;
				ha = h;
				cong = c;
			});
			nhanTran(cho);
			if (!duoc || t == null) throw new IllegalStateException("Noi.boss khong goi duoc " + ma);
		}

		/** Không ra chiêu, không chém: để bài thử tự ép từng thứ một. */
		void nhanTran(Vec3 cho) {
			t = null;
			for (Tran x : SoTran.dang.values()) if (x.w == w && x.nha.equals(cho)) t = x;
			if (t == null) return;
			t.thu = true;
			t.khongChem = true;
			t.batTu = 0;
		}

		/** Cùng con boss ấy nhưng bỏ cách phá và luật sân, để vật còn sót chỉ có thể là của khuôn chiêu. */
		void goiTron(String ma) {
			JsonObject c = Kho2.mot("boss", ma).deepCopy();
			c.addProperty("ma", "thu1_" + ma);
			c.remove("cach_pha");
			c.remove("luat_san");
			LoaiBoss l = DlNap.dung(c);
			Tran.moi(l, w, nha(l), x -> {
				x.raid = true;
				x.khongQua = true;
			});
			nhanTran(nha(l));
			if (t == null) throw new IllegalStateException("khong dung duoc boss " + ma);
		}

		private boolean ranhTay() {
			return t.xong || t.boss != null && !t.gan.isEmpty() && t.dang == null && !t.dangChoang() && t.choangTho == 0 && !t.dangAn();
		}

		private void datCho() {
			Vec3 n = t.nha;
			t.boss.teleportTo(n.x, n.y + (t.loai.kieu == LoaiBoss.Kieu.BAY ? 7 : 0), n.z);
			t.boss.getNavigation().stop();
			vao(a, n.add(6, 0, 0));
			t.muc = a;
		}

		/** Ép một chiêu, chưa chờ nó xong. */
		void raChieu(Chieu c) {
			doi("ranh tay truoc chieu " + c.ten(), 600, this::ranhTay);
			thu(200, () -> t.xong || t.ranh());
			lam(() -> {
				if (t.xong) throw new IllegalStateException("tran da het truoc chieu " + c.ten());
				datCho();
				t.batTu = 0;
				int truoc = t.demChieu;
				sach = t.ranh();
				t.raChieu(c);
				if (t.demChieu == truoc) throw new IllegalStateException("khong ep duoc chieu " + c.ten());
				soChieu++;
			});
		}

		void tronChieu(Chieu c) {
			raChieu(c);
			thu(900, () -> {
				vatNhieu = Math.max(vatNhieu, vatSot());
				linhNhieu = Math.max(linhNhieu, linhDangSong());
				return t.xong || t.dang == null || t.chieuDang != c;
			});
			lam(() -> {
				if (!t.xong && t.dang != null && t.chieuDang == c) {
					keoDai.add(c.ten() + " tick " + t.tDang);
					t.cat();
				}
				if (t.baoNgan >= 0 && t.baoNgan < t.baoItNhat()) som.add(c.ten() + " chi bao " + t.baoNgan + " tick");
				if (t.tTrung < 0) return;
				coTrung++;
				if (!sach) khongDo++;
				else if (t.tTrung - 1 < t.baoItNhat()) som.add(c.ten() + " tick " + (t.tTrung - 1)); // lúc đánh thì tDang đã sang tick kế
			});
		}

		/** Đánh cho qua giai đoạn gd; giai đoạn cuối thì đánh tới chết. Máu đặt sẵn sát mốc, nhát đánh là đòn thật của p. */
		void danhQua(ServerPlayer p, int gd) {
			doi("danh qua giai doan " + gd, 300, () -> danhMot(p, gd));
		}

		boolean danhMot(ServerPlayer p, int gd) {
			if (t.xong || t.gd > gd) return true;
			if (t.boss == null || t.dangAn()) return false;
			t.batTu = 0;
			t.khienLinh = 0;
			t.phanDon(0);
			float toiDa = t.boss.getMaxHealth();
			t.boss.setHealth(Math.max(1, toiDa * (t.loai.nguong(gd) + 0.01f)));
			GayDon.don(p, t.boss, toiDa * 0.06);
			return t.xong || t.gd > gd;
		}

		/** Gọi trong một bước: xếp ngay sau nó các lượt đánh từ giai đoạn đang đứng tới chết. */
		void haBoss(ServerPlayer p) {
			for (int g = t.gd; g <= t.loai.soGd; g++) danhQua(p, g);
		}

		// ----- đo -----
		/** Vật trưng bày của trận còn trong 48 khối, không tính trang sức boss đang đeo. */
		int vatSot() {
			return w.getEntitiesOfClass(Entity.class, o.hop(), e -> e.entityTags().contains(DqBoss.VAT) && (t == null || t.xong || t.boss == null || e.getVehicle() != t.boss)).size();
		}

		/** Đếm trong thế giới chứ không hỏi sổ của trận: con đã ra khỏi sổ mà còn đứng đó vẫn thấy. */
		private int linhDangSong() {
			return w.getEntitiesOfClass(Entity.class, o.hop(), e -> e.isAlive() && e.entityTags().contains(DqBoss.LINH)).size();
		}

		/** Lính của trận và boss còn sống; xác boss đang ngã thì chưa tính. */
		int linhSot() {
			return w.getEntitiesOfClass(Entity.class, o.hop(), e -> e.entityTags().contains(DqBoss.LINH) || e.isAlive() && e.entityTags().contains(DqBoss.THE)).size();
		}
	}

	private static void quenNo(UUID u) {
		if (SoTG.so("boss_goi").remove(u.toString()) != null) SoTG.ghi("boss_goi");
	}

	// ---------- Khung của cả bài ----------
	private static final class Khung {
		/** Hết ngần này tick thì không mở ca mới nữa, để cả bài dưới mười phút. */
		private static final int HAN_MO = 7200;
		private static final String NA = "ThuBoss1A", NB = "ThuBoss1B";
		final BaiThu2.Bai b;
		private final ServerLevel w;
		private final List<San> san = new ArrayList<>();
		private final Deque<Ca> hang = new ArrayDeque<>();
		private final NgheLog nghe = new NgheLog();
		/** Chỗ hai người giả đứng lúc mới vào: hết ca thì về đó, kẻo boss của ca sau trên sân ấy nhắm nhầm họ. */
		private final Map<String, Vec3> choDau = new HashMap<>();
		private int conMo;

		Khung(BaiThu2.Bai b) {
			this.b = b;
			w = b.s.overworld();
			for (int i = 0; i < LO; i++) san.add(new San(w, i));
		}

		void motLo(int lo) {
			mo();
			b.lam(() -> quet(lo));
			chay(HAN_MO);
			b.lam(this::kiemLog);
		}

		void tronBai() {
			mo();
			b.don(() -> donHoSo());
			b.goiNguoi(NA);
			b.goiNguoi(NB);
			b.lam(() -> {
				for (String n : List.of(NA, NB)) chuanBi(b.nguoi(n));
				dong1();
				quet(1);
				dong5();
				dong6toi8();
				dong3();
				dong12();
				dong13va14();
			});
			chay(HAN_MO);
			// loài quái 2.0 làm lính chỉ ra khi nd.quai bật, mà chúng lại vào sổ sau khi đã thả: bật riêng cho lượt đo lính
			boolean[] quai = {false};
			b.lam(() -> {
				quai[0] = Bat.co("nd.quai");
				b.don(() -> CongTac.dat("nd.quai", quai[0]));
				CongTac.dat("nd.quai", true);
				dongLinh();
			});
			chay(HAN_MO);
			b.lam(() -> CongTac.dat("nd.quai", quai[0]));
			b.lam(() -> {
				donHoSo();
				for (String n : List.of(NA, NB)) b.lenh("player " + n + " kill"); // người giả thật giữ chunk quanh mình: phải ra trước lượt gỡ nạp
			});
			b.doi("hai nguoi gia ra", 200, () -> b.nguoi(NA) == null && b.nguoi(NB) == null);
			b.lam(() -> {
				CauHinh.hoiMauSauGiay = 1;
				dong4("bai_trieu_trieu_de", "cot_sup", 1, LsCotSup.CAO);
				dong4("bai_trieu_trinh_sat", "goc_khuat", 0, LsGocKhuat.RONG * LsGocKhuat.CAO);
				boQua("1A-4", "phan tat mo server giua tran: mot bai khong tu tat server duoc, thu tay bang cach tat may giua tran cua bai_trieu_trieu_de roi mo lai");
				dong9();
			});
			chay(HAN_MO);
			b.lam(this::dong11);
			chay(HAN_MO);
			b.lam(this::dong10);
			chay(HAN_MO);
			b.lam(() -> {
				boQua("1A-11", "phan nguoi choi doc duoc tin bao: tin di thang toi may khach cua nguoi that, may chu khong nghe lai duoc, nhin bang mat");
				boQua("1A-12", "phan chay tron bo 12 boss goc: dai khoang 20 phut va tu in dong tong ket, chay rieng bang lenh dqboss-tukiem");
				Khoi2.LOG.info("[Thu] GHI CHU 1A-2: bai nay chi quet lo 1; chay them dq20-thu-boss-1-lo-02 toi lo-{} cho du {} boss", soLo(Kho2.tatCa("boss").size(), LO), Kho2.tatCa("boss").size());
				kiemLog();
			});
		}

		private static void boQua(String dong, String ly) {
			Khoi2.LOG.info("[Thu] BO QUA {}: {}", dong, ly);
		}

		private void kiemLog() {
			b.kiem("1A-2 nhat ky khong co loi giua tran", nghe.loi.isEmpty(), nghe.loi.size() + " dong " + nghe.loi.stream().distinct().limit(6).toList());
		}

		/** Bật công tắc, nghe nhật ký, dựng mười sân. Phần dọn được hẹn trước khi đổi bất cứ thứ gì. */
		private void mo() {
			boolean suat = Bat.co("suattai"), nd = Bat.co("nd");
			int tran = CauHinh.toiDaTran, hoi = CauHinh.hoiMauSauGiay, tan = CauHinh.bienMatSauGiay;
			Difficulty kho = w.getDifficulty();
			boolean[] boss = {false};
			for (San s : san) {
				b.don(() -> {
					if (s.ca != null) s.ca.donDep();
				});
				b.don(s::traLai);
			}
			b.don(() -> {
				CauHinh.toiDaTran = tran;
				CauHinh.hoiMauSauGiay = hoi;
				CauHinh.bienMatSauGiay = tan;
				CongTac.dat("nd.boss", boss[0]);
				CongTac.dat("nd", nd);
				if (suat) CongTac.dat("suattai", true);
				if (kho == Difficulty.PEACEFUL) b.lenh("difficulty peaceful");
				((Logger) LogManager.getRootLogger()).removeAppender(nghe);
				nghe.stop();
			});
			CongTac.dat("nd", true); // cha tắt thì con luôn đọc ra tắt: bật cha rồi mới biết con đang thế nào
			boss[0] = Bat.co("nd.boss");
			CongTac.dat("nd.boss", true);
			if (suat) CongTac.dat("suattai", false);
			if (kho == Difficulty.PEACEFUL) b.lenh("difficulty normal");
			CauHinh.toiDaTran = 40;
			nghe.start();
			((Logger) LogManager.getRootLogger()).addAppender(nghe);
			b.lam(() -> { // hai lớp này chỉ ghi mỗi lỗi một lần mỗi phiên máy: quên đi để lượt này thấy lại
				for (Class<?> c : List.of(DlChieu.class, DlTran.class)) ((Collection<?>) tinh(c, "DA_BAO")).clear();
				san.forEach(s -> s.nap(true));
			});
			b.doi("nap chunk cho muoi san", 3000, () -> san.stream().allMatch(San::daNap));
			for (San s : san) b.lam(s::dung);
		}

		private void chay(int han) {
			b.lam(() -> conMo = han);
			b.doi("cac ca chay xong", han + 4000, () -> {
				if (conMo-- == 0 && !hang.isEmpty()) {
					b.kiem("het gio, con ca chua chay", false, hang.size() + " ca: " + hang.stream().map(c -> c.ten).limit(20).toList());
					hang.clear();
				}
				boolean ban = false;
				for (San s : san) {
					if (s.ca == null) moCa(s);
					if (s.ca != null && s.ca.nhip()) s.ca = null;
					ban |= s.ca != null;
				}
				return !ban && hang.isEmpty();
			});
		}

		private void moCa(San s) {
			boolean coNguoi = san.stream().anyMatch(x -> x.ca != null && x.ca.canNguoi);
			for (Ca c : hang) {
				if (c.canNguoi && coNguoi) continue;
				hang.remove(c);
				s.ca = c;
				c.nhanSan(s);
				return;
			}
		}

		private Ca them(String ten, Consumer<Ca> soan) {
			Ca c = new Ca(this, ten, soan);
			hang.add(c);
			return c;
		}

		private static boolean boi(String ma) {
			LoaiBoss l = LoaiBoss.theoMa(ma);
			return l != null && l.kieu == LoaiBoss.Kieu.BOI;
		}

		// ----- hồ sơ của hai người giả thật -----
		private static Object tinh(Class<?> lop, String ten) throws ReflectiveOperationException {
			Field f = lop.getDeclaredField(ten);
			f.setAccessible(true);
			return f.get(null);
		}

		private void chuanBi(ServerPlayer p) throws ReflectiveOperationException {
			xoaHoSo(p);
			choDau.put(p.getGameProfile().name(), p.position());
			p.setGameMode(GameType.SURVIVAL);
			p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 20 * 1200, 4, false, false));
			TreoMay.ep(p.getUUID(), false);
		}

		private static void xoaHoSo(ServerPlayer p) throws ReflectiveOperationException {
			((AttachmentTarget) p).removeAttached((AttachmentType<?>) tinh(HoSo.class, "LOAI"));
			p.getInventory().clearContent();
			quenNo(p.getUUID());
			if (SoTG.so("qua").remove(p.getUUID().toString()) != null) SoTG.ghi("qua");
		}

		private void donHoSo() throws ReflectiveOperationException {
			Map<?, ?> bang = (Map<?, ?>) tinh(HoSo.class, "BANG");
			for (String n : List.of(NA, NB)) {
				ServerPlayer p = b.nguoi(n);
				if (p == null) continue;
				UUID u = p.getUUID();
				p.removeAllEffects();
				xoaHoSo(p);
				TreoMay.ep(u, null);
				Nhip2.sau(60, () -> bang.remove(u)); // lúc thoát hồ sơ còn ghi thêm một dòng tóm tắt
			}
		}

		// ---------- Dòng 1 ----------
		private void dong1() {
			int tep = Kho2.tatCa("boss").size(), nap = RaidApi.maDuLieu().size();
			List<String> hong = Khoi2.HONG.keySet().stream().filter(x -> x.startsWith("boss") || x.startsWith("dqboss.") || x.startsWith("lop cua dangky/boss")).toList();
			b.kiem("1A-1 nap du boss du lieu", tep >= 150 && nap == tep && hong.isEmpty(), "nap " + nap + "/" + tep + ", hong " + hong);
			List<String> khuon = Kho2.tatCa("modun").keySet().stream().filter(m -> DlChieu.khuon(m) == null).toList();
			b.kiem("1A-1 khuon chieu nao cung co lop", khuon.isEmpty(), Kho2.tatCa("modun").size() + " khuon, thieu " + khuon);
			List<String> thieu = new ArrayList<>();
			int tong = 0;
			for (LoaiBoss l : LoaiBoss.duLieu()) {
				int can = Json2.ds(Kho2.mot("boss", l.ma), "chieu").size();
				tong += l.chieu.size();
				if (l.chieu.size() != can) thieu.add(l.ma + " " + l.chieu.size() + "/" + can);
			}
			b.kiem("1A-1 khong boss nao mat chieu luc nap", thieu.isEmpty(), tong + " chieu, thieu " + thieu);
		}

		// ---------- Dòng 2 ----------
		private void quet(int lo) {
			for (String ma : lo(List.copyOf(Kho2.tatCa("boss").keySet()), lo, LO)) them("1A-2 " + ma, c -> {
				c.lam(() -> {
					c.vao(c.a, c.nha(LoaiBoss.theoMa(ma)).add(6, 0, 0));
					c.goi(ma, null);
				});
				c.nghi(12);
				c.lam(() -> tungChieu(c, 99, () -> ketQuet(c, () -> c.lan == 1 && c.ha && c.cong.contains(c.a.getUUID()), () -> "KhiXong " + c.lan + " lan, ha " + c.ha + ", du cong " + c.cong.size())));
			}).nuoc(boi(ma));
		}

		/** Mỗi giai đoạn ra lần lượt các chiêu mở ở giai đoạn ấy (nhiều nhất toiDa chiêu) rồi đánh sang giai đoạn sau, tới chết. */
		private static void tungChieu(Ca c, int toiDa, Runnable sau) {
			LoaiBoss l = c.t.loai;
			for (int gd = 1; gd <= l.soGd; gd++) {
				int g = gd;
				l.chieu.stream().filter(x -> x.gd() == g).limit(toiDa).forEach(c::tronChieu);
				c.danhQua(c.a, g);
				c.nghi(3);
			}
			c.nghi(25);
			c.lam(sau::run);
		}

		private static void ketQuet(Ca c, BooleanSupplier dung, Supplier<String> thay) {
			int[] o = c.o.soat(false);
			int vat = c.vatSot(), linh = c.linhSot();
			boolean tran = c.vatNhieu <= Tran.TRAN_TRANG_TRI + Tran.TRAN_BAO && c.linhNhieu <= 8;
			// đã siết: ô nào khác lúc trước trận cũng là hỏng, không chỉ ô còn trong sổ khối tạm (khối kẹt mất sổ thì sổ đọc ra 0)
			c.kiem("ra het chieu, ha duoc, don sach", c.t.xong && dung.getAsBoolean() && c.keoDai.isEmpty() && c.som.isEmpty() && tran && vat + linh + o[1] == 0 && o[0] == 0,
				c.soChieu + " chieu (" + c.coTrung + " co trung nguoi, " + c.khongDo + " khong do duoc luc bao), " + c.t.loai.soGd + " giai doan, " + thay.get() + ", vat nhieu nhat " + c.vatNhieu + ", linh " + c.linhNhieu + ", chieu keo dai " + c.keoDai + ", trung truoc khi bao du "
					+ c.som + ", sot " + vat + " vat " + linh + " linh " + o[1] + " khoi tam, o khac " + o[0] + (o[0] == 0 ? "" : " " + c.o.khac()) + ", " + c.tuoi + " tick");
		}

		// ---------- Dòng 3 ----------
		private void dong3() {
			Map<String, JsonObject> boss = Kho2.tatCa("boss");
			Kho2.tatCa("modun").forEach((khuon, khai) -> {
				ChonKhuon x = chonKhuon(khuon, boss);
				if (x == null) {
					boQua("1A-3 khuon " + khuon, "chua boss nao dung khuon nay");
					return;
				}
				int bao = Math.max(Json2.nguyen(khai, "bao", 24), Json2.nguyen(x.chieu, "bao", 0));
				them("1A-3 khuon " + khuon + " (" + x.boss + ")", c -> catChieu(c, x, bao, Json2.co(khai, "ngat", false))).nuoc(boi(x.boss));
			});
		}

		private static void catChieu(Ca c, ChonKhuon x, int bao, boolean ngat) {
			List<String> kq = new ArrayList<>(), hong = new ArrayList<>();
			c.goiTron(x.boss);
			String ten = Json2.chu(x.chieu, "ten", "");
			Chieu ch = c.t.loai.chieu.stream().filter(y -> y.ten().equals(ten)).findFirst().orElseThrow(() -> new IllegalStateException("boss khong co chieu " + ten));
			c.vao(c.a, c.t.nha.add(6, 0, 0));
			c.nghi(12);
			c.raChieu(ch);
			c.thu(400, () -> c.t.dang == null || c.t.tDang >= x.lech + bao / 2);
			ghiLuc(c, "bao", kq);
			c.danhQua(c.a, 1);
			soatCat(c, "doi giai doan luc bao", kq, hong);
			if (ngat) {
				c.raChieu(ch);
				c.thu(40, () -> c.t.dang == null || c.t.tDang >= 6);
				c.lam(() -> {
					if (!c.t.ngatChieu()) hong.add("khong ngat duoc o tick " + c.t.tDang);
				});
				soatCat(c, "bi ngat", kq, hong);
			}
			BooleanSupplier giuaDon = () -> c.t.dang == null || c.t.tTrung >= 0 || c.t.tDang >= x.lech + bao + 8;
			c.raChieu(ch);
			c.thu(600, giuaDon);
			ghiLuc(c, "don", kq);
			c.lam(() -> c.ra(c.a));
			soatCat(c, "nguoi thoat giua don", kq, hong);
			c.lam(() -> c.vao(c.a, c.t.nha.add(6, 0, 0)));
			c.nghi(12);
			c.raChieu(ch);
			c.thu(600, giuaDon);
			ghiLuc(c, "don", kq);
			c.doi("giet boss giua don", 300, () -> {
				c.t.gd = c.t.loai.soGd;
				return c.danhMot(c.a, c.t.gd);
			});
			c.nghi(20);
			c.lam(() -> {
				int vat = c.vatSot(), linh = c.linhSot();
				int[] o = c.o.soat(false);
				kq.add("giet boss: " + vat + " vat " + linh + " linh " + o[1] + " khoi, o khac " + o[0] + (o[0] == 0 ? "" : " " + c.o.khac()));
				if (vat + linh + o[1] > 0 || o[0] != 0) hong.add("giet boss"); // đã siết: mọi ô phải về như trước trận
				c.kiem("cat giua chung van sach", hong.isEmpty(), kq + (hong.isEmpty() ? "" : ", hong o " + hong));
			});
		}

		private static void ghiLuc(Ca c, String luc, List<String> kq) {
			c.lam(() -> kq.add("cat luc " + luc + (c.t.dang == null ? c.t.ranh() ? " (chieu da tu het)" : " (chieu da sang viec nen)" : " o tick " + c.t.tDang)));
		}

		/** Hai mươi tick sau khi cắt. Khuôn có phần sống riêng trên sân (hộ vệ, mầm, đạn đang bay) thì theo mã nó còn chạy nốt: đợi hết rồi mới xét. */
		private static void soatCat(Ca c, String luc, List<String> kq, List<String> hong) {
			int[] them = {0};
			c.nghi(20);
			c.thu(700, () -> {
				if (c.t.ranh() || c.vatSot() == 0 && c.o.soat(false)[1] == 0) return true;
				them[0]++;
				return false;
			});
			c.lam(() -> {
				int vat = c.vatSot(), khoi = c.o.soat(false)[1];
				kq.add(luc + ": " + vat + " vat " + khoi + " khoi" + (them[0] > 0 ? " (phan song rieng chay not " + them[0] + " tick)" : ""));
				if (vat + khoi > 0 || c.t.dang != null || c.t.dangAn()) hong.add(luc);
			});
		}

		// ---------- Dòng 4 ----------
		/** thu: luật sân đứng thứ mấy trong tệp boss; khoiMoi: một cột hay một bức tường có bao nhiêu khối. */
		private void dong4(String ma, String luat, int thu, int khoiMoi) {
			int toiDa = khoiMoi * Json2.nguyen(Json2.ds(Kho2.mot("boss", ma), "luat_san").get(thu).getAsJsonObject("so"), "so", 6);
			them("1A-4 " + ma, c -> {
				int[] khoi = new int[3];
				c.vao(c.a, c.o.giua.add(6, 0, 0));
				c.goi(ma, null);
				c.nghi(12);
				if (thu > 0) c.lam(() -> DlTran.doiLuatSan(c.t, thu));
				c.doi(luat + " dung khoi", 300, () -> c.o.soat(false)[1] > 0);
				c.nghi(10);
				c.lam(() -> {
					khoi[0] = c.o.soat(false)[1];
					c.ra(c.a);
					c.o.nap(false);
				});
				c.sauCung(() -> c.o.nap(true));
				c.doi("chunk go nap", 1600, () -> c.t.boss == null);
				c.nghi(40);
				c.lam(() -> c.o.nap(true));
				c.doi("chunk nap lai", 1200, c.o::daNap);
				c.nghi(5);
				c.lam(() -> {
					int[] o = c.o.soat(false);
					khoi[1] = o[1];
					int vat = c.vatSot();
					c.kiem(luat + " khong sot sau khi go nap", khoi[0] > 0 && o[0] == 0 && vat == 0, "truoc " + khoi[0] + " khoi, sau " + o[1] + " khoi tam, " + o[0] + " o khac, " + vat + " vat mo coi");
					c.vao(c.a, c.o.giua.add(6, 0, 0));
				});
				c.doi("boss co lai", 400, () -> c.t.boss != null);
				c.doi(luat + " dung lai", 300, () -> c.o.soat(false)[1] > 0);
				c.nghi(130); // quá một nhịp thử lại của luật sân: dựng hai lần thì lúc này đã thấy
				c.lam(() -> {
					khoi[2] = c.o.soat(false)[1];
					int[] dang = DlTran.dem(c.t);
					c.kiem(luat + " dung lai dung mot lan", dang[1] == 1 && khoi[2] > 0 && khoi[2] <= toiDa, "luat dang chay " + dang[1] + ", khoi " + khoi[0] + " roi " + khoi[2] + ", du bo la " + toiDa);
					c.t.ketThuc();
				});
				c.nghi(3);
				c.lam(() -> {
					int[] o = c.o.soat(false);
					// đã siết: mọi ô phải về như trước trận
					c.kiem(luat + " het tran thi tra het khoi", o[1] == 0 && o[0] == 0, o[1] + " khoi tam, " + o[0] + " o khac" + (o[0] == 0 ? "" : " " + c.o.khac()));
				});
			});
		}

		// ---------- Dòng 5 ----------
		private void dong5() {
			them("1A-5 nui_bang_kho_tu", c -> {
				int[] khoi = {0};
				c.goiTron("nui_bang_kho_tu");
				c.vao(c.a, c.t.nha.add(6, 0, 0));
				c.nghi(12);
				c.raChieu(chieu(c, "cuong_phong"));
				c.doi("vach moc len", 40, () -> (khoi[0] = c.o.soat(false)[1]) > 0);
				c.nghi(10);
				c.doi("giet boss giua chieu", 100, () -> {
					c.t.gd = c.t.loai.soGd;
					return c.danhMot(c.a, c.t.gd);
				});
				c.lam(() -> {
					int[] o = c.o.soat(false);
					c.kiem("hai vach mat ngay trong tick boss chet", khoi[0] == 12 && o[0] == 0, "vach " + khoi[0] + " khoi (hai vach la 12), sau khi giet con " + o[1] + ", o chua ve khoi cu " + o[0]);
				});
			});
			them("1A-5 nether_ky_si_dung_nham", c -> {
				c.goiTron("nether_ky_si_dung_nham");
				c.vao(c.a, c.t.nha.add(6, 0, 0));
				c.nghi(12);
				c.raChieu(chieu(c, "lua_nuoc"));
				c.nghi(5);
				c.lam(() -> {
					Map<String, Integer> dem = new LinkedHashMap<>();
					for (Entity e : c.w.getEntitiesOfClass(Entity.class, c.o.hop(), x -> x.getType() == EntityTypes.BLOCK_DISPLAY && x.entityTags().contains(DqBoss.VAT) && x.getVehicle() != c.t.boss)) {
						TagValueOutput ra = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, c.w.registryAccess());
						e.saveWithoutId(ra);
						// trạng thái mặc định được ghi thành chuỗi tên khối, không phải bảng: đọc bằng đúng bộ mã của game
						var khoi = ra.buildResult().read("block_state", BlockState.CODEC);
						dem.merge(khoi.map(s -> BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString()).orElse("khong doc duoc block_state"), 1, Integer::sum);
					}
					int nong = dem.getOrDefault("minecraft:magma_block", 0), lanh = dem.getOrDefault("minecraft:blue_ice", 0), tong = dem.values().stream().mapToInt(x -> x).sum();
					c.kiem("be mang dung khoi", nong >= 2 && nong == lanh && nong + lanh == tong, dem);
				});
			});
		}

		/** Chiêu của boss đang đánh dùng đúng khuôn này; tên boss có thể mang tiền tố của bài thử. */
		private static Chieu chieu(Ca c, String khuon) {
			for (JsonObject x : Json2.ds(Kho2.mot("boss", c.t.loai.ma.replace("thu1_", "")), "chieu")) {
				if (khuon.equals(Json2.chu(x, "modun", ""))) for (Chieu y : c.t.loai.chieu) if (y.ten().equals(Json2.chu(x, "ten", ""))) return y;
			}
			throw new IllegalStateException(c.t.loai.ma + " khong co khuon " + khuon);
		}

		// ---------- Dòng 6, 7, 8 ----------
		private void dong6toi8() {
			haHaiLan("1A-6", "bai_trieu_trinh_sat", null);
			haHaiLan("1A-7", "nether_ky_si_dung_nham", UUID.randomUUID());
			dong8("nui_bang_kho_tu");
		}

		private static Map<String, Long> kho(ServerPlayer p) {
			Map<String, Long> ra = new LinkedHashMap<>();
			for (String nl : Kho2.mot("bang", "nguyenlieu").getAsJsonObject("muc").keySet()) ra.put(nl, NguyenLieu.co(p, nl));
			return ra;
		}

		private static int soMon(ServerPlayer p) {
			int n = 0;
			for (int i = 0; i < p.getInventory().getContainerSize(); i++) n += p.getInventory().getItem(i).getCount();
			return n;
		}

		private static void dua(ServerPlayer p, San o, double lech) {
			p.teleportTo(o.giua.x + lech, o.giua.y, o.giua.z);
		}

		private void veChoDau() {
			choDau.forEach((n, cho) -> {
				if (b.nguoi(n) instanceof ServerPlayer p) p.teleportTo(cho.x, cho.y, cho.z);
			});
		}

		/** Hạ cùng một con hai lần rồi so hồ sơ. raid khác null: chỉ được đúng một Vật Chứng ở lần đầu. */
		private void haHaiLan(String dong, String ma, @Nullable UUID raid) {
			them(dong + " " + ma, c -> {
				ServerPlayer p = b.nguoi(NA);
				Map<String, Long> truoc = new HashMap<>();
				int[] mon = {0};
				c.sauCung(this::veChoDau);
				dua(p, c.o, 6);
				c.nghi(12);
				for (int i = 1; i <= 2; i++) {
					int lan = i;
					c.lam(() -> c.goi(ma, raid));
					c.nghi(25);
					c.lam(() -> {
						truoc.putAll(kho(p));
						mon[0] = soMon(p);
						c.haBoss(p);
					});
					c.doi("KhiXong", 40, () -> c.lan > 0);
					c.nghi(12);
					c.lam(() -> xetThuong(c, p, ma, truoc, soMon(p) - mon[0], lan, raid != null));
				}
			}).nguoi();
		}

		private static void xetThuong(Ca c, ServerPlayer p, String ma, Map<String, Long> truoc, int themMon, int lan, boolean raid) {
			Map<String, Long> them = kho(p);
			them.replaceAll((nl, n) -> n - truoc.getOrDefault(nl, 0L));
			long vat = them.getOrDefault("vat_chung", 0L), ha = HoSo.docSo(p, Mon2.khoa("boss2." + ma));
			them.values().removeIf(n -> n == 0);
			boolean dung;
			if (raid) dung = themMon == 0 && them.keySet().stream().allMatch(nl -> nl.equals("vat_chung"));
			else {
				double he = NguyenLieu.heSo(p);
				dung = DlThuong.docThuong(Kho2.mot("boss", ma)).entrySet().stream().allMatch(e -> them.getOrDefault(e.getKey(), 0L) >= (long) (e.getValue() * he));
			}
			c.kiem("lan ha " + lan + (raid ? " trong raid: chi Vat Chung lan dau" : ": du nguyen lieu, Vat Chung chi lan dau"),
				c.lan == 1 && c.ha && ha == lan && vat == (lan == 1 ? 1 : 0) && dung, "KhiXong " + c.lan + ", ho so ha " + ha + ", them " + them + ", mon them " + themMon);
		}

		/** Người giả của Carpet chết là thoát luôn, nên màn hình chết được dựng bằng cách giữ máu ở 0 đúng lúc trao thưởng rồi trả lại. */
		private void dong8(String ma) {
			Khoi2.LOG.info("[Thu] GHI CHU 1A-8: man hinh chet cua {} la mau 0 trong luc trao thuong, vi nguoi gia chet that thi thoat luon", NA);
			them("1A-8 " + ma, c -> {
				String khoa = Mon2.khoa("boss2." + ma);
				ServerPlayer p = b.nguoi(NA);
				UUID ua = p.getUUID(), ub = b.nguoi(NB).getUUID();
				long[] so = new long[3];
				boolean[] no = {false};
				c.sauCung(this::veChoDau);
				dua(p, c.o, 6);
				dua(b.nguoi(NB), c.o, -6);
				c.nghi(12);
				c.lam(() -> c.goi(ma, null));
				c.nghi(25);
				c.lam(() -> {
					so[0] = NguyenLieu.co(p, "vat_chung");
					c.t.batTu = 0;
					float dame = c.t.boss.getMaxHealth() * 0.3f;
					GayDon.don(p, c.t.boss, dame);
					GayDon.don(b.nguoi(NB), c.t.boss, dame);
					b.lenh("player " + NB + " kill");
				});
				c.doi(NB + " thoat", 100, () -> b.nguoi(NB) == null);
				c.lam(() -> c.haBoss(p));
				c.lam(() -> p.setHealth(0));
				c.sauCung(() -> {
					p.setHealth(p.getMaxHealth());
					p.deathTime = 0;
				});
				c.doi("KhiXong", 40, () -> c.lan > 0);
				c.lam(() -> {
					no[0] = c.cong.contains(ua) && c.cong.contains(ub) && SoTG.so("boss_goi").has(ua.toString()) && SoTG.so("boss_goi").has(ub.toString()) && HoSo.docSo(p, khoa) == 0;
					p.setHealth(p.getMaxHealth());
					p.deathTime = 0;
				});
				c.doi(NA + " duoc tra", 160, () -> {
					so[1]++;
					return HoSo.docSo(p, khoa) > 0;
				});
				c.lam(() -> b.lenh("player " + NB + " spawn"));
				c.doi(NB + " vao lai", 200, () -> b.nguoi(NB) != null);
				c.doi(NB + " duoc tra", 160, () -> {
					so[2]++;
					return HoSo.docSo(b.nguoi(NB), khoa) > 0;
				});
				c.nghi(210); // thêm hai lượt trả nợ nữa: trả hai lần thì lúc này đã thấy
				c.lam(() -> {
					ServerPlayer q = b.nguoi(NB);
					long va = NguyenLieu.co(p, "vat_chung") - so[0], vb = NguyenLieu.co(q, "vat_chung"), ha = HoSo.docSo(p, khoa), hb = HoSo.docSo(q, khoa);
					c.kiem("ghi no roi tra dung mot lan", no[0] && ha == 1 && hb == 1 && va == 1 && vb == 1 && !SoTG.so("boss_goi").has(ua.toString()) && !SoTG.so("boss_goi").has(ub.toString()),
						"luc nga ghi no ca hai " + no[0] + "; " + NA + " ha " + ha + " Vat Chung +" + va + " sau " + so[1] + " tick; " + NB + " ha " + hb + " Vat Chung +" + vb + " sau " + so[2] + " tick tu luc vao");
				});
			}).nguoi();
		}

		// ---------- Dòng 9 ----------
		private void dong9() {
			them("1A-9 bai_trieu_do_doc", c -> {
				ThuBoss.Nguoi xa = new ThuBoss.Nguoi(w, "ThuBoss1Xa");
				UUID u = xa.getUUID();
				c.sauCung(() -> {
					w.players().remove(xa);
					TreoMay.ep(u, null);
					quenNo(u);
				});
				float[] mau = {0, 0};
				c.vao(xa, c.o.giua.add(6, 0, 0));
				c.goi("bai_trieu_do_doc", null);
				c.nghi(40);
				c.lam(() -> {
					c.t.batTu = 0;
					GayDon.don(xa, c.t.boss, c.t.boss.getMaxHealth() * 0.3);
					mau[0] = c.t.tyLeMau();
					mau[1] = c.t.gop.getOrDefault(u, 0f);
					c.ra(xa);
				});
				c.doi("boss hoi day", 800, () -> c.t.gop.isEmpty() && c.t.tyLeMau() > 0.999f);
				c.lam(() -> c.vao(c.a, c.o.giua.add(6, 0, 0)));
				c.nghi(40);
				c.lam(() -> c.haBoss(c.a));
				c.doi("KhiXong", 40, () -> c.lan > 0);
				c.lam(() -> c.kiem("nguoi bo di khong duoc thuong", mau[0] < 1 && mau[1] > 0 && c.ha && c.cong.equals(Set.of(c.a.getUUID())) && !SoTG.so("boss_goi").has(u.toString()),
					"danh xuong con " + so(mau[0] * 100) + " %, da ghi cong " + so(mau[1]) + "; luc ha du cong " + c.cong.size() + " nguoi, co nguoi bo di " + c.cong.contains(u)));
			});
		}

		// ---------- Dòng 10, 11 ----------
		/** Gõ lệnh như quản trị đứng ở cho, trả lại chữ lệnh ấy in ra. */
		private String nghe(String lenh, Vec3 cho) {
			StringBuilder ra = new StringBuilder();
			b.s.getCommands().performPrefixedCommand(b.s.createCommandSourceStack().withLevel(w).withPosition(cho).withSource(new CommandSource() {
				@Override
				public void sendSystemMessage(Component c) {
					ra.append(c.getString()).append(' ');
				}

				@Override
				public boolean acceptsSuccess() {
					return true;
				}

				@Override
				public boolean acceptsFailure() {
					return true;
				}

				@Override
				public boolean shouldInformAdmins() {
					return false;
				}
			}), lenh);
			return ra.toString().strip();
		}

		private static int suat() {
			return SuatTai.soDangGiu(SuatTai.Loai.TRAN_BOSS);
		}

		private void dong10() {
			List<String> ma = LoaiBoss.duLieu().stream().filter(l -> l.kieu == LoaiBoss.Kieu.BO).map(l -> l.ma).limit(4).toList();
			them("1A-10", c -> {
				int truoc = suat();
				int[] xong = {0, 0};
				CauHinh.toiDaTran = 3;
				c.sauCung(() -> {
					CongTac.dat("nd.boss", true);
					for (Tran t : List.copyOf(SoTran.dang.values())) if (ma.contains(t.loai.ma)) t.ketThuc();
					for (San s : san) c.ra(s.a);
				});
				int duoc = 0;
				for (int i = 0; i < 3; i++) {
					c.vao(san.get(i).a, san.get(i).giua.add(6, 0, 0));
					if (Noi.boss.goi(ma.get(i), w, san.get(i).giua, 1, 1, null, (ha, cong) -> {
						xong[0]++;
						if (ha) xong[1]++;
					})) duoc++;
				}
				boolean thuTu = Noi.boss.goi(ma.get(3), w, san.get(3).giua, 1, 1, null, (ha, cong) -> {});
				String loi = nghe("dq20 boss " + ma.get(3), san.get(3).giua);
				c.kiem("ba tran la het suat, con thu tu bi tu choi", duoc == 3 && !thuTu && loi.contains("3 trận boss") && suat() == truoc + 3,
					"goi duoc " + duoc + ", con thu tu " + thuTu + ", the suat " + truoc + " roi " + suat() + ", lenh bao: " + loi);
				c.nghi(20);
				c.lam(() -> CongTac.dat("nd.boss", false));
				c.nghi(25);
				c.lam(() -> {
					int con = (int) SoTran.dang.values().stream().filter(t -> ma.contains(t.loai.ma)).count(), xac = 0;
					for (int i = 0; i < 3; i++) xac += w.getEntitiesOfClass(Entity.class, san.get(i).hop(), e -> e.entityTags().contains(DqBoss.THE) || e.entityTags().contains(DqBoss.VAT)).size();
					b.kiem("1A-11 tat nd.boss giua tran thi ca ba tran dung", xong[0] == 3 && xong[1] == 0 && con == 0 && xac == 0 && suat() == truoc,
						"KhiXong " + xong[0] + " lan (" + xong[1] + " lan ha), con " + con + " tran, " + xac + " thuc the, the suat " + suat() + " (luc dau " + truoc + ")");
				});
			});
		}

		private void dong11() {
			CauHinh.bienMatSauGiay = 10; // thật là 300 giây, rút ngắn để khỏi chờ
			them("1A-11 san vang", c -> {
				int truoc = suat();
				int[] dem = {0};
				c.vao(c.a, c.o.giua.add(6, 0, 0));
				c.goi("nui_bang_kho_tu", null);
				c.nghi(25);
				c.lam(() -> c.ra(c.a));
				c.doi("boss bo di", 500, () -> {
					dem[0]++;
					return c.lan > 0;
				});
				c.lam(() -> {
					c.kiem("vang nguoi qua han thi boss bo di", c.lan == 1 && !c.ha && c.t.xong && dem[0] >= 180 && suat() == truoc,
						"sau " + dem[0] + " tick (han 200), KhiXong " + c.lan + " lan, ha " + c.ha + ", the suat " + suat() + " (luc dau " + truoc + ")");
					c.o.nap(false);
				});
				c.sauCung(() -> c.o.nap(true));
				c.doi("chunk go nap", 1600, () -> !c.o.tamNap());
				c.nghi(5);
				c.lam(() -> c.o.nap(true));
				c.doi("chunk nap lai", 1200, c.o::daNap);
				c.nghi(10);
				c.lam(() -> c.kiem("nap lai chunk khong con xac boss", c.linhSot() + c.vatSot() == 0, c.linhSot() + " boss hoac linh, " + c.vatSot() + " vat"));
			});
		}

		// ---------- Dòng 12 ----------
		private void dong12() {
			for (LoaiBoss l : LoaiBoss.values()) them("1A-12 boss goc " + l.ma, c -> {
				RaidApi.Boss r = goiGoc(c, l, 6);
				c.nghi(12);
				c.lam(() -> tungChieu(c, 2, () -> ketQuet(c, r::biHa, () -> "ha " + r.biHa())));
			}).nuoc(l.kieu == LoaiBoss.Kieu.BOI);
		}

		private static RaidApi.Boss goiGoc(Ca c, LoaiBoss l, double xa) {
			Vec3 nha = c.nha(l);
			c.vao(c.a, nha.add(xa, 0, 0));
			RaidApi.Boss r = RaidApi.goiKhongQua(l.ma, c.w, nha, 1, 1, 1, "dq2.thu1");
			c.nhanTran(nha);
			if (r == null || c.t == null) throw new IllegalStateException("khong goi duoc " + l.ma);
			return r;
		}

		// ---------- Lính của trận boss dữ liệu ----------
		/** Runeforged không được gắn cấp quái lên lính: một boss gọi quái 2.0 làm lính, một boss gọi hộ vệ khiên bằng lính thường của trận. */
		private void dongLinh() {
			linhKhongCap("bai_trieu_gac_mat_hieu", "goi_linh", true);
			linhKhongCap("bai_trieu_do_doc", "he_khien", false);
		}

		/** Đo ngay tick thấy lính và 5 tick sau; thêm một lượt sau 12 tick chỉ để in, khi nhịp nửa giây của trận chắc chắn đã chạy. */
		private void linhKhongCap(String ma, String khuon, boolean quai2) {
			them("1A-13 linh " + ma, c -> {
				List<Mob> linh = new ArrayList<>();
				List<String> thay = new ArrayList<>(), hong = new ArrayList<>(), sau = new ArrayList<>();
				c.vao(c.a, c.o.giua.add(6, 0, 0));
				c.goi(ma, null);
				c.nghi(12);
				raLinh(c, khuon, quai2, linh, 4);
				c.lam(() -> doLinh("luc goi", linh, thay, hong));
				c.nghi(5);
				c.lam(() -> doLinh("sau 5 tick", linh, thay, hong));
				c.nghi(7);
				c.lam(() -> {
					doLinh("sau 12 tick", linh, thay, sau);
					boolean thuDuoc = linh.stream().anyMatch(m -> linhThuDuoc(m, quai2) && m.getAttribute(Attributes.ATTACK_DAMAGE) != null);
					c.kiem("linh khong mang cap quai", thuDuoc && hong.isEmpty(), linh.size() + " linh" + (thuDuoc ? "" : ", khong con nao la loai Runeforged gan cap" + (quai2 ? " thuoc quai 2.0" : ""))
						+ (hong.isEmpty() ? "" : ", hong o " + hong) + "; " + thay);
					c.t.ketThuc();
				});
			});
		}

		/** Ra chiêu cho tới khi có một con lính đáng đo. Loài lính quái 2.0 được bốc ngẫu nhiên: bốc trúng thân Runeforged không gắn cấp (sói) thì bỏ, ra lại. */
		private static void raLinh(Ca c, String khuon, boolean quai2, List<Mob> linh, int conLuot) {
			c.raChieu(chieu(c, khuon));
			c.doi("linh ra", 300, () -> {
				c.t.linh.values().stream().map(x -> x.m).filter(m -> !m.isRemoved()).forEach(linh::add);
				return !linh.isEmpty();
			});
			c.lam(() -> {
				if (conLuot <= 1 || linh.stream().anyMatch(m -> linhThuDuoc(m, quai2))) return;
				linh.forEach(Entity::discard);
				linh.clear();
				raLinh(c, khuon, quai2, linh, conLuot - 1);
			});
		}

		/** Runeforged chỉ gắn cấp cho Enemy; quai2: phải là con quái 2.0, không phải lính thường gọi thay. */
		private static boolean linhThuDuoc(Mob m, boolean quai2) {
			return m instanceof Enemy && (!quai2 || m.entityTags().stream().anyMatch(x -> x.startsWith("dq2.quai.")));
		}

		private static void doLinh(String luc, List<Mob> linh, List<String> thay, List<String> hong) {
			for (Mob m : linh) {
				String ten = EntityType.getKey(m.getType()).getPath() + m.entityTags().stream().filter(x -> x.startsWith("dq2.quai.")).map(x -> " " + x.substring(9)).findFirst().orElse("");
				thay.add(luc + " " + ten + ": getMaxHealth " + so(m.getMaxHealth()) + ", " + chiSo(m, Attributes.MAX_HEALTH, "mau", luc + " " + ten, hong)
					+ ", " + chiSo(m, Attributes.ATTACK_DAMAGE, "suc danh", luc + " " + ten, hong));
			}
		}

		/** Số gốc và số đang dùng. Hai số chỉ được lệch vì đồ đang cầm hay nết của mod; phần cộng nào khác thì vào hong. */
		private static String chiSo(Mob m, Holder<Attribute> a, String ten, String cua, List<String> hong) {
			AttributeInstance x = m.getAttribute(a);
			if (x == null) return ten + " khong co";
			List<String> cong = x.getModifiers().stream().map(y -> y.id().toString()).sorted().toList();
			String ra = ten + " base " + so(x.getBaseValue()) + " hien tai " + so(x.getValue()) + (cong.isEmpty() ? "" : " " + cong);
			if (!cong.stream().allMatch(DlThu2A::cuaGameHayMod) || cong.isEmpty() && x.getValue() != x.getBaseValue()) hong.add(cua + " " + ra);
			return ra;
		}

		// ---------- Dòng 13, 14 ----------
		/** Thân mà bảng 1A nêu đích danh ở dòng 13. */
		private static final Set<String> THAN_NEU = Set.of("skeleton_horse", "pufferfish", "turtle", "squid", "snow_golem", "sniffer", "ghast", "armadillo", "witch", "evoker", "illusioner", "breeze");

		private void dong13va14() {
			Map<String, LoaiBoss> than = new LinkedHashMap<>();
			for (LoaiBoss l : LoaiBoss.duLieu()) than.putIfAbsent(EntityType.getKey(l.than).getPath(), l);
			Set<String> khongDon = new LinkedHashSet<>(), vang = new LinkedHashSet<>(THAN_NEU);
			than.forEach((ten, l) -> {
				if (!DlNap.coDon(l.than)) khongDon.add(ten);
			});
			vang.removeAll(than.keySet());
			Khoi2.LOG.info("[Thu] GHI CHU 1A-13: theo ma, than khong co don goc la {}; bang neu ma khong boss nao dung: {}", khongDon, vang);
			than.forEach((ten, l) -> them("1A-14 than " + ten + " (" + l.ma + ")", c -> diToi(c, l, khongDon.contains(ten) || THAN_NEU.contains(ten) ? ten : null)).nuoc(l.kieu == LoaiBoss.Kieu.BOI));
		}

		/** Boss đứng ở cho thì: cách giữa sân bao nhiêu, chênh cao so với người, khối tạm nào sát thân nhất. cho null là chỗ đang đứng. */
		private static String choKet(Ca c, @Nullable Vec3 cho) {
			Entity e = c.t.boss;
			if (e == null) return ", boss khong con trong the gioi";
			Vec3 o = cho == null ? e.position() : cho, p = o.subtract(c.o.giua);
			return ", boss dung o (" + so(p.x) + " " + so(p.y) + " " + so(p.z) + ") tinh tu giua san, cao hon nguoi " + so(o.y - c.a.getY()) + " khoi, "
				+ c.o.khoiTamGan(e.getBoundingBox().move(o.subtract(e.position())));
		}

		/** Boss đi bộ, bơi: tự tới trong tầm chém. Boss bay theo mã thì lượn trên đầu, chỉ xuống bằng cú sà nên đo cú ấy. thanChem khác null: đo luôn nhát chém. */
		private static void diToi(Ca c, LoaiBoss l, @Nullable String thanChem) {
			double xaDau = l.kieu == LoaiBoss.Kieu.BOI ? 8 : 12;
			goiGoc(c, l, xaDau);
			int[] dem = {0, 0};
			double[] xa = {xaDau};
			// boss cao hơn người chừng nào: lúc gần nhất theo phương ngang, và thấp nhất khi đã trong tầm ngang
			double[] cao = {0, Double.MAX_VALUE};
			Vec3[] truoc = {c.t.nha};
			boolean bay = l.kieu == LoaiBoss.Kieu.BAY;
			// phải dịch chuyển nghĩa là đã kẹt: ghi ngay chỗ vừa rời, tới cuối ca thì boss đã đứng cạnh người
			String[] ket = {""};
			c.nghi(3);
			BooleanSupplier toi = () -> {
				if (c.t.boss == null) return false;
				Vec3 p = c.t.boss.position(), d = c.a.position().subtract(p);
				if (p.subtract(truoc[0]).horizontalDistance() > 3 && dem[1]++ == 0 && !bay) ket[0] = ", luc phai dich chuyen (tick " + dem[0] + ")" + choKet(c, truoc[0]) + "; luc soat";
				truoc[0] = p;
				dem[0]++;
				if (d.horizontalDistance() < xa[0]) {
					xa[0] = d.horizontalDistance();
					cao[0] = -d.y;
				}
				if (d.horizontalDistance() < c.t.tamDanh()) cao[1] = Math.min(cao[1], -d.y);
				return d.horizontalDistance() < c.t.tamDanh() && d.y > -2.5 && d.y < c.t.boss.getBbHeight() + 0.8;
			};
			boolean happy = "happy_ghast".equals(EntityType.getKey(l.than).getPath());
			boolean[] duoc = {false}, somHon = {false};
			c.thu(200, () -> duoc[0] = toi.getAsBoolean());
			c.lam(() -> somHon[0] = duoc[0]);
			if (bay) {
				c.raChieu(l.chieu.get(1));
				c.thu(160, () -> duoc[0] = duoc[0] || toi.getAsBoolean());
			}
			c.lam(() -> {
				boolean dat = duoc[0] && (bay || dem[1] == 0);
				String them = "";
				// thân này chuyên bắn phép: in độ cao để phân định không xuống tới người là lỗi hay ý đồ
				if (happy) them += ", toi trong 200 tick dau " + somHon[0] + ", boss cao hon nguoi " + so(cao[0]) + " luc gan nhat, thap nhat khi trong tam ngang "
					+ (cao[1] == Double.MAX_VALUE ? "chua vao tam" : so(cao[1])) + " (dat khi duoi 2.5)";
				if (!dat) them += ket[0] + choKet(c, null);
				c.kiem(bay ? "sa xuong toi tam danh" : "tu toi duoc tam danh", dat,
					"gan nhat " + so(xa[0]) + " khoi, tam danh " + so(c.t.tamDanh()) + ", " + dem[0] + " tick" + (bay ? "" : ", phai dich chuyen " + dem[1] + " lan") + them);
				if (thanChem != null) chem(c, l, thanChem);
			});
		}

		/** Bậc khó theo ngày quantri.SatThuong đang áp cho người này (0 khi Uy Hiếp bật). Hàm ấy không mở ra ngoài gói nên đọc bằng phản chiếu. */
		private static int bacKho(Player p) throws ReflectiveOperationException {
			Method m = Class.forName("quantri.DoKho").getDeclaredMethod("bacCua", Player.class);
			m.setAccessible(true);
			return (int) m.invoke(null, p);
		}

		private static void chem(Ca c, LoaiBoss l, String ten) {
			double[] tuNhien = {0};
			c.doi("boss ranh tay de chem", 400, c::ranhTay);
			c.lam(() -> {
				c.vao(c.a, c.t.boss.position().add(1.5, 0, 0));
				c.t.khongChem = false;
			});
			c.thu(100, () -> c.a.trung > 0);
			c.lam(() -> {
				tuNhien[0] = c.a.tong;
				c.t.khongChem = true;
				c.a.quen();
				boolean thuDich = c.t.boss instanceof Enemy;
				int bac = bacKho(c.a);
				c.t.chemTrung(c.a);
				double goc = l.chem * CauHinh.heSoSatThuong * CauHinh.cua(l).satThuong();
				double motMinh = CauHinh.liDon.motMinh();
				double mong = chemMong(goc, c.w.getDifficulty(), motMinh, thuDich ? 1 + 0.04 * bac : 1, c.a.getMaxHealth());
				// đã siết: số chờ đợi tính cả hệ số đánh một mình và bậc khó, dung sai từ 35 % xuống 5 %
				c.k.b.kiem("1A-13 than " + ten + " (" + l.ma + ") chem dung so", c.a.trung == 1 && gan(c.a.tong, mong, 0.05),
					"mat " + so(c.a.tong) + ", ti so " + String.format(Locale.ROOT, "%.3f", c.a.tong / mong) + (thuDich ? " (than Enemy)" : " (than khong Enemy)") + ", chem goc " + so(l.chem) + ", cho doi "
						+ so(mong) + " o do kho " + c.w.getDifficulty() + ", motMinh " + motMinh + ", bac kho " + bac + ", dung yen cho no tu chem mat " + so(tuNhien[0]) + ", MCEndgame "
						+ FabricLoader.getInstance().isModLoaded("mcendgame"));
			});
		}
	}
}
