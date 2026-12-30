package dqchung;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

/** Công tắc từng mục, lưu world/quantri/congtac.json. Tắt là trở về hành vi cũ, không xoá dữ liệu. */
public final class CongTac {
	/** Khoá khai sẵn trong mã. */
	private static final List<String> KHOA_GOC = List.of("g1.the", "g1.ru", "g2", "g2.bay", "g3", "g3.danhtiep", "g3.bosssang", "g4.nha", "g4.quaylai", "g4.naptruoc",
		"g5.veinminer", "g5.may", "g5.van", "g5.itquai", "g7", "g8", "g8.tui", "g9", "g10", "g10.gopchung",
		"g11.loc", "g12", "discord", "toiuu", "toiuu.nhipchunk", "toiuu.khuon", "toiuu.phong", "sodo", "khoaten", "tencongtrinh", "skin", "rune", "bandomo", "napthem", "suattai", "thoiquen", "anhdem", "boss15", "boss15.vang", "boss15.khung", "boss15.loi", "boss15.choang", "boss15.ngaunhien", "boss15.pha",
		"khu", "khu.quai", "khu.phuc", "linh", "linh.satthuong", "linh.chieu",
		"maiam", "maiam.nep", "maiam.vang", "maiam.khach",
		"cosu", "cosu.phap",
		"congthuc", "gioihanlenh", "sinhchunk",
		"dathat", "dathat.ngam", "dathat.behai",
		"may", "may.long", "may.xuong",
		"cuudao", "cuudao.suc", "cuudao.kiep", "cuudao.chany",
		"g3.dautruong");
	/**
	 * Các mục có từ trước 1.5: chưa ai đặt thì BẬT. Mục thêm vào KHOA từ 1.5 trở đi KHÔNG ghi vào đây, nên chưa ai đặt thì TẮT và phải bật tay:
	 * hệ mới lên server ở trạng thái ngủ. Riêng "congthuc" bật sẵn theo yêu cầu của chủ server. Khoá tên quản trị chỉ bật sẵn ở bản của server riêng (phần ký phía người chơi chỉ có ở bản đó).
	 */
	private static final Set<String> BAT_SAN = Set.of("g1.the", "g1.ru", "g2", "g2.bay", "g3", "g3.danhtiep", "g3.bosssang", "g4.nha", "g4.quaylai", "g4.naptruoc",
		"g5.veinminer", "g5.may", "g5.van", "g5.itquai", "g7", "g8", "g8.tui", "g9", "g10", "g10.gopchung",
		"g11.loc", "g12", "discord", "toiuu", "sodo", "tencongtrinh", "skin", "rune", "congthuc", "gioihanlenh");
	/** Khoá khai sẵn cộng khoá do dữ liệu 2.0 khai (khai); thay cả tập mỗi lần thêm. */
	static volatile Set<String> KHOA = Collections.unmodifiableSet(new LinkedHashSet<>(KHOA_GOC));

	/** Thay cả bảng mỗi lần đổi nên đọc được từ mọi luồng. */
	private static volatile Map<String, Boolean> so = Map.of();
	private static Path tep;

	private CongTac() {}

	/** Khai thêm khoá (mặc định TẮT). Chỉ gọi lúc khởi động, trước khi dựng cây lệnh; ngoài dq2nen.Khoi2 không ai gọi. */
	public static synchronized void khai(Collection<String> them) {
		Set<String> m = new LinkedHashSet<>(KHOA);
		for (String k : them) {
			if (!k.matches("[a-z0-9_]+(\\.[a-z0-9_]+)*")) throw new IllegalArgumentException("khoa cong tac sai dang: " + k);
			m.add(k);
		}
		KHOA = Collections.unmodifiableSet(m);
	}

	/** Khoá này có được khai không. */
	public static boolean coKhoa(String k) {
		return KHOA.contains(k);
	}

	/** Số khoá đang khai, để trang quản trị so xem có sót mục nào. */
	public static int soKhoa() {
		return KHOA.size();
	}

	/** Trạng thái khi chưa ai đặt. Khoá không khai trong KHOA (khoá con chưa khai, khoá của bài thử) giữ cách cũ: bật. */
	static boolean macDinh(String k) {
		if (k.equals("khoaten")) return Ban.rieng();
		return BAT_SAN.contains(k) || !KHOA.contains(k);
	}

	/** Mục này đang bật không: chưa ai đặt thì theo macDinh; khoá cha tắt ("g3") thì khoá con ("g3.danhtiep") tắt theo. */
	public static boolean bat(String khoa) {
		Map<String, Boolean> m = so;
		for (String k = khoa;;) {
			Boolean v = m.get(k);
			if (v == null ? !macDinh(k) : !v) return false;
			int i = k.lastIndexOf('.');
			if (i < 0) return true;
			k = k.substring(0, i);
		}
	}

	/** Bật hoặc tắt một khoá, có hiệu lực ngay và được lưu. */
	public static synchronized void dat(String khoa, boolean batMoi) {
		Map<String, Boolean> m = new TreeMap<>(so);
		m.put(khoa, batMoi);
		so = m;
		if (tep == null) return;
		JsonObject o = new JsonObject();
		m.forEach(o::addProperty);
		Dia.viet(tep, o.toString());
	}

	static synchronized void mo(MinecraftServer s) {
		tep = s.getWorldPath(LevelResource.ROOT).resolve("quantri/congtac.json");
		Map<String, Boolean> m = new TreeMap<>();
		if (Files.exists(tep)) {
			try {
				for (var e : JsonParser.parseString(Files.readString(tep)).getAsJsonObject().entrySet()) m.put(e.getKey(), e.getValue().getAsBoolean());
			} catch (Exception e) {
				DqChung.LOG.error("[CongTac] {} hong, coi nhu bat het; ban hong doi ten thanh .hong", tep, e);
				m.clear();
				try {
					Files.move(tep, tep.resolveSibling("congtac.json.hong"), StandardCopyOption.REPLACE_EXISTING);
				} catch (IOException ignored) {
					// lần đặt sau sẽ ghi đè
				}
			}
		}
		so = m;
	}

	static void lenh(CommandDispatcher<CommandSourceStack> d) {
		var goc = Commands.literal("congtac").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
			.executes(c -> {
				for (String k : KHOA) xem(c, k);
				return KHOA.size();
			});
		for (String k : KHOA) { // mỗi khoá một nhánh chữ: gõ sai là bị từ chối ngay, và có gợi ý sẵn
			var nhanh = Commands.literal(k).executes(c -> xem(c, k));
			for (String viec : new String[] {"bat", "tat"}) nhanh.then(Commands.literal(viec).executes(c -> {
				dat(k, viec.equals("bat"));
				DqChung.LOG.info("[CongTac] {} = {}", k, viec);
				return xem(c, k);
			}));
			goc.then(nhanh);
		}
		d.register(goc);
	}

	private static int xem(CommandContext<CommandSourceStack> c, String k) {
		boolean b = bat(k);
		String t = k + ": " + (b ? "bật" : "tắt");
		c.getSource().sendSuccess(() -> DqChung.hien(t, b ? ChatFormatting.GREEN : ChatFormatting.RED), false);
		return b ? 1 : 0;
	}
}
