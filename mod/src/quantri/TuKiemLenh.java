package quantri;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import dqchung.CongTac;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gamerules.GameRules;

/** Tự kiểm trần lệnh xây và sinh chunk. Chỉ có trên server thử: lệnh console quantri-tukiem-lenh, kết quả ở log, dòng [TuKiem]. */
final class TuKiemLenh {
	private static final boolean BAT = "local-test-token-000000".equals(System.getenv("BRIDGE_TOKEN"));
	/** Góc một chunk trên cao, chỗ bài này đặt rồi dọn khối. */
	private static final BlockPos CHO = new BlockPos(0, 250, -80);
	private static int dat, hong, buoc, nhip;
	private static boolean sinhCu, lenhCu;
	private static int luuTruoc, daLuu;

	private static final class Nguoi extends FakePlayer {
		final List<String> tin = new ArrayList<>();

		Nguoi(ServerLevel w, String ten) {
			super(w, new GameProfile(UUID.randomUUID(), ten));
			setPos(CHO.getX() + 8.5, CHO.getY() + 3, CHO.getZ() + 8.5);
		}

		@Override
		public void sendSystemMessage(Component c) {
			tin.add(c.getString());
		}

		long nhac() {
			return tin.stream().filter(GioiHanLenh.NHAC::equals).count();
		}
	}

	private TuKiemLenh() {}

	static void dangKy() {
		if (!BAT) return;
		CommandRegistrationCallback.EVENT.register((d, ctx, env) -> d.register(Commands.literal("quantri-tukiem-lenh")
			.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_OWNERS)).executes(c -> {
				if (c.getSource().getEntity() != null || buoc != 0) return 0;
				buoc = -1; // chạy ở cuối nhịp: lệnh gọi từ trong một lệnh khác chỉ được xếp hàng, chưa chạy ngay
				c.getSource().sendSuccess(() -> Component.literal("dang kiem, xem log [TuKiem]"), false);
				return 1;
			})));
		ServerTickEvents.END_SERVER_TICK.register(s -> {
			if (buoc == 0) return;
			try {
				if (buoc == -1) batDau(s);
				else moiNhip(s);
			} catch (Throwable e) {
				hong++;
				Bridge.LOG.error("[TuKiem] HONG lenh: nem loi", e);
				ketThuc(s);
			}
		});
	}

	private static void kiem(String ten, boolean ok, Object thay) {
		if (ok) dat++;
		else hong++;
		Bridge.LOG.info("[TuKiem] {} lenh {}: {}", ok ? "DAT " : "HONG", ten, thay);
	}

	private static void go(Nguoi p, String lenh) throws Exception {
		Method m = ServerGamePacketListenerImpl.class.getDeclaredMethod("performUnsignedChatCommand", String.class);
		m.setAccessible(true);
		m.invoke(p.connection, lenh);
	}

	private static void console(MinecraftServer s, String lenh) {
		s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(), lenh);
	}

	private static String dat1(int i) {
		return "setblock " + (CHO.getX() + i % 16) + " " + CHO.getY() + " " + (CHO.getZ() + i / 16) + " stone";
	}

	private static int demDa(ServerLevel w) {
		int n = 0;
		for (int i = 0; i < 256; i++) if (w.getBlockState(CHO.offset(i % 16, 0, i / 16)).is(Blocks.STONE)) n++;
		return n;
	}

	private static void don(ServerLevel w) {
		for (BlockPos o : BlockPos.betweenClosed(CHO, CHO.offset(15, 2, 15))) w.setBlock(o, Blocks.AIR.defaultBlockState(), 2);
	}

	private static void batDau(MinecraftServer s) {
		dat = hong = nhip = 0;
		sinhCu = CongTac.bat("sinhchunk");
		lenhCu = CongTac.bat("gioihanlenh");
		SinhChunk.giuThuc = true;
		buoc = 1;
		try {
			lenh(s);
		} catch (Throwable e) {
			hong++;
			Bridge.LOG.error("[TuKiem] HONG lenh: nem loi", e);
		}
		SinhChunk.quen();
		SinhChunk.soNguoi = x -> 0;
		CongTac.dat("sinhchunk", true);
		luuTruoc = SinhChunk.soLanLuu();
		console(s, "dq15-sinhchunk bat 2 -4000 -4000");
	}

	private static void lenh(MinecraftServer s) throws Exception {
		ServerLevel w = s.overworld();
		int cx = CHO.getX() >> 4, cz = CHO.getZ() >> 4;
		boolean daEp = !w.setChunkForced(cx, cz, true);
		w.getChunk(cx, cz);
		Nguoi op = new Nguoi(w, "KiemOp"), thuong = new Nguoi(w, "KiemThuong");
		int lenhTran = GioiHanLenh.lenhMoiGiay;
		long khoiTran = GioiHanLenh.khoiMoiGiay;
		try {
			don(w);
			s.getPlayerList().op(op.nameAndId());
			CongTac.dat("gioihanlenh", true);
			GioiHanLenh.xoa();
			int duoc = 0;
			UUID ma = UUID.randomUUID();
			for (int i = 0; i < 20; i++) if (GioiHanLenh.xet(ma, 32_768, i * 50_000_000L)) duoc++;
			kiem("20 lenh fill 32.768 khoi trong mot giay (dung nhip client da va): khong lenh nao bi tu choi", duoc == 20, duoc + "/20");
			GioiHanLenh.xoa();
			// trần lấy từ cấu hình đang nạp; cấu hình nâng quá số lệnh bài bắn thì hạ tạm, finally trả lại
			if (lenhTran >= 190) GioiHanLenh.lenhMoiGiay = 40;
			int tran = GioiHanLenh.lenhMoiGiay, qua = tran + 10;
			for (int i = 0; i < 200; i++) go(op, dat1(i));
			kiem("op 200 setblock trong mot nhip: chi chay trong tran", demDa(w) == tran, demDa(w) + "/" + tran);
			kiem("chi co dung mot dong bao", op.nhac() == 1, op.nhac());

			don(w);
			for (int i = 0; i < 30; i++) go(thuong, dat1(i));
			kiem("nguoi khong op van bi chan nhu cu", demDa(w) == 0 && thuong.nhac() == 0 && thuong.tin.size() == 30, demDa(w) + " khoi, " + thuong.tin.size() + " tin");

			for (int i = 0; i < qua; i++) console(s, dat1(i));
			kiem("console khong bi chan", demDa(w) == qua, demDa(w) + "/" + qua);

			don(w);
			GioiHanLenh.xoa();
			GioiHanLenh.khoiMoiGiay = 10;
			String hop = CHO.getX() + " " + CHO.getY() + " " + CHO.getZ() + " " + (CHO.getX() + 1) + " " + (CHO.getY() + 1) + " " + (CHO.getZ() + 1);
			go(op, "fill " + hop + " stone");
			go(op, "execute run fill " + hop + " glass");
			go(op, "clone " + hop + " " + (CHO.getX() + 8) + " " + CHO.getY() + " " + CHO.getZ());
			kiem("tran khoi: fill dau chay, fill va clone sau bi chan", w.getBlockState(CHO).is(Blocks.STONE) && w.getBlockState(CHO.offset(8, 0, 0)).isAir(), w.getBlockState(CHO));

			don(w);
			GioiHanLenh.khoiMoiGiay = khoiTran;
			GioiHanLenh.xoa();
			long nhacCu = op.nhac();
			op.setPos(CHO.getX() + 5000, CHO.getY() + 3, CHO.getZ() + 5000);
			go(op, "execute positioned " + CHO.getX() + " " + CHO.getY() + " " + CHO.getZ() + " run fill ~ ~ ~ ~1 ~ ~1 stone");
			kiem("execute positioned tu xa: lenh nho khong bi tu choi", demDa(w) == 4 && op.nhac() == nhacCu, demDa(w));
			op.setPos(CHO.getX() + 8.5, CHO.getY() + 3, CHO.getZ() + 8.5);

			don(w);
			GioiHanLenh.xoa();
			Nguoi op2 = op;
			for (int i = 0; i < 50; i++) {
				String o = (CHO.getX() + i % 16) + " " + CHO.getY() + " " + (CHO.getZ() + i / 16);
				go(op2, "execute run fill " + o + " " + o + " stone");
			}
			// mỗi lệnh bọc execute tính bằng trần khối một lệnh của game
			long moiLenh = w.getGameRules().get(GameRules.MAX_BLOCK_MODIFICATIONS);
			long choPhep = Math.max(1, Math.min(GioiHanLenh.lenhMoiGiay, GioiHanLenh.khoiMoiGiay / moiLenh));
			kiem("50 lenh execute run fill: chan khi qua tran", choPhep < 50 && demDa(w) == choPhep, demDa(w) + "/" + choPhep);

			don(w);
			GioiHanLenh.xoa();
			GioiHanLenh.khoiMoiGiay = 4;
			go(op, "fill " + hop + " stone");
			go(op, "fill " + (CHO.getX() + 8) + " " + CHO.getY() + " " + CHO.getZ() + " " + (CHO.getX() + 9) + " " + (CHO.getY() + 1) + " " + (CHO.getZ() + 1) + " stone");
			kiem("cua so trong thi lenh lon qua, lenh lon thu hai bi chan", w.getBlockState(CHO).is(Blocks.STONE) && w.getBlockState(CHO.offset(8, 0, 0)).isAir(), w.getBlockState(CHO));

			don(w);
			GioiHanLenh.khoiMoiGiay = khoiTran;
			GioiHanLenh.xoa();
			CongTac.dat("gioihanlenh", false);
			for (int i = 0; i < qua; i++) go(op, dat1(i));
			kiem("cong tac tat thi khong chan", demDa(w) == qua, demDa(w) + "/" + qua);
		} finally {
			if (hong > 0) Bridge.LOG.info("[TuKiem] lenh: tin op nhan duoc {}", op.tin.stream().distinct().limit(5).toList());
			don(w);
			s.getPlayerList().deop(op.nameAndId());
			GioiHanLenh.lenhMoiGiay = lenhTran;
			GioiHanLenh.khoiMoiGiay = khoiTran;
			GioiHanLenh.xoa();
			if (!daEp) w.setChunkForced(cx, cz, false);
		}
	}

	private static void sang(int moi) {
		buoc = moi;
		nhip = 0;
	}

	private static void moiNhip(MinecraftServer s) throws Exception {
		nhip++;
		if (nhip % 200 == 0) Bridge.LOG.info("[TuKiem] lenh cho sinh chunk: buoc {}, {}/{}", buoc, SinhChunk.da(), SinhChunk.tong());
		if (buoc == 1) { // đang sinh
			if (SinhChunk.dangChay() && nhip < 2400) return;
			kiem("sinh ban kinh 2 du 25 chunk", !SinhChunk.dangChay() && SinhChunk.da() == 25 && SinhChunk.tong() == 25, SinhChunk.da() + "/" + SinhChunk.tong());
			kiem("xong thi luu the gioi dung mot lan", SinhChunk.soLanLuu() - luuTruoc == 1, SinhChunk.soLanLuu() - luuTruoc);
			sang(2);
		} else if (buoc == 2 && nhip == 40) { // chờ luồng đĩa ghi xong
			kiemTep(s, "tep tien do ghi dung khi xong", 25, false);
			SinhChunk.soNguoi = x -> 1;
			console(s, "dq15-sinhchunk bat 2 -6000 -6000");
			sang(3);
		} else if (buoc == 3 && nhip == 60) {
			kiem("co nguoi thi dung yen", SinhChunk.dangChay() && SinhChunk.da() == 0, SinhChunk.da());
			luuTruoc = SinhChunk.soLanLuu();
			console(s, "dq15-sinhchunk dung");
			console(s, "dq15-sinhchunk dung");
			kiem("dung thi luu the gioi dung mot lan", SinhChunk.soLanLuu() - luuTruoc == 1, SinhChunk.soLanLuu() - luuTruoc);
			SinhChunk.soNguoi = x -> 0;
			sang(4);
		} else if (buoc == 4 && nhip == 40) {
			kiem("dung thi dung han", !SinhChunk.dangChay() && SinhChunk.da() == 0, SinhChunk.da());
			kiemTep(s, "tep ghi trang thai dung", 0, false);
			console(s, "dq15-sinhchunk bat 3 -8000 -8000");
			sang(5);
		} else if (buoc == 5) { // chờ tới lúc có chunk đang sinh dở rồi bật lượt khác
			if (SinhChunk.dangCho() == 0 && nhip < 200) return;
			int cho = SinhChunk.dangCho();
			console(s, "dq15-sinhchunk bat 1 -9000 -9000");
			kiem("bat lai khi dang sinh do: tien do ve 0, khong mang hang cho cua luot cu", cho > 0 && SinhChunk.da() == 0 && SinhChunk.dangCho() == 0,
				cho + " cho truoc, da " + SinhChunk.da() + ", cho sau " + SinhChunk.dangCho());
			sang(6);
		} else if (buoc == 6) { // dừng giữa chừng
			if (SinhChunk.dangCho() == 0 && nhip < 200) return;
			int cho = SinhChunk.dangCho();
			daLuu = SinhChunk.da();
			console(s, "dq15-sinhchunk dung");
			kiem("dung khi dang sinh do: co chunk dang cho, so da lam giu nguyen", cho > 0 && SinhChunk.da() == daLuu && SinhChunk.dangCho() == 0,
				cho + " cho truoc, da " + SinhChunk.da() + "/" + daLuu);
			sang(7);
		} else if (buoc == 7 && nhip == 5) {
			kiem("dung roi thi so da lam khong tu tang (chunk chua xong khong bi tinh)", SinhChunk.da() == daLuu, SinhChunk.da() + "/" + daLuu);
			ketThuc(s);
		}
	}

	private static void kiemTep(MinecraftServer s, String ten, int da, boolean chay) throws Exception {
		JsonObject o = JsonParser.parseString(Files.readString(SinhChunk.tep(s))).getAsJsonObject();
		kiem(ten, o.get("r").getAsInt() == 2 && o.get("da").getAsInt() == da && o.get("chay").getAsBoolean() == chay, o);
	}

	private static void ketThuc(MinecraftServer s) {
		buoc = 0;
		SinhChunk.quen();
		SinhChunk.soNguoi = MinecraftServer::getPlayerCount;
		SinhChunk.giuThuc = false;
		CongTac.dat("sinhchunk", sinhCu);
		CongTac.dat("gioihanlenh", lenhCu);
		try {
			Files.deleteIfExists(SinhChunk.tep(s));
		} catch (java.io.IOException e) {
			hong++;
			Bridge.LOG.error("[TuKiem] HONG lenh: khong xoa duoc tep tien do", e);
		}
		Bridge.LOG.info("[TuKiem] XONG lenh: {} dat, {} HONG", dat, hong);
	}
}
