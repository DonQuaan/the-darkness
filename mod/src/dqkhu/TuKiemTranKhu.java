package dqkhu;

import dqchung.CongTac;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.SuatTai;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import java.util.function.BiPredicate;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleSupplier;
import java.util.function.Function;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Tự kiểm Chiến và Thủ Khu, chỉ có trên server thử (cần Carpet): lệnh dq15-tukiem-khu-tran, kết quả ở log, dòng [Thu]. */
final class TuKiemTranKhu {
	private static final Logger LOG = LoggerFactory.getLogger("dqkhu");
	private static final boolean BAT = "local-test-token-000000".equals(System.getenv("BRIDGE_TOKEN"));
	private static final String A = "KhuTranA";
	private static final String B = "KhuTranB";
	private static final BanCo.O O1 = new BanCo.O(1, 0);
	private static final BanCo.O O2 = new BanCo.O(-1, 0);
	private static final BanCo.O O3 = new BanCo.O(0, 1);
	private static final BanCo.O O4 = new BanCo.O(0, -1);
	private static final Deque<Buoc> VIEC = new ArrayDeque<>();
	private static int dem;
	private static int dat;
	private static int hong;
	/** Số quái sống nhiều nhất từng thấy quanh Rễ thử. */
	private static int nhieuNhat;
	private static BlockPos quanh;

	/** i là số tick từ lúc bước bắt đầu; true = xong bước. */
	private interface Buoc {
		boolean chay(int i) throws Exception;
	}

	private interface Viec {
		void chay() throws Exception;
	}

	/** Mọi thứ bài thử tráo đổi, để trả lại nguyên. */
	private record Cu(boolean khu, boolean suattai, boolean quai, BanCo.So so, Path tep, Function<String, List<int[]>> vung, Function<String, List<int[]>> may,
		Function<String, List<int[]>> congTrinh, Re.Nha nha, Re.Vung vungGan, BooleanSupplier raid, BooleanSupplier trang, BooleanSupplier van,
		BiPredicate<ServerLevel, BlockPos> boss, DoubleSupplier nhip, Predicate<SuatTai.The> duoc, double tua) {}

	private TuKiemTranKhu() {}

	static void khoiDong() {
		if (!BAT) return;
		ServerTickEvents.END_SERVER_TICK.register(s -> {
			// quái đứng yên: số đòn trong bài chỉ do bài thử tạo ra
			if (!VIEC.isEmpty() && TranKhu.dang != null) TranKhu.dang.quai.values().forEach(m -> m.setNoAi(true));
			if (!VIEC.isEmpty() && quanh != null) nhieuNhat = Math.max(nhieuNhat, quai(s.overworld()).size());
			while (!VIEC.isEmpty()) {
				boolean xong = true;
				try {
					xong = VIEC.peek().chay(dem++);
				} catch (Throwable e) {
					hong++;
					LOG.error("[Thu] HONG: nem loi {}", e.toString(), e);
				}
				if (!xong) return;
				VIEC.poll();
				dem = 0;
			}
		});
		CommandRegistrationCallback.EVENT.register((d, r, moi) -> d.register(Commands.literal("dq15-tukiem-khu-tran")
			.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_OWNERS)).executes(c -> {
				if (c.getSource().getEntity() != null || !VIEC.isEmpty()) return 0;
				dat = 0;
				hong = 0;
				dem = 0;
				nhieuNhat = 0;
				hen(c.getSource().getServer());
				c.getSource().sendSuccess(() -> Component.literal("da hen, xem log [Thu]"), false);
				return 1;
			})));
	}

	private static void kiem(String ten, boolean ok, Object thay) {
		if (ok) dat++;
		else hong++;
		LOG.info("[Thu] {} khu-tran: {} ({})", ok ? "DAT " : "HONG", ten, thay);
	}

	private static void lam(Viec v) {
		VIEC.add(i -> {
			v.chay();
			return true;
		});
	}

	private static void cho(int tick) {
		VIEC.add(i -> i >= tick);
	}

	/** Đợi tới khi điều kiện đúng; quá hạn thì in HONG rồi đi tiếp. */
	private static void doi(String ten, int toiDa, BooleanSupplier x) {
		VIEC.add(i -> {
			if (x.getAsBoolean()) return true;
			if (i < toiDa) return false;
			kiem("qua han " + toiDa + " tick: " + ten, false, i);
			return true;
		});
	}

	private static void lenhMc(MinecraftServer s, String lenh) {
		s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(), lenh);
	}

	private static List<Entity> quai(ServerLevel w) {
		return w.getEntities((Entity) null, new AABB(quanh).inflate(64, 128, 64), e -> e.entityTags().contains(TranKhu.THE) && e.isAlive());
	}

	private static int the() {
		return SuatTai.soDangGiu(SuatTai.Loai.RE);
	}

	/** Một đòn của p lên một quái lính của trận. */
	private static boolean danh(ServerPlayer p) {
		if (TranKhu.dang == null) return false;
		Mob m = TranKhu.dang.quai.values().stream().filter(x -> x.isAlive() && x != TranKhu.dang.boss).findFirst().orElse(null);
		if (m == null) return false;
		m.damageCooldownTime = 0;
		m.setHealth(m.getMaxHealth());
		return m.hurtServer((ServerLevel) m.level(), p.damageSources().playerAttack(p), 1);
	}

	/**
	 * Hạ bằng một đòn đánh thật. MCEndgame tính đòn cận chiến từ sát thương gốc của người đánh (và hồi chiêu), bỏ qua số truyền vào,
	 * nên nâng sát thương gốc trong đúng đòn này rồi trả lại.
	 */
	private static void ket(Mob boss, ServerPlayer p) {
		var st = p.getAttribute(Attributes.ATTACK_DAMAGE);
		double cu = st.getBaseValue();
		st.setBaseValue(10_000);
		boss.damageCooldownTime = 0;
		boss.hurtServer((ServerLevel) boss.level(), p.damageSources().playerAttack(p), 10_000);
		st.setBaseValue(cu);
	}

	/** Giết 400 xác sống ở chỗ con vừa chết rồi đếm đá rune rơi ra; dọn sạch trước khi trả lời. */
	private static int daRune(ServerLevel w, ServerPlayer p, Mob cho, boolean khongRoi) {
		var hop = cho.getBoundingBox().inflate(4);
		var truoc = w.getEntitiesOfClass(ItemEntity.class, hop);
		for (int i = 0; i < 400; i++) {
			Mob m = EntityTypes.ZOMBIE.create(w, EntitySpawnReason.COMMAND);
			m.snapTo(cho.getX(), cho.getY(), cho.getZ(), 0, 0);
			if (khongRoi) m.addTag(dqboss.DqBoss.KHONG_ROI);
			w.addFreshEntity(m);
			ket(m, p);
			m.discard();
		}
		var roi = w.getEntitiesOfClass(ItemEntity.class, hop, e -> !truoc.contains(e));
		int n = (int) roi.stream().filter(e -> net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(e.getItem().getItem()).getNamespace().equals("runeforged")).count();
		roi.forEach(Entity::discard);
		return n;
	}

	private static void ve(ServerPlayer p, double x, double z) {
		ServerLevel w = p.level();
		int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
		w.getChunk(bx >> 4, bz >> 4);
		p.teleportTo(x, w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz), z);
	}

	/** Chịu đòn thì không chết giữa bài. */
	private static void batTu(ServerPlayer p) {
		p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, MobEffectInstance.INFINITE_DURATION, 4, false, false));
		p.setHealth(p.getMaxHealth());
	}

	private static void hen(MinecraftServer s) {
		ServerLevel w = s.overworld();
		BlockPos sinh = w.getRespawnData().pos();
		int rx = sinh.getX() + 4, rz = sinh.getZ() + 4;
		int tx = sinh.getX() - 100_000, tz = sinh.getZ() - 100_000;
		quanh = new BlockPos(rx, sinh.getY(), rz);
		Function<String, ServerPlayer> ai = ten -> s.getPlayerList().getPlayerByName(ten);
		Function<String, String> vao = ten -> "player " + ten + " spawn at " + (rx + 0.5) + " " + (sinh.getY() + 1) + " " + (rz + 0.5) + " facing 0 0 in minecraft:overworld in survival";
		Cu[] cu = new Cu[1];
		Path[] tam = new Path[1];
		/* Tàn Tinh ban đầu và mốc trước mỗi trận của A, B */
		long[] dau = new long[2];
		long[] tt = new long[2];
		double[] so = new double[2];
		UUID[] id = new UUID[1];
		Mob[] boss = new Mob[1];
		float[] tim = new float[1];

		Runnable moc = () -> {
			tt[0] = HoSo.tanTinh(ai.apply(A));
			tt[1] = HoSo.tanTinh(ai.apply(B));
		};
		Runnable haiNguoiVe = () -> {
			ve(ai.apply(A), rx + 0.5, rz + 0.5);
			ve(ai.apply(B), rx + 1.5, rz + 0.5);
			batTu(ai.apply(A));
			batTu(ai.apply(B));
		};

		lam(() -> {
			cu[0] = new Cu(CongTac.bat("khu"), CongTac.bat("suattai"), CongTac.bat("khu.quai"), BanCo.so, BanCo.tep, BanCo.cacVung, BanCo.hopMay, BanCo.hopCongTrinh,
				Re.ganNha, Re.vungGan, TranKhu.raidBan, TranKhu.trangMau, TranKhu.vanKhep, TranKhu.bossGan, TranKhu.nhipMs, TranKhu.duocChay, TranKhu.tua);
			tam[0] = Files.createTempDirectory("dq-khu-tran");
			TranKhu.huyHet();
			TranKhu.CHO.clear();
			Re.goHet();
			BanCo.tep = tam[0].resolve("khu.json");
			BanCo.so = new BanCo.So();
			BanCo.cacVung = c -> List.of();
			BanCo.hopMay = c -> List.of();
			BanCo.hopCongTrinh = c -> List.of();
			Re.ganNha = (lv, p, r) -> null;
			Re.vungGan = (lv, p, r) -> false;
			TranKhu.raidBan = () -> false;
			TranKhu.trangMau = () -> false;
			TranKhu.vanKhep = () -> false;
			TranKhu.bossGan = (lv, p) -> false;
			TranKhu.nhipMs = () -> 0;
			TranKhu.duocChay = t -> true;
			TranKhu.tua = 10;
			CauHinh.doc(tam[0].resolve("khong-co.json"));
			CongTac.dat("khu", true);
			CongTac.dat("suattai", false);
			BanCo.datTam(tx, tz);
			BanCo.khoiTao(s);
			for (BanCo.O o : List.of(O1, O2, O3, O4)) for (BanCo.ReSo r : BanCo.oSo(o).re) {
				r.x = rx;
				r.z = rz;
			}
			lenhMc(s, vao.apply(A));
			lenhMc(s, vao.apply(B));
		});
		doi("nguoi gia vao", 400, () -> ai.apply(A) != null && ai.apply(B) != null);
		cho(80);

		// ---- giữ đủ giây; người không đánh ----
		lam(() -> {
			haiNguoiVe.run();
			dau[0] = HoSo.tanTinh(ai.apply(A));
			dau[1] = HoSo.tanTinh(ai.apply(B));
			moc.run();
			kiem("mo tran Chien", TranKhu.moChien(ai.apply(A), O1, 0) && the() == 1, the());
			Tinh.thuPhien(O1, 0, ai.apply(A).getUUID(), 800); // đang Tĩnh dở 80 % rồi đánh thắng: vẫn chỉ một phần thưởng
		});
		doi("co quai", 200, () -> danh(ai.apply(A)));
		doi("tran xong", 600, () -> TranKhu.dang == null);
		lam(() -> {
			BanCo.ReSo r = BanCo.oSo(O1).re.get(0);
			long a = HoSo.tanTinh(ai.apply(A)) - tt[0], b = HoSo.tanTinh(ai.apply(B)) - tt[1];
			kiem("giu du giay thi Re xong, nhan dung TT", r.xong && r.cach.equals("chien") && a == CauHinh.ttRe[0], r.cach + " +" + a);
			kiem("khong danh: 0 TT", b == 0, "+" + b);
			kiem("thang: tra the, het quai", the() == 0 && quai(w).isEmpty(), the() + " the, " + quai(w).size() + " quai");

			// ---- đánh rồi đứng ngoài; vòng trống ----
			haiNguoiVe.run();
			moc.run();
			TranKhu.tua = 1;
			TranKhu.moChien(ai.apply(A), O1, 1);
		});
		doi("co quai 2", 200, () -> danh(ai.apply(B)));
		lam(() -> {
			ve(ai.apply(A), rx + 200.5, rz + 0.5);
			ve(ai.apply(B), rx + 200.5, rz + 2.5);
		});
		cho(25);
		lam(() -> so[0] = TranKhu.dang == null ? -1 : TranKhu.dang.tuoi);
		cho(60);
		lam(() -> {
			kiem("vong trong: dong ho dung", TranKhu.dang != null && TranKhu.dang.tuoi == so[0], so[0] + " -> " + (TranKhu.dang == null ? null : TranKhu.dang.tuoi));
			TranKhu.tua = 10;
		});
		doi("tran tan", 100, () -> TranKhu.dang == null);
		lam(() -> {
			TranKhu.tua = 0; // giữ nguyên số giây chờ để soát
			kiem("vong trong 30 giay thi tan, Re con nguyen", !BanCo.oSo(O1).re.get(1).xong && quai(w).isEmpty() && the() == 0, quai(w).size() + " quai, " + the() + " the");
			haiNguoiVe.run();
			kiem("vua tan: phai cho 60 giay", !TranKhu.moChien(ai.apply(A), O1, 1) && TranKhu.dang == null, TranKhu.CHO.values());
			TranKhu.CHO.clear();
			TranKhu.tua = 10;
		});

		// ---- gục ----
		lam(() -> {
			TranKhu.tua = 1;
			ve(ai.apply(B), rx + 200.5, rz + 0.5);
			ai.apply(A).removeEffect(MobEffects.RESISTANCE);
			boolean mo = TranKhu.moChien(ai.apply(A), O1, 1);
			boolean guc = Guc.ep(ai.apply(A), true);
			kiem("danh guc duoc nguoi gia (can hardcorerevival)", mo && guc, mo + " " + guc);
			so[0] = TranKhu.dang == null ? -1 : TranKhu.dang.tuoi;
		});
		cho(60);
		lam(() -> {
			kiem("guc khong tinh la co mat", TranKhu.dang != null && TranKhu.dang.tuoi == so[0] && TranKhu.dang.trong >= 2, TranKhu.dang == null ? null : TranKhu.dang.tuoi + " trong " + TranKhu.dang.trong);
			kiem("nguoi guc khong mo duoc tran", !TranKhu.moChien(ai.apply(A), O1, 1), "");
			Guc.ep(ai.apply(A), false);
			TranKhu.huyHet();
			kiem("huyHet: tra the, het quai, Re nguyen", the() == 0 && quai(w).isEmpty() && !BanCo.oSo(O1).re.get(1).xong, the() + " the");
			haiNguoiVe.run();
		});
		cho(40);

		// ---- một trận; các lý do từ chối ----
		lam(() -> {
			haiNguoiVe.run();
			TranKhu.moChien(ai.apply(A), O1, 1);
			for (boolean bat : new boolean[] {true, false}) {
				CongTac.dat("suattai", bat);
				kiem("tran thu hai bi tu choi, suattai " + (bat ? "bat" : "tat"), TranKhu.dang != null && !TranKhu.moChien(ai.apply(B), O2, 0) && the() == 1, the());
			}
			TranKhu.huyHet();
			TranKhu.raidBan = () -> true;
			kiem("raid bao: tu choi", !TranKhu.moChien(ai.apply(A), O1, 1) && the() == 0, "");
			TranKhu.raidBan = () -> false;
			TranKhu.trangMau = () -> true;
			kiem("trang mau: tu choi", !TranKhu.moChien(ai.apply(A), O1, 1) && the() == 0, "");
			TranKhu.trangMau = () -> false;
			TranKhu.bossGan = (lv, p) -> true;
			kiem("boss gan: tu choi", !TranKhu.moChien(ai.apply(A), O1, 1) && the() == 0, "");
			TranKhu.bossGan = (lv, p) -> false;
			TranKhu.vanKhep = () -> true;
			kiem("van quai khep: tu choi", !TranKhu.moChien(ai.apply(A), O1, 1) && the() == 0, "");
			TranKhu.vanKhep = () -> false;
			TranKhu.nhipMs = () -> 39;
			kiem("nhip tren 38 ms: tu choi", !TranKhu.moChien(ai.apply(A), O1, 1) && the() == 0, "");
			TranKhu.nhipMs = () -> 0;
			kiem("tran quai giam o 38 va 42 ms", TranKhu.tran(2, 0) == 8 && TranKhu.tran(2, 39) == 6 && TranKhu.tran(2, 43) == 4 && TranKhu.tran(1, 0) == 6, TranKhu.tran(2, 39) + " " + TranKhu.tran(2, 43));

			// ---- phải nhường ----
			TranKhu.tua = 1;
			TranKhu.duocChay = t -> false;
			moc.run();
			TranKhu.moChien(ai.apply(A), O1, 1);
		});
		cho(70);
		lam(() -> {
			kiem("phai nhuong: khong tha quai, dong ho dung", TranKhu.dang != null && TranKhu.dang.tuoi == 0 && quai(w).isEmpty(), quai(w).size() + " quai");
			TranKhu.duocChay = t -> true;
			TranKhu.tua = 10;
		});
		doi("co quai 3", 200, () -> danh(ai.apply(A)) && danh(ai.apply(B)));
		lam(() -> ve(ai.apply(B), rx + 200.5, rz + 0.5));
		doi("tran nhuong xong", 600, () -> TranKhu.dang == null);
		lam(() -> {
			long a = HoSo.tanTinh(ai.apply(A)) - tt[0];
			kiem("phai nhuong xong thuong con", BanCo.oSo(O1).re.get(1).xong && a == CauHinh.ttRe[0], "+" + a);
			kiem("danh roi dung ngoai: 0 TT", HoSo.tanTinh(ai.apply(B)) == tt[1], HoSo.tanTinh(ai.apply(B)) - tt[1]);

			// ---- tắt công tắc giữa trận ----
			haiNguoiVe.run();
			TranKhu.tua = 1;
			TranKhu.moChien(ai.apply(A), O2, 0);
		});
		doi("co quai 4", 200, () -> !quai(w).isEmpty());
		lam(() -> CongTac.dat("khu", false));
		cho(40);
		lam(() -> {
			kiem("tat khu giua tran: don trong 2 giay, Re nguyen", TranKhu.dang == null && quai(w).isEmpty() && the() == 0 && !BanCo.oSo(O2).re.get(0).xong, quai(w).size() + " quai, " + the() + " the");
			CongTac.dat("khu", true);
			Mob sot = EntityTypes.ZOMBIE.create(w, EntitySpawnReason.COMMAND);
			sot.snapTo(rx + 2.5, sinh.getY() + 1, rz + 2.5, 0, 0);
			sot.addTag(TranKhu.THE);
			w.addFreshEntity(sot);
			boss[0] = sot;
		});
		cho(2);
		lam(() -> {
			kiem("quai sot co the bi xoa khi nap", boss[0].isRemoved(), boss[0].isRemoved());

			// ---- người thoát trước khi xong ----
			haiNguoiVe.run();
			moc.run();
			id[0] = ai.apply(B).getUUID();
			TranKhu.tua = 10;
			TranKhu.moChien(ai.apply(A), O2, 0);
		});
		doi("ca hai danh", 200, () -> danh(ai.apply(A)) && danh(ai.apply(B)));
		doi("qua nua tran", 400, () -> TranKhu.dang != null && TranKhu.dang.tuoi >= 60);
		lam(() -> lenhMc(s, "player " + B + " kill"));
		doi("B ra", 200, () -> ai.apply(B) == null);
		doi("tran thoat xong", 600, () -> TranKhu.dang == null);
		lam(() -> {
			Long n = BanCo.so.no.get(id[0]);
			kiem("nguoi thoat truoc khi xong: no co TT", n != null && n == CauHinh.ttRe[0], n);
			lenhMc(s, vao.apply(B));
		});
		doi("B vao lai", 400, () -> ai.apply(B) != null);
		cho(40);
		lam(() -> {
			long b = HoSo.tanTinh(ai.apply(B)) - tt[1];
			kiem("vao lai nhan dung mot lan", b == CauHinh.ttRe[0] && !BanCo.so.no.containsKey(id[0]), "+" + b);

			// ---- Thủ Khu vành 2 ----
			haiNguoiVe.run();
			kiem("con Re chua don thi khong co Thu Khu", !TranKhu.moThuKhu(ai.apply(A), O3), "");
			for (int i = 0; i < BanCo.oSo(O3).re.size(); i++) BanCo.xongRe(O3, i, "thu");
			BanCo.oSo(O3).sau = 2;
			moc.run();
			tim[0] = ai.apply(A).getMaxHealth();
			w.getEntitiesOfClass(ItemEntity.class, new AABB(quanh).inflate(48, 128, 48)).forEach(Entity::discard);
			TranKhu.tua = 1;
			boolean mo = TranKhu.moThuKhu(ai.apply(A), O3);
			boss[0] = TranKhu.dang == null ? null : TranKhu.dang.boss;
			kiem("Thu Khu vanh 2: 1,6 lan, mau 375, them 4 linh", mo && boss[0] != null && Math.abs(boss[0].getAttributeValue(Attributes.SCALE) - 1.6) < 0.01
				&& Math.abs(boss[0].getMaxHealth() - 375) < 0.5 && TranKhu.dang.quai.size() == 5 && the() == 1,
				boss[0] == null ? null : boss[0].getScale() + " " + boss[0].getMaxHealth() + " " + TranKhu.dang.quai.size());
		});
		cho(30);
		lam(() -> {
			danh(ai.apply(A));
			var truoc = w.getEntitiesOfClass(ItemEntity.class, new AABB(quanh).inflate(48, 128, 48));
			ket(boss[0], ai.apply(A));
			// đồ của con chết ra ngay trong đòn kết liễu, nên chỉ đếm món mới có trong đúng đòn đó
			var roi = w.getEntitiesOfClass(ItemEntity.class, new AABB(quanh).inflate(48, 128, 48), e -> !truoc.contains(e));
			kiem("Thu Khu chet: khong roi do", roi.isEmpty(), roi.stream().map(e -> e.getItem().toString()).toList());
			// cùng tick, chưa tới nhịp nào của trận: thắng phải được ghi ngay ở đòn kết liễu
			long ngay = HoSo.tanTinh(ai.apply(A)) - tt[0];
			kiem("don ket lieu giet duoc Thu Khu", boss[0].isDeadOrDying(), boss[0].getHealth());
			kiem("Thu Khu chet la thang ngay, khong doi nhip", TranKhu.dang == null && BanCo.oSo(O3).thu && ngay == CauHinh.ttThuKhu[1], "+" + ngay);
			int[] da = {daRune(w, ai.apply(A), boss[0], true), daRune(w, ai.apply(A), boss[0], false)};
			kiem("Runeforged khong tha da rune tu con khong roi do (400 con), quai thuong van co", da[0] == 0 && da[1] > 0, da[0] + " / " + da[1]);
		});
		cho(30);
		lam(() -> {
			long a = HoSo.tanTinh(ai.apply(A)) - tt[0];
			kiem("Thu Khu chet: TT mot lan, o da qua", BanCo.oSo(O3).thu && a == CauHinh.ttThuKhu[1] && TranKhu.dang == null, "+" + a);
			kiem("Thu Khu chet: khong tim", ai.apply(A).getMaxHealth() == tim[0], ai.apply(A).getMaxHealth());
			kiem("Thu Khu xong: tra the, het quai", the() == 0 && quai(w).isEmpty(), quai(w).size());
			kiem("Thu Khu khong goi lai", TranKhu.dang == null && BanCo.oSo(O3).thu && !TranKhu.moThuKhu(ai.apply(A), O3), "");

			// ---- quá hạn ----
			haiNguoiVe.run();
			for (int i = 0; i < BanCo.oSo(O4).re.size(); i++) BanCo.xongRe(O4, i, "thu");
			moc.run();
			TranKhu.tua = 100;
			TranKhu.moThuKhu(ai.apply(A), O4);
		});
		doi("Thu Khu qua han", 200, () -> TranKhu.dang == null);
		lam(() -> {
			TranKhu.tua = 1;
			kiem("Thu Khu qua han: tan, khong thuong", !BanCo.oSo(O4).thu && HoSo.tanTinh(ai.apply(A)) == tt[0] && the() == 0 && quai(w).isEmpty(), the() + " the");
			kiem("Thu Khu goi lai duoc", TranKhu.moThuKhu(ai.apply(A), O4), "");
			TranKhu.huyHet();
			kiem("quai song khong qua 8 suot tran", nhieuNhat > 0 && nhieuNhat <= 8, nhieuNhat);
			kiem("moi loi ra tra the", the() == 0, the());
		});

		// ---- dọn ----
		lam(() -> {
			TranKhu.huyHet();
			for (int i = 0; i < 2; i++) {
				ServerPlayer p = ai.apply(i == 0 ? A : B);
				if (p == null) continue;
				p.removeEffect(MobEffects.RESISTANCE);
				HoSo.truTanTinh(p, Math.max(0, HoSo.tanTinh(p) - dau[i]));
			}
			Re.goHet();
			lenhMc(s, "player " + A + " kill");
			lenhMc(s, "player " + B + " kill");
		});
		doi("nguoi gia roi di", 200, () -> ai.apply(A) == null && ai.apply(B) == null);
		lam(() -> {
			quai(w).forEach(Entity::discard);
			TranKhu.CHO.clear();
			Re.goHet();
			Cu c = cu[0];
			BanCo.so = c.so();
			BanCo.tep = c.tep();
			BanCo.cacVung = c.vung();
			BanCo.hopMay = c.may();
			BanCo.hopCongTrinh = c.congTrinh();
			Re.ganNha = c.nha();
			Re.vungGan = c.vungGan();
			TranKhu.raidBan = c.raid();
			TranKhu.trangMau = c.trang();
			TranKhu.vanKhep = c.van();
			TranKhu.bossGan = c.boss();
			TranKhu.nhipMs = c.nhip();
			TranKhu.duocChay = c.duoc();
			TranKhu.tua = c.tua();
			CongTac.dat("suattai", c.suattai());
			CongTac.dat("khu", true); // khoá con chỉ đọc đúng khi khoá cha bật
			CongTac.dat("khu.quai", c.quai());
			CongTac.dat("khu", c.khu());
			CauHinh.doc(DqKhu.tepCauHinh());
			quanh = null;
		});
		cho(40); // đợi luồng đĩa ghi xong vào thư mục tạm
		lam(() -> {
			try (var ds = Files.walk(tam[0])) {
				for (Path t : ds.sorted(Comparator.reverseOrder()).toList()) Files.delete(t);
			} catch (IOException e) {
				kiem("don thu muc tam", false, e);
			}
			LOG.info("[Thu] TONG: {} dat, {} hong", dat, hong);
		});
	}
}
