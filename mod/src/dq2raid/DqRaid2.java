package dq2raid;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dq2nen.BaiThu2;
import dq2nen.Bat;
import dq2nen.Chu;
import dq2nen.Goi2;
import dq2nen.Khoi2;
import dq2nen.Kho2;
import dq2nen.Lenh2;
import dq2nen.LopDon;
import dq2nen.Nhip2;
import dq2nen.Noi;
import dq2nen.SoTG;
import dq2nen.loi.Json2;
import dq2nen.loi.LuatDon;
import dq2raid.MoRaid.DeBai;
import dq2raid.MoRaid.Dot;
import dq2raid.MoRaid.KetQua;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.SuatTai;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.random.RandomGenerator;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Raid mới: mở một trận một lúc, nối sự kiện game vào trận, giữ sổ để máy tắt giữa chừng vẫn dọn được, và mặc định khi các gói raid khác chưa cắm vào. */
public final class DqRaid2 implements Goi2 {
	private static final String SO = "raid2";
	private static final ResourceKey<net.minecraft.world.level.Level> CHIEU_SAN = ResourceKey.create(Registries.DIMENSION, Identifier.fromNamespaceAndPath("thapdem", "san"));
	/** Người nằm chờ hồi sinh lúc trận xong: đứng dậy thì mới đưa về được. */
	private static final Set<UUID> CHO_VE = new HashSet<>();
	private static @Nullable TranRaid tran;
	private static int loiLien;
	/** Con vừa chết -> người hạ nó. Là bảng vì hạ con này có thể làm con khác chết ngay trong lúc báo (chiêu nổ, nết nổ khi chết). */
	private static final Map<UUID, ServerPlayer> VUA_HA = new HashMap<>();
	/** Chạy trước lượt ghi sổ lúc tắt máy của SoTG, để sổ đã gạch trận kịp xuống đĩa: mở lại không phát don lần nữa. */
	private static final Identifier TRUOC_SO = Identifier.fromNamespaceAndPath("dq2", "raid_dong");

	@Override
	public void dangKy() {
		MoRaid.mo = DqRaid2::mo;
		MoRaid.cua = u -> tran != null && tran.doi().contains(u) ? tran : null;
		Nhip2.moi(TranRaid.BUOC, s -> nhip());
		// Nhip2 đăng ký AFTER_DEATH trước lớp này nên người hạ đã ghi xong khi tới lượt hàm bên dưới; con chết không vì ai cũng được tính vào đợt
		Nhip2.HA_QUAI.add((p, e, nguon) -> {
			if (tran != null) VUA_HA.put(e.getUUID(), p);
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((e, nguon) -> {
			ServerPlayer p = VUA_HA.remove(e.getUUID());
			if (tran != null && !(e instanceof ServerPlayer)) tran.quaiChet(e, p);
		});
		ServerLivingEntityEvents.MOB_CONVERSION.register((cu, moi, kieu) -> {
			if (tran != null) tran.doiXac(cu, moi);
		});
		ServerEntityEvents.ENTITY_LOAD.register((e, w) -> {
			if (e instanceof Mob m && (tran != null && tran.w() == w && !tran.dangTha() || w.dimension() == CHIEU_SAN)) Nhip2.sau(1, () -> xetCon(m));
		});
		Nhip2.BI_DANH.add((p, e, nguon, st) -> {
			if (tran != null) tran.ghiChiu(p, st);
		});
		// Không lấy ở Nhip2.DANH_TRUNG: danh sách ấy bỏ đòn của chiêu và bỏ luôn nhát kết liễu, ai hạ một nhát một con sẽ không có công nào
		LopDon.nghe((d, st) -> {
			if (tran != null) tran.ghiGay(d.nguoi(), d.doi(), Math.min(st, d.doi().getHealth()));
		});
		LopDon.them("raid2.he", LuatDon.KHE, d -> tran == null || d.nguoiDanh() ? 1 : tran.heDau(d.doi()));
		Nhip2.CHET.add(p -> {
			if (MoRaid.vaoRa == null && oSan(p)) CHO_VE.add(p.getUUID()); // chưa có gói dựng dậy ở bệ: chết là rời trận, hồi sinh xong về chỗ cũ
			if (tran != null) tran.nguoiChet(p);
		});
		Nhip2.HOI_SINH.add(p -> {
			if (CHO_VE.remove(p.getUUID())) Nhip2.sau(1, () -> duaVe(p));
		});
		Nhip2.RA.add(p -> CHO_VE.remove(p.getUUID()));
		Nhip2.VAO.add(p -> Nhip2.sau(20, () -> {
			if (MoRaid.vaoRa == null && oSan(p) && (!p.isAlive() || MoRaid.cua.apply(p.getUUID()) == null)) duaVe(p);
		}));
		ServerLifecycleEvents.SERVER_STARTED.register(DqRaid2::donTranCu);
		ServerLifecycleEvents.SERVER_STOPPING.addPhaseOrdering(TRUOC_SO, Event.DEFAULT_PHASE);
		ServerLifecycleEvents.SERVER_STOPPING.register(TRUOC_SO, s -> {
			if (tran != null) tran.tatMay();
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
			tran = null;
			loiLien = 0;
			VUA_HA.clear();
			CHO_VE.clear();
		});
		Lenh2.dang("raid", DqRaid2::lenh);
		BaiThu2.dang("raid-khung", DqRaid2::baiThu);
	}

	// ---------- Mở trận ----------
	static boolean mo(@Nullable ServerPlayer p, int tangXin) {
		MinecraftServer s = p != null ? p.level().getServer() : Nhip2.server();
		if (s == null) return false;
		if (!Bat.co("raid2")) return tuChoi(p, "Raid mới đang tắt.");
		if (tran != null) return tuChoi(p, "Đang có một trận raid rồi, đợi trận ấy xong nhé.");
		if (dqraid.RaidApi.dangBao() || dqraid.RaidApi.dangDanh()) return tuChoi(p, "Căn cứ đang có raid, giữ nhà xong rồi hẵng đi.");
		if (!Bat.co("nd.quai") || !Bat.co("nd.boss")) return tuChoi(p, "Quái và trùm mới đang tắt nên chưa mở raid được.");
		if (s.overworld().getDifficulty() == Difficulty.PEACEFUL) return tuChoi(p, "Thế giới đang Yên bình nên quái không ra được, đổi độ khó rồi gọi lại.");
		if (p != null && Guc.dangGuc(p)) return tuChoi(p, Guc.CHUA_DUNG);
		List<ServerPlayer> gan = MoRaid.vaoRa == null ? quanh(p) : List.of();
		if (MoRaid.vaoRa == null && gan.isEmpty()) return tuChoi(p, "Cần ít nhất một người đứng cạnh người gọi.");
		int tang = Bat.co("raid2.sau") ? Math.clamp(tangXin, 1, 9999) : 1;
		DeBai de = deBai(Math.max(1, MoRaid.vaoRa == null ? gan.size() : s.getPlayerCount()), tang);
		if (MoRaid.soan == null && trum.isEmpty()) return tuChoi(p, "Chưa có trùm nào được bật nên chưa mở raid được.");
		Noi.San san = null;
		try {
			san = Noi.san.muon(p != null ? p.level() : s.overworld(), de.sanMa());
		} catch (RuntimeException e) {
			Khoi2.LOG.error("[Raid2] muon san bi loi", e);
		}
		if (san == null) return tuChoi(p, "Chưa có sân trống cho raid. Thử lại sau ít phút.");
		TranRaid t = new TranRaid(s, UUID.randomUUID(), san, de, tang, p == null ? null : p.getUUID());
		tran = t;
		loiLien = 0;
		t.suat = SuatTai.xin(SuatTai.Loai.RAID, "raid2", () -> tran == t);
		if (t.suat == null) {
			t.dung(KetQua.RUT, "Máy chủ đang bận, thử gọi lại sau ít phút.");
			return false;
		}
		ghiSo(t);
		Khoi2.LOG.info("[Raid2] mo tran {} tang {} san {} he {} chien dich '{}' {} dot", t.id(), tang, san.ma(), de.he(), de.chienDich(), de.soDot());
		try {
			if (MoRaid.vaoRa != null) MoRaid.vaoRa.moi(p, tang, ds -> nhanLoi(t, ds));
			else nhanLoi(t, gan);
		} catch (RuntimeException e) {
			Khoi2.LOG.error("[Raid2] moi nguoi bi loi", e);
			t.dung(KetQua.RUT, "Không gửi được lời mời, trận này bỏ.");
		}
		if (tran == t && p != null) Chu.chat(p, "Đang dựng sân, đợi một chút.", ChatFormatting.YELLOW);
		return tran == t;
	}

	/**
	 * Chiêu của gói khác vừa dựng một người gục dậy thì gọi ngay hàm này: điểm trợ của trận về đúng người ra chiêu dù đứng xa,
	 * không ai báo thì trận đành cộng cho người đứng gần nhất. Ngoài sân của trận raid thì không làm gì.
	 */
	public static void doDay(ServerPlayer nguoiDo, ServerPlayer nguoiDay) {
		MoRaid.Tran t = MoRaid.cua.apply(nguoiDo.getUUID());
		if (t != null) MayTrang.congDo(t, nguoiDo.getUUID(), nguoiDay.getUUID());
	}

	private static void nhanLoi(TranRaid t, List<ServerPlayer> ds) {
		if (tran != t || t.diVao != null) {
			if (tran != t) for (ServerPlayer p : ds) if (!p.hasDisconnected()) Chu.chat(p, "Trận ấy đã bỏ rồi, đợi lượt sau nhé.", ChatFormatting.YELLOW);
			return;
		}
		if (ds.isEmpty()) t.dung(KetQua.RUT, "Chưa ai nhận lời, trận này bỏ.");
		else t.diVao = ds.stream().map(ServerPlayer::getUUID).distinct().toList();
	}

	private static boolean tuChoi(@Nullable ServerPlayer p, String chu) {
		if (p != null) Chu.chat(p, chu, ChatFormatting.YELLOW);
		else Khoi2.LOG.info("[Raid2] khong mo duoc: {}", chu);
		return false;
	}

	private static List<ServerPlayer> quanh(@Nullable ServerPlayer p) {
		if (p == null) return List.of();
		return p.level().players().stream().filter(q -> q.isAlive() && !q.isSpectator() && !Guc.dangGuc(q) && q.distanceTo(p) <= 16).toList();
	}

	private static void nhip() {
		TranRaid t = tran;
		if (t == null) return;
		try {
			t.nhip();
			loiLien = 0;
		} catch (RuntimeException e) {
			Khoi2.LOG.error("[Raid2] loi trong nhip tran", e);
			loiLien++;
			try { // lỗi liền năm nhịp thì cho rút, cả đội vẫn được chia phần; lỗi tiếp năm nhịp nữa thì bỏ hẳn, không giữ người trong sân
				if (loiLien == 5) t.dung(KetQua.RUT, "Trận gặp trục trặc nên dừng ở đây, cả đội giữ phần.");
				else if (loiLien >= 10) t.xong();
			} catch (RuntimeException x) {
				Khoi2.LOG.error("[Raid2] bo tran cung loi", x);
				if (loiLien >= 10) tran = null;
			}
		}
	}

	static void bo(TranRaid t) {
		if (tran != t) return;
		tran = null;
		VUA_HA.clear();
		SoTG.so(SO).remove("dang");
		SoTG.ghi(SO);
	}

	/** Con vừa vào thế giới: của trận thì nhận, sót lại trong chiều sân từ lần tắt máy trước thì xoá. */
	private static void xetCon(Mob m) {
		if (m.isRemoved() || !m.entityTags().contains(TranRaid.THE)) return;
		if (tran != null && tran.nhanLa(m)) return;
		if (m.level().dimension() == CHIEU_SAN) m.discard();
	}

	// ---------- Sổ: máy tắt giữa chừng ----------
	static void ghiSo(TranRaid t) {
		JsonObject o = new JsonObject();
		o.addProperty("id", t.id().toString());
		o.addProperty("tang", t.tang());
		o.addProperty("dot", t.may.dot());
		o.addProperty("so_dot", t.soDot());
		o.addProperty("he", t.he());
		o.addProperty("chien_dich", t.chienDich());
		o.addProperty("san", t.san().ma());
		JsonArray doi = new JsonArray();
		t.doi().forEach(u -> doi.add(u.toString()));
		o.add("doi", doi);
		SoTG.so(SO).add("dang", o);
		SoTG.ghi(SO);
	}

	/** Trận còn ghi trong sổ là trận bị cắt ngang: huỷ, báo mọi gói dọn phần của mình. Người thì tự về chỗ cũ khi vào lại. */
	private static void donTranCu(MinecraftServer s) {
		if (!(SoTG.so(SO).get("dang") instanceof JsonObject o)) return;
		SoTG.so(SO).remove("dang");
		SoTG.ghi(SO);
		try {
			DeBai de = new DeBai(Json2.chu(o, "chien_dich", ""), Json2.chu(o, "he", "tro"), Json2.nguyen(o, "so_dot", 1), Json2.chu(o, "san", ""));
			ServerLevel w = s.getLevel(CHIEU_SAN);
			TranRaid cu = new TranRaid(s, UUID.fromString(Json2.chu(o, "id", "")), new SanCu(w != null ? w : s.overworld(), de.sanMa()), de, Json2.nguyen(o, "tang", 1), null);
			for (String u : Json2.dsChu(o, "doi")) cu.doi().add(UUID.fromString(u));
			Khoi2.LOG.info("[Raid2] huy tran {} bi cat ngang o dot {}", cu.id(), Json2.nguyen(o, "dot", 0));
			cu.don();
		} catch (RuntimeException e) {
			Khoi2.LOG.error("[Raid2] so tran cu hong, bo qua: {}", o, e);
		}
	}

	/** Sân của trận đã mất theo lần tắt máy: chỉ còn tên. */
	private record SanCu(ServerLevel w, String ma) implements Noi.San {
		@Override public Vec3 tam() { return Vec3.ZERO; }

		@Override public boolean xong() { return false; }

		@Override public List<Vec3> cua() { return List.of(); }

		@Override public List<Vec3> be() { return List.of(); }

		@Override public void tra() { }
	}

	// ---------- Đưa vào, đưa về ----------
	static void dua(ServerPlayer p, TranRaid t) {
		try {
			if (MoRaid.vaoRa != null) MoRaid.vaoRa.vao(p, t);
			else vao(p, t);
		} catch (RuntimeException e) {
			Khoi2.LOG.error("[Raid2] dua {} vao san bi loi", p.getGameProfile().name(), e);
		}
	}

	static void duaVe(ServerPlayer p) {
		if (p.hasDisconnected()) return;
		if (!p.isAlive()) {
			CHO_VE.add(p.getUUID());
			return;
		}
		try {
			if (MoRaid.vaoRa != null) MoRaid.vaoRa.ve(p);
			else veCho(p);
		} catch (RuntimeException e) {
			Khoi2.LOG.error("[Raid2] dua {} ve bi loi", p.getGameProfile().name(), e);
		}
	}

	/** Chỗ cũ nằm trong hồ sơ người chơi nên được lưu cùng lúc với vị trí của họ: tắt máy ở đâu cũng không lệch nhau. */
	private static void vao(ServerPlayer p, TranRaid t) {
		if (Guc.dangGuc(p)) {
			Chu.chat(p, Guc.CHUA_DUNG, ChatFormatting.YELLOW);
			return;
		}
		if (!oSan(p) && p.level() != t.w()) {
			HoSo.ghiThuc(p, "raid2.khung.x", p.getX());
			HoSo.ghiThuc(p, "raid2.khung.y", p.getY());
			HoSo.ghiThuc(p, "raid2.khung.z", p.getZ());
			HoSo.ghiThuc(p, "raid2.khung.huong", p.getYRot());
			HoSo.ghiChu(p, "raid2.khung.chieu", p.level().dimension().identifier().toString());
		}
		List<Vec3> be = t.san().be();
		Vec3 cho = be.isEmpty() ? t.san().tam() : be.get(Math.floorMod(t.doi().size() - 1, be.size()));
		Vec3 nhin = t.san().tam().subtract(cho);
		dich(p, t.w(), cho, (float) Math.toDegrees(Math.atan2(-nhin.x, nhin.z)));
	}

	/** Không có dấu chỗ cũ thì không làm gì. Dấu chỉ xoá khi người đã đứng ở đó. */
	private static void veCho(ServerPlayer p) {
		Identifier ma = Identifier.tryParse(HoSo.docChu(p, "raid2.khung.chieu"));
		if (ma == null || ma.getPath().isEmpty() || !p.isAlive()) return;
		MinecraftServer s = p.level().getServer();
		ServerLevel w = s.getLevel(ResourceKey.create(Registries.DIMENSION, ma));
		Vec3 cu = new Vec3(HoSo.docThuc(p, "raid2.khung.x"), HoSo.docThuc(p, "raid2.khung.y"), HoSo.docThuc(p, "raid2.khung.z"));
		if (Guc.dangGuc(p)) Guc.ep(p, false); // trận xong thì dựng dậy rồi mới đưa đi, không để ai nằm lại trong sân sắp dọn
		if (w == null) { // chiều cũ không còn: về giường hoặc điểm sinh chung
			if (p.teleport(p.findRespawnPositionAndUseSpawnBlock(false, TeleportTransition.DO_NOTHING)) != null) HoSo.ghiChu(p, "raid2.khung.chieu", "");
			return;
		}
		ChunkPos o = new ChunkPos((int) Math.floor(cu.x) >> 4, (int) Math.floor(cu.z) >> 4);
		w.getChunkSource().addTicketAndLoadWithRadius(TicketType.PLAYER_SPAWN, o, 1).thenRunAsync(() -> {
			if (p.hasDisconnected() || p.isRemoved() || !p.isAlive() || HoSo.docChu(p, "raid2.khung.chieu").isEmpty()) return;
			Vec3 cho = cu; // chỗ cũ vừa bị xây đè thì nhích lên tới khi lọt người
			for (int i = 0; i < 24 && !w.noCollision(p, p.getDimensions(net.minecraft.world.entity.Pose.STANDING).makeBoundingBox(cho).deflate(1e-7)); i++) cho = cu.add(0, i + 1, 0);
			if (dich(p, w, cho, (float) HoSo.docThuc(p, "raid2.khung.huong"))) HoSo.ghiChu(p, "raid2.khung.chieu", "");
		}, s);
	}

	private static boolean oSan(ServerPlayer p) {
		return p.level().dimension() == CHIEU_SAN;
	}

	private static boolean dich(ServerPlayer p, ServerLevel w, Vec3 cho, float huong) {
		if (p.isSleeping()) p.stopSleeping();
		p.stopRiding();
		boolean toi = p.teleportTo(w, cho.x, cho.y, cho.z, Set.of(), huong, 0, true);
		p.setDeltaMovement(Vec3.ZERO);
		p.resetFallDistance();
		return toi;
	}

	// ---------- Đề bài khi chưa ai soạn ----------
	/** Thân đi bộ đánh được trong sân cạn; loài bơi, bay cao, đứng yên một chỗ thì để gói soạn đợt lo. */
	private static final Set<String> THAN_CAN = Set.of("zombie", "zombie_villager", "husk", "drowned", "skeleton", "stray", "bogged", "wither_skeleton", "vindicator",
		"pillager", "witch", "spider", "cave_spider", "silverfish", "creeper", "blaze");
	private static String vung = "";
	private static String trum = "";

	private static DeBai deBai(int soNguoi, int tang) {
		if (MoRaid.soan != null) try {
			DeBai d = MoRaid.soan.deBai(soNguoi, tang);
			if (d != null) return new DeBai(chu(d.chienDich()), chu(d.he()), Math.clamp(d.soDot(), 1, 12), chu(d.sanMa()));
		} catch (RuntimeException e) {
			Khoi2.LOG.error("[Raid2] soan de bai bi loi, dung de don gian", e);
		}
		datDeThuong(dqboss.RaidApi.maDuLieu(), new java.util.Random());
		JsonObject b = Kho2.mot("boss", trum);
		return new DeBai("", b == null ? "tro" : Json2.chu(b, "he", "tro"), 5, "");
	}

	static Dot soanDot(TranRaid t, int dot) {
		if (MoRaid.soan != null) try {
			Dot d = MoRaid.soan.dot(t, dot);
			if (d != null && d.quai() != null) return d;
		} catch (RuntimeException e) {
			Khoi2.LOG.error("[Raid2] soan dot {} bi loi, dung dot don gian", dot, e);
		}
		return dotThuong(dot, t.soDot(), t.soNguoi(), t.tang(), new java.util.Random());
	}

	/** Bốc vùng khác trận trước, rồi một trùm hạng B của vùng ấy. */
	static String datDeThuong(Collection<String> dang, RandomGenerator r) {
		List<String> ds = Kho2.tatCa("quai").values().stream().filter(DqRaid2::hopSan).map(o -> Json2.chu(o, "vung", "")).distinct().filter(v -> !v.equals(vung)).toList();
		if (!ds.isEmpty()) vung = ds.get(r.nextInt(ds.size()));
		trum = bocTrum(dang, vung, "", r);
		return vung;
	}

	static Dot dotThuong(int dot, int soDot, int nguoi, int tang, RandomGenerator r) {
		if (vung.isEmpty()) datDeThuong(dqboss.RaidApi.maDuLieu(), r);
		int so = MayTrang.soQuai(nguoi, dot, tang);
		return new Dot(bocQuai(vung, dot >= soDot ? 12 : so, r), dot >= soDot ? trum : "");
	}

	/** Bốn loài mỗi đợt, đủ ít để người chơi nhận mặt. Loài đã làm xong được chọn trước loài còn nháp. */
	static List<String> bocQuai(String vung, int so, RandomGenerator r) {
		List<String> loai = new ArrayList<>(), nhap = new ArrayList<>();
		Kho2.tatCa("quai").forEach((ma, o) -> {
			if (hopSan(o) && (vung.isEmpty() || Json2.chu(o, "vung", "").equals(vung))) (Json2.co(o, "nhap", false) ? nhap : loai).add(ma);
		});
		if (loai.size() < 4) loai.addAll(nhap);
		while (loai.size() > 4) loai.remove(r.nextInt(loai.size()));
		List<String> ra = new ArrayList<>();
		for (int i = 0; i < so && !loai.isEmpty(); i++) ra.add(loai.get(r.nextInt(loai.size())));
		return ra;
	}

	private static boolean hopSan(JsonObject o) {
		return Json2.chu(o, "loai", "").equals("thu_dich") && THAN_CAN.contains(Json2.chu(o, "than", ""));
	}

	/** Trùm hạng B đi bộ, ưu tiên đúng vùng; dang là các con bộ máy boss đang nhận. Rỗng khi không còn con nào. */
	static String bocTrum(Collection<String> dang, String vung, String tru, RandomGenerator r) {
		List<String> dung = new ArrayList<>(), khac = new ArrayList<>();
		for (String ma : dang) {
			JsonObject o = Kho2.mot("boss", ma);
			if (o == null || ma.equals(tru) || Json2.co(o, "nhap", false) || !Json2.chu(o, "hang", "").equals("B") || !Json2.chu(o, "kieu", "").equals("BO")) continue;
			(Json2.chu(o, "vung", "").equals(vung) ? dung : khac).add(ma);
		}
		List<String> ds = dung.isEmpty() ? khac : dung;
		return ds.isEmpty() ? "" : ds.get(r.nextInt(ds.size()));
	}

	/** Trùm thay thế khi con đã soạn không gọi được. */
	static String trumThuong(String tru) {
		String ma = bocTrum(dqboss.RaidApi.maDuLieu(), vung, tru, new java.util.Random());
		return ma.isEmpty() ? tru : ma;
	}

	private static String chu(@Nullable String s) {
		return s == null ? "" : s;
	}

	// ---------- Lệnh quản trị ----------
	private static void lenh(CommandSourceStack n, String[] a) {
		if (a.length > 0 && a[0].equals("dung")) {
			if (tran == null) Lenh2.tra(n, "Không có trận nào.");
			else {
				tran.dung(KetQua.RUT, "Quản trị cho dừng trận.");
				Lenh2.tra(n, "Đã cho dừng trận.");
			}
			return;
		}
		if (a.length > 0 && !a[0].matches("[1-9][0-9]{0,3}")) {
			Lenh2.tra(n, "Cách dùng: /dq20 raid [tầng] để mở trận, /dq20 raid dung để dừng.");
			return;
		}
		if (mo(n.getPlayer(), a.length > 0 ? Integer.parseInt(a[0]) : 1)) Lenh2.tra(n, "Đã mở trận tầng " + tran.tang() + ", sân " + tran.san().ma() + ", " + tran.soDot() + " đợt.");
		else if (n.getPlayer() == null) Lenh2.tra(n, "Chưa mở được, lý do nằm trong log [Raid2].");
	}

	// ---------- Bài tự kiểm trong game ----------
	/** Đi hết một trận hai đợt với sân, quái, trùm giả ngay chỗ người giả đứng: kiểm thứ tự mốc và việc dọn, không cần gói nào khác. */
	private static void baiThu(BaiThu2.Bai b) {
		List<String> moc = new ArrayList<>();
		MoRaid.Nghe tai = new MoRaid.Nghe() {
			@Override public void batDau(MoRaid.Tran t) { moc.add("batDau"); }

			@Override public void moDot(MoRaid.Tran t, int dot) { moc.add("moDot" + dot); }

			@Override public void nghi(MoRaid.Tran t, int dot) { moc.add("nghi" + dot); }

			@Override public void het(MoRaid.Tran t, KetQua kq) { moc.add("het" + kq); }

			@Override public void don(MoRaid.Tran t) { moc.add("don"); }
		};
		Nhip2.RaidThang tin = (s, ai) -> {
			if (tran != null && ai.stream().allMatch(u -> MoRaid.cua.apply(u) == tran)) moc.add("tin");
		};
		var san = Noi.san;
		var quai = Noi.quai;
		var boss = Noi.boss;
		var soan = MoRaid.soan;
		var vaoRa = MoRaid.vaoRa;
		List<String> khoa = List.of("raid2", "nd", "nd.quai", "nd.boss");
		List<Boolean> cu = khoa.stream().map(dqchung.CongTac::bat).toList();
		b.don(() -> {
			if (tran != null) tran.xong();
			MoRaid.NGHE.remove(tai);
			Nhip2.RAID_THANG.remove(tin);
			Noi.san = san;
			Noi.quai = quai;
			Noi.boss = boss;
			MoRaid.soan = soan;
			MoRaid.vaoRa = vaoRa;
			for (int i = 0; i < khoa.size(); i++) b.lenh("congtac " + khoa.get(i) + (cu.get(i) ? " bat" : " tat"));
		});
		b.goiNguoi("ThuRaid");
		b.lam(() -> {
			for (String k : khoa) b.lenh("congtac " + k + " bat");
			ServerPlayer p = b.nguoi("ThuRaid");
			Vec3 tam = p.position();
			MoRaid.NGHE.add(tai);
			Nhip2.RAID_THANG.add(tin);
			MoRaid.vaoRa = null;
			MoRaid.soan = new MoRaid.SoanDot() {
				@Override public DeBai deBai(int n, int tang) { return new DeBai("", "tro", 2, ""); }

				@Override public Dot dot(MoRaid.Tran t, int dot) { return new Dot(List.of("thu", "thu"), dot == 2 ? "thu" : ""); }
			};
			Noi.san = (w, ma) -> new Noi.San() {
				@Override public ServerLevel w() { return w; }

				@Override public Vec3 tam() { return tam; }

				@Override public String ma() { return "thu"; }

				@Override public boolean xong() { return true; }

				@Override public List<Vec3> cua() { return List.of(tam.add(3, 0, 0)); }

				@Override public List<Vec3> be() { return List.of(tam); }

				@Override public void tra() { moc.add("tra"); }
			};
			Noi.quai = (ma, w, cho, id) -> {
				Mob m = net.minecraft.world.entity.EntityTypes.HUSK.create(w, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
				m.setPos(cho);
				m.setNoAi(true);
				w.addFreshEntity(m);
				Nhip2.sau(20, () -> m.kill(w));
				return m;
			};
			Noi.boss = (ma, w, cho, mau, st, id, khi) -> {
				Nhip2.sau(20, () -> khi.xong(true, Set.of()));
				return true;
			};
			b.kiem("mo duoc tran", mo(p, 1), "");
			b.kiem("mot tran mot luc", !mo(p, 1), "");
		});
		b.doi("tran di het", 2400, () -> tran == null);
		b.lam(() -> b.kiem("du moc, dung thu tu", moc.equals(List.of("batDau", "moDot1", "nghi1", "moDot2", "hetTHANG", "tin", "don", "tra")), moc));
	}
}
