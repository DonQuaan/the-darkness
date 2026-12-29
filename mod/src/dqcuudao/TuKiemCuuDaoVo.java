package dqcuudao;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.Difficulty;
import dqboss.RaidApi;
import dqchung.CongTac;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.SuKien;
import dqchung.SuatTai;
import dqchung.TreoMay;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.function.BiPredicate;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleSupplier;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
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
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Tự kiểm võ kiếp, chỉ có trên server thử (cần Carpet): lệnh dq15-tukiem-cuudao-vo, kết quả ở log, dòng [Thu]. */
final class TuKiemCuuDaoVo {
	private static final Logger LOG = LoggerFactory.getLogger("dqcuudao");
	private static final boolean BAT = "local-test-token-000000".equals(System.getenv("BRIDGE_TOKEN"));
	private static final String A = "ThuKiepA", B = "ThuKiepB";
	private static final List<String> KHOA = List.of("cuudao", "cuudao.kiep", "cuudao.suc", "cuudao.chany", "suattai");
	/** Nửa cạnh sân đá thử. */
	private static final int SAN = 20;
	/** Sân phụ: cách hơn CauHinh.xa (64) tính từ chỗ boss, mà boss hiện cách tâm sân tới 14 khối. */
	private static final int PHU = 85;
	private static final Deque<Buoc> VIEC = new ArrayDeque<>();
	private static final List<Buoc> DON = new ArrayList<>();
	private static boolean dangDon;
	private static int dem, dat, hong;
	/** Số lần sự kiện hạ boss phát ra. */
	private static int suKien;

	/** i là số tick từ lúc bước bắt đầu; true = xong bước. */
	private interface Buoc {
		boolean chay(int i) throws Exception;
	}

	private interface Viec {
		void chay() throws Exception;
	}

	/** Mọi thứ bài thử tráo đổi, để trả lại nguyên. */
	private record Cu(boolean[] khoa, BooleanSupplier raid, BooleanSupplier trang, BooleanSupplier van, BiPredicate<ServerLevel, BlockPos> boss,
		BiFunction<ServerLevel, BlockPos, @Nullable String> nha, DoubleSupplier nhip, Predicate<SuatTai.The> duoc) {}

	private TuKiemCuuDaoVo() {}

	static void khoiDong() {
		if (!BAT) return;
		SuKien.ngheBossHa((ma, cong, lan, raid) -> suKien++);
		ServerTickEvents.END_SERVER_TICK.register(s -> {
			// boss đứng yên: số đòn trong bài chỉ do bài thử tạo ra
			if (!VIEC.isEmpty() && VoKiep.tran != null && VoKiep.tran.boss.than() != null) VoKiep.tran.boss.than().setNoAi(true);
			while (!VIEC.isEmpty()) {
				Buoc b = VIEC.peek();
				try {
					if (!b.chay(dem++)) return;
					if (VIEC.peek() == b) VIEC.poll();
				} catch (Throwable e) {
					hong++;
					LOG.error("[Thu] HONG: nem loi {}", e.toString(), e);
					if (dangDon) VIEC.poll();
					else sangDon();
				}
				dem = 0;
			}
		});
		CommandRegistrationCallback.EVENT.register((d, r, moi) -> d.register(Commands.literal("dq15-tukiem-cuudao-vo")
			.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_OWNERS)).executes(c -> {
				if (c.getSource().getEntity() != null || !VIEC.isEmpty()) return 0;
				dat = 0;
				hong = 0;
				dem = 0;
				dangDon = false;
				DON.clear();
				hen(c.getSource().getServer());
				c.getSource().sendSuccess(() -> Component.literal("da hen, xem log [Thu]"), false);
				return 1;
			})));
	}

	private static void sangDon() {
		dangDon = true;
		VIEC.clear();
		VIEC.addAll(DON);
	}

	private static void kiem(String ten, boolean ok, Object thay) {
		if (ok) dat++;
		else hong++;
		LOG.info("[Thu] {} cuudao-vo: {} ({})", ok ? "DAT " : "HONG", ten, thay);
	}

	private static Buoc buoc(Viec v) {
		return i -> {
			v.chay();
			return true;
		};
	}

	private static void lam(Viec v) {
		VIEC.add(buoc(v));
	}

	private static void cho(int tick) {
		VIEC.add(i -> i >= tick);
	}

	private static Buoc doi(String ten, int toiDa, BooleanSupplier x) {
		return i -> {
			if (x.getAsBoolean()) return true;
			if (i < toiDa) return false;
			kiem("qua han " + toiDa + " tick: " + ten, false, i);
			if (!dangDon) sangDon();
			return true;
		};
	}

	private static void lenhMc(MinecraftServer s, String lenh) {
		s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(), lenh);
	}

	private static Field truong(Class<?> lop, String ten) throws Exception {
		Field f = lop.getDeclaredField(ten);
		f.setAccessible(true);
		return f;
	}

	private static int suat() {
		return SuatTai.soDangGiu(SuatTai.Loai.DO_KIEP);
	}

	private static void batTu(ServerPlayer p) {
		p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, MobEffectInstance.INFINITE_DURATION, 4, false, false));
		p.setHealth(p.getMaxHealth());
	}

	/** Một đòn thật; MCEndgame tính từ sát thương gốc của người đánh nên nâng nó trong đúng đòn này. */
	private static void danh(RaidApi.Boss b, ServerPlayer p) {
		Mob m = b.than();
		if (m == null || !m.isAlive()) return;
		var st = p.getAttribute(Attributes.ATTACK_DAMAGE);
		double cu = st.getBaseValue();
		st.setBaseValue(10_000);
		m.damageCooldownTime = 0;
		m.hurtServer((ServerLevel) m.level(), p.damageSources().playerAttack(p), 10_000);
		st.setBaseValue(cu);
	}

	/** Đánh cách quãng cho tới khi boss bị hạ: giai đoạn và trần mỗi đòn không cho chết trong một nhát. */
	private static Buoc ha(java.util.function.Supplier<RaidApi.Boss> b, java.util.function.Supplier<ServerPlayer> p) {
		return i -> {
			if (b.get().biHa()) return true;
			if (i % 15 == 0) danh(b.get(), p.get());
			if (i < 1200) return false;
			kiem("qua han ha boss", false, b.get().mau());
			sangDon();
			return true;
		};
	}

	/** Số giây (làm tròn lên) còn phải chờ; 0 = không phải chờ. */
	private static int conCho(MinecraftServer s, UUID id) {
		return Math.max(0, Math.ceilDiv(VoKiep.CHO.getOrDefault(id, 0) - s.getTickCount(), 20));
	}

	private static void hen(MinecraftServer s) {
		ServerLevel w = s.overworld();
		BlockPos sinh = w.getRespawnData().pos();
		BlockPos san = new BlockPos(sinh.getX() + 200, 200, sinh.getZ() + 200);
		java.util.function.Supplier<ServerPlayer> a = () -> s.getPlayerList().getPlayerByName(A);
		java.util.function.Supplier<ServerPlayer> b = () -> s.getPlayerList().getPlayerByName(B);
		java.util.function.Function<String, String> vao = ten -> "player " + ten + " spawn at " + (san.getX() + 0.5) + " " + (san.getY() + 1) + " " + (san.getZ() + 0.5)
			+ " facing 0 0 in minecraft:overworld in survival";
		Cu[] cu = new Cu[1];
		UUID[] id = new UUID[2];
		RaidApi.Boss[] boss = new RaidApi.Boss[1];
		String[] ma = new String[1];
		double[] truoc = new double[3];

		DON.add(buoc(() -> {
			VoKiep.huy("bai thu don", false);
			VoKiep.CHO.clear();
			Cu c = cu[0];
			if (c != null) {
				VoKiep.raid = c.raid;
				VoKiep.trangMau = c.trang;
				VoKiep.vanKhep = c.van;
				VoKiep.bossGan = c.boss;
				VoKiep.nhaGan = c.nha;
				VoKiep.nhipMs = c.nhip;
				VoKiep.duocChay = c.duoc;
				CongTac.dat("cuudao", true); // khoá con chỉ ghi đúng nghĩa khi khoá cha bật
				for (int i = KHOA.size() - 1; i >= 0; i--) CongTac.dat(KHOA.get(i), c.khoa[i]);
			}
			for (String ten : List.of(A, B)) {
				ServerPlayer p = s.getPlayerList().getPlayerByName(ten);
				if (p == null) continue;
				TreoMay.ep(p.getUUID(), null);
				Guc.ep(p, false);
				TuVi.quen(p.getUUID());
				((AttachmentTarget) p).removeAttached((AttachmentType<?>) truong(HoSo.class, "LOAI").get(null));
				p.getInventory().clearContent();
				TuKiemCuuDaoNen.xoaThongKe(p);
				lenhMc(s, "player " + ten + " kill");
			}
		}));
		DON.add(doi("nguoi gia ra", 200, () -> a.get() == null && b.get() == null));
		DON.add(buoc(() -> {
			for (UUID u : id) {
				if (u == null) continue;
				((Map<?, ?>) truong(HoSo.class, "BANG").get(null)).remove(u);
				Files.deleteIfExists(s.getWorldPath(LevelResource.ROOT).resolve("quantri/ho-so/ban-sao/" + u + ".json"));
			}
			for (int x = -SAN; x <= SAN; x++) for (int z = -SAN; z <= SAN; z++) for (int y : new int[] {0, 5}) w.setBlock(san.offset(x, y, z), Blocks.AIR.defaultBlockState(), 18);
			for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) w.setBlock(san.offset(PHU + x, 0, z), Blocks.AIR.defaultBlockState(), 18);
			LOG.info("[Thu] TONG: {} dat, {} hong", dat, hong);
		}));

		lam(() -> {
			boolean[] khoa = new boolean[KHOA.size()];
			khoa[0] = CongTac.bat("cuudao");
			CongTac.dat("cuudao", true);
			for (int i = 1; i < khoa.length; i++) khoa[i] = CongTac.bat(KHOA.get(i));
			cu[0] = new Cu(khoa, VoKiep.raid, VoKiep.trangMau, VoKiep.vanKhep, VoKiep.bossGan, VoKiep.nhaGan, VoKiep.nhipMs, VoKiep.duocChay);
			CongTac.dat("cuudao.kiep", true);
			CongTac.dat("suattai", false);
			VoKiep.huy("bai thu", false);
			VoKiep.CHO.clear();
			VoKiep.raid = () -> false;
			VoKiep.trangMau = () -> false;
			VoKiep.vanKhep = () -> false;
			VoKiep.bossGan = (l, p) -> false;
			VoKiep.nhaGan = (l, p) -> null;
			VoKiep.nhipMs = () -> 0;
			VoKiep.duocChay = t -> true;
			for (int x = -SAN; x <= SAN; x++) for (int z = -SAN; z <= SAN; z++) w.setBlock(san.offset(x, 0, z), Blocks.STONE.defaultBlockState(), 18);
			for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) w.setBlock(san.offset(PHU + x, 0, z), Blocks.STONE.defaultBlockState(), 18);
			lenhMc(s, vao.apply(A));
			lenhMc(s, vao.apply(B));
		});
		VIEC.add(doi("nguoi gia vao", 400, () -> a.get() != null && b.get() != null));
		cho(120); // đồ phát lúc vào tới muộn: chờ rồi mới dọn túi

		/* Chuẩn bị một người vừa vào: đủ điều kiện mở kiếp Trúc Cơ. */
		java.util.function.Consumer<ServerPlayer> san1 = p -> {
			TreoMay.ep(p.getUUID(), false);
			p.getInventory().clearContent();
			try {
				TuKiemCuuDaoNen.xoaThongKe(p);
			} catch (Exception e) {
				throw new IllegalStateException(e);
			}
			TuVi.khaiMo(p);
			for (Dao d : Dao.values()) TuVi.dat(p, d, 9000);
			HoSo.ghiSo(p, "cuudao.canh", 1);
			HoSo.ghiSo(p, "cuudao.qua", 0);
			p.teleportTo(san.getX() + 0.5, san.getY() + 1, san.getZ() + 0.5);
			batTu(p);
		};
		lam(() -> {
			id[0] = a.get().getUUID();
			id[1] = b.get().getUUID();
			san1.accept(a.get());
			san1.accept(b.get());
			b.get().teleportTo(san.getX() + PHU + 0.5, san.getY() + 1, san.getZ() + 0.5);
		});
		cho(40);

		// mái lá thấp: bản đồ độ cao bỏ qua lá nên chỗ đứng vẫn là mặt sân, chỉ phép kiểm hở trời chặn được
		lam(() -> {
			var la = Blocks.OAK_LEAVES.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true);
			for (int x = -16; x <= 16; x++) for (int z = -16; z <= 16; z++) w.setBlock(san.offset(x, 5, z), la, 2);
		});
		cho(30);
		lam(() -> {
			ServerPlayer p = a.get();
			String vi = VoKiep.mo(p);
			kiem("tu choi that: khong ho troi (mai la cao 4 khoi)", "Hãy ra chỗ đất trống, hở trời.".equals(vi) && suat() == 0 && VoKiep.tran == null, vi);
			if (VoKiep.tran != null) VoKiep.huy("bai thu", false);
			VoKiep.CHO.clear();
			for (int x = -16; x <= 16; x++) for (int z = -16; z <= 16; z++) w.setBlock(san.offset(x, 5, z), Blocks.AIR.defaultBlockState(), 2);
		});
		cho(30);

		// ---- từ chối ----
		lam(() -> {
			ServerPlayer p = a.get();
			java.util.function.BiConsumer<String, Runnable> tuChoi = (ten, trao) -> {
				trao.run();
				String vi = VoKiep.mo(p);
				kiem("tu choi: " + ten, vi != null && suat() == 0 && VoKiep.tran == null, vi);
				VoKiep.raid = () -> false;
				VoKiep.trangMau = () -> false;
				VoKiep.vanKhep = () -> false;
				VoKiep.bossGan = (l, o) -> false;
				VoKiep.nhaGan = (l, o) -> null;
				VoKiep.nhipMs = () -> 0;
				VoKiep.CHO.clear();
				HoSo.ghiSo(p, "cuudao.canh", 1);
			};
			tuChoi.accept("raid", () -> VoKiep.raid = () -> true);
			tuChoi.accept("trang mau", () -> VoKiep.trangMau = () -> true);
			tuChoi.accept("van khep", () -> VoKiep.vanKhep = () -> true);
			tuChoi.accept("nhip 39 ms", () -> VoKiep.nhipMs = () -> 39);
			tuChoi.accept("boss gan", () -> VoKiep.bossGan = (l, o) -> true);
			tuChoi.accept("gan nha", () -> VoKiep.nhaGan = (l, o) -> "co nha");
			tuChoi.accept("sai canh", () -> HoSo.ghiSo(p, "cuudao.canh", 0));
			tuChoi.accept("dang cho", () -> VoKiep.CHO.put(id[0], s.getTickCount() + 1200));

			// ---- nguồn thật của hệ, không tráo ----
			java.util.function.BiConsumer<String, String> phaiTu = (ten, cau) -> {
				String vi = VoKiep.mo(p);
				kiem("tu choi that: " + ten, cau.equals(vi) && suat() == 0 && VoKiep.tran == null, vi);
				if (VoKiep.tran != null) VoKiep.huy("bai thu", false);
			};
			try {
				Field mau = Class.forName("anchikai.ssbm.ServerSideBloodMoon").getField("bloodMoonActive");
				boolean truocTrang = mau.getBoolean(null);
				mau.setBoolean(null, true);
				VoKiep.trangMau = cu[0].trang;
				phaiTu.accept("trang mau", "Đang trăng máu.");
				mau.setBoolean(null, truocTrang);
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
			VoKiep.trangMau = () -> false;

			var chung = FabricLoader.getInstance().getObjectShare();
			Object khepCu = chung.get("dqtoiuu:dangKhep");
			chung.put("dqtoiuu:dangKhep", (BooleanSupplier) () -> true);
			VoKiep.vanKhep = cu[0].van;
			phaiTu.accept("van khep", "Server đang nặng, thử lại sau.");
			if (khepCu == null) chung.remove("dqtoiuu:dangKhep");
			else chung.put("dqtoiuu:dangKhep", khepCu);
			VoKiep.vanKhep = () -> false;

			RaidApi.Boss gan = RaidApi.goiKhongQua("moc_tinh", w, p.position().add(6, 0, 0), 1, 1, 1, "thu");
			VoKiep.bossGan = cu[0].boss;
			phaiTu.accept("boss gan", "Đang có trận boss gần đây.");
			gan.tan();
			VoKiep.bossGan = (l, o) -> false;

			Difficulty kho = w.getDifficulty();
			s.setDifficulty(Difficulty.PEACEFUL, true);
			phaiTu.accept("yen binh", "Thế giới đang Yên bình, không gọi được boss.");
			s.setDifficulty(kho, true);

			p.teleportTo(s.getLevel(Level.NETHER), 0.5, 100, 0.5, Set.of(), 0, 0, false);
			phaiTu.accept("sai chieu", "Võ kiếp chỉ mở ở Overworld.");
			p.teleportTo(w, san.getX() + 0.5, san.getY() + 1, san.getZ() + 0.5, Set.of(), 0, 0, false);

			// cảnh Kim Đan: hệ số máu riêng
			HoSo.ghiSo(p, "cuudao.canh", 2);
			String dan = VoKiep.mo(p);
			double tyDan = 0;
			if (VoKiep.tran != null) {
				RaidApi.Boss day = RaidApi.goiKhongQua(VoKiep.tran.ma, w, VoKiep.tran.boss.than().position(), 1, 1, 1, "thu");
				tyDan = VoKiep.tran.boss.mauToiDa() / day.mauToiDa();
				day.tan();
			}
			kiem("kim dan: mau dung he so", dan == null && Math.abs(tyDan - CauHinh.kimDan.mau()) < 0.01, dan + " " + tyDan);
			String huyet = Huyet.bam(p, Dao.KHAISON, 1);
			kiem("dang do kiep: khong doi huyet", "Đang độ kiếp, chưa đổi huyệt được.".equals(huyet), huyet);
			VoKiep.huy("bai thu", false);
			VoKiep.CHO.clear();
			HoSo.ghiSo(p, "cuudao.canh", 1);

			// ---- mở được ----
			String vi = VoKiep.mo(p);
			boss[0] = VoKiep.tran == null ? null : VoKiep.tran.boss;
			kiem("mo duoc, mot suat, boss dung bang", vi == null && suat() == 1 && CauHinh.trucCo.boss().contains(VoKiep.tran.ma), vi);
			ma[0] = VoKiep.tran.ma;
			Mob than = boss[0].than();
			RaidApi.Boss mau = RaidApi.goiKhongQua(ma[0], w, than.position(), 1, 1, 1, "thu");
			double tyLe = boss[0].mauToiDa() / mau.mauToiDa();
			mau.tan();
			kiem("mau dung he so", Math.abs(tyLe - CauHinh.trucCo.mau()) < 0.01, tyLe);
			String hai = VoKiep.mo(b.get());
			kiem("nguoi thu hai bi tu choi", hai != null && suat() == 1 && !VoKiep.dang(b.get()), hai);
			VoKiep.huy("bai thu", false);
			vi = VoKiep.mo(p);
			kiem("cung nguoi cung canh ra cung boss", vi == null && VoKiep.tran.ma.equals(ma[0]) && ma[0].equals(VoKiep.maBoss(id[0], 2)), ma[0]);
			boss[0] = VoKiep.tran.boss;
			p.getInventory().clearContent();
			truoc[0] = p.totalExperience;
			truoc[1] = TuVi.diem(p, Dao.SATPHAT);
			truoc[2] = suKien;
		});

		// ---- một mình hạ boss ----
		cho(70);
		lam(() -> boss[0].datTyLeMau(0.05f));
		VIEC.add(ha(() -> boss[0], a));
		cho(40);
		lam(() -> {
			ServerPlayer p = a.get();
			kiem("ha mot minh: qua kiep, tra suat", HoSo.docSo(p, "cuudao.qua") == 2 && suat() == 0 && VoKiep.tran == null, HoSo.docSo(p, "cuudao.qua"));
			int roi = w.getEntitiesOfClass(ItemEntity.class, new AABB(san).inflate(32)).size();
			kiem("khong mon roi, khong XP", roi == 0 && p.getInventory().isEmpty() && p.totalExperience == truoc[0], roi + " " + p.getInventory().getNonEquipmentItems().stream().filter(x -> !x.isEmpty()).toList() + " " + truoc[0] + " -> " + p.totalExperience);
			kiem("Sat Phat khong doi, khong phat su kien ha boss", TuVi.diem(p, Dao.SATPHAT) == truoc[1] && suKien == truoc[2], TuVi.diem(p, Dao.SATPHAT) - truoc[1]);

			// ---- đánh hộ ----
			HoSo.ghiSo(p, "cuudao.qua", 0);
			b.get().teleportTo(san.getX() + 1.5, san.getY() + 1, san.getZ() + 0.5);
			batTu(b.get());
			String vi = VoKiep.mo(p);
			kiem("mo lai de thu danh ho", vi == null, vi);
			boss[0] = VoKiep.tran.boss;
		});
		cho(70);
		lam(() -> {
			danh(boss[0], b.get());
		});
		cho(15); // hai đòn của người đánh hộ: một đòn bị trần mỗi đòn giữ dưới 20 %
		lam(() -> {
			danh(boss[0], b.get());
			boss[0].datTyLeMau(0.02f);
		});
		cho(5);
		VIEC.add(ha(() -> boss[0], a));
		cho(40);
		lam(() -> {
			double tong = boss[0].gop().values().stream().mapToDouble(Float::doubleValue).sum();
			double ho = boss[0].gop().getOrDefault(id[1], 0f) / tong;
			int con = conCho(s, id[0]);
			kiem("nguoi khac danh tren 20 %: khong qua kiep, cho 1 phut", ho >= 0.2 && HoSo.docSo(a.get(), "cuudao.qua") == 0 && con > 0 && con <= 60, ho + " " + con);
			VoKiep.CHO.clear();
			b.get().teleportTo(san.getX() + PHU + 0.5, san.getY() + 1, san.getZ() + 0.5);
		});

		// ---- các đường trượt ----
		truot(s, san, a, boss, id, "guc", p -> kiem("danh guc duoc (can hardcorerevival)", Guc.ep(p, true), ""));
		lam(() -> Guc.ep(a.get(), false));
		// đi xa: nhịp giây thật của hệ đếm, không đặt sẵn bộ đếm
		lam(() -> {
			ServerPlayer p = a.get();
			VoKiep.CHO.clear();
			p.teleportTo(san.getX() + 0.5, san.getY() + 1, san.getZ() + 0.5);
			batTu(p);
			String vi = VoKiep.mo(p);
			kiem("mo de thu di xa", vi == null, vi);
			boss[0] = VoKiep.tran.boss;
			p.teleportTo(san.getX() + PHU + 0.5, san.getY() + 1, san.getZ() + 0.5);
		});
		cho(100);
		lam(() -> {
			boolean con = VoKiep.tran != null && boss[0].conDau();
			int xa = con ? VoKiep.tran.xa : -1;
			kiem("o xa 5 giay: tran con, dang dem", con && xa >= 3 && xa <= VoKiep.XA_GIAY, xa);
			a.get().teleportTo(san.getX() + 0.5, san.getY() + 1, san.getZ() + 0.5);
		});
		cho(25);
		lam(() -> {
			int xa = VoKiep.tran == null ? -1 : VoKiep.tran.xa;
			kiem("quay lai: bo dem ve 0", xa == 0, xa);
			a.get().teleportTo(san.getX() + PHU + 0.5, san.getY() + 1, san.getZ() + 0.5);
		});
		cho(260);
		lam(() -> {
			int con = conCho(s, id[0]);
			kiem("di xa 70 khoi qua 10 giay: boss mat, tra suat, cho 10 phut", !boss[0].conDau() && suat() == 0 && VoKiep.tran == null && con > 540 && con <= 600, con);
		});
		truot(s, san, a, boss, id, "doi chieu", p -> p.teleportTo(s.getLevel(Level.NETHER), 0.5, 100, 0.5, Set.of(), 0, 0, false));
		lam(() -> a.get().teleportTo(w, san.getX() + 0.5, san.getY() + 1, san.getZ() + 0.5, Set.of(), 0, 0, false));
		truot(s, san, a, boss, id, "het han", p -> VoKiep.tran.con = 1);
		for (GameType che : new GameType[] {GameType.CREATIVE, GameType.SPECTATOR}) {
			truot(s, san, a, boss, id, "doi sang " + che.getName(), p -> p.setGameMode(che));
			lam(() -> {
				a.get().setGameMode(GameType.SURVIVAL);
				a.get().teleportTo(w, san.getX() + 0.5, san.getY() + 1, san.getZ() + 0.5, Set.of(), 0, 0, false);
			});
		}
		for (String[] ca : new String[][] {{"thoat", "player " + A + " kill"}, {"chet", "damage " + A + " 100000 minecraft:out_of_world"}}) { // «kill <tên>» chỉ ngắt kết nối người giả, không phải chết
			int[] soChet = new int[1];
			lam(() -> soChet[0] = a.get().getStats().getValue(net.minecraft.stats.Stats.CUSTOM.get(net.minecraft.stats.Stats.DEATHS)));
			truot(s, san, a, boss, id, ca[0], p -> lenhMc(s, ca[1]));
			cho(40);
			lam(() -> {
				if (a.get() != null) lenhMc(s, "player " + A + " kill");
			});
			VIEC.add(doi("A ra", 200, () -> a.get() == null));
			cho(20);
			lam(() -> lenhMc(s, vao.apply(A)));
			VIEC.add(doi("A vao lai", 400, () -> a.get() != null));
			lam(() -> {
				int chet = a.get().getStats().getValue(net.minecraft.stats.Stats.CUSTOM.get(net.minecraft.stats.Stats.DEATHS)) - soChet[0];
				kiem("ca " + ca[0] + ": so lan chet cua A dung", chet == ("chet".equals(ca[0]) ? 1 : 0), "+" + chet);
			});
			cho(120);
			lam(() -> san1.accept(a.get()));
			cho(40);
		}

		// ---- raid, tắt công tắc ----
		lam(() -> {
			san1.accept(a.get());
			VoKiep.CHO.clear(); // còn phạt chờ của kiểu trượt trước
			String vi = VoKiep.mo(a.get());
			kiem("mo de thu raid", vi == null, vi);
			boss[0] = VoKiep.tran.boss;
			VoKiep.raid = () -> true;
		});
		cho(30);
		lam(() -> {
			kiem("raid giua tran: huy, khong phai cho", !boss[0].conDau() && suat() == 0 && !VoKiep.CHO.containsKey(id[0]), conCho(s, id[0]));
			VoKiep.raid = () -> false;
			String vi = VoKiep.mo(a.get());
			kiem("mo de thu cong tac", vi == null, vi);
			boss[0] = VoKiep.tran.boss;
		});
		cho(30);
		lam(() -> CongTac.dat("cuudao", false));
		cho(25);
		lam(() -> {
			kiem("tat cuudao giua tran: boss bien mat trong 1 giay", !boss[0].conDau() && suat() == 0 && VoKiep.tran == null, suat());
			CongTac.dat("cuudao", true);
			int sot = 0;
			for (ServerLevel l : s.getAllLevels()) for (Entity e : l.getAllEntities()) if (e.entityTags().contains(VoKiep.THE) && !e.isRemoved()) sot++;
			kiem("khong con thuc the nao mang the cua tran", sot == 0, sot);
		});
		lam(TuKiemCuuDaoVo::sangDon);
	}

	/** Mở trận, gây một kiểu trượt, rồi kiểm: boss mất, trả suất, chờ 10 phút. */
	private static void truot(MinecraftServer s, BlockPos san, java.util.function.Supplier<ServerPlayer> a, RaidApi.Boss[] boss, UUID[] id, String ten,
			java.util.function.Consumer<ServerPlayer> gay) {
		lam(() -> {
			ServerPlayer p = a.get();
			VoKiep.CHO.clear();
			p.teleportTo(san.getX() + 0.5, san.getY() + 1, san.getZ() + 0.5);
			batTu(p);
			String vi = VoKiep.mo(p);
			kiem("mo de thu " + ten, vi == null, vi);
			boss[0] = VoKiep.tran.boss;
			gay.accept(p);
		});
		cho(30);
		lam(() -> {
			int con = conCho(s, id[0]);
			kiem(ten + ": boss mat, tra suat, cho 10 phut", !boss[0].conDau() && suat() == 0 && VoKiep.tran == null && con > 540 && con <= 600, con);
		});
	}
}
