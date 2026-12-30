package dqduan;

import com.google.gson.JsonParser;
import dqchung.CongTac;
import dqchung.Discord;
import dqchung.Khoi;
import dqchung.LenhChoi;
import dqchung.Man;
import dqchung.ManHinh;
import dqchung.Nut;
import dqchung.SoDo;
import dqchung.SuKien;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.DisplayInfo;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.jspecify.annotations.Nullable;

/** Phím G (màn "viec"): ba thẻ, năm nút, màn Của tôi, ba dòng lúc vào và Có gì mới. Chỉ tính khi có người mở hoặc vào game. */
final class Viec {
	/** Bản server đang chạy; đổi số này thì màn Có gì mới hiện lại một lần. */
	static final String BAN = "1.2.0";
	/** Tối đa 6 dòng: người không có mod client nhận cả khối trong chat, dài hơn là dòng đầu trôi mất. */
	static final List<String> CO_GI_MOI = List.of(
		"Mới: hết máu là gục 60 giây, bạn tới nhìn vào, giữ chuột phải 2 giây là đỡ dậy. Máy ảnh phim, tượng mang skin bạn bè, thuyền 6 người, đèn đeo hông, lửa trại hồi máu. Biển ghi [Area] 12, dòng dưới ghi tên là đặt tên khu nhà. Giao thừa có pháo hoa.",
		"Tay không chuột phải lên bậc thang để ngồi. Rê chuột vào món, bấm Y: rương có món đó sáng lên. /skin <tên Minecraft>: đổi ngoại hình. Bấm G: giờ làm gì, rủ bạn, tới bạn. /nha: về nhà. Quay lại: về chỗ vừa rời hoặc chết, 1 lần, 15 phút.",
		"Vắng người hoặc treo máy ban ngày thì trời đứng yên. Đánh quái một chỗ lâu thì hết đồ hiếm, đổi chỗ là có.",
		"Bảng Dự Án ở căn cứ: góp đồ lấy thưởng, đã góp không lấy lại được. Raid: ai rung chuông mới đánh.",
		"Máy farm đủ 9, Nhà sách bán đủ phép (trừ phép boss): tới bằng Cột dịch chuyển, gạt cần để bật, đi nhớ tắt. Đũa xây: bảng Y, ghim End, huỷ chọn Home, bảng khối ]. Cưỡi rồng: chiêu ở phím ; và '.",
		"Rương sắt, vàng, kim cương, netherite: Shift + chuột phải vào rương cũ là nâng cấp. Chuột giữa xếp túi. Đào quặng giữ Shift: vỡ cả mạch, đồ và XP gom về khối đầu. Boss: chọn 1 trong 3 sách. Giáp mới: một dòng tốt.");
	private static final long HAN_RU = 5 * 60_000L;
	/** Chơi chưa tới 10 phút (tính bằng tick) thì còn là người mới. */
	static final int MOI_CHOI = 10 * 60 * 20;
	/** Trọn bộ giáp sắt là 15; dưới mức này thì chưa mời đi raid. */
	static final int GIAP_RAID = 12;

	/** Một thẻ: chữ, biểu tượng, nút. */
	record The(String chu, String mon, List<Nut> nut) {}

	/** Lời chào đang đợi: tick sẽ gửi, lần trước thấy người này (0 = sổ chưa có). */
	private record Hen(int tick, long truoc) {}

	/** Nút Đường Xuyên Đêm làm được trong 10 phút, theo thứ tự (res/viec10phut.json). */
	static final List<String> NHANH = new ArrayList<>();
	private static final Map<UUID, Hen> HEN = new HashMap<>();
	private static final Map<UUID, Long> LAN_RU = new HashMap<>();
	private static final Map<UUID, String> XEM_BOSS = new HashMap<>();
	/** Bộ tự kiểm thay: người giả không nằm trong danh sách người chơi, máy thử không có webhook. */
	static Function<MinecraftServer, List<ServerPlayer>> dsNguoi = s -> s.getPlayerList().getPlayers();
	static BooleanSupplier coDiscord = Discord::san;
	static Consumer<ServerPlayer> chuong = p -> p.connection.send(new ClientboundSoundPacket(SoundEvents.NOTE_BLOCK_BELL, SoundSource.PLAYERS, p.getX(), p.getY(), p.getZ(), 0.8f, 1, 0));

	private Viec() {}

	static void mo() {
		NHANH.clear();
		HEN.clear();
		LAN_RU.clear();
		XEM_BOSS.clear();
		try (var r = new InputStreamReader(Viec.class.getResourceAsStream("/viec10phut.json"), StandardCharsets.UTF_8)) {
			for (var e : JsonParser.parseReader(r).getAsJsonObject().getAsJsonObject("nut").entrySet()) if (e.getValue().getAsBoolean()) NHANH.add(e.getKey());
		} catch (Exception e) {
			DqDuan.LOG.error("[Viec] khong doc duoc viec10phut.json: {}", e.toString());
		}
	}

	// ---------- Dữ liệu ----------
	private static @Nullable AdvancementHolder nutHd(MinecraftServer s, String ten) {
		return s.getAdvancements().get(Identifier.fromNamespaceAndPath("dqhd", ten));
	}

	/** Tên boss lấy từ nút "boss_<mã>" trong cây Đường Xuyên Đêm; boss dữ liệu không có nút thì hỏi mod boss. */
	static String tenBoss(String ma) {
		if (DqDuan.may == null) return ma;
		var a = nutHd(DqDuan.may, "boss_" + ma);
		String ten = a == null ? null : a.value().display().map(x -> x.title().getString()).orElse(null);
		if (ten != null) return ten;
		var tt = dqboss.BossApi.thongTin(ma);
		return tt == null ? ma : tt.ten();
	}

	static boolean daHa(String ma, ServerPlayer p) {
		// sổ dự án chỉ ghi người đủ công; người chỉ chém nhát cuối thì mod boss vẫn nhớ là đã hạ
		return So.d.daHa.getOrDefault(ma, java.util.Set.of()).contains(p.getUUID().toString()) || dqboss.BossApi.daHa(ma, p.getUUID());
	}

	private static List<ServerPlayer> banBe(ServerPlayer p) {
		return dsNguoi.apply(p.level().getServer()).stream().filter(x -> x != p && !x.getUUID().equals(p.getUUID()) && !x.isSpectator()).toList();
	}

	/** Thanh chưa đầy có tỷ lệ thấp nhất: 0 góp, 1 tìm, 2 chiến tích, 3 xây; -1 nếu không còn. */
	static int thanhThap() {
		int[][] t = So.thanh();
		int ra = -1;
		double it = 2;
		for (int i = 0; i < 4; i++) {
			if (i == 1 && Tim.BANG.isEmpty()) continue;
			double tl = (double) t[i][0] / Math.max(1, t[i][1]);
			if (tl < 1 && tl < it) {
				it = tl;
				ra = i;
			}
		}
		return ra;
	}

	/** Loại góp đang ít nhất. */
	private static int loaiThap() {
		int ra = 0;
		for (int i = 1; i < So.LOAI.length; i++) if (So.d.gop.getOrDefault(So.LOAI[i], 0) < So.d.gop.getOrDefault(So.LOAI[ra], 0)) ra = i;
		return ra;
	}

	private static final String[] TEN_THANH = {"Góp đồ", "Tìm công trình", "Chiến tích", "Xây"};
	private static final String[] MON_THANH = {"minecraft:chest", "minecraft:compass", "minecraft:iron_sword", "minecraft:bricks"};
	private static final String[] MON_LOAI = {"minecraft:cobblestone", "minecraft:oak_log", "minecraft:sand", "minecraft:slime_block"};
	private static final String[] CHU_LOAI = {"đá", "khúc gỗ", "cát hoặc kính", "khối slime, ngọc hoặc xương"};
	private static final String[] CACH_LOAI = {"đào đá ngay dưới đất", "chặt cây bằng rìu", "xúc cát ở bãi biển hay sa mạc", "đổi ngọc với dân làng, ép xương và slime thành khối"};

	private static String viecChung(int i) {
		return switch (i) {
			case 0 -> "góp " + CHU_LOAI[loaiThap()] + " vào thùng ở căn cứ";
			case 1 -> "đi tìm công trình mới như làng, hầm, tàu đắm";
			case 2 -> "đánh raid hoặc hạ một boss chưa ai hạ";
			case 3 -> "xây một công trình rồi khánh thành";
			default -> "đi khám phá một nơi mới";
		};
	}

	private static String hoa(String s) {
		return Character.toUpperCase(s.charAt(0)) + s.substring(1);
	}

	// ---------- Ba thẻ ----------
	/** Giáp của người yếu nhất đang chơi (tính cả mình). */
	private static int giapYeu(ServerPlayer p) {
		return banBe(p).stream().mapToInt(ServerPlayer::getArmorValue).reduce(p.getArmorValue(), Math::min);
	}

	private static boolean chuongSang() {
		return SuKien.trangThaiRaid() == SuKien.TrangThaiRaid.SANG;
	}

	/**
	 * Chuông sáng tới khi có người rung, nên nó có thẻ riêng: chiếm luôn thẻ Cùng nhau thì cả tuần không ai thấy gợi ý boss hay công trình.
	 * Có người chưa đủ giáp thì null, màn hình chỉ thêm một dòng nhắc ở cuối.
	 */
	static @Nullable The raid(ServerPlayer p) {
		if (!chuongSang() || giapYeu(p) < GIAP_RAID) return null;
		return new The("Chuông đang sáng! Về rung chuông để đánh raid.", "minecraft:bell", List.of(new Nut("cancu", "Tới căn cứ để rung")));
	}

	static The cungNhau(ServerPlayer p) {
		List<ServerPlayer> ban = banBe(p);
		for (ServerPlayer b : ban) {
			int giap = Math.min(p.getArmorValue(), b.getArmorValue()); // tính theo người yếu giáp hơn
			for (String ma : Cau.bossMa()) {
				if (giap >= Cau.giapCan(ma) && !daHa(ma, b))
					return new The("Rủ " + b.getGameProfile().name() + " đánh " + tenBoss(ma) + ": bạn ấy chưa hạ nó lần nào.", "minecraft:iron_sword", List.of(new Nut("goi:" + ma, "Xem cách gọi")));
			}
		}
		int yeu = giapYeu(p);
		var ct = CongTac.bat("g2") ? Tim.ganNhat(p, yeu) : null;
		if (ct != null) {
			Tim.Ct b = Tim.BANG.get(ct.getKey());
			So.Thay t = ct.getValue();
			long xa = Math.max(10, Math.round(Math.hypot(t.x - p.getX(), t.z - p.getZ()) / 10) * 10);
			String cap = b.cap() < Tim.capTen.size() ? " (" + Tim.capTen.get(b.cap()) + ")" : "";
			return new The("Có " + b.ten() + cap + " chưa ai vào: cách " + xa + " khối, hướng " + Tim.huong(t.x - p.getX(), t.z - p.getZ()) + Tim.sau(b, t) + (ban.isEmpty() ? ". Tới xem thử nhé!" : ". Đi cùng nhau nhé!"), "minecraft:map", List.of());
		}
		int i = CongTac.bat("g2") ? thanhThap() : -1;
		if (ban.isEmpty()) return new The(hoa(viecChung(i)) + ".", i < 0 ? "minecraft:compass" : MON_THANH[i], List.of());
		ServerPlayer b = ban.getFirst();
		return new The("Cùng " + b.getGameProfile().name() + " " + viecChung(i) + ".", i < 0 ? "minecraft:compass" : MON_THANH[i], List.of(new Nut("toi:" + b.getUUID(), "Tới bạn")));
	}

	private static boolean xong(ServerPlayer p, AdvancementHolder a) {
		return p.getAdvancements().getOrStartProgress(a).isDone();
	}

	/** Nút Đường Xuyên Đêm đầu tiên chưa xong, nút cha đã xong, và làm được trong 10 phút. */
	static The motMinh(ServerPlayer p) {
		MinecraftServer s = p.level().getServer();
		for (String ten : NHANH) {
			AdvancementHolder a = nutHd(s, ten);
			if (a == null || xong(p, a)) continue;
			var cha = a.value().parent().map(x -> s.getAdvancements().get(x));
			if (cha.isPresent() && !xong(p, cha.get())) continue;
			DisplayInfo d = a.value().display().orElse(null);
			if (d != null) return new The(d.title().getString() + ". " + d.description().getString(), "minecraft:clock", List.of());
		}
		int[][] t = So.thanh();
		if (CongTac.bat("g2") && t[0][0] < t[0][1]) {
			int l = loaiThap();
			int so = Math.min(64, t[0][1] - t[0][0]);
			return new The("Góp " + (l == 3 ? Math.max(1, (so + 8) / 9) : so) + " " + CHU_LOAI[l] + " cho Dự án.", MON_LOAI[l], List.of());
		}
		return new The("Đi khám phá một nơi mới.", "minecraft:compass", List.of());
	}

	static @Nullable The duAn() {
		int i = thanhThap();
		if (i < 0 || !CongTac.bat("g2")) return null;
		int[][] t = So.thanh();
		int con = t[i][1] - t[i][0];
		String cach = switch (i) {
			case 0 -> CACH_LOAI[loaiThap()] + " rồi bỏ vào thùng";
			case 1 -> "đi xa nhà, bước vào công trình chưa ai tìm";
			case 2 -> "rung chuông đánh raid, hạ boss mới, hoặc dìu bạn hạ boss";
			default -> "xây gì đó, khánh thành ở Bảng rồi nhờ bạn tới xem";
		};
		return new The("Dự án thiếu nhất: " + TEN_THANH[i] + ", còn " + con + ". Cách nhanh: " + cach + ".", MON_THANH[i], List.of(new Nut("bang", "Xem Bảng")));
	}

	private static void them(Man m, String dau, The t) {
		Khoi k = Khoi.the(dau + t.chu()).mon(t.mon()).mau(dau.startsWith("Cùng") ? "gold" : dau.startsWith("Một") ? "aqua" : "green");
		t.nut().forEach(k::nut);
		m.them(k);
	}

	static void dongNang(Man m) {
		if (Cau.serverNang()) m.them(Khoi.dong("Server đang nặng, máy quái, slime ra ít.").mau("gray"));
		if (Cau.mayNghi()) m.them(Khoi.dong("Máy đang nghỉ.").mau("gray"));
	}

	private static boolean choRu(ServerPlayer p) {
		return System.currentTimeMillis() - LAN_RU.getOrDefault(p.getUUID(), 0L) >= HAN_RU;
	}

	static Man man(ServerPlayer p) {
		Man m = new Man("viec", "Giờ làm gì?");
		if (CongTac.bat("g1.the")) {
			The r = raid(p);
			if (r != null) m.them(Khoi.the(r.chu()).mon(r.mon()).mau("red").nut(r.nut().getFirst()));
			them(m, "Cùng nhau: ", cungNhau(p));
			them(m, "Một mình: ", motMinh(p));
			The d = duAn();
			if (d != null) them(m, "", d);
			if (r == null && chuongSang()) m.them(Khoi.dong("Chuông raid đang sáng. Cả nhóm có giáp sắt rồi hãy rung.").mon("minecraft:bell"));
		}
		dongNang(m);
		m.nut(new Nut("ru", "Rủ", !CongTac.bat("g1.ru") || !choRu(p)))
			.nut("toiban", "Tới bạn")
			.nut(new Nut("venha", "Về nhà", !LenhChoi.co("nha")))
			.nut(new Nut("quaylai", "Quay lại", !LenhChoi.co("dq quaylai") || !Cau.coQuayLai(p)))
			.nut("cuatoi", "Của tôi");
		if (dqkhu.DqKhu.coMan()) m.nut("khu", "Màn Đêm");
		if (dqlinh.DqLinh.coMan(p)) m.nut("linh", "Khí Linh");
		if (dqmaiam.DqMaiAm.coMan(p)) m.nut("maiam", "Mái Ấm");
		if (dqcosu.DqCoSu.coMan(p)) m.nut("cosu", "Cổ Sử");
		if (dqcuudao.DqCuuDao.coMan(p)) m.nut("tuvi", "Tu Vi");
		if (dqdathat.DqDatHat.coMan(p)) m.nut("dathat", "Đất Biết Hát");
		if (dq2nen.So2.coMan()) m.nut("so2", "Sổ Thắp Đêm");
		return m;
	}

	// ---------- Màn hình ----------
	static void dangKy() {
		// dựng màn "viec" qua ManHinh.mo chỉ có ở phím G và /viec: đó là một lượt mở; nút bên trong vẽ lại bằng veLai
		ManHinh.dangKy("viec", (p, n) -> bam(p, "viec", n), p -> {
			SoDo.ghi("moG", p.getUUID(), null);
			return man(p);
		});
		ManHinh.dangKy("toi", (p, n) -> bam(p, "toi", n), p -> {
			Man m = new Man("toi", "Tới bạn");
			List<ServerPlayer> ban = banBe(p);
			if (ban.isEmpty()) m.them(Khoi.dong("Chưa có bạn nào đang chơi. " + (coDiscord.getAsBoolean() ? "Bấm Quay về rồi bấm Rủ để nhắn lên Discord." : "Có bạn vào thì tên hiện ở đây.")));
			ban.forEach(b -> m.them(Khoi.muc(b.getGameProfile().name()).nut("toi:" + b.getUUID(), "Tới")));
			return m.nut("viec", "Quay về");
		});
		ManHinh.dangKy("cuatoi", (p, n) -> bam(p, "cuatoi", n), Viec::cuaToi);
		ManHinh.dangKy("cachgoi", (p, n) -> bam(p, "cachgoi", n), p -> {
			String ma = XEM_BOSS.getOrDefault(p.getUUID(), "moc_tinh");
			Man m = new Man("cachgoi", "Cách gọi " + tenBoss(ma));
			var a = nutHd(p.level().getServer(), "boss_" + ma);
			String chu = a == null ? "" : a.value().display().map(x -> x.description().getString()).orElse("");
			if (chu.isEmpty()) m.them(Khoi.dong("Xem trong Sổ Tay Săn Boss."));
			else for (String c : chu.split("(?<=\\.) ")) m.them(Khoi.dong(c));
			return m.nut("viec", "Quay về");
		});
		ManHinh.dangKy("comoi", (p, n) -> bam(p, "comoi", n), p -> {
			Man m = new Man("comoi", "Có gì mới");
			CO_GI_MOI.forEach(c -> m.them(Khoi.muc(c)));
			return m.nut("viec", "Giờ làm gì?");
		});
	}

	private static Man cuaToi(ServerPlayer p) {
		Man m = new Man("cuatoi", "Của tôi");
		var mau = p.getAttribute(Attributes.MAX_HEALTH);
		var qua = mau == null ? null : mau.getModifier(Identifier.fromNamespaceAndPath("quantri", "boss/tim"));
		m.them(Khoi.dong("Máu tối đa: " + so(p.getMaxHealth() / 2) + " tim" + (qua == null ? "" : " (quà boss: +" + so(qua.amount() / 2) + " tim)")).mon("minecraft:golden_apple"));
		m.them(Khoi.dong("Giáp: " + p.getArmorValue()).mon("minecraft:iron_chestplate"));
		List<String> tat = Cau.bossMa();
		List<String> thieu = tat.stream().filter(x -> !daHa(x, p)).map(Viec::tenBoss).toList();
		m.them(Khoi.thanh("Boss đã hạ " + (tat.size() - thieu.size()) + "/" + tat.size(), tat.isEmpty() ? 0 : (double) (tat.size() - thieu.size()) / tat.size()).mau("gold"));
		if (!thieu.isEmpty()) m.them(Khoi.dong("Còn thiếu: " + String.join(", ", thieu) + "."));
		int bac = Cau.bacCua(p);
		if (bac >= 0) m.them(Khoi.dong("Bậc khó của bạn: " + bac));
		if (LenhChoi.co("dq sach")) m.nut("sach", "Chọn sách");
		if (LenhChoi.co("dq giap")) m.nut("giap", "Đổi dòng giáp");
		return m.nut("viec", "Quay về");
	}

	private static String so(double x) {
		return x == Math.floor(x) ? Long.toString((long) x) : String.format(java.util.Locale.ROOT, "%.1f", x);
	}

	/** Vẽ lại màn phím G mà không tính là một lượt mở. */
	static void veLai(ServerPlayer p) {
		ManHinh.gui(p, man(p));
	}

	/** Một nút bấm ở các màn của phím G (đã qua kiểm của ManHinh; quyền và điều kiện kiểm lại ở từng lệnh). */
	static void bam(ServerPlayer p, String man, String nut) {
		int i = nut.indexOf(':');
		String viec = i < 0 ? nut : nut.substring(0, i);
		String them = i < 0 ? "" : nut.substring(i + 1);
		SoDo.ghi("bam", p.getUUID(), Map.of("man", man, "nut", viec)); // cùng một nút ở thẻ (viec) và ở danh sách (toi) đếm riêng
		switch (viec) {
			case "viec" -> veLai(p);
			case "cancu" -> Cau.toiCanCu(p);
			case "venha" -> lenh(p, "nha");
			case "khu" -> lenh(p, "khu");
			case "linh" -> lenh(p, "linh");
			case "maiam" -> lenh(p, "maiam");
			case "cosu" -> lenh(p, "cosu");
			case "tuvi" -> lenh(p, "tuvi");
			case "dathat" -> lenh(p, "dathat");
			case "so2" -> dq2nen.So2.mo(p);
			case "quaylai" -> lenh(p, "dq quaylai");
			case "sach" -> lenh(p, "dq sach");
			case "giap" -> lenh(p, "dq giap");
			case "toiban" -> ManHinh.mo(p, "toi");
			case "cuatoi" -> ManHinh.mo(p, "cuatoi");
			case "bang" -> ManHinh.mo(p, "bang");
			case "ru" -> {
				ru(p);
				veLai(p);
			}
			case "goi" -> {
				XEM_BOSS.put(p.getUUID(), them);
				ManHinh.mo(p, "cachgoi");
			}
			case "toi" -> {
				ServerPlayer b = p.level().getServer().getPlayerList().getPlayer(UUID.fromString(them));
				if (b == null) DqDuan.bao(p, "Bạn ấy vừa thoát rồi.", ChatFormatting.GRAY);
				else lenh(p, "dq toi " + b.getGameProfile().name());
			}
			default -> {}
		}
	}

	private static void lenh(ServerPlayer p, String l) {
		if (!LenhChoi.chay(p, l)) DqDuan.bao(p, "Nút này chưa dùng được.", ChatFormatting.GRAY);
	}

	/** Rủ cả nhóm: mỗi người 5 phút một lần. */
	static void ru(ServerPlayer p) {
		if (!CongTac.bat("g1.ru")) return;
		if (!choRu(p)) {
			DqDuan.bao(p, "Vừa rủ rồi. 5 phút mới rủ được một lần.", ChatFormatting.GRAY);
			return;
		}
		List<ServerPlayer> ban = banBe(p);
		// vắng mà không có Discord thì chẳng ai nhận được: nói thật và không tính vào hạn 5 phút
		if (ban.isEmpty() && !coDiscord.getAsBoolean()) {
			DqDuan.bao(p, "Chưa có ai khác đang chơi nên chưa rủ được ai.", ChatFormatting.GRAY);
			return;
		}
		LAN_RU.put(p.getUUID(), System.currentTimeMillis());
		String ten = p.getGameProfile().name();
		for (ServerPlayer b : ban) {
			b.sendSystemMessage(DqDuan.hien(ten + " rủ mọi người chơi cùng!", ChatFormatting.GOLD).append(DqDuan.nut("Tới ngay", "/dq toi " + ten)));
			// một dòng chat dễ trôi mất: thêm chữ trên thanh đồ và tiếng chuông
			b.sendOverlayMessage(Component.literal(ten + " rủ bạn chơi cùng! Bấm T rồi bấm Tới ngay.").withStyle(ChatFormatting.GOLD));
			chuong.accept(b);
		}
		DqDuan.bao(p, ban.isEmpty() ? "Chưa có ai đang chơi, đã nhắn lên Discord." : "Đã rủ cả nhóm.", ChatFormatting.GREEN);
		if (coDiscord.getAsBoolean()) Discord.gui("Có người đang rủ chơi trên server!"); // không ghi tên ai
		SoDo.ghi("ru", p.getUUID(), null);
	}

	static void khiRaid(SuKien.TrangThaiRaid cu, SuKien.TrangThaiRaid moi) {
		SoDo.ghi("raidTrangThai", null, Map.of("cu", cu.name(), "moi", moi.name()));
	}

	// ---------- Lúc vào ----------
	static void vao(ServerPlayer p) {
		String u = p.getUUID().toString();
		long truoc = So.d.thayLan.getOrDefault(u, 0L);
		HEN.put(p.getUUID(), new Hen(p.level().getServer().getTickCount() + 100, truoc));
		So.d.thayLan.put(u, System.currentTimeMillis());
		So.d.ten.put(u, p.getGameProfile().name());
		So.doi = true;
	}

	static void roi(ServerPlayer p) {
		HEN.remove(p.getUUID());
		XEM_BOSS.remove(p.getUUID());
		So.d.thayLan.put(p.getUUID().toString(), System.currentTimeMillis());
		So.doi = true;
	}

	static void tick(MinecraftServer s) {
		if (HEN.isEmpty()) return;
		for (var it = HEN.entrySet().iterator(); it.hasNext();) {
			var e = it.next();
			if (s.getTickCount() < e.getValue().tick()) continue;
			it.remove();
			ServerPlayer p = s.getPlayerList().getPlayer(e.getKey());
			if (p != null) chao(p, e.getValue().truoc());
		}
	}

	/**
	 * Người mới: mới chơi vài phút và chưa từng xem Có gì mới. Không dựa vào sổ thayLan: thành viên cũ chưa vào lại từ khi có sổ này thì sổ trống,
	 * còn người mới rớt mạng ngay lúc vào thì sổ đã có.
	 */
	static boolean laMoi(ServerPlayer p) {
		return p.getStats().getValue(Stats.CUSTOM.get(Stats.PLAY_TIME)) < MOI_CHOI && !So.d.coGiMoi.containsKey(p.getUUID().toString());
	}

	/** Ba dòng ngắn; nghỉ từ 3 ngày thật thì kể thêm; Có gì mới hiện một lần mỗi bản. Người vào lần đầu thì thấy việc làm ngay được. */
	static void chao(ServerPlayer p, long truoc) {
		if (!CongTac.bat("g1.the")) return;
		p.sendSystemMessage(DqDuan.hien("Chào " + p.getGameProfile().name() + "! Bấm G hoặc gõ /viec để xem giờ làm gì.", ChatFormatting.GOLD).append(DqDuan.nut("Xem", "/viec")));
		The r = raid(p);
		DqDuan.bao(p, "Cùng nhau: " + (r == null ? cungNhau(p) : r).chu(), ChatFormatting.YELLOW);
		boolean moi = laMoi(p);
		int i = !moi && CongTac.bat("g2") ? thanhThap() : -1;
		if (i < 0) DqDuan.bao(p, "Một mình: " + motMinh(p).chu(), ChatFormatting.AQUA);
		else DqDuan.bao(p, "Dự án: thanh " + TEN_THANH[i] + " còn thiếu " + (So.thanh()[i][1] - So.thanh()[i][0]) + ".", ChatFormatting.GREEN);
		if (truoc > 0 && System.currentTimeMillis() - truoc >= 3 * So.NGAY_MS) {
			DqDuan.bao(p, "Lâu rồi mới gặp! Từ lần trước, nhóm đã làm:", ChatFormatting.GOLD);
			var tin = So.d.nhatKy.stream().filter(t -> t.luc > truoc).toList();
			if (tin.isEmpty()) DqDuan.bao(p, "• Chưa có gì lớn. Bảng Dự Án đang chờ bạn.", ChatFormatting.WHITE);
			for (var t : tin.subList(Math.max(0, tin.size() - 4), tin.size())) DqDuan.bao(p, "• " + t.chu, ChatFormatting.WHITE);
		}
		String u = p.getUUID().toString();
		if (!BAN.equals(So.d.coGiMoi.get(u))) {
			So.d.coGiMoi.put(u, BAN);
			So.doi = true;
			if (moi) veLai(p); // người mới chưa cần biết gì "mới": mở thẳng màn việc, không tính là một lượt tự mở
			else ManHinh.mo(p, "comoi");
		}
	}
}
