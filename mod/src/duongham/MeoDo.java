package duongham;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/**
 * Dòng mẹo dưới tên món đồ hay bị hiểu sai.
 * 1. Món làm ra ở bàn rèn: ghi luôn cần mẫu gì, đồ gốc gì, thêm gì (cachlam.json, sinh bởi tools/sinh_cach_lam.py). JEI xếp vài chục
 *    công thức gắn hoa văn lên trước, công thức thật ở trang cuối, nên người chơi tưởng món đó không có công thức.
 * 2. Phôi của Advanced Netherite đi theo bậc (Netherite, Sắt, Vàng, Lục Bảo, Kim Cương): mỗi phôi chỉ gắn được lên đồ của bậc ngay trước,
 *    cầm phôi bậc Kim Cương mà đặt vào giáp kim cương thì bàn rèn không nhận.
 */
final class MeoDo {
	private static final Map<String, String> PHOI = Map.of(
		"advancednetherite:netherite_iron_ingot", "sat",
		"advancednetherite:netherite_gold_ingot", "vang",
		"advancednetherite:netherite_emerald_ingot", "lucbao",
		"advancednetherite:netherite_diamond_ingot", "kimcuong");
	/** id món -> các cách làm, mỗi cách là ba danh sách id: mẫu, đồ gốc, thêm. */
	private static final Map<String, List<List<List<String>>>> CACH = docCach();

	private MeoDo() {}

	static void khoiDong() {
		ItemTooltipCallback.EVENT.register((mon, ngu, co, dong) -> {
			String id = BuiltInRegistries.ITEM.getKey(mon.getItem()).toString();
			var cach = CACH.get(id);
			if (cach != null) {
				dong.add(Component.translatable("meo.duongham.lam").withStyle(ChatFormatting.GRAY));
				for (var c : cach.subList(0, Math.min(2, cach.size()))) dong.add(dongCach(c));
			}
			String m = PHOI.get(id);
			if (m == null) return;
			dong.add(Component.translatable("meo.duongham.banren").withStyle(ChatFormatting.GRAY));
			dong.add(Component.translatable("meo.duongham.phoi." + m).withStyle(ChatFormatting.GOLD));
			if (m.equals("kimcuong")) dong.add(Component.translatable("meo.duongham.khongkimcuong").withStyle(ChatFormatting.RED));
		});
	}

	/** " Mẫu + Đồ gốc + Thêm", mỗi phần lấy tên món đầu tiên, nhiều lựa chọn thì thêm dấu ba chấm. */
	static MutableComponent dongCach(List<List<String>> c) {
		MutableComponent ra = Component.literal(" ");
		boolean dau = true;
		for (List<String> phan : c) {
			if (phan.isEmpty()) continue;
			if (!dau) ra.append(Component.literal(" + ").withStyle(ChatFormatting.DARK_GRAY));
			dau = false;
			ra.append(ten(phan.getFirst()).copy().withStyle(ChatFormatting.AQUA));
			if (phan.size() > 1) ra.append(Component.literal("…").withStyle(ChatFormatting.DARK_GRAY));
		}
		return ra;
	}

	private static Component ten(String id) {
		Identifier k = Identifier.tryParse(id);
		return k != null && BuiltInRegistries.ITEM.containsKey(k) ? new ItemStack(BuiltInRegistries.ITEM.getValue(k)).getHoverName() : Component.literal(id);
	}

	static Map<String, List<List<List<String>>>> docCach() {
		Map<String, List<List<List<String>>>> ra = new HashMap<>();
		try (var vao = MeoDo.class.getResourceAsStream("/assets/duongham/cachlam.json")) {
			if (vao == null) return ra;
			JsonObject goc = JsonParser.parseReader(new InputStreamReader(vao, StandardCharsets.UTF_8)).getAsJsonObject();
			for (var e : goc.entrySet()) {
				List<List<List<String>>> ds = new ArrayList<>();
				for (JsonElement c : e.getValue().getAsJsonArray()) {
					List<List<String>> ba = new ArrayList<>();
					for (JsonElement phan : c.getAsJsonArray()) {
						List<String> ids = new ArrayList<>();
						for (JsonElement i : (JsonArray) phan) ids.add(i.getAsString());
						ba.add(ids);
					}
					ds.add(ba);
				}
				ra.put(e.getKey(), ds);
			}
		} catch (Exception e) {
			System.err.println("[duongham] khong doc duoc cachlam.json: " + e); // thiếu mẹo thì game vẫn chạy
		}
		return ra;
	}
}
