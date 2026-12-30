package dqchung;

import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import dq2nen.Bat;
import dq2nen.Kho2;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentContents;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.WrittenBookContent;
import org.jspecify.annotations.Nullable;

/**
 * Tên hiển thị mới thay các tên cũ (bảng ở dq2/bang/ten.json). Mã món, lệnh, khoá lưu giữ nguyên nên đồ đã phát vẫn nhận ra được:
 * quyển cẩm nang mang custom_data dq_cam_nang được đổi chữ đúng lúc người chơi mở ra, không quét túi ai. Công tắc "ten2".
 */
public final class Ten2 {
	/** Dấu nằm sẵn trên quyển phát từ datapack huongdan. */
	private static final String DAU_CAM_NANG = "dq_cam_nang";

	record Cap(String cu, String moi) {}

	private Ten2() {}

	/** Các cặp trong bảng, tên cũ dài xét trước; mục thiếu chữ thì bỏ. */
	static List<Cap> bang(@Nullable JsonObject goc) {
		if (goc == null || !(goc.get("muc") instanceof JsonObject muc)) return List.of();
		List<Cap> ra = new ArrayList<>();
		for (var e : muc.entrySet()) {
			if (e.getValue() instanceof JsonObject o && o.get("cu") instanceof JsonPrimitive cu && o.get("moi") instanceof JsonPrimitive moi
				&& !cu.getAsString().isEmpty() && !moi.getAsString().isEmpty()) ra.add(new Cap(cu.getAsString(), moi.getAsString()));
		}
		ra.sort(Comparator.comparingInt((Cap c) -> c.cu().length()).reversed());
		return List.copyOf(ra);
	}

	static String doi(String chu, List<Cap> bang) {
		for (Cap c : bang) chu = chu.replace(c.cu(), c.moi());
		return chu;
	}

	/** Giữ kiểu chữ, chỗ bấm, chỗ rê chuột; không có gì để đổi thì trả lại đúng đối tượng cũ. */
	static Component doi(Component c, List<Cap> bang) {
		ComponentContents noi = c.getContents();
		boolean khac = false;
		if (noi instanceof PlainTextContents t) {
			String moi = doi(t.text(), bang);
			if (!moi.equals(t.text())) {
				noi = PlainTextContents.create(moi);
				khac = true;
			}
		}
		List<Component> con = new ArrayList<>(c.getSiblings().size());
		for (Component x : c.getSiblings()) {
			Component y = doi(x, bang);
			khac |= y != x;
			con.add(y);
		}
		if (!khac) return c;
		MutableComponent ra = MutableComponent.create(noi).setStyle(c.getStyle());
		con.forEach(ra::append);
		return ra;
	}

	static WrittenBookContent doi(WrittenBookContent sach, List<Cap> bang) {
		Filterable<String> tua = sach.title().map(x -> doi(x, bang));
		String tacGia = doi(sach.author(), bang);
		List<Filterable<Component>> trang = sach.pages().stream().map(f -> f.map(x -> doi(x, bang))).toList();
		if (tua.equals(sach.title()) && tacGia.equals(sach.author()) && trang.equals(sach.pages())) return sach;
		return new WrittenBookContent(tua, tacGia, sach.generation(), trang, sach.resolved());
	}

	/** Đổi chữ trên quyển cẩm nang đã phát; trả true khi món vừa được sửa. Món khác giữ nguyên. */
	static boolean nangCap(ItemStack mon, List<Cap> bang) {
		CustomData dau = mon.get(DataComponents.CUSTOM_DATA);
		WrittenBookContent cu = mon.get(DataComponents.WRITTEN_BOOK_CONTENT);
		if (dau == null || cu == null || !dau.copyTag().getBooleanOr(DAU_CAM_NANG, false)) return false;
		WrittenBookContent moi = doi(cu, bang);
		if (moi == cu) return false;
		mon.set(DataComponents.WRITTEN_BOOK_CONTENT, moi);
		return true;
	}

	/** Luôn trả PASS: game tự mở sách sau đó, lúc này món trên tay đã mang chữ mới. */
	static void dangKy() {
		UseItemCallback.EVENT.register((ai, w, tay) -> {
			if (ai instanceof ServerPlayer p && !p.isSpectator()) moSach(p, p.getItemInHand(tay));
			return InteractionResult.PASS;
		});
	}

	private static void moSach(ServerPlayer p, ItemStack mon) {
		if (mon.get(DataComponents.WRITTEN_BOOK_CONTENT) == null) return;
		try {
			if (doiKhiMo(mon, Bat::co)) p.inventoryMenu.broadcastChanges();
		} catch (RuntimeException e) {
			DqChung.LOG.error("[Ten] khong doi duoc chu tren quyen sach", e);
		}
	}

	/** Công tắc "ten2" tắt (mặc định) thì quyển đã phát giữ nguyên chữ; bat hỏi công tắc. */
	static boolean doiKhiMo(ItemStack mon, Predicate<String> bat) {
		return bat.test("ten2") && nangCap(mon, bang(Kho2.mot("bang", "ten")));
	}
}
