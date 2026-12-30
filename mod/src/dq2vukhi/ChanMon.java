package dq2vukhi;

import dq2nen.Bat;
import dq2nen.Chu;
import dq2nen.Khoi2;
import dq2nen.Mon2;
import dq2nen.Nhip2;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AbstractFurnaceMenu;
import net.minecraft.world.inventory.ContainerListener;
import net.minecraft.world.inventory.CrafterMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

/**
 * Giữ món 2.0 khỏi mất bậc và khỏi nhân đôi: không chế tạo, không đá mài, không bàn rèn, không sao chép bằng pha lê MCEndgame,
 * hai món cùng seri trong một túi thì bỏ món sau. Đe vẫn dùng được (sách phép, Cường Hoá).
 * Nhiều món lấy nền là que lửa, công cụ sắt, dây dắt: lò nung và máy chế tạo trả món lại túi, dây dắt không buộc vào thú.
 *
 * Nghe thay đổi ô của bàn đang mở. Game báo ngay ở cuối mỗi lần bấm, trước khi xử lý lần bấm kế, nên ô kết quả đã trống trước khi ai lấy được.
 * Việc chặn không theo công tắc: tắt nd.vukhi, nd.congcu thì món vẫn phải còn nguyên.
 */
final class ChanMon {
	private static final String LO_PHA_LE = "de.fuballer.mcendgame.main.component.block.blocks.crystalforge.CrystalForgeScreenHandler";
	private static final String PHA_LE = "mcendgame:imitation_crystal";
	/** Còn để món ở chỗ bị chặn thì nhắc lại, nhưng không dày hơn từng này tick. */
	private static final int NHAC = 100;
	private static final Map<UUID, Canh> CANH = new HashMap<>();

	private ChanMon() {}

	static void dangKy() {
		Nhip2.moiNguoi(1, ChanMon::theoBan);
		Nhip2.moiNguoi(20, ChanMon::soatTui);
		Nhip2.RA.add(p -> CANH.remove(p.getUUID()));
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> CANH.clear());
		// cả hai phía cùng trả FAIL: máy người chơi bỏ qua việc buộc rồi vẫn gửi chuột phải, nên chiêu trên món vẫn ra
		UseEntityCallback.EVENT.register((p, w, tay, e, cham) -> e instanceof Leashable l && l.canBeLeashed() && !(l.getLeashHolder() instanceof Player) && laDayDat(p.getItemInHand(tay)) ? InteractionResult.FAIL : InteractionResult.PASS);
	}

	/** Món 2.0 có nền dây dắt: buộc vào thú là game trừ mất cả món. */
	static boolean laDayDat(ItemStack s) {
		return s.is(Items.LEAD) && Mon2.dau(s) != null;
	}

	// ---------- Bàn chế tạo, đá mài, bàn rèn, lò pha lê ----------
	private static void theoBan(ServerPlayer p) {
		Canh c = CANH.get(p.getUUID());
		if (c == null || c.nguoi != p) CANH.put(p.getUUID(), c = new Canh(p)); // hồi sinh là một đối tượng người mới, túi mới
		if (c.ban == p.containerMenu) return;
		c.ban = p.containerMenu;
		c.baoLuc = -1;
		if (oRa(c.ban) < 0 && soOVao(c.ban) == 0 && !laLoPhaLe(c.ban)) return;
		c.ban.addSlotListener(c); // game tự bỏ qua khi đã gắn
		c.xet(c.ban);
	}

	/** Người nghe một bàn; nguoi null chỉ trong bài thử. */
	static final class Canh implements ContainerListener {
		private final @Nullable ServerPlayer nguoi;
		private AbstractContainerMenu ban;
		private boolean dang;
		/** Tick đã báo lần cuối ở bàn này, -1 là chưa báo. */
		private int baoLuc = -1;

		Canh(@Nullable ServerPlayer nguoi) {
			this.nguoi = nguoi;
		}

		@Override
		public void slotChanged(AbstractContainerMenu m, int o, ItemStack mon) {
			if (o < 0 || o >= m.slots.size() || m.getSlot(o).container instanceof Inventory) return;
			try {
				xet(m);
			} catch (RuntimeException e) {
				Khoi2.LOG.error("[2.0] loi khi canh ban {}", m.getClass().getName(), e);
			}
		}

		@Override
		public void dataChanged(AbstractContainerMenu m, int o, int v) {}

		private void xet(AbstractContainerMenu m) {
			if (dang) return;
			if (chanKetQua(m)) {
				dang = true;
				try {
					m.broadcastChanges(); // để game nhớ ô kết quả đã trống: cùng kết quả ấy hiện lại trong tick này thì vẫn được báo
				} finally {
					dang = false;
				}
				bao("Món này không đem chế tạo, mài hay nâng ở bàn rèn được.", true);
			}
			for (ItemStack mon : layMon(m)) traTui(mon, "Bỏ vào đây là mất món, nên món đã về lại túi.");
			if (laLoPhaLe(m)) traTui(layPhaLe(m), "Món này không thể sao chép, pha lê đã trả lại túi.");
		}

		private void traTui(ItemStack mon, String chu) {
			if (mon.isEmpty() || nguoi == null) return;
			nguoi.getInventory().placeItemBackInInventory(mon, Prediction.SERVER_ONLY);
			bao(chu, false);
		}

		private void bao(String chu, boolean chiLoRen) {
			int nay = Nhip2.tick();
			if (nguoi == null || baoLuc >= 0 && nay - baoLuc < NHAC) return;
			baoLuc = nay;
			Chu.chat(nguoi, chu + (chiLoRen && Bat.co("bac") ? " Muốn lên bậc thì mở mục Lò Rèn trong Sổ Thắp Đêm." : ""), ChatFormatting.RED);
		}
	}

	/** Ô kết quả của bàn phải canh, -1 khi bàn này không đụng tới món. */
	static int oRa(AbstractContainerMenu m) {
		if (m instanceof GrindstoneMenu) return GrindstoneMenu.RESULT_SLOT;
		if (m instanceof SmithingMenu) return SmithingMenu.RESULT_SLOT;
		for (int i = 0; i < m.slots.size(); i++) if (m.getSlot(i) instanceof ResultSlot) return i;
		return -1;
	}

	/** Có món 2.0 ở ô nguyên liệu thì bỏ trống ô kết quả. Nguyên liệu nằm yên, đóng bàn là về túi. */
	static boolean chanKetQua(AbstractContainerMenu m) {
		int ra = oRa(m);
		if (ra < 0 || !m.getSlot(ra).hasItem()) return false;
		boolean cheTao = m.getSlot(ra) instanceof ResultSlot;
		for (int i = 0; i < (cheTao ? m.slots.size() : ra); i++) {
			Slot o = m.getSlot(i);
			if (cheTao && !(o.container instanceof CraftingContainer) || Mon2.dau(o.getItem()) == null) continue;
			m.getSlot(ra).set(ItemStack.EMPTY);
			return true;
		}
		return false;
	}

	/** Số ô đầu của lò nung, máy chế tạo mà món 2.0 không được nằm: ở đó không có ai bấm lấy kết quả nên chặn ô kết quả là không đủ. */
	private static int soOVao(AbstractContainerMenu m) {
		return m instanceof AbstractFurnaceMenu ? AbstractFurnaceMenu.FUEL_SLOT + 1 : m instanceof CrafterMenu c ? c.getContainer().getContainerSize() : 0;
	}

	/** Lấy mọi món 2.0 ra khỏi ô vào của lò nung hoặc máy chế tạo; đồ thường để yên. */
	static List<ItemStack> layMon(AbstractContainerMenu m) {
		List<ItemStack> ra = new ArrayList<>();
		for (int i = 0; i < soOVao(m); i++) {
			ItemStack s = m.getSlot(i).getItem();
			if (Mon2.dau(s) == null) continue;
			ra.add(s.copy());
			m.getSlot(i).set(ItemStack.EMPTY);
		}
		return ra;
	}

	private static boolean laLoPhaLe(AbstractContainerMenu m) {
		return m.getClass().getName().equals(LO_PHA_LE) && m.slots.size() > 2;
	}

	/** Lò MCEndgame: ô 0 món, ô 1 pha lê. Món 2.0 gặp pha lê sao chép thì lấy pha lê ra; các loại pha lê khác để yên. */
	private static ItemStack layPhaLe(AbstractContainerMenu lo) {
		ItemStack vien = lo.getSlot(1).getItem();
		if (vien.isEmpty() || Mon2.dau(lo.getSlot(0).getItem()) == null || !BuiltInRegistries.ITEM.getKey(vien.getItem()).toString().equals(PHA_LE)) return ItemStack.EMPTY;
		ItemStack ra = vien.copy();
		lo.getSlot(1).set(ItemStack.EMPTY);
		return ra;
	}

	// ---------- Hai món cùng seri ----------
	/** Bỏ qua chế độ sáng tạo: ở đó máy người chơi tự báo từng ô, đổi chỗ hai ô có lúc thấy một món ở cả hai nơi. */
	private static void soatTui(ServerPlayer p) {
		if (p.hasInfiniteMaterials() || p.isSpectator()) return;
		Inventory tui = p.getInventory();
		Set<Long> daThay = null;
		for (int i = 0; i < tui.getContainerSize(); i++) {
			ItemStack s = tui.getItem(i);
			if (s.isEmpty()) continue;
			CompoundTag d = Mon2.dau(s);
			if (d == null) continue;
			if (daThay == null) daThay = new HashSet<>();
			String ma = d.getStringOr("m", "");
			long sr = d.getLongOr("sr", 0);
			if (!trung(daThay, sr) || !DqVuKhi.bat(ma)) continue;
			String ten = s.getHoverName().getString();
			tui.setItem(i, ItemStack.EMPTY);
			Khoi2.LOG.warn("[2.0] bo mon trung seri: nguoi {} ({}), mon {}, seri {}, o {}", p.getScoreboardName(), p.getUUID(), ma, sr, i);
			Chu.chat(p, ten + " là bản sao của món bạn đang có nên đã bị thu lại.", ChatFormatting.RED);
		}
	}

	/** Seri này đã gặp trong túi chưa; seri 0 (món không ghi seri) không bao giờ coi là trùng. */
	static boolean trung(Set<Long> daThay, long sr) {
		return sr != 0 && !daThay.add(sr);
	}
}
