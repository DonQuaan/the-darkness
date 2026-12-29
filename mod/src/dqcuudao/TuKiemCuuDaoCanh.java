package dqcuudao;

import dqchung.CongTac;
import dqchung.HoSo;
import dqchung.KinhNghiem;
import dqchung.SoDo;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.LongSupplier;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stat;
import net.minecraft.stats.StatsCounter;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Tự kiểm cảnh giới, văn kiếp, bù giờ của Cửu Đạo, chỉ có trên server thử (cần Carpet): lệnh dq15-tukiem-cuudao-canh, kết quả ở log, dòng [Thu]. */
final class TuKiemCuuDaoCanh {
	private static final Logger LOG = LoggerFactory.getLogger("dqcuudao");
	private static final boolean BAT = "local-test-token-000000".equals(System.getenv("BRIDGE_TOKEN"));
	private static final String TEN = "ThuDaoCanh";
	private static final List<String> KHOA = List.of("cuudao", "cuudao.suc", "cuudao.kiep", "cuudao.chany");
	private static final Deque<Buoc> VIEC = new ArrayDeque<>();
	/** Các bước dọn: một bước hỏng thì bỏ phần còn lại và nhảy thẳng vào đây. */
	private static final List<Buoc> DON = new ArrayList<>();
	private static boolean dangDon;
	private static int dem, dat, hong;

	/** i là số tick từ lúc bước bắt đầu; true = xong bước. */
	private interface Buoc {
		boolean chay(int i) throws Exception;
	}

	private interface Viec {
		void chay() throws Exception;
	}

	private TuKiemCuuDaoCanh() {}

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
		CommandRegistrationCallback.EVENT.register((d, r, moi) -> d.register(Commands.literal("dq15-tukiem-cuudao-canh")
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
		LOG.info("[Thu] {} cuudao-canh: {} ({})", ok ? "DAT " : "HONG", ten, thay);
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

	@SuppressWarnings("unchecked")
	private static Map<Stat<?>, Integer> thongKe(ServerPlayer p) throws Exception {
		return (Map<Stat<?>, Integer>) truong(StatsCounter.class, "stats").get(p.getStats());
	}

	private static void ke(ServerPlayer p, Stat<?> s, int n) {
		p.getStats().setValue(p, s, n);
	}

	/** Đặt lại điểm: số đầu cho Khai Sơn, rồi lần lượt theo thứ tự Đạo, Đạo còn lại về 0. */
	private static void diem(ServerPlayer p, double... so) {
		for (Dao d : Dao.values()) TuVi.dat(p, d, d.ordinal() < so.length ? so[d.ordinal()] : 0);
	}

	private static void xp(ServerPlayer p, int so) {
		p.setExperienceLevels(0);
		p.setExperiencePoints(0);
		p.giveExperiencePoints(so);
	}

	private static void tui(ServerPlayer p, ItemStack... mon) {
		p.getInventory().clearContent();
		for (int i = 0; i < mon.length; i++) p.getInventory().setItem(i, mon[i].copy());
	}

	private static int dem(ServerPlayer p) {
		int n = 0;
		for (ItemStack s : p.getInventory().getNonEquipmentItems()) n += s.getCount();
		return n;
	}

	private static void hen(MinecraftServer s) {
		ServerLevel w = s.overworld();
		BlockPos sinh = w.getRespawnData().pos();
		BlockPos san = new BlockPos(sinh.getX() + 40, 200, sinh.getZ() + 8);
		Supplier<ServerPlayer> ai = () -> s.getPlayerList().getPlayerByName(TEN);
		boolean[] cu = new boolean[5];
		boolean[] daLuu = new boolean[1];
		UUID[] id = new UUID[1];
		LongSupplier gioCu = VanKiep.gio;
		long[] gio = {1_000_000};

		DON.add(buoc(() -> {
			VanKiep.gio = gioCu;
			CauHinh.doc(DqCuuDao.tepCauHinh());
			if (daLuu[0]) {
				CongTac.dat("cuudao", true); // khoá con chỉ ghi đúng nghĩa khi khoá cha bật
				for (int i = 1; i < 4; i++) CongTac.dat(KHOA.get(i), cu[i]);
				CongTac.dat("cuudao", cu[0]);
				CongTac.dat("sodo", cu[4]);
			}
			ServerPlayer p = ai.get();
			if (p == null) return;
			id[0] = p.getUUID();
			TuVi.quen(id[0]);
			CanhGioi.DUONG.remove(id[0]);
			p.getInventory().clearContent();
			xp(p, 0);
			thongKe(p).clear();
			((AttachmentTarget) p).removeAttached((AttachmentType<?>) truong(HoSo.class, "LOAI").get(null));
			lenhMc(s, "player " + TEN + " kill");
		}));
		DON.add(doi("nguoi gia ra", 200, () -> ai.get() == null));
		DON.add(buoc(() -> {
			if (id[0] != null) {
				((Map<?, ?>) truong(HoSo.class, "BANG").get(null)).remove(id[0]);
				Files.deleteIfExists(s.getWorldPath(LevelResource.ROOT).resolve("quantri/ho-so/ban-sao/" + id[0] + ".json"));
			}
			for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) w.setBlock(san.offset(x, 0, z), Blocks.AIR.defaultBlockState(), 18);
			LOG.info("[Thu] TONG: {} dat, {} hong", dat, hong);
		}));

		lam(() -> {
			cu[0] = CongTac.bat("cuudao");
			CongTac.dat("cuudao", true);
			for (int i = 1; i < 4; i++) cu[i] = CongTac.bat(KHOA.get(i));
			cu[4] = CongTac.bat("sodo");
			daLuu[0] = true;
			CongTac.dat("cuudao.kiep", true);
			CongTac.dat("sodo", true);
			CauHinh.doc(Path.of("khong-co-tep-nay"));
			VanKiep.gio = () -> gio[0];
			for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) w.setBlock(san.offset(x, 0, z), Blocks.STONE.defaultBlockState(), 18);
			lenhMc(s, "player " + TEN + " spawn at " + (san.getX() + 0.5) + " " + (san.getY() + 1) + " " + (san.getZ() + 0.5) + " facing 0 0 in minecraft:overworld in survival");
		});
		VIEC.add(doi("nguoi gia vao", 400, () -> ai.get() != null));
		// đồ phát lúc vào tới muộn vài nhịp
		cho(110);
		lam(() -> {
			ServerPlayer p = ai.get();
			id[0] = p.getUUID();
			p.setGameMode(GameType.SURVIVAL);
			p.getInventory().clearContent();
			buGio(p);
			TuVi.khaiMo(p);
			dieuKien(p);
			phi(p);
			vanKiep(p, gio);
		});
		lam(() -> {
			ServerPlayer p = ai.get();
			HoSo.ghiSo(p, CanhGioi.KHOA_QUA, 3);
			TuVi.xa(p);
			long canh = HoSo.docSo(p, CanhGioi.KHOA_CANH), qua = HoSo.docSo(p, CanhGioi.KHOA_QUA);
			double diem = TuVi.diem(p, Dao.KHAISON);
			// cùng đường PlayerList.respawn của người chết thật
			ServerPlayer moi = s.getPlayerList().respawn(p, false, Entity.RemovalReason.KILLED);
			moi.connection.player = moi;
			kiem("chet va hoi sinh giu canh, diem, dau qua kiep", moi != p && HoSo.docSo(moi, CanhGioi.KHOA_CANH) == canh && HoSo.docSo(moi, CanhGioi.KHOA_QUA) == qua
				&& TuVi.diem(moi, Dao.KHAISON) == diem && canh == 2 && qua == 3 && diem > 0, canh + " " + qua + " " + diem);
		});
		cho(40);
		lam(() -> kimDan(ai.get()));
		lam(TuKiemCuuDaoCanh::sangDon);
	}

	private static void buGio(ServerPlayer p) throws Exception {
		Map<Stat<?>, Integer> tk = thongKe(p);
		tk.clear();
		Map<Dao, Double> bu = BuGio.tinh(p);
		kiem("thong ke rong: bu 0", bu.isEmpty(), bu);

		ke(p, Stats.BLOCK_MINED.get(Blocks.DIAMOND_ORE), 10);
		ke(p, Stats.ITEM_USED.get(Items.BRICKS), 20);
		ke(p, Stats.BLOCK_MINED.get(Blocks.BRICKS), 5);
		ke(p, Stats.ITEM_CRAFTED.get(Items.DRIED_KELP), 100); // tháo ngược được: không tính
		bu = BuGio.tinh(p);
		kiem("bu nho: kim cuong 40, gach dat tru dao 3", bu.size() == 2 && Math.abs(bu.get(Dao.KHAISON) - 40) < 0.01 && Math.abs(bu.get(Dao.KIENTAO) - 3) < 0.01, bu);

		int lon = 10_000_000;
		for (Stat<?> st : List.of(Stats.CUSTOM.get(Stats.MOB_KILLS), Stats.CUSTOM.get(Stats.SPRINT_ONE_CM), Stats.CUSTOM.get(Stats.FISH_CAUGHT),
			Stats.CUSTOM.get(Stats.ANIMALS_BRED), Stats.CUSTOM.get(Stats.ENCHANT_ITEM), Stats.BLOCK_MINED.get(Blocks.DIAMOND_ORE), Stats.BLOCK_MINED.get(Blocks.WHEAT),
			Stats.ITEM_USED.get(Items.BRICKS), Stats.ITEM_CRAFTED.get(Items.BAKED_POTATO))) ke(p, st, st == Stats.CUSTOM.get(Stats.SPRINT_ONE_CM) ? 100 * lon : lon);
		bu = BuGio.tinh(p);
		double tong = 0, max = 0;
		for (double v : bu.values()) {
			tong += v;
			max = Math.max(max, v);
		}
		kiem("bu rat lon: moi Dao <= 800, tong <= 3000, khong Dao nao toi cap 10", bu.size() == 9 && max <= 800 && tong <= 3000.001 && tong > 2999 && Dao.cap(max) < 10, bu);
		tk.clear();
	}

	private static void dieuKien(ServerPlayer p) {
		diem(p, 200, 200, 100);
		xp(p, 100);
		String r = CanhGioi.dotPha(p);
		kiem("500 tu vi, khong Dao cap 5: chua len Luyen Khi", r != null && r.contains("cấp 5") && !r.contains("Tu vi") && CanhGioi.cua(p) == 0 && KinhNghiem.co(p) == 100, r);

		diem(p, 4000, 4000, 810, 0, 810, 810);
		List<String> chin = CanhGioi.thieu(p, 3);
		diem(p, 4000, 4000, 1000, 0, 810, 810);
		List<String> muoi = CanhGioi.thieu(p, 3);
		diem(p, 9000, 1000, 1000);
		List<String> lech = CanhGioi.thieu(p, 3);
		kiem("Kim Dan: 20,20,9 thieu; 20,20,10 du; 30,10,10 thieu", !chin.isEmpty() && muoi.isEmpty() && !lech.isEmpty(), chin + " " + muoi + " " + lech);
	}

	private static void phi(ServerPlayer p) throws Exception {
		diem(p, 250, 250);
		xp(p, 99);
		String r = CanhGioi.dotPha(p);
		kiem("Luyen Khi: 99 XP bi tu choi, XP con 99", r != null && CanhGioi.cua(p) == 0 && KinhNghiem.co(p) == 99, r + " " + KinhNghiem.co(p));
		CongTac.dat("cuudao.kiep", false);
		xp(p, 100);
		r = CanhGioi.dotPha(p);
		kiem("du 100 XP len canh 1 (kiep tat van len), XP tru dung 100", r == null && CanhGioi.cua(p) == 1 && KinhNghiem.co(p) == 0, r + " " + KinhNghiem.co(p));
		diem(p, 1000, 1000, 1000);
		tui(p, new ItemStack(Items.EMERALD, 16));
		xp(p, 1000);
		r = VanKiep.nop(p);
		kiem("kiep tat: nop van kiep bi tu choi", r != null && dem(p) == 16 && HoSo.docSo(p, CanhGioi.KHOA_QUA) == 0 && VanKiep.danhSach(p, 2).isEmpty(), r);
		CongTac.dat("cuudao.kiep", true);

		r = CanhGioi.dotPha(p);
		kiem("Truc Co chua qua kiep: tu choi, ngoc con 16", r != null && CanhGioi.cua(p) == 1 && dem(p) == 16 && KinhNghiem.co(p) == 1000, r);

		CanhGioi.quaKiep(p, 2);
		ItemStack rieng = new ItemStack(Items.EMERALD);
		rieng.set(DataComponents.CUSTOM_NAME, Component.literal("Ngoc rieng"));
		tui(p, new ItemStack(Items.EMERALD, 15), rieng);
		r = CanhGioi.dotPha(p);
		kiem("ngoc co ten rieng khong duoc tinh: khong mat gi", r != null && CanhGioi.cua(p) == 1 && dem(p) == 16 && KinhNghiem.co(p) == 1000, r);

		tui(p, new ItemStack(Items.EMERALD, 5), new ItemStack(Items.EMERALD, 5), new ItemStack(Items.EMERALD, 6));
		Field f = truong(SoDo.class, "CHO");
		r = CanhGioi.dotPha(p);
		boolean ghi = !SoDo.dangMo() || ((Queue<?>) f.get(null)).removeIf(d -> d.toString().contains("cuudao_dotpha") && d.toString().contains(p.getStringUUID()));
		kiem("16 ngoc ba o: len Truc Co, ngoc 0, qua ve 0", r == null && CanhGioi.cua(p) == 2 && dem(p) == 0 && KinhNghiem.co(p) == 0 && HoSo.docSo(p, CanhGioi.KHOA_QUA) == 0,
			r + " " + dem(p));
		kiem("dot pha ghi so do", ghi, SoDo.dangMo());
	}

	private static void vanKiep(ServerPlayer p, long[] gio) {
		HoSo.ghiSo(p, CanhGioi.KHOA_CANH, 1);
		HoSo.ghiChu(p, VanKiep.KHOA_VAN, "");
		diem(p, 2000, 1500, 1200);
		List<VanKiep.Mon> ds = VanKiep.danhSach(p, 2);
		List<VanKiep.Mon> baDao = VanKiep.chon(p.getUUID(), 2, List.of(Dao.KHAISON, Dao.SATPHAT, Dao.VIENDU));
		boolean lap = true;
		for (int i = 0; i < 5; i++) lap &= VanKiep.danhSach(p, 2).equals(ds);
		kiem("van kiep: 9 mon khac nhau, dung ba Dao cao nhat, goi lai giong het", ds.size() == 9 && ds.stream().map(VanKiep.Mon::mon).distinct().count() == 9
			&& ds.equals(baDao) && lap, HoSo.docChu(p, VanKiep.KHOA_VAN));
		TuVi.dat(p, Dao.DIENVIEN, 5000);
		kiem("Dao khac vuot len: danh sach van giu", VanKiep.danhSach(p, 2).equals(ds), HoSo.docChu(p, VanKiep.KHOA_VAN));

		int loi = 0;
		Dao[] dao = Dao.values();
		Set<List<VanKiep.Mon>> khac = new HashSet<>();
		for (int u = 0; u < 200; u++) {
			UUID gia = new UUID(u, u * 7919L);
			for (int canh = 2; canh <= 3; canh++) for (int k = 0; k < 9; k++) {
				List<VanKiep.Mon> m = VanKiep.chon(gia, canh, List.of(dao[k], dao[(k + 1) % 9], dao[(k + 2 + u % 6) % 9]));
				if (m.size() != 9 || m.stream().map(VanKiep.Mon::mon).distinct().count() != 9 || m.stream().anyMatch(x -> x.so() < 1 || x.so() > 64)) loi++;
				khac.add(m);
			}
		}
		kiem("200 uuid x 2 canh x nhieu bo ba: luon 9 mon khac nhau, so 1-64", loi == 0 && khac.size() > 1000, loi + " " + khac.size());

		ItemStack[] du = ds.stream().map(m -> new ItemStack(m.mon(), m.so())).toArray(ItemStack[]::new);
		int tong = ds.stream().mapToInt(VanKiep.Mon::so).sum();
		tui(p, du);
		p.getInventory().setItem(8, ItemStack.EMPTY);
		int con = dem(p);
		String r = VanKiep.nop(p), r2 = VanKiep.nop(p);
		kiem("nop thieu mot mon: khong tru", r != null && r2 != null && dem(p) == con && HoSo.docSo(p, CanhGioi.KHOA_QUA) == 0, r2);
		tui(p, du);
		r = VanKiep.nop(p);
		kiem("bam mot lan: khong tru", r != null && dem(p) == tong && HoSo.docSo(p, CanhGioi.KHOA_QUA) == 0, r);
		gio[0] += 16_000;
		r = VanKiep.nop(p);
		kiem("qua 15 giay: phai xac nhan lai", r != null && dem(p) == tong, r);
		gio[0] += 14_000;
		r = VanKiep.nop(p);
		kiem("bam hai lan: tru du, ghi qua kiep 2", r == null && dem(p) == 0 && HoSo.docSo(p, CanhGioi.KHOA_QUA) == 2, r + " " + dem(p));
		xp(p, 1000);
		tui(p, new ItemStack(Items.EMERALD, 16));
		r = CanhGioi.dotPha(p);
		if (SoDo.dangMo()) boSoDo(p);
		kiem("qua van kiep thi dot pha duoc", r == null && CanhGioi.cua(p) == 2, r);
	}

	/** Bỏ dòng sổ đo của bài thử trước khi xuống đĩa. */
	private static void boSoDo(ServerPlayer p) {
		try {
			((Queue<?>) truong(SoDo.class, "CHO").get(null)).removeIf(d -> d.toString().contains(p.getStringUUID()));
		} catch (Exception e) {
			throw new IllegalStateException(e);
		}
	}

	private static void kimDan(ServerPlayer p) {
		diem(p, 4000, 4000, 1000, 0, 1000);
		tui(p, new ItemStack(Items.EMERALD, 64));
		xp(p, 4000);
		String r = CanhGioi.dotPha(p);
		kiem("Kim Dan thieu thoi: khong mat ngoc, khong mat XP", r != null && CanhGioi.cua(p) == 2 && dem(p) == 64 && KinhNghiem.co(p) == 4000, r);
		tui(p, new ItemStack(Items.EMERALD, 64), new ItemStack(Items.NETHERITE_INGOT));
		r = CanhGioi.dotPha(p);
		if (SoDo.dangMo()) boSoDo(p);
		kiem("du phi: len Kim Dan", r == null && CanhGioi.cua(p) == 3 && dem(p) == 0 && KinhNghiem.co(p) == 0, r);
		r = CanhGioi.dotPha(p);
		kiem("canh 3 bam dot pha: bao da toi dinh", CanhGioi.TOI_DINH.equals(r), r);
	}
}
