package dq2coche;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dq2nen.*;
import dq2nen.loi.Json2;
import dqchung.Guc;
import dqchung.Khoi;
import dqchung.Man;
import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.entity.TrialSpawnerBlockEntity;
import net.minecraft.world.level.levelgen.Heightmap;

/** Đài ngắm mở vùng: đứng cao ngoài trời, giơ ống nhòm thì công trình và tổ quái quanh đó được ghi lên bản đồ chung của cả nhóm. */
public final class CcDaiNgamMoVung implements CoChe {
	@Override
	public void mo(KhungCoChe k) {
		k.dungMon((p, tay, mon) -> {
			if (mon.is(Items.SPYGLASS)) ngam(k, p);
			return InteractionResult.PASS; // ống nhòm vẫn phóng to như thường
		});
		k.trang("minecraft:spyglass", (p, man) -> ve(k, p, man), (p, nut) -> {});
	}

	private static void ngam(KhungCoChe k, ServerPlayer p) {
		if (Guc.dangGuc(p)) return;
		ServerLevel w = p.level();
		String chieu = w.dimension().identifier().toString(), o = BanDoChung.o(chieu, p.getBlockX(), p.getBlockZ(), k.nguyen("o_khoi", 384));
		int cao = k.nguyen("cao", 12);
		List<Integer> dat = new ArrayList<>();
		for (int[] d : new int[][] {{24, 0}, {-24, 0}, {0, 24}, {0, -24}}) {
			int x = p.getBlockX() + d[0], z = p.getBlockZ() + d[1];
			if (w.getChunkSource().getChunkNow(x >> 4, z >> 4) == null) continue;
			int h = w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
			if (h > w.getMinY()) dat.add(h); // cột rỗng (hư không) không phải mặt đất
		}
		// ngoài trời: trên đầu không còn khối nào; không hỏi ánh sáng trời vì có chiều không có
		if (w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.getBlockX(), p.getBlockZ()) > p.getBlockY() + 1 || !BanDoChung.duCao(p.getBlockY(), dat, cao)) {
			if (!daMo(k).has(o)) k.nhanh(p, "Chưa mở được bản đồ: leo lên đỉnh ngoài trời, cao hơn mặt đất quanh đó " + cao + " khối.", ChatFormatting.GRAY);
			return;
		}
		if (daMo(k).has(o)) {
			k.nhanh(p, "Vùng này đã có trên bản đồ chung, xem toạ độ ở trang " + k.ten() + ".", ChatFormatting.GRAY);
			return;
		}
		if (k.tranGio(p, "mo", 1, k.nguyen("tran_gio", 4)) == 0) {
			k.nhanh(p, "Giờ chơi này bạn đã mở đủ vùng rồi.", ChatFormatting.YELLOW);
			return;
		}
		int[] thay = quet(k, p, chieu);
		daMo(k).addProperty(o, p.getScoreboardName());
		k.ghi();
		w.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1, 1);
		String tin = p.getScoreboardName() + " vừa ngắm từ đỉnh cao ở " + Vung.ten(Vung.cua(w, p.blockPosition())) + ": bản đồ chung thêm " + thay[0] + " công trình và " + thay[1] + " tổ quái.";
		if (thay[0] + thay[1] == 0) Chu.chat(p, "Đã ngắm xong vùng này, quanh đây chưa thấy gì mới.", ChatFormatting.GOLD);
		else for (ServerPlayer q : w.getServer().getPlayerList().getPlayers()) Chu.chat(q, tin, ChatFormatting.GOLD);
		k.qua(p, "nl:tro_canh", k.nguyen("thuong", 5));
	}

	/** Ghi điểm mới trong các chunk đã nạp quanh người; trả {số công trình, số tổ quái}. */
	private static int[] quet(KhungCoChe k, ServerPlayer p, String chieu) {
		ServerLevel w = p.level();
		var so = w.registryAccess().lookupOrThrow(Registries.STRUCTURE);
		int bk = k.nguyen("ban_kinh_chunk", 10), toiDa = k.nguyen("toi_da", 200), tranCt = k.nguyen("moi_lan_cong_trinh", 10), tranTo = k.nguyen("moi_lan_to", 6);
		int[] thay = new int[2];
		JsonArray ds = GhiSo.mang(k, "diem");
		for (int[] lech : BanDoChung.thuTu(bk)) { // gần trước, để trần mỗi lần không ăn mất chỗ ngay quanh người
			var c = w.getChunkSource().getChunkNow((p.getBlockX() >> 4) + lech[0], (p.getBlockZ() >> 4) + lech[1]);
			if (c == null) continue;
			for (var e : c.getAllStarts().entrySet()) {
				Identifier id = so.getKey(e.getKey());
				if (id == null || e.getValue().getPieces().isEmpty()) continue;
				JsonObject ct = id.getNamespace().equals("thapdem") ? Kho2.mot("congtrinh", id.getPath()) : null;
				boolean to = ct != null && Json2.chu(ct, "kieu", "").equals("o_quai");
				String ten = ct != null ? Json2.chu(ct, "ten", id.getPath()) : BanDoChung.ten(id.getNamespace(), id.getPath());
				var tam = e.getValue().getBoundingBox().getCenter();
				if (!ten.isEmpty() && thay[to ? 1 : 0] < (to ? tranTo : tranCt) && BanDoChung.them(ds, chieu, to, ten, tam.getX(), tam.getZ(), toiDa)) thay[to ? 1 : 0]++;
			}
			for (var e : c.getBlockEntities().entrySet()) {
				boolean sinhQuai = e.getValue() instanceof SpawnerBlockEntity, thuThach = e.getValue() instanceof TrialSpawnerBlockEntity;
				if ((sinhQuai || thuThach) && thay[1] < tranTo && BanDoChung.them(ds, chieu, true, sinhQuai ? "Lồng sinh quái" : "Lồng thử thách", e.getKey().getX(), e.getKey().getZ(), toiDa)) thay[1]++;
			}
		}
		return thay;
	}

	private static void ve(KhungCoChe k, ServerPlayer p, Man man) {
		String chieu = p.level().dimension().identifier().toString();
		man.them(Khoi.dong("Leo lên đỉnh cao ngoài trời rồi bấm chuột phải bằng ống nhòm. Công trình và tổ quái quanh đó hiện cho cả nhóm, mỗi vùng mở một lần. Hoả Ngục không có trời nên không ngắm được."));
		man.them(Khoi.dong("Cả nhóm đã mở " + daMo(k).size() + " vùng. Dưới đây là những điểm gần bạn nhất ở chiều này, chữ đỏ là tổ quái."));
		GhiSo.mang(k, "diem").asList().stream().map(e -> e.getAsJsonObject()).filter(d -> d.get("chieu").getAsString().equals(chieu))
			.sorted(Comparator.comparingDouble(d -> Math.hypot(d.get("x").getAsInt() - p.getX(), d.get("z").getAsInt() - p.getZ()))).limit(24).forEach(d -> {
				double dx = d.get("x").getAsInt() - p.getX(), dz = d.get("z").getAsInt() - p.getZ();
				man.them(Khoi.muc(d.get("ten").getAsString() + ": " + d.get("x").getAsInt() + ", " + d.get("z").getAsInt() + " (cách " + Math.round(Math.hypot(dx, dz)) + " khối về hướng " + BanDoChung.huong(dx, dz) + ")")
					.mau(d.get("to").getAsBoolean() ? "red" : "white"));
			});
	}

	private static JsonObject daMo(KhungCoChe k) {
		if (!k.soTheGioi().has("o")) k.soTheGioi().add("o", new JsonObject());
		return k.soTheGioi().getAsJsonObject("o");
	}
}

/** Phần tính của bản đồ chung, không đụng game. */
final class BanDoChung {
	private static final String[] HUONG = {"Bắc", "Đông Bắc", "Đông", "Đông Nam", "Nam", "Tây Nam", "Tây", "Tây Bắc"};
	private static final String[][] TEN = {{"village", "Làng"}, {"pillager_outpost", "Tiền đồn cướp"}, {"mansion", "Dinh thự rừng"}, {"jungle_pyramid", "Đền trong rừng"}, {"desert_pyramid", "Kim tự tháp sa mạc"},
		{"igloo", "Lều tuyết"}, {"swamp_hut", "Lều phù thuỷ"}, {"monument", "Đền dưới biển"}, {"ocean_ruin", "Phế tích dưới biển"}, {"shipwreck", "Xác tàu"}, {"mineshaft", "Mỏ bỏ hoang"},
		{"stronghold", "Thành luỹ"}, {"fortress", "Pháo đài Nether"}, {"bastion", "Tàn tích Bastion"}, {"end_city", "Thành phố End"}, {"ancient_city", "Thành cổ"}, {"ruined_portal", "Cổng đổ nát"},
		{"trail_ruins", "Phế tích đường mòn"}, {"trial_chambers", "Phòng thử thách"}};

	/** Thêm một điểm, trùng chỗ và tên thì bỏ qua; quá toiDa thì bỏ điểm cũ nhất. */
	static boolean them(JsonArray ds, String chieu, boolean to, String ten, int x, int z, int toiDa) {
		JsonObject d = GhiSo.doi("chieu", chieu, "to", to, "ten", ten, "x", x, "z", z);
		if (ds.contains(d)) return false;
		while (ds.size() >= toiDa && !ds.isEmpty()) ds.remove(0);
		ds.add(d);
		return true;
	}

	/** Độ lệch chunk trong hình vuông bán kính bk, gần đứng trước. */
	static List<int[]> thuTu(int bk) {
		List<int[]> ra = new ArrayList<>();
		for (int a = -bk; a <= bk; a++) for (int b = -bk; b <= bk; b++) ra.add(new int[] {a, b});
		ra.sort(Comparator.comparingInt(c -> c[0] * c[0] + c[1] * c[1]));
		return ra;
	}

	/** Đủ cao khi hơn mặt đất giữa (trung vị) của các điểm đo ít nhất can khối; không đo được điểm nào thì chưa đủ. */
	static boolean duCao(int y, List<Integer> dat, int can) {
		return !dat.isEmpty() && y - dat.stream().sorted().toList().get((dat.size() - 1) / 2) >= can;
	}

	static String o(String chieu, int x, int z, int canh) { return chieu + "|" + Math.floorDiv(x, canh) + "|" + Math.floorDiv(z, canh); }

	/** Hướng la bàn của độ lệch (dx, dz); Bắc là chiều z giảm. */
	static String huong(double dx, double dz) { return HUONG[Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(dx, -dz)) / 45), 8)]; }

	/** Tên công trình sẵn của game; rỗng là không đưa lên bản đồ (kho báu chôn, hoá thạch). */
	static String ten(String khong, String ma) {
		if (!khong.equals("minecraft")) return "Công trình lạ";
		for (String[] m : TEN) if (ma.startsWith(m[0])) return m[1];
		return "";
	}
}
