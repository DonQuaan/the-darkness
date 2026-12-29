package dqkhu;

import dqchung.CongTac;
import dqchung.HoSo;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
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
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Tự kiểm Cống, Tĩnh, Hải Đăng, chỉ có trên server thử (cần Carpet): lệnh dq15-tukiem-khu-gop, kết quả ở log, dòng [Thu]. */
final class TuKiemGopKhu {
	private static final Logger LOG = LoggerFactory.getLogger("dqkhu");
	private static final boolean BAT = "local-test-token-000000".equals(System.getenv("BRIDGE_TOKEN"));
	private static final String TEN_A = "KhuGopThu";
	private static final String TEN_B = "KhuTinhThu";
	private static final String TEN_C = "KhuTinhBa";
	private static final BanCo.O O1 = new BanCo.O(1, 0);
	private static final Deque<Buoc> VIEC = new ArrayDeque<>();
	private static final Map<BlockPos, BlockState> CU = new LinkedHashMap<>();
	private static int dem;
	private static int dat;
	private static int hong;

	/** i là số tick từ lúc bước bắt đầu; true = xong bước. */
	private interface Buoc {
		boolean chay(int i) throws Exception;
	}

	private interface Viec {
		void chay() throws Exception;
	}

	/** Mọi thứ bài thử tráo đổi, để trả lại nguyên. */
	private record Cu(boolean khu, BanCo.So so, Path tep, Function<String, List<int[]>> vung, Function<String, List<int[]>> may,
		Function<String, List<int[]>> congTrinh, Re.Nha nha, Re.Vung vungGan) {}

	private TuKiemGopKhu() {}

	static void khoiDong() {
		if (!BAT) return;
		ServerTickEvents.END_SERVER_TICK.register(s -> {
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
		CommandRegistrationCallback.EVENT.register((d, r, moi) -> d.register(Commands.literal("dq15-tukiem-khu-gop")
			.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_OWNERS)).executes(c -> {
				if (c.getSource().getEntity() != null || !VIEC.isEmpty()) return 0;
				dat = 0;
				hong = 0;
				dem = 0;
				hen(c.getSource().getServer());
				c.getSource().sendSuccess(() -> Component.literal("da hen, xem log [Thu]"), false);
				return 1;
			})));
	}

	private static void kiem(String ten, boolean ok, Object thay) {
		if (ok) dat++;
		else hong++;
		LOG.info("[Thu] {} khu-gop: {} ({})", ok ? "DAT " : "HONG", ten, thay);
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

	private static void khoi(ServerLevel w, BlockPos p, BlockState st) {
		CU.putIfAbsent(p, w.getBlockState(p));
		w.setBlock(p, st, 18);
	}

	private static void cam(ServerPlayer p, Item mon, int so) {
		p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(mon, so));
	}

	private static int conCam(ServerPlayer p) {
		return p.getMainHandItem().getCount();
	}

	private static List<Entity> vat(ServerLevel w, BlockPos p, boolean cham) {
		return w.getEntities((Entity) null, new AABB(p).inflate(1, 3, 1),
			e -> e.entityTags().contains(Re.THE) && e.getType() == (cham ? EntityTypes.INTERACTION : EntityTypes.TEXT_DISPLAY));
	}

	/** Bàn cờ trắng để ô (1,0) chứa chỗ thử; hai Rễ đặt ở re0, re1. */
	private static void banMoi(MinecraftServer s, BlockPos giua, BlockPos re0, BlockPos re1) {
		Re.goHet();
		HaiDang.goHet();
		Tinh.xoaHet();
		BanCo.so = new BanCo.So();
		BanCo.datTam(giua.getX() - CauHinh.canhO, giua.getZ());
		BanCo.khoiTao(s);
		BlockPos[] cho = {re0, re1};
		for (int i = 0; i < 2; i++) {
			BanCo.ReSo r = BanCo.oSo(O1).re.get(i);
			r.x = cho[i].getX();
			r.y = cho[i].getY();
			r.z = cho[i].getZ();
		}
	}

	private static void dua(ServerPlayer p, BlockPos o) {
		p.teleportTo(o.getX() + 0.5, o.getY(), o.getZ() + 0.5);
	}

	/** Quay đầu để không bị coi là treo máy. */
	private static void xoay(ServerPlayer p) {
		p.setYRot((p.getYRot() + 7) % 360);
	}

	private static Object tinhHoc(Class<?> lop, String ten) throws Exception {
		Field f = lop.getDeclaredField(ten);
		f.setAccessible(true);
		return f.get(null);
	}

	private static void hen(MinecraftServer s) {
		ServerLevel w = s.overworld();
		BlockPos sinh = w.getRespawnData().pos();
		/* Mặt sàn thử trên cao. */
		BlockPos san = new BlockPos(sinh.getX() + 6, Math.min(sinh.getY() + 60, w.getMaxY() - 40), sinh.getZ() + 6);
		BlockPos dung = san.above(), re0 = dung.east(3), re1 = dung.west(3), lua0 = dung.east(5), lua1 = dung.west(5), xa = dung.offset(-9, 0, -9), choB = dung.south(2);
		Supplier<ServerPlayer> a = () -> s.getPlayerList().getPlayerByName(TEN_A), b = () -> s.getPlayerList().getPlayerByName(TEN_B),
			ba = () -> s.getPlayerList().getPlayerByName(TEN_C);
		Cu[] cu = new Cu[1];
		Path[] tam = new Path[1];
		long[] tt = new long[3];
		UUID[] id = new UUID[3];

		lam(() -> {
			cu[0] = new Cu(CongTac.bat("khu"), BanCo.so, BanCo.tep, BanCo.cacVung, BanCo.hopMay, BanCo.hopCongTrinh, Re.ganNha, Re.vungGan);
			tam[0] = Files.createTempDirectory("dq-khu-gop");
			Re.goHet();
			HaiDang.goHet();
			BanCo.tep = tam[0].resolve("khu.json");
			BanCo.so = new BanCo.So();
			BanCo.cacVung = c -> List.of();
			BanCo.hopMay = c -> List.of();
			BanCo.hopCongTrinh = c -> List.of();
			Re.ganNha = (lv, p, r) -> null;
			Re.vungGan = (lv, p, r) -> false;
			CauHinh.doc(tam[0].resolve("khong-co.json"));
			CongTac.dat("khu", true);
			CU.clear();
			for (String ten : new String[] {TEN_A, TEN_B, TEN_C}) lenhMc(s, "player " + ten + " spawn at " + (sinh.getX() + 0.5) + " " + (sinh.getY() + 1) + " " + (sinh.getZ() + 0.5)
				+ " facing 0 0 in minecraft:overworld in survival");
		});
		doi("nguoi gia vao", 400, () -> a.get() != null && b.get() != null && ba.get() != null);
		lam(() -> {
			for (int x = -12; x <= 12; x++) for (int z = -12; z <= 12; z++) khoi(w, san.offset(x, 0, z), Blocks.STONE.defaultBlockState());
			id[0] = a.get().getUUID();
			id[1] = b.get().getUUID();
			id[2] = ba.get().getUUID();
			for (ServerPlayer p : List.of(a.get(), b.get(), ba.get())) lenhMc(s, "effect give " + p.getGameProfile().name() + " minecraft:resistance 600 4");
			dua(a.get(), dung);
			dua(b.get(), xa);
			dua(ba.get(), xa);
		});
		cho(40);

		// ---- điểm hàng ----
		lam(() -> {
			Item[] mon = {Items.STONE, Items.COBBLESTONE, Items.SAND, Items.BONE, Items.BONE_MEAL, Items.SLIME_BALL, Items.OAK_LOG, Items.BLAZE_ROD, Items.ENDER_PEARL, Items.DIAMOND, Items.ARROW};
			int[] diem = {2, 2, 2, 6, 2, 15, 20, 40, 200, 0, 4};
			StringBuilder sai = new StringBuilder();
			for (int i = 0; i < mon.length; i++) {
				int co = GopHang.diem(new ItemStack(mon[i]));
				if (co != diem[i]) sai.append(mon[i]).append('=').append(co).append(' ');
			}
			kiem("diem tung loai", sai.length() == 0 && GopHang.diem(ItemStack.EMPTY) == 0, sai);
			banMoi(s, dung, re0, re1);
		});
		doi("Re duoc dung", 200, () -> vat(w, re0, true).size() == 1);

		// ---- Cống ----
		lam(() -> {
			ServerPlayer p = a.get();
			BanCo.OSo os = BanCo.oSo(O1);
			ItemStack ten = new ItemStack(Items.STONE, 5);
			ten.set(DataComponents.CUSTOM_NAME, Component.literal("da quy"));
			p.setItemInHand(InteractionHand.MAIN_HAND, ten);
			boolean x = GopHang.nop(p, O1, 0);
			kiem("do co ten bi tu choi, con nguyen", !x && GopHang.diem(ten) == 0 && conCam(p) == 5 && os.re.get(0).diem == 0 && os.cong == -1, conCam(p));
			cam(p, Items.STONE, 5);
			p.setGameMode(GameType.CREATIVE);
			boolean y = GopHang.nop(p, O1, 0);
			p.setGameMode(GameType.SURVIVAL);
			kiem("sang tao bi tu choi", !y && conCam(p) == 5 && os.cong == -1, conCam(p));
			tt[0] = HoSo.tanTinh(p);
			cam(p, Items.STONE, 1);
			boolean z = Re.cham(p, vat(w, re0, true).get(0));
			kiem("chuot phai cam hang thi nop", z && conCam(p) == 0 && os.re.get(0).diem == 2 && os.cong == 0, os.re.get(0).diem);
			cam(p, Items.STONE, 5);
			boolean k = GopHang.nop(p, O1, 1);
			kiem("Re thu hai cung o bi tu choi", !k && conCam(p) == 5 && os.re.get(1).diem == 0, os.cong);
			os.re.get(0).diem = 6000 - 350;
			cam(p, Items.ENDER_PEARL, 16);
			GopHang.nop(p, O1, 0);
			kiem("lam tron khong lay thua", conCam(p) == 14, conCam(p));
			kiem("Cong xong: 0 TT", os.re.get(0).xong && os.re.get(0).cach.equals("cong") && HoSo.tanTinh(p) == tt[0], os.re.get(0).cach);
			cam(p, Items.STONE, 5);
			kiem("Cong xong roi Re thu hai van bi tu choi", !GopHang.nop(p, O1, 1) && conCam(p) == 5, conCam(p));

			banMoi(s, dung, re0, re1);
			BanCo.oSo(O1).re.get(0).diem = 6000 - 200;
			cam(p, Items.STONE, 64);
			p.getInventory().setItem(10, new ItemStack(Items.STONE, 64));
			p.setShiftKeyDown(true);
			GopHang.nop(p, O1, 0);
			p.setShiftKeyDown(false);
			int con = p.getInventory().getItem(10).getCount();
			kiem("Shift nop het cung loai, chi lay du", BanCo.oSo(O1).re.get(0).xong && conCam(p) == 0 && con == 28, conCam(p) + " " + con);
			p.getInventory().clearContent();

			banMoi(s, dung, re0, re1);
			cam(p, Items.STONE, 64);
			GopHang.nop(p, O1, 0);
			int daGop = BanCo.oSo(O1).re.get(0).diem;
			BanCo.xongRe(O1, 0, "chien");
			int coSan = GopHang.diemCo(BanCo.oSo(O1), 1);
			cam(p, Items.STONE, 5);
			boolean sang = GopHang.nop(p, O1, 1);
			kiem("man Re tinh ca hang cong do cua Re kia", coSan == daGop && GopHang.diemCo(BanCo.oSo(O1), 1) == BanCo.oSo(O1).re.get(1).diem, coSan + " / " + daGop);
			kiem("Re cong do bi don bang Chien: cong tiep Re kia, hang cu theo sang", daGop > 0 && sang && conCam(p) == 0 && BanCo.oSo(O1).re.get(1).diem > daGop && BanCo.oSo(O1).re.get(0).diem == 0 && BanCo.oSo(O1).cong == 1,
				daGop + " -> " + BanCo.oSo(O1).re.get(1).diem);
			p.getInventory().clearContent();
		});

		// ---- Tĩnh một người ----
		lam(() -> {
			banMoi(s, dung, re0, re1);
			dua(a.get(), dung);
			kiem("khong co lua thi khong Tinh", !Tinh.mo(a.get(), O1, 0), "");
			khoi(w, lua0, Blocks.CAMPFIRE.defaultBlockState());
			Tinh.heSoThu = 20;
			tt[0] = HoSo.tanTinh(a.get());
			kiem("co lua thi mo duoc", Tinh.mo(a.get(), O1, 0), "");
		});
		doi("dong ho toi moc 1/3", 300, () -> {
			xoay(a.get());
			return Tinh.giay(O1, 0, id[0]) >= 120;
		});
		VIEC.add(i -> {
			xoay(a.get());
			return i >= 60;
		});
		lam(() -> {
			ItemStack giu = a.get().getMainHandItem().copy();
			cam(a.get(), Items.OAK_LOG, 64);
			BanCo.OSo goO = BanCo.oSo(O1);
			boolean canTruoc = Tinh.canCui(a.get(), O1, 0);
			Re.bam.bam(a.get(), O1, 0);
			int sauMot = conCam(a.get());
			for (int lan = 0; lan < 3; lan++) Re.bam.bam(a.get(), O1, 0);
			kiem("giu chuot khi them cui: chi mat mot khuc go", canTruoc && sauMot == 63 && conCam(a.get()) == 63 && goO.re.get(0).diem == 0 && goO.cong == -1, sauMot + " " + conCam(a.get()) + " " + goO.re.get(0).diem);
			Tinh.boCui(a.get(), O1, 0);
			a.get().setItemInHand(InteractionHand.MAIN_HAND, giu);
			kiem("khong them cui thi khong xong", Tinh.giay(O1, 0, id[0]) == 120 && !BanCo.oSo(O1).re.get(0).xong, Tinh.giay(O1, 0, id[0]));
			cam(a.get(), Items.OAK_LOG, 2);
			boolean x = Re.cham(a.get(), vat(w, re0, true).get(0));
			boolean y = Tinh.themCui(a.get(), O1, 0);
			kiem("chuot phai cam go thi them cui, moi moc mot lan", x && !y && conCam(a.get()) == 1 && BanCo.oSo(O1).re.get(0).diem == 0, conCam(a.get()));
			cam(a.get(), Items.OAK_LOG, 1);
			Re.cham(a.get(), vat(w, re0, true).get(0));
			kiem("chua toi moc cui thi go di duong cong", conCam(a.get()) == 0 && BanCo.oSo(O1).re.get(0).diem == GopHang.diem(new ItemStack(Items.OAK_LOG)), BanCo.oSo(O1).re.get(0).diem);
		});
		doi("dong ho toi moc 2/3", 300, () -> {
			xoay(a.get());
			return Tinh.giay(O1, 0, id[0]) >= 240;
		});
		lam(() -> {
			cam(a.get(), Items.STICK, 1);
			kiem("them que o moc 2/3", Tinh.themCui(a.get(), O1, 0) && conCam(a.get()) == 0, conCam(a.get()));
		});
		doi("Tinh mot nguoi xong", 300, () -> {
			xoay(a.get());
			return BanCo.oSo(O1).re.get(0).xong;
		});
		lam(() -> {
			long them = HoSo.tanTinh(a.get()) - tt[0];
			kiem("Tinh mot nguoi 360 giay, nhan ttRe", BanCo.oSo(O1).re.get(0).cach.equals("tinh") && Tinh.giayXong == 360 && them == CauHinh.ttRe[0], Tinh.giayXong + " giay, " + them + " TT");
			khoi(w, lua1, Blocks.CAMPFIRE.defaultBlockState());
			kiem("Tinh lan hai cung o bi tu choi", !Tinh.mo(a.get(), O1, 1), "");
			dua(b.get(), dung.west());
			kiem("nguoi khac mo duoc Re thu hai", Tinh.mo(b.get(), O1, 1), "");
		});
		cho(100); // B đứng im
		lam(() -> {
			kiem("treo may khong tinh", Tinh.giay(O1, 1, id[1]) == 60 && !BanCo.oSo(O1).re.get(1).xong, Tinh.giay(O1, 1, id[1]));
			// ---- Tĩnh hai người ----
			banMoi(s, dung, re0, re1);
			dua(a.get(), dung);
			dua(b.get(), choB);
			Tinh.giayXong = 0;
			tt[0] = HoSo.tanTinh(a.get());
			tt[1] = HoSo.tanTinh(b.get());
			kiem("mo Tinh cho hai nguoi", Tinh.mo(a.get(), O1, 0), "");
		});
		doi("hai nguoi toi moc 80", 300, () -> {
			xoay(a.get());
			xoay(b.get());
			return Tinh.giay(O1, 0, id[0]) >= 80 && Tinh.giay(O1, 0, id[1]) >= 80;
		});
		lam(() -> {
			for (ServerPlayer p : List.of(a.get(), b.get())) {
				cam(p, Items.COAL, 1);
				Tinh.themCui(p, O1, 0);
			}
		});
		doi("hai nguoi toi moc 160", 300, () -> {
			xoay(a.get());
			xoay(b.get());
			return Tinh.giay(O1, 0, id[0]) >= 160 && Tinh.giay(O1, 0, id[1]) >= 160;
		});
		lam(() -> {
			cam(a.get(), Items.COAL, 1);
			Tinh.themCui(a.get(), O1, 0);
		});
		// B thêm củi trễ một nhịp; người thứ ba lúc này mới vào ngồi
		doi("A di truoc", 300, () -> {
			xoay(a.get());
			return Tinh.giay(O1, 0, id[0]) >= 180;
		});
		lam(() -> {
			cam(b.get(), Items.COAL, 1);
			Tinh.themCui(b.get(), O1, 0);
			dua(ba.get(), dung.north(2));
			tt[2] = HoSo.tanTinh(ba.get());
		});
		doi("Tinh hai nguoi xong", 300, () -> {
			xoay(a.get());
			xoay(b.get());
			xoay(ba.get());
			return BanCo.oSo(O1).re.get(0).xong;
		});
		lam(() -> {
			BanCo.OSo os = BanCo.oSo(O1);
			long x = HoSo.tanTinh(a.get()) - tt[0], y = HoSo.tanTinh(b.get()) - tt[1], z = HoSo.tanTinh(ba.get()) - tt[2];
			kiem("Tinh hai nguoi 240 giay, moi nguoi nhan ttRe", Tinh.giayXong == 240 && x == CauHinh.ttRe[0] && y == CauHinh.ttRe[0], Tinh.giayXong + " giay, " + x + " " + y);
			kiem("cham vai giay nhung qua 75 % van nhan va duoc ghi", y == CauHinh.ttRe[0] && os.tinh.contains(id[1]), y);
			kiem("duoi 75 % khong nhan, khong bi ghi", z == 0 && !os.tinh.contains(id[2]), z);
			dua(ba.get(), xa);

			// ---- Rễ đang Tĩnh dở thì người khác dọn bằng Chiến ----
			banMoi(s, dung, re0, re1);
			Tinh.heSoThu = 1;
			Tinh.mo(a.get(), O1, 0);
		});
		cho(40);
		lam(() -> {
			Tinh.datTien(a.get(), O1, 0, 760);
			Tinh.datTien(b.get(), O1, 0, 740);
			tt[0] = HoSo.tanTinh(a.get());
			tt[1] = HoSo.tanTinh(b.get());
			BanCo.xongRe(O1, 0, "chien");
		});
		cho(30);
		lam(() -> {
			long x = HoSo.tanTinh(a.get()) - tt[0], y = HoSo.tanTinh(b.get()) - tt[1];
			kiem("Re xong bang Chien: nguoi da Tinh qua 75 % van nhan, duoi thi khong", x == CauHinh.ttRe[0] && y == 0, x + " " + y);

			// ---- phiên tự đóng ----
			banMoi(s, dung, re0, re1);
			dua(a.get(), dung);
			dua(b.get(), xa);
			Tinh.heSoThu = 1;
			kiem("mo lai de thu dong phien", Tinh.mo(a.get(), O1, 0), "");
		});
		cho(40);
		lam(() -> {
			kiem("phien dang chay", Tinh.giay(O1, 0, id[0]) > 0, Tinh.giay(O1, 0, id[0]));
			khoi(w, lua0, Blocks.AIR.defaultBlockState());
			khoi(w, lua1, Blocks.AIR.defaultBlockState());
		});
		cho(40);
		lam(() -> {
			kiem("lua mat thi phien dong", Tinh.giay(O1, 0, id[0]) == -1, Tinh.giay(O1, 0, id[0]));
			khoi(w, lua0, Blocks.CAMPFIRE.defaultBlockState());
			Tinh.mo(a.get(), O1, 0);
		});
		cho(40);
		lam(() -> {
			Tinh.heSoThu = 20;
			dua(a.get(), xa);
		});
		cho(45);
		lam(() -> kiem("vang duoi 60 giay phien con", Tinh.giay(O1, 0, id[0]) > 0, Tinh.giay(O1, 0, id[0])));
		cho(60);
		lam(() -> {
			kiem("vang qua 60 giay thi phien dong", Tinh.giay(O1, 0, id[0]) == -1, Tinh.giay(O1, 0, id[0]));
			Tinh.heSoThu = 1;
			Tinh.xoaHet();
			// lửa nhô khỏi sàn sẽ làm lệch độ cao trung bình
			khoi(w, lua0, Blocks.AIR.defaultBlockState());
			khoi(w, lua1, Blocks.AIR.defaultBlockState());
		});

		// ---- Hải Đăng ----
		BlockPos den9 = san.above(10), den10 = san.above(11);
		lam(() -> {
			banMoi(s, dung, re0, re1);
			dua(a.get(), dung.east(2));
			dua(b.get(), xa);
			// đỉnh núi: cột đặc đủ dài nhưng đất quanh cao bằng
			for (int y = 1; y <= 10; y++) khoi(w, san.below(y), Blocks.STONE.defaultBlockState());
			khoi(w, dung, Blocks.GLOWSTONE.defaultBlockState());
			kiem("den tren dinh nui truot", !HaiDang.kiemThap(w, dung), "");
			khoi(w, dung, Blocks.AIR.defaultBlockState());
			for (int y = 1; y <= 9; y++) khoi(w, san.above(y), Blocks.STONE.defaultBlockState());
			khoi(w, den9, Blocks.SEA_LANTERN.defaultBlockState());
			kiem("thap 9 khoi truot", !HaiDang.kiemThap(w, den9), "");
			khoi(w, den9, Blocks.STONE.defaultBlockState());
			khoi(w, den10, Blocks.SEA_LANTERN.defaultBlockState());
			kiem("thap 10 khoi dat", HaiDang.kiemThap(w, den10), "");
			dua(a.get(), den10.east(2));
			boolean chua = HaiDang.dat(a.get(), O1);
			kiem("chua ha Thu Khu thi chua dung duoc", !chua && BanCo.oSo(O1).den == null, chua);
			BanCo.oSo(O1).thu = true;
			dua(a.get(), den10.east(2));
			boolean duoc = HaiDang.dat(a.get(), O1);
			kiem("dung duoc Hai Dang", duoc && BanCo.oSo(O1).den != null && BanCo.oSo(O1).den.y == den10.getY(), duoc);
			dua(a.get(), dung.east(2));
		});
		cho(5);
		lam(() -> {
			kiem("thuc the den khong bi xoa nhu mo coi", vat(w, den10, true).size() == 1 && vat(w, den10, false).size() == 1, vat(w, den10, true).size() + " " + vat(w, den10, false).size());
			BanCo.OSo os = BanCo.oSo(O1);
			os.den.diem = 15000 - 400;
			cam(a.get(), Items.ENDER_PEARL, 16);
			boolean x = HaiDang.cham(a.get(), vat(w, den10, true).get(0));
			kiem("du diem thi sang", x && conCam(a.get()) == 14 && os.sang.equals("thap") && BanCo.soSang() == 1, os.sang + " " + conCam(a.get()));
			for (int y = 1; y <= 11; y++) khoi(w, san.above(y), Blocks.AIR.defaultBlockState());
			a.get().getInventory().clearContent();
		});
		cho(40);
		lam(() -> kiem("pha den van sang, chi con chu noi", BanCo.oSo(O1).sang.equals("thap") && vat(w, den10, true).isEmpty() && vat(w, den10, false).size() == 1,
			vat(w, den10, true).size() + " " + vat(w, den10, false).size()));

		// ---- dọn ----
		lam(() -> {
			Re.goHet();
			HaiDang.goHet();
			Tinh.xoaHet();
			Tinh.heSoThu = 1;
			Cu c = cu[0];
			BanCo.so = c.so();
			BanCo.tep = c.tep();
			BanCo.cacVung = c.vung();
			BanCo.hopMay = c.may();
			BanCo.hopCongTrinh = c.congTrinh();
			Re.ganNha = c.nha();
			Re.vungGan = c.vungGan();
			CongTac.dat("khu", c.khu());
			CauHinh.doc(DqKhu.tepCauHinh());
			for (ServerPlayer p : new ServerPlayer[] {a.get(), b.get(), ba.get()}) {
				if (p == null) continue;
				p.getInventory().clearContent();
				p.removeAllEffects();
				// xoá cả hồ sơ thử: Tàn Tinh và số cả đời
				((AttachmentTarget) p).removeAttached((AttachmentType<?>) tinhHoc(HoSo.class, "LOAI"));
				dua(p, sinh.above());
			}
			CU.forEach((p, st) -> w.setBlock(p, st, 18));
			CU.clear();
			for (String ten : new String[] {TEN_A, TEN_B, TEN_C}) lenhMc(s, "player " + ten + " kill");
		});
		doi("nguoi gia roi di", 200, () -> a.get() == null && b.get() == null && ba.get() == null);
		cho(40); // đợi luồng đĩa ghi xong vào thư mục tạm
		lam(() -> {
			for (UUID u : id) ((Map<?, ?>) tinhHoc(HoSo.class, "BANG")).remove(u);
			try (var ds = Files.walk(tam[0])) {
				for (Path t : ds.sorted(Comparator.reverseOrder()).toList()) Files.delete(t);
			} catch (IOException e) {
				kiem("don thu muc tam", false, e);
			}
			LOG.info("[Thu] TONG: {} dat, {} hong", dat, hong);
		});
	}
}
