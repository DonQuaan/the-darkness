package quantri;

import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.Structure;

/** Tự kiểm tên công trình. Chỉ có trên server thử: lệnh console quantri-tukiem-tenct, kết quả ở log, dòng [TuKiem]. */
final class TuKiemTenCongTrinh {
	private static final boolean BAT = "local-test-token-000000".equals(System.getenv("BRIDGE_TOKEN"));
	private static int dat;
	private static int hong;

	private TuKiemTenCongTrinh() {}

	static void dangKy() {
		if (!BAT) return;
		CommandRegistrationCallback.EVENT.register((d, ctx, env) -> d.register(Commands.literal("quantri-tukiem-tenct")
			.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_OWNERS)).executes(c -> {
				if (c.getSource().getEntity() != null) return 0; // chỉ console
				dat = hong = 0;
				try {
					thuan();
					that(c.getSource().getServer());
				} catch (Exception e) {
					hong++;
					Bridge.LOG.error("[TuKiem] HONG tenct: nem loi", e);
				}
				Bridge.LOG.info("[TuKiem] XONG tenct: {} dat, {} HONG", dat, hong);
				c.getSource().sendSuccess(() -> Component.literal("tenct: " + dat + " dat, " + hong + " hong"), false);
				return 1;
			})));
	}

	private static void thuan() {
		var thap = new TenCongTrinh.Ct("a", 1, 1);
		var cao = new TenCongTrinh.Ct("b", 2, 4);
		kiem("chong nhau lay cap cao nhat", TenCongTrinh.chon(List.of(thap, cao)) == cao && TenCongTrinh.chon(List.of(cao, thap)) == cao && TenCongTrinh.chon(List.of()) == null, "");
		kiem("id la thi khong co cap", TenCongTrinh.cap("khong:co") == -1 && TenCongTrinh.cap("minecraft:village_plains") >= 0, TenCongTrinh.cap("minecraft:village_plains"));

		var n = new TenCongTrinh.Nho();
		kiem("lan dau thi tieu de", TenCongTrinh.kieu(n, cao, 0) == TenCongTrinh.Kieu.LAN_DAU, "");
		kiem("con dung trong thi im, ke ca qua 5 phut", TenCongTrinh.kieu(n, cao, TenCongTrinh.CACH_LAI + 40) == TenCongTrinh.Kieu.IM, "");
		TenCongTrinh.kieu(n, null, TenCongTrinh.CACH_LAI + 80);
		kiem("buoc ra roi vao lai ngay thi im du da dung trong qua 5 phut", TenCongTrinh.kieu(n, cao, TenCongTrinh.CACH_LAI + 120) == TenCongTrinh.Kieu.IM, "");
		TenCongTrinh.kieu(n, null, TenCongTrinh.CACH_LAI + 160);
		kiem("roi di du 5 phut roi quay lai thi chi thanh do", TenCongTrinh.kieu(n, cao, 2 * TenCongTrinh.CACH_LAI + 120) == TenCongTrinh.Kieu.THANH_DO, "");
		kiem("chunk goc khac la cong trinh khac", TenCongTrinh.kieu(n, new TenCongTrinh.Ct("b", 3, 4), 100) == TenCongTrinh.Kieu.LAN_DAU, "");
		kiem("cap 0 chi thanh do", TenCongTrinh.kieu(n, new TenCongTrinh.Ct("c", 4, 0), 100) == TenCongTrinh.Kieu.THANH_DO, "");
		for (int i = 0; i < TenCongTrinh.TRAN_NHO + 50; i++) TenCongTrinh.kieu(n, new TenCongTrinh.Ct("d", i, 1), i);
		kiem("bo nho co tran", n.hien.size() == TenCongTrinh.TRAN_NHO, n.hien.size());

		var lan = TenCongTrinh.Kieu.LAN_DAU;
		var ngan = TenCongTrinh.soan(lan, 3, "A".repeat(20), false, "Khó", "Giáp sắt, khiên");
		kiem("ten ngan lam tieu de, giap ra thanh do", ngan.equals(new TenCongTrinh.Chu("A".repeat(20), "Khó", "Nên có giáp sắt", true)), ngan);
		var dai = TenCongTrinh.soan(lan, 3, "A".repeat(21), true, "Khó", "Giáp sắt");
		kiem("ten dai xuong phu de", dai.equals(new TenCongTrinh.Chu(" ", "A".repeat(21), "Khó · có boss · nên có giáp sắt", true)), dai);
		var lai = TenCongTrinh.soan(TenCongTrinh.Kieu.THANH_DO, 3, "Làng", false, "Khó", "Giáp sắt");
		kiem("thanh do khong tieu de, khong tieng", lai.equals(new TenCongTrinh.Chu(null, null, "Làng · Khó · nên có giáp sắt", false)), lai);
		int daiNhat = 0;
		var b = bang();
		for (String id : b.getAsJsonObject("ct").keySet()) {
			if (TenCongTrinh.cap(id) < 0) continue;
			int cap = TenCongTrinh.cap(id);
			for (var k : List.of(lan, TenCongTrinh.Kieu.THANH_DO)) {
				var c = TenCongTrinh.soan(k, cap, BanDo.ten(id), BanDo.coBoss(id), b.getAsJsonArray("capTen").get(cap).getAsString(), b.getAsJsonArray("toiThieu").get(cap).getAsJsonObject().get("giap").getAsString());
				daiNhat = Math.max(daiNhat, c.thanhDo().length());
				if (c.phuDe() != null && c.phuDe().length() > 42) daiNhat = 999;
			}
		}
		kiem("ca bang: thanh do khong qua 80 chu, phu de khong qua 42", daiNhat <= 80, daiNhat);
	}

	private static com.google.gson.JsonObject bang() {
		return JsonParser.parseReader(new InputStreamReader(TuKiemTenCongTrinh.class.getResourceAsStream("/congtrinh.json"), StandardCharsets.UTF_8)).getAsJsonObject();
	}

	/** Công trình thật gần điểm hồi sinh. /place không ghi công trình vào chunk nên phải tìm cái thế giới tự sinh; chỉ bài kiểm mới được ép nạp. */
	private static void that(MinecraftServer s) throws Exception {
		ServerLevel w = s.overworld();
		var so = w.registryAccess().lookupOrThrow(Registries.STRUCTURE);
		List<Holder<Structure>> ds = new ArrayList<>();
		so.listElements().forEach(h -> {
			String id = h.key().identifier().toString();
			if (TenCongTrinh.cap(id) > 0 && id.startsWith("minecraft:village")) ds.add(h);
		});
		var thay = w.getChunkSource().getGenerator().findNearestMapStructure(w, HolderSet.direct(ds), BlockPos.ZERO, 100, false);
		if (thay == null) throw new IllegalStateException("khong tim thay lang nao");
		Structure loai = thay.getSecond().value();
		String id = so.getKey(loai).toString();
		var goc = w.getChunk(thay.getFirst().getX() >> 4, thay.getFirst().getZ() >> 4);
		var start = goc.getStartForStructure(loai);
		if (start == null) throw new IllegalStateException("chunk goc khong co " + id);
		BlockPos trong = start.getPieces().getFirst().getBoundingBox().getCenter();
		w.getChunk(trong.getX() >> 4, trong.getZ() >> 4);
		var co = TenCongTrinh.tai(w, trong);
		var chon = TenCongTrinh.chon(co);
		kiem("dung trong manh thi ra dung id", co.stream().anyMatch(c -> c.id().equals(id) && c.goc() == start.getChunkPos().pack()) && chon.cap() >= TenCongTrinh.cap(id), id + " tai " + trong.toShortString() + " -> " + co);
		var hop = start.getBoundingBox();
		BlockPos tren = new BlockPos(trong.getX(), hop.maxY() + 40, trong.getZ());
		var o = TenCongTrinh.tai(w, tren);
		kiem("cao hon cong trinh 40 khoi thi rong", o.isEmpty(), o);
		BlockPos ben = new BlockPos(hop.maxX() + 40, trong.getY(), trong.getZ());
		w.getChunk(ben.getX() >> 4, ben.getZ() >> 4);
		var n = TenCongTrinh.tai(w, ben);
		kiem("ngoai mep 40 khoi thi khong tinh", n.stream().noneMatch(c -> c.id().equals(id)), n);

		BlockPos xa = new BlockPos(20_000_000, 70, 20_000_000);
		int truoc = w.getChunkSource().getLoadedChunksCount();
		kiem("chunk chua nap thi rong va khong nap them", TenCongTrinh.tai(w, xa).isEmpty() && w.getChunkSource().getChunkNow(xa.getX() >> 4, xa.getZ() >> 4) == null, truoc + " chunk");

		ServerLevel nether = s.getLevel(net.minecraft.world.level.Level.NETHER);
		kiem("chieu khac khong loi", nether == null || TenCongTrinh.tai(nether, new BlockPos(0, 70, 0)) != null, "");

		var gia = FakePlayer.get(w);
		gia.snapTo(trong.getX() + 0.5, trong.getY(), trong.getZ() + 0.5);
		TenCongTrinh.NHO.remove(gia.getUUID());
		TenCongTrinh.xet(gia, s.getTickCount());
		var nho = TenCongTrinh.NHO.get(gia.getUUID());
		kiem("xet nguoi choi that su gui duoc va ghi nho", nho != null && nho.hien.size() == 1, nho == null ? "" : nho.hien.keySet());

		for (int i = 0; i < 2000; i++) TenCongTrinh.xet(gia, s.getTickCount()); // làm nóng
		int lan = 10_000;
		long t = System.nanoTime();
		for (int i = 0; i < lan; i++) TenCongTrinh.xet(gia, s.getTickCount());
		double ms = (System.nanoTime() - t) / 1e6 / lan;
		kiem("mot lan xet trong cong trinh duoi 0,2 ms", ms < 0.2, String.format("%.5f ms", ms));
		TenCongTrinh.NHO.remove(gia.getUUID());

		// mọi mục bảng có cấp đều đọc được giáp nên có
		var bang = bang();
		long loi = bang.getAsJsonObject("ct").keySet().stream().filter(k -> TenCongTrinh.cap(k) < 0 || TenCongTrinh.cap(k) >= bang.getAsJsonArray("toiThieu").size()).count();
		kiem("moi muc trong bang co cap hop le", loi == 0, loi);
	}

	private static void kiem(String ten, boolean ok, Object thay) {
		if (ok) dat++;
		else hong++;
		Bridge.LOG.info("[TuKiem] {} {}: {}", ok ? "DAT " : "HONG", ten, thay);
	}
}
