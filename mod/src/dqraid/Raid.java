package dqraid;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dqboss.SucBen;
import dqchung.CongTac;
import dqchung.VienSang;
import dqboss.RaidApi; // cửa gọi boss của mod dqboss, khác dqraid.RaidApi
import dqchung.Guc;
import dqchung.Ngay;
import dqchung.SuKien;
import dqchung.SuatTai;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Unit;
import net.minecraft.world.BossEvent.BossBarColor;
import net.minecraft.world.BossEvent.BossBarOverlay;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.scores.TeamColor;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.hoglin.Hoglin;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Lịch raid, các đợt, boss, độ khó tự chỉnh, lưu và nối lại. */
final class Raid {
	static final int NGAY = 24000;
	/** Đủ hai lần đánh tiếp và 5 phút thêm cho boss. */
	static final int TRAN_GIO = 3 * NGAY + 6000;
	/** Đếm lùi sau khi rung chuông: 2 phút. */
	static final int BAO_TRUOC = 2400;
	/** Thả tay từ trang quản trị khi đánh ở đấu trường: chờ người đồng ý chừng này tick. */
	static final int BAO_TAY = 1200;
	/** Luật cũ (công tắc g3 tắt): trần ba ngày, đếm ngược 6 phút. */
	static final int TRAN_GIO_CU = 3 * NGAY;
	static final int BAO_CU = 7200;
	/** Boss không ra trong 5 phút cuối; ra rồi thì được đánh thêm tối đa chừng này sau hạn. */
	static final int PHUT_BOSS = 6000;
	static final long CHUA = Long.MIN_VALUE;
	static final double TAM_NHA = 96;
	private static final Gson GSON = new Gson();

	/** Phần được lưu xuống world/quantri/raid.json. */
	static final class So {
		long kXong = -1;
		int soRaid;
		/** Sức mạnh tự chỉnh, giữ qua các raid. */
		double tiLe = 1;
		Map<String, Thuong.No> no = new HashMap<>();
		/** Quà đã vào túi mà túi chưa xuống đĩa. Đọc lại sổ thì thành nợ: sập trước lần lưu thì trả lại. */
		Map<String, Thuong.No> choLuu = new HashMap<>();
		Phien phien;
		/** Ngày game (đồng hồ gốc) trận trước kết thúc; CHUA = chưa lên bản có chuông. */
		long ngayXong = CHUA;
		boolean sang;
		/** Đấu trường: uuid -> chỗ đứng trước khi vào trận, chỉ xoá khi đã đưa về. */
		Map<String, DauTruong.ViTriCu> veCho = new HashMap<>();
		/** Đã đưa về nhưng game chưa ghi chỗ mới xuống đĩa: sập lúc này thì bật lại phải đưa về lần nữa. */
		Map<String, DauTruong.ViTriCu> veLuu = new HashMap<>();
		/** Món quà đã vào kho chiến lợi phẩm mà chunk có rương chưa ghi xuống đĩa, mỗi lần trao một mã; mã ấy cũng nằm trong rương nên đọc lại là biết rương trên đĩa đã có món đó chưa. */
		List<Kho.Lan> choKho = new ArrayList<>();
		/** Kinh nghiệm của phần quà vào kho: đã cộng cho người mà người chưa xuống đĩa. */
		Map<String, Integer> choKn = new HashMap<>();
		/** Phần đồ trả bù mà kho không nhận nên vào túi, túi chưa xuống đĩa. */
		Map<String, Thuong.No> choDo = new HashMap<>();
		/** Sập làm mất riêng phần đồ, riêng phần kinh nghiệm: còn nợ người đó. */
		Map<String, Thuong.No> noDo = new HashMap<>();
		Map<String, Integer> noKn = new HashMap<>();
		/** uuid -> số của trận người đó đã bấm Để sau. */
		Map<String, Integer> deSau = new HashMap<>();
		Chuong.ViTri chuong;
		/** Trùm và chủ đề đã ra trong các raid gần đây, theo từng chuông; cũ trước, mới sau. */
		Map<String, List<Nho>> nho = new HashMap<>();
	}

	static final class Nho {
		int so;
		List<String> trum = new ArrayList<>();
		List<String> chuDe = new ArrayList<>();
	}

	static final class Nguoi {
		String ten = "";
		int ha;
		int chet;
		/** Sát thương đã gây lên quái và boss. */
		float don;
		/** Số giây có mặt trong chiến trường. */
		int coMat;
		/** Số lần đánh trúng quái raid, số đòn đã chịu từ chúng. */
		int trung;
		int biTrung;
		/** Đợt đã được trả quà ở mốc trước. */
		int dotDaTra;
	}

	static final class Trum {
		String ma = "";
		boolean mod;
		boolean som;
		boolean canGoi = true;
		/** Đã ra sân ít nhất một lần: bị gỡ nạp thì vẫn được gọi lại dù đã muộn. */
		boolean daRa;
		long con = NGAY;
		float tyLeMau = 1;
	}

	static final class Phien {
		/** BAO: đếm ngược, CHO: chờ người về nhà, DANH: đang đánh. */
		String gd = "BAO";
		int so;
		int dot;
		String luat = "";
		/** Chủ đề của đợt đang đánh. */
		String chuDe = "";
		long tuoi;
		long han;
		long dem;
		boolean oNha;
		String chieu = "minecraft:overworld";
		double x, y, z;
		int tong;
		int daGiet;
		List<String> hang = new ArrayList<>();
		/** Loài đang sống của đợt, chỉ dùng lúc lưu. */
		List<String> song = new ArrayList<>();
		int choDot;
		/** Số tick chiến trường không có ai còn đứng. */
		long vang;
		long dotTu;
		int chetDot;
		boolean somKe;
		long vien;
		Trum trum;
		Map<String, Nguoi> nguoi = new LinkedHashMap<>();
		/** Theo luật chuông (g3). Phiên đang dở giữ nguyên luật lúc nó bắt đầu. */
		boolean chuong;
		/** Đánh tiếp: số lần đã cộng giờ, giờ sẽ cộng ở mốc này, đã hỏi chưa, ai đồng ý. */
		int lanThem;
		long them;
		boolean hoi;
		Set<String> phieu = new HashSet<>();
		/** Diễn ra trong đấu trường (g3.dautruong): chỉ người đã đồng ý mới là người trong trận. Phiên đang dở giữ nguyên chỗ đánh lúc nó bắt đầu. */
		boolean dauTruong;
		Set<String> thamGia = new HashSet<>();
		/** Số tick liền không có ai trong đấu trường. */
		int khongAi;
		/** uuid -> số giây liền ở ngoài đấu trường. */
		Map<String, Integer> ngoai = new HashMap<>();
	}

	static final class Con {
		Mob m;
		final String id;
		final boolean vien;
		Vec3 cu = Vec3.ZERO;
		int xa;
		int dung;
		/** Số giây đã đợi nó nạp lại cùng chunk. */
		int cho;

		Con(Mob m, String id, boolean vien) {
			this.m = m;
			this.id = id;
			this.vien = vien;
		}
	}

	static So so = new So();
	/** Quái của đợt hiện tại, và quái sót của các đợt trước. */
	static final Map<UUID, Con> quai = new LinkedHashMap<>();
	static final Map<UUID, Con> sot = new LinkedHashMap<>();
	static final List<String> vienHang = new ArrayList<>();
	static RaidApi.@Nullable Boss bossDq;
	static @Nullable Mob bossMod;
	/** Số tick đã đợi boss của mod khác nạp lại cùng chunk. */
	private static int bossCho;
	/** Lì Đòn của phiên đang đánh, boss của phiên dùng chung. Số lần chết đọc lại từ Nguoi.chet khi nối lại. */
	static SucBen suc = new SucBen(CauHinh.liDon);
	/** Chỉ cho bộ tự kiểm: thay cho danh sách người chơi thật. */
	static @Nullable List<ServerPlayer> nguoiThu;
	/** Chỉ cho bộ tự kiểm: chủ đề theo đúng thứ tự đợt, để các ca dựng trận biết trước loài quái. */
	static boolean thuTuCu;
	/** Số raid gần nhất còn giữ trong sổ nhớ. */
	private static final int NHO_TOI_DA = 16;
	/** Chỉ cho bộ tự kiểm: ngày ép. */
	static long ngayEp = -1;
	/** Chỉ cho bộ tự kiểm: ngày game ép (đồng hồ gốc). */
	static long homNayEp = -1;
	static @Nullable Path tep;
	private static @Nullable MinecraftServer may;
	private static final RandomSource r = RandomSource.create();
	private static final ServerBossEvent thanh = new ServerBossEvent(UUID.randomUUID(), Component.literal("Raid"), BossBarColor.RED, BossBarOverlay.PROGRESS);
	/** Máu của boss mod khác: thanh raid chỉ đo tiến độ đợt, không đo máu trùm. */
	private static final ServerBossEvent thanhBoss = new ServerBossEvent(UUID.randomUUID(), Component.literal("Trùm Raid"), BossBarColor.YELLOW, BossBarOverlay.PROGRESS);
	private static long moc;
	private static int demTick;
	static boolean tat = true;

	private Raid() {}

	// ---------- Tệp ----------
	static void mo(MinecraftServer s) {
		may = s;
		tat = false;
		quai.clear();
		sot.clear();
		vienHang.clear();
		bossDq = null;
		bossMod = null;
		VienSang.quet(s);
		DauTruong.mo(s);
		tep = s.getWorldPath(LevelResource.ROOT).resolve("quantri/raid.json");
		docMoc(s);
		doc();
		if (Chuong.choDat != null) {
			so.chuong = Chuong.choDat;
			Chuong.choDat = null;
			luu();
		}
		if (Chuong.bat() && so.ngayXong == CHUA) Chuong.lenBan(s);
		SuKien.napTrangThaiRaid(Chuong.hienTai()); // bật lại server không báo "chuông sáng" lần nữa
	}

	/** Đọc sổ rồi nối lại: quái cũ đã dọn, thả lại số còn thiếu. */
	static void doc() {
		so = new So();
		if (tep != null && Files.exists(tep)) {
			try {
				So d = GSON.fromJson(Files.readString(tep), So.class);
				if (d != null) so = d;
				else giuBanHong("tep rong");
			} catch (Exception e) {
				giuBanHong(e.toString());
			}
		}
		so.choLuu.forEach((u, n) -> so.no.merge(u, n, (sau, truoc) -> Thuong.gop(truoc, sau)));
		so.choLuu.clear();
		so.choDo.forEach((u, n) -> so.noDo.merge(u, n, Thuong::gop));
		so.choDo.clear();
		so.choKn.forEach((u, n) -> so.noKn.merge(u, n, Integer::sum));
		so.choKn.clear();
		Kho.canDoi = !so.choKho.isEmpty(); // phải nhìn mã trong rương mới biết món nào đã xuống đĩa
		so.veLuu.forEach(so.veCho::putIfAbsent);
		so.veLuu.clear();
		Phien p = so.phien;
		if (p == null) return;
		p.hang.addAll(p.song);
		p.song.clear();
		if (DauTruong.cho == null || !DauTruong.cho.xong) p.dauTruong = false; // sổ đấu trường mất: trận về lại nhà
		if (p.dauTruong && p.gd.equals("DANH")) { // server tắt giữa trận: ai vào lại thì được đưa về chỗ cũ trước, muốn đánh tiếp thì đồng ý lại
			p.thamGia.clear();
			p.khongAi = 0;
		}
		if (p.trum != null) p.trum.canGoi = true;
		p.choDot = Math.max(p.choDot, 200);
		suc = new SucBen(CauHinh.liDon);
		p.nguoi.forEach((u, n) -> suc.datLan(UUID.fromString(u), n.chet));
		DqRaid.LOG.info("[Raid] noi lai raid {} dot {} ({}, con tha {})", p.so, p.dot, p.gd, p.hang.size());
	}

	/** Sổ đọc không được thì lần ghi sau đè mất: chép ra tệp .hong để còn cứu quà nợ, chuông, số raid. */
	private static void giuBanHong(String vi) {
		DqRaid.LOG.error("[Raid] {} hong, bat dau lai, giu ban hong o .hong: {}", tep, vi);
		try {
			Files.copy(tep, tep.resolveSibling(tep.getFileName() + ".hong"), StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException x) {
			DqRaid.LOG.error("[Raid] khong chep duoc ban hong: {}", x.toString());
		}
	}

	/** Game vừa ghi túi người này xuống đĩa (tự lưu, save-all, thoát): quà đã đưa thôi là nợ. */
	static void daLuu(ServerPlayer p) {
		String u = p.getStringUUID();
		if (!tat && (so.choLuu.remove(u) != null | so.choDo.remove(u) != null | so.choKn.remove(u) != null | so.veLuu.remove(u) != null)) luu();
	}

	static void luu() {
		if (tep == null || tat) return;
		Phien p = so.phien;
		if (p != null) {
			p.song.clear();
			for (Con c : quai.values()) if (!c.vien) p.song.add(c.id);
		}
		try {
			Files.createDirectories(tep.getParent());
			Path tam = tep.resolveSibling("raid.json.tmp");
			Files.writeString(tam, GSON.toJson(so));
			Files.move(tam, tep, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
		} catch (IOException e) {
			DqRaid.LOG.error("[Raid] khong ghi duoc {}: {}", tep, e.toString());
		}
		if (p != null) p.song.clear();
	}

	/** Server tắt: ghi sổ rồi dọn quái để không bị lưu vào thế giới. */
	static void dong() {
		so.choLuu.clear(); // tắt tử tế: ngay sau đây game ghi túi của mọi người và mọi chunk
		// choKho để nguyên: lần ghi rương có thể đã hỏng, bật lại nhìn mã trong rương là biết còn nợ hay không
		so.choDo.clear();
		so.choKn.clear();
		so.veLuu.clear();
		luu();
		tat = true;
		donSach();
		so = new So();
		DauTruong.dongSo();
		giuTai();
		tep = null;
	}

	private static void docMoc(MinecraftServer s) {
		Path f = s.getWorldPath(LevelResource.ROOT).resolve("quantri/dokho.json");
		try {
			moc = Files.exists(f) ? JsonParser.parseString(Files.readString(f)).getAsJsonObject().get("moc").getAsLong() : homNay(s);
		} catch (Exception e) {
			DqRaid.LOG.warn("[Raid] khong doc duoc {}: {}", f, e.toString());
		}
	}

	static long homNay(MinecraftServer s) {
		return homNayEp >= 0 ? homNayEp : Ngay.homNay(s);
	}

	/** 1 = ngày đầu tiên kể từ mốc /dokho. */
	static long ngayNay(MinecraftServer s) {
		return ngayEp >= 0 ? ngayEp : Math.max(1, homNay(s) - moc + 1);
	}

	// ---------- Người ----------
	static List<ServerPlayer> online(MinecraftServer s) {
		List<ServerPlayer> ds = nguoiThu != null ? nguoiThu : s.getPlayerList().getPlayers();
		return ds.stream().filter(p -> !p.isSpectator() && !p.isRemoved()).toList();
	}

	private static String chieu(ServerPlayer p) {
		return p.level().dimension().identifier().toString();
	}

	static @Nullable ServerLevel san(MinecraftServer s, String chieu) {
		return s.getLevel(ResourceKey.create(Registries.DIMENSION, Identifier.parse(chieu)));
	}

	static boolean gan(ServerPlayer p, double tam) {
		return CauHinh.vung.stream().anyMatch(v -> v.chieu().equals(chieu(p)) && v.cach(p.getX(), p.getZ()) <= tam);
	}

	/** Người đang trong chiến trường. */
	static List<ServerPlayer> trongTran(MinecraftServer s) {
		Phien p = so.phien;
		if (p == null) return List.of();
		return online(s).stream().filter(x -> oSan(p, x)).toList();
	}

	private static boolean oSan(Phien p, ServerPlayer x) {
		if (p.dauTruong) return p.thamGia.contains(x.getStringUUID()) && DauTruong.trongVung(x);
		return chieu(x).equals(p.chieu) && (p.oNha ? gan(x, TAM_NHA) : Math.hypot(x.getX() - p.x, x.getZ() - p.z) <= TAM_NHA);
	}

	/** Sổ Lì Đòn nếu vật này là quái, đạn hay boss của phiên đang đánh. */
	static @Nullable SucBen sucCua(Entity e) {
		return so.phien != null && so.phien.gd.equals("DANH") && Chan.cuaRaid(e) ? suc : null;
	}

	/** Vừa hồi sinh: ngay trong sân thì che luôn từ tick này. */
	static void veSan(ServerPlayer x) {
		Phien p = so.phien;
		if (p != null && p.gd.equals("DANH") && !x.isSpectator() && oSan(p, x)) suc.thay(x);
	}

	/** Người còn đứng trong chiến trường. Đang gục thì không giữ nhà và không làm mồi: quái bu quanh một người không ăn đòn là hết ai bị đánh. */
	static List<ServerPlayer> conDung(MinecraftServer s) {
		return trongTran(s).stream().filter(x -> !Guc.dangGuc(x)).toList();
	}

	private static boolean coNguoiGiuNha(List<ServerPlayer> ds) {
		if (DauTruong.coPhien()) return ds.stream().anyMatch(x -> oSan(so.phien, x) && x.isAlive() && !Guc.dangGuc(x));
		return ds.stream().anyMatch(x -> gan(x, TAM_NHA) && !Guc.dangGuc(x));
	}

	/** Đang đánh và vật này nằm trong tầm chiến trường. */
	static boolean gianTran(Entity e) {
		Phien p = so.phien;
		return p != null && p.gd.equals("DANH") && e.level().dimension().identifier().toString().equals(p.chieu) && Math.hypot(e.getX() - p.x, e.getZ() - p.z) <= TAM_NHA + 32;
	}

	private static void datCho(Phien p, List<ServerPlayer> ds) {
		if (ds.isEmpty()) return;
		p.chieu = chieu(ds.getFirst());
		p.x = ds.stream().mapToDouble(Entity::getX).average().orElse(p.x);
		p.y = ds.stream().mapToDouble(Entity::getY).average().orElse(p.y);
		p.z = ds.stream().mapToDouble(Entity::getZ).average().orElse(p.z);
	}

	/** Nhóm người chơi đông nhất (cùng chiều, cách nhau dưới 64 khối). */
	private static List<ServerPlayer> nhomDong(List<ServerPlayer> ds) {
		List<ServerPlayer> ra = List.of();
		for (ServerPlayer a : ds) {
			List<ServerPlayer> n = ds.stream().filter(b -> chieu(a).equals(chieu(b)) && a.distanceTo(b) < 64).toList();
			if (n.size() > ra.size()) ra = n;
		}
		return ra;
	}

	// ---------- Mỗi tick ----------
	static void tick(MinecraftServer s) {
		if (tat) return;
		giuTai(); // trận nối lại sau khi bật server không đi qua danh()
		DauTruong.tick(s);
		tickPhien(s);
		baoTrangThai();
	}

	/** Thẻ tải của trận đang đánh: xin khi vào DANH, trả khi hết. Raid luôn được cấp. */
	private static SuatTai.@Nullable The suat;

	static void giuTai() {
		if (!dangDanhThat()) {
			SuatTai.tra(suat);
			suat = null;
		} else if (suat == null || !suat.conGiu()) suat = SuatTai.xin(SuatTai.Loai.RAID, "raid", Raid::dangDanhThat);
	}

	private static boolean dangDanhThat() {
		return !tat && so.phien != null && so.phien.gd.equals("DANH");
	}

	/** dqchung tự bỏ qua nếu trạng thái không đổi. */
	static void baoTrangThai() {
		SuKien.raidDoiTrangThai(Chuong.hienTai());
	}

	private static void tickPhien(MinecraftServer s) {
		Chan.don();
		if (++demTick % 1200 == 0) docMoc(s);
		// chuông sáng cả khi vắng người, để tin Discord gọi được bạn bè vào
		if (Chuong.bat() && so.phien == null && demTick % 20 == 0) Chuong.xet(s);
		List<ServerPlayer> ds = online(s);
		// Không ai trên mạng thì đồng hồ raid đứng yên. Đánh một mình mà nằm ở màn hình chết quá 1 giây cũng vào đây: game gỡ người chết khỏi thế giới,
		// chunk quanh nhà gỡ nạp, cả bầy cất theo chunk. Quái giữ nguyên trong sổ, nạp lại thì nhanLai() nhận đúng con cũ.
		if (ds.isEmpty()) return;
		Phien p = so.phien;
		if (p == null) {
			if (demTick % 20 == 0 && !Chuong.bat()) lich(s);
			return;
		}
		switch (p.gd) {
			case "BAO" -> {
				p.dem--;
				if (p.dem == 6000) bao(s, "5 phút", p.dauTruong ? "Còn 5 phút! Mặc giáp, chuẩn bị tên." : "Còn 5 phút! Về nhà, mặc giáp, chuẩn bị tên.");
				else if (p.dem == 1200) bao(s, "1 phút", p.dauTruong ? "Còn 1 phút nữa là song sắt hạ xuống." : "Còn 1 phút nữa. Ai chưa về thì chạy lẹ!");
				else if (p.dem == 200) bao(s, "10 giây", "10 giây... chúng tới rồi!");
				else if (p.dem <= 0) {
					if (coNguoiGiuNha(ds)) danh(s, true);
					else if (p.chuong) { // về lại chuông sáng, không mất lượt
						so.phien = null;
						noi(s, (p.dauTruong ? "Không ai vào đấu trường" : "Không ai ở nhà") + " nên quái chưa tới. Chuông vẫn sáng, rung lại khi sẵn sàng.", ChatFormatting.GRAY);
						luu();
					} else {
						p.gd = "CHO";
						p.dem = NGAY;
						noi(s, p.dauTruong ? "Lũ quái đứng trong đấu trường mà chẳng có ai. Chúng ngồi chờ đấy." : "Lũ quái đứng trước nhà mà chẳng có ai. Chúng ngồi chờ bạn về đấy.", ChatFormatting.GRAY);
						if (p.dauTruong) DauTruong.moi(s, "Raid đang đợi người. ");
					}
				}
			}
			case "CHO" -> {
				p.dem--;
				if (demTick % 20 == 0 && coNguoiGiuNha(ds)) danh(s, true);
				else if (p.dem <= 0) {
					noi(s, "Chờ cả ngày không ai về, lũ quái chán quá bỏ đi.", ChatFormatting.GRAY);
					so.phien = null;
					so.ngayXong = homNay(s);
					so.sang = false;
					luu();
				} else if (p.dem % 2400 == 0 && p.dauTruong) DauTruong.moi(s, "Raid vẫn đang đợi ở đấu trường. ");
				else if (p.dem % 2400 == 0) noi(s, "Quái vẫn đang rình ở nhà. Về đi kẻo chúng tủi thân.", ChatFormatting.GRAY);
			}
			default -> tickDanh(s, p);
		}
	}

	/** Một nhịp lịch: luật chuông thì xét chuông, luật cũ thì tự hẹn raid theo mốc /dokho. */
	static void lich(MinecraftServer s) {
		if (Chuong.bat()) {
			Chuong.xet(s);
			return;
		}
		long ngay = ngayNay(s);
		long k = ngay / CauHinh.chuKy;
		if (so.kXong < 0 || so.kXong > k) { // lần đầu, hoặc admin đặt lại mốc
			so.kXong = k; // cài mod đúng ngày chia hết cho chu kỳ cũng không raid ngay, chờ mốc kế
			luu();
		}
		if (k <= so.kXong || s.overworld().getDifficulty() == Difficulty.PEACEFUL) return;
		so.kXong = k;
		Phien p = new Phien();
		p.dem = BAO_CU;
		p.dauTruong = DauTruong.dungDuoc();
		so.phien = p;
		bao(s, "Ngày raid", "Ngày " + ngay + (p.dauTruong ? ": quái đang kéo quân tới đấu trường! Còn 6 phút." : ": quái đang kéo quân tới nhà! Còn 6 phút."));
		if (p.dauTruong) DauTruong.moi(s, "");
		luu();
	}

	// ---------- Bắt đầu, kết thúc ----------
	/** Thả tay từ trang quản trị. Trả lời báo lỗi, null nếu được. */
	static @Nullable String batDauTay(MinecraftServer s) {
		if (so.phien != null && so.phien.gd.equals("DANH")) return "Đang có raid rồi.";
		List<ServerPlayer> ds = online(s);
		if (ds.isEmpty()) return "Không có ai trên mạng nên chưa thả raid được.";
		if (ds.getFirst().level().getDifficulty() == Difficulty.PEACEFUL) return "Thế giới đang Yên bình, quái không ra được.";
		if (so.phien == null) so.phien = new Phien();
		if (so.phien.dauTruong || DauTruong.dungDuoc()) { // đấu trường: phải có người đồng ý vào đã, nên gọi rồi đếm một phút
			so.phien.dauTruong = true;
			so.phien.chuong = Chuong.bat();
			so.phien.gd = "BAO";
			so.phien.dem = BAO_TAY;
			tieuDe(s, Component.literal("RAID!").withStyle(ChatFormatting.RED), "Đấu trường mở sau 1 phút");
			DauTruong.moi(s, "⚔ Raid mở ở đấu trường sau 1 phút. ");
			luu();
			return null;
		}
		danh(s, ds.stream().anyMatch(x -> gan(x, TAM_NHA)));
		return null;
	}

	private static void danh(MinecraftServer s, boolean oNha) {
		Phien p = so.phien;
		if (p.dauTruong) oNha = false;
		p.gd = "DANH";
		p.so = ++so.soRaid;
		p.oNha = oNha;
		p.chuong = Chuong.bat();
		so.sang = false;
		giuTai(); // trước đợt đầu: boss của đợt phải thấy đã có raid
		List<ServerPlayer> ds = online(s);
		if (p.dauTruong) {
			p.chieu = DauTruong.cho.chieu;
			p.x = DauTruong.cho.x + 0.5;
			p.y = DauTruong.cho.y + 1;
			p.z = DauTruong.cho.z + 0.5;
		} else datCho(p, oNha ? ds.stream().filter(x -> gan(x, TAM_NHA)).toList() : nhomDong(ds));
		p.han = p.chuong ? NGAY : hanCua(p.so);
		p.tuoi = 0;
		p.dot = 0;
		p.somKe = false;
		suc = new SucBen(CauHinh.liDon);
		trongTran(s).forEach(suc::thay);
		noi(s, "⚔ RAID " + p.so + " BẮT ĐẦU! Trụ đủ " + (p.chuong ? "20 phút" : p.han / NGAY + " ngày") + " là thắng. Hạ 80 % mỗi đợt để qua đợt kế.", ChatFormatting.RED);
		if (p.dauTruong) DauTruong.moi(s, "Vẫn vào đánh cùng được. ");
		dotMoi(s, p);
	}

	static long hanCua(int soRaid) {
		return soRaid <= 2 ? NGAY : soRaid == 3 ? 2L * NGAY : TRAN_GIO_CU;
	}

	/** Gỡ tay hay huỷ do lỗi giữa lúc đang đánh: trả lại số, raid đó không tính (thua thì vẫn tính). */
	static @Nullable String huy() {
		Phien p = so.phien;
		if (p != null && p.gd.equals("DANH") && p.so == so.soRaid) {
			so.soRaid--;
			int soCu = p.so;
			so.deSau.values().removeIf(v -> v == soCu); // trận này đánh lại: ai đã bấm Để sau cho nó được bấm lại
			DqRaid.LOG.info("[Raid] tra lai so raid {}", p.so);
		}
		return xoa();
	}

	static @Nullable String xoa() {
		boolean co = so.phien != null;
		so.phien = null;
		if (co && may != null) {
			so.ngayXong = homNay(may); // gỡ raid cũng tính là đã xong lượt, không thì chuông sáng lại ngay
			so.sang = false;
		}
		donSach();
		giuTai();
		luu();
		if (co && may != null) noi(may, "Raid đã được gỡ bỏ. Thở đi nào.", ChatFormatting.GREEN);
		return null;
	}

	/** Gỡ hết quái, boss, thanh trên đầu. */
	static void donSach() {
		tanBoss();
		List<Con> ds = new ArrayList<>(quai.values()); // xoá sổ trước: slime đang chết mà bị xoá thì tách con, doiXac sửa sổ ngay giữa vòng duyệt
		ds.addAll(sot.values());
		quai.clear();
		sot.clear();
		ds.forEach(c -> c.m.discard());
		vienHang.clear();
		if (may != null) for (ServerLevel w : may.getAllLevels()) {
			List<Entity> bo = new ArrayList<>();
			for (Entity e : w.getAllEntities()) {
				if (!Chan.cuaRaid(e)) continue;
				if (Chan.thuNha(e)) e.removeTag(Chan.DO);
				else bo.add(e);
			}
			bo.forEach(Entity::discard);
		}
		Chan.quenKeo();
		Chan.song.clear(); // con còn nằm trong chunk đã gỡ nạp: lúc nạp lại không có tên ở đây nên bị dọn (Chan.khiNap)
		Chan.don(); // các con vừa tách ra ở vòng trên; bỏ quên chúng là quái ở lại trong nhà sau raid
		thanh.removeAllPlayers();
	}

	/** Quên boss của mod khác: gỡ khỏi đội sáng và cất thanh máu. */
	private static void boBossMod() {
		if (bossMod != null) VienSang.tat(bossMod);
		thanhBoss.removeAllPlayers();
		bossMod = null;
	}

	/** Boss của mod khác: viền vàng, tắt mở theo công tắc. */
	private static void vienBossMod() {
		if (bossMod == null || bossMod.isRemoved()) return;
		if (CongTac.bat("g3.bosssang")) VienSang.bat(bossMod, TeamColor.YELLOW.rgb());
		else VienSang.tat(bossMod);
	}

	static void tanBoss() {
		if (bossDq != null) bossDq.tan();
		bossDq = null;
		if (bossMod != null) {
			Chan.song.remove(bossMod.getUUID()); // đang nằm trong chunk gỡ nạp thì discard không ăn thua: lúc nạp lại phải bị dọn
			bossMod.discard();
		}
		boBossMod();
	}

	private static void thang(MinecraftServer s, Phien p) {
		noi(s, "🏆 RAID " + p.so + " THẮNG! Cầm cự tới đợt " + p.dot + (p.dauTruong ? ". Đấu trường là của các bạn!" : ". Nhà vẫn còn nguyên."), ChatFormatting.GOLD);
		tieuDe(s, Component.literal("CHIẾN THẮNG").withStyle(ChatFormatting.GOLD), "Raid " + p.so + ", đợt " + p.dot);
		so.phien = null; // đặt trước: thưởng chỉ trả một lần
		Set<UUID> ai = traQua(s, p);
		Chuong.ghiKetQua(p, true);
		ketThuc(p);
		SuKien.raidThang(ai);
	}

	/** Trả quà tới đợt hiện tại cho ai đủ điều kiện; đã nhận ở mốc trước thì chỉ nhận phần chênh. Trả về những người đó. */
	private static Set<UUID> traQua(MinecraftServer s, Phien p) {
		double max = p.nguoi.values().stream().mapToDouble(Raid::diem).max().orElse(0);
		Set<UUID> ai = new HashSet<>();
		p.nguoi.forEach((u, n) -> {
			boolean du = p.chuong && duNuaTran(p, n);
			if (diem(n) <= 0 && n.chet == 0 && !du) return;
			double phan = max <= 0 ? 1 : diem(n) / max;
			if (du) phan = Math.max(phan, 0.6); // hệ số quà 0,5 + 0,5 x phần, nên 0,6 là hệ số 0,8
			// quà mốc trước của trận này còn nợ thì gộp: tính lại từ đợt mà món nợ đó bắt đầu
			boolean conNo = n.dotDaTra > 0 && so.no.containsKey(u);
			int tu = conNo ? so.no.get(u).tu() : n.dotDaTra;
			Thuong.No q = new Thuong.No(p.dot, phan, tu, p.chuong);
			n.dotDaTra = p.dot;
			ai.add(UUID.fromString(u));
			ServerPlayer x = tim(s, u);
			if (x != null && x.isAlive()) {
				if (conNo) so.no.remove(u);
				Thuong.traoChoLuu(x, q);
			} else so.no.put(u, q); // vắng hoặc đang chết: nợ lại
		});
		return ai;
	}

	/** Có mặt từ nửa trận và đã đánh trúng 1 lần hoặc chịu 5 đòn. */
	static boolean duNuaTran(Phien p, Nguoi n) {
		return n.coMat * 40L >= p.tuoi && (n.trung >= 1 || n.biTrung >= 5);
	}

	private static double diem(Nguoi n) {
		return n.ha + n.don / 20;
	}

	private static void thatBai(MinecraftServer s, Phien p, String vi) {
		noi(s, "💀 RAID " + p.so + " THẤT BẠI ở đợt " + p.dot + ": " + vi, ChatFormatting.DARK_RED);
		tieuDe(s, Component.literal("RAID THẤT BẠI").withStyle(ChatFormatting.DARK_RED), p.chuong ? "Lần sau phục thù nhé" : "Hẹn " + CauHinh.chuKy + " ngày nữa");
		Chuong.ghiKetQua(p, false);
		ketThuc(p);
	}

	private static void ketThuc(Phien p) {
		so.phien = null;
		if (may != null) so.ngayXong = homNay(may);
		so.sang = false;
		donSach();
		giuTai();
		if (may != null && p != null && p.dauTruong) DauTruong.henVe(may);
		luu();
		if (may != null && Chuong.bat()) noi(may, "🔔 Chuông sẽ sáng lại sau " + CauHinh.chuKyCua(so.soRaid) + " ngày.", ChatFormatting.GOLD);
	}

	private static @Nullable ServerPlayer tim(MinecraftServer s, String uuid) {
		for (ServerPlayer p : online(s)) if (p.getStringUUID().equals(uuid)) return p;
		return null;
	}

	// ---------- Đợt ----------
	static int soNguoi(MinecraftServer s) {
		return Math.clamp(trongTran(s).size(), 1, 8);
	}

	/**
	 * Số người để xét Warden. Tính cả bạn đang nằm ở màn hình chết (sau 1 giây game đánh dấu họ là đã gỡ nên soNguoi không đếm):
	 * không thì nhóm hai người cứ một người chết là Warden bị bỏ khỏi đợt. Người thoát hoặc rời sân thì không tính.
	 */
	static int nguoiXetWarden(MinecraftServer s) {
		Phien p = so.phien;
		if (p == null) return 1;
		List<ServerPlayer> ds = nguoiThu != null ? nguoiThu : s.getPlayerList().getPlayers();
		return Math.clamp(ds.stream().filter(x -> !x.isSpectator() && oSan(p, x)).count(), 1, 8);
	}

	/** Raid 1, 2 nhẹ tay; từ raid 3 tăng dần, có trần. */
	static double heRaid(int soRaid) {
		return soRaid == 1 ? 0.8 : soRaid == 2 ? 0.9 : Math.min(1.3, 1 + 0.05 * (soRaid - 3));
	}

	private static double heGiap(MinecraftServer s) {
		double giap = trongTran(s).stream().mapToInt(ServerPlayer::getArmorValue).average().orElse(8);
		return Math.clamp(0.85 + giap * 0.015, 0.85, 1.25);
	}

	static double heMau(int soRaid, int dot, double tiLe, double heGiap) {
		return Math.clamp(heRaid(soRaid) * (1 + 0.06 * (dot - 1)) * Math.sqrt(tiLe * heGiap), 0.7, 3);
	}

	static double heSatThuong(int soRaid, int dot, double tiLe, double heGiap) {
		return Math.clamp(heRaid(soRaid) * (1 + 0.03 * (dot - 1)) * Math.sqrt(tiLe * heGiap), 0.7, 2);
	}

	static int soQuai(int soRaid, int dot, int nguoi, double tiLe) {
		return (int) Math.clamp(Math.round((8 + 2 * dot) * (1 + 0.5 * (nguoi - 1)) * heRaid(soRaid) * Math.sqrt(tiLe)), 6, 70);
	}

	static int tranSong(int nguoi) {
		return Math.min(CauHinh.tranSong, 14 + 8 * nguoi);
	}

	/** Server đang nặng thì thả thưa hơn: tổng số quái của đợt không đổi, con còn lại vào sau khi con trước gục. ms: trung bình 5 giây của một tick. */
	static int tranTheoTai(int tran, double ms) {
		return ms > 42 ? Math.max(8, tran * 3 / 5) : ms > 38 ? Math.max(8, tran * 4 / 5) : tran;
	}

	/** Bài thử ép số ms; âm = số đo thật. */
	static double msEp = -1;
	/** Số chỗ đang giữ lại vì server nặng: nặng thì giữ ngay, nhẹ lại thì nhả mỗi giây một chỗ, nếu không quái ùa vào trước khi số trung bình kịp phản ánh. */
	private static int giuLai;

	private static int tranNay(MinecraftServer s, Phien p, int tran) {
		int can = tran - tranTheoTai(tran, msEp >= 0 ? msEp : SuatTai.nhipNs(s) / 1e6);
		giuLai = Math.max(can, p.tuoi % 20 == 0 ? giuLai - 1 : giuLai);
		return Math.max(8, tran - giuLai);
	}

	static int canGiet(int tong) {
		return (int) Math.ceil(tong * 0.8 - 1e-9);
	}

	private static void dotMoi(MinecraftServer s, Phien p) {
		p.dot++;
		p.chuDe = chonChuDe(p, r);
		p.hang = new ArrayList<>(BeQuai.chon(BeQuai.theoTen(p.chuDe, p.dot), p.so, p.dot, soQuai(p.so, p.dot, soNguoi(s), so.tiLe), soNguoi(s), r));
		p.tong = p.hang.size();
		p.daGiet = 0;
		p.chetDot = 0;
		p.choDot = 100;
		p.dotTu = p.tuoi + p.choDot;
		vienHang.clear();
		p.luat = p.dot >= 4 && r.nextInt(10) < 3 ? new String[] {"suong", "nhanh", "trau"}[r.nextInt(3)] : "";
		boolean som = p.somKe;
		p.somKe = false;
		p.trum = null;
		// boss: mỗi 3 đợt chắc chắn; đánh nhanh thì ra sớm; từ raid 3 thỉnh thoảng ra bất ngờ
		boolean conGio = p.chuong ? p.tuoi + p.choDot < p.han - PHUT_BOSS : p.tuoi < TRAN_GIO_CU - PHUT_BOSS;
		if ((p.dot % 3 == 0 || som || p.so >= 3 && p.dot > 1 && r.nextInt(100) < 8) && conGio) {
			Trum t = new Trum();
			t.som = som && p.dot % 3 != 0;
			chonBoss(t, p, soNguoi(s));
			p.trum = t;
			p.vien = 1800;
		}
		String ten = tenDot(p);
		tieuDe(s, Component.literal("Đợt " + p.dot).withStyle(ChatFormatting.RED), ten);
		String them = p.trum == null ? "." : p.trum.som ? ". Đánh nhanh quá, ông trùm mò ra sớm!" : ". Có BOSS!";
		noi(s, "Đợt " + p.dot + ": " + ten + " (" + p.tong + " con)" + them, ChatFormatting.YELLOW);
		am(s, SoundEvents.RAID_HORN.value(), 1);
		luu();
	}

	static String tenDot(Phien p) {
		String luat = switch (p.luat) {
			case "suong" -> " (sương mù)";
			case "nhanh" -> " (nhanh nhưng giòn)";
			case "trau" -> " (da trâu)";
			default -> "";
		};
		return BeQuai.theoTen(p.chuDe, Math.max(1, p.dot)).ten() + luat;
	}

	static void chonBoss(Trum t, Phien p, int nguoi) {
		t.mod = false;
		List<String> mod = new ArrayList<>();
		if (p.so >= 3) {
			mod.add("mutantmonsters:mutant_skeleton");
			mod.add("mutantmonsters:mutant_enderman");
		}
		if (p.so >= 4) mod.add("minecraft:wither");
		if (p.so >= 5 && nguoi >= CauHinh.wardenTuNguoi) mod.add(BeQuai.WARDEN);
		mod.removeIf(id -> !BuiltInRegistries.ENTITY_TYPE.containsKey(Identifier.parse(id)));
		List<String> ds = RaidApi.ma().stream().filter(m -> !m.equals("hai_vuong")).toList(); // Hải Vương cần nước
		List<String> thuong = List.of();
		if (!ds.isEmpty()) {
			int tran = Math.min(ds.size(), (p.so <= 2 ? 2 : p.so == 3 ? 4 : p.so == 4 ? 5 : p.so == 5 ? 7 : ds.size()) + p.dot / 9);
			int tu = p.so <= 2 ? 0 : Math.max(0, tran - 4);
			thuong = ds.subList(tu, tran);
		}
		List<String> la = ds.isEmpty() && mod.isEmpty() ? List.of("minecraft:ravager") : t.som && !ds.isEmpty() ? List.of() : mod;
		boolean uuTienLa = ds.isEmpty() || !mod.isEmpty() && !t.som && r.nextInt(5) == 0;
		// nhóm được ưu tiên đã ra hết gần đây thì sang nhóm kia; cả hai đều hết mới cho lặp
		List<String> chon = chuaRa(uuTienLa ? la : thuong, x -> x.trum, p.so, CauHinh.tranhTrum);
		if (chon.isEmpty()) chon = chuaRa(uuTienLa ? thuong : la, x -> x.trum, p.so, CauHinh.tranhTrum);
		if (chon.isEmpty()) {
			List<String> het = new ArrayList<>(thuong);
			het.addAll(la);
			t.ma = boc(het, x -> x.trum, p.so, CauHinh.tranhTrum, r);
		} else t.ma = chon.get(r.nextInt(chon.size()));
		t.mod = la.contains(t.ma);
	}

	// ---------- Nhớ trùm, chủ đề đã ra ----------
	private static String khoaNho() {
		Chuong.ViTri c = so.chuong;
		return c == null ? "" : c.chieu() + " " + c.x() + " " + c.y() + " " + c.z();
	}

	/** Những cái không xuất hiện trong tranh raid gần nhất, tính cả raid số soRaid. */
	private static List<String> chuaRa(List<String> hopLe, Function<Nho, List<String>> lay, int soRaid, int tranh) {
		Set<String> moiRa = new HashSet<>();
		for (Nho n : so.nho.getOrDefault(khoaNho(), List.of())) if (n.so > soRaid - tranh && n.so <= soRaid) moiRa.addAll(lay.apply(n));
		return hopLe.stream().filter(x -> !moiRa.contains(x)).toList();
	}

	/** Bốc một cái chưa ra gần đây; hết thì lấy cái ra lâu nhất. hopLe không được rỗng. */
	static String boc(List<String> hopLe, Function<Nho, List<String>> lay, int soRaid, int tranh, RandomSource g) {
		List<String> moi = chuaRa(hopLe, lay, soRaid, tranh);
		if (!moi.isEmpty()) return moi.get(g.nextInt(moi.size()));
		List<String> daRa = so.nho.getOrDefault(khoaNho(), List.of()).stream().flatMap(n -> lay.apply(n).stream()).toList();
		return hopLe.stream().min(Comparator.comparingInt(daRa::lastIndexOf)).orElseThrow();
	}

	private static Nho nhoCua(int soRaid) {
		List<Nho> ds = so.nho.computeIfAbsent(khoaNho(), k -> new ArrayList<>());
		for (Nho n : ds) if (n.so == soRaid) return n;
		Nho n = new Nho();
		n.so = soRaid;
		ds.add(n);
		while (ds.size() > NHO_TOI_DA) ds.removeFirst();
		return n;
	}

	static void ghiTrum(int soRaid, String ma) {
		nhoCua(soRaid).trum.add(ma);
	}

	/** Chủ đề cho đợt p.dot, ghi luôn vào sổ nhớ. */
	static String chonChuDe(Phien p, RandomSource g) {
		// đợt mở màn của raid 1, 2 luôn là chủ đề dễ nhất: người mới không bị đập ngay
		String ten = thuTuCu || p.so <= 2 && p.dot == 1 ? BeQuai.cua(p.dot).ten() : boc(BeQuai.tenHopLe(p.dot), x -> x.chuDe, p.so, CauHinh.tranhChuDe, g);
		nhoCua(p.so).chuDe.add(ten);
		return ten;
	}

	private static void tickDanh(MinecraftServer s, Phien p) {
		p.tuoi++;
		if (suc.dangCho()) trongTran(s).forEach(suc::thay);
		if (p.dauTruong && p.tuoi % 20 == 0) {
			p.khongAi = nguoiThu == null && s.getPlayerList().getPlayers().stream().anyMatch(x -> DauTruong.laThanhVien(x) && !x.isAlive()) || !trongTran(s).isEmpty() ? 0 : p.khongAi + 20;
			if (p.khongAi >= DauTruong.VANG_HET) {
				thatBai(s, p, "không còn ai trong đấu trường.");
				return;
			}
		}
		if (p.tuoi % 20 == 0) {
			if (conDung(s).isEmpty()) p.vang += 20; // cả nhóm cùng gục cũng như cả nhóm đang ở màn hình chết
			moiGiay(s, p);
		}
		Trum t = p.trum;
		if (Chuong.duocDanhTiep(p) && !p.hoi && p.tuoi >= p.han - Chuong.HOI_TRUOC && p.tuoi < p.han) Chuong.hoiDanhTiep(s, p);
		if (p.them > 0 && p.tuoi >= p.han && p.vang <= p.tuoi / 2) moc(s, p);
		if (p.chuong) {
			if (t != null && !t.daRa && p.tuoi >= p.han - PHUT_BOSS) t = p.trum = null; // 5 phút cuối không thả boss mới
			if (t != null && p.tuoi >= p.han + PHUT_BOSS) t = bossRut(s, p, "Hết giờ, boss quay lưng bỏ đi. Nhà vẫn giữ được!");
		} else {
			if (t != null && t.canGoi && p.tuoi >= p.han) t = p.trum = null; // hết giờ rồi thì boss chưa ra khỏi ra
			// hết ba ngày mà boss chưa được đủ một ngày: cho nó rút, không tính thua
			if (p.tuoi >= TRAN_GIO_CU && t != null) t = bossRut(s, p, "Hết ba ngày, boss quay lưng bỏ đi, chẳng để lại gì.");
		}
		if (p.tuoi >= p.han && t == null) {
			if (p.vang > p.tuoi / 2) thatBai(s, p, p.dauTruong ? "hơn nửa thời gian chẳng có ai trong đấu trường." : "hơn nửa thời gian chẳng có ai giữ nhà.");
			else thang(s, p);
			return;
		}
		if (t != null && !t.canGoi) {
			if (--t.con <= 0) {
				if (p.chuong) bossRut(s, p, "Boss đợi mãi không ai hạ nên bỏ đi, chẳng để lại gì.");
				else {
					thatBai(s, p, "quá một ngày không hạ được boss. Nó tự tan biến, chẳng để lại gì.");
					return;
				}
			} else if (bossDq != null && !bossDq.conDau()) {
				if (bossDq.biHa()) haBoss(s, p, bossDq.gop());
				else if (thanDq != null && thanDq.entityTags().contains(HONG)) {
					if (thanDq.isDeadOrDying()) haBoss(s, p, bossDq.gop()); // lỗi ngay lúc gục: vẫn là hạ được
					else bossRut(s, p, BOSS_LOI);
				}
				else { // bị lệnh hay mod khác xoá: gọi lại
					bossDq = null;
					t.canGoi = true;
				}
			} else if (bossMod != null && !bossMod.isRemoved()) bossCho = 0;
			else if (bossMod != null && goTam(bossMod) && ++bossCho <= CauHinh.doiNapLai * 20) {
				// đợi nạp lại cùng chunk, nhanLai() sẽ nhận
			} else if (bossMod != null && (bossMod.entityTags().contains(HONG) || !bossMod.isDeadOrDying())) {
				Chan.song.remove(bossMod.getUUID());
				if (bossMod.isDeadOrDying()) haBoss(s, p, Map.of()); // lỗi ngay lúc gục: vẫn là hạ được
				else if (bossMod.entityTags().contains(HONG)) bossRut(s, p, BOSS_LOI);
				else {
					boBossMod();
					t.canGoi = true;
				}
			}
			t = p.trum;
		}
		if (p.choDot > 0) {
			p.choDot--;
			return;
		}
		if (t != null && t.canGoi && p.tuoi % 20 == 1) goiBoss(s, p, t);
		if (t != null && !t.canGoi && --p.vien <= 0) {
			p.vien = 1800;
			vienHang.addAll(BeQuai.chon(BeQuai.theoTen(p.chuDe, p.dot), p.so, p.dot, 3 + soNguoi(s), soNguoi(s), r));
			noi(s, "Viện binh của boss tới!", ChatFormatting.GRAY);
		}
		if (p.tuoi % 10 == 0) tha(s, p);
		if (p.daGiet >= canGiet(p.tong) && p.trum == null) quaDot(s, p);
	}

	private static @Nullable Trum bossRut(MinecraftServer s, Phien p, String vi) {
		noi(s, vi, ChatFormatting.GRAY);
		tanBoss();
		vienHang.clear();
		return p.trum = null;
	}

	/** Tới mốc mà đã đồng ý đánh tiếp: trả quà tới đây rồi cộng giờ. Ghi sổ ngay: phần đã đưa nằm ở choLuu. */
	private static void moc(MinecraftServer s, Phien p) {
		p.han += p.them;
		p.them = 0;
		p.lanThem++;
		p.hoi = false;
		p.phieu.clear();
		noi(s, "Qua mốc! Quà tới đợt " + p.dot + " đã trao. Trụ thêm 20 phút.", ChatFormatting.GOLD);
		traQua(s, p);
		luu();
	}

	/** Số tick còn lại để hạ boss. */
	private static long conBoss(Phien p) {
		return p.chuong ? Math.max(0, Math.min(p.trum.con, p.han + PHUT_BOSS - p.tuoi)) : p.trum.con;
	}

	private static void tha(MinecraftServer s, Phien p) {
		ServerLevel w = san(s, p.chieu);
		if (w == null) return;
		List<ServerPlayer> ds = conDung(s).stream().filter(LivingEntity::isAlive).toList();
		if (ds.isEmpty()) return;
		if (nguoiXetWarden(s) < CauHinh.wardenTuNguoi) { // cả nhóm về, còn một người: Warden chưa ra thì thôi
			vienHang.removeIf(BeQuai.WARDEN::equals);
			int truoc = p.hang.size();
			p.hang.removeIf(BeQuai.WARDEN::equals);
			p.tong -= truoc - p.hang.size();
		}
		int tran = tranNay(s, p, tranSong(ds.size()));
		for (int i = 0; i < 3 && quai.size() + sot.size() < tran; i++) {
			int o = choTha(vienHang);
			boolean vien = o >= 0;
			List<String> hang = vien ? vienHang : p.hang;
			if (!vien) o = choTha(hang);
			if (o < 0) return; // hết hàng, hoặc loài còn lại đang đủ trần: đợi con đang sống gục
			String id = hang.get(o);
			EntityType<?> loai = BuiltInRegistries.ENTITY_TYPE.getOptional(Identifier.parse(id)).orElse(null);
			Entity e = loai == null ? null : loai.create(w, EntitySpawnReason.EVENT);
			if (!(e instanceof Mob m)) {
				hang.remove(o);
				if (!vien) p.tong--;
				continue;
			}
			ServerPlayer muc = ds.get(r.nextInt(ds.size()));
			Vec3 c = Canh.tim(w, muc, ds, loai, r);
			if (c == null) return; // chưa có chỗ: thử lại sau
			if (id.equals("minecraft:phantom")) c = c.add(0, 12, 0);
			else if (id.equals("minecraft:ghast")) c = c.add(0, 8, 0);
			hang.remove(o);
			if (sinh(s, p, w, m, c, muc)) quai.put(m.getUUID(), new Con(m, id, vien));
			else if (!vien) p.tong--;
		}
	}

	/** Ô cuối cùng trong hàng mà loài đó chưa đủ trần cùng lúc, -1 nếu không có. */
	private static int choTha(List<String> hang) {
		for (int i = hang.size() - 1; i >= 0; i--) if (!dayTran(hang.get(i))) return i;
		return -1;
	}

	/** Cả phiên raid đang có đủ số con sống của loài này: đợt này, con sót, con được gọi thêm, boss. */
	static boolean dayTran(String id) {
		Integer tran = CauHinh.tranLoai.get(id);
		return tran != null && dangSong(id) >= tran;
	}

	static int dangSong(String id) {
		int n = Chan.demKeo(id) + (bossMod != null && BeQuai.ma(bossMod).equals(id) ? 1 : 0);
		for (Map<UUID, Con> m : List.of(quai, sot)) for (Con c : m.values()) if (c.id.equals(id)) n++;
		return n;
	}

	/** Bị gỡ nạp theo chunk chứ không phải chết hay bị xoá: còn nằm trên đĩa, có thể trở lại. */
	private static boolean goTam(Entity e) {
		return e.isRemoved() && e.getRemovalReason() != null && e.getRemovalReason().shouldSave();
	}

	/** Chunk nạp lại đúng con đang có trong sổ: nhận nó, giữ máu và chỗ đứng. Coi là đồ mồ côi rồi thả con mới thì mỗi lần người chơi chết là cả bầy đầy máu lại. */
	static boolean nhanLai(Entity e) {
		if (!(e instanceof Mob m) || !Chan.cuaRaid(e)) return false;
		if (bossMod != null && bossMod.getUUID().equals(m.getUUID())) {
			bossMod = m;
			Chan.song.add(m.getUUID());
			khongPhaKhoi(m);
			vienBossMod();
			return true;
		}
		for (Map<UUID, Con> ds : List.of(quai, sot)) {
			Con c = ds.get(m.getUUID());
			if (c == null) continue;
			c.m = m;
			c.cho = 0;
			Chan.song.add(m.getUUID());
			khongPhaKhoi(m);
			return true;
		}
		return false;
	}

	/** Goal không được lưu theo quái nên nạp lại phải gỡ lại. */
	private static void khongPhaKhoi(Mob m) {
		m.getGoalSelector().removeAllGoals(g -> {
			String t = g.getClass().getSimpleName();
			return t.contains("TakeBlock") || t.contains("LeaveBlock");
		});
	}

	/** Trang bị, chỉ số, tag rồi thả vào thế giới. Không qua NaturalSpawner nên mod quai không xếp hạng. */
	private static boolean sinh(MinecraftServer s, Phien p, ServerLevel w, Mob m, Vec3 c, ServerPlayer muc) {
		m.setPos(c);
		m.setYRot(r.nextFloat() * 360);
		m.addTag(Chan.THE);
		m.addTag(Chan.THE + "." + p.so + "." + p.dot);
		m.addTag("SRG.Spawn"); // datapack redstone-golem thấy ravager lạ là gọi thêm golem phá nhà, giết dân làng
		Chan.song.add(m.getUUID());
		Entity cu = Chan.tac(m); // đồ sinh kèm (gà cưỡi, lính đi theo) cũng là của raid
		try {
			m.finalizeSpawn(w, w.getCurrentDifficultyAt(m.blockPosition()), EntitySpawnReason.EVENT, null);
		} finally {
			Chan.xong(cu);
		}
		m.setPersistenceRequired();
		m.setCanPickUpLoot(false);
		double giap = heGiap(s);
		double mau = heMau(p.so, p.dot, so.tiLe, giap) * CauHinh.heSoMau;
		double toc = 0;
		if (p.luat.equals("nhanh")) {
			mau *= 0.65;
			toc = 0.3;
		} else if (p.luat.equals("trau")) {
			mau *= 1.3;
			toc = -0.1;
		}
		chiSo(m, Attributes.MAX_HEALTH, "mau", mau - 1, Operation.ADD_MULTIPLIED_TOTAL);
		chiSo(m, Attributes.ATTACK_DAMAGE, "don", heSatThuong(p.so, p.dot, so.tiLe, giap) * CauHinh.heSoSatThuong - 1, Operation.ADD_MULTIPLIED_BASE);
		chiSo(m, Attributes.MOVEMENT_SPEED, "toc", toc, Operation.ADD_MULTIPLIED_BASE);
		var tam = m.getAttribute(Attributes.FOLLOW_RANGE);
		if (tam != null) tam.setBaseValue(Math.max(64, tam.getBaseValue()));
		var vien = m.getAttribute(Attributes.SPAWN_REINFORCEMENTS_CHANCE); // zombie gọi thêm thì con mới lọt khỏi sổ raid
		if (vien != null) vien.setBaseValue(0);
		if (m instanceof AbstractPiglin x) x.setImmuneToZombification(true);
		if (m instanceof Hoglin x) x.setImmuneToZombification(true);
		if (m instanceof Raider x) x.setCanJoinRaid(false);
		if (m instanceof Warden) m.getBrain().setMemoryWithExpiry(MemoryModuleType.DIG_COOLDOWN, Unit.INSTANCE, TRAN_GIO);
		khongPhaKhoi(m);
		m.setHealth(m.getMaxHealth());
		nham(m, muc);
		return w.addFreshEntity(m);
	}

	private static void chiSo(Mob m, Holder<Attribute> a, String ma, double v, Operation phep) {
		var x = m.getAttribute(a);
		if (x != null && v != 0) x.addOrReplacePermanentModifier(new AttributeModifier(Identifier.fromNamespaceAndPath("dqraid", ma), v, phep));
	}

	private static void nham(Mob m, ServerPlayer p) {
		if (p.isCreative()) return;
		m.setTarget(p);
		if (m instanceof AbstractPiglin || m instanceof Hoglin) m.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, p);
		if (m instanceof Warden w) w.increaseAngerAt(p, 150, false);
	}

	private static void moiGiay(MinecraftServer s, Phien p) {
		List<ServerPlayer> ds = trongTran(s);
		if (p.dauTruong) {
			// sân cố định, không đi theo người
		} else if (ds.isEmpty()) {
			if (!p.oNha) datCho(p, nhomDong(online(s)));
		} else datCho(p, ds);
		ServerLevel w = san(s, p.chieu);
		if (w == null) return;
		ds.forEach(suc::thay);
		List<ServerPlayer> song = ds.stream().filter(x -> x.isAlive() && !x.isCreative() && !Guc.dangGuc(x) && !suc.dangChe(x)).toList();
		for (ServerPlayer x : ds) nguoi(p, x).coMat++;
		quet(p, quai, w, song, true);
		quet(p, sot, w, song, false);
		if (bossMod != null && !bossMod.isRemoved() && !song.isEmpty() && bossMod.getTarget() == null) nham(bossMod, song.getFirst());
		vienBossMod();
		if (p.trum != null && !p.trum.canGoi) {
			if (bossDq != null && bossDq.than() != null) {
				thanDq = bossDq.than();
				p.trum.tyLeMau = bossDq.mau() / bossDq.mauToiDa();
			}
			if (bossMod != null) p.trum.tyLeMau = bossMod.getHealth() / bossMod.getMaxHealth();
		}
		if (p.luat.equals("suong") && p.tuoi % 600 == 0) for (ServerPlayer x : song) x.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 140, 0));
		// vài con cuối phát sáng cho dễ tìm
		if (p.hang.isEmpty() && canGiet(p.tong) - p.daGiet <= 4) for (Con c : quai.values()) c.m.setGlowingTag(true);
		veThanh(s, p);
		if (p.tuoi % 100 == 0) luu();
	}

	/** Bỏ con đã mất, dời con kẹt hoặc ở quá xa. */
	private static void quet(Phien p, Map<UUID, Con> ds, ServerLevel w, List<ServerPlayer> nguoi, boolean hienTai) {
		for (Con c : List.copyOf(ds.values())) { // chép ra: xoá slime đang chết là nó tách con, doiXac sửa sổ
			Mob m = c.m;
			if (m.isRemoved() || m.level() != w) {
				if (goTam(m) && (nguoi.isEmpty() || ++c.cho <= CauHinh.doiNapLai)) continue; // có người trong sân mà mãi không nạp lại thì mới thả con khác
				ds.remove(m.getUUID());
				Chan.song.remove(m.getUUID());
				if (!m.isRemoved()) m.discard();
				boolean hong = m.entityTags().contains(HONG); // ném lỗi giữa lúc chết thì khiChet không được gọi: tính ở đây
				if (!hienTai || c.vien || m.isDeadOrDying() && !hong) continue;
				if (hong || m.getRemovalReason() == Entity.RemovalReason.DISCARDED && c.id.contains("creeper")) p.daGiet++; // bị bỏ vì lỗi, hoặc tự nổ: coi như xong đời
				else p.hang.add(c.id); // biến mất không phải do bị hạ: thả lại
				continue;
			}
			c.cho = 0;
			if (nguoi.isEmpty()) continue;
			ServerPlayer gan = nguoi.stream().min(java.util.Comparator.comparingDouble(x -> x.distanceToSqr(m))).orElseThrow();
			double d = m.distanceTo(gan);
			LivingEntity muc = m.getTarget();
			if (muc == null || !muc.isAlive() || muc instanceof ServerPlayer x && x.isCreative()) nham(m, gan);
			c.xa = d > 56 || m.isInWall() || m.getY() < w.getMinY() ? c.xa + 1 : 0;
			c.dung = d > 20 && m.position().distanceTo(c.cu) < 1 && !m.hasLineOfSight(gan) ? c.dung + 1 : 0;
			c.cu = m.position();
			if (c.xa < 15 && c.dung < 25) continue;
			Vec3 moi = Canh.tim(w, gan, nguoi, m.getType(), r);
			if (moi == null) continue;
			m.stopRiding();
			m.teleportTo(moi.x, moi.y, moi.z);
			nham(m, gan);
			c.xa = c.dung = 0;
		}
	}

	private static void goiBoss(MinecraftServer s, Phien p, Trum t) {
		ServerLevel w = san(s, p.chieu);
		List<ServerPlayer> ds = conDung(s).stream().filter(x -> x.isAlive() && !x.isCreative()).toList();
		if (w == null || ds.isEmpty()) return;
		if (t.ma.equals(BeQuai.WARDEN) && nguoiXetWarden(s) < CauHinh.wardenTuNguoi) chonBoss(t, p, soNguoi(s));
		ServerPlayer muc = ds.get(r.nextInt(ds.size()));
		double mau = (p.so == 1 ? 0.55 : p.so == 2 ? 0.7 : p.so == 3 ? 0.85 : Math.min(1.6, 1 + 0.05 * (p.so - 4))) * Math.clamp(Math.sqrt(so.tiLe), 0.9, 1.3) * CauHinh.heSoMau * (t.som ? 0.75 : 1);
		double st = (p.so == 1 ? 0.7 : p.so == 2 ? 0.8 : p.so == 3 ? 0.9 : 1) * CauHinh.heSoSatThuong * (t.som ? 0.9 : 1);
		double toc = t.som ? 0.8 : 1;
		if (t.mod) {
			EntityType<?> loai = BuiltInRegistries.ENTITY_TYPE.getOptional(Identifier.parse(t.ma)).orElse(null);
			Entity e = loai == null ? null : loai.create(w, EntitySpawnReason.EVENT);
			if (!(e instanceof Mob m)) {
				p.trum = null;
				return;
			}
			Vec3 c = Canh.tim(w, muc, ds, loai, r);
			if (c == null || !sinh(s, p, w, m, c, muc)) return;
			m.addTag("dqraid.boss");
			m.setCustomName(Component.literal("☠ Trùm Raid: ").append(loai.getDescription()).withStyle(ChatFormatting.BOLD, ChatFormatting.YELLOW));
			m.setCustomNameVisible(true);
			chiSo(m, Attributes.MOVEMENT_SPEED, "toc", toc - 1, Operation.ADD_MULTIPLIED_BASE);
			m.setHealth(Math.max(1, m.getMaxHealth() * t.tyLeMau));
			bossMod = m;
			bossCho = 0;
			vienBossMod();
		} else {
			Vec3 c = Canh.tim(w, muc, ds, EntityTypes.HOGLIN, r); // chừa chỗ rộng cho thân to
			if (c == null) return;
			if (t.ma.equals("loi_dieu")) c = c.add(0, 7, 0);
			bossDq = RaidApi.goi(t.ma, w, c, mau, st, toc, "dqraid.boss", suc);
			if (bossDq == null) {
				p.trum = null;
				return;
			}
			thanDq = bossDq.than();
			if (thanDq != null) Chan.song.add(thanDq.getUUID());
			if (t.tyLeMau < 1) bossDq.datTyLeMau(t.tyLeMau);
		}
		t.canGoi = false;
		t.daRa = true;
		ghiTrum(p.so, t.ma);
		am(s, SoundEvents.WITHER_SPAWN, 1);
		Component ten = t.mod ? bossMod.getType().getDescription().copy().withStyle(ChatFormatting.BOLD, ChatFormatting.YELLOW)
			: Component.literal(bossDq.ten()).withStyle(ChatFormatting.BOLD).withColor(bossDq.mauChu());
		String duoi = " đã nhập cuộc! Còn " + conBoss(p) / 1200 + " phút để hạ nó.";
		for (ServerPlayer x : online(s)) x.sendSystemMessage(hien("☠ BOSS ", ChatFormatting.LIGHT_PURPLE).append(ten).append(duoi), false);
		DqRaid.LOG.info("[Raid] ☠ BOSS {}{}", ten.getString(), duoi);
		tieuDe(s, ten, "☠ Trùm raid đã nhập cuộc");
		luu();
	}

	static String tenBoss(Phien p) {
		if (bossDq != null) return bossDq.ten();
		if (bossMod != null) return bossMod.getName().getString();
		return p.trum == null ? "" : p.trum.ma;
	}

	private static void haBoss(MinecraftServer s, Phien p, Map<UUID, Float> gop) {
		gop.forEach((u, st) -> {
			Nguoi n = p.nguoi.get(u.toString());
			if (n != null) n.don += st;
		});
		Mob m = bossMod; // boss của mod khác: thưởng kinh nghiệm ở đây, boss dqboss tự lo
		if (m != null) {
			int xp = (int) Math.clamp(m.getMaxHealth() * 8, 800, 5000);
			for (ServerPlayer x : trongTran(s)) x.giveExperiencePoints(xp);
			noi(s, "Hạ gục trùm raid! Mỗi người +" + xp + " kinh nghiệm.", ChatFormatting.GOLD);
		}
		bossDq = null;
		boBossMod();
		p.trum = null;
		vienHang.clear();
	}

	private static void quaDot(MinecraftServer s, Phien p) {
		List<ServerPlayer> ds = trongTran(s);
		long mat = p.tuoi - p.dotTu;
		int nguoi = soNguoi(s);
		// đánh nhanh thì tăng sức mạnh, chết nhiều thì hạ bớt
		if (mat < 0.6 * (600 + 60L * p.tong)) {
			so.tiLe = Math.min(1.8, so.tiLe + 0.12);
			if (p.dot <= 2) p.somKe = true;
		}
		if (p.chetDot >= Math.max(2, nguoi)) so.tiLe = Math.max(0.75, so.tiLe - 0.1);
		if (p.dot % 3 == 0) for (ServerPlayer x : ds) if (x.isAlive()) Thuong.tiepTe(x, p.dot);
		int con = 0, rut = 0;
		List<Con> bo = new ArrayList<>();
		for (Con c : quai.values()) {
			if (BeQuai.nguyHiem(c.id) || c.m.isRemoved()) { // con dữ mà ở lại thì dồn với con của đợt sau; con đang nằm trong chunk gỡ nạp thì khỏi giữ
				bo.add(c);
				if (!c.m.isRemoved()) rut++;
				continue;
			}
			suyYeu(c.m);
			sot.put(c.m.getUUID(), c);
			con++;
		}
		quai.clear();
		// quái sót dồn lại quá nhiều thì con cũ nhất rút lui, chừa chỗ cho đợt mới
		for (var i = sot.values().iterator(); sot.size() > tranSong(nguoi) / 3 && i.hasNext();) {
			bo.add(i.next());
			i.remove();
		}
		for (Con c : bo) { // sau khi đã ra khỏi sổ: xoá có thể gọi doiXac
			Chan.song.remove(c.m.getUUID());
			c.m.discard();
		}
		rut += Chan.boKeo();
		String duoi = rut > 0 ? " " + rut + " con dữ nhất rút lui." : "";
		if (con > 0) noi(s, "Qua đợt " + p.dot + "! " + con + " con sót lại mất 75 % máu và lả đi." + duoi, ChatFormatting.GREEN);
		else noi(s, "Sạch bóng đợt " + p.dot + "!" + duoi, ChatFormatting.GREEN);
		dotMoi(s, p);
	}

	/** Quái sót: mất 75 % máu tối đa (còn nhiều nhất 25 %) và suy yếu toàn bộ. */
	static void suyYeu(Mob m) {
		m.setHealth(Math.max(1, Math.min(m.getHealth() - 0.75f * m.getMaxHealth(), m.getMaxHealth() * 0.25f)));
		if (!(m instanceof net.minecraft.world.entity.monster.Creeper)) { // creeper nổ ra mây mang hiệu ứng của nó, thành Yếu và Chậm vĩnh viễn cho người chơi
			m.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, MobEffectInstance.INFINITE_DURATION, 1));
			m.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, MobEffectInstance.INFINITE_DURATION, 1));
		}
		m.setGlowingTag(true);
	}

	/** dqtoiuu (ChanSap) gắn cho con bị bỏ vì ném lỗi giữa tick. */
	private static final String HONG = "dq.hong";
	private static final String BOSS_LOI = "Boss bị lỗi nên biến mất, coi như xong. Đánh nốt quái là qua đợt."; // không gọi lại: đúng con đó thì lỗi tiếp
	/** Thân boss dqboss lần cuối còn thấy: trận xong thì RaidApi.Boss không còn giữ, mà cần biết nó mất vì lỗi hay vì lệnh. */
	private static @Nullable Mob thanDq;

	static @Nullable String boQua() {
		Phien p = so.phien;
		if (p == null || !p.gd.equals("DANH") || may == null) return "Không có đợt nào đang đánh.";
		tanBoss();
		p.trum = null;
		p.hang.clear();
		p.daGiet = p.tong;
		quaDot(may, p);
		return null;
	}

	// ---------- Sự kiện ----------
	static void khiChet(LivingEntity e, DamageSource s) {
		Phien p = so.phien;
		if (p == null || !p.gd.equals("DANH") || may == null) return;
		Entity ke = s.getEntity();
		if (ke instanceof OwnableEntity o && o.getOwner() instanceof ServerPlayer x) ke = x;
		if (e instanceof ServerPlayer x) {
			if (trongTran(may).contains(x)) {
				nguoi(p, x).chet++;
				p.chetDot++;
				suc.chet(x);
			}
			return;
		}
		if (e == bossMod) {
			Chan.song.remove(e.getUUID());
			haBoss(may, p, ke instanceof ServerPlayer x ? Map.of(x.getUUID(), e.getMaxHealth()) : Map.of());
			return;
		}
		Con c = quai.remove(e.getUUID());
		if (c != null && !c.vien) p.daGiet++;
		if (c == null) c = sot.remove(e.getUUID());
		if (c == null) return;
		Chan.song.remove(e.getUUID());
		if (ke instanceof ServerPlayer x && e.level() instanceof ServerLevel w) {
			Nguoi n = nguoi(p, x);
			n.ha++;
			n.trung++; // chết ngay một đòn thì sauDon không được gọi
			Thuong.haQuai(x, w, c.m, p.so, p.dot);
		}
	}

	/** Đánh mà không kết liễu cũng được tính công. */
	static void sauDon(LivingEntity e, DamageSource s, float nhan, boolean do_) {
		Phien p = so.phien;
		if (p == null || !p.gd.equals("DANH") || may == null || nhan <= 0 && !do_) return;
		if (e instanceof ServerPlayer x) {
			if ((Chan.cam(s.getEntity()) || Chan.cam(s.getDirectEntity())) && trongTran(may).contains(x)) nguoi(p, x).biTrung++;
		} else if (s.getEntity() instanceof ServerPlayer x && (quai.containsKey(e.getUUID()) || sot.containsKey(e.getUUID()) || e == bossMod || bossDq != null && e == bossDq.than())) {
			Nguoi n = nguoi(p, x);
			n.trung++;
			if (nhan > 0 && (bossDq == null || e != bossDq.than())) n.don += Math.min(nhan, e.getMaxHealth()); // sát thương lên boss dqboss cộng lúc hạ
		}
	}

	/** Quái raid hoá con khác (zombie ngâm nước...): con mới thay chỗ. */
	static void doiXac(Mob cu, Mob moi) {
		for (Map<UUID, Con> ds : List.of(quai, sot)) {
			Con c = ds.remove(cu.getUUID());
			if (c == null) continue;
			if (!(moi instanceof net.minecraft.world.entity.monster.Enemy)) { // zombie dân làng được chữa: thành dân làng thật, coi như đã hạ
				for (String t : List.copyOf(moi.entityTags())) if (t.startsWith(Chan.THE)) moi.removeTag(t);
				Chan.song.remove(cu.getUUID());
				Chan.song.remove(moi.getUUID());
				Chan.huy.remove(moi);
				if (ds == quai && !c.vien && so.phien != null) so.phien.daGiet++;
				return;
			}
			moi.addTag(Chan.THE);
			Chan.song.add(moi.getUUID());
			Chan.huy.remove(moi);
			Chan.song.remove(cu.getUUID());
			c.m = moi;
			ds.put(moi.getUUID(), c);
			return;
		}
	}

	private static Nguoi nguoi(Phien p, ServerPlayer x) {
		Nguoi n = p.nguoi.computeIfAbsent(x.getStringUUID(), k -> new Nguoi());
		n.ten = x.getGameProfile().name();
		return n;
	}

	// ---------- Chữ, tiếng, thanh ----------
	static MutableComponent hien(String t, ChatFormatting mau) {
		return Component.literal(t).withStyle(x -> x.withColor(mau).withInsertion("qt:hien"));
	}

	static void noi(MinecraftServer s, String t, ChatFormatting mau) {
		for (ServerPlayer p : online(s)) p.sendSystemMessage(hien(t, mau), false);
		DqRaid.LOG.info("[Raid] {}", t);
	}

	private static void tieuDe(MinecraftServer s, Component lon, String nho) {
		for (ServerPlayer p : online(s)) {
			if (p.connection == null) continue;
			p.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal(nho)));
			p.connection.send(new ClientboundSetTitleTextPacket(lon));
		}
	}

	static void am(MinecraftServer s, SoundEvent a, float cao) {
		for (ServerPlayer p : online(s)) p.level().playSound(null, p.blockPosition(), a, SoundSource.HOSTILE, 4, cao);
	}

	private static void bao(MinecraftServer s, String ngan, String dai) {
		noi(s, "⚔ " + dai, ChatFormatting.RED);
		tieuDe(s, Component.literal("RAID: " + ngan).withStyle(ChatFormatting.RED), dai);
		am(s, SoundEvents.RAID_HORN.value(), 1);
	}

	private static String gio(long tick) {
		long g = Math.max(0, tick) / 20;
		return String.format("%d:%02d", g / 60, g % 60);
	}

	private static void veThanh(MinecraftServer s, Phien p) {
		int con = Math.max(0, canGiet(p.tong) - p.daGiet);
		String duoi = p.trum != null && !p.trum.canGoi ? "  |  boss còn " + gio(conBoss(p)) : "  |  còn " + gio(p.han - p.tuoi);
		thanh.setName(Component.literal("Đợt " + p.dot + " • " + tenDot(p) + "  |  cần hạ " + con + duoi));
		thanh.setProgress(Math.clamp(1f - (float) p.daGiet / Math.max(1, canGiet(p.tong)), 0, 1));
		List<ServerPlayer> ds = trongTran(s);
		for (ServerPlayer x : List.copyOf(thanh.getPlayers())) if (!ds.contains(x)) thanh.removePlayer(x);
		for (ServerPlayer x : ds) if (x.connection != null) thanh.addPlayer(x);
		if (bossMod == null || bossMod.isRemoved() || bossMod instanceof WitherBoss) { // Wither có sẵn thanh máu của game
			thanhBoss.removeAllPlayers();
			return;
		}
		thanhBoss.setName(bossMod.getName());
		thanhBoss.setProgress(Math.clamp(bossMod.getHealth() / bossMod.getMaxHealth(), 0, 1));
		for (ServerPlayer x : List.copyOf(thanhBoss.getPlayers())) if (!ds.contains(x)) thanhBoss.removePlayer(x);
		for (ServerPlayer x : ds) if (x.connection != null) thanhBoss.addPlayer(x);
	}

	// ---------- Trang quản trị ----------
	static JsonObject trangThai(MinecraftServer s, @Nullable String loi) {
		Phien p = so.phien;
		boolean danh = p != null && p.gd.equals("DANH");
		long ngay = ngayNay(s);
		JsonObject o = new JsonObject();
		o.addProperty("ok", loi == null);
		if (loi != null) o.addProperty("loi", loi);
		o.addProperty("dangCo", p != null);
		o.addProperty("so", p != null && p.so == 0 ? so.soRaid + 1 : p != null ? p.so : so.soRaid);
		o.addProperty("dot", danh ? p.dot : 0);
		o.addProperty("tenDot", danh ? tenDot(p) : p == null ? "" : p.gd.equals("BAO") ? "Đang đếm ngược" : "Chờ người về nhà");
		o.addProperty("conQuai", danh ? quai.size() + p.hang.size() : 0);
		o.addProperty("tongQuai", danh ? p.tong : 0);
		if (danh && p.trum != null && !p.trum.canGoi) {
			float max = bossMod != null ? bossMod.getMaxHealth() : bossDq != null ? bossDq.mauToiDa() : 1;
			JsonObject b = new JsonObject();
			b.addProperty("ten", tenBoss(p));
			b.addProperty("mau", Math.round(max * p.trum.tyLeMau));
			b.addProperty("mauToiDa", Math.round(max));
			b.addProperty("conGiay", conBoss(p) / 20);
			o.add("boss", b);
		} else o.add("boss", JsonNull.INSTANCE);
		o.addProperty("daGiay", danh ? p.tuoi / 20 : 0);
		o.addProperty("hanGiay", danh ? p.han / 20 : 0);
		JsonArray ds = new JsonArray();
		if (p != null) p.nguoi.values().forEach(n -> {
			JsonObject x = new JsonObject();
			x.addProperty("ten", n.ten);
			x.addProperty("ha", n.ha);
			x.addProperty("chet", n.chet);
			ds.add(x);
		});
		o.add("nguoi", ds);
		o.addProperty("ngayNay", ngay);
		o.addProperty("ngayKe", Chuong.bat() ? Chuong.ngayKe(s) : (Math.max(so.kXong, (ngay - 1) / CauHinh.chuKy) + 1) * CauHinh.chuKy);
		o.addProperty("chuong", Chuong.hienTai().name());
		o.addProperty("dauTruong", p != null ? p.dauTruong : DauTruong.dungDuoc());
		o.addProperty("thamGia", p != null ? p.thamGia.size() : 0);
		if (danh) {
			JsonObject n = new JsonObject();
			n.addProperty("chieu", p.chieu);
			n.addProperty("x", Math.round(p.x));
			n.addProperty("y", Math.round(p.y));
			n.addProperty("z", Math.round(p.z));
			o.add("noi", n);
		} else o.add("noi", JsonNull.INSTANCE);
		return o;
	}
}
