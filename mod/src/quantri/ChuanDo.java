package quantri;

import dqchung.CongTac;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;

/**
 * Đưa đồ người chơi đang giữ về đúng luật hiện hành, quét túi người online mỗi 5 giây: Sách Cường Hoá mang mô tả cũ về giống sách mới
 * (để xếp chồng được), giáp huyền thoại của boss chưa có dòng thì được ghi dòng có sẵn (công tắc g12).
 */
public final class ChuanDo {
	/** Sách Cường Hoá quay từ bảng lúc server chạy; rỗng = bảng không có, không sửa sách. */
	private static ItemStack mau = ItemStack.EMPTY;
	/** Hệ giáp hên xui (quantri.LuatChoi) đang chạy: chưa chạy (chơi đơn, phần quantri chưa dời sang) thì không ghi dòng lên giáp huyền thoại, vì dòng sẽ không có hiệu lực. */
	static boolean coGiap;

	private ChuanDo() {}

	/** Gọi từ entrypoint main (dqcanbang.DqCanBang): chỉ dùng sự kiện phía server logic. */
	public static void dangKy() {
		ServerLifecycleEvents.SERVER_STARTED.register(ChuanDo::layMau);
		ServerTickEvents.END_SERVER_TICK.register(s -> {
			if (s.getTickCount() % 100 != 0) return;
			for (ServerPlayer p : s.getPlayerList().getPlayers()) quet(p);
		});
	}

	private static void layMau(MinecraftServer s) {
		var khoa = ResourceKey.create(Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath("giap", "sach/cuong_hoa"));
		var ra = s.reloadableRegistries().getLootTable(khoa).getRandomItems(new LootParams.Builder(s.overworld()).create(LootContextParamSets.EMPTY));
		mau = ra.isEmpty() ? ItemStack.EMPTY : ra.getFirst();
	}

	/** Cả túi, ô giáp và tay phụ. */
	static void quet(ServerPlayer p) {
		var tui = p.getInventory();
		for (int i = 0; i < tui.getContainerSize(); i++) {
			ItemStack s = tui.getItem(i);
			if (s.isEmpty()) continue;
			if (Sach.cua(s) == Sach.CUONG_HOA) { // cua() thoát ngay khi không phải enchanted_book
				if (mau.isEmpty()) continue;
				ItemStack moi = mau.copyWithCount(s.getCount());
				var ten = s.get(DataComponents.CUSTOM_NAME); // tên người chơi tự đặt ở đe thì giữ (sách có tên vốn đã không chồng với sách khác)
				if (ten != null) moi.set(DataComponents.CUSTOM_NAME, ten);
				if (!ItemStack.isSameItemSameComponents(s, moi)) tui.setItem(i, moi);
			} else if (coGiap && huyenThoaiChuaCoDong(s) && CongTac.bat("g12")) {
				GiapHenXui.ghiMoi(s, GiapHenXui.doiDuoc(s)[0], 0, false); // như giáp mới chế
			}
		}
	}

	private static boolean huyenThoaiChuaCoDong(ItemStack s) {
		var d = s.get(DataComponents.CUSTOM_DATA);
		return d != null && d.copyTag().contains("dq_boss") && GiapHenXui.laGiap(s) && !GiapHenXui.coDong(s);
	}
}
