package dqcosu;

import dqchung.CongTac;
import dqchung.DungMay;
import dqchung.Guc;
import dqchung.HeSoMoi;
import dqchung.HoSo;
import dqchung.SoVung;
import dqchung.TreoMay;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.random.Weighted;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Tự kiểm luận, thưởng, Cổ Pháp; chỉ có trên server thử (cần Carpet): lệnh dq15-tukiem-cosu-luan, kết quả ở log, dòng [Thu].
 * Vụ, di tích và kịch bản đều là đồ giả trong sổ tráo.
 */
final class TuKiemCoSuLuan {
	private static final Logger LOG = LoggerFactory.getLogger("dqcosu");
	private static final boolean BAT = "local-test-token-000000".equals(System.getenv("BRIDGE_TOKEN"));
	private static final String TEN = "CoSuLuanThu", TEN_BAN = "CoSuLuanBan";
	private static final Deque<Buoc> VIEC = new ArrayDeque<>();
	private static final List<Buoc> DON = new ArrayList<>();
	private static final Map<BlockPos, BlockState> CU = new LinkedHashMap<>();
	private static final List<Entity> QUAI = new ArrayList<>();
	private static final Map<String, KichBan.Bo> BO = new HashMap<>();
	private static boolean dangDon;
	private static int dem, dat, hong;

	/** i là số tick từ lúc bước bắt đầu; true = xong bước. */
	private interface Buoc {
		boolean chay(int i) throws Exception;
	}

	private interface Viec {
		void chay() throws Exception;
	}

	private TuKiemCoSuLuan() {}

	static void khoiDong() {
		if (!BAT) return;
		ServerTickEvents.END_SERVER_TICK.register(s -> {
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
		CommandRegistrationCallback.EVENT.register((d, r, moi) -> d.register(Commands.literal("dq15-tukiem-cosu-luan")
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
		LOG.info("[Thu] {} cosu-luan: {} ({})", ok ? "DAT " : "HONG", ten, thay);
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

	private static Object tinh(Class<?> lop, String ten) throws Exception {
		Field f = lop.getDeclaredField(ten);
		f.setAccessible(true);
		return f.get(null);
	}

	private static boolean gan(double a, double b) {
		return Math.abs(a - b) < 1e-6;
	}

	private static void dat(ServerLevel w, BlockPos o, Block b) {
		CU.putIfAbsent(o.immutable(), w.getBlockState(o));
		w.setBlock(o, b.defaultBlockState(), 3);
	}

	private static final class San {
		MinecraftServer s;
		ServerLevel w;
		BlockPos o;
		long gio = 100_000;
		int tieng, dong, loa;
		String chu = "";

		ServerPlayer p() {
			return s.getPlayerList().getPlayerByName(TEN);
		}

		ServerPlayer ban() {
			return s.getPlayerList().getPlayerByName(TEN_BAN);
		}

		/** Đứng cách tâm sân dx khối về phía đông. */
		void dung(ServerPlayer p, double dx) {
			p.teleportTo(o.getX() + 0.5 + dx, o.getY() + 1, o.getZ() + 0.5);
			p.setYRot(0);
		}

		void sinh(String ten) {
			lenhMc(s, "player " + ten + " spawn at " + (o.getX() + 0.5) + " " + (o.getY() + 1) + " " + (o.getZ() + 0.5) + " facing 0 0 in minecraft:overworld in survival");
		}
	}

	// ---------- Đồ giả ----------

	private static void soMoi() {
		SoSu.so = new SoSu.So();
		BO.clear();
	}

	private static SoSu.Vu vu(San san, String ma, String nuoc, SoSu.TrangThai tt) {
		SoSu.DiTich d = new SoSu.DiTich();
		d.id = "thu@" + ma;
		d.ct = "thu:thu";
		d.ten = "Nơi " + ma;
		d.ho = "thap";
		d.mx = san.o.getX();
		d.mz = san.o.getZ();
		d.hop = new int[6];
		d.nuoc = nuoc;
		SoSu.so.di.put(d.id, d);
		SoSu.Vu v = new SoSu.Vu();
		v.ma = ma;
		v.kieu = "doichieu";
		v.v = 1;
		v.tt = tt;
		v.noi.put("A", d.id);
		for (String[] x : new String[][] {{"nuoc", nuoc, "chuong"}, {"co", "chay", "lu"}, {"thoi", "khaidat", "tatden"}}) {
			v.that.put(x[0], x[1]);
			v.luaChon.put(x[0], List.of(x[2].equals(x[1]) ? "thoda" : x[2], x[1]));
		}
		List<KichBan.Mau> mau = new ArrayList<>();
		for (int i = 1; i <= 4; i++) {
			mau.add(new KichBan.Mau("m" + i, "A", List.of(KichBan.Rang.CO2), "c"));
			v.tim.put("m" + i, new java.util.LinkedHashSet<>());
		}
		BO.put(ma, new KichBan.Bo(ma, 1, 1, "doichieu", 1, "Vụ " + ma, "mo", Map.of("A", List.of()), mau, "Lời luận " + ma, "loi", List.of("một", "hai", "ba"), null, null));
		SoSu.so.vu.add(v);
		return v;
	}

	/** Vụ đang mở mà người thử đã tự quét một lớp. */
	private static SoSu.Vu vuDao(San san, String ma) {
		SoSu.Vu v = vu(san, ma, "thoda", SoSu.TrangThai.MO);
		v.cong.add(san.p().getUUID());
		return v;
	}

	/** Trả lời sai đúng soSai vế đầu. */
	private static Map<String, String> traLoi(SoSu.Vu v, int soSai) {
		Map<String, String> ra = new LinkedHashMap<>();
		for (var e : v.that.entrySet()) {
			String s = e.getValue();
			if (soSai > 0) {
				soSai--;
				s = v.luaChon.get(e.getKey()).stream().filter(x -> !x.equals(e.getValue())).findFirst().orElseThrow();
			}
			ra.put(e.getKey(), s);
		}
		return ra;
	}

	private static CompoundTag cayGhi(ServerPlayer p) throws Exception {
		Method m = HoSo.class.getDeclaredMethod("cayGhi", ServerPlayer.class);
		m.setAccessible(true);
		return (CompoundTag) m.invoke(null, p);
	}

	private static List<String> khoaCosu(ServerPlayer p) throws Exception {
		Method m = HoSo.class.getDeclaredMethod("cay", ServerPlayer.class);
		m.setAccessible(true);
		return ((CompoundTag) m.invoke(null, p)).getCompoundOrEmpty("so").keySet().stream().filter(k -> k.startsWith("cosu")).toList();
	}

	private static void xoaHoSo(ServerPlayer p) throws Exception {
		((AttachmentTarget) p).removeAttached((AttachmentType<?>) tinh(HoSo.class, "LOAI"));
	}

	/** Hồ sơ và túi trắng, đã chơi phut phút. */
	private static void moi(ServerPlayer p, long phut) throws Exception {
		xoaHoSo(p);
		cayGhi(p).putLong("phut", phut);
		p.setGameMode(GameType.SURVIVAL);
		p.getInventory().clearContent();
		TreoMay.ep(p.getUUID(), false);
	}

	private static int soSach(ServerPlayer p) {
		return p.getInventory().countItem(Items.WRITTEN_BOOK);
	}

	// ---------- Kịch bản chạy ----------

	private static void hen(MinecraftServer s) {
		San san = new San();
		san.s = s;
		san.w = s.overworld();
		BlockPos sinh = san.w.getRespawnData().pos();
		san.o = new BlockPos(sinh.getX() + 60, 200, sinh.getZ() - 60);
		boolean[] cu = new boolean[2];
		List<UUID> id = new ArrayList<>();
		SoSu.So soThat = SoSu.so;
		Path tepThat = SoSu.tep, tepDiTichThat = SoSu.tepDiTich;
		String daGhiThat = SoSu.daGhi, daGhiDiTichThat = SoSu.daGhiDiTich;
		QuetDiTich.Kho khoThat = QuetDiTich.kho;
		var boThat = Thuong.boCua;
		var lopThat = CoPhap.lopCon;
		var gioThat = CoPhap.gio;
		var chuongThat = CoPhap.chuong;
		var guiThat = CoPhap.gui;
		var loaThat = DqCoSu.loa;
		int heSoThat = DqCoSu.heSoThu;
		Path tepThu = s.getWorldPath(LevelResource.ROOT).resolve("quantri/cosu-thu-luan.json");
		CU.clear();
		QUAI.clear();

		DON.add(buoc(() -> {
			QUAI.forEach(Entity::discard);
			QUAI.clear();
			DqCoSu.heSoThu = heSoThat;
			SoVung.khai("cosu-thu", List.of());
			for (ServerPlayer p : new ServerPlayer[] {san.p(), san.ban()}) {
				if (p == null) continue;
				if (!id.contains(p.getUUID())) id.add(p.getUUID());
				Guc.ep(p, false);
				CoPhap.go(p);
				p.removeAllEffects();
				TreoMay.ep(p.getUUID(), null);
				p.getInventory().clearContent();
				xoaHoSo(p);
				lenhMc(s, "player " + p.getGameProfile().name() + " kill");
			}
			san.w.getEntitiesOfClass(ItemEntity.class, new AABB(san.o).inflate(20)).forEach(Entity::discard);
			CU.forEach((p, st) -> san.w.setBlock(p, st, 3));
			CU.clear();
			CongTac.dat("cosu", true);
			CongTac.dat("cosu.phap", cu[1]);
			CongTac.dat("cosu", cu[0]);
		}));
		DON.add(doi("nguoi gia ra", 200, () -> san.p() == null && san.ban() == null));
		// đợi nhịp của DqCoSu tắt hệ xong (nếu nó vốn tắt) rồi mới trả sổ thật
		DON.add(i -> i >= 3);
		DON.add(buoc(() -> {
			SoSu.so = soThat;
			SoSu.tep = tepThat;
			SoSu.tepDiTich = tepDiTichThat;
			SoSu.daGhi = daGhiThat;
			SoSu.daGhiDiTich = daGhiDiTichThat;
			QuetDiTich.kho = khoThat;
			Thuong.boCua = boThat;
			CoPhap.lopCon = lopThat;
			CoPhap.gio = gioThat;
			CoPhap.chuong = chuongThat;
			CoPhap.gui = guiThat;
			DqCoSu.loa = loaThat;
			CoPhap.khaiLai();
		}));
		DON.add(i -> i >= 40);
		DON.add(buoc(() -> {
			Files.deleteIfExists(tepThu);
			for (UUID u : id) {
				((Map<?, ?>) tinh(HoSo.class, "BANG")).remove(u);
				Files.deleteIfExists(s.getWorldPath(LevelResource.ROOT).resolve("quantri/ho-so/ban-sao/" + u + ".json"));
			}
			LOG.info("[Thu] TONG: {} dat, {} hong", dat, hong);
		}));

		lam(() -> {
			// tráo trước khi bật: mo() thấy đã có tệp nên không đọc sổ thật
			soMoi();
			SoSu.tep = tepThu;
			SoSu.tepDiTich = null;
			SoSu.daGhi = "";
			QuetDiTich.kho = new QuetDiTich.Kho();
			QuetDiTich.kho.xong = true;
			Thuong.boCua = BO::get;
			DqCoSu.loa = c -> san.loa++;
			CoPhap.gio = () -> san.gio;
			CoPhap.chuong = (p, q) -> san.tieng++;
			CoPhap.gui = (p, c) -> {
				san.dong++;
				san.chu = c.getString();
			};
			cu[0] = CongTac.bat("cosu");
			CongTac.dat("cosu", true);
			cu[1] = CongTac.bat("cosu.phap");
			CongTac.dat("cosu.phap", true);
			for (int x = -6; x <= 6; x++) {
				for (int z = -20; z <= 6; z++) {
					dat(san.w, san.o.offset(x, 0, z), Blocks.STONE);
					for (int y = 1; y <= 3; y++) dat(san.w, san.o.offset(x, y, z), Blocks.AIR);
				}
			}
			san.sinh(TEN);
			san.sinh(TEN_BAN);
		});
		VIEC.add(doi("nguoi gia vao", 400, () -> san.p() != null && san.ban() != null));
		cho(105);
		lam(() -> {
			id.add(san.p().getUUID());
			id.add(san.ban().getUUID());
		});

		lam(() -> luan(san));
		lam(() -> thuong(san));
		vang(san);
		dongHoKhoa(san);
		tamLuat(san);
		lam(() -> lanhTho(san));
		lam(() -> chonLuat(san));
		demSang(san);
		lam(() -> chuongCanh(san));
		lam(() -> chuongDo(san));
		chetVaoLai(san);
		// người vừa vào lại còn được che một lúc: đòn đánh vào họ ra 0
		cho(105);
		lam(() -> satThuong(san));
		datLang(san);
		lam(TuKiemCoSuLuan::sangDon);
	}

	private static void luan(San san) throws Exception {
		ServerPlayer p = san.p();
		moi(p, 60);
		soMoi();
		SoSu.Vu v = vuDao(san, "a");
		v.tim.remove("m3");
		v.tim.remove("m4");
		kiem("thieu 2 mau: khong mo luan", !Luan.moDuoc(v) && Luan.nop(p, v, traLoi(v, 0)) == null && v.tt == SoSu.TrangThai.MO, v.tim.keySet());
		v.tim.put("m3", new java.util.LinkedHashSet<>());
		kiem("thieu 1 mau: mo", Luan.moDuoc(v) && Luan.lyDo(p, v) == null, Luan.lyDo(p, v));
		v.tim.put("m4", new java.util.LinkedHashSet<>());
		kiem("du mau: mo", Luan.moDuoc(v), v.tim.keySet());

		ServerPlayer q = san.ban();
		moi(q, 60);
		boolean tuChoi = true;
		for (int i = 0; i < 3; i++) tuChoi &= Luan.nop(q, v, traLoi(v, 1)) == null;
		String baoQ = Luan.lyDo(q, v);
		kiem("nguoi khong co cong nop sai: tu choi, khong khoa, khong tinh lan sai, ho so khong co cosu", tuChoi && baoQ != null && baoQ.contains("tự tay quét")
			&& v.sai == 0 && v.khoaToi == 0 && !v.cong.contains(q.getUUID()) && Luan.lyDo(p, v) == null && khoaCosu(q).isEmpty(), baoQ + " " + v.sai + " " + v.khoaToi + " " + khoaCosu(q));

		// mọi người có công đã nghỉ chơi quá 7 ngày thì người khác luận được
		var congCu = List.copyOf(v.cong);
		java.util.UUID vang = java.util.UUID.randomUUID();
		var tepVang = DqCoSu.may.getWorldPath(net.minecraft.world.level.storage.LevelResource.PLAYER_DATA_DIR).resolve(vang + ".dat");
		java.nio.file.Files.createDirectories(tepVang.getParent());
		java.nio.file.Files.write(tepVang, new byte[0]);
		v.cong.clear();
		v.cong.add(vang);
		String moiVang = Luan.lyDo(q, v);
		boolean dat = tepVang.toFile().setLastModified(System.currentTimeMillis() - (Luan.NGAY_VANG + 1) * 86_400_000L);
		String vangLau = Luan.lyDo(q, v);
		Luan.KetQua ngoai = Luan.nop(q, v, traLoi(v, 1));
		kiem("nguoi ngoai luan sai vu bo trong: vu bi khoa, phan cua nguoi vang khong giam", ngoai != null && !ngoai.dung() && v.sai == 0 && v.khoaToi > SoSu.so.phut && Luan.nop(q, v, traLoi(v, 0)) == null, ngoai + " " + v.sai + " " + v.khoaToi);
		v.khoaToi = 0;
		v.cong.addAll(congCu);
		String conNguoi = Luan.lyDo(q, v);
		v.cong.remove(vang);
		java.nio.file.Files.delete(tepVang);
		kiem("nguoi co cong nghi choi qua 7 ngay: nguoi khac luan duoc; con mot nguoi choi thi khong", dat && moiVang != null && vangLau == null && conNguoi != null, moiVang + " / " + vangLau + " / " + conNguoi);

		for (int sai = 1; sai <= 3; sai++) {
			v.khoaToi = 0;
			Luan.KetQua k = Luan.nop(p, v, traLoi(v, sai));
			kiem("sai " + sai + " ve: bao " + (3 - sai), k != null && !k.dung() && k.soVe() == 3 - sai && v.tt == SoSu.TrangThai.MO, k);
			String cau = k == null ? "" : Luan.cauSai(v, k);
			kiem("cau bao khong chua ten ve", cau.contains((3 - sai) + " trên 3") && !cau.contains("nước") && !cau.contains("cớ") && !cau.contains("thời") && !cau.contains("nuoc"), cau);
		}
		v.khoaToi = 0;
		v.sai = 0;
		SoSu.so.phut = 100;
		Luan.nop(p, v, traLoi(v, 1));
		Luan.KetQua lai = Luan.nop(p, v, traLoi(v, 0));
		kiem("sai roi nop ngay: tu choi, sai khong tang", lai == null && v.sai == 1, lai + " " + v.sai);
		SoSu.so.phut = 119;
		kiem("19 phut: tu choi", Luan.nop(p, v, traLoi(v, 0)) == null && v.tt == SoSu.TrangThai.MO, Luan.lyDo(p, v));
		SoSu.Vu khac = vuDao(san, "b");
		SoSu.so.phut = 100;
		kiem("vu nay khoa, vu khac van nop duoc", Luan.lyDo(p, v) != null && Luan.nop(p, khac, traLoi(khac, 0)) != null, khac.tt);
		SoSu.so.phut = 120;
		Luan.KetQua dung = Luan.nop(p, v, traLoi(v, 0));
		kiem("20 phut: duoc; dung ca ba: LUAN", dung != null && dung.dung() && v.tt == SoSu.TrangThai.LUAN, dung);

		SoSu.Vu c = vuDao(san, "c");
		Map<String, String> la = traLoi(c, 0);
		la.put("co", "khongco");
		Map<String, String> thieu = traLoi(c, 0);
		thieu.remove("co");
		Map<String, String> du = traLoi(c, 0);
		du.put("them", "x");
		kiem("ma la, thieu ve, thua ve: tu choi, khong tinh lan sai", Luan.nop(p, c, la) == null && Luan.nop(p, c, thieu) == null && Luan.nop(p, c, du) == null && c.sai == 0, c.sai);
		p.setGameMode(GameType.CREATIVE);
		boolean sangTao = Luan.nop(p, c, traLoi(c, 0)) == null;
		p.setGameMode(GameType.SPECTATOR);
		boolean khanGia = Luan.nop(p, c, traLoi(c, 0)) == null;
		p.setGameMode(GameType.SURVIVAL);
		Guc.ep(p, true);
		boolean guc = Luan.nop(p, c, traLoi(c, 0)) == null;
		Guc.ep(p, false);
		kiem("sang tao, khan gia, guc: tu choi", sangTao && khanGia && guc && c.tt == SoSu.TrangThai.MO, sangTao + " " + khanGia + " " + guc);
		BO.remove("c");
		kiem("jar khong co kich ban: khong mo", !Luan.moDuoc(c) && Luan.nop(p, c, traLoi(c, 0)) == null, Luan.lyDo(p, c));
	}

	private static void thuong(San san) throws Exception {
		ServerPlayer p = san.p(), q = san.ban();
		moi(q, 60);
		int[][] sai = {{0, 200}, {1, 160}, {3, 80}, {5, 80}};
		for (int[] ca : sai) {
			moi(p, 60);
			soMoi();
			SoSu.Vu v = vuDao(san, "a");
			for (int i = 0; i < ca[0]; i++) {
				Luan.nop(p, v, traLoi(v, 1));
				SoSu.so.phut += CauHinh.khoaPhut;
			}
			Luan.nop(p, v, traLoi(v, 0));
			kiem(ca[0] + " lan sai: " + ca[1] + " TT", HoSo.tanTinh(p) == ca[1], HoSo.tanTinh(p));
		}
		int[][] nguoi = {{1, 200, 100}, {2, 140, 70}, {3, 110, 55}, {5, 110, 55}};
		for (int[] ca : nguoi) {
			moi(p, 60);
			soMoi();
			SoSu.Vu v = vuDao(san, "a");
			for (int i = 1; i < ca[0]; i++) v.cong.add(UUID.randomUUID());
			Luan.nop(p, v, traLoi(v, 0));
			long luan = HoSo.tanTinh(p);
			Luan.khep(v, p);
			kiem(ca[0] + " nguoi co cong: " + ca[1] + " luan, " + ca[2] + " hom", luan == ca[1] && HoSo.tanTinh(p) == ca[1] + ca[2], luan + " " + HoSo.tanTinh(p));
		}

		soMoi();
		moi(p, 60);
		moi(q, 60);
		SoSu.Vu sau = vuDao(san, "a");
		Luan.nop(p, sau, traLoi(sau, 0));
		Luan.khep(sau, q);
		Thuong.soat(q);
		kiem("chi mo hom sau khi luan dung: nhan phan hom 70, khong nhan phan luan", HoSo.tanTinh(q) == 70 && (HoSo.docSo(q, "cosu.tra.a") & 1) == 0, HoSo.tanTinh(q));
		Thuong.soat(p);
		kiem("co cong luc luan: nhan ca hai, muc luan 200 khong doi du them nguoi", HoSo.tanTinh(p) == 270 && SoSu.docSo(SoSu.ghi(SoSu.so)).vu.get(0).congLuan.equals(java.util.Set.of(p.getUUID())), HoSo.tanTinh(p));

		soMoi();
		moi(p, 60);
		moi(q, 60);
		SoSu.Vu v = vuDao(san, "a");
		Luan.nop(p, v, traLoi(v, 0));
		Thuong.soat(q);
		kiem("khong co cong: 0 TT, ho so khong co khoa cosu", HoSo.tanTinh(q) == 0 && khoaCosu(q).isEmpty(), HoSo.tanTinh(q) + " " + khoaCosu(q));
		kiem("luan dung nhung chua khep: chua co sach", soSach(p) == 0, soSach(p));

		soMoi();
		moi(p, 59);
		v = vuDao(san, "a");
		Luan.nop(p, v, traLoi(v, 0));
		kiem("choi 59 phut: chua tra", HoSo.tanTinh(p) == 0 && khoaCosu(p).isEmpty(), HoSo.tanTinh(p));
		cayGhi(p).putLong("phut", 60);
		Thuong.soat(p);
		kiem("60 phut: tra", HoSo.tanTinh(p) == 200, HoSo.tanTinh(p));
		for (int i = 0; i < 10; i++) Thuong.soat(p);
		kiem("soat 10 lan: chi tra mot lan", HoSo.tanTinh(p) == 200, HoSo.tanTinh(p));
		cayGhi(p).getCompoundOrEmpty("so").remove("cosu.tra.a");
		cayGhi(p).putLong("tt", 0);
		Thuong.soat(p);
		kiem("ho so lui (mat bit va TT): tra lai dung phan do", HoSo.tanTinh(p) == 200, HoSo.tanTinh(p));

		Luan.khep(v, p);
		Luan.khep(v, p);
		kiem("khep: them 100 TT va mot cuon sach", v.tt == SoSu.TrangThai.XONG && HoSo.tanTinh(p) == 300 && soSach(p) == 1, HoSo.tanTinh(p) + " " + soSach(p));
		Luan.coCong(v, q);
		kiem("vu da khep: khong ghi them cong", !v.cong.contains(q.getUUID()), v.cong.size());
		v.tt = SoSu.TrangThai.MO;
		v.cong.clear();
		v.cong.add(p.getUUID());
		Luan.nop(p, v, traLoi(v, 0));
		Luan.khep(v, p);
		kiem("so lui roi khep lai: khong tra lan hai", HoSo.tanTinh(p) == 300 && soSach(p) == 1, HoSo.tanTinh(p) + " " + soSach(p));

		CongTac.dat("cosu", false);
		moi(p, 60);
		Thuong.soat(p);
		long tat = HoSo.tanTinh(p);
		List<String> khoa = khoaCosu(p);
		CongTac.dat("cosu", true);
		CongTac.dat("cosu.phap", true);
		kiem("cosu tat: khong tra, ho so khong co khoa cosu", tat == 0 && khoa.isEmpty(), tat + " " + khoa);

		for (int i = 0; i < 36; i++) p.getInventory().setItem(i, new ItemStack(Items.STONE, 64));
		// bài thực địa dùng chung toạ độ sân thử: dọn vật rơi sót lại trước khi đo
		san.w.getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(8)).forEach(Entity::discard);
		Thuong.soat(p);
		boolean roi = !san.w.getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(8), x -> x.getItem().is(Items.WRITTEN_BOOK)).isEmpty();
		kiem("tui day: chua phat, khong roi ra dat, TT van tra", soSach(p) == 0 && !roi && HoSo.tanTinh(p) == 300 && (HoSo.docSo(p, "cosu.tra.a") & 4) == 0, soSach(p) + " " + roi);
		p.getInventory().setItem(5, ItemStack.EMPTY);
		Thuong.soat(p);
		Thuong.soat(p);
		kiem("trong mot o: dung mot cuon", soSach(p) == 1 && HoSo.tanTinh(p) == 300, soSach(p));

		for (int[] ca : new int[][] {{12, 6, 1}, {12, 5, 0}, {11, 6, 0}}) {
			soMoi();
			moi(p, 60);
			for (int i = 0; i < ca[0]; i++) {
				SoSu.Vu x = vu(san, "t" + i, "thoda", SoSu.TrangThai.XONG);
				if (i < ca[1]) x.cong.add(p.getUUID());
			}
			Thuong.soat(p);
			Thuong.soat(p);
			kiem("tap mot: " + ca[0] + " vu khep, cong " + ca[1], soSach(p) == ca[1] + ca[2] && HoSo.docSo(p, "cosu.tra.tap1") == ca[2], soSach(p));
		}
	}

	/** Người có công vắng lúc luận đúng: vào lại thì nhận. */
	private static void vang(San san) {
		lam(() -> {
			soMoi();
			moi(san.p(), 60);
			moi(san.ban(), 60);
			SoSu.Vu v = vuDao(san, "a");
			v.cong.add(san.ban().getUUID());
			lenhMc(san.s, "player " + TEN_BAN + " kill");
		});
		VIEC.add(doi("nguoi thu hai ra", 200, () -> san.ban() == null));
		lam(() -> {
			SoSu.Vu v = SoSu.vu("a");
			Luan.nop(san.p(), v, traLoi(v, 0));
			san.sinh(TEN_BAN);
		});
		VIEC.add(doi("nguoi thu hai vao lai", 400, () -> san.ban() != null));
		cho(25);
		lam(() -> kiem("vang luc luan dung: vao lai thi nhan", HoSo.tanTinh(san.ban()) == 140, HoSo.tanTinh(san.ban())));
	}

	private static void dongHoKhoa(San san) {
		long[] dau = new long[1];
		lam(() -> {
			soMoi();
			TreoMay.ep(san.p().getUUID(), true);
			TreoMay.ep(san.ban().getUUID(), true);
			dau[0] = SoSu.so.phut;
			DqCoSu.heSoThu = 60;
		});
		cho(45);
		lam(() -> {
			kiem("ca server treo may: dong ho khoa dung", SoSu.so.phut == dau[0], SoSu.so.phut);
			TreoMay.ep(san.p().getUUID(), false);
			TreoMay.ep(san.ban().getUUID(), false);
		});
		cho(45);
		lam(() -> {
			DqCoSu.heSoThu = 1;
			kiem("co nguoi khong treo may: dong ho chay", SoSu.so.phut > dau[0], SoSu.so.phut);
		});
	}

	/** Một di tích của nước, soVu vụ đã khép ở đó, chọn luật; người thử đứng ở tâm. */
	private static void lanh(San san, String nuoc, String luat, int soVu) {
		soMoi();
		san.dung(san.p(), 0);
		for (int i = 0; i < soVu; i++) vu(san, nuoc + i, nuoc, SoSu.TrangThai.XONG).cong.add(san.p().getUUID());
		SoSu.LuatNuoc l = new SoSu.LuatNuoc();
		l.chon = luat;
		SoSu.so.luat.put(nuoc, l);
		CoPhap.khaiLai();
	}

	private static double[] thuocTinh(ServerPlayer p) {
		List<Holder<Attribute>> ds = List.of(Attributes.BLOCK_INTERACTION_RANGE, Attributes.SNEAKING_SPEED, Attributes.STEP_HEIGHT, Attributes.MOVEMENT_EFFICIENCY,
			Attributes.SAFE_FALL_DISTANCE);
		return ds.stream().mapToDouble(p::getAttributeValue).toArray();
	}

	private static double[] tru(double[] a, double[] b) {
		double[] ra = new double[a.length];
		for (int i = 0; i < a.length; i++) ra[i] = a[i] - b[i];
		return ra;
	}

	private static boolean bang(double[] a, double... b) {
		for (int i = 0; i < a.length; i++) if (!gan(a[i], b[i])) return false;
		return true;
	}

	/** Trong đất có, ngoài đất 0, đổi sang luật kia thì hết sau một nhịp giây thật. */
	private static void tamLuat(San san) {
		String[][] ds = {{"thoda", "tamvoi", "khom"}, {"thoda", "khom", "tamvoi"}, {"duongxa", "buoc", "roi"}, {"duongxa", "roi", "buoc"}};
		double[][] them = {{2, 0, 0, 0, 0}, {0, 0.3, 0, 0, 0}, {0, 0, 0.5, 1, 0}, {0, 0, 0, 0, 5}};
		double[][] goc = new double[1][];
		lam(() -> {
			soMoi();
			CoPhap.khaiLai();
			san.dung(san.p(), 0);
			CoPhap.moiGiay(san.p());
			goc[0] = thuocTinh(san.p());
		});
		for (int i = 0; i < ds.length; i++) {
			String[] ca = ds[i];
			double[] can = them[i], kia = them[i ^ 1];
			lam(() -> lanh(san, ca[0], ca[1], 1));
			cho(21);
			lam(() -> {
				double[] trong = tru(thuocTinh(san.p()), goc[0]);
				kiem(ca[1] + ": trong dat co", bang(trong, can), java.util.Arrays.toString(trong));
				san.dung(san.p(), CauHinh.banKinhDat + 2);
				CoPhap.moiGiay(san.p());
				double[] ngoai = tru(thuocTinh(san.p()), goc[0]);
				kiem(ca[1] + ": ngoai dat 0", bang(ngoai, 0, 0, 0, 0, 0), java.util.Arrays.toString(ngoai));
				san.dung(san.p(), 0);
				SoSu.so.luat.get(ca[0]).chon = ca[2];
				CoPhap.khaiLai();
			});
			cho(21);
			lam(() -> {
				double[] sau = tru(thuocTinh(san.p()), goc[0]);
				kiem(ca[1] + ": doi luat thi het trong 1 giay", bang(sau, kia), java.util.Arrays.toString(sau));
			});
		}
		lam(() -> lanh(san, "duongxa", "buoc", 1));
		cho(21);
		lam(() -> CongTac.dat("cosu.phap", false));
		cho(21);
		lam(() -> {
			double[] tat = tru(thuocTinh(san.p()), goc[0]);
			boolean rut = SoVung.manh(Level.OVERWORLD.identifier().toString(), san.o.getX(), san.o.getZ(), SoVung.Loai.BUOC) == 0;
			CongTac.dat("cosu.phap", true);
			kiem("tat cosu.phap: 0 modifier trong 1 giay, rut khoi SoVung", bang(tat, 0, 0, 0, 0, 0) && rut, java.util.Arrays.toString(tat) + " " + rut);
			lanh(san, "thoda", "tamvoi", 2);
			SoVung.khai("cosu-thu", List.of(new SoVung.Vung(Level.OVERWORLD.identifier().toString(), san.o.getX(), san.o.getZ(), 64, Map.of(SoVung.Loai.TAM_VOI, 1.0))));
			CoPhap.moiGiay(san.p());
			double[] chong = tru(thuocTinh(san.p()), goc[0]);
			kiem("lanh tho chong nhau cung luat: +2, khong cong", bang(chong, 2, 0, 0, 0, 0), java.util.Arrays.toString(chong));
			SoVung.khai("cosu-thu", List.of());
		});
		lam(() -> {
			String chieu = Level.OVERWORLD.identifier().toString();
			double x = san.o.getX(), z = san.o.getZ();
			lanh(san, "demtrang", "lang", 1);
			CoPhap.moiGiay(san.p());
			boolean trong = SoVung.manh(chieu, x, z, SoVung.Loai.LANG) > 0, ngoai = SoVung.manh(chieu, x + CauHinh.banKinhDat + 1, z, SoVung.Loai.LANG) == 0;
			boolean chuaSang = !san.p().hasEffect(MobEffects.NIGHT_VISION);
			SoSu.so.luat.get("demtrang").chon = "sang";
			CoPhap.khaiLai();
			CoPhap.moiGiay(san.p());
			kiem("lang: trong co, ngoai 0, doi luat thi het", trong && ngoai && chuaSang && SoVung.manh(chieu, x, z, SoVung.Loai.LANG) == 0, trong + " " + ngoai + " " + chuaSang);
			boolean coSang = san.p().hasEffect(MobEffects.NIGHT_VISION);
			san.dung(san.p(), CauHinh.banKinhDat + 2);
			CoPhap.moiGiay(san.p());
			boolean raNgoai = !san.p().hasEffect(MobEffects.NIGHT_VISION);
			san.dung(san.p(), 0);
			CoPhap.moiGiay(san.p());
			SoSu.so.luat.get("demtrang").chon = "lang";
			CoPhap.khaiLai();
			CoPhap.moiGiay(san.p());
			boolean doi = !san.p().hasEffect(MobEffects.NIGHT_VISION);
			kiem("sang: trong co, ngoai khong, doi luat thi het", coSang && raNgoai && doi, coSang + " " + raNgoai + " " + doi);
		});
	}

	private static void lanhTho(San san) {
		String chieu = Level.OVERWORLD.identifier().toString();
		double x = san.o.getX(), z = san.o.getZ();
		lanh(san, "thoda", "tamvoi", 2);
		boolean mot = SoVung.manh(chieu, x, z, SoVung.Loai.TAM_VOI) == 2 && SoVung.manh(chieu, x, z, SoVung.Loai.KHOM) == 0
			&& SoVung.manh(chieu, x + 129, z, SoVung.Loai.TAM_VOI) == 0 && SoVung.manh(chieu, x + 128, z, SoVung.Loai.TAM_VOI) == 2;
		kiem("2 vu mot nuoc: mot luat, ban kinh 128", mot, mot);
		lanh(san, "thoda", "tamvoi", 3);
		boolean hai = SoVung.manh(chieu, x + 192, z, SoVung.Loai.TAM_VOI) == 2 && SoVung.manh(chieu, x + 192, z, SoVung.Loai.KHOM) > 0
			&& SoVung.manh(chieu, x + 193, z, SoVung.Loai.TAM_VOI) == 0;
		kiem("3 vu mot nuoc: hai luat, ban kinh 192", hai, hai);
	}

	private static void chonLuat(San san) throws Exception {
		ServerPlayer p = san.p(), q = san.ban();
		moi(p, 60);
		moi(q, 60);
		soMoi();
		SoSu.Vu v = vu(san, "a", "thoda", SoSu.TrangThai.XONG);
		v.cong.add(p.getUUID());
		cayGhi(p).putLong("tt", 100);
		cayGhi(q).putLong("tt", 100);
		SoSu.so.phut = 500;
		kiem("chon luat: nguoi khong co cong bi tu choi", CoPhap.chon(q, "thoda", "tamvoi") != null && SoSu.so.luat.isEmpty() && HoSo.tanTinh(q) == 100, SoSu.so.luat.keySet());
		kiem("chon luat: nuoc khac, luat cua nuoc khac bi tu choi", CoPhap.chon(p, "chuong", "canh") != null && CoPhap.chon(p, "thoda", "canh") != null, "");
		String dau = CoPhap.chon(p, "thoda", "tamvoi");
		kiem("chon lan dau: 0 TT", dau == null && HoSo.tanTinh(p) == 100 && SoSu.so.luat.get("thoda").chon.equals("tamvoi"), dau);
		SoSu.so.phut = 519;
		kiem("chua du 20 phut: tu choi, khong tru", CoPhap.chon(p, "thoda", "khom") != null && HoSo.tanTinh(p) == 100, HoSo.tanTinh(p));
		SoSu.so.phut = 520;
		cayGhi(p).putLong("tt", 59);
		kiem("thieu TT: tu choi, khong tru", CoPhap.chon(p, "thoda", "khom") != null && HoSo.tanTinh(p) == 59 && SoSu.so.luat.get("thoda").chon.equals("tamvoi"), HoSo.tanTinh(p));
		cayGhi(p).putLong("tt", 100);
		String hai = CoPhap.chon(p, "thoda", "khom");
		kiem("doi lan hai: 60 TT", hai == null && HoSo.tanTinh(p) == 40 && SoSu.so.luat.get("thoda").chon.equals("khom"), hai + " " + HoSo.tanTinh(p));
	}

	private static void demSang(San san) {
		lam(() -> {
			san.p().removeAllEffects();
			lanh(san, "demtrang", "sang", 1);
		});
		VIEC.add(doi("co nhin dem", 40, () -> san.p().hasEffect(MobEffects.NIGHT_VISION)));
		int[] mat = new int[1];
		VIEC.add(i -> {
			MobEffectInstance e = san.p().getEffect(MobEffects.NIGHT_VISION);
			if (e == null || e.isAmbient()) mat[0]++;
			if (i < 110) return false;
			kiem("dung trong dat Dem Sang 5 giay: tick nao cung con hieu ung, khong ambient", mat[0] == 0, mat[0]);
			return true;
		});
		lam(() -> {
			ServerPlayer p = san.p();
			p.removeAllEffects();
			p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 6000, 0));
			CoPhap.moiGiay(p);
			san.dung(p, CauHinh.banKinhDat + 2);
			CoPhap.moiGiay(p);
			MobEffectInstance e = p.getEffect(MobEffects.NIGHT_VISION);
			kiem("thuoc nhin dem dai hon: khong dung, ra khoi dat van con", e != null && e.isVisible() && e.getDuration() > 5900, e);
			p.removeAllEffects();
			san.dung(p, 0);
			p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 280, 0, true, false, false));
			CoPhap.moiGiay(p);
			san.dung(p, CauHinh.banKinhDat + 2);
			CoPhap.moiGiay(p);
			MobEffectInstance g = p.getEffect(MobEffects.NIGHT_VISION);
			kiem("nhin dem cua giap: khong bi go khi ra khoi dat", g != null && g.isAmbient(), g);
			p.removeAllEffects();
			san.dung(p, 0);
		});
	}

	private static Mob quai(San san, double x, double z) {
		Mob m = EntityTypes.ZOMBIE.create(san.w, EntitySpawnReason.COMMAND);
		m.snapTo(san.o.getX() + x + 0.5, san.o.getY() + 1, san.o.getZ() + z + 0.5, 0, 0);
		m.setNoAi(true);
		m.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.STONE_BUTTON));
		m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
		m.setHealth(1000);
		for (String t : List.copyOf(m.entityTags())) if (t.startsWith("dqquai.hang.")) m.removeTag(t);
		san.w.addFreshEntity(m);
		QUAI.add(m);
		return m;
	}

	private static void boQuai() {
		QUAI.forEach(Entity::discard);
		QUAI.clear();
	}

	private static int tieng(San san) {
		int truoc = san.tieng;
		CoPhap.moiGiay(san.p());
		return san.tieng - truoc;
	}

	private static void chuongCanh(San san) {
		DungMay.dat(java.util.Set.of(), java.util.Set.of());
		lanh(san, "chuong", "canh", 1);
		// người thử nhìn về phía +z: sau lưng là -z
		quai(san, 0, 5);
		san.gio += 10_000;
		kiem("chuong canh: quai truoc mat khong keu", tieng(san) == 0, san.tieng);
		boQuai();
		quai(san, 0, -17);
		san.gio += 10_000;
		kiem("chuong canh: cach 17 khoi khong keu", tieng(san) == 0, san.tieng);
		boQuai();
		quai(san, 0, -5);
		san.gio += 10_000;
		kiem("chuong canh: quai sau lung co tieng", tieng(san) == 1, san.tieng);
		quai(san, 1, -6);
		san.gio += 20;
		kiem("chuong canh: chua du 2 giay khong keu", tieng(san) == 0, san.tieng);
		san.gio += 20;
		int con2 = tieng(san);
		san.gio += 40;
		int lai = tieng(san);
		kiem("chuong canh: con khac keu sau 2 giay; cung con trong 30 giay khong", con2 == 1 && lai == 0, con2 + " " + lai);
		san.gio += 600;
		kiem("chuong canh: sau 30 giay keu lai", tieng(san) == 1, san.tieng);
		// sang thế giới khác: bộ đếm tick về gần 0
		san.gio += 10_000;
		tieng(san);
		boQuai();
		quai(san, 0, -5);
		san.gio = 10;
		CoPhap.xoaTrangThai();
		kiem("chuong canh: don trang thai roi thi keu ngay du dong ho ve 0", tieng(san) == 1, san.tieng);
		SoSu.so.luat.get("chuong").chon = "do";
		CoPhap.khaiLai();
		san.gio += 10_000;
		kiem("chuong canh: doi luat thi het", tieng(san) == 0, san.tieng);
		boQuai();
	}

	private static int dong(San san, long them) {
		san.gio += them;
		int truoc = san.dong;
		CoPhap.moiGiay(san.p());
		return san.dong - truoc;
	}

	private static void chuongDo(San san) {
		ServerPlayer p = san.p();
		lanh(san, "chuong", "do", 1);
		SoSu.DiTich d = SoSu.so.di.values().iterator().next();
		d.hoKhai = san.o.offset(100, 0, 0);
		int[] lop = {1};
		CoPhap.lopCon = x -> lop[0];
		p.setShiftKeyDown(true);
		san.gio += 10_000;
		int a = dong(san, 0), b = dong(san, 59), c = dong(san, 1);
		kiem("chuong do: khom yen du 3 giay moi chi huong", a == 0 && b == 0 && c == 1 && san.chu.contains("hướng đông."), a + " " + b + " " + c + " " + san.chu);
		int e = dong(san, 1199), f = dong(san, 1);
		kiem("chuong do: 60 giay mot lan", e == 0 && f == 1, e + " " + f);
		lop[0] = 0;
		kiem("chuong do: ho da khai het thi im", dong(san, 2000) == 0, san.dong);
		lop[0] = 1;
		d.hoKhai = san.o.offset(1501, 0, 0);
		kiem("chuong do: ho cach 1501 khoi thi im", dong(san, 2000) == 0, san.dong);
		d.hoKhai = san.o.offset(100, 0, 0);
		p.setShiftKeyDown(false);
		kiem("chuong do: khong khom thi im", dong(san, 2000) + dong(san, 100) == 0, san.dong);
		p.setShiftKeyDown(true);
		SoSu.so.luat.get("chuong").chon = "canh";
		CoPhap.khaiLai();
		kiem("chuong do: doi luat thi het", dong(san, 2000) + dong(san, 100) == 0, san.dong);
		p.setShiftKeyDown(false);
	}

	private static void chetVaoLai(San san) {
		double[] goc = new double[1];
		lam(() -> {
			lanh(san, "thoda", "tamvoi", 1);
			CoPhap.moiGiay(san.p());
			goc[0] = san.p().getAttributeValue(Attributes.BLOCK_INTERACTION_RANGE) - 2;
			lenhMc(san.s, "player " + TEN + " kill");
		});
		VIEC.add(doi("nguoi gia ra de vao lai", 200, () -> san.p() == null));
		lam(() -> san.sinh(TEN));
		VIEC.add(doi("nguoi gia vao lai", 400, () -> san.p() != null));
		cho(25);
		lam(() -> {
			san.dung(san.p(), 0);
			CoPhap.moiGiay(san.p());
			CoPhap.moiGiay(san.p());
			double nay = san.p().getAttributeValue(Attributes.BLOCK_INTERACTION_RANGE);
			kiem("vao lai: khong cong doi", gan(nay - goc[0], 2), nay - goc[0]);
		});
	}

	/** Trung bình máu mất qua 40 đòn, hồi đầy trước mỗi đòn. */
	private static double don(ServerLevel w, LivingEntity nan, DamageSource s) {
		double tong = 0;
		for (int i = 0; i < 40; i++) {
			nan.setHealth(nan.getMaxHealth());
			nan.damageCooldownTime = 0;
			double truoc = nan.getHealth() + nan.getAbsorptionAmount();
			nan.hurtServer(w, s, 8);
			tong += truoc - nan.getHealth() - nan.getAbsorptionAmount();
		}
		nan.setHealth(nan.getMaxHealth());
		return tong / 40;
	}

	private static void satThuong(San san) throws Exception {
		ServerPlayer p = san.p();
		san.dung(p, 0);
		p.setGameMode(GameType.SURVIVAL);
		p.removeAllEffects();
		p.setAbsorptionAmount(0);
		Mob m = quai(san, 2, 0);
		DamageSource gay = san.w.damageSources().playerAttack(p), chiu = san.w.damageSources().mobAttack(m);
		soMoi();
		CoPhap.khaiLai();
		CoPhap.moiGiay(p);
		double g = don(san.w, m, gay), c = don(san.w, p, chiu);
		kiem("phep do sat thuong do duoc ca gay lan chiu (khac 0)", g > 0 && c > 0, g + " " + c + ", nguoi thu dang mien: " + p.isInvulnerableTo(san.w, chiu));
		for (String nuoc : List.of("thoda", "duongxa", "demtrang", "chuong")) {
			for (int i = 0; i < 3; i++) vu(san, nuoc + i, nuoc, SoSu.TrangThai.XONG);
		}
		CoPhap.khaiLai();
		CoPhap.moiGiay(p);
		String chieu = Level.OVERWORLD.identifier().toString();
		boolean du = true;
		// chỉ tám loại của Cổ Sử: enum còn loại của hệ khác, Cổ Sử không khai nên ở đây luôn bằng 0
		for (SoVung.Loai l : List.of(SoVung.Loai.TAM_VOI, SoVung.Loai.KHOM, SoVung.Loai.BUOC, SoVung.Loai.ROI, SoVung.Loai.LANG, SoVung.Loai.SANG, SoVung.Loai.CANH, SoVung.Loai.DO))
			du &= SoVung.manh(chieu, p.getX(), p.getZ(), l) > 0;
		double g2 = don(san.w, m, gay), c2 = don(san.w, p, chiu);
		kiem("du tam luat: sat thuong gay va chiu khong doi", du && g > 0 && c > 0 && Math.abs(g2 / g - 1) <= 0.008 && Math.abs(c2 / c - 1) <= 0.008,
			du + " " + g + " " + g2 + " " + c + " " + c2);
		boQuai();

		List<Object> ten = new ArrayList<>();
		for (String mang : List.of("gay", "chiu")) {
			for (Object x : (Object[]) tinh(HeSoMoi.class, mang)) {
				Method he = x.getClass().getDeclaredMethod("he");
				he.setAccessible(true);
				ten.add(he.invoke(x));
			}
		}
		kiem("HeSoMoi khong co nguon cosu", ten.stream().noneMatch(x -> x.toString().startsWith("cosu")), ten);
	}

	/** Số lượt trong 200 mà hàm kiểm chỗ sinh thật của game cho một quái vào chỗ này, lúc trời tối. */
	private static int sinhDuoc(ServerLevel w, BlockPos cho) throws Exception {
		StructureManager sm = w.structureManager();
		ChunkGenerator gen = w.getChunkSource().getGenerator();
		Method ds = NaturalSpawner.class.getDeclaredMethod("mobsAt", ServerLevel.class, StructureManager.class, ChunkGenerator.class, MobCategory.class, BlockPos.class);
		ds.setAccessible(true);
		WeightedList<?> co = (WeightedList<?>) ds.invoke(null, w, sm, gen, MobCategory.MONSTER, cho);
		MobSpawnSettings.SpawnerData mau = co.unwrap().stream().map(x -> (MobSpawnSettings.SpawnerData) ((Weighted<?>) x).value())
			.filter(x -> x.type() == EntityTypes.ZOMBIE).findFirst().orElseThrow(() -> new IllegalStateException("quan xa o san thu khong co xac song"));
		Method hop = NaturalSpawner.class.getDeclaredMethod("isValidSpawnPostitionForType", ServerLevel.class, MobCategory.class, StructureManager.class, ChunkGenerator.class,
			MobSpawnSettings.SpawnerData.class, BlockPos.MutableBlockPos.class, double.class);
		hop.setAccessible(true);
		Field toi = Level.class.getDeclaredField("skyDarken");
		toi.setAccessible(true);
		int cu = toi.getInt(w), duoc = 0;
		toi.setInt(w, 11);
		try {
			for (int i = 0; i < 200; i++) {
				if ((Boolean) hop.invoke(null, w, MobCategory.MONSTER, sm, gen, mau, cho.mutable(), 900.0)) duoc++;
			}
		} finally {
			toi.setInt(w, cu);
		}
		return duoc;
	}

	private static void datLang(San san) {
		BlockPos troi = san.o.offset(-3, 1, 3), mai = san.o.offset(3, 1, 3);
		lam(() -> {
			boQuai();
			san.dung(san.p(), 0);
			san.dung(san.ban(), 0);
			for (int x = 1; x <= 5; x++) for (int z = 1; z <= 5; z++) dat(san.w, san.o.offset(x, 4, z), Blocks.STONE);
		});
		cho(20);
		lam(() -> {
			lanh(san, "demtrang", "lang", 1);
			int ngoai = sinhDuoc(san.w, troi), duoi = sinhDuoc(san.w, mai);
			kiem("Dat Lang: 200 luot sinh ngoai troi: 0 con", ngoai == 0, ngoai);
			CongTac.dat("cosu.phap", false);
			CoPhap.moiGiay(san.p());
			int tat = sinhDuoc(san.w, troi), duoiTat = sinhDuoc(san.w, mai);
			CongTac.dat("cosu.phap", true);
			kiem("Dat Lang tat: ngoai troi sinh duoc", tat > 0, tat);
			kiem("Dat Lang: duoi mai khong doi", !san.w.canSeeSky(mai) && duoi > 0 && duoiTat > 0, san.w.canSeeSky(mai) + " " + duoi + " " + duoiTat);
		});
	}
}
