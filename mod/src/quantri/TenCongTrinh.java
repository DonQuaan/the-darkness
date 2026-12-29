package quantri;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dqchung.CongTac;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/** Bước vào công trình thì hiện tên tiếng Việt, độ khó và giáp nên có (bảng /congtrinh.json). Công tắc "tencongtrinh". */
public final class TenCongTrinh {
	static final int NHIP = 40;
	static final long CACH_LAI = 5 * 60 * 20;
	static final int TRAN_NHO = 512;
	/** Màn 1080p để cỡ giao diện tự động rộng 480 điểm: chữ tiêu đề phóng 4 lần, phụ đề 2 lần. */
	private static final int DAI_TEN = 20, DAI_DONG = 80;
	/** Vừa đánh hoặc vừa bị đánh thì đợi: dòng trên thanh đồ là chỗ boss báo chiêu. */
	private static final int DANG_DANH = 100;
	private static final int TRAN_NGUOI = 64;
	private static final int[] MAU = {0x9e9e9e, 0x43a047, 0xc0ca33, 0xffb300, 0xf4511e, 0xd500f9};
	private static final JsonObject BANG = docBang();
	static final Map<UUID, Nho> NHO = new ConcurrentHashMap<>();
	private static boolean daBaoLoi;

	/** Công trình đang đứng trong: goc = chunk gốc của StructureStart. */
	record Ct(String id, long goc, int cap) {}

	/** tieuDe null = chỉ hiện dòng trên thanh đồ. */
	record Chu(String tieuDe, String phuDe, String thanhDo, boolean tieng) {}

	static final class Nho {
		String dang;
		/** Công trình -> tick hiện gần nhất; đầy thì quên cái lâu không gặp nhất. */
		final LinkedHashMap<String, Long> hien = new LinkedHashMap<>(16, 0.75f, true) {
			@Override
			protected boolean removeEldestEntry(Map.Entry<String, Long> e) {
				return size() > TRAN_NHO;
			}
		};
	}

	enum Kieu { IM, LAN_DAU, THANH_DO }

	private TenCongTrinh() {}

	static void dangKy() {
		ServerTickEvents.END_SERVER_TICK.register(TenCongTrinh::tick);
		TuKiemTenCongTrinh.dangKy();
		TuKiemNapThem.dangKy();
	}

	private static void tick(MinecraftServer s) {
		List<ServerPlayer> ds = s.getPlayerList().getPlayers();
		if (ds.isEmpty()) return;
		try {
			if (!CongTac.bat("tencongtrinh")) return;
			int t = s.getTickCount();
			for (ServerPlayer p : ds) if (Math.floorMod(t + p.getId(), NHIP) == 0) xet(p, t);
		} catch (Exception e) {
			if (!daBaoLoi) Bridge.LOG.error("[TenCT] loi khi xet cong trinh, chi bao mot lan", e);
			daBaoLoi = true;
		}
	}

	static void xet(ServerPlayer p, long tick) {
		if (p.isSpectator() || !p.isAlive() || dangDanh(p)) return;
		if (NHO.size() > TRAN_NGUOI) NHO.clear();
		Ct ct = chon(tai((ServerLevel) p.level(), p.blockPosition()));
		Nho nho = NHO.computeIfAbsent(p.getUUID(), u -> new Nho());
		Kieu k = kieu(nho, ct, tick);
		if (k == Kieu.IM) return;
		JsonObject toiThieu = BANG.getAsJsonArray("toiThieu").get(ct.cap).getAsJsonObject();
		Chu c = soan(k, ct.cap, BanDo.ten(ct.id), BanDo.coBoss(ct.id), BANG.getAsJsonArray("capTen").get(ct.cap).getAsString(), toiThieu.get("giap").getAsString());
		gui(p, c, MAU[ct.cap]);
	}

	private static boolean dangDanh(ServerPlayer p) {
		return p.getLastHurtMob() != null && p.tickCount - p.getLastHurtMobTimestamp() < DANG_DANH
			|| p.getLastHurtByMob() != null && p.tickCount - p.getLastHurtByMobTimestamp() < DANG_DANH;
	}

	/** Mọi công trình trong bảng có mảnh chứa vị trí này. Chỉ đọc chunk đã nạp: chunk gốc chưa nạp thì bỏ qua công trình đó. */
	static List<Ct> tai(ServerLevel w, BlockPos o) {
		List<Ct> ra = new ArrayList<>();
		if (w.getChunkSource().getChunkNow(SectionPos.blockToSectionCoord(o.getX()), SectionPos.blockToSectionCoord(o.getZ())) == null) return ra;
		StructureManager sm = w.structureManager();
		Map<Structure, LongSet> co = sm.getAllStructuresAt(o);
		if (co.isEmpty()) return ra;
		var so = w.registryAccess().lookupOrThrow(Registries.STRUCTURE);
		for (var e : co.entrySet()) {
			var id = so.getKey(e.getKey());
			int cap = id == null ? -1 : cap(id.toString());
			if (cap < 0) continue;
			for (long goc : e.getValue()) {
				// không dùng getStructureWithPieceAt: nó tự nạp chunk gốc
				var chunk = w.getChunkSource().getChunkNow(ChunkPos.getX(goc), ChunkPos.getZ(goc));
				if (chunk == null) continue;
				StructureStart start = chunk.getStartForStructure(e.getKey());
				if (start != null && sm.structureHasPieceAt(o, start)) ra.add(new Ct(id.toString(), goc, cap));
			}
		}
		return ra;
	}

	// ---------- Quyết định (hàm thuần) ----------
	/** Cấp trong bảng, -1 nếu không có. */
	static int cap(String id) {
		var c = BANG.getAsJsonObject("ct").getAsJsonObject(id);
		if (c == null || !c.has("cap")) return -1;
		int cap = c.get("cap").getAsInt();
		return cap >= 0 && cap < MAU.length ? cap : -1;
	}

	/** Chồng nhau thì lấy cấp cao nhất. */
	static Ct chon(List<Ct> ds) {
		Ct ra = null;
		for (Ct c : ds) if (ra == null || c.cap > ra.cap) ra = c;
		return ra;
	}

	/** Chỉ hiện lúc mới bước vào: lần đầu thì tiêu đề (cấp 0 chỉ thanh đồ), gặp lại phải rời đi đủ 5 phút. */
	static Kieu kieu(Nho nho, Ct ct, long tick) {
		String khoa = ct == null ? null : ct.id + "@" + ct.goc;
		boolean moiVao = khoa != null && !khoa.equals(nho.dang);
		nho.dang = khoa;
		if (khoa == null) return Kieu.IM;
		Long truoc = nho.hien.put(khoa, tick); // đứng trong thì mốc chạy theo, nên 5 phút tính từ lúc rời
		if (!moiVao || truoc != null && tick - truoc < CACH_LAI) return Kieu.IM;
		return truoc == null && ct.cap > 0 ? Kieu.LAN_DAU : Kieu.THANH_DO;
	}

	static Chu soan(Kieu k, int cap, String ten, boolean boss, String capTen, String giap) {
		String kho = capTen + (boss ? " · có boss" : "");
		String gon = giap.split(",")[0];
		if (!gon.startsWith("Không")) gon = "nên có " + gon.substring(0, 1).toLowerCase() + gon.substring(1);
		if (k == Kieu.THANH_DO) {
			String dong = ten + " · " + kho + " · " + gon;
			return new Chu(null, null, dong.length() <= DAI_DONG ? dong : ten + " · " + kho, false);
		}
		if (ten.length() <= DAI_TEN) return new Chu(ten, kho, gon.substring(0, 1).toUpperCase() + gon.substring(1), true);
		return new Chu(" ", ten, kho + " · " + gon, true);
	}

	// ---------- Gửi ----------
	private static void gui(ServerPlayer p, Chu c, int mau) {
		if (c.tieuDe != null) {
			p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 70, 20));
			p.connection.send(new ClientboundSetSubtitleTextPacket(to(c.phuDe, mau)));
			p.connection.send(new ClientboundSetTitleTextPacket(to(c.tieuDe, mau)));
		}
		p.sendOverlayMessage(to(c.thanhDo, mau));
		if (c.tieng) p.connection.send(new ClientboundSoundPacket(SoundEvents.NOTE_BLOCK_CHIME, SoundSource.PLAYERS, p.getX(), p.getY(), p.getZ(), 0.5f, 1f, p.getRandom().nextLong()));
	}

	private static Component to(String s, int mau) {
		return Component.literal(s).withStyle(x -> x.withColor(mau));
	}

	private static JsonObject docBang() {
		try (var in = TenCongTrinh.class.getResourceAsStream("/congtrinh.json")) {
			return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
		} catch (Exception e) {
			Bridge.LOG.error("[TenCT] khong doc duoc congtrinh.json, khong hien ten cong trinh: {}", e.toString());
			JsonObject o = new JsonObject();
			o.add("ct", new JsonObject());
			o.add("capTen", new JsonArray());
			o.add("toiThieu", new JsonArray());
			return o;
		}
	}
}
