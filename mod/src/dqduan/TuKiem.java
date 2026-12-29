package dqduan;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.arguments.StringArgument;
import dqchung.CongTac;
import dqchung.Guc;
import dqchung.LenhChoi;
import dqchung.SoDo;
import dqchung.SuKien;
import dqchung.TreoMay;
import java.util.Collection;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerSynchronizer;
import net.minecraft.world.inventory.RemoteSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.storage.LevelResource;
import org.jspecify.annotations.Nullable;

/**
 * Bộ tự kiểm, chỉ có trên server thử (tools/maythu.sh): lệnh console dqduan-tukiem (chạy lúc chưa ai online), kết quả ở log, dòng [Thu].
 * Kèm dqduan-thu (ép tình huống) và dqduan-xem (in màn hình của một người) cho phép thử với người giả Carpet.
 */
final class TuKiem {
	private static final boolean BAT = "local-test-token-000000".equals(System.getenv("BRIDGE_TOKEN"));
	private static int dat, hong;
	private static boolean choChay;
	/** Phần kéo dài nhiều tick (người giả Carpet, luồng đĩa): gọi mỗi tick tới khi trả true, rồi dọn và in TONG. */
	private static @Nullable BooleanSupplier hauKiem;
	private static Runnable donDep = () -> {};

	/** Người giả ghi lại tin được gửi cho mình. */
	private static final class Nguoi extends FakePlayer {
		final List<Component> tin = new ArrayList<>();

		Nguoi(ServerLevel w, String ten) {
			super(w, new GameProfile(UUID.randomUUID(), ten));
		}

		@Override
		public void sendSystemMessage(Component c) {
			if (tin != null) tin.add(c);
		}

		final List<String> tren = new ArrayList<>();

		@Override
		public void sendOverlayMessage(Component c) {
			if (tren != null) tren.add(c.getString());
		}

		String cuoi() {
			return tin.isEmpty() ? "" : tin.getLast().getString();
		}

		Nguoi o(double x, double y, double z) {
			setPos(x, y, z);
			return this;
		}
	}

	private TuKiem() {}

	/** Chạy ở tick kế chứ không trong lúc đang chạy lệnh: lệnh gọi từ trong lệnh bị game xếp hàng, không chạy ngay. */
	static void khoiDong() {
		if (BAT) ServerTickEvents.END_SERVER_TICK.register(s -> {
			if (choChay) {
				choChay = false;
				chayHet(s);
				return;
			}
			if (hauKiem == null) return;
			boolean xong;
			try {
				xong = hauKiem.getAsBoolean();
			} catch (Throwable e) {
				hong++;
				DqDuan.LOG.error("[Thu] HONG: nem loi o phan nhieu tick", e);
				xong = true;
			}
			if (xong) ketThuc();
		});
	}

	static void lenh(CommandDispatcher<CommandSourceStack> d) {
		if (!BAT) return;
		var quyen = CommandPermissionLevels.LEVEL_OWNERS;
		d.register(Commands.literal("dqduan-tukiem").requires(Commands.hasPermission(quyen)).executes(c -> {
			MinecraftServer s = c.getSource().getServer();
			if (c.getSource().getEntity() != null || !s.getPlayerList().getPlayers().isEmpty() || hauKiem != null) return 0;
			choChay = true;
			c.getSource().sendSuccess(() -> Component.literal("da hen, xem log [Thu]"), false);
			return 1;
		}));
		d.register(Commands.literal("dqduan-thu").requires(Commands.hasPermission(quyen)).then(Commands.argument("viec", StringArgument.greedyString()).executes(c -> {
			String[] a = StringArgument.getString(c, "viec").split(" ");
			String ra = thu(c.getSource().getServer(), a);
			c.getSource().sendSuccess(() -> Component.literal(ra), false);
			return 1;
		})));
	}

	private static ServerPlayer ai(MinecraftServer s, String ten) {
		ServerPlayer p = s.getPlayerList().getPlayerByName(ten);
		if (p == null) throw new IllegalArgumentException("khong co nguoi " + ten);
		return p;
	}

	private static String thu(MinecraftServer s, String[] a) {
		switch (a[0]) {
			case "mo" -> {
				So.d.mo.add(a[1]);
				So.luu();
			}
			case "raid" -> SuKien.raidDoiTrangThai(SuKien.TrangThaiRaid.valueOf(a[1]));
			case "boss" -> { // boss <mã> <trongRaid> <người đủ công,...> <người hạ lần đầu,...|->
				Set<UUID> du = new HashSet<>(), dau = new HashSet<>();
				for (String t : a[3].split(",")) du.add(ai(s, t).getUUID());
				if (!a[4].equals("-")) for (String t : a[4].split(",")) dau.add(ai(s, t).getUUID());
				SuKien.bossHa(a[1], du, dau, Boolean.parseBoolean(a[2]));
			}
			case "xem" -> {
				ServerPlayer p = ai(s, a[1]);
				return switch (a.length > 2 ? a[2] : "viec") {
					case "bang" -> Bang.man(p).json();
					default -> Viec.man(p).json();
				};
			}
			case "bam" -> Viec.bam(ai(s, a[1]), a.length > 3 ? a[3] : "viec", a[2]);
			case "bay" -> {
				ServerPlayer p = ai(s, a[1]);
				var ab = p.getAbilities();
				if (a.length > 2) { // cho người giả cất cánh
					p.onUpdateAbilities();
					ab.flying = a[2].equals("bay") && ab.mayfly; // như gói bay do máy người chơi gửi lên
				}
				return "mayfly=" + ab.mayfly + " flying=" + ab.flying + " dau=" + p.entityTags().contains(Bay.THE) + " roiCham=" + p.hasEffect(net.minecraft.world.effect.MobEffects.SLOW_FALLING)
					+ " vung=" + Bay.trongVung(p) + " duoc=" + Bay.duocBay(p) + " pos=" + p.blockPosition().toShortString();
			}
			case "den" -> { // den <người> <mã công trình>: tìm công trình gần nhất rồi đưa người đó vào giữa mảnh đầu tiên
				ServerPlayer p = ai(s, a[1]);
				ServerLevel w = p.level();
				var ct = w.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).get(net.minecraft.resources.Identifier.parse(a[2])).orElseThrow();
				var gan = w.getChunkSource().getGenerator().findNearestMapStructure(w, net.minecraft.core.HolderSet.direct(ct), p.blockPosition(), 100, false);
				var goc = w.getChunk(gan.getFirst().getX() >> 4, gan.getFirst().getZ() >> 4);
				var st = w.structureManager().getStartForStructure(ct.value(), goc);
				var h = st.getPieces().getFirst().getBoundingBox().getCenter();
				p.teleportTo(h.getX() + 0.5, h.getY(), h.getZ() + 0.5);
				return "den " + a[2] + " " + h.toShortString();
			}
			case "so" -> {
				return "chuong=" + So.d.chuong + " n=" + So.d.n + " gop=" + So.d.gop + " gopNguoi=" + So.d.gopNguoi.values() + " tim=" + So.d.tim + " thay=" + So.d.thay.size()
					+ " chienTich=" + So.d.chienTich.size() + " xayDem=" + So.d.xayDem + " mo=" + So.d.mo;
			}
			default -> throw new IllegalArgumentException("khong biet " + a[0]);
		}
		return "ok " + String.join(" ", a);
	}

	// ---------- Khung ----------
	private static void kiem(String ten, boolean ok, Object thay) {
		if (ok) dat++;
		else hong++;
		DqDuan.LOG.info("[Thu] {} {} ({})", ok ? "DAT " : "HONG", ten, thay);
	}

	private static void chayHet(MinecraftServer s) {
		dat = hong = 0;
		So.DuLieu that = So.d;
		List<Bay.Vung> canCuThat = Bay.canCu;
		boolean g2 = CongTac.bat("g2"), bay = CongTac.bat("g2.bay");
		CongTac.dat("g2", true);
		CongTac.dat("g2.bay", true);
		var chung = FabricLoader.getInstance().getObjectShare();
		Object docCu = chung.get("dqquantri:docVungNha");
		AtomicInteger daDoc = new AtomicInteger();
		chung.put("dqquantri:docVungNha", (Runnable) daDoc::incrementAndGet);
		donDep = () -> {
			So.d = that;
			Bay.canCu = canCuThat;
			CongTac.dat("g2", g2);
			CongTac.dat("g2.bay", bay);
			if (docCu != null) chung.put("dqquantri:docVungNha", docCu);
			SuKien.raidDoiTrangThai(SuKien.TrangThaiRaid.NGU);
			So.chotHet();
			So.ghiXong();
		};
		try {
			chay("so muc tieu", () -> mucTieu());
			chay("gop", () -> gop(s));
			chay("sang chuong", () -> sangChuong(s));
			chay("tim", () -> tim(s));
			chay("chien tich", () -> chienTich());
			chay("xay", () -> xay(s));
			chay("bay", () -> bay(s));
			chay("giao thua", () -> giaoThua());
			chay("ghi dia", () -> ghiDia(s));
			chay("thung gop", () -> thung(s));
			chay("phim G", () -> phimG(s));
			chay("goi y hop suc", () -> hopSuc(s));
			chay("chu nam sau", () -> chuSau());
			chay("vao lan dau", () -> vaoLanDau(s));
			chay("lenh op", () -> lenhOp(s));
			chay("trung cong trinh", () -> xayTrung(s));
			chay("so N dat tay", () -> datTay());
			chay("thanh day", () -> thanhDay());
			chay("bang dong bo tui", () -> dongBoTui(s));
			chay("so do", () -> soDo(s));
			chay("so lieu", () -> soLieu(s));
		} finally {
			hauKiem = nhieuTick(s, daDoc);
		}
	}

	private static void ketThuc() {
		hauKiem = null;
		donDep.run();
		DqDuan.LOG.info("[Thu] TONG: {} dat, {} hong", dat, hong);
	}

	private static void chay(String ten, Runnable r) {
		try {
			r.run();
		} catch (Throwable e) {
			hong++;
			DqDuan.LOG.error("[Thu] HONG: nem loi o " + ten, e);
		}
	}

	/** Sổ trắng: chương 1, N cho trước, mở chương từ lâu (hết trần mỗi người) hoặc vừa mở. */
	private static So.DuLieu soMoi(int n, boolean conTran) {
		So.chotHet();
		So.DuLieu d = So.d = new So.DuLieu();
		d.n = n;
		d.moLuc = System.currentTimeMillis() - (conTran ? 0 : 8 * So.NGAY_MS);
		return d;
	}

	private static String muc() {
		return So.mucGop() + "/" + So.mucTim() + "/" + So.mucChienTich() + "/" + So.mucXay();
	}

	// ---------- Các phép thử ----------
	private static void mucTieu() {
		So.DuLieu d = soMoi(2, false);
		kiem("N=2 chuong 1", muc().equals("3456/6/2/1"), muc());
		d.n = 5;
		kiem("N=5 chuong 1", muc().equals("8640/9/2/1"), muc());
		d.nuaGop = true;
		kiem("N=5 chuong 1 gop mot nua", muc().equals("4320/9/2/1"), muc());
		d.chuong = 2;
		kiem("chuong 2 khong con mot nua", muc().equals("8640/11/4/2"), muc());
		d.n = 10;
		d.chuong = 3;
		kiem("N=10 chuong 3", muc().equals("17280/18/6/3"), muc());
		d.chuong = 4;
		kiem("Ky Quan muc chuong 3", muc().equals("17280/18/6/3"), muc());
		d = soMoi(5, false);
		long nay = System.currentTimeMillis() / So.NGAY_MS;
		for (int i = 0; i < 12; i++) d.phut.put("u" + i, new java.util.LinkedHashMap<>(java.util.Map.of(Long.toString(nay - i % 3), 30)));
		d.phut.put("it", new java.util.LinkedHashMap<>(java.util.Map.of(Long.toString(nay), 29)));
		d.phut.put("cu", new java.util.LinkedHashMap<>(java.util.Map.of(Long.toString(nay - 7), 500)));
		kiem("N: du 30 phut trong 7 ngay", So.soNguoiHoatDong() == 12, So.soNguoiHoatDong());
		Lenh.datN(7);
		kiem("/duan n luc chua ai lam: ap dung ngay", So.d.n == 7, So.d.n);
		So.d.gop.put("da", 1);
		Lenh.datN(3);
		kiem("/duan n giua chuong: khong doi so chuong nay", So.d.n == 7 && So.d.nDat == 3 && So.mucGop() == 12096, So.d.n + " " + So.d.nDat);
	}

	private static ItemStack chong(net.minecraft.world.item.Item i, int so) {
		return new ItemStack(i, so);
	}

	private static void gop(MinecraftServer s) {
		ServerLevel w = s.overworld();
		Nguoi a = new Nguoi(w, "GopA"), b = new Nguoi(w, "GopB");
		soMoi(5, true); // muc 8640, moi loai 4320, moi nguoi 4320
		ItemStack x = chong(Items.DIRT, 64);
		kiem("sai loai: khong lay", Gop.nhan(a, x).ly() == Gop.Ly.SAI_LOAI && x.getCount() == 64, x);
		x = chong(Items.COBBLESTONE, 64);
		x.set(DataComponents.CUSTOM_NAME, Component.literal("Đá quý"));
		kiem("do co ten: khong lay", Gop.nhan(a, x).ly() == Gop.Ly.DO_LA && x.getCount() == 64 && So.daGop() == 0, x.getCount());
		x = chong(Items.OAK_LOG, 64);
		x.set(DataComponents.MAX_STACK_SIZE, 99);
		kiem("do co component la: khong lay", Gop.nhan(a, x).ly() == Gop.Ly.DO_LA, x);
		kiem("da tron, da cuoi, go, cat do, kinh, khoi slime/ngoc/xuong dung loai",
			Gop.loai(chong(Items.STONE, 1)) == 0 && Gop.loai(chong(Items.COBBLESTONE, 1)) == 0 && Gop.loai(chong(Items.CRIMSON_STEM, 1)) == 1 && Gop.loai(chong(Items.RED_SAND, 1)) == 2
				&& Gop.loai(chong(Items.GLASS, 1)) == 2 && Gop.loai(chong(Items.SLIME_BLOCK, 1)) == 3 && Gop.loai(chong(Items.EMERALD_BLOCK, 1)) == 3 && Gop.loai(chong(Items.BONE_BLOCK, 1)) == 3
				&& Gop.loai(chong(Items.OAK_PLANKS, 1)) == -1 && Gop.loai(chong(Items.DEEPSLATE, 1)) == -1, "");
		x = chong(Items.SLIME_BLOCK, 10);
		var kq = Gop.nhan(a, x);
		kiem("do nen 1 khoi tinh 9", kq.soMon() == 10 && kq.soKhoi() == 90 && So.daGop() == 90 && x.isEmpty(), kq);
		So.d.gop.put("go", 4300);
		x = chong(Items.OAK_LOG, 64);
		kq = Gop.nhan(a, x);
		kiem("moi loai toi da nua thanh: lay 20, tra 44", kq.soKhoi() == 20 && x.getCount() == 44, kq + " con " + x.getCount());
		kiem("loai day thi tu choi", Gop.nhan(a, x).ly() == Gop.Ly.DAY_LOAI, "");
		// tran mot nguoi: a da co 110
		So.d.gopNguoi.put(a.getStringUUID(), 4300);
		x = chong(Items.COBBLESTONE, 64);
		kq = Gop.nhan(a, x);
		kiem("gop qua tran nguoi: lay 20, tra 44", kq.soKhoi() == 20 && x.getCount() == 44, kq);
		kq = Gop.nhan(a, x);
		kiem("het phan minh thi tu choi", kq.ly() == Gop.Ly.TRAN_NGUOI && x.getCount() == 44, kq);
		int truoc = So.daGop();
		var k1 = Gop.nhan(b, chong(Items.SAND, 64));
		var k2 = Gop.nhan(b, chong(Items.STONE, 64));
		var k3 = Gop.nhan(a, chong(Items.SAND, 64));
		kiem("hai nguoi gop cung tick: cong dung", So.daGop() == truoc + 128 && k1.soKhoi() == 64 && k2.soKhoi() == 64 && k3.ly() == Gop.Ly.TRAN_NGUOI, So.daGop() - truoc);
		So.d.moLuc -= 8 * So.NGAY_MS;
		kiem("sau 7 ngay that tran nguoi tu go", Gop.nhan(a, chong(Items.SAND, 64)).soKhoi() == 64, "");
		So.d.n = 2;
		So.d.moLuc = System.currentTimeMillis();
		kiem("N=2 khong co tran nguoi", !So.coTran(), So.d.n);
		soMoi(5, false);
		So.d.nuaGop = true; // muc 4320 -> con 5
		So.d.gop.put("da", 2160);
		So.d.gop.put("go", 2155);
		x = chong(Items.BONE_BLOCK, 3);
		kq = Gop.nhan(a, x);
		kiem("do nen khi con thieu 5: lay 1 khoi, tinh 5, tra 2", kq.soMon() == 1 && kq.soKhoi() == 5 && x.getCount() == 2 && So.daGop() == 4320, kq);
		kiem("thanh Gop day thi tu choi", Gop.nhan(a, chong(Items.SAND, 1)).ly() == Gop.Ly.DAY_THANH, "");
		soMoi(5, false);
		a.getAbilities().instabuild = true;
		a.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
		kiem("che do sang tao khong gop duoc", Gop.nhan(a, chong(Items.STONE, 1)).ly() == Gop.Ly.SANG_TAO, a.isCreative());
		a.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		CongTac.dat("g2", false);
		x = chong(Items.STONE, 5);
		kiem("cong tac g2 tat: khong lay", Gop.nhan(a, x).ly() == Gop.Ly.TAT && x.getCount() == 5 && So.daGop() == 0, "");
		CongTac.dat("g2", true);
	}

	private static void sangChuong(MinecraftServer s) {
		So.DuLieu d = soMoi(2, false); // 3456/6/2/1
		d.gop.put("da", 1728);
		d.gop.put("go", 1728);
		for (int i = 0; i < 4; i++) d.tim.add("x:" + i);
		d.chienTich.add(new So.ChienTich());
		d.chienTich.add(new So.ChienTich());
		So.kiemDay();
		kiem("moi 2 thanh day thi chua sang chuong", So.d.chuong == 1 && !So.d.mo.contains("bay.cancu"), So.d.chuong);
		d.xayDem = 1;
		So.kiemDay();
		kiem("3 thanh day: sang chuong 2, mo bay trong can cu", So.d.chuong == 2 && So.d.mo.contains("bay.cancu"), So.d.mo);
		kiem("thanh day ve 0, thanh do mang sang nguyen", So.daGop() == 0 && So.d.chienTich.isEmpty() && So.d.xayDem == 0 && So.d.tim.size() == 4, So.d.tim.size());
		kiem("chuong 2 tinh lai N (chua co so do: 2)", So.d.n == 2 && !So.d.kyQuan, So.d.n);
		for (int c = 2; c <= 3; c++) {
			So.d.gop.put("da", So.mucGop());
			So.d.xayDem = So.mucXay();
			while (So.d.chienTich.size() < So.mucChienTich()) So.d.chienTich.add(new So.ChienTich());
			So.kiemDay();
		}
		kiem("xong chuong 3: mo vung nha va bay vung nha, sang Ky Quan", So.d.chuong == 4 && So.d.kyQuan && So.d.mo.containsAll(List.of("vungnha", "bay.vungnha")), So.d.mo);
		So.d.tenKyQuan = "Tháp Mây";
		So.d.gop.put("da", So.mucGop());
		So.d.xayDem = So.mucXay();
		while (So.d.chienTich.size() < So.mucChienTich()) So.d.chienTich.add(new So.ChienTich());
		So.kiemDay();
		kiem("xong Ky Quan: ghi ten, mo Ky Quan ke", So.d.chuong == 5 && So.d.kyQuanXong.equals(List.of("Tháp Mây")) && So.d.tenKyQuan.isEmpty(), So.d.kyQuanXong);
	}

	private static void tim(MinecraftServer s) {
		ServerLevel w = s.overworld();
		Nguoi a = new Nguoi(w, "TimA"), b = new Nguoi(w, "TimB");
		kiem("doc duoc congtrinh.json cua quantri", Tim.BANG.size() > 500, Tim.BANG.size());
		var cap1 = Tim.BANG.entrySet().stream().filter(e -> e.getValue().cap() >= 1).map(java.util.Map.Entry::getKey).sorted().limit(12).toList();
		var cap0 = Tim.BANG.entrySet().stream().filter(e -> e.getValue().cap() == 0).findFirst().orElseThrow().getKey();
		soMoi(5, true); // thanh 9, moi nguoi 5
		Tim.gap(a, cap0, "o|0|0");
		Tim.gap(a, "khong:co", "o|0|1");
		kiem("cap 0 va ma la khong tinh", So.d.tim.isEmpty(), So.d.tim);
		Tim.gap(a, cap1.get(0), "o|1|0");
		Tim.gap(a, cap1.get(0), "o|9|9");
		Tim.gap(b, cap1.get(0), "o|9|8");
		kiem("moi loai tinh mot lan", So.d.tim.size() == 1, So.d.tim);
		for (int i = 1; i < 7; i++) Tim.gap(a, cap1.get(i), "o|1|" + i);
		kiem("mot nguoi toi da nua thanh Tim (5/9)", So.d.tim.size() == 5 && So.d.timNguoi.get(a.getStringUUID()) == 5, So.d.tim.size());
		kiem("loai bi chan khong bi danh dau, co bao", !So.d.timSuotDoi.contains(cap1.get(5)) && a.cuoi().contains("Rủ một bạn"), a.cuoi());
		Tim.gap(b, cap1.get(5), "o|2|5");
		kiem("ban khac tinh duoc loai de danh", So.d.tim.size() == 6 && So.d.timSuotDoi.contains(cap1.get(5)), So.d.tim.size());
		So.d.moLuc -= 8 * So.NGAY_MS;
		for (int i = 6; i < 12; i++) Tim.gap(a, cap1.get(i), "o|3|" + i);
		kiem("thanh day thi khong tieu them loai", So.d.tim.size() == 9 && So.d.timSuotDoi.size() == 9, So.d.timSuotDoi.size());
		soMoi(5, false);
		Tim.thay(cap1.get(0), So.chieu(w), 1000, 64, 0);
		Tim.thay(cap1.get(1), So.chieu(w), 0, 64, -300);
		a.o(0, 100, 0);
		var g = Tim.ganNhat(a, 20);
		kiem("cong trinh da thay gan nhat, chua ai vao", g != null && g.getKey().equals(cap1.get(1)) && Tim.huong(g.getValue().x, g.getValue().z).equals("Bắc"), g == null ? null : g.getKey());
		Tim.thay(cap1.get(1), So.chieu(w), 0, 38, -300);
		kiem("ban cu ghi nham do cao thi sua lai", So.d.thay.get(cap1.get(1)).y == 38, So.d.thay.get(cap1.get(1)).y);
		Tim.thay(cap1.get(1), So.chieu(w), 500, 20, -300);
		kiem("cung loai o cho khac thi giu cho cu", So.d.thay.get(cap1.get(1)).x == 0 && So.d.thay.get(cap1.get(1)).y == 38, So.d.thay.get(cap1.get(1)).x);
		var manh = new net.minecraft.world.level.levelgen.structure.StructurePiece(net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType.SHIPWRECK_PIECE, 0,
			new net.minecraft.world.level.levelgen.structure.BoundingBox(0, 90, 0, 10, 98, 10)) {
			@Override
			protected void addAdditionalSaveData(net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext c, net.minecraft.nbt.CompoundTag t) {}

			@Override
			public void postProcess(net.minecraft.world.level.WorldGenLevel l, net.minecraft.world.level.StructureManager m, net.minecraft.world.level.chunk.ChunkGenerator g,
				net.minecraft.util.RandomSource r, net.minecraft.world.level.levelgen.structure.BoundingBox b, net.minecraft.world.level.ChunkPos c, BlockPos p) {}
		};
		var tau = new net.minecraft.world.level.levelgen.structure.StructureStart(w.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).getValue(net.minecraft.resources.Identifier.parse("minecraft:shipwreck")), new net.minecraft.world.level.ChunkPos(0, 0), 0, new net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer(List.of(manh)));
		tau.getBoundingBox(); // game hỏi lúc chưa đặt khối nên hộp nhớ là Y 90
		manh.move(0, -60, 0);
		kiem("xac tau o dat vua sinh: do cao lay tu manh da dat", Tim.tam(tau).getY() == 34 && tau.getBoundingBox().getCenter().getY() == 94, Tim.tam(tau).getY() + ", hop nho " + tau.getBoundingBox().getCenter().getY());
		kiem("huong dong, nam, tay bac", Tim.huong(10, 0).equals("Đông") && Tim.huong(0, 10).equals("Nam") && Tim.huong(-7, -7).equals("Tây Bắc"), "");
	}

	private static void chienTich() {
		UUID cu = UUID.randomUUID(), moi = UUID.randomUUID();
		So.DuLieu d = soMoi(5, false);
		d.chuong = 2; // thanh 4
		SuKien.bossHa("moc_tinh", Set.of(cu), Set.of(cu), false);
		kiem("boss nhom chua ai ha", d.chienTich.size() == 1 && d.chienTich.getLast().loai.equals("boss"), d.chienTich.size());
		SuKien.bossHa("moc_tinh", Set.of(cu), Set.of(), false);
		SuKien.bossHa("moc_tinh", Set.of(moi), Set.of(moi), false);
		kiem("ha lai, hoac mot minh: khong tinh", d.chienTich.size() == 1, d.chienTich.size());
		SuKien.bossHa("moc_tinh", Set.of(cu, moi), Set.of(moi), false);
		kiem("diu ban (co nguoi cu va ban ha lan dau)", d.chienTich.size() == 2 && d.chienTich.getLast().loai.equals("diu"), d.chienTich.size());
		SuKien.bossHa("tho_mo", Set.of(cu, moi), Set.of(cu, moi), true);
		kiem("boss trong raid khong tinh rieng", d.chienTich.size() == 2 && !d.bossNhom.contains("tho_mo") && d.daHa.get("tho_mo").size() == 2, d.chienTich.size());
		SuKien.raidThang(Set.of(cu, moi));
		kiem("thang raid", d.chienTich.size() == 3 && d.chienTich.getLast().loai.equals("raid"), d.chienTich.size());
		SuKien.raidThang(Set.of(cu));
		SuKien.raidThang(Set.of(cu));
		kiem("thanh Chien tich khong vuot muc", d.chienTich.size() == 4, d.chienTich.size());
	}

	private static void xay(MinecraftServer s) {
		ServerLevel w = s.overworld();
		Nguoi a = new Nguoi(w, "XayA"), b = new Nguoi(w, "XayB"), c = new Nguoi(w, "XayC");
		So.DuLieu d = soMoi(5, false);
		d.chuong = 2; // thanh 2
		a.o(100.5, 100, 100.5);
		Xay.lenh(a, new String[0]);
		a.o(95.5, 100, 95.5);
		Xay.lenh(a, new String[] {"goc1"});
		a.o(96.5, 100, 96.5);
		Xay.lenh(a, new String[] {"goc2"});
		kiem("goc qua gan: khong nhan", a.cuoi().contains("nhỏ quá"), a.cuoi());
		a.o(300.5, 100, 300.5);
		Xay.lenh(a, new String[] {"goc2"});
		kiem("hop to qua: khong nhan", a.cuoi().contains("to quá"), a.cuoi());
		a.o(105.5, 100, 105.5);
		Xay.lenh(a, new String[] {"goc2"});
		Xay.ten(a, new String[] {"x"});
		kiem("ten 1 chu: khong nhan", d.xay.isEmpty(), a.cuoi());
		Xay.ten(a, new String[] {"Nhà", "Gỗ§c"});
		kiem("khanh thanh, bo dau mau", d.xay.size() == 1 && d.xay.getFirst().ten.equals("Nhà Gỗc"), d.xay.isEmpty() ? a.cuoi() : d.xay.getFirst().ten);
		int id = d.xay.getFirst().id;
		a.o(100.5, 100, 100.5);
		Xay.ghe(a, new String[] {"" + id});
		kiem("chu nha khong tu ghe", d.xay.getFirst().ghe.isEmpty(), a.cuoi());
		b.o(130.5, 100, 100.5);
		Xay.ghe(b, new String[] {"" + id});
		kiem("chua toi noi: khong tinh", d.xay.getFirst().ghe.isEmpty(), b.cuoi());
		b.o(101.5, 100, 101.5);
		c.o(102.5, 100, 102.5);
		for (int i = 0; i < 6; i++) d.phut.put("n" + i, new java.util.LinkedHashMap<>(java.util.Map.of(Long.toString(System.currentTimeMillis() / So.NGAY_MS), 40)));
		kiem("nhom tu 4 nguoi can 2 ban ghe", Xay.canGhe() == 2, Xay.canGhe());
		Xay.ghe(b, new String[] {"" + id});
		Xay.ghe(b, new String[] {"" + id});
		kiem("mot ban chua du", !d.xay.getFirst().xong && d.xayDem == 0, d.xay.getFirst().ghe.size());
		Xay.ghe(c, new String[] {"" + id});
		kiem("du hai ban: cong trinh xong", d.xay.getFirst().xong && d.xayDem == 1, d.xayDem);
		b.o(100.5, 100, 100.5);
		Xay.lenh(b, new String[0]);
		b.o(96.5, 100, 96.5);
		Xay.lenh(b, new String[] {"goc1"});
		b.o(104.5, 100, 104.5);
		Xay.lenh(b, new String[] {"goc2"});
		kiem("khanh thanh lai cung cho: khong nhan", b.cuoi().contains("đã khánh thành"), b.cuoi());
		b.o(500.5, 100, 500.5);
		Xay.lenh(b, new String[0]);
		b.o(200.5, 100, 200.5);
		Xay.lenh(b, new String[] {"goc1"});
		b.o(210.5, 100, 210.5);
		Xay.lenh(b, new String[] {"goc2"});
		kiem("bam Khanh thanh ngoai cong trinh: khong nhan", b.cuoi().contains("đứng trong công trình"), b.cuoi());
		d.phut.clear();
		d.n = 3;
		kiem("nhom duoi 4: mot ban la du", Xay.canGhe() == 1, Xay.canGhe());
	}

	/** Giờ nhắc và giờ bắn pháo hoa giao thừa. */
	private static void giaoThua() {
		long no = GiaoThua.NO, ban = GiaoThua.BAN;
		kiem("giao thua: dung 0 gio 1/1/2027 gio Viet Nam", java.time.Instant.ofEpochSecond(no).toString().equals("2026-12-31T17:00:00Z") && no - ban == 8, no);
		kiem("giao thua: truoc 10 phut thi cho", GiaoThua.xem(no - 601, 0, true) == 0, "");
		kiem("giao thua: con 10 phut thi nhac lan mot", GiaoThua.xem(no - 600, 0, true) == 1 && GiaoThua.xem(no - 61, 1, true) == 1, "");
		kiem("giao thua: con 1 phut thi nhac lan hai", GiaoThua.xem(no - 60, 1, true) == 2 && GiaoThua.xem(ban - 1, 2, true) == 2, "");
		kiem("giao thua: dung gio, co nguoi thi ban", GiaoThua.xem(ban, 2, true) == 3, "");
		kiem("giao thua: dung gio, khong ai thi doi", GiaoThua.xem(ban, 2, false) == 2 && GiaoThua.xem(ban, -1, false) == 2, "");
		kiem("giao thua: co nguoi vao tre trong 5 phut thi ban bu", GiaoThua.xem(no + 300, 2, true) == 3 && GiaoThua.xem(no + 300, 2, false) == 2, "");
		kiem("giao thua: qua 5 phut thi thoi", GiaoThua.xem(no + 301, 2, false) == 3 && GiaoThua.xem(no + 301, -1, true) == 3, "");
	}

	private static void bay(MinecraftServer s) {
		ServerLevel w = s.overworld();
		Nguoi a = new Nguoi(w, "BayA");
		So.DuLieu d = soMoi(5, false);
		Bay.canCu = List.of(new Bay.Vung(So.chieu(w), -20, -64, -20, 20, 319, 20));
		a.o(0.5, 150, 0.5);
		Bay.xet(a);
		kiem("chua mo thuong: khong bay", !a.getAbilities().mayfly, "");
		d.mo.add("bay.cancu");
		Bay.xet(a);
		kiem("trong can cu: duoc bay", a.getAbilities().mayfly && a.entityTags().contains(Bay.THE), a.getAbilities().mayfly);
		a.getAbilities().flying = true;
		a.o(40.5, 150, 0.5);
		Bay.xet(a);
		kiem("ra khoi vung: tat, roi cham", !a.getAbilities().mayfly && !a.getAbilities().flying && a.hasEffect(net.minecraft.world.effect.MobEffects.SLOW_FALLING), a.getAbilities().flying);
		a.removeAllEffects();
		a.o(0.5, 150, 0.5);
		Bay.xet(a);
		a.o(40.5, 150, 0.5);
		a.setOnGround(false);
		Bay.xet(a);
		kiem("ra vung giua khong trung du chua bam bay: van roi cham", !a.getAbilities().mayfly && a.hasEffect(net.minecraft.world.effect.MobEffects.SLOW_FALLING), "");
		a.removeAllEffects();
		Bay.giuRoi(a);
		kiem("Roi cham het giua chung (con lo lung): duoc cho lai", a.entityTags().contains(Bay.THE_ROI) && a.hasEffect(MobEffects.SLOW_FALLING), a.entityTags());
		a.setOnGround(true);
		Bay.giuRoi(a);
		kiem("dap dat: bo dau dang roi", !a.entityTags().contains(Bay.THE_ROI), a.entityTags());
		a.setOnGround(false);
		a.removeAllEffects();
		a.o(0.5, 150, 0.5);
		Bay.xet(a);
		Bay.trungDon(a);
		kiem("trung don: tat ngay", !a.getAbilities().mayfly && !Bay.duocBay(a), "");
		Bay.roi(a); // xoa dau trung don
		Bay.xet(a);
		kiem("het dau trung don thi bay lai", a.getAbilities().mayfly, "");
		SuKien.raidDoiTrangThai(SuKien.TrangThaiRaid.BAO);
		Bay.xet(a);
		kiem("rung chuong: tat", !a.getAbilities().mayfly, "");
		SuKien.raidDoiTrangThai(SuKien.TrangThaiRaid.DANH);
		Bay.xet(a);
		kiem("dang raid: tat", !a.getAbilities().mayfly, "");
		SuKien.raidDoiTrangThai(SuKien.TrangThaiRaid.SANG);
		Bay.xet(a);
		kiem("chuong sang: van bay", a.getAbilities().mayfly, "");
		var boss = dqboss.RaidApi.goi("moc_tinh", w, new net.minecraft.world.phys.Vec3(60.5, 150, 0.5), 1, 1, 1, "dqduan.thu");
		kiem("goi duoc boss thu", boss != null, boss);
		if (boss != null) {
			Bay.xet(a);
			kiem("co tran boss trong 96 khoi: tat", !a.getAbilities().mayfly, Cau.coBossGan(w, a.position()));
			boss.tan();
		}
		Bay.xet(a);
		kiem("het tran boss thi bay lai", a.getAbilities().mayfly, "");
		a.getAbilities().flying = true;
		boolean guc = Guc.ep(a, true);
		Bay.xet(a);
		kiem("guc giua troi: thoi bay, roi cham xuong cho ban toi cuu", guc && !a.getAbilities().flying && a.hasEffect(MobEffects.SLOW_FALLING), "guc " + guc + " bay " + a.getAbilities().flying);
		a.tin.clear();
		Viec.bam(a, "viec", "quaylai");
		Viec.bam(a, "viec", "venha");
		kiem("guc: nut Quay lai, Ve nha trong man phim G bao chua dung duoc", a.tin.stream().filter(c -> c.getString().equals(Guc.CHUA_DUNG)).count() == 2, a.tin);
		Guc.ep(a, false);
		a.removeAllEffects();
		Bay.xet(a);
		kiem("duoc cuu thi bay lai", a.getAbilities().mayfly, "");
		CongTac.dat("g2.bay", false);
		Bay.xet(a);
		kiem("cong tac g2.bay tat: go", !a.getAbilities().mayfly && !a.entityTags().contains(Bay.THE), "");
		CongTac.dat("g2.bay", true);
		a.getAbilities().mayfly = true; // quyen cua noi khac
		a.o(40.5, 150, 0.5);
		Bay.xet(a);
		kiem("khong go quyen bay do noi khac cap", a.getAbilities().mayfly, "");
		a.getAbilities().mayfly = false;
		a.o(0.5, 150, 0.5);
		Bay.xet(a);
		a.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
		a.o(40.5, 150, 0.5);
		Bay.xet(a);
		kiem("sang tao: khong dung toi", a.getAbilities().mayfly && !a.entityTags().contains(Bay.THE), "");
		a.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
	}

	private static void ghiDia(MinecraftServer s) {
		Nguoi a = new Nguoi(s.overworld(), "GhiA"), b = new Nguoi(s.overworld(), "GhiB");
		soMoi(5, false);
		Gop.nhan(a, chong(Items.STONE, 64));
		Gop.nhan(b, chong(Items.OAK_LOG, 10));
		So.luu();
		So.ghiXong();
		kiem("do gop chua duoc ghi truoc khi tui nguoi choi ghi", docTep("\"da\":64") == false && docTep("\"go\":10") == false, So.chuGhi().substring(0, 60));
		try { // đúng đường mọi hệ dùng để ghi túi (tự lưu, saveAll của hệ khác): ghi túi của ai thì sổ ghi có phần của người đó
			var luu = net.minecraft.server.players.PlayerList.class.getDeclaredMethod("save", ServerPlayer.class);
			luu.setAccessible(true);
			luu.invoke(s.getPlayerList(), a);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
		So.ghiXong();
		kiem("nguoi thoat: chi phan cua ho vao so", docTep("\"da\":64") && !docTep("\"go\":10") && So.daGop() == 74, So.daGop());
		So.chotHet();
		So.ghiXong();
		kiem("luc game luu: moi phan vao so", docTep("\"go\":10"), "");
		boolean doc = So.doc();
		kiem("doc lai so: khong mat, khong nhan doi", doc && So.daGop() == 74 && So.d.gopNguoi.get(a.getStringUUID()) == 64, So.daGop());
	}

	private static boolean docTep(String co) {
		try {
			return java.nio.file.Files.readString(So.tep()).contains(co);
		} catch (java.io.IOException e) {
			throw new java.io.UncheckedIOException(e);
		}
	}

	private static void thung(MinecraftServer s) {
		ServerLevel w = s.overworld();
		BlockPos p = new BlockPos(3, 200, 3), q = new BlockPos(5, 200, 3);
		w.getChunk(p);
		w.setBlockAndUpdate(p, Blocks.SMITHING_TABLE.defaultBlockState());
		w.setBlockAndUpdate(q, Blocks.BARREL.defaultBlockState());
		soMoi(5, false);
		lenhMc(s, "duan dat thung 5 200 3");
		kiem("khoi chua do khong lam thung gop duoc (pheu khong day vao duoc)", So.d.diaDiem.thung == null, "barrel");
		w.setBlockAndUpdate(q, Blocks.COMPOSTER.defaultBlockState());
		lenhMc(s, "duan dat thung 5 200 3");
		kiem("thung u cung khong duoc", So.d.diaDiem.thung == null, "composter");
		lenhMc(s, "duan dat thung 3 200 3");
		kiem("khoi thuong lam thung gop, pheu khong thay cho chua do", So.d.diaDiem.thung != null && HopperBlockEntity.getContainerAt(w, p) == null, So.d.diaDiem.thung == null ? null : So.d.diaDiem.thung.khoi);
		Nguoi a = new Nguoi(w, "PheuA");
		a.setItemInHand(InteractionHand.MAIN_HAND, chong(Items.STONE, 30));
		var cham = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(p), net.minecraft.core.Direction.UP, p, false);
		var kq = Bang.chamKhoi(a, w, InteractionHand.MAIN_HAND, cham);
		kiem("chuot phai thung: gop chong dang cam", kq == net.minecraft.world.InteractionResult.SUCCESS && So.daGop() == 30 && a.getMainHandItem().isEmpty(), So.daGop());
		a.setItemInHand(InteractionHand.MAIN_HAND, chong(Items.STONE, 64));
		a.getInventory().setItem(10, chong(Items.STONE, 64));
		a.getInventory().setItem(11, chong(Items.COBBLESTONE, 64));
		a.setShiftKeyDown(true);
		Bang.chamKhoi(a, w, InteractionHand.MAIN_HAND, cham);
		a.setShiftKeyDown(false);
		kiem("ngoi + chuot phai: gop het mon cung loai, khong dung mon khac", So.daGop() == 158 && a.getInventory().getItem(10).isEmpty() && a.getInventory().getItem(11).getCount() == 64, So.daGop());
		w.setBlockAndUpdate(p, Blocks.OAK_PLANKS.defaultBlockState());
		kiem("khoi doi thi het la thung", Bang.chamKhoi(a, w, InteractionHand.MAIN_HAND, cham) == net.minecraft.world.InteractionResult.PASS && !Gop.laThung(w, p), "");
		w.setBlockAndUpdate(p, Blocks.AIR.defaultBlockState());
		w.setBlockAndUpdate(q, Blocks.AIR.defaultBlockState());
	}

	private static void phimG(MinecraftServer s) {
		ServerLevel w = s.overworld();
		Nguoi a = new Nguoi(w, "PhimA");
		a.o(0.5, 100, 0.5);
		soMoi(5, false);
		kiem("viec10phut: co nut nhanh", Viec.NHANH.size() >= 20, Viec.NHANH.size());
		SuKien.raidDoiTrangThai(SuKien.TrangThaiRaid.NGU);
		var t = Viec.cungNhau(a);
		kiem("mot minh, khong co gi: the van co viec", t.chu().startsWith("Góp ") && !t.chu().contains("Cùng "), t.chu());
		// Fabric không cho người giả nhận thành tựu nên nút gốc chưa xong: phần nút Hành trình kiểm bằng người giả Carpet
		var m = Viec.motMinh(a);
		kiem("het nut thi la mot phan nho cua du an", m.chu().equals("Góp 64 đá cho Dự án."), m.chu());
		var d = Viec.duAn();
		kiem("the Du an thieu", d != null && d.chu().startsWith("Dự án thiếu nhất: "), d == null ? null : d.chu());
		var giap = a.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR);
		SuKien.raidDoiTrangThai(SuKien.TrangThaiRaid.SANG);
		String tay = Viec.man(a).json();
		kiem("chuong sang, chua co giap: khong moi di raid, chi nhac o cuoi", Viec.raid(a) == null && !tay.contains("\"cancu\"") && tay.indexOf("Chuông raid đang sáng") > tay.indexOf("Một mình: "), tay);
		a.tin.clear();
		Viec.chao(a, 0);
		kiem("chuong sang, chua co giap: loi chao noi viec khac", a.tin.stream().noneMatch(c -> c.getString().contains("rung chuông để đánh raid")) && a.tin.stream().anyMatch(c -> c.getString().contains("Cùng nhau: Góp ")), a.tin.size());
		giap.setBaseValue(15);
		String du = Viec.man(a).json();
		kiem("chuong sang, du giap: the raid len dau, the Cung nhau van con goi y khac", du.contains("\"cancu\"") && du.indexOf("Chuông đang sáng!") < du.indexOf("Cùng nhau: ") && Viec.cungNhau(a).chu().equals(t.chu()), du);
		var dsCu = Viec.dsNguoi;
		Nguoi yeu = new Nguoi(w, "PhimB");
		Viec.dsNguoi = x -> List.of(a, yeu);
		kiem("chuong sang, mot ban chua co giap: chua moi", Viec.raid(a) == null, "");
		yeu.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR).setBaseValue(12);
		kiem("chuong sang, ca hai tu 12 giap: moi", Viec.raid(a) != null, "");
		Viec.dsNguoi = dsCu;
		a.tin.clear();
		Viec.chao(a, 0);
		kiem("chuong sang, du giap: loi chao moi rung chuong", a.tin.stream().anyMatch(c -> c.getString().contains("Cùng nhau: Chuông đang sáng!")), a.tin.size());
		giap.setBaseValue(0);
		SuKien.raidDoiTrangThai(SuKien.TrangThaiRaid.NGU);
		kiem("chuong tat: khong nhac chuong", !Viec.man(a).json().contains("huông"), "");
		String json = Viec.man(a).json();
		kiem("man viec: ba the, nam nut, duoi 30 KB", json.contains("Cùng nhau: ") && json.contains("Một mình: ") && json.contains("Dự án thiếu") && json.contains("\"ru\"")
			&& json.contains("\"toiban\"") && json.contains("\"venha\"") && json.contains("\"quaylai\"") && json.contains("\"cuatoi\"") && json.length() < 30_000, json.length());
		CongTac.dat("g1.the", false);
		kiem("cong tac g1.the tat: khong co the", !Viec.man(a).json().contains("Cùng nhau: "), "");
		CongTac.dat("g1.the", true);
		String coGiMoi = String.join("\n", Viec.CO_GI_MOI);
		List<String> phai = List.of("Bấm G", "Bảng Dự Án", "không lấy lại được", "chuông", "/nha", "Quay lại", "Máy farm", "1 trong 3", "một dòng tốt", "/skin", "giữ Shift", "bảng Y", "ghim End",
			"Home", "bảng khối ]", "; và '", "hết đồ hiếm", "trời đứng yên", "Cột dịch chuyển", "Chuột giữa", "đủ 9", "gạt cần", "nhớ tắt", "Nhà sách", "Rương sắt");
		kiem("Co gi moi toi da 6 dong, du cac dieu phai noi", Viec.CO_GI_MOI.size() <= 6 && phai.stream().allMatch(coGiMoi::contains), Viec.CO_GI_MOI.size() + " dong, thieu "
			+ phai.stream().filter(x -> !coGiMoi.contains(x)).toList());
		nhatCuoi(a);
		a.tin.clear();
		Viec.chao(a, System.currentTimeMillis() - 4 * So.NGAY_MS);
		kiem("vao sau 4 ngay: ba dong + ke nhom da lam gi", a.tin.size() >= 5 && a.tin.stream().anyMatch(c -> c.getString().contains("Lâu rồi mới gặp")), a.tin.size());
		kiem("moi dong chat co dau qt:hien", a.tin.stream().allMatch(c -> "qt:hien".equals(c.getStyle().getInsertion())), a.tin.stream().map(c -> c.getStyle().getInsertion()).distinct().toList());
		ru(w);
		a.tin.clear();
		for (String n : new String[] {"cuatoi", "toiban", "goi:moc_tinh", "bang", "viec"}) Viec.bam(a, "viec", n);
		dqchung.ManHinh.mo(a, "comoi");
		String man = a.cuoi().isEmpty() ? "" : String.join("\n", a.tin.stream().map(Component::getString).toList());
		kiem("cac man Cua toi, Toi ban, Cach goi, Bang, Co gi moi mo duoc (khong co mod client thi ra chat)", man.contains("== Của tôi ==") && man.contains("Boss đã hạ 0/12")
			&& man.contains("== Tới bạn ==") && man.contains("== Cách gọi Mộc Tinh Cổ Thụ ==") && man.contains("Obsidian Khóc") && man.contains("== Bảng Dự Án · Chương 1 ==") && man.contains("== Có gì mới =="), man.length());
		kiem("ten boss lay tu cay Hanh trinh", Viec.tenBoss("moc_tinh").equals("Mộc Tinh Cổ Thụ") && Cau.bossMa().size() == 12, Cau.bossMa());
	}

	private static String loaiCap(int cap) {
		return Tim.BANG.entrySet().stream().filter(e -> e.getValue().cap() == cap).map(java.util.Map.Entry::getKey).sorted().findFirst().orElseThrow();
	}

	/** Đầu câu thẻ Cùng nhau khi chỉ công trình này. */
	private static String dauCau(String id) {
		Tim.Ct c = Tim.BANG.get(id);
		return "Có " + c.ten() + " (" + Tim.capTen.get(c.cap()) + ")";
	}

	/** Thẻ Cùng nhau chỉ công trình hợp sức: cấp 4-5 cần giáp của người yếu nhất, chỗ sâu thì ghi độ cao. */
	private static void hopSuc(MinecraftServer s) {
		ServerLevel w = s.overworld();
		Nguoi a = new Nguoi(w, "SucA"), b = new Nguoi(w, "SucB");
		a.o(0.5, 100, 0.5);
		var giapA = a.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR);
		var giapB = b.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR);
		String trum = loaiCap(5), ratKho = loaiCap(4), de = loaiCap(1);
		soMoi(5, false);
		SuKien.raidDoiTrangThai(SuKien.TrangThaiRaid.NGU);
		Tim.thay(trum, So.chieu(w), 100, 64, 0);
		Tim.thay(ratKho, So.chieu(w), 200, 64, 0);
		Tim.thay(de, So.chieu(w), 500, -20, 0);
		var ds = Viec.dsNguoi;
		try {
			Viec.dsNguoi = x -> List.of(a);
			String chu = Viec.cungNhau(a).chu();
			kiem("chua co giap: khong chi cho cap 4-5 o gan, chi cho de; cho sau thi ghi Y", chu.startsWith(dauCau(de)) && chu.contains("hướng Đông, dưới lòng đất, khoảng Y -20."), chu);
			giapA.setBaseValue(20);
			chu = Viec.cungNhau(a).chu();
			kiem("du giap: chi cho gan nhat, tren mat dat khong ghi Y", chu.startsWith(dauCau(trum)) && !chu.contains("lòng đất"), chu);
			giapB.setBaseValue(18);
			So.d.daHa.clear();
			for (String ma : Cau.bossMa()) So.d.daHa.put(ma, new HashSet<>(Set.of(b.getStringUUID()))); // khỏi rủ đánh boss trước
			Viec.dsNguoi = x -> List.of(a, b);
			chu = Viec.cungNhau(a).chu();
			kiem("ban thieu giap: tinh theo nguoi yeu nhat", chu.startsWith(dauCau(de)), chu);
			giapB.setBaseValue(19);
			chu = Viec.cungNhau(a).chu();
			kiem("ca hai giap tu 19: chi cho cap 5 gan nhat", chu.startsWith(dauCau(trum)), chu);
			giapB.setBaseValue(0);
			So.d.thay.remove(de);
			chu = Viec.cungNhau(a).chu();
			kiem("khong con cho hop suc: chi cho de nhat chu khong phai gan nhat", chu.startsWith(dauCau(ratKho)), chu);
			So.d.thay.clear();
			Tim.thay("minecraft:shipwreck", So.chieu(w), 0, 30, 300);
			chu = Viec.cungNhau(a).chu();
			kiem("xac tau duoi bien: ghi duoi day bien", chu.startsWith(dauCau("minecraft:shipwreck")) && chu.contains("hướng Nam, dưới đáy biển, khoảng Y 30.") && !chu.contains("lòng đất"), chu);
		} finally {
			Viec.dsNguoi = ds;
		}
	}

	private static So.Thay choSau(String chieu, int y) {
		So.Thay t = new So.Thay();
		t.c = chieu;
		t.y = y;
		return t;
	}

	/** Câu "nằm sâu" đúng với từng họ công trình: đáy biển, lòng đất, hay không ghi. */
	private static void chuSau() {
		String tren = "minecraft:overworld";
		List<String> bien = List.of("minecraft:monument", "minecraft:shipwreck", "minecraft:ocean_ruin_cold", "hopo:underwater/underwater_city", "repurposed_structures:ancient_city_ocean",
			"repurposed_structures:mineshaft_ocean", "repurposed_structures:village_ocean", "repurposed_structures:pyramid_ocean", "minecraft:ruined_portal_ocean");
		List<String> dat = List.of("minecraft:ancient_city", "minecraft:mineshaft", "minecraft:stronghold", "minecraft:trial_chambers", "minecraft:ruined_portal", "minecraft:shipwreck_beached",
			"repurposed_structures:monument_jungle", "nova_structures:underground_house");
		var saiBien = bien.stream().filter(x -> !Tim.sau(Tim.BANG.get(x), choSau(tren, 20)).equals(", dưới đáy biển, khoảng Y 20")).toList();
		var saiDat = dat.stream().filter(x -> !Tim.sau(Tim.BANG.get(x), choSau(tren, -20)).equals(", dưới lòng đất, khoảng Y -20")).toList();
		kiem("cong trinh bien: ghi duoi day bien", saiBien.isEmpty(), saiBien);
		kiem("cong trinh tren can: ghi duoi long dat", saiDat.isEmpty(), saiDat);
		Tim.Ct den = Tim.BANG.get("minecraft:monument");
		kiem("khong sau hoac o chieu khac: khong ghi", Tim.sau(den, choSau(tren, 45)).isEmpty() && Tim.sau(den, choSau("minecraft:the_nether", 20)).isEmpty(), "");
		long so = Tim.BANG.values().stream().filter(Tim.Ct::bien).count();
		kiem("bang co du cong trinh bien (ca ba ho)", so >= 38, so);
	}

	/** Người vào lần đầu: thấy việc làm một mình và màn Giờ làm gì, không phải thanh Dự án hay Có gì mới. */
	private static void vaoLanDau(MinecraftServer s) {
		ServerLevel w = s.overworld();
		Nguoi moi = new Nguoi(w, "MoiA"), cu = new Nguoi(w, "CuA"), rot = new Nguoi(w, "RotMangA"), xem = new Nguoi(w, "DaXemA");
		soMoi(5, false);
		var gioChoi = net.minecraft.stats.Stats.CUSTOM.get(net.minecraft.stats.Stats.PLAY_TIME);
		for (Nguoi p : List.of(moi, rot, xem)) p.getStats().setValue(p, gioChoi, 100);
		cu.getStats().setValue(cu, gioChoi, Viec.MOI_CHOI);
		Viec.chao(moi, 0);
		String chat = String.join("\n", moi.tin.stream().map(Component::getString).toList());
		kiem("vao lan dau: dong ba la Mot minh, mo man viec thay Co gi moi, ghi da xem ban nay", moi.tin.get(2).getString().startsWith("Một mình: ")
			&& chat.contains("== Giờ làm gì? ==") && !chat.contains("== Có gì mới ==") && Viec.BAN.equals(So.d.coGiMoi.get(moi.getStringUUID())), chat);
		Viec.chao(cu, 0);
		chat = String.join("\n", cu.tin.stream().map(Component::getString).toList());
		kiem("nguoi cu chua co trong so (truoc = 0) nhung da choi lau: dong ba la Du an, van mo Co gi moi", cu.tin.get(2).getString().startsWith("Dự án: thanh ")
			&& chat.contains("== Có gì mới ==") && !chat.contains("== Giờ làm gì? =="), chat);
		Viec.chao(rot, System.currentTimeMillis() - 1000);
		chat = String.join("\n", rot.tin.stream().map(Component::getString).toList());
		kiem("nguoi moi rot mang luc vao (truoc > 0): van la nguoi moi", rot.tin.get(2).getString().startsWith("Một mình: ")
			&& chat.contains("== Giờ làm gì? ==") && !chat.contains("== Có gì mới =="), chat);
		So.d.coGiMoi.put(xem.getStringUUID(), "1.1.0");
		Viec.chao(xem, System.currentTimeMillis() - 1000);
		chat = String.join("\n", xem.tin.stream().map(Component::getString).toList());
		kiem("choi it nhung da xem Co gi moi ban truoc: khong con la nguoi moi", xem.tin.get(2).getString().startsWith("Dự án: thanh ")
			&& chat.contains("== Có gì mới ==") && !chat.contains("== Giờ làm gì? =="), chat);
	}

	/** Rủ và màn Tới bạn: lúc vắng (có và không có Discord) và lúc có bạn. */
	private static void ru(ServerLevel w) {
		var ds = Viec.dsNguoi;
		var coDiscord = Viec.coDiscord;
		var chuong = Viec.chuong;
		List<ServerPlayer> reo = new ArrayList<>();
		String nutTat = "{\"id\":\"ru\",\"chu\":\"Rủ\",\"tat\":true}";
		try {
			Nguoi a = new Nguoi(w, "RuA"), b = new Nguoi(w, "RuB"), c = new Nguoi(w, "RuC");
			chuong.accept(a); // gói tiếng chuông thật dựng được
			Viec.chuong = reo::add;
			Viec.coDiscord = () -> false;
			Viec.dsNguoi = x -> List.of(a);
			Viec.ru(a);
			String cau = a.cuoi();
			Viec.ru(a);
			kiem("ru luc vang, khong Discord: noi that, khong tinh 5 phut", cau.equals("Chưa có ai khác đang chơi nên chưa rủ được ai.") && a.cuoi().equals(cau) && !Viec.man(a).json().contains(nutTat), a.cuoi());
			a.tin.clear();
			dqchung.ManHinh.mo(a, "toi");
			String man = a.tin.stream().map(Component::getString).toList().toString();
			kiem("man Toi ban luc vang, khong Discord: khong bao bam Ru", man.contains("Có bạn vào") && !man.contains("Rủ"), man);
			Viec.coDiscord = () -> true;
			a.tin.clear();
			dqchung.ManHinh.mo(a, "toi");
			man = a.tin.stream().map(Component::getString).toList().toString();
			kiem("man Toi ban luc vang, co Discord: bao Ru de nhan Discord", man.contains("Discord"), man);
			Viec.ru(a);
			kiem("ru luc vang, co Discord: bao da nhan len Discord, tinh 5 phut", a.cuoi().equals("Chưa có ai đang chơi, đã nhắn lên Discord.") && Viec.man(a).json().contains(nutTat), a.cuoi());
			Viec.coDiscord = () -> false;
			Viec.dsNguoi = x -> List.of(b, c);
			Viec.ru(b);
			kiem("ru co ban: ban duoc chat, chu tren thanh do va tieng chuong", c.cuoi().contains("RuB rủ") && c.tren.stream().anyMatch(t -> t.contains("RuB rủ")) && reo.equals(List.of(c)) && b.tren.isEmpty(), c.tren + " " + reo.size());
			Viec.ru(b);
			kiem("Ru: 5 phut mot lan", b.cuoi().contains("5 phút") && Viec.man(b).json().contains(nutTat) && reo.size() == 1, b.cuoi());
		} finally {
			Viec.dsNguoi = ds;
			Viec.coDiscord = coDiscord;
			Viec.chuong = chuong;
		}
	}

	/** Người chỉ chém nhát cuối không có trong sự kiện bossHa: thẻ Cùng nhau và Của tôi phải hỏi thêm mod boss. */
	private static void nhatCuoi(ServerPlayer p) {
		try {
			Class<?> so = Class.forName("dqboss.SoTran"), loai = Class.forName("dqboss.LoaiBoss");
			var theoMa = loai.getDeclaredMethod("theoMa", String.class);
			var lanDau = so.getDeclaredMethod("lanDau", loai, UUID.class);
			var quen = so.getDeclaredMethod("quen", UUID.class);
			for (var m : List.of(theoMa, lanDau, quen)) m.setAccessible(true);
			boolean truoc = Viec.daHa("moc_tinh", p);
			lanDau.invoke(null, theoMa.invoke(null, "moc_tinh"), p.getUUID()); // chỉ sổ mod boss biết, sổ dự án thì không
			boolean sau = Viec.daHa("moc_tinh", p);
			boolean soDuAn = So.d.daHa.getOrDefault("moc_tinh", Set.of()).contains(p.getStringUUID());
			quen.invoke(null, p.getUUID());
			kiem("nhat cuoi: mod boss ghi da ha thi phim G cung tinh", !truoc && sau && !soDuAn && !Viec.daHa("moc_tinh", p), truoc + " " + sau + " " + soDuAn);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	private static void lenhOp(MinecraftServer s) {
		soMoi(5, false);
		lenhMc(s, "setblock 7 200 7 minecraft:bell");
		lenhMc(s, "duan dat chuong 7 200 7");
		String raid = "";
		try {
			raid = java.nio.file.Files.readString(So.tep().resolveSibling("raid.json"));
		} catch (java.io.IOException e) {
			DqDuan.LOG.warn("[Thu] {}", e.toString());
		}
		kiem("/duan dat chuong: ghi ca vao so cua mod raid", So.d.diaDiem.chuong != null && raid.contains("\"x\":7,\"y\":200,\"z\":7"), So.d.diaDiem.chuong == null ? null : So.d.diaDiem.chuong.khoi);
		lenhMc(s, "setblock 7 200 7 minecraft:air");
		kiem("vung nha: chua xong chuong 2 thi tu choi", Lenh.vungNha(1).startsWith("Chưa mở"), "");
		So.d.mo.add("vungnha");
		So.Xay x = new So.Xay();
		x.id = 3;
		x.ten = "Lâu đài";
		x.chieu = "minecraft:overworld";
		x.hop = new int[] {10, 60, 20, 30, 80, 40};
		x.xong = true;
		So.d.xay.add(x);
		So.hen(() -> ngu(1500)); // đĩa đang bận, ví dụ đang sao lưu
		long t0 = System.nanoTime();
		String tl = Lenh.vungNha(3);
		long ms = (System.nanoTime() - t0) / 1_000_000;
		kiem("/duan vungnha khong doi dia tren luong game", ms < 500, ms + " ms");
		So.ghiXong();
		var tep = So.tep().resolveSibling("vungnha.json");
		var vung = Bay.docVung(tep);
		kiem("/duan vungnha ghi vungnha.json cung dang vung bao ve", vung.size() == 1 && vung.getFirst().x2() == 30 && vung.getFirst().y1() == -64, tl + " " + vung);
		kiem("vung nha khong co noc: qua y 319 van trong vung", vung.size() == 1 && vung.getFirst().y2() > 4096, vung);
		int den = -1;
		try {
			den = com.google.gson.JsonParser.parseString(java.nio.file.Files.readString(tep)).getAsJsonObject().getAsJsonArray("vung").get(0).getAsJsonObject().getAsJsonArray("den").get(1).getAsInt();
		} catch (java.io.IOException e) {
			DqDuan.LOG.warn("[Thu] {}", e.toString());
		}
		kiem("vungnha.json ghi tran that cua the gioi", den == s.overworld().getMaxY(), den);
		var cao = new net.minecraft.world.phys.Vec3(20.5, 1000, 30.5);
		boolean coKhoa = So.d.mo.remove("bay.vungnha"), khong = Bay.trongVung("minecraft:overworld", cao);
		So.d.mo.add("bay.vungnha");
		kiem("bay vung nha: y 1000 tren nha van trong vung, ngoai hop va duoi day thi khong", !khong && Bay.trongVung("minecraft:overworld", cao) && Bay.trongVung("minecraft:overworld", cao.with(net.minecraft.core.Direction.Axis.Y, 60))
			&& !Bay.trongVung("minecraft:overworld", cao.add(30, 0, 0)) && !Bay.trongVung("minecraft:the_nether", cao) && !Bay.trongVung("minecraft:overworld", cao.with(net.minecraft.core.Direction.Axis.Y, -70)), khong);
		if (!coKhoa) So.d.mo.remove("bay.vungnha");
		// tệp hỏng rồi tắt bật lại: chỉ còn sổ, mở thế giới phải dựng lại tệp
		So.luu();
		So.dong();
		try {
			java.nio.file.Files.writeString(tep, "{hong");
		} catch (java.io.IOException e) {
			throw new java.io.UncheckedIOException(e);
		}
		boolean hongThat = !Bay.docVung(tep).equals(vung); // tep hong thi docVung tra ve can cu
		DqDuan.moSo(s);
		So.ghiXong();
		var lai = Bay.docVung(tep);
		kiem("mo the gioi: vungnha.json hong duoc ghi lai tu so", hongThat && So.d.vungNha == 3 && lai.equals(vung), "so " + So.d.vungNha + ", " + lai);
		Lenh.vungNha(0);
		So.ghiXong();
		kiem("/duan vungnha 0 bo vung", Bay.docVung(tep).isEmpty(), "");
	}

	private static void ngu(long ms) {
		try {
			Thread.sleep(ms);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}

	/** Lấp thanh Góp, Chiến tích, Xây của chương đang chạy rồi mở chương kế. */
	private static void dayChuong() {
		So.d.gop.put("da", So.mucGop());
		So.d.xayDem = So.mucXay();
		while (So.d.chienTich.size() < So.mucChienTich()) So.d.chienTich.add(new So.ChienTich());
		So.kiemDay();
	}

	/** Đứng trong một chỗ, đặt hai góc quanh đó (chưa đặt tên). */
	private static void haiGoc(Nguoi p) {
		p.o(400.5, 100, 400.5);
		Xay.lenh(p, new String[0]);
		p.o(396.5, 100, 396.5);
		Xay.lenh(p, new String[] {"goc1"});
		p.o(404.5, 100, 404.5);
		Xay.lenh(p, new String[] {"goc2"});
	}

	private static void xayTrung(MinecraftServer s) {
		ServerLevel w = s.overworld();
		Nguoi a = new Nguoi(w, "TrungA"), b = new Nguoi(w, "TrungB"), c = new Nguoi(w, "TrungC"), e = new Nguoi(w, "TrungE");
		So.DuLieu d = soMoi(3, false); // nhom duoi 4: mot ban ghe la du
		d.chuong = 2;
		haiGoc(a);
		haiGoc(b);
		haiGoc(e);
		Xay.ten(a, new String[] {"Nhà", "Một"});
		Xay.ten(b, new String[] {"Nhà", "Hai"});
		kiem("hai don cung mot ngoi nha deu vao hang cho", d.xay.size() == 2, d.xay.size());
		int mot = d.xay.get(0).id, hai = d.xay.get(1).id;
		c.o(401.5, 100, 401.5);
		Xay.ghe(c, new String[] {"" + mot});
		Xay.ten(e, new String[] {"Nhà", "Ba"});
		kiem("dat ten sau khi ban khac da khanh thanh cho do: khong nhan", d.xay.size() == 2 && e.cuoi().contains("đã khánh thành"), e.cuoi());
		Xay.ghe(c, new String[] {"" + hai});
		kiem("mot ngoi nha chi tinh mot lan, don trung bi bo", d.xayDem == 1 && d.xay.size() == 1 && c.cuoi().contains("đã khánh thành"), d.xayDem + " " + d.xay.size());
	}

	private static void datTay() {
		soMoi(2, false);
		Lenh.datN(3);
		dayChuong();
		kiem("/duan n ap dung ngay: chuong sau tu tinh lai", So.d.chuong == 2 && So.d.n == 2 && So.d.nDat == 0, So.d.n + " " + So.d.nDat);
		So.d.gop.put("da", 1);
		Lenh.datN(8);
		dayChuong();
		kiem("/duan n dat giua chuong: dung cho dung chuong ke", So.d.chuong == 3 && So.d.n == 8 && So.d.nDat == 0, So.d.n + " " + So.d.nDat);
		dayChuong();
		kiem("chuong sau nua lai tu tinh", So.d.chuong == 4 && So.d.n == 2, So.d.n);
		soMoi(5, false);
		Lenh.datN(3);
		lenhMc(DqDuan.may, "duan n tudong");
		kiem("/duan n tudong luc chua ai lam: ve so tu tinh (chuong 1 la 5)", So.d.n == 5 && So.d.nDat == 0, So.d.n);
		So.d.gop.put("da", 1);
		Lenh.datN(9);
		lenhMc(DqDuan.may, "duan n tudong");
		kiem("/duan n tudong giua chuong: bo so dang doi", So.d.n == 5 && So.d.nDat == 0, So.d.nDat);
	}

	private static void thanhDay() {
		UUID ai = UUID.randomUUID();
		So.DuLieu d = soMoi(5, false); // chuong 1: 2 chien tich, 1 cong trinh
		d.chienTich.add(new So.ChienTich());
		d.chienTich.add(new So.ChienTich());
		SuKien.bossHa("tho_mo", Set.of(ai), Set.of(ai), false);
		kiem("thanh Chien tich day: lan ha boss dau chua bi tieu", d.chienTich.size() == 2 && !d.bossNhom.contains("tho_mo"), d.bossNhom);
		d.chienTich.clear();
		SuKien.bossHa("tho_mo", Set.of(ai), Set.of(), false);
		kiem("sang chuong sau ha lai thi duoc tinh", d.chienTich.size() == 1 && d.bossNhom.contains("tho_mo"), d.chienTich.size());
		SuKien.bossHa("heo_vuong", Set.of(), Set.of(), false);
		kiem("boss chet khong ai du cong (vd /kill): khong tinh", d.chienTich.size() == 1 && !d.bossNhom.contains("heo_vuong"), d.bossNhom);
		d.chienTich.add(new So.ChienTich());
		d.gop.put("da", So.mucGop());
		d.xayDem = 3;
		So.kiemDay();
		kiem("cong trinh du tinh sang chuong sau", So.d.chuong == 2 && So.d.xayDem == 2, So.d.xayDem);
	}

	private static void dongBoTui(MinecraftServer s) {
		ServerLevel w = s.overworld();
		BlockPos pos = new BlockPos(9, 200, 9);
		w.getChunk(pos);
		w.setBlockAndUpdate(pos, Blocks.OAK_PLANKS.defaultBlockState());
		soMoi(5, false);
		lenhMc(s, "duan dat bang 9 200 9");
		Nguoi a = new Nguoi(w, "BangA");
		a.setItemInHand(InteractionHand.MAIN_HAND, chong(Items.STONE, 64));
		AtomicInteger gui = new AtomicInteger();
		a.containerMenu.setSynchronizer(new ContainerSynchronizer() {
			@Override
			public void sendInitialData(AbstractContainerMenu menu, List<ItemStack> o, ItemStack cam, int[] so) {
				gui.incrementAndGet();
			}

			@Override
			public void sendSlotChange(AbstractContainerMenu menu, int o, ItemStack chong) {}

			@Override
			public void sendCarriedChange(AbstractContainerMenu menu, ItemStack chong) {}

			@Override
			public void sendDataChange(AbstractContainerMenu menu, int id, int so) {}

			@Override
			public RemoteSlot createSlot() {
				return RemoteSlot.PLACEHOLDER;
			}
		});
		var cham = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos), net.minecraft.core.Direction.UP, pos, false);
		for (InteractionHand tay : InteractionHand.values()) {
			gui.set(0);
			var kq = Bang.chamKhoi(a, w, tay, cham);
			kiem("chuot phai Bang (" + tay + "): gui lai tui cho may nguoi choi", kq == net.minecraft.world.InteractionResult.SUCCESS && gui.get() == 1 && a.getMainHandItem().getCount() == 64, gui.get());
		}
		Bang.go(s, So.d.diaDiem.bang, "bang");
		w.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
	}

	/** Các dòng sổ đo đang chờ ghi (xoá trước mỗi phép thử để chỉ thấy dòng mới). */
	@SuppressWarnings("unchecked")
	private static Collection<String> sodoCho() {
		try {
			var f = SoDo.class.getDeclaredField("CHO");
			f.setAccessible(true);
			return (Collection<String>) f.get(null);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	private static long dem(String co) {
		return sodoCho().stream().filter(x -> x.contains(co)).count();
	}

	private static void soDo(MinecraftServer s) {
		Nguoi a = new Nguoi(s.overworld(), "DoA");
		a.o(0.5, 100, 0.5);
		soMoi(5, false);
		sodoCho().clear();
		LenhChoi.chay(a, "viec");
		Viec.bam(a, "viec", "ru");
		Viec.bam(a, "viec", "cuatoi");
		Viec.bam(a, "cuatoi", "viec");
		kiem("moG chi tinh luot mo (/viec), khong tinh Ru va Quay ve", dem("\"su\":\"moG\"") == 1, dem("\"su\":\"moG\""));
		Viec.bam(a, "viec", "toi:" + UUID.randomUUID());
		Viec.bam(a, "toi", "toi:" + UUID.randomUUID());
		var toi = sodoCho().stream().filter(x -> x.contains("\"nut\":\"toi\"")).toList(); // thứ tự khoá trong dòng không cố định
		kiem("bam ghi ma man: nut Toi o the va o danh sach dem rieng", toi.size() == 2 && toi.stream().filter(x -> x.contains("\"man\":\"viec\"")).count() == 1
			&& toi.stream().filter(x -> x.contains("\"man\":\"toi\"")).count() == 1, toi);
		sodoCho().clear();
		dayChuong();
		SuKien.raidDoiTrangThai(SuKien.TrangThaiRaid.BAO); // sự kiện chỉ phát khi trạng thái đổi
		SuKien.raidDoiTrangThai(SuKien.TrangThaiRaid.NGU);
		kiem("ten su kien khong trung: xongChuong, raidTrangThai", dem("\"su\":\"xongChuong\"") == 1 && dem("\"su\":\"raidTrangThai\"") == 2
			&& dem("\"su\":\"chuong\"") == 0 && dem("\"su\":\"raid\"") == 0, sodoCho());
	}

	private static void soLieu(MinecraftServer s) {
		ServerLevel w = s.overworld();
		Nguoi a = new Nguoi(w, "GanA"), b = new Nguoi(w, "GanB"), c = new Nguoi(w, "GanC"), e = new Nguoi(w, "GanE");
		So.DuLieu d = soMoi(5, false);
		BlockPos pos = new BlockPos(12, 200, 12);
		w.getChunk(pos);
		sodoCho().clear();
		for (var khoi : List.of(Blocks.DIAMOND_ORE, Blocks.DEEPSLATE_DIAMOND_ORE, Blocks.IRON_ORE)) {
			w.setBlockAndUpdate(pos, khoi.defaultBlockState());
			a.gameMode.destroyBlock(pos);
		}
		a.o(0.5, 100, 0.5);
		b.o(50.5, 100, 0.5);
		c.o(60.5, 100, 0.5); // chua xem Co gi moi
		e.o(1000.5, 100, 0.5); // o xa
		for (Nguoi p : List.of(a, b, e)) d.coGiMoi.put(p.getStringUUID(), Viec.BAN);
		for (Nguoi p : List.of(a, b, c, e)) TreoMay.ep(p.getUUID(), false);
		long nay = System.currentTimeMillis() / So.NGAY_MS;
		d.gan.put(Long.toString(nay - 28), new java.util.LinkedHashMap<>(java.util.Map.of("x|y", 1)));
		d.gan.put(Long.toString(nay - 27), new java.util.LinkedHashMap<>(java.util.Map.of("x|y", 1)));
		So.demPhut(List.of(a, b, c, e));
		kiem("kim cuong dao duoc: 2 quang, gop mot dong, sat khong tinh", dem("\"su\":\"kimCuong\"") == 1 && dem("\"so\":2") == 1, sodoCho());
		var hom = d.gan.getOrDefault(Long.toString(nay), java.util.Map.of());
		String cap = a.getStringUUID().compareTo(b.getStringUUID()) < 0 ? a.getStringUUID() + "|" + b.getStringUUID() : b.getStringUUID() + "|" + a.getStringUUID();
		kiem("choi gan nhau: chi cap dung gan va ca hai da xem Co gi moi", hom.equals(java.util.Map.of(cap, 1)), hom);
		kiem("chi tiet qua 4 tuan bi xoa", !d.gan.containsKey(Long.toString(nay - 28)) && d.gan.containsKey(Long.toString(nay - 27)), d.gan.keySet());
		TreoMay.ep(a.getUUID(), true);
		So.demPhut(List.of(a, b));
		kiem("treo may thi khong tinh la choi gan", d.gan.get(Long.toString(nay)).get(cap) == 1, d.gan.get(Long.toString(nay)));
		for (Nguoi p : List.of(a, b, c, e)) TreoMay.ep(p.getUUID(), null);
		w.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
	}

	/** Túi của một người trong tệp playerdata trên đĩa: đúng thứ còn lại nếu server sập lúc này. */
	private static String tuiTrenDia(MinecraftServer s, ServerPlayer p) {
		try {
			var tag = net.minecraft.nbt.NbtIo.readCompressed(s.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(p.getStringUUID() + ".dat"), net.minecraft.nbt.NbtAccounter.unlimitedHeap());
			return String.valueOf(tag.get("Inventory"));
		} catch (java.io.IOException e) {
			throw new java.io.UncheckedIOException(e);
		}
	}

	/** Góp, sang chương, đọc tệp và so với playerdata: cần một người trong danh sách người chơi để game lưu túi. */
	private static void sapLucSangChuong(MinecraftServer s, ServerPlayer p) {
		soMoi(2, false);
		p.getInventory().clearContent();
		p.setItemInHand(InteractionHand.MAIN_HAND, chong(Items.STONE, 64));
		s.getPlayerList().saveAll(); // lần lưu trước đó: túi trên đĩa còn 64 đá
		kiem("truoc khi gop: tui tren dia co da", tuiTrenDia(s, p).contains("minecraft:stone"), tuiTrenDia(s, p));
		for (int i = 0; i < So.mucTim(); i++) So.d.tim.add("x:" + i);
		for (int i = 0; i < So.mucChienTich(); i++) So.d.chienTich.add(new So.ChienTich());
		So.d.xayDem = So.mucXay();
		Gop.dung(p); // góp 64 đá, thanh Góp còn dở, ba thanh kia đầy nên sang chương ngay
		So.ghiXong();
		kiem("sap ngay sau khi sang chuong: khong nhan doi (so co 64 da, tui tren dia khong con)",
			docTep("\"chuong\":2") && docTep("\"da\":64") && !tuiTrenDia(s, p).contains("minecraft:stone"), tuiTrenDia(s, p));
	}

	/** Người giả Carpet: sang chương với túi thật, rồi thả từ y=319 sau khi gỡ quyền bay, đòi sống khi tiếp đất. */
	private static BooleanSupplier nhieuTick(MinecraftServer s, AtomicInteger daDoc) {
		return new BooleanSupplier() {
			private int buoc, tick;
			private ServerPlayer bot;
			private double dinh;
			private String daRoi = "";

			private boolean sang(int b) {
				buoc = b;
				tick = 0;
				return false;
			}

			@Override
			public boolean getAsBoolean() {
				tick++;
				switch (buoc) {
					case 0 -> {
						if (!FabricLoader.getInstance().isModLoaded("carpet")) {
							kiem("co Carpet de tha nguoi gia tu y=319", false, "thieu Carpet");
							return true;
						}
						// sinh ngay trên mặt đất: sinh trên trời thì nó rơi chết trước khi kịp thử
						// sàn đá riêng ở y=100, trên không dọn sạch: rơi xuống biển thì ngạt, sàn của bài khác bỏ lại thì chặn giữa đường
						sanTha(s, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
						Runnable truocSan = donDep;
						donDep = () -> {
							sanTha(s, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
							truocSan.run();
						};
						lenhMc(s, "player DqRoi spawn at 0.5 101 0.5 facing 0 0 in minecraft:overworld in survival");
						return sang(1);
					}
					case 1 -> {
						bot = s.getPlayerList().getPlayerByName("DqRoi");
						if (bot == null) {
							if (tick < 600) return false;
							kiem("nguoi gia vao duoc", false, "khong thay DqRoi");
							return true;
						}
						if (tick < 100) return false; // qua thời gian bất tử lúc mới vào
						// thế giới phẳng đầy slime: quái đánh người giả thì không biết máu mất do rơi hay do quái
						var kho = s.overworld().getDifficulty();
						Runnable truoc = donDep;
						donDep = () -> {
							s.setDifficulty(kho, true);
							truoc.run();
						};
						s.setDifficulty(net.minecraft.world.Difficulty.PEACEFUL, true);
						kiem("nguoi gia con song tren mat dat truoc khi thu", bot.isAlive() && s.getPlayerList().getPlayerByName("DqRoi") == bot, bot.position());
						sapLucSangChuong(s, bot);
						Bay.canCu = List.of(VUNG_THA);
						bot.removeAllEffects();
						bot.setHealth(bot.getMaxHealth());
						lenhMc(s, "tp DqRoi 0.5 319 0.5");
						bot.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
						Bay.roi(bot);
						Bay.xet(bot);
						return sang(2);
					}
					case 2 -> {
						Bay.canCu = List.of(VUNG_THA); // Bay.tick đọc lại vùng từ tệp mỗi phút, đè mất vùng của bài này
						if (tick == 5) { // cất cánh sau vài tick, như người bấm nhảy hai lần: bật ngay thì cờ chạm đất cũ tắt bay mất
							bot.getAbilities().flying = true; // như gói bay do máy người chơi gửi lên
						}
						if (tick < 25) return false;
						kiem("nguoi gia dang bay o y=319", bot.getAbilities().flying && bot.entityTags().contains(Bay.THE) && bot.getY() > 300,
							"y=" + bot.getY() + " mayfly=" + bot.getAbilities().mayfly + " flying=" + bot.getAbilities().flying + " song=" + bot.isAlive() + " vung=" + Bay.trongVung(bot));
						dinh = bot.getY();
						CongTac.dat("g2.bay", false); // tắt công tắc giữa lúc đang lơ lửng
						Bay.xet(bot);
						return sang(3);
					}
					case 3 -> {
						if (bot.isAlive() && !bot.onGround() && tick < 2400) return false;
						daRoi = "roi " + Math.round(dinh - bot.getY()) + " khoi trong " + tick + " tick";
						return sang(4);
					}
					default -> {
						// Carpet đặt máu người giả về đầy ngay lúc chết rồi tick sau mới đá ra: phải đợi mới biết sống hay chết
						if (tick < 20) return false;
						boolean con = s.getPlayerList().getPlayerByName("DqRoi") == bot && bot.isAlive();
						kiem("tha tu y=319: dap dat van song, khong mat mau", con && bot.onGround() && bot.getHealth() >= bot.getMaxHealth() && dinh - bot.getY() > 200,
							daRoi + ", con trong server=" + con + ", mau " + bot.getHealth() + "/" + bot.getMaxHealth() + ", y=" + bot.getY());
						kiem("dap dat xong: bo dau dang roi", !bot.entityTags().contains(Bay.THE_ROI), bot.entityTags());
						kiem("/duan vungnha: ghi xong thi bao mod quan tri doc lai", daDoc.get() == 3, daDoc.get()); // vungnha 3, mở lại sổ, vungnha 0
						bot.getInventory().clearContent();
						lenhMc(s, "player DqRoi kill");
						return true;
					}
				}
			}
		};
	}

	private static final Bay.Vung VUNG_THA = new Bay.Vung("minecraft:overworld", -40, -64, -40, 40, 319, 40);

	private static void sanTha(MinecraftServer s, net.minecraft.world.level.block.state.BlockState san) {
		var w = s.overworld();
		var p = new net.minecraft.core.BlockPos.MutableBlockPos();
		for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) {
			for (int y = 101; y < 320; y++) if (!w.getBlockState(p.set(x, y, z)).isAir()) w.setBlock(p, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2 | 16);
			w.setBlock(p.set(x, 100, z), san, 2 | 16);
		}
	}

	private static void lenhMc(MinecraftServer s, String lenh) {
		s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(), lenh);
	}
}
