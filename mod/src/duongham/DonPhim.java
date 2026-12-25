package duongham;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/**
 * Gỡ phím trùng của cả bộ mod, đúng một lần cho mỗi máy. Sau đó người chơi đặt gì cũng được giữ nguyên.
 * G thuộc về "Giờ làm gì?"; mỗi phím B C H I J K N R V và dấu chấm chỉ còn một việc.
 * Chiêu nào không có đường bấm khác (cưỡi thú; ghim, huỷ, bảng màu của đũa) thì dời sang phím trống chứ không gỡ.
 */
final class DonPhim {
	/** Đang giữ G thì dời (G của màn hình này). */
	private static final List<String> DOI_KHOI_G = List.of("key.uselessreptile.primaryAbilityKey", "key.wands.pin");
	/** Còn ở mặc định thì dời. Bảng Y của đũa không có nút huỷ chọn hay bảng màu. */
	private static final List<String> DOI = List.of("key.uselessreptile.secondaryAbilityKey", "key.wands.clear_wand", "key.wands.palette_menu", "key.buildprint.open",
			"key.wands.wand_mode"); // V: để cho đổi thế kiếm
	private static final List<String> PHIM_TRONG = List.of("key.keyboard.y", "key.keyboard.u", "key.keyboard.m", "key.keyboard.semicolon", "key.keyboard.apostrophe",
			"key.keyboard.comma", "key.keyboard.left.bracket", "key.keyboard.right.bracket", "key.keyboard.backslash", "key.keyboard.home", "key.keyboard.end",
			"key.keyboard.page.up", "key.keyboard.page.down", "key.keyboard.insert");
	/** Ba phím đũa dời đúng chỗ ghi trong hướng dẫn và màn "Có gì mới" (bận thì lấy phím trống đầu tiên). */
	private static final Map<String, String> DICH = Map.of("key.wands.pin", "key.keyboard.end", "key.wands.clear_wand", "key.keyboard.home", "key.wands.palette_menu", "key.keyboard.right.bracket",
			"key.wands.wand_mode", "key.keyboard.backslash", "key.buildprint.open", "key.keyboard.insert"); // không còn phím thì không mở được BuildPrint để xem file .litematic

	/**
	 * Việc bị gỡ nếu còn ở phím mặc định; chú thích đầu dòng là phím và việc được giữ (danh sách phím thật đọc trong game).
	 * Phím chỉ chạy trong một màn (bản đồ toàn màn hình, túi đồ) hoặc khi ngồi thuyền bay thì để nguyên: không đụng nhau.
	 */
	static final List<String> GO = List.of(
			// B: balo
			"key.emotecraft.fastchoose", "key.journeymap.create_waypoint", "key.toms_storage.open_terminal", "key.wands.blueprint",
			// C: phóng to
			"key.trade_cycling.cycle_trades", "key.saveToolbarActivator",
			// H: chỉ còn hành động của đũa
			"key.buildprint.editor_card",
			// I: ngắm đồ
			"iris.keybind.shaderPackSelection", "key.wands.wand_invert",
			// J: bản đồ
			"key.buildprint.materials", "key.drop_confirm.toggle", "key.punchy.triggerable.punchy_sword_inspect_old",
			// K: shader
			"key.buildprint.focus_held", "key.fancytoasts.config_menu", "key.wands.wand_fill_circle",
			// N: đục (bảng điểm đánh dấu của JourneyMap chạy ngay trong thế giới, vẫn mở được bằng nút trong bản đồ J)
			"key.buildprint.assist", "key.wands.cycle_palette", "key.journeymap.fullscreen_waypoints",
			// R: thanh kỹ năng nycto
			"iris.keybind.reload", "key.wands.wand_rotate",
			// \: đổi chế độ đũa (bản đồ nhỏ đổi kiểu vẫn làm được trong cài đặt của bản đồ)
			"key.journeymap.minimap_preset",
			// dấu chấm: lát cắt BuildPrint
			"collective.dailyquests.key.togglequestlistcollapse", "key.wands.toggle_stair_slab");

	private static boolean xong;
	/** Lần chạy này có dọn (cho bài tự kiểm). */
	static boolean vuaDon;

	private DonPhim() {}

	static void motLan(Minecraft mc) {
		if (xong) return;
		xong = true;
		if (!CauHinh.chuaDonPhim()) return;
		InputConstants.Key g = Phim.VIEC.getDefaultKey();
		// gỡ xong hết rồi mới dời: phím đích (\ của bản đồ) phải trống trước khi chọn
		List<KeyMapping> doi = new ArrayList<>();
		for (KeyMapping m : mc.options.keyMappings) {
			if (m == Phim.VIEC || m.getCategory() == KeyMapping.Category.DEBUG) continue; // tổ hợp F3 không đụng ai
			String ten = m.getName();
			boolean giuG = KeyMappingHelper.getBoundKeyOf(m).equals(g);
			if (giuG && DOI_KHOI_G.contains(ten) || m.isDefault() && DOI.contains(ten)) doi.add(m);
			else if (giuG || GO.contains(ten) && m.isDefault()) dat(m, InputConstants.UNKNOWN);
		}
		for (KeyMapping m : doi) dat(m, phimTrong(mc, DICH.get(m.getName())));
		KeyMapping.resetMapping();
		mc.options.save();
		CauHinh.ghiDaDonPhim();
		vuaDon = true;
	}

	private static void dat(KeyMapping m, InputConstants.Key k) {
		System.out.println("[duongham] don phim " + m.getName() + ": " + m.saveString() + " -> " + k.getName());
		m.setKey(k);
	}

	/** Phím đầu tiên chưa ai dùng; hết thì để trống. */
	private static InputConstants.Key phimTrong(Minecraft mc, String thich) {
		for (String ten : thich == null ? PHIM_TRONG : java.util.stream.Stream.concat(java.util.stream.Stream.of(thich), PHIM_TRONG.stream()).toList()) {
			InputConstants.Key k = InputConstants.getKey(ten);
			boolean dung = false;
			for (KeyMapping m : mc.options.keyMappings) dung |= m.getCategory() != KeyMapping.Category.DEBUG && KeyMappingHelper.getBoundKeyOf(m).equals(k);
			if (!dung) return k;
		}
		return InputConstants.UNKNOWN;
	}
}
