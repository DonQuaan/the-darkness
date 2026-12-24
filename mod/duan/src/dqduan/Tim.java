package dqduan;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dqchung.CongTac;
import dqchung.SoDo;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/** Thanh Tìm: đứng trong mảnh một công trình cấp 1 trở lên thì tính, mỗi loại một lần suốt đời bảng. Chỉ đọc chunk đã nạp. */
final class Tim {
	/** Bán kính (chunk) ghi nhớ công trình quanh người chơi, bằng vùng "đã tới" của bản đồ. */
	private static final int QUANH = 8;

	record Ct(String ten, int cap) {}

	/** Một công trình bắt gặp: mã, chỗ (chiều|chunkX|chunkZ của gốc công trình). */
	record Gap(String id, String cho) {}

	/** Bảng src/congtrinh.json đóng trong jar mod quantri; rỗng = thiếu tệp, thanh Tìm tắt. */
	static final Map<String, Ct> BANG = new HashMap<>();
	static List<String> capTen = List.of();
	private static int soLoai;
	/** "người|mã" đã được nhắc là đủ phần. */
	private static final Set<String> DA_NHAC = new HashSet<>();

	private Tim() {}

	static void napBang() {
		BANG.clear();
		soLoai = 0;
		try {
			var tep = FabricLoader.getInstance().getModContainer("quantri").flatMap(m -> m.findPath("congtrinh.json"))
				.orElseThrow(() -> new IllegalStateException("khong co mod quantri hoac thieu congtrinh.json"));
			try (var r = new InputStreamReader(Files.newInputStream(tep), StandardCharsets.UTF_8)) {
				JsonObject o = JsonParser.parseReader(r).getAsJsonObject();
				capTen = o.getAsJsonArray("capTen").asList().stream().map(e -> e.getAsString()).toList();
				for (var e : o.getAsJsonObject("ct").entrySet()) {
					JsonObject c = e.getValue().getAsJsonObject();
					BANG.put(e.getKey(), new Ct(c.get("ten").getAsString(), c.get("cap").getAsInt()));
				}
			}
			soLoai = (int) BANG.values().stream().filter(c -> c.cap() >= 1).count();
			DqDuan.LOG.info("[Tim] {} cong trinh, {} loai tu cap 1", BANG.size(), soLoai);
		} catch (Exception e) {
			BANG.clear();
			DqDuan.LOG.error("[Tim] khong doc duoc congtrinh.json, TAT thanh Tim: {}", e.toString());
		}
	}

	static void tick(MinecraftServer s) {
		if (s.getTickCount() % 100 != 0 || !CongTac.bat("g2") || BANG.isEmpty()) return;
		for (ServerPlayer p : s.getPlayerList().getPlayers()) {
			if (p.isSpectator() || p.isCreative() || !p.isAlive()) continue; // người trông server bay ngắm không được tiêu mất loại
			ServerLevel w = p.level();
			ghiThay(w, p.blockPosition());
			for (Gap g : tai(w, p.blockPosition())) gap(p, g.id(), g.cho());
		}
	}

	/** Công trình có mảnh chứa điểm này. */
	static List<Gap> tai(ServerLevel w, BlockPos pos) {
		LevelChunk day = w.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
		if (day == null) return List.of();
		Registry<Structure> dk = w.registryAccess().lookupOrThrow(Registries.STRUCTURE);
		var sm = w.structureManager();
		List<Gap> ra = new ArrayList<>();
		for (var e : day.getAllReferences().entrySet()) {
			for (long goc : e.getValue()) {
				ChunkPos c = ChunkPos.unpack(goc);
				LevelChunk k = w.getChunkSource().getChunkNow(c.x(), c.z()); // không bắt game nạp thêm chunk
				if (k == null) continue;
				StructureStart st = sm.getStartForStructure(e.getKey(), k);
				Identifier id = dk.getKey(e.getKey());
				if (st != null && id != null && !st.getPieces().isEmpty() && sm.structureHasPieceAt(pos, st)) ra.add(new Gap(id.toString(), So.chieu(w) + "|" + c.x() + "|" + c.z()));
			}
		}
		return ra;
	}

	/** Nhớ công trình quanh người chơi (đã sinh thật) để thẻ Cùng nhau chỉ đường. */
	private static void ghiThay(ServerLevel w, BlockPos pos) {
		Registry<Structure> dk = w.registryAccess().lookupOrThrow(Registries.STRUCTURE);
		int cx = pos.getX() >> 4, cz = pos.getZ() >> 4;
		for (int x = cx - QUANH; x <= cx + QUANH; x++) {
			for (int z = cz - QUANH; z <= cz + QUANH; z++) {
				LevelChunk k = w.getChunkSource().getChunkNow(x, z);
				if (k == null) continue;
				for (var e : k.getAllStarts().entrySet()) {
					Identifier id = dk.getKey(e.getKey());
					if (id == null || e.getValue().getPieces().isEmpty()) continue;
					var h = e.getValue().getBoundingBox().getCenter();
					thay(id.toString(), So.chieu(w), h.getX(), h.getY(), h.getZ());
				}
			}
		}
	}

	static void thay(String id, String chieu, int x, int y, int z) {
		Ct ct = BANG.get(id);
		if (ct == null || ct.cap() < 1 || So.d.timSuotDoi.contains(id) || So.d.thay.containsKey(id)) return;
		So.Thay t = new So.Thay();
		t.c = chieu;
		t.x = x;
		t.y = y;
		t.z = z;
		So.d.thay.put(id, t);
		So.doi = true;
	}

	/** Người này đang đứng trong công trình id. */
	static void gap(ServerPlayer p, String id, String cho) {
		Ct ct = BANG.get(id);
		if (!CongTac.bat("g2") || ct == null || ct.cap() < 1) return;
		boolean can = So.d.timSuotDoi.size() >= soLoai; // hết loại mới: từ đó tính theo chỗ khác nhau
		if (can ? So.d.timCho.contains(cho) : So.d.timSuotDoi.contains(id)) return;
		if (So.d.tim.size() >= So.mucTim()) return; // thanh đã đầy: để dành cho chương sau
		String u = p.getUUID().toString();
		if (So.coTran() && So.d.timNguoi.getOrDefault(u, 0) >= (So.mucTim() + 1) / 2) {
			if (DA_NHAC.add(u + "|" + id)) DqDuan.bao(p, "Bạn đã tìm đủ phần mình. Rủ một bạn tới " + ct.ten() + " để bạn ấy tính nhé.", ChatFormatting.YELLOW);
			return;
		}
		So.d.tim.add(can ? "cho|" + cho : id);
		So.d.timNguoi.merge(u, 1, Integer::sum);
		So.d.timSuotDoi.add(id);
		So.d.timCho.add(cho);
		So.d.thay.remove(id);
		So.d.ten.put(u, p.getGameProfile().name());
		So.doi = true;
		SoDo.ghi("tim", p.getUUID(), Map.of("ct", id));
		So.ghiNhatKy(p.getGameProfile().name() + " tìm ra " + ct.ten() + ".");
		DqDuan.noi(p.getGameProfile().name() + " tìm ra " + ct.ten() + "! Thanh Tìm: " + So.d.tim.size() + "/" + So.mucTim() + ".", ChatFormatting.GREEN);
		So.kiemDay();
		Bang.doiChu();
	}

	/** Công trình đã thấy, chưa ai vào, gần nhất trong chiều người này đang đứng; null nếu không có. */
	static Map.Entry<String, So.Thay> ganNhat(ServerPlayer p) {
		String chieu = So.chieu(p.level());
		return So.d.thay.entrySet().stream()
			.filter(e -> e.getValue().c.equals(chieu) && !So.d.timSuotDoi.contains(e.getKey()) && BANG.containsKey(e.getKey()))
			.min(java.util.Comparator.comparingDouble(e -> Math.hypot(e.getValue().x - p.getX(), e.getValue().z - p.getZ())))
			.orElse(null);
	}

	/** Hướng đi bằng chữ: Bắc là -z, Đông là +x. */
	static String huong(double dx, double dz) {
		String[] ten = {"Bắc", "Đông Bắc", "Đông", "Đông Nam", "Nam", "Tây Nam", "Tây", "Tây Bắc"};
		double goc = Math.toDegrees(Math.atan2(dx, -dz));
		return ten[Math.floorMod((int) Math.round(goc / 45), 8)];
	}
}
